package fr.jour.assistant;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Client IMAP minimal. La relève est en lecture seule : la boîte est ouverte avec EXAMINE et les
 * messages lus avec BODY.PEEK, donc rien n'est marqué comme lu. Seule la suppression demandée
 * dans Yellow modifie la boîte : SELECT puis déplacement vers la corbeille.
 */
final class Imap implements Closeable {
    static final int MAX_LITERAL = 4 * 1024 * 1024;

    /** Réponse négative du serveur (identifiants refusés, commande rejetée…). */
    static final class Refused extends IOException {
        Refused(String message) {
            super(message);
        }
    }

    final Socket socket;
    final BufferedInputStream in;
    final OutputStream out;
    final List<String> capabilities = new ArrayList<>();
    final List<Long> found = new ArrayList<>();
    final List<Map<String, Object>> fetched = new ArrayList<>();
    /** Réponses LIST : {attributs, nom}. */
    final List<String[]> listed = new ArrayList<>();
    long uidValidity;
    long exists;
    int tag;

    Imap(Socket socket, InputStream in, OutputStream out) {
        this.socket = socket;
        this.in = new BufferedInputStream(in, 16384);
        this.out = out;
    }

    /** Connexion TLS directe (port 993) avec vérification du certificat et du nom d'hôte. */
    static Imap open(String host, int port) throws IOException {
        Socket plain = new Socket();
        plain.connect(new InetSocketAddress(host, port), 15000);
        SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        SSLSocket s = (SSLSocket) factory.createSocket(plain, host, port, true);
        s.setSoTimeout(30000);
        SSLParameters params = s.getSSLParameters();
        params.setEndpointIdentificationAlgorithm("HTTPS");
        s.setSSLParameters(params);
        s.startHandshake();
        if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, s.getSession())) {
            s.close();
            throw new SSLPeerUnverifiedException("Certificat non valide pour " + host);
        }
        Imap imap = new Imap(s, s.getInputStream(), s.getOutputStream());
        imap.greeting();
        return imap;
    }

    /** Message d'accueil du serveur, et ses capacités si elles y figurent. */
    void greeting() throws IOException {
        String first = word();
        if (!"*".equals(first)) throw new IOException("Réponse inattendue du serveur");
        String status = word().toUpperCase(Locale.ROOT);
        String text = rest();
        if (status.equals("BYE")) throw new Refused(text);
        capabilitiesFrom(text);
    }

    void capabilitiesFrom(String text) {
        Matcher m = Pattern.compile("\\[CAPABILITY ([^\\]]*)\\]", Pattern.CASE_INSENSITIVE).matcher(text);
        if (m.find()) setCapabilities(m.group(1));
    }

    void setCapabilities(String list) {
        capabilities.clear();
        for (String c : list.trim().split("\\s+")) capabilities.add(c.toUpperCase(Locale.ROOT));
    }

    boolean can(String capability) {
        return capabilities.contains(capability.toUpperCase(Locale.ROOT));
    }

    void capability() throws IOException {
        run("CAPABILITY");
    }

    void login(String user, String password) throws IOException {
        run("LOGIN ", astring(user), " ", astring(password));
    }

    /** Authentification OAuth 2 (Outlook) : SASL XOAUTH2. */
    void xoauth2(String user, String accessToken) throws IOException {
        String sasl = "user=" + user + "\u0001auth=Bearer " + accessToken + "\u0001\u0001";
        String encoded = Base64.getEncoder().encodeToString(sasl.getBytes(StandardCharsets.UTF_8));
        if (can("SASL-IR")) run("AUTHENTICATE XOAUTH2 " + encoded);
        else run("AUTHENTICATE XOAUTH2", new Continuation(encoded));
    }

    /** Ouvre une boîte en lecture seule ; renseigne uidValidity et exists. */
    void examine(String mailbox) throws IOException {
        uidValidity = 0;
        exists = 0;
        run("EXAMINE ", astring(mailbox));
    }

    /** Ouvre une boîte en écriture (suppression). */
    void select(String mailbox) throws IOException {
        uidValidity = 0;
        exists = 0;
        run("SELECT ", astring(mailbox));
    }

    /** Noms usuels des corbeilles quand le serveur n'annonce pas l'attribut \Trash. */
    static final List<String> TRASH_NAMES =
            java.util.Arrays.asList(
                    "trash",
                    "deleted",
                    "deleted items",
                    "deleted messages",
                    "corbeille",
                    "&amk-l&aok-ments supprim&aok-s"); // « Éléments supprimés » en UTF-7 modifié

    /** Corbeille du compte (attribut spécial \Trash, sinon nom usuel), ou null. */
    String trashFolder() throws IOException {
        listed.clear();
        run("LIST \"\" \"*\"");
        for (String[] f : listed)
            if (f[0].toUpperCase(Locale.ROOT).contains("\\TRASH")) return f[1];
        for (String[] f : listed) {
            String leaf = f[1].toLowerCase(Locale.ROOT).replaceAll(".*[./]", "");
            if (TRASH_NAMES.contains(leaf)) return f[1];
        }
        return null;
    }

    /**
     * Met des messages de la boîte ouverte à la corbeille (MOVE, ou COPY puis effacement). Sans
     * corbeille, ils sont effacés.
     */
    void moveToTrash(List<Long> uids, String trash) throws IOException {
        if (uids.isEmpty()) return;
        if (trash == null) throw new Refused("Corbeille introuvable dans la boîte d’origine");
        if (!can("MOVE") && !can("UIDPLUS"))
            throw new Refused("Le serveur ne permet pas de déplacer uniquement les mails sélectionnés");
        StringBuilder set = new StringBuilder();
        for (Long u : uids) set.append(set.length() > 0 ? "," : "").append(u);
        if (can("MOVE")) {
            run("UID MOVE " + set + " ", astring(trash));
            return;
        }
        run("UID COPY " + set + " ", astring(trash));
        run("UID STORE " + set + " +FLAGS.SILENT (\\Deleted)");
        run("UID EXPUNGE " + set);
    }

    /** UID SEARCH : liste des UID correspondant aux critères. */
    List<Long> search(String criteria) throws IOException {
        found.clear();
        run("UID SEARCH " + criteria);
        return new ArrayList<>(found);
    }

    /** UID FETCH : une table élément → valeur par message. */
    List<Map<String, Object>> fetch(String uids, String items) throws IOException {
        fetched.clear();
        run("UID FETCH " + uids + " " + items);
        return new ArrayList<>(fetched);
    }

    void logout() {
        try {
            run("LOGOUT");
        } catch (IOException ignored) {
            // la connexion est fermée de toute façon
        }
    }

    @Override
    public void close() {
        try {
            if (socket != null) socket.close();
            else {
                in.close();
                out.close();
            }
        } catch (IOException ignored) {
        }
    }

    /** Partie de commande envoyée après une réponse « + » du serveur. */
    static final class Continuation {
        final byte[] data;
        final boolean literal;

        Continuation(String line) {
            data = line.getBytes(StandardCharsets.UTF_8);
            literal = false;
        }

        Continuation(byte[] literal) {
            data = literal;
            this.literal = true;
        }
    }

    /** Chaîne IMAP : entre guillemets si possible, sinon littéral (caractères non ASCII). */
    static Object astring(String s) {
        boolean simple = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c > 0x7e) simple = false;
        }
        if (simple) return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        return new Continuation(s.getBytes(StandardCharsets.UTF_8));
    }

    /** Envoie une commande puis lit les réponses jusqu'à la réponse étiquetée. */
    void run(Object... parts) throws IOException {
        String id = "Y" + (++tag);
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        line.write((id + " ").getBytes(StandardCharsets.US_ASCII));
        List<Continuation> waiting = new ArrayList<>();
        for (Object part : parts) {
            if (part instanceof Continuation && ((Continuation) part).literal) {
                Continuation c = (Continuation) part;
                line.write(("{" + c.data.length + "}").getBytes(StandardCharsets.US_ASCII));
                send(line.toByteArray(), true);
                line.reset();
                awaitContinuation(id);
                out.write(c.data);
            } else if (part instanceof Continuation) {
                waiting.add((Continuation) part);
            } else {
                line.write(part.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        send(line.toByteArray(), true);
        for (Continuation c : waiting) {
            awaitContinuation(id);
            send(c.data, true);
        }
        while (true) {
            String first = word();
            if (first.equals("*")) untagged();
            else if (first.equals("+")) {
                // Erreur SASL détaillée (XOAUTH2) : le serveur attend une ligne vide.
                rest();
                send(new byte[0], true);
            } else if (first.equals(id)) {
                String status = word().toUpperCase(Locale.ROOT);
                String text = rest();
                capabilitiesFrom(text);
                if (!status.equals("OK")) throw new Refused(text.isEmpty() ? status : text);
                return;
            } else rest();
        }
    }

    void send(byte[] data, boolean newline) throws IOException {
        out.write(data);
        if (newline) out.write(new byte[] {'\r', '\n'});
        out.flush();
    }

    void awaitContinuation(String id) throws IOException {
        while (true) {
            String first = word();
            if (first.equals("+")) {
                rest();
                return;
            }
            if (first.equals("*")) untagged();
            else if (first.equals(id)) {
                String status = word();
                throw new Refused(status + " " + rest());
            } else rest();
        }
    }

    void untagged() throws IOException {
        String head = word();
        if (head.matches("\\d+")) {
            String kind = word().toUpperCase(Locale.ROOT);
            if (kind.equals("EXISTS")) exists = Long.parseLong(head);
            if (kind.equals("FETCH")) {
                spaces();
                Object value = value();
                rest();
                if (value instanceof List) fetched.add(pairs((List<?>) value));
                return;
            }
            rest();
            return;
        }
        String kind = head.toUpperCase(Locale.ROOT);
        String text = rest();
        if (kind.equals("CAPABILITY")) setCapabilities(text);
        else if (kind.equals("LIST") || kind.equals("XLIST")) {
            Matcher m = LIST.matcher(text);
            if (m.matches() && !m.group(3).startsWith("{"))
                listed.add(new String[] {m.group(1), unquote(m.group(3))});
        } else if (kind.equals("SEARCH")) {
            for (String n : text.trim().split("\\s+"))
                if (n.matches("\\d+")) found.add(Long.parseLong(n));
        } else if (kind.equals("OK")) {
            Matcher m = Pattern.compile("\\[UIDVALIDITY (\\d+)\\]", Pattern.CASE_INSENSITIVE).matcher(text);
            if (m.find()) uidValidity = Long.parseLong(m.group(1));
            capabilitiesFrom(text);
        } else if (kind.equals("BYE")) {
            // annonce de déconnexion : la réponse étiquetée suit ou la lecture échouera
        }
    }

    static final Pattern LIST =
            Pattern.compile("\\(([^)]*)\\)\\s+(NIL|\"(?:[^\"\\\\]|\\\\.)*\")\\s+(.+)");

    static String unquote(String s) {
        s = s.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\""))
            return s.substring(1, s.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
        return s;
    }

    /** Liste FETCH (nom valeur nom valeur…) vers une table aux noms en majuscules. */
    static Map<String, Object> pairs(List<?> list) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < list.size(); i += 2)
            map.put(String.valueOf(list.get(i)).toUpperCase(Locale.ROOT), list.get(i + 1));
        return map;
    }

    // ---- Lecture des réponses -------------------------------------------------------------

    int peek() throws IOException {
        in.mark(1);
        int c = in.read();
        in.reset();
        return c;
    }

    int next() throws IOException {
        int c = in.read();
        if (c < 0) throw new EOFException("Connexion fermée par le serveur");
        return c;
    }

    void spaces() throws IOException {
        while (peek() == ' ') in.read();
    }

    /** Premier mot d'une ligne (« * », « + », une étiquette, un nombre, un mot-clé). */
    String word() throws IOException {
        spaces();
        StringBuilder sb = new StringBuilder();
        while (true) {
            int c = peek();
            if (c < 0) throw new EOFException("Connexion fermée par le serveur");
            if (c == ' ' || c == '\r' || c == '\n') break;
            sb.append((char) next());
            if (sb.length() > 200) throw new IOException("Réponse IMAP invalide");
        }
        if (peek() == ' ') in.read();
        return sb.toString();
    }

    /** Reste de la ligne, littéraux éventuels compris (lus puis ignorés). */
    String rest() throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        while (true) {
            int c = next();
            if (c == '\n') break;
            if (c != '\r') line.write(c);
            if (line.size() > 65536) throw new IOException("Ligne IMAP trop longue");
        }
        String text = new String(line.toByteArray(), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\\{(\\d{1,9})\\+?\\}$").matcher(text);
        if (m.find()) {
            long n = Long.parseLong(m.group(1));
            if (n > MAX_LITERAL) throw new IOException("Littéral IMAP trop grand");
            for (long i = 0; i < n; i++) next();
            return text + rest();
        }
        return text;
    }

    /** Valeur IMAP : liste, chaîne entre guillemets, littéral (octets) ou atome. */
    Object value() throws IOException {
        spaces();
        int c = peek();
        if (c == '(') {
            next();
            List<Object> list = new ArrayList<>();
            while (true) {
                spaces();
                int d = peek();
                if (d == ')') {
                    next();
                    return list;
                }
                if (d == '\r' || d == '\n' || d < 0) throw new IOException("Liste IMAP incomplète");
                list.add(value());
            }
        }
        if (c == '"') {
            next();
            ByteArrayOutputStream sb = new ByteArrayOutputStream();
            while (true) {
                int d = next();
                if (d == '"') break;
                if (d == '\\') d = next();
                if (d == '\r' || d == '\n') throw new IOException("Chaîne IMAP incomplète");
                sb.write(d);
            }
            return new String(sb.toByteArray(), StandardCharsets.UTF_8);
        }
        if (c == '{') {
            next();
            StringBuilder digits = new StringBuilder();
            int d;
            while ((d = next()) != '}') if (d != '+') digits.append((char) d);
            if (next() != '\r' || next() != '\n') throw new IOException("Littéral IMAP invalide");
            long n = Long.parseLong(digits.toString());
            if (n > MAX_LITERAL) throw new IOException("Littéral IMAP trop grand");
            byte[] data = new byte[(int) n];
            int read = 0;
            while (read < n) {
                int r = in.read(data, read, (int) n - read);
                if (r < 0) throw new EOFException("Connexion fermée par le serveur");
                read += r;
            }
            return data;
        }
        // Atome ; les crochets (BODY[HEADER.FIELDS (FROM)]) peuvent contenir espaces et parenthèses.
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        while (true) {
            int d = peek();
            if (d < 0) throw new EOFException("Connexion fermée par le serveur");
            if (d == '\r' || d == '\n') break;
            if (depth == 0 && (d == ' ' || d == '(' || d == ')')) break;
            next();
            if (d == '[') depth++;
            if (d == ']') depth--;
            sb.append((char) d);
            if (sb.length() > 4096) throw new IOException("Atome IMAP trop long");
        }
        return sb.toString();
    }

    /** Valeur textuelle d'un élément FETCH (chaîne, atome ou littéral). */
    static String string(Object value) {
        if (value instanceof byte[]) return new String((byte[]) value, StandardCharsets.UTF_8);
        if (value == null || "NIL".equals(value)) return "";
        return value.toString();
    }

    /** Premier élément FETCH dont le nom commence par prefix (BODY[TEXT]<0>…). */
    static byte[] bytes(Map<String, Object> message, String prefix) {
        for (Map.Entry<String, Object> e : message.entrySet())
            if (e.getKey().startsWith(prefix)) {
                Object v = e.getValue();
                if (v instanceof byte[]) return (byte[]) v;
                if (v instanceof String && !"NIL".equals(v))
                    return ((String) v).getBytes(StandardCharsets.UTF_8);
            }
        return new byte[0];
    }
}
