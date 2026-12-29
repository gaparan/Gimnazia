package com.example.gimnazia;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class IosSettingsScreen {

    public interface Listener {
        void onOpenSchedule();

        void onOpenClasses();

        void onOpenGdz();

        void onOpenGpa();

        void onOpenESchools();

        void onSync();

        void onOpenNotifications();

        void onAddToHome();

        void onOpenFloating();

        void onOpenUpdates();

        void onOpenTheme();

        void onOpenBroadcast();

        void onResetSchedule();

        void onLogout();

        void onVersionTap();
    }

    private static final int IOS_BLUE = 0xFF007AFF;
    private static final int IOS_GREEN = 0xFF34C759;
    private static final int IOS_INDIGO = 0xFF5856D6;
    private static final int IOS_ORANGE = 0xFFFF9500;
    private static final int IOS_RED = 0xFFFF3B30;
    private static final int IOS_TEAL = 0xFF32ADE6;
    private static final int IOS_PURPLE = 0xFFAF52DE;
    private static final int IOS_GRAY = 0xFF8E8E93;

    private final Activity activity;
    private final Listener listener;
    private final boolean admin;
    private final View root;
    private final LinearLayout sections;
    private final TextView title;
    private final TextView role;
    private final String versionShort;
    private final String versionFull;

    public IosSettingsScreen(Activity activity, boolean admin,
                             String versionShort, String versionFull,
                             Listener listener) {
        this.activity = activity;
        this.admin = admin;
        this.listener = listener;
        this.versionShort = versionShort;
        this.versionFull = versionFull;

        root = activity.getLayoutInflater().inflate(R.layout.view_settings, null);
        sections = root.findViewById(R.id.settings_sections);
        title = root.findViewById(R.id.tv_settings_title);
        role = root.findViewById(R.id.tv_settings_role);

        applyInsets();
        applyHeaderTheme();
        render();
    }

    public View getView() {
        return root;
    }

    private void applyInsets() {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int side = dp(16);
                v.setPadding(
                        side + insets.getSystemWindowInsetLeft(),
                        dp(8) + insets.getSystemWindowInsetTop(),
                        side + insets.getSystemWindowInsetRight(),
                        dp(16) + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
    }

    private void applyHeaderTheme() {
        root.setBackgroundColor(ThemeManager.ink(activity));
        title.setTextColor(ThemeManager.textPrimary(activity));
        role.setTextColor(ThemeManager.accent(activity));
        ImageButton back = root.findViewById(R.id.btn_settings_back);
        back.setColorFilter(ThemeManager.textPrimary(activity));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenSchedule();
            }
        });
    }

    private void render() {
        sections.removeAllViews();
        title.setText(admin ? "Админ-панель" : "Настройки");
        role.setVisibility(admin ? View.VISIBLE : View.GONE);
        role.setText("Администратор");

        LinearLayout study = addSection("УЧЁБА");
        addRow(study, R.drawable.ic_settings_calendar, IOS_BLUE,
                "Расписание", null, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenSchedule();
                    }
                });
        addDivider(study);
        addRow(study, R.drawable.ic_settings_group, IOS_GREEN,
                "Мои классы", null, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenClasses();
                    }
                });
        addDivider(study);
        addRow(study, R.drawable.ic_settings_book, IOS_INDIGO,
                "ГДЗ · 11 класс", null, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenGdz();
                    }
                });
        addDivider(study);
        addRow(study, R.drawable.ic_settings_calc, IOS_GREEN,
                "Средний балл", null, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenGpa();
                    }
                });
        addDivider(study);
        addRow(study, R.drawable.ic_settings_diary, IOS_ORANGE,
                "Электронный дневник", null, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenESchools();
                    }
                });

        LinearLayout system = addSection("СИСТЕМА");
        addRow(system, R.drawable.ic_refresh, IOS_TEAL,
                "Обновить с сервера", "Авто", false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onSync();
                    }
                });
        addDivider(system);
        addRow(system, R.drawable.ic_settings_bell, IOS_RED,
                "Уведомления", null, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenNotifications();
                    }
                });
        addDivider(system);
        addRow(system, R.drawable.ic_settings_home, IOS_BLUE,
                "Добавить на рабочий стол", "Виджет", false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onAddToHome();
                    }
                });
        addDivider(system);
        addRow(system, R.drawable.ic_settings_float, IOS_PURPLE,
                "Плавающее окно", "Калькулятор · браузер", false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenFloating();
                    }
                });
        addDivider(system);
        addRow(system, R.drawable.ic_settings_mic, IOS_TEAL,
                "Команда «свернуть»",
                "«" + VoiceSettings.getCollapseCommand(activity) + "»", false,
                new Runnable() {
                    @Override
                    public void run() {
                        showVoiceCommandDialog(false);
                    }
                });
        addDivider(system);
        addRow(system, R.drawable.ic_settings_mic, IOS_TEAL,
                "Команда «закрыть»",
                "«" + VoiceSettings.getCloseCommand(activity) + "»", false,
                new Runnable() {
                    @Override
                    public void run() {
                        showVoiceCommandDialog(true);
                    }
                });
        addDivider(system);
        addRow(system, R.drawable.ic_settings_update, IOS_ORANGE,
                "Обновления", versionShort, false,
                new Runnable() {
                    @Override
                    public void run() {
                        listener.onOpenUpdates();
                    }
                });

        if (admin) {
            LinearLayout management = addSection("АДМИНИСТРИРОВАНИЕ");
            addRow(management, R.drawable.ic_settings_calendar, IOS_ORANGE,
                    "Редактировать расписание", null, false,
                    new Runnable() {
                        @Override
                        public void run() {
                            listener.onOpenSchedule();
                        }
                    });
            addDivider(management);
            addRow(management, R.drawable.ic_settings_palette, IOS_PURPLE,
                    "Оформление", null, false,
                    new Runnable() {
                        @Override
                        public void run() {
                            listener.onOpenTheme();
                        }
                    });
            addDivider(management);
            addRow(management, R.drawable.ic_settings_broadcast, IOS_RED,
                    "Рассылка сообщений", null, false,
                    new Runnable() {
                        @Override
                        public void run() {
                            listener.onOpenBroadcast();
                        }
                    });
            addDivider(management);
            addRow(management, R.drawable.ic_settings_trash, IOS_RED,
                    "Сбросить расписание", null, true,
                    new Runnable() {
                        @Override
                        public void run() {
                            listener.onResetSchedule();
                        }
                    });
            addDivider(management);
            addRow(management, R.drawable.ic_settings_logout, IOS_GRAY,
                    "Выйти из админки", null, true,
                    new Runnable() {
                        @Override
                        public void run() {
                            listener.onLogout();
                        }
                    });
        }

        TextView footer = new TextView(activity);
        footer.setText("Gimnazia · версия " + versionFull);
        footer.setTextSize(13);
        footer.setTypeface(Typeface.MONOSPACE);
        footer.setGravity(Gravity.CENTER);
        footer.setIncludeFontPadding(false);
        footer.setTextColor(ThemeManager.textMuted(activity));
        footer.setPadding(0, dp(26), 0, dp(12));
        footer.setClickable(true);
        footer.setFocusable(true);
        footer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onVersionTap();
            }
        });
        sections.addView(footer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void showVoiceCommandDialog(final boolean closeCommand) {
        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSelectAllOnFocus(true);
        input.setText(closeCommand
                ? VoiceSettings.getCloseCommand(activity)
                : VoiceSettings.getCollapseCommand(activity));
        input.setHint(closeCommand
                ? VoiceSettings.DEFAULT_CLOSE : VoiceSettings.DEFAULT_COLLAPSE);
        input.setTextSize(18);
        input.setTextColor(ThemeManager.textPrimary(activity));
        input.setHintTextColor(ThemeManager.textMuted(activity));

        FrameLayout box = new FrameLayout(activity);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(input, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));

        String title = closeCommand ? "Команда «закрыть»" : "Команда «свернуть»";
        String message = closeCommand
                ? "Фраза, после которой плавающее окно закроется полностью. "
                + "По умолчанию: «" + VoiceSettings.DEFAULT_CLOSE + "»."
                : "Фраза, после которой плавающее окно свернётся в пузырь. "
                + "По умолчанию: «" + VoiceSettings.DEFAULT_COLLAPSE + "».";
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setView(box)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String raw = input.getText().toString();
                        String candidate = VoiceSettings.normalize(raw);
                        if (candidate.isEmpty()) {
                            candidate = closeCommand
                                    ? VoiceSettings.DEFAULT_CLOSE
                                    : VoiceSettings.DEFAULT_COLLAPSE;
                        }
                        if (candidate.length() > VoiceSettings.maxLength()) {
                            candidate = candidate.substring(0,
                                    VoiceSettings.maxLength()).trim();
                        }
                        String other = closeCommand
                                ? VoiceSettings.getCollapseCommand(activity)
                                : VoiceSettings.getCloseCommand(activity);
                        if (candidate.equals(other)) {
                            Toast.makeText(activity,
                                    "Эта фраза уже используется для другой команды",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        String saved = closeCommand
                                ? VoiceSettings.setCloseCommand(activity, raw)
                                : VoiceSettings.setCollapseCommand(activity, raw);
                        Toast.makeText(activity, "Команда: «" + saved + "»",
                                Toast.LENGTH_SHORT).show();
                        render();
                    }
                })
                .show();
    }

    private LinearLayout addSection(String header) {
        LinearLayout block = new LinearLayout(activity);
        block.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        blockLp.topMargin = dp(sections.getChildCount() == 0 ? 8 : 22);

        TextView tvHeader = new TextView(activity);
        tvHeader.setText(header);
        tvHeader.setTextSize(13);
        tvHeader.setLetterSpacing(0.06f);
        tvHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvHeader.setIncludeFontPadding(false);
        tvHeader.setTextColor(ThemeManager.textMuted(activity));
        tvHeader.setPadding(dp(16), 0, dp(16), dp(6));
        block.addView(tvHeader, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = ThemeManager.roundedStroke(activity,
                ThemeManager.board(activity), 12f,
                ThemeManager.hairline(activity), 1f);
        card.setBackground(bg);
        card.setClipToOutline(true);
        block.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        sections.addView(block, blockLp);
        return card;
    }

    private void addRow(LinearLayout card, int iconRes, int iconColor,
                        String label, String value, boolean destructive,
                        final Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(14), dp(8), dp(10), dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(new RippleDrawable(
                ColorStateList.valueOf(ThemeManager.withAlpha(
                        ThemeManager.textPrimary(activity), 0x1F)),
                null, null));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });

        FrameLayout box = new FrameLayout(activity);
        box.setBackground(ThemeManager.rounded(activity, iconColor, 7f));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(dp(29), dp(29));
        boxLp.rightMargin = dp(12);
        row.addView(box, boxLp);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(17), dp(17), Gravity.CENTER);
        box.addView(icon, iconLp);

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(label);
        tvLabel.setTextSize(17);
        tvLabel.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tvLabel.setIncludeFontPadding(false);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tvLabel.setTextColor(destructive
                ? ThemeManager.negative(activity)
                : ThemeManager.textPrimary(activity));
        row.addView(tvLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && !value.isEmpty()) {
            TextView tvValue = new TextView(activity);
            tvValue.setText(value);
            tvValue.setTextSize(16);
            tvValue.setIncludeFontPadding(false);
            tvValue.setSingleLine(true);
            tvValue.setTextColor(ThemeManager.textMuted(activity));
            LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            valueLp.leftMargin = dp(6);
            row.addView(tvValue, valueLp);
        }

        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(ThemeManager.textMuted(activity));
        LinearLayout.LayoutParams chevronLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        chevronLp.leftMargin = dp(4);
        row.addView(chevron, chevronLp);

        card.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addDivider(LinearLayout card) {
        View divider = new View(activity);
        divider.setBackgroundColor(ThemeManager.hairlineStrong(activity));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.leftMargin = dp(55);
        card.addView(divider, lp);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
