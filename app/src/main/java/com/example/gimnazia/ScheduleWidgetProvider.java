package com.example.gimnazia;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class ScheduleWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_TICK = "com.example.gimnazia.ACTION_TICK";
    public static final String ACTION_PREV = "com.example.gimnazia.ACTION_WIDGET_PREV";
    public static final String ACTION_NEXT = "com.example.gimnazia.ACTION_WIDGET_NEXT";
    public static final String ACTION_TODAY = "com.example.gimnazia.ACTION_WIDGET_TODAY";

    private static final String PREFS = "gimnazia_widget";
    private static final int REQ_TICK = 1001;
    private static final int REQ_NAV_BASE = 2000;
    private static final int REQ_OPEN_BASE = 4000;

    private static String cachedCardKey;
    private static Bitmap cachedCard;

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateAll(context);
        scheduleNext(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager,
                                          int appWidgetId, Bundle newOptions) {
        updateWidget(context, appWidgetManager, appWidgetId, newOptions);
        scheduleNext(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_PREV.equals(action) || ACTION_NEXT.equals(action)
                || ACTION_TODAY.equals(action)) {
            int widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                int offset = getDayOffset(context, widgetId);
                if (ACTION_TODAY.equals(action)) {
                    offset = 0;
                } else {
                    offset = shiftToSchoolDay(offset, ACTION_NEXT.equals(action) ? 1 : -1);
                }
                setDayOffset(context, widgetId, offset);
                AppWidgetManager manager = AppWidgetManager.getInstance(context);
                updateWidget(context, manager, widgetId,
                        manager.getAppWidgetOptions(widgetId));
                scheduleNext(context);
            }
            return;
        }
        super.onReceive(context, intent);
        if (ACTION_TICK.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)) {
            updateAll(context);
            scheduleNext(context);
        }
    }

    @Override
    public void onEnabled(Context context) {
        scheduleNext(context);
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tickIntent(context));
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        super.onDeleted(context, appWidgetIds);
        if (appWidgetIds == null) return;
        SharedPreferences.Editor editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit();
        for (int id : appWidgetIds) {
            editor.remove("day_" + id);
        }
        editor.apply();
    }

    private static PendingIntent tickIntent(Context context) {
        Intent i = new Intent(context, ScheduleWidgetProvider.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(
                context, REQ_TICK, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    public static void scheduleNext(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = tickIntent(context);
        long now = System.currentTimeMillis();
        long delay = 60_000L - (now % 60_000L) + 250L;
        am.setAndAllowWhileIdle(AlarmManager.RTC, now + delay, pi);
    }

    private static int getDayOffset(Context context, int widgetId) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("day_" + widgetId, 0);
    }

    private static void setDayOffset(Context context, int widgetId, int offset) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt("day_" + widgetId, offset).apply();
    }

    private static int shiftToSchoolDay(int offset, int direction) {
        Calendar base = ScheduleData.now();
        int next = offset + direction;
        for (int guard = 0; guard < 5; guard++) {
            Calendar probe = (Calendar) base.clone();
            probe.add(Calendar.DAY_OF_MONTH, next);
            if (ScheduleData.dayKeyFor(probe) != null) break;
            next += direction;
        }
        return Math.max(-365, Math.min(365, next));
    }

    private static PendingIntent navIntent(Context context, int widgetId, String action, int slot) {
        Intent i = new Intent(context, ScheduleWidgetProvider.class)
                .setAction(action)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        int requestCode = REQ_NAV_BASE + (widgetId * 4) + slot;
        return PendingIntent.getBroadcast(
                context, requestCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    public static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName component = new ComponentName(context, ScheduleWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(component);
        if (ids == null || ids.length == 0) return;

        for (int widgetId : ids) {
            updateWidget(context, manager, widgetId, manager.getAppWidgetOptions(widgetId));
        }
    }

    private static void updateWidget(Context context, AppWidgetManager manager, int widgetId,
                                     Bundle options) {
        int widthDp = optionDp(options, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        int heightDp = optionDp(options, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140);
        boolean compact = heightDp < 150;
        boolean showClock = widthDp >= 236;
        boolean tiny = widthDp < 205;

        List<String> visibleClasses = ScheduleData.getVisibleClasses(context);
        if (visibleClasses.size() == 1) {
            try {
                updateSingleWidget(context, manager, widgetId, widthDp, heightDp,
                        visibleClasses.get(0));
                return;
            } catch (Throwable ignored) {
            }
        }

        Calendar now = ScheduleData.now();
        int offset = getDayOffset(context, widgetId);
        Calendar viewCal = (Calendar) now.clone();
        viewCal.add(Calendar.DAY_OF_MONTH, offset);

        List<ScheduleData.ClassState> states = buildStates(context, viewCal, offset);
        String countdown = buildCountdown(now, offset);
        String dateLabel = buildDateLabel(viewCal, offset);

        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_schedule);
        rv.setImageViewBitmap(R.id.widget_card,
                getCardBitmap(context, widthDp, heightDp));

        rv.setTextViewText(R.id.tv_time, ScheduleData.timeHeader()[0]);
        rv.setTextViewText(R.id.tv_date, dateLabel);
        rv.setTextViewText(R.id.tv_countdown, countdown);
        rv.setViewVisibility(R.id.tv_time, showClock ? View.VISIBLE : View.GONE);
        boolean showCountdown = !tiny && countdown != null && !countdown.isEmpty();
        rv.setViewVisibility(R.id.tv_countdown, showCountdown ? View.VISIBLE : View.GONE);

        int primary = ThemeManager.textPrimary(context);
        int secondary = ThemeManager.textSecondary(context);
        int muted = ThemeManager.textMuted(context);
        int accent = ThemeManager.accent(context);

        rv.setTextColor(R.id.tv_time, primary);
        rv.setTextColor(R.id.tv_date, secondary);
        rv.setTextColor(R.id.tv_countdown, accent);
        rv.setTextColor(R.id.btn_prev, secondary);
        rv.setTextColor(R.id.btn_next, secondary);
        rv.setInt(R.id.widget_divider, "setBackgroundColor", ThemeManager.hairline(context));

        int[] cellIds = {R.id.cell_0, R.id.cell_1, R.id.cell_2, R.id.cell_3};
        int[] clsIds = {R.id.tv_class_0, R.id.tv_class_1, R.id.tv_class_2, R.id.tv_class_3};
        int[] stIds = {R.id.tv_status_0, R.id.tv_status_1, R.id.tv_status_2, R.id.tv_status_3};
        int[] subjIds = {R.id.tv_subj_0, R.id.tv_subj_1, R.id.tv_subj_2, R.id.tv_subj_3};
        int[] metaIds = {R.id.tv_meta_0, R.id.tv_meta_1, R.id.tv_meta_2, R.id.tv_meta_3};
        int[] pbIds = {R.id.pb_0, R.id.pb_1, R.id.pb_2, R.id.pb_3};

        int stateCount = states.size();
        boolean twoRows = stateCount > 2;
        rv.setViewVisibility(R.id.widget_row_top, View.VISIBLE);
        rv.setViewVisibility(R.id.widget_row_bottom,
                twoRows ? View.VISIBLE : View.GONE);

        float clsSize = stateCount == 1 ? 15f : (stateCount == 2 ? 14f : 12f);
        float statusSize = stateCount == 1 ? 12f : (stateCount == 2 ? 11f : 10f);
        float subjSize = stateCount == 1 ? 17f : (stateCount == 2 ? 15f : 12f);
        float metaSize = stateCount == 1 ? 12f : (stateCount == 2 ? 11f : 10f);

        for (int i = 0; i < clsIds.length; i++) {
            if (i >= stateCount) {
                rv.setViewVisibility(cellIds[i], View.GONE);
                continue;
            }
            rv.setViewVisibility(cellIds[i], View.VISIBLE);
            ScheduleData.ClassState st = states.get(i);
            rv.setTextViewText(clsIds[i], st.cls);
            rv.setTextViewText(stIds[i], st.status);
            rv.setTextViewText(subjIds[i], st.subject);
            rv.setTextViewText(metaIds[i], st.meta);
            rv.setTextViewTextSize(clsIds[i], TypedValue.COMPLEX_UNIT_SP, clsSize);
            rv.setTextViewTextSize(stIds[i], TypedValue.COMPLEX_UNIT_SP, statusSize);
            rv.setTextViewTextSize(subjIds[i], TypedValue.COMPLEX_UNIT_SP, subjSize);
            rv.setTextViewTextSize(metaIds[i], TypedValue.COMPLEX_UNIT_SP, metaSize);
            rv.setTextColor(clsIds[i], primary);
            rv.setTextColor(stIds[i], statusColor(st.status, accent, secondary, muted));
            rv.setTextColor(subjIds[i], primary);
            rv.setTextColor(metaIds[i], muted);
            rv.setViewVisibility(metaIds[i], compact ? View.GONE : View.VISIBLE);
            rv.setInt(pbIds[i], "setColorFilter", accent);
            if (!compact && st.showProgress) {
                rv.setViewVisibility(pbIds[i], View.VISIBLE);
                rv.setInt(pbIds[i], "setImageLevel", st.progress * 100);
            } else {
                rv.setViewVisibility(pbIds[i], View.GONE);
            }
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                context, REQ_OPEN_BASE + widgetId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        rv.setOnClickPendingIntent(R.id.widget_root, openPi);
        rv.setOnClickPendingIntent(R.id.btn_prev,
                navIntent(context, widgetId, ACTION_PREV, 0));
        rv.setOnClickPendingIntent(R.id.btn_next,
                navIntent(context, widgetId, ACTION_NEXT, 1));
        rv.setOnClickPendingIntent(R.id.tv_date,
                navIntent(context, widgetId, ACTION_TODAY, 2));

        manager.updateAppWidget(widgetId, rv);
    }

    private static final String[] FULL_DAYS = {
            "Воскресенье", "Понедельник", "Вторник", "Среда",
            "Четверг", "Пятница", "Суббота"
    };

    private static final class SingleState {
        final String label;
        final String subject;
        final String remaining;
        final String next;
        final int progress;
        final boolean showProgress;

        SingleState(String label, String subject, String remaining, String next,
                    int progress, boolean showProgress) {
            this.label = label;
            this.subject = subject;
            this.remaining = remaining;
            this.next = next;
            this.progress = progress;
            this.showProgress = showProgress;
        }
    }

    private static void updateSingleWidget(Context context, AppWidgetManager manager,
                                           int widgetId, int widthDp, int heightDp,
                                           String cls) {
        Calendar now = ScheduleData.now();
        SingleState state = buildSingleState(context, cls, now);

        RemoteViews rv = new RemoteViews(context.getPackageName(),
                R.layout.widget_schedule_single);
        rv.setImageViewBitmap(R.id.widget_card,
                getCardBitmap(context, widthDp, heightDp));

        int primary = ThemeManager.textPrimary(context);
        int secondary = ThemeManager.textSecondary(context);
        int accent = ThemeManager.accent(context);

        rv.setTextViewText(R.id.tv_day, FULL_DAYS[now.get(Calendar.DAY_OF_WEEK) - 1]);
        rv.setTextViewText(R.id.tv_date, String.format(Locale.US, "%02d.%02d",
                now.get(Calendar.DAY_OF_MONTH), now.get(Calendar.MONTH) + 1));
        rv.setTextViewText(R.id.tv_time, ScheduleData.timeHeader()[0]);
        rv.setTextViewText(R.id.tv_now_label, state.label);
        rv.setTextViewText(R.id.tv_now_subject, state.subject);
        rv.setTextViewText(R.id.tv_remaining, state.remaining);
        rv.setTextViewText(R.id.tv_next, state.next);

        rv.setTextColor(R.id.tv_day, primary);
        rv.setTextColor(R.id.tv_date, secondary);
        rv.setTextColor(R.id.tv_time, primary);
        rv.setTextColor(R.id.tv_now_label, accent);
        rv.setTextColor(R.id.tv_now_subject, primary);
        rv.setTextColor(R.id.tv_remaining, secondary);
        rv.setTextColor(R.id.tv_next, secondary);
        rv.setInt(R.id.widget_divider, "setBackgroundColor", ThemeManager.hairline(context));

        float subjectSize = widthDp < 205 ? 15f : 17f;
        rv.setTextViewTextSize(R.id.tv_now_subject, TypedValue.COMPLEX_UNIT_SP, subjectSize);

        boolean hasRemaining = state.remaining != null && !state.remaining.isEmpty();
        rv.setViewVisibility(R.id.tv_remaining, hasRemaining ? View.VISIBLE : View.GONE);
        if (state.showProgress) {
            rv.setViewVisibility(R.id.pb_single, View.VISIBLE);
            rv.setInt(R.id.pb_single, "setColorFilter", accent);
            rv.setInt(R.id.pb_single, "setImageLevel", state.progress * 100);
        } else {
            rv.setViewVisibility(R.id.pb_single, View.GONE);
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                context, REQ_OPEN_BASE + widgetId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        rv.setOnClickPendingIntent(R.id.widget_root, openPi);
        manager.updateAppWidget(widgetId, rv);
    }

    private static SingleState buildSingleState(Context context, String cls, Calendar now) {
        String day = ScheduleData.dayKeyFor(now);
        if (day == null) {
            return new SingleState("СЕГОДНЯ", "Выходной", "", "Уроков нет", 0, false);
        }
        List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(context, cls, day);
        int[][] bells = ScheduleData.bellsFor(day);
        int count = Math.min(lessons.size(), bells.length);
        if (count == 0) {
            return new SingleState("СЕГОДНЯ", "Уроков нет", "",
                    "На сегодня уроков больше нет", 0, false);
        }
        double nowMin = now.get(Calendar.HOUR_OF_DAY) * 60.0
                + now.get(Calendar.MINUTE)
                + now.get(Calendar.SECOND) / 60.0;
        int firstStart = bells[0][0];
        int lastEnd = bells[count - 1][1];

        if (nowMin < firstStart) {
            int left = Math.max(1, (int) Math.ceil(firstStart - nowMin));
            return new SingleState("СКОРО НАЧНЁТСЯ",
                    "Уроки начнутся в " + ScheduleData.fmtTime(firstStart),
                    remainingPhrase("До первого урока", left),
                    nextLine(lessons, bells, 0), 0, false);
        }

        for (int i = 0; i < count; i++) {
            int start = bells[i][0];
            int end = bells[i][1];
            if (nowMin >= start && nowMin < end) {
                int left = Math.max(1, (int) Math.ceil(end - nowMin));
                int progress = remainingProgress(nowMin, start, end);
                return new SingleState("СЕЙЧАС ИДЁТ", lessonLine(lessons.get(i)),
                        remainingPhrase("До конца урока", left),
                        nextLine(lessons, bells, i + 1), progress, true);
            }
        }

        for (int i = 0; i < count - 1; i++) {
            int breakStart = bells[i][1];
            int breakEnd = bells[i + 1][0];
            if (nowMin >= breakStart && nowMin < breakEnd) {
                int left = Math.max(1, (int) Math.ceil(breakEnd - nowMin));
                int progress = remainingProgress(nowMin, breakStart, breakEnd);
                return new SingleState("СЕЙЧАС", "Перемена",
                        remainingPhrase("До конца перемены", left),
                        nextLine(lessons, bells, i + 1), progress, true);
            }
        }

        if (nowMin >= lastEnd) {
            return new SingleState("СЕГОДНЯ", "Уроки закончились", "",
                    "На сегодня уроков больше нет", 0, false);
        }
        return new SingleState("СЕГОДНЯ", "Свободное время", "",
                "На сегодня уроков больше нет", 0, false);
    }

    private static String lessonLine(ScheduleData.Lesson lesson) {
        String subject = lesson.subject == null || lesson.subject.trim().isEmpty()
                ? "Урок" : lesson.subject.trim();
        String room = lesson.room == null ? "" : lesson.room.trim();
        if (room.isEmpty() || "—".equals(room)) {
            room = "кабинет не указан";
        } else {
            room = "кабинет " + room;
        }
        return subject + " · " + room;
    }

    private static String nextLine(List<ScheduleData.Lesson> lessons, int[][] bells,
                                   int index) {
        int count = Math.min(lessons.size(), bells.length);
        if (index < 0 || index >= count) {
            return "На сегодня уроков больше нет";
        }
        return "Следующий урок: " + lessonLine(lessons.get(index));
    }

    private static int remainingProgress(double nowMin, int start, int end) {
        if (end <= start) return 0;
        double fraction = (end - nowMin) / (double) (end - start);
        int value = (int) Math.round(fraction * 100.0);
        if (value < 0) value = 0;
        if (value > 100) value = 100;
        return value;
    }

    private static String remainingPhrase(String prefix, int minutes) {
        String verb = (minutes % 10 == 1 && minutes % 100 != 11) ? "осталась" : "осталось";
        return prefix + " " + verb + " " + minutes + " " + minutesWord(minutes);
    }

    private static String minutesWord(int minutes) {
        int mod100 = minutes % 100;
        int mod10 = minutes % 10;
        if (mod100 >= 11 && mod100 <= 14) return "минут";
        if (mod10 == 1) return "минута";
        if (mod10 >= 2 && mod10 <= 4) return "минуты";
        return "минут";
    }

    private static int optionDp(Bundle options, String key, int fallback) {
        if (options == null) return fallback;
        int value = options.getInt(key, 0);
        return value > 0 ? value : fallback;
    }

    private static List<ScheduleData.ClassState> buildStates(Context context, Calendar viewCal,
                                                              int offset) {
        List<ScheduleData.ClassState> result = new ArrayList<>();
        List<String> visibleClasses = ScheduleData.getVisibleClasses(context);
        if (offset == 0) {
            List<ScheduleData.ClassState> today = ScheduleData.getStates(context);
            for (String cls : visibleClasses) {
                ScheduleData.ClassState found = null;
                for (ScheduleData.ClassState state : today) {
                    if (state.cls.equals(cls)) {
                        found = state;
                        break;
                    }
                }
                if (found != null) {
                    result.add(found);
                }
            }
            return result;
        }

        String day = ScheduleData.dayKeyFor(viewCal);
        for (String cls : visibleClasses) {
            if (day == null) {
                result.add(new ScheduleData.ClassState(cls, "ВЫХОДНОЙ",
                        "Уроков нет", "", 0, false));
                continue;
            }
            List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(context, cls, day);
            int[][] bells = ScheduleData.bellsFor(day);
            int count = Math.min(lessons.size(), bells.length);
            if (count == 0) {
                result.add(new ScheduleData.ClassState(cls, "СВОБОДНО",
                        "Уроков нет", "", 0, false));
                continue;
            }
            String subject = lessons.get(0).subject;
            if (count > 1) {
                subject = subject + "…";
            }
            String status = count + " " + lessonWordUpper(count);
            String meta = ScheduleData.fmtTime(bells[0][0]) + "–"
                    + ScheduleData.fmtTime(bells[count - 1][1]);
            result.add(new ScheduleData.ClassState(cls, status, subject, meta, 0, false));
        }
        return result;
    }

    private static String lessonWordUpper(int count) {
        int mod100 = count % 100;
        int mod10 = count % 10;
        if (mod10 == 1 && mod100 != 11) return "УРОК";
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "УРОКА";
        return "УРОКОВ";
    }

    private static boolean isAccentStatus(String status) {
        if (status == null) return false;
        return status.startsWith("СЕЙЧАС")
                || "ДО НАЧАЛА".equals(status)
                || "ПЕРЕМЕНА".equals(status)
                || status.endsWith(" УРОК")
                || status.endsWith(" УРОКА")
                || status.endsWith(" УРОКОВ");
    }

    private static int statusColor(String status, int accent, int secondary, int muted) {
        if (isAccentStatus(status)) return accent;
        if ("ВЫХОДНОЙ".equals(status)) return muted;
        return secondary;
    }

    private static String buildDateLabel(Calendar viewCal, int offset) {
        if (offset == 0) {
            return "СЕГОДНЯ";
        }
        String[] shortDays = {"ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ"};
        int dow = viewCal.get(Calendar.DAY_OF_WEEK) - 1;
        String date = String.format(Locale.US, "%02d.%02d",
                viewCal.get(Calendar.DAY_OF_MONTH), viewCal.get(Calendar.MONTH) + 1);
        return shortDays[dow] + " " + date + " ↺";
    }

    private static String buildCountdown(Calendar now, int offset) {
        if (offset != 0) {
            return "";
        }
        String day = ScheduleData.dayKeyFor(now);
        if (day == null) {
            return "выходной";
        }
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int[][] bells = ScheduleData.bellsFor(day);
        int first = bells[0][0];
        int last = bells[bells.length - 1][1];
        if (nowMin < first) {
            return "до начала " + fmtLeft(first - nowMin);
        }
        for (int i = 0; i < bells.length; i++) {
            int start = bells[i][0];
            int end = bells[i][1];
            if (nowMin >= start && nowMin < end) {
                return "до звонка " + fmtLeft(end - nowMin);
            }
        }
        for (int i = 0; i < bells.length - 1; i++) {
            int end = bells[i][1];
            int nextStart = bells[i + 1][0];
            if (nowMin >= end && nowMin < nextStart) {
                return "до урока " + fmtLeft(nextStart - nowMin);
            }
        }
        if (nowMin >= last) {
            return "уроки закончились";
        }
        return "";
    }

    private static String fmtLeft(int mins) {
        if (mins < 0) mins = 0;
        if (mins < 60) return mins + " мин";
        int h = mins / 60;
        int m = mins % 60;
        return m == 0 ? h + " ч" : h + " ч " + m + " мин";
    }

    private static synchronized Bitmap getCardBitmap(Context context, int widthDp, int heightDp) {
        float density = context.getResources().getDisplayMetrics().density;
        float scale = Math.min(Math.max(density, 1f), 2f);
        float w = Math.max(120, widthDp) * scale;
        float h = Math.max(90, heightDp) * scale;
        long maxArea = 160_000L;
        if ((long) w * (long) h > maxArea) {
            float factor = (float) Math.sqrt(maxArea / (double) (w * h));
            scale *= factor;
            w *= factor;
            h *= factor;
        }
        int bw = Math.max(64, Math.round(w));
        int bh = Math.max(48, Math.round(h));
        int board = ThemeManager.board(context);
        int strokeColor = ThemeManager.hairlineStrong(context);
        String key = bw + "x" + bh + ":" + board + ":" + strokeColor;
        if (key.equals(cachedCardKey) && cachedCard != null && !cachedCard.isRecycled()) {
            return cachedCard;
        }

        Bitmap bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float radius = 22f * scale;
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(board);
        fill.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(new RectF(0f, 0f, bw, bh), radius, radius, fill);

        float stroke = Math.max(1f, scale);
        float inset = stroke / 2f;
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setColor(strokeColor);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(stroke);
        canvas.drawRoundRect(new RectF(inset, inset, bw - inset, bh - inset),
                radius, radius, border);

        cachedCardKey = key;
        cachedCard = bitmap;
        return bitmap;
    }
}
