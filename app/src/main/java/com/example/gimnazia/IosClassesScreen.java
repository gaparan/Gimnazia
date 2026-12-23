package com.example.gimnazia;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class IosClassesScreen {

    public interface Listener {
        void onBack();

        void onClassesChanged();

        void onOpenClass(String cls);
    }

    private static final int IOS_BLUE = 0xFF007AFF;
    private static final int IOS_GREEN = 0xFF34C759;
    private static final int IOS_INDIGO = 0xFF5856D6;
    private static final int IOS_ORANGE = 0xFFFF9500;
    private static final int IOS_TEAL = 0xFF32ADE6;

    private final Activity activity;
    private final Listener listener;
    private final View root;
    private final LinearLayout sections;
    private final TextView title;

    public IosClassesScreen(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        root = activity.getLayoutInflater().inflate(R.layout.view_classes, null);
        sections = root.findViewById(R.id.classes_sections);
        title = root.findViewById(R.id.tv_classes_title);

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
        TextView sub = root.findViewById(R.id.tv_classes_role);
        sub.setTextColor(ThemeManager.accent(activity));
        ImageButton back = root.findViewById(R.id.btn_classes_back);
        back.setColorFilter(ThemeManager.textPrimary(activity));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onBack();
            }
        });
    }

    private void render() {
        sections.removeAllViews();

        TextView intro = new TextView(activity);
        intro.setText("Выберите, какие классы показывать в расписании и виджете. Свои классы и их уроки хранятся только на этом телефоне.");
        intro.setTextSize(14);
        intro.setLineSpacing(dp(2), 1f);
        intro.setIncludeFontPadding(false);
        intro.setTextColor(ThemeManager.textSecondary(activity));
        intro.setPadding(dp(4), dp(2), dp(4), 0);
        sections.addView(intro, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout standard = addSection("СТАНДАРТНЫЕ КЛАССЫ");
        int[] colors = {IOS_BLUE, IOS_INDIGO, IOS_TEAL, IOS_ORANGE};
        for (int i = 0; i < ScheduleData.CLASSES.length; i++) {
            final String cls = ScheduleData.CLASSES[i];
            addSwitchRow(standard, colors[i % colors.length], cls,
                    !ScheduleData.isStandardHidden(activity, cls),
                    new Runnable() {
                        @Override
                        public void run() {
                            toggleStandard(cls);
                        }
                    });
            if (i < ScheduleData.CLASSES.length - 1) {
                addDivider(standard);
            }
        }

        LinearLayout custom = addSection("МОИ КЛАССЫ");
        List<String> customClasses = ScheduleData.getCustomClasses(activity);
        if (customClasses.isEmpty()) {
            addEmptyCustomRow(custom);
        } else {
            for (int i = 0; i < customClasses.size(); i++) {
                final String cls = customClasses.get(i);
                addCustomRow(custom, cls);
                if (i < customClasses.size() - 1) {
                    addDivider(custom);
                }
            }
        }
        addSectionNote(custom, "Нажмите на свой класс, чтобы заполнить уроки по дням. Можно добавить до "
                + ScheduleData.MAX_CUSTOM + " классов.");

        LinearLayout add = addSection("НОВЫЙ КЛАСС");
        addRow(add, R.drawable.ic_settings_plus, IOS_GREEN,
                "Добавить свой класс", null,
                new Runnable() {
                    @Override
                    public void run() {
                        showAddDialog();
                    }
                });

        TextView footer = new TextView(activity);
        footer.setText("Стандартные классы можно скрыть, но хотя бы один класс всегда остаётся видимым.");
        footer.setTextSize(13);
        footer.setLineSpacing(dp(2), 1f);
        footer.setIncludeFontPadding(false);
        footer.setGravity(Gravity.CENTER);
        footer.setTextColor(ThemeManager.textMuted(activity));
        footer.setPadding(dp(8), dp(22), dp(8), dp(10));
        sections.addView(footer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void toggleStandard(String cls) {
        boolean visible = !ScheduleData.isStandardHidden(activity, cls);
        if (!ScheduleData.setStandardHidden(activity, cls, visible)) {
            Toast.makeText(activity, "Нужен хотя бы один видимый класс",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        render();
        listener.onClassesChanged();
    }

    private void showAddDialog() {
        View content = styledContent(R.layout.dialog_add_class);
        final EditText etName = content.findViewById(R.id.et_class_name);
        final TextView tvError = content.findViewById(R.id.tv_class_error);
        TextView btnCancel = content.findViewById(R.id.btn_class_cancel);
        TextView btnAdd = content.findViewById(R.id.btn_class_add);

        final Dialog dialog = new Dialog(activity);
        dialog.setContentView(content);
        styleDialog(dialog);

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int result = ScheduleData.addCustomClass(activity,
                        etName.getText().toString());
                if (result != ScheduleData.ADD_OK) {
                    String message;
                    if (result == ScheduleData.ADD_EMPTY) {
                        message = "Введите название класса";
                    } else if (result == ScheduleData.ADD_EXISTS) {
                        message = "Такой класс уже есть";
                    } else if (result == ScheduleData.ADD_TOO_LONG) {
                        message = "Название слишком длинное";
                    } else {
                        message = "Достигнут лимит своих классов";
                    }
                    tvError.setText(message);
                    tvError.setVisibility(View.VISIBLE);
                    etName.requestFocus();
                    return;
                }
                dialog.dismiss();
                Toast.makeText(activity, "Класс добавлен", Toast.LENGTH_SHORT).show();
                render();
                listener.onClassesChanged();
            }
        });
        dialog.show();
    }

    private void confirmDelete(final String cls) {
        View content = styledContent(R.layout.dialog_confirm_class);
        TextView message = content.findViewById(R.id.tv_confirm_message);
        TextView btnCancel = content.findViewById(R.id.btn_class_cancel);
        TextView btnDelete = content.findViewById(R.id.btn_class_delete);
        message.setText("Класс «" + cls + "» и его уроки будут удалены только на этом телефоне.");

        final Dialog dialog = new Dialog(activity);
        dialog.setContentView(content);
        styleDialog(dialog);

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ScheduleData.removeCustomClass(activity, cls);
                dialog.dismiss();
                render();
                listener.onClassesChanged();
            }
        });
        dialog.show();
    }

    private void addEmptyCustomRow(LinearLayout card) {
        TextView empty = new TextView(activity);
        empty.setText("Своих классов пока нет");
        empty.setTextSize(15);
        empty.setIncludeFontPadding(false);
        empty.setTextColor(ThemeManager.textMuted(activity));
        empty.setGravity(Gravity.CENTER_VERTICAL);
        empty.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.addView(empty, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addSwitchRow(LinearLayout card, int iconColor, String label,
                              boolean checked, final Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(14), dp(8), dp(12), dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(rowRipple());
        row.setContentDescription(label + (checked ? ", включён" : ", выключен"));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });

        addIconBox(row, R.drawable.ic_settings_class, iconColor);

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(label);
        tvLabel.setTextSize(17);
        tvLabel.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tvLabel.setIncludeFontPadding(false);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tvLabel.setTextColor(ThemeManager.textPrimary(activity));
        row.addView(tvLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(makeSwitch(checked), new LinearLayout.LayoutParams(
                dp(48), dp(28)));

        card.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private View makeSwitch(boolean checked) {
        FrameLayout toggle = new FrameLayout(activity);
        int off = ThemeManager.blend(ThemeManager.textMuted(activity),
                ThemeManager.ink(activity), 0.45f);
        toggle.setBackground(ThemeManager.rounded(activity,
                checked ? ThemeManager.accent(activity) : off, 14f));

        View thumb = new View(activity);
        GradientDrawable oval = new GradientDrawable();
        oval.setShape(GradientDrawable.OVAL);
        oval.setColor(Color.WHITE);
        thumb.setBackground(oval);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER_VERTICAL);
        lp.leftMargin = dp(checked ? 22 : 2);
        toggle.addView(thumb, lp);
        return toggle;
    }

    private void addCustomRow(LinearLayout card, final String cls) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(14), dp(8), dp(6), dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(rowRipple());
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenClass(cls);
            }
        });

        addIconBox(row, R.drawable.ic_settings_class, IOS_ORANGE);

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(cls);
        tvLabel.setTextSize(17);
        tvLabel.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tvLabel.setIncludeFontPadding(false);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tvLabel.setTextColor(ThemeManager.textPrimary(activity));
        row.addView(tvLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton trash = new ImageButton(activity);
        trash.setImageResource(R.drawable.ic_settings_trash);
        trash.setColorFilter(ThemeManager.textMuted(activity));
        trash.setBackground(selectableBorderless());
        trash.setContentDescription("Удалить класс " + cls);
        trash.setPadding(dp(10), dp(10), dp(10), dp(10));
        trash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(cls);
            }
        });
        LinearLayout.LayoutParams trashLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        trashLp.leftMargin = dp(4);
        row.addView(trash, trashLp);

        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(ThemeManager.textMuted(activity));
        LinearLayout.LayoutParams chevronLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        chevronLp.leftMargin = dp(2);
        row.addView(chevron, chevronLp);

        card.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addRow(LinearLayout card, int iconRes, int iconColor,
                        String label, String value, final Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(14), dp(8), dp(10), dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(rowRipple());
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });

        addIconBox(row, iconRes, iconColor);

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(label);
        tvLabel.setTextSize(17);
        tvLabel.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tvLabel.setIncludeFontPadding(false);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tvLabel.setTextColor(ThemeManager.textPrimary(activity));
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

    private void addIconBox(LinearLayout row, int iconRes, int color) {
        FrameLayout box = new FrameLayout(activity);
        box.setBackground(ThemeManager.rounded(activity, color, 7f));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(dp(29), dp(29));
        boxLp.rightMargin = dp(12);
        row.addView(box, boxLp);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(17), dp(17), Gravity.CENTER);
        box.addView(icon, iconLp);
    }

    private Drawable rowRipple() {
        return new RippleDrawable(
                ColorStateList.valueOf(ThemeManager.withAlpha(
                        ThemeManager.textPrimary(activity), 0x1F)),
                null, null);
    }

    private Drawable selectableBorderless() {
        android.util.TypedValue out = new android.util.TypedValue();
        activity.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackgroundBorderless, out, true);
        if (out.resourceId != 0) {
            return activity.getDrawable(out.resourceId);
        }
        return rowRipple();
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

    private void addSectionNote(LinearLayout card, String text) {
        if (!(card.getParent() instanceof LinearLayout)) {
            return;
        }
        LinearLayout block = (LinearLayout) card.getParent();
        TextView note = new TextView(activity);
        note.setText(text);
        note.setTextSize(13);
        note.setLineSpacing(dp(2), 1f);
        note.setIncludeFontPadding(false);
        note.setTextColor(ThemeManager.textMuted(activity));
        note.setPadding(dp(16), dp(8), dp(16), 0);
        block.addView(note, new LinearLayout.LayoutParams(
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

    private View styledContent(int layout) {
        View content = activity.getLayoutInflater().inflate(layout, null);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View card = ((ViewGroup) content).getChildAt(0);
            if (card instanceof LinearLayout) {
                card.setBackground(ThemeManager.dialogBg(activity));
            }
        }
        styleEditTexts(content);
        ThemeManager.applyTexts(content);
        return content;
    }

    private void styleEditTexts(View rootView) {
        if (rootView instanceof EditText) {
            EditText et = (EditText) rootView;
            et.setBackground(ThemeManager.inputBg(activity));
            et.setTextColor(ThemeManager.textPrimary(activity));
            et.setHintTextColor(ThemeManager.textMuted(activity));
        }
        if (rootView instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) rootView;
            for (int i = 0; i < group.getChildCount(); i++) {
                styleEditTexts(group.getChildAt(i));
            }
        }
    }

    private void styleDialog(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) {
            return;
        }
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.dimAmount = 0.6f;
        window.setAttributes(lp);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
