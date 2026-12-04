package fr.jour.assistant;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Décodage minimal d'un message (en-têtes RFC 5322 et 2047, corps MIME) pour en afficher
 * l'expéditeur, l'objet et un aperçu en texte brut. Java pur : testable hors d'Android.
 */
final class Mime {
    private Mime() {}

    static final Pattern WORD = Pattern.compile("=\\?([^?\\s]+)\\?([bBqQ])\\?([^?\\s]*)\\?=");
    static final Pattern ENTITY = Pattern.compile("&(#[xX][0-9a-fA-F]{1,6}|#[0-9]{1,7}|[a-zA-Z]{2,8});");
    static final Map<String, String> NAMED = new HashMap<>();

    static {
        String[] pairs = {
            "nbsp", " ", "amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'",
            "eacute", "é", "egrave", "è", "ecirc", "ê", "euml", "ë", "agrave", "à", "acirc", "â",
            "ccedil", "ç", "ugrave", "ù", "ucirc", "û", "uuml", "ü", "ocirc", "ô", "icirc", "î",
            "iuml", "ï", "Eacute", "É", "Egrave", "È", "Agrave", "À", "Ccedil", "Ç", "oelig", "œ",
            "rsquo", "’", "lsquo", "‘", "rdquo", "”", "ldquo", "“", "laquo", "«", "raquo", "»",
            "hellip", "…", "ndash", "–", "mdash", "—", "euro", "€", "copy", "©", "reg", "®",
            "middot", "·", "bull", "•", "deg", "°", "zwnj", "", "zwj", "", "shy", "", "thinsp", " ",
        };
        for (int i = 0; i < pairs.length; i += 2) NAMED.put(pairs[i], pairs[i + 1]);
    }

    /** Sépare en-têtes et corps à la première ligne vide. */
    static int bodyStart(byte[] raw) {
        for (int i = 0; i + 1 < raw.length; i++) {
            if (raw[i] == '\n' && raw[i + 1] == '\n') return i + 2;
            if (i + 3 < raw.length
                    && raw[i] == '\r'
                    && raw[i + 1] == '\n'
                    && raw[i + 2] == '\r'
                    && raw[i + 3] == '\n') return i + 4;
        }
        return raw.length;
    }

    /** En-têtes dépliés, noms en minuscules ; la première occurrence l'emporte. */
    static Map<String, String> headers(byte[] block) {
        Map<String, String> out = new LinkedHashMap<>();
        String name = null;
        StringBuilder value = new StringBuilder();
        for (String line : text(block).split("\r?\n")) {
            if (name != null && (line.startsWith(" ") || line.startsWith("\t"))) {
                value.append(' ').append(line.trim());
                continue;
            }
            if (name != null && !out.containsKey(name)) out.put(name, value.toString().trim());
            int colon = line.indexOf(':');
            name = colon > 0 ? line.substring(0, colon).trim().toLowerCase(Locale.ROOT) : null;
            value.setLength(0);
            if (name != null) value.append(line.substring(colon + 1));
        }
        if (name != null && !out.containsKey(name)) out.put(name, value.toString().trim());
        return out;
    }

    /** Octets en texte : UTF-8 s'il est valide, sinon Windows-1252 (cas des vieux messages). */
    static String text(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, charset("windows-1252"));
        }
    }

    static Charset charset(String name) {
        if (name == null) return StandardCharsets.UTF_8;
        String n = name.trim().replace("\"", "").toLowerCase(Locale.ROOT);
        // Les messages annoncés en ISO-8859-1 sont souvent en Windows-1252 (apostrophes, euro).
        if (n.equals("iso-8859-1") || n.equals("latin1") || n.equals("us-ascii")) n = "windows-1252";
        if (n.equals("utf8")) n = "utf-8";
        try {
            return Charset.forName(n);
        } catch (Exception e) {
            return StandardCharsets.UTF_8;
        }
    }

    /** Décode les mots encodés RFC 2047, en joignant les mots voisins d'un même jeu. */
    static String words(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        Matcher m = WORD.matcher(s);
        int last = 0;
        String pendingCharset = null;
        ByteArrayOutputStream pending = new ByteArrayOutputStream();
        while (m.find()) {
            String between = s.substring(last, m.start());
            boolean adjacent = pendingCharset != null && between.trim().isEmpty();
            String cs = m.group(1);
            int star = cs.indexOf('*');
            if (star >= 0) cs = cs.substring(0, star);
            if (!adjacent || !cs.equalsIgnoreCase(pendingCharset)) {
                if (pendingCharset != null) {
                    out.append(new String(pending.toByteArray(), charset(pendingCharset)));
                    pending.reset();
                }
                if (!adjacent) out.append(between);
            }
            byte[] bytes =
                    m.group(2).equalsIgnoreCase("B")
                            ? base64(m.group(3))
                            : quotedPrintable(m.group(3).replace('_', ' '));
            pending.write(bytes, 0, bytes.length);
            pendingCharset = cs;
            last = m.end();
        }
        if (pendingCharset != null)
            out.append(new String(pending.toByteArray(), charset(pendingCharset)));
        out.append(s.substring(last));
        return out.toString();
    }

    /** Base64 tolérant : ignore les caractères étrangers et un dernier groupe tronqué. */
    static byte[] base64(String s) {
        StringBuilder clean = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '+' || c == '/') clean.append(c);
        }
        if (clean.length() % 4 == 1) clean.setLength(clean.length() - 1);
        try {
            return Base64.getDecoder().decode(clean.toString());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    /** Quoted-printable : « =XX » et coupures de ligne douces « =\r\n ». */
    static byte[] quotedPrintable(String s) {
        byte[] in = s.getBytes(StandardCharsets.ISO_8859_1);
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        for (int i = 0; i < in.length; i++) {
            byte b = in[i];
            if (b != '=') {
                out.write(b);
                continue;
            }
            if (i + 1 < in.length && in[i + 1] == '\n') {
                i += 1;
            } else if (i + 2 < in.length && in[i + 1] == '\r' && in[i + 2] == '\n') {
                i += 2;
            } else if (i + 2 < in.length && hex(in[i + 1]) >= 0 && hex(in[i + 2]) >= 0) {
                out.write(hex(in[i + 1]) * 16 + hex(in[i + 2]));
                i += 2;
            } else if (i + 2 >= in.length) {
                break; // séquence tronquée en fin d'aperçu
            } else {
                out.write(b);
            }
        }
        return out.toByteArray();
    }

    static int hex(byte b) {
        if (b >= '0' && b <= '9') return b - '0';
        if (b >= 'A' && b <= 'F') return b - 'A' + 10;
        if (b >= 'a' && b <= 'f') return b - 'a' + 10;
        return -1;
    }

    /** Paramètre d'un en-tête structuré (charset, boundary…). */
    static String param(String header, String name) {
        if (header == null) return null;
        Matcher m =
                Pattern.compile(
                                "(?i)(?:^|;)\\s*" + name + "\\s*=\\s*(\"([^\"]*)\"|[^;\\s]+)")
                        .matcher(header);
        if (!m.find()) return null;
        return m.group(2) != null ? m.group(2) : m.group(1);
    }

    static String type(String contentType) {
        if (contentType == null || contentType.trim().isEmpty()) return "text/plain";
        return contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }

    /** {nom affiché, adresse} de l'expéditeur. */
    static String[] address(String from) {
        String v = words(from).trim();
        Matcher m = Pattern.compile("^(.*?)\\s*<([^<>]+)>\\s*$").matcher(v);
        if (m.find()) {
            String name = m.group(1).trim();
            if (name.length() >= 2 && name.startsWith("\"") && name.endsWith("\""))
                name = name.substring(1, name.length() - 1).replace("\\\"", "\"");
            String addr = m.group(2).trim();
            return new String[] {name.isEmpty() ? addr : name, addr};
        }
        m = Pattern.compile("^(\\S+@\\S+)\\s*\\((.+)\\)$").matcher(v);
        if (m.find()) return new String[] {m.group(2).trim(), m.group(1)};
        return new String[] {v, v};
    }

    /**
     * Texte lisible du corps : premier text/plain, sinon text/html sans balises. Le corps peut
     * être tronqué (aperçu partiel) : chaque étape tolère une fin abrupte.
     */
    static String body(String contentType, String encoding, byte[] body, int max) {
        String[] found = new String[2];
        walk(contentType, encoding, body, found, 0);
        String result = found[0] != null ? found[0] : found[1] != null ? html(found[1]) : "";
        return tidy(result, max);
    }

    static void walk(String contentType, String encoding, byte[] body, String[] found, int depth) {
        if (depth > 6 || (found[0] != null)) return;
        String type = type(contentType);
        if (type.startsWith("multipart/")) {
            String boundary = param(contentType, "boundary");
            if (boundary == null) return;
            String all = new String(body, StandardCharsets.ISO_8859_1);
            String[] parts = all.split("(?:^|\r?\n)--" + Pattern.quote(boundary));
            for (int i = 1; i < parts.length; i++) {
                String part = parts[i];
                if (part.startsWith("--")) break;
                byte[] bytes = part.replaceFirst("^[ \\t]*\r?\n", "").getBytes(StandardCharsets.ISO_8859_1);
                int start = bodyStart(bytes);
                Map<String, String> h = headers(slice(bytes, 0, start));
                walk(
                        h.get("content-type"),
                        h.get("content-transfer-encoding"),
                        slice(bytes, start, bytes.length),
                        found,
                        depth + 1);
                if (found[0] != null) return;
            }
            return;
        }
        if (!type.equals("text/plain") && !type.equals("text/html")) return;
        String enc = encoding == null ? "" : encoding.trim().toLowerCase(Locale.ROOT);
        byte[] decoded =
                enc.equals("base64")
                        ? base64(new String(body, StandardCharsets.ISO_8859_1))
                        : enc.equals("quoted-printable")
                                ? quotedPrintable(new String(body, StandardCharsets.ISO_8859_1))
                                : body;
        String cs = param(contentType, "charset");
        String text = cs == null ? text(decoded) : new String(decoded, charset(cs));
        if (type.equals("text/plain")) found[0] = text;
        else if (found[1] == null) found[1] = text;
    }

    static byte[] slice(byte[] a, int from, int to) {
        byte[] out = new byte[Math.max(0, to - from)];
        System.arraycopy(a, from, out, 0, out.length);
        return out;
    }

    /** HTML vers texte : retire styles, scripts, commentaires et balises, décode les entités. */
    static String html(String s) {
        s = s.replaceAll("(?is)<!--.*?-->", " ");
        s = s.replaceAll("(?is)<(style|script|head|title)\\b[^>]*>.*?</\\1\\s*>", " ");
        // Aperçu tronqué au milieu d'un bloc de style : on coupe tout ce qui suit.
        s = s.replaceAll("(?is)<(style|script)\\b.*$", " ");
        s = s.replaceAll("(?i)<br\\s*/?>|</(p|div|tr|li|h[1-6]|table)\\s*>", "\n");
        s = s.replaceAll("(?s)<[^>]*>", " ");
        s = s.replaceAll("(?s)<[^>]*$", " ");
        return entities(s);
    }

    static String entities(String s) {
        Matcher m = ENTITY.matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String e = m.group(1);
            String r = m.group();
            try {
                if (e.startsWith("#x") || e.startsWith("#X"))
                    r = new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
                else if (e.startsWith("#"))
                    r = new String(Character.toChars(Integer.parseInt(e.substring(1))));
                else if (NAMED.containsKey(e)) r = NAMED.get(e);
            } catch (IllegalArgumentException ignored) {
                // code de caractère invalide : laissé tel quel
            }
            m.appendReplacement(out, Matcher.quoteReplacement(r));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Espaces normalisés, lignes vides limitées, longueur bornée. */
    static String tidy(String s, int max) {
        s = s.replaceAll("[\\u00A0\\u200B\\u200C\\u200D\\u034F\\uFEFF\\t\\x0B\\f\\r ]+", " ");
        s = s.replaceAll(" *\n *", "\n").replaceAll("\n{3,}", "\n\n").trim();
        if (s.length() > max) s = s.substring(0, max).trim() + "…";
        return s;
    }
}
