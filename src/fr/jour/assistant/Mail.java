package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.SSLException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Boîtes mail reliées et relève IMAP. Les mots de passe et jetons sont chiffrés par Secrets
 * (Android Keystore) et ne remontent jamais dans la page ; seuls les messages relevés (expéditeur,
 * objet, aperçu) y sont transmis.
 */
final class Mail {
    static final String[] SPACES = {"Pro", "Perso"};

    /** Espace d'une boîte : Pro ou Perso (les anciens Trading et Immobilier deviennent Perso). */
    static String space(String s) {
        return java.util.Arrays.asList(SPACES).contains(s) ? s : "Perso";
    }

    private Mail() {}

    static final String PREFS = "mail";
    static final String STORE = "mailbox.json";
    static final int KEEP = 300;
    static final int PER_SYNC = 40;
    static final int SNIPPET = 1500;

    /** Préréglages : identifiant, nom affiché, serveur IMAP (TLS, port 993). */
    static final String[][] PROVIDERS = {
        {"gmail", "Gmail", "imap.gmail.com"},
        {"outlook", "Outlook", "outlook.office365.com"},
        {"orange", "Orange", "imap.orange.fr"},
        {"free", "Free", "imap.free.fr"},
        {"sfr", "SFR", "imap.sfr.fr"},
        {"yahoo", "Yahoo", "imap.mail.yahoo.com"},
        {"icloud", "iCloud", "imap.mail.me.com"},
        {"laposte", "La Poste", "imap.laposte.net"},
        {"other", "Autre", ""},
    };

    /** Identifiants refusés par le serveur. */
    static final class BadLogin extends IOException {
        BadLogin(String message) {
            super(message);
        }
    }

    static String[] provider(String id) {
        for (String[] p : PROVIDERS) if (p[0].equals(id)) return p;
        return PROVIDERS[PROVIDERS.length - 1];
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static synchronized JSONArray accounts(Context c) {
        try {
            JSONArray a = new JSONArray(prefs(c).getString("accounts", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && o.has("space")) o.put("space", space(o.optString("space")));
            }
            return a;
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static synchronized void saveAccounts(Context c, JSONArray accounts) {
        prefs(c).edit().putString("accounts", accounts.toString()).commit();
    }

    static JSONObject find(JSONArray accounts, String id) {
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject a = accounts.optJSONObject(i);
            if (a != null && a.optString("id").equals(id)) return a;
        }
        return null;
    }

    static String newId() {
        byte[] b = new byte[6];
        new SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }

    /** Nom d'utilisateur IMAP : iCloud attend la partie avant « @ ». */
    static String user(JSONObject a) {
        String email = a.optString("email");
        if ("icloud".equals(a.optString("provider")) && email.matches("(?i).+@(icloud|me|mac)\\.com"))
            return email.substring(0, email.indexOf('@'));
        return email;
    }

    /** Ouvre une session IMAP authentifiée pour ce compte. */
    static Imap connect(Context c, JSONObject a, String password) throws Exception {
        Imap imap = Imap.open(a.getString("host"), a.optInt("port", 993));
        try {
            try {
                if ("oauth".equals(a.optString("auth")))
                    imap.xoauth2(a.getString("email"), OAuth.accessToken(c, a));
                else {
                    String secret = password != null ? password : Secrets.get(c, "mail:" + a.getString("id"));
                    if (secret == null) throw new BadLogin("Mot de passe absent");
                    imap.login(user(a), secret);
                }
            } catch (Imap.Refused e) {
                throw new BadLogin(e.getMessage());
            }
            if (imap.capabilities.isEmpty() || !imap.can("IMAP4REV1")) imap.capability();
            return imap;
        } catch (Exception e) {
            imap.close();
            throw e;
        }
    }

    /**
     * Ajoute une boîte après avoir vérifié la connexion. Renvoie "" si tout va bien, sinon un
     * message d'erreur à afficher.
     */
    static String add(
            Context c, String providerId, String email, String password, String host, int port, String space) {
        String[] p = provider(providerId);
        try {
            if (email == null || !email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
                return "Adresse mail invalide";
            if (password == null || password.isEmpty()) return "Mot de passe requis";
            String server = p[2].isEmpty() ? (host == null ? "" : host.trim().toLowerCase(Locale.ROOT)) : p[2];
            if (!server.matches("[a-z0-9.-]+\\.[a-z]{2,}")) return "Adresse du serveur IMAP invalide";
            JSONObject a =
                    new JSONObject()
                            .put("id", newId())
                            .put("provider", p[0])
                            .put("label", p[1])
                            .put("email", email.trim())
                            .put("host", server)
                            .put("port", port > 0 && port < 65536 && p[2].isEmpty() ? port : 993)
                            .put("auth", "password")
                            .put("space", space(space));
            try (Imap imap = connect(c, a, password)) {
                imap.examine("INBOX");
                imap.logout();
            }
            Secrets.put(c, "mail:" + a.getString("id"), password);
            synchronized (Mail.class) {
                JSONArray accounts = accounts(c);
                accounts.put(a);
                saveAccounts(c, accounts);
            }
            return "";
        } catch (Exception e) {
            return explain(e, p[0]);
        }
    }

    /** Ajoute un compte Outlook connecté par OAuth (jeton déjà enregistré par OAuth). */
    static synchronized void addOAuth(Context c, JSONObject a) {
        JSONArray accounts = accounts(c);
        accounts.put(a);
        saveAccounts(c, accounts);
    }

    static synchronized void remove(Context c, String id) {
        JSONArray accounts = accounts(c);
        JSONArray kept = new JSONArray();
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject a = accounts.optJSONObject(i);
            if (a != null && !a.optString("id").equals(id)) kept.put(a);
        }
        saveAccounts(c, kept);
        Secrets.remove(c, "mail:" + id);
        Secrets.remove(c, "oauth:" + id);
    }

    static synchronized void setSpace(Context c, String id, String space) {
        JSONArray accounts = accounts(c);
        JSONObject a = find(accounts, id);
        if (a == null) return;
        try {
            a.put("space", space(space));
        } catch (JSONException ignored) {
        }
        saveAccounts(c, accounts);
    }

    /** Relève toutes les boîtes ; renvoie le nombre de nouveaux messages. */
    static synchronized int sync(Context c) {
        JSONArray accounts = accounts(c);
        if (accounts.length() == 0) return 0;
        JSONObject store = store(c);
        int added = 0;
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject a = accounts.optJSONObject(i);
            if (a == null) continue;
            try {
                added += syncAccount(c, a, store);
                a.put("error", "");
                a.put("lastSync", System.currentTimeMillis());
            } catch (Exception e) {
                try {
                    a.put("error", explain(e, a.optString("provider")));
                } catch (JSONException ignored) {
                }
            }
        }
        saveAccounts(c, accounts);
        if (added > 0) saveStore(c, store);
        return added;
    }

    static int syncAccount(Context c, JSONObject a, JSONObject store) throws Exception {
        try (Imap imap = connect(c, a, null)) {
            imap.examine("INBOX");
            if (imap.uidValidity != a.optLong("uidValidity")) {
                a.put("uidValidity", imap.uidValidity);
                a.put("lastUid", 0);
            }
            long last = a.optLong("lastUid");
            boolean gmail = imap.can("X-GM-EXT-1");
            // Gmail : on écarte les onglets Promotions et Réseaux sociaux.
            String filter = gmail ? " X-GM-RAW \"-category:promotions -category:social\"" : "";
            List<Long> uids;
            if (last == 0) {
                String since =
                        new SimpleDateFormat("d-MMM-yyyy", Locale.US)
                                .format(new Date(System.currentTimeMillis() - 3 * 86400000L));
                uids = imap.search("SINCE " + since + filter);
            } else uids = imap.search("UID " + (last + 1) + ":*" + filter);
            List<Long> fresh = new ArrayList<>();
            for (Long u : uids) if (u > last) fresh.add(u);
            Collections.sort(fresh);
            if (fresh.size() > PER_SYNC) fresh = fresh.subList(fresh.size() - PER_SYNC, fresh.size());
            if (fresh.isEmpty()) {
                imap.logout();
                return 0;
            }
            StringBuilder set = new StringBuilder();
            for (Long u : fresh) set.append(set.length() > 0 ? "," : "").append(u);
            List<Map<String, Object>> messages =
                    imap.fetch(
                            set.toString(),
                            "(UID FLAGS INTERNALDATE BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE"
                                    + " CONTENT-TYPE CONTENT-TRANSFER-ENCODING)]"
                                    + " BODY.PEEK[TEXT]<0.16384>"
                                    + (gmail ? " X-GM-LABELS" : "")
                                    + ")");
            imap.logout();
            int added = 0;
            for (Map<String, Object> m : messages) {
                JSONObject message = message(a, imap.uidValidity, m);
                if (message != null) {
                    append(store, message);
                    added++;
                }
            }
            a.put("lastUid", fresh.get(fresh.size() - 1));
            return added;
        }
    }

    /**
     * Met des messages à la corbeille de leur boîte (ids « compte:uidvalidity:uid »). Renvoie
     * {deleted: [ids supprimés], error: ""}.
     */
    static synchronized String trash(Context c, String idsJson) {
        JSONArray deleted = new JSONArray();
        String error = "";
        try {
            JSONArray ids = new JSONArray(idsJson);
            Map<String, List<String[]>> byAccount = new java.util.LinkedHashMap<>();
            for (int i = 0; i < ids.length(); i++) {
                String[] p = ids.optString(i).split(":");
                if (p.length != 3 || !p[1].matches("\\d{1,10}") || !p[2].matches("\\d{1,10}"))
                    continue;
                List<String[]> list = byAccount.get(p[0]);
                if (list == null) byAccount.put(p[0], list = new ArrayList<>());
                list.add(p);
            }
            JSONArray accounts = accounts(c);
            for (Map.Entry<String, List<String[]>> e : byAccount.entrySet()) {
                JSONObject a = find(accounts, e.getKey());
                if (a == null) {
                    error = "Compte retiré de Yellow : supprime ce mail depuis ta messagerie";
                    continue;
                }
                try (Imap imap = connect(c, a, null)) {
                    imap.capability();
                    String trash = imap.trashFolder();
                    imap.select("INBOX");
                    List<Long> uids = new ArrayList<>();
                    List<String> done = new ArrayList<>();
                    for (String[] p : e.getValue()) {
                        if (Long.parseLong(p[1]) != imap.uidValidity) {
                            error = "Boîte réorganisée depuis la relève : supprime ce mail depuis ta messagerie";
                            continue;
                        }
                        uids.add(Long.parseLong(p[2]));
                        done.add(p[0] + ":" + p[1] + ":" + p[2]);
                    }
                    if (!uids.isEmpty()) imap.moveToTrash(uids, trash);
                    for (String id : done) deleted.put(id);
                    imap.logout();
                } catch (Exception ex) {
                    String m = explain(ex, a.optString("provider"));
                    error = m.equals("Relève impossible") ? "Suppression impossible" : m;
                }
            }
            if (deleted.length() > 0) forget(c, deleted);
            return new JSONObject().put("deleted", deleted).put("error", error).toString();
        } catch (JSONException e) {
            return "{\"deleted\":[],\"error\":\"Suppression impossible\"}";
        }
    }

    /** Retire des messages du stockage local (supprimés de la boîte). */
    static synchronized void forget(Context c, JSONArray ids) {
        java.util.Set<String> drop = new java.util.HashSet<>();
        for (int i = 0; i < ids.length(); i++) drop.add(ids.optString(i));
        JSONObject store = store(c);
        JSONArray all = store.optJSONArray("messages"), kept = new JSONArray();
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject m = all.optJSONObject(i);
            if (m != null && !drop.contains(m.optString("id"))) kept.put(m);
        }
        try {
            store.put("messages", kept);
        } catch (JSONException ignored) {
        }
        saveStore(c, store);
    }

    /** Message relevé → objet transmis à la page. */
    static JSONObject message(JSONObject account, long validity, Map<String, Object> m)
            throws JSONException {
        String uid = Imap.string(m.get("UID"));
        if (!uid.matches("\\d+")) return null;
        Map<String, String> h = Mime.headers(Imap.bytes(m, "BODY[HEADER"));
        String[] from = Mime.address(h.getOrDefault("from", ""));
        String subject = Mime.words(h.getOrDefault("subject", "")).trim();
        String snippet =
                Mime.body(
                        h.get("content-type"),
                        h.get("content-transfer-encoding"),
                        Imap.bytes(m, "BODY[TEXT]"),
                        SNIPPET);
        boolean seen = false;
        boolean important = false;
        Object flags = m.get("FLAGS");
        if (flags instanceof List)
            for (Object f : (List<?>) flags) if ("\\SEEN".equalsIgnoreCase(String.valueOf(f))) seen = true;
        Object labels = m.get("X-GM-LABELS");
        if (labels instanceof List)
            for (Object l : (List<?>) labels)
                if ("\\IMPORTANT".equalsIgnoreCase(String.valueOf(l))) important = true;
        return new JSONObject()
                .put("id", account.optString("id") + ":" + validity + ":" + uid)
                .put("account", account.optString("id"))
                .put("provider", account.optString("label"))
                .put("email", account.optString("email"))
                .put("space", space(account.optString("space", "Perso")))
                .put("from", from[0])
                .put("address", from[1])
                .put("subject", subject.isEmpty() ? "(Sans objet)" : subject)
                .put("date", date(Imap.string(m.get("INTERNALDATE")), h.get("date")))
                .put("snippet", snippet)
                .put("seen", seen)
                .put("important", important);
    }

    static long date(String internal, String header) {
        String[][] attempts = {
            {internal, "d-MMM-yyyy HH:mm:ss Z"},
            {header, "EEE, d MMM yyyy HH:mm:ss Z"},
            {header, "d MMM yyyy HH:mm:ss Z"},
        };
        for (String[] t : attempts) {
            if (t[0] == null || t[0].trim().isEmpty()) continue;
            try {
                String v = t[0].trim().replaceAll("\\s*\\(.*\\)$", "");
                return new SimpleDateFormat(t[1], Locale.US).parse(v).getTime();
            } catch (ParseException ignored) {
            }
        }
        return System.currentTimeMillis();
    }

    // ---- Stockage local des messages relevés ----------------------------------------------

    static synchronized JSONObject store(Context c) {
        File f = new File(c.getFilesDir(), STORE);
        try {
            if (f.exists())
                return new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
        try {
            return new JSONObject().put("seq", 0).put("messages", new JSONArray());
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    static synchronized void saveStore(Context c, JSONObject store) {
        File f = new File(c.getFilesDir(), STORE);
        File tmp = new File(c.getFilesDir(), STORE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(store.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (IOException e) {
            return;
        }
        tmp.renameTo(f);
    }

    static void append(JSONObject store, JSONObject message) throws JSONException {
        long seq = store.optLong("seq") + 1;
        store.put("seq", seq);
        message.put("seq", seq);
        JSONArray all = store.optJSONArray("messages");
        if (all == null) all = new JSONArray();
        all.put(message);
        if (all.length() > KEEP) {
            JSONArray kept = new JSONArray();
            for (int i = all.length() - KEEP; i < all.length(); i++) kept.put(all.get(i));
            all = kept;
        }
        store.put("messages", all);
    }

    /** Messages relevés après le numéro since (la page retient le dernier reçu). */
    static String since(Context c, long since) {
        JSONObject store = store(c);
        JSONArray all = store.optJSONArray("messages");
        JSONArray out = new JSONArray();
        // Numéro venu d'un autre téléphone (sauvegarde restaurée) : tout renvoyer.
        if (since > store.optLong("seq")) since = 0;
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject m = all.optJSONObject(i);
            if (m != null && m.optLong("seq") > since) out.put(m);
        }
        return out.toString();
    }

    /** Ligne du briefing : mails non lus relevés depuis la dernière ouverture de Yellow. */
    static String briefingLine(Context c, long since) {
        JSONArray all = store(c).optJSONArray("messages");
        List<String> senders = new ArrayList<>();
        int count = 0;
        for (int i = all == null ? -1 : all.length() - 1; i >= 0; i--) {
            JSONObject m = all.optJSONObject(i);
            if (m == null || m.optLong("seq") <= since) break;
            if (m.optBoolean("seen")) continue;
            count++;
            if (senders.size() < 3 && !senders.contains(m.optString("from")))
                senders.add(m.optString("from"));
        }
        if (count == 0) return "";
        return "✉ " + count + (count > 1 ? " nouveaux mails" : " nouveau mail") + " · " + String.join(", ", senders);
    }

    /** Erreur de relève en message compréhensible. */
    static String explain(Exception e, String provider) {
        if (e instanceof BadLogin) {
            if ("gmail".equals(provider))
                return "Identifiants refusés : utilise un mot de passe d’application Google";
            if ("yahoo".equals(provider) || "icloud".equals(provider))
                return "Identifiants refusés : utilise un mot de passe d’application";
            if ("outlook".equals(provider)) return "Accès refusé : reconnecte ton compte Outlook";
            return "Identifiants refusés : vérifie l’adresse et le mot de passe";
        }
        if (e instanceof OAuth.Expired) return "Reconnecte ton compte Outlook";
        if (e instanceof UnknownHostException) return "Serveur introuvable : vérifie la connexion";
        if (e instanceof SocketTimeoutException) return "Le serveur ne répond pas";
        if (e instanceof SSLException) return "Connexion sécurisée refusée par ce serveur";
        if (e instanceof Imap.Refused) {
            String m = String.valueOf(e.getMessage());
            return "Refus du serveur : " + (m.length() > 120 ? m.substring(0, 120) + "…" : m);
        }
        if (e instanceof IOException) return "Connexion interrompue";
        return "Relève impossible";
    }
}
