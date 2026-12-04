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
 * le dernier bilan MT5 et les scores Samsung Health saisis dans l'application.
 */
public class Briefing extends BroadcastReceiver {
    static final String ACTION = "fr.jour.assistant.BRIEFING";
    static final String PREFS = "briefing";
    static final int NOTIFICATION_ID = 900_000;

    /** Enregistre l'heure du briefing (hour < 0 : désactivé) et le programme. */
    static void configure(Context c, int hour, int minute) {
        SharedPreferences.Editor edit = c.getSharedPreferences(PREFS, 0).edit();
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) edit.remove("hour").remove("minute");
        else edit.putInt("hour", hour).putInt("minute", minute);
        edit.commit();
        schedule(c);
    }

    static String time(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        if (!p.contains("hour")) return "";
        return String.format(Locale.FRANCE, "%02d:%02d", p.getInt("hour", 7), p.getInt("minute", 0));
    }

    static PendingIntent pending(Context c) {
        Intent i = new Intent(c, Briefing.class).setAction(ACTION);
        return PendingIntent.getBroadcast(
                c, NOTIFICATION_ID, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Programme la prochaine occurrence, ou annule si le briefing est désactivé. */
    static void schedule(Context c) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pending(c);
        alarms.cancel(pi);
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        if (!p.contains("hour")) return;
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 7));
        next.set(Calendar.MINUTE, p.getInt("minute", 0));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DATE, 1);
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (!ACTION.equals(i.getAction())) return;
        PendingResult result = goAsync();
        Context app = c.getApplicationContext();
        new Thread(
                        () -> {
                            // Relève rapide (MT5, santé) limitée à 8 secondes, puis envoi.
                            Thread refresh =
                                    new Thread(
                                            () -> {
                                                try {
                                                    Relay.poll(app);
                                                } catch (Exception ignored) {
                                                }
                                                try {
                                                    if (Health.available(app)) Health.refresh(app);
                                                } catch (Exception ignored) {
                                                }
                                            });
                            refresh.start();
                            try {
                                refresh.join(8000);
                            } catch (InterruptedException ignored) {
                            }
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
            String mt5 = Relay.briefingLine(c);
            if (mt5.isEmpty()) mt5 = snap.optString("mt5");
            if (!mt5.isEmpty()) lines.add(mt5);
            String health = Health.briefingLine(c);
            if (health.isEmpty()) health = snap.optString("health");
            if (!health.isEmpty()) lines.add(health);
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
        Notification n =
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
                                        .build())
                        .build();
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
                                    CalendarContract.Instances.CALENDAR_DISPLAY_NAME
                                },
                                null,
                                null,
                                CalendarContract.Instances.BEGIN + " ASC")) {
            while (cursor != null && cursor.moveToNext() && out.length() < max)
                out.put(
                        new JSONArray()
                                .put(cursor.getString(0))
                                .put(cursor.getLong(1))
                                .put(cursor.getString(2)));
        } catch (Exception e) {
            return null;
        }
        return out;
    }
}
