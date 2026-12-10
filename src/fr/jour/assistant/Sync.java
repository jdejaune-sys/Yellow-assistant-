package fr.jour.assistant;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.PersistableBundle;

/**
 * Relève périodique en arrière-plan (réseau disponible) : boîtes mail, bilan MT5 et météo
 * environ toutes les 30 minutes, et le bilan MT5 seul toutes les 15 minutes (le plus court permis
 * par Android) pour les positions en cours et le widget. La santé est lue le matin ({@link
 * Morning}), avant le briefing et à l'ouverture de l'application.
 */
public class Sync extends JobService {
    static final int JOB = 4207, JOB_MT5 = 4208;
    static final long PERIOD_MS = 30 * 60 * 1000L, MT5_PERIOD_MS = 15 * 60 * 1000L;

    /** Programme la relève ; ne lève jamais d'exception (l'application doit toujours s'ouvrir). */
    static void schedule(Context c) {
        try {
            JobScheduler scheduler = c.getSystemService(JobScheduler.class);
            if (scheduler == null) return;
            if (scheduler.getPendingJob(JOB) == null)
                scheduler.schedule(
                        new JobInfo.Builder(JOB, new ComponentName(c, Sync.class))
                                .setPeriodic(PERIOD_MS, 10 * 60 * 1000L)
                                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                                .setPersisted(true)
                                .build());
            if (scheduler.getPendingJob(JOB_MT5) == null) {
                PersistableBundle extras = new PersistableBundle();
                extras.putBoolean("mt5", true);
                scheduler.schedule(
                        new JobInfo.Builder(JOB_MT5, new ComponentName(c, Sync.class))
                                .setPeriodic(MT5_PERIOD_MS, 5 * 60 * 1000L)
                                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                                .setPersisted(true)
                                .setExtras(extras)
                                .build());
            }
        } catch (RuntimeException e) {
            // Relève de fond indisponible : la relève à l'ouverture de l'application reste active.
        }
    }

    private static final java.util.concurrent.locks.ReentrantLock MT5_LOCK =
            new java.util.concurrent.locks.ReentrantLock();
    private static volatile long mt5Done;

    /** Relève MT5 de la page ou de la relève de fond (40 s d'attente au plus). */
    static boolean mt5(Context c) {
        return mt5(c, 40000, 40000);
    }

    /**
     * Relève le bilan MT5 seul, sans attendre les mails : YellowBrief et le tableau ClaudeV10 en
     * parallèle, et le widget est redessiné dès qu'une source répond. L'appelant attend une relève
     * déjà en cours lockMs au plus, puis les réponses joinMs au plus ; une relève terminée il y a
     * moins de 15 s n'est pas refaite. true si un bilan plus récent est arrivé.
     */
    static boolean mt5(Context c, long lockMs, long joinMs) {
        try {
            if (!MT5_LOCK.tryLock(lockMs, java.util.concurrent.TimeUnit.MILLISECONDS)) return false;
        } catch (InterruptedException e) {
            return false;
        }
        try {
            if (System.currentTimeMillis() - mt5Done < 15000) {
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
            mt5Done = System.currentTimeMillis();
            QuickAdd.refresh(c);
            return fresh[0] || fresh[1];
        } finally {
            MT5_LOCK.unlock();
        }
    }

    /** Relève tout (la santé si health) ; chaque source échoue indépendamment des autres. */
    static synchronized void run(Context c, boolean health) {
        try {
            Mail.sync(c);
        } catch (Exception ignored) {
        }
        try {
            Relay.poll(c);
        } catch (Exception ignored) {
        }
        try {
            V10.poll(c);
        } catch (RuntimeException ignored) {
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
        QuickAdd.refresh(c);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Context c = getApplicationContext();
        boolean onlyMt5 = params.getExtras().getBoolean("mt5", false);
        new Thread(
                        () -> {
                            if (onlyMt5) mt5(c);
                            else run(c, false);
                            jobFinished(params, false);
                        })
                .start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
