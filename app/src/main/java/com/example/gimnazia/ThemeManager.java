package com.example.gimnazia;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONObject;

public final class ThemeManager {

    public static final String K_INK = "ink";
    public static final String K_BOARD = "board";
    public static final String K_SURFACE = "surface";
    public static final String K_TEXT_PRIMARY = "text_primary";
    public static final String K_TEXT_SECONDARY = "text_secondary";
    public static final String K_TEXT_MUTED = "text_muted";
    public static final String K_ACCENT = "accent";
    public static final String K_NEGATIVE = "negative";

    private static final int DEF_INK = 0xFF11100E;
    private static final int DEF_BOARD = 0xFF1B1916;
    private static final int DEF_SURFACE = 0xFF24211D;
    private static final int DEF_RAISED = 0xFF2F2B26;
    private static final int DEF_TEXT_PRIMARY = 0xFFF4F0E7;
    private static final int DEF_TEXT_SECONDARY = 0xFFC4BCAD;
    private static final int DEF_TEXT_MUTED = 0xFF9C9486;
    private static final int DEF_ACCENT = 0xFFFF6A35;
    private static final int DEF_NEGATIVE = 0xFFFF8080;

    private static final String PREFS = "gimnazia_theme";
    private static final String KEY = "tokens_v1";

    private static boolean loaded = false;
    private static int ink = DEF_INK;
    private static int board = DEF_BOARD;
    private static int surface = DEF_SURFACE;
    private static int raised = DEF_RAISED;
    private static int textPrimary = DEF_TEXT_PRIMARY;
    private static int textSecondary = DEF_TEXT_SECONDARY;
    private static int textMuted = DEF_TEXT_MUTED;
    private static int accent = DEF_ACCENT;
    private static int negative = DEF_NEGATIVE;

    private ThemeManager() {
    }

    public static synchronized void init(Context context) {
        if (loaded) {
            return;
        }
        loaded = true;
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "");
        if (!raw.isEmpty()) {
            try {
                applyParsed(new JSONObject(raw));
                return;
            } catch (Exception ignored) {
            }
        }
        applyParsed(new JSONObject());
    }

    public static synchronized void applyServerTokens(Context context, JSONObject tokens) {
        JSONObject safe = tokens == null ? new JSONObject() : tokens;
        applyParsed(safe);
        loaded = true;
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, safe.toString()).apply();
    }

    private static void applyParsed(JSONObject tokens) {
        if (isLegacyPalette(tokens)) {
            tokens = new JSONObject();
        }
        ink = optColor(tokens, K_INK, DEF_INK);
        board = optColor(tokens, K_BOARD, DEF_BOARD);
        surface = optColor(tokens, K_SURFACE, DEF_SURFACE);
        textPrimary = optColor(tokens, K_TEXT_PRIMARY, DEF_TEXT_PRIMARY);
        textSecondary = optColor(tokens, K_TEXT_SECONDARY, DEF_TEXT_SECONDARY);
        textMuted = optColor(tokens, K_TEXT_MUTED, DEF_TEXT_MUTED);
        accent = optColor(tokens, K_ACCENT, DEF_ACCENT);
        negative = optColor(tokens, K_NEGATIVE, DEF_NEGATIVE);
        if (tokens.has("raised")) {
            raised = optColor(tokens, "raised", DEF_RAISED);
        } else if (tokens.length() == 0) {
            raised = DEF_RAISED;
        } else {
            raised = blend(surface, textPrimary, 0.07f);
        }
    }

    private static boolean isLegacyPalette(JSONObject tokens) {
        return optColor(tokens, K_INK, 0) == 0xFF12110F
                && optColor(tokens, K_TEXT_PRIMARY, 0) == 0xFFF1EDE3;
    }

    private static int optColor(JSONObject obj, String key, int fallback) {
        Integer parsed = parseHex(obj.optString(key, ""));
        return parsed == null ? fallback : parsed;
    }

    public static Integer parseHex(String value) {
        if (value == null) {
            return null;
        }
        String s = value.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (!s.startsWith("#")) {
            s = "#" + s;
        }
        if (!s.matches("#[0-9a-fA-F]{6}")) {
            return null;
        }
        try {
            return 0xFF000000 | Integer.parseInt(s.substring(1), 16);
        } catch (Exception e) {
            return null;
        }
    }

    public static String toHex(int color) {
        return String.format("#%06X", 0xFFFFFF & color);
    }

    public static synchronized JSONObject currentTokens() {
        JSONObject obj = new JSONObject();
        try {
            obj.put(K_INK, toHex(ink));
            obj.put(K_BOARD, toHex(board));
            obj.put(K_SURFACE, toHex(surface));
            obj.put(K_TEXT_PRIMARY, toHex(textPrimary));
            obj.put(K_TEXT_SECONDARY, toHex(textSecondary));
            obj.put(K_TEXT_MUTED, toHex(textMuted));
            obj.put(K_ACCENT, toHex(accent));
            obj.put(K_NEGATIVE, toHex(negative));
        } catch (Exception ignored) {
        }
        return obj;
    }

    public static synchronized int ink(Context context) {
        init(context);
        return ink;
    }

    public static synchronized int board(Context context) {
        init(context);
        return board;
    }

    public static synchronized int surface(Context context) {
        init(context);
        return surface;
    }

    public static synchronized int raised(Context context) {
        init(context);
        return raised;
    }

    public static synchronized int textPrimary(Context context) {
        init(context);
        return textPrimary;
    }

    public static synchronized int textSecondary(Context context) {
        init(context);
        return textSecondary;
    }

    public static synchronized int textMuted(Context context) {
        init(context);
        return textMuted;
    }

    public static synchronized int accent(Context context) {
        init(context);
        return accent;
    }

    public static synchronized int negative(Context context) {
        init(context);
        return negative;
    }

    public static synchronized int hairline(Context context) {
        init(context);
        return withAlpha(textPrimary, 0x1A);
    }

    public static synchronized int hairlineStrong(Context context) {
        init(context);
        return withAlpha(textPrimary, 0x26);
    }

    public static synchronized int onAccent(Context context) {
        init(context);
        return contrast(accent);
    }

    public static synchronized int onPrimary(Context context) {
        init(context);
        return contrast(textPrimary);
    }

    private static int contrast(int background) {
        int r = Color.red(background);
        int g = Color.green(background);
        int b = Color.blue(background);
        double lum = 0.299 * r + 0.587 * g + 0.114 * b;
        return lum >= 105.0 ? 0xFF17160F : 0xFFF1EDE3;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int blend(int from, int to, float ratio) {
        float inv = 1f - ratio;
        int a = Math.round(Color.alpha(from) * inv + Color.alpha(to) * ratio);
        int r = Math.round(Color.red(from) * inv + Color.red(to) * ratio);
        int g = Math.round(Color.green(from) * inv + Color.green(to) * ratio);
        int b = Math.round(Color.blue(from) * inv + Color.blue(to) * ratio);
        return Color.argb(a, r, g, b);
    }

    private static float dp(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    public static GradientDrawable rounded(Context context, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(context, radiusDp));
        return d;
    }

    public static GradientDrawable roundedStroke(Context context, int color, float radiusDp,
                                                 int strokeColor, float strokeDp) {
        GradientDrawable d = rounded(context, color, radiusDp);
        d.setStroke(Math.max(1, Math.round(dp(context, strokeDp))), strokeColor);
        return d;
    }

    private static Drawable ripple(Drawable content, int color, Drawable mask) {
        return new RippleDrawable(ColorStateList.valueOf(color), content, mask);
    }

    public static Drawable boardBg(Context context) {
        return roundedStroke(context, board(context), 20f, hairlineStrong(context), 1f);
    }

    public static Drawable dialogBg(Context context) {
        return roundedStroke(context, surface(context), 24f, hairlineStrong(context), 1f);
    }

    public static Drawable rowBg(Context context, boolean current) {
        if (current) {
            return roundedStroke(context, raised(context), 16f, hairlineStrong(context), 1f);
        }
        return roundedStroke(context, surface(context), 16f, hairline(context), 1f);
    }

    public static Drawable rowForeground(Context context) {
        Drawable mask = rounded(context, 0xFFFFFFFF, 16f);
        return ripple(null, withAlpha(textPrimary(context), 0x1A), mask);
    }

    public static Drawable chipBg(Context context, boolean selected) {
        Drawable mask = rounded(context, 0xFFFFFFFF, 10f);
        if (selected) {
            Drawable content = roundedStroke(context, raised(context), 10f,
                    hairlineStrong(context), 1f);
            return ripple(content, withAlpha(accent(context), 0x26), mask);
        }
        Drawable content = roundedStroke(context, 0x00000000, 10f, hairline(context), 1f);
        return ripple(content, withAlpha(textPrimary(context), 0x1F), mask);
    }

    public static Drawable primaryButtonBg(Context context) {
        Drawable content = rounded(context, textPrimary(context), 12f);
        return ripple(content, withAlpha(ink(context), 0x33), null);
    }

    public static Drawable ghostButtonBg(Context context) {
        Drawable content = roundedStroke(context, 0x00000000, 12f, hairline(context), 1f);
        return ripple(content, withAlpha(textPrimary(context), 0x1F), null);
    }

    public static Drawable inputBg(Context context) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},
                roundedStroke(context, ink(context), 12f, accent(context), 1f));
        states.addState(new int[0],
                roundedStroke(context, ink(context), 12f, hairline(context), 1f));
        return states;
    }

    public static void applyTexts(View root) {
        if (root == null) {
            return;
        }
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            int current = tv.getCurrentTextColor();
            int mapped = mapTextColor(current);
            if (mapped != current) {
                tv.setTextColor(mapped);
            }
            int hint = tv.getCurrentHintTextColor();
            int mappedHint = mapTextColor(hint);
            if (mappedHint != hint) {
                tv.setHintTextColor(mappedHint);
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyTexts(group.getChildAt(i));
            }
        }
    }

    private static int mapTextColor(int color) {
        if (color == DEF_TEXT_PRIMARY) return textPrimary;
        if (color == DEF_TEXT_SECONDARY) return textSecondary;
        if (color == DEF_TEXT_MUTED) return textMuted;
        if (color == DEF_ACCENT) return accent;
        if (color == DEF_NEGATIVE) return negative;
        if (color == 0xFF17160F) return contrast(textPrimary);
        if (color == Color.BLACK) return textPrimary;
        if (color == Color.WHITE) return ink;
        return color;
    }
}
