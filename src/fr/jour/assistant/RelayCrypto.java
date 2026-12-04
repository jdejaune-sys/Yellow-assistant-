package fr.jour.assistant;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Chiffrement des bilans MT5 transmis par le relais ntfy.sh. Le code de jumelage (20 octets,
 * affiché en base 32) est partagé entre le téléphone et l'Expert Advisor ; le relais ne voit que
 * des messages chiffrés et authentifiés.
 *
 * <p>Message : « YB2:nonce:chiffré:mac » en hexadécimal. Chiffrement AES-256-CTR (compteur sur les
 * 4 derniers octets du nonce), puis HMAC-SHA256 sur « YB2 » || nonce || chiffré. Clés dérivées par
 * SHA-256(étiquette || secret). Ces primitives sont toutes disponibles en MQL5 (CryptEncode).
 */
final class RelayCrypto {
    private RelayCrypto() {}

    static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    static final int SECRET_BYTES = 20;

    static byte[] sha256(byte[]... parts) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        for (byte[] p : parts) d.update(p);
        return d.digest();
    }

    static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    /** Code de jumelage lisible : 8 groupes de 4 caractères. */
    static String code(byte[] secret) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : secret) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                sb.append(ALPHABET.charAt((buffer >> bits) & 31));
            }
        }
        if (bits > 0) sb.append(ALPHABET.charAt((buffer << (5 - bits)) & 31));
        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < sb.length(); i++) {
            if (i > 0 && i % 4 == 0) grouped.append('-');
            grouped.append(sb.charAt(i));
        }
        return grouped.toString();
    }

    /** Code de jumelage → secret, ou null s'il est mal recopié. */
    static byte[] parse(String code) {
        if (code == null) return null;
        String s = code.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
        byte[] out = new byte[SECRET_BYTES];
        int n = 0;
        int buffer = 0;
        int bits = 0;
        for (int i = 0; i < s.length(); i++) {
            int v = ALPHABET.indexOf(s.charAt(i));
            if (v < 0) return null;
            buffer = (buffer << 5) | v;
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                if (n >= SECRET_BYTES) return null;
                out[n++] = (byte) (buffer >> bits);
            }
        }
        return n == SECRET_BYTES ? out : null;
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }

    static byte[] unhex(String s) {
        if (s.length() % 2 != 0 || !s.matches("[0-9a-fA-F]*")) return null;
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++)
            out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return out;
    }

    /** Sujet ntfy dérivé du secret : impossible à deviner sans le code. */
    static String topic(byte[] secret) throws Exception {
        return "yellow-" + hex(sha256(ascii("yellow-topic"), secret)).substring(0, 32);
    }

    static byte[] key(byte[] secret, String label) throws Exception {
        return sha256(ascii(label), secret);
    }

    static byte[] mac(byte[] secret, byte[] nonce, byte[] cipher) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key(secret, "yellow-mac"), "HmacSHA256"));
        mac.update(ascii("YB2"));
        mac.update(nonce);
        mac.update(cipher);
        return mac.doFinal();
    }

    static byte[] ctr(byte[] secret, byte[] nonce, byte[] data) throws Exception {
        Cipher c = Cipher.getInstance("AES/CTR/NoPadding");
        c.init(
                Cipher.ENCRYPT_MODE,
                new SecretKeySpec(key(secret, "yellow-enc"), "AES"),
                new IvParameterSpec(nonce));
        return c.doFinal(data);
    }

    /** Message chiffré (utilisé par les tests et pour vérifier le jumelage). */
    static String seal(byte[] secret, byte[] nonce, String plain) throws Exception {
        byte[] cipher = ctr(secret, nonce, plain.getBytes(StandardCharsets.UTF_8));
        return "YB2:" + hex(nonce) + ":" + hex(cipher) + ":" + hex(mac(secret, nonce, cipher));
    }

    /** Texte d'un message authentique, ou null (format, code ou intégrité incorrects). */
    static String open(byte[] secret, String message) {
        try {
            String[] parts = message.trim().split(":");
            if (parts.length != 4 || !parts[0].equals("YB2")) return null;
            byte[] nonce = unhex(parts[1]);
            byte[] cipher = unhex(parts[2]);
            byte[] tag = unhex(parts[3]);
            if (nonce == null || nonce.length != 16 || cipher == null || tag == null) return null;
            if (!MessageDigest.isEqual(tag, mac(secret, nonce, cipher))) return null;
            return new String(ctr(secret, nonce, cipher), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
