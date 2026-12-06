package fr.jour.assistant;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Réveil Yellow et actualités : réglage (préférences « wake »), programmation par
 * AlarmManager.setAlarmClock (sonne même téléphone en veille, affiché comme prochaine alarme),
 * recherche d'émissions et relève du dernier épisode. La sonnerie et la lecture sont dans
 * {@link Player}, l'écran du réveil dans {@link Ring}.
 */
final class Radio {
    static final String PREFS = "wake";
    static final int SNOOZE_MINUTES = 9;
    static final int MAX_FEED = 6 * 1024 * 1024;
    /** Actualités par défaut : le journal d'Europe 1 (flux du podcast). */
    static final String DEFAULT_FEED =
            "https://feeds.audiomeans.fr/feed/44f6a116-20a6-44c4-98c4-b3e1bdd46dce.xml";
    static final String DEFAULT_NAME = "Journal d’Europe 1";
    private static final int CODE_RING = 7100, CODE_SNOOZE = 7101, CODE_SHOW = 7102;

    private Radio() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, 0);
    }

    static int[] days(SharedPreferences p) {
        String raw = p.getString("days", "");
        if (raw.isEmpty()) return new int[0];
        String[] parts = raw.split(",");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i]);
        return out;
    }

    /** Actualités choisies (réveil Yellow et routine Samsung), sinon le journal d'Europe 1. */
    static String feed(Context c) {
        String f = prefs(c).getString("feed", "");
        return f.isEmpty() ? DEFAULT_FEED : f;
    }

    static String feedName(Context c) {
        SharedPreferences p = prefs(c);
        if (p.getString("feed", "").isEmpty()) return DEFAULT_NAME;
        String n = p.getString("feedName", "");
        return n.isEmpty() ? "Actualités" : n;
    }

    /** Choisit les actualités (adresse vide : retour au journal d'Europe 1) ; "" ou une erreur. */
    static String source(Context c, String feed, String name) {
        String f = feed == null ? "" : feed.trim();
        if (!f.isEmpty() && !News.webLink(f)) return "Adresse des actualités invalide";
        prefs(c).edit()
                .putString("feed", f)
                .putString("feedName", f.isEmpty() || name == null ? "" : name.trim())
                .commit();
        return "";
    }

    /** Réglage pour la page : {on, hour, minute, days, news, feed, feedName, custom, next, snooze}. */
    static JSONObject json(Context c) throws JSONException {
        SharedPreferences p = prefs(c);
        JSONArray d = new JSONArray();
        for (int day : days(p)) d.put(day);
        JSONObject o =
                new JSONObject()
                        .put("on", p.getBoolean("on", false))
                        .put("days", d)
                        .put("news", p.getBoolean("news", false))
                        .put("feed", feed(c))
                        .put("feedName", feedName(c))
                        .put("custom", !p.getString("feed", "").isEmpty())
                        .put("next", p.getLong("next", 0))
                        .put("snooze", p.getLong("snooze", 0));
        if (p.contains("hour")) o.put("hour", p.getInt("hour", 7)).put("minute", p.getInt("minute", 0));
        return o;
    }

    /** Enregistre le réglage envoyé par la page et programme le réveil ; renvoie "" ou une erreur. */
    static String set(Context c, JSONObject o) {
        int hour = o.optInt("hour", -1), minute = o.optInt("minute", -1);
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return "Heure invalide";
        StringBuilder days = new StringBuilder();
        JSONArray d = o.optJSONArray("days");
        boolean[] seen = new boolean[8];
        for (int i = 0; d != null && i < d.length(); i++) {
            int day = d.optInt(i);
            if (day < 1 || day > 7) return "Jours invalides";
            if (seen[day]) continue;
            seen[day] = true;
            if (days.length() > 0) days.append(',');
            days.append(day);
        }
        boolean news = o.optBoolean("news", false);
        prefs(c).edit()
                .putBoolean("on", o.optBoolean("on", true))
                .putInt("hour", hour)
                .putInt("minute", minute)
                .putString("days", days.toString())
                .putBoolean("news", news)
                .commit();
        schedule(c);
        return "";
    }

    /** Supprime le réveil Yellow ; les actualités choisies restent (routine Samsung). */
    static void remove(Context c) {
        SharedPreferences p = prefs(c);
        String feed = p.getString("feed", ""), name = p.getString("feedName", "");
        p.edit().clear().putString("feed", feed).putString("feedName", name).commit();
        schedule(c);
    }

    static PendingIntent ring(Context c, int code, boolean snooze) {
        Intent i = new Intent(c, Player.class).setAction(Player.RING).putExtra("snooze", snooze);
        return PendingIntent.getForegroundService(
                c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Ouvre la page Réveil de Yellow (toucher l'alarme dans la barre d'état). */
    static PendingIntent show(Context c) {
        Intent i =
                new Intent(c, Main.class)
                        .putExtra("quick", "wake")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                c, CODE_SHOW, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static boolean exactAllowed(Context c) {
        AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return android.os.Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms();
    }

    /** Programme le prochain réveil (et la répétition en cours), ou les annule. */
    static void schedule(Context c) {
        SharedPreferences p = prefs(c);
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent main = ring(c, CODE_RING, false);
        alarms.cancel(main);
        long when = 0, now = System.currentTimeMillis();
        if (p.getBoolean("on", false) && p.contains("hour"))
            when = News.nextWake(now, p.getInt("hour", 7), p.getInt("minute", 0), days(p));
        p.edit().putLong("next", when).commit();
        try {
            if (when > 0) alarms.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show(c)), main);
            long snooze = p.getLong("snooze", 0);
            if (snooze > now)
                alarms.setAlarmClock(
                        new AlarmManager.AlarmClockInfo(snooze, show(c)), ring(c, CODE_SNOOZE, true));
        } catch (SecurityException e) {
            // réveils exacts refusés dans les réglages : la page le signale
            p.edit().putLong("next", 0).commit();
        }
    }

    /** Après la sonnerie : un réveil unique se désactive, un réveil répété passe au suivant. */
    static void rang(Context c, boolean snooze) {
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor e = p.edit().remove("snooze");
        if (!snooze && p.getString("days", "").isEmpty()) e.putBoolean("on", false);
        e.commit();
        schedule(c);
    }

    static long snooze(Context c) {
        long when = System.currentTimeMillis() + SNOOZE_MINUTES * 60000L;
        prefs(c).edit().putLong("snooze", when).commit();
        schedule(c);
        return when;
    }

    static void cancelSnooze(Context c) {
        prefs(c).edit().remove("snooze").commit();
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(ring(c, CODE_SNOOZE, true));
    }

    // ---- Relève ------------------------------------------------------------------------------

    /** Réponse : type de contenu, puis corps (vide pour un flux audio, qui n'est pas lu ici). */
    static String[] fetch(String url) throws IOException {
        String current = url;
        for (int hop = 0; hop < 6; hop++) {
            if (!News.webLink(current)) throw new IOException("Adresse invalide");
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "YellowAssistant");
            try {
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    String next = conn.getHeaderField("Location");
                    if (next == null) throw new IOException("Redirection sans adresse");
                    current = new URL(new URL(current), next).toString();
                    continue;
                }
                if (code != 200) throw new IOException("Actualités indisponibles (" + code + ")");
                String type = conn.getContentType();
                if (News.audioType(type)) return new String[] {type, "", current};
                try (InputStream in = conn.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        if (out.size() > MAX_FEED) throw new IOException("Flux trop volumineux");
                    }
                    return new String[] {
                        type == null ? "" : type,
                        new String(out.toByteArray(), StandardCharsets.UTF_8),
                        current
                    };
                }
            } finally {
                conn.disconnect();
            }
        }
        throw new IOException("Trop de redirections");
    }

    /** Émissions trouvées dans l'annuaire Apple Podcasts : [{name, author, feed}]. */
    static String search(String term) throws IOException, JSONException {
        if (term == null || term.trim().length() < 2)
            throw new IllegalArgumentException("Indique au moins deux lettres");
        JSONArray found = new JSONObject(fetch(News.searchUrl(term))[1]).optJSONArray("results");
        JSONArray out = new JSONArray();
        for (int i = 0; found != null && i < found.length(); i++) {
            JSONObject r = found.optJSONObject(i);
            String feed = r == null ? "" : r.optString("feedUrl", "");
            if (!News.webLink(feed)) continue;
            out.put(
                    new JSONObject()
                            .put("name", r.optString("collectionName", "Émission"))
                            .put("author", r.optString("artistName", ""))
                            .put("feed", feed));
        }
        return out.toString();
    }

    /** Adresse à relever : un lien Apple Podcasts devient le flux de l'émission. */
    static String feedOf(String url) throws IOException, JSONException {
        String id = News.appleId(url);
        if (id.isEmpty()) return url.trim();
        JSONArray r = new JSONObject(fetch(News.lookupUrl(id))[1]).optJSONArray("results");
        String feed = r == null || r.length() == 0 ? "" : r.optJSONObject(0).optString("feedUrl", "");
        if (!News.webLink(feed)) throw new IOException("Émission introuvable dans Apple Podcasts");
        return feed;
    }

    /** Dernier épisode du flux (ou le flux direct lui-même). */
    static News.Episode latest(String url) throws IOException, JSONException {
        String feed = feedOf(url);
        String[] got = fetch(feed);
        if (News.audioType(got[0])) return new News.Episode(got[2], "En direct", "", 0);
        News.Episode e = News.latest(got[1]);
        if (e == null)
            throw new IOException(
                    "Ce lien n’est pas un flux de podcast : cherche l’émission par son nom");
        return e;
    }

    /** Vérifie une source pour la page : {feed, name, episode, date, live} ou {error}. */
    static String check(String url) {
        try {
            if (!News.webLink(url)) throw new IOException("Colle un lien qui commence par https://");
            String feed = feedOf(url);
            News.Episode e = latest(feed);
            return new JSONObject()
                    .put("feed", feed)
                    .put("name", e.show)
                    .put("episode", e.title)
                    .put("date", e.date)
                    .put("live", e.show.isEmpty() && e.date == 0)
                    .toString();
        } catch (IOException e) {
            return error(message(e));
        } catch (Exception e) {
            return error("Lecture impossible : vérifie la connexion");
        }
    }

    /** Message lisible : les nôtres tels quels, ceux du réseau (hôte inconnu, délai…) résumés. */
    static String message(IOException e) {
        return e.getClass() == IOException.class && e.getMessage() != null
                ? e.getMessage()
                : "Connexion impossible : vérifie le réseau";
    }

    static String error(String message) {
        try {
            return new JSONObject().put("error", message).toString();
        } catch (JSONException e) {
            return "{}";
        }
    }
}
