package com.example.gimnazia;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ESchoolsClient {

    static final String BASE = "https://diary.e-schools.by";
    private static final String PREFS = "eschools_session";
    private static final String UA = "Mozilla/5.0 (Linux; Android 8.1.0; ONEPLUS A3000 Build/OPM1.171019.011) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    private static final String LANG = "ru-RU,ru;q=0.9,en;q=0.8";
    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 25000;

    static class ApiException extends Exception {
        final int status;

        ApiException(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    static class LoginException extends Exception {
        LoginException(String message) {
            super(message);
        }
    }

    static class SessionExpiredException extends Exception {
        SessionExpiredException() {
            super("Сессия истекла");
        }
    }

    private static class Cookie {
        String name;
        String value;
        String domain;
        boolean hostOnly;
    }

    private static class Response {
        int status;
        String body;
        String location;
        String url;
    }

    private final SharedPreferences prefs;
    private final Map<String, Cookie> cookies = new LinkedHashMap<>();
    private String authToken;
    private String refreshToken;
    private JSONObject me;

    ESchoolsClient(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        authToken = prefs.getString("auth_token", null);
        refreshToken = prefs.getString("refresh_token", null);
        String meRaw = prefs.getString("me", null);
        if (meRaw != null) {
            try {
                me = new JSONObject(meRaw);
            } catch (JSONException ignored) {
                me = null;
            }
        }
    }

    boolean hasSession() {
        return authToken != null && !authToken.isEmpty()
                && refreshToken != null && !refreshToken.isEmpty();
    }

    JSONObject cachedMe() {
        return me;
    }

    String sessionToken() {
        return authToken;
    }

    void clearSession() {
        authToken = null;
        refreshToken = null;
        me = null;
        prefs.edit().clear().apply();
    }

    // ---------------------------------------------------------------------
    // Authentication
    // ---------------------------------------------------------------------

    JSONObject login(String username, String password) throws IOException, LoginException {
        cookies.clear();

        Response page = followGet(BASE + "/api/v1/admin/auth/login/student", htmlHeaders(null), 10);
        if (page.status != 200 || page.body == null || page.body.indexOf("<form") < 0) {
            throw new LoginException("Не удалось открыть страницу входа. Попробуйте ещё раз.");
        }

        Matcher formMatcher = Pattern.compile("<form\\b[^>]*>", Pattern.CASE_INSENSITIVE).matcher(page.body);
        if (!formMatcher.find()) {
            throw new LoginException("Не удалось найти форму входа.");
        }
        String action = attr(formMatcher.group(), "action");
        if (action == null || action.isEmpty()) {
            action = page.url;
        } else {
            action = resolve(page.url, unescapeHtml(action));
        }

        Map<String, String> fields = new LinkedHashMap<>();
        Matcher inputMatcher = Pattern.compile("<input\\b[^>]*>", Pattern.CASE_INSENSITIVE).matcher(page.body);
        while (inputMatcher.find()) {
            String tag = inputMatcher.group();
            String name = attr(tag, "name");
            if (name == null || name.isEmpty()) {
                continue;
            }
            String type = attr(tag, "type");
            if (type != null) {
                String lower = type.toLowerCase(Locale.US);
                if (lower.equals("submit") || lower.equals("button") || lower.equals("image")
                        || lower.equals("reset") || lower.equals("checkbox") || lower.equals("radio")
                        || lower.equals("file")) {
                    continue;
                }
            }
            String value = attr(tag, "value");
            fields.put(name, value == null ? "" : unescapeHtml(value));
        }
        if (!fields.containsKey("__RequestVerificationToken")) {
            throw new LoginException("Страница входа изменилась. Попробуйте ещё раз.");
        }
        fields.put("Input.Username", username);
        fields.put("Input.Password", password);

        Map<String, String> postHeaders = htmlHeaders(page.url);
        postHeaders.put("Origin", "https://oauth.rios.unibel.by");
        Response post = send("POST", action, postHeaders, formEncode(fields),
                "application/x-www-form-urlencoded");
        if (!isRedirect(post.status) || post.location == null) {
            throw new LoginException("Неверный логин или пароль.");
        }

        Response authPage = followGet(resolve(post.url, post.location), htmlHeaders(post.url), 10);
        if (authPage.status != 200) {
            throw new LoginException("Не удалось войти. Попробуйте ещё раз.");
        }
        String metaUrl = extractMetaRefresh(authPage.body, authPage.url);
        if (metaUrl == null) {
            throw new LoginException("Сервер не подтвердил вход. Попробуйте ещё раз.");
        }

        Response callback = send("GET", metaUrl, htmlHeaders(authPage.url), null, null);
        String dataUuid = null;
        for (int i = 0; i < 8 && dataUuid == null; i++) {
            if (callback.location != null) {
                dataUuid = queryParam(callback.location, "data");
            }
            if (dataUuid == null && callback.url != null) {
                dataUuid = queryParam(callback.url, "data");
            }
            if (dataUuid == null && isRedirect(callback.status) && callback.location != null) {
                callback = send("GET", resolve(callback.url, callback.location),
                        htmlHeaders(callback.url), null, null);
            } else {
                break;
            }
        }
        if (dataUuid == null || dataUuid.isEmpty()) {
            throw new LoginException("Не удалось завершить вход. Попробуйте ещё раз.");
        }

        Response dataResp = send("GET", BASE + "/api/v1/admin/auth/data_for_login/" + urlEncode(dataUuid),
                apiHeaders(false), null, null);
        if (dataResp.status >= 400) {
            throw new LoginException("Не удалось получить данные для входа.");
        }
        JSONObject data;
        try {
            data = new JSONObject(dataResp.body);
        } catch (JSONException e) {
            throw new LoginException("Сервер вернул неожиданный ответ.");
        }
        String profileId = text(data, "profile_id");
        JSONArray schools = data.optJSONArray("schools");
        if (profileId.isEmpty() || schools == null || schools.length() == 0) {
            throw new LoginException("В личном кабинете не найдена школа.");
        }
        JSONObject school = schools.optJSONObject(0);
        String schoolId = text(school, "id");
        if (schoolId.isEmpty()) {
            schoolId = text(school, "org_id");
        }
        if (schoolId.isEmpty()) {
            throw new LoginException("В личном кабинете не найдена школа.");
        }

        String rawToken = profileId + ":" + schoolId + ":student";
        String encoded = Base64.encodeToString(rawToken.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        Response loginResp = send("GET", BASE + "/api/v1/auth/login?token=" + urlEncode(encoded),
                apiHeaders(false), null, null);
        if (loginResp.status >= 400) {
            throw new LoginException("Не удалось войти. Попробуйте ещё раз.");
        }
        JSONObject loginJson;
        try {
            loginJson = new JSONObject(loginResp.body);
        } catch (JSONException e) {
            throw new LoginException("Сервер вернул неожиданный ответ.");
        }
        String newAuth = text(loginJson, "auth_token");
        String newRefresh = text(loginJson, "refresh_token");
        if (newAuth.isEmpty() || newRefresh.isEmpty()) {
            throw new LoginException("Не удалось получить токены сессии.");
        }
        authToken = newAuth;
        refreshToken = newRefresh;

        Response meResp = send("GET", BASE + "/api/v1/admin/auth/me", apiHeaders(true), null, null);
        if (meResp.status >= 400) {
            throw new LoginException("Не удалось получить профиль.");
        }
        try {
            me = new JSONObject(meResp.body);
        } catch (JSONException e) {
            throw new LoginException("Сервер вернул неожиданный профиль.");
        }
        saveSession();
        return me;
    }

    JSONObject getMe() throws IOException, ApiException, SessionExpiredException {
        if (me != null) {
            return me;
        }
        Response r = apiSend("GET", "/api/v1/admin/auth/me", null);
        try {
            me = new JSONObject(r.body);
        } catch (JSONException e) {
            throw new ApiException(0, "Некорректный ответ профиля");
        }
        saveSession();
        return me;
    }

    JSONArray getWeeks() throws IOException, ApiException, SessionExpiredException {
        Response r = apiSend("GET", "/api/v1/education/diary/time_activities/week_activities", null);
        return parseArray(r.body);
    }

    JSONArray getTimetableWhole(String classUuid)
            throws IOException, ApiException, SessionExpiredException {
        String path = "/api/v1/education/diary/schools/" + schoolId()
                + "/classes/" + classUuid + "/timetables/whole";
        return parseArray(apiSend("GET", path, null).body);
    }

    JSONArray getPremises() throws IOException, ApiException, SessionExpiredException {
        String path = "/api/v1/institution/schools/" + schoolId() + "/premises";
        return parseArray(apiSend("GET", path, null).body);
    }

    JSONObject getClasses(String from, String to)
            throws IOException, ApiException, SessionExpiredException {
        JSONObject body = new JSONObject();
        try {
            body.put("from", from);
            body.put("to", to);
        } catch (JSONException e) {
            throw new ApiException(0, "Ошибка формирования запроса");
        }
        Response r = apiSend("POST", "/api/v1/education/diary/schools/" + schoolId()
                + "/students/" + profileId() + "/classes", body.toString());
        try {
            return new JSONObject(r.body);
        } catch (JSONException e) {
            throw new ApiException(0, "Некорректный ответ сервера");
        }
    }

    JSONArray getLessons(String classUuid, String weekUuid)
            throws IOException, ApiException, SessionExpiredException {
        String path = "/api/v1/education/diary/schools/" + schoolId()
                + "/classes/" + classUuid + "/students/" + profileId()
                + "/lessons?week_activity_uuid=" + urlEncode(weekUuid);
        return parseArray(apiSend("GET", path, null).body);
    }

    JSONObject getFinalWhole(String classUuid)
            throws IOException, ApiException, SessionExpiredException {
        String path = "/api/v1/education/diary/schools/" + schoolId()
                + "/classes/" + classUuid + "/students/" + profileId() + "/final/whole";
        try {
            return new JSONObject(apiSend("GET", path, null).body);
        } catch (JSONException e) {
            throw new ApiException(0, "Некорректный ответ сервера");
        }
    }

    JSONArray getSubjects(String classUuid)
            throws IOException, ApiException, SessionExpiredException {
        String path = "/api/v1/education/diary/schools/" + schoolId()
                + "/classes/" + classUuid + "/students/" + profileId() + "/educational_subjects";
        return parseArray(apiSend("GET", path, null).body);
    }

    private JSONArray parseArray(String body) throws ApiException {
        try {
            return new JSONArray(body);
        } catch (JSONException e) {
            throw new ApiException(0, "Некорректный ответ сервера");
        }
    }

    private String schoolId() throws ApiException {
        return requireMe("school_id");
    }

    private String profileId() throws ApiException {
        return requireMe("profile_id");
    }

    private String requireMe(String key) throws ApiException {
        if (me == null) {
            throw new ApiException(0, "Нет данных профиля");
        }
        String value = text(me, key);
        if (value.isEmpty()) {
            throw new ApiException(0, "Нет данных профиля");
        }
        return value;
    }

    private void saveSession() {
        prefs.edit()
                .putString("auth_token", authToken)
                .putString("refresh_token", refreshToken)
                .putString("me", me == null ? null : me.toString())
                .apply();
    }

    // ---------------------------------------------------------------------
    // HTTP
    // ---------------------------------------------------------------------

    private Response apiSend(String method, String path, String jsonBody)
            throws IOException, ApiException, SessionExpiredException {
        if (!hasSession()) {
            throw new SessionExpiredException();
        }
        String url = BASE + path;
        for (int attempt = 0; attempt < 2; attempt++) {
            Response r = send(method, url, apiHeaders(true),
                    jsonBody, jsonBody == null ? null : "application/json; charset=utf-8");
            if (r.status == 401) {
                if (attempt == 0) {
                    refreshInternal();
                    continue;
                }
                throw new SessionExpiredException();
            }
            if (r.status >= 400) {
                throw new ApiException(r.status, "HTTP " + r.status);
            }
            return r;
        }
        throw new SessionExpiredException();
    }

    private void refreshInternal()
            throws IOException, ApiException, SessionExpiredException {
        if (refreshToken == null || refreshToken.isEmpty()) {
            throw new SessionExpiredException();
        }
        Response r = send("PUT", BASE + "/api/v1/auth/refresh", apiHeaders(true),
                refreshToken, "text/plain; charset=utf-8");
        if (r.status == 400 || r.status == 401 || r.status == 403) {
            throw new SessionExpiredException();
        }
        if (r.status >= 400) {
            throw new ApiException(r.status, "HTTP " + r.status);
        }
        try {
            JSONObject obj = new JSONObject(r.body);
            String newAuth = text(obj, "auth_token");
            String newRefresh = text(obj, "refresh_token");
            if (newAuth.isEmpty() || newRefresh.isEmpty()) {
                throw new SessionExpiredException();
            }
            authToken = newAuth;
            refreshToken = newRefresh;
            prefs.edit()
                    .putString("auth_token", authToken)
                    .putString("refresh_token", refreshToken)
                    .apply();
        } catch (JSONException e) {
            throw new SessionExpiredException();
        }
    }

    private Response followGet(String startUrl, Map<String, String> headers, int maxHops)
            throws IOException {
        String current = startUrl;
        Response r = send("GET", current, headers, null, null);
        for (int i = 0; i < maxHops && isRedirect(r.status) && r.location != null; i++) {
            current = resolve(r.url, r.location);
            r = send("GET", current, headers, null, null);
        }
        return r;
    }

    private Response send(String method, String urlString, Map<String, String> headers,
                          String body, String contentType) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(CONNECT_TIMEOUT);
        conn.setReadTimeout(READ_TIMEOUT);
        conn.setRequestMethod(method);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Accept-Language", LANG);
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                conn.setRequestProperty(entry.getKey(), entry.getValue());
            }
        }
        String cookieHeader = cookieHeaderFor(urlString);
        if (!cookieHeader.isEmpty()) {
            conn.setRequestProperty("Cookie", cookieHeader);
        }
        if (contentType != null) {
            conn.setRequestProperty("Content-Type", contentType);
        }
        if (body != null) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(bytes.length);
            OutputStream os = conn.getOutputStream();
            try {
                os.write(bytes);
            } finally {
                os.close();
            }
        }

        int status = conn.getResponseCode();
        saveCookies(urlString, conn);

        Response r = new Response();
        r.status = status;
        r.url = urlString;
        r.location = conn.getHeaderField("Location");
        InputStream is = status >= 400 ? conn.getErrorStream() : null;
        if (is == null) {
            try {
                is = conn.getInputStream();
            } catch (IOException e) {
                is = conn.getErrorStream();
            }
        }
        r.body = is == null ? "" : readAll(is);
        conn.disconnect();
        return r;
    }

    private static String readAll(InputStream is) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            is.close();
        }
    }

    private void saveCookies(String urlString, HttpURLConnection conn) {
        String host;
        try {
            host = new URL(urlString).getHost().toLowerCase(Locale.US);
        } catch (MalformedURLException e) {
            return;
        }
        Map<String, java.util.List<String>> fields = conn.getHeaderFields();
        if (fields == null) {
            return;
        }
        for (Map.Entry<String, java.util.List<String>> entry : fields.entrySet()) {
            String key = entry.getKey();
            if (key == null || !key.equalsIgnoreCase("Set-Cookie") || entry.getValue() == null) {
                continue;
            }
            for (String header : entry.getValue()) {
                if (header == null) {
                    continue;
                }
                String[] parts = header.split(";");
                if (parts.length == 0) {
                    continue;
                }
                int eq = parts[0].indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String name = parts[0].substring(0, eq).trim();
                String value = parts[0].substring(eq + 1).trim();
                if (name.isEmpty()) {
                    continue;
                }
                String domain = null;
                boolean hostOnly = true;
                for (int i = 1; i < parts.length; i++) {
                    String part = parts[i].trim();
                    int deq = part.indexOf('=');
                    if (deq > 0 && part.substring(0, deq).trim().equalsIgnoreCase("domain")) {
                        domain = part.substring(deq + 1).trim().toLowerCase(Locale.US);
                        if (domain.startsWith(".")) {
                            domain = domain.substring(1);
                        }
                        hostOnly = false;
                        break;
                    }
                }
                if (domain == null || domain.isEmpty()) {
                    domain = host;
                    hostOnly = true;
                }
                String jarKey = domain + "|" + name;
                if (value.isEmpty()) {
                    cookies.remove(jarKey);
                    continue;
                }
                Cookie cookie = new Cookie();
                cookie.name = name;
                cookie.value = value;
                cookie.domain = domain;
                cookie.hostOnly = hostOnly;
                cookies.put(jarKey, cookie);
            }
        }
    }

    private String cookieHeaderFor(String urlString) {
        String host;
        try {
            host = new URL(urlString).getHost().toLowerCase(Locale.US);
        } catch (MalformedURLException e) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Cookie cookie : cookies.values()) {
            boolean matches = cookie.hostOnly
                    ? host.equals(cookie.domain)
                    : (host.equals(cookie.domain) || host.endsWith("." + cookie.domain));
            if (!matches) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(cookie.name).append('=').append(cookie.value);
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------------
    // Request helpers
    // ---------------------------------------------------------------------

    private Map<String, String> apiHeaders(boolean withAuth) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json, text/plain, */*");
        h.put("Referer", BASE + "/");
        h.put("Origin", BASE);
        if (withAuth && authToken != null) {
            h.put("Authorization", authToken);
        }
        return h;
    }

    private Map<String, String> htmlHeaders(String referer) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        if (referer != null && !referer.isEmpty()) {
            h.put("Referer", referer);
        }
        return h;
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private static String resolve(String base, String location) {
        try {
            return new URL(new URL(base), location).toString();
        } catch (MalformedURLException e) {
            return location;
        }
    }

    private static String extractMetaRefresh(String html, String baseUrl) {
        if (html == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        while (matcher.find()) {
            String tag = matcher.group();
            String equiv = attr(tag, "http-equiv");
            if (equiv == null || !equiv.equalsIgnoreCase("refresh")) {
                continue;
            }
            String content = attr(tag, "content");
            if (content == null) {
                continue;
            }
            Matcher urlMatcher = Pattern.compile("url\\s*=\\s*(.+)$", Pattern.CASE_INSENSITIVE)
                    .matcher(content.trim());
            if (!urlMatcher.find()) {
                continue;
            }
            String target = urlMatcher.group(1).trim();
            if (target.length() >= 2) {
                char first = target.charAt(0);
                char last = target.charAt(target.length() - 1);
                if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                    target = target.substring(1, target.length() - 1);
                }
            }
            target = unescapeHtml(target);
            if (!target.isEmpty()) {
                return resolve(baseUrl, target);
            }
        }
        return null;
    }

    private static String attr(String tag, String name) {
        Pattern pattern = Pattern.compile("(?:^|\\s)" + Pattern.quote(name)
                + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(tag);
        if (!matcher.find()) {
            return null;
        }
        if (matcher.group(1) != null) {
            return matcher.group(1);
        }
        if (matcher.group(2) != null) {
            return matcher.group(2);
        }
        return matcher.group(3);
    }

    private static String queryParam(String url, String name) {
        if (url == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("[?&]" + Pattern.quote(name) + "=([^&#]*)").matcher(url);
        if (!matcher.find()) {
            return null;
        }
        try {
            return URLDecoder.decode(matcher.group(1), "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return matcher.group(1);
        }
    }

    private static String formEncode(Map<String, String> fields) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(urlEncode(entry.getKey())).append('=').append(urlEncode(entry.getValue()));
        }
        return sb.toString();
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return value == null ? "" : value;
        }
    }

    private static String unescapeHtml(String value) {
        return value.replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">");
    }

    private static String text(JSONObject o, String key) {
        if (o == null) {
            return "";
        }
        Object v = o.opt(key);
        if (v == null || v == JSONObject.NULL) {
            return "";
        }
        return String.valueOf(v).trim();
    }
}
