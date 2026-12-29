package com.example.gimnazia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class DiarySyncNotifier {

    static final String CHANNEL_ID = "gimnazia_diary";
    private static final int NOTIFICATION_ID = 41001;

    private DiarySyncNotifier() {
    }

    static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26 || context == null) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Дневник", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Новые оценки и изменения домашнего задания");
        manager.createNotificationChannel(channel);
    }

    static void process(Context context, List<ESchoolsScheduleRepository.Day> days) {
        if (context == null || days == null || days.isEmpty()) {
            return;
        }
        JSONObject previousState = DiaryCache.loadSyncState(context);
        boolean baseline = previousState == null;
        JSONObject nextState = new JSONObject();
        List<String> marks = new ArrayList<>();
        List<String> homeworks = new ArrayList<>();

        for (ESchoolsScheduleRepository.Day day : days) {
            if (day == null || day.lessons == null) {
                continue;
            }
            for (ESchoolsScheduleRepository.Lesson lesson : day.lessons) {
                String key = day.dateKey + "|" + lesson.number;
                JSONObject previous = previousState == null ? null : previousState.optJSONObject(key);
                JSONObject current = new JSONObject();
                try {
                    current.put("m", safe(lesson.mark));
                    current.put("k", safe(lesson.markKind));
                    current.put("h", safe(lesson.homework));
                    current.put("s", safe(lesson.subject));
                    nextState.put(key, current);
                } catch (Exception ignored) {
                }
                if (baseline) {
                    continue;
                }
                String oldMark = previous == null ? "" : previous.optString("m", "");
                String oldKind = previous == null ? "" : previous.optString("k", "");
                String oldHomework = previous == null ? "" : previous.optString("h", "");
                String newMark = safe(lesson.mark);
                String newHomework = safe(lesson.homework);
                if (!newMark.isEmpty() && !newMark.equals(oldMark)) {
                    String label = label(day.dateKey, lesson.subject);
                    String updated = markText(newMark, lesson.markKind);
                    if (oldMark.isEmpty()) {
                        marks.add(label + " — " + updated);
                    } else {
                        marks.add(label + ": " + markText(oldMark, oldKind) + " → " + updated);
                    }
                }
                if (!newHomework.isEmpty() && !newHomework.equals(oldHomework)) {
                    homeworks.add(label(day.dateKey, lesson.subject) + ": " + newHomework);
                }
            }
        }

        DiaryCache.saveSyncState(context, nextState);
        if (baseline || (marks.isEmpty() && homeworks.isEmpty())) {
            return;
        }
        show(context, marks, homeworks);
    }

    private static void show(Context context, List<String> marks, List<String> homeworks) {
        createChannel(context);
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        String title;
        if (!marks.isEmpty() && !homeworks.isEmpty()) {
            title = "Оценки и ДЗ из дневника";
        } else if (!marks.isEmpty()) {
            title = marks.size() == 1 ? "Новая оценка" : "Новые оценки";
        } else {
            title = "Изменилось домашнее задание";
        }
        List<String> lines = new ArrayList<>();
        for (String mark : marks) {
            lines.add("Оценка: " + mark);
        }
        for (String homework : homeworks) {
            lines.add("ДЗ: " + homework);
        }
        int shown = Math.min(lines.size(), 10);
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                body.append('\n');
            }
            body.append(lines.get(i));
        }
        if (lines.size() > shown) {
            body.append('\n').append("и ещё ").append(lines.size() - shown);
        }
        String text = body.toString();
        if (text.length() > 4000) {
            text = text.substring(0, 4000) + "…";
        }
        String summary = lines.isEmpty() ? "В дневнике есть изменения" : lines.get(0);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getActivity(context, NOTIFICATION_ID, open, flags);

        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_push_notification)
                .setContentTitle(title)
                .setContentText(summary)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_DEFAULT)
                .setCategory(Notification.CATEGORY_EVENT)
                .build();
        manager.notify(NOTIFICATION_ID, notification);
    }

    private static String markText(String mark, String kind) {
        if ("ABSENT".equalsIgnoreCase(kind)) {
            return "Пропуск";
        }
        return mark;
    }

    private static String label(String dateKey, String subject) {
        String date = dateKey == null ? "" : dateKey;
        if (date.length() == 10) {
            date = date.substring(8, 10) + "." + date.substring(5, 7);
        }
        String name = subject == null || subject.trim().isEmpty() ? "Урок" : subject.trim();
        return date.isEmpty() ? name : date + " " + name;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
