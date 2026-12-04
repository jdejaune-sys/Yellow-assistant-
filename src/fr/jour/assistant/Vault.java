package fr.jour.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;

/**
 * Coffre d'identifiants chiffré par AES-GCM avec une clé Android Keystore qui exige
 * l'authentification de l'appareil. Lié au téléphone : il n'est pas sauvegardé.
 */
public class Vault extends Activity {
    static final String ALIAS = "vault1";
    static final int PASSWORD_HIDDEN =
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    static final int PASSWORD_VISIBLE =
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;

    JSONArray data;
    LinearLayout list;
    boolean unlocked;

    void info(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        Intent confirm =
                keyguard.createConfirmDeviceCredentialIntent(
                        "Coffre personnel", "Confirme ton identité pour ouvrir le coffre local.");
        if (confirm == null) {
            info("Configure un verrouillage sur le téléphone pour ouvrir le coffre.");
            finish();
        } else startActivityForResult(confirm, 1);
    }

    SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias(ALIAS)) {
            KeyGenerator generator =
                    KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(
                    new KeyGenParameterSpec.Builder(
                                    ALIAS,
                                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setUserAuthenticationRequired(true)
                            .setUserAuthenticationValidityDurationSeconds(120)
                            .build());
            generator.generateKey();
        }
        return (SecretKey) store.getKey(ALIAS, null);
    }

    @Override
    protected void onActivityResult(int request, int code, Intent result) {
        super.onActivityResult(request, code, result);
        if (request != 1 || code != RESULT_OK) {
            finish();
            return;
        }
        try {
            String stored = getSharedPreferences("vault", 0).getString("cipher", null);
            data = new JSONArray();
            if (stored != null) {
                JSONArray parts = new JSONArray(stored);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(
                        Cipher.DECRYPT_MODE,
                        key(),
                        new GCMParameterSpec(128, Base64.decode(parts.getString(0), 0)));
                data =
                        new JSONArray(
                                new String(
                                        cipher.doFinal(Base64.decode(parts.getString(1), 0)),
                                        StandardCharsets.UTF_8));
            } else key();
            unlocked = true;
            draw();
        } catch (Exception e) {
            info("Ouverture impossible. Vérifie le verrouillage de l’appareil.");
            finish();
        }
    }

    void save(JSONArray next) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        String stored =
                new JSONArray()
                        .put(Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                        .put(
                                Base64.encodeToString(
                                        cipher.doFinal(
                                                next.toString().getBytes(StandardCharsets.UTF_8)),
                                        Base64.NO_WRAP))
                        .toString();
        SharedPreferences prefs = getSharedPreferences("vault", 0);
        if (!prefs.edit().putString("cipher", stored).commit()) throw new Exception();
        data = next;
    }

    void draw() {
        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(32, 32, 32, 32);
        scroll.addView(list);
        setContentView(scroll);
        TextView title = new TextView(this);
        title.setText("Coffre personnel");
        title.setTextSize(28);
        list.addView(title);
        TextView hint = new TextView(this);
        hint.setText(
                "Coffre local lié à ce téléphone. Il n’est pas inclus dans les sauvegardes et la"
                        + " désinstallation efface ses entrées.");
        list.addView(hint);
        Button add = new Button(this);
        add.setText("Ajouter un identifiant");
        list.addView(add);
        add.setOnClickListener(v -> edit(-1));
        for (int i = 0; i < data.length(); i++) {
            final int id = i;
            Button entry = new Button(this);
            entry.setText(data.optJSONArray(i).optString(0));
            list.addView(entry);
            entry.setOnClickListener(v -> edit(id));
        }
    }

    void edit(int id) {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        EditText[] inputs = new EditText[3];
        String[] hints = {"Service", "Identifiant", "Mot de passe"};
        for (int n = 0; n < 3; n++) {
            EditText input = new EditText(this);
            inputs[n] = input;
            input.setSingleLine();
            input.setHint(hints[n]);
            input.setSaveEnabled(false);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            if (n == 2) input.setInputType(PASSWORD_HIDDEN);
            if (id >= 0) input.setText(data.optJSONArray(id).optString(n));
            fields.addView(input);
        }
        CheckBox show = new CheckBox(this);
        show.setText("Afficher le mot de passe");
        fields.addView(show);
        show.setOnCheckedChangeListener(
                (box, on) -> inputs[2].setInputType(on ? PASSWORD_VISIBLE : PASSWORD_HIDDEN));

        AlertDialog.Builder builder =
                new AlertDialog.Builder(this)
                        .setView(fields)
                        .setNegativeButton("Fermer", null)
                        .setPositiveButton(
                                "Enregistrer",
                                (dialog, which) -> {
                                    try {
                                        JSONArray entry = new JSONArray();
                                        for (EditText input : inputs)
                                            entry.put(input.getText().toString());
                                        if (entry.getString(0).trim().isEmpty()) {
                                            info("Nom du service requis");
                                            return;
                                        }
                                        JSONArray next = new JSONArray(data.toString());
                                        next.put(id < 0 ? next.length() : id, entry);
                                        save(next);
                                        draw();
                                    } catch (Exception e) {
                                        info(
                                                "Enregistrement impossible. Rouvre le coffre pour"
                                                        + " t’authentifier.");
                                    }
                                });
        if (id >= 0)
            builder.setNeutralButton(
                    "Supprimer",
                    (dialog, which) ->
                            new AlertDialog.Builder(this)
                                    .setMessage(
                                            "Supprimer « "
                                                    + data.optJSONArray(id).optString(0)
                                                    + " » du coffre ?")
                                    .setNegativeButton("Annuler", null)
                                    .setPositiveButton("Supprimer", (d, w) -> remove(id))
                                    .show());
        AlertDialog dialog = builder.create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }

    void remove(int id) {
        try {
            JSONArray next = new JSONArray();
            for (int i = 0; i < data.length(); i++) if (i != id) next.put(data.get(i));
            save(next);
            draw();
        } catch (Exception e) {
            info("Suppression impossible. Rouvre le coffre pour t’authentifier.");
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (unlocked) {
            data = null;
            finish();
        }
    }
}
