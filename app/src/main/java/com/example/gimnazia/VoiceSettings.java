package com.example.gimnazia;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

final class VoiceSettings {

    static final String DEFAULT_COLLAPSE = "сверни";
    static final String DEFAULT_CLOSE = "закрой";
    private static final String PREFS = "gimnazia_voice";
    private static final String KEY_COLLAPSE = "command";
    private static final String KEY_CLOSE = "command_close";
    private static final int MAX_LENGTH = 32;

    private VoiceSettings() {
    }

    static String getCollapseCommand(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String command = normalize(prefs.getString(KEY_COLLAPSE, DEFAULT_COLLAPSE));
        return command.isEmpty() ? DEFAULT_COLLAPSE : command;
    }

    static String getCloseCommand(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String command = normalize(prefs.getString(KEY_CLOSE, DEFAULT_CLOSE));
        return command.isEmpty() ? DEFAULT_CLOSE : command;
    }

    static String setCollapseCommand(Context context, String raw) {
        return setCommand(context, KEY_COLLAPSE, raw, DEFAULT_COLLAPSE);
    }

    static String setCloseCommand(Context context, String raw) {
        return setCommand(context, KEY_CLOSE, raw, DEFAULT_CLOSE);
    }

    private static String setCommand(Context context, String key, String raw,
                                     String defaultValue) {
        String command = normalize(raw);
        if (command.length() > MAX_LENGTH) {
            command = command.substring(0, MAX_LENGTH).trim();
        }
        if (command.isEmpty()) {
            command = defaultValue;
        }
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(key, command).apply();
        return command;
    }

    static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String lower = input.toLowerCase(Locale.ROOT).replace('ё', 'е');
        StringBuilder out = new StringBuilder();
        boolean lastSpace = true;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                out.append(c);
                lastSpace = false;
            } else if (!lastSpace) {
                out.append(' ');
                lastSpace = true;
            }
        }
        int length = out.length();
        if (length > 0 && out.charAt(length - 1) == ' ') {
            out.setLength(length - 1);
        }
        return out.toString();
    }

    static boolean matches(String spoken, String command) {
        String text = normalize(spoken);
        String target = normalize(command);
        if (text.isEmpty() || target.isEmpty()) {
            return false;
        }
        return (" " + text + " ").contains(" " + target + " ");
    }

    static int maxLength() {
        return MAX_LENGTH;
    }
}
