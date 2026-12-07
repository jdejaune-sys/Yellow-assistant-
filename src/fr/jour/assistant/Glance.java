package fr.jour.assistant;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Textes du widget : prochaine alarme, solde MT5 et PNL total clôturé du jour, sans dépendance
 * Android ni org.json (testés hors appareil par ConnectTest). Le PNL total suit la même règle que
 * tradingPnl() dans app.js : toute modification doit être faite des deux côtés.
 */
final class Glance {
    private Glance() {}

    /**
     * PNL total du jour, sa devise et l'heure (secondes) du plus ancien bilan utilisé ; total NaN :
     * inconnu ou en attente du panier.
     */
    static final class Pnl {
        final double total;
        final String cur;
        final long t;

        Pnl(double total, String cur, long t) {
            this.total = total;
            this.cur = cur == null ? "" : cur;
            this.t = t;
        }
    }

    private static boolean valid(double day, long t) {
        return !Double.isNaN(day) && !Double.isInfinite(day) && t > 0;
    }

    private static SimpleDateFormat mt5(String pattern) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.FRANCE);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f;
    }

    /** n-ième dimanche (1 = premier) d'un mois, à hour heures UTC, en millisecondes. */
    private static long sunday(int year, int month, int n, int hour) {
        java.util.Calendar c = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(year, month - 1, 1, hour, 0, 0);
        int shift = (java.util.Calendar.SUNDAY - c.get(java.util.Calendar.DAY_OF_WEEK) + 7) % 7;
        c.add(java.util.Calendar.DAY_OF_MONTH, shift + 7 * (n - 1));
        return c.getTimeInMillis();
    }

    /**
     * Décalage de l'heure serveur MT5 sur UTC, en heures : UTC+3 pendant l'heure d'été américaine
     * (2e dimanche de mars 7 h UTC → 1er dimanche de novembre 6 h UTC), UTC+2 sinon, comme
     * calculs.decalage_serveur_h du tableau ClaudeV10.
     */
    static int serverOffset(long ms) {
        java.util.Calendar c = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(ms);
        int y = c.get(java.util.Calendar.YEAR);
        return ms >= sunday(y, 3, 2, 7) && ms < sunday(y, 11, 1, 6) ? 3 : 2;
    }

    private static Date server(long seconds) {
        long ms = seconds * 1000L;
        return new Date(ms + serverOffset(ms) * 3600000L);
    }

    /** Jour de bourse (yyyy-MM-dd) d'un instant en secondes, en heure serveur MT5. */
    static String tradingDay(long seconds) {
        return mt5("yyyy-MM-dd").format(server(seconds));
    }

    /**
     * PNL total clôturé du jour. Avec ClaudeV10 : YellowBrief du même jour (compte commun, ou
     * panier seul + V10 si separate), sinon le PNL du panier saisi pour ce jour + V10. Sans
     * ClaudeV10 : le résultat du jour de YellowBrief. day : NaN si absent ; t en secondes, 0 si
     * absent.
     */
    static Pnl total(
            double v10Day,
            long v10T,
            String v10Cur,
            double relayDay,
            long relayT,
            String relayCur,
            String basketDate,
            double basket,
            boolean separate) {
        boolean relay = valid(relayDay, relayT);
        if (!valid(v10Day, v10T))
            return relay ? new Pnl(relayDay, relayCur, relayT) : new Pnl(Double.NaN, relayCur, 0);
        String day = tradingDay(v10T);
        if (relay
                && tradingDay(relayT).equals(day)
                && ("USD".equals(relayCur) || "$".equals(relayCur)))
            return separate
                    ? new Pnl(relayDay + v10Day, relayCur, Math.min(relayT, v10T))
                    : new Pnl(relayDay, relayCur, relayT);
        if (day.equals(basketDate) && !Double.isNaN(basket) && !Double.isInfinite(basket))
            return new Pnl(basket + v10Day, v10Cur, v10T);
        return new Pnl(Double.NaN, v10Cur, v10T);
    }

    /** Montant à la française (10 234,50 $), comme money() dans app.js. */
    static String money(double v, String cur) {
        String s = String.format(Locale.FRANCE, "%,.2f", v);
        return cur == null || cur.isEmpty() ? s : s + " " + cur;
    }

    /** Solde du widget : sans centimes à partir de 1 000 (200 988 $), pour tenir sur la ligne. */
    static String balanceText(double v, String cur) {
        if (Math.abs(v) < 1000) return money(v, cur);
        String s = String.format(Locale.FRANCE, "%,.0f", v);
        return cur == null || cur.isEmpty() ? s : s + " " + cur;
    }

    /** Montant signé (+45,20 $, −12,00 $), comme signed() dans app.js. */
    static String signed(double v, String cur) {
        return (v > 0 ? "+" : v < 0 ? "−" : "") + money(Math.abs(v), cur);
    }

    /** Jour abrégé du bilan s'il ne date pas du jour de bourse en cours (« ven. »), sinon "". */
    static String staleDay(long reportSeconds, long nowMs) {
        if (reportSeconds <= 0 || tradingDay(reportSeconds).equals(tradingDay(nowMs / 1000L)))
            return "";
        return mt5("EEE").format(server(reportSeconds));
    }

    /** Un bilan de plus de 20 minutes est daté sur le widget. */
    static final long LATE_MS = 20 * 60 * 1000L;

    /**
     * Libellé du PNL sur le widget : « PNL total », « PNL ven. » (autre jour de bourse) ou
     * « PNL 14:05 » (bilan de plus de 20 minutes, heure du téléphone).
     */
    static String pnlLabel(long reportSeconds, long nowMs) {
        String stale = staleDay(reportSeconds, nowMs);
        if (!stale.isEmpty()) return "PNL " + stale;
        if (reportSeconds > 0 && nowMs - reportSeconds * 1000L > LATE_MS)
            return "PNL " + new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(reportSeconds * 1000L));
        return "PNL total";
    }

    /**
     * Solde affiché : somme des deux comptes si YellowBrief lit un autre compte (separate), sinon
     * le bilan le plus récent (même compte). NaN si inconnu.
     */
    static double balance(double v10Bal, long v10T, double relayBal, long relayT, boolean separate) {
        boolean v = valid(v10Bal, v10T), r = valid(relayBal, relayT);
        if (v && r) return separate ? v10Bal + relayBal : relayT > v10T ? relayBal : v10Bal;
        return v ? v10Bal : r ? relayBal : Double.NaN;
    }

    /** Score saisi à la main (« 84 », « 84/100 ») entre 0 et 100, sinon -1. */
    static int score(String s) {
        if (s == null) return -1;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*(\\d{1,3})").matcher(s);
        if (!m.find()) return -1;
        int v = Integer.parseInt(m.group(1));
        return v <= 100 ? v : -1;
    }

    /** Prochaine alarme (« lun. 06:30 ») dans le fuseau du téléphone, "" s'il n'y en a pas. */
    static String alarm(long t) {
        if (t <= 0) return "";
        return new SimpleDateFormat("EEE HH:mm", Locale.FRANCE).format(new Date(t));
    }
}
