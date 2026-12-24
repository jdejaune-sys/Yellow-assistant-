package fr.jour.assistant;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/** Activité principale : une WebView locale et le pont « Device » vers Android. */
public class Main extends Activity {
    static final String ORIGIN = "https://jour.invalid";
    static final List<String> ASSETS =
            Arrays.asList("/index.html", "/dates.js", "/app.js", "/style.css","/franprix.png","/lidl.png","/deezer.png","/redtv.png","/gymglish.png","/duocards.png");
    static final int REQ_FILE_CHOOSER = 11;
    static final int REQ_IMPORT_DOC = 12;
    static final int REQ_DICTATION = 13;
    static final int REQ_BACKUP = 14;
    static final int REQ_RESTORE = 15;
    static final int REQ_HEALTH = 16;
    static final int REQ_LOCATION = 17;
    /** Agenda en écriture : tâches datées dans Google Agenda ({@link TaskCalendar}). */
    static final int REQ_TASK_CALENDAR = 19;
    /** Demande de météo en attente de l'autorisation de position. */
    String locateToken;
    /** Pages d'aide externes que la page peut ouvrir dans le navigateur. */
    static final List<String> LINK_HOSTS =
            Arrays.asList(
                    "myaccount.google.com",
                    "support.google.com",
                    "login.yahoo.com",
                    "help.yahoo.com",
                    "account.apple.com",
                    "support.apple.com",
                    "entra.microsoft.com",
                    "outlook.live.com",
                    "portal.azure.com",
                    "github.com",
                    "play.google.com",
                    "console.anthropic.com");
    static final String DOC_ID = "[a-f0-9-]{36}";

    WebView web;
    /** Yellow à l'écran (relance de Tailscale par son activité d'automatisation). */
    volatile boolean resumed;
    ValueCallback<Uri[]> chooser;
    boolean ready;
    Uri sharedBackup;
    String docSpace = "Perso";
    String dictationToken = "";
    char[] pendingPassword;
    String pendingBackup;
    String pendingDocIds;
    volatile String restoredData;

    /** Exécute du JavaScript dans la page, depuis n'importe quel fil. */
    void js(String script) {
        runOnUiThread(() -> web.evaluateJavascript(script, null));
    }

    static String quote(String value) {
        return JSONObject.quote(value == null ? "" : value);
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) docSpace = state.getString("space", "Perso");
        getWindow().setStatusBarColor(Color.rgb(244, 244, 246));
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow()
                .getDecorView()
                .setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        web = new WebView(this);
        setContentView(web);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(
                new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                        return true; // aucune navigation hors de l'application
                    }

                    @Override
                    public WebResourceResponse shouldInterceptRequest(
                            WebView v, WebResourceRequest r) {
                        Uri url = r.getUrl();
                        String path = url.getPath();
                        boolean ours =
                                ORIGIN.equals(url.getScheme() + "://" + url.getAuthority())
                                        && ASSETS.contains(path);
                        if (ours) {
                            try {
                                return new WebResourceResponse(
                                        mime(path), "utf-8", getAssets().open(path.substring(1)));
                            } catch (IOException ignored) {
                            }
                        }
                        return new WebResourceResponse(
                                "text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                    }

                    @Override
                    public void onPageFinished(WebView v, String url) {
                        ready = true;
                        deliver();
                    }
                });
        web.setWebChromeClient(
                new WebChromeClient() {
                    @Override
                    public boolean onShowFileChooser(
                            WebView v, ValueCallback<Uri[]> callback, FileChooserParams params) {
                        if (chooser != null) chooser.onReceiveValue(null);
                        chooser = callback;
                        String[] types = params.getAcceptTypes();
                        Intent i =
                                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                        .addCategory(Intent.CATEGORY_OPENABLE)
                                        .setType(
                                                types.length > 0 && !types[0].isEmpty()
                                                        ? types[0]
                                                        : "*/*");
                        try {
                            startActivityForResult(i, REQ_FILE_CHOOSER);
                        } catch (Exception e) {
                            chooser.onReceiveValue(null);
                            chooser = null;
                        }
                        return true;
                    }
                });
        web.addJavascriptInterface(new Bridge(), "Device");
        web.loadUrl(ORIGIN + "/index.html");
        Sync.schedule(this);
        Morning.schedule(this);
    }

    static String mime(String path) {
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".js")) return "application/javascript";
        return "text/css";
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (ready) deliver();
    }

    /** Transmet à la page un partage reçu, une notification touchée ou un raccourci. */
    void deliver() {
        Intent i = getIntent();
        if (i == null) return;
        if (Intent.ACTION_SEND.equals(i.getAction()) || Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) {
            List<Uri> files = sharedFiles(i);
            if (!files.isEmpty()) {
                chooseSharedFiles(files);
                setIntent(new Intent());
                return;
            }
            String text = i.getStringExtra(Intent.EXTRA_TEXT);
            String subject = i.getStringExtra(Intent.EXTRA_SUBJECT);
            if (text != null) js("receive(" + quote(text) + "," + quote(subject) + ")");
        } else if (i.hasExtra("task")) {
            js("openTask(" + i.getIntExtra("task", 0) + ")");
        } else if (i.hasExtra("quick")) {
            js("quick(" + quote(i.getStringExtra("quick")) + ")");
        }
        if (i.hasExtra("notice")) js("toast(" + quote(i.getStringExtra("notice")) + ")");
        setIntent(new Intent());
    }

    List<Uri> sharedFiles(Intent intent) {
        java.util.LinkedHashSet<Uri> result = new java.util.LinkedHashSet<>();
        if (intent.getClipData() != null) {
            for (int n = 0; n < intent.getClipData().getItemCount(); n++)
                result.add(intent.getClipData().getItemAt(n).getUri());
        }
        Object streams = intent.getExtras() == null ? null : intent.getExtras().get(Intent.EXTRA_STREAM);
        if (streams instanceof Uri) result.add((Uri) streams);
        if (streams instanceof List)
            for (Object stream : (List<?>) streams) if (stream instanceof Uri) result.add((Uri) stream);
        List<Uri> valid = new ArrayList<>();
        for (Uri uri : result) {
            if (uri != null && "content".equals(uri.getScheme())
                    && !(getPackageName() + ".files").equals(uri.getAuthority())
                    && checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED)
                valid.add(uri);
        }
        return valid;
    }

    String fileName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (RuntimeException ignored) {}
        return "Document";
    }

    void chooseSharedFiles(List<Uri> files) {
        String name = files.size() == 1 ? fileName(files.get(0)) : files.size() + " documents";
        if (files.size() == 1 && name.toLowerCase(Locale.ROOT).endsWith(".yab")) {
            sharedBackup = files.get(0);
            js("importBackup(" + quote(name) + ")");
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(name + " · Choisis la catégorie")
                .setItems(Mail.SPACES, (d, w) -> storeShared(files, Mail.SPACES[w]))
                .setNeutralButton("Annuler", null).show();
    }

    void storeShared(List<Uri> files, String space) {
        new Thread(() -> {
            for (Uri file : files) copyDoc(file, space);
        }).start();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("space", docSpace);
    }

    /** Copie un document choisi dans le stockage privé de l'application. */
    void importDoc(Uri uri, String space) {
        new Thread(() -> copyDoc(uri, space)).start();
    }

    private void copyDoc(Uri uri, String space) {
        String id = UUID.randomUUID().toString();
        File file = new File(getFilesDir(), id);
        try {
            String name = fileName(uri);
            try (InputStream in = getContentResolver().openInputStream(uri);
                    OutputStream out = new FileOutputStream(file)) {
                Backup.copy(in, out);
            }
            getSharedPreferences("docTypes", 0)
                    .edit()
                    .putString(id, getContentResolver().getType(uri))
                    .apply();
            getSharedPreferences("docNames", 0)
                    .edit()
                    .putString(id, name)
                    .apply();
            js(
                    "documentAdded("
                            + quote(id)
                            + ","
                            + quote(name)
                            + ","
                            + quote(space)
                            + ")");
        } catch (Exception e) {
            file.delete();
            js("toast('Import impossible')");
        }
    }

    @Override
    protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request, code, data);
        Uri uri = code == RESULT_OK && data != null ? data.getData() : null;
        if (request == REQ_IMPORT_DOC && uri != null) importDoc(uri, docSpace);
        if (request == REQ_FILE_CHOOSER && chooser != null) {
            chooser.onReceiveValue(uri != null ? new Uri[] {uri} : null);
            chooser = null;
        }
        if (request == REQ_DICTATION) {
            String text = null;
            if (code == RESULT_OK && data != null) {
                ArrayList<String> results =
                        data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (results != null && !results.isEmpty()) text = results.get(0);
            }
            js(
                    "dictated("
                            + quote(dictationToken)
                            + ","
                            + (text == null ? "null" : quote(text))
                            + ")");
        }
        if (request == REQ_BACKUP) writeBackup(uri);
        if (request == REQ_RESTORE) readBackup(uri);
    }

    void writeBackup(Uri uri) {
        char[] password = pendingPassword;
        String data = pendingBackup;
        String docIds = pendingDocIds;
        pendingPassword = null;
        pendingBackup = null;
        pendingDocIds = null;
        if (uri == null || password == null || data == null) {
            if (password != null) Arrays.fill(password, '\0');
            js("backupDone(false,'')");
            return;
        }
        new Thread(
                        () -> {
                            try (OutputStream out =
                                    getContentResolver().openOutputStream(uri, "wt")) {
                                Backup.write(this, out, password, data, new JSONArray(docIds));
                                js("backupDone(true,'')");
                            } catch (Exception e) {
                                js("backupDone(false," + quote("Écriture impossible") + ")");
                            } finally {
                                Arrays.fill(password, '\0');
                            }
                        })
                .start();
    }

    void readBackup(Uri uri) {
        char[] password = pendingPassword;
        pendingPassword = null;
        if (uri == null || password == null) {
            if (password != null) Arrays.fill(password, '\0');
            js("restoreFailed('')");
            return;
        }
        new Thread(
                        () -> {
                            try (InputStream in = getContentResolver().openInputStream(uri)) {
                                restoredData = Backup.read(this, in, password);
                                js("restoreReady()");
                            } catch (Backup.WrongPassword e) {
                                js(
                                        "restoreFailed("
                                                + quote("Mot de passe incorrect ou fichier abîmé")
                                                + ")");
                            } catch (Exception e) {
                                js(
                                        "restoreFailed("
                                                + quote("Ce fichier n’est pas une sauvegarde lisible")
                                                + ")");
                            } finally {
                                Arrays.fill(password, '\0');
                            }
                        })
                .start();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        js("render()");
        if (request == REQ_MIC) {
            if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) startVoice(voiceNote);
            else js("toast('Autorise le microphone pour enregistrer une note vocale')");
        }
        if (request == REQ_TASK_CALENDAR) js("gcalAllowed(" + TaskCalendar.allowed(this) + ")");
        if (request == REQ_HEALTH) {
            refreshHealth("ask");
            Morning.schedule(this);
        }
        if (request == REQ_LOCATION && locateToken != null) {
            String token = locateToken;
            locateToken = null;
            if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) locate(token);
            else
                js(
                        "weatherReady("
                                + quote(token)
                                + ","
                                + quote("Position refusée : choisis une ville")
                                + ")");
        }
    }

    /** Météo de la position actuelle, relevée en arrière-plan ; la page reçoit weatherReady. */
    void locate(String token) {
        new Thread(
                        () ->
                                js(
                                        "weatherReady("
                                                + quote(token)
                                                + ","
                                                + quote(Weather.locate(this))
                                                + ")"))
                .start();
    }

    /** Lit Health Connect en arrière-plan puis prévient la page. */
    void refreshHealth(String token) {
        new Thread(
                        () -> {
                            String error = "";
                            try {
                                Health.refresh(this);
                            } catch (Exception e) {
                                error = Health.available(this) ? "Lecture de Health Connect impossible" : "";
                            }
                            js("healthReady(" + quote(token) + "," + quote(error) + ")");
                        })
                .start();
    }

    /** Ouvre une adresse https dans le navigateur. */
    void browse(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Aucun navigateur disponible", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
                "back()",
                result -> {
                    if ("false".equals(result)) super.onBackPressed();
                });
    }

    void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED)
            runOnUiThread(
                    () ->
                            requestPermissions(
                                    new String[] {Manifest.permission.POST_NOTIFICATIONS}, 2));
    }

    /** Fonctions appelées par la page sous le nom « Device ». */
    private static final int REQ_MIC = 18;
    private int voiceNote;
    private String voiceId;
    private android.media.MediaRecorder recorder;
    private android.app.AlertDialog recordingDialog;
    private android.app.AlertDialog playbackDialog;

    private static String audioTime(long ms) {
        long seconds = ms / 1000;
        return String.format(Locale.FRANCE, "%d:%02d", seconds / 60, seconds % 60);
    }

    private final class AudioControls extends android.widget.LinearLayout {
        final android.widget.ImageButton toggle = new android.widget.ImageButton(Main.this);
        final android.widget.SeekBar bar = new android.widget.SeekBar(Main.this);
        final android.widget.TextView time = new android.widget.TextView(Main.this);
        AudioControls(boolean recording) {
            super(Main.this);
            setOrientation(VERTICAL);
            int pad = (int)(12 * getResources().getDisplayMetrics().density);
            setPadding(pad, pad, pad, pad);
            android.widget.LinearLayout row = new android.widget.LinearLayout(Main.this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            addView(row);
            row.addView(toggle);
            row.addView(bar, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            bar.setContentDescription(recording ? "Niveau du microphone" : "Position de lecture");
            if (recording) {
                bar.setThumb(null);
                bar.setMax(100);
                bar.setEnabled(false);
            }
            addView(time);
            state(true, recording);
        }
        void state(boolean active, boolean recording) {
            toggle.setImageResource(active ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
            toggle.setContentDescription(active ? "Pause" : recording ? "Reprendre l’enregistrement" : "Lecture");
        }
    }

    /** Historique compact du signal, figé pendant les pauses. */
    private final class VoiceWave extends View {
        final android.graphics.Paint ink = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        final float[] peaks = new float[72];
        int next, size;
        VoiceWave() {
            super(Main.this);
            ink.setColor(0xff168165);
            ink.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            setContentDescription("Forme d’onde de l’enregistrement");
        }
        void sample(int amplitude) {
            peaks[next] = (float)Math.sqrt(amplitude / 32768.0);
            next = (next + 1) % peaks.length;
            size = Math.min(size + 1, peaks.length);
            invalidate();
        }
        @Override protected void onDraw(android.graphics.Canvas canvas) {
            float step = getWidth() / (float) peaks.length;
            float mid = getHeight() / 2f;
            ink.setStrokeWidth(Math.max(1f, step * 0.6f));
            for (int i = 0; i < size; i++) {
                float peak = peaks[(next - size + i + peaks.length) % peaks.length];
                float height = Math.max(1f, peak * mid * 0.9f);
                canvas.drawLine((i + 0.5f)*step, mid-height, (i + 0.5f)*step, mid+height, ink);
            }
        }
    }

    private void showRecordingControls() {
        AudioControls ui = new AudioControls(true);
        android.widget.LinearLayout row = (android.widget.LinearLayout) ui.bar.getParent();
        row.removeView(ui.bar);
        VoiceWave wave = new VoiceWave();
        row.addView(wave, new android.widget.LinearLayout.LayoutParams(0,
                (int)(40 * getResources().getDisplayMetrics().density), 1));
        android.widget.Chronometer timer = new android.widget.Chronometer(this);
        ui.removeView(ui.time);
        ui.addView(timer);
        timer.setBase(android.os.SystemClock.elapsedRealtime());
        timer.start();
        final long[] pausedAt = {0};
        ui.toggle.setOnClickListener(v -> {
            long now = android.os.SystemClock.elapsedRealtime();
            if (pausedAt[0] == 0) {
                recorder.pause();
                pausedAt[0] = now;
                timer.stop();
            } else {
                recorder.resume();
                timer.setBase(timer.getBase() + now - pausedAt[0]);
                pausedAt[0] = 0;
                timer.start();
            }
            ui.state(pausedAt[0] == 0, true);
        });
        recordingDialog = new android.app.AlertDialog.Builder(this)
                .setTitle("Message vocal").setView(ui)
                .setPositiveButton("Terminer", (d,w) -> finishVoice(true))
                .setNegativeButton("Annuler", (d,w) -> finishVoice(false))
                .setOnCancelListener(d -> finishVoice(false)).show();
        recordingDialog.setCanceledOnTouchOutside(false);
        ui.post(new Runnable() {
            public void run() {
                if (!ui.isAttachedToWindow() || recorder == null) return;
                if (pausedAt[0] == 0) wave.sample(recorder.getMaxAmplitude());
                ui.postDelayed(this, 120);
            }
        });
    }

    private void startVoice(int note) {
        if (recorder != null) return;
        voiceNote = note;
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        voiceId = UUID.randomUUID().toString();
        try {
            recorder = new android.media.MediaRecorder();
            recorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
            recorder.setOutputFile(new File(getFilesDir(), voiceId).getPath());
            recorder.prepare();
            recorder.start();
            showRecordingControls();
        } catch (Exception e) {
            finishVoice(false);
            js("toast('Microphone indisponible')");
        }
    }

    private void finishVoice(boolean keep) {
        if (recorder == null) return;
        try { recorder.stop(); }
        catch (RuntimeException e) {
            if (keep) js("toast('Enregistrement trop court ou interrompu')");
            keep = false;
        } finally { recorder.release(); recorder = null; }
        if (recordingDialog != null) { recordingDialog.dismiss(); recordingDialog = null; }
        if (keep) js("voiceSaved(" + voiceNote + "," + quote(voiceId) + ")");
        else new File(getFilesDir(), voiceId).delete();
    }

    private void listenVoice(String id) {
        if (id == null || !id.matches(DOC_ID)) return;
        final android.media.MediaPlayer player = new android.media.MediaPlayer();
        try {
            player.setDataSource(new File(getFilesDir(), id).getPath());
            player.prepare();
            AudioControls ui = new AudioControls(false);
            int duration = player.getDuration();
            ui.bar.setMax(duration);
            ui.bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(android.widget.SeekBar bar, int pos, boolean user) {
                    if (user) player.seekTo(pos, android.media.MediaPlayer.SEEK_CLOSEST);
                }
                public void onStartTrackingTouch(android.widget.SeekBar bar) {}
                public void onStopTrackingTouch(android.widget.SeekBar bar) {}
            });
            playbackDialog = new android.app.AlertDialog.Builder(this)
                    .setTitle("Message vocal").setView(ui)
                    .setPositiveButton("Fermer", null)
                    .setNegativeButton("+ 10 s", null).create();
            final android.app.AlertDialog dialog = playbackDialog;
            final Runnable refresh = new Runnable() {
                public void run() {
                    if (!dialog.isShowing()) return;
                    int position = player.getCurrentPosition();
                    if (!ui.bar.isPressed()) ui.bar.setProgress(position);
                    ui.time.setText(audioTime(position) + " / " + audioTime(duration));
                    ui.postDelayed(this, 200);
                }
            };
            dialog.setOnDismissListener(d -> {
                ui.removeCallbacks(refresh);
                player.release();
                playbackDialog = null;
            });
            dialog.show();
            ui.toggle.setOnClickListener(v -> {
                if (player.isPlaying()) player.pause(); else player.start();
                ui.state(player.isPlaying(), false);
            });
            dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v ->
                    player.seekTo(Math.min(duration,player.getCurrentPosition()+10000), android.media.MediaPlayer.SEEK_CLOSEST));
            player.setOnCompletionListener(mp -> { mp.seekTo(0); ui.state(false, false); });
            player.start();
            ui.post(refresh);
        } catch (Exception e) {
            if (playbackDialog != null) playbackDialog.dismiss(); else player.release();
            js("toast('Lecture du message impossible')");
        }
    }

    /** Yellow est-il à l'écran ? (le réveil ouvre alors son écran lui-même, voir Player) */
    static volatile boolean shown;

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        shown = true;
    }

    @Override protected void onPause() {
        resumed = false;
        shown = false;
        super.onPause();
    }

    @Override protected void onStop() {
        stopReading();
        finishVoice(true);
        if (playbackDialog != null) playbackDialog.dismiss();
        super.onStop();
    }

    private android.speech.tts.TextToSpeech reader;
    private String pendingSpeech;
    private Locale readingLanguage;
    private boolean readerReady;
    private void stopReading() {
        pendingSpeech=null;
        if (readerReady) reader.stop();
    }
    private void speakPending() {
        if (pendingSpeech==null || !readerReady) return;
        String text=pendingSpeech;
        pendingSpeech=null;
        if (reader.setLanguage(readingLanguage)<0 ||
                reader.speak(text,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"headlines")==android.speech.tts.TextToSpeech.ERROR)
            js("toast('Lecture vocale indisponible pour cette langue')");
    }
    private void readAloud(String text, boolean english) {
        pendingSpeech=text.substring(0,Math.min(text.length(),android.speech.tts.TextToSpeech.getMaxSpeechInputLength()));
        readingLanguage=english ? Locale.UK : Locale.FRANCE;
        if (reader!=null) { speakPending(); return; }
        reader=new android.speech.tts.TextToSpeech(this,status -> runOnUiThread(() -> {
            if (isDestroyed() || reader==null) return;
            readerReady=status==android.speech.tts.TextToSpeech.SUCCESS;
            if (readerReady) speakPending();
            else { reader.shutdown(); reader=null; pendingSpeech=null; js("toast('Synthèse vocale indisponible')"); }
        }));
    }
    @Override protected void onDestroy() {
        if(reader!=null) { reader.shutdown(); reader=null; readerReady=false; }
        super.onDestroy();
    }
    private final java.util.Set<String> podcastUrls = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private void streamPodcast(String url, String title) {
        if (!podcastUrls.contains(url)) return;
        android.media.MediaPlayer player = new android.media.MediaPlayer();
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle(title).setMessage("Chargement…")
                .setPositiveButton("Fermer",null).setNeutralButton("Pause",null).create();
        playbackDialog = dialog;
        dialog.setOnDismissListener(d -> { player.release(); if (playbackDialog == dialog) playbackDialog=null; });
        dialog.show();
        android.widget.Button toggle=dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL);
        toggle.setEnabled(false);
        try {
            player.setOnPreparedListener(mp -> {
                if (!dialog.isShowing()) return;
                int duration=mp.getDuration();
                if (duration>=180000) { dialog.dismiss(); js("toast('Cet audio dépasse la limite de durée')"); return; }
                mp.start(); dialog.setMessage("Lecture en cours"); toggle.setEnabled(true);
                toggle.setOnClickListener(v -> {
                    if (mp.isPlaying()) { mp.pause(); toggle.setText("Reprendre"); dialog.setMessage("En pause"); }
                    else { mp.start(); toggle.setText("Pause"); dialog.setMessage("Lecture en cours"); }
                });
            });
            player.setOnCompletionListener(mp -> dialog.dismiss());
            player.setOnErrorListener((mp,a,b) -> { dialog.dismiss(); js("toast('Épisode momentanément indisponible')"); return true; });
            player.setDataSource(url); player.prepareAsync();
        } catch (Exception e) { dialog.dismiss(); js("toast('Lecture impossible')"); }
    }

    public class Bridge {
        @JavascriptInterface public void readNews(String text, boolean english) {
            if(text!=null && !text.isEmpty()) runOnUiThread(() -> readAloud(text,english));
        }
        @JavascriptInterface public void stopNews() { runOnUiThread(() -> stopReading()); }

        @JavascriptInterface public void shortEpisodes(int category, int ticket) {
            if (category<0 || category>=ShortPodcasts.FEEDS.length) return;
            new Thread(() -> {
                try {
                    JSONArray result=ShortPodcasts.read(category);
                    if (category<ShortPodcasts.FIRST_NEWS) for (int i=0;i<result.length();i++) podcastUrls.add(result.getJSONArray(i).getString(2));
                    js("shortEpisodesReady("+ticket+","+result.toString()+")");
                } catch (Exception e) { js("shortEpisodesReady("+ticket+",null)"); }
            }).start();
        }
        @JavascriptInterface public void playEpisode(String url,String title) {
            runOnUiThread(() -> streamPodcast(url,title));
        }

        @JavascriptInterface public void recordVoice(int note) {
            runOnUiThread(() -> startVoice(note));
        }
        @JavascriptInterface public void playVoice(String id) {
            runOnUiThread(() -> listenVoice(id));
        }


        @JavascriptInterface
        public void pickDoc(String space) {
            docSpace = space;
            runOnUiThread(
                    () ->
                            startActivityForResult(
                                    new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                            .setType("*/*")
                                            .addCategory(Intent.CATEGORY_OPENABLE),
                                    REQ_IMPORT_DOC));
        }

        @JavascriptInterface
        public void printNote(String title) {
            runOnUiThread(() -> {
                try {
                    android.print.PrintManager printer = (android.print.PrintManager)getSystemService(PRINT_SERVICE);
                    printer.print(title, web.createPrintDocumentAdapter(title), null);
                } catch (RuntimeException e) { js("toast('Service d’impression indisponible')"); }
            });
        }

        @JavascriptInterface
        public void openDoc(String id) {
            if (id == null || !id.matches(DOC_ID)) return;
            runOnUiThread(
                    () -> {
                        try {
                            Uri uri = Uri.parse("content://fr.jour.assistant.files/" + id);
                            String type = getContentResolver().getType(uri);
                            String name = fileName(uri);
                            String guessed = java.net.URLConnection.guessContentTypeFromName(name);
                            if (type == null || type.equals("application/octet-stream")) type = guessed;
                            boolean pdf = "application/pdf".equals(type) || name.toLowerCase(Locale.ROOT).endsWith(".pdf");
                            if (pdf || (type != null && type.startsWith("image/"))) {
                                startActivity(new Intent(Main.this, Preview.class).putExtra("id", id)
                                        .putExtra("pdf", pdf).putExtra("name", name));
                                return;
                            }
                            startActivity(
                                    new Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(uri, type)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                        } catch (Exception e) {
                            Toast.makeText(Main.this, "Aucun lecteur disponible", Toast.LENGTH_SHORT)
                                    .show();
                        }
                    });
        }

        @JavascriptInterface
        public void deleteDoc(String id) {
            if (id == null || !id.matches(DOC_ID)) return;
            new File(getFilesDir(), id).delete();
            getSharedPreferences("docTypes", 0).edit().remove(id).apply();
            getSharedPreferences("docNames", 0).edit().remove(id).apply();
        }

        /** Analyse par un serveur Ollama personnel. */
        @JavascriptInterface
        public void model(String address, String model, String request, String token) {
            new Thread(() -> answer(token, () -> Ai.ollama(address, model, request))).start();
        }

        /** Analyse par l'API Claude avec la clé enregistrée sur le téléphone. */
        @JavascriptInterface
        public void claude(String model, String request, String token) {
            new Thread(() -> answer(token, () -> Ai.claude(Main.this, model, request))).start();
        }

        /** Analyse par Muse (Meta Model API) avec la clé enregistrée sur le téléphone. */
        @JavascriptInterface
        public void muse(String model, String request, String token) {
            new Thread(() -> answer(token, () -> Ai.muse(Main.this, model, request))).start();
        }

        @JavascriptInterface
        public boolean museKey(String key) {
            try {
                if (key == null || key.trim().isEmpty()) Secrets.remove(Main.this, "muse");
                else Secrets.put(Main.this, "muse", key.trim());
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public boolean museReady() {
            return Secrets.has(Main.this, "muse");
        }

        @JavascriptInterface
        public boolean claudeKey(String key) {
            try {
                if (key == null || key.trim().isEmpty()) Secrets.remove(Main.this, "claude");
                else Secrets.put(Main.this, "claude", key.trim());
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public boolean claudeReady() {
            return Secrets.has(Main.this, "claude");
        }

        @JavascriptInterface
        public void vault() {
            runOnUiThread(() -> startActivity(new Intent(Main.this, Vault.class)));
        }

        /** Programme (when > 0) ou annule (when = 0) le rappel d'une tâche. */
        @JavascriptInterface
        public void alarm(int id, long when, String title, String repeat) {
            Reminder.set(Main.this, id, when, title, repeat);
            if (when > 0) askNotifications();
        }

        @JavascriptInterface
        public void access(String type) {
            runOnUiThread(
                    () -> {
                        try {
                            if ("usage".equals(type))
                                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                            else if ("calendar".equals(type))
                                requestPermissions(
                                        new String[] {Manifest.permission.READ_CALENDAR}, 3);
                            else if ("event".equals(type))
                                startActivity(
                                        new Intent(
                                                Intent.ACTION_INSERT,
                                                CalendarContract.Events.CONTENT_URI));
                            else if ("notifications".equals(type)) askNotifications();
                        } catch (Exception ignored) {
                        }
                    });
        }

        @JavascriptInterface
        public String agenda() {
            long now = System.currentTimeMillis();
            JSONArray events = Briefing.events(Main.this, now, now + 86400000L, 20);
            return events == null ? "null" : events.toString();
        }

        @JavascriptInterface public void addEventOn(long when) {
            runOnUiThread(() -> {
                try { startActivity(new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,when)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,when+3600000)); }
                catch (ActivityNotFoundException e) { js("toast('Application calendrier indisponible')"); }
            });
        }
        @JavascriptInterface public String calendars() {
            if (checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return "null";
            java.util.Set<String> hidden = getSharedPreferences("calendarView",0)
                    .getStringSet("hidden", java.util.Collections.emptySet());
            JSONArray out = new JSONArray();
            try (Cursor rows = getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{"_id","calendar_displayName","account_name"}, null, null, "account_name, calendar_displayName")) {
                while (rows != null && rows.moveToNext()) out.put(new JSONArray().put(rows.getString(0))
                        .put(rows.getString(1)).put(rows.getString(2)).put(!hidden.contains(rows.getString(0))));
            } catch (Exception e) { return "null"; }
            return out.toString();
        }
        /** Tâches dans Google Agenda : autorisation et agenda choisi. */
        @JavascriptInterface
        public String taskCalendar() {
            try {
                return TaskCalendar.status(Main.this).toString();
            } catch (org.json.JSONException e) {
                return "null";
            }
        }

        /** Agendas où Yellow peut écrire : [id, nom, compte, Google ?], Google d'abord. */
        @JavascriptInterface
        public String taskCalendars() {
            return TaskCalendar.writable(Main.this).toString();
        }

        /** Demande la lecture et l'écriture de l'agenda ; la page reçoit gcalAllowed(ok). */
        @JavascriptInterface
        public void taskCalendarAccess() {
            runOnUiThread(
                    () -> {
                        if (TaskCalendar.allowed(Main.this)) js("gcalAllowed(true)");
                        else
                            requestPermissions(
                                    new String[] {
                                        Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR
                                    },
                                    REQ_TASK_CALENDAR);
                    });
        }

        /** Agenda où écrire les tâches (id &lt; 0 : arrêt). */
        @JavascriptInterface
        public void taskCalendarSet(long id, String name) {
            TaskCalendar.choose(Main.this, id, name);
        }

        /** Rendez-vous de la tâche task : identifiant, ou -1 en cas d'échec. */
        @JavascriptInterface
        public long taskEvent(long event, int task, String title, long start) {
            return TaskCalendar.put(Main.this, event, task, title, start);
        }

        @JavascriptInterface
        public boolean taskEventRemove(long event, int task) {
            return TaskCalendar.remove(Main.this, event, task);
        }

        @JavascriptInterface public boolean saveCalendarVisibility(String choices) {
            android.content.SharedPreferences prefs=getSharedPreferences("calendarView",0);
            java.util.Set<String> hidden=new java.util.HashSet<>(prefs.getStringSet("hidden",java.util.Collections.emptySet()));
            try {
                JSONObject selection=new JSONObject(choices);
                java.util.Iterator<String> ids=selection.keys();
                while(ids.hasNext()) {
                    String id=ids.next();
                    if(!id.matches("[0-9]+")) return false;
                    if(selection.getBoolean(id)) hidden.remove(id); else hidden.add(id);
                }
                return prefs.edit().putStringSet("hidden",hidden).commit();
            } catch (org.json.JSONException e) { return false; }
        }
        @JavascriptInterface public String monthEvents(long start, long end) {
            if (end <= start || end-start > 35L*86400000L) return "[]";
            JSONArray events = Briefing.events(Main.this,start,end,Integer.MAX_VALUE);
            return events == null ? "null" : events.toString();
        }

        @JavascriptInterface
        public String usage(int days) {
            return usageStats(days);
        }

        /** Lance la dictée vocale d'Android (sans permission micro pour l'application). */
        @JavascriptInterface
        public void listen(String token) {
            runOnUiThread(
                    () -> {
                        dictationToken = token;
                        Intent i =
                                new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                        .putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "Je t’écoute");
                        try {
                            startActivityForResult(i, REQ_DICTATION);
                        } catch (ActivityNotFoundException e) {
                            js("dictated(" + quote(token) + ",null,true)");
                        }
                    });
        }

        /** Briefing quotidien : heure < 0 pour le désactiver. */
        @JavascriptInterface
        public void briefing(int hour, int minute) {
            briefingSet(hour, minute, Briefing.wake(Main.this));
        }

        /** Briefing à heure fixe, ou au réveil du téléphone avec cette heure en secours. */
        @JavascriptInterface
        public void briefingSet(int hour, int minute, boolean wake) {
            Briefing.configure(Main.this, hour, minute, wake);
            if (hour >= 0) askNotifications();
        }

        /** Réglage du briefing, prochain envoi et prochain réveil Yellow. */
        @JavascriptInterface
        public String briefingInfo() {
            try {
                return new JSONObject()
                        .put("time", Briefing.time(Main.this))
                        .put("wake", Briefing.wake(Main.this))
                        .put("next", getSharedPreferences("briefing", 0).getLong("next", 0))
                        .put("alarm", Radio.nextAlarm(Main.this))
                        .toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        /** Ouvre un podcast de la routine (lien https) dans son application ou le navigateur. */
        @JavascriptInterface
        public String openMedia(String url) {
            if (!Routine.httpsLink(url)) return "Lien invalide : il doit commencer par https://";
            try {
                startActivity(
                        new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return "";
            } catch (ActivityNotFoundException e) {
                return "Aucune application ne peut ouvrir ce lien";
            }
        }

        /** Applications que la page peut ouvrir : identifiant → paquet (déclaré dans queries). */
        private String appPackage(String id) {
            if ("deezer".equals(id)) return "deezer.android.app";
            if ("redtv".equals(id)) return "com.sfr.android.redtv";
            if ("gymglish".equals(id)) return "com.gymglish.ggmobile";
            if ("duocards".equals(id)) return "com.duocards.app";
            if ("lidl".equals(id)) return "com.lidl.eci.lidlplus";
            if ("wallet".equals(id)) return "com.google.android.apps.walletnfcrel";
            return null;
        }

        @JavascriptInterface
        public boolean appInstalled(String id) {
            String pkg = appPackage(id);
            return pkg != null && getPackageManager().getLaunchIntentForPackage(pkg) != null;
        }

        /**
         * Ouvre une application connue, ou sa page du Play Store si elle n'est pas installée.
         * Renvoie "" (ouverte), "store" (Play Store) ou une erreur.
         */
        @JavascriptInterface
        public String openApp(String id) {
            String pkg = appPackage(id);
            if (pkg == null) return "Application inconnue";
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            try {
                if (launch != null) {
                    startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return "";
                }
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // désinstallée entre-temps : Play Store
            }
            for (String store : new String[] {"market://details?id=", "https://play.google.com/store/apps/details?id="}) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(store + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return "store";
                } catch (ActivityNotFoundException ignored) {
                    // essayer l'adresse suivante
                }
            }
            return "Ni l'application ni le Play Store ne sont disponibles";
        }

        // ---- Réveil Yellow et actualités (voir Radio, Player, Ring) --------------------------

        /** Réglage du réveil Yellow, prochaine sonnerie, autorisations et état de la lecture. */
        @JavascriptInterface
        public String wake() {
            try {
                android.app.NotificationManager nm =
                        getSystemService(android.app.NotificationManager.class);
                return Radio.json(Main.this)
                        .put("exact", Radio.exactAllowed(Main.this))
                        .put("fullScreen", Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent())
                        .put("notifications", nm.areNotificationsEnabled())
                        .put(
                                "battery",
                                getSystemService(android.os.PowerManager.class)
                                        .isIgnoringBatteryOptimizations(getPackageName()))
                        .put("state", Player.state)
                        .toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        /** Enregistre et programme le réveil ; renvoie "" ou une erreur. */
        @JavascriptInterface
        public String wakeSet(String json) {
            try {
                String error = Radio.set(Main.this, new JSONObject(json));
                if (error.isEmpty()) askNotifications();
                return error;
            } catch (Exception e) {
                return "Réglage du réveil invalide";
            }
        }

        @JavascriptInterface
        public void wakeRemove(int id) {
            Radio.remove(Main.this, id);
        }

        /** Rétablit la sonnerie ignorée (annonce 30 minutes avant) du réveil id. */
        @JavascriptInterface
        public void wakeUnskip(int id) {
            Radio.unskip(Main.this, id);
        }

        /** Fait sonner le réveil id tout de suite (essai), sans toucher à la programmation. */
        @JavascriptInterface
        public void wakeTest(int id) {
            askNotifications();
            runOnUiThread(
                    () -> {
                        try {
                            startForegroundService(
                                    new Intent(Main.this, Player.class)
                                            .setAction(Player.RING)
                                            .putExtra("id", id)
                                            .putExtra("test", true));
                            startActivity(new Intent(Main.this, Ring.class));
                        } catch (RuntimeException e) {
                            Toast.makeText(Main.this, "Essai impossible", Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        // ---- Minuteur (voir Countdown) ; le chronomètre vit dans la page ---------------------

        /** État du minuteur : {end, left, total, label, exact, notifications}. */
        @JavascriptInterface
        public String timer() {
            try {
                return new JSONObject(Countdown.json(Main.this))
                        .put(
                                "notifications",
                                getSystemService(android.app.NotificationManager.class)
                                        .areNotificationsEnabled())
                        .toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        /** Lance le minuteur ({ms, label}) ; renvoie "" ou une erreur. */
        @JavascriptInterface
        public String timerStart(String json) {
            try {
                JSONObject o = new JSONObject(json);
                String error = Countdown.start(Main.this, o.optLong("ms"), o.optString("label", ""));
                if (error.isEmpty()) askNotifications();
                return error;
            } catch (Exception e) {
                return "Durée invalide";
            }
        }

        @JavascriptInterface
        public void timerPause() {
            Countdown.pause(Main.this);
        }

        @JavascriptInterface
        public void timerResume() {
            Countdown.resume(Main.this);
        }

        @JavascriptInterface
        public void timerCancel() {
            Countdown.cancel(Main.this);
        }

        /** Choisit les actualités du réveil (adresse vide : journal d'Europe 1) ; "" ou erreur. */
        @JavascriptInterface
        public String newsSet(String feed, String name) {
            return Radio.source(Main.this, feed, name);
        }

        /** Écoute tout de suite le dernier épisode d'une source (vide : celle du réveil). */
        @JavascriptInterface
        public String newsPlay(String feed, String name) {
            if (feed == null || feed.isEmpty()) {
                feed = Radio.feed(Main.this);
                name = Radio.feedName(Main.this);
            }
            if (!News.webLink(feed)) return "Choisis d’abord les actualités";
            try {
                startForegroundService(
                        new Intent(Main.this, Player.class)
                                .setAction(Player.NEWS)
                                .putExtra("feed", feed)
                                .putExtra("name", name == null ? "" : name));
                askNotifications();
                return "";
            } catch (RuntimeException e) {
                return "Lecture impossible";
            }
        }

        @JavascriptInterface
        public void newsStop() {
            if (Player.state == Player.IDLE) return;
            try {
                startForegroundService(new Intent(Main.this, Player.class).setAction(Player.END));
            } catch (RuntimeException ignored) {
            }
        }

        /** Recherche d'émissions ; la page reçoit newsFound(token, liste, erreur). */
        @JavascriptInterface
        public void newsSearch(String term, String token) {
            new Thread(
                            () -> {
                                String list = "[]", error = "";
                                try {
                                    list = Radio.search(term);
                                } catch (IllegalArgumentException e) {
                                    error = e.getMessage();
                                } catch (IOException e) {
                                    error = Radio.message(e);
                                } catch (Exception e) {
                                    error = "Recherche impossible : vérifie la connexion";
                                }
                                js(
                                        "newsFound("
                                                + quote(token)
                                                + ","
                                                + quote(list)
                                                + ","
                                                + quote(error)
                                                + ")");
                            })
                    .start();
        }

        /** Vérifie une source (flux, lien Apple Podcasts, direct) ; newsChecked(token, json). */
        @JavascriptInterface
        public void newsCheck(String url, String token) {
            new Thread(
                            () ->
                                    js(
                                            "newsChecked("
                                                    + quote(token)
                                                    + ","
                                                    + quote(Radio.check(url))
                                                    + ")"))
                    .start();
        }

        /** Réglages Android utiles au réveil : exact, fullScreen, notifications, battery. */
        @JavascriptInterface
        public void wakeAccess(String kind) {
            Uri pkg = Uri.parse("package:" + getPackageName());
            Intent i;
            if ("exact".equals(kind) && Build.VERSION.SDK_INT >= 31)
                i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg);
            else if ("fullScreen".equals(kind) && Build.VERSION.SDK_INT >= 34)
                i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg);
            else if ("notifications".equals(kind))
                i =
                        new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            else i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg);
            Intent go = i;
            runOnUiThread(
                    () -> {
                        try {
                            startActivity(go);
                        } catch (ActivityNotFoundException e) {
                            try {
                                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
                            } catch (ActivityNotFoundException ignored) {
                            }
                        }
                    });
        }

        @JavascriptInterface
        public String briefingTime() {
            return Briefing.time(Main.this);
        }

        /** Couleur claire de la barre d'état, assortie au fond de la page (« #rrggbb »). */
        @JavascriptInterface
        public void statusColor(String hex) {
            if (hex == null || !hex.matches("#[0-9a-fA-F]{6}")) return;
            int color = Color.parseColor(hex);
            runOnUiThread(() -> getWindow().setStatusBarColor(color));
        }

        /** Raccourci de la carte MT5 : « ok », ou « absent » si Tailscale n'est pas installé. */
        @JavascriptInterface
        public String tailscaleRestart() {
            if (!Tailscale.installed(Main.this)) return "absent";
            runOnUiThread(() -> Tailscale.restart(Main.this, () -> resumed));
            return "ok";
        }

        @JavascriptInterface
        public void briefingNow() {
            askNotifications();
            Briefing.post(Main.this);
        }

        /** Résumé que la page tient à jour pour le briefing. */
        @JavascriptInterface
        public void snapshot(String json) {
            getSharedPreferences("briefing", 0).edit().putString("snapshot", json).apply();
        }

        @JavascriptInterface
        public void backup(String password, String data, String docIds) {
            if (password == null || password.length() < 8 || data == null) {
                js("backupDone(false," + quote("Mot de passe de 8 caractères minimum") + ")");
                return;
            }
            runOnUiThread(
                    () -> {
                        pendingPassword = password.toCharArray();
                        pendingBackup = data;
                        pendingDocIds = docIds == null ? "[]" : docIds;
                        String day =
                                new SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE)
                                        .format(new Date());
                        Intent i =
                                new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                        .addCategory(Intent.CATEGORY_OPENABLE)
                                        .setType("application/octet-stream")
                                        .putExtra(
                                                Intent.EXTRA_TITLE,
                                                "yellow-assistant-" + day + ".yab");
                        startActivityForResult(i, REQ_BACKUP);
                    });
        }

        @JavascriptInterface
        public void restoreShared(String password) {
            runOnUiThread(() -> {
                Uri uri = sharedBackup;
                sharedBackup = null;
                if (uri == null || password == null || password.isEmpty()) {
                    js("restoreFailed('Partage de nouveau la sauvegarde.')");
                    return;
                }
                pendingPassword = password.toCharArray();
                readBackup(uri);
            });
        }

        @JavascriptInterface
        public void restore(String password) {
            if (password == null || password.isEmpty()) {
                js("restoreFailed(" + quote("Mot de passe requis") + ")");
                return;
            }
            runOnUiThread(
                    () -> {
                        pendingPassword = password.toCharArray();
                        startActivityForResult(
                                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                        .addCategory(Intent.CATEGORY_OPENABLE)
                                        .setType("*/*"),
                                REQ_RESTORE);
                    });
        }

        /** Données d'une sauvegarde déchiffrée, remises une seule fois à la page. */
        @JavascriptInterface
        public String restoredData() {
            String data = restoredData;
            restoredData = null;
            return data;
        }

        // ---- Comptes reliés -------------------------------------------------------------

        /**
         * État de chaque connexion. Aucun mot de passe ni jeton n'est renvoyé. Chaque partie échoue
         * seule : une erreur de la santé ne doit pas masquer MT5 (et bloquer sa relève).
         */
        @JavascriptInterface
        public String accounts() {
            JSONObject o = new JSONObject();
            try {
                o.put("mail", Mail.accounts(Main.this));
            } catch (Exception ignored) {
            }
            try {
                String report = Relay.last(Main.this);
                o.put(
                        "relay",
                        new JSONObject()
                                .put("paired", Relay.paired(Main.this))
                                .put("checked", Relay.checked(Main.this))
                                .put("error", Relay.error(Main.this))
                                .put("report", report == null ? JSONObject.NULL : new JSONObject(report)));
            } catch (Exception ignored) {
            }
            try {
                o.put("v10", V10.status(Main.this));
            } catch (Exception ignored) {
            }
            try {
                o.put("health", Health.status(Main.this));
            } catch (Exception ignored) {
            }
            try {
                o.put(
                        "calendar",
                        checkSelfPermission(Manifest.permission.READ_CALENDAR)
                                == PackageManager.PERMISSION_GRANTED);
                o.put("claude", Secrets.has(Main.this, "claude"));
                o.put(
                        "background",
                        getSystemService(android.os.PowerManager.class)
                                .isIgnoringBatteryOptimizations(getPackageName()));
            } catch (Exception ignored) {
            }
            return o.toString();
        }

        /** Vérifie puis enregistre une boîte IMAP ; la page reçoit mailAdded(token, erreur). */
        @JavascriptInterface
        public void mailAdd(
                String provider, String email, String password, String host, int port, String space, String token) {
            new Thread(
                            () -> {
                                String error = Mail.add(Main.this, provider, email, password, host, port, space);
                                try {
                                    if (error.isEmpty()) Mail.sync(Main.this);
                                } catch (RuntimeException ignored) {
                                    // la relève suivante réessaiera
                                }
                                js("mailAdded(" + quote(token) + "," + quote(error) + ")");
                            })
                    .start();
        }

        @JavascriptInterface
        public void mailRemove(String id) {
            Mail.remove(Main.this, id);
        }

        @JavascriptInterface
        public void mailSpace(String id, String space) {
            Mail.setSpace(Main.this, id, space);
        }

        /** Connexion Outlook : ouvre la page de connexion Microsoft. Renvoie une erreur ou "". */
        @JavascriptInterface
        public String outlook(String email, String clientId, String space) {
            try {
                String url = OAuth.start(Main.this, email, clientId, space);
                runOnUiThread(() -> browse(url));
                return "";
            } catch (IllegalArgumentException e) {
                return e.getMessage();
            } catch (Exception e) {
                return "Connexion impossible";
            }
        }

        /** Messages relevés après le numéro since. */
        @JavascriptInterface
        public String mails(long since) {
            return Mail.since(Main.this, since);
        }

        /** Relève le bilan MT5 seul (rapide) ; la page reçoit mt5Synced(token). */
        @JavascriptInterface
        public void mt5Sync(String token) {
            new Thread(
                            () -> {
                                Sync.mt5(Main.this);
                                js("mt5Synced(" + quote(token) + ")");
                            })
                    .start();
        }

        /** Marché MT5 fermé (week-end) : la page ne relève plus le bilan chaque minute. */
        @JavascriptInterface
        public boolean marketClosed() {
            return SyncRules.marketClosed(System.currentTimeMillis());
        }

        /** Relève tout maintenant ; la page reçoit synced(token). */
        @JavascriptInterface
        public void sync(String token) {
            new Thread(
                            () -> {
                                Sync.run(Main.this, false);
                                js("synced(" + quote(token) + ")");
                            })
                    .start();
        }

        @JavascriptInterface
        public String relayCode() {
            try {
                return Relay.code(Main.this);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void relayReset() {
            Relay.reset(Main.this);
        }

        /** Widget : compte lu par YellowBrief ({separate, manual}), puis mise à jour. */
        @JavascriptInterface
        public void widgetSet(String json) {
            QuickAdd.settings(Main.this, json);
        }

        @JavascriptInterface
        public String mt5() {
            String report = V10.configured(Main.this) ? V10.last(Main.this) : Relay.last(Main.this);
            return report == null ? "null" : report;
        }

        /** Relie le tableau ClaudeV10 ; la page reçoit v10Ready(token, erreur). */
        @JavascriptInterface
        public void v10Connect(String address, String password, String token) {
            new Thread(
                            () -> {
                                String error = V10.connect(Main.this, address, password);
                                js("v10Ready(" + quote(token) + "," + quote(error) + ")");
                            })
                    .start();
        }

        /** Met des mails à la corbeille de leur boîte ; la page reçoit mailDeleted(token, résultat). */
        @JavascriptInterface
        public void mailDelete(String ids, String token) {
            new Thread(
                            () ->
                                    js(
                                            "mailDeleted("
                                                    + quote(token)
                                                    + ","
                                                    + quote(Mail.trash(Main.this, ids))
                                                    + ")"))
                    .start();
        }

        /** Météo enregistrée : {place, data (réponse Open-Meteo), t, error}. */
        @JavascriptInterface
        public String weather() {
            return Weather.json(Main.this);
        }

        /** Recherche de ville ; la page reçoit weatherFound(token, liste, erreur). */
        @JavascriptInterface
        public void weatherSearch(String name, String token) {
            new Thread(
                            () -> {
                                String list = "[]", error = "";
                                try {
                                    list = Weather.search(name);
                                } catch (IllegalArgumentException e) {
                                    error = e.getMessage();
                                } catch (Exception e) {
                                    error = "Recherche impossible : vérifie la connexion";
                                }
                                js(
                                        "weatherFound("
                                                + quote(token)
                                                + ","
                                                + quote(list)
                                                + ","
                                                + quote(error)
                                                + ")");
                            })
                    .start();
        }

        /** Choisit la ville et relève ses prévisions ; la page reçoit weatherReady(token, erreur). */
        @JavascriptInterface
        public void weatherSet(String name, double lat, double lon, String token) {
            new Thread(
                            () -> {
                                String error =
                                        Weather.place(Main.this, name, lat, lon)
                                                ? Weather.refresh(Main.this, true)
                                                : "Ville invalide";
                                js("weatherReady(" + quote(token) + "," + quote(error) + ")");
                            })
                    .start();
        }

        @JavascriptInterface
        public void weatherRefresh(String token) {
            new Thread(
                            () ->
                                    js(
                                            "weatherReady("
                                                    + quote(token)
                                                    + ","
                                                    + quote(Weather.refresh(Main.this, true))
                                                    + ")"))
                    .start();
        }

        @JavascriptInterface
        public boolean locationAllowed() {
            return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
        }

        /** Météo de la position actuelle ; demande l'autorisation la première fois. */
        @JavascriptInterface
        public void weatherLocate(String token) {
            if (locationAllowed()) {
                locate(token);
                return;
            }
            locateToken = token;
            runOnUiThread(
                    () ->
                            requestPermissions(
                                    new String[] {Manifest.permission.ACCESS_COARSE_LOCATION},
                                    REQ_LOCATION));
        }

        @JavascriptInterface
        public void weatherRemove() {
            Weather.remove(Main.this);
        }

        @JavascriptInterface
        public void v10Remove() {
            V10.remove(Main.this);
        }

        // ---- Sheet TurboTracker : scores Samsung Health du matin (voir Turbo) ----------------

        /** État : {configured, name, pending, sent, error}. */
        @JavascriptInterface
        public String turbo() {
            return Turbo.json(Main.this);
        }

        /** Script Apps Script à coller, pour le Sheet donné par son lien ; "" si lien invalide. */
        @JavascriptInterface
        public String turboScript(String sheet) {
            return Turbo.script(Main.this, sheet);
        }

        /** Relie l'application Web ; la page reçoit turboReady(token, erreur). */
        @JavascriptInterface
        public void turboConnect(String url, String sheet, String token) {
            new Thread(
                            () -> {
                                String error = Turbo.connect(Main.this, url, sheet);
                                js("turboReady(" + quote(token) + "," + quote(error) + ")");
                            })
                    .start();
        }

        /** Scores du jour date envoyés au Sheet ; la page reçoit turboSent(token, erreur). */
        @JavascriptInterface
        public void turboScores(String date, String sleep, String energy, String token) {
            new Thread(
                            () -> {
                                String error = Turbo.queue(Main.this, date, sleep, energy);
                                js("turboSent(" + quote(token) + "," + quote(error) + ")");
                            })
                    .start();
        }

        @JavascriptInterface
        public void turboRemove() {
            Turbo.remove(Main.this);
        }

        /** Texte du presse-papiers (bouton « Coller » de l'assistant mail). */
        @JavascriptInterface
        public String paste() {
            try {
                android.content.ClipboardManager clip =
                        (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (clip == null || !clip.hasPrimaryClip() || clip.getPrimaryClip().getItemCount() == 0) return "";
                CharSequence text = clip.getPrimaryClip().getItemAt(0).coerceToText(Main.this);
                return text == null ? "" : text.toString().trim();
            } catch (Exception e) {
                return "";
            }
        }

        /** Partage un texte (code de jumelage) vers une autre application. */
        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(
                    () ->
                            startActivity(
                                    Intent.createChooser(
                                            new Intent(Intent.ACTION_SEND)
                                                    .setType("text/plain")
                                                    .putExtra(Intent.EXTRA_TEXT, text),
                                            "Envoyer le code")));
        }

        @JavascriptInterface
        public void copy(String text) {
            runOnUiThread(
                    () -> {
                        android.content.ClipboardManager clip =
                                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        clip.setPrimaryClip(android.content.ClipData.newPlainText("Yellow", text));
                        Toast.makeText(Main.this, "Copié", Toast.LENGTH_SHORT).show();
                    });
        }

        /** Demande l'accès Health Connect (Android 14+). */
        @JavascriptInterface
        public void healthAsk() {
            runOnUiThread(
                    () -> {
                        if (Health.available(Main.this)) requestPermissions(Health.request(), REQ_HEALTH);
                        else
                            Toast.makeText(
                                            Main.this,
                                            "Health Connect nécessite Android 14 ou ultérieur",
                                            Toast.LENGTH_LONG)
                                    .show();
                    });
        }

        /** Réglages Health Connect de Yellow (pour accorder un accès refusé auparavant). */
        @JavascriptInterface
        public void healthSettings() {
            runOnUiThread(
                    () -> {
                        try {
                            startActivity(
                                    new Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
                                            .putExtra(Intent.EXTRA_PACKAGE_NAME, getPackageName()));
                        } catch (Exception e) {
                            try {
                                startActivity(new Intent("android.health.connect.action.HEALTH_HOME_SETTINGS"));
                            } catch (Exception ignored) {
                            }
                        }
                    });
        }

        @JavascriptInterface
        public String health() {
            String data = Health.cached(Main.this);
            return data == null ? "null" : data;
        }

        @JavascriptInterface
        public void healthRefresh(String token) {
            refreshHealth(token);
        }

        /** Ouvre une page d'aide d'un site connu (liste fermée) dans le navigateur. */
        @JavascriptInterface
        public void openLink(String url) {
            Uri uri = Uri.parse(url == null ? "" : url);
            if (!"https".equals(uri.getScheme()) || !LINK_HOSTS.contains(uri.getHost())) return;
            runOnUiThread(() -> browse(url));
        }
    }

    interface Call {
        String run() throws Exception;
    }

    /** Renvoie à la page la réponse d'un modèle, ou un message d'erreur lisible. */
    void answer(String token, Call call) {
        try {
            js("modelResult(" + quote(token) + "," + quote(call.run()) + ")");
        } catch (Ai.Failure f) {
            js("modelResult(" + quote(token) + ",null," + quote(f.getMessage()) + ")");
        } catch (Exception e) {
            js("modelResult(" + quote(token) + ",null)");
        }
    }

    /** Temps passé par application depuis minuit (days = 1) ou sur 7 jours. */
    String usageStats(int days) {
        AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        if (ops.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        getPackageName())
                != AppOpsManager.MODE_ALLOWED) return "null";
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DATE, days == 7 ? -6 : 0);
        long start = cal.getTimeInMillis();
        long now = System.currentTimeMillis();
        UsageStatsManager manager = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        UsageEvents events = manager.queryEvents(start - 86400000L, now);
        Map<String, Long> totals = new HashMap<>();
        String active = null;
        long since = start;
        UsageEvents.Event e = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(e);
            int type = e.getEventType();
            boolean resumed = type == UsageEvents.Event.ACTIVITY_RESUMED;
            boolean paused =
                    type == UsageEvents.Event.ACTIVITY_PAUSED
                            && e.getPackageName().equals(active);
            boolean screenOff = type == 15 || type == 26; // écran éteint, arrêt du téléphone
            if (resumed || paused || screenOff) {
                long at = Math.max(start, e.getTimeStamp());
                if (active != null)
                    totals.put(active, totals.getOrDefault(active, 0L) + Math.max(0, at - since));
                active = resumed ? e.getPackageName() : null;
                since = at;
            }
        }
        if (active != null) totals.put(active, totals.getOrDefault(active, 0L) + now - since);
        JSONArray out = new JSONArray();
        PackageManager pm = getPackageManager();
        for (Map.Entry<String, Long> entry : totals.entrySet()) {
            if (entry.getValue() <= 0) continue;
            String name = entry.getKey();
            try {
                name = pm.getApplicationLabel(pm.getApplicationInfo(name, 0)).toString();
            } catch (Exception ignored) {
            }
            out.put(new JSONArray().put(name).put(entry.getValue()));
        }
        return out.toString();
    }
}
