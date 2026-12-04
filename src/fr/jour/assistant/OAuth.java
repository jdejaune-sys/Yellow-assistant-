package fr.jour.assistant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/**
 * Connexion d'une boîte Outlook / Hotmail par OAuth 2 (code d'autorisation + PKCE, sans secret).
 * Microsoft n'accepte plus le mot de passe en IMAP : l'utilisateur se connecte sur la page de
 * Microsoft, qui renvoie ici un code à usage unique échangé contre un jeton d'accès.
 */
public class OAuth extends Activity {
    static final String AUTHORITY = "https://login.microsoftonline.com/common/oauth2/v2.0/";
    static final String REDIRECT = "fr.jour.assistant://oauth";
    static final String SCOPE = "offline_access https://outlook.office.com/IMAP.AccessAsUser.All";
    static final String PREFS = "oauth";
    static final long PENDING_MAX_MS = 15 * 60 * 1000L;
    static final Map<String, String[]> TOKENS = new HashMap<>();

    /** Jeton de renouvellement absent, expiré ou révoqué : il faut se reconnecter. */
    static final class Expired extends IOException {
        Expired(String message) {
            super(message);
        }
    }

    static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    static String random(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Prépare la connexion et renvoie l'adresse de la page de connexion Microsoft. */
    static String start(Context c, String email, String clientId, String space) throws Exception {
        if (clientId == null || !clientId.trim().matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"))
            throw new IllegalArgumentException("ID d’application invalide");
        if (email == null || !email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new IllegalArgumentException("Adresse mail invalide");
        String verifier = random(48);
        String challenge =
                Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(
                                MessageDigest.getInstance("SHA-256")
                                        .digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        String state = random(24);
        c.getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putString("state", state)
                .putString("verifier", verifier)
                .putString("email", email.trim())
                .putString("clientId", clientId.trim().toLowerCase())
                .putString("space", java.util.Arrays.asList(Mail.SPACES).contains(space) ? space : "Perso")
                .putLong("time", System.currentTimeMillis())
                .commit();
        return AUTHORITY
                + "authorize?client_id="
                + enc(clientId.trim())
                + "&response_type=code&response_mode=query&redirect_uri="
                + enc(REDIRECT)
                + "&scope="
                + enc(SCOPE)
                + "&code_challenge="
                + challenge
                + "&code_challenge_method=S256&state="
                + state
                + "&login_hint="
                + enc(email.trim())
                + "&prompt=select_account";
    }

    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        TextView wait = new TextView(this);
        wait.setText("Connexion à Outlook…");
        wait.setTextSize(18);
        wait.setGravity(Gravity.CENTER);
        setContentView(wait);

        Uri uri = getIntent().getData();
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String state = p.getString("state", null);
        String verifier = p.getString("verifier", null);
        String email = p.getString("email", "");
        String clientId = p.getString("clientId", "");
        String space = p.getString("space", "Perso");
        boolean fresh = System.currentTimeMillis() - p.getLong("time", 0) < PENDING_MAX_MS;
        // Usage unique : le même retour ne peut pas être rejoué.
        p.edit().remove("state").remove("verifier").commit();
        if (uri == null
                || state == null
                || verifier == null
                || !fresh
                || !MessageDigest.isEqual(
                        state.getBytes(StandardCharsets.US_ASCII),
                        String.valueOf(uri.getQueryParameter("state")).getBytes(StandardCharsets.US_ASCII))) {
            finishWith("Connexion Outlook expirée : recommence depuis Comptes.");
            return;
        }
        if (uri.getQueryParameter("error") != null || uri.getQueryParameter("code") == null) {
            finishWith("Connexion Outlook annulée.");
            return;
        }
        String code = uri.getQueryParameter("code");
        new Thread(
                        () -> {
                            String message = complete(code, verifier, email, clientId, space);
                            runOnUiThread(() -> finishWith(message));
                        })
                .start();
    }

    String complete(String code, String verifier, String email, String clientId, String space) {
        String id = Mail.newId();
        try {
            JSONObject t =
                    token(
                            clientId,
                            "grant_type=authorization_code&code="
                                    + enc(code)
                                    + "&redirect_uri="
                                    + enc(REDIRECT)
                                    + "&code_verifier="
                                    + enc(verifier)
                                    + "&scope="
                                    + enc(SCOPE));
            if (!t.has("refresh_token")) return "Microsoft n’a pas accordé l’accès hors connexion.";
            JSONObject a =
                    new JSONObject()
                            .put("id", id)
                            .put("provider", "outlook")
                            .put("label", "Outlook")
                            .put("email", email)
                            .put("host", "outlook.office365.com")
                            .put("port", 993)
                            .put("auth", "oauth")
                            .put("clientId", clientId)
                            .put("space", space);
            Secrets.put(this, "oauth:" + id, t.getString("refresh_token"));
            remember(id, t);
            try (Imap imap = Mail.connect(this, a, null)) {
                imap.examine("INBOX");
                imap.logout();
            }
            Mail.addOAuth(this, a);
            return "Outlook connecté : " + email;
        } catch (Exception e) {
            Secrets.remove(this, "oauth:" + id);
            if (e instanceof Expired) return "Microsoft a refusé : " + e.getMessage();
            return "Connexion Outlook impossible : " + Mail.explain(e, "outlook");
        }
    }

    void finishWith(String message) {
        startActivity(
                new Intent(this, Main.class)
                        .putExtra("quick", "accounts")
                        .putExtra("notice", message)
                        .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK
                                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                        | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    /** Jeton d'accès valide pour ce compte, renouvelé si besoin. */
    static synchronized String accessToken(Context c, JSONObject a) throws Exception {
        String id = a.getString("id");
        String[] cached = TOKENS.get(id);
        if (cached != null && Long.parseLong(cached[1]) > System.currentTimeMillis() + 60000)
            return cached[0];
        String refresh = Secrets.get(c, "oauth:" + id);
        if (refresh == null) throw new Expired("jeton absent");
        JSONObject t =
                token(
                        a.optString("clientId"),
                        "grant_type=refresh_token&refresh_token=" + enc(refresh) + "&scope=" + enc(SCOPE));
        if (t.has("refresh_token")) Secrets.put(c, "oauth:" + id, t.getString("refresh_token"));
        return remember(id, t);
    }

    static String remember(String id, JSONObject t) throws Exception {
        String token = t.getString("access_token");
        long expiry = System.currentTimeMillis() + t.optLong("expires_in", 3600) * 1000L;
        TOKENS.put(id, new String[] {token, String.valueOf(expiry)});
        return token;
    }

    /** Appel au point de jeton de Microsoft (client public : aucun secret). */
    static JSONObject token(String clientId, String form) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(AUTHORITY + "token").openConnection();
        conn.setRequestMethod("POST");
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream out = conn.getOutputStream()) {
            out.write(("client_id=" + enc(clientId) + "&" + form).getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        JSONObject json = new JSONObject(read(in));
        if (code >= 400) {
            String why = json.optString("error_description", json.optString("error", "erreur " + code));
            int cut = why.indexOf("\r");
            throw new Expired(cut > 0 ? why.substring(0, cut) : why);
        }
        return json;
    }

    static String read(InputStream in) throws IOException {
        if (in == null) return "{}";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try (InputStream s = in) {
            while ((n = s.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 256 * 1024) throw new IOException("Réponse trop longue");
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
