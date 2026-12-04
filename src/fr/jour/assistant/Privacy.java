package fr.jour.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Politique de confidentialité affichée par Health Connect avant d'accorder l'accès aux données
 * de santé (activité exigée par Android pour toute application qui les demande).
 */
public class Privacy extends Activity {
    static final String TEXT =
            "Yellow Assistant et tes données de santé\n\n"
                    + "Yellow lit dans Health Connect tes pas, ton sommeil, ta fréquence cardiaque, tes"
                    + " activités, ton poids et ta saturation en oxygène pour afficher ton bilan du jour,"
                    + " calculer des scores de sommeil et de forme et composer le briefing du matin.\n\n"
                    + "Ces données restent sur ce téléphone. Yellow ne les envoie à aucun serveur, ne les"
                    + " partage avec personne et n'écrit rien dans Health Connect. Elles ne sont jamais"
                    + " transmises à une IA.\n\n"
                    + "Tu peux retirer l'accès à tout moment dans Paramètres > Health Connect >"
                    + " Autorisations des applications > Yellow Assistant. La désinstallation de Yellow"
                    + " efface les données qu'il a mises en cache.";

    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        TextView text = new TextView(this);
        text.setText(TEXT);
        text.setTextSize(17);
        text.setLineSpacing(0, 1.25f);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        text.setPadding(pad, pad * 2, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        setContentView(scroll);
    }
}
