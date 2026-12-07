package fr.jour.assistant;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Scores Yellow calculés à partir des données Health Connect. Ce ne sont pas les scores de
 * Samsung Health (non partagés par Samsung) : la méthode est simple et affichée dans l'application.
 */
final class Scores {
    private Scores() {}

    static int clamp(double v) {
        return (int) Math.round(Math.max(0, Math.min(100, v)));
    }

    /**
     * Score sommeil sur 100 (minutes) : durée (50 points, pleine entre 7 h et 9 h), efficacité
     * temps endormi / temps au lit (20 points, pleine à 92 %), sommeil profond et paradoxal (15
     * points chacun, pleins à 15 % et 20 % du temps endormi). Sans phases, durée et efficacité
     * sont ramenées sur 100. Renvoie -1 sans nuit exploitable.
     */
    static int sleep(int asleep, int deep, int rem, int inBed, boolean stages) {
        if (asleep < 60) return asleep <= 0 ? -1 : clamp(asleep / 12.0);
        double duration;
        if (asleep < 420) duration = 50 * Math.pow(asleep / 420.0, 1.5);
        else if (asleep <= 540) duration = 50;
        else duration = Math.max(35, 50 - (asleep - 540) / 6.0);
        double efficiency = inBed > 0 ? (double) asleep / inBed : 1;
        double eff = 20 * Math.max(0, Math.min(1, (efficiency - 0.70) / 0.22));
        if (!stages) return clamp((duration + eff) * 100 / 70);
        double deepPts = 15 * Math.min(1, deep / (asleep * 0.15));
        double remPts = 15 * Math.min(1, rem / (asleep * 0.20));
        return clamp(duration + eff + deepPts + remPts);
    }

    /**
     * Forme du jour sur 100 : sommeil (50 %), fréquence cardiaque au repos comparée à l'habitude
     * (30 %), activité de la veille par rapport à l'objectif de pas (20 %). Les éléments absents
     * sont ignorés et les poids répartis ; -1 si rien n'est disponible.
     */
    static int form(int sleepScore, double restingHr, double baseline, long stepsYesterday, long goal) {
        double total = 0;
        double weight = 0;
        if (sleepScore >= 0) {
            total += 0.5 * sleepScore;
            weight += 0.5;
        }
        if (restingHr > 0 && baseline > 0) {
            double delta = restingHr - baseline;
            double hr = delta <= 0 ? 100 : delta >= 8 ? 20 : 100 - delta * 10;
            total += 0.3 * hr;
            weight += 0.3;
        }
        if (stepsYesterday >= 0 && goal > 0) {
            double ratio = (double) stepsYesterday / goal;
            double act;
            if (ratio < 0.8) act = 40 + 75 * ratio;
            else if (ratio <= 1.4) act = 100;
            else act = Math.max(70, 100 - (ratio - 1.4) * 40); // grosse journée : récupération
            total += 0.2 * act;
            weight += 0.2;
        }
        return weight == 0 ? -1 : clamp(total / weight);
    }

    /** Appréciation en français d'un score. */
    static String label(int score) {
        if (score < 0) return "";
        if (score >= 85) return "Excellent";
        if (score >= 70) return "Bon";
        if (score >= 55) return "Correct";
        return "À surveiller";
    }

    /**
     * Heure de la lecture santé du matin après now : le réveil du jour s'il sonne entre 3 h et
     * 9 h, sinon 9 h. alarm : prochaine alarme du téléphone (0 : aucune) ; done : jour (yyyyMMdd)
     * déjà lu, sauté.
     */
    static long morningRead(long now, long alarm, String done) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.ROOT);
        Calendar d = Calendar.getInstance();
        d.setTimeInMillis(now);
        for (int i = 0; i < 3; i++) {
            Calendar nine = (Calendar) d.clone();
            nine.set(Calendar.HOUR_OF_DAY, 9);
            nine.set(Calendar.MINUTE, 0);
            nine.set(Calendar.SECOND, 0);
            nine.set(Calendar.MILLISECOND, 0);
            Calendar three = (Calendar) nine.clone();
            three.set(Calendar.HOUR_OF_DAY, 3);
            if (!f.format(nine.getTime()).equals(done)) {
                long t =
                        alarm >= three.getTimeInMillis() && alarm <= nine.getTimeInMillis()
                                ? alarm
                                : nine.getTimeInMillis();
                if (t > now) return t;
            }
            d.add(Calendar.DATE, 1);
        }
        return now + 24 * 3600 * 1000L;
    }
}
