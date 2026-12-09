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
 * Réveils Yellow et actualités : réglages (préférences « wake » : liste « alarms » de réveils
 * {id, on, hour, minute, days, news, snoozeMin, label, skip}), programmation du plus proche par
 * AlarmManager.setAlarmClock (sonne même téléphone en veille, affiché comme prochaine alarme),
 * recherche d'émissions et relève du dernier épisode. La sonnerie et la lecture sont dans
 * {@link Player}, l'écran du réveil dans {@link Ring}.
 */
final class Radio {
    static final String PREFS = "wake";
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

    /** Jours de l'ancien réveil unique (« 2,3,4 »), lus une fois pour la migration. */
    private static JSONArray oldDays(SharedPreferences p) {
        JSONArray out = new JSONArray();
        for (String part : p.getString("days", "").split(","))
            if (part.matches("[1-7]")) out.put(Integer.parseInt(part));
        return out;
    }

    static int[] days(JSONObject a) {
        JSONArray d = a.optJSONArray("days");
        int[] out = new int[d == null ? 0 : d.length()];
        for (int i = 0; i < out.length; i++) out[i] = d.optInt(i);
        return out;
    }

    /** Réveils enregistrés ; l'ancien réveil unique (v0.3.20 et avant) devient le réveil 1. */
    static synchronized JSONArray alarms(Context c) {
        SharedPreferences p = prefs(c);
        try {
            if (p.contains("alarms")) return new JSONArray(p.getString("alarms", "[]"));
            JSONArray out = new JSONArray();
            if (p.contains("hour"))
                out.put(
                        new JSONObject()
                                .put("id", 1)
                                .put("on", p.getBoolean("on", false))
                                .put("hour", p.getInt("hour", 7))
                                .put("minute", p.getInt("minute", 0))
                                .put("days", oldDays(p))
                                .put("news", p.getBoolean("news", false))
                                .put("snoozeMin", Alarms.SNOOZE_DEFAULT)
                                .put("label", ""));
            SharedPreferences.Editor e = p.edit();
            if (p.getLong("snooze", 0) > 0 && out.length() > 0) e.putInt("snoozeId", 1);
            e.putString("alarms", out.toString())
                    .remove("on")
                    .remove("hour")
                    .remove("minute")
                    .remove("days")
                    .remove("news")
                    .commit();
            return out;
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static void save(Context c, JSONArray list) {
        prefs(c).edit().putString("alarms", list.toString()).commit();
    }

    /** Réveil d'identifiant id, null s'il n'existe pas (essai, réveil supprimé). */
    static JSONObject alarm(Context c, int id) {
        JSONArray list = alarms(c);
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.optJSONObject(i);
            if (a != null && a.optInt("id") == id) return a;
        }
        return null;
    }

    /** Minutes avant la répétition du réveil id (9 par défaut). */
    static int snoozeMinutes(Context c, int id) {
        JSONObject a = alarm(c, id);
        return Alarms.snooze(a == null ? 0 : a.optInt("snoozeMin"));
    }

    /** Le réveil id lance-t-il les actualités à l'arrêt ? */
    static boolean news(Context c, int id) {
        JSONObject a = alarm(c, id);
        return a != null && a.optBoolean("news");
    }

    static String label(Context c, int id) {
        JSONObject a = alarm(c, id);
        return a == null ? "" : a.optString("label", "");
    }

    static Alarms.Alarm of(JSONObject a) {
        return a == null
                ? null
                : new Alarms.Alarm(
                        a.optInt("id"),
                        a.optBoolean("on"),
                        a.optInt("hour"),
                        a.optInt("minute"),
                        days(a),
                        a.optLong("skip"));
    }

    static Alarms.Alarm[] parse(JSONArray list) {
        Alarms.Alarm[] out = new Alarms.Alarm[list.length()];
        for (int i = 0; i < out.length; i++) out[i] = of(list.optJSONObject(i));
        return out;
    }

    /** Jours d'un réveil sous forme de masque (1 << jour), pour comparer deux réglages. */
    private static int mask(JSONArray days) {
        int m = 0;
        for (int i = 0; days != null && i < days.length(); i++) m |= 1 << days.optInt(i);
        return m;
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

    /**
     * Réglages pour la page : {alarms: [{id, on, hour, minute, days, news, snoozeMin, label,
     * next, skipped}], feed, feedName, custom, next, nextId, snooze, snoozeId} ; next : prochaine
     * sonnerie, skipped : sonnerie ignorée à venir (0 sans), snooze : heure de la répétition en
     * cours (0 sans répétition).
     */
    static JSONObject json(Context c) throws JSONException {
        SharedPreferences p = prefs(c);
        JSONArray list = alarms(c), out = new JSONArray();
        long now = System.currentTimeMillis();
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = new JSONObject(list.getJSONObject(i).toString());
            Alarms.Alarm x = of(a);
            a.remove("skip");
            a.put("snoozeMin", Alarms.snooze(a.optInt("snoozeMin")));
            a.put("next", Alarms.when(x, now));
            a.put("skipped", x.on && x.days.length > 0 && x.skip > now ? x.skip : 0);
            out.put(a);
        }
        return new JSONObject()
                .put("alarms", out)
                .put("feed", feed(c))
                .put("feedName", feedName(c))
                .put("custom", !p.getString("feed", "").isEmpty())
                .put("next", p.getLong("next", 0))
                .put("nextId", p.getInt("nextId", 0))
                .put("snooze", p.getLong("snooze", 0))
                .put("snoozeId", p.getInt("snoozeId", 0));
    }

    /**
     * Ajoute (sans id) ou modifie (id) un réveil envoyé par la page et reprogramme ; renvoie ""
     * ou une erreur.
     */
    static synchronized String set(Context c, JSONObject o) {
        int hour = o.optInt("hour", -1), minute = o.optInt("minute", -1);
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return "Heure invalide";
        JSONArray days = new JSONArray(), d = o.optJSONArray("days");
        boolean[] seen = new boolean[8];
        for (int i = 0; d != null && i < d.length(); i++) {
            int day = d.optInt(i);
            if (day < 1 || day > 7) return "Jours invalides";
            if (seen[day]) continue;
            seen[day] = true;
            days.put(day);
        }
        int snoozeMin = o.optInt("snoozeMin", Alarms.SNOOZE_DEFAULT);
        if (snoozeMin < Alarms.SNOOZE_MIN || snoozeMin > Alarms.SNOOZE_MAX)
            return "Durée de répétition invalide";
        String label = o.optString("label", "").trim();
        if (label.length() > 40) label = label.substring(0, 40);
        JSONArray list = alarms(c);
        int id = o.optInt("id", 0), index = -1, max = 0;
        for (int i = 0; i < list.length(); i++) {
            int x = list.optJSONObject(i) == null ? 0 : list.optJSONObject(i).optInt("id");
            max = Math.max(max, x);
            if (id > 0 && x == id) index = i;
        }
        if (id > 0 && index < 0) return "Ce réveil a été supprimé";
        if (index < 0) {
            if (list.length() >= Alarms.MAX) return Alarms.MAX + " réveils au plus";
            id = max + 1;
        }
        boolean on = o.optBoolean("on", true);
        // Une sonnerie ignorée le reste tant que l'heure et les jours du réveil ne changent pas.
        JSONObject old = index < 0 ? null : list.optJSONObject(index);
        long skip =
                on
                                && old != null
                                && old.optInt("hour") == hour
                                && old.optInt("minute") == minute
                                && mask(old.optJSONArray("days")) == mask(days)
                        ? old.optLong("skip")
                        : 0;
        try {
            JSONObject a =
                    new JSONObject()
                            .put("id", id)
                            .put("on", on)
                            .put("hour", hour)
                            .put("minute", minute)
                            .put("days", days)
                            .put("news", o.optBoolean("news", false))
                            .put("snoozeMin", snoozeMin)
                            .put("label", label);
            if (skip > System.currentTimeMillis() && days.length() > 0) a.put("skip", skip);
            if (index < 0) list.put(a);
            else list.put(index, a);
        } catch (JSONException e) {
            return "Réglage du réveil invalide";
        }
        save(c, list);
        SharedPreferences p = prefs(c);
        if (!on && p.getInt("snoozeId", 0) == id) p.edit().remove("snooze").remove("snoozeId").commit();
        schedule(c);
        return "";
    }

    /** Supprime un réveil (et sa répétition en cours) ; les actualités choisies restent. */
    static synchronized void remove(Context c, int id) {
        JSONArray list = alarms(c), out = new JSONArray();
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.optJSONObject(i);
            if (a != null && a.optInt("id") != id) out.put(a);
        }
        save(c, out);
        SharedPreferences p = prefs(c);
        if (p.getInt("snoozeId", 0) == id) p.edit().remove("snooze").remove("snoozeId").commit();
        schedule(c);
    }

    static PendingIntent ring(Context c, int code, boolean snooze, int id) {
        Intent i =
                new Intent(c, Player.class)
                        .setAction(Player.RING)
                        .putExtra("snooze", snooze)
                        .putExtra("id", id);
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

    /**
     * Programme le réveil qui sonne le premier (une seule alarme Android, qui porte son id), son
     * annonce 30 minutes avant ({@link Soon}) et la répétition en cours, ou les annule.
     */
    static synchronized void schedule(Context c) {
        SharedPreferences p = prefs(c);
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long now = System.currentTimeMillis();
        JSONArray list = alarms(c);
        long[] when = new long[1];
        int first = Alarms.next(parse(list), now, when);
        int id = first < 0 ? 0 : list.optJSONObject(first).optInt("id");
        PendingIntent main = ring(c, CODE_RING, false, id);
        alarms.cancel(main);
        p.edit().putLong("next", when[0]).putInt("nextId", id).commit();
        try {
            if (when[0] > 0)
                alarms.setAlarmClock(new AlarmManager.AlarmClockInfo(when[0], show(c)), main);
            long snooze = p.getLong("snooze", 0);
            if (snooze > now)
                alarms.setAlarmClock(
                        new AlarmManager.AlarmClockInfo(snooze, show(c)),
                        ring(c, CODE_SNOOZE, true, p.getInt("snoozeId", 0)));
        } catch (SecurityException e) {
            // réveils exacts refusés dans les réglages : la page le signale
            p.edit().putLong("next", 0).commit();
        }
        Soon.plan(c, p.getInt("nextId", 0), p.getLong("next", 0));
        // Le briefing, la lecture de la santé et le widget suivent le réveil Yellow.
        Briefing.schedule(c);
        Morning.schedule(c);
        QuickAdd.refresh(c);
    }

    /** Prochaine sonnerie d'un réveil Yellow activé (hors répétition), ou 0. */
    static long nextAlarm(Context c) {
        long[] when = new long[1];
        return Alarms.next(parse(alarms(c)), System.currentTimeMillis(), when) < 0 ? 0 : when[0];
    }

    /** Prochaine sonnerie, répétition en cours comprise (affichée sur le widget), ou 0. */
    static long nextRing(Context c) {
        long next = nextAlarm(c), snooze = prefs(c).getLong("snooze", 0);
        if (snooze <= System.currentTimeMillis()) return next;
        return next == 0 ? snooze : Math.min(next, snooze);
    }

    /** Après la sonnerie : un réveil unique se désactive, un réveil répété passe au suivant. */
    static synchronized void rang(Context c, int id, boolean snooze) {
        prefs(c).edit().remove("snooze").remove("snoozeId").commit();
        if (!snooze) {
            JSONArray list = alarms(c);
            for (int i = 0; i < list.length(); i++) {
                JSONObject a = list.optJSONObject(i);
                if (a != null && a.optInt("id") == id && days(a).length == 0)
                    try {
                        a.put("on", false);
                    } catch (JSONException ignored) {
                    }
            }
            save(c, list);
        }
        schedule(c);
    }

    /**
     * Ignore la sonnerie when du réveil id (annonce {@link Soon}) : un réveil unique se désactive,
     * un réveil répété sonnera la fois suivante. Rien si ce n'est plus sa prochaine sonnerie
     * (réveil modifié entre-temps) ; renvoie vrai si la sonnerie est ignorée.
     */
    static synchronized boolean skip(Context c, int id, long when) {
        long now = System.currentTimeMillis();
        JSONArray list = alarms(c);
        boolean done = false;
        for (int i = 0; i < list.length() && !done; i++) {
            JSONObject a = list.optJSONObject(i);
            if (a == null || a.optInt("id") != id) continue;
            if (when <= now || Alarms.when(of(a), now) != when) break;
            try {
                if (days(a).length == 0) a.put("on", false);
                else a.put("skip", when);
                done = true;
            } catch (JSONException ignored) {
            }
        }
        if (done) {
            save(c, list);
            schedule(c);
        }
        return done;
    }

    /** Rétablit la sonnerie ignorée du réveil id. */
    static synchronized void unskip(Context c, int id) {
        JSONArray list = alarms(c);
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.optJSONObject(i);
            if (a != null && a.optInt("id") == id) a.remove("skip");
        }
        save(c, list);
        schedule(c);
    }

    /** Répétition du réveil id, après sa durée de répétition ; renvoie l'heure de la sonnerie. */
    static long snooze(Context c, int id) {
        long when = System.currentTimeMillis() + snoozeMinutes(c, id) * 60000L;
        prefs(c).edit().putLong("snooze", when).putInt("snoozeId", id).commit();
        schedule(c);
        return when;
    }

    static void cancelSnooze(Context c) {
        prefs(c).edit().remove("snooze").remove("snoozeId").commit();
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE))
                .cancel(ring(c, CODE_SNOOZE, true, 0));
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
