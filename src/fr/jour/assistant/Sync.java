package fr.jour.assistant;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/**
 * Relève périodique en arrière-plan (environ toutes les 30 minutes, réseau disponible) : boîtes
 * mail, bilan MT5, santé et météo (au plus une fois par heure), pour que tout soit à jour à l'ouverture et au briefing.
 */
public class Sync extends JobService {
    static final int JOB = 4207;
    static final long PERIOD_MS = 30 * 60 * 1000L;

    /** Programme la relève ; ne lève jamais d'exception (l'application doit toujours s'ouvrir). */
    static void schedule(Context c) {
        try {
            JobScheduler scheduler = c.getSystemService(JobScheduler.class);
            if (scheduler == null || scheduler.getPendingJob(JOB) != null) return;
            scheduler.schedule(
                    new JobInfo.Builder(JOB, new ComponentName(c, Sync.class))
                            .setPeriodic(PERIOD_MS, 10 * 60 * 1000L)
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .setPersisted(true)
                            .build());
        } catch (RuntimeException e) {
            // Relève de fond indisponible : la relève à l'ouverture de l'application reste active.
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
            if (Health.available(c)) Health.refresh(c);
        } catch (Exception ignored) {
            // lecture en arrière-plan refusée : les données seront lues à l'ouverture
        }
        QuickAdd.refresh(c);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Context c = getApplicationContext();
        new Thread(
                        () -> {
                            run(c);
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
