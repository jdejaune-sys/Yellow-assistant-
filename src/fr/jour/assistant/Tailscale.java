package fr.jour.assistant;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import java.util.function.BooleanSupplier;

/**
 * Relance de Tailscale, seul chemin vers le tableau ClaudeV10 : déconnexion puis reconnexion par
 * les commandes que l'appli Tailscale ouvre aux autres applis (Tasker, routines Samsung). D'abord
 * son activité d'automatisation, sans écran, qui réveille l'appli même arrêtée ; sinon (versions
 * plus anciennes de Tailscale, ou Yellow plus à l'écran) son récepteur IPNReceiver. Appelée par le
 * raccourci de la carte MT5 et par le bouton ⟳ du widget ({@link Reconnect}).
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
        return restart(a, foreground, null);
    }

    /** Comme restart, puis after (s'il y en a un) juste après la reconnexion. */
    static boolean restart(Activity a, BooleanSupplier foreground, Runnable after) {
        if (!installed(a)) return false;
        send(a, DISCONNECT, true);
        new Handler(Looper.getMainLooper())
                .postDelayed(
                        () -> {
                            try {
                                send(a, CONNECT, foreground.getAsBoolean());
                            } finally {
                                if (after != null) after.run();
                            }
                        },
                        PAUSE_MS);
        return true;
    }

    /** Une connexion VPN (Tailscale) est active pour Yellow. */
    @SuppressWarnings("deprecation")
    static boolean vpnUp(Context c) {
        try {
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            if (cm == null) return false;
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (RuntimeException ignored) {
            // état du réseau illisible : la relève dira si le tableau répond
        }
        return false;
    }

    /** Attend jusqu'à ms que la connexion VPN soit active ; false sinon (ou si interrompu). */
    static boolean awaitVpn(Context c, long ms) {
        long until = System.currentTimeMillis() + ms;
        while (true) {
            if (vpnUp(c)) return true;
            if (System.currentTimeMillis() >= until) return false;
            try {
                Thread.sleep(400);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }
}
