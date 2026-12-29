package com.example.gimnazia;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class DiaryCache {

    private static final String PREFS_DAY = "eschools_diary_cache";
    private static final String PREFS_SYNC = "eschools_diary_sync";
    private static final String KEY_STATE = "state";
    private static final TimeZone TZ = TimeZone.getTimeZone("Europe/Minsk");

    private DiaryCache() {
    }

    static String todayDateKey() {
        return dateKeyFor(new Date());
    }

    static String dateKeyFor(Date date) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TZ);
        return format.format(date);
    }

    static void saveDay(Context context, ESchoolsScheduleRepository.Day day) {
        if (context == null || day == null || day.dateKey == null) {
            return;
        }
        try {
            JSONObject root = new JSONObject();
            root.put("date", day.dateKey);
            root.put("class", day.classNumber == null ? "" : day.classNumber);
            JSONArray lessons = new JSONArray();
            if (day.lessons != null) {
                for (ESchoolsScheduleRepository.Lesson lesson : day.lessons) {
                    JSONObject item = new JSONObject();
                    item.put("n", lesson.number);
                    item.put("s", safe(lesson.start));
                    item.put("e", safe(lesson.end));
                    item.put("sm", lesson.startMin);
                    item.put("em", lesson.endMin);
                    item.put("subj", safe(lesson.subject));
                    item.put("room", safe(lesson.room));
                    item.put("hw", safe(lesson.homework));
                    item.put("mark", safe(lesson.mark));
                    item.put("kind", safe(lesson.markKind));
                    lessons.put(item);
                }
            }
            root.put("lessons", lessons);
            dayPrefs(context).edit().putString("day_" + day.dateKey, root.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    static ESchoolsScheduleRepository.Day loadDay(Context context, String dateKey) {
        if (context == null || dateKey == null || dateKey.isEmpty()) {
            return null;
        }
        String raw = dayPrefs(context).getString("day_" + dateKey, null);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(raw);
            String date = root.optString("date", dateKey);
            String classNumber = root.optString("class", "");
            JSONArray array = root.optJSONArray("lessons");
            List<ESchoolsScheduleRepository.Lesson> lessons = new ArrayList<>();
            if (array != null) {
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    String start = item.optString("s", "");
                    String end = item.optString("e", "");
                    int startMin = item.optInt("sm", minutes(start));
                    int endMin = item.optInt("em", minutes(end));
                    lessons.add(new ESchoolsScheduleRepository.Lesson(
                            item.optInt("n", 0),
                            start, end, startMin, endMin,
                            item.optString("subj", ""),
                            item.optString("room", ""),
                            item.optString("hw", ""),
                            item.optString("mark", ""),
                            item.optString("kind", "")));
                }
            }
            return new ESchoolsScheduleRepository.Day(date, classNumber, lessons);
        } catch (Exception e) {
            return null;
        }
    }

    static JSONObject loadSyncState(Context context) {
        if (context == null) {
            return null;
        }
        String raw = syncPrefs(context).getString(KEY_STATE, null);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return new JSONObject(raw);
        } catch (JSONException e) {
            return null;
        }
    }

    static void saveSyncState(Context context, JSONObject state) {
        if (context == null || state == null) {
            return;
        }
        syncPrefs(context).edit()
                .putString(KEY_STATE, state.toString())
                .putLong("last_check", System.currentTimeMillis())
                .apply();
    }

    static void clear(Context context) {
        if (context == null) {
            return;
        }
        dayPrefs(context).edit().clear().apply();
        syncPrefs(context).edit().clear().apply();
    }

    private static SharedPreferences dayPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_DAY, Context.MODE_PRIVATE);
    }

    private static SharedPreferences syncPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static int minutes(String time) {
        try {
            return Integer.parseInt(time.substring(0, 2)) * 60
                    + Integer.parseInt(time.substring(3, 5));
        } catch (Exception e) {
            return 0;
        }
    }
}
