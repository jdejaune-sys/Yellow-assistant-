package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Bilan MT5 lu dans le tableau de bord ClaudeV10 (application Flask du VPS, joignable par
 * Tailscale) : même adresse et même mot de passe que l'application Tableau V10. Lecture seule de
 * la page « Trades » ; rien n'est modifié sur le VPS.
 */
final class V10 {
    private V10() {}

    static final String PREFS = "v10";
    static final int MAX_PAGE = 2 * 1024 * 1024;

    /** Mot de passe refusé par le tableau. */
    static final class BadPassword extends Exception {
        BadPassword() {
            super("Mot de passe du tableau refusé");
        }
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Une relève à la fois. Verrou avec attente bornée plutôt que synchronized : une relève restée
     * bloquée (réseau, Tailscale qui se reconnecte) ne fige plus les suivantes sans le dire.
     */
    private static final ReentrantLock LOCK = new ReentrantLock();
    private static final long WAIT_MS = 30000;
    static final String BUSY = "Relève précédente du tableau sans réponse : vérifie Tailscale";

    private static boolean acquire() {
        try {
            return LOCK.tryLock(WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    static boolean configured(Context c) {
        return prefs(c).contains("address") && Secrets.has(c, "v10");
    }

    /**
     * Adresse normalisée « schéma://hôte[:port] ». Le http (sans chiffrement TLS) n'est accepté que
     * vers Tailscale (100.64.0.0/10, *.ts.net, chiffré par WireGuard) ou le réseau local.
     */
    static String normalize(String address) {
        String a = address == null ? "" : address.trim();
        if (a.isEmpty()) throw new IllegalArgumentException("Indique l’adresse du tableau");
        if (!a.matches("(?i)https?://.*")) a = "http://" + a;
        URL u;
        try {
            u = new URL(a);
        } catch (IOException e) {
            throw new IllegalArgumentException("Adresse du tableau invalide");
        }
        String host = u.getHost().toLowerCase(Locale.ROOT);
        String scheme = u.getProtocol().toLowerCase(Locale.ROOT);
        if (host.isEmpty() || !host.matches("[a-z0-9.-]+")) throw new IllegalArgumentException("Adresse du tableau invalide");
        if ("http".equals(scheme) && !privateHost(host))
            throw new IllegalArgumentException(
                    "En http, seule une adresse Tailscale (100.x.y.z) ou du réseau local est acceptée");
        return scheme + "://" + host + (u.getPort() > 0 ? ":" + u.getPort() : "");
    }

    static boolean privateHost(String host) {
        if (host.endsWith(".ts.net")) return true;
        Matcher m = Pattern.compile("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})").matcher(host);
        if (!m.matches()) return false;
        int a = Integer.parseInt(m.group(1));
        int b = Integer.parseInt(m.group(2));
        return (a == 100 && b >= 64 && b <= 127) || a == 10 || (a == 172 && b >= 16 && b <= 31) || (a == 192 && b == 168);
    }

    /** Vérifie l'adresse et le mot de passe puis les enregistre. Renvoie "" ou une erreur lisible. */
    static String connect(Context c, String address, String password) {
        if (!acquire()) return BUSY;
        try {
            String base = normalize(address);
            if (password == null || password.isEmpty()) return "Indique le mot de passe du tableau";
            String cookie = login(base, password);
            String[] page = fetch(base, cookie);
            if (page == null) return "Le tableau a refusé la session";
            Map<String, Object> report = parse(page[0]);
            if (report == null) return "Page du tableau non reconnue : est-ce bien le tableau ClaudeV10 ?";
            Secrets.put(c, "v10", password);
            Secrets.put(c, "v10c", page[1] != null ? page[1] : cookie);
            store(c, base, report);
            pollReal(c, base, page[1] != null ? page[1] : cookie);
            return "";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (Exception e) {
            return explain(e);
        } finally {
            LOCK.unlock();
        }
    }

    static void remove(Context c) {
        boolean locked = acquire();
        try {
            Secrets.remove(c, "v10");
            Secrets.remove(c, "v10c");
            prefs(c).edit().clear().commit();
        } finally {
            if (locked) LOCK.unlock();
        }
    }

    /** Relève le bilan ; l'erreur éventuelle est gardée pour la page Comptes. */
    static boolean poll(Context c) {
        if (!configured(c)) return false;
        SharedPreferences p = prefs(c);
        if (!acquire()) {
            p.edit().putString("error", BUSY).putLong("checked", System.currentTimeMillis()).commit();
            return false;
        }
        try {
            return pollLocked(c, p);
        } finally {
            LOCK.unlock();
        }
    }

    private static boolean pollLocked(Context c, SharedPreferences p) {
        String base = p.getString("address", "");
        try {
            String cookie = Secrets.get(c, "v10c");
            String[] page = cookie == null ? null : fetch(base, cookie);
            if (page == null) {
                String password = Secrets.get(c, "v10");
                if (password == null) throw new BadPassword();
                cookie = login(base, password);
                page = fetch(base, cookie);
                if (page == null) throw new Exception("Le tableau a refusé la session");
            }
            if (page[1] != null) cookie = page[1];
            Secrets.put(c, "v10c", cookie);
            // Compte réel d'abord (le widget l'affiche en priorité), même session.
            boolean real = pollReal(c, base, cookie);
            Map<String, Object> report = parse(page[0]);
            if (report == null) {
                p.edit()
                        .putString("error", "Page du tableau non reconnue")
                        .putLong("checked", System.currentTimeMillis())
                        .commit();
                return real;
            }
            store(c, base, report);
            return true;
        } catch (Exception e) {
            p.edit().putString("error", explain(e)).putLong("checked", System.currentTimeMillis()).commit();
            return false;
        }
    }

    /**
     * Compte réel : bloc « compte » de /reel.json ({@link RealRules}), sinon le solde de fin des
     * trades clos, gardé sous « real ». Page absente (404) ou illisible : erreur affichée sur la
     * carte MT5 (realError) et le widget montre le bilan de la page « Trades ». true si un bilan du
     * compte réel a été lu.
     */
    static boolean pollReal(Context c, String base, String cookie) {
        SharedPreferences p = prefs(c);
        try {
            String body = fetchReal(base, cookie);
            if (body == null) {
                p.edit()
                        .remove("real")
                        .putString("realError", "Compte réel : /reel.json introuvable sur le tableau (" + base + ")")
                        .commit();
                return false;
            }
            Map<String, Object> account =
                    RealRules.account(body, System.currentTimeMillis() / 1000);
            if (account == null) {
                p.edit()
                        .remove("real")
                        .putString(
                                "realError",
                                "Compte réel : ni bloc « compte » ni solde de fin (depuis_debut) dans /reel.json")
                        .commit();
                return false;
            }
            p.edit()
                    .putString("real", new JSONObject(account).toString())
                    .remove("realError")
                    .commit();
            return true;
        } catch (Exception e) {
            p.edit().putString("realError", "Compte réel : " + explain(e)).commit();
            return false;
        }
    }

    /** Bilan du compte réel (JSON), null s'il n'y en a pas. */
    static String real(Context c) {
        return prefs(c).getString("real", null);
    }

    static void store(Context c, String base, Map<String, Object> parsed) throws JSONException {
        long now = System.currentTimeMillis();
        JSONObject report = new JSONObject(parsed);
        report.put("t", now / 1000).put("src", "v10").put("v", 2);
        prefs(c).edit()
                .putString("address", base)
                .putString("report", report.toString())
                .putString("error", "")
                .putLong("checked", now)
                .commit();
    }

    static String last(Context c) {
        return prefs(c).getString("report", null);
    }

    static JSONObject status(Context c) throws JSONException {
        SharedPreferences p = prefs(c);
        String report = last(c);
        return new JSONObject()
                .put("configured", configured(c))
                .put("address", p.getString("address", ""))
                .put("checked", p.getLong("checked", 0))
                .put("error", p.getString("error", ""))
                .put("report", report == null ? JSONObject.NULL : new JSONObject(report))
                .put("real", real(c) == null ? JSONObject.NULL : new JSONObject(real(c)))
                .put("realError", p.getString("realError", ""));
    }

    static String explain(Exception e) {
        if (e instanceof BadPassword) return e.getMessage();
        if (e instanceof UnknownHostException
                || e instanceof ConnectException
                || e instanceof NoRouteToHostException
                || e instanceof SocketTimeoutException)
            return "Tableau injoignable : vérifie que Tailscale est activé sur le téléphone";
        if (e instanceof IOException) return "Connexion au tableau interrompue";
        String m = e.getMessage();
        return m == null || m.isEmpty() ? "Lecture du tableau impossible" : m;
    }

    // ---- HTTP -------------------------------------------------------------------------------

    static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setInstanceFollowRedirects(false);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", "YellowAssistant");
        return conn;
    }

    /** Ouvre une session (case « Rester connecté » cochée) ; renvoie le cookie « session=… ». */
    static String login(String base, String password) throws Exception {
        HttpURLConnection conn = open(base + "/connexion");
        try {
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            byte[] body =
                    ("mot_de_passe=" + URLEncoder.encode(password, "UTF-8") + "&rester=1&suivant=%2Ftrades")
                            .getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body);
            }
            int code = conn.getResponseCode();
            if (code == 401) throw new BadPassword();
            if (code == 429) throw new Exception("Trop d’essais : le tableau bloque la connexion 5 minutes");
            if (code != 302 && code != 303) throw new Exception("Réponse inattendue du tableau (" + code + ")");
            String cookie = sessionCookie(conn.getHeaderFields());
            if (cookie == null) throw new Exception("Le tableau n’a pas ouvert de session");
            return cookie;
        } finally {
            conn.disconnect();
        }
    }

    /** Page « Trades » et cookie renouvelé (ou null), ou null si une connexion est nécessaire. */
    static String[] fetch(String base, String cookie) throws Exception {
        HttpURLConnection conn = open(base + "/trades");
        try {
            conn.setRequestProperty("Cookie", cookie);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 401) return null;
            if (code != 200) throw new Exception("Tableau indisponible (" + code + ")");
            String renewed = sessionCookie(conn.getHeaderFields());
            try (InputStream in = conn.getInputStream()) {
                return new String[] {read(in), renewed};
            }
        } finally {
            conn.disconnect();
        }
    }

    /** /reel.json (compte réel), ou null si le tableau ne la sert pas (404). */
    static String fetchReal(String base, String cookie) throws Exception {
        HttpURLConnection conn = open(base + "/reel.json");
        try {
            conn.setRequestProperty("Cookie", cookie);
            conn.setRequestProperty("Accept", "application/json");
            int code = conn.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new Exception("/reel.json indisponible (" + code + ")");
            try (InputStream in = conn.getInputStream()) {
                return read(in);
            }
        } finally {
            conn.disconnect();
        }
    }

    static String sessionCookie(Map<String, List<String>> headers) {
        for (Map.Entry<String, List<String>> h : headers.entrySet()) {
            if (h.getKey() == null || !"set-cookie".equalsIgnoreCase(h.getKey())) continue;
            for (String v : h.getValue()) {
                String pair = v.split(";", 2)[0].trim();
                if (pair.startsWith("session=") && pair.length() > 8) return pair;
            }
        }
        return null;
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > MAX_PAGE) throw new IOException("Page trop volumineuse");
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    // ---- Lecture de la page « Trades » ------------------------------------------------------

    private static final int F = Pattern.DOTALL;
    private static final Pattern DAY =
            Pattern.compile("<span class=\"h-lib\">Résultat net du jour</span>\\s*<span class=\"h-val[^\"]*\">([^<]*)</span>", F);
    private static final Pattern WEEK = Pattern.compile(
            "<span class=\"h-lib\">Résultat net de la semaine du ([0-9/]+)</span>\\s*<span class=\"h-val[^\"]*\">([^<]*)</span>", F);
    private static final Pattern LIVE = Pattern.compile(
            "<section class=\"carte en-direct[^\"]*\">.*?<span class=\"puce[^\"]*\">(\\d+) positions? · ([^<]*)</span>"
                    + ".*?<span class=\"h-val[^\"]*\">([^<]*)</span>.*?jour clos \\+ latent <b[^>]*>([^<]*)</b>",
            F);
    private static final Pattern AGE = Pattern.compile("heartbeat ([^<]*)</span>");
    private static final Pattern INFO =
            Pattern.compile("<p class=\"discret petit\">([0-9/]+ [0-9:]+) \\(heure serveur\\)(?: · ([^<·]*))?");
    private static final Pattern PAUSE = Pattern.compile("<p class=\"alerte\">Pause : ([^<]*)</p>");

    static String tile(String html, String label, boolean note) {
        Matcher m = Pattern.compile(
                        "<span class=\"t-lib\">" + Pattern.quote(label) + "</span><span class=\"t-val[^\"]*\">([^<]*)</span>"
                                + "(?:<span class=\"t-note\">([^<]*)</span>)?")
                .matcher(html);
        if (!m.find()) return null;
        String v = note ? m.group(2) : m.group(1);
        return v == null ? null : text(v);
    }

    static String text(String s) {
        return Mime.entities(s).replace(' ', ' ').replace(' ', ' ').trim();
    }

    /** Montant affiché (« +1 205 $ », « −42 $ », « 0,31 % ») en nombre, ou NaN. */
    static double number(String s) {
        if (s == null) return Double.NaN;
        boolean negative = s.contains("−") || s.contains("-");
        String digits = s.replaceAll("[^0-9,]", "").replace(',', '.');
        if (digits.isEmpty() || digits.equals(".")) return Double.NaN;
        try {
            double v = Double.parseDouble(digits);
            return negative ? -v : v;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    static void put(Map<String, Object> r, String key, double v) {
        if (!Double.isNaN(v)) r.put(key, v);
    }

    /** Tuile « montant du jour » dont la note est « semaine montant ». */
    static void weekTile(Map<String, Object> r, String html, String label, String day, String week) {
        String v = tile(html, label, false);
        if (v == null) return;
        put(r, day, number(v));
        String note = tile(html, label, true);
        if (note != null && note.startsWith("semaine ")) put(r, week, number(note.substring(8)));
    }

    /**
     * Bilan extrait de la page « Trades », ou null si ce n'est pas cette page. Une Map plutôt
     * qu'un JSONObject : les tests s'exécutent hors d'Android, sans org.json.
     */
    static Map<String, Object> parse(String html) {
        if (html == null || !html.contains("class=\"t-lib\"")) return null;
        Matcher day = DAY.matcher(html);
        if (!day.find()) return null;
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("cur", "$");
        r.put("dayText", text(day.group(1)));
        put(r, "day", number(day.group(1)));
        Matcher week = WEEK.matcher(html);
        if (week.find()) {
            r.put("weekFrom", week.group(1));
            r.put("weekText", text(week.group(2)));
            put(r, "week", number(week.group(2)));
        }
        Matcher live = LIVE.matcher(html);
        if (live.find()) {
            r.put("pos", Integer.parseInt(live.group(1)));
            r.put("openText", text(live.group(3)));
            r.put("dayLiveText", text(live.group(4)));
            put(r, "open", number(live.group(3)));
            put(r, "dayLive", number(live.group(4)));
        } else {
            r.put("open", 0);
        }
        String eq = tile(html, "Équité", false);
        if (eq != null) {
            r.put("eqText", eq);
            put(r, "eq", number(eq));
        }
        String eqNote = tile(html, "Équité", true);
        if (eqNote != null) {
            Matcher bal = Pattern.compile("solde ([^·]*)").matcher(eqNote);
            if (bal.find()) {
                r.put("balText", bal.group(1).trim());
                put(r, "bal", number(bal.group(1)));
            }
        }
        String gain = tile(html, "Gain du jour", false);
        if (gain != null) r.put("gainDay", gain);
        String gainNote = tile(html, "Gain du jour", true);
        if (gainNote != null && gainNote.startsWith("semaine ")) r.put("gainWeek", gainNote.substring(8).trim());
        String pos = tile(html, "Positions ouvertes", false);
        if (pos != null && !r.containsKey("pos")) {
            double n = number(pos);
            r.put("pos", Double.isNaN(n) ? 0 : (int) n);
        }
        String dd = tile(html, "Creux du jour", false);
        if (dd != null) r.put("dd", dd);
        Matcher age = AGE.matcher(html);
        if (age.find()) r.put("hbAge", text(age.group(1)));
        Matcher info = INFO.matcher(html);
        if (info.find()) {
            r.put("hbTime", info.group(1));
            if (info.group(2) != null) r.put("broker", text(info.group(2)));
        }
        Matcher pause = PAUSE.matcher(html);
        if (pause.find()) r.put("pause", text(pause.group(1)));
        // Compte entier (solde suivi par le tableau : solde − solde à minuit, heure serveur) et part
        // hors V10 : le panier. Tuile présente mais « — » : suivi commencé ou interrompu à minuit,
        // la note dit pourquoi (« solde suivi depuis 07/12 14:05 »).
        if (tile(html, "Compte du jour", false) != null) {
            r.put("acctTracked", true);
            String note = tile(html, "Compte du jour", true);
            if (note != null && !note.startsWith("semaine ")) r.put("acctNote", note);
        }
        weekTile(r, html, "Compte du jour", "acctDay", "acctWeek");
        weekTile(r, html, "Hors V10 du jour", "basketDay", "basketWeek");
        return r;
    }

    /** Ligne du briefing (bilan de moins de 36 heures). */
    /** Lignes MT5 du briefing : le compte réel d'abord, puis le bilan de la page « Trades ». */
    static String briefingLine(Context c) {
        String real = realBriefingLine(c), v10 = tradesBriefingLine(c, !real.isEmpty());
        return real.isEmpty() ? v10 : v10.isEmpty() ? real : real + "\n" + v10;
    }

    /** Compte réel (/reel.json) de moins de 36 h, "" sinon. */
    static String realBriefingLine(Context c) {
        String real = real(c);
        if (real == null) return "";
        try {
            JSONObject r = new JSONObject(real);
            if (System.currentTimeMillis() - r.optLong("t") * 1000L > 36 * 3600 * 1000L) return "";
            String cur = r.optString("cur", "$");
            return RealRules.briefing(
                    r.optDouble("bal", Double.NaN),
                    r.has("day") ? r.optDouble("day", Double.NaN) : Double.NaN,
                    r.has("week") ? r.optDouble("week", Double.NaN) : Double.NaN,
                    r.has("open") ? r.optDouble("open", Double.NaN) : Double.NaN,
                    r.has("pos") ? r.optInt("pos", -1) : -1,
                    cur,
                    r.optString("alert"));
        } catch (Exception e) {
            return "";
        }
    }

    /** Bilan de la page « Trades » (« Claude V10 · » quand le compte réel le précède). */
    static String tradesBriefingLine(Context c, boolean afterReal) {
        String last = last(c);
        if (last == null) return "";
        try {
            JSONObject r = new JSONObject(last);
            if (System.currentTimeMillis() - r.optLong("t") * 1000L > 36 * 3600 * 1000L) return "";
            StringBuilder s =
                    new StringBuilder(afterReal ? "Claude V10 · Jour " : "MT5 · Jour ").append(r.optString("dayText"));
            if (r.optDouble("open", 0) != 0) s.append(" · Latent ").append(r.optString("openText"));
            if (r.has("weekText")) s.append(" · Semaine ").append(r.optString("weekText"));
            int pos = r.optInt("pos");
            s.append(" · ").append(pos).append(pos > 1 ? " positions" : " position");
            if (r.has("pause")) s.append(" · Pause : ").append(r.optString("pause"));
            return s.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
