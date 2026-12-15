package fr.jour.assistant;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Règles pures (testées) de la relève de fond, pensées pour économiser la batterie : une seule
 * tâche toutes les 15 minutes, mails et météo une fois sur deux, pas de relève MT5 en double,
 * pause pendant la fermeture du marché le week-end et quand la batterie est faible.
 */
final class SyncRules {
    /** Tâche de fond unique : toutes les 15 minutes (le plus court permis par Android). */
    static final long PERIOD_MS = 15 * 60 * 1000L;
    /** Mails, météo et envois en attente : au moins 25 minutes après la relève complète précédente. */
    static final long FULL_MS = 25 * 60 * 1000L;
    /** Relève MT5 de fond (tâche, widget) sautée si une autre a moins de 10 minutes. */
    static final long BACKGROUND_FRESH_MS = 10 * 60 * 1000L;
    /** Relève MT5 de la page : pas refaite avant 15 secondes. */
    static final long PAGE_FRESH_MS = 15 * 1000L;
    /** Prochaine relève du widget : 15 minutes après la dernière relève MT5. */
    static final long TICK_MS = 15 * 60 * 1000L;
    /** Batterie faible : sous 15 %, hors charge. */
    static final int LOW_PERCENT = 15;
    /** Après la fermeture du vendredi, une relève reste permise 30 minutes (bilan de clôture). */
    static final long CLOSE_GRACE_MS = 30 * 60 * 1000L;
    /**
     * Bouton ⟳ du widget, après la relance de Tailscale : 3 s pour que l'ancienne connexion soit
     * coupée, puis jusqu'à 12 s pour que la nouvelle s'établisse, avant la relève.
     */
    static final long VPN_SETTLE_MS = 3000, VPN_WAIT_MS = 12000;
    /** « Relève… » sur le widget : au plus 70 s (relève interrompue sans réponse). */
    static final long BUSY_MS = 70 * 1000L;

    private SyncRules() {}

    /** Jour de la semaine (Calendar.SATURDAY…) et heure serveur MT5 d'un instant. */
    private static Calendar server(long ms) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(ms + Glance.serverOffset(ms) * 3600000L);
        return c;
    }

    /**
     * Marché fermé : du samedi 00:30 au lundi 00:00, heure serveur MT5 (UTC+2, UTC+3 pendant
     * l'heure d'été américaine), soit du vendredi 23 h 30 au dimanche 23 h à Paris. La relève MT5
     * de fond s'arrête alors : les positions ne bougent pas.
     */
    static boolean marketClosed(long ms) {
        Calendar c = server(ms);
        int day = c.get(Calendar.DAY_OF_WEEK);
        if (day == Calendar.SUNDAY) return true;
        if (day != Calendar.SATURDAY) return false;
        long sinceMidnight =
                (c.get(Calendar.HOUR_OF_DAY) * 60L + c.get(Calendar.MINUTE)) * 60000L
                        + c.get(Calendar.SECOND) * 1000L
                        + c.get(Calendar.MILLISECOND);
        return sinceMidnight >= CLOSE_GRACE_MS;
    }

    /** Réouverture du marché après ms : lundi 00:00 heure serveur MT5 (ms si le marché est ouvert). */
    static long reopen(long ms) {
        if (!marketClosed(ms)) return ms;
        Calendar c = server(ms);
        int day = c.get(Calendar.DAY_OF_WEEK);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, day == Calendar.SATURDAY ? 2 : 1);
        long local = c.getTimeInMillis();
        // Heure serveur → UTC, avec le décalage en vigueur à la réouverture.
        return local - Glance.serverOffset(local - 2 * 3600000L) * 3600000L;
    }

    /** Relève complète (mails, météo) due : jamais faite, faite il y a 25 min ou plus, horloge reculée. */
    static boolean fullDue(long last, long now) {
        return last <= 0 || now < last || now - last >= FULL_MS;
    }

    /** Relève MT5 inutile : une autre date de moins de minAge (horloge reculée : à refaire). */
    static boolean fresh(long last, long now, long minAge) {
        return last > 0 && now >= last && now - last < minAge;
    }

    /**
     * Heure de la prochaine relève du widget : 15 minutes après la dernière relève MT5, au plus
     * tôt dans une minute ; à la réouverture du marché s'il est fermé.
     */
    static long tickAt(long lastMt5, long now) {
        long at = Math.max(now + 60000L, lastMt5 + TICK_MS);
        return marketClosed(at) ? reopen(at) + 60000L : at;
    }

    /**
     * Économie d'énergie : relève de fond suspendue en mode économie d'énergie ou sous 15 % de
     * batterie, sauf en charge (percent négatif : niveau inconnu).
     */
    static boolean saving(int percent, boolean charging, boolean powerSave) {
        return !charging && (powerSave || (percent >= 0 && percent < LOW_PERCENT));
    }

    /** Widget en cours de relève (bouton ⟳) : depuis moins de 70 s (horloge reculée : non). */
    static boolean busy(long since, long now) {
        return since > 0 && now >= since && now - since < BUSY_MS;
    }

    /**
     * Message affiché après le bouton ⟳ du widget. fresh : un bilan est arrivé ; vpn : Tailscale a
     * été relancé, vpnUp : sa connexion est revenue ; error et realError : dernières erreurs du
     * tableau et du compte réel (vides sinon).
     */
    static String tapMessage(boolean fresh, boolean vpn, boolean vpnUp, String error, String realError) {
        String real = realError == null ? "" : realError;
        if (fresh) return real.isEmpty() ? "MT5 à jour" : "MT5 à jour · " + real;
        if (vpn && !vpnUp) return "Tailscale ne s’est pas reconnecté : ouvre l’appli Tailscale";
        if (error != null && !error.isEmpty()) return error;
        return "Relève MT5 sans réponse";
    }
}
