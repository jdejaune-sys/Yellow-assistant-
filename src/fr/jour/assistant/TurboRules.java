package fr.jour.assistant;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sheet TurboTracker, partie sans dépendance Android (testée hors appareil par ConnectTest) :
 * lien du Sheet, adresse de l'application Web, scores saisis, script rempli, messages d'erreur.
 */
final class TurboRules {
    private TurboRules() {}

    private static final Pattern SHEET = Pattern.compile("/spreadsheets/d/([A-Za-z0-9_-]{20,})");
    private static final Pattern BARE = Pattern.compile("^[A-Za-z0-9_-]{30,}$");
    private static final Pattern EXEC =
            Pattern.compile(
                    "^https://script\\.google\\.com/(a/macros/[^/\\s]+|macros)/s/[A-Za-z0-9_-]+/exec$");
    private static final Pattern DAY = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    /** Identifiant du Sheet tiré de son lien (ou l'identifiant seul), "" s'il n'y en a pas. */
    static String sheetId(String link) {
        String s = link == null ? "" : link.trim();
        Matcher m = SHEET.matcher(s);
        if (m.find()) return m.group(1);
        return BARE.matcher(s).matches() ? s : "";
    }

    /** Adresse d'application Web Apps Script (…/macros/s/…/exec) ? */
    static boolean execUrl(String url) {
        return url != null && EXEC.matcher(url.trim()).matches();
    }

    /** Score saisi : "" (non renseigné) ou un entier de 0 à 100. */
    static boolean score(String v) {
        if (v == null || v.isEmpty()) return true;
        if (!v.matches("\\d{1,3}")) return false;
        return Integer.parseInt(v) <= 100;
    }

    static boolean day(String d) {
        return d != null && DAY.matcher(d).matches();
    }

    /** Script à coller dans Apps Script : le modèle avec l'identifiant du Sheet et le jeton. */
    static String fill(String template, String sheet, String token) {
        return template.replace("%SHEET_ID%", sheet).replace("%TOKEN%", token);
    }

    /** Message lisible pour une réponse du script ({ok:false, error}). */
    static String message(String error) {
        if ("unauthorized".equals(error))
            return "Jeton refusé : recopie le script depuis Yellow, puis Déployer → Gérer les déploiements → Nouvelle version";
        if (error != null && error.contains("openById"))
            return "Le script n’a pas accès au Sheet : vérifie le lien du Sheet puis réautorise le script";
        if ("type".equals(error))
            return "Ce n’est pas le script de Yellow : colle le script copié depuis Yellow";
        return "Script : " + (error == null || error.isEmpty() ? "erreur inconnue" : error);
    }
}
