package fr.jour.assistant;

/**
 * Réveils Yellow et minuteur, partie sans dépendance Android (testée hors appareil par
 * ConnectTest) : choix du prochain réveil à sonner, durée de répétition, durée lisible.
 */
final class Alarms {
    private Alarms() {}

    /** Répétition par défaut (minutes), bornes acceptées et nombre maximal de réveils. */
    static final int SNOOZE_DEFAULT = 9, SNOOZE_MIN = 1, SNOOZE_MAX = 60, MAX = 12;
    /** Annonce d'un réveil (notification Ignorer / Ignorer et écouter) : 30 minutes avant. */
    static final long SOON = 30 * 60000L;

    /**
     * Réveil : jours au format d'Android (1 = dimanche … 7 = samedi), vide pour une seule fois ;
     * skip : sonnerie ignorée d'un réveil répété (0 sans).
     */
    static final class Alarm {
        final int id;
        final boolean on;
        final int hour, minute;
        final int[] days;
        final long skip;

        Alarm(int id, boolean on, int hour, int minute, int[] days) {
            this(id, on, hour, minute, days, 0);
        }

        Alarm(int id, boolean on, int hour, int minute, int[] days, long skip) {
            this.id = id;
            this.on = on;
            this.hour = hour;
            this.minute = minute;
            this.days = days == null ? new int[0] : days;
            this.skip = skip;
        }
    }

    /**
     * Prochaine sonnerie du réveil après now (0 s'il est désactivé) ; un réveil répété dont la
     * sonnerie a été ignorée sonne la fois suivante.
     */
    static long when(Alarm a, long now) {
        if (a == null || !a.on) return 0;
        long t = News.nextWake(now, a.hour, a.minute, a.days);
        if (t > 0 && a.days.length > 0 && a.skip >= t)
            t = News.nextWake(a.skip, a.hour, a.minute, a.days);
        return t;
    }

    /** Durée de répétition valide (1 à 60 minutes), sinon 9 minutes. */
    static int snooze(int minutes) {
        return minutes >= SNOOZE_MIN && minutes <= SNOOZE_MAX ? minutes : SNOOZE_DEFAULT;
    }

    /**
     * Indice du réveil actif qui sonne le premier après now, -1 s'il n'y en a pas ; when[0] reçoit
     * son heure (0 sans réveil). À égalité, le premier de la liste.
     */
    static int next(Alarm[] list, long now, long[] when) {
        int best = -1;
        long first = 0;
        for (int i = 0; list != null && i < list.length; i++) {
            long t = when(list[i], now);
            if (t > 0 && (best < 0 || t < first)) {
                best = i;
                first = t;
            }
        }
        if (when != null && when.length > 0) when[0] = best < 0 ? 0 : first;
        return best;
    }

    /** Durée restante lisible, arrondie à la seconde supérieure : « 1:05:00 », « 5:00 », « 0:09 ». */
    static String duration(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        long h = s / 3600, m = (s / 60) % 60, sec = s % 60;
        String tail = (sec < 10 ? ":0" : ":") + sec;
        if (h > 0) return h + (m < 10 ? ":0" : ":") + m + tail;
        return m + tail;
    }
}
