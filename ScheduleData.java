package com.example.gimnazia;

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

        public ClassState(String cls, String status, String subject, String meta, int progress, boolean showProgress) {
            this.cls = cls;
            this.status = status;
            this.subject = subject;
            this.meta = meta;
            this.progress = progress;
            this.showProgress = showProgress;
        }
    }

    private static final TimeZone TZ = TimeZone.getTimeZone("Europe/Minsk");

    private static final int[][] BELLS_STD = {
            {480, 525}, {540, 585}, {600, 645},
            {660, 705}, {720, 765}, {780, 825}, {840, 885}
    };

    private static final int[][] BELLS_THU = {
            {510, 555}, {565, 610}, {620, 665},
            {675, 720}, {730, 775}, {785, 830}, {840, 885}
    };

    private static final Map<String, Map<String, List<Lesson>>> DATA = new LinkedHashMap<>();

    static {
        Map<String, List<Lesson>> p9a = new LinkedHashMap<>();
        p9a.put("Пн", Arrays.asList(
                new Lesson("Русский язык", "302"),
                new Lesson("Математика", "304*/115"),
                new Lesson("Физкультура", "—"),
                new Lesson("Химия", "211/208"),
                new Lesson("Физика", "309"),
                new Lesson("История", "316"),
                new Lesson("Русская литература", "308")
        ));
        p9a.put("Вт", Arrays.asList(
                new Lesson("Ин. язык", "221/301"),
                new Lesson("Математика", "304*/115"),
                new Lesson("Белорусская литература", "308"),
                new Lesson("Белорусская литература", "315"),
                new Lesson("Обществоведение", "207"),
                new Lesson("Физкультура", "—")
        ));
        p9a.put("Ср", Arrays.asList(
                new Lesson("Русская литература", "302"),
                new Lesson("Русский язык", "302"),
                new Lesson("Математика", "304*/209"),
                new Lesson("Физика", "309"),
                new Lesson("Информатика", "319/310"),
                new Lesson("Биология", "206"),
                new Lesson("Ин. язык", "221")
        ));
        p9a.put("Чт", Arrays.asList(
                new Lesson("Физика", "309"),
                new Lesson("Ин. язык", "221/219"),
                new Lesson("Химия", "211/208"),
                new Lesson("Математика", "304*/209"),
                new Lesson("Трудовое обучение", "220/101"),
                new Lesson("Биология", "317/304*"),
                new Lesson("География", "110")
        ));
        p9a.put("Пт", Arrays.asList(
                new Lesson("Всемирная история", "317"),
                new Lesson("Физкультура", "—"),
                new Lesson("Ин. язык", "221/219"),
                new Lesson("География", "110"),
                new Lesson("Математика", "304*"),
                new Lesson("Белорусская литература", "225"),
                new Lesson("Искусство", "215")
        ));
        DATA.put("9А", p9a);

        Map<String, List<Lesson>> p9v = new LinkedHashMap<>();
        p9v.put("Пн", Arrays.asList(
                new Lesson("Физкультура", "103"),
                new Lesson("Математика", "309"),
                new Lesson("История", "112"),
                new Lesson("Русский язык", "315"),
                new Lesson("Русская литература", "315"),
                new Lesson("Ин. язык", "303/221"),
                new Lesson("Физика", "316")
        ));
        p9v.put("Вт", Arrays.asList(
                new Lesson("Физика", "215"),
                new Lesson("Математика", "219"),
                new Lesson("География", "114"),
                new Lesson("Белорусская литература", "115"),
                new Lesson("Белорусская литература", "115"),
                new Lesson("Ин. язык", "205/221")
        ));
        p9v.put("Ср", Arrays.asList(
                new Lesson("Трудовое обучение", "220/101"),
                new Lesson("Математика", "309"),
                new Lesson("Физкультура", "103"),
                new Lesson("Ин. язык", "205/221"),
                new Lesson("Физика", "219"),
                new Lesson("Химия", "211"),
                new Lesson("География", "110")
        ));
        p9v.put("Чт", Arrays.asList(
                new Lesson("Русская литература", "315"),
                new Lesson("Русский язык", "315"),
                new Lesson("Информатика", "319/310"),
                new Lesson("Математика", "309"),
                new Lesson("Биология", "115"),
                new Lesson("Всемирная история", "112"),
                new Lesson("Искусство", "307")
        ));
        p9v.put("Пт", Arrays.asList(
                new Lesson("Белорусская литература", "114"),
                new Lesson("История", "112"),
                new Lesson("Физкультура", "103"),
                new Lesson("Химия", "211"),
                new Lesson("Ин. язык", "205/221"),
                new Lesson("Математика", "309")
        ));
        DATA.put("9В", p9v);

        Map<String, List<Lesson>> p10b = new LinkedHashMap<>();
        p10b.put("Пн", Arrays.asList(
                new Lesson("Физика", "115"),
                new Lesson("Русский язык", "114"),
                new Lesson("Физкультура", "304"),
                new Lesson("Биология", "219"),
                new Lesson("Ин. язык", "221/303"),
                new Lesson("Черчение", "209"),
                new Lesson("Классный час", "109")
        ));
        p10b.put("Вт", Arrays.asList(
                new Lesson("Химия", "114"),
                new Lesson("История", "207"),
                new Lesson("Физкультура", "103"),
                new Lesson("Русский язык", "114"),
                new Lesson("Русская литература", "114"),
                new Lesson("Математика", "316")
        ));
        p10b.put("Ср", Arrays.asList(
                new Lesson("Ин. язык", "221/303"),
                new Lesson("Информатика", "310/319"),
                new Lesson("Физкультура", "103"),
                new Lesson("Белорусская литература", "—"),
                new Lesson("Белорусская литература", "307"),
                new Lesson("Математика", "—")
        ));
        p10b.put("Чт", Arrays.asList(
                new Lesson("Ин. язык", "221/303"),
                new Lesson("Математика", "316"),
                new Lesson("История", "220"),
                new Lesson("Физика", "316"),
                new Lesson("Биология", "207"),
                new Lesson("Допризывная подготовка", "209/208")
        ));
        p10b.put("Пт", Arrays.asList(
                new Lesson("Ин. язык", "221/222"),
                new Lesson("Химия", "—"),
                new Lesson("География", "110"),
                new Lesson("Белорусская литература", "307"),
                new Lesson("Русский язык", "307"),
                new Lesson("Математика", "316"),
                new Lesson("Физкультура", "103")
        ));
        DATA.put("10Б", p10b);

        Map<String, List<Lesson>> p11v = new LinkedHashMap<>();
        p11v.put("Пн", Arrays.asList(
                new Lesson("Биология", "208"),
                new Lesson("Русский / Ин. язык", "208/304*"),
                new Lesson("Химия", "211"),
                new Lesson("Русская литература", "114"),
                new Lesson("Математика", "115"),
                new Lesson("История", "207"),
                new Lesson("Белорусская литература", "114")
        ));
        p11v.put("Вт", Arrays.asList(
                new Lesson("Математика", "115"),
                new Lesson("Ин. язык", "220/208"),
                new Lesson("Физкультура", "—"),
                new Lesson("Физика", "313"),
                new Lesson("Биология", "220/208"),
                new Lesson("Астрономия", "—")
        ));
        p11v.put("Ср", Arrays.asList(
                new Lesson("Русский язык", "208/114"),
                new Lesson("Русская литература", "114"),
                new Lesson("Физика", "114"),
                new Lesson("Ин. язык", "208/304*"),
                new Lesson("Химия", "—"),
                new Lesson("Физкультура", "—"),
                new Lesson("Классный час", "225")
        ));
        p11v.put("Чт", Arrays.asList(
                new Lesson("Математика", "115"),
                new Lesson("Русский / Химия", "208/211"),
                new Lesson("География", "110"),
                new Lesson("Биология", "219/208"),
                new Lesson("Информатика", "319/310"),
                new Lesson("Час здоровья", "—")
        ));
        p11v.put("Пт", Arrays.asList(
                new Lesson("Математика", "219"),
                new Lesson("Биология / Ин. язык", "206/224"),
                new Lesson("Химия", "304*"),
                new Lesson("Белорусская литература", "115"),
                new Lesson("Белорусская литература", "115"),
                new Lesson("Допризывная подготовка", "303"),
                new Lesson("История", "—")
        ));
        DATA.put("11В", p11v);
    }

    private static int[][] bells(String day) {
        return "Чт".equals(day) ? BELLS_THU : BELLS_STD;
    }

    public static String[] timeHeader() {
        Calendar cal = Calendar.getInstance(TZ, new Locale("ru"));
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int m = cal.get(Calendar.MINUTE);
        String[] days = {"ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ"};
        String dayName = days[cal.get(Calendar.DAY_OF_WEEK) - 1];
        String date = String.format(Locale.US, "%02d.%02d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1);
        String time = String.format(Locale.US, "%02d:%02d", h, m);
        return new String[]{time, dayName + " · " + date};
    }

    private static String fmtLeft(double mins) {
        int m = (int) Math.ceil(mins);
        if (m < 0) m = 0;
        if (m < 60) return m + " мин";
        int h = m / 60;
        int rem = m % 60;
        return rem == 0 ? h + " ч" : h + " ч " + rem + " мин";
    }

    private static String fmtTime(int totalMin) {
        return String.format(Locale.US, "%02d:%02d", totalMin / 60, totalMin % 60);
    }

    public static List<ClassState> getStates() {
        Calendar cal = Calendar.getInstance(TZ, new Locale("ru"));
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int m = cal.get(Calendar.MINUTE);
        double nowMin = h * 60.0 + m;
        String today;
        switch (cal.get(Calendar.DAY_OF_WEEK)) {
            case Calendar.MONDAY: today = "Пн"; break;
            case Calendar.TUESDAY: today = "Вт"; break;
            case Calendar.WEDNESDAY: today = "Ср"; break;
            case Calendar.THURSDAY: today = "Чт"; break;
            case Calendar.FRIDAY: today = "Пт"; break;
            default: today = null;
        }

        List<ClassState> result = new ArrayList<>();

        for (Map.Entry<String, Map<String, List<Lesson>>> entry : DATA.entrySet()) {
            String cls = entry.getKey();

            if (today == null) {
                result.add(new ClassState(cls, "ВЫХОДНОЙ", "Уроков нет", "Пн · 1-й в 08:00", 0, false));
                continue;
            }

            List<Lesson> lessons = entry.getValue().get(today);
            if (lessons == null) lessons = new ArrayList<>();
            int[][] bells = bells(today);

            if (lessons.isEmpty()) {
                result.add(new ClassState(cls, "СВОБОДНО", "Уроков нет", "", 0, false));
                continue;
            }

            int first = bells[0][0];
            int lastEnd = bells[lessons.size() - 1][1];

            if (nowMin < first) {
                result.add(new ClassState(
                        cls, "ДО НАЧАЛА", lessons.get(0).subject,
                        "1-й в " + fmtTime(first) + " · через " + fmtLeft(first - nowMin),
                        0, false
                ));
                continue;
            }

            if (nowMin >= lastEnd) {
                result.add(new ClassState(
                        cls, "ПОСЛЕ УРОКОВ", "Уроки закончились",
                        lessons.size() + " уроков · до " + fmtTime(lastEnd),
                        100, false
                ));
                continue;
            }

            boolean found = false;
            for (int i = 0; i < lessons.size(); i++) {
                int s = bells[i][0];
                int e = bells[i][1];
                if (nowMin >= s && nowMin < e) {
                    Lesson l = lessons.get(i);
                    String room = "—".equals(l.room) ? "" : "каб. " + l.room;
                    String left = "ещё " + fmtLeft(e - nowMin);
                    String meta = room.isEmpty() ? left : room + " · " + left;
                    int prog = (int) (((nowMin - s) / (double) (e - s)) * 100);
                    if (prog < 0) prog = 0;
                    if (prog > 100) prog = 100;
                    result.add(new ClassState(cls, "СЕЙЧАС " + (i + 1) + "-Й", l.subject, meta, prog, true));
                    found = true;
                    break;
                }
            }
            if (found) continue;

            for (int i = 0; i < lessons.size() - 1; i++) {
                int end = bells[i][1];
                int nextStart = bells[i + 1][0];
                if (nowMin >= end && nowMin < nextStart) {
                    result.add(new ClassState(
                            cls, "ПЕРЕМЕНА", "После " + (i + 1) + "-го урока",
                            (i + 2) + "-й в " + fmtTime(nextStart) + " · до звонка " + fmtLeft(nextStart - nowMin),
                            0, false
                    ));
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