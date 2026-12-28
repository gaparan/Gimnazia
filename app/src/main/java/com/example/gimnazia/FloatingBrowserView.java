package com.example.gimnazia;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class FloatingBrowserView extends LinearLayout {

    private final EditText addressView;
    private final FrameLayout container;
    private final ProgressBar progressBar;
    private final TextView placeholder;
    private WebView webView;

    public FloatingBrowserView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setBackgroundColor(0x00000000);

        int primary = ThemeManager.textPrimary(context);
        int secondary = ThemeManager.textSecondary(context);
        int muted = ThemeManager.textMuted(context);
        int accent = ThemeManager.accent(context);

        LinearLayout toolbar = new LinearLayout(context);
        toolbar.setOrientation(HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(4), dp(3), dp(4), dp(3));
        toolbar.setBackgroundColor(ThemeManager.surface(context));

        toolbar.addView(makeNavButton(context, "‹", 26, secondary,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        goBack();
                    }
                }), navParams());

        addressView = new EditText(context);
        addressView.setSingleLine(true);
        addressView.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI);
        addressView.setImeOptions(EditorInfo.IME_ACTION_GO);
        addressView.setHint("Адрес или запрос");
        addressView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        addressView.setIncludeFontPadding(false);
        addressView.setPadding(dp(10), 0, dp(10), 0);
        addressView.setSelectAllOnFocus(true);
        addressView.setTextColor(primary);
        addressView.setHintTextColor(muted);
        addressView.setBackground(ThemeManager.inputBg(context));
        addressView.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO
                        || actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEND) {
                    navigate();
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams addressLp = new LinearLayout.LayoutParams(
                0, dp(36), 1f);
        addressLp.leftMargin = dp(2);
        addressLp.rightMargin = dp(2);
        toolbar.addView(addressView, addressLp);

        toolbar.addView(makeNavButton(context, "⟳", 19, secondary,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        reload();
                    }
                }), navParams());

        toolbar.addView(makeNavButton(context, "→", 20, accent,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        navigate();
                    }
                }), navParams());

        addView(toolbar, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(46)));

        progressBar = new ProgressBar(context, null,
                android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgressTintList(ColorStateList.valueOf(accent));
        progressBar.setProgressBackgroundTintList(
                ColorStateList.valueOf(ThemeManager.hairline(context)));
        progressBar.setVisibility(View.GONE);
        addView(progressBar, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(2)));

        View divider = new View(context);
        divider.setBackgroundColor(ThemeManager.hairline(context));
        addView(divider, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(1)));

        container = new FrameLayout(context);
        container.setBackgroundColor(ThemeManager.board(context));

        placeholder = new TextView(context);
        placeholder.setText("Введите адрес или запрос");
        placeholder.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setIncludeFontPadding(false);
        placeholder.setTextColor(muted);
        placeholder.setPadding(dp(16), dp(16), dp(16), dp(16));
        container.addView(placeholder, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        addView(container, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView makeNavButton(Context context, String label, int sizeSp,
                                   int color, OnClickListener listener) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setClickable(true);
        button.setFocusable(true);
        button.setTextColor(color);
        Drawable mask = ThemeManager.rounded(context, 0xFFFFFFFF, 10f);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(ThemeManager.withAlpha(
                        ThemeManager.textPrimary(context), 0x26)),
                null, mask));
        button.setOnClickListener(listener);
        return button;
    }

    private LinearLayout.LayoutParams navParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        lp.leftMargin = dp(1);
        lp.rightMargin = dp(1);
        return lp;
    }

    private void ensureWebView() {
        if (webView != null) {
            return;
        }
        final Context context = getContext();
        WebView view = new WebView(context);
        view.setBackgroundColor(ThemeManager.board(context));
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(false);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        if (Build.VERSION.SDK_INT >= 33) {
            settings.setAlgorithmicDarkeningAllowed(false);
        } else if (Build.VERSION.SDK_INT >= 29) {
            settings.setForceDark(WebSettings.FORCE_DARK_OFF);
        }

        view.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                return false;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return false;
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap favicon) {
                if (url != null && !"about:blank".equals(url)) {
                    addressView.setText(url);
                }
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(10);
            }

            @Override
            public void onPageCommitVisible(WebView v, String url) {
                super.onPageCommitVisible(v, url);
                v.evaluateJavascript(GdzActivity.DARK_CSS_JS, null);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                progressBar.setVisibility(View.GONE);
                if (url != null && !"about:blank".equals(url)) {
                    addressView.setText(url);
                }
                v.evaluateJavascript(GdzActivity.DARK_CSS_JS, null);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest request,
                                        WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(context,
                            "Не удалось загрузить страницу", Toast.LENGTH_SHORT).show();
                }
            }
        });
        view.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int newProgress) {
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                }
            }
        });

        container.removeAllViews();
        container.addView(view, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        webView = view;
    }

    private void navigate() {
        String input = addressView.getText().toString().trim();
        if (input.isEmpty()) {
            return;
        }
        hideKeyboard();
        addressView.clearFocus();
        ensureWebView();
        webView.loadUrl(normalize(input));
    }

    private String normalize(String input) {
        String lower = input.toLowerCase(Locale.US);
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("about:")) {
            return input;
        }
        boolean looksLikeAddress = !input.contains(" ")
                && (input.contains(".") || lower.startsWith("localhost")
                || input.matches("\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?"));
        if (looksLikeAddress) {
            if (lower.startsWith("localhost")) {
                return "http://" + input;
            }
            return "https://" + input;
        }
        return "https://yandex.ru/search/?text=" + Uri.encode(input);
    }

    private void goBack() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            hideKeyboard();
            addressView.clearFocus();
        }
    }

    private void reload() {
        if (webView != null) {
            webView.reload();
        } else {
            navigate();
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getContext()
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(addressView.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }

    public void onShown() {
        if (webView != null) {
            webView.onResume();
        }
    }

    public void onHidden() {
        if (webView != null) {
            webView.onPause();
        }
        hideKeyboard();
    }

    public void destroyView() {
        if (webView != null) {
            try {
                webView.stopLoading();
                webView.setWebChromeClient(null);
                webView.setWebViewClient(null);
                webView.onPause();
                webView.removeAllViews();
                webView.destroy();
            } catch (Exception ignored) {
            }
            webView = null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
