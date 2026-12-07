package fr.jour.assistant;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import java.util.function.BooleanSupplier;

/**
 * Relance de Tailscale, seul chemin vers le tableau ClaudeV10 : déconnexion puis reconnexion par
 * les commandes que l'appli Tailscale ouvre aux autres applis (Tasker, routines Samsung). D'abord
 * son activité d'automatisation, sans écran, qui réveille l'appli même arrêtée ; sinon (versions
 * plus anciennes de Tailscale, ou Yellow plus à l'écran) son récepteur IPNReceiver.
 */
final class Tailscale {
    private Tailscale() {}

    static final String PKG = "com.tailscale.ipn";
    static final String CONNECT = PKG + ".CONNECT_VPN";
    static final String DISCONNECT = PKG + ".DISCONNECT_VPN";
    /** Délai entre la déconnexion et la reconnexion. */
    static final long PAUSE_MS = 2500;

    static boolean installed(Context c) {
        try {
            c.getPackageManager().getPackageInfo(PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Envoie une commande ; activity : par l'activité d'automatisation (Yellow à l'écran). */
    static void send(Context c, String action, boolean activity) {
        if (activity) {
            try {
                c.startActivity(
                        new Intent(action)
                                .setClassName(PKG, PKG + ".AutomationActivity")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
                // Tailscale plus ancien, sans activité d'automatisation : récepteur ci-dessous
            }
        }
        c.sendBroadcast(
                new Intent(action)
                        .setClassName(PKG, PKG + ".IPNReceiver")
                        .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES));
    }

    /**
     * Déconnexion puis, PAUSE_MS plus tard, reconnexion ; false si Tailscale n'est pas installé.
     * foreground dit si Yellow est encore à l'écran au moment de reconnecter.
     */
    static boolean restart(Activity a, BooleanSupplier foreground) {
        if (!installed(a)) return false;
        send(a, DISCONNECT, true);
        new Handler(Looper.getMainLooper())
                .postDelayed(() -> send(a, CONNECT, foreground.getAsBoolean()), PAUSE_MS);
        return true;
    }
}
