package fr.jour.assistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

/**
 * Service de premier plan du réveil Yellow : fait sonner le réveil (sonnerie d'alarme du
 * téléphone, vibration, écran {@link Ring} en plein écran), puis, à l'arrêt et si c'est choisi,
 * lit le dernier épisode des actualités (notification de lecture avec pause et arrêt).
 */
public class Player extends Service {
    static final String RING = "fr.jour.assistant.RING";
    static final String STOP = "fr.jour.assistant.STOP";
    static final String SNOOZE = "fr.jour.assistant.SNOOZE";
    static final String NEWS = "fr.jour.assistant.NEWS";
    static final String TOGGLE = "fr.jour.assistant.TOGGLE";
    static final String END = "fr.jour.assistant.END";
    static final int NOTIFICATION_ID = 7200, SNOOZE_ID = 7201, INFO_ID = 7202;
    static final String CH_ALARM = "wake", CH_NEWS = "news";
    /** Un réveil non arrêté se tait au bout de 10 minutes. */
    static final long RING_LIMIT = 10 * 60000L;
    /** Actualités en pause (par l'utilisateur ou une autre appli) : arrêtées au bout de 15 minutes. */
    static final long PAUSE_LIMIT = 15 * 60000L;
    /** Chargement du dernier épisode : processeur gardé éveillé 3 minutes au plus. */
    static final long LOADING_LOCK = 3 * 60000L;

    static final int IDLE = 0, RINGING = 1, LOADING = 2, PLAYING = 3, PAUSED = 4;
    /** État lu par l'écran du réveil et par la page. */
    static volatile int state = IDLE;
    /** Ce qui sonne, lu par l'écran {@link Ring} : minuteur ou réveil (id, 0 pour un essai). */
    static volatile boolean timer;
    static volatile int alarm;
    static volatile String label = "";

    private final Handler main = new Handler(Looper.getMainLooper());
    private Ringtone tone;
    private Vibrator vibrator;
    private MediaPlayer player;
    private MediaSession session;
    private PowerManager.WakeLock lock;
    private AudioFocusRequest focus;
    private boolean resumeOnFocus;
    private int generation;
    private long rangAt;
    private String show = "", title = "";

    private final Runnable timeout =
            () -> {
                stopTone();
                Ring.close();
                if (timer)
                    info(
                            "Minuteur non arrêté",
                            "Le minuteur a sonné à " + hm(rangAt) + " pendant 10 minutes.");
                else
                    info(
                            "Réveil non arrêté",
                            "Le réveil de " + hm(rangAt) + " a sonné 10 minutes sans être arrêté.");
                end();
            };

    /** Actualités restées en pause PAUSE_LIMIT : service, notification et lecteur arrêtés. */
    private final Runnable pausedTooLong = this::end;

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    static PendingIntent action(Context c, String action, int code) {
        return PendingIntent.getForegroundService(
                c,
                code,
                new Intent(c, Player.class).setAction(action),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static String hm(long t) {
        return new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(t));
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel alarm =
                new NotificationChannel(CH_ALARM, "Réveil Yellow", NotificationManager.IMPORTANCE_HIGH);
        alarm.setDescription("Sonnerie du réveil : écran du réveil, Arrêter et Répéter");
        alarm.setSound(null, null);
        alarm.enableVibration(false);
        alarm.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(alarm);
        NotificationChannel news =
                new NotificationChannel(CH_NEWS, "Actualités du réveil", NotificationManager.IMPORTANCE_LOW);
        news.setDescription("Lecture des actualités après le réveil");
        news.setShowBadge(false);
        news.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(news);
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        String a = i == null || i.getAction() == null ? END : i.getAction();
        channels(this);
        try {
            // Démarré par startForegroundService : premier plan immédiat. La sonnerie publie
            // d'emblée la notification du réveil, seule à ouvrir l'écran plein écran.
            if (RING.equals(a)) {
                ring(
                        i.getBooleanExtra("snooze", false),
                        i.getBooleanExtra("test", false),
                        i.getIntExtra("id", 0),
                        i.getBooleanExtra("timer", false));
                return START_NOT_STICKY;
            }
            foreground();
            if (STOP.equals(a)) stop();
            else if (SNOOZE.equals(a)) snooze();
            else if (NEWS.equals(a)) {
                // « Ignorer et écouter » de l'annonce du réveil : sonnerie ignorée, actualités
                // choisies pour le réveil.
                if (i.hasExtra("skip")) Soon.skip(this, i.getIntExtra("skip", 0), i.getLongExtra("when", 0));
                String feed = i.getStringExtra("feed");
                if (feed == null) news(Radio.feed(this), Radio.feedName(this));
                else news(feed, i.getStringExtra("name"));
            }
            else if (TOGGLE.equals(a)) toggle();
            else end();
        } catch (RuntimeException e) {
            try {
                foreground(); // exigé avant tout arrêt d'un service démarré au premier plan
            } catch (RuntimeException ignored) {
            }
            info("Réveil Yellow", "Erreur : " + e.getMessage());
            end();
        }
        return START_NOT_STICKY;
    }

    // ---- Sonnerie ----------------------------------------------------------------------------

    /** Sonnerie d'un réveil (id) ou du minuteur ; une sonnerie en cours garde son écran. */
    private void ring(boolean snooze, boolean test, int id, boolean isTimer) {
        boolean again = state == RINGING;
        if (!again) {
            // Actualités en cours : retirées, pour que la notification du réveil soit nouvelle.
            if (state != IDLE) stopForeground(STOP_FOREGROUND_REMOVE);
            release();
            timer = isTimer;
            alarm = isTimer ? 0 : id;
            label = isTimer ? Countdown.label(this) : Radio.label(this, id);
            state = RINGING;
            rangAt = System.currentTimeMillis();
        }
        foreground();
        if (isTimer) {
            if (!test) Countdown.rang(this);
        } else if (!test) {
            Radio.rang(this, id, snooze);
            // Briefing du matin au réveil Yellow (une fois par jour).
            Briefing.atWake(this);
        }
        getSystemService(NotificationManager.class).cancel(SNOOZE_ID);
        if (again) return;
        // Téléphone déverrouillé dans Yellow : Android n'affiche qu'un bandeau, l'écran du réveil
        // est donc ouvert directement (permis tant que Yellow est à l'écran).
        if (!test && Main.shown) {
            try {
                startActivity(
                        new Intent(this, Ring.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION));
            } catch (RuntimeException ignored) {
                // la notification du réveil reste
            }
        }
        awake(RING_LIMIT + 60000L);
        AudioAttributes alarm =
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
        try {
            Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
            tone = RingtoneManager.getRingtone(this, uri != null ? uri : Settings.System.DEFAULT_ALARM_ALERT_URI);
            if (tone == null) tone = RingtoneManager.getRingtone(this, Settings.System.DEFAULT_RINGTONE_URI);
            if (tone != null) {
                tone.setAudioAttributes(alarm);
                tone.setLooping(true);
                tone.play();
            }
        } catch (RuntimeException ignored) {
            // pas de sonnerie disponible : la vibration et l'écran restent
        }
        vibrator = getSystemService(Vibrator.class);
        if (vibrator != null && vibrator.hasVibrator())
            vibrator.vibrate(VibrationEffect.createWaveform(new long[] {0, 700, 700}, 0), alarm);
        main.postDelayed(timeout, RING_LIMIT);
    }

    private void stopTone() {
        main.removeCallbacks(timeout);
        if (tone != null) tone.stop();
        tone = null;
        if (vibrator != null) vibrator.cancel();
        vibrator = null;
    }

    /** Arrêt du réveil : les actualités choisies démarrent, sinon tout s'arrête. */
    private void stop() {
        if (state == LOADING || state == PLAYING || state == PAUSED) return;
        stopTone();
        Ring.close();
        if (timer) {
            end();
            return;
        }
        Radio.cancelSnooze(this);
        getSystemService(NotificationManager.class).cancel(SNOOZE_ID);
        if (Radio.news(this, alarm)) news(Radio.feed(this), Radio.feedName(this));
        else end();
    }

    private void snooze() {
        if (state != RINGING || timer) {
            if (state == RINGING) stop();
            else end();
            return;
        }
        stopTone();
        Ring.close();
        long when = Radio.snooze(this, alarm);
        Notification n =
                new Notification.Builder(this, CH_ALARM)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle("Réveil répété à " + hm(when))
                        .setContentText("Arrêter maintenant lance aussi les actualités choisies")
                        .setCategory(Notification.CATEGORY_ALARM)
                        .setOngoing(true)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setContentIntent(Radio.show(this))
                        .addAction(
                                new Notification.Action.Builder(
                                                null, "Arrêter", action(this, STOP, 7211))
                                        .build())
                        .build();
        getSystemService(NotificationManager.class).notify(SNOOZE_ID, n);
        end();
    }

    // ---- Actualités --------------------------------------------------------------------------

    private void news(String feed, String name) {
        if (feed == null || !News.webLink(feed)) {
            info("Actualités indisponibles", "Aucune émission choisie");
            end();
            return;
        }
        release();
        int gen = ++generation;
        state = LOADING;
        show = name == null || name.isEmpty() ? "Actualités" : name;
        title = "Chargement du dernier épisode…";
        awake(LOADING_LOCK);
        foreground();
        new Thread(
                        () -> {
                            String error;
                            try {
                                News.Episode e = Radio.latest(feed);
                                main.post(() -> {
                                    if (gen == generation) play(e);
                                });
                                return;
                            } catch (IOException e) {
                                error = Radio.message(e);
                            } catch (Exception e) {
                                error = "Lecture impossible";
                            }
                            String message = error;
                            main.post(() -> fail(gen, message));
                        })
                .start();
    }

    private void play(News.Episode e) {
        if (!e.show.isEmpty()) show = e.show;
        title = e.title.isEmpty() ? "Actualités" : e.title;
        AudioAttributes speech =
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build();
        int gen = generation;
        player = new MediaPlayer();
        player.setAudioAttributes(speech);
        player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        player.setOnPreparedListener(
                mp -> {
                    if (gen != generation) return;
                    if (requestFocus(speech)) mp.start();
                    state = mp.isPlaying() ? PLAYING : PAUSED;
                    // Lecture : le lecteur garde lui-même le processeur éveillé (setWakeMode), et
                    // le relâche en pause.
                    sleep();
                    if (state == PAUSED) main.postDelayed(pausedTooLong, PAUSE_LIMIT);
                    foreground();
                });
        player.setOnCompletionListener(mp -> end());
        player.setOnErrorListener(
                (mp, what, extra) -> {
                    fail(gen, "Lecture impossible : l’épisode ne répond pas");
                    return true;
                });
        try {
            player.setDataSource(
                    this,
                    Uri.parse(e.url),
                    Collections.singletonMap("User-Agent", "YellowAssistant"));
            player.prepareAsync();
        } catch (IOException | RuntimeException x) {
            fail(gen, "Lecture impossible : adresse de l’épisode invalide");
            return;
        }
        foreground();
    }

    private boolean requestFocus(AudioAttributes attrs) {
        AudioManager audio = getSystemService(AudioManager.class);
        focus =
                new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attrs)
                        .setOnAudioFocusChangeListener(
                                change -> {
                                    if (player == null) return;
                                    if (change == AudioManager.AUDIOFOCUS_LOSS
                                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                                        resumeOnFocus =
                                                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                                                        && state == PLAYING;
                                        if (state == PLAYING) toggle();
                                    } else if (change == AudioManager.AUDIOFOCUS_GAIN
                                            && resumeOnFocus
                                            && state == PAUSED) {
                                        resumeOnFocus = false;
                                        toggle();
                                    }
                                })
                        .build();
        return audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void toggle() {
        if (player == null) {
            if (state == IDLE) end();
            return;
        }
        if (state == PLAYING) {
            player.pause();
            state = PAUSED;
            main.postDelayed(pausedTooLong, PAUSE_LIMIT);
        } else if (state == PAUSED) {
            main.removeCallbacks(pausedTooLong);
            player.start();
            state = PLAYING;
        }
        foreground();
    }

    private void fail(int gen, String message) {
        if (gen != generation) return;
        info("Actualités indisponibles", message);
        end();
    }

    // ---- Notifications et fin ----------------------------------------------------------------

    private void info(String head, String text) {
        Notification n =
                new Notification.Builder(this, CH_NEWS)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle(head)
                        .setContentText(text)
                        .setStyle(new Notification.BigTextStyle().bigText(text))
                        .setContentIntent(Radio.show(this))
                        .setAutoCancel(true)
                        .build();
        getSystemService(NotificationManager.class).notify(INFO_ID, n);
    }

    private void foreground() {
        Notification n = notification();
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(NOTIFICATION_ID, n);
    }

    private Notification notification() {
        if (state == RINGING) {
            boolean news = !timer && Radio.news(this, alarm);
            String feedName = Radio.feedName(this);
            String name = label == null ? "" : label;
            PendingIntent screen =
                    PendingIntent.getActivity(
                            this,
                            7203,
                            new Intent(this, Ring.class)
                                    .addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                                    | Intent.FLAG_ACTIVITY_NO_USER_ACTION),
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b =
                    new Notification.Builder(this, CH_ALARM)
                            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                            .setContentTitle(
                                    (timer ? "Minuteur terminé" : "Réveil · " + hm(rangAt))
                                            + (name.isEmpty() ? "" : " · " + name))
                            .setContentText(
                                    news
                                            ? "Arrête-le pour écouter : " + feedName
                                            : "Yellow Assistant")
                            .setCategory(Notification.CATEGORY_ALARM)
                            .setVisibility(Notification.VISIBILITY_PUBLIC)
                            .setOngoing(true)
                            .setFullScreenIntent(screen, true)
                            .setContentIntent(screen)
                            .addAction(
                                    new Notification.Action.Builder(
                                                    null, "Arrêter", action(this, STOP, 7204))
                                            .build());
            if (!timer)
                b.addAction(
                        new Notification.Action.Builder(
                                        null,
                                        "Répéter · " + Radio.snoozeMinutes(this, alarm) + " min",
                                        action(this, SNOOZE, 7205))
                                .build());
            return b.build();
        }
        Notification.Builder b =
                new Notification.Builder(this, CH_NEWS)
                        .setSmallIcon(android.R.drawable.ic_media_play)
                        .setContentTitle(show.isEmpty() ? "Yellow Assistant" : show)
                        .setContentText(title)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setContentIntent(Radio.show(this))
                        .setOngoing(state == PLAYING || state == LOADING);
        if (state == PLAYING || state == PAUSED || state == LOADING) {
            boolean playing = state != PAUSED;
            b.addAction(
                    new Notification.Action.Builder(
                                    Icon.createWithResource(
                                            this,
                                            playing
                                                    ? android.R.drawable.ic_media_pause
                                                    : android.R.drawable.ic_media_play),
                                    playing ? "Pause" : "Lecture",
                                    action(this, TOGGLE, 7206))
                            .build());
            b.addAction(
                    new Notification.Action.Builder(
                                    Icon.createWithResource(
                                            this, android.R.drawable.ic_menu_close_clear_cancel),
                                    "Arrêter",
                                    action(this, END, 7207))
                            .build());
            b.setStyle(new Notification.MediaStyle().setMediaSession(session().getSessionToken()).setShowActionsInCompactView(0, 1));
        }
        return b.build();
    }

    /** Session média : commandes de l'écran de verrouillage et des écouteurs. */
    private MediaSession session() {
        if (session == null) {
            session = new MediaSession(this, "yellow-news");
            session.setCallback(
                    new MediaSession.Callback() {
                        @Override
                        public void onPlay() {
                            if (state == PAUSED) toggle();
                        }

                        @Override
                        public void onPause() {
                            if (state == PLAYING) toggle();
                        }

                        @Override
                        public void onStop() {
                            end();
                        }
                    });
            session.setActive(true);
        }
        session.setMetadata(
                new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, show)
                        .build());
        int s =
                state == PLAYING
                        ? PlaybackState.STATE_PLAYING
                        : state == LOADING ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED;
        long position = 0;
        try {
            if (player != null && (state == PLAYING || state == PAUSED)) position = player.getCurrentPosition();
        } catch (IllegalStateException ignored) {
        }
        session.setPlaybackState(
                new PlaybackState.Builder()
                        .setActions(
                                PlaybackState.ACTION_PLAY
                                        | PlaybackState.ACTION_PAUSE
                                        | PlaybackState.ACTION_PLAY_PAUSE
                                        | PlaybackState.ACTION_STOP)
                        .setState(s, position, 1f)
                        .build());
        return session;
    }

    /**
     * Processeur éveillé ms au plus : sonnerie (jusqu'à sa fin automatique) et chargement des
     * actualités. Non compté : un nouvel appel repart de ms, un seul sleep() le relâche.
     */
    private void awake(long ms) {
        if (lock == null) {
            lock =
                    getSystemService(PowerManager.class)
                            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "yellow:wake");
            lock.setReferenceCounted(false);
        }
        lock.acquire(ms);
    }

    private void sleep() {
        if (lock != null && lock.isHeld()) lock.release();
    }

    /** Libère la sonnerie, le lecteur et la session, sans arrêter le service. */
    private void release() {
        generation++;
        main.removeCallbacks(pausedTooLong);
        stopTone();
        if (player != null) {
            try {
                player.release();
            } catch (RuntimeException ignored) {
            }
            player = null;
        }
        if (focus != null) getSystemService(AudioManager.class).abandonAudioFocusRequest(focus);
        focus = null;
        resumeOnFocus = false;
    }

    private void end() {
        release();
        Ring.close();
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        sleep();
        state = IDLE;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        release();
        if (session != null) session.release();
        session = null;
        sleep();
        state = IDLE;
        super.onDestroy();
    }
}
