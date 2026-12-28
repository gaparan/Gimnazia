package com.example.gimnazia;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

public class FloatingCalculatorView extends LinearLayout {

    public interface SecretListener {
        void onSecretGdz();
    }

    private final TextView expressionView;
    private final TextView resultView;

    private String display = "0";
    private String expression = "";
    private double accumulator = 0;
    private String pendingOp = "";
    private boolean startNew = true;
    private boolean justEvaluated = false;
    private boolean error = false;
    private SecretListener secretListener;

    public FloatingCalculatorView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setBackgroundColor(0x00000000);
        setPadding(dp(6), dp(4), dp(6), dp(4));

        LinearLayout displayBox = new LinearLayout(context);
        displayBox.setOrientation(VERTICAL);
        displayBox.setPadding(dp(10), dp(4), dp(10), dp(4));

        expressionView = new TextView(context);
        expressionView.setGravity(Gravity.END);
        expressionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        expressionView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        expressionView.setIncludeFontPadding(false);
        expressionView.setSingleLine(true);
        expressionView.setEllipsize(TextUtils.TruncateAt.END);
        expressionView.setTextColor(ThemeManager.textMuted(context));
        displayBox.addView(expressionView, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        resultView = new TextView(context);
        resultView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        resultView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        resultView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        resultView.setIncludeFontPadding(false);
        resultView.setSingleLine(true);
        resultView.setEllipsize(TextUtils.TruncateAt.END);
        resultView.setTextColor(ThemeManager.textPrimary(context));
        displayBox.addView(resultView, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f));

        addView(displayBox, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(92)));

        LinearLayout keypad = new LinearLayout(context);
        keypad.setOrientation(VERTICAL);
        keypad.setPadding(0, dp(2), 0, 0);

        String[][] rows = {
                {"C", "⌫", "%", "÷"},
                {"7", "8", "9", "×"},
                {"4", "5", "6", "−"},
                {"1", "2", "3", "+"},
                {"±", "0", ".", "="}
        };

        int primary = ThemeManager.textPrimary(context);
        int secondary = ThemeManager.textSecondary(context);
        int accent = ThemeManager.accent(context);
        int onAccent = ThemeManager.onAccent(context);
        int raised = ThemeManager.raised(context);
        int surface = ThemeManager.surface(context);

        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(HORIZONTAL);
            row.setBaselineAligned(false);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, 0, 1f);
            if (r > 0) {
                rowLp.topMargin = dp(4);
            }
            for (int c = 0; c < rows[r].length; c++) {
                final String key = rows[r][c];
                boolean digit = key.length() == 1 && key.charAt(0) >= '0'
                        && key.charAt(0) <= '9' || ".".equals(key);
                boolean equals = "=".equals(key);
                boolean operator = "÷".equals(key) || "×".equals(key)
                        || "−".equals(key) || "+".equals(key);
                boolean clear = "C".equals(key);
                int bgColor = equals ? accent
                        : (digit ? raised : (operator ? surface : surface));
                int fgColor = equals ? onAccent
                        : (operator ? accent
                        : (clear ? ThemeManager.negative(context)
                        : (digit ? primary : secondary)));
                TextView button = makeButton(context, key, bgColor, fgColor);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LayoutParams.MATCH_PARENT, 1f);
                lp.leftMargin = dp(3);
                lp.rightMargin = dp(3);
                button.setLayoutParams(lp);
                button.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        press(key);
                    }
                });
                row.addView(button);
            }
            keypad.addView(row, rowLp);
        }

        addView(keypad, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f));

        updateDisplay();
    }

    public void setSecretListener(SecretListener listener) {
        secretListener = listener;
    }

    private TextView makeButton(Context context, String label, int bgColor, int fgColor) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                "=".equals(label) || "C".equals(label) ? 22 : 20);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setClickable(true);
        button.setFocusable(true);
        button.setTextColor(fgColor);
        GradientDrawable content = ThemeManager.rounded(context, bgColor, 11f);
        Drawable mask = ThemeManager.rounded(context, 0xFFFFFFFF, 11f);
        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(ThemeManager.withAlpha(fgColor, 0x33)),
                content, mask));
        return button;
    }

    private void press(String key) {
        if ("C".equals(key)) {
            reset();
            updateDisplay();
            return;
        }
        if (error) {
            reset();
        }
        if ("⌫".equals(key)) {
            backspace();
        } else if ("±".equals(key)) {
            toggleSign();
        } else if ("%".equals(key)) {
            percent();
        } else if (isDigitOrDot(key)) {
            inputDigit(key);
        } else if (isOperator(key)) {
            inputOperator(key);
        } else if ("=".equals(key)) {
            equals();
        }
        updateDisplay();
    }

    private boolean isDigitOrDot(String key) {
        if (".".equals(key)) {
            return true;
        }
        return key.length() == 1 && key.charAt(0) >= '0' && key.charAt(0) <= '9';
    }

    private boolean isOperator(String key) {
        return "+".equals(key) || "−".equals(key) || "×".equals(key) || "÷".equals(key);
    }

    private void reset() {
        display = "0";
        expression = "";
        accumulator = 0;
        pendingOp = "";
        startNew = true;
        justEvaluated = false;
        error = false;
    }

    private void backspace() {
        if (justEvaluated) {
            reset();
            return;
        }
        if (startNew) {
            display = "0";
            return;
        }
        if (display.length() > 1) {
            display = display.substring(0, display.length() - 1);
            if ("-".equals(display)) {
                display = "0";
            }
        } else {
            display = "0";
        }
        if ("0".equals(display)) {
            startNew = true;
        }
    }

    private void toggleSign() {
        if ("0".equals(display) || "Ошибка".equals(display)) {
            return;
        }
        if (display.startsWith("-")) {
            display = display.substring(1);
        } else {
            display = "-" + display;
        }
    }

    private void percent() {
        double value = parseDisplay();
        double result = value / 100.0;
        if (!isValid(result)) {
            setError();
            return;
        }
        display = format(result);
        startNew = true;
        justEvaluated = false;
    }

    private void inputDigit(String key) {
        if (justEvaluated) {
            reset();
        }
        if (startNew) {
            display = ".".equals(key) ? "0." : key;
            startNew = false;
        } else {
            if (".".equals(key) && display.contains(".")) {
                return;
            }
            if (display.length() >= 15 && !".".equals(key)) {
                return;
            }
            display = display + key;
        }
        justEvaluated = false;
    }

    private void inputOperator(String op) {
        double value = parseDisplay();
        if (!pendingOp.isEmpty() && !startNew) {
            double result = apply(accumulator, value, pendingOp);
            if (!isValid(result)) {
                setError();
                return;
            }
            accumulator = result;
            display = format(result);
        } else if (pendingOp.isEmpty()) {
            accumulator = value;
        }
        pendingOp = op;
        startNew = true;
        justEvaluated = false;
        expression = format(accumulator) + " " + op;
    }

    private void equals() {
        if (pendingOp.isEmpty()) {
            expression = "";
            justEvaluated = true;
            startNew = true;
            if ("1337".equals(display) && secretListener != null) {
                secretListener.onSecretGdz();
            }
            return;
        }
        double value = parseDisplay();
        double result = apply(accumulator, value, pendingOp);
        if (!isValid(result)) {
            setError();
            return;
        }
        expression = format(accumulator) + " " + pendingOp + " " + format(value) + " =";
        display = format(result);
        accumulator = result;
        pendingOp = "";
        startNew = true;
        justEvaluated = true;
    }

    private double apply(double a, double b, String op) {
        if ("+".equals(op)) {
            return a + b;
        }
        if ("−".equals(op)) {
            return a - b;
        }
        if ("×".equals(op)) {
            return a * b;
        }
        if ("÷".equals(op)) {
            return b == 0 ? Double.NaN : a / b;
        }
        return b;
    }

    private boolean isValid(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private void setError() {
        error = true;
        display = "Ошибка";
        expression = "";
        accumulator = 0;
        pendingOp = "";
        startNew = true;
        justEvaluated = false;
    }

    private double parseDisplay() {
        if (error || "Ошибка".equals(display)) {
            return 0;
        }
        try {
            return Double.parseDouble(display);
        } catch (Exception e) {
            return 0;
        }
    }

    private String format(double value) {
        if (!isValid(value)) {
            return "Ошибка";
        }
        if (Math.abs(value) < 1e-12) {
            return "0";
        }
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }
        String text = String.format(Locale.US, "%.10f", value);
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.length() > 16) {
            text = String.format(Locale.US, "%.6g", value);
        }
        return text;
    }

    private void updateDisplay() {
        expressionView.setText(expression == null ? "" : expression);
        resultView.setText(display == null ? "0" : display);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
