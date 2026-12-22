package com.example.gimnazia;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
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
            "ads.yandex.ru",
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
            "ads.betweendigital.com",
            "adform.net",
            "smartadserver.com",
            "3lift.com",
            "casalemedia.com",
            "sharethrough.com",
            "teads.tv",
            "yieldmo.com",
            "adfinity.pro",
            "molot.adfinity.pro",
            "cdn.adfinity.pro",
            "digitalcaramel.com",
            "cdn.digitalcaramel.com",
            "metrics.digitalcaramel.com",
            "acint.net",
            "ussp.io",
            "sape.ru",
            "cdn-rtb.sape.ru",
            "skcrtxr.com",
            "kimberlite.io",
            "bidvol.com",
            "ssp.bidvol.com",
            "otm-r.com",
            "sync.dmp.otm-r.com",
            "opendsp.ru",
            "sync.opendsp.ru",
            "buzzoola.com",
            "tube.buzzoola.com",
            "viqeo.tv",
            "cdn.viqeo.tv",
            "inplayer.ru",
            "videoroll.net",
            "moe.video",
            "cdn1.moe.video"
    };

    private static final String AD_HIDE_JS = "(function(){try{"
            + "window.open=function(){return null;};"
            + "var css='.adv,[caramel-id],#fixblock,[id^=\"yandex_rtb\"],"
            + "[class*=\"advert\"],[class*=\"adslot\"],[class*=\"adsbygoogle\"],"
            + "ins.adsbygoogle,[data-ad],[data-adsbygoogle],"
            + "[class*=\"banner\"],[id*=\"banner\"],"
            + "iframe[src*=\"yandex\"],iframe[src*=\"adfinity\"],iframe[src*=\"caramel\"],"
            + "a[href*=\"yandex.ru/ads\"],a[href*=\"adfinity\"],a[href*=\"digitalcaramel\"]"
            + "{display:none!important;visibility:hidden!important;height:0!important;"
            + "max-height:0!important;overflow:hidden!important;}';"
            + "var st=document.getElementById('gdz-adblock-css');"
            + "if(!st){st=document.createElement('style');st.id='gdz-adblock-css';"
            + "st.type='text/css';st.appendChild(document.createTextNode(css));"
            + "(document.head||document.documentElement).appendChild(st);}"
            + "var sel='.adv,[caramel-id],#fixblock,[id^=\"yandex_rtb\"],"
            + "ins.adsbygoogle,[data-ad],iframe[src*=\"yandex\"],"
            + "iframe[src*=\"adfinity\"],iframe[src*=\"caramel\"]';"
            + "var clean=function(){var n=document.querySelectorAll(sel);"
            + "for(var i=0;i<n.length;i++){try{"
            + "n[i].style.setProperty('display','none','important');"
            + "n[i].style.setProperty('visibility','hidden','important');"
            + "n[i].style.setProperty('height','0','important');"
            + "}catch(e){}}};"
            + "clean();"
            + "if(!window.__gdzAdObs){window.__gdzAdObs=1;"
            + "var mo=new MutationObserver(function(){clean();});"
            + "mo.observe(document.documentElement,{childList:true,subtree:true});"
            + "setInterval(clean,1000);}"
            + "}catch(e){}})();";

    private static final String DARK_CSS_JS = "(function(){try{"
            + "if(window.__gdzDark)return;window.__gdzDark=1;"
            + "var css='html{background:#fff!important;"
            + "filter:invert(0.93) hue-rotate(180deg)!important;}"
            + "html img,html video,html canvas,html picture,html iframe{"
            + "filter:invert(1) hue-rotate(180deg)!important;}"
            + "html ::selection{background:#FF6A35!important;color:#11100E!important;}';"
            + "var st=document.getElementById('gdz-dark-css');"
            + "if(!st){st=document.createElement('style');st.id='gdz-dark-css';"
            + "st.type='text/css';st.appendChild(document.createTextNode(css));"
            + "(document.head||document.documentElement).appendChild(st);}"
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

        findViewById(R.id.gdz_root).setBackgroundColor(ThemeManager.ink(this));
        tvTitle.setTextColor(ThemeManager.textPrimary(this));
        btnBack.setColorFilter(ThemeManager.textPrimary(this));
        btnRefresh.setColorFilter(ThemeManager.textPrimary(this));
        webView.setBackgroundColor(ThemeManager.ink(this));
        progressBar.setProgressTintList(
                android.content.res.ColorStateList.valueOf(ThemeManager.accent(this)));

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
        if (Build.VERSION.SDK_INT >= 33) {
            settings.setAlgorithmicDarkeningAllowed(false);
        } else if (Build.VERSION.SDK_INT >= 29) {
            settings.setForceDark(WebSettings.FORCE_DARK_OFF);
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                           WebResourceRequest request) {
                if (isAdUrl(request.getUrl())) {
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
                return isAdUrl(uri);
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                super.onPageCommitVisible(view, url);
                view.evaluateJavascript(AD_HIDE_JS + DARK_CSS_JS, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(AD_HIDE_JS + DARK_CSS_JS, null);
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

    private boolean isAdUrl(Uri url) {
        if (url == null) {
            return false;
        }
        String host = url.getHost();
        if (isAdHost(host)) {
            return true;
        }
        if (host == null) {
            return false;
        }
        String h = host.toLowerCase(Locale.US);
        String path = url.getPath();
        if (path != null && (h.equals("yandex.ru") || h.endsWith(".yandex.ru"))) {
            String p = path.toLowerCase(Locale.US);
            if (p.startsWith("/ads/") || p.equals("/ads")) {
                return true;
            }
        }
        return false;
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
