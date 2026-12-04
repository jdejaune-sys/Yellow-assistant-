package fr.jour.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Météo par Open-Meteo (gratuit, sans clé ni compte). La ville est choisie dans l'application :
 * seules ses coordonnées partent vers le service, jamais la position du téléphone. Les prévisions
 * (24 heures et 14 jours) sont gardées pour l'affichage hors ligne et le briefing du matin.
 */
final class Weather {
    static final String PREFS = "weather";
    /** Relève de fond au plus une fois par heure. */
    static final long FRESH_MS = 60 * 60 * 1000L;
    /** Au-delà, le briefing ne cite plus la météo enregistrée. */
    static final long STALE_MS = 36 * 60 * 60 * 1000L;

    private Weather() {}

    // ---- Service et enregistrement --------------------------------------------------------

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String get(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setInstanceFollowRedirects(false);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", "YellowAssistant");
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            if (code == 429)
                throw new IOException("Service météo saturé : réessaie dans quelques minutes");
            if (code != 200) throw new IOException("Service météo indisponible (" + code + ")");
            try (InputStream in = conn.getInputStream()) {
                return V10.read(in);
            }
        } finally {
            conn.disconnect();
        }
    }

    /** Villes trouvées : [{name, detail, lat, lon}], au plus six. */
    static String search(String name) throws IOException, JSONException {
        if (name == null || name.trim().length() < 2)
            throw new IllegalArgumentException("Indique au moins deux lettres");
        JSONArray found = new JSONObject(get(Forecast.searchUrl(name))).optJSONArray("results");
        JSONArray out = new JSONArray();
        for (int i = 0; found != null && i < found.length(); i++) {
            JSONObject p = found.optJSONObject(i);
            if (p == null) continue;
            double lat = p.optDouble("latitude"), lon = p.optDouble("longitude");
            if (!Forecast.validPlace(lat, lon)) continue;
            StringBuilder detail = new StringBuilder();
            for (String key : new String[] {"admin2", "admin1", "country"}) {
                String v = p.optString(key);
                if (!v.isEmpty() && detail.indexOf(v) < 0)
                    detail.append(detail.length() > 0 ? ", " : "").append(v);
            }
            out.put(
                    new JSONObject()
                            .put("name", p.optString("name"))
                            .put("detail", detail.toString())
                            .put("lat", lat)
                            .put("lon", lon));
        }
        return out.toString();
    }

    /** Enregistre la ville choisie ; les prévisions précédentes sont effacées. */
    static boolean place(Context c, String name, double lat, double lon) {
        if (!Forecast.validPlace(lat, lon) || name == null || name.trim().isEmpty()) return false;
        String n = name.trim();
        prefs(c).edit()
                .clear()
                .putString("name", n.length() > 60 ? n.substring(0, 60) : n)
                .putString("lat", Double.toString(lat))
                .putString("lon", Double.toString(lon))
                .apply();
        return true;
    }

    /** Relève les prévisions (force : même si elles ont moins d'une heure) ; renvoie l'erreur. */
    static synchronized String refresh(Context c, boolean force) {
        SharedPreferences p = prefs(c);
        if (!p.contains("name")) return "Choisis d’abord une ville";
        long now = System.currentTimeMillis();
        if (!force && now - p.getLong("t", 0) < FRESH_MS) return "";
        try {
            double lat = Double.parseDouble(p.getString("lat", "")),
                    lon = Double.parseDouble(p.getString("lon", ""));
            JSONObject data = new JSONObject(get(Forecast.forecastUrl(lat, lon)));
            if (data.optJSONObject("daily") == null)
                throw new JSONException("Réponse météo incomplète");
            p.edit().putString("data", data.toString()).putLong("t", now).remove("error").apply();
            return "";
        } catch (IOException e) {
            String m = String.valueOf(e.getMessage());
            String error =
                    m.startsWith("Service météo") ? m : "Météo injoignable : vérifie la connexion";
            p.edit().putString("error", error).apply();
            return error;
        } catch (JSONException | NumberFormatException e) {
            p.edit().putString("error", "Réponse météo illisible").apply();
            return "Réponse météo illisible";
        }
    }

    static String json(Context c) {
        SharedPreferences p = prefs(c);
        try {
            JSONObject o = new JSONObject();
            if (p.contains("name"))
                o.put(
                        "place",
                        new JSONObject()
                                .put("name", p.getString("name", ""))
                                .put("lat", Double.parseDouble(p.getString("lat", "0")))
                                .put("lon", Double.parseDouble(p.getString("lon", "0"))));
            String data = p.getString("data", null);
            if (data != null) o.put("data", new JSONObject(data));
            return o.put("t", p.getLong("t", 0)).put("error", p.getString("error", "")).toString();
        } catch (JSONException | NumberFormatException e) {
            return "{}";
        }
    }

    static void remove(Context c) {
        prefs(c).edit().clear().apply();
    }

    /** Météo du jour pour le briefing, ou "" si aucune prévision récente. */
    static String briefingLine(Context c) {
        SharedPreferences p = prefs(c);
        String raw = p.getString("data", null);
        if (raw == null || System.currentTimeMillis() - p.getLong("t", 0) > STALE_MS) return "";
        try {
            JSONObject daily = new JSONObject(raw).getJSONObject("daily");
            JSONArray days = daily.getJSONArray("time");
            String today = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
            for (int i = 0; i < days.length(); i++) {
                if (!today.equals(days.optString(i))) continue;
                double min = daily.getJSONArray("temperature_2m_min").optDouble(i),
                        max = daily.getJSONArray("temperature_2m_max").optDouble(i);
                if (Double.isNaN(min) || Double.isNaN(max)) return "";
                JSONArray rain = daily.optJSONArray("precipitation_probability_max");
                return Forecast.line(
                        p.getString("name", ""),
                        daily.getJSONArray("weather_code").optInt(i, -1),
                        min,
                        max,
                        rain == null ? -1 : rain.optInt(i, -1));
            }
        } catch (JSONException ignored) {
        }
        return "";
    }
}
