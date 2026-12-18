package com.example.gimnazia;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

public class ScheduleWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_TICK = "com.example.gimnazia.ACTION_TICK";
    private static final int REQ_TICK = 1001;
    private static final int REQ_OPEN = 1002;

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateAll(context);
        scheduleNext(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_TICK.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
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
        long next = System.currentTimeMillis() + 60_000L;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC, next, pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC, next, pi);
        }
    }

    public static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName component = new ComponentName(context, ScheduleWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(component);
        if (ids == null || ids.length == 0) return;

        String[] header = ScheduleData.timeHeader();
        List<ScheduleData.ClassState> states = ScheduleData.getStates();

        int[] clsIds = {R.id.tv_class_0, R.id.tv_class_1, R.id.tv_class_2, R.id.tv_class_3};
        int[] stIds = {R.id.tv_status_0, R.id.tv_status_1, R.id.tv_status_2, R.id.tv_status_3};
        int[] subjIds = {R.id.tv_subj_0, R.id.tv_subj_1, R.id.tv_subj_2, R.id.tv_subj_3};
        int[] metaIds = {R.id.tv_meta_0, R.id.tv_meta_1, R.id.tv_meta_2, R.id.tv_meta_3};
        int[] pbIds = {R.id.pb_0, R.id.pb_1, R.id.pb_2, R.id.pb_3};

        for (int widgetId : ids) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_schedule);
            rv.setTextViewText(R.id.tv_time, header[0]);
            rv.setTextViewText(R.id.tv_date, header[1]);

            for (int i = 0; i < states.size() && i < 4; i++) {
                ScheduleData.ClassState st = states.get(i);
                rv.setTextViewText(clsIds[i], st.cls);
                rv.setTextViewText(stIds[i], st.status);
                rv.setTextViewText(subjIds[i], st.subject);
                rv.setTextViewText(metaIds[i], st.meta);

                if (st.showProgress) {
                    rv.setViewVisibility(pbIds[i], View.VISIBLE);
                    rv.setProgressBar(pbIds[i], 100, st.progress, false);
                } else {
                    rv.setViewVisibility(pbIds[i], View.GONE);
                }
            }

            Intent openIntent = new Intent(context, MainActivity.class);
            PendingIntent openPi = PendingIntent.getActivity(
                    context, REQ_OPEN, openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            rv.setOnClickPendingIntent(R.id.widget_root, openPi);

            manager.updateAppWidget(widgetId, rv);
        }
    }
}