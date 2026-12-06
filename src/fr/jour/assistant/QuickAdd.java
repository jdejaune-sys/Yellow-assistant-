package fr.jour.assistant;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONObject;

/**
 * Widget d'écran d'accueil : l'heure, la prochaine alarme, le solde MT5 et le PNL total clôturé
 * du jour, puis l'ajout rapide (tâche, dictée, courses, note). Mis à jour par la relève de fond,
 * le changement d'alarme et la page (PNL du panier).
 */
public class QuickAdd extends AppWidgetProvider {
    static final String[] ACTIONS = {"task", "voice", "buy", "note"};
    static final String PREFS = "widget";
    static final int GREEN = 0xFF0B7A3B, RED = 0xFFB3261E, INK = 0xFF1B1400;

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
            if (ids != null && ids.length > 0) manager.updateAppWidget(ids, views(c));
        } catch (RuntimeException ignored) {
            // widget indisponible : il sera redessiné à la prochaine mise à jour
        }
    }

    /** PNL du panier saisi dans la page et choix « compte du panier uniquement ». */
    static void settings(Context c, String json) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        try {
            JSONObject o = new JSONObject(json);
            JSONObject b = o.optJSONObject("basket");
            String date = b == null ? "" : b.optString("date");
            double amount = b == null ? Double.NaN : b.optDouble("amount", Double.NaN);
            if (!date.matches("\\d{4}-\\d{2}-\\d{2}") || Double.isNaN(amount) || Double.isInfinite(amount))
                e.remove("basketDate").remove("basket");
            else e.putString("basketDate", date).putString("basket", Double.toString(amount));
            e.putBoolean("separate", o.optBoolean("separate"));
        } catch (Exception ignored) {
            e.remove("basketDate").remove("basket").remove("separate");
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

    static RemoteViews views(Context c) {
        String pkg = c.getPackageName();
        RemoteViews v =
                new RemoteViews(pkg, c.getResources().getIdentifier("widget", "layout", pkg));
        for (int k = 0; k < ACTIONS.length; k++)
            v.setOnClickPendingIntent(id(c, "quick_" + ACTIONS[k]), open(c, ACTIONS[k], 800_000 + k));
        v.setOnClickPendingIntent(id(c, "glance_time"), open(c, "wake", 800_010));
        v.setOnClickPendingIntent(id(c, "glance_mt5"), open(c, "home", 800_011));

        String alarm = Glance.alarm(Briefing.nextAlarm(c));
        v.setTextViewText(id(c, "glance_alarm"), alarm.isEmpty() ? "Aucune alarme" : "Réveil " + alarm);

        boolean useV10 = V10.configured(c);
        JSONObject v10 = useV10 ? report(V10.last(c)) : null;
        JSONObject relay = report(Relay.last(c));
        JSONObject main = useV10 ? v10 : relay;
        int mt5 = id(c, "glance_mt5");
        if (main == null) {
            v.setViewVisibility(mt5, View.GONE);
            return v;
        }
        v.setViewVisibility(mt5, View.VISIBLE);
        String cur = main.optString("cur");
        String bal = main.optString("balText");
        if (bal.isEmpty() && main.has("bal")) bal = Glance.money(main.optDouble("bal"), cur);
        if (bal.isEmpty()) bal = main.optString("eqText", "–");
        v.setTextViewText(id(c, "glance_balance"), "MT5 · " + bal);

        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        double basket;
        try {
            basket = Double.parseDouble(p.getString("basket", "NaN"));
        } catch (NumberFormatException e) {
            basket = Double.NaN;
        }
        Glance.Pnl pnl =
                Glance.total(
                        v10 == null ? Double.NaN : v10.optDouble("day", Double.NaN),
                        v10 == null ? 0 : v10.optLong("t"),
                        v10 == null ? "" : v10.optString("cur"),
                        relay == null ? Double.NaN : relay.optDouble("day", Double.NaN),
                        relay == null ? 0 : relay.optLong("t"),
                        relay == null ? "" : relay.optString("cur"),
                        p.getString("basketDate", ""),
                        basket,
                        p.getBoolean("separate", false));
        String stale = Glance.staleDay(main.optLong("t"), System.currentTimeMillis());
        String label = "PNL total" + (stale.isEmpty() ? "" : " " + stale) + " ";
        int line = id(c, "glance_pnl");
        if (Double.isNaN(pnl.total)) {
            v.setTextViewText(line, label + (v10 != null ? "· en attente du panier" : "–"));
            v.setTextColor(line, INK);
        } else {
            v.setTextViewText(line, label + Glance.signed(pnl.total, pnl.cur));
            v.setTextColor(line, pnl.total < 0 ? RED : pnl.total > 0 ? GREEN : INK);
        }
        return v;
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        manager.updateAppWidget(ids, views(c));
    }
}
