package fr.jour.assistant;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;

/**
 * Point d’entrée « Journal du réveil », choisi dans une routine Samsung (Modes et routines) dont la
 * condition est l’arrêt de l’alarme du matin : lance la lecture des actualités choisies dans
 * Yellow (même lecteur que le réveil Yellow, {@link Player}). Visible dans les applications
 * seulement une fois activé dans Yellow.
 */
public final class WakeNews extends Activity {
    private static ComponentName alias(Context c) {
        return new ComponentName(c, c.getPackageName() + ".MorningJournal");
    }

    static boolean enabled(Context c) {
        return c.getPackageManager().getComponentEnabledSetting(alias(c))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    static void configure(Context c, boolean on) {
        c.getPackageManager().setComponentEnabledSetting(alias(c),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
        if (!on && Player.state >= Player.LOADING)
            c.startForegroundService(new Intent(c, Player.class).setAction(Player.END));
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        TextView message = new TextView(this);
        message.setGravity(android.view.Gravity.CENTER);
        message.setText(Radio.feedName(this));
        setContentView(message);
    }

    @Override public void onResume() {
        super.onResume();
        if (enabled(this))
            startForegroundService(
                    new Intent(this, Player.class)
                            .setAction(Player.NEWS)
                            .putExtra("feed", Radio.feed(this))
                            .putExtra("name", Radio.feedName(this)));
        finish();
    }
}
