package fr.jour.assistant;

/**
 * Routine du matin : règles des podcasts, sans dépendance Android ni org.json (testées hors
 * appareil par ConnectTest).
 */
final class Routine {
    private Routine() {}

    /** Lien https sans identifiants, vers un vrai nom de domaine. */
    static boolean httpsLink(String url) {
        if (url == null || url.length() > 2000) return false;
        try {
            java.net.URI u = new java.net.URI(url.trim());
            String host = u.getHost();
            return "https".equalsIgnoreCase(u.getScheme())
                    && u.getRawUserInfo() == null
                    && host != null
                    && host.contains(".");
        } catch (java.net.URISyntaxException e) {
            return false;
        }
    }

    /** Podcast prévu ce jour-là : jours au format Calendar (1 = dimanche), aucun = tous les jours. */
    static boolean scheduled(int[] days, int dayOfWeek) {
        if (days == null || days.length == 0) return true;
        for (int d : days) if (d == dayOfWeek) return true;
        return false;
    }
}
