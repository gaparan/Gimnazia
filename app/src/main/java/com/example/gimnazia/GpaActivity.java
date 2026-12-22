package com.example.gimnazia;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GpaActivity extends Activity {

    private static final String PREFS = "gimnazia_gpa";
    private static final String KEY_GRADES = "grades";

    private final List<Integer> grades = new ArrayList<>();

    private SharedPreferences prefs;
    private TextView tvAverage;
    private TextView tvCount;
    private TextView tvRecent;
    private TextView btnClear;
    private GradeScaleView scaleView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        setContentView(R.layout.activity_gpa);
        applyInsets();

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        loadGrades();

        View root = findViewById(R.id.gpa_root);
        root.setBackgroundColor(ThemeManager.ink(this));

        ImageButton btnBack = findViewById(R.id.btn_gpa_back);
        btnBack.setColorFilter(ThemeManager.textSecondary(this));
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        TextView tvTitle = findViewById(R.id.tv_gpa_title);
        tvTitle.setTextColor(ThemeManager.textPrimary(this));

        btnClear = findViewById(R.id.btn_gpa_clear);
        btnClear.setTextColor(ThemeManager.textSecondary(this));
        btnClear.setTypeface(Typeface.MONOSPACE);
        btnClear.setBackground(ThemeManager.ghostButtonBg(this));
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                grades.clear();
                saveGrades();
                render();
            }
        });

        TextView tvCaption = findViewById(R.id.tv_gpa_caption);
        tvCaption.setTextColor(ThemeManager.textMuted(this));

        LinearLayout board = findViewById(R.id.gpa_board);
        board.setBackground(ThemeManager.boardBg(this));

        tvAverage = findViewById(R.id.tv_gpa_average);
        tvAverage.setTextColor(ThemeManager.textPrimary(this));
        tvAverage.setTypeface(Typeface.MONOSPACE);

        TextView tvOutOf = findViewById(R.id.tv_gpa_out_of);
        tvOutOf.setTextColor(ThemeManager.textMuted(this));
        tvOutOf.setTypeface(Typeface.MONOSPACE);

        tvCount = findViewById(R.id.tv_gpa_count);
        tvCount.setTextColor(ThemeManager.textSecondary(this));

        FrameLayout scaleHolder = findViewById(R.id.gpa_scale_holder);
        scaleView = new GradeScaleView(this);
        scaleHolder.addView(scaleView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        int[] scaleLabelIds = {
                R.id.tv_gpa_scale_min, R.id.tv_gpa_scale_mid, R.id.tv_gpa_scale_max
        };
        for (int id : scaleLabelIds) {
            TextView label = findViewById(id);
            label.setTextColor(ThemeManager.textMuted(this));
            label.setTypeface(Typeface.MONOSPACE);
        }

        TextView tvAddLabel = findViewById(R.id.tv_gpa_add_label);
        tvAddLabel.setTextColor(ThemeManager.textSecondary(this));

        GridLayout keypad = findViewById(R.id.gpa_keypad);
        buildKeypad(keypad);

        tvRecent = findViewById(R.id.tv_gpa_recent);
        tvRecent.setTextColor(ThemeManager.textMuted(this));
        tvRecent.setTypeface(Typeface.MONOSPACE);

        render();
    }

    private void applyInsets() {
        final View root = findViewById(R.id.gpa_root);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(
                        insets.getSystemWindowInsetLeft(),
                        insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
    }

    private void buildKeypad(GridLayout keypad) {
        keypad.setColumnCount(4);
        int gap = dp(4);
        int keyHeight = dp(52);
        for (int n = 0; n <= 10; n++) {
            final int grade = n;
            TextView key = new TextView(this);
            key.setText(String.valueOf(n));
            key.setTextSize(20);
            key.setTypeface(Typeface.MONOSPACE);
            key.setGravity(Gravity.CENTER);
            key.setTextColor(ThemeManager.textPrimary(this));
            key.setBackground(keyBackground());
            key.setClickable(true);
            key.setFocusable(true);
            key.setContentDescription("Оценка " + n);
            key.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    grades.add(grade);
                    saveGrades();
                    render();
                    v.animate().cancel();
                    v.setScaleX(0.96f);
                    v.setScaleY(0.96f);
                    v.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                }
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = keyHeight;
            lp.columnSpec = GridLayout.spec(n % 4, 1f);
            lp.setMargins(gap, gap, gap, gap);
            keypad.addView(key, lp);
        }
    }

    private Drawable keyBackground() {
        GradientDrawable content = ThemeManager.roundedStroke(this,
                ThemeManager.surface(this), 12f, ThemeManager.hairline(this), 1f);
        Drawable mask = ThemeManager.rounded(this, 0xFFFFFFFF, 12f);
        int ripple = ThemeManager.withAlpha(ThemeManager.textPrimary(this), 0x26);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }

    private void render() {
        int count = grades.size();
        boolean has = count > 0;
        double sum = 0;
        for (int g : grades) {
            sum += g;
        }

        if (has) {
            double avg = sum / count;
            tvAverage.setText(String.format(new Locale("ru"), "%.1f", avg));
            tvCount.setText(count + " " + plural(count, "оценка", "оценки", "оценок"));
            scaleView.setValue((float) avg);

            StringBuilder sb = new StringBuilder();
            int start = Math.max(0, count - 20);
            if (start > 0) {
                sb.append("… ");
            }
            for (int i = start; i < count; i++) {
                if (i > start) {
                    sb.append(" · ");
                }
                sb.append(grades.get(i));
            }
            tvRecent.setText("Оценки: " + sb);
            btnClear.setAlpha(1f);
        } else {
            tvAverage.setText("—");
            tvCount.setText("Нет оценок");
            scaleView.setValue(-1f);
            tvRecent.setText("Оценки появятся здесь");
            btnClear.setAlpha(0.45f);
        }
    }

    private String plural(int n, String one, String few, String many) {
        int mod10 = n % 10;
        int mod100 = n % 100;
        if (mod10 == 1 && mod100 != 11) {
            return one;
        }
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 10 || mod100 >= 20)) {
            return few;
        }
        return many;
    }

    private void loadGrades() {
        grades.clear();
        String raw = prefs.getString(KEY_GRADES, "");
        if (raw.isEmpty()) {
            return;
        }
        for (String part : raw.split(",")) {
            try {
                int value = Integer.parseInt(part.trim());
                if (value >= 0 && value <= 10) {
                    grades.add(value);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void saveGrades() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < grades.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(grades.get(i));
        }
        prefs.edit().putString(KEY_GRADES, sb.toString()).apply();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static class GradeScaleView extends View {

        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float value = -1f;

        GradeScaleView(Context context) {
            super(context);
        }

        void setValue(float value) {
            this.value = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            float density = getResources().getDisplayMetrics().density;
            float inset = 8f * density;
            float left = inset;
            float right = w - inset;
            float y = h / 2f + 6f * density;

            trackPaint.setColor(ThemeManager.hairlineStrong(getContext()));
            trackPaint.setStrokeWidth(Math.max(1f, density));
            canvas.drawLine(left, y, right, y, trackPaint);

            tickPaint.setColor(ThemeManager.withAlpha(
                    ThemeManager.textMuted(getContext()), 0x66));
            tickPaint.setStrokeWidth(Math.max(1f, density));
            for (int i = 0; i <= 10; i++) {
                float x = left + (right - left) * i / 10f;
                float len = (i % 5 == 0 ? 7f : 4f) * density;
                canvas.drawLine(x, y, x, y + len, tickPaint);
            }

            if (value >= 0f) {
                float frac = Math.max(0f, Math.min(1f, value / 10f));
                float x = left + (right - left) * frac;
                trackPaint.setColor(ThemeManager.accent(getContext()));
                trackPaint.setStrokeWidth(Math.max(2f, 2f * density));
                canvas.drawLine(left, y, x, y, trackPaint);

                markerPaint.setColor(ThemeManager.accent(getContext()));
                canvas.drawCircle(x, y, 6f * density, markerPaint);
                dotPaint.setColor(ThemeManager.ink(getContext()));
                canvas.drawCircle(x, y, 2f * density, dotPaint);
            }
        }
    }
}
