package com.example.gimnazia;

import android.app.Application;

public class GimnaziaApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeManager.init(this);
        BroadcastService.createChannels(this);
        DiarySyncNotifier.createChannel(this);
        DiarySyncScheduler.schedule(this);
    }
}
