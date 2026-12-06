package fr.jour.assistant;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;

/** Point d’entrée choisi dans la routine Samsung « alarme arrêtée ». */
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
        if (!on) c.stopService(new Intent(c, WakeNewsPlayer.class));
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        TextView message = new TextView(this);
        message.setGravity(android.view.Gravity.CENTER);
        message.setText("Journal d’Europe 1");
        setContentView(message);
    }

    @Override public void onResume() {
        super.onResume();
        if (enabled(this)) startForegroundService(new Intent(this, WakeNewsPlayer.class));
        finish();
    }
}
