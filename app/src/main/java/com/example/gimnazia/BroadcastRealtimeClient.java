package com.example.gimnazia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public final class BroadcastRealtimeClient {

    public interface Listener {
        void onBroadcast(long id, String title, String body);

        void onConnected();
    }

    private static final String HOST = "jjounweugjgncqngqcrw.supabase.co";
    private static final int PORT = 443;
    private static final String KEY = SupabaseConfig.PUBLISHABLE_KEY;
    private static final String TABLE = "broadcasts";
    private static final Object LOCK = new Object();

    private static int generation = 0;
    private static boolean running = false;
    private static volatile Listener listener;
    private static volatile Socket currentSocket;

    private BroadcastRealtimeClient() {
    }

    public static void start(Listener newListener) {
        synchronized (LOCK) {
            listener = newListener;
            if (running) {
                return;
            }
            running = true;
            final int gen = ++generation;
            Thread thread = new Thread(new Runnable() {
                @Override
                public void run() {
                    runLoop(gen);
                }
            }, "supabase-broadcast-realtime");
            thread.start();
        }
    }

    public static void stop() {
        Socket socket;
        synchronized (LOCK) {
            running = false;
            listener = null;
            generation++;
            socket = currentSocket;
            currentSocket = null;
        }
        closeQuietly(socket);
    }

    private static boolean alive(int gen) {
        synchronized (LOCK) {
            return running && generation == gen;
        }
    }

    private static void runLoop(int gen) {
        long backoff = 2000L;
        while (alive(gen)) {
            Socket socket = null;
            Timer heartbeat = null;
            try {
                socket = openSocket();
                synchronized (LOCK) {
                    if (!alive(gen)) {
                        closeQuietly(socket);
                        break;
                    }
                    currentSocket = socket;
                }
                InputStream in = socket.getInputStream();
                final OutputStream out = socket.getOutputStream();
                final Object writeLock = new Object();
                final AtomicInteger refs = new AtomicInteger(2);
                webSocketHandshake(in, out);
                sendText(out, writeLock,
                        joinMessage("realtime:public:" + TABLE, TABLE, "1", "1"));
                final Socket socketRef = socket;
                heartbeat = new Timer("supabase-broadcast-ping", true);
                heartbeat.schedule(new TimerTask() {
                    @Override
                    public void run() {
                        try {
                            sendText(out, writeLock, heartbeatMessage(
                                    String.valueOf(refs.incrementAndGet())));
                        } catch (Exception e) {
                            closeQuietly(socketRef);
                        }
                    }
                }, 20000L, 20000L);

                backoff = 2000L;
                boolean joined = false;
                while (alive(gen)) {
                    String message = readTextFrame(in, out, writeLock);
                    if (message == null) {
                        continue;
                    }
                    if (isJoinReplyOk(message)) {
                        if (!joined) {
                            joined = true;
                            notifyConnected(gen);
                        }
                        continue;
                    }
                    if (isInsertEvent(message)) {
                        notifyInsert(gen, message);
                    } else if (isChannelClosed(message)) {
                        throw new java.io.IOException("broadcast channel closed");
                    }
                }
            } catch (Exception e) {
                if (!alive(gen)) {
                    break;
                }
                sleepQuietly(backoff);
                backoff = Math.min(30000L, backoff * 2L);
            } finally {
                if (heartbeat != null) {
                    heartbeat.cancel();
                    heartbeat.purge();
                }
                closeQuietly(socket);
                synchronized (LOCK) {
                    if (currentSocket == socket) {
                        currentSocket = null;
                    }
                }
            }
        }
        synchronized (LOCK) {
            if (generation == gen) {
                running = false;
            }
        }
    }

    private static void notifyConnected(int gen) {
        final Listener l;
        synchronized (LOCK) {
            if (!running || generation != gen) {
                return;
            }
            l = listener;
        }
        if (l != null) {
            l.onConnected();
        }
    }

    private static void notifyInsert(int gen, String message) {
        try {
            JSONObject obj = new JSONObject(message);
            JSONObject payload = obj.optJSONObject("payload");
            if (payload == null) {
                return;
            }
            JSONObject data = payload.optJSONObject("data");
            JSONObject record = null;
            if (data != null && TABLE.equals(data.optString("table", ""))) {
                String type = data.optString("type", "");
                if (!"INSERT".equals(type) && !type.isEmpty()) {
                    return;
                }
                record = data.optJSONObject("record");
            }
            if (record == null) {
                record = payload.optJSONObject("record");
            }
            if (record == null) {
                return;
            }
            long id = record.optLong("id", 0L);
            String title = record.optString("title", "Расписание");
            String body = record.optString("body", "");
            if (body.isEmpty()) {
                return;
            }
            final Listener l;
            synchronized (LOCK) {
                if (!running || generation != gen) {
                    return;
                }
                l = listener;
            }
            if (l != null) {
                l.onBroadcast(id, title, body);
            }
        } catch (Exception ignored) {
        }
    }

    private static boolean isJoinReplyOk(String message) {
        try {
            JSONObject obj = new JSONObject(message);
            if (!"phx_reply".equals(obj.optString("event"))) {
                return false;
            }
            JSONObject payload = obj.optJSONObject("payload");
            if (payload == null || !"ok".equals(payload.optString("status", ""))) {
                return false;
            }
            JSONObject response = payload.optJSONObject("response");
            return response != null && response.optJSONArray("postgres_changes") != null;
        } catch (Exception ignored) {
        }
        return false;
    }

    private static boolean isInsertEvent(String message) {
        try {
            JSONObject obj = new JSONObject(message);
            if ("postgres_changes".equals(obj.optString("event"))) {
                return true;
            }
            JSONObject payload = obj.optJSONObject("payload");
            if (payload == null) {
                return false;
            }
            JSONObject data = payload.optJSONObject("data");
            return data != null && TABLE.equals(data.optString("table", ""));
        } catch (Exception ignored) {
        }
        return false;
    }

    private static boolean isChannelClosed(String message) {
        try {
            JSONObject obj = new JSONObject(message);
            String event = obj.optString("event", "");
            if ("phx_error".equals(event) || "phx_close".equals(event)) {
                return true;
            }
            if ("phx_reply".equals(event)) {
                JSONObject payload = obj.optJSONObject("payload");
                return payload != null && !"ok".equals(payload.optString("status", ""));
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static String joinMessage(String topic, String table, String joinRef,
                                      String ref) throws Exception {
        JSONObject change = new JSONObject();
        change.put("event", "INSERT");
        change.put("schema", "public");
        change.put("table", table);
        JSONArray changes = new JSONArray();
        changes.put(change);
        JSONObject config = new JSONObject();
        config.put("postgres_changes", changes);
        JSONObject payload = new JSONObject();
        payload.put("config", config);
        JSONObject msg = new JSONObject();
        msg.put("topic", topic);
        msg.put("event", "phx_join");
        msg.put("payload", payload);
        msg.put("ref", ref);
        msg.put("join_ref", joinRef);
        return msg.toString();
    }

    private static String heartbeatMessage(String ref) throws Exception {
        JSONObject payload = new JSONObject();
        JSONObject msg = new JSONObject();
        msg.put("topic", "phoenix");
        msg.put("event", "heartbeat");
        msg.put("payload", payload);
        msg.put("ref", ref);
        return msg.toString();
    }

    private static SSLSocket openSocket() throws Exception {
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, null, new SecureRandom());
        SSLSocketFactory factory = context.getSocketFactory();
        SSLSocket socket = (SSLSocket) factory.createSocket();
        socket.connect(new InetSocketAddress(HOST, PORT), 15000);
        SSLParameters params = socket.getSSLParameters();
        params.setServerNames(java.util.Collections.singletonList(new SNIHostName(HOST)));
        socket.setSSLParameters(params);
        socket.setSoTimeout(0);
        socket.startHandshake();
        return socket;
    }

    private static void webSocketHandshake(InputStream in, OutputStream out)
            throws Exception {
        byte[] nonce = new byte[16];
        new SecureRandom().nextBytes(nonce);
        String key = Base64.getEncoder().encodeToString(nonce);
        String path = "/realtime/v1/websocket?apikey=" + KEY + "&vsn=1.0.0";
        String request = "GET " + path + " HTTP/1.1\r\n"
                + "Host: " + HOST + "\r\n"
                + "Upgrade: websocket\r\n"
                + "Connection: Upgrade\r\n"
                + "Sec-WebSocket-Key: " + key + "\r\n"
                + "Sec-WebSocket-Version: 13\r\n\r\n";
        out.write(request.getBytes(StandardCharsets.US_ASCII));
        out.flush();
        ByteArrayOutputStream headers = new ByteArrayOutputStream();
        int matched = 0;
        while (matched < 4) {
            int b = in.read();
            if (b < 0) {
                throw new java.io.IOException("http eof");
            }
            headers.write(b);
            if ((matched == 0 || matched == 2) && b == '\r') {
                matched++;
            } else if ((matched == 1 || matched == 3) && b == '\n') {
                matched++;
            } else {
                matched = (b == '\r') ? 1 : 0;
            }
            if (headers.size() > 16384) {
                throw new java.io.IOException("headers too large");
            }
        }
        String response = new String(headers.toByteArray(), StandardCharsets.ISO_8859_1);
        if (!response.startsWith("HTTP/1.1 101")) {
            throw new java.io.IOException("websocket upgrade failed");
        }
    }

    private static void sendText(OutputStream out, Object writeLock, String text)
            throws Exception {
        sendFrame(out, writeLock, 0x1, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendFrame(OutputStream out, Object writeLock, int opcode,
                                  byte[] payload) throws Exception {
        synchronized (writeLock) {
            out.write(0x80 | (opcode & 0x0F));
            int length = payload.length;
            if (length < 126) {
                out.write(0x80 | length);
            } else if (length <= 65535) {
                out.write(0x80 | 126);
                out.write((length >>> 8) & 0xFF);
                out.write(length & 0xFF);
            } else {
                out.write(0x80 | 127);
                long l = length;
                for (int i = 7; i >= 0; i--) {
                    out.write((int) ((l >>> (8 * i)) & 0xFF));
                }
            }
            byte[] mask = new byte[4];
            new SecureRandom().nextBytes(mask);
            out.write(mask);
            byte[] masked = new byte[length];
            for (int i = 0; i < length; i++) {
                masked[i] = (byte) (payload[i] ^ mask[i & 3]);
            }
            out.write(masked);
            out.flush();
        }
    }

    private static String readTextFrame(InputStream in, OutputStream out,
                                        Object writeLock) throws Exception {
        ByteArrayOutputStream fragments = null;
        while (true) {
            int b1 = in.read();
            if (b1 < 0) {
                throw new java.io.EOFException("ws eof");
            }
            int b2 = readByte(in);
            int opcode = b1 & 0x0F;
            boolean fin = (b1 & 0x80) != 0;
            boolean masked = (b2 & 0x80) != 0;
            long length = b2 & 0x7F;
            if (length == 126) {
                length = ((long) readByte(in) << 8) | readByte(in);
            } else if (length == 127) {
                length = 0;
                for (int i = 0; i < 8; i++) {
                    length = (length << 8) | readByte(in);
                }
            }
            if (length < 0 || length > 2_000_000L) {
                throw new java.io.IOException("bad frame length");
            }
            byte[] mask = null;
            if (masked) {
                mask = new byte[4];
                readFully(in, mask);
            }
            byte[] payload = new byte[(int) length];
            readFully(in, payload);
            if (masked) {
                for (int i = 0; i < payload.length; i++) {
                    payload[i] = (byte) (payload[i] ^ mask[i & 3]);
                }
            }
            if (opcode == 0x8) {
                throw new java.io.EOFException("ws close");
            }
            if (opcode == 0x9) {
                sendFrame(out, writeLock, 0xA, payload);
                continue;
            }
            if (opcode == 0xA) {
                continue;
            }
            if (opcode == 0x1) {
                if (fin) {
                    return new String(payload, StandardCharsets.UTF_8);
                }
                fragments = new ByteArrayOutputStream();
                fragments.write(payload);
            } else if (opcode == 0x0 && fragments != null) {
                fragments.write(payload);
                if (fin) {
                    return new String(fragments.toByteArray(), StandardCharsets.UTF_8);
                }
            }
        }
    }

    private static int readByte(InputStream in) throws Exception {
        int b = in.read();
        if (b < 0) {
            throw new java.io.EOFException("ws eof");
        }
        return b;
    }

    private static void readFully(InputStream in, byte[] buf) throws Exception {
        int offset = 0;
        while (offset < buf.length) {
            int read = in.read(buf, offset, buf.length - offset);
            if (read < 0) {
                throw new java.io.EOFException("ws eof");
            }
            offset += read;
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }
}
