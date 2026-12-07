package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/**
 * Bilans MT5 automatiques : l'Expert Advisor YellowBrief publie un bilan chiffré sur un sujet
 * ntfy.sh propre au jumelage ; l'application le relève et le déchiffre. Rien n'est envoyé depuis
 * le téléphone et aucun identifiant MT5 n'est demandé.
 */
final class Relay {
    private Relay() {}

    static final String SERVER = "https://ntfy.sh/";
    static final String PREFS = "relay";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static byte[] secret(Context c) {
        return RelayCrypto.parse(Secrets.get(c, "relay"));
    }

    static boolean paired(Context c) {
        return Secrets.has(c, "relay");
    }

    /** Code de jumelage à recopier dans l'Expert Advisor (créé au premier appel). */
    static synchronized String code(Context c) throws Exception {
        byte[] s = secret(c);
        if (s == null) {
            s = new byte[RelayCrypto.SECRET_BYTES];
            new SecureRandom().nextBytes(s);
            Secrets.put(c, "relay", RelayCrypto.code(s));
            prefs(c).edit().clear().commit();
        }
        return RelayCrypto.code(s);
    }

    /** Nouveau code : l'ancien Expert Advisor ne pourra plus rien transmettre. */
    static synchronized void reset(Context c) {
        Secrets.remove(c, "relay");
        prefs(c).edit().clear().commit();
    }

    /** Dernier bilan reçu (JSON de l'Expert Advisor + "received"), ou null. */
    static String last(Context c) {
        return prefs(c).getString("report", null);
    }

    /** Relève les messages du relais ; true si un bilan plus récent a été reçu. */
    static boolean poll(Context c) throws Exception {
        try {
            return fetch(c);
        } catch (Exception e) {
            prefs(c).edit()
                    .putLong("checked", System.currentTimeMillis())
                    .putString(
                            "error",
                            e instanceof java.io.IOException
                                    ? "Relais ntfy.sh injoignable"
                                    : e.getMessage() == null ? "Relève impossible" : e.getMessage())
                    .commit();
            throw e;
        }
    }

    private static synchronized boolean fetch(Context c) throws Exception {
        byte[] secret = secret(c);
        if (secret == null) return false;
        SharedPreferences p = prefs(c);
        String since = p.getString("since", "12h");
        if (!since.matches("[A-Za-z0-9]{1,32}")) since = "12h";
        URL url = new URL(SERVER + RelayCrypto.topic(secret) + "/json?poll=1&since=" + since);
        HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(false);
        int code = conn.getResponseCode();
        if (code != 200) throw new Exception("Relais indisponible (" + code + ")");
        JSONObject best = null;
        String lastId = null;
        // Un bilan daté dans le futur (horloge du VPS déréglée) ne doit pas bloquer les suivants.
        long newest = Math.min(p.getLong("time", 0), System.currentTimeMillis() + 3600000L);
        try (BufferedReader in =
                new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lines = 0;
            while ((line = in.readLine()) != null && lines++ < 500) {
                JSONObject event;
                try {
                    event = new JSONObject(line);
                } catch (Exception e) {
                    continue;
                }
                if (!"message".equals(event.optString("event"))) continue;
                lastId = event.optString("id", lastId);
                String plain = RelayCrypto.open(secret, event.optString("message"));
                if (plain == null) continue;
                JSONObject report;
                try {
                    report = new JSONObject(plain);
                } catch (Exception e) {
                    continue;
                }
                long t = report.optLong("t") * 1000L;
                // Un bilan rejoué (plus ancien que le dernier connu) est ignoré.
                if (report.optInt("v") != 2 || t <= newest) continue;
                newest = t;
                best = report;
            }
        }
        SharedPreferences.Editor edit = p.edit();
        if (lastId != null && lastId.matches("[A-Za-z0-9]{1,32}")) edit.putString("since", lastId);
        edit.putLong("checked", System.currentTimeMillis()).putString("error", "");
        if (best != null) {
            best.put("received", System.currentTimeMillis());
            edit.putString("report", best.toString()).putLong("time", newest);
        }
        edit.commit();
        return best != null;
    }

    /** Ligne du briefing à partir du dernier bilan (moins de 36 heures). */
    static String briefingLine(Context c) {
        String last = last(c);
        if (last == null) return "";
        try {
            JSONObject r = new JSONObject(last);
            if (System.currentTimeMillis() - r.optLong("t") * 1000L > 36 * 3600 * 1000L) return "";
            String cur = " " + r.optString("cur");
            return String.format(
                    java.util.Locale.FRANCE,
                    "MT5 · Solde %,.2f%s · Jour %+,.2f · Latent %+,.2f · %d position(s)",
                    r.optDouble("bal"),
                    cur,
                    r.optDouble("day"),
                    r.optDouble("open"),
                    r.optInt("pos"));
        } catch (Exception e) {
            return "";
        }
    }

    static long checked(Context c) {
        return prefs(c).getLong("checked", 0);
    }

    /** Erreur de la dernière relève ("" si elle a réussi). */
    static String error(Context c) {
        return prefs(c).getString("error", "");
    }
}
