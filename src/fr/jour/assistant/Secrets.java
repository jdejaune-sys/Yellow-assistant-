package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;

/**
 * Petits secrets (clé API) chiffrés avec une clé Android Keystore propre à ce téléphone. Ils ne
 * sont jamais renvoyés à la page web ni inclus dans les sauvegardes.
 */
final class Secrets {
    private Secrets() {}

    static final String ALIAS = "secrets1";
    static final String PREFS = "secrets";

    static synchronized SecretKey key() throws Exception {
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
                            .build());
            generator.generateKey();
        }
        return (SecretKey) store.getKey(ALIAS, null);
    }

    static void put(Context context, String name, String value) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        String stored =
                new JSONArray()
                        .put(Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                        .put(
                                Base64.encodeToString(
                                        cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)),
                                        Base64.NO_WRAP))
                        .toString();
        if (!prefs(context).edit().putString(name, stored).commit()) throw new Exception();
    }

    static String get(Context context, String name) {
        String stored = prefs(context).getString(name, null);
        if (stored == null) return null;
        try {
            JSONArray parts = new JSONArray(stored);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    key(),
                    new GCMParameterSpec(128, Base64.decode(parts.getString(0), Base64.NO_WRAP)));
            return new String(
                    cipher.doFinal(Base64.decode(parts.getString(1), Base64.NO_WRAP)),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    static boolean has(Context context, String name) {
        return prefs(context).contains(name);
    }

    static void remove(Context context, String name) {
        prefs(context).edit().remove(name).apply();
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
