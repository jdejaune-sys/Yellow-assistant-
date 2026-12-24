package fr.jour.assistant;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Briefing du matin : une notification quotidienne avec les rendez-vous du jour, les priorités,
 * les nouveaux mails, le bilan MT5 et la santé. Il part au réveil Yellow : quand le réveil du
 * matin sonne ({@link Player}), et l'heure enregistrée sert de secours les jours sans réveil. Une
 * relève complète a lieu 20 minutes avant, puis au moment du briefing.
 */
public class Briefing extends BroadcastReceiver {
    static final String ACTION = "fr.jour.assistant.BRIEFING";
    static final String PRESYNC = "fr.jour.assistant.PRESYNC";
    static final String PREFS = "briefing";
    static final int NOTIFICATION_ID = 900_000;
    static final long PRESYNC_BEFORE = 20 * 60 * 1000L;
    static final long ALARM_HORIZON = 26 * 3600 * 1000L;

    /**
     * Enregistre l'heure de secours du briefing (hour < 0 : désactivé) et le programme. Le briefing
     * part toujours au réveil Yellow (wake gardé pour l'ancienne page, sans effet).
     */
    static void configure(Context c, int hour, int minute, boolean wake) {
        SharedPreferences.Editor edit = c.getSharedPreferences(PREFS, 0).edit();
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) edit.remove("hour").remove("minute");
        else edit.putInt("hour", hour).putInt("minute", minute);
        edit.putBoolean("wake", true);
        edit.commit();
        schedule(c);
    }

    static boolean wake(Context c) {
        return true;
    }

    static boolean enabled(Context c) {
        return c.getSharedPreferences(PREFS, 0).contains("hour");
    }

    /**
     * Le réveil Yellow sonne : briefing tout de suite s'il est activé, le matin, et pas encore
     * envoyé ce jour-là (la répétition ne le renvoie pas).
     */
    static void atWake(Context c) {
        long now = System.currentTimeMillis();
        if (!enabled(c) || !morning(now)) return;
        if (day(now).equals(c.getSharedPreferences(PREFS, 0).getString("sent", ""))) return;
        c.sendBroadcast(new Intent(c, Briefing.class).setAction(ACTION));
    }

    /** Réserve l'envoi du jour : false s'il est déjà parti (réveil et heure de secours). */
    static synchronized boolean claim(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        String today = day(System.currentTimeMillis());
        if (today.equals(p.getString("sent", ""))) return false;
        p.edit().putString("sent", today).commit();
        return true;
    }

    static String day(long t) {
        return new SimpleDateFormat("yyyyMMdd", Locale.FRANCE).format(new Date(t));
    }

    static long fixedNext(SharedPreferences p, long now) {
        Calendar next = Calendar.getInstance();
        next.setTimeInMillis(now);
        next.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 7));
        next.set(Calendar.MINUTE, p.getInt("minute", 0));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= now) next.add(Calendar.DATE, 1);
        return next.getTimeInMillis();
    }

    /** Une alarme entre 3 h et midi est un réveil du matin (pas une sieste ni un minuteur du soir). */
    static boolean morning(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int h = c.get(Calendar.HOUR_OF_DAY);
        return h >= 3 && h < 12;
    }

    /**
     * Prochain briefing (0 : désactivé) : le prochain réveil Yellow si c'est un réveil du matin
     * dans les 26 heures, un jour sans briefing encore envoyé (une répétition ne compte pas),
     * sinon l'heure de secours. La sonnerie du réveil l'envoie déjà ; cette alarme est le secours.
     */
    static long next(Context c, long now) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        if (!p.contains("hour")) return 0;
        long fixed = fixedNext(p, now);
        String sent = p.getString("sent", "");
        long alarm = Radio.nextAlarm(c);
        if (alarm > now + 30000
                && alarm - now < ALARM_HORIZON
                && morning(alarm)
                && !day(alarm).equals(sent)) return alarm;
        if (day(fixed).equals(sent)) {
            Calendar later = Calendar.getInstance();
            later.setTimeInMillis(fixed);
            later.add(Calendar.DATE, 1);
            fixed = later.getTimeInMillis();
        }
        return fixed;
    }

    static String time(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        if (!p.contains("hour")) return "";
        return String.format(Locale.FRANCE, "%02d:%02d", p.getInt("hour", 7), p.getInt("minute", 0));
    }

    static PendingIntent pending(Context c, String action, int code) {
        Intent i = new Intent(c, Briefing.class).setAction(action);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Programme le prochain briefing et sa relève préalable, ou annule si désactivé. */
    static void schedule(Context c) {
        try {
            AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            PendingIntent briefing = pending(c, ACTION, NOTIFICATION_ID);
            PendingIntent presync = pending(c, PRESYNC, NOTIFICATION_ID + 1);
            alarms.cancel(briefing);
            alarms.cancel(presync);
            long now = System.currentTimeMillis();
            long when = next(c, now);
            c.getSharedPreferences(PREFS, 0).edit().putLong("next", when).apply();
            if (when == 0) return;
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, briefing);
            if (when - PRESYNC_BEFORE > now + 60000)
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when - PRESYNC_BEFORE, presync);
        } catch (RuntimeException ignored) {
            // la programmation sera refaite à la prochaine ouverture de l'application
        }
    }

    /** Relève tout (mails, MT5, santé) en attendant au plus maxMs. */
    static void refresh(Context app, long maxMs) {
        Thread sync = new Thread(() -> Sync.run(app, true));
        sync.start();
        try {
            sync.join(maxMs);
        } catch (InterruptedException ignored) {
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String action = i.getAction();
        Context app = c.getApplicationContext();
        if (AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED.equals(action)) {
            QuickAdd.refresh(app);
            Morning.schedule(app);
            schedule(app);
            return;
        }
        if (!ACTION.equals(action) && !PRESYNC.equals(action)) return;
        PendingResult result = goAsync();
        new Thread(
                        () -> {
                            if (PRESYNC.equals(action)) {
                                try {
                                    refresh(app, 45000);
                                } finally {
                                    result.finish();
                                }
                                return;
                            }
                            // Déjà envoyé aujourd'hui (réveil puis heure de secours) : rien de plus.
                            if (!claim(app)) {
                                schedule(app);
                                result.finish();
                                return;
                            }
                            // Au réveil, le réseau revient : relève complète (40 s au plus), puis envoi.
                            refresh(app, 40000);
                            // Position lue à l'écran du réveil : la météo du briefing est celle d'ici.
                            Weather.awaitWake(8000);
                            try {
                                post(app);
                                schedule(app);
                            } catch (RuntimeException ignored) {
                            } finally {
                                result.finish();
                            }
                        })
                .start();
    }

    /** Construit et affiche la notification du briefing. */
    static void post(Context c) {
        List<String> lines = new ArrayList<>();
        String weather = Weather.briefingLine(c);
        if (!weather.isEmpty()) lines.add(weather);
        Calendar end = Calendar.getInstance();
        end.set(Calendar.HOUR_OF_DAY, 23);
        end.set(Calendar.MINUTE, 59);
        JSONArray events = events(c, System.currentTimeMillis(), end.getTimeInMillis(), 6);
        SimpleDateFormat hour = new SimpleDateFormat("HH:mm", Locale.FRANCE);
        int meetings = 0;
        if (events != null) {
            meetings = events.length();
            if (meetings == 0) lines.add("Agenda : aucun rendez-vous aujourd’hui.");
            for (int k = 0; k < events.length(); k++) {
                JSONArray e = events.optJSONArray(k);
                lines.add("• " + hour.format(new Date(e.optLong(1))) + "  " + e.optString(0));
            }
        }
        int priorities = 0;
        List<String[]> podcasts = new ArrayList<>();
        try {
            JSONObject snap =
                    new JSONObject(c.getSharedPreferences(PREFS, 0).getString("snapshot", "{}"));
            JSONArray tasks = snap.optJSONArray("priorities");
            priorities = tasks == null ? 0 : tasks.length();
            if (priorities > 0) {
                StringBuilder sb = new StringBuilder("Priorités : ");
                for (int k = 0; k < Math.min(3, priorities); k++)
                    sb.append(k > 0 ? " · " : "").append(tasks.optString(k));
                if (priorities > 3) sb.append(" (+").append(priorities - 3).append(")");
                lines.add(sb.toString());
            }
            // Rappels de la journée ; les tâches répétées sont avancées à leur prochaine date.
            Calendar start = Calendar.getInstance();
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
            long dayStart = start.getTimeInMillis();
            JSONArray reminders = snap.optJSONArray("reminders");
            List<long[]> order = new ArrayList<>();
            List<String> titles = new ArrayList<>();
            for (int k = 0; reminders != null && k < reminders.length(); k++) {
                JSONArray r = reminders.optJSONArray(k);
                if (r == null) continue;
                long t = r.optLong(0);
                String rule = r.optString(2);
                if (!rule.isEmpty() && t < dayStart) t = Reminder.next(t, rule, dayStart - 1);
                if (t >= dayStart && t <= end.getTimeInMillis()) {
                    order.add(new long[] {t, titles.size()});
                    titles.add(r.optString(1));
                }
            }
            order.sort((a, b) -> Long.compare(a[0], b[0]));
            for (int k = 0; k < order.size() && k < 5; k++)
                lines.add(
                        "⏰ "
                                + hour.format(new Date(order.get(k)[0]))
                                + "  "
                                + titles.get((int) order.get(k)[1]));
            int fresh = snap.optInt("fresh");
            if (fresh > 0) lines.add(fresh + " élément(s) nouveau(x) à traiter");
            String mails = Mail.briefingLine(c, snap.optLong("mailSeq"));
            if (!mails.isEmpty()) lines.add(mails);
            // Données relevées automatiquement, sinon dernière saisie dans l'application.
            String mt5 = V10.configured(c) ? V10.briefingLine(c) : Relay.briefingLine(c);
            if (mt5.isEmpty()) mt5 = snap.optString("mt5");
            if (!mt5.isEmpty()) lines.add(mt5);
            String health = Health.briefingLine(c);
            if (health.isEmpty()) health = snap.optString("health");
            if (!health.isEmpty()) lines.add(health);
            // Routine du matin : podcasts prévus aujourd'hui, en boutons de la notification.
            JSONArray list = snap.optJSONArray("podcasts");
            int today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
            for (int k = 0; list != null && k < list.length(); k++) {
                JSONArray p = list.optJSONArray(k);
                if (p == null || !Routine.httpsLink(p.optString(1))) continue;
                JSONArray d = p.optJSONArray(2);
                int[] days = new int[d == null ? 0 : d.length()];
                for (int j = 0; j < days.length; j++) days[j] = d.optInt(j);
                if (Routine.scheduled(days, today))
                    podcasts.add(new String[] {p.optString(0), p.optString(1)});
            }
            if (!podcasts.isEmpty()) {
                StringBuilder sb = new StringBuilder("🎧 Routine : ");
                for (int k = 0; k < podcasts.size(); k++)
                    sb.append(k > 0 ? " · " : "").append(podcasts.get(k)[0]);
                lines.add(sb.toString());
            }
        } catch (Exception ignored) {
        }
        if (lines.isEmpty()) lines.add("Rien de prévu. Bonne journée !");

        String summary =
                (events == null ? "" : meetings + " rendez-vous · ")
                        + priorities
                        + (priorities > 1 ? " priorités" : " priorité");
        NotificationManager manager =
                (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.createNotificationChannel(
                new NotificationChannel(
                        "briefing", "Briefing du matin", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open =
                PendingIntent.getActivity(
                        c,
                        NOTIFICATION_ID,
                        new Intent(c, Main.class)
                                .putExtra("quick", "home")
                                .addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String day = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(new Date());
        Notification.Builder builder =
                new Notification.Builder(c, "briefing")
                        .setSmallIcon(android.R.drawable.ic_menu_today)
                        .setContentTitle("Briefing · " + day)
                        .setContentText(summary)
                        .setStyle(new Notification.BigTextStyle().bigText(String.join("\n", lines)))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        // Écran verrouillé avec contenu masqué : ni solde MT5 ni scores de santé.
                        .setVisibility(Notification.VISIBILITY_PRIVATE)
                        .setPublicVersion(
                                new Notification.Builder(c, "briefing")
                                        .setSmallIcon(android.R.drawable.ic_menu_today)
                                        .setContentTitle("Briefing · " + day)
                                        .setContentText("Déverrouille le téléphone pour le lire.")
                                        .build());
        // Jusqu'à trois podcasts : chaque bouton ouvre le lien dans son application.
        for (int k = 0; k < podcasts.size() && k < 3; k++) {
            String[] p = podcasts.get(k);
            PendingIntent listen =
                    PendingIntent.getActivity(
                            c,
                            NOTIFICATION_ID + 10 + k,
                            new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(p[1]))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(
                    new Notification.Action.Builder(
                                    android.graphics.drawable.Icon.createWithResource(
                                            c, android.R.drawable.ic_media_play),
                                    p[0].length() > 24 ? p[0].substring(0, 23) + "…" : p[0],
                                    listen)
                            .build());
        }
        Notification n = builder.build();
        try {
            manager.notify(NOTIFICATION_ID, n);
        } catch (SecurityException ignored) {
            // Notifications refusées par l'utilisateur.
        }
    }

    /** Rendez-vous [titre, début, agenda] entre from et to, ou null sans accès à l'agenda. */
    static JSONArray events(Context c, long from, long to, int max) {
        if (c.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) return null;
        JSONArray out = new JSONArray();
        java.util.Set<String> hidden = c.getSharedPreferences("calendarView", 0)
                .getStringSet("hidden", java.util.Collections.emptySet());
        Uri.Builder uri = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(uri, from);
        ContentUris.appendId(uri, to);
        try (Cursor cursor =
                c.getContentResolver()
                        .query(
                                uri.build(),
                                new String[] {
                                    CalendarContract.Instances.TITLE,
                                    CalendarContract.Instances.BEGIN,
                                    CalendarContract.Instances.CALENDAR_DISPLAY_NAME, CalendarContract.Instances.CALENDAR_ID,
                                    CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY
                                },
                                null,
                                null,
                                CalendarContract.Instances.BEGIN + " ASC")) {
            while (cursor != null && cursor.moveToNext() && out.length() < max) {
                if (hidden.contains(cursor.getString(3))) continue;
                out.put(
                        new JSONArray()
                                .put(cursor.getString(0))
                                .put(cursor.getLong(1))
                                .put(cursor.getString(2)).put(cursor.getString(3)).put(cursor.getLong(4)).put(cursor.getInt(5)));
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }
}
