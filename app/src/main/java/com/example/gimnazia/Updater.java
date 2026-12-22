package com.example.gimnazia;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class Updater {

    public static final String MANIFEST_URL =
            "https://raw.githubusercontent.com/gaparan/Gimnazia/main/version.json";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Updater() {
    }

    public static final class UpdateInfo {
        public final int versionCode;
        public final String versionName;
        public final String apkUrl;
        public final String notes;

        UpdateInfo(int versionCode, String versionName, String apkUrl, String notes) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.apkUrl = apkUrl;
            this.notes = notes;
        }
    }

    public interface CheckCallback {
        void onUpdateAvailable(UpdateInfo info);

        void onUpToDate(String versionName);

        void onError();
    }

    public interface DownloadCallback {
        void onProgress(int percent);

        void onDone(File file);

        void onError();
    }

    public static void check(final String manifestUrl, final int currentVersionCode,
                             final CheckCallback callback) {
        if (manifestUrl == null || !manifestUrl.startsWith("https://")) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String body = readUrl(manifestUrl);
                    JSONObject obj = new JSONObject(body);
                    final UpdateInfo info = new UpdateInfo(
                            obj.optInt("versionCode", 0),
                            obj.optString("versionName", ""),
                            obj.optString("apkUrl", ""),
                            obj.optString("notes", ""));
                    final boolean available = info.versionCode > currentVersionCode
                            && info.apkUrl.startsWith("https://");
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (available) {
                                callback.onUpdateAvailable(info);
                            } else {
                                callback.onUpToDate(info.versionName);
                            }
                        }
                    });
                } catch (Exception ignored) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError();
                        }
                    });
                }
            }
        }, "update-check").start();
    }

    public static void download(final String apkUrl, final File dest,
                                final DownloadCallback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                InputStream in = null;
                FileOutputStream out = null;
                boolean ok = false;
                try {
                    conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.setInstanceFollowRedirects(true);
                    conn.connect();
                    if (conn.getResponseCode() / 100 != 2) {
                        throw new IOException("http " + conn.getResponseCode());
                    }
                    long total = conn.getContentLengthLong();
                    File parent = dest.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    if (dest.exists()) {
                        dest.delete();
                    }
                    in = conn.getInputStream();
                    out = new FileOutputStream(dest);
                    byte[] buffer = new byte[16384];
                    long done = 0;
                    int lastPercent = -1;
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        done += read;
                        if (total > 0) {
                            final int percent = (int) Math.min(100L, done * 100L / total);
                            if (percent != lastPercent) {
                                lastPercent = percent;
                                MAIN.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        callback.onProgress(percent);
                                    }
                                });
                            }
                        }
                    }
                    out.flush();
                    ok = dest.length() > 0 && (total <= 0 || done == total);
                } catch (Exception ignored) {
                    ok = false;
                } finally {
                    if (out != null) {
                        try {
                            out.close();
                        } catch (Exception ignored) {
                        }
                    }
                    if (in != null) {
                        try {
                            in.close();
                        } catch (Exception ignored) {
                        }
                    }
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
                if (ok) {
                    final File file = dest;
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onDone(file);
                        }
                    });
                } else {
                    if (dest.exists()) {
                        dest.delete();
                    }
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError();
                        }
                    });
                }
            }
        }, "update-download").start();
    }

    private static String readUrl(String urlStr) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Accept", "application/json");
        try {
            conn.connect();
            if (conn.getResponseCode() / 100 != 2) {
                throw new IOException("http " + conn.getResponseCode());
            }
            InputStream in = conn.getInputStream();
            try {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    baos.write(buffer, 0, read);
                }
                return new String(baos.toByteArray(), StandardCharsets.UTF_8);
            } finally {
                in.close();
            }
        } finally {
            conn.disconnect();
        }
    }
}
