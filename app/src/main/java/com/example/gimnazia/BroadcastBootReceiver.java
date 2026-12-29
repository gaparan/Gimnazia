package com.example.gimnazia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BroadcastBootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        try {
            BroadcastService.start(context);
            DiarySyncScheduler.schedule(context);
        } catch (Exception ignored) {
        }
    }
}
