package com.example.gimnazia;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String[] FULL_DAYS = {
            "Воскресенье", "Понедельник", "Вторник", "Среда",
            "Четверг", "Пятница", "Суббота"
    };
    private static final String[] SHORT_DAYS = {
            "Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"
    };

    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd.MM.yyyy", new Locale("ru"));
    private final SimpleDateFormat shortDateFmt = new SimpleDateFormat("dd.MM", new Locale("ru"));

    private Calendar viewDate;
    private String selectedClass = ScheduleData.CLASSES[0];
    private Typeface medium;

    private LinearLayout classBar;
    private TextView tvDay;
    private TextView tvDate;
    private TextView btnToday;
    private TextView tvHeroClass;
    private TextView tvHeroStatus;
    private TextView tvHeroTitle;
    private TextView tvHeroMeta;
    private ImageView ivHeroProgress;
    private View sectionHeader;
    private TextView tvCount;
    private LinearLayout list;
    private TextView btnAdd;
    private Updater.UpdateInfo pendingUpdate;
    private boolean waitingForInstallPermission;
    private Dialog downloadDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        viewDate = ScheduleData.now();

        applyInsets();

        classBar = findViewById(R.id.class_bar);
        tvDay = findViewById(R.id.tv_day);
        tvDate = findViewById(R.id.tv_date);
        btnToday = findViewById(R.id.btn_today);
        tvHeroClass = findViewById(R.id.hero_class);
        tvHeroStatus = findViewById(R.id.hero_status);
        tvHeroTitle = findViewById(R.id.hero_title);
        tvHeroMeta = findViewById(R.id.hero_meta);
        ivHeroProgress = findViewById(R.id.hero_progress);
        sectionHeader = findViewById(R.id.section_header);
        tvCount = findViewById(R.id.tv_count);
        list = findViewById(R.id.schedule_list);
        btnAdd = findViewById(R.id.btn_add);

        findViewById(R.id.btn_prev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                viewDate.add(Calendar.DAY_OF_MONTH, -1);
                render();
            }
        });
        findViewById(R.id.btn_next).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                viewDate.add(Calendar.DAY_OF_MONTH, 1);
                render();
            }
        });
        btnToday.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                viewDate = ScheduleData.now();
                render();
            }
        });
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditDialog(-1);
            }
        });
        findViewById(R.id.btn_reset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showResetDialog();
            }
        });

        render();
        ScheduleWidgetProvider.updateAll(this);
        ScheduleWidgetProvider.scheduleNext(this);
        if (savedInstanceState == null) {
            checkForUpdate();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        ScheduleWidgetProvider.updateAll(this);
        if (waitingForInstallPermission) {
            waitingForInstallPermission = false;
            if (pendingUpdate != null && getPackageManager().canRequestPackageInstalls()) {
                startDownload(pendingUpdate);
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (downloadDialog != null && downloadDialog.isShowing()) {
            downloadDialog.dismiss();
        }
        super.onDestroy();
    }

    private void applyInsets() {
        final View root = findViewById(R.id.root);
        final int baseSide = dp(20);
        final int baseTop = dp(12);
        final int baseBottom = dp(12);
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

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private void render() {
        renderClassBar();
        renderDayHeader();
        renderHero();
        renderSectionAndList();
        updateActionButtons();
    }

    private void renderClassBar() {
        classBar.removeAllViews();
        for (int i = 0; i < ScheduleData.CLASSES.length; i++) {
            final String cls = ScheduleData.CLASSES[i];
            TextView chip = new TextView(this);
            chip.setText(cls);
            chip.setTextSize(13);
            chip.setTypeface(medium);
            chip.setGravity(Gravity.CENTER);
            chip.setBackgroundResource(R.drawable.chip_bg);
            chip.setTextColor(getResources().getColorStateList(R.color.chip_text, getTheme()));
            chip.setSelected(cls.equals(selectedClass));
            chip.setClickable(true);
            chip.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            if (i > 0) {
                lp.setMarginStart(dp(8));
            }
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedClass = cls;
                    render();
                }
            });
            classBar.addView(chip);
        }
    }

    private void renderDayHeader() {
        int dow = viewDate.get(Calendar.DAY_OF_WEEK) - 1;
        boolean today = sameDay(viewDate, ScheduleData.now());
        tvDay.setText(today ? "Сегодня" : FULL_DAYS[dow]);
        tvDate.setText(SHORT_DAYS[dow] + " · " + dateFmt.format(viewDate.getTime()));
        btnToday.setVisibility(today ? View.INVISIBLE : View.VISIBLE);
    }

    private boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private String currentDayKey() {
        return ScheduleData.dayKeyFor(viewDate);
    }

    private ScheduleData.ClassState findState(String cls) {
        for (ScheduleData.ClassState state : ScheduleData.getStates(this)) {
            if (state.cls.equals(cls)) {
                return state;
            }
        }
        return null;
    }

    private void renderHero() {
        String day = currentDayKey();
        int dow = viewDate.get(Calendar.DAY_OF_WEEK) - 1;
        tvHeroClass.setText(selectedClass);
        int progress = 0;

        if (day == null) {
            tvHeroStatus.setText("Выходной");
            tvHeroStatus.setTextColor(getColor(R.color.text_muted));
            tvHeroTitle.setText("Уроков нет");
            tvHeroMeta.setText("Ближайшие уроки — в понедельник");
        } else if (sameDay(viewDate, ScheduleData.now())) {
            List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(this, selectedClass, day);
            ScheduleData.ClassState state = findState(selectedClass);
            String status = state != null ? state.status : "";
            String subject = state != null ? state.subject : "";
            String meta = state != null ? state.meta : "";
            int statusColor = getColor(R.color.accent);

            if (status.startsWith("СЕЙЧАС")) {
                String n = status.substring("СЕЙЧАС".length()).trim().toLowerCase(new Locale("ru"));
                tvHeroStatus.setText("Сейчас · " + n + " урок");
                int idx = currentLessonIndex(lessons, ScheduleData.bellsFor(day));
                if (idx >= 0) {
                    String room = lessons.get(idx).room;
                    String roomText = (room == null || room.isEmpty() || "—".equals(room))
                            ? "" : "каб. " + room;
                    String left = meta;
                    int sep = left.indexOf(" · ");
                    if (sep >= 0) {
                        left = left.substring(sep + 3);
                    }
                    if (!roomText.isEmpty() && !left.isEmpty()) {
                        meta = roomText + " · " + left;
                    } else if (!roomText.isEmpty()) {
                        meta = roomText;
                    } else {
                        meta = left;
                    }
                }
                if (state != null && state.showProgress) {
                    progress = state.progress;
                }
            } else if ("ДО НАЧАЛА".equals(status)) {
                tvHeroStatus.setText("До начала");
            } else if ("ПЕРЕМЕНА".equals(status)) {
                tvHeroStatus.setText("Перемена");
            } else if ("ПОСЛЕ УРОКОВ".equals(status)) {
                tvHeroStatus.setText("После уроков");
                statusColor = getColor(R.color.text_secondary);
            } else if ("СВОБОДНО".equals(status)) {
                tvHeroStatus.setText("Свободно");
                statusColor = getColor(R.color.text_secondary);
            } else if ("ВЫХОДНОЙ".equals(status)) {
                tvHeroStatus.setText("Выходной");
                statusColor = getColor(R.color.text_muted);
            } else if (status.isEmpty()) {
                tvHeroStatus.setText(FULL_DAYS[dow]);
                statusColor = getColor(R.color.text_secondary);
            } else {
                tvHeroStatus.setText(sentence(status));
                statusColor = getColor(R.color.text_secondary);
            }

            tvHeroStatus.setTextColor(statusColor);
            tvHeroTitle.setText(subject.isEmpty() ? "Уроков нет" : subject);
            tvHeroMeta.setText(lessons.isEmpty() ? "" : meta);
        } else {
            List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(this, selectedClass, day);
            tvHeroStatus.setText(FULL_DAYS[dow]);
            tvHeroStatus.setTextColor(getColor(R.color.text_secondary));
            if (lessons.isEmpty()) {
                tvHeroTitle.setText("Уроков нет");
                tvHeroMeta.setText("");
            } else {
                int[][] bells = ScheduleData.bellsFor(day);
                int count = Math.min(lessons.size(), bells.length);
                tvHeroTitle.setText(pluralLessons(lessons.size()));
                tvHeroMeta.setText(ScheduleData.fmtTime(bells[0][0])
                        + "–" + ScheduleData.fmtTime(bells[count - 1][1]));
            }
        }
        ivHeroProgress.setImageLevel(progress * 100);
    }

    private void renderSectionAndList() {
        String day = currentDayKey();
        list.removeAllViews();
        if (day == null) {
            sectionHeader.setVisibility(View.GONE);
            return;
        }
        sectionHeader.setVisibility(View.VISIBLE);
        List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(this, selectedClass, day);
        tvCount.setText(lessons.isEmpty() ? "0" : pluralLessons(lessons.size()));
        if (lessons.isEmpty()) {
            addEmptyCard();
            return;
        }
        int[][] bells = ScheduleData.bellsFor(day);
        int current = currentLessonIndex(lessons, bells);
        for (int i = 0; i < lessons.size() && i < bells.length; i++) {
            final int index = i;
            View row = getLayoutInflater().inflate(R.layout.item_lesson, list, false);
            TextView tvStart = row.findViewById(R.id.tv_start);
            TextView tvEnd = row.findViewById(R.id.tv_end);
            TextView tvSubject = row.findViewById(R.id.tv_subject);
            TextView tvRoom = row.findViewById(R.id.tv_room);
            TextView tvNow = row.findViewById(R.id.tv_now);
            ImageView ivProgress = row.findViewById(R.id.iv_progress);

            ScheduleData.Lesson lesson = lessons.get(i);
            tvStart.setText(ScheduleData.fmtTime(bells[i][0]));
            tvEnd.setText(ScheduleData.fmtTime(bells[i][1]));
            tvSubject.setText(lesson.subject);
            boolean noRoom = lesson.room == null || lesson.room.isEmpty() || "—".equals(lesson.room);
            tvRoom.setText(noRoom ? "—" : "каб. " + lesson.room);

            boolean isCurrent = i == current;
            row.setActivated(isCurrent);
            tvNow.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
            if (isCurrent) {
                ivProgress.setVisibility(View.VISIBLE);
                ivProgress.setImageLevel(lessonProgress(i, bells) * 100);
            } else {
                ivProgress.setVisibility(View.INVISIBLE);
                ivProgress.setImageLevel(0);
            }

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditDialog(index);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            list.addView(row, lp);
        }
    }

    private void addEmptyCard() {
        TextView tv = new TextView(this);
        tv.setText("Нажмите «Добавить урок»");
        tv.setTextSize(13);
        tv.setTextColor(getColor(R.color.text_muted));
        tv.setBackgroundResource(R.drawable.row_bg);
        tv.setPadding(dp(16), dp(16), dp(16), dp(16));
        list.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void updateActionButtons() {
        String day = currentDayKey();
        boolean canAdd = day != null
                && ScheduleData.getLessons(this, selectedClass, day).size() < 7;
        btnAdd.setEnabled(canAdd);
        btnAdd.setClickable(canAdd);
        btnAdd.setAlpha(canAdd ? 1f : 0.35f);
    }

    private int currentLessonIndex(List<ScheduleData.Lesson> lessons, int[][] bells) {
        if (!sameDay(viewDate, ScheduleData.now())) {
            return -1;
        }
        Calendar now = ScheduleData.now();
        int minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        for (int i = 0; i < lessons.size() && i < bells.length; i++) {
            if (minutes >= bells[i][0] && minutes < bells[i][1]) {
                return i;
            }
        }
        return -1;
    }

    private int lessonProgress(int index, int[][] bells) {
        if (index < 0 || index >= bells.length) {
            return 0;
        }
        Calendar now = ScheduleData.now();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int start = bells[index][0];
        int end = bells[index][1];
        if (nowMin <= start) {
            return 0;
        }
        if (nowMin >= end) {
            return 100;
        }
        return (int) Math.round((nowMin - start) * 100.0 / (end - start));
    }

    private String pluralLessons(int n) {
        int mod10 = n % 10;
        int mod100 = n % 100;
        if (mod10 == 1 && mod100 != 11) {
            return n + " урок";
        }
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return n + " урока";
        }
        return n + " уроков";
    }

    private String sentence(String upper) {
        if (upper.isEmpty()) {
            return upper;
        }
        String lower = upper.toLowerCase(new Locale("ru"));
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private void styleDialog(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) {
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.dimAmount = 0.6f;
        window.setAttributes(lp);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    }

    private void showEditDialog(final int index) {
        final String day = currentDayKey();
        if (day == null) {
            return;
        }
        final List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(this, selectedClass, day);
        final boolean isNew = index < 0;
        if (isNew && lessons.size() >= 7) {
            return;
        }
        final ScheduleData.Lesson lesson = isNew ? null : lessons.get(index);
        int dow = viewDate.get(Calendar.DAY_OF_WEEK) - 1;

        View content = getLayoutInflater().inflate(R.layout.dialog_edit_lesson, null);
        TextView tvTitle = content.findViewById(R.id.tv_dialog_title);
        TextView tvSub = content.findViewById(R.id.tv_dialog_sub);
        final EditText etSubject = content.findViewById(R.id.et_subject);
        final EditText etRoom = content.findViewById(R.id.et_room);
        TextView btnDelete = content.findViewById(R.id.btn_delete);
        TextView btnCancel = content.findViewById(R.id.btn_cancel);
        TextView btnSave = content.findViewById(R.id.btn_save);

        tvTitle.setText(isNew ? "Новый урок" : "Урок " + (index + 1));
        tvSub.setText(selectedClass + " · " + SHORT_DAYS[dow] + ", "
                + shortDateFmt.format(viewDate.getTime()));
        if (lesson != null) {
            etSubject.setText(lesson.subject);
            if (lesson.room != null && !lesson.room.isEmpty() && !"—".equals(lesson.room)) {
                etRoom.setText(lesson.room);
            }
        }
        btnDelete.setVisibility(isNew ? View.INVISIBLE : View.VISIBLE);

        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String subject = etSubject.getText().toString().trim();
                if (subject.isEmpty()) {
                    etSubject.setError("Введите предмет");
                    etSubject.requestFocus();
                    return;
                }
                String room = etRoom.getText().toString().trim();
                if (room.isEmpty()) {
                    room = "—";
                }
                List<ScheduleData.Lesson> updated =
                        ScheduleData.getLessons(MainActivity.this, selectedClass, day);
                if (isNew) {
                    if (updated.size() >= 7) {
                        dialog.dismiss();
                        return;
                    }
                    updated.add(new ScheduleData.Lesson(subject, room));
                } else if (index < updated.size()) {
                    updated.set(index, new ScheduleData.Lesson(subject, room));
                }
                ScheduleData.setLessons(MainActivity.this, selectedClass, day, updated);
                dialog.dismiss();
                afterEdit();
            }
        });
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<ScheduleData.Lesson> updated =
                        ScheduleData.getLessons(MainActivity.this, selectedClass, day);
                if (index >= 0 && index < updated.size()) {
                    updated.remove(index);
                }
                ScheduleData.setLessons(MainActivity.this, selectedClass, day, updated);
                dialog.dismiss();
                afterEdit();
            }
        });
        dialog.show();
    }

    private void showResetDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_confirm, null);
        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        content.findViewById(R.id.btn_cancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        content.findViewById(R.id.btn_confirm).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ScheduleData.reset(MainActivity.this);
                dialog.dismiss();
                afterEdit();
            }
        });
        dialog.show();
    }

    private void checkForUpdate() {
        if (Updater.MANIFEST_URL.isEmpty()) {
            return;
        }
        Updater.check(Updater.MANIFEST_URL, currentVersionCode(), new Updater.CheckCallback() {
            @Override
            public void onUpdateAvailable(Updater.UpdateInfo info) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showUpdateDialog(info);
            }
        });
    }

    @SuppressWarnings("deprecation")
    private int currentVersionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    private String currentVersionName() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void showUpdateDialog(final Updater.UpdateInfo info) {
        View content = getLayoutInflater().inflate(R.layout.dialog_update, null);
        TextView tvVersion = content.findViewById(R.id.tv_update_version);
        TextView tvNotes = content.findViewById(R.id.tv_update_notes);
        TextView btnLater = content.findViewById(R.id.btn_update_later);
        TextView btnInstall = content.findViewById(R.id.btn_update_install);

        String current = currentVersionName();
        String next = info.versionName.isEmpty() ? "новая версия" : info.versionName;
        tvVersion.setText(current.isEmpty() ? next : current + " → " + next);
        if (info.notes.isEmpty()) {
            tvNotes.setVisibility(View.GONE);
        } else {
            tvNotes.setText(info.notes);
        }

        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        btnLater.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnInstall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                requestUpdate(info);
            }
        });
        dialog.show();
    }

    private void requestUpdate(final Updater.UpdateInfo info) {
        if (!getPackageManager().canRequestPackageInstalls()) {
            pendingUpdate = info;
            waitingForInstallPermission = true;
            Toast.makeText(this, "Разрешите установку из этого источника", Toast.LENGTH_SHORT).show();
            openInstallSettings();
            return;
        }
        startDownload(info);
    }

    private void openInstallSettings() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + getPackageName()));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Откройте настройки и разрешите установку", Toast.LENGTH_LONG).show();
        }
    }

    private void startDownload(final Updater.UpdateInfo info) {
        pendingUpdate = null;
        View content = getLayoutInflater().inflate(R.layout.dialog_download, null);
        final TextView tvVersion = content.findViewById(R.id.tv_download_version);
        final ImageView ivProgress = content.findViewById(R.id.download_progress);
        final String versionLabel = info.versionName.isEmpty() ? "" : "Версия " + info.versionName;
        tvVersion.setText(versionLabel);

        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        styleDialog(dialog);
        dialog.show();
        downloadDialog = dialog;

        final File apk = UpdateFileProvider.apkFile(this);
        Updater.download(info.apkUrl, apk, new Updater.DownloadCallback() {
            private boolean alive() {
                return !isFinishing() && !isDestroyed();
            }

            @Override
            public void onProgress(int percent) {
                if (!alive()) {
                    return;
                }
                tvVersion.setText(versionLabel.isEmpty()
                        ? percent + "%"
                        : versionLabel + " · " + percent + "%");
                ivProgress.setImageLevel(percent * 100);
            }

            @Override
            public void onDone(File file) {
                if (downloadDialog != null) {
                    downloadDialog.dismiss();
                    downloadDialog = null;
                }
                if (!alive()) {
                    return;
                }
                if (!isValidUpdate(file)) {
                    Toast.makeText(MainActivity.this, "Файл обновления повреждён", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!getPackageManager().canRequestPackageInstalls()) {
                    pendingUpdate = info;
                    waitingForInstallPermission = true;
                    openInstallSettings();
                    return;
                }
                installApk();
            }

            @Override
            public void onError() {
                if (downloadDialog != null) {
                    downloadDialog.dismiss();
                    downloadDialog = null;
                }
                if (!alive()) {
                    return;
                }
                Toast.makeText(MainActivity.this, "Не удалось скачать обновление", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @SuppressWarnings("deprecation")
    private boolean isValidUpdate(File file) {
        if (file == null || !file.exists() || file.length() == 0) {
            return false;
        }
        PackageInfo info = getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(), 0);
        if (info == null) {
            return false;
        }
        return getPackageName().equals(info.packageName)
                && info.versionCode > currentVersionCode();
    }

    private void installApk() {
        Uri uri = new Uri.Builder()
                .scheme("content")
                .authority(getPackageName() + ".updates")
                .appendPath("update.apk")
                .build();
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setClipData(ClipData.newRawUri("update", uri));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось запустить установку", Toast.LENGTH_SHORT).show();
        }
    }

    private void afterEdit() {
        render();
        ScheduleWidgetProvider.updateAll(this);
        ScheduleWidgetProvider.scheduleNext(this);
    }
}
