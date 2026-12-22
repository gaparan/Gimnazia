package com.example.gimnazia;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GpaActivity extends Activity {

    private static final String PREFS = "gimnazia_gpa";
    private static final String KEY_LEGACY = "grades";
    private static final String KEY_GRADES_PREFIX = "grades_v2_";
    private static final String KEY_SEL_SUBJECT = "sel_subject";
    private static final String KEY_SEL_QUARTER = "sel_quarter";
    private static final String KEY_MIGRATED = "migrated_v2";

    private static final String[] SUBJECTS = {
            "Математика",
            "Русский язык",
            "Русская литература",
            "Белорусская литература",
            "Ин. язык",
            "История",
            "Обществоведение",
            "Биология",
            "Химия",
            "Физика",
            "Астрономия",
            "География",
            "Информатика",
            "Физкультура"
    };

    private static final String[] PERIODS = {
            "1 четв.", "2 четв.", "3 четв.", "4 четв."
    };

    private final List<Integer> grades = new ArrayList<>();
    private final List<TextView> subjectChips = new ArrayList<>();
    private final List<TextView> periodChips = new ArrayList<>();

    private SharedPreferences prefs;
    private String selectedSubject = SUBJECTS[0];
    private int selectedQuarter = 0;
    private TextView tvAverage;
    private TextView tvCount;
    private TextView tvRecent;
    private TextView tvScope;
    private TextView btnClear;
    private LinearLayout historyView;
    private GradeMeterView meterView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        setContentView(R.layout.activity_gpa);
        applyInsets();

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String savedSubject = prefs.getString(KEY_SEL_SUBJECT, SUBJECTS[0]);
        if (indexOfSubject(savedSubject) >= 0) {
            selectedSubject = savedSubject;
        }
        selectedQuarter = Math.max(0, Math.min(PERIODS.length - 1,
                prefs.getInt(KEY_SEL_QUARTER, 0)));
        migrateLegacy();
        loadGrades();

        View root = findViewById(R.id.gpa_root);
        root.setBackgroundColor(ThemeManager.ink(this));

        ImageButton btnBack = findViewById(R.id.btn_gpa_back);
        btnBack.setColorFilter(ThemeManager.textPrimary(this));
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        TextView tvTitle = findViewById(R.id.tv_gpa_title);
        tvTitle.setTextColor(ThemeManager.textPrimary(this));

        TextView tvSubjectLabel = findViewById(R.id.tv_gpa_subject_label);
        tvSubjectLabel.setTextColor(ThemeManager.textSecondary(this));
        TextView tvPeriodLabel = findViewById(R.id.tv_gpa_period_label);
        tvPeriodLabel.setTextColor(ThemeManager.textSecondary(this));

        buildSelectors();

        LinearLayout board = findViewById(R.id.gpa_board);
        board.setBackground(null);
        board.setPadding(dp(4), dp(12), dp(4), dp(4));

        tvScope = findViewById(R.id.tv_gpa_scope);
        tvScope.setTextColor(ThemeManager.textSecondary(this));
        tvScope.setGravity(Gravity.END);

        tvAverage = findViewById(R.id.tv_gpa_average);
        tvAverage.setTextColor(ThemeManager.textPrimary(this));
        tvAverage.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        TextView tvOutOf = findViewById(R.id.tv_gpa_out_of);
        tvOutOf.setTextColor(ThemeManager.textMuted(this));
        tvOutOf.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        tvCount = findViewById(R.id.tv_gpa_count);
        tvCount.setTextColor(ThemeManager.textSecondary(this));
        tvCount.setGravity(Gravity.END);

        FrameLayout meterHolder = findViewById(R.id.gpa_meter_holder);
        meterView = new GradeMeterView(this);
        meterHolder.addView(meterView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        int[] meterLabelIds = {
                R.id.tv_gpa_meter_min, R.id.tv_gpa_meter_mid, R.id.tv_gpa_meter_max
        };
        for (int id : meterLabelIds) {
            TextView label = findViewById(id);
            label.setTextColor(ThemeManager.textMuted(this));
            label.setTypeface(Typeface.MONOSPACE);
        }

        TextView tvAddLabel = findViewById(R.id.tv_gpa_add_label);
        tvAddLabel.setTextColor(ThemeManager.textSecondary(this));

        LinearLayout keypad = findViewById(R.id.gpa_keypad);
        buildKeypad(keypad);

        TextView tvHistoryLabel = findViewById(R.id.tv_gpa_history_label);
        tvHistoryLabel.setTextColor(ThemeManager.textSecondary(this));

        historyView = findViewById(R.id.gpa_history);

        tvRecent = findViewById(R.id.tv_gpa_recent);
        tvRecent.setTextColor(ThemeManager.textMuted(this));

        render();
    }

    private void applyInsets() {
        final View root = findViewById(R.id.gpa_root);
        final int baseSide = dp(16);
        final int baseTop = dp(8);
        final int baseBottom = dp(16);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(
                        baseSide + insets.getSystemWindowInsetLeft(),
                        baseTop + insets.getSystemWindowInsetTop(),
                        baseSide + insets.getSystemWindowInsetRight(),
                        baseBottom + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
    }

    private void buildSelectors() {
        LinearLayout subjectRow = findViewById(R.id.gpa_subject_row);
        subjectChips.clear();
        for (int i = 0; i < SUBJECTS.length; i++) {
            final String subject = SUBJECTS[i];
            TextView chip = makeChip(subject, 14);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!selectedSubject.equals(subject)) {
                        selectedSubject = subject;
                        prefs.edit().putString(KEY_SEL_SUBJECT, subject).apply();
                        loadGrades();
                        render();
                    }
                }
            });
            subjectChips.add(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
            if (i < SUBJECTS.length - 1) {
                lp.rightMargin = dp(8);
            }
            subjectRow.addView(chip, lp);
        }

        LinearLayout periodRow = findViewById(R.id.gpa_period_row);
        periodChips.clear();
        for (int i = 0; i < PERIODS.length; i++) {
            final int index = i;
            TextView chip = makeChip(PERIODS[i], 4);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedQuarter != index) {
                        selectedQuarter = index;
                        prefs.edit().putInt(KEY_SEL_QUARTER, index).apply();
                        loadGrades();
                        render();
                    }
                }
            });
            periodChips.add(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            if (i < PERIODS.length - 1) {
                lp.rightMargin = dp(8);
            }
            periodRow.addView(chip, lp);
        }
    }

    private TextView makeChip(String text, int sidePaddingDp) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(15);
        chip.setGravity(Gravity.CENTER);
        chip.setIncludeFontPadding(false);
        chip.setSingleLine(true);
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setPadding(dp(sidePaddingDp), 0, dp(sidePaddingDp), 0);
        return chip;
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setBackground(ThemeManager.chipBg(this, selected));
        chip.setTextColor(selected
                ? ThemeManager.textPrimary(this)
                : ThemeManager.textSecondary(this));
    }

    private void buildKeypad(LinearLayout keypad) {
        int[][] rows = {
                {7, 8, 9, -1},
                {4, 5, 6, 10},
                {1, 2, 3, 0}
        };
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int keySize = Math.min(dp(78), (screenWidth - dp(32)) / 4 - dp(8));
        if (keySize < dp(54)) {
            keySize = dp(54);
        }
        Typeface keyTypeface = Typeface.create("sans-serif", Typeface.NORMAL);
        for (int row = 0; row < rows.length; row++) {
            LinearLayout rowView = new LinearLayout(this);
            rowView.setOrientation(LinearLayout.HORIZONTAL);
            rowView.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, keySize);
            if (row > 0) {
                rowLp.topMargin = dp(12);
            }
            for (int col = 0; col < 4; col++) {
                final int value = rows[row][col];
                boolean isClear = value < 0;
                boolean isAccent = isClear || value == 10 || value == 0;
                TextView key = new TextView(this);
                key.setText(isClear ? "C" : String.valueOf(value));
                key.setTextSize(28);
                key.setTypeface(keyTypeface);
                key.setGravity(Gravity.CENTER);
                key.setIncludeFontPadding(false);
                key.setClickable(true);
                key.setFocusable(true);
                key.setBackground(circleKeyBackground(isAccent));
                key.setTextColor(isAccent
                        ? ThemeManager.onAccent(this)
                        : ThemeManager.textPrimary(this));
                key.setContentDescription(isClear
                        ? "Сбросить оценки по выбранному предмету и четверти"
                        : "Оценка " + value);
                if (isClear) {
                    btnClear = key;
                    key.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (!grades.isEmpty()) {
                                grades.clear();
                                saveGrades();
                                render();
                            }
                        }
                    });
                } else {
                    key.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            grades.add(value);
                            saveGrades();
                            render();
                        }
                    });
                }
                FrameLayout cell = new FrameLayout(this);
                FrameLayout.LayoutParams keyLp = new FrameLayout.LayoutParams(keySize, keySize);
                keyLp.gravity = Gravity.CENTER;
                cell.addView(key, keyLp);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                rowView.addView(cell, lp);
            }
            keypad.addView(rowView, rowLp);
        }
    }

    private void buildHistory() {
        historyView.removeAllViews();
        int count = grades.size();
        if (count == 0) {
            historyView.setVisibility(View.GONE);
            tvRecent.setVisibility(View.VISIBLE);
            return;
        }
        historyView.setVisibility(View.VISIBLE);
        tvRecent.setVisibility(View.GONE);

        int rows = (count + 4) / 5;
        for (int row = 0; row < rows; row++) {
            LinearLayout rowView = new LinearLayout(this);
            rowView.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = dp(8);
            for (int col = 0; col < 5; col++) {
                int index = row * 5 + col;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(48), 1f);
                if (col < 4) {
                    lp.rightMargin = dp(8);
                }
                if (index < count) {
                    final int removeIndex = index;
                    final int grade = grades.get(index);
                    TextView chip = new TextView(this);
                    chip.setText(String.valueOf(grade));
                    chip.setTextSize(17);
                    chip.setTypeface(Typeface.MONOSPACE);
                    chip.setGravity(Gravity.CENTER);
                    chip.setIncludeFontPadding(false);
                    chip.setClickable(true);
                    chip.setFocusable(true);
                    chip.setTextColor(ThemeManager.textPrimary(this));
                    chip.setBackground(chipBackground());
                    chip.setContentDescription("Убрать оценку " + grade);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (removeIndex >= 0 && removeIndex < grades.size()) {
                                grades.remove(removeIndex);
                                saveGrades();
                                render();
                            }
                        }
                    });
                    rowView.addView(chip, lp);
                } else {
                    rowView.addView(new View(this), lp);
                }
            }
            historyView.addView(rowView, rowLp);
        }
    }

    private Drawable circleKeyBackground(boolean accent) {
        int fill = accent
                ? ThemeManager.accent(this)
                : ThemeManager.blend(ThemeManager.raised(this),
                        ThemeManager.textPrimary(this), 0.08f);
        int rippleColor = accent
                ? ThemeManager.withAlpha(ThemeManager.onAccent(this), 0x33)
                : ThemeManager.withAlpha(ThemeManager.textPrimary(this), 0x2E);
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.OVAL);
        content.setColor(fill);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private Drawable chipBackground() {
        GradientDrawable content = ThemeManager.roundedStroke(this,
                ThemeManager.surface(this), 12f, ThemeManager.hairline(this), 1f);
        Drawable mask = ThemeManager.rounded(this, 0xFFFFFFFF, 12f);
        int ripple = ThemeManager.withAlpha(ThemeManager.accent(this), 0x26);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }

    private void render() {
        tvScope.setText(selectedSubject + " · " + PERIODS[selectedQuarter]);
        for (int i = 0; i < subjectChips.size(); i++) {
            styleChip(subjectChips.get(i), SUBJECTS[i].equals(selectedSubject));
        }
        for (int i = 0; i < periodChips.size(); i++) {
            styleChip(periodChips.get(i), i == selectedQuarter);
        }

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
            meterView.setValue((float) avg);
            btnClear.setAlpha(1f);
        } else {
            tvAverage.setText("—");
            tvCount.setText("Нет оценок");
            meterView.setValue(-1f);
            btnClear.setAlpha(0.45f);
        }
        buildHistory();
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

    private int indexOfSubject(String subject) {
        for (int i = 0; i < SUBJECTS.length; i++) {
            if (SUBJECTS[i].equals(subject)) {
                return i;
            }
        }
        return -1;
    }

    private String gradesKey() {
        return KEY_GRADES_PREFIX + selectedQuarter + "_" + selectedSubject;
    }

    private void migrateLegacy() {
        if (prefs.getBoolean(KEY_MIGRATED, false)) {
            return;
        }
        String legacy = prefs.getString(KEY_LEGACY, "");
        if (!legacy.isEmpty() && prefs.getString(gradesKey(), "").isEmpty()) {
            prefs.edit()
                    .putString(gradesKey(), legacy)
                    .putString(KEY_LEGACY, "")
                    .putBoolean(KEY_MIGRATED, true)
                    .apply();
        } else {
            prefs.edit().putBoolean(KEY_MIGRATED, true).apply();
        }
    }

    private void loadGrades() {
        grades.clear();
        String raw = prefs.getString(gradesKey(), "");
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
        prefs.edit().putString(gradesKey(), sb.toString()).apply();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static class GradeMeterView extends View {

        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private float value = -1f;

        GradeMeterView(Context context) {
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
            int segments = 10;
            float gap = 4f * density;
            float segWidth = (w - gap * (segments - 1)) / segments;
            float radius = h / 2f;

            bgPaint.setColor(ThemeManager.withAlpha(
                    ThemeManager.textPrimary(getContext()), 0x1F));
            fillPaint.setColor(ThemeManager.accent(getContext()));
            float frac = value < 0 ? 0f : Math.max(0f, Math.min(1f, value / 10f));
            float filled = frac * segments;

            for (int i = 0; i < segments; i++) {
                float left = i * (segWidth + gap);
                float right = left + segWidth;
                canvas.drawRoundRect(left, 0, right, h, radius, radius, bgPaint);
                float part = Math.max(0f, Math.min(1f, filled - i));
                if (part > 0f) {
                    canvas.save();
                    clip.reset();
                    clip.addRoundRect(left, 0, right, h, radius, radius, Path.Direction.CW);
                    canvas.clipPath(clip);
                    canvas.drawRect(left, 0, left + segWidth * part, h, fillPaint);
                    canvas.restore();
                }
            }
        }
    }
}
