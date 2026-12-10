package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Scores Samsung Health du matin (sommeil, énergie, recopiés à la main depuis Samsung Health)
 * envoyés au Sheet TurboTracker par un petit script Apps Script autonome ({@code
 * assets/turbo-scores.gs}, écrit par Yellow avec l'identifiant du Sheet et le jeton du téléphone)
 * : il ne remplit que les colonnes score_sommeil_samsung et score_sante_samsung de la ligne du
 * jour (règles pures dans {@link TurboRules}). Préférences « turbo » : url (application Web), sheet (identifiant du Sheet), name (titre),
 * pending ({date: [sommeil, énergie]}, envoyés dès que possible), sent (dernier envoi : date, at),
 * error ; jeton dans {@link Secrets}.
 */
final class Turbo {
    static final String PREFS = "turbo", TOKEN = "turbo_token";
    /** Scores en attente gardés au plus 14 jours. */
    static final int KEEP_DAYS = 14;

    private Turbo() {}

    // ---- Réglages ------------------------------------------------------------------------------

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean configured(Context c) {
        return !prefs(c).getString("url", "").isEmpty() && Secrets.has(c, TOKEN);
    }

    /** Jeton de ce téléphone, créé au premier script copié (il reste après « Retirer »). */
    static synchronized String token(Context c) throws Exception {
        String t = Secrets.get(c, TOKEN);
        if (t != null && !t.isEmpty()) return t;
        byte[] b = new byte[24];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 0xff));
        Secrets.put(c, TOKEN, s.toString());
        return s.toString();
    }

    /** Script Apps Script pour le Sheet sheet (identifiant), "" si impossible. */
    static String script(Context c, String sheet) {
        if (TurboRules.sheetId(sheet).isEmpty()) return "";
        try (InputStream in = c.getAssets().open("turbo-scores.gs")) {
            String template = new String(read(in, 64 * 1024), StandardCharsets.UTF_8);
            return TurboRules.fill(template, TurboRules.sheetId(sheet), token(c));
        } catch (Exception e) {
            return "";
        }
    }

    /** État pour la page : {configured, name, pending: [dates], sent: {date, at}, error}. */
    static String json(Context c) {
        SharedPreferences p = prefs(c);
        try {
            JSONObject pending = pending(p);
            JSONArray dates = new JSONArray();
            for (Iterator<String> it = pending.keys(); it.hasNext(); ) dates.put(it.next());
            return new JSONObject()
                    .put("configured", configured(c))
                    .put("name", p.getString("name", ""))
                    .put("pending", dates)
                    .put("sent", new JSONObject(p.getString("sent", "{}")))
                    .put("error", p.getString("error", ""))
                    .toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    /** Relie l'application Web (vérifiée par un « ping »), puis envoie les scores en attente. */
    static String connect(Context c, String url, String sheet) {
        String u = url == null ? "" : url.trim();
        if (!TurboRules.execUrl(u))
            return "Adresse invalide : copie l’URL de l’application Web, qui finit par /exec";
        if (TurboRules.sheetId(sheet).isEmpty()) return "Lien du Sheet invalide";
        String token;
        try {
            token = token(c);
        } catch (Exception e) {
            return "Jeton indisponible sur ce téléphone";
        }
        JSONObject r;
        try {
            r = post(u, new JSONObject().put("token", token).put("type", "ping"));
        } catch (IOException | JSONException e) {
            return "Application Web injoignable : vérifie l’adresse, le déploiement (accès : Tout le monde) et le réseau";
        }
        if (r == null)
            return "Réponse inattendue : dans le déploiement, choisis Exécuter en tant que Moi et Qui a accès : Tout le monde";
        if (!r.optBoolean("ok")) return TurboRules.message(r.optString("error"));
        prefs(c).edit()
                .putString("url", u)
                .putString("sheet", TurboRules.sheetId(sheet))
                .putString("name", r.optString("sheet", ""))
                .remove("error")
                .commit();
        send(c);
        return "";
    }

    static void remove(Context c) {
        prefs(c).edit().clear().commit();
    }

    private static JSONObject pending(SharedPreferences p) {
        try {
            return new JSONObject(p.getString("pending", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /**
     * Met en attente les scores du jour date (texte, "" si non renseigné) puis les envoie si le
     * Sheet est relié ; renvoie "" ou l'erreur d'envoi.
     */
    static synchronized String queue(Context c, String date, String sleep, String energy) {
        if (!TurboRules.day(date) || !TurboRules.score(sleep) || !TurboRules.score(energy))
            return "Scores de 0 à 100";
        if (sleep.isEmpty() && energy.isEmpty()) return "Saisis au moins un score";
        SharedPreferences p = prefs(c);
        JSONObject pending = pending(p);
        try {
            pending.put(date, new JSONArray().put(sleep).put(energy));
            // 14 journées en attente au plus : les plus anciennes sont abandonnées.
            List<String> dates = new ArrayList<>();
            for (Iterator<String> it = pending.keys(); it.hasNext(); ) dates.add(it.next());
            Collections.sort(dates);
            for (int i = 0; i < dates.size() - KEEP_DAYS; i++) pending.remove(dates.get(i));
        } catch (JSONException e) {
            return "Scores invalides";
        }
        p.edit().putString("pending", pending.toString()).commit();
        return configured(c) ? send(c) : "";
    }

    /** Envoie les scores en attente (aussi lors de la relève de fond) ; "" ou une erreur. */
    static synchronized String send(Context c) {
        SharedPreferences p = prefs(c);
        String url = p.getString("url", "");
        JSONObject pending = pending(p);
        if (url.isEmpty() || pending.length() == 0) return "";
        String token = Secrets.get(c, TOKEN);
        if (token == null) return "Jeton absent : relie de nouveau le Sheet TurboTracker";
        List<String> dates = new ArrayList<>();
        for (Iterator<String> it = pending.keys(); it.hasNext(); ) dates.add(it.next());
        Collections.sort(dates);
        String error = "";
        for (String date : dates) {
            JSONArray v = pending.optJSONArray(date);
            if (v == null) continue;
            try {
                JSONObject body =
                        new JSONObject().put("token", token).put("type", "samsung_scores").put("date", date);
                if (!v.optString(0).isEmpty()) body.put("sleep", Integer.parseInt(v.optString(0)));
                if (!v.optString(1).isEmpty()) body.put("energy", Integer.parseInt(v.optString(1)));
                JSONObject r = post(url, body);
                if (r == null) error = "Réponse inattendue de l’application Web";
                else if (!r.optBoolean("ok")) error = TurboRules.message(r.optString("error"));
                else {
                    pending.remove(date);
                    p.edit()
                            .putString("pending", pending.toString())
                            .putString(
                                    "sent",
                                    new JSONObject()
                                            .put("date", date)
                                            .put("at", System.currentTimeMillis())
                                            .toString())
                            .remove("error")
                            .commit();
                    continue;
                }
            } catch (IOException e) {
                error = "Envoi impossible : pas de réseau, nouvel essai plus tard";
            } catch (JSONException | NumberFormatException e) {
                pending.remove(date);
                p.edit().putString("pending", pending.toString()).commit();
                continue;
            }
            break;
        }
        if (!error.isEmpty()) p.edit().putString("error", error).commit();
        return error;
    }

    // ---- HTTP ----------------------------------------------------------------------------------

    private static byte[] read(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > max) throw new IOException("Réponse trop longue");
        }
        return out.toByteArray();
    }

    /**
     * POST JSON vers l'application Web ; Apps Script répond par une redirection vers la réponse,
     * relue en GET. Renvoie le JSON, null si la réponse n'en est pas (page de connexion Google).
     */
    static JSONObject post(String url, JSONObject body) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        String location = null;
        byte[] answer = null;
        try {
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code >= 300 && code < 400) location = conn.getHeaderField("Location");
            else if (code == 200) {
                try (InputStream in = conn.getInputStream()) {
                    answer = read(in, 64 * 1024);
                }
            } else throw new IOException("HTTP " + code);
        } finally {
            conn.disconnect();
        }
        if (location != null) {
            URL next = new URL(new URL(url), location);
            if (!"https".equals(next.getProtocol())) throw new IOException("Redirection non sécurisée");
            HttpURLConnection get = (HttpURLConnection) next.openConnection();
            get.setConnectTimeout(15000);
            get.setReadTimeout(30000);
            try {
                if (get.getResponseCode() != 200) throw new IOException("HTTP " + get.getResponseCode());
                try (InputStream in = get.getInputStream()) {
                    answer = read(in, 64 * 1024);
                }
            } finally {
                get.disconnect();
            }
        }
        if (answer == null) return null;
        try {
            return new JSONObject(new String(answer, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            return null;
        }
    }
}
