package com.example.gimnazia;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class MainActivity extends Activity {

    private static final String[] FULL_DAYS = {
            "Воскресенье", "Понедельник", "Вторник", "Среда",
            "Четверг", "Пятница", "Суббота"
    };
    private static final String[] SHORT_DAYS = {
            "Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"
    };

    private static final String PREFS_SHARED = "gimnazia_shared";
    private static final long SYNC_INTERVAL = 120_000L;
    private static final int REQUEST_NOTIFICATIONS = 4100;
    private static final int REQUEST_RECORD_AUDIO = 4101;

    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd.MM.yyyy", new Locale("ru"));
    private final SimpleDateFormat shortDateFmt = new SimpleDateFormat("dd.MM", new Locale("ru"));
    private final Handler handler = new Handler(Looper.getMainLooper());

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
    private TextView btnReset;
    private Updater.UpdateInfo pendingUpdate;
    private boolean waitingForInstallPermission;
    private boolean pendingFloatingStart;
    private Dialog downloadDialog;
    private Dialog menuDialog;
    private Dialog loginDialog;
    private Dialog themeDialog;
    private Dialog broadcastDialog;
    private View settingsView;
    private View classesView;
    private boolean notificationPermissionRequested;

    private boolean isAdmin;
    private boolean syncInFlight;
    private boolean polling;
    private boolean pendingRealtimeSync;
    private long lastLocalSaveAt;
    private long skipServerApplyUntil;
    private int secretTapCount;
    private long lastSecretTapAt;

    private ESchoolsScheduleRepository diaryRepo;
    private ESchoolsScheduleRepository.Day diaryDay;
    private String diaryLoadedKey;
    private String diaryLoadingKey;
    private String diaryFailedKey;
    private long diaryFailedAt;
    private int diaryRequestId;

    private final RealtimeClient.Listener realtimeListener = new RealtimeClient.Listener() {
        @Override
        public void onRealtimeChange() {
            handler.post(new Runnable() {
                @Override
                public void run() {
                    handleRealtimeChange();
                }
            });
        }
    };

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!polling) {
                return;
            }
            syncNow(false);
            handler.postDelayed(this, SYNC_INTERVAL);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        setContentView(R.layout.activity_main);
        try {
            BroadcastService.start(this);
        } catch (Exception ignored) {
        }
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        viewDate = ScheduleData.now();
        isAdmin = SupabaseClient.isAdmin(this);
        selectedClass = sharedPrefs().getString("selected_class", ScheduleData.CLASSES[0]);
        diaryRepo = new ESchoolsScheduleRepository(this);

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
        btnReset = findViewById(R.id.btn_reset);

        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });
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
        boolean wasAdmin = isAdmin;
        isAdmin = SupabaseClient.isAdmin(this);
        render();
        if (wasAdmin != isAdmin) {
            refreshSettingsIfOpen();
        }
        ScheduleWidgetProvider.updateAll(this);
        requestNotificationPermissionIfNeeded();
        pendingRealtimeSync = false;
        startPolling();
        RealtimeClient.start(realtimeListener);
        syncNow(false);
        if (waitingForInstallPermission) {
            waitingForInstallPermission = false;
            if (pendingUpdate != null && getPackageManager().canRequestPackageInstalls()) {
                startDownload(pendingUpdate);
            }
        }
        if (pendingFloatingStart) {
            pendingFloatingStart = false;
            if (Settings.canDrawOverlays(this)) {
                openFloatingWindow();
            } else {
                Toast.makeText(this,
                        "Разрешите «Поверх других приложений» для плавающего окна",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            boolean granted = grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                openFloatingWindow();
            } else {
                Toast.makeText(this,
                        "Без микрофона голосовая команда работать не будет",
                        Toast.LENGTH_LONG).show();
                startFloatingWindow();
            }
        }
    }

    @Override
    protected void onPause() {
        RealtimeClient.stop();
        pendingRealtimeSync = false;
        polling = false;
        handler.removeCallbacks(pollRunnable);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        RealtimeClient.stop();
        pendingRealtimeSync = false;
        polling = false;
        handler.removeCallbacks(pollRunnable);
        if (diaryRepo != null) {
            diaryRepo.shutdown();
        }
        if (downloadDialog != null && downloadDialog.isShowing()) {
            downloadDialog.dismiss();
        }
        if (menuDialog != null && menuDialog.isShowing()) {
            menuDialog.dismiss();
        }
        if (loginDialog != null && loginDialog.isShowing()) {
            loginDialog.dismiss();
        }
        if (themeDialog != null && themeDialog.isShowing()) {
            themeDialog.dismiss();
        }
        if (broadcastDialog != null && broadcastDialog.isShowing()) {
            broadcastDialog.dismiss();
        }
        super.onDestroy();
    }

    private void applyInsets() {
        final View root = findViewById(R.id.root);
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

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private void applyMainTheme() {
        View root = findViewById(R.id.root);
        if (root != null) {
            root.setBackgroundColor(ThemeManager.ink(this));
        }
        ImageView settings = findViewById(R.id.btn_settings);
        settings.setColorFilter(ThemeManager.textSecondary(this));
        ImageView prev = findViewById(R.id.btn_prev);
        prev.setColorFilter(ThemeManager.textSecondary(this));
        ImageView next = findViewById(R.id.btn_next);
        next.setColorFilter(ThemeManager.textSecondary(this));

        TextView headerTitle = findViewById(R.id.tv_header_title);
        headerTitle.setTextColor(ThemeManager.textPrimary(this));
        tvDay.setTextColor(ThemeManager.textPrimary(this));
        tvDate.setTextColor(ThemeManager.textMuted(this));
        btnToday.setTextColor(ThemeManager.accent(this));
        tvHeroClass.setTextColor(ThemeManager.textSecondary(this));
        tvHeroTitle.setTextColor(ThemeManager.textPrimary(this));
        tvHeroMeta.setTextColor(ThemeManager.textSecondary(this));
        ivHeroProgress.setColorFilter(ThemeManager.accent(this));

        View hero = findViewById(R.id.hero);
        hero.setBackground(ThemeManager.boardBg(this));
        TextView sectionTitle = findViewById(R.id.tv_section_title);
        sectionTitle.setTextColor(ThemeManager.textPrimary(this));
        tvCount.setTextColor(ThemeManager.textMuted(this));

        btnAdd.setBackground(ThemeManager.primaryButtonBg(this));
        btnAdd.setTextColor(ThemeManager.onPrimary(this));
        btnReset.setBackground(ThemeManager.ghostButtonBg(this));
        btnReset.setTextColor(ThemeManager.textSecondary(this));
    }

    private void ensureSelectedClass() {
        List<String> visible = ScheduleData.getVisibleClasses(this);
        if (!visible.contains(selectedClass)) {
            selectedClass = visible.isEmpty() ? ScheduleData.CLASSES[0] : visible.get(0);
        }
    }

    private boolean canEditSelectedClass() {
        return !diaryApplies()
                && (isAdmin || ScheduleData.isCustomClass(this, selectedClass));
    }

    private String diaryDateKey() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Europe/Minsk"));
        return format.format(viewDate.getTime());
    }

    private boolean diaryApplies() {
        if (diaryDay == null || diaryDay.dateKey == null || diaryRepo == null) {
            return false;
        }
        if (currentDayKey() == null) {
            return false;
        }
        String day = diaryDateKey();
        if (!day.equals(diaryDay.dateKey)) {
            return false;
        }
        String cls = diaryDay.classNumber;
        if (cls == null || !cls.equalsIgnoreCase(selectedClass)) {
            return false;
        }
        String token = diaryRepo.currentToken();
        return token != null && (day + "|" + token).equals(diaryLoadedKey);
    }

    private void requestDiaryLoad() {
        String day = currentDayKey() == null ? null : diaryDateKey();
        String token = diaryRepo == null ? null : diaryRepo.currentToken();
        if (day == null || token == null) {
            diaryDay = null;
            diaryLoadedKey = null;
            diaryLoadingKey = null;
            diaryFailedKey = null;
            diaryRequestId++;
            return;
        }
        final String key = day + "|" + token;
        if (key.equals(diaryLoadedKey) || key.equals(diaryLoadingKey)) {
            return;
        }
        if (key.equals(diaryFailedKey) && System.currentTimeMillis() - diaryFailedAt < 15000L) {
            return;
        }
        diaryLoadingKey = key;
        final int requestId = ++diaryRequestId;
        diaryRepo.load(day, new ESchoolsScheduleRepository.Callback() {
            @Override
            public void onResult(ESchoolsScheduleRepository.Day result, boolean sessionExpired) {
                if (requestId != diaryRequestId) {
                    return;
                }
                diaryLoadingKey = null;
                if (result != null) {
                    diaryDay = result;
                    String resultToken = diaryRepo.currentToken();
                    diaryLoadedKey = resultToken == null ? key : result.dateKey + "|" + resultToken;
                    diaryFailedKey = null;
                } else {
                    diaryDay = null;
                    diaryLoadedKey = null;
                    diaryFailedKey = key;
                    diaryFailedAt = System.currentTimeMillis();
                }
                if (!isFinishing() && !isDestroyed()) {
                    render();
                }
            }
        });
    }

    private void saveSelectedClass() {
        sharedPrefs().edit().putString("selected_class", selectedClass).apply();
    }

    private void render() {
        ensureSelectedClass();
        applyMainTheme();
        renderClassBar();
        renderDayHeader();
        requestDiaryLoad();
        renderHero();
        renderSectionAndList();
        updateActionButtons();
    }

    private void renderClassBar() {
        classBar.removeAllViews();
        List<String> classes = ScheduleData.getVisibleClasses(this);
        for (int i = 0; i < classes.size(); i++) {
            final String cls = classes.get(i);
            boolean selected = cls.equals(selectedClass);
            TextView chip = new TextView(this);
            chip.setText(cls);
            chip.setTextSize(15);
            chip.setTypeface(medium);
            chip.setGravity(Gravity.CENTER);
            chip.setIncludeFontPadding(false);
            chip.setMinWidth(dp(76));
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setBackground(ThemeManager.chipBg(this, selected));
            chip.setTextColor(selected
                    ? ThemeManager.textPrimary(this) : ThemeManager.textSecondary(this));
            chip.setClickable(true);
            chip.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
            if (i > 0) {
                lp.setMarginStart(dp(8));
            }
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedClass = cls;
                    saveSelectedClass();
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
        if (diaryApplies()) {
            renderDiaryHero();
            return;
        }
        String day = currentDayKey();
        int dow = viewDate.get(Calendar.DAY_OF_WEEK) - 1;
        tvHeroClass.setText(selectedClass);
        int progress = 0;

        if (day == null) {
            tvHeroStatus.setText("Выходной");
            tvHeroStatus.setTextColor(ThemeManager.textMuted(this));
            tvHeroTitle.setText("Уроков нет");
            tvHeroMeta.setText("Ближайшие уроки — в понедельник");
        } else if (sameDay(viewDate, ScheduleData.now())) {
            List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(this, selectedClass, day);
            ScheduleData.ClassState state = findState(selectedClass);
            String status = state != null ? state.status : "";
            String subject = state != null ? state.subject : "";
            String meta = state != null ? state.meta : "";
            int statusColor = ThemeManager.accent(this);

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
                statusColor = ThemeManager.textSecondary(this);
            } else if ("СВОБОДНО".equals(status)) {
                tvHeroStatus.setText("Свободно");
                statusColor = ThemeManager.textSecondary(this);
            } else if ("ВЫХОДНОЙ".equals(status)) {
                tvHeroStatus.setText("Выходной");
                statusColor = ThemeManager.textMuted(this);
            } else if (status.isEmpty()) {
                tvHeroStatus.setText(FULL_DAYS[dow]);
                statusColor = ThemeManager.textSecondary(this);
            } else {
                tvHeroStatus.setText(sentence(status));
                statusColor = ThemeManager.textSecondary(this);
            }

            tvHeroStatus.setTextColor(statusColor);
            tvHeroTitle.setText(subject.isEmpty() ? "Уроков нет" : subject);
            tvHeroMeta.setText(lessons.isEmpty() ? "" : meta);
        } else {
            List<ScheduleData.Lesson> lessons = ScheduleData.getLessons(this, selectedClass, day);
            tvHeroStatus.setText(FULL_DAYS[dow]);
            tvHeroStatus.setTextColor(ThemeManager.textSecondary(this));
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

    private String diaryRoom(String room) {
        if (room == null || room.isEmpty() || "—".equals(room)) {
            return "";
        }
        return "каб. " + room;
    }

    private String diaryLeft(int totalMin) {
        if (totalMin < 60) {
            return totalMin + " мин";
        }
        int h = totalMin / 60;
        int m = totalMin % 60;
        return m == 0 ? h + " ч" : h + " ч " + m + " мин";
    }

    private void renderDiaryHero() {
        tvHeroClass.setText(selectedClass);
        List<ESchoolsScheduleRepository.Lesson> lessons = diaryDay.lessons;
        int dow = viewDate.get(Calendar.DAY_OF_WEEK) - 1;
        int progress = 0;
        int statusColor = ThemeManager.textSecondary(this);

        if (sameDay(viewDate, ScheduleData.now())) {
            if (lessons.isEmpty()) {
                tvHeroStatus.setText("Свободно");
                tvHeroStatus.setTextColor(ThemeManager.textMuted(this));
                tvHeroTitle.setText("Уроков нет");
                tvHeroMeta.setText("");
            } else {
                Calendar now = ScheduleData.now();
                int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
                ESchoolsScheduleRepository.Lesson current = null;
                int currentIndex = -1;
                for (int i = 0; i < lessons.size(); i++) {
                    ESchoolsScheduleRepository.Lesson l = lessons.get(i);
                    if (nowMin >= l.startMin && nowMin < l.endMin) {
                        current = l;
                        currentIndex = i;
                        break;
                    }
                }
                ESchoolsScheduleRepository.Lesson first = lessons.get(0);
                ESchoolsScheduleRepository.Lesson last = lessons.get(lessons.size() - 1);
                String status;
                String title;
                String meta;
                if (current != null) {
                    statusColor = ThemeManager.accent(this);
                    status = "Сейчас · " + (currentIndex + 1) + " урок";
                    title = current.subject;
                    String left = diaryLeft(current.endMin - nowMin);
                    String room = diaryRoom(current.room);
                    meta = room.isEmpty() ? left : room + " · " + left;
                    int duration = current.endMin - current.startMin;
                    if (duration > 0) {
                        progress = Math.max(0, Math.min(100,
                                (nowMin - current.startMin) * 100 / duration));
                    }
                } else if (nowMin < first.startMin) {
                    status = "До начала";
                    title = first.subject;
                    String room = diaryRoom(first.room);
                    String left = first.start + " · через " + diaryLeft(first.startMin - nowMin);
                    meta = room.isEmpty() ? left : room + " · " + left;
                } else if (nowMin >= last.endMin) {
                    status = "После уроков";
                    statusColor = ThemeManager.textSecondary(this);
                    title = "Уроки закончились";
                    meta = pluralLessons(lessons.size()) + " · до " + last.end;
                } else {
                    status = "Перемена";
                    title = "Перемена";
                    meta = "";
                    for (int i = 0; i < lessons.size() - 1; i++) {
                        ESchoolsScheduleRepository.Lesson a = lessons.get(i);
                        ESchoolsScheduleRepository.Lesson b = lessons.get(i + 1);
                        if (nowMin >= a.endMin && nowMin < b.startMin) {
                            title = "После " + (i + 1) + "-го урока";
                            meta = (i + 2) + "-й в " + b.start
                                    + " · до звонка " + diaryLeft(b.startMin - nowMin);
                            break;
                        }
                    }
                }
                tvHeroStatus.setText(status);
                tvHeroStatus.setTextColor(statusColor);
                tvHeroTitle.setText(title);
                tvHeroMeta.setText(meta);
            }
        } else {
            tvHeroStatus.setText(FULL_DAYS[dow]);
            statusColor = ThemeManager.textSecondary(this);
            if (lessons.isEmpty()) {
                tvHeroTitle.setText("Уроков нет");
                tvHeroMeta.setText("");
            } else {
                ESchoolsScheduleRepository.Lesson first = lessons.get(0);
                ESchoolsScheduleRepository.Lesson last = lessons.get(lessons.size() - 1);
                tvHeroTitle.setText(pluralLessons(lessons.size()));
                tvHeroMeta.setText(first.start + "–" + last.end);
            }
            tvHeroStatus.setTextColor(statusColor);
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
        if (diaryApplies()) {
            renderDiaryList();
            return;
        }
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
            TextView tvMark = row.findViewById(R.id.tv_mark);
            TextView tvHomework = row.findViewById(R.id.tv_homework);
            if (tvMark != null) {
                tvMark.setVisibility(View.GONE);
            }
            if (tvHomework != null) {
                tvHomework.setVisibility(View.GONE);
            }

            boolean isCurrent = i == current;
            row.setActivated(isCurrent);
            row.setBackground(ThemeManager.rowBg(this, isCurrent));
            row.setForeground(ThemeManager.rowForeground(this));
            tvStart.setTextColor(ThemeManager.textSecondary(this));
            tvEnd.setTextColor(ThemeManager.textMuted(this));
            tvSubject.setTextColor(ThemeManager.textPrimary(this));
            tvRoom.setTextColor(ThemeManager.textMuted(this));
            tvNow.setTextColor(ThemeManager.accent(this));
            ivProgress.setColorFilter(ThemeManager.accent(this));
            boolean editable = canEditSelectedClass();
            row.setClickable(editable);
            row.setFocusable(editable);
            tvNow.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
            if (isCurrent) {
                ivProgress.setVisibility(View.VISIBLE);
                ivProgress.setImageLevel(lessonProgress(i, bells) * 100);
            } else {
                ivProgress.setVisibility(View.INVISIBLE);
                ivProgress.setImageLevel(0);
            }

            if (editable) {
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showEditDialog(index);
                    }
                });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            list.addView(row, lp);
        }
    }

    private int currentDiaryIndex(List<ESchoolsScheduleRepository.Lesson> lessons) {
        if (!sameDay(viewDate, ScheduleData.now())) {
            return -1;
        }
        Calendar now = ScheduleData.now();
        int minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        for (int i = 0; i < lessons.size(); i++) {
            ESchoolsScheduleRepository.Lesson l = lessons.get(i);
            if (minutes >= l.startMin && minutes < l.endMin) {
                return i;
            }
        }
        return -1;
    }

    private int diaryLessonProgress(ESchoolsScheduleRepository.Lesson lesson) {
        Calendar now = ScheduleData.now();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        if (nowMin <= lesson.startMin) {
            return 0;
        }
        if (nowMin >= lesson.endMin) {
            return 100;
        }
        int duration = lesson.endMin - lesson.startMin;
        if (duration <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(100, (nowMin - lesson.startMin) * 100 / duration));
    }

    private void renderDiaryList() {
        if (diaryDay == null) {
            tvCount.setText("0");
            addEmptyCard();
            return;
        }
        List<ESchoolsScheduleRepository.Lesson> lessons = diaryDay.lessons;
        tvCount.setText(lessons.isEmpty() ? "0" : pluralLessons(lessons.size()));
        if (lessons.isEmpty()) {
            addEmptyCard();
            return;
        }
        int current = currentDiaryIndex(lessons);
        for (int i = 0; i < lessons.size(); i++) {
            final ESchoolsScheduleRepository.Lesson lesson = lessons.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_lesson, list, false);
            TextView tvStart = row.findViewById(R.id.tv_start);
            TextView tvEnd = row.findViewById(R.id.tv_end);
            TextView tvSubject = row.findViewById(R.id.tv_subject);
            TextView tvRoom = row.findViewById(R.id.tv_room);
            TextView tvNow = row.findViewById(R.id.tv_now);
            TextView tvMark = row.findViewById(R.id.tv_mark);
            TextView tvHomework = row.findViewById(R.id.tv_homework);
            ImageView ivProgress = row.findViewById(R.id.iv_progress);

            tvStart.setText(lesson.start);
            tvEnd.setText(lesson.end);
            tvSubject.setText(lesson.subject);
            String room = diaryRoom(lesson.room);
            tvRoom.setText(room.isEmpty() ? "—" : room);

            if (lesson.mark == null || lesson.mark.isEmpty()) {
                tvMark.setVisibility(View.GONE);
            } else {
                tvMark.setVisibility(View.VISIBLE);
                tvMark.setText("ABSENT".equalsIgnoreCase(lesson.markKind)
                        ? "Пропуск" : "Оценка " + lesson.mark);
                tvMark.setTextColor(ThemeManager.accent(this));
            }
            if (lesson.homework == null || lesson.homework.isEmpty()) {
                tvHomework.setVisibility(View.GONE);
            } else {
                tvHomework.setVisibility(View.VISIBLE);
                tvHomework.setText("ДЗ: " + lesson.homework);
                tvHomework.setTextColor(ThemeManager.textSecondary(this));
            }

            boolean isCurrent = i == current;
            row.setActivated(isCurrent);
            row.setBackground(ThemeManager.rowBg(this, isCurrent));
            row.setForeground(ThemeManager.rowForeground(this));
            tvStart.setTextColor(ThemeManager.textSecondary(this));
            tvEnd.setTextColor(ThemeManager.textMuted(this));
            tvSubject.setTextColor(ThemeManager.textPrimary(this));
            tvRoom.setTextColor(ThemeManager.textMuted(this));
            tvNow.setTextColor(ThemeManager.accent(this));
            ivProgress.setColorFilter(ThemeManager.accent(this));
            row.setClickable(false);
            row.setFocusable(false);
            tvNow.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
            if (isCurrent) {
                ivProgress.setVisibility(View.VISIBLE);
                ivProgress.setImageLevel(diaryLessonProgress(lesson) * 100);
            } else {
                ivProgress.setVisibility(View.INVISIBLE);
                ivProgress.setImageLevel(0);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            list.addView(row, lp);
        }
    }

    private void addEmptyCard() {
        TextView tv = new TextView(this);
        tv.setText(canEditSelectedClass()
                ? "Нажмите «Добавить урок»" : "На этот день уроков нет");
        tv.setTextSize(15);
        tv.setTextColor(ThemeManager.textMuted(this));
        tv.setBackground(ThemeManager.rowBg(this, false));
        tv.setPadding(dp(20), dp(20), dp(20), dp(20));
        list.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void updateActionButtons() {
        boolean custom = ScheduleData.isCustomClass(this, selectedClass);
        boolean editable = canEditSelectedClass();
        btnReset.setVisibility(isAdmin && !custom && !diaryApplies() ? View.VISIBLE : View.GONE);
        btnAdd.setVisibility(editable ? View.VISIBLE : View.GONE);
        if (!editable) {
            btnAdd.setEnabled(false);
            btnAdd.setClickable(false);
            return;
        }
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

    private View styledContent(int layout) {
        View content = getLayoutInflater().inflate(layout, null);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View card = ((ViewGroup) content).getChildAt(0);
            if (card instanceof LinearLayout) {
                card.setBackground(ThemeManager.dialogBg(this));
            }
        }
        styleEditTexts(content);
        ThemeManager.applyTexts(content);
        return content;
    }

    private void styleEditTexts(View root) {
        if (root instanceof EditText) {
            EditText et = (EditText) root;
            et.setBackground(ThemeManager.inputBg(this));
            et.setTextColor(ThemeManager.textPrimary(this));
            et.setHintTextColor(ThemeManager.textMuted(this));
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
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
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.dimAmount = 0.6f;
        window.setAttributes(lp);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    }

    private String versionLabel() {
        String name = currentVersionName();
        return "Версия " + (name.isEmpty() ? String.valueOf(currentVersionCode()) : name)
                + " (" + currentVersionCode() + ")";
    }

    private void registerSecretTap(TextView target) {
        target.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSecretTap();
            }
        });
    }

    private void handleSecretTap() {
        long now = System.currentTimeMillis();
        if (now - lastSecretTapAt > 2500L) {
            secretTapCount = 0;
        }
        lastSecretTapAt = now;
        secretTapCount++;
        if (secretTapCount >= 10) {
            secretTapCount = 0;
            if (SupabaseClient.isAdmin(MainActivity.this)) {
                Toast.makeText(MainActivity.this, "Вы уже администратор",
                        Toast.LENGTH_SHORT).show();
            } else {
                if (menuDialog != null && menuDialog.isShowing()) {
                    menuDialog.dismiss();
                    menuDialog = null;
                }
                if (loginDialog == null || !loginDialog.isShowing()) {
                    showLoginDialog();
                }
            }
        }
    }

    private SharedPreferences sharedPrefs() {
        return getApplicationContext().getSharedPreferences(PREFS_SHARED, MODE_PRIVATE);
    }

    private void startPolling() {
        if (polling) {
            return;
        }
        polling = true;
        handler.postDelayed(pollRunnable, SYNC_INTERVAL);
    }

    private void handleRealtimeChange() {
        if (!polling || isFinishing() || isDestroyed()) {
            return;
        }
        if (syncInFlight) {
            pendingRealtimeSync = true;
            return;
        }
        syncNow(false);
    }

    private void syncNow(final boolean userInitiated) {
        if (syncInFlight) {
            if (userInitiated) {
                Toast.makeText(this, "Синхронизация уже идёт", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (isFinishing() || isDestroyed()) {
            return;
        }
        syncInFlight = true;
        SupabaseClient.fetchShared(this, new SupabaseClient.SharedCallback() {
            @Override
            public void onSuccess(SupabaseClient.SharedData data) {
                syncInFlight = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                boolean changed = false;
                if (System.currentTimeMillis() >= skipServerApplyUntil) {
                    SharedPreferences sp = sharedPrefs();
                    boolean first = sp.getLong("last_sync_at", 0L) == 0L;
                    boolean scheduleChanged = first
                            || !data.scheduleUpdatedAt.equals(sp.getString("schedule_updated_at", ""));
                    boolean themeChanged = first
                            || !data.themeUpdatedAt.equals(sp.getString("theme_updated_at", ""));
                    if (scheduleChanged) {
                        boolean firstSyncWithEmptyServer =
                                first && data.schedule.length() == 0;
                        if (!firstSyncWithEmptyServer) {
                            ScheduleData.importJson(MainActivity.this, data.schedule);
                            changed = true;
                        }
                        sp.edit().putString("schedule_updated_at", data.scheduleUpdatedAt).apply();
                    }
                    if (themeChanged) {
                        ThemeManager.applyServerTokens(MainActivity.this, data.theme);
                        sp.edit().putString("theme_updated_at", data.themeUpdatedAt).apply();
                        changed = true;
                    }
                    sp.edit().putLong("last_sync_at", System.currentTimeMillis()).apply();
                }
                if (isAdmin && data.schedule.length() == 0) {
                    saveScheduleToServer();
                }
                if (changed) {
                    render();
                    ScheduleWidgetProvider.updateAll(MainActivity.this);
                    ScheduleWidgetProvider.scheduleNext(MainActivity.this);
                }
                if (userInitiated) {
                    Toast.makeText(MainActivity.this, "Синхронизация завершена",
                            Toast.LENGTH_SHORT).show();
                }
                if (pendingRealtimeSync) {
                    pendingRealtimeSync = false;
                    syncNow(false);
                }
            }

            @Override
            public void onError() {
                syncInFlight = false;
                pendingRealtimeSync = false;
                if (!isFinishing() && !isDestroyed() && userInitiated) {
                    Toast.makeText(MainActivity.this, "Не удалось связаться с сервером",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void saveScheduleToServer() {
        if (!isAdmin) {
            return;
        }
        final JSONObject data = ScheduleData.toJson(this);
        final long now = System.currentTimeMillis();
        lastLocalSaveAt = now;
        skipServerApplyUntil = now + 15_000L;
        SupabaseClient.saveSchedule(this, data, new SupabaseClient.SaveCallback() {
            @Override
            public void onSuccess(String updatedAt) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                lastLocalSaveAt = System.currentTimeMillis();
                skipServerApplyUntil = lastLocalSaveAt + 3000L;
                if (!updatedAt.isEmpty()) {
                    sharedPrefs().edit().putString("schedule_updated_at", updatedAt).apply();
                }
            }

            @Override
            public void onError() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                lastLocalSaveAt = System.currentTimeMillis();
                skipServerApplyUntil = lastLocalSaveAt + 15_000L;
                Toast.makeText(MainActivity.this,
                        "Не удалось сохранить расписание на сервере. Проверьте связь.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showSettings() {
        if (settingsView != null) {
            return;
        }
        isAdmin = SupabaseClient.isAdmin(this);
        String name = currentVersionName();
        String shortVersion = name.isEmpty()
                ? String.valueOf(currentVersionCode()) : name;
        String fullVersion = shortVersion + " (" + currentVersionCode() + ")";
        settingsView = new IosSettingsScreen(this, isAdmin, shortVersion, fullVersion,
                new IosSettingsScreen.Listener() {
                    @Override
                    public void onOpenSchedule() {
                        hideSettings();
                    }

                    @Override
                    public void onOpenClasses() {
                        showClasses();
                    }

                    @Override
                    public void onOpenGdz() {
                        startActivity(new Intent(MainActivity.this, GdzActivity.class));
                    }

                    @Override
                    public void onOpenGpa() {
                        startActivity(new Intent(MainActivity.this, GpaActivity.class));
                    }

                    @Override
                    public void onOpenESchools() {
                        startActivity(new Intent(MainActivity.this, ESchoolsActivity.class));
                    }

                    @Override
                    public void onSync() {
                        syncNow(true);
                    }

                    @Override
                    public void onOpenNotifications() {
                        openNotificationSettings();
                    }

                    @Override
                    public void onAddToHome() {
                        addToHomeScreen();
                    }

                    @Override
                    public void onOpenFloating() {
                        openFloatingWindow();
                    }

                    @Override
                    public void onOpenUpdates() {
                        showAboutDialog();
                    }

                    @Override
                    public void onOpenTheme() {
                        showThemeDialog();
                    }

                    @Override
                    public void onOpenBroadcast() {
                        showBroadcastDialog();
                    }

                    @Override
                    public void onResetSchedule() {
                        showResetDialog();
                    }

                    @Override
                    public void onLogout() {
                        SupabaseClient.signOut(MainActivity.this);
                        isAdmin = false;
                        render();
                        refreshSettingsIfOpen();
                        Toast.makeText(MainActivity.this, "Выход из админки",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onVersionTap() {
                        handleSecretTap();
                    }
                }).getView();
        ViewGroup content = findViewById(android.R.id.content);
        content.addView(settingsView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void hideSettings() {
        if (settingsView == null) {
            return;
        }
        ViewParent parent = settingsView.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(settingsView);
        }
        settingsView = null;
    }

    private void showClasses() {
        if (classesView != null) {
            return;
        }
        classesView = new IosClassesScreen(this, new IosClassesScreen.Listener() {
            @Override
            public void onBack() {
                hideClasses();
            }

            @Override
            public void onClassesChanged() {
                render();
                ScheduleWidgetProvider.updateAll(MainActivity.this);
                ScheduleWidgetProvider.scheduleNext(MainActivity.this);
            }

            @Override
            public void onOpenClass(String cls) {
                hideClasses();
                hideSettings();
                selectedClass = cls;
                saveSelectedClass();
                render();
            }
        }).getView();
        ViewGroup content = findViewById(android.R.id.content);
        content.addView(classesView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void hideClasses() {
        if (classesView == null) {
            return;
        }
        ViewParent parent = classesView.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(classesView);
        }
        classesView = null;
    }

    private void refreshSettingsIfOpen() {
        if (settingsView == null) {
            return;
        }
        hideSettings();
        showSettings();
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception ignored) {
                Toast.makeText(this, "Не удалось открыть настройки уведомлений",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void addToHomeScreen() {
        try {
            ComponentName provider = new ComponentName(this, ScheduleWidgetProvider.class);
            AppWidgetManager widgetManager = AppWidgetManager.getInstance(this);
            if (widgetManager != null && widgetManager.isRequestPinAppWidgetSupported()) {
                boolean requested = widgetManager.requestPinAppWidget(provider, null, null);
                if (requested) {
                    Toast.makeText(this, "Подтвердите добавление на рабочем столе",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        } catch (Exception ignored) {
        }
        try {
            ShortcutManager shortcutManager =
                    (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
            if (shortcutManager != null && shortcutManager.isRequestPinShortcutSupported()) {
                Intent launch = new Intent(this, MainActivity.class)
                        .setAction(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER);
                ShortcutInfo shortcut = new ShortcutInfo.Builder(this, "gimnazia_main")
                        .setShortLabel("Gimnazia")
                        .setLongLabel("Gimnazia — расписание")
                        .setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
                        .setIntent(launch)
                        .build();
                if (shortcutManager.requestPinShortcut(shortcut, null)) {
                    Toast.makeText(this, "Подтвердите добавление на рабочем столе",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        } catch (Exception ignored) {
        }
        showAddToHomeHelp();
    }

    private void openFloatingWindow() {
        if (FloatingWindowService.isActive()) {
            hideSettings();
            Toast.makeText(this, "Плавающее окно уже открыто",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            pendingFloatingStart = true;
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                Toast.makeText(this,
                        "Разрешите «Поверх других приложений» и вернитесь в приложение",
                        Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                pendingFloatingStart = false;
                Toast.makeText(this,
                        "Не удалось открыть настройки разрешения",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO);
            return;
        }
        startFloatingWindow();
    }

    private void startFloatingWindow() {
        try {
            FloatingWindowService.show(this);
            hideSettings();
            Toast.makeText(this, "Плавающее окно запущено",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось запустить плавающее окно",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showAddToHomeHelp() {
        View content = styledContent(R.layout.dialog_home_help);
        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        content.findViewById(R.id.btn_home_ok).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                    }
                });
        dialog.show();
    }

    @Override
    public void onBackPressed() {
        if (classesView != null) {
            hideClasses();
            return;
        }
        if (settingsView != null) {
            hideSettings();
            return;
        }
        super.onBackPressed();
    }

    private void showMenuDialog() {
        if (menuDialog != null && menuDialog.isShowing()) {
            return;
        }
        View content = styledContent(R.layout.dialog_menu);
        TextView tvRole = content.findViewById(R.id.tv_menu_role);
        TextView tvVersion = content.findViewById(R.id.tv_menu_version);
        TextView btnGdz = content.findViewById(R.id.btn_menu_gdz);
        TextView btnAvg = content.findViewById(R.id.btn_menu_avg);
        TextView btnTheme = content.findViewById(R.id.btn_menu_theme);
        TextView btnBroadcast = content.findViewById(R.id.btn_menu_broadcast);
        TextView btnResetMenu = content.findViewById(R.id.btn_menu_reset);
        TextView btnLogout = content.findViewById(R.id.btn_menu_logout);
        View adminGroup = content.findViewById(R.id.menu_admin_group);

        tvRole.setText(isAdmin ? "Администратор" : "Просмотр");
        tvVersion.setText(versionLabel());
        registerSecretTap(tvVersion);
        int adminVisibility = isAdmin ? View.VISIBLE : View.GONE;
        adminGroup.setVisibility(adminVisibility);
        btnTheme.setVisibility(adminVisibility);
        btnBroadcast.setVisibility(adminVisibility);
        btnResetMenu.setVisibility(adminVisibility);
        btnLogout.setVisibility(adminVisibility);

        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        menuDialog = dialog;
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialogInterface) {
                if (menuDialog == dialog) {
                    menuDialog = null;
                }
            }
        });

        btnGdz.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                startActivity(new Intent(MainActivity.this, GdzActivity.class));
            }
        });
        btnAvg.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                startActivity(new Intent(MainActivity.this, GpaActivity.class));
            }
        });
        content.findViewById(R.id.btn_menu_sync).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                syncNow(true);
            }
        });
        btnTheme.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showThemeDialog();
            }
        });
        btnBroadcast.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showBroadcastDialog();
            }
        });
        btnResetMenu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showResetDialog();
            }
        });
        content.findViewById(R.id.btn_menu_updates).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showAboutDialog();
            }
        });
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                SupabaseClient.signOut(MainActivity.this);
                isAdmin = false;
                render();
                refreshSettingsIfOpen();
                Toast.makeText(MainActivity.this, "Выход из админки", Toast.LENGTH_SHORT).show();
            }
        });
        content.findViewById(R.id.btn_menu_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.show();
    }

    private void showLoginDialog() {
        if (loginDialog != null && loginDialog.isShowing()) {
            return;
        }
        View content = styledContent(R.layout.dialog_login);
        final EditText etLogin = content.findViewById(R.id.et_login);
        final EditText etPassword = content.findViewById(R.id.et_password);
        final TextView tvError = content.findViewById(R.id.tv_login_error);
        final TextView btnSubmit = content.findViewById(R.id.btn_login_submit);
        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        loginDialog = dialog;
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialogInterface) {
                if (loginDialog == dialog) {
                    loginDialog = null;
                }
            }
        });
        content.findViewById(R.id.btn_login_cancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnSubmit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String login = etLogin.getText().toString().trim();
                final String password = etPassword.getText().toString();
                if (login.isEmpty() || password.isEmpty()) {
                    tvError.setText("Введите логин и пароль");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }
                tvError.setVisibility(View.GONE);
                btnSubmit.setEnabled(false);
                btnSubmit.setAlpha(0.4f);
                SupabaseClient.signIn(MainActivity.this, login, password,
                        new SupabaseClient.AuthCallback() {
                            @Override
                            public void onSuccess(String email) {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                btnSubmit.setEnabled(true);
                                btnSubmit.setAlpha(1f);
                                dialog.dismiss();
                                isAdmin = true;
                                render();
                                refreshSettingsIfOpen();
                                syncNow(true);
                                Toast.makeText(MainActivity.this, "Вход выполнен",
                                        Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                btnSubmit.setEnabled(true);
                                btnSubmit.setAlpha(1f);
                                tvError.setText(message);
                                tvError.setVisibility(View.VISIBLE);
                            }
                        });
            }
        });
        dialog.show();
    }

    private void showThemeDialog() {
        if (!isAdmin) {
            return;
        }
        if (themeDialog != null && themeDialog.isShowing()) {
            return;
        }
        View content = styledContent(R.layout.dialog_theme);
        final EditText[] fields = {
                content.findViewById(R.id.et_theme_ink),
                content.findViewById(R.id.et_theme_board),
                content.findViewById(R.id.et_theme_surface),
                content.findViewById(R.id.et_theme_text_primary),
                content.findViewById(R.id.et_theme_text_secondary),
                content.findViewById(R.id.et_theme_text_muted),
                content.findViewById(R.id.et_theme_accent),
                content.findViewById(R.id.et_theme_negative)
        };
        final String[] keys = {
                ThemeManager.K_INK, ThemeManager.K_BOARD, ThemeManager.K_SURFACE,
                ThemeManager.K_TEXT_PRIMARY, ThemeManager.K_TEXT_SECONDARY,
                ThemeManager.K_TEXT_MUTED, ThemeManager.K_ACCENT, ThemeManager.K_NEGATIVE
        };
        final String[] defaults = {
                "#11100E", "#1B1916", "#24211D", "#F4F0E7",
                "#C4BCAD", "#9C9486", "#FF6A35", "#FF8080"
        };
        JSONObject current = ThemeManager.currentTokens();
        for (int i = 0; i < fields.length; i++) {
            fields[i].setText(current.optString(keys[i], defaults[i]));
        }
        final TextView tvError = content.findViewById(R.id.tv_theme_error);
        final TextView btnSave = content.findViewById(R.id.btn_theme_save);
        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        themeDialog = dialog;
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialogInterface) {
                if (themeDialog == dialog) {
                    themeDialog = null;
                }
            }
        });
        content.findViewById(R.id.btn_theme_cancel).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                    }
                });
        content.findViewById(R.id.btn_theme_reset).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        for (int i = 0; i < fields.length; i++) {
                            fields[i].setText(defaults[i]);
                        }
                        tvError.setVisibility(View.GONE);
                    }
                });
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                JSONObject tokens = new JSONObject();
                boolean valid = true;
                for (int i = 0; i < fields.length; i++) {
                    String raw = fields[i].getText().toString().trim();
                    if (ThemeManager.parseHex(raw) == null) {
                        fields[i].setError("Формат #RRGGBB");
                        valid = false;
                        continue;
                    }
                    if (!raw.startsWith("#")) {
                        raw = "#" + raw;
                    }
                    try {
                        tokens.put(keys[i], raw.toUpperCase(new Locale("en")));
                    } catch (Exception e) {
                        valid = false;
                    }
                }
                if (!valid) {
                    tvError.setText("Проверьте цвета: нужен формат #RRGGBB");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }
                tvError.setVisibility(View.GONE);
                btnSave.setEnabled(false);
                btnSave.setAlpha(0.4f);
                final JSONObject toSave = tokens;
                skipServerApplyUntil = System.currentTimeMillis() + 15_000L;
                SupabaseClient.saveTheme(MainActivity.this, toSave,
                        new SupabaseClient.SaveCallback() {
                            @Override
                            public void onSuccess(String updatedAt) {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                btnSave.setEnabled(true);
                                btnSave.setAlpha(1f);
                                ThemeManager.applyServerTokens(MainActivity.this, toSave);
                                lastLocalSaveAt = System.currentTimeMillis();
                                skipServerApplyUntil = lastLocalSaveAt + 3000L;
                                if (!updatedAt.isEmpty()) {
                                    sharedPrefs().edit()
                                            .putString("theme_updated_at", updatedAt).apply();
                                }
                                dialog.dismiss();
                                render();
                                ScheduleWidgetProvider.updateAll(MainActivity.this);
                                ScheduleWidgetProvider.scheduleNext(MainActivity.this);
                                refreshSettingsIfOpen();
                                Toast.makeText(MainActivity.this,
                                        "Оформление сохранено", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError() {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                btnSave.setEnabled(true);
                                btnSave.setAlpha(1f);
                                tvError.setText("Не удалось сохранить. Проверьте связь и права администратора.");
                                tvError.setVisibility(View.VISIBLE);
                            }
                        });
            }
        });
        dialog.show();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || notificationPermissionRequested) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        notificationPermissionRequested = true;
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                REQUEST_NOTIFICATIONS);
    }

    private void showBroadcastDialog() {
        if (!isAdmin) {
            return;
        }
        if (broadcastDialog != null && broadcastDialog.isShowing()) {
            return;
        }
        View content = styledContent(R.layout.dialog_broadcast);
        final EditText etTitle = content.findViewById(R.id.et_broadcast_title);
        final EditText etMessage = content.findViewById(R.id.et_broadcast_message);
        final TextView tvStatus = content.findViewById(R.id.tv_broadcast_status);
        final TextView tvError = content.findViewById(R.id.tv_broadcast_error);
        final TextView btnSend = content.findViewById(R.id.btn_broadcast_send);
        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);
        broadcastDialog = dialog;
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialogInterface) {
                if (broadcastDialog == dialog) {
                    broadcastDialog = null;
                }
            }
        });

        tvError.setVisibility(View.GONE);
        tvStatus.setTextColor(ThemeManager.textSecondary(this));
        tvStatus.setText("Рассылка через Supabase. Сообщение получат устройства, где приложение запущено и разрешены уведомления.");
        btnSend.setEnabled(true);
        btnSend.setAlpha(1f);

        content.findViewById(R.id.btn_broadcast_cancel).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                    }
                });
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String title = etTitle.getText().toString().trim();
                if (title.isEmpty()) {
                    title = "Расписание";
                }
                final String message = etMessage.getText().toString().trim();
                if (message.isEmpty()) {
                    etMessage.setError("Введите текст сообщения");
                    etMessage.requestFocus();
                    return;
                }
                tvError.setVisibility(View.GONE);
                btnSend.setEnabled(false);
                btnSend.setAlpha(0.4f);
                SupabaseClient.sendBroadcast(MainActivity.this, title, message,
                        new SupabaseClient.SaveCallback() {
                            @Override
                            public void onSuccess(String id) {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                if (dialog.isShowing()) {
                                    dialog.dismiss();
                                }
                                Toast.makeText(MainActivity.this,
                                        "Рассылка отправлена", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError() {
                                if (isFinishing() || isDestroyed() || !dialog.isShowing()) {
                                    return;
                                }
                                btnSend.setEnabled(true);
                                btnSend.setAlpha(1f);
                                tvError.setTextColor(ThemeManager.negative(MainActivity.this));
                                tvError.setText("Не удалось отправить. Проверьте права администратора и интернет.");
                                tvError.setVisibility(View.VISIBLE);
                            }
                        });
            }
        });

        dialog.show();
    }

    private void showEditDialog(final int index) {
        if (!canEditSelectedClass()) {
            return;
        }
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

        View content = styledContent(R.layout.dialog_edit_lesson);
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

    private void afterEdit() {
        render();
        ScheduleWidgetProvider.updateAll(this);
        ScheduleWidgetProvider.scheduleNext(this);
        if (!ScheduleData.isCustomClass(this, selectedClass)) {
            saveScheduleToServer();
        }
    }

    private void showResetDialog() {
        if (!isAdmin) {
            return;
        }
        View content = styledContent(R.layout.dialog_confirm);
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

    private void showAboutDialog() {
        View content = styledContent(R.layout.dialog_about);
        TextView tvAppVersion = content.findViewById(R.id.tv_app_version);
        registerSecretTap(tvAppVersion);
        final TextView tvStatus = content.findViewById(R.id.tv_update_status);
        final TextView btnCheck = content.findViewById(R.id.btn_about_check);
        TextView btnClose = content.findViewById(R.id.btn_about_close);

        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        styleDialog(dialog);

        String versionName = currentVersionName();
        int versionCode = currentVersionCode();
        tvAppVersion.setText("Установлена версия "
                + (versionName.isEmpty() ? String.valueOf(versionCode) : versionName)
                + " (" + versionCode + ")");
        tvStatus.setText("Проверьте, доступна ли новая версия.");

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnCheck.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Updater.MANIFEST_URL.isEmpty()) {
                    tvStatus.setTextColor(ThemeManager.negative(MainActivity.this));
                    tvStatus.setText("Не удалось проверить обновления. Попробуйте ещё раз.");
                    return;
                }
                btnCheck.setEnabled(false);
                btnCheck.setAlpha(0.4f);
                tvStatus.setTextColor(ThemeManager.textSecondary(MainActivity.this));
                tvStatus.setText("Проверяем обновления…");
                Updater.check(Updater.MANIFEST_URL, currentVersionCode(), new Updater.CheckCallback() {
                    @Override
                    public void onUpdateAvailable(Updater.UpdateInfo info) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        dialog.dismiss();
                        showUpdateDialog(info);
                    }

                    @Override
                    public void onUpToDate(String latestVersionName) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        btnCheck.setEnabled(true);
                        btnCheck.setAlpha(1f);
                        tvStatus.setTextColor(ThemeManager.textSecondary(MainActivity.this));
                        String current = currentVersionName();
                        tvStatus.setText("Обновлений нет. У вас последняя версия"
                                + (current.isEmpty() ? "" : " " + current) + ".");
                    }

                    @Override
                    public void onError() {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        btnCheck.setEnabled(true);
                        btnCheck.setAlpha(1f);
                        tvStatus.setTextColor(ThemeManager.negative(MainActivity.this));
                        tvStatus.setText("Не удалось проверить обновления. Попробуйте ещё раз.");
                    }
                });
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

            @Override
            public void onUpToDate(String versionName) {
            }

            @Override
            public void onError() {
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
        View content = styledContent(R.layout.dialog_update);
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
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                Toast.makeText(this, "Разрешите установку обновлений и вернитесь в приложение",
                        Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Не удалось открыть настройки установки",
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        startDownload(info);
    }

    private void startDownload(final Updater.UpdateInfo info) {
        if (downloadDialog != null && downloadDialog.isShowing()) {
            return;
        }
        View content = styledContent(R.layout.dialog_download);
        TextView tvVersion = content.findViewById(R.id.tv_download_version);
        ImageView progress = content.findViewById(R.id.download_progress);
        String version = info.versionName.isEmpty()
                ? String.valueOf(info.versionCode) : info.versionName;
        tvVersion.setText("Версия " + version);
        progress.setImageLevel(0);

        final Dialog dialog = new Dialog(this);
        dialog.setContentView(content);
        dialog.setCancelable(false);
        styleDialog(dialog);
        downloadDialog = dialog;
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialogInterface) {
                if (downloadDialog == dialog) {
                    downloadDialog = null;
                }
            }
        });
        dialog.show();

        Updater.download(info.apkUrl, UpdateFileProvider.apkFile(this),
                new Updater.DownloadCallback() {
                    @Override
                    public void onProgress(final int percent) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (downloadDialog == dialog && dialog.isShowing()) {
                            progress.setImageLevel(percent * 100);
                        }
                    }

                    @Override
                    public void onDone(File file) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (downloadDialog == dialog && dialog.isShowing()) {
                            dialog.dismiss();
                        }
                        pendingUpdate = null;
                        waitingForInstallPermission = false;
                        installDownloaded(file);
                    }

                    @Override
                    public void onError() {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (downloadDialog == dialog && dialog.isShowing()) {
                            dialog.dismiss();
                        }
                        Toast.makeText(MainActivity.this,
                                "Не удалось скачать обновление. Проверьте интернет и попробуйте ещё раз.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void installDownloaded(File file) {
        try {
            Uri uri = Uri.parse("content://" + getPackageName() + ".updates/update.apk");
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть установщик обновления",
                    Toast.LENGTH_LONG).show();
        }
    }
}
