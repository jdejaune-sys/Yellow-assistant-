package fr.jour.assistant;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.json.JSONArray;

/** Sélection des derniers épisodes courts dans les flux des éditeurs. */
final class ShortPodcasts {
    static final String RADIO = "https://radiofrance-podcast.net/podcast09/podcast_";
    static final String[] FEEDS = {
        RADIO + "eb76878a-d2e7-4930-a6e1-192c7ba60448.xml",
        RADIO + "fff660fe-2339-42dc-822a-2cafc8442664.xml",
        "https://apis.rfi.fr/products/get_product/rfi_getpodcast_by_nid?token_application=975d23b8-7a07-11e8-9f62-005056a90194&program.entrepriseId=WB14114-RFI-FR-20091020",
        RADIO + "75d730a5-454c-417c-ae28-4be2bec87338.xml",
        "https://audioboom.com/channels/5023446.rss",
        "https://sportsnewsminute.libsyn.com/rss",
        "https://feeds.bbci.co.uk/news/technology/rss.xml",
        "https://www.franceinfo.fr/titres.rss",
        "https://feeds.bbci.co.uk/news/rss.xml"
    };
    static final int FIRST_NEWS = 6;
    static int seconds(String value) {
        if (!value.trim().matches("[0-9]{1,5}(:[0-5][0-9]){0,2}")) return 0;
        int n = 0;
        for (String part : value.trim().split(":")) n = 60 * n + Integer.parseInt(part);
        return n;
    }
    static JSONArray read(int category) throws Exception {
        HttpURLConnection conn = (HttpURLConnection)new URL(FEEDS[category]).openConnection();
        conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
        try (InputStream stream = conn.getInputStream()) {
            XmlPullParser xml = Xml.newPullParser();
            xml.setInput(stream,null);
            JSONArray results = new JSONArray();
            if (category>=FIRST_NEWS) return readHeadlines(xml);
            String title="", url=""; int duration=0, itemDepth=-1;
            for (int event=xml.next();event!=XmlPullParser.END_DOCUMENT && results.length()<5;event=xml.next()) {
                String name=xml.getName();
                if (event==XmlPullParser.START_TAG) {
                    if ("item".equals(name)) { itemDepth=xml.getDepth(); title=""; url=""; duration=0; }
                    else if (itemDepth>0 && xml.getDepth()==itemDepth+1) {
                        if ("title".equals(name)) title=xml.nextText();
                        if ("enclosure".equals(name)) url=xml.getAttributeValue(null,"url");
                        if ("duration".equals(name)) duration=seconds(xml.nextText());
                    }
                } else if (event==XmlPullParser.END_TAG && "item".equals(name)) {
                    if (duration>0 && duration<180 && url!=null && url.startsWith("https://") && !title.isEmpty())
                        results.put(new JSONArray().put(title).put(duration).put(url));
                    itemDepth=-1;
                }
            }
            return results;
        } finally { conn.disconnect(); }
    }
    private static JSONArray readHeadlines(XmlPullParser xml) throws Exception {
        JSONArray headlines = new JSONArray();
        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        String title="", url="", date="", summary="";
        int depth=-1;
        for (int event=xml.next();event!=XmlPullParser.END_DOCUMENT && headlines.length()<8;event=xml.next()) {
            String tag=xml.getName();
            if (event==XmlPullParser.START_TAG) {
                if ("item".equals(tag)) { depth=xml.getDepth(); title=url=date=summary=""; }
                else if (depth>0 && xml.getDepth()==depth+1) {
                    if ("title".equals(tag)) title=xml.nextText().trim();
                    else if ("link".equals(tag)) url=xml.nextText().trim();
                    else if ("pubDate".equals(tag)) date=xml.nextText().trim();
                    else if ("description".equals(tag)) summary=android.text.Html.fromHtml(xml.nextText(),
                            android.text.Html.FROM_HTML_MODE_COMPACT).toString().trim();
                }
            } else if (event==XmlPullParser.END_TAG && "item".equals(tag)) {
                depth=-1;
                try {
                    java.time.ZonedDateTime published=java.time.ZonedDateTime.parse(date,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME);
                    if (published.withZoneSameInstant(zone).toLocalDate().equals(today) && !title.isEmpty() && url.startsWith("https://"))
                        headlines.put(new JSONArray().put(title).put(published.toInstant().toEpochMilli()).put(url).put(summary));
                } catch (java.time.format.DateTimeParseException ignored) { }
            }
        }
        return headlines;
    }

}
