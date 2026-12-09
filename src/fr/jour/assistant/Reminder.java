package fr.jour.assistant;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.provider.Settings;
import java.util.Calendar;
import org.json.JSONArray;

/** Rappels des tâches, ponctuels ou répétés, reprogrammés après un redémarrage. */
public class Reminder extends BroadcastReceiver {
    static final String PREFS = "alerts";
    /**
     * Canal des rappels : son de notification du téléphone (il suit le mode sonnerie, vibreur ou
     * silencieux) et bandeau. Remplace l'ancien canal « tasks », sans son forcé.
     */
    static final String CHANNEL = "reminders";

    static PendingIntent pending(Context c, int id) {
        Intent i = new Intent(c, Reminder.class).putExtra("id", id);
        return PendingIntent.getBroadcast(
                c, id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /**
     * Programme le rappel id à l'instant when (0 pour l'annuler). repeat vaut "", "day",
     * "weekdays", "week" ou "month:&lt;jour&gt;".
     */
    static void set(Context c, int id, long when, String title, String repeat) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pending(c, id);
        alarms.cancel(pi);
        if (when <= 0) {
            p.edit().remove(String.valueOf(id)).apply();
            return;
        }
        String rule = repeat == null ? "" : repeat;
        p.edit()
                .putString(
                        String.valueOf(id),
                        new JSONArray().put(when).put(title).put(rule).toString())
                .apply();
        long at = Math.max(System.currentTimeMillis() + 1000, when);
        try {
            // À l'heure exacte, même en veille ; sinon Android peut le retarder.
            if (Radio.exactAllowed(c)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (SecurityException e) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        String action = i.getAction();
        try {
            if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                    || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                    || Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
                long now = System.currentTimeMillis();
                for (String key : p.getAll().keySet()) {
                    JSONArray v = new JSONArray(p.getString(key, "[]"));
                    String rule = v.optString(2);
                    long when = v.getLong(0);
                    if (!rule.isEmpty() && when <= now) when = next(when, rule, now);
                    set(c, Integer.parseInt(key), when, v.getString(1), rule);
                }
                Briefing.schedule(c);
                Sync.schedule(c);
                // Notifications effacées au redémarrage : l'annonce du réveil peut reparaître.
                Radio.prefs(c).edit().remove("soon").commit();
                Radio.schedule(c);
                Countdown.schedule(c);
                Morning.schedule(c);
                QuickAdd.refresh(c);
                return;
            }
            int id = i.getIntExtra("id", 0);
            String raw = p.getString(String.valueOf(id), null);
            if (raw == null) return;
            JSONArray v = new JSONArray(raw);
            String title = v.getString(1);
            String rule = v.optString(2);
            notify(c, id, title);
            if (rule.isEmpty()) p.edit().remove(String.valueOf(id)).apply();
            else set(c, id, next(v.getLong(0), rule, System.currentTimeMillis()), title, rule);
        } catch (Exception ignored) {
        }
    }

    static void notify(Context c, int id, String title) {
        NotificationManager manager =
                (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.deleteNotificationChannel("tasks");
        NotificationChannel ch =
                new NotificationChannel(CHANNEL, "Rappels", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Rappels des tâches, avec le son de notification du téléphone");
        ch.setSound(
                Settings.System.DEFAULT_NOTIFICATION_URI,
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
        ch.enableVibration(true);
        ch.enableLights(true);
        manager.createNotificationChannel(ch);
        PendingIntent open =
                PendingIntent.getActivity(
                        c,
                        id,
                        new Intent(c, Main.class).putExtra("task", id),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n =
                new Notification.Builder(c, CHANNEL)
                        .setContentTitle("Rappel")
                        .setContentText(title)
                        .setSmallIcon(android.R.drawable.ic_popup_reminder)
                        .setCategory(Notification.CATEGORY_REMINDER)
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build();
        try {
            manager.notify(id, n);
        } catch (SecurityException ignored) {
            // Notifications refusées par l'utilisateur.
        }
    }

    /** Prochaine échéance strictement après after (même règle que nextOccurrence en JS). */
    static long next(long when, String rule, long after) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(when);
        String[] parts = rule.split(":");
        String kind = parts[0];
        int anchor = cal.get(Calendar.DAY_OF_MONTH);
        if (parts.length > 1) {
            try {
                anchor = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        for (int guard = 0;
                guard < 5000
                        && (cal.getTimeInMillis() <= after
                                || ("weekdays".equals(kind) && !weekday(cal)));
                guard++) {
            if ("day".equals(kind) || "weekdays".equals(kind)) cal.add(Calendar.DATE, 1);
            else if ("week".equals(kind)) cal.add(Calendar.DATE, 7);
            else if ("month".equals(kind)) {
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.add(Calendar.MONTH, 1);
                cal.set(
                        Calendar.DAY_OF_MONTH,
                        Math.min(anchor, cal.getActualMaximum(Calendar.DAY_OF_MONTH)));
            } else break;
        }
        return cal.getTimeInMillis();
    }

    static boolean weekday(Calendar cal) {
        int d = cal.get(Calendar.DAY_OF_WEEK);
        return d != Calendar.SATURDAY && d != Calendar.SUNDAY;
    }
}
