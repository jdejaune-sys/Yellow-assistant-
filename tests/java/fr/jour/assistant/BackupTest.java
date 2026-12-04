package fr.jour.assistant;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.crypto.SecretKey;

public class BackupTest {
    static byte[] seal(char[] pw, Map<String, byte[]> entries) throws Exception {
        byte[] salt = new byte[16], prefix = new byte[8];
        new Random(1).nextBytes(salt); new Random(2).nextBytes(prefix);
        byte[] header = Backup.header(Backup.ITERATIONS, salt, prefix);
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        raw.write(header);
        SecretKey key = Backup.derive(pw, salt, Backup.ITERATIONS);
        try (ZipOutputStream zip = new ZipOutputStream(new Backup.SealStream(raw, key, prefix, header))) {
            for (Map.Entry<String, byte[]> e : entries.entrySet()) Backup.entry(zip, e.getKey(), e.getValue());
        }
        return raw.toByteArray();
    }
    static Map<String, byte[]> open(byte[] file, char[] pw) throws Exception {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(file));
        byte[] magic = new byte[4]; in.readFully(magic); in.readUnsignedByte();
        int it = in.readInt(); byte[] salt = new byte[16], prefix = new byte[8]; in.readFully(salt); in.readFully(prefix);
        byte[] header = Backup.header(it, salt, prefix);
        Backup.OpenStream open = new Backup.OpenStream(in, Backup.derive(pw, salt, it), prefix, header);
        Map<String, byte[]> out = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(open)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) { ByteArrayOutputStream b = new ByteArrayOutputStream(); Backup.copy(zip, b); out.put(e.getName(), b.toByteArray()); }
            byte[] rest = new byte[Backup.CHUNK]; while (open.read(rest, 0, rest.length) != -1) {}
        }
        return out;
    }
    static String outcome(byte[] file, char[] pw) {
        try { open(file, pw); return "ok"; }
        catch (IOException e) { return e.getCause() instanceof javax.crypto.AEADBadTagException ? "mauvais-mdp" : "illisible:" + e.getMessage(); }
        catch (Exception e) { return "erreur:" + e; }
    }
    public static void main(String[] a) throws Exception {
        int fail = 0;
        char[] pw = "correct horse battery".toCharArray();
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("data.json", "{\"db\":{\"items\":[{\"title\":\"Café ☕\"}]}}".getBytes("UTF-8"));
        byte[] big = new byte[300_000]; new Random(3).nextBytes(big);
        entries.put("docs/123e4567-e89b-12d3-a456-426614174000", big);
        entries.put("meta.json", "{}".getBytes("UTF-8"));
        long t0 = System.currentTimeMillis();
        byte[] file = seal(pw, entries);
        Map<String, byte[]> back = open(file, pw);
        boolean same = back.keySet().equals(entries.keySet());
        for (String k : entries.keySet()) same &= Arrays.equals(entries.get(k), back.get(k));
        System.out.println("Aller-retour (" + file.length + " octets, " + (System.currentTimeMillis()-t0) + " ms) : " + (same ? "OK" : "ÉCHEC")); if (!same) fail++;
        String r = outcome(file, "mauvais mot de passe".toCharArray());
        System.out.println("Mauvais mot de passe : " + r); if (!r.equals("mauvais-mdp")) fail++;
        byte[] tampered = file.clone(); tampered[tampered.length / 2] ^= 1;
        r = outcome(tampered, pw); System.out.println("Octet modifié : " + r); if (r.equals("ok")) fail++;
        byte[] truncated = Arrays.copyOf(file, file.length - 40);
        r = outcome(truncated, pw); System.out.println("Fin tronquée : " + r); if (r.equals("ok")) fail++;
        // Retirer entièrement le dernier bloc : doit échouer (pas de bloc final).
        int pos = 33; int lastStart = -1;
        while (pos < file.length) { int len = ((file[pos]&0xff)<<24)|((file[pos+1]&0xff)<<16)|((file[pos+2]&0xff)<<8)|(file[pos+3]&0xff); if (file[pos+4] == 1) lastStart = pos; pos += 5 + len; }
        byte[] noFinal = Arrays.copyOf(file, lastStart);
        r = outcome(noFinal, pw); System.out.println("Dernier bloc retiré : " + r); if (r.equals("ok")) fail++;
        byte[] header = Arrays.copyOf(file, 33); header[5] ^= 1; // itérations modifiées
        byte[] badHeader = file.clone(); System.arraycopy(header, 0, badHeader, 0, 33);
        r = outcome(badHeader, pw); System.out.println("En-tête modifié : " + r); if (r.equals("ok")) fail++;
        System.out.println(fail == 0 ? "Tous les tests de sauvegarde passent" : fail + " échec(s)");
        System.exit(fail);
    }
}
