package fr.jour.assistant;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Météo par Open-Meteo (gratuit, sans clé ni compte), pour la position actuelle (approximative,
 * arrondie à environ 1 km) ou une ville choisie dans l'application. Les prévisions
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
                .putString("mode", "city")
                .putString("name", n.length() > 60 ? n.substring(0, 60) : n)
                .putString("lat", Double.toString(lat))
                .putString("lon", Double.toString(lon))
                .apply();
        return true;
    }

    // ---- Position actuelle ------------------------------------------------------------------

    /** Dernière position connue des différents fournisseurs, la plus récente. */
    static Location lastLocation(LocationManager lm) {
        Location best = null;
        for (String provider :
                new String[] {
                    "fused",
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER,
                    LocationManager.GPS_PROVIDER
                }) {
            try {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (SecurityException | IllegalArgumentException ignored) {
                // fournisseur absent ou réservé à la position précise
            }
        }
        return best;
    }

    /**
     * Position récente (moins de 2 h), sinon une nouvelle mesure (20 s au plus). Sans mesure : la
     * dernière position connue, même ancienne, ou null si recent.
     */
    static Location position(Context c, boolean recent) {
        LocationManager lm = c.getSystemService(LocationManager.class);
        if (lm == null) return null;
        Location last = lastLocation(lm);
        if (last != null && System.currentTimeMillis() - last.getTime() < 2 * 3600 * 1000L)
            return last;
        final Location[] got = {null};
        CountDownLatch done = new CountDownLatch(1);
        for (String provider :
                new String[] {LocationManager.NETWORK_PROVIDER, "fused", LocationManager.GPS_PROVIDER}) {
            try {
                if (!lm.isProviderEnabled(provider)) continue;
                if (Build.VERSION.SDK_INT >= 30)
                    lm.getCurrentLocation(
                            provider,
                            null,
                            c.getMainExecutor(),
                            l -> {
                                got[0] = l;
                                done.countDown();
                            });
                else
                    lm.requestSingleUpdate(
                            provider,
                            new LocationListener() {
                                @Override
                                public void onLocationChanged(Location l) {
                                    got[0] = l;
                                    done.countDown();
                                }

                                @Override
                                public void onStatusChanged(String p, int status, Bundle extras) {}

                                @Override
                                public void onProviderEnabled(String p) {}

                                @Override
                                public void onProviderDisabled(String p) {}
                            },
                            Looper.getMainLooper());
                done.await(20, TimeUnit.SECONDS);
                break;
            } catch (SecurityException | IllegalArgumentException e) {
                // essaie le fournisseur suivant
            } catch (InterruptedException e) {
                break;
            }
        }
        return got[0] != null || recent ? got[0] : last;
    }

    /** Nom de la commune (géocodeur d'Android), ou "" s'il n'est pas disponible. */
    static String placeName(Context c, double lat, double lon) {
        try {
            if (!Geocoder.isPresent()) return "";
            @SuppressWarnings("deprecation")
            List<Address> found = new Geocoder(c, Locale.FRANCE).getFromLocation(lat, lon, 1);
            if (found == null || found.isEmpty()) return "";
            Address a = found.get(0);
            for (String v : new String[] {a.getLocality(), a.getSubAdminArea(), a.getAdminArea()})
                if (v != null && !v.isEmpty()) return v;
        } catch (IOException | IllegalArgumentException ignored) {
        }
        return "";
    }

    /** Nom enregistré quand la commune est inconnue ; le widget ne l'affiche pas. */
    static final String HERE = "Ma position";

    /** Position du réveil en cours de lecture (le briefing l'attend). */
    private static volatile Thread waking;

    /**
     * Position au réveil, lue pendant que l'écran du réveil est affiché (l'autorisation « pendant
     * l'utilisation » suffit, pas de position en arrière-plan), seulement si la météo suit la
     * position. Sans mesure récente ou sans réseau, rien ne change : la position sera relue à
     * l'ouverture de Yellow.
     */
    static void wake(Context c) {
        Context app = c.getApplicationContext();
        if (!"gps".equals(prefs(app).getString("mode", ""))
                || app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) return;
        Thread t =
                new Thread(
                        () -> {
                            try {
                                relocate(app);
                            } catch (RuntimeException ignored) {
                                // localisation indisponible : la position précédente reste
                            }
                        });
        waking = t;
        t.start();
    }

    /** Attend la fin de la lecture de la position du réveil, maxMs au plus. */
    static void awaitWake(long maxMs) {
        Thread t = waking;
        if (t == null) return;
        try {
            t.join(maxMs);
        } catch (InterruptedException ignored) {
        }
    }

    /**
     * Nouvelle position du réveil : la commune et ses prévisions sont enregistrées ensemble, pour
     * que le widget et le briefing ne montrent jamais une ville avec la météo d'une autre.
     */
    private static void relocate(Context c) {
        Location l = position(c, true);
        if (l == null) return;
        double lat = Forecast.coarse(l.getLatitude()), lon = Forecast.coarse(l.getLongitude());
        SharedPreferences p = prefs(c);
        boolean moved =
                !Double.toString(lat).equals(p.getString("lat", ""))
                        || !Double.toString(lon).equals(p.getString("lon", ""));
        JSONObject data = null;
        // Au réveil, le réseau peut mettre quelques secondes à revenir : trois essais.
        for (int attempt = 0; moved && data == null; attempt++) {
            try {
                data = fetch(lat, lon);
            } catch (IOException | JSONException e) {
                if (attempt == 2) return;
                try {
                    Thread.sleep(4000);
                } catch (InterruptedException stop) {
                    return;
                }
            }
        }
        // Le nom vient aussi du réseau : demandé après les prévisions, quand il est revenu.
        String known = p.getString("name", "");
        String name = moved || known.isEmpty() || HERE.equals(known) ? placeName(c, lat, lon) : known;
        // refresh() est synchronisée : une relève en cours pour l'ancienne position finit d'abord.
        synchronized (Weather.class) {
            if (!"gps".equals(p.getString("mode", ""))) return; // ville choisie entre-temps
            long now = System.currentTimeMillis();
            SharedPreferences.Editor e =
                    p.edit()
                            .putLong("located", now)
                            .putString("lat", Double.toString(lat))
                            .putString("lon", Double.toString(lon))
                            .putString("name", name.isEmpty() ? HERE : name);
            if (moved) e.putString("data", data.toString()).putLong("t", now).remove("error");
            e.commit();
        }
        QuickAdd.refresh(c);
        if (!moved) refresh(c, false);
    }

    /** Météo de la position actuelle : enregistre la position arrondie puis relève. */
    static String locate(Context c) {
        Location l = position(c, false);
        if (l == null) return "Position introuvable : active la localisation ou choisis une ville";
        return located(c, Forecast.coarse(l.getLatitude()), Forecast.coarse(l.getLongitude()));
    }

    private static synchronized String located(Context c, double lat, double lon) {
        SharedPreferences p = prefs(c);
        boolean moved =
                !"gps".equals(p.getString("mode", ""))
                        || !Double.toString(lat).equals(p.getString("lat", ""))
                        || !Double.toString(lon).equals(p.getString("lon", ""));
        String known = p.getString("name", "");
        String name = moved || known.isEmpty() || HERE.equals(known) ? placeName(c, lat, lon) : "";
        SharedPreferences.Editor e =
                p.edit()
                        .putString("mode", "gps")
                        .putLong("located", System.currentTimeMillis())
                        .putString("lat", Double.toString(lat))
                        .putString("lon", Double.toString(lon));
        if (moved) e.remove("data").putLong("t", 0).putString("name", name.isEmpty() ? HERE : name);
        else if (!name.isEmpty()) e.putString("name", name);
        e.commit();
        return refresh(c, moved);
    }

    /** Prévisions d'Open-Meteo pour une position. */
    private static JSONObject fetch(double lat, double lon) throws IOException, JSONException {
        JSONObject data = new JSONObject(get(Forecast.forecastUrl(lat, lon)));
        if (data.optJSONObject("daily") == null) throw new JSONException("Réponse météo incomplète");
        return data;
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
            JSONObject data = fetch(lat, lon);
            p.edit().putString("data", data.toString()).putLong("t", now).remove("error").commit();
            QuickAdd.refresh(c); // ligne météo du widget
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
                                .put("mode", p.getString("mode", "city"))
                                .put("located", p.getLong("located", 0))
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

    /** Température actuelle affichée dans le widget si la relève a moins de 2 heures. */
    static final long NOW_MS = 2 * 60 * 60 * 1000L;

    /** Rang du jour (date locale du téléphone) dans les prévisions quotidiennes, ou -1. */
    private static int today(JSONObject daily) throws JSONException {
        JSONArray days = daily.getJSONArray("time");
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
        for (int i = 0; i < days.length(); i++) if (today.equals(days.optString(i))) return i;
        return -1;
    }

    /** Ligne météo du widget (Glance.weatherLine), ou "" sans prévision récente pour aujourd'hui. */
    static String widgetLine(Context c) {
        SharedPreferences p = prefs(c);
        String raw = p.getString("data", null);
        long age = System.currentTimeMillis() - p.getLong("t", 0);
        if (raw == null || age > STALE_MS) return "";
        try {
            JSONObject data = new JSONObject(raw), daily = data.getJSONObject("daily");
            int i = today(daily);
            if (i < 0) return "";
            JSONObject current = data.optJSONObject("current");
            double now =
                    current != null && age >= 0 && age < NOW_MS
                            ? current.optDouble("temperature_2m")
                            : Double.NaN;
            JSONArray rain = daily.optJSONArray("precipitation_probability_max");
            String name = p.getString("name", "");
            return Glance.weatherLine(
                    HERE.equals(name) ? "" : name,
                    daily.getJSONArray("weather_code").optInt(i, -1),
                    now,
                    daily.getJSONArray("temperature_2m_min").optDouble(i),
                    daily.getJSONArray("temperature_2m_max").optDouble(i),
                    rain == null ? -1 : rain.optInt(i, -1));
        } catch (JSONException ignored) {
            return "";
        }
    }

    /** Météo du jour pour le briefing, ou "" si aucune prévision récente. */
    static String briefingLine(Context c) {
        SharedPreferences p = prefs(c);
        String raw = p.getString("data", null);
        if (raw == null || System.currentTimeMillis() - p.getLong("t", 0) > STALE_MS) return "";
        try {
            JSONObject daily = new JSONObject(raw).getJSONObject("daily");
            int i = today(daily);
            if (i < 0) return "";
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
        } catch (JSONException ignored) {
            return "";
        }
    }
}
