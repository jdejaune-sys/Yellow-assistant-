package fr.jour.assistant;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Widget d'écran d'accueil, sur fond transparent : l'heure, la date et la prochaine alarme, le
 * solde MT5, le résultat des positions en cours et les scores de sommeil et d'énergie, puis
 * l'ajout rapide (tâche, dictée, courses, note) et le bouton ⟳ (relance de Tailscale et relève MT5,
 * {@link Reconnect}). Mis à jour par la relève de fond, la lecture de la santé, le changement
 * d'alarme et la page (compte YellowBrief sans tableau, scores saisis à la main).
 */
public class QuickAdd extends AppWidgetProvider {
    static final String[] ACTIONS = {"task", "voice", "buy", "note"};
    static final String PREFS = "widget";
    /** Couleurs lisibles sur le fond d'écran (texte blanc ombré). */
    static final int GREEN = 0xFF8CF5A5, RED = 0xFFFF9C94, LABEL = 0xD9FFFFFF;
    static final long RECENT_MS = 36 * 3600 * 1000L;
    /**
     * Relève MT5 du widget, téléphone allumé : 15 minutes après la dernière relève MT5 (page, widget
     * ou relève de fond), à la réouverture du marché le week-end ({@link SyncRules#tickAt}).
     */
    static final String TICK = "fr.jour.assistant.WIDGET_TICK";
    /** Relève MT5 immédiate du bouton ⟳, après la relance de Tailscale (extra « vpn »). */
    static final String NOW = "fr.jour.assistant.WIDGET_NOW";

    private static int id(Context c, String name) {
        return c.getResources().getIdentifier(name, "id", c.getPackageName());
    }

    private static PendingIntent open(Context c, String quick, int code) {
        Intent i =
                new Intent(c, Main.class)
                        .putExtra("quick", quick)
                        .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK
                                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(
                c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Met à jour les widgets posés ; ne lève jamais d'exception (appelé depuis la relève). */
    static void refresh(Context c) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(c);
            int[] ids = manager.getAppWidgetIds(new ComponentName(c, QuickAdd.class));
            if (ids != null && ids.length > 0) {
                update(c, manager, ids);
                tick(c);
            }
        } catch (RuntimeException ignored) {
            // widget indisponible : il sera redessiné à la prochaine mise à jour
        }
    }

    /**
     * Prochaine relève du widget. Alarme non réveillante : elle part à l'heure quand le téléphone
     * sert, sinon dès qu'il se rallume, pour que le widget soit à jour quand on le regarde (la
     * relève de fond de 15 minutes peut être retardée par Android). Reprogrammée à chaque mise à
     * jour : 15 minutes après la dernière relève MT5, donc jamais en double avec la relève de fond.
     */
    static void tick(Context c) {
        tick(c, SyncRules.tickAt(Sync.lastMt5(c), System.currentTimeMillis()));
    }

    /** Prochaine relève du widget à l'heure at (téléphone allumé). */
    static void tick(Context c, long at) {
        try {
            if (!V10.configured(c) && !Relay.paired(c)) return;
            AlarmManager am = c.getSystemService(AlarmManager.class);
            PendingIntent pi =
                    PendingIntent.getBroadcast(
                            c,
                            7500,
                            new Intent(c, QuickAdd.class).setAction(TICK),
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            if (am != null) am.set(AlarmManager.RTC, at, pi);
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (NOW.equals(intent.getAction())) {
            Context app = c.getApplicationContext();
            boolean vpn = intent.getBooleanExtra("vpn", false);
            PendingResult done = goAsync();
            new Thread(
                            () -> {
                                try {
                                    now(app, vpn);
                                } finally {
                                    done.finish();
                                }
                            })
                    .start();
            return;
        }
        if (!TICK.equals(intent.getAction())) {
            super.onReceive(c, intent);
            return;
        }
        Context app = c.getApplicationContext();
        PendingResult done = goAsync();
        new Thread(
                        () -> {
                            try {
                                long now = System.currentTimeMillis();
                                // Économie d'énergie : pas de relève, nouvel essai dans 15 minutes.
                                // Marché fermé : prochain essai à la réouverture. Une relève de moins
                                // de 10 minutes n'est pas refaite, et une relève déjà en cours
                                // mettra le widget à jour elle-même.
                                if (Sync.saving(app)) tick(app, now + SyncRules.TICK_MS);
                                else if (SyncRules.marketClosed(now)) refresh(app);
                                else Sync.mt5(app, 0, 30000, SyncRules.BACKGROUND_FRESH_MS);
                            } finally {
                                done.finish();
                            }
                        })
                .start();
    }

    /**
     * Bouton ⟳ : « Relève… » sur le widget, attente de la nouvelle connexion Tailscale (vpn), relève
     * MT5 sans délai minimal (même marché fermé ou batterie faible : c'est une demande), puis un
     * message : « MT5 à jour » ou l'erreur. Moins de 60 s en tout (limite d'un récepteur).
     */
    static void now(Context c, boolean vpn) {
        if (!V10.configured(c) && !Relay.paired(c)) {
            toast(c, "Relie MT5 dans Yellow : Comptes → MetaTrader 5");
            return;
        }
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        p.edit()
                .putLong("busy", System.currentTimeMillis())
                .putString("busyText", vpn ? "Tailscale…" : "Relève…")
                .commit();
        refresh(c);
        boolean up = true, fresh = false;
        try {
            if (vpn) {
                Thread.sleep(SyncRules.VPN_SETTLE_MS);
                up = Tailscale.awaitVpn(c, SyncRules.VPN_WAIT_MS);
                p.edit().putString("busyText", "Relève…").commit();
                refresh(c);
            }
            fresh = Sync.mt5(c, 5000, 30000, 0);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            p.edit().remove("busy").remove("busyText").commit();
            refresh(c);
        }
        boolean v10 = V10.configured(c);
        SharedPreferences src = v10 ? V10.prefs(c) : Relay.prefs(c);
        toast(
                c,
                SyncRules.tapMessage(
                        fresh,
                        vpn,
                        up,
                        src.getString("error", ""),
                        v10 ? V10.prefs(c).getString("realError", "") : ""));
    }

    /** Message court, depuis n'importe quel fil (Yellow peut ne pas être à l'écran). */
    static void toast(Context c, String text) {
        new Handler(Looper.getMainLooper())
                .post(
                        () -> {
                            try {
                                Toast.makeText(c, text, Toast.LENGTH_LONG).show();
                            } catch (RuntimeException ignored) {
                            }
                        });
    }

    /** Choix « compte du panier uniquement » (YellowBrief par ntfy) et scores saisis à la main. */
    static void settings(Context c, String json) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        // Le PNL du panier saisi à la main n'existe plus.
        e.remove("basketDate").remove("basket");
        try {
            JSONObject o = new JSONObject(json);
            e.putBoolean("separate", o.optBoolean("separate"));
            JSONArray m = o.optJSONArray("manual");
            if (m == null) e.remove("manual");
            else e.putString("manual", m.toString());
        } catch (Exception ignored) {
            e.remove("separate").remove("manual");
        }
        e.apply();
        refresh(c);
    }

    private static JSONObject report(String s) {
        try {
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    /** Libellé discret suivi d'une valeur en gras (couleur 0 : celle du texte). */
    private static void part(SpannableStringBuilder b, String label, String value, int color) {
        int start = b.length();
        b.append(label);
        b.setSpan(new RelativeSizeSpan(0.82f), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new ForegroundColorSpan(LABEL), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        start = b.length();
        b.append(value);
        b.setSpan(new StyleSpan(Typeface.BOLD), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (color != 0)
            b.setSpan(new ForegroundColorSpan(color), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /**
     * Scores de sommeil et d'énergie : ceux de Samsung Health recopiés aujourd'hui (routine du
     * matin), sinon ceux de Yellow lus dans Health Connect (forme = énergie), sinon la dernière
     * saisie à la main de moins de 36 h.
     */
    static int[] scores(Context c, SharedPreferences p) {
        long now = System.currentTimeMillis();
        int[] manual = null;
        long at = 0;
        try {
            JSONArray m = new JSONArray(p.getString("manual", "[]"));
            at = m.optLong(2);
            if (now - at < RECENT_MS)
                manual = new int[] {Glance.score(m.optString(0)), Glance.score(m.optString(1))};
        } catch (Exception ignored) {
        }
        if (manual != null && Glance.sameDay(at, now)) return manual;
        JSONObject h = report(Health.cached(c));
        if (h != null && now - h.optLong("read") < RECENT_MS) {
            JSONObject s = h.optJSONObject("scores");
            if (s != null && (s.optInt("sleep", -1) >= 0 || s.optInt("form", -1) >= 0))
                return new int[] {s.optInt("sleep", -1), s.optInt("form", -1)};
        }
        return manual != null ? manual : new int[] {-1, -1};
    }

    static RemoteViews views(Context c) {
        String pkg = c.getPackageName();
        RemoteViews v =
                new RemoteViews(pkg, c.getResources().getIdentifier("widget", "layout", pkg));
        for (int k = 0; k < ACTIONS.length; k++)
            v.setOnClickPendingIntent(id(c, "quick_" + ACTIONS[k]), open(c, ACTIONS[k], 800_000 + k));
        v.setOnClickPendingIntent(id(c, "glance_time"), open(c, "wake", 800_010));
        v.setOnClickPendingIntent(id(c, "glance_mt5"), open(c, "home", 800_011));
        // Bouton ⟳ : relance de Tailscale et relève MT5 (seulement avec un compte MT5 relié).
        boolean linked = V10.configured(c) || Relay.paired(c);
        v.setViewVisibility(id(c, "quick_sync"), linked ? View.VISIBLE : View.GONE);
        if (linked)
            v.setOnClickPendingIntent(
                    id(c, "quick_sync"),
                    PendingIntent.getActivity(
                            c,
                            800_012,
                            new Intent(c, Reconnect.class)
                                    .addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                                    | Intent.FLAG_ACTIVITY_NO_ANIMATION),
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));

        String alarm = Glance.alarm(Radio.nextRing(c));
        int shown = alarm.isEmpty() ? View.GONE : View.VISIBLE;
        v.setViewVisibility(id(c, "glance_alarm_icon"), shown);
        v.setViewVisibility(id(c, "glance_alarm"), shown);
        v.setTextViewText(id(c, "glance_alarm"), alarm);

        // Météo du jour et ville sur une ligne, sous l'heure et le solde (prévisions déjà relevées).
        String weather = Weather.widgetLine(c);
        v.setViewVisibility(id(c, "glance_weather"), weather.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(id(c, "glance_weather"), weather);
        v.setOnClickPendingIntent(id(c, "glance_weather"), open(c, "wake", 800_010));

        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int[] sc = scores(c, p);
        int health = id(c, "glance_health");
        if (sc[0] < 0 && sc[1] < 0) v.setViewVisibility(health, View.GONE);
        else {
            SpannableStringBuilder b = new SpannableStringBuilder();
            if (sc[0] >= 0) part(b, "Sommeil ", String.valueOf(sc[0]), 0);
            if (sc[0] >= 0 && sc[1] >= 0) b.append("  ");
            if (sc[1] >= 0) part(b, "Énergie ", String.valueOf(sc[1]), 0);
            v.setTextViewText(health, b);
            v.setViewVisibility(health, View.VISIBLE);
        }

        boolean useV10 = V10.configured(c);
        JSONObject v10 = useV10 ? report(V10.last(c)) : null;
        // Compte réel (/reel.json du tableau) en priorité, sinon le bilan de la page « Trades ».
        JSONObject real = useV10 ? report(V10.real(c)) : null;
        JSONObject relay = report(Relay.last(c));
        JSONObject main = real != null ? real : v10 != null ? v10 : relay;
        int balance = id(c, "glance_balance"), line = id(c, "glance_pnl");
        v.setViewVisibility(id(c, "glance_mt5"), main == null && sc[0] < 0 && sc[1] < 0 ? View.GONE : View.VISIBLE);
        v.setViewVisibility(balance, main == null ? View.GONE : View.VISIBLE);
        v.setViewVisibility(line, main == null ? View.GONE : View.VISIBLE);
        if (main == null) return v;
        if (real != null) return realLines(c, v, real);
        boolean separate = p.getBoolean("separate", false);
        double bal =
                Glance.balance(
                        v10 == null ? Double.NaN : v10.optDouble("bal", Double.NaN),
                        v10 == null ? 0 : v10.optLong("t"),
                        relay == null ? Double.NaN : relay.optDouble("bal", Double.NaN),
                        relay == null ? 0 : relay.optLong("t"),
                        separate);
        String text;
        if (!Double.isNaN(bal)) text = Glance.balanceText(bal, main.optString("cur"));
        else text = main.optString("balText", main.optString("eqText", "–"));
        SpannableStringBuilder b = new SpannableStringBuilder();
        // Bilan du tableau (le compte réel n'a pas pu être lu) : « Démo » si son serveur en est une.
        part(b, Glance.accountLabel(v10 == null ? "" : v10.optString("broker")) + "  ", text.isEmpty() ? "–" : text, 0);
        v.setTextViewText(balance, b);

        // Positions en cours : résultat latent en dollars (0 sans position : la page du tableau
        // n'a alors pas de carte « En cours »).
        Glance.Live live =
                Glance.live(
                        v10 == null ? Double.NaN : v10.optDouble("open", 0),
                        v10 == null ? 0 : v10.optInt("pos", 0),
                        v10 == null ? 0 : v10.optLong("t"),
                        v10 == null ? "" : v10.optString("cur"),
                        relay == null ? Double.NaN : relay.optDouble("open", Double.NaN),
                        relay == null ? 0 : relay.optInt("pos", 0),
                        relay == null ? 0 : relay.optLong("t"),
                        relay == null ? "" : relay.optString("cur"),
                        separate);
        b = new SpannableStringBuilder();
        String label =
                Glance.liveLabel(live.t > 0 ? live.t : main.optLong("t"), System.currentTimeMillis()) + "  ";
        int color = Double.isNaN(live.open) || live.pos <= 0 ? 0 : live.open < 0 ? RED : live.open > 0 ? GREEN : 0;
        part(b, label, Glance.liveText(live), color);
        v.setTextViewText(line, b);
        return v;
    }

    /**
     * Compte réel : « Réel  10 234 $ » (⚠ rouge devant si une alerte d'arrêt est levée), puis ses
     * positions en cours, datées comme celles du tableau.
     */
    private static RemoteViews realLines(Context c, RemoteViews v, JSONObject real) {
        String cur = real.optString("cur", "$");
        double bal = real.optDouble("bal", Double.NaN);
        SpannableStringBuilder b = new SpannableStringBuilder();
        if (!real.optString("alert").isEmpty()) part(b, "", "⚠ ", RED);
        part(b, "Réel  ", Double.isNaN(bal) ? "–" : Glance.balanceText(bal, cur), 0);
        v.setTextViewText(id(c, "glance_balance"), b);
        double open = real.has("open") ? real.optDouble("open", Double.NaN) : Double.NaN;
        int pos = real.has("pos") ? real.optInt("pos", 0) : !Double.isNaN(open) && open != 0 ? 1 : 0;
        long t = real.optLong("t");
        double week = real.has("week") ? real.optDouble("week", Double.NaN) : Double.NaN;
        if (Double.isNaN(open) && !Double.isNaN(week)) {
            // Solde d'après les trades clos (positions ouvertes inconnues) : net de la semaine.
            b = new SpannableStringBuilder();
            part(b, "Semaine  ", Glance.signedShort(week, cur), week < 0 ? RED : week > 0 ? GREEN : 0);
            v.setTextViewText(id(c, "glance_pnl"), b);
            return v;
        }
        Glance.Live live = new Glance.Live(open, pos, cur, t);
        b = new SpannableStringBuilder();
        int color = Double.isNaN(open) || pos <= 0 ? 0 : open < 0 ? RED : open > 0 ? GREEN : 0;
        part(b, Glance.liveLabel(t, System.currentTimeMillis()) + "  ", Glance.liveText(live), color);
        v.setTextViewText(id(c, "glance_pnl"), b);
        return v;
    }

    /** Bouton ⟳ en cours : « Relève… » (ou « Tailscale… ») à la place de la deuxième ligne MT5. */
    private static void busy(Context c, RemoteViews v) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!SyncRules.busy(p.getLong("busy", 0), System.currentTimeMillis())) return;
        SpannableStringBuilder b = new SpannableStringBuilder();
        part(b, "", p.getString("busyText", "Relève…"), 0);
        v.setTextViewText(id(c, "glance_pnl"), b);
        v.setViewVisibility(id(c, "glance_pnl"), View.VISIBLE);
        v.setViewVisibility(id(c, "glance_mt5"), View.VISIBLE);
    }

    /** Chaque widget avec une heure à sa taille (la page est la même pour tous). */
    static void update(Context c, AppWidgetManager manager, int[] ids) {
        int clock = id(c, "glance_clock");
        boolean weather = !Weather.widgetLine(c).isEmpty();
        for (int w : ids) {
            RemoteViews v = views(c);
            busy(c, v);
            Bundle o = manager.getAppWidgetOptions(w);
            int width = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int height = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            // Widget d'une seule rangée : pas la place pour la ligne météo.
            boolean line = weather && Glance.weatherFits(height);
            v.setViewVisibility(id(c, "glance_weather"), line ? View.VISIBLE : View.GONE);
            float size = Glance.clockSize(width, height, line);
            v.setTextViewTextSize(clock, TypedValue.COMPLEX_UNIT_DIP, size);
            manager.updateAppWidget(w, v);
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        update(c, manager, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        update(c, manager, new int[] {id});
    }
}
