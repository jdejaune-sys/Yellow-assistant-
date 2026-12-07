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
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Minuteur (compte à rebours) : une durée à la fois, tenue par Android pour sonner même Yellow
 * fermé. Alarme exacte et non setAlarmClock : le minuteur ne compte pas comme prochain réveil du
 * téléphone (briefing, lecture santé du matin, widget). Sonnerie et écran : {@link Player} et
 * {@link Ring}. Pendant le décompte, une notification discrète montre le temps restant avec
 * Pause, Reprendre et Annuler (préférences « timer » : end, left, total, label).
 */
public class Countdown extends BroadcastReceiver {
    static final String PREFS = "timer";
    static final String PAUSE = "fr.jour.assistant.TIMER_PAUSE";
    static final String RESUME = "fr.jour.assistant.TIMER_RESUME";
    static final String CANCEL = "fr.jour.assistant.TIMER_CANCEL";
    static final String CHANNEL = "timer";
    static final int CODE_RING = 7400, CODE_OPEN = 7401, NOTIFICATION_ID = 7410;
    /** Durée maximale : 23 h 59 min 59 s. */
    static final long MAX = 24 * 3600000L - 1000;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * État pour la page : {end, left, total, label, exact} ; end > 0 : décompte en cours, left > 0
     * : en pause, total : dernière durée lancée (pour relancer).
     */
    static String json(Context c) {
        SharedPreferences p = prefs(c);
        try {
            return new JSONObject()
                    .put("end", p.getLong("end", 0))
                    .put("left", p.getLong("left", 0))
                    .put("total", p.getLong("total", 0))
                    .put("label", p.getString("label", ""))
                    .put("exact", Radio.exactAllowed(c))
                    .toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    static String label(Context c) {
        return prefs(c).getString("label", "");
    }

    /** Lance le minuteur pour ms millisecondes ; renvoie "" ou une erreur. */
    static String start(Context c, long ms, String label) {
        if (ms < 1000 || ms > MAX) return "Durée invalide";
        String l = label == null ? "" : label.trim();
        if (l.length() > 40) l = l.substring(0, 40);
        prefs(c).edit()
                .putLong("end", System.currentTimeMillis() + ms)
                .putLong("left", 0)
                .putLong("total", ms)
                .putString("label", l)
                .commit();
        schedule(c);
        return "";
    }

    static void pause(Context c) {
        SharedPreferences p = prefs(c);
        long end = p.getLong("end", 0), now = System.currentTimeMillis();
        if (end <= now) return;
        p.edit().putLong("left", end - now).putLong("end", 0).commit();
        schedule(c);
    }

    static void resume(Context c) {
        SharedPreferences p = prefs(c);
        long left = p.getLong("left", 0);
        if (left <= 0) return;
        p.edit().putLong("end", System.currentTimeMillis() + left).putLong("left", 0).commit();
        schedule(c);
    }

    /** Annule le décompte ; la dernière durée et le nom restent proposés pour relancer. */
    static void cancel(Context c) {
        prefs(c).edit().remove("end").remove("left").commit();
        schedule(c);
    }

    /** Le minuteur a sonné : le décompte est terminé. */
    static void rang(Context c) {
        cancel(c);
    }

    private static PendingIntent ring(Context c) {
        Intent i = new Intent(c, Player.class).setAction(Player.RING).putExtra("timer", true);
        return PendingIntent.getForegroundService(
                c, CODE_RING, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent action(Context c, String action, int code) {
        Intent i = new Intent(c, Countdown.class).setAction(action);
        return PendingIntent.getBroadcast(
                c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Ouvre l'onglet Minuteur de Yellow. */
    static PendingIntent open(Context c) {
        Intent i =
                new Intent(c, Main.class)
                        .putExtra("quick", "timer")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                c, CODE_OPEN, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /**
     * Programme la sonnerie du décompte en cours et met à jour sa notification, ou les retire. Un
     * minuteur échu téléphone éteint est simplement effacé au démarrage.
     */
    static void schedule(Context c) {
        try {
            SharedPreferences p = prefs(c);
            AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            PendingIntent pi = ring(c);
            alarms.cancel(pi);
            long end = p.getLong("end", 0), left = p.getLong("left", 0);
            long now = System.currentTimeMillis();
            if (end > now) {
                try {
                    if (Radio.exactAllowed(c))
                        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
                    else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
                } catch (SecurityException e) {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
                }
                notify(c, nm, p, end, 0);
            } else if (left > 0) notify(c, nm, p, 0, left);
            else {
                if (end > 0) p.edit().remove("end").commit();
                nm.cancel(NOTIFICATION_ID);
            }
        } catch (RuntimeException ignored) {
            // reprogrammé à la prochaine ouverture de la page Minuteur
        }
    }

    private static void notify(
            Context c, NotificationManager nm, SharedPreferences p, long end, long left) {
        NotificationChannel ch =
                new NotificationChannel(CHANNEL, "Minuteur", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Temps restant du minuteur");
        ch.setShowBadge(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
        String label = p.getString("label", "");
        Notification.Builder b =
                new Notification.Builder(c, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle(label.isEmpty() ? "Minuteur" : "Minuteur · " + label)
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setContentIntent(open(c));
        if (end > 0)
            b.setWhen(end)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setContentText("Sonne à " + Player.hm(end))
                    .addAction(new Notification.Action.Builder(null, "Pause", action(c, PAUSE, 7402)).build());
        else
            b.setShowWhen(false)
                    .setContentText("En pause · " + Alarms.duration(left) + " restant")
                    .addAction(
                            new Notification.Action.Builder(null, "Reprendre", action(c, RESUME, 7403))
                                    .build());
        b.addAction(new Notification.Action.Builder(null, "Annuler", action(c, CANCEL, 7404)).build());
        nm.notify(NOTIFICATION_ID, b.build());
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (PAUSE.equals(a)) pause(c);
        else if (RESUME.equals(a)) resume(c);
        else if (CANCEL.equals(a)) cancel(c);
    }
}
