package com.example.gimnazia;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.ByteArrayInputStream;

public class FloatingGdzView extends LinearLayout {

    private final ProgressBar progressBar;
    private WebView webView;

    public FloatingGdzView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setBackgroundColor(ThemeManager.ink(context));

        int primary = ThemeManager.textPrimary(context);
        int secondary = ThemeManager.textSecondary(context);
        int accent = ThemeManager.accent(context);

        LinearLayout toolbar = new LinearLayout(context);
        toolbar.setOrientation(HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(4), dp(3), dp(4), dp(3));
        toolbar.setBackgroundColor(ThemeManager.surface(context));

        toolbar.addView(makeButton(context, "‹", 26, secondary, "Назад",
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack();
                        }
                    }
                }), navParams());

        TextView title = new TextView(context);
        title.setText("ГДЗ · 11 класс");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setIncludeFontPadding(false);
        title.setSingleLine(true);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(6), 0, dp(6), 0);
        title.setTextColor(primary);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LayoutParams.MATCH_PARENT, 1f);
        toolbar.addView(title, titleLp);

        toolbar.addView(makeButton(context, "⟳", 20, accent, "Обновить",
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (webView != null) {
                            webView.reload();
                        }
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

        FrameLayout container = new FrameLayout(context);
        container.setBackgroundColor(ThemeManager.ink(context));

        webView = new WebView(context);
        webView.setBackgroundColor(ThemeManager.ink(context));
        configureWebView();
        container.addView(webView, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        addView(container, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f));

        webView.loadUrl(GdzActivity.GDZ_URL);
    }

    private TextView makeButton(Context context, String label, int sizeSp,
                                int color, String description, OnClickListener listener) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setContentDescription(description);
        button.setClickable(true);
        button.setFocusable(true);
        button.setTextColor(color);
        Drawable mask = ThemeManager.rounded(context, 0xFFFFFFFF, 10f);
        button.setBackground(new RippleDrawable(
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

    private void configureWebView() {
        final Context context = getContext();
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= 33) {
            settings.setAlgorithmicDarkeningAllowed(false);
        } else if (Build.VERSION.SDK_INT >= 29) {
            settings.setForceDark(WebSettings.FORCE_DARK_OFF);
        }

        try {
            CookieManager cookies = CookieManager.getInstance();
            cookies.setAcceptCookie(true);
            cookies.setAcceptThirdPartyCookies(webView, false);
        } catch (Exception ignored) {
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                           WebResourceRequest request) {
                if (GdzActivity.isAdUrl(request.getUrl())) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) {
                    return false;
                }
                String scheme = uri.getScheme();
                if (scheme == null) {
                    return false;
                }
                if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, uri)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(intent);
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                return GdzActivity.isAdUrl(uri);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return GdzActivity.isAdUrl(Uri.parse(url));
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(10);
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                super.onPageCommitVisible(view, url);
                view.evaluateJavascript(
                        GdzActivity.AD_HIDE_JS + GdzActivity.DARK_CSS_JS, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                view.evaluateJavascript(
                        GdzActivity.AD_HIDE_JS + GdzActivity.DARK_CSS_JS, null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                }
            }
        });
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
