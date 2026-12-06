package fr.jour.assistant;

import java.io.InputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

/** Choisit le dernier journal déjà paru aujourd’hui, quel que soit l’ordre des entrées RSS. */
final class MorningEdition extends DefaultHandler {
    String title, url;
    private Instant latest;
    private final Instant now;
    private final ZoneId zone;
    private final StringBuilder buffer = new StringBuilder();
    private int depth, itemDepth;
    private String itemTitle, date, audio;

    MorningEdition(Instant now, ZoneId zone) { this.now = now; this.zone = zone; }

    static MorningEdition read(InputStream in, Instant now, ZoneId zone) throws Exception {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        MorningEdition edition = new MorningEdition(now, zone);
        factory.newSAXParser().parse(in, edition);
        return edition;
    }

    @Override public void startElement(String uri, String name, String q, Attributes attrs) {
        depth++;
        if ("item".equals(name)) { itemDepth = depth; itemTitle = date = ""; audio = null; }
        if (itemDepth > 0 && depth == itemDepth + 1) {
            buffer.setLength(0);
            if ("enclosure".equals(name)) {
                String type = attrs.getValue("type"), link = attrs.getValue("url");
                if ((type == null || type.startsWith("audio/")) && link != null && link.startsWith("https://")) audio = link;
            }
        }
    }

    @Override public void characters(char[] chars, int start, int count) {
        if (itemDepth > 0 && depth == itemDepth + 1 && buffer.length() < 4096) buffer.append(chars, start, count);
    }

    @Override public void endElement(String uri, String name, String q) {
        if (itemDepth > 0 && depth == itemDepth + 1) {
            if ("title".equals(name)) itemTitle = buffer.toString().trim();
            if ("pubDate".equals(name)) date = buffer.toString().trim();
        }
        if ("item".equals(name) && depth == itemDepth) {
            itemDepth = 0;
            try {
                Instant published = ZonedDateTime.parse(date, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                if (audio != null && !published.isAfter(now) && published.atZone(zone).toLocalDate().equals(now.atZone(zone).toLocalDate())
                        && (latest == null || published.isAfter(latest))) {
                    latest = published; title = itemTitle; url = audio;
                }
            } catch (java.time.format.DateTimeParseException ignored) {}
        }
        depth--;
    }
}
