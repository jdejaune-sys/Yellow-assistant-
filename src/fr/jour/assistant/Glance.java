package fr.jour.assistant;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Textes du widget : prochaine alarme, solde MT5 et positions en cours (résultat latent), sans
 * dépendance Android ni org.json (testés hors appareil par ConnectTest).
 */
final class Glance {
    private Glance() {}

    /**
     * Positions en cours : résultat latent, nombre de positions, devise et heure (secondes) du
     * bilan ; open NaN : inconnu.
     */
    static final class Live {
        final double open;
        final int pos;
        final String cur;
        final long t;

        Live(double open, int pos, String cur, long t) {
            this.open = open;
            this.pos = pos;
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
     * Positions en cours du widget, du même bilan que le solde (Glance.balance) : les deux comptes
     * additionnés si YellowBrief lit un autre compte (separate), sinon le bilan le plus récent.
     * Un bilan du tableau sans positions vaut 0 (la carte « En cours » n'y est pas).
     */
    static Live live(
            double v10Open,
            int v10Pos,
            long v10T,
            String v10Cur,
            double relayOpen,
            int relayPos,
            long relayT,
            String relayCur,
            boolean separate) {
        boolean v = valid(v10Open, v10T), r = valid(relayOpen, relayT);
        if (v && r && separate)
            return new Live(v10Open + relayOpen, v10Pos + relayPos, v10Cur, Math.min(v10T, relayT));
        if (v && (!r || v10T >= relayT)) return new Live(v10Open, v10Pos, v10Cur, v10T);
        if (r) return new Live(relayOpen, relayPos, relayCur, relayT);
        return new Live(Double.NaN, 0, v10T > 0 ? v10Cur : relayCur, Math.max(v10T, relayT));
    }

    /**
     * Taille de l'heure du widget (dp) : la plus grande qui tient dans la colonne de gauche, pour
     * un widget de widthDp × heightDp (0 : inconnu). La colonne de gauche n'a ainsi pas de vide
     * au-dessus de l'heure et la colonne de droite se centre sur elle.
     */
    static float clockSize(int widthDp, int heightDp) {
        return clockSize(widthDp, heightDp, false);
    }

    /** Idem, avec la ligne météo sous la date (weather) : l'heure laisse sa place à la ligne. */
    static float clockSize(int widthDp, int heightDp, boolean weather) {
        if (widthDp <= 0 || heightDp <= 0) return weather ? 52f : 56f;
        float row = heightDp - 8 - 38; // marges et rangée d'ajout rapide
        // Ligne date et alarme sous l'heure, et ligne météo.
        float byHeight = (row - 22 - (weather ? WEATHER_LINE_DP : 0)) / 1.18f;
        float left = (widthDp - 8 - 16 - 10) * 1.15f / 2.15f;
        float byWidth = left / 2.65f; // « 00:00 » en sans-serif-light
        float size = Math.max(28f, Math.min(72f, Math.min(byHeight, byWidth)));
        return Math.round(size * 2) / 2f;
    }

    /** Hauteur de la ligne météo du widget (dp, marge comprise). */
    static final int WEATHER_LINE_DP = 19;

    /** Température de la ligne météo du widget, avec le signe moins typographique. */
    static String degrees(double v) {
        long r = Math.round(v);
        return (r < 0 ? "−" + (-r) : String.valueOf(r)) + "°";
    }

    /**
     * Assez de hauteur pour la ligne météo sous l'heure et le solde ? (0 : hauteur inconnue, oui.)
     * La colonne de droite, trois lignes, demande 57 dp.
     */
    static boolean weatherFits(int heightDp) {
        return heightDp <= 0 || heightDp - 8 - 38 - WEATHER_LINE_DP >= 57;
    }

    /**
     * Ligne météo du widget, ex. « 🌦️ 4° · 2°/9° · 💧70 % · Lyon » : temps du jour, température
     * actuelle (now, NaN si la relève est ancienne), minimum et maximum du jour, risque de pluie
     * s'il atteint 20 % (rain négatif : inconnu), puis la ville : en dernier, un nom trop long est
     * coupé sans cacher les chiffres. "" sans minimum ni maximum.
     */
    static String weatherLine(
            String city, int code, double now, double min, double max, int rain) {
        if (Double.isNaN(min) || Double.isNaN(max)) return "";
        StringBuilder s = new StringBuilder(Forecast.emoji(code));
        if (!Double.isNaN(now)) s.append(' ').append(degrees(now)).append(" ·");
        s.append(' ').append(degrees(min)).append('/').append(degrees(max));
        if (rain >= 20) s.append(" · 💧").append(Math.min(rain, 100)).append(" %");
        if (city != null && !city.trim().isEmpty()) s.append(" · ").append(city.trim());
        return s.toString();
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

    /** Montant signé du widget : sans centimes à partir de 1 000 (+1 247 $), pour tenir sur la ligne. */
    static String signedShort(double v, String cur) {
        return (v > 0 ? "+" : v < 0 ? "−" : "") + balanceText(Math.abs(v), cur);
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
     * Libellé des positions en cours sur le widget : « En cours », « En cours ven. » (autre jour
     * de bourse) ou « En cours 14:05 » (bilan de plus de 20 minutes, heure du téléphone).
     */
    static String liveLabel(long reportSeconds, long nowMs) {
        String stale = staleDay(reportSeconds, nowMs);
        if (!stale.isEmpty()) return "En cours " + stale;
        if (reportSeconds > 0 && nowMs - reportSeconds * 1000L > LATE_MS)
            return "En cours "
                    + new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(reportSeconds * 1000L));
        return "En cours";
    }

    /** Valeur des positions en cours : « +247,50 $ », « aucune » ou « – » (inconnu). */
    static String liveText(Live l) {
        if (Double.isNaN(l.open)) return "–";
        if (l.pos <= 0 && Math.abs(l.open) < 0.005) return "aucune";
        return signedShort(l.open, l.cur);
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

    /** Libellé du solde du widget : « Démo » si le serveur du compte est une démo, sinon « MT5 ». */
    static String accountLabel(String broker) {
        return broker != null && broker.toLowerCase(Locale.ROOT).contains("demo") ? "Démo" : "MT5";
    }

    /** Les deux instants tombent-ils le même jour (heure locale) ? */
    static boolean sameDay(long a, long b) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.FRANCE);
        return a > 0 && b > 0 && f.format(new Date(a)).equals(f.format(new Date(b)));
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
