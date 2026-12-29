package com.example.gimnazia;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class ScheduleData {

  public static class Lesson {
    public final String subject;
    public final String room;

    public Lesson(String subject, String room) {
      this.subject = subject;
      this.room = room;
    }
  }

  public static class ClassState {
    public final String cls;
    public final String status;
    public final String subject;
    public final String meta;
    public final int progress;
    public final boolean showProgress;

    public ClassState(String cls, String status, String subject, String meta, int progress,
        boolean showProgress) {
      this.cls = cls;
      this.status = status;
      this.subject = subject;
      this.meta = meta;
      this.progress = progress;
      this.showProgress = showProgress;
    }
  }

  public static final String[] CLASSES = { "9А", "9В", "10Б", "11В" };
  public static final String[] DAYS = { "Пн", "Вт", "Ср", "Чт", "Пт" };

  public static final int ADD_OK = 0;
  public static final int ADD_EMPTY = 1;
  public static final int ADD_EXISTS = 2;
  public static final int ADD_TOO_LONG = 3;
  public static final int ADD_LIMIT = 4;
  public static final int MAX_CUSTOM = 8;

  private static final TimeZone TZ = TimeZone.getTimeZone("Europe/Minsk");

  private static final int[][] BELLS_STD = { { 480, 525 }, { 540, 585 }, { 600, 645 }, { 660, 705 },
      { 720, 765 }, { 780, 825 }, { 840, 885 } };

  private static final int[][] BELLS_THU = { { 510, 555 }, { 565, 610 }, { 620, 665 }, { 675, 720 },
      { 730, 775 }, { 785, 830 }, { 840, 885 } };

  private static final String PREFS = "gimnazia_schedule";
  private static final String KEY = "schedule_v1";
  private static final String CUSTOM_KEY = "custom_v1";
  private static final String HIDDEN_KEY = "hidden_standard_v1";

  private static final Map<String, Map<String, List<Lesson>>> DATA = new LinkedHashMap<>();
  private static final Map<String, Map<String, List<Lesson>>> CUSTOM = new LinkedHashMap<>();
  private static final List<String> HIDDEN = new ArrayList<>();
  private static boolean loaded = false;

  private static Map<String, Map<String, List<Lesson>>> buildDefaults() {
    Map<String, Map<String, List<Lesson>>> data = new LinkedHashMap<>();

    Map<String, List<Lesson>> p9a = new LinkedHashMap<>();
    p9a.put("Пн",
        Arrays.asList(new Lesson("Русский язык", "302"), new Lesson("Математика", "304*/115"),
            new Lesson("Физкультура", "—"), new Lesson("Химия", "211/208"),
            new Lesson("Физика", "309"), new Lesson("История", "316"),
            new Lesson("Русская литература", "308")));
    p9a.put("Вт",
        Arrays.asList(new Lesson("Ин. язык", "221/301"), new Lesson("Математика", "304*/115"),
            new Lesson("Белорусская литература", "308"),
            new Lesson("Белорусская литература", "315"), new Lesson("Обществоведение", "207"),
            new Lesson("Физкультура", "—")));
    p9a.put("Ср",
        Arrays.asList(new Lesson("Русская литература", "302"), new Lesson("Русский язык", "302"),
            new Lesson("Математика", "304*/209"), new Lesson("Физика", "309"),
            new Lesson("Информатика", "319/310"), new Lesson("Биология", "206"),
            new Lesson("Ин. язык", "221")));
    p9a.put("Чт",
        Arrays.asList(new Lesson("Физика", "309"), new Lesson("Ин. язык", "221/219"),
            new Lesson("Химия", "211/208"), new Lesson("Математика", "304*/209"),
            new Lesson("Трудовое обучение", "220/101"), new Lesson("Биология", "317/304*"),
            new Lesson("География", "110")));
    p9a.put("Пт",
        Arrays.asList(new Lesson("Всемирная история", "317"), new Lesson("Физкультура", "—"),
            new Lesson("Ин. язык", "221/219"), new Lesson("География", "110"),
            new Lesson("Математика", "304*"), new Lesson("Белорусская литература", "225"),
            new Lesson("Искусство", "215")));
    data.put("9А", p9a);

    Map<String, List<Lesson>> p9v = new LinkedHashMap<>();
    p9v.put("Пн",
        Arrays.asList(new Lesson("Физкультура", "103"), new Lesson("Математика", "309"),
            new Lesson("История", "112"), new Lesson("Русский язык", "315"),
            new Lesson("Русская литература", "315"), new Lesson("Ин. язык", "303/221"),
            new Lesson("Физика", "316")));
    p9v.put("Вт",
        Arrays.asList(new Lesson("Физика", "215"), new Lesson("Математика", "219"),
            new Lesson("География", "114"), new Lesson("Белорусская литература", "115"),
            new Lesson("Белорусская литература", "115"), new Lesson("Ин. язык", "205/221")));
    p9v.put("Ср",
        Arrays.asList(new Lesson("Трудовое обучение", "220/101"), new Lesson("Математика", "309"),
            new Lesson("Физкультура", "103"), new Lesson("Ин. язык", "205/221"),
            new Lesson("Физика", "219"), new Lesson("Химия", "211"),
            new Lesson("География", "110")));
    p9v.put("Чт",
        Arrays.asList(new Lesson("Русская литература", "315"), new Lesson("Русский язык", "315"),
            new Lesson("Информатика", "319/310"), new Lesson("Математика", "309"),
            new Lesson("Биология", "115"), new Lesson("Всемирная история", "112"),
            new Lesson("Искусство", "307")));
    p9v.put("Пт",
        Arrays.asList(new Lesson("Белорусская литература", "114"), new Lesson("История", "112"),
            new Lesson("Физкультура", "103"), new Lesson("Химия", "211"),
            new Lesson("Ин. язык", "205/221"), new Lesson("Математика", "309")));
    data.put("9В", p9v);

    Map<String, List<Lesson>> p10b = new LinkedHashMap<>();
    p10b.put("Пн",
        Arrays.asList(new Lesson("Физика", "115"), new Lesson("Русский язык", "114"),
            new Lesson("Физкультура", "304"), new Lesson("Биология", "219"),
            new Lesson("Ин. язык", "221/303"), new Lesson("Черчение", "209"),
            new Lesson("Классный час", "109")));
    p10b.put("Вт",
        Arrays.asList(new Lesson("Химия", "114"), new Lesson("История", "207"),
            new Lesson("Физкультура", "103"), new Lesson("Русский язык", "114"),
            new Lesson("Русская литература", "114"), new Lesson("Математика", "316")));
    p10b.put("Ср",
        Arrays.asList(new Lesson("Ин. язык", "221/303"), new Lesson("Информатика", "310/319"),
            new Lesson("Физкультура", "103"), new Lesson("Белорусская литература", "—"),
            new Lesson("Белорусская литература", "307"), new Lesson("Математика", "—")));
    p10b.put("Чт",
        Arrays.asList(new Lesson("Ин. язык", "221/303"), new Lesson("Математика", "316"),
            new Lesson("История", "220"), new Lesson("Физика", "316"),
            new Lesson("Биология", "207"), new Lesson("Допризывная подготовка", "209/208")));
    p10b.put("Пт",
        Arrays.asList(new Lesson("Ин. язык", "221/222"), new Lesson("Химия", "—"),
            new Lesson("География", "110"), new Lesson("Белорусская литература", "307"),
            new Lesson("Русский язык", "307"), new Lesson("Математика", "316"),
            new Lesson("Физкультура", "103")));
    data.put("10Б", p10b);

    Map<String, List<Lesson>> p11v = new LinkedHashMap<>();
    p11v.put("Пн",
        Arrays.asList(new Lesson("Иностранный язык", "304\""), new Lesson("Русский язык", "208"),
            new Lesson("Русская литература", "114"), new Lesson("Математика", "115"),
            new Lesson("История Беларуси", "207"), new Lesson("Беларуская мова", "114")));
    p11v.put("Вт",
        Arrays.asList(new Lesson("Математика", "115"), new Lesson("Иностранный язык", "220"),
            new Lesson("Физкультура", "—"), new Lesson("Физика", "313"),
            new Lesson("Биология", "208"), new Lesson("Астрономия", "—")));
    p11v.put("Ср",
        Arrays.asList(new Lesson("Русский язык", "208"), new Lesson("Русская литература", "114"),
            new Lesson("Физика", "114"), new Lesson("Иностранный язык", "208"),
            new Lesson("Химия", "—"), new Lesson("Физкультура", "—"),
            new Lesson("Обществоведение", "225")));
    p11v.put("Чт",
        Arrays.asList(new Lesson("Математика", "115"), new Lesson("Русский язык", "208"),
            new Lesson("География", "110"), new Lesson("Биология", "208"),
            new Lesson("Информатика", "310"), new Lesson("Час здоровья и спорта", "—")));
    p11v.put("Пт",
        Arrays.asList(new Lesson("Математика", "219"), new Lesson("Иностранный язык", "224"),
            new Lesson("Химия", "304\""), new Lesson("Беларуская мова", "115"),
            new Lesson("Белорусская литература", "115"),
            new Lesson("Допризывная подготовка", "303"), new Lesson("История Беларуси", "—")));
    data.put("11В", p11v);

    return data;
  }

  private static boolean isLegacy11vMap(Map<String, List<Lesson>> dayMap) {
    if (dayMap == null) {
      return false;
    }
    List<Lesson> mon = dayMap.get("Пн");
    return mon != null && !mon.isEmpty()
        && "Биология".equals(mon.get(0).subject) && "208".equals(mon.get(0).room);
  }

  private static boolean isLegacy11vJson(JSONObject clsObj) {
    if (clsObj == null) {
      return false;
    }
    JSONArray mon = clsObj.optJSONArray("Пн");
    if (mon == null || mon.length() == 0) {
      return false;
    }
    JSONObject first = mon.optJSONObject(0);
    return first != null && "Биология".equals(first.optString("s", ""))
        && "208".equals(first.optString("r", ""));
  }

  private static synchronized void ensureLoaded(Context context) {
    if (loaded)
      return;
    Map<String, Map<String, List<Lesson>>> defaults = buildDefaults();
    Map<String, Map<String, List<Lesson>>> parsed = new LinkedHashMap<>();
    boolean parsedOk = false;
    SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS,
        Context.MODE_PRIVATE);
    try {
      String raw = sp.getString(KEY, null);
      if (raw != null) {
        JSONObject root = new JSONObject(raw);
        for (String cls : CLASSES) {
          Map<String, List<Lesson>> defaultDays = defaults.get(cls);
          Map<String, List<Lesson>> dayMap = new LinkedHashMap<>();
          JSONObject clsObj = root.optJSONObject(cls);
          for (String day : DAYS) {
            JSONArray arr = clsObj == null ? null : clsObj.optJSONArray(day);
            if (arr == null) {
              dayMap.put(day, defaultDays.get(day));
              continue;
            }
            List<Lesson> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
              JSONObject o = arr.optJSONObject(i);
              if (o == null)
                continue;
              list.add(new Lesson(o.optString("s", ""), o.optString("r", "—")));
            }
            dayMap.put(day, list);
          }
          parsed.put(cls, dayMap);
        }
        parsedOk = true;
      }
    } catch (Exception ignored) {
    }
    DATA.clear();
    DATA.putAll(parsedOk ? parsed : defaults);
    boolean migrated11v = parsedOk && isLegacy11vMap(DATA.get("11В"));
    if (migrated11v) {
      DATA.put("11В", defaults.get("11В"));
    }

    CUSTOM.clear();
    HIDDEN.clear();
    try {
      String rawCustom = sp.getString(CUSTOM_KEY, null);
      if (rawCustom != null) {
        JSONObject root = new JSONObject(rawCustom);
        java.util.Iterator<String> keys = root.keys();
        while (keys.hasNext()) {
          String cls = keys.next();
          JSONObject clsObj = root.optJSONObject(cls);
          if (clsObj == null)
            continue;
          Map<String, List<Lesson>> dayMap = new LinkedHashMap<>();
          for (String day : DAYS) {
            JSONArray arr = clsObj.optJSONArray(day);
            List<Lesson> list = new ArrayList<>();
            if (arr != null) {
              for (int i = 0; i < arr.length() && i < 7; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null)
                  continue;
                String subject = o.optString("s", "");
                if (!subject.isEmpty()) {
                  list.add(new Lesson(subject, o.optString("r", "—")));
                }
              }
            }
            dayMap.put(day, list);
          }
          CUSTOM.put(cls, dayMap);
        }
      }
    } catch (Exception ignored) {
    }
    try {
      JSONArray hidden = new JSONArray(sp.getString(HIDDEN_KEY, "[]"));
      for (int i = 0; i < hidden.length(); i++) {
        String cls = hidden.optString(i, "");
        if (isStandardName(cls) && !HIDDEN.contains(cls)) {
          HIDDEN.add(cls);
        }
      }
    } catch (Exception ignored) {
    }
    loaded = true;
    if (migrated11v) {
      persist(context);
    }
  }

  private static synchronized JSONObject buildJson() {
    JSONObject root = new JSONObject();
    try {
      for (String cls : CLASSES) {
        Map<String, List<Lesson>> dayMap = DATA.get(cls);
        JSONObject clsObj = new JSONObject();
        for (String day : DAYS) {
          List<Lesson> list = dayMap == null ? null : dayMap.get(day);
          JSONArray arr = new JSONArray();
          if (list != null) {
            for (Lesson lesson : list) {
              JSONObject o = new JSONObject();
              o.put("s", lesson.subject);
              o.put("r", lesson.room);
              arr.put(o);
            }
          }
          clsObj.put(day, arr);
        }
        root.put(cls, clsObj);
      }
    } catch (Exception ignored) {
    }
    return root;
  }

  private static synchronized void persist(Context context) {
    try {
      context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
          .putString(KEY, buildJson().toString()).apply();
    } catch (Exception ignored) {
    }
  }

  private static synchronized JSONObject buildCustomJson() {
    JSONObject root = new JSONObject();
    try {
      for (Map.Entry<String, Map<String, List<Lesson>>> entry : CUSTOM.entrySet()) {
        JSONObject clsObj = new JSONObject();
        Map<String, List<Lesson>> dayMap = entry.getValue();
        for (String day : DAYS) {
          List<Lesson> list = dayMap == null ? null : dayMap.get(day);
          JSONArray arr = new JSONArray();
          if (list != null) {
            for (Lesson lesson : list) {
              JSONObject o = new JSONObject();
              o.put("s", lesson.subject);
              o.put("r", lesson.room);
              arr.put(o);
            }
          }
          clsObj.put(day, arr);
        }
        root.put(entry.getKey(), clsObj);
      }
    } catch (Exception ignored) {
    }
    return root;
  }

  private static synchronized void persistCustom(Context context) {
    try {
      context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
          .putString(CUSTOM_KEY, buildCustomJson().toString()).apply();
    } catch (Exception ignored) {
    }
  }

  private static synchronized void persistHidden(Context context) {
    try {
      JSONArray arr = new JSONArray();
      for (String cls : HIDDEN) {
        arr.put(cls);
      }
      context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
          .putString(HIDDEN_KEY, arr.toString()).apply();
    } catch (Exception ignored) {
    }
  }

  private static boolean isStandardName(String cls) {
    if (cls == null)
      return false;
    for (String standard : CLASSES) {
      if (standard.equals(cls))
        return true;
    }
    return false;
  }

  private static Map<String, List<Lesson>> classMap(String cls) {
    Map<String, List<Lesson>> dayMap = DATA.get(cls);
    if (dayMap == null) {
      dayMap = CUSTOM.get(cls);
    }
    return dayMap;
  }

  public static synchronized List<String> getVisibleClasses(Context context) {
    ensureLoaded(context);
    List<String> result = new ArrayList<>();
    for (String cls : CLASSES) {
      if (!HIDDEN.contains(cls)) {
        result.add(cls);
      }
    }
    result.addAll(CUSTOM.keySet());
    if (result.isEmpty()) {
      result.add(CLASSES[0]);
    }
    return result;
  }

  public static synchronized List<String> getAllClasses(Context context) {
    ensureLoaded(context);
    List<String> result = new ArrayList<>(Arrays.asList(CLASSES));
    result.addAll(CUSTOM.keySet());
    return result;
  }

  public static synchronized List<String> getCustomClasses(Context context) {
    ensureLoaded(context);
    return new ArrayList<>(CUSTOM.keySet());
  }

  public static synchronized boolean isCustomClass(Context context, String cls) {
    ensureLoaded(context);
    return cls != null && CUSTOM.containsKey(cls);
  }

  public static synchronized boolean isStandardHidden(Context context, String cls) {
    ensureLoaded(context);
    return HIDDEN.contains(cls);
  }

  public static synchronized boolean setStandardHidden(Context context, String cls,
      boolean hidden) {
    ensureLoaded(context);
    if (!isStandardName(cls)) {
      return false;
    }
    if (hidden) {
      int visible = CUSTOM.size();
      for (String standard : CLASSES) {
        if (!HIDDEN.contains(standard)) {
          visible++;
        }
      }
      if (visible <= 1) {
        return false;
      }
      if (!HIDDEN.contains(cls)) {
        HIDDEN.add(cls);
        persistHidden(context);
      }
    } else if (HIDDEN.remove(cls)) {
      persistHidden(context);
    }
    return true;
  }

  public static synchronized int addCustomClass(Context context, String rawName) {
    ensureLoaded(context);
    String name = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
    if (name.isEmpty()) {
      return ADD_EMPTY;
    }
    if (name.length() > 18) {
      return ADD_TOO_LONG;
    }
    if (CUSTOM.size() >= MAX_CUSTOM) {
      return ADD_LIMIT;
    }
    for (String standard : CLASSES) {
      if (standard.equalsIgnoreCase(name)) {
        return ADD_EXISTS;
      }
    }
    for (String custom : CUSTOM.keySet()) {
      if (custom.equalsIgnoreCase(name)) {
        return ADD_EXISTS;
      }
    }
    Map<String, List<Lesson>> dayMap = new LinkedHashMap<>();
    for (String day : DAYS) {
      dayMap.put(day, new ArrayList<Lesson>());
    }
    CUSTOM.put(name, dayMap);
    persistCustom(context);
    return ADD_OK;
  }

  public static synchronized boolean removeCustomClass(Context context, String cls) {
    ensureLoaded(context);
    if (cls == null || CUSTOM.remove(cls) == null) {
      return false;
    }
    if (CUSTOM.isEmpty()) {
      boolean anyStandard = false;
      for (String standard : CLASSES) {
        if (!HIDDEN.contains(standard)) {
          anyStandard = true;
          break;
        }
      }
      if (!anyStandard) {
        HIDDEN.remove(CLASSES[0]);
        persistHidden(context);
      }
    }
    persistCustom(context);
    return true;
  }

  public static synchronized JSONObject toJson(Context context) {
    ensureLoaded(context);
    return buildJson();
  }

  public static synchronized void importJson(Context context, JSONObject source) {
    ensureLoaded(context);
    Map<String, Map<String, List<Lesson>>> defaults = buildDefaults();
    Map<String, Map<String, List<Lesson>>> parsed = new LinkedHashMap<>();
    JSONObject root = source == null ? new JSONObject() : source;
    for (String cls : CLASSES) {
      Map<String, List<Lesson>> defaultDays = defaults.get(cls);
      Map<String, List<Lesson>> dayMap = new LinkedHashMap<>();
      JSONObject clsObj = root.optJSONObject(cls);
      for (String day : DAYS) {
        JSONArray arr = clsObj == null ? null : clsObj.optJSONArray(day);
        if (arr == null) {
          dayMap.put(day, new ArrayList<>(defaultDays.get(day)));
          continue;
        }
        List<Lesson> list = new ArrayList<>();
        for (int i = 0; i < arr.length() && i < 7; i++) {
          JSONObject o = arr.optJSONObject(i);
          if (o == null) {
            continue;
          }
          String subject = o.optString("s", "");
          if (subject.isEmpty()) {
            continue;
          }
          list.add(new Lesson(subject, o.optString("r", "—")));
        }
        dayMap.put(day, list);
      }
      if ("11В".equals(cls) && isLegacy11vJson(clsObj)) {
        dayMap = new LinkedHashMap<>();
        for (String day : DAYS) {
          dayMap.put(day, new ArrayList<>(defaultDays.get(day)));
        }
      }
      parsed.put(cls, dayMap);
    }
    DATA.clear();
    DATA.putAll(parsed);
    loaded = true;
    persist(context);
  }


  public static synchronized List<Lesson> getLessons(Context context, String cls, String day) {
    ensureLoaded(context);
    Map<String, List<Lesson>> dayMap = classMap(cls);
    List<Lesson> list = dayMap == null ? null : dayMap.get(day);
    return list == null ? new ArrayList<Lesson>() : new ArrayList<>(list);
  }

  public static synchronized void setLessons(Context context, String cls, String day,
      List<Lesson> lessons) {
    ensureLoaded(context);
    Map<String, List<Lesson>> dayMap = DATA.get(cls);
    boolean custom = false;
    if (dayMap == null) {
      dayMap = CUSTOM.get(cls);
      custom = true;
    }
    if (dayMap == null || !dayMap.containsKey(day))
      return;
    dayMap.put(day, new ArrayList<>(lessons.subList(0, Math.min(7, lessons.size()))));
    if (custom) {
      persistCustom(context);
    } else {
      persist(context);
    }
  }

  public static synchronized void reset(Context context) {
    ensureLoaded(context);
    DATA.clear();
    DATA.putAll(buildDefaults());
    persist(context);
  }

  public static Calendar now() {
    return Calendar.getInstance(TZ, new Locale("ru"));
  }

  public static String dayKeyFor(Calendar cal) {
    switch (cal.get(Calendar.DAY_OF_WEEK)) {
      case Calendar.MONDAY:
        return "Пн";
      case Calendar.TUESDAY:
        return "Вт";
      case Calendar.WEDNESDAY:
        return "Ср";
      case Calendar.THURSDAY:
        return "Чт";
      case Calendar.FRIDAY:
        return "Пт";
      default:
        return null;
    }
  }

  public static int[][] bellsFor(String day) {
    return "Чт".equals(day) ? BELLS_THU : BELLS_STD;
  }

  public static String fmtTime(int totalMin) {
    return String.format(Locale.US, "%02d:%02d", totalMin / 60, totalMin % 60);
  }

  public static String[] timeHeader() {
    Calendar cal = now();
    int h = cal.get(Calendar.HOUR_OF_DAY);
    int m = cal.get(Calendar.MINUTE);
    String[] days = { "ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ" };
    String dayName = days[cal.get(Calendar.DAY_OF_WEEK) - 1];
    String date = String.format(Locale.US, "%02d.%02d", cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.MONTH) + 1);
    String time = String.format(Locale.US, "%02d:%02d", h, m);
    return new String[] { time, dayName + " · " + date };
  }

  private static String fmtLeft(double mins) {
    int m = (int) Math.ceil(mins);
    if (m < 0)
      m = 0;
    if (m < 60)
      return m + " мин";
    int h = m / 60;
    int rem = m % 60;
    return rem == 0 ? h + " ч" : h + " ч " + rem + " мин";
  }

  public static List<ClassState> getStates(Context context) {
    ensureLoaded(context);
    Calendar cal = now();
    int h = cal.get(Calendar.HOUR_OF_DAY);
    int m = cal.get(Calendar.MINUTE);
    double nowMin = h * 60.0 + m;
    String today = dayKeyFor(cal);

    List<ClassState> result = new ArrayList<>();

    for (String cls : getVisibleClasses(context)) {
      if (today == null) {
        result.add(new ClassState(cls, "ВЫХОДНОЙ", "Уроков нет", "Пн · 08:00", 0, false));
        continue;
      }

      Map<String, List<Lesson>> dayMap = classMap(cls);
      List<Lesson> lessons = dayMap == null ? null : dayMap.get(today);
      if (lessons == null)
        lessons = new ArrayList<>();
      int[][] bells = bellsFor(today);

      if (lessons.isEmpty()) {
        result.add(new ClassState(cls, "СВОБОДНО", "Уроков нет", "", 0, false));
        continue;
      }

      int count = Math.min(lessons.size(), bells.length);
      int first = bells[0][0];
      int lastEnd = bells[count - 1][1];

      if (nowMin < first) {
        result.add(new ClassState(cls, "ДО НАЧАЛА", lessons.get(0).subject,
            fmtTime(first) + " · через " + fmtLeft(first - nowMin), 0, false));
        continue;
      }

      if (nowMin >= lastEnd) {
        result.add(new ClassState(cls, "ПОСЛЕ УРОКОВ", "Уроки закончились",
            count + " уроков · до " + fmtTime(lastEnd), 100, false));
        continue;
      }

      boolean found = false;
      for (int i = 0; i < count; i++) {
        int s = bells[i][0];
        int e = bells[i][1];
        if (nowMin >= s && nowMin < e) {
          Lesson l = lessons.get(i);
          String room = "—".equals(l.room) ? "" : l.room;
          String left = fmtLeft(e - nowMin);
          String meta = room.isEmpty() ? left : room + " · " + left;
          int prog = (int) (((nowMin - s) / (double) (e - s)) * 100);
          if (prog < 0)
            prog = 0;
          if (prog > 100)
            prog = 100;
          result.add(new ClassState(cls, "СЕЙЧАС " + (i + 1) + "-Й", l.subject, meta, prog, true));
          found = true;
          break;
        }
      }
      if (found)
        continue;

      for (int i = 0; i < count - 1; i++) {
        int end = bells[i][1];
        int nextStart = bells[i + 1][0];
        if (nowMin >= end && nowMin < nextStart) {
          result
              .add(new ClassState(
                  cls, "ПЕРЕМЕНА", "После " + (i + 1) + "-го урока", (i + 2) + "-й в "
                      + fmtTime(nextStart) + " · до звонка " + fmtLeft(nextStart - nowMin),
                  0, false));
          found = true;
          break;
        }
      }
      if (!found) {
        result.add(new ClassState(cls, "", "Свободно", "", 0, false));
      }
    }
    return result;
  }
}
