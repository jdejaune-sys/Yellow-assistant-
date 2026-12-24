package fr.jour.assistant;

import android.Manifest;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Tâches datées écrites dans un agenda du téléphone (Google Agenda, synchronisé par le compte
 * Google du téléphone, donc visible aussi sur l'ordinateur). Un rendez-vous de 30 minutes à l'heure
 * du rappel, sans alarme (Yellow garde ses propres rappels), repéré par sa description
 * « Tâche Yellow n° … » : Yellow ne modifie ni ne supprime jamais un autre rendez-vous.
 */
final class TaskCalendar {
    private TaskCalendar() {}

    static final String PREFS = "taskCalendar";
    static final long DURATION_MS = 30 * 60000L;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Description qui repère le rendez-vous d'une tâche. */
    static String mark(int task) {
        return "Tâche Yellow n° " + task;
    }

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    /** Agenda choisi, -1 si l'écriture des tâches est arrêtée. */
    static long calendar(Context c) {
        return prefs(c).getLong("id", -1);
    }

    static void choose(Context c, long id, String name) {
        if (id < 0) prefs(c).edit().clear().commit();
        else prefs(c).edit().putLong("id", id).putString("name", name == null ? "" : name).commit();
    }

    /** État pour la page : autorisation et agenda choisi. */
    static JSONObject status(Context c) throws JSONException {
        return new JSONObject()
                .put("allowed", allowed(c))
                .put("id", calendar(c))
                .put("name", prefs(c).getString("name", ""));
    }

    /** [id, nom, compte, Google ?] des agendas visibles où l'on peut écrire, Google d'abord. */
    static JSONArray writable(Context c) {
        if (!allowed(c)) return new JSONArray();
        JSONArray google = new JSONArray(), other = new JSONArray();
        try (Cursor rows =
                c.getContentResolver()
                        .query(
                                CalendarContract.Calendars.CONTENT_URI,
                                new String[] {
                                    CalendarContract.Calendars._ID,
                                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                                    CalendarContract.Calendars.ACCOUNT_NAME,
                                    CalendarContract.Calendars.ACCOUNT_TYPE
                                },
                                CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
                                        + " >= ? AND "
                                        + CalendarContract.Calendars.VISIBLE
                                        + " = 1",
                                new String[] {String.valueOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR)},
                                CalendarContract.Calendars.ACCOUNT_NAME
                                        + ", "
                                        + CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)) {
            while (rows != null && rows.moveToNext()) {
                boolean g = "com.google".equals(rows.getString(3));
                (g ? google : other)
                        .put(new JSONArray().put(rows.getLong(0)).put(rows.getString(1)).put(rows.getString(2)).put(g));
            }
        } catch (RuntimeException e) {
            return new JSONArray();
        }
        for (int i = 0; i < other.length(); i++) google.put(other.opt(i));
        return google;
    }

    /** Agenda et description d'un rendez-vous, null s'il n'existe plus (ou est effacé). */
    private static Object[] find(Context c, long event) {
        if (event <= 0) return null;
        try (Cursor r =
                c.getContentResolver()
                        .query(
                                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event),
                                new String[] {
                                    CalendarContract.Events.CALENDAR_ID,
                                    CalendarContract.Events.DESCRIPTION,
                                    CalendarContract.Events.DELETED
                                },
                                null,
                                null,
                                null)) {
            if (r == null || !r.moveToFirst() || r.getInt(2) == 1) return null;
            return new Object[] {r.getLong(0), r.getString(1)};
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Écrit ou met à jour le rendez-vous de la tâche task (titre, début en ms) dans l'agenda
     * choisi ; renvoie son identifiant, ou -1 (pas d'autorisation, pas d'agenda, échec). Un
     * rendez-vous effacé, d'un autre agenda ou qui n'est pas celui de la tâche est remplacé.
     */
    static long put(Context c, long event, int task, String title, long start) {
        long cal = calendar(c);
        if (cal < 0 || !allowed(c) || start <= 0) return -1;
        ContentValues v = new ContentValues();
        v.put(CalendarContract.Events.TITLE, title == null || title.isEmpty() ? "Tâche" : title);
        v.put(CalendarContract.Events.DTSTART, start);
        v.put(CalendarContract.Events.DTEND, start + DURATION_MS);
        v.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
        v.put(CalendarContract.Events.DESCRIPTION, mark(task));
        v.put(CalendarContract.Events.HAS_ALARM, 0);
        // Lieu vide plutôt qu'absent : l'agenda AOSP (et peut-être d'autres) plante sur un lieu nul.
        v.put(CalendarContract.Events.EVENT_LOCATION, "");
        try {
            Object[] old = find(c, event);
            boolean ours = old != null && mark(task).equals(old[1]);
            if (ours && ((Long) old[0]) == cal) {
                Uri uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event);
                if (c.getContentResolver().update(uri, v, null, null) > 0) return event;
            }
            // Autre agenda choisi depuis : l'ancien rendez-vous de la tâche est retiré.
            if (ours) remove(c, event, task);
            v.put(CalendarContract.Events.CALENDAR_ID, cal);
            Uri made = c.getContentResolver().insert(CalendarContract.Events.CONTENT_URI, v);
            return made == null ? -1 : ContentUris.parseId(made);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Retire le rendez-vous de la tâche, seulement s'il porte sa description. */
    static boolean remove(Context c, long event, int task) {
        if (!allowed(c)) return false;
        Object[] old = find(c, event);
        if (old == null) return true;
        if (!mark(task).equals(old[1])) return true;
        try {
            return c.getContentResolver()
                            .delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event), null, null)
                    > 0;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
