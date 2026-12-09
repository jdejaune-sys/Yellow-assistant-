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
import android.widget.Toast;

/**
 * Annonce du réveil Yellow, 30 minutes avant sa sonnerie : notification silencieuse avec
 * « Ignorer » (le réveil ne sonnera pas cette fois) et « Ignorer et écouter » (les actualités
 * tout de suite, par {@link Player}). Préférence « soon » du fichier « wake » : sonnerie déjà
 * annoncée, pour ne pas la remontrer après un glissement.
 */
public class Soon extends BroadcastReceiver {
    static final String SHOW = "fr.jour.assistant.SOON";
    static final String SKIP = "fr.jour.assistant.SKIP";
    static final String CHANNEL = "wake_soon";
    static final int NOTIFICATION_ID = 7300, CODE_SHOW = 7301, CODE_SKIP = 7302, CODE_LISTEN = 7303;
    /** Une alarme inexacte (réveils exacts refusés) peut arriver jusqu'à 10 minutes plus tard. */
    private static final long WINDOW = 10 * 60000L;

    private static PendingIntent show(Context c) {
        return PendingIntent.getBroadcast(
                c,
                CODE_SHOW,
                new Intent(c, Soon.class).setAction(SHOW),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /**
     * Programme l'annonce de la sonnerie when du réveil id (0 : aucune) ; l'annonce d'une autre
     * sonnerie est retirée. Dans les 30 minutes, l'annonce paraît tout de suite.
     */
    static void plan(Context c, int id, long when) {
        try {
            SharedPreferences p = Radio.prefs(c);
            AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            PendingIntent pi = show(c);
            alarms.cancel(pi);
            long shown = p.getLong("soon", 0);
            if (shown != 0 && shown != when) {
                c.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
                p.edit().remove("soon").commit();
                shown = 0;
            }
            long now = System.currentTimeMillis();
            if (when <= now) return;
            long at = when - Alarms.SOON;
            if (at <= now) {
                if (shown != when) notify(c, id, when);
                return;
            }
            try {
                if (Radio.exactAllowed(c))
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                else alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW, pi);
            } catch (SecurityException e) {
                alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW, pi);
            }
        } catch (RuntimeException ignored) {
            // reprogrammée au prochain réglage du réveil
        }
    }

    /** Notification d'annonce de la sonnerie when du réveil id. */
    static void notify(Context c, int id, long when) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch =
                new NotificationChannel(CHANNEL, "Réveil à venir", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("30 minutes avant un réveil Yellow : Ignorer, ou Ignorer et écouter les actualités");
        ch.setShowBadge(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
        String label = Radio.label(c, id);
        String text =
                "Ignorer : il ne sonnera pas cette fois. Ignorer et écouter : "
                        + Radio.feedName(c)
                        + " tout de suite.";
        Intent skip =
                new Intent(c, Soon.class).setAction(SKIP).putExtra("id", id).putExtra("when", when);
        Intent listen =
                new Intent(c, Player.class)
                        .setAction(Player.NEWS)
                        .putExtra("skip", id)
                        .putExtra("when", when);
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        Notification n =
                new Notification.Builder(c, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle(
                                "Réveil à " + Player.hm(when) + (label.isEmpty() ? "" : " · " + label))
                        .setContentText(text)
                        .setStyle(new Notification.BigTextStyle().bigText(text))
                        .setWhen(when)
                        .setShowWhen(true)
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setTimeoutAfter(Math.max(1000, when - System.currentTimeMillis()))
                        .setOnlyAlertOnce(true)
                        .setCategory(Notification.CATEGORY_REMINDER)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setContentIntent(Radio.show(c))
                        .addAction(
                                new Notification.Action.Builder(
                                                null,
                                                "Ignorer",
                                                PendingIntent.getBroadcast(c, CODE_SKIP, skip, flags))
                                        .build())
                        .addAction(
                                new Notification.Action.Builder(
                                                null,
                                                "Ignorer et écouter",
                                                PendingIntent.getForegroundService(
                                                        c, CODE_LISTEN, listen, flags))
                                        .build())
                        .build();
        try {
            nm.notify(NOTIFICATION_ID, n);
            Radio.prefs(c).edit().putLong("soon", when).commit();
        } catch (SecurityException ignored) {
            // notifications refusées : le réveil sonnera sans annonce
        }
    }

    /** Ignore la sonnerie annoncée et retire l'annonce ; renvoie vrai si elle est ignorée. */
    static boolean skip(Context c, int id, long when) {
        c.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
        return Radio.skip(c, id, when);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        try {
            if (SKIP.equals(a)) {
                long when = i.getLongExtra("when", 0);
                boolean done = skip(c, i.getIntExtra("id", 0), when);
                Toast.makeText(
                                c.getApplicationContext(),
                                done
                                        ? "Réveil de " + Player.hm(when) + " ignoré"
                                        : "Ce réveil a changé : rien n’est ignoré",
                                Toast.LENGTH_LONG)
                        .show();
            } else if (SHOW.equals(a)) {
                // Essai (adb root, récepteur non exporté) : réveil fictif dans 30 minutes.
                if (i.getBooleanExtra("test", false)) {
                    notify(c, 0, System.currentTimeMillis() + Alarms.SOON);
                    return;
                }
                SharedPreferences p = Radio.prefs(c);
                long when = p.getLong("next", 0), now = System.currentTimeMillis();
                if (when > now
                        && when - now <= Alarms.SOON + WINDOW
                        && p.getLong("soon", 0) != when) notify(c, p.getInt("nextId", 0), when);
            }
        } catch (RuntimeException ignored) {
            // annonce perdue : le réveil sonne tout de même
        }
    }
}
