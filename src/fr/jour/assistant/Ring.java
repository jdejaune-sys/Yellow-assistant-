package fr.jour.assistant;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Écran du réveil Yellow et du minuteur, affiché par-dessus l'écran de verrouillage : l'heure,
 * « Arrêter » (puis les actualités si le réveil les lance) et, pour un réveil, « Répéter » après
 * sa durée de répétition. Le son vient de {@link Player}.
 */
public class Ring extends Activity {
    static final int YELLOW = 0xFFF2A900, INK = 0xFF1B1B1F;
    private static WeakReference<Ring> current = new WeakReference<>(null);
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView clock;
    private boolean located;
    private final Runnable tick =
            new Runnable() {
                @Override
                public void run() {
                    clock.setText(Player.hm(System.currentTimeMillis()));
                    main.postDelayed(this, 15000);
                }
            };

    /** Ferme l'écran du réveil s'il est ouvert (arrêt, répétition ou fin de sonnerie). */
    static void close() {
        Ring r = current.get();
        if (r != null) r.runOnUiThread(r::finish);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(LinearLayout p, String s, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(INK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private Button pill(LinearLayout p, String s, boolean filled, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, filled ? 24 : 19);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextColor(filled ? YELLOW : INK);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(40));
        bg.setColor(filled ? INK : Color.TRANSPARENT);
        if (!filled) bg.setStroke(dp(2), INK);
        b.setBackground(bg);
        b.setStateListAnimator(null);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(filled ? 80 : 60));
        lp.topMargin = dp(14);
        p.addView(b, lp);
        return b;
    }

    private void send(String action) {
        try {
            startForegroundService(new Intent(this, Player.class).setAction(action));
        } catch (RuntimeException ignored) {
            // service indisponible : l'écran se ferme tout de même
        }
        finish();
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        current = new WeakReference<>(this);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(YELLOW);
        getWindow().setNavigationBarColor(YELLOW);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(YELLOW);
        root.setPadding(dp(28), dp(56), dp(28), dp(40));
        boolean timer = Player.timer;
        int id = Player.alarm;
        String name = Player.label == null ? "" : Player.label;
        text(root, timer ? "Minuteur terminé" : name.isEmpty() ? "Réveil" : name, 22, false);
        clock = text(root, Player.hm(System.currentTimeMillis()), 96, true);
        String day = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(new Date());
        text(root, Character.toUpperCase(day.charAt(0)) + day.substring(1), 20, false);
        String then = "";
        if (timer && !name.isEmpty()) then = name;
        else if (!timer && Radio.news(this, id)) then = "Puis : " + Radio.feedName(this);
        if (!then.isEmpty()) {
            TextView next = text(root, then, 18, false);
            next.setPadding(0, dp(28), 0, 0);
        }
        root.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        pill(root, "Arrêter", true, v -> send(Player.STOP));
        if (!timer)
            pill(
                    root,
                    "Répéter dans " + Radio.snoozeMinutes(this, id) + " min",
                    false,
                    v -> send(Player.SNOOZE));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        main.post(tick);
        // Réveil affiché : la météo prend la position du moment (une fois par sonnerie).
        if (!located && !Player.timer) {
            located = true;
            Weather.wake(this);
        }
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(tick);
        super.onPause();
    }

    /** Le retour ne coupe pas le réveil : il faut choisir Arrêter ou Répéter. */
    @Override
    public void onBackPressed() {}

    @Override
    protected void onDestroy() {
        if (current.get() == this) current.clear();
        super.onDestroy();
    }
}
