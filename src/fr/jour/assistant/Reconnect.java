package fr.jour.assistant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Bouton ⟳ du widget : relance Tailscale comme le raccourci de la carte MT5 (déconnexion puis
 * reconnexion), puis relève MT5 sans attendre ({@link QuickAdd#NOW}). Activité transparente, hors
 * des applis récentes : Tailscale ne se reconnecte de façon sûre que sur demande d'une appli à
 * l'écran (son activité d'automatisation), d'où les 2,5 s pendant lesquelles elle reste ouverte.
 * Sans tableau ClaudeV10 ou sans Tailscale : relève seule, l'activité se ferme aussitôt.
 */
public class Reconnect extends Activity {
    /** Relance en cours (deux appuis rapprochés n'en font qu'une). */
    private static volatile long running;

    private volatile boolean resumed;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Context app = getApplicationContext();
        long now = System.currentTimeMillis();
        if (saved != null || now - running < Tailscale.PAUSE_MS + 2000) {
            close();
            return;
        }
        if (!V10.configured(app) || !Tailscale.installed(app)) {
            done(app, false);
            return;
        }
        running = now;
        Toast.makeText(app, "Relance de Tailscale…", Toast.LENGTH_SHORT).show();
        Tailscale.restart(this, () -> resumed, () -> done(app, true));
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
    }

    @Override
    protected void onPause() {
        resumed = false;
        super.onPause();
    }

    /** Lance la relève (vpn : après la relance de Tailscale) et ferme l'activité. */
    private void done(Context app, boolean vpn) {
        try {
            sendBroadcast(new Intent(app, QuickAdd.class).setAction(QuickAdd.NOW).putExtra("vpn", vpn));
        } finally {
            running = 0;
            close();
        }
    }

    private void close() {
        finish();
        overridePendingTransition(0, 0);
    }
}
