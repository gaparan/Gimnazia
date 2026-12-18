package com.example.gimnazia;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        TextView tv = new TextView(this);
        tv.setText("Расписание: 9А · 9В · 10Б · 11В\n\n"
                + "Добавьте виджет на главный экран:\n"
                + "удерживайте палец на рабочем столе → Виджеты → Gimnazia");
        tv.setTextSize(15f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(48, 96, 48, 48);
        setContentView(tv);

        ScheduleWidgetProvider.updateAll(this);
        ScheduleWidgetProvider.scheduleNext(this);
    }
}