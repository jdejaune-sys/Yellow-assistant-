package fr.jour.assistant;

/**
 * Règles pures (testées) des réponses d'IA au format « chat » (Muse de Meta) : le modèle peut
 * entourer l'objet JSON demandé d'un bloc ```json ou d'une phrase ; seul l'objet est gardé.
 */
final class AiRules {
    private AiRules() {}

    /** Modèles Muse proposés ; muse-spark-1.3 par défaut. */
    static final String MUSE_DEFAULT = "muse-spark-1.3";

    static boolean modelName(String model) {
        return model != null && model.matches("[a-z0-9.-]{3,80}");
    }

    /** Premier objet JSON complet du texte (accolades équilibrées, hors chaînes), ou null. */
    static String jsonObject(String text) {
        if (text == null) return null;
        int start = text.indexOf('{');
        while (start >= 0) {
            int depth = 0;
            boolean string = false, escaped = false;
            for (int i = start; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (string) {
                    if (escaped) escaped = false;
                    else if (ch == '\\') escaped = true;
                    else if (ch == '"') string = false;
                } else if (ch == '"') string = true;
                else if (ch == '{') depth++;
                else if (ch == '}' && --depth == 0) return text.substring(start, i + 1);
            }
            start = text.indexOf('{', start + 1);
        }
        return null;
    }

    /** Message d'erreur de l'API Meta, lisible tel quel. */
    static String museError(int code, String detail) {
        if (code == 401) return "Clé API Meta refusée. Vérifie-la dans « Configurer mon IA ».";
        if (code == 403)
            return "Meta refuse l’accès à Muse avec cette clé (pays, facturation ou modèle)"
                    + (detail == null || detail.isEmpty() ? "." : " : " + detail);
        if (code == 404) return "Modèle Muse inconnu : vérifie son nom (" + MUSE_DEFAULT + " par défaut).";
        if (code == 429) return "Limite d’utilisation de Muse atteinte. Réessaie plus tard.";
        if (code >= 500) return "Muse est momentanément indisponible. Réessaie plus tard.";
        return "Muse a refusé la requête (" + code + ")" + (detail == null || detail.isEmpty() ? "" : " : " + detail);
    }
}
