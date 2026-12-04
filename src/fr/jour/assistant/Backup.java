package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Sauvegarde chiffrée par mot de passe (fichier .yab).
 *
 * <p>Format : en-tête « YAB2 », version, nombre d'itérations PBKDF2, sel (16 octets) et préfixe de
 * nonce (8 octets), puis une suite de blocs AES-256-GCM de 64 Kio au plus. Chaque bloc porte sa
 * longueur et un drapeau « dernier bloc » ; son nonce contient son numéro d'ordre et l'en-tête
 * entier est authentifié avec chaque bloc, ce qui empêche de retirer, d'inverser ou de tronquer
 * des blocs sans que la lecture échoue. Le contenu déchiffré est une archive ZIP : data.json
 * (données de la page), meta.json (noms et types des documents) et docs/&lt;id&gt; (documents).
 *
 * <p>Le coffre (lié au Keystore du téléphone) et la clé API ne sont pas sauvegardés.
 */
final class Backup {
    private Backup() {}

    static final byte[] MAGIC = {'Y', 'A', 'B', '2'};
    static final int VERSION = 1;
    static final int ITERATIONS = 210_000;
    static final int MAX_ITERATIONS = 5_000_000;
    static final int CHUNK = 64 * 1024;
    static final int TAG = 16;
    static final String DOC_ID = "[a-f0-9-]{36}";

    /** Mot de passe incorrect ou fichier modifié. */
    static final class WrongPassword extends Exception {}

    static void write(
            Context context, OutputStream raw, char[] password, String data, JSONArray docIds)
            throws Exception {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        byte[] prefix = new byte[8];
        random.nextBytes(salt);
        random.nextBytes(prefix);
        byte[] header = header(ITERATIONS, salt, prefix);
        raw.write(header);
        SecretKey key = derive(password, salt, ITERATIONS);

        SharedPreferences types = context.getSharedPreferences("docTypes", 0);
        SharedPreferences names = context.getSharedPreferences("docNames", 0);
        JSONObject meta = new JSONObject();
        try (ZipOutputStream zip = new ZipOutputStream(new SealStream(raw, key, prefix, header))) {
            entry(zip, "data.json", data.getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < docIds.length(); i++) {
                String id = docIds.optString(i);
                File file = new File(context.getFilesDir(), id);
                if (!id.matches(DOC_ID) || !file.isFile()) continue;
                zip.putNextEntry(new ZipEntry("docs/" + id));
                try (InputStream in = new java.io.FileInputStream(file)) {
                    copy(in, zip);
                }
                zip.closeEntry();
                meta.put(
                        id,
                        new JSONObject()
                                .put("type", types.getString(id, "application/octet-stream"))
                                .put("name", names.getString(id, "Document")));
            }
            entry(zip, "meta.json", meta.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Déchiffre une sauvegarde, réinstalle ses documents et renvoie les données de la page. */
    static String read(Context context, InputStream raw, char[] password) throws Exception {
        DataInputStream in = new DataInputStream(raw);
        byte[] magic = new byte[4];
        in.readFully(magic);
        if (!Arrays.equals(magic, MAGIC) || in.readUnsignedByte() != VERSION)
            throw new IOException("format");
        int iterations = in.readInt();
        if (iterations < 10_000 || iterations > MAX_ITERATIONS) throw new IOException("format");
        byte[] salt = new byte[16];
        byte[] prefix = new byte[8];
        in.readFully(salt);
        in.readFully(prefix);
        byte[] header = header(iterations, salt, prefix);
        SecretKey key = derive(password, salt, iterations);

        String data = null;
        JSONObject meta = new JSONObject();
        File staging = new File(context.getCacheDir(), "restauration");
        deleteTree(staging);
        staging.mkdirs();
        OpenStream open = new OpenStream(in, key, prefix, header);
        try (ZipInputStream zip = new ZipInputStream(open)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if ("data.json".equals(name)) data = text(zip);
                else if ("meta.json".equals(name)) meta = new JSONObject(text(zip));
                else if (name.startsWith("docs/") && name.substring(5).matches(DOC_ID)) {
                    try (OutputStream out =
                            new FileOutputStream(new File(staging, name.substring(5)))) {
                        copy(zip, out);
                    }
                }
            }
            // Lit jusqu'au dernier bloc pour vérifier que rien n'a été tronqué.
            byte[] rest = new byte[CHUNK];
            while (open.read(rest, 0, rest.length) != -1) {}
        } catch (IOException e) {
            deleteTree(staging);
            if (e.getCause() instanceof AEADBadTagException) throw new WrongPassword();
            throw e;
        }
        if (data == null) {
            deleteTree(staging);
            throw new IOException("data.json manquant");
        }
        // Tout a été lu et authentifié : on installe les documents.
        SharedPreferences.Editor types = context.getSharedPreferences("docTypes", 0).edit();
        SharedPreferences.Editor names = context.getSharedPreferences("docNames", 0).edit();
        File[] files = staging.listFiles();
        for (File file : files == null ? new File[0] : files) {
            String id = file.getName();
            File target = new File(context.getFilesDir(), id);
            if (!file.renameTo(target)) continue;
            JSONObject info = meta.optJSONObject(id);
            if (info != null) {
                types.putString(id, info.optString("type", "application/octet-stream"));
                names.putString(id, info.optString("name", "Document"));
            }
        }
        types.apply();
        names.apply();
        deleteTree(staging);
        return data;
    }

    static byte[] header(int iterations, byte[] salt, byte[] prefix) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.write(MAGIC);
        out.writeByte(VERSION);
        out.writeInt(iterations);
        out.write(salt);
        out.write(prefix);
        return bytes.toByteArray();
    }

    static SecretKey derive(char[] password, byte[] salt, int iterations) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            byte[] key =
                    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                            .generateSecret(spec)
                            .getEncoded();
            return new SecretKeySpec(key, "AES");
        } finally {
            spec.clearPassword();
        }
    }

    static byte[] nonce(byte[] prefix, int counter) {
        return ByteBuffer.allocate(12).put(prefix).putInt(counter).array();
    }

    static byte[] aad(byte[] header, boolean last) {
        byte[] aad = Arrays.copyOf(header, header.length + 1);
        aad[header.length] = (byte) (last ? 1 : 0);
        return aad;
    }

    /** Chiffre le flux par blocs authentifiés. */
    static final class SealStream extends FilterOutputStream {
        final SecretKey key;
        final byte[] prefix;
        final byte[] header;
        final byte[] buffer = new byte[CHUNK];
        int used;
        int counter;
        boolean closed;

        SealStream(OutputStream out, SecretKey key, byte[] prefix, byte[] header) {
            super(out);
            this.key = key;
            this.prefix = prefix;
            this.header = header;
        }

        @Override
        public void write(int b) throws IOException {
            write(new byte[] {(byte) b}, 0, 1);
        }

        @Override
        public void write(byte[] data, int offset, int length) throws IOException {
            while (length > 0) {
                if (used == CHUNK) seal(false);
                int n = Math.min(length, CHUNK - used);
                System.arraycopy(data, offset, buffer, used, n);
                used += n;
                offset += n;
                length -= n;
            }
        }

        void seal(boolean last) throws IOException {
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(
                        Cipher.ENCRYPT_MODE,
                        key,
                        new GCMParameterSpec(TAG * 8, nonce(prefix, counter++)));
                cipher.updateAAD(aad(header, last));
                byte[] sealed = cipher.doFinal(buffer, 0, used);
                DataOutputStream data = new DataOutputStream(out);
                data.writeInt(sealed.length);
                data.writeByte(last ? 1 : 0);
                data.write(sealed);
                used = 0;
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException(e);
            }
        }

        @Override
        public void flush() throws IOException {
            out.flush();
        }

        @Override
        public void close() throws IOException {
            if (closed) return;
            closed = true;
            seal(true);
            out.close();
        }
    }

    /** Déchiffre et vérifie les blocs, dans l'ordre, jusqu'au dernier. */
    static final class OpenStream extends InputStream {
        final DataInputStream in;
        final SecretKey key;
        final byte[] prefix;
        final byte[] header;
        byte[] plain = new byte[0];
        int position;
        int counter;
        boolean finished;

        OpenStream(DataInputStream in, SecretKey key, byte[] prefix, byte[] header) {
            this.in = in;
            this.key = key;
            this.prefix = prefix;
            this.header = header;
        }

        boolean fill() throws IOException {
            while (position >= plain.length) {
                if (finished) return false;
                int length;
                boolean last;
                try {
                    length = in.readInt();
                    last = in.readUnsignedByte() == 1;
                } catch (EOFException e) {
                    throw new IOException("sauvegarde tronquée");
                }
                if (length < TAG || length > CHUNK + TAG) throw new IOException("bloc invalide");
                byte[] sealed = new byte[length];
                in.readFully(sealed);
                try {
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(
                            Cipher.DECRYPT_MODE,
                            key,
                            new GCMParameterSpec(TAG * 8, nonce(prefix, counter++)));
                    cipher.updateAAD(aad(header, last));
                    plain = cipher.doFinal(sealed);
                } catch (AEADBadTagException e) {
                    throw new IOException(e);
                } catch (Exception e) {
                    throw new IOException(e);
                }
                position = 0;
                if (last) {
                    finished = true;
                    if (in.read() != -1) throw new IOException("données après la fin");
                }
            }
            return true;
        }

        @Override
        public int read() throws IOException {
            if (!fill()) return -1;
            return plain[position++] & 0xff;
        }

        @Override
        public int read(byte[] target, int offset, int length) throws IOException {
            if (length == 0) return 0;
            if (!fill()) return -1;
            int n = Math.min(length, plain.length - position);
            System.arraycopy(plain, position, target, offset, n);
            position += n;
            return n;
        }
    }

    static void entry(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    static String text(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        copy(in, bytes);
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[32768];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
    }

    static void deleteTree(File dir) {
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }
}
