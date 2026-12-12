package fr.jour.assistant;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.PowerManager;

/**
 * Relève de fond, économe en batterie : une seule tâche toutes les 15 minutes (le plus court
 * permis par Android, réseau disponible, batterie non faible). À chaque passage, le bilan MT5 (pour
 * les positions en cours et le widget) s'il n'a pas été relevé depuis 10 minutes et si le marché
 * est ouvert (pas le week-end) ; une fois sur deux, les mails, la météo et les envois en attente.
 * Rien en mode économie d'énergie ou sous 15 % de batterie, hors charge (règles dans {@link
 * SyncRules}). La santé est lue le matin ({@link Morning}), avant le briefing et à l'ouverture.
 */
public class Sync extends JobService {
    /** Tâche unique ; 4207 (relève complète) et 4208 (MT5) étaient les deux tâches d'avant 0.3.29. */
    static final int JOB = 4209, OLD_JOB = 4207, OLD_JOB_MT5 = 4208;
    static final String PREFS = "sync";

    /** Programme la relève ; ne lève jamais d'exception (l'application doit toujours s'ouvrir). */
    static void schedule(Context c) {
        try {
            JobScheduler scheduler = c.getSystemService(JobScheduler.class);
            if (scheduler == null) return;
            // Les deux anciennes tâches se chevauchaient : remplacées par la tâche unique.
            if (scheduler.getPendingJob(OLD_JOB) != null) scheduler.cancel(OLD_JOB);
            if (scheduler.getPendingJob(OLD_JOB_MT5) != null) scheduler.cancel(OLD_JOB_MT5);
            if (scheduler.getPendingJob(JOB) == null)
                scheduler.schedule(
                        new JobInfo.Builder(JOB, new ComponentName(c, Sync.class))
                                .setPeriodic(SyncRules.PERIOD_MS, 5 * 60 * 1000L)
                                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                                .setRequiresBatteryNotLow(true)
                                .setPersisted(true)
                                .build());
        } catch (RuntimeException e) {
            // Relève de fond indisponible : la relève à l'ouverture de l'application reste active.
        }
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Heure de la dernière relève MT5 (page, widget ou tâche), 0 si aucune. */
    static long lastMt5(Context c) {
        return prefs(c).getLong("mt5", 0);
    }

    /** Économie d'énergie : mode économie d'énergie ou batterie sous 15 %, hors charge. */
    static boolean saving(Context c) {
        try {
            PowerManager pm = c.getSystemService(PowerManager.class);
            BatteryManager bm = c.getSystemService(BatteryManager.class);
            int percent =
                    bm == null ? -1 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            boolean charging = bm != null && bm.isCharging();
            return SyncRules.saving(
                    percent <= 0 ? -1 : percent, charging, pm != null && pm.isPowerSaveMode());
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static final java.util.concurrent.locks.ReentrantLock MT5_LOCK =
            new java.util.concurrent.locks.ReentrantLock();

    /** Relève MT5 de la page (40 s d'attente au plus, pas refaite avant 15 s). */
    static boolean mt5(Context c) {
        return mt5(c, 40000, 40000, SyncRules.PAGE_FRESH_MS);
    }

    /**
     * Relève le bilan MT5 seul, sans attendre les mails : YellowBrief et le tableau ClaudeV10 en
     * parallèle, et le widget est redessiné dès qu'une source répond. L'appelant attend une relève
     * déjà en cours lockMs au plus, puis les réponses joinMs au plus ; une relève de moins de
     * minAge n'est pas refaite (15 s pour la page, 10 min pour la relève de fond et le widget).
     * true si un bilan plus récent est arrivé.
     */
    static boolean mt5(Context c, long lockMs, long joinMs, long minAge) {
        try {
            if (!MT5_LOCK.tryLock(lockMs, java.util.concurrent.TimeUnit.MILLISECONDS)) return false;
        } catch (InterruptedException e) {
            return false;
        }
        try {
            if (SyncRules.fresh(lastMt5(c), System.currentTimeMillis(), minAge)) {
                QuickAdd.refresh(c);
                return false;
            }
            final boolean[] fresh = new boolean[2];
            Thread relay =
                    new Thread(
                            () -> {
                                try {
                                    fresh[0] = Relay.poll(c);
                                } catch (Exception ignored) {
                                }
                                if (fresh[0]) QuickAdd.refresh(c);
                            });
            Thread v10 =
                    new Thread(
                            () -> {
                                try {
                                    fresh[1] = V10.poll(c);
                                } catch (RuntimeException ignored) {
                                }
                                // Réponse arrivée après l'attente : le widget est tout de même mis à jour.
                                if (fresh[1]) QuickAdd.refresh(c);
                            });
            relay.start();
            v10.start();
            try {
                long until = System.currentTimeMillis() + joinMs;
                relay.join(joinMs);
                v10.join(Math.max(1, until - System.currentTimeMillis()));
            } catch (InterruptedException ignored) {
            }
            prefs(c).edit().putLong("mt5", System.currentTimeMillis()).commit();
            QuickAdd.refresh(c);
            return fresh[0] || fresh[1];
        } finally {
            MT5_LOCK.unlock();
        }
    }

    /**
     * Passage de la tâche de fond : rien en économie d'énergie ; le bilan MT5 si le marché est
     * ouvert et sans relève depuis 10 minutes ; le reste une fois sur deux (25 minutes au moins).
     */
    static void background(Context c) {
        if (saving(c)) return;
        long now = System.currentTimeMillis();
        if (!SyncRules.marketClosed(now)) mt5(c, 40000, 40000, SyncRules.BACKGROUND_FRESH_MS);
        if (SyncRules.fullDue(prefs(c).getLong("full", 0), now)) others(c, false);
    }

    /**
     * Relève tout maintenant (page, briefing), la santé si health : le bilan MT5 (pas refait avant
     * 15 s), puis le reste ; chaque source échoue indépendamment des autres.
     */
    static void run(Context c, boolean health) {
        mt5(c, 40000, 40000, SyncRules.PAGE_FRESH_MS);
        others(c, health);
    }

    /** Mails, météo, scores en attente pour le Sheet TurboTracker, santé si health. */
    private static synchronized void others(Context c, boolean health) {
        try {
            Mail.sync(c);
        } catch (Exception ignored) {
        }
        try {
            Weather.refresh(c, false);
        } catch (RuntimeException ignored) {
        }
        try {
            Turbo.send(c); // scores Samsung en attente d'envoi au Sheet TurboTracker
        } catch (RuntimeException ignored) {
        }
        try {
            if (health && Health.connected(c)) Health.refresh(c);
        } catch (Exception ignored) {
            // lecture en arrière-plan refusée : les données seront lues à l'ouverture
        }
        prefs(c).edit().putLong("full", System.currentTimeMillis()).commit();
        QuickAdd.refresh(c);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Context c = getApplicationContext();
        if (params.getJobId() != JOB) {
            // Ancienne tâche (avant 0.3.29) : remplacée par la tâche unique.
            schedule(c);
            return false;
        }
        new Thread(
                        () -> {
                            try {
                                background(c);
                            } finally {
                                jobFinished(params, false);
                            }
                        })
                .start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
