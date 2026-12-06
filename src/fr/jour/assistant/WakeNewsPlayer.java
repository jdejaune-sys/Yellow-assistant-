package fr.jour.assistant;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.widget.Toast;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Instant;
import java.time.ZoneId;

public final class WakeNewsPlayer extends Service {
    private static final String FEED = "https://feeds.audiomeans.fr/feed/44f6a116-20a6-44c4-98c4-b3e1bdd46dce.xml";
    private static final String CHANNEL = "morning_journal";
    private static final int NOTICE = 8705;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioAttributes speech = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private MediaPlayer player;
    private AudioFocusRequest focus;
    private boolean active;
    private final Runnable timeout = () -> fail("Le journal met trop de temps à charger.");

    private Notification notice(String title) {
        PendingIntent stop = PendingIntent.getService(this, NOTICE,
                new Intent(this, WakeNewsPlayer.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Journal du réveil · Europe 1").setContentText(title)
                .setOnlyAlertOnce(true).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Arrêter", stop).build()).build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent == null || "stop".equals(intent.getAction()) || !WakeNews.enabled(this)) {
            stopSelf(); return START_NOT_STICKY;
        }
        if (active) return START_NOT_STICKY;
        active = true;
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Journal du réveil", NotificationManager.IMPORTANCE_LOW));
        startForeground(NOTICE, notice("Recherche de la dernière édition du jour…"));
        main.postDelayed(timeout, 45000);
        new Thread(() -> {
            try {
                HttpURLConnection feed = (HttpURLConnection)new URL(FEED).openConnection();
                feed.setConnectTimeout(10000); feed.setReadTimeout(15000);
                MorningEdition edition;
                try (InputStream in = feed.getInputStream()) {
                    edition = MorningEdition.read(in, Instant.now(), ZoneId.of("Europe/Paris"));
                } finally { feed.disconnect(); }
                main.post(() -> prepare(edition));
            } catch (Exception e) { main.post(() -> fail("Impossible de charger le journal. Vérifie la connexion.")); }
        }, "morning-journal").start();
        return START_NOT_STICKY;
    }

    private void prepare(MorningEdition edition) {
        if (!active) return;
        if (edition.url == null) { fail("Aucun journal d’Europe 1 publié aujourd’hui pour le moment."); return; }
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(speech);
            player.setOnErrorListener((mp, what, extra) -> { fail("Lecture du journal interrompue."); return true; });
            player.setOnCompletionListener(mp -> stopSelf());
            player.setOnPreparedListener(mp -> {
                if (!active || !WakeNews.enabled(this)) { stopSelf(); return; }
                focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(speech).setAcceptsDelayedFocusGain(true).setOnAudioFocusChangeListener(change -> {
                            if (change == AudioManager.AUDIOFOCUS_GAIN) play(edition.title);
                            if (change < 0) stopSelf();
                        }).build();
                int result = getSystemService(AudioManager.class).requestAudioFocus(focus);
                if (result == AudioManager.AUDIOFOCUS_REQUEST_DELAYED) return;
                if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    fail("La sortie audio est occupée."); return;
                }
                play(edition.title);
            });
            player.setDataSource(edition.url);
            player.prepareAsync();
        } catch (Exception e) { fail("Lecture du journal impossible."); }
    }

    private void play(String title) {
        if (!active || !WakeNews.enabled(this)) { stopSelf(); return; }
        main.removeCallbacks(timeout);
        getSystemService(NotificationManager.class).notify(NOTICE, notice(title));
        player.start();
    }

    private void fail(String reason) {
        if (!active) return;
        Toast.makeText(this, reason, Toast.LENGTH_LONG).show();
        stopSelf();
    }
    @Override public void onDestroy() {
        active = false;
        main.removeCallbacksAndMessages(null);
        if (player != null) player.release();
        if (focus != null) getSystemService(AudioManager.class).abandonAudioFocusRequest(focus);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
