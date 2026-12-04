package fr.jour.assistant;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Widget d'écran d'accueil : ajout rapide d'une tâche, dictée, courses ou note. */
public class QuickAdd extends AppWidgetProvider {
    static final String[] ACTIONS = {"task", "voice", "buy", "note"};

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        String pkg = c.getPackageName();
        int layout = c.getResources().getIdentifier("widget", "layout", pkg);
        RemoteViews views = new RemoteViews(pkg, layout);
        for (int k = 0; k < ACTIONS.length; k++) {
            int view = c.getResources().getIdentifier("quick_" + ACTIONS[k], "id", pkg);
            Intent open =
                    new Intent(c, Main.class)
                            .putExtra("quick", ACTIONS[k])
                            .addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK
                                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            views.setOnClickPendingIntent(
                    view,
                    PendingIntent.getActivity(
                            c,
                            800_000 + k,
                            open,
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        manager.updateAppWidget(ids, views);
    }
}
