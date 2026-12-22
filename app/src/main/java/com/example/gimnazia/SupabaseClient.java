package com.example.gimnazia;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class SupabaseClient {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Object LOCK = new Object();

    private static final String PREFS = "gimnazia_auth";
    private static final String K_ACCESS = "access_token";
    private static final String K_REFRESH = "refresh_token";
    private static final String K_EXPIRES = "expires_at";
    private static final String K_EMAIL = "email";
    private static final String K_ADMIN = "is_admin";

    private static String accessToken = "";
    private static String refreshToken = "";
    private static long expiresAt = 0L;
    private static String accountEmail = "";
    private static boolean adminRole = false;
    private static boolean restored = false;

    private SupabaseClient() {
    }

    public static final class SharedData {
        public final JSONObject schedule;
        public final String scheduleUpdatedAt;
        public final JSONObject theme;
        public final String themeUpdatedAt;

        SharedData(JSONObject schedule, String scheduleUpdatedAt,
                   JSONObject theme, String themeUpdatedAt) {
            this.schedule = schedule;
            this.scheduleUpdatedAt = scheduleUpdatedAt;
            this.theme = theme;
            this.themeUpdatedAt = themeUpdatedAt;
        }
    }

    public interface AuthCallback {
        void onSuccess(String email);

        void onError(String message);
    }

    public interface SharedCallback {
        void onSuccess(SharedData data);

        void onError();
    }

    public interface SaveCallback {
        void onSuccess(String updatedAt);

        void onError();
    }

    public interface PushConfigCallback {
        void onSuccess(JSONObject publicConfig, JSONObject serviceAccount);

        void onError(String message);
    }

    private static final class Response {
        int code;
        String body;
    }

    private static void restoreLocked(Context context) {
        if (restored) {
            return;
        }
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        accessToken = sp.getString(K_ACCESS, "");
        refreshToken = sp.getString(K_REFRESH, "");
        expiresAt = sp.getLong(K_EXPIRES, 0L);
        accountEmail = sp.getString(K_EMAIL, "");
        adminRole = sp.getBoolean(K_ADMIN, false);
        restored = true;
    }

    private static void saveSessionLocked(Context context, String access, String refresh,
                                          long expires, String email, boolean admin) {
        accessToken = access == null ? "" : access;
        refreshToken = refresh == null ? "" : refresh;
        expiresAt = expires;
        accountEmail = email == null ? "" : email;
        adminRole = admin;
        restored = true;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(K_ACCESS, accessToken)
                .putString(K_REFRESH, refreshToken)
                .putLong(K_EXPIRES, expiresAt)
                .putString(K_EMAIL, accountEmail)
                .putBoolean(K_ADMIN, adminRole)
                .apply();
    }

    private static void clearSessionLocked(Context context) {
        accessToken = "";
        refreshToken = "";
        expiresAt = 0L;
        accountEmail = "";
        adminRole = false;
        restored = true;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().clear().apply();
    }

    public static boolean isAdmin(Context context) {
        synchronized (LOCK) {
            restoreLocked(context);
            return adminRole && !accessToken.isEmpty();
        }
    }

    public static String adminEmail(Context context) {
        synchronized (LOCK) {
            restoreLocked(context);
            return accountEmail;
        }
    }

    public static void signIn(final Context context, final String login, final String password,
                              final AuthCallback callback) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String email = login == null ? "" : login.trim();
                    if (email.indexOf('@') < 0) {
                        email = email + SupabaseConfig.ADMIN_EMAIL_DOMAIN;
                    }
                    JSONObject body = new JSONObject();
                    body.put("email", email);
                    body.put("password", password == null ? "" : password);
                    Response r = request("POST",
                            SupabaseConfig.URL + "/auth/v1/token?grant_type=password",
                            null, body.toString(), false);
                    if (r.code != 200) {
                        postAuthError(callback, errorMessage(r.body, "Неверный логин или пароль"));
                        return;
                    }
                    JSONObject obj = new JSONObject(r.body);
                    String access = obj.optString("access_token", "");
                    String refresh = obj.optString("refresh_token", "");
                    long expires = parseExpires(obj);
                    JSONObject user = obj.optJSONObject("user");
                    String userEmail = user == null ? email : user.optString("email", email);
                    if (!hasAdminRole(user, access)) {
                        postAuthError(callback, "У этого аккаунта нет прав администратора");
                        return;
                    }
                    synchronized (LOCK) {
                        saveSessionLocked(app, access, refresh, expires, userEmail, true);
                    }
                    postAuthSuccess(callback, userEmail);
                } catch (Exception e) {
                    postAuthError(callback, "Нет соединения с сервером");
                }
            }
        }, "supabase-login").start();
    }

    public static void signOut(final Context context) {
        final Context app = context.getApplicationContext();
        final String token;
        synchronized (LOCK) {
            restoreLocked(app);
            token = accessToken;
            clearSessionLocked(app);
        }
        if (!token.isEmpty()) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        request("POST", SupabaseConfig.URL + "/auth/v1/logout",
                                token, "", true);
                    } catch (Exception ignored) {
                    }
                }
            }, "supabase-logout").start();
        }
    }

    public static void fetchShared(final Context context, final SharedCallback callback) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Response s = request("GET",
                            SupabaseConfig.URL + "/rest/v1/schedules?id=eq.1&select=data,updated_at",
                            null, null, false);
                    Response t = request("GET",
                            SupabaseConfig.URL + "/rest/v1/app_theme?id=eq.1&select=tokens,updated_at",
                            null, null, false);
                    if (!ok(s) || !ok(t)) {
                        throw new IOException("http");
                    }
                    JSONArray rows = new JSONArray(s.body);
                    JSONArray themes = new JSONArray(t.body);
                    if (rows.length() == 0 || themes.length() == 0) {
                        throw new IOException("empty");
                    }
                    JSONObject srow = rows.getJSONObject(0);
                    JSONObject trow = themes.getJSONObject(0);
                    JSONObject schedule = srow.optJSONObject("data");
                    JSONObject theme = trow.optJSONObject("tokens");
                    if (schedule == null) {
                        schedule = new JSONObject();
                    }
                    if (theme == null) {
                        theme = new JSONObject();
                    }
                    final SharedData data = new SharedData(
                            schedule,
                            srow.optString("updated_at", ""),
                            theme,
                            trow.optString("updated_at", ""));
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(data);
                        }
                    });
                } catch (Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError();
                        }
                    });
                }
            }
        }, "supabase-fetch").start();
    }

    public static void saveSchedule(Context context, JSONObject data, SaveCallback callback) {
        rpc(context, "save_schedule", "p_data", data, callback);
    }

    public static void saveTheme(Context context, JSONObject tokens, SaveCallback callback) {
        rpc(context, "save_theme", "p_tokens", tokens, callback);
    }

    public static void sendBroadcast(final Context context, final String title,
                                     final String body, final SaveCallback callback) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject params = new JSONObject();
                    params.put("p_title", title == null ? "" : title);
                    params.put("p_body", body == null ? "" : body);
                    Response r = rpcRequest(app, "send_broadcast", params);
                    if (!ok(r)) {
                        throw new IOException("http " + r.code);
                    }
                    JSONObject result = new JSONObject(r.body);
                    final String id = String.valueOf(result.optLong("id", 0L));
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(id);
                        }
                    });
                } catch (Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError();
                        }
                    });
                }
            }
        }, "supabase-send-broadcast").start();
    }

    public static void savePushConfig(final Context context, final JSONObject publicConfig,
                                      final JSONObject serviceAccount,
                                      final SaveCallback callback) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("p_public", publicConfig);
                    body.put("p_service", serviceAccount);
                    Response r = rpcRequest(app, "save_push_config", body);
                    if (!ok(r)) {
                        throw new IOException("http " + r.code);
                    }
                    final String updated = new JSONObject(r.body).optString("updated_at", "");
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(updated);
                        }
                    });
                } catch (Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError();
                        }
                    });
                }
            }
        }, "supabase-save-push").start();
    }

    public static void fetchPushConfig(final Context context,
                                       final PushConfigCallback callback) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Response publicResp = authedGet(app,
                            SupabaseConfig.URL + "/rest/v1/push_public_config"
                                    + "?id=eq.1&select=project_id,app_id,api_key,sender_id");
                    Response privateResp = authedGet(app,
                            SupabaseConfig.URL + "/rest/v1/push_private_config"
                                    + "?id=eq.1&select=service_account");
                    if (!ok(publicResp) || !ok(privateResp)) {
                        final String message = !ok(publicResp)
                                ? errorMessage(publicResp.body, "Не удалось загрузить настройки push")
                                : errorMessage(privateResp.body, "Не удалось загрузить настройки push");
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                callback.onError(message);
                            }
                        });
                        return;
                    }
                    JSONObject publicConfig = null;
                    JSONArray publicRows = new JSONArray(publicResp.body);
                    if (publicRows.length() > 0) {
                        JSONObject row = publicRows.getJSONObject(0);
                        publicConfig = new JSONObject();
                        publicConfig.put("project_id", row.optString("project_id", ""));
                        publicConfig.put("app_id", row.optString("app_id", ""));
                        publicConfig.put("api_key", row.optString("api_key", ""));
                        publicConfig.put("sender_id", row.optString("sender_id", ""));
                    }
                    JSONObject serviceAccount = null;
                    JSONArray privateRows = new JSONArray(privateResp.body);
                    if (privateRows.length() > 0) {
                        serviceAccount = privateRows.getJSONObject(0)
                                .optJSONObject("service_account");
                    }
                    final JSONObject finalPublic = publicConfig;
                    final JSONObject finalService = serviceAccount;
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(finalPublic, finalService);
                        }
                    });
                } catch (Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError("Не удалось загрузить настройки push");
                        }
                    });
                }
            }
        }, "supabase-fetch-push").start();
    }

    private static Response rpcRequest(Context app, String fn, JSONObject body)
            throws Exception {
        String token;
        synchronized (LOCK) {
            restoreLocked(app);
            ensureTokenLocked(app, false);
            token = accessToken;
        }
        Response r = request("POST",
                SupabaseConfig.URL + "/rest/v1/rpc/" + fn,
                token, body.toString(), true);
        if (r.code == 401) {
            synchronized (LOCK) {
                restoreLocked(app);
                ensureTokenLocked(app, true);
                token = accessToken;
            }
            r = request("POST",
                    SupabaseConfig.URL + "/rest/v1/rpc/" + fn,
                    token, body.toString(), true);
        }
        return r;
    }

    private static Response authedGet(Context app, String url) throws Exception {
        String token;
        synchronized (LOCK) {
            restoreLocked(app);
            ensureTokenLocked(app, false);
            token = accessToken;
        }
        Response r = request("GET", url, token, null, true);
        if (r.code == 401) {
            synchronized (LOCK) {
                restoreLocked(app);
                ensureTokenLocked(app, true);
                token = accessToken;
            }
            r = request("GET", url, token, null, true);
        }
        return r;
    }

    private static void rpc(final Context context, final String fn, final String param,
                            final JSONObject value, final SaveCallback callback) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put(param, value);
                    Response r = rpcRequest(app, fn, body);
                    if (!ok(r)) {
                        throw new IOException("http " + r.code);
                    }
                    String updated = "";
                    try {
                        updated = new JSONObject(r.body).optString("updated_at", "");
                    } catch (Exception ignored) {
                    }
                    final String result = updated;
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(result);
                        }
                    });
                } catch (Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError();
                        }
                    });
                }
            }
        }, "supabase-save").start();
    }

    private static void ensureTokenLocked(Context context, boolean force) throws Exception {
        restoreLocked(context);
        if (!force && !accessToken.isEmpty()
                && expiresAt > System.currentTimeMillis() + 60_000L) {
            return;
        }
        if (refreshToken.isEmpty()) {
            throw new IOException("no session");
        }
        JSONObject body = new JSONObject();
        body.put("refresh_token", refreshToken);
        Response r = request("POST",
                SupabaseConfig.URL + "/auth/v1/token?grant_type=refresh_token",
                null, body.toString(), false);
        if (r.code != 200) {
            clearSessionLocked(context);
            throw new IOException("session expired");
        }
        JSONObject obj = new JSONObject(r.body);
        String access = obj.optString("access_token", "");
        String refresh = obj.optString("refresh_token", refreshToken);
        JSONObject user = obj.optJSONObject("user");
        String email = user == null ? accountEmail : user.optString("email", accountEmail);
        boolean admin = hasAdminRole(user, access);
        if (!admin) {
            clearSessionLocked(context);
            throw new IOException("not admin");
        }
        saveSessionLocked(context, access, refresh, parseExpires(obj), email, true);
    }

    private static long parseExpires(JSONObject tokenResponse) {
        long expiresAtSec = tokenResponse.optLong("expires_at", 0L);
        if (expiresAtSec > 0L) {
            return expiresAtSec * 1000L;
        }
        return System.currentTimeMillis()
                + Math.max(60L, tokenResponse.optLong("expires_in", 3600L)) * 1000L;
    }

    private static boolean hasAdminRole(JSONObject user, String access) {
        if (user != null) {
            JSONObject meta = user.optJSONObject("app_metadata");
            if (meta != null && "admin".equals(meta.optString("role"))) {
                return true;
            }
        }
        if (access == null || access.isEmpty()) {
            return false;
        }
        try {
            String[] parts = access.split("\\.");
            if (parts.length < 2) {
                return false;
            }
            byte[] decoded = Base64.decode(parts[1],
                    Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            JSONObject claims = new JSONObject(new String(decoded, StandardCharsets.UTF_8));
            JSONObject meta = claims.optJSONObject("app_metadata");
            return meta != null && "admin".equals(meta.optString("role"));
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean ok(Response r) {
        return r.code >= 200 && r.code < 300;
    }

    private static String errorMessage(String body, String fallback) {
        try {
            JSONObject obj = new JSONObject(body);
            String message = obj.optString("error_description", "");
            if (message.isEmpty()) {
                message = obj.optString("msg", "");
            }
            if (message.isEmpty()) {
                message = obj.optString("message", "");
            }
            if (!message.isEmpty()) {
                return message;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static void postAuthSuccess(final AuthCallback callback, final String email) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                callback.onSuccess(email);
            }
        });
    }

    private static void postAuthError(final AuthCallback callback, final String message) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                callback.onError(message);
            }
        });
    }

    private static Response request(String method, String url, String token,
                                    String body, boolean withAuth) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod(method);
        conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY);
        conn.setRequestProperty("Accept", "application/json");
        if (withAuth && token != null && !token.isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + token);
        }
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(bytes.length);
            OutputStream out = conn.getOutputStream();
            try {
                out.write(bytes);
                out.flush();
            } finally {
                out.close();
            }
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 400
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
        conn.disconnect();
        Response r = new Response();
        r.code = code;
        r.body = text;
        return r;
    }
}
