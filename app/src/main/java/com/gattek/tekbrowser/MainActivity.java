package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/**
 * TEK BROWSER alpha — a working WebView-based Android browser.
 * Note: Android System WebView uses Chromium but this app is not a Chromium fork.
 */
public class MainActivity extends Activity {
    private static final String HOME_URL = "file:///android_asset/home.html";
    private final ArrayList<WebView> tabs = new ArrayList<>();
    private SharedPreferences preferences;
    private FrameLayout webHost;
    private EditText urlInput;
    private TextView tabsButton;
    private TextView menuButton;
    private int activeTab = -1;
    private boolean purple = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences("tek_settings", MODE_PRIVATE);
        purple = preferences.getBoolean("tek_purple", false);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        buildInterface();
        createTab(HOME_URL);
    }

    private int color(String black, String purpleColor) {
        return Color.parseColor(purple ? purpleColor : black);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable panel(int fill, float radius, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) background.setStroke(dp(1), stroke);
        return background;
    }

    private TextView button(String value, View.OnClickListener click) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color("#E8E8E8", "#DEC7FF"));
        view.setTextSize(19);
        view.setGravity(Gravity.CENTER);
        view.setBackground(panel(color("#171717", "#241730"), 13,
                color("#292929", "#4C3362")));
        view.setOnClickListener(click);
        return view;
    }

    private LinearLayout.LayoutParams buttonSize() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(46), 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        return params;
    }

    private void buildInterface() {
        // Rebuild the controls without destroying any existing page when changing theme.
        ArrayList<WebView> oldTabs = new ArrayList<>(tabs);
        for (WebView tab : oldTabs) {
            ViewGroup parent = (ViewGroup) tab.getParent();
            if (parent != null) parent.removeView(tab);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(dp(7), dp(8), dp(7), dp(5));
        setContentView(root);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView mark = new TextView(this);
        mark.setText("T");
        mark.setTypeface(Typeface.DEFAULT, Typeface.BOLD_ITALIC);
        mark.setTextSize(28);
        mark.setGravity(Gravity.CENTER);
        mark.setTextColor(color("#EEEEEE", "#BB83FF"));
        top.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(50)));

        urlInput = new EditText(this);
        urlInput.setTextSize(14);
        urlInput.setSingleLine(true);
        urlInput.setHint("Pesquisar ou digitar URL");
        urlInput.setHintTextColor(Color.parseColor("#98989E"));
        urlInput.setTextColor(Color.WHITE);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setPadding(dp(14), 0, dp(12), 0);
        urlInput.setSelectAllOnFocus(true);
        urlInput.setBackground(panel(color("#1B1B1D", "#261A31"), 20,
                color("#353537", "#5C3B74")));
        top.addView(urlInput, new LinearLayout.LayoutParams(0, dp(45), 1f));
        urlInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                navigateFromAddress();
                return true;
            }
            return false;
        });

        TextView go = button("➜", v -> navigateFromAddress());
        LinearLayout.LayoutParams goSize = new LinearLayout.LayoutParams(dp(44), dp(45));
        goSize.setMargins(dp(7), 0, 0, 0);
        top.addView(go, goSize);
        root.addView(top, new LinearLayout.LayoutParams(-1, dp(52)));

        webHost = new FrameLayout(this);
        root.addView(webHost, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(0, dp(6), 0, 0);
        bottom.setGravity(Gravity.CENTER);
        bottom.addView(button("‹", v -> {
            WebView w = current(); if (w != null && w.canGoBack()) w.goBack();
        }), buttonSize());
        bottom.addView(button("›", v -> {
            WebView w = current(); if (w != null && w.canGoForward()) w.goForward();
        }), buttonSize());
        bottom.addView(button("⌂", v -> {
            WebView w = current(); if (w != null) w.loadUrl(startUrl());
        }), buttonSize());
        bottom.addView(button("⟳", v -> {
            WebView w = current(); if (w != null) w.reload();
        }), buttonSize());
        tabsButton = button(String.valueOf(Math.max(1, tabs.size())), v -> showTabs());
        bottom.addView(tabsButton, buttonSize());
        menuButton = button("☰", this::showMenu);
        bottom.addView(menuButton, buttonSize());
        root.addView(bottom, new LinearLayout.LayoutParams(-1, dp(56)));

        for (WebView tab : oldTabs) webHost.addView(tab,
                new FrameLayout.LayoutParams(-1, -1));
        refreshTabs();
    }

    private String startUrl() {
        return HOME_URL + (purple ? "?theme=purple" : "?theme=black");
    }

    private WebView current() {
        return (activeTab >= 0 && activeTab < tabs.size()) ? tabs.get(activeTab) : null;
    }

    private void navigateFromAddress() {
        WebView webView = current();
        if (webView == null) return;
        String text = urlInput.getText().toString().trim();
        if (text.isEmpty()) return;
        String destination;
        if (text.startsWith("https://") || text.startsWith("http://")) {
            destination = text;
        } else if (text.matches("(?i)^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}(:[0-9]+)?(/.*)?$") && !text.contains(" ")) {
            destination = "https://" + text;
        } else {
            destination = "https://www.google.com/search?q=" + Uri.encode(text);
        }
        webView.loadUrl(destination);
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
        urlInput.clearFocus();
    }

    private void createTab(String url) {
        if (tabs.size() >= 8) {
            Toast.makeText(this, "Limite de 8 abas para economizar RAM", Toast.LENGTH_SHORT).show();
            return;
        }
        WebView browser = new WebView(this);
        browser.setBackgroundColor(Color.BLACK);
        browser.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) ||
                    "file".equalsIgnoreCase(scheme) && request.getUrl().toString().startsWith(HOME_URL)) {
                    return false;
                }
                // Do not expose file/content or arbitrary external schemes.
                return true;
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                if (view == current()) updateAddress(view);
            }
        });
        browser.setWebChromeClient(new WebChromeClient() {
            @Override public void onReceivedTitle(WebView view, String title) {
                if (view == current()) updateAddress(view);
            }
        });
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        browser.setDownloadListener(new DownloadListener() {
            @Override public void onDownloadStart(String url, String userAgent,
                    String contentDisposition, String mimeType, long contentLength) {
                startSystemDownload(url, userAgent, contentDisposition, mimeType);
            }
        });
        tabs.add(browser);
        webHost.addView(browser, new FrameLayout.LayoutParams(-1, -1));
        activeTab = tabs.size() - 1;
        browser.loadUrl(url.equals(HOME_URL) ? startUrl() : url);
        refreshTabs();
    }

    private void updateAddress(WebView webView) {
        String url = webView.getUrl();
        if (url == null || url.startsWith(HOME_URL)) {
            urlInput.setText("");
        } else {
            urlInput.setText(url);
        }
        if (tabsButton != null) tabsButton.setText(String.valueOf(tabs.size()));
    }

    private void refreshTabs() {
        for (int i = 0; i < tabs.size(); i++)
            tabs.get(i).setVisibility(i == activeTab ? View.VISIBLE : View.GONE);
        if (tabsButton != null) tabsButton.setText(String.valueOf(Math.max(1, tabs.size())));
        WebView w = current();
        if (w != null && urlInput != null) updateAddress(w);
    }

    private void showTabs() {
        String[] titles = new String[tabs.size() + 1];
        for (int i = 0; i < tabs.size(); i++) {
            String title = tabs.get(i).getTitle();
            titles[i] = (i == activeTab ? "● " : "○ ") +
                    ((title == null || title.trim().isEmpty()) ? "Nova aba" :
                     title.substring(0, Math.min(title.length(), 44)));
        }
        titles[titles.length - 1] = "＋ Nova aba";
        new AlertDialog.Builder(this)
                .setTitle("Abas do TEK BROWSER")
                .setItems(titles, (dialog, index) -> {
                    if (index == tabs.size()) createTab(HOME_URL);
                    else { activeTab = index; refreshTabs(); }
                })
                .setNegativeButton("Fechar", null)
                .show();
    }

    private void closeTab() {
        WebView w = current();
        if (w == null) return;
        tabs.remove(activeTab);
        webHost.removeView(w);
        w.stopLoading();
        w.destroy();
        if (tabs.isEmpty()) {
            activeTab = -1;
            createTab(HOME_URL);
        } else {
            activeTab = Math.min(activeTab, tabs.size() - 1);
            refreshTabs();
        }
    }

    private void changeTheme(boolean purpleTheme) {
        purple = purpleTheme;
        preferences.edit().putBoolean("tek_purple", purple).apply();
        buildInterface();
        for (WebView view : tabs) {
            if (view.getUrl() != null && view.getUrl().startsWith(HOME_URL))
                view.loadUrl(startUrl());
        }
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add("Nova aba");
        popup.getMenu().add("Fechar aba");
        popup.getMenu().add("Downloads");
        popup.getMenu().add(purple ? "Tema: Preto AMOLED" : "Tema: Roxo");
        popup.getMenu().add("Sobre");
        popup.setOnMenuItemClickListener(item -> {
            String title = String.valueOf(item.getTitle());
            switch (title) {
                case "Nova aba": createTab(HOME_URL); return true;
                case "Fechar aba": closeTab(); return true;
                case "Downloads":
                    try { startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); }
                    catch (Exception e) { Toast.makeText(this, "Gerenciador indisponível", Toast.LENGTH_SHORT).show(); }
                    return true;
                case "Tema: Preto AMOLED": changeTheme(false); return true;
                case "Tema: Roxo": changeTheme(true); return true;
                case "Sobre":
                    new AlertDialog.Builder(this)
                            .setTitle("TEK BROWSER 0.1.0-alpha")
                            .setMessage("GATTEK • Versão inicial de testes.\n\nMotor de navegação: Android System WebView (Chromium).\nDownloads: Android DownloadManager.\n\nChromium completo e TEK Download Engine multiconexão ainda não estão integrados.")
                            .setPositiveButton("OK", null).show();
                    return true;
                default: return false;
            }
        });
        popup.show();
    }

    private void startSystemDownload(String url, String userAgent, String disposition,
                                     String mimeType) {
        if (url == null || !url.startsWith("https://")) {
            Toast.makeText(this, "Só downloads HTTPS nesta versão", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            String name = URLUtil.guessFileName(url, disposition, mimeType);
            // Prevent path traversal / bad names from server Content-Disposition.
            name = name.replaceAll("[/\\\\\\p{Cntrl}]", "_");
            if (name.isEmpty()) name = "download";
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(name);
            request.setDescription("TEK BROWSER");
            if (mimeType != null && !mimeType.isEmpty()) request.setMimeType(mimeType);
            if (userAgent != null) request.addRequestHeader("User-Agent", userAgent);
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null && !cookies.isEmpty()) request.addRequestHeader("Cookie", cookies);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            dm.enqueue(request);
            Toast.makeText(this, "Download enviado ao Android: " + name, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Falha ao iniciar download: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onBackPressed() {
        WebView browser = current();
        if (browser != null && browser.canGoBack()) browser.goBack();
        else if (tabs.size() > 1) closeTab();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        for (WebView tab : tabs) {
            tab.stopLoading();
            if (tab.getParent() != null) ((ViewGroup) tab.getParent()).removeView(tab);
            tab.destroy();
        }
        tabs.clear();
        super.onDestroy();
    }
}
