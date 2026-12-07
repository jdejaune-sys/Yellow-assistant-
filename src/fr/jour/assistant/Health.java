package fr.jour.assistant;

import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.AggregationType;
import android.health.connect.datatypes.ExerciseSessionRecord;
import android.health.connect.datatypes.ExerciseSessionType;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.OxygenSaturationRecord;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.RestingHeartRateRecord;
import android.health.connect.datatypes.SleepSessionRecord;
import android.health.connect.datatypes.StepsRecord;
import android.health.connect.datatypes.WeightRecord;
import android.health.connect.datatypes.BodyTemperatureRecord;
import android.health.connect.datatypes.SkinTemperatureRecord;
import android.health.connect.datatypes.HeartRateVariabilityRmssdRecord;
import android.os.Build;
import android.os.OutcomeReceiver;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Données de santé lues dans Health Connect (Android 14 ou ultérieur), où Samsung Health
 * synchronise pas, sommeil, fréquence cardiaque, activités, poids et SpO2. Lecture seule.
 */
final class Health {
    private Health() {}

    static final String PREFS = "health";
    static final long STEP_GOAL = 8000;
    static final String[] PERMISSIONS = {
        "android.permission.health.READ_STEPS",
        "android.permission.health.READ_SLEEP",
        "android.permission.health.READ_HEART_RATE",
        "android.permission.health.READ_RESTING_HEART_RATE",
        "android.permission.health.READ_EXERCISE",
        "android.permission.health.READ_WEIGHT",
        "android.permission.health.READ_OXYGEN_SATURATION",
        "android.permission.health.READ_HEART_RATE_VARIABILITY",
        "android.permission.health.READ_BODY_TEMPERATURE",
        "android.permission.health.READ_SKIN_TEMPERATURE",
    };
    static final String BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND";

    static boolean available(Context c) {
        return Build.VERSION.SDK_INT >= 34 && c.getSystemService(HealthConnectManager.class) != null;
    }

    /** Health Connect présent et au moins une donnée autorisée. */
    static boolean connected(Context c) {
        if (!available(c)) return false;
        for (String p : PERMISSIONS) if (granted(c, p)) return true;
        return false;
    }

    static boolean granted(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** Permissions à demander : lecture des données, et lecture en arrière-plan si possible. */
    static String[] request() {
        int count = Build.VERSION.SDK_INT >= 35 ? PERMISSIONS.length : PERMISSIONS.length - 1;
        String[] all = new String[count + 1];
        System.arraycopy(PERMISSIONS, 0, all, 0, count);
        all[count] = BACKGROUND;
        return all;
    }

    static JSONObject status(Context c) {
        JSONObject s = new JSONObject();
        try {
            boolean ok = available(c);
            int count = 0;
            if (ok) for (String p : PERMISSIONS) if (granted(c, p)) count++;
            s.put("available", ok).put("granted", count).put("total", request().length - 1);
            s.put("android", Build.VERSION.SDK_INT);
            s.put("background", ok && granted(c, BACKGROUND));
            s.put("morning", Morning.next(c));
        } catch (Exception ignored) {
        }
        return s;
    }

    static String cached(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", null);
    }

    interface Call<T> {
        void run(Executor executor, OutcomeReceiver<T, HealthConnectException> receiver);
    }

    /** Attend le résultat d'un appel Health Connect asynchrone (fil d'arrière-plan uniquement). */
    @SuppressWarnings("unchecked")
    static <T> T await(Call<T> call) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Object[] box = new Object[2];
        call.run(
                Runnable::run,
                new OutcomeReceiver<T, HealthConnectException>() {
                    @Override
                    public void onResult(T result) {
                        box[0] = result;
                        latch.countDown();
                    }

                    @Override
                    public void onError(HealthConnectException error) {
                        box[1] = error;
                        latch.countDown();
                    }
                });
        if (!latch.await(20, TimeUnit.SECONDS)) throw new Exception("Health Connect ne répond pas");
        if (box[1] != null) throw (Exception) box[1];
        return (T) box[0];
    }

    static TimeInstantRangeFilter range(Instant from, Instant to) {
        return new TimeInstantRangeFilter.Builder().setStartTime(from).setEndTime(to).build();
    }

    static <T extends Record> List<T> records(
            HealthConnectManager hc, Class<T> type, Instant from, Instant to) throws Exception {
        ReadRecordsRequestUsingFilters<T> request =
                new ReadRecordsRequestUsingFilters.Builder<>(type)
                        .setTimeRangeFilter(range(from, to))
                        .setPageSize(1000)
                        .build();
        ReadRecordsResponse<T> response = Health.<ReadRecordsResponse<T>>await((e, r) -> hc.readRecords(request, e, r));
        return response.getRecords();
    }

    static Long total(HealthConnectManager hc, AggregationType<Long> type, Instant from, Instant to)
            throws Exception {
        AggregateRecordsRequest<Long> request =
                new AggregateRecordsRequest.Builder<Long>(range(from, to)).addAggregationType(type).build();
        AggregateRecordsResponse<Long> response =
                Health.<AggregateRecordsResponse<Long>>await((e, r) -> hc.aggregate(request, e, r));
        return response.get(type);
    }

    static String exercise(int type) {
        switch (type) {
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING:
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING_TREADMILL:
                return "Course";
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_WALKING:
                return "Marche";
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_HIKING:
                return "Randonnée";
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_BIKING:
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_BIKING_STATIONARY:
                return "Vélo";
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_SWIMMING_POOL:
                return "Natation";
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_STRENGTH_TRAINING:
                return "Musculation";
            case ExerciseSessionType.EXERCISE_SESSION_TYPE_YOGA:
                return "Yoga";
            default:
                return "Activité";
        }
    }

    /** Une nuit : sessions de sommeil terminées le même matin (entre 3 h et 14 h). */
    static final class Night {
        long start = Long.MAX_VALUE;
        long end;
        long deep;
        long rem;
        long light;
        long other;
        long awake;
        long inBed;
        long firstSleep = Long.MAX_VALUE;
        boolean stages;

        long asleep() {
            return deep + rem + light + other;
        }
    }

    /** Lit Health Connect, calcule les scores et met le résultat en cache. */
    static synchronized String refresh(Context c) throws Exception {
        if (!available(c)) throw new Exception("Health Connect indisponible");
        HealthConnectManager hc = c.getSystemService(HealthConnectManager.class);
        ZoneId zone = ZoneId.systemDefault();
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(zone);
        JSONObject out = new JSONObject();
        JSONArray missing = new JSONArray();
        out.put("read", now.toEpochMilli());

        // Pas : aujourd'hui et les 7 jours précédents.
        long stepsYesterday = -1;
        if (granted(c, PERMISSIONS[0])) {
            JSONArray week = new JSONArray();
            for (int d = 7; d >= 0; d--) {
                Instant from = today.minusDays(d).atStartOfDay(zone).toInstant();
                Instant to = d == 0 ? now : today.minusDays(d - 1).atStartOfDay(zone).toInstant();
                Long steps = total(hc, StepsRecord.STEPS_COUNT_TOTAL, from, to);
                long v = steps == null ? 0 : steps;
                week.put(v);
                if (d == 1) stepsYesterday = v;
                if (d == 0) out.put("steps", v);
            }
            out.put("stepsWeek", week);
            out.put("stepGoal", STEP_GOAL);
        } else missing.put("pas");

        // Sommeil : nuits des 14 derniers jours, regroupées par matin de réveil.
        Night last = null;
        JSONArray sleepWeek = new JSONArray();
        if (granted(c, PERMISSIONS[1])) {
            TreeMap<LocalDate, Night> nights = new TreeMap<>();
            for (SleepSessionRecord s :
                    records(hc, SleepSessionRecord.class, now.minus(Duration.ofDays(15)), now)) {
                int hour = s.getEndTime().atZone(zone).getHour();
                if (hour < 3 || hour >= 14) continue; // sieste
                LocalDate day = s.getEndTime().atZone(zone).toLocalDate();
                Night n = nights.get(day);
                if (n == null) nights.put(day, n = new Night());
                n.start = Math.min(n.start, s.getStartTime().toEpochMilli());
                n.end = Math.max(n.end, s.getEndTime().toEpochMilli());
                long session = Duration.between(s.getStartTime(), s.getEndTime()).toMillis();
                n.inBed += session;
                List<SleepSessionRecord.Stage> stages = s.getStages();
                if (stages == null || stages.isEmpty()) {
                    n.other += session;
                    continue;
                }
                n.stages = true;
                for (SleepSessionRecord.Stage st : stages) {
                    long m = Duration.between(st.getStartTime(), st.getEndTime()).toMillis();
                    int type = st.getType();
                    if (type == SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING ||
                        type == SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_LIGHT ||
                        type == SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_DEEP ||
                        type == SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_REM)
                        n.firstSleep = Math.min(n.firstSleep, st.getStartTime().toEpochMilli());
                    switch (type) {
                        case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_DEEP:
                            n.deep += m;
                            break;
                        case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_REM:
                            n.rem += m;
                            break;
                        case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_LIGHT:
                            n.light += m;
                            break;
                        case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING:
                            n.other += m;
                            break;
                        case SleepSessionRecord.StageType.STAGE_TYPE_UNKNOWN:
                            break;
                        default:
                            n.awake += m;
                    }
                }
            }
            for (Night n : nights.values()) {
                // Additionner avant de convertir : les phases durent souvent moins d’une minute.
                n.deep = Math.round(n.deep / 60000.0);
                n.light = Math.round(n.light / 60000.0);
                n.rem = Math.round(n.rem / 60000.0);
                n.awake = Math.round(n.awake / 60000.0);
                n.other = Math.round(n.other / 60000.0);
                n.inBed = Math.round(n.inBed / 60000.0);
                sleepWeek.put(n.asleep());
            }
            if (!nights.isEmpty() && !nights.lastKey().isBefore(today.minusDays(1)))
                last = nights.lastEntry().getValue();
            out.put("sleepWeek", sleepWeek);
        } else missing.put("sommeil");

        int sleepScore = -1;
        if (last != null) {
            sleepScore =
                    Scores.sleep(
                            (int) last.asleep(), (int) last.deep, (int) last.rem, (int) last.inBed, last.stages);
            out.put(
                    "sleep",
                    new JSONObject()
                            .put("start", last.start)
                            .put("end", last.end)
                            .put("asleep", last.asleep())
                            .put("deep", last.deep)
                            .put("rem", last.rem)
                            .put("light", last.light)
                            .put("other", last.other)
                            .put("awake", last.awake)
                            .put("inBed", last.inBed)
                            .put("stages", last.stages));
        }

        // Fréquence cardiaque au repos (sinon moyenne pendant le sommeil) et son habitude.
        double rhr = -1;
        double baseline = -1;
        if (granted(c, PERMISSIONS[3])) {
            List<RestingHeartRateRecord> list =
                    records(hc, RestingHeartRateRecord.class, now.minus(Duration.ofDays(15)), now);
            if (!list.isEmpty()) {
                RestingHeartRateRecord latest = list.get(0);
                for (RestingHeartRateRecord r : list) if (r.getTime().isAfter(latest.getTime())) latest = r;
                if (latest.getTime().isAfter(now.minus(Duration.ofHours(36)))) rhr = latest.getBeatsPerMinute();
                double sum = 0;
                int n = 0;
                for (RestingHeartRateRecord r : list)
                    if (r != latest) {
                        sum += r.getBeatsPerMinute();
                        n++;
                    }
                if (n >= 3) baseline = sum / n;
                if (rhr > 0) out.put("rhr", rhr).put("rhrKind", "repos");
            }
        }
        if (last != null && granted(c, PERMISSIONS[2])) {
            Long avg =
                    total(
                            hc,
                            HeartRateRecord.BPM_AVG,
                            Instant.ofEpochMilli(last.start),
                            Instant.ofEpochMilli(last.end));
            if (avg != null && avg > 0) {
                out.getJSONObject("sleep").put("hr", avg);
                if (rhr < 0) { rhr = avg; out.put("rhr", rhr).put("rhrKind", "nuit"); }
            }
        }
        if (last != null) {
            JSONObject night = out.getJSONObject("sleep");
            Instant from = Instant.ofEpochMilli(last.start), to = Instant.ofEpochMilli(last.end);
            if (last.firstSleep != Long.MAX_VALUE)
                night.put("latency", (last.firstSleep - last.start) / 60000);
            if (granted(c, PERMISSIONS[7])) {
                List<HeartRateVariabilityRmssdRecord> samples = records(hc, HeartRateVariabilityRmssdRecord.class, from, to);
                double sum = 0;
                for (HeartRateVariabilityRmssdRecord sample : samples) sum += sample.getHeartRateVariabilityMillis();
                if (!samples.isEmpty()) night.put("hrv", sum / samples.size());
            }
            if (Build.VERSION.SDK_INT >= 35 && granted(c, PERMISSIONS[9])) {
                double sum = 0, deviations = 0;
                int count = 0, deltaCount = 0;
                for (SkinTemperatureRecord r : records(hc, SkinTemperatureRecord.class, from, to))
                    for (SkinTemperatureRecord.Delta d : r.getDeltas()) {
                        if (d.getTime().isBefore(from) || d.getTime().isAfter(to)) continue;
                        deviations += d.getDelta().getInCelsius(); deltaCount++;
                        if (r.getBaseline() != null) {
                            sum += r.getBaseline().getInCelsius() + d.getDelta().getInCelsius(); count++;
                        }
                    }
                if (count > 0) night.put("skin", sum / count);
                else if (deltaCount > 0) night.put("skinDelta", deviations / deltaCount);
            }
            if (granted(c, PERMISSIONS[8]) && !night.has("skin")) {
                List<BodyTemperatureRecord> samples = records(hc, BodyTemperatureRecord.class, from, to);
                double sum = 0;
                for (BodyTemperatureRecord sample : samples) sum += sample.getTemperature().getInCelsius();
                if (!samples.isEmpty()) night.put("bodyTemp", sum / samples.size());
            }
        }
        if (baseline > 0) out.put("rhrBaseline", Math.round(baseline * 10) / 10.0);
        if (!granted(c, PERMISSIONS[2]) && !granted(c, PERMISSIONS[3])) missing.put("cœur");

        // Activités d'hier et d'aujourd'hui.
        if (granted(c, PERMISSIONS[4])) {
            JSONArray workouts = new JSONArray();
            for (ExerciseSessionRecord e :
                    records(
                            hc,
                            ExerciseSessionRecord.class,
                            today.minusDays(1).atStartOfDay(zone).toInstant(),
                            now)) {
                CharSequence title = e.getTitle();
                workouts.put(
                        new JSONArray()
                                .put(title != null && title.length() > 0 ? title.toString() : exercise(e.getExerciseType()))
                                .put(Duration.between(e.getStartTime(), e.getEndTime()).toMinutes())
                                .put(e.getStartTime().toEpochMilli()));
            }
            out.put("workouts", workouts);
        } else missing.put("activités");

        if (granted(c, PERMISSIONS[5])) {
            WeightRecord latest = null;
            for (WeightRecord w : records(hc, WeightRecord.class, now.minus(Duration.ofDays(60)), now))
                if (latest == null || w.getTime().isAfter(latest.getTime())) latest = w;
            if (latest != null)
                out.put("weight", Math.round(latest.getWeight().getInGrams() / 100.0) / 10.0)
                        .put("weightTime", latest.getTime().toEpochMilli());
        }

        if (granted(c, PERMISSIONS[6])) {
            OxygenSaturationRecord latest = null;
            for (OxygenSaturationRecord o :
                    records(hc, OxygenSaturationRecord.class, now.minus(Duration.ofDays(2)), now))
                if (latest == null || o.getTime().isAfter(latest.getTime())) latest = o;
            if (latest != null) out.put("spo2", Math.round(latest.getPercentage().getValue()));
        }

        int form = Scores.form(sleepScore, rhr, baseline, stepsYesterday, STEP_GOAL);
        out.put(
                "scores",
                new JSONObject()
                        .put("sleep", sleepScore)
                        .put("sleepLabel", Scores.label(sleepScore))
                        .put("form", form)
                        .put("formLabel", Scores.label(form)));
        out.put("missing", missing);
        String json = out.toString();
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("data", json).commit();
        QuickAdd.refresh(c);
        return json;
    }

    /** Ligne de santé du briefing, à partir des dernières données lues. */
    static String briefingLine(Context c) {
        String data = cached(c);
        if (data == null) return "";
        try {
            JSONObject d = new JSONObject(data);
            if (System.currentTimeMillis() - d.optLong("read") > 36 * 3600 * 1000L) return "";
            List<String> parts = new ArrayList<>();
            JSONObject s = d.optJSONObject("scores");
            JSONObject sleep = d.optJSONObject("sleep");
            if (sleep != null) {
                long m = sleep.optLong("asleep");
                parts.add("Sommeil " + (m / 60) + " h " + String.format("%02d", m % 60));
            }
            if (s != null && s.optInt("sleep", -1) >= 0) parts.add("score " + s.optInt("sleep"));
            if (s != null && s.optInt("form", -1) >= 0) parts.add("forme " + s.optInt("form"));
            if (d.has("steps")) parts.add(d.optLong("steps") + " pas");
            return parts.isEmpty() ? "" : "Santé · " + String.join(" · ", parts);
        } catch (Exception e) {
            return "";
        }
    }
}
