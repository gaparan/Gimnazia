package com.example.gimnazia;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ESchoolsActivity extends Activity {

    private static final TimeZone SCHOOL_TZ = TimeZone.getTimeZone("Europe/Minsk");
    private static final Locale RU = new Locale("ru", "RU");
    private static final String[] DAY_NAMES = {
            "", "Понедельник", "Вторник", "Среда", "Четверг",
            "Пятница", "Суббота", "Воскресенье"
    };
    private static final String[] QUARTER_KEYS = {
            "FIRST_QUARTER", "SECOND_QUARTER", "THIRD_QUARTER", "FOURTH_QUARTER"
    };
    private static final String[] QUARTER_LABELS = {
            "I четв.", "II четв.", "III четв.", "IV четв."
    };

    private static class Week {
        String uuid;
        String summary;
        long startTs;
        long endTs;
    }

    private static class ClassInfo {
        String uuid;
        String number;
    }

    private static class LessonDay {
        int dayOfWeek;
        long date;
        final List<Slot> slots = new ArrayList<>();
    }

    private static class Slot {
        int number;
        String startTime = "";
        String subjectTitle = "";
        String topic = "";
        String homework = "";
        String mark = "";
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final List<Week> weeks = new ArrayList<>();
    private final Map<String, String> classByWeek = new ConcurrentHashMap<>();
    private final Map<String, String> classNumberByWeek = new ConcurrentHashMap<>();
    private final Map<String, List<LessonDay>> lessonsByWeek = new ConcurrentHashMap<>();

    private ESchoolsClient client;
    private JSONObject me;
    private JSONObject finalMarks;
    private Map<String, String> subjectNames;
    private String currentClassUuid;

    private ScrollView loginScroll;
    private View diaryContent;
    private View loadingView;
    private ScrollView scrollView;
    private LinearLayout listView;
    private LinearLayout loginCard;
    private EditText etLogin;
    private EditText etPassword;
    private TextView tvLoginError;
    private TextView tvLoginSubmit;
    private TextView tvStudent;
    private TextView tvSchool;
    private TextView tvWeek;
    private TextView tvLogout;
    private TextView tvLoading;
    private ImageButton btnRefresh;
    private ImageButton btnPrev;
    private ImageButton btnNext;
    private ProgressBar progressBar;
    private TextView[] tabs;

    private int epoch;
    private int currentTab;
    private int weekIndex = -1;
    private boolean loginBusy;
    private boolean initialLoading;
    private boolean weekLoading;
    private boolean marksLoading;
    private boolean fatalError;
    private boolean weekError;
    private boolean marksError;
    private String fatalMessage = "";
    private String weekErrorMessage = "";
    private String marksErrorMessage = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        setContentView(R.layout.activity_eschools);
        applyInsets();
        bindViews();
        styleViews();

        client = new ESchoolsClient(this);
        if (client.hasSession()) {
            DiarySyncScheduler.schedule(this);
            me = client.cachedMe();
            startInitialLoad(false);
        } else {
            showLogin("");
        }
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
        super.onDestroy();
    }

    private void bindViews() {
        loginScroll = findViewById(R.id.es_login_scroll);
        diaryContent = findViewById(R.id.es_diary_content);
        loadingView = findViewById(R.id.es_loading);
        scrollView = findViewById(R.id.es_scroll);
        listView = findViewById(R.id.es_list);
        loginCard = findViewById(R.id.es_login_card);
        etLogin = findViewById(R.id.et_es_login);
        etPassword = findViewById(R.id.et_es_password);
        tvLoginError = findViewById(R.id.tv_es_login_error);
        tvLoginSubmit = findViewById(R.id.tv_es_login_submit);
        tvStudent = findViewById(R.id.tv_es_student);
        tvSchool = findViewById(R.id.tv_es_school);
        tvWeek = findViewById(R.id.tv_es_week);
        tvLogout = findViewById(R.id.tv_es_logout);
        tvLoading = findViewById(R.id.tv_es_loading);
        btnRefresh = findViewById(R.id.btn_es_refresh);
        btnPrev = findViewById(R.id.btn_es_prev);
        btnNext = findViewById(R.id.btn_es_next);
        progressBar = findViewById(R.id.es_progress);
        tabs = new TextView[]{
                findViewById(R.id.tab_es_diary),
                findViewById(R.id.tab_es_marks),
                findViewById(R.id.tab_es_hw)
        };
    }

    private void styleViews() {
        findViewById(R.id.es_root).setBackgroundColor(ThemeManager.ink(this));

        ImageButton back = findViewById(R.id.btn_es_back);
        back.setColorFilter(ThemeManager.textPrimary(this));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        TextView title = findViewById(R.id.tv_es_title);
        title.setTextColor(ThemeManager.textPrimary(this));

        btnRefresh.setColorFilter(ThemeManager.textPrimary(this));
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reloadAll();
            }
        });

        loginCard.setBackground(ThemeManager.boardBg(this));
        styleInput(etLogin);
        styleInput(etPassword);
        tvLoginError.setTextColor(ThemeManager.negative(this));
        tvLoginSubmit.setBackground(ThemeManager.primaryButtonBg(this));
        tvLoginSubmit.setTextColor(ThemeManager.onPrimary(this));
        tvLoginSubmit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptLogin();
            }
        });
        etPassword.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    attemptLogin();
                    return true;
                }
                return false;
            }
        });

        tvStudent.setTextColor(ThemeManager.textPrimary(this));
        tvSchool.setTextColor(ThemeManager.textMuted(this));
        tvLogout.setTextColor(ThemeManager.textSecondary(this));
        tvLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmLogout();
            }
        });

        View weekRow = findViewById(R.id.es_week_row);
        weekRow.setBackground(ThemeManager.roundedStroke(this,
                ThemeManager.surface(this), 14f, ThemeManager.hairline(this), 1f));
        weekRow.setPadding(dp(4), dp(4), dp(4), dp(4));

        btnPrev.setColorFilter(ThemeManager.textPrimary(this));
        btnNext.setColorFilter(ThemeManager.textPrimary(this));
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigateWeek(-1);
            }
        });
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigateWeek(1);
            }
        });
        tvWeek.setTextColor(ThemeManager.textPrimary(this));

        tabs[0].setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(0);
            }
        });
        tabs[1].setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(1);
            }
        });
        tabs[2].setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(2);
            }
        });

        progressBar.setIndeterminateTintList(ColorStateList.valueOf(ThemeManager.accent(this)));
        tvLoading.setTextColor(ThemeManager.textSecondary(this));
        updateTabs();
        updateWeekSelector();
    }

    private void styleInput(EditText input) {
        input.setBackground(ThemeManager.inputBg(this));
        input.setTextColor(ThemeManager.textPrimary(this));
        input.setHintTextColor(ThemeManager.textMuted(this));
    }

    private void applyInsets() {
        final View root = findViewById(R.id.es_root);
        final int side = dp(16);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(
                        side + insets.getSystemWindowInsetLeft(),
                        dp(8) + insets.getSystemWindowInsetTop(),
                        side + insets.getSystemWindowInsetRight(),
                        dp(16) + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
    }

    // ---------------------------------------------------------------------
    // Login
    // ---------------------------------------------------------------------

    private void showLogin(String message) {
        loginScroll.setVisibility(View.VISIBLE);
        diaryContent.setVisibility(View.GONE);
        btnRefresh.setVisibility(View.GONE);
        etPassword.setText("");
        setLoginBusy(false);
        showLoginError(message);
    }

    private void showLoginError(String message) {
        if (message == null || message.isEmpty()) {
            tvLoginError.setVisibility(View.GONE);
        } else {
            tvLoginError.setText(message);
            tvLoginError.setVisibility(View.VISIBLE);
        }
    }

    private void setLoginBusy(boolean busy) {
        loginBusy = busy;
        tvLoginSubmit.setEnabled(!busy);
        tvLoginSubmit.setAlpha(busy ? 0.6f : 1f);
        tvLoginSubmit.setText(busy ? "Входим…" : "Войти");
        updateRefreshState();
    }

    private void attemptLogin() {
        if (loginBusy) {
            return;
        }
        final String login = etLogin.getText().toString().trim();
        final String password = etPassword.getText().toString();
        if (login.isEmpty()) {
            showLoginError("Введите логин.");
            etLogin.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            showLoginError("Введите пароль.");
            etPassword.requestFocus();
            return;
        }
        showLoginError(null);
        setLoginBusy(true);
        hideKeyboard();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject profile = client.login(login, password);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            setLoginBusy(false);
                            etPassword.setText("");
                            me = profile;
                            DiarySyncScheduler.schedule(ESchoolsActivity.this);
                            showDiary();
                            startInitialLoad(false);
                        }
                    });
                } catch (final ESchoolsClient.LoginException e) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            setLoginBusy(false);
                            showLoginError(e.getMessage());
                        }
                    });
                } catch (final Exception e) {
                    final String message = friendly(e);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            setLoginBusy(false);
                            showLoginError(message);
                        }
                    });
                }
            }
        });
    }

    private void sessionExpired() {
        client.clearSession();
        DiaryCache.clear(this);
        DiarySyncScheduler.cancel(this);
        resetAllState();
        showLogin("Сессия истекла. Войдите снова.");
    }

    private void confirmLogout() {
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Выйти из дневника?")
                .setMessage("Сохранённая сессия будет удалена с устройства.")
                .setPositiveButton("Выйти", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        logout();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
        if (dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setTextColor(ThemeManager.accent(this));
        }
        if (dialog.getButton(AlertDialog.BUTTON_NEGATIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setTextColor(ThemeManager.textSecondary(this));
        }
    }

    private void logout() {
        hideKeyboard();
        client.clearSession();
        DiaryCache.clear(this);
        DiarySyncScheduler.cancel(this);
        resetAllState();
        etPassword.setText("");
        showLogin("");
    }

    private void resetAllState() {
        epoch++;
        me = null;
        finalMarks = null;
        subjectNames = null;
        currentClassUuid = null;
        weeks.clear();
        classByWeek.clear();
        classNumberByWeek.clear();
        lessonsByWeek.clear();
        weekIndex = -1;
        currentTab = 0;
        initialLoading = false;
        weekLoading = false;
        marksLoading = false;
        fatalError = false;
        weekError = false;
        marksError = false;
        fatalMessage = "";
        weekErrorMessage = "";
        marksErrorMessage = "";
        loginBusy = false;
        listView.removeAllViews();
        updateTabs();
        updateWeekSelector();
        updateProfileHeader();
        updateRefreshState();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm == null) {
            return;
        }
        View focus = getCurrentFocus();
        if (focus != null) {
            imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        } else if (etPassword != null) {
            imm.hideSoftInputFromWindow(etPassword.getWindowToken(), 0);
        }
    }

    // ---------------------------------------------------------------------
    // Loading
    // ---------------------------------------------------------------------

    private void showDiary() {
        loginScroll.setVisibility(View.GONE);
        diaryContent.setVisibility(View.VISIBLE);
        btnRefresh.setVisibility(View.VISIBLE);
        updateProfileHeader();
    }

    private void reloadAll() {
        if (initialLoading || weekLoading || marksLoading) {
            return;
        }
        epoch++;
        finalMarks = null;
        subjectNames = null;
        currentClassUuid = null;
        weeks.clear();
        classByWeek.clear();
        classNumberByWeek.clear();
        lessonsByWeek.clear();
        weekIndex = -1;
        fatalError = false;
        weekError = false;
        marksError = false;
        fatalMessage = "";
        weekErrorMessage = "";
        marksErrorMessage = "";
        listView.removeAllViews();
        updateWeekSelector();
        updateProfileHeader();
        updateTabs();
        startInitialLoad(true);
    }

    private void startInitialLoad(boolean fromRefresh) {
        if (initialLoading) {
            return;
        }
        final int taskEpoch = epoch;
        initialLoading = true;
        fatalError = false;
        fatalMessage = "";
        if (!fromRefresh) {
            showDiary();
        }
        setLoading(fromRefresh ? "Обновление…" : "Загрузка…");
        updateRefreshState();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject profile = client.getMe();
                    final JSONArray weeksArray = client.getWeeks();
                    final List<Week> parsed = parseWeeks(weeksArray);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            initialLoading = false;
                            me = profile;
                            weeks.clear();
                            weeks.addAll(parsed);
                            weekIndex = pickCurrentWeek(weeks);
                            weekError = false;
                            weekErrorMessage = "";
                            updateWeekSelector();
                            updateProfileHeader();
                            if (weeks.isEmpty()) {
                                renderCurrentTab();
                                return;
                            }
                            loadWeek();
                        }
                    });
                } catch (final ESchoolsClient.SessionExpiredException e) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            initialLoading = false;
                            updateRefreshState();
                            sessionExpired();
                        }
                    });
                } catch (final Exception e) {
                    final String message = friendly(e);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            initialLoading = false;
                            fatalError = true;
                            fatalMessage = message;
                            renderCurrentTab();
                        }
                    });
                }
            }
        });
    }

    private void loadWeek() {
        if (weekLoading || initialLoading || weeks.isEmpty()
                || weekIndex < 0 || weekIndex >= weeks.size()) {
            return;
        }
        final int taskEpoch = epoch;
        final int idx = weekIndex;
        final Week week = weeks.get(idx);
        weekLoading = true;
        weekError = false;
        weekErrorMessage = "";
        updateWeekSelector();
        renderCurrentTab();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final ClassInfo info = resolveClass(client, week);
                    JSONArray lessonsArray = client.getLessons(info.uuid, week.uuid);
                    final List<LessonDay> days = parseLessons(lessonsArray, week.endTs);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            lessonsByWeek.put(week.uuid, days);
                            if (weekIndex == idx) {
                                currentClassUuid = info.uuid;
                            }
                            weekLoading = false;
                            weekError = false;
                            updateWeekSelector();
                            updateProfileHeader();
                            renderCurrentTab();
                        }
                    });
                } catch (final ESchoolsClient.SessionExpiredException e) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            weekLoading = false;
                            updateWeekSelector();
                            sessionExpired();
                        }
                    });
                } catch (final Exception e) {
                    final String message = friendly(e);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            weekLoading = false;
                            weekError = true;
                            weekErrorMessage = message;
                            updateWeekSelector();
                            renderCurrentTab();
                        }
                    });
                }
            }
        });
    }

    private void loadMarks() {
        if (marksLoading || initialLoading || weeks.isEmpty()
                || weekIndex < 0 || weekIndex >= weeks.size()) {
            return;
        }
        final int taskEpoch = epoch;
        final Week week = weeks.get(weekIndex);
        marksLoading = true;
        marksError = false;
        marksErrorMessage = "";
        renderCurrentTab();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final ClassInfo info = resolveClass(client, week);
                    final JSONObject marks = client.getFinalWhole(info.uuid);
                    final JSONArray subjects = client.getSubjects(info.uuid);
                    final Map<String, String> names = new HashMap<>();
                    for (int i = 0; i < subjects.length(); i++) {
                        JSONObject subject = subjects.optJSONObject(i);
                        if (subject == null) {
                            continue;
                        }
                        String id = text(subject, "uuid");
                        String name = text(subject, "name");
                        if (!id.isEmpty()) {
                            names.put(id, name);
                        }
                    }
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            finalMarks = marks;
                            subjectNames = names;
                            marksLoading = false;
                            marksError = false;
                            updateProfileHeader();
                            if (currentTab == 1) {
                                renderCurrentTab();
                            } else {
                                updateRefreshState();
                            }
                        }
                    });
                } catch (final ESchoolsClient.SessionExpiredException e) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            marksLoading = false;
                            sessionExpired();
                        }
                    });
                } catch (final Exception e) {
                    final String message = friendly(e);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            if (taskEpoch != epoch) {
                                return;
                            }
                            marksLoading = false;
                            marksError = true;
                            marksErrorMessage = message;
                            if (currentTab == 1) {
                                renderCurrentTab();
                            } else {
                                updateRefreshState();
                            }
                        }
                    });
                }
            }
        });
    }

    private ClassInfo resolveClass(ESchoolsClient c, Week week) throws Exception {
        ClassInfo info = new ClassInfo();
        info.uuid = classByWeek.get(week.uuid);
        info.number = classNumberByWeek.get(week.uuid);
        if (info.uuid != null && !info.uuid.isEmpty()) {
            return info;
        }
        JSONObject classes = c.getClasses(
                formatDate(week.startTs, "dd.MM.yyyy", Locale.US),
                formatDate(week.endTs, "dd.MM.yyyy", Locale.US));
        JSONArray array = classes.optJSONArray("classes");
        if (array != null && array.length() > 0) {
            JSONObject first = array.optJSONObject(0);
            info.uuid = text(first, "uuid");
            info.number = text(first, "class_number");
        }
        if (info.uuid == null || info.uuid.isEmpty()) {
            throw new ESchoolsClient.ApiException(0, "Не найден класс");
        }
        classByWeek.put(week.uuid, info.uuid);
        if (info.number != null && !info.number.isEmpty()) {
            classNumberByWeek.put(week.uuid, info.number);
        }
        return info;
    }

    private List<Week> parseWeeks(JSONArray array) {
        List<Week> result = new ArrayList<>();
        if (array == null) {
            return result;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) {
                continue;
            }
            Week week = new Week();
            week.uuid = text(item, "uuid");
            week.summary = text(item, "summary");
            week.startTs = item.optLong("start_ts", 0L);
            week.endTs = item.optLong("end_ts", 0L);
            if (week.uuid.isEmpty() || week.startTs <= 0L) {
                continue;
            }
            if (week.summary.isEmpty()) {
                week.summary = formatDate(week.startTs, "d MMMM", RU)
                        + " - " + formatDate(week.endTs, "d MMMM", RU);
            }
            result.add(week);
        }
        Collections.sort(result, new Comparator<Week>() {
            @Override
            public int compare(Week a, Week b) {
                return Long.compare(a.startTs, b.startTs);
            }
        });
        return result;
    }

    private int pickCurrentWeek(List<Week> list) {
        if (list.isEmpty()) {
            return -1;
        }
        long now = System.currentTimeMillis();
        int index = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).startTs <= now) {
                index = i;
            } else {
                break;
            }
        }
        return index;
    }

    private List<LessonDay> parseLessons(JSONArray array, long weekEndTs) {
        List<LessonDay> days = new ArrayList<>();
        if (array == null) {
            return days;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject dayObj = array.optJSONObject(i);
            if (dayObj == null) {
                continue;
            }
            long date = dayObj.optLong("date", 0L);
            if (date <= 0L) {
                continue;
            }
            if (weekEndTs > 0L && date > weekEndTs) {
                continue;
            }
            JSONArray slotsArray = dayObj.optJSONArray("slots");
            if (slotsArray == null || slotsArray.length() == 0) {
                continue;
            }
            LessonDay day = new LessonDay();
            day.dayOfWeek = dayObj.optInt("day_of_week", 0);
            day.date = date;
            for (int j = 0; j < slotsArray.length(); j++) {
                Slot slot = parseSlot(slotsArray.optJSONObject(j));
                if (slot != null) {
                    day.slots.add(slot);
                }
            }
            if (day.slots.isEmpty()) {
                continue;
            }
            Collections.sort(day.slots, new Comparator<Slot>() {
                @Override
                public int compare(Slot a, Slot b) {
                    if (a.number != b.number) {
                        return Integer.compare(a.number, b.number);
                    }
                    return a.startTime.compareTo(b.startTime);
                }
            });
            days.add(day);
        }
        Collections.sort(days, new Comparator<LessonDay>() {
            @Override
            public int compare(LessonDay a, LessonDay b) {
                return Long.compare(a.date, b.date);
            }
        });
        return days;
    }

    private Slot parseSlot(JSONObject s) {
        if (s == null) {
            return null;
        }
        Slot slot = new Slot();
        slot.number = s.optInt("number", 0);
        String time = text(s, "start_time");
        slot.startTime = time.length() >= 5 ? time.substring(0, 5) : time;
        slot.subjectTitle = cleanText(s, "subject_title");
        if (slot.subjectTitle.isEmpty()) {
            slot.subjectTitle = "Предмет";
        }
        slot.topic = cleanText(s, "topic");
        slot.homework = cleanText(s, "homework");
        JSONObject mark = s.optJSONObject("lesson_mark");
        if (mark != null) {
            slot.mark = text(mark, "mark");
            if (slot.mark.isEmpty()) {
                slot.mark = text(mark, "summary");
            }
        }
        return slot;
    }

    // ---------------------------------------------------------------------
    // Navigation and state rendering
    // ---------------------------------------------------------------------

    private void selectTab(int tab) {
        if (currentTab == tab) {
            return;
        }
        currentTab = tab;
        updateTabs();
        renderCurrentTab();
    }

    private void navigateWeek(int delta) {
        if (initialLoading || weekLoading || weeks.isEmpty()) {
            return;
        }
        int index = weekIndex + delta;
        if (index < 0 || index >= weeks.size()) {
            return;
        }
        weekIndex = index;
        weekError = false;
        weekErrorMessage = "";
        updateWeekSelector();
        updateProfileHeader();
        Week week = weeks.get(weekIndex);
        if (lessonsByWeek.containsKey(week.uuid)) {
            renderCurrentTab();
        } else {
            loadWeek();
        }
    }

    private void renderCurrentTab() {
        if (initialLoading) {
            setLoading("Загрузка…");
            updateRefreshState();
            return;
        }
        if (fatalError) {
            showListMessage("Не удалось загрузить", fatalMessage, "Повторить",
                    new Runnable() {
                        @Override
                        public void run() {
                            reloadAll();
                        }
                    });
            updateRefreshState();
            return;
        }
        if (weeks.isEmpty() || weekIndex < 0 || weekIndex >= weeks.size()) {
            showListMessage("Нет учебных недель",
                    "В этом учебном году недели не найдены.", "Обновить",
                    new Runnable() {
                        @Override
                        public void run() {
                            reloadAll();
                        }
                    });
            updateRefreshState();
            return;
        }
        if (currentTab == 1) {
            if (finalMarks != null && subjectNames != null) {
                renderMarks();
            } else if (marksLoading) {
                setLoading("Загрузка оценок…");
            } else if (marksError) {
                showListMessage("Не удалось загрузить оценки",
                        marksErrorMessage, "Повторить",
                        new Runnable() {
                            @Override
                            public void run() {
                                loadMarks();
                            }
                        });
            } else {
                loadMarks();
            }
            updateRefreshState();
            return;
        }

        if (weekLoading) {
            setLoading("Загрузка недели…");
            updateRefreshState();
            return;
        }
        if (weekError) {
            showListMessage("Не удалось загрузить неделю",
                    weekErrorMessage, "Повторить",
                    new Runnable() {
                        @Override
                        public void run() {
                            loadWeek();
                        }
                    });
            updateRefreshState();
            return;
        }
        Week week = weeks.get(weekIndex);
        List<LessonDay> days = lessonsByWeek.get(week.uuid);
        if (days == null) {
            loadWeek();
            return;
        }
        if (currentTab == 0) {
            renderDiary(days);
        } else {
            renderHomework(days);
        }
        updateRefreshState();
    }

    private void updateTabs() {
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = i == currentTab;
            TextView tab = tabs[i];
            tab.setBackground(ThemeManager.chipBg(this, selected));
            tab.setTextColor(selected
                    ? ThemeManager.textPrimary(this)
                    : ThemeManager.textSecondary(this));
            tab.setTypeface(Typeface.create(selected
                    ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        }
    }

    private void updateWeekSelector() {
        boolean has = !weeks.isEmpty() && weekIndex >= 0 && weekIndex < weeks.size();
        tvWeek.setText(has ? weeks.get(weekIndex).summary : "Нет недель");
        boolean canPrev = has && weekIndex > 0 && !weekLoading && !initialLoading;
        boolean canNext = has && weekIndex < weeks.size() - 1
                && !weekLoading && !initialLoading;
        btnPrev.setEnabled(canPrev);
        btnPrev.setAlpha(canPrev ? 1f : 0.28f);
        btnNext.setEnabled(canNext);
        btnNext.setAlpha(canNext ? 1f : 0.28f);
    }

    private void updateProfileHeader() {
        String fullName = me == null ? "" : text(me, "full_name");
        tvStudent.setText(fullName.isEmpty() ? "Ученик" : fullName);

        String classNumber = null;
        if (weekIndex >= 0 && weekIndex < weeks.size()) {
            classNumber = classNumberByWeek.get(weeks.get(weekIndex).uuid);
        }
        String schoolName = me == null ? "" : text(me, "school_name");
        StringBuilder sub = new StringBuilder();
        if (classNumber != null && !classNumber.isEmpty()) {
            sub.append(classNumber);
        }
        if (!schoolName.isEmpty()) {
            if (sub.length() > 0) {
                sub.append(" · ");
            }
            sub.append(schoolName);
        }
        tvSchool.setText(sub.toString());
        tvSchool.setVisibility(sub.length() == 0 ? View.GONE : View.VISIBLE);
    }

    private void updateRefreshState() {
        boolean busy = initialLoading || weekLoading || marksLoading || loginBusy;
        btnRefresh.setEnabled(!busy);
        btnRefresh.setAlpha(busy ? 0.35f : 1f);
    }

    private void setLoading(String text) {
        loadingView.setVisibility(View.VISIBLE);
        scrollView.setVisibility(View.GONE);
        tvLoading.setText(text);
    }

    private void showScroll() {
        loadingView.setVisibility(View.GONE);
        scrollView.setVisibility(View.VISIBLE);
    }

    private void showListMessage(String title, String detail,
                                 String actionLabel, final Runnable action) {
        showScroll();
        listView.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(12), dp(44), dp(12), dp(16));

        TextView tvTitle = textView(title, 18f, ThemeManager.textPrimary(this), true);
        tvTitle.setGravity(Gravity.CENTER);
        box.addView(tvTitle);

        if (detail != null && !detail.isEmpty()) {
            TextView tvDetail = textView(detail, 14f, ThemeManager.textSecondary(this), false);
            tvDetail.setGravity(Gravity.CENTER);
            tvDetail.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            detailLp.topMargin = dp(8);
            box.addView(tvDetail, detailLp);
        }

        if (action != null && actionLabel != null) {
            TextView btn = textView(actionLabel, 14f, ThemeManager.textPrimary(this), true);
            btn.setBackground(ThemeManager.chipBg(this, true));
            btn.setGravity(Gravity.CENTER);
            btn.setClickable(true);
            btn.setFocusable(true);
            btn.setPadding(dp(18), 0, dp(18), 0);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    action.run();
                }
            });
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
            btnLp.topMargin = dp(18);
            box.addView(btn, btnLp);
        }

        listView.addView(box, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    // ---------------------------------------------------------------------
    // Diary
    // ---------------------------------------------------------------------

    private void renderDiary(List<LessonDay> days) {
        showScroll();
        listView.removeAllViews();
        if (days.isEmpty()) {
            showListMessage("Нет уроков", "На этой неделе занятий нет.", null, null);
            return;
        }
        for (LessonDay day : days) {
            addDayHeader(day);
            for (Slot slot : day.slots) {
                addLessonCard(slot);
            }
        }
    }

    private void addDayHeader(LessonDay day) {
        String name = day.dayOfWeek >= 1 && day.dayOfWeek < DAY_NAMES.length
                ? DAY_NAMES[day.dayOfWeek] : "";
        String date = formatDate(day.date, "d MMMM", RU);
        String label = name.isEmpty() ? date : name + ", " + date;
        TextView header = textView(label, 14f, ThemeManager.textSecondary(this), true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = listView.getChildCount() == 0 ? dp(4) : dp(14);
        header.setPadding(dp(4), 0, dp(4), dp(8));
        listView.addView(header, lp);
    }

    private void addLessonCard(Slot slot) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(ThemeManager.rowBg(this, false));
        card.setPadding(dp(12), dp(11), dp(12), dp(11));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);

        LinearLayout timeCol = new LinearLayout(this);
        timeCol.setOrientation(LinearLayout.VERTICAL);
        TextView time = textView(slot.startTime, 12.5f, ThemeManager.textSecondary(this), false);
        time.setTypeface(Typeface.MONOSPACE);
        timeCol.addView(time);
        if (slot.number > 0) {
            TextView num = textView("№" + slot.number, 10.5f,
                    ThemeManager.textMuted(this), false);
            num.setTypeface(Typeface.MONOSPACE);
            LinearLayout.LayoutParams numLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            numLp.topMargin = dp(2);
            timeCol.addView(num, numLp);
        }
        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(dp(46),
                LinearLayout.LayoutParams.WRAP_CONTENT);
        top.addView(timeCol, timeLp);

        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.VERTICAL);
        TextView subject = textView(slot.subjectTitle, 16f,
                ThemeManager.textPrimary(this), true);
        subject.setLineSpacing(dp(1), 1f);
        middle.addView(subject);
        if (!slot.topic.isEmpty()) {
            TextView topic = textView(slot.topic, 13f,
                    ThemeManager.textMuted(this), false);
            topic.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams topicLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            topicLp.topMargin = dp(3);
            middle.addView(topic, topicLp);
        }
        LinearLayout.LayoutParams middleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(middle, middleLp);

        if (!slot.mark.isEmpty()) {
            int badgeColor = ThemeManager.accent(this);
            try {
                if (Integer.parseInt(slot.mark) <= 3) {
                    badgeColor = ThemeManager.negative(this);
                }
            } catch (NumberFormatException ignored) {
            }
            TextView mark = textView(slot.mark, slot.mark.length() > 2 ? 13f : 16f,
                    ThemeManager.onAccent(this), true);
            mark.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            mark.setGravity(Gravity.CENTER);
            mark.setMinWidth(dp(34));
            mark.setHeight(dp(32));
            mark.setPadding(dp(8), 0, dp(8), 0);
            mark.setSingleLine(true);
            mark.setBackground(ThemeManager.rounded(this, badgeColor, 9f));
            LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(32));
            markLp.leftMargin = dp(10);
            top.addView(mark, markLp);
        }
        card.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        if (!slot.homework.isEmpty()) {
            TextView hw = textView("", 13.5f, ThemeManager.textPrimary(this), false);
            hw.setText(homeworkSpannable(slot.homework));
            hw.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams hwLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            hwLp.topMargin = dp(8);
            hwLp.leftMargin = dp(46);
            card.addView(hw, hwLp);
        }

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(8);
        listView.addView(card, cardLp);
    }

    private void renderHomework(List<LessonDay> days) {
        showScroll();
        listView.removeAllViews();
        if (days.isEmpty()) {
            showListMessage("Нет уроков", "На этой неделе занятий нет.", null, null);
            return;
        }
        boolean any = false;
        for (LessonDay day : days) {
            List<Slot> homeworkSlots = new ArrayList<>();
            for (Slot slot : day.slots) {
                if (!slot.homework.isEmpty()) {
                    homeworkSlots.add(slot);
                }
            }
            if (homeworkSlots.isEmpty()) {
                continue;
            }
            any = true;
            addDayHeader(day);
            for (Slot slot : homeworkSlots) {
                addHomeworkCard(slot);
            }
        }
        if (!any) {
            showListMessage("Домашних заданий нет",
                    "На этой неделе ничего не задали.", null, null);
        }
    }

    private void addHomeworkCard(Slot slot) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(ThemeManager.rowBg(this, false));
        card.setPadding(dp(12), dp(11), dp(12), dp(11));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);
        TextView time = textView(slot.startTime, 12.5f,
                ThemeManager.textSecondary(this), false);
        time.setTypeface(Typeface.MONOSPACE);
        top.addView(time, new LinearLayout.LayoutParams(dp(46),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView subject = textView(slot.subjectTitle, 15.5f,
                ThemeManager.textPrimary(this), true);
        subject.setLineSpacing(dp(1), 1f);
        top.addView(subject, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView hw = textView("", 14f, ThemeManager.textSecondary(this), false);
        hw.setText(homeworkSpannable(slot.homework));
        hw.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hwLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hwLp.topMargin = dp(6);
        hwLp.leftMargin = dp(46);
        card.addView(hw, hwLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(8);
        listView.addView(card, cardLp);
    }

    private CharSequence homeworkSpannable(String homework) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int start = sb.length();
        sb.append("ДЗ · ");
        int end = sb.length();
        int accent = ThemeManager.accent(this);
        sb.setSpan(new ForegroundColorSpan(accent), start, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), start, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(homework);
        return sb;
    }

    // ---------------------------------------------------------------------
    // Marks
    // ---------------------------------------------------------------------

    private void renderMarks() {
        showScroll();
        listView.removeAllViews();
        JSONObject marksObj = finalMarks == null ? null : finalMarks.optJSONObject("marks");
        if (marksObj == null || marksObj.length() == 0) {
            showListMessage("Оценок пока нет",
                    "Итоговые отметки за четверти не найдены.", null, null);
            return;
        }

        final Map<String, String> names = subjectNames == null
                ? new HashMap<String, String>() : subjectNames;
        List<String> ids = new ArrayList<>();
        for (String id : names.keySet()) {
            if (marksObj.optJSONObject(id) != null && marksObj.optJSONObject(id).length() > 0) {
                ids.add(id);
            }
        }
        for (java.util.Iterator<String> it = marksObj.keys(); it.hasNext(); ) {
            String id = it.next();
            if (!names.containsKey(id)) {
                ids.add(id);
                names.put(id, id);
            }
        }
        Collections.sort(ids, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                String na = names.get(a);
                String nb = names.get(b);
                return String.CASE_INSENSITIVE_ORDER.compare(
                        na == null ? "" : na, nb == null ? "" : nb);
            }
        });

        TextView caption = textView("Итоговые отметки за четверти", 13f,
                ThemeManager.textSecondary(this), true);
        caption.setPadding(dp(4), dp(2), dp(4), dp(8));
        listView.addView(caption);

        for (String id : ids) {
            JSONObject subject = marksObj.optJSONObject(id);
            if (subject == null) {
                continue;
            }
            String name = names.get(id);
            if (name == null || name.isEmpty()) {
                name = id;
            }

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(ThemeManager.rowBg(this, false));
            card.setPadding(dp(12), dp(11), dp(12), dp(11));

            TextView tvName = textView(name, 15f, ThemeManager.textPrimary(this), true);
            tvName.setLineSpacing(dp(1), 1f);
            card.addView(tvName);

            LinearLayout quarters = new LinearLayout(this);
            quarters.setOrientation(LinearLayout.HORIZONTAL);
            for (int q = 0; q < QUARTER_KEYS.length; q++) {
                LinearLayout block = new LinearLayout(this);
                block.setOrientation(LinearLayout.VERTICAL);
                TextView label = textView(QUARTER_LABELS[q], 10.5f,
                        ThemeManager.textMuted(this), false);
                block.addView(label);
                JSONObject qObj = subject.optJSONObject(QUARTER_KEYS[q]);
                String mark = qObj == null ? "" : text(qObj, "mark");
                if (mark.isEmpty() && qObj != null) {
                    mark = text(qObj, "summary");
                }
                TextView value = textView(mark.isEmpty() ? "—" : mark,
                        mark.isEmpty() ? 16f : 18f,
                        mark.isEmpty()
                                ? ThemeManager.textMuted(this)
                                : ThemeManager.accent(this),
                        !mark.isEmpty());
                if (!mark.isEmpty()) {
                    value.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                }
                LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                valueLp.topMargin = dp(3);
                block.addView(value, valueLp);
                quarters.addView(block, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            LinearLayout.LayoutParams quartersLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            quartersLp.topMargin = dp(8);
            card.addView(quarters, quartersLp);

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = dp(8);
            listView.addView(card, cardLp);
        }
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private TextView textView(String text, float sizeSp, int color, boolean medium) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sizeSp);
        tv.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif",
                Typeface.NORMAL));
        tv.setIncludeFontPadding(false);
        tv.setTextColor(color);
        return tv;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String formatDate(long millis, String pattern, Locale locale) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, locale);
        format.setTimeZone(SCHOOL_TZ);
        return format.format(new Date(millis));
    }

    private static String text(JSONObject o, String key) {
        if (o == null) {
            return "";
        }
        Object value = o.opt(key);
        if (value == null || value == JSONObject.NULL) {
            return "";
        }
        return String.valueOf(value).trim();
    }

    private static String cleanText(JSONObject o, String key) {
        String raw = text(o, key);
        if (raw.isEmpty()) {
            return "";
        }
        if (raw.indexOf('<') >= 0 || raw.indexOf('&') >= 0) {
            try {
                raw = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString();
            } catch (Exception ignored) {
            }
        }
        return raw.replace('\u00A0', ' ').replace("\r", "").trim();
    }

    private static String friendly(Exception e) {
        if (e instanceof ESchoolsClient.SessionExpiredException) {
            return "Сессия истекла. Войдите снова.";
        }
        if (e instanceof ESchoolsClient.ApiException) {
            int status = ((ESchoolsClient.ApiException) e).status;
            if (status == 403) {
                return "Сервер отклонил запрос. Попробуйте ещё раз.";
            }
            if (status > 0) {
                return "Ошибка сервера (" + status + "). Попробуйте ещё раз.";
            }
            return "Сервер вернул неожиданный ответ. Попробуйте ещё раз.";
        }
        if (e instanceof IOException) {
            return "Нет соединения с интернетом. Проверьте подключение и попробуйте снова.";
        }
        if (e instanceof JSONException) {
            return "Сервер вернул неожиданный ответ. Попробуйте ещё раз.";
        }
        return "Не удалось выполнить запрос. Попробуйте ещё раз.";
    }

    private void post(final Runnable action) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                action.run();
            }
        });
    }
}
