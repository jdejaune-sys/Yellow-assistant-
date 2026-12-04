package fr.jour.assistant;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * Météo : adresses Open-Meteo et libellés, sans dépendance Android ni org.json (testés hors
 * appareil par ConnectTest). Relève et enregistrement : {@link Weather}.
 */
final class Forecast {
    static final int DAYS = 14;

    private Forecast() {}

    static boolean validPlace(double lat, double lon) {
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    /** Coordonnée arrondie à 0,01° (environ 1 km) : assez pour la météo, sans adresse précise. */
    static double coarse(double v) {
        return Math.round(v * 100) / 100.0;
    }

    static String forecastUrl(double lat, double lon) {
        return String.format(
                Locale.ROOT,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,is_day"
                        + "&hourly=temperature_2m,weather_code,precipitation_probability"
                        + "&forecast_hours=24"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,"
                        + "precipitation_probability_max,precipitation_sum,wind_speed_10m_max,"
                        + "sunrise,sunset"
                        + "&timezone=auto&forecast_days=%d",
                lat,
                lon,
                DAYS);
    }

    static String searchUrl(String name) {
        try {
            return "https://geocoding-api.open-meteo.com/v1/search?count=6&language=fr&format=json"
                    + "&name="
                    + URLEncoder.encode(name.trim(), "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Libellé d'un code météo OMM (WMO 4677, tel que fourni par Open-Meteo). */
    static String label(int code) {
        switch (code) {
            case 0:
                return "Ciel dégagé";
            case 1:
                return "Plutôt ensoleillé";
            case 2:
                return "Éclaircies";
            case 3:
                return "Couvert";
            case 45:
                return "Brouillard";
            case 48:
                return "Brouillard givrant";
            case 51:
            case 53:
            case 55:
                return "Bruine";
            case 56:
            case 57:
            case 66:
            case 67:
                return "Pluie verglaçante";
            case 61:
                return "Pluie faible";
            case 63:
                return "Pluie";
            case 65:
                return "Forte pluie";
            case 71:
                return "Neige faible";
            case 73:
                return "Neige";
            case 75:
                return "Forte neige";
            case 77:
                return "Grains de neige";
            case 80:
            case 81:
                return "Averses";
            case 82:
                return "Fortes averses";
            case 85:
            case 86:
                return "Averses de neige";
            case 95:
                return "Orage";
            case 96:
            case 99:
                return "Orage et grêle";
            default:
                return "Temps variable";
        }
    }

    static String emoji(int code) {
        if (code == 0) return "☀️";
        if (code == 1) return "🌤️";
        if (code == 2) return "⛅";
        if (code == 3) return "☁️";
        if (code == 45 || code == 48) return "🌫️";
        if (code >= 51 && code <= 67) return code == 61 || code <= 55 ? "🌦️" : "🌧️";
        if (code >= 71 && code <= 77) return "🌨️";
        if (code >= 80 && code <= 82) return code == 82 ? "🌧️" : "🌦️";
        if (code == 85 || code == 86) return "🌨️";
        if (code >= 95) return "⛈️";
        return "🌡️";
    }

    /** Ligne du briefing, ex. « 🌦️ Lyon : averses, 4° / 9°, risque de pluie 70 % ». */
    static String line(String place, int code, double min, double max, int rain) {
        StringBuilder s = new StringBuilder(emoji(code)).append(' ');
        s.append(place == null || place.isEmpty() ? "Météo" : place).append(" : ");
        s.append(label(code).toLowerCase(Locale.FRANCE));
        s.append(", ").append(Math.round(min)).append("° / ").append(Math.round(max)).append('°');
        if (rain >= 0) s.append(", risque de pluie ").append(rain).append(" %");
        return s.toString();
    }
}
