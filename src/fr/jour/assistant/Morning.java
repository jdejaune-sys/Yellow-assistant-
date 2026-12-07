package fr.jour.assistant;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

/**
 * Lecture de la santé du matin : une fois par jour, à l'heure du réveil du téléphone (alarme de
 * l'Horloge ou réveil Yellow entre 3 h et 9 h), sinon à 9 h. Si la nuit n'est pas encore arrivée
 * dans Health Connect, nouvelle lecture 15, 30 puis 60 minutes plus tard. En arrière-plan, la
 * lecture demande l'autorisation Health Connect correspondante (Android 15 ou ultérieur).
 */
public class Morning extends BroadcastReceiver {
    static final String ACTION = "fr.jour.assistant.MORNING";
    static final String PREFS = "morning";
    static final int CODE = 7300;
    /** Délais des nouvelles lectures si la nuit manque : +15, +30, +60 minutes. */
    static final int[] RETRY_MIN = {15, 15, 30};

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String day(long t) {
        return new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date(t));
    }

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, Morning.class).setAction(ACTION);
        return PendingIntent.getBroadcast(
                c, CODE, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Heure de la prochaine lecture programmée, 0 si aucune. */
    static long next(Context c) {
        return prefs(c).getLong("at", 0);
    }

    /**
     * Programme la prochaine lecture (ou l'annule sans Health Connect relié). Une lecture due ou
     * une nouvelle tentative en cours est gardée : l'alarme du réveil qui sonne change la
     * prochaine alarme au même moment.
     */
    static void schedule(Context c) {
        try {
            AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            SharedPreferences p = prefs(c);
            if (!Health.connected(c)) {
                alarms.cancel(pending(c));
                p.edit().remove("at").remove("for").remove("retry").apply();
                return;
            }
            long now = System.currentTimeMillis();
            long at = p.getLong("at", 0);
            boolean open = !p.getString("for", "").equals(p.getString("done", ""));
            boolean keep =
                    at > now - 15 * 60000L
                            && open
                            && (p.getInt("retry", 0) > 0 || at <= now + 60000L);
            if (keep && at <= now) return; // déjà due : l'alarme en cours suffit
            if (!keep) {
                at = Scores.morningRead(now, Briefing.nextAlarm(c), p.getString("done", ""));
                p.edit().putLong("at", at).putString("for", day(at)).putInt("retry", 0).apply();
            }
            if (Radio.exactAllowed(c))
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c));
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c));
        } catch (RuntimeException ignored) {
            // la programmation sera refaite à la prochaine ouverture de l'application
        }
    }

    /** La nuit qui se termine ce matin-là (jour yyyyMMdd) est-elle dans les données lues ? */
    static boolean night(Context c, String day) {
        try {
            JSONObject sleep = new JSONObject(Health.cached(c)).optJSONObject("sleep");
            if (sleep == null) return false;
            Calendar midnight = Calendar.getInstance();
            midnight.setTime(new SimpleDateFormat("yyyyMMdd", Locale.ROOT).parse(day));
            return sleep.optLong("end") >= midnight.getTimeInMillis();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (!ACTION.equals(i.getAction())) return;
        Context app = c.getApplicationContext();
        PendingResult result = goAsync();
        new Thread(
                        () -> {
                            try {
                                SharedPreferences p = prefs(app);
                                if (!Health.connected(app)) {
                                    schedule(app); // annule : Health Connect n'est plus relié
                                    return;
                                }
                                String day = p.getString("for", day(System.currentTimeMillis()));
                                int retry = p.getInt("retry", 0);
                                Thread read =
                                        new Thread(
                                                () -> {
                                                    try {
                                                        Health.refresh(app);
                                                    } catch (Exception ignored) {
                                                        // refusée en arrière-plan : à l'ouverture
                                                    }
                                                });
                                read.start();
                                try {
                                    read.join(40000);
                                } catch (InterruptedException ignored) {
                                }
                                if (!night(app, day) && retry < RETRY_MIN.length)
                                    p.edit()
                                            .putLong(
                                                    "at",
                                                    System.currentTimeMillis()
                                                            + RETRY_MIN[retry] * 60000L)
                                            .putInt("retry", retry + 1)
                                            .commit();
                                else
                                    p.edit()
                                            .putString("done", day)
                                            .remove("at")
                                            .putInt("retry", 0)
                                            .commit();
                                schedule(app);
                            } finally {
                                result.finish();
                            }
                        })
                .start();
    }
}
