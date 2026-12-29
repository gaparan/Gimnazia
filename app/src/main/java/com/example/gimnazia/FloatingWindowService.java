package com.example.gimnazia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class FloatingWindowService extends Service {

    private static final String ACTION_SHOW = "com.example.gimnazia.FLOATING_SHOW";
    private static final String ACTION_HIDE = "com.example.gimnazia.FLOATING_HIDE";
    private static final String CHANNEL_ID = "gimnazia_floating";
    private static final int NOTIFICATION_ID = 4201;
    private static final String PREFS = "gimnazia_floating";

    private static volatile boolean active;

    private WindowManager windowManager;
    private WindowManager.LayoutParams windowParams;
    private SharedPreferences prefs;

    private FrameLayout rootView;
    private LinearLayout panel;
    private FrameLayout bubbleView;
    private LinearLayout tabsRow;
    private FrameLayout body;
    private FrameLayout resizeFooter;
    private TextView headerTitle;
    private TextView collapseButton;
    private TextView tabCalculator;
    private TextView tabBrowser;
    private TextView tabGdz;
    private FloatingCalculatorView calculatorView;
    private FloatingBrowserView browserView;
    private FloatingGdzView gdzView;
    private VoiceCommandListener voiceListener;
    private boolean voiceUnavailableToastShown;

    private boolean viewAdded;
    private boolean collapsed;
    private int currentTab;
    private int expandedWidth;
    private int expandedHeight;
    private int expandedX;
    private int expandedY;
    private int headerHeight;
    private int footerHeight;

    public static void show(Context context) {
        Intent intent = new Intent(context, FloatingWindowService.class).setAction(ACTION_SHOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void hide(Context context) {
        Intent intent = new Intent(context, FloatingWindowService.class).setAction(ACTION_HIDE);
        context.startService(intent);
    }

    public static boolean isActive() {
        return active;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeManager.init(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_HIDE.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        ensureForeground();
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Нет разрешения «Поверх других приложений»",
                    Toast.LENGTH_SHORT).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!viewAdded) {
            showWindow();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureForeground() {
        NotificationManager manager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Плавающее окно", NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_settings_float)
                .setContentTitle("Плавающее окно")
                .setContentText("Калькулятор и браузер")
                .setContentIntent(openPi)
                .setOngoing(true)
                .setShowWhen(false)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            int types = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
            }
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            }
            if (types != 0) {
                startForeground(NOTIFICATION_ID, notification, types);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void showWindow() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int screenW = metrics.widthPixels;
        int screenH = metrics.heightPixels;
        headerHeight = dp(48);
        footerHeight = dp(30);

        int minWidth = Math.min(dp(280), Math.max(dp(200), screenW - dp(16)));
        int minHeight = Math.min(dp(340), Math.max(dp(220), screenH - dp(64)));
        int defaultWidth = Math.min(dp(360), screenW - dp(24));
        int defaultHeight = Math.min(dp(470), screenH - dp(96));
        int maxWidth = Math.max(minWidth, screenW - dp(16));
        int maxHeight = Math.max(minHeight, screenH - dp(48));

        int width = clamp(prefs.getInt("w", defaultWidth), minWidth, maxWidth);
        int height = clamp(prefs.getInt("h", defaultHeight), minHeight, maxHeight);
        int x = clamp(prefs.getInt("x", dp(24)), dp(8),
                Math.max(dp(8), screenW - width - dp(8)));
        int y = clamp(prefs.getInt("y", dp(64)), dp(8),
                Math.max(dp(8), screenH - height - dp(8)));
        expandedWidth = width;
        expandedHeight = height;
        expandedX = x;
        expandedY = y;

        buildViews();

        int flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        windowParams = new WindowManager.LayoutParams(
                width, height, type, flags, PixelFormat.TRANSLUCENT);
        windowParams.gravity = Gravity.TOP | Gravity.START;
        windowParams.x = x;
        windowParams.y = y;
        windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN;

        try {
            windowManager.addView(rootView, windowParams);
            viewAdded = true;
            active = true;
            startVoiceListening();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть плавающее окно",
                    Toast.LENGTH_SHORT).show();
            cleanup();
            stopSelf();
        }
    }

    private void buildViews() {
        final Context context = this;
        rootView = new FrameLayout(context);
        rootView.setBackgroundColor(Color.TRANSPARENT);

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(ThemeManager.roundedStroke(context,
                ThemeManager.board(context), 18f, ThemeManager.hairlineStrong(context), 1f));
        panel.setClipToOutline(true);
        rootView.addView(panel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        bubbleView = new FrameLayout(context);
        bubbleView.setVisibility(View.GONE);
        bubbleView.setClickable(true);
        bubbleView.setFocusable(true);
        bubbleView.setContentDescription("Открыть плавающее окно");
        bubbleView.setClipToOutline(true);
        bubbleView.setBackground(ThemeManager.roundedStroke(context,
                getResources().getColor(R.color.ic_launcher_background, getTheme()),
                28f, ThemeManager.hairlineStrong(context), 1f));
        ImageView bubbleLogo = new ImageView(context);
        bubbleLogo.setImageResource(R.drawable.ic_launcher_foreground);
        bubbleLogo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int bubblePad = dp(5);
        FrameLayout.LayoutParams logoLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT);
        logoLp.setMargins(bubblePad, bubblePad, bubblePad, bubblePad);
        bubbleView.addView(bubbleLogo, logoLp);
        bubbleView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                expandFromBubble();
            }
        });
        rootView.addView(bubbleView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        final LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), 0, dp(4), 0);
        header.setBackgroundColor(ThemeManager.surface(context));
        header.setClickable(true);
        header.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int startX;
            private int startY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = windowParams.x;
                        startY = windowParams.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) > dp(3) || Math.abs(dy) > dp(3)) {
                            moved = true;
                        }
                        if (moved) {
                            DisplayMetrics metrics = getResources().getDisplayMetrics();
                            int maxX = Math.max(dp(8),
                                    metrics.widthPixels - windowParams.width - dp(8));
                            int maxY = Math.max(dp(8),
                                    metrics.heightPixels - windowParams.height - dp(8));
                            windowParams.x = clamp(Math.round(startX + dx), dp(8), maxX);
                            windowParams.y = clamp(Math.round(startY + dy), dp(8), maxY);
                            updateWindow();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (moved) {
                            saveState();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });

        headerTitle = new TextView(context);
        headerTitle.setText("Плавающее окно");
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        headerTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerTitle.setIncludeFontPadding(false);
        headerTitle.setSingleLine(true);
        headerTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        headerTitle.setTextColor(ThemeManager.textPrimary(context));
        header.addView(headerTitle, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        collapseButton = makeHeaderButton(context, "–", 22,
                ThemeManager.textSecondary(context), "Свернуть окно");
        collapseButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleCollapse();
            }
        });
        header.addView(collapseButton, new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView closeButton = makeHeaderButton(context, "×", 24,
                ThemeManager.negative(context), "Закрыть окно");
        closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeWindow();
            }
        });
        header.addView(closeButton, new LinearLayout.LayoutParams(dp(42), dp(42)));

        panel.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, headerHeight));

        tabsRow = new LinearLayout(context);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        tabsRow.setPadding(dp(6), dp(4), dp(6), dp(4));
        tabsRow.setBackgroundColor(ThemeManager.board(context));

        tabCalculator = makeTab(context, "Калькулятор");
        tabBrowser = makeTab(context, "Браузер");
        tabCalculator.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTab(0);
            }
        });
        tabBrowser.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTab(1);
            }
        });
        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(
                0, dp(36), 1f);
        tabLp.leftMargin = dp(3);
        tabLp.rightMargin = dp(3);
        tabsRow.addView(tabCalculator, tabLp);
        tabsRow.addView(tabBrowser, new LinearLayout.LayoutParams(tabLp));
        panel.addView(tabsRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));

        body = new FrameLayout(context);
        body.setBackgroundColor(ThemeManager.board(context));
        panel.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        resizeFooter = new FrameLayout(context);
        resizeFooter.setBackgroundColor(ThemeManager.board(context));
        resizeFooter.setClickable(true);
        TextView grip = new TextView(context);
        grip.setText("◢");
        grip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        grip.setGravity(Gravity.CENTER);
        grip.setIncludeFontPadding(false);
        grip.setTextColor(ThemeManager.textMuted(context));
        FrameLayout.LayoutParams gripLp = new FrameLayout.LayoutParams(
                dp(48), FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.END | Gravity.CENTER_VERTICAL);
        resizeFooter.addView(grip, gripLp);
        resizeFooter.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int startW;
            private int startH;
            private boolean resized;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startW = windowParams.width;
                        startH = windowParams.height;
                        resized = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) > dp(3) || Math.abs(dy) > dp(3)) {
                            resized = true;
                        }
                        if (resized) {
                            DisplayMetrics metrics = getResources().getDisplayMetrics();
                            int minW = Math.min(dp(280),
                                    Math.max(dp(200), metrics.widthPixels - dp(16)));
                            int minH = Math.min(dp(340),
                                    Math.max(dp(220), metrics.heightPixels - dp(64)));
                            int maxW = Math.max(minW,
                                    metrics.widthPixels - windowParams.x - dp(8));
                            int maxH = Math.max(minH,
                                    metrics.heightPixels - windowParams.y - dp(8));
                            windowParams.width = clamp(
                                    startW + Math.round(dx), minW, maxW);
                            windowParams.height = clamp(
                                    startH + Math.round(dy), minH, maxH);
                            expandedHeight = windowParams.height;
                            updateWindow();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (resized) {
                            saveState();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        panel.addView(resizeFooter, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, footerHeight));

        setTab(0);
    }

    private TextView makeHeaderButton(Context context, String label, int sizeSp,
                                      int color, String description) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        button.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(description);
        button.setTextColor(color);
        Drawable mask = ThemeManager.rounded(context, 0xFFFFFFFF, 12f);
        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(ThemeManager.withAlpha(
                        ThemeManager.textPrimary(context), 0x26)),
                null, mask));
        return button;
    }

    private TextView makeTab(Context context, String label) {
        TextView tab = new TextView(context);
        tab.setText(label);
        tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tab.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tab.setGravity(Gravity.CENTER);
        tab.setIncludeFontPadding(false);
        tab.setSingleLine(true);
        tab.setClickable(true);
        tab.setFocusable(true);
        return tab;
    }

    private void setTab(int tab) {
        currentTab = tab;
        if (tab == 0) {
            if (calculatorView == null) {
                calculatorView = new FloatingCalculatorView(this);
                calculatorView.setSecretListener(new FloatingCalculatorView.SecretListener() {
                    @Override
                    public void onSecretGdz() {
                        showGdzTab();
                    }
                });
            }
            if (browserView != null) {
                browserView.onHidden();
            }
            if (gdzView != null) {
                gdzView.onHidden();
            }
            body.removeAllViews();
            body.addView(calculatorView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
        } else if (tab == 1) {
            if (browserView == null) {
                browserView = new FloatingBrowserView(this);
            }
            if (gdzView != null) {
                gdzView.onHidden();
            }
            body.removeAllViews();
            body.addView(browserView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            if (!collapsed) {
                browserView.onShown();
            }
        } else {
            if (gdzView == null) {
                gdzView = new FloatingGdzView(this);
            }
            if (browserView != null) {
                browserView.onHidden();
            }
            body.removeAllViews();
            body.addView(gdzView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            if (!collapsed) {
                gdzView.onShown();
            }
        }
        styleTab(tabCalculator, tab == 0);
        styleTab(tabBrowser, tab == 1);
        if (tabGdz != null) {
            styleTab(tabGdz, tab == 2);
        }
    }

    private void showGdzTab() {
        if (tabGdz == null) {
            tabGdz = makeTab(this, "ГДЗ");
            tabGdz.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setTab(2);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, dp(36), 1f);
            lp.leftMargin = dp(3);
            lp.rightMargin = dp(3);
            tabsRow.addView(tabGdz, lp);
        }
        if (collapsed) {
            toggleCollapse();
        }
        setTab(2);
    }

    private void styleTab(TextView tab, boolean selected) {
        if (selected) {
            tab.setBackground(ThemeManager.rounded(this,
                    ThemeManager.accent(this), 10f));
            tab.setTextColor(ThemeManager.onAccent(this));
        } else {
            tab.setBackground(null);
            tab.setTextColor(ThemeManager.textSecondary(this));
        }
    }

    private void toggleCollapse() {
        if (collapsed) {
            expandFromBubble();
        } else {
            collapseToBubble();
        }
    }

    private void collapseToBubble() {
        if (collapsed || windowParams == null || bubbleView == null) {
            return;
        }
        if (currentTab == 0 && calculatorView != null) {
            hideKeyboard();
        }
        if (browserView != null) {
            browserView.onHidden();
        }
        if (gdzView != null) {
            gdzView.onHidden();
        }
        expandedWidth = windowParams.width;
        expandedHeight = windowParams.height;
        expandedX = windowParams.x;
        expandedY = windowParams.y;
        collapsed = true;
        stopVoiceListening();

        panel.setVisibility(View.GONE);
        bubbleView.setVisibility(View.VISIBLE);
        positionBubbleTopRight();
        updateWindow();
    }

    private void expandFromBubble() {
        if (!collapsed || windowParams == null || bubbleView == null) {
            return;
        }
        collapsed = false;
        bubbleView.setVisibility(View.GONE);
        panel.setVisibility(View.VISIBLE);

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int minW = Math.min(dp(280), Math.max(dp(200), metrics.widthPixels - dp(16)));
        int maxW = Math.max(minW, metrics.widthPixels - dp(16));
        int minH = Math.min(dp(340), Math.max(dp(220), metrics.heightPixels - dp(64)));
        int maxH = Math.max(minH, metrics.heightPixels - dp(48));
        int width = clamp(expandedWidth, minW, maxW);
        int height = clamp(expandedHeight, minH, maxH);
        int maxX = Math.max(dp(8), metrics.widthPixels - width - dp(8));
        int maxY = Math.max(dp(8), metrics.heightPixels - height - dp(8));
        int x = clamp(expandedX, dp(8), maxX);
        int y = clamp(expandedY, dp(8), maxY);
        windowParams.width = width;
        windowParams.height = height;
        windowParams.x = x;
        windowParams.y = y;
        expandedWidth = width;
        expandedHeight = height;
        expandedX = x;
        expandedY = y;

        updateWindow();
        startVoiceListening();
        if (currentTab == 1 && browserView != null) {
            browserView.onShown();
        } else if (currentTab == 2 && gdzView != null) {
            gdzView.onShown();
        }
    }

    private void positionBubbleTopRight() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int size = dp(56);
        int margin = dp(12);
        windowParams.width = size;
        windowParams.height = size;
        windowParams.x = Math.max(dp(8), metrics.widthPixels - size - margin);
        windowParams.y = Math.max(dp(8), getStatusBarHeight() + dp(8));
    }

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) {
            return getResources().getDimensionPixelSize(id);
        }
        return dp(24);
    }

    private void closeWindow() {
        stopVoiceListening();
        saveState();
        stopSelf();
    }

    private void startVoiceListening() {
        if (collapsed || !viewAdded || rootView == null) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            stopVoiceListening();
            if (headerTitle != null) {
                headerTitle.setText("Нет доступа к микрофону");
            }
            return;
        }
        if (!VoiceCommandListener.isAvailable(this)) {
            stopVoiceListening();
            if (headerTitle != null) {
                headerTitle.setText("Распознавание речи недоступно");
            }
            if (!voiceUnavailableToastShown) {
                voiceUnavailableToastShown = true;
                Toast.makeText(this,
                        "На телефоне не найдено распознавание речи",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (voiceListener == null) {
            voiceListener = new VoiceCommandListener(this, new Runnable() {
                @Override
                public void run() {
                    collapseToBubble();
                }
            }, new Runnable() {
                @Override
                public void run() {
                    closeWindow();
                }
            });
        }
        if (voiceListener.start()) {
            if (headerTitle != null) {
                headerTitle.setText("Слушаю: «"
                        + VoiceSettings.getCollapseCommand(this) + "» / «"
                        + VoiceSettings.getCloseCommand(this) + "»");
            }
        }
    }

    private void stopVoiceListening() {
        if (voiceListener != null) {
            voiceListener.stop();
        }
        if (headerTitle != null) {
            headerTitle.setText("Плавающее окно");
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && rootView != null) {
                imm.hideSoftInputFromWindow(rootView.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void updateWindow() {
        if (!viewAdded || rootView == null || windowParams == null) {
            return;
        }
        try {
            windowManager.updateViewLayout(rootView, windowParams);
        } catch (Exception ignored) {
        }
    }

    private void saveState() {
        if (prefs == null || windowParams == null) {
            return;
        }
        int width = collapsed ? expandedWidth : windowParams.width;
        int height = collapsed ? expandedHeight : windowParams.height;
        int x = collapsed ? expandedX : windowParams.x;
        int y = collapsed ? expandedY : windowParams.y;
        prefs.edit()
                .putInt("w", width)
                .putInt("h", height)
                .putInt("x", x)
                .putInt("y", y)
                .apply();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!viewAdded || windowParams == null || rootView == null) {
            return;
        }
        if (collapsed) {
            positionBubbleTopRight();
            updateWindow();
            return;
        }
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int minW = Math.min(dp(280), Math.max(dp(200), metrics.widthPixels - dp(16)));
        int maxW = Math.max(minW, metrics.widthPixels - dp(16));
        int minH = Math.min(dp(340), Math.max(dp(220), metrics.heightPixels - dp(64)));
        int maxH = Math.max(minH, metrics.heightPixels - dp(48));
        windowParams.width = clamp(windowParams.width, minW, maxW);
        windowParams.height = clamp(windowParams.height, minH, maxH);
        int maxX = Math.max(dp(8), metrics.widthPixels - windowParams.width - dp(8));
        int maxY = Math.max(dp(8), metrics.heightPixels - windowParams.height - dp(8));
        windowParams.x = clamp(windowParams.x, dp(8), maxX);
        windowParams.y = clamp(windowParams.y, dp(8), maxY);
        expandedWidth = windowParams.width;
        expandedHeight = windowParams.height;
        expandedX = windowParams.x;
        expandedY = windowParams.y;
        updateWindow();
    }

    @Override
    public void onDestroy() {
        if (voiceListener != null) {
            voiceListener.release();
            voiceListener = null;
        }
        saveState();
        if (browserView != null) {
            browserView.destroyView();
            browserView = null;
        }
        if (gdzView != null) {
            gdzView.destroyView();
            gdzView = null;
        }
        if (viewAdded && rootView != null && windowManager != null) {
            try {
                windowManager.removeView(rootView);
            } catch (Exception ignored) {
            }
        }
        viewAdded = false;
        active = false;
        rootView = null;
        stopForeground(true);
        super.onDestroy();
    }

    private void cleanup() {
        stopVoiceListening();
        if (browserView != null) {
            browserView.destroyView();
            browserView = null;
        }
        if (gdzView != null) {
            gdzView.destroyView();
            gdzView = null;
        }
        if (viewAdded && rootView != null && windowManager != null) {
            try {
                windowManager.removeView(rootView);
            } catch (Exception ignored) {
            }
        }
        viewAdded = false;
        active = false;
        rootView = null;
    }

    private static int clamp(int value, int min, int max) {
        if (max < min) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
