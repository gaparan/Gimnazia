package com.example.gimnazia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

public class BroadcastService extends Service {

    public static final String CHANNEL_BROADCAST = "gimnazia_broadcast";
    public static final String CHANNEL_SERVICE = "gimnazia_service";

    private static final String PREFS = "gimnazia_broadcast";
    private static final String K_INIT = "initialized";
    private static final String K_LAST = "last_id";
    private static final int FG_ID = 7001;
    private static final long POLL_INTERVAL_SECONDS = 60L;
    private static final String REST_URL = "https://jjounweugjgncqngqcrw.supabase.co/rest/v1/broadcasts";

    private static final Object LOCK = new Object();
    private static boolean realtimeStarted = false;

    private SharedPreferences prefs;
    private ScheduledExecutorService scheduler;

    public static void start(Context context) {
        Intent intent = new Intent(context, BroadcastService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        NotificationChannel broadcast = new NotificationChannel(
                CHANNEL_BROADCAST, "Рассылка", NotificationManager.IMPORTANCE_HIGH);
        broadcast.setDescription("Сообщения от администрации");
        nm.createNotificationChannel(broadcast);

        NotificationChannel service = new NotificationChannel(
                CHANNEL_SERVICE, "Связь с сервером", NotificationManager.IMPORTANCE_LOW);
        service.setDescription("Постоянное уведомление о получении рассылок");
        service.setShowBadge(false);
        nm.createNotificationChannel(service);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        createChannels(this);
        scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "broadcast-poll");
                t.setDaemon(true);
                return t;
            }
        });
        scheduler.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                pollOnce();
            }
        }, 0L, POLL_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ensureForeground();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        BroadcastRealtimeClient.stop();
        synchronized (LOCK) {
            realtimeStarted = false;
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureForeground() {
        NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        createChannels(this);
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, piFlags);
        Notification notification = new Notification.Builder(this, CHANNEL_SERVICE)
                .setSmallIcon(R.drawable.ic_push_notification)
                .setContentTitle("Рассылки подключены")
                .setContentText("Уведомления от администрации")
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setPriority(Notification.PRIORITY_LOW)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(FG_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING);
        } else {
            startForeground(FG_ID, notification);
        }
    }

    private void ensureRealtimeStarted() {
        synchronized (LOCK) {
            if (realtimeStarted) {
                return;
            }
            realtimeStarted = true;
        }
        BroadcastRealtimeClient.start(new BroadcastRealtimeClient.Listener() {
            @Override
            public void onBroadcast(long id, String title, String body) {
                deliver(id, title, body);
            }

            @Override
            public void onConnected() {
                if (scheduler != null && !scheduler.isShutdown()) {
                    scheduler.execute(new Runnable() {
                        @Override
                        public void run() {
                            pollOnce();
                        }
                    });
                }
            }
        });
    }

    private void pollOnce() {
        try {
            boolean initialized = prefs.getBoolean(K_INIT, false);
            if (!initialized) {
                long maxId = fetchMaxId();
                synchronized (LOCK) {
                    if (!prefs.getBoolean(K_INIT, false)) {
                        prefs.edit()
                                .putBoolean(K_INIT, true)
                                .putLong(K_LAST, maxId)
                                .apply();
                    }
                }
                ensureRealtimeStarted();
                return;
            }
            long last = prefs.getLong(K_LAST, 0L);
            JSONArray rows = fetchNewer(last);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) {
                    continue;
                }
                deliver(row.optLong("id", 0L),
                        row.optString("title", "Расписание"),
                        row.optString("body", ""));
            }
            ensureRealtimeStarted();
        } catch (Exception ignored) {
        }
    }

    private long fetchMaxId() throws Exception {
        String url = REST_URL + "?select=id&order=id.desc&limit=1";
        JSONArray rows = getJsonArray(url);
        if (rows.length() == 0) {
            return 0L;
        }
        JSONObject row = rows.optJSONObject(0);
        return row == null ? 0L : row.optLong("id", 0L);
    }

    private JSONArray fetchNewer(long lastId) throws Exception {
        String url = REST_URL + "?select=id,title,body&id=gt." + lastId
                + "&order=id.asc&limit=50";
        return getJsonArray(url);
    }

    private JSONArray getJsonArray(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY);
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            String text = "";
            if (in != null) {
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int read;
                    while ((read = in.read(buf)) != -1) {
                        baos.write(buf, 0, read);
                    }
                    text = new String(baos.toByteArray(), StandardCharsets.UTF_8);
                } finally {
                    in.close();
                }
            }
            if (code < 200 || code >= 300) {
                throw new java.io.IOException("broadcast fetch " + code);
            }
            return new JSONArray(text);
        } finally {
            conn.disconnect();
        }
    }

    private void deliver(long id, String title, String body) {
        if (id <= 0L || body == null || body.trim().isEmpty()) {
            return;
        }
        synchronized (LOCK) {
            if (!prefs.getBoolean(K_INIT, false)) {
                return;
            }
            long last = prefs.getLong(K_LAST, 0L);
            if (id <= last) {
                return;
            }
            prefs.edit().putLong(K_LAST, id).apply();
            showNotification(id, title, body);
        }
    }

    private void showNotification(long id, String title, String body) {
        NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        createChannels(this);
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, (int) id, open, piFlags);
        String safeTitle = title == null || title.trim().isEmpty()
                ? "Расписание" : title.trim();
        String safeBody = body.trim();
        Notification notification = new Notification.Builder(this, CHANNEL_BROADCAST)
                .setSmallIcon(R.drawable.ic_push_notification)
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setStyle(new Notification.BigTextStyle().bigText(safeBody))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .build();
        int notificationId = 20000 + (int) (id % 100000L);
        nm.notify(notificationId, notification);
    }
}
