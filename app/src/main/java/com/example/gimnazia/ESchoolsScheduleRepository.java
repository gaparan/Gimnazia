package com.example.gimnazia;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class ESchoolsScheduleRepository {

    static final class Lesson {
        final int number;
        final String start;
        final String end;
        final int startMin;
        final int endMin;
        final String subject;
        final String room;
        final String homework;
        final String mark;
        final String markKind;

        Lesson(int number, String start, String end, int startMin, int endMin, String subject,
                String room, String homework, String mark, String markKind) {
            this.number = number;
            this.start = start;
            this.end = end;
            this.startMin = startMin;
            this.endMin = endMin;
            this.subject = subject;
            this.room = room;
            this.homework = homework;
            this.mark = mark;
            this.markKind = markKind;
        }
    }

    static final class Day {
        final String dateKey;
        final String classNumber;
        final List<Lesson> lessons;

        Day(String dateKey, String classNumber, List<Lesson> lessons) {
            this.dateKey = dateKey;
            this.classNumber = classNumber;
            this.lessons = lessons;
        }
    }

    interface Callback {
        void onResult(Day day, boolean sessionExpired);
    }

    private static final class Week {
        String uuid;
        long startTs;
        long endTs;
    }

    private static final TimeZone TZ = TimeZone.getTimeZone("Europe/Minsk");

    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, JSONArray> lessonsByWeek = new HashMap<>();
    private final Map<String, String> roomByKey = new HashMap<>();
    private final Map<String, String> roomBySubject = new HashMap<>();
    private final Map<String, String> endByKey = new HashMap<>();

    private List<Week> weeks;
    private String classUuid;
    private String classNumber;
    private Map<String, String> premises;
    private boolean timetableLoaded;
    private String token;

    ESchoolsScheduleRepository(Context context) {
        appContext = context.getApplicationContext();
    }

    boolean hasSession() {
        return new ESchoolsClient(appContext).hasSession();
    }

    String currentToken() {
        ESchoolsClient client = new ESchoolsClient(appContext);
        return client.hasSession() ? client.sessionToken() : null;
    }

    void load(final String dateKey, final Callback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                Day cached = DiaryCache.loadDay(appContext, dateKey);
                if (cached != null) {
                    post(cached, false, callback);
                }
                Day result = null;
                boolean expired = false;
                try {
                    ESchoolsClient client = new ESchoolsClient(appContext);
                    if (!client.hasSession()) {
                        if (cached == null) {
                            post(null, false, callback);
                        }
                        return;
                    }
                    String current = client.sessionToken();
                    if (current == null || !current.equals(token)) {
                        resetCaches();
                        token = current;
                    }
                    ensureBase(client);
                    Week week = findWeek(dateKey);
                    if (week == null) {
                        result = new Day(dateKey, classNumber == null ? "" : classNumber,
                                new ArrayList<Lesson>());
                    } else {
                        ensureClass(client, week);
                        if (!lessonsByWeek.containsKey(week.uuid)) {
                            lessonsByWeek.put(week.uuid, client.getLessons(classUuid, week.uuid));
                        }
                        result = buildDay(dateKey, week, lessonsByWeek.get(week.uuid));
                    }
                    token = client.sessionToken();
                    DiaryCache.saveDay(appContext, result);
                } catch (ESchoolsClient.SessionExpiredException e) {
                    expired = true;
                    try {
                        new ESchoolsClient(appContext).clearSession();
                    } catch (Exception ignored) {
                    }
                    resetCaches();
                    token = null;
                    DiaryCache.clear(appContext);
                    DiarySyncScheduler.cancel(appContext);
                    result = null;
                } catch (Exception e) {
                    if (cached != null) {
                        return;
                    }
                    result = null;
                }
                post(result, expired, callback);
            }
        });
    }

    List<Day> loadWeekSync(String dateKey) {
        try {
            ESchoolsClient client = new ESchoolsClient(appContext);
            if (!client.hasSession()) {
                return null;
            }
            String current = client.sessionToken();
            if (current == null) {
                return null;
            }
            if (!current.equals(token)) {
                resetCaches();
                token = current;
            }
            ensureBase(client);
            Week week = findWeek(dateKey);
            if (week == null) {
                return null;
            }
            ensureClass(client, week);
            if (!lessonsByWeek.containsKey(week.uuid)) {
                lessonsByWeek.put(week.uuid, client.getLessons(classUuid, week.uuid));
            }
            JSONArray lessons = lessonsByWeek.get(week.uuid);
            List<Day> days = new ArrayList<>();
            Calendar calendar = Calendar.getInstance(TZ, new Locale("ru"));
            calendar.setTimeInMillis(week.startTs);
            String endKey = formatTs(week.endTs, "yyyy-MM-dd");
            for (int i = 0; i < 7; i++) {
                String key = formatTs(calendar.getTimeInMillis(), "yyyy-MM-dd");
                if (key.compareTo(endKey) > 0) {
                    break;
                }
                Day day = buildDay(key, week, lessons);
                days.add(day);
                DiaryCache.saveDay(appContext, day);
                calendar.add(Calendar.DAY_OF_MONTH, 1);
            }
            token = client.sessionToken();
            return days;
        } catch (ESchoolsClient.SessionExpiredException e) {
            try {
                new ESchoolsClient(appContext).clearSession();
            } catch (Exception ignored) {
            }
            resetCaches();
            token = null;
            DiaryCache.clear(appContext);
            DiarySyncScheduler.cancel(appContext);
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    void shutdown() {
        executor.shutdownNow();
        main.removeCallbacksAndMessages(null);
    }

    private void post(final Day day, final boolean expired, final Callback callback) {
        main.post(new Runnable() {
            @Override
            public void run() {
                callback.onResult(day, expired);
            }
        });
    }

    private void ensureBase(ESchoolsClient client)
            throws Exception {
        if (weeks == null) {
            weeks = parseWeeks(client.getWeeks());
        }
        if (premises == null) {
            try {
                premises = parsePremises(client.getPremises());
            } catch (ESchoolsClient.SessionExpiredException e) {
                throw e;
            } catch (Exception e) {
                premises = new HashMap<>();
            }
        }
    }

    private void ensureClass(ESchoolsClient client, Week week)
            throws Exception {
        if (classUuid != null && !classUuid.isEmpty()) {
            return;
        }
        JSONObject classes = client.getClasses(
                formatTs(week.startTs, "dd.MM.yyyy"), formatTs(week.endTs, "dd.MM.yyyy"));
        JSONArray array = classes.optJSONArray("classes");
        JSONObject first = array == null ? null : array.optJSONObject(0);
        if (first == null) {
            throw new ESchoolsClient.ApiException(0, "Не найден класс");
        }
        classUuid = text(first, "uuid");
        classNumber = text(first, "class_number");
        if (classUuid.isEmpty()) {
            throw new ESchoolsClient.ApiException(0, "Не найден класс");
        }
        if (!timetableLoaded) {
            timetableLoaded = true;
            try {
                parseTimetable(client.getTimetableWhole(classUuid));
            } catch (ESchoolsClient.SessionExpiredException e) {
                timetableLoaded = false;
                throw e;
            } catch (Exception e) {
                roomByKey.clear();
                roomBySubject.clear();
                endByKey.clear();
            }
        }
    }

    private void parseTimetable(JSONArray timetable) {
        roomByKey.clear();
        roomBySubject.clear();
        endByKey.clear();
        if (timetable == null) {
            return;
        }
        for (int p = 0; p < timetable.length(); p++) {
            JSONObject period = timetable.optJSONObject(p);
            if (period == null) {
                continue;
            }
            JSONArray days = period.optJSONArray("days_of_week");
            if (days == null) {
                continue;
            }
            for (int d = 0; d < days.length(); d++) {
                JSONObject day = days.optJSONObject(d);
                if (day == null) {
                    continue;
                }
                int dow = day.optInt("day_of_week", 0);
                JSONArray bells = day.optJSONArray("timetable_slots");
                if (bells == null) {
                    continue;
                }
                for (int b = 0; b < bells.length(); b++) {
                    JSONObject bell = bells.optJSONObject(b);
                    if (bell == null) {
                        continue;
                    }
                    JSONObject time = bell.optJSONObject("time_of_bells");
                    int number = time == null ? 0 : time.optInt("number", 0);
                    String end = time == null ? "" : hhmm(time.optString("end_time", ""));
                    String endKey = dow + "|" + number;
                    if (!endByKey.containsKey(endKey) && !end.isEmpty()) {
                        endByKey.put(endKey, end);
                    }
                    JSONArray slots = bell.optJSONArray("slots");
                    if (slots == null) {
                        continue;
                    }
                    for (int s = 0; s < slots.length(); s++) {
                        JSONObject slot = slots.optJSONObject(s);
                        if (slot == null) {
                            continue;
                        }
                        String room = roomFor(slot.optString("room_id", ""));
                        if (room.isEmpty()) {
                            continue;
                        }
                        String template = text(slot, "lesson_template_id");
                        String key = dow + "|" + number + "|" + template;
                        if (!roomByKey.containsKey(key)) {
                            roomByKey.put(key, room);
                        }
                        String subject = cleanText(slot, "summary").toLowerCase(new Locale("ru"));
                        String subjectKey = dow + "|" + number + "|" + subject;
                        if (!roomBySubject.containsKey(subjectKey)) {
                            roomBySubject.put(subjectKey, room);
                        }
                    }
                }
            }
        }
    }

    private String roomFor(String roomId) {
        if (roomId == null || roomId.isEmpty() || premises == null) {
            return "";
        }
        String value = premises.get(roomId);
        return value == null ? "" : value;
    }

    private Map<String, String> parsePremises(JSONArray array) {
        Map<String, String> result = new HashMap<>();
        if (array == null) {
            return result;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String uuid = text(item, "uuid");
            String number = cleanText(item, "audience_number");
            if (number.isEmpty()) {
                number = cleanText(item, "audience_name");
            }
            if (!uuid.isEmpty() && !number.isEmpty()) {
                result.put(uuid, number);
            }
        }
        return result;
    }

    private List<Week> parseWeeks(JSONArray array) {
        List<Week> result = new ArrayList<>();
        if (array == null) {
            return result;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) {
                continue;
            }
            Week week = new Week();
            week.uuid = text(item, "uuid");
            week.startTs = item.optLong("start_ts", 0L);
            week.endTs = item.optLong("end_ts", 0L);
            if (week.uuid.isEmpty() || week.startTs <= 0L) {
                continue;
            }
            result.add(week);
        }
        Collections.sort(result, new Comparator<Week>() {
            @Override
            public int compare(Week a, Week b) {
                return Long.compare(a.startTs, b.startTs);
            }
        });
        return result;
    }

    private Week findWeek(String dateKey) {
        if (weeks == null) {
            return null;
        }
        for (Week week : weeks) {
            String start = formatTs(week.startTs, "yyyy-MM-dd");
            String end = formatTs(week.endTs, "yyyy-MM-dd");
            if (dateKey.compareTo(start) >= 0 && dateKey.compareTo(end) <= 0) {
                return week;
            }
        }
        return null;
    }

    private Day buildDay(String dateKey, Week week, JSONArray lessons) {
        JSONObject target = null;
        if (lessons != null) {
            for (int i = 0; i < lessons.length(); i++) {
                JSONObject day = lessons.optJSONObject(i);
                if (day == null) {
                    continue;
                }
                long date = day.optLong("date", 0L);
                if (date <= 0L || date > week.endTs) {
                    continue;
                }
                if (dateKey.equals(formatTs(date, "yyyy-MM-dd"))) {
                    target = day;
                    break;
                }
            }
        }
        List<Lesson> result = new ArrayList<>();
        if (target != null) {
            int dow = target.optInt("day_of_week", 0);
            JSONArray slots = target.optJSONArray("slots");
            if (slots != null) {
                for (int i = 0; i < slots.length(); i++) {
                    JSONObject slot = slots.optJSONObject(i);
                    if (slot == null) {
                        continue;
                    }
                    Lesson lesson = parseLesson(dow, slot);
                    if (lesson != null) {
                        result.add(lesson);
                    }
                }
            }
        }
        Collections.sort(result, new Comparator<Lesson>() {
            @Override
            public int compare(Lesson a, Lesson b) {
                return Integer.compare(a.number, b.number);
            }
        });
        return new Day(dateKey, classNumber == null ? "" : classNumber, result);
    }

    private Lesson parseLesson(int dow, JSONObject slot) {
        int number = slot.optInt("number", 0);
        String subject = cleanText(slot, "subject_title");
        JSONObject substitution = slot.optJSONObject("substitution");
        if (substitution != null) {
            String subSubject = cleanText(substitution, "subject_title");
            if (!subSubject.isEmpty()) {
                subject = subSubject;
            }
        }
        if (subject.isEmpty()) {
            subject = "Предмет";
        }
        String start = hhmm(slot.optString("start_time", ""));
        if (start.isEmpty()) {
            return null;
        }
        String end = endByKey.get(dow + "|" + number);
        if (end == null || end.isEmpty()) {
            end = addMinutes(start, 45);
        }
        String template = text(slot, "lesson_template_id");
        String room = roomByKey.get(dow + "|" + number + "|" + template);
        if (room == null || room.isEmpty()) {
            room = roomBySubject.get(
                    dow + "|" + number + "|" + subject.toLowerCase(new Locale("ru")));
        }
        String homework = cleanText(slot, "homework");
        String mark = "";
        String kind = "";
        JSONObject markObj = slot.optJSONObject("lesson_mark");
        if (markObj != null) {
            mark = cleanText(markObj, "mark");
            if (mark.isEmpty()) {
                mark = cleanText(markObj, "summary");
            }
            kind = text(markObj, "kind");
        }
        return new Lesson(number, start, end, minutes(start), minutes(end), subject,
                room == null ? "" : room, homework, mark, kind);
    }

    private void resetCaches() {
        weeks = null;
        classUuid = null;
        classNumber = null;
        premises = null;
        timetableLoaded = false;
        lessonsByWeek.clear();
        roomByKey.clear();
        roomBySubject.clear();
        endByKey.clear();
    }

    private static String formatTs(long ts, String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setTimeZone(TZ);
        return format.format(new Date(ts));
    }

    private static String hhmm(String time) {
        if (time == null) {
            return "";
        }
        String value = time.trim();
        if (value.length() < 5) {
            return "";
        }
        return value.substring(0, 5);
    }

    private static int minutes(String time) {
        try {
            return Integer.parseInt(time.substring(0, 2)) * 60
                    + Integer.parseInt(time.substring(3, 5));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String addMinutes(String time, int delta) {
        int value = minutes(time) + delta;
        return String.format(Locale.US, "%02d:%02d", value / 60, value % 60);
    }

    private static String text(JSONObject object, String key) {
        if (object == null) {
            return "";
        }
        String value = object.optString(key, "");
        return value == null ? "" : value.trim();
    }

    private static String cleanText(JSONObject object, String key) {
        String value = text(object, key);
        if (value.isEmpty()) {
            return "";
        }
        try {
            value = Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString();
        } catch (Exception ignored) {
        }
        return value.replace('\u00A0', ' ').trim();
    }
}
