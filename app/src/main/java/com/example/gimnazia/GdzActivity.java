package com.example.gimnazia;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.util.Locale;

public class GdzActivity extends Activity {

    private static final String GDZ_URL = "https://resheba.top/gdz/11-klass";

    private static final String[] AD_HOSTS = {
            "doubleclick.net",
            "googleadservices.com",
            "googlesyndication.com",
            "google-analytics.com",
            "googletagmanager.com",
            "analytics.google.com",
            "adservice.google.com",
            "an.yandex.ru",
            "adfox.ru",
            "adfox.yandex.ru",
            "ads.adfox.ru",
            "yandexadexchange.net",
            "mc.yandex.ru",
            "top-fwz1.mail.ru",
            "ad.mail.ru",
            "ads.vk.com",
            "ads.vk.ru",
            "adriver.ru",
            "criteo.com",
            "criteo.net",
            "rubiconproject.com",
            "pubmatic.com",
            "openx.net",
            "adnxs.com",
            "taboola.com",
            "outbrain.com",
            "relap.io",
            "propellerads.com",
            "popads.net",
            "adsterra.com",
            "onclickads.net",
            "mgid.com",
            "mediametrics.ru",
            "smi2.ru",
            "luckyads.pro",
            "adcash.com",
            "hilltopads.net",
            "exoclick.com",
            "juicyads.com",
            "trafficjunky.net",
            "amazon-adsystem.com",
            "media.net",
            "serving-sys.com",
            "moatads.com",
            "scorecardresearch.com",
            "quantserve.com",
            "hotjar.com",
            "connect.facebook.net",
            "adhigh.net",
            "betweendigital.com",
            "adform.net",
            "smartadserver.com",
            "3lift.com",
            "casalemedia.com",
            "sharethrough.com",
            "teads.tv",
            "yieldmo.com"
    };

    private static final String AD_HIDE_JS = "(function(){try{"
            + "window.open=function(){return null;};"
            + "var css='[id*=\"advert\"],[class*=\"advert\"],"
            + "[class*=\"banner\"],[id*=\"banner\"],"
            + "[class*=\"adslot\"],[class*=\"adsbygoogle\"],"
            + "[data-ad],[data-adsbygoogle],ins.adsbygoogle,"
            + "iframe[src*=\"ads\"],a[href*=\"an.yandex\"],"
            + "a[href*=\"adfox\"],a[href*=\"doubleclick\"]"
            + "{display:none!important;visibility:hidden!important;height:0!important;}';"
            + "var s=document.createElement('style');s.type='text/css';"
            + "s.appendChild(document.createTextNode(css));"
            + "(document.head||document.documentElement).appendChild(s);"
            + "}catch(e){}})();";

    private WebView webView;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        setContentView(R.layout.activity_gdz);

        applyInsets();

        ImageButton btnBack = findViewById(R.id.btn_gdz_back);
        ImageButton btnRefresh = findViewById(R.id.btn_gdz_refresh);
        TextView tvTitle = findViewById(R.id.tv_gdz_title);
        progressBar = findViewById(R.id.gdz_progress);
        webView = findViewById(R.id.gdz_webview);

        tvTitle.setTextColor(ThemeManager.textPrimary(this));
        btnRefresh.setColorFilter(ThemeManager.textSecondary(this));

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleBack();
            }
        });
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (webView != null) {
                    webView.reload();
                }
            }
        });

        configureWebView();
        webView.loadUrl(GDZ_URL);
    }

    private void applyInsets() {
        final View root = findViewById(R.id.gdz_root);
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

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                           WebResourceRequest request) {
                Uri url = request.getUrl();
                if (url != null && isAdHost(url.getHost())) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                                                    WebResourceRequest request) {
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
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                return isAdHost(uri.getHost());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(AD_HIDE_JS, null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 100) {
                    progressBar.setProgress(100);
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setProgress(newProgress);
                    progressBar.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private boolean isAdHost(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        String h = host.toLowerCase(Locale.US);
        for (String ad : AD_HOSTS) {
            if (h.equals(ad) || h.endsWith("." + ad)) {
                return true;
            }
        }
        return false;
    }

    private void handleBack() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        handleBack();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.loadUrl("about:blank");
            webView.removeAllViews();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
