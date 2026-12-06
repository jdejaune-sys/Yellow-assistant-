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

    /** PNL total du jour et sa devise ; total NaN : inconnu ou en attente du panier. */
    static final class Pnl {
        final double total;
        final String cur;

        Pnl(double total, String cur) {
            this.total = total;
            this.cur = cur == null ? "" : cur;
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

    /** Jour de bourse (yyyy-MM-dd) d'un instant en secondes : le tableau est en heure serveur UTC+3. */
    static String tradingDay(long seconds) {
        return mt5("yyyy-MM-dd").format(new Date(seconds * 1000L + 3 * 3600000L));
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
        if (!valid(v10Day, v10T)) return new Pnl(relay ? relayDay : Double.NaN, relayCur);
        String day = tradingDay(v10T);
        if (relay
                && tradingDay(relayT).equals(day)
                && ("USD".equals(relayCur) || "$".equals(relayCur)))
            return new Pnl(separate ? relayDay + v10Day : relayDay, relayCur);
        if (day.equals(basketDate) && !Double.isNaN(basket) && !Double.isInfinite(basket))
            return new Pnl(basket + v10Day, v10Cur);
        return new Pnl(Double.NaN, v10Cur);
    }

    /** Montant à la française (10 234,50 $), comme money() dans app.js. */
    static String money(double v, String cur) {
        String s = String.format(Locale.FRANCE, "%,.2f", v);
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
        return mt5("EEE").format(new Date(reportSeconds * 1000L + 3 * 3600000L));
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
