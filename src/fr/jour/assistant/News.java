package fr.jour.assistant;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Actualités du réveil : lecture d'un flux de podcast (RSS), annuaire Apple Podcasts et heure du
 * prochain réveil, sans dépendance Android ni org.json (testés hors appareil par ConnectTest).
 * Relève et lecture : {@link Radio} et {@link Player}.
 */
final class News {
    private News() {}

    /** Épisode à écouter : adresse audio, titre, émission, date (0 : inconnue ou direct). */
    static final class Episode {
        final String url, title, show;
        final long date;

        Episode(String url, String title, String show, long date) {
            this.url = url;
            this.title = title;
            this.show = show;
            this.date = date;
        }
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s.trim(), "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Recherche d'émissions dans l'annuaire Apple Podcasts (France), sans compte. */
    static String searchUrl(String term) {
        return "https://itunes.apple.com/search?media=podcast&entity=podcast&country=FR&limit=12&term="
                + encode(term);
    }

    static String lookupUrl(String id) {
        return "https://itunes.apple.com/lookup?entity=podcast&country=FR&id=" + id;
    }

    private static final Pattern APPLE_ID =
            Pattern.compile("^https://podcasts\\.apple\\.com/.*[/?&]id(\\d{3,15})(?:[/?&#].*)?$");

    /** Identifiant d'un lien Apple Podcasts (…/id1234567), sinon "". */
    static String appleId(String url) {
        if (url == null) return "";
        Matcher m = APPLE_ID.matcher(url.trim());
        return m.matches() ? m.group(1) : "";
    }

    /** Lien http(s) sans identifiants, vers un vrai nom de domaine. */
    static boolean webLink(String url) {
        if (url == null || url.length() > 2000) return false;
        try {
            java.net.URI u = new java.net.URI(url.trim());
            String scheme = u.getScheme(), host = u.getHost();
            return ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    && u.getRawUserInfo() == null
                    && host != null
                    && host.contains(".");
        } catch (java.net.URISyntaxException e) {
            return false;
        }
    }

    /** Type de contenu d'un flux audio direct (radio en direct, fichier). */
    static boolean audioType(String contentType) {
        if (contentType == null) return false;
        String t = contentType.toLowerCase(Locale.ROOT).trim();
        return t.startsWith("audio/")
                || t.startsWith("application/vnd.apple.mpegurl")
                || t.startsWith("application/x-mpegurl")
                || t.startsWith("application/ogg");
    }

    private static final Pattern ITEM = Pattern.compile("<item[\\s>](.*?)</item>", Pattern.DOTALL);
    private static final Pattern ENCLOSURE =
            Pattern.compile("<enclosure\\b([^>]*)>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern CDATA = Pattern.compile("<!\\[CDATA\\[(.*?)]]>", Pattern.DOTALL);

    /** Texte du premier élément <tag> (CDATA et entités décodés), ou "". */
    static String text(String xml, String tag) {
        Matcher m =
                Pattern.compile("<" + tag + "(?:\\s[^>]*)?>(.*?)</" + tag + ">", Pattern.DOTALL)
                        .matcher(xml);
        if (!m.find()) return "";
        String v = m.group(1);
        Matcher c = CDATA.matcher(v);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (c.find()) {
            out.append(unescape(v.substring(last, c.start()))).append(c.group(1));
            last = c.end();
        }
        out.append(unescape(v.substring(last)));
        return out.toString().replaceAll("\\s+", " ").trim();
    }

    /** Valeur d'un attribut dans le texte d'une balise, ou "". */
    static String attr(String tag, String name) {
        Matcher m =
                Pattern.compile(
                                "(?:^|\\s)" + name + "\\s*=\\s*(\"([^\"]*)\"|'([^']*)')",
                                Pattern.CASE_INSENSITIVE)
                        .matcher(tag);
        if (!m.find()) return "";
        return unescape(m.group(2) != null ? m.group(2) : m.group(3)).trim();
    }

    static String unescape(String s) {
        if (s.indexOf('&') < 0) return s;
        StringBuilder out = new StringBuilder();
        Matcher m = Pattern.compile("&(#x[0-9a-fA-F]{1,6}|#[0-9]{1,7}|amp|lt|gt|quot|apos);").matcher(s);
        int last = 0;
        while (m.find()) {
            out.append(s, last, m.start());
            String e = m.group(1);
            if (e.equals("amp")) out.append('&');
            else if (e.equals("lt")) out.append('<');
            else if (e.equals("gt")) out.append('>');
            else if (e.equals("quot")) out.append('"');
            else if (e.equals("apos")) out.append('\'');
            else {
                int code =
                        e.startsWith("#x")
                                ? Integer.parseInt(e.substring(2), 16)
                                : Integer.parseInt(e.substring(1));
                if (Character.isValidCodePoint(code)) out.appendCodePoint(code);
            }
            last = m.end();
        }
        return out.append(s.substring(last)).toString();
    }

    /** Date RSS (RFC 822, en anglais), 0 si illisible. */
    static long date(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        String v = s.trim().replaceAll("\\s+", " ");
        for (String f :
                new String[] {
                    "EEE, d MMM yyyy HH:mm:ss Z",
                    "EEE, d MMM yyyy HH:mm:ss zzz",
                    "d MMM yyyy HH:mm:ss Z",
                    "EEE, d MMM yyyy HH:mm Z",
                    "yyyy-MM-dd'T'HH:mm:ssXXX"
                }) {
            SimpleDateFormat p = new SimpleDateFormat(f, Locale.US);
            p.setLenient(false);
            ParsePosition pos = new ParsePosition(0);
            Date d = p.parse(v, pos);
            if (d != null) return d.getTime();
        }
        return 0;
    }

    /**
     * Épisode le plus récent d'un flux RSS (le plus récent par date, sinon le premier), avec un
     * fichier audio ; null si le texte n'est pas un flux de podcast.
     */
    static Episode latest(String xml) {
        if (xml == null || !xml.contains("<rss") && !xml.contains("<channel")) return null;
        int first = xml.indexOf("<item");
        String head = first < 0 ? xml : xml.substring(0, first);
        String show = text(head, "title");
        Episode best = null;
        Matcher items = ITEM.matcher(xml);
        while (items.find()) {
            String item = items.group(1);
            Matcher enc = ENCLOSURE.matcher(item);
            String url = "";
            while (enc.find() && url.isEmpty()) {
                String type = attr(enc.group(1), "type");
                String u = attr(enc.group(1), "url");
                if (webLink(u) && (type.isEmpty() || audioType(type))) url = u;
            }
            if (url.isEmpty()) continue;
            long when = date(text(item, "pubDate"));
            if (best == null || when > best.date)
                best = new Episode(url, text(item, "title"), show, when);
        }
        return best;
    }

    /**
     * Prochain réveil après now, à l'heure donnée, les jours au format Calendar (1 = dimanche) ;
     * aucun jour : la prochaine occurrence de l'heure (réveil unique).
     */
    static long nextWake(long now, int hour, int minute, int[] days) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 8; i++) {
            if (c.getTimeInMillis() > now && Routine.scheduled(days, c.get(Calendar.DAY_OF_WEEK)))
                return c.getTimeInMillis();
            c.add(Calendar.DATE, 1);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
        }
        return 0;
    }
}
