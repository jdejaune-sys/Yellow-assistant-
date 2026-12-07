package fr.jour.assistant;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.PersistableBundle;

/**
 * Relève périodique en arrière-plan (réseau disponible) : tout (boîtes mail, bilan MT5, santé,
 * météo) environ toutes les 30 minutes, et le bilan MT5 et la santé toutes les 15 minutes (le
 * plus court permis par Android) pour les positions, les scores et le widget. La santé n'est
 * lue en arrière-plan qu'avec l'autorisation Health Connect correspondante (Android 15+).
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

    /**
     * Relève le bilan MT5 seul, sans attendre les mails : YellowBrief et le tableau ClaudeV10 en
     * parallèle (40 s au plus), puis le widget. true si un bilan plus récent est arrivé.
     */
    static boolean mt5(Context c) {
        final boolean[] fresh = new boolean[2];
        Thread relay =
                new Thread(
                        () -> {
                            try {
                                fresh[0] = Relay.poll(c);
                            } catch (Exception ignored) {
                            }
                        });
        Thread v10 =
                new Thread(
                        () -> {
                            try {
                                fresh[1] = V10.poll(c);
                            } catch (RuntimeException ignored) {
                            }
                        });
        relay.start();
        v10.start();
        try {
            long until = System.currentTimeMillis() + 40000;
            relay.join(40000);
            v10.join(Math.max(1, until - System.currentTimeMillis()));
        } catch (InterruptedException ignored) {
        }
        QuickAdd.refresh(c);
        return fresh[0] || fresh[1];
    }

    /** Relève rapide : bilan MT5 et santé en parallèle (40 s au plus pour la santé). */
    static void quick(Context c) {
        Thread health = null;
        if (Health.connected(c)) {
            health =
                    new Thread(
                            () -> {
                                try {
                                    Health.refresh(c);
                                } catch (Exception ignored) {
                                    // lecture en arrière-plan refusée : elle se fera à l'ouverture
                                }
                            });
            health.start();
        }
        mt5(c);
        if (health != null)
            try {
                health.join(40000);
            } catch (InterruptedException ignored) {
            }
    }

    /** Relève tout ; chaque source échoue indépendamment des autres. */
    static synchronized void run(Context c) {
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
            if (Health.connected(c)) Health.refresh(c);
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
                            if (onlyMt5) quick(c);
                            else run(c);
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
