package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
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
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

/**
 * TEK BROWSER 0.2.0 alpha.
 *
 * Android WebView prototype (Chromium rendering via the system provider).
 * Not yet the standalone Chromium fork or multiconnection download engine.
 */
public class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/home.html";
    private final ArrayList<WebView> tabs = new ArrayList<>();
    private SharedPreferences prefs;
    private boolean purple;
    private int activeTab = -1;
    private FrameLayout pageHolder;
    private LinearLayout browserBar;
    private LinearLayout bottomBar;
    private EditText address;
    private ProgressBar progress;
    private ToolButton tabButton;
    private ToolButton homeButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("tek_settings", MODE_PRIVATE);
        purple = prefs.getBoolean("tek_purple", false);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        buildShell();
        openTab(HOME);
    }

    private int dp(float n) {
        return (int) (n * getResources().getDisplayMetrics().density + 0.5f);
    }
    private int color(String black, String violet) {
        return Color.parseColor(purple ? violet : black);
    }
    private int accent() { return color("#D8D8DC", "#C38DFF"); }
    private GradientDrawable bg(int fill, int outline, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (outline != Color.TRANSPARENT) g.setStroke(dp(1), outline);
        return g;
    }
    private TextView tekMark() {
        TextView v = new TextView(this);
        v.setText("TEK");
        v.setTextColor(accent());
        v.setTextSize(16);
        v.setLetterSpacing(.07f);
        v.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private void buildShell() {
        ArrayList<WebView> attached = new ArrayList<>(tabs);
        for (WebView tab : attached) {
            if (tab.getParent() instanceof ViewGroup) {
                ((ViewGroup)tab.getParent()).removeView(tab);
            }
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root);

        // The address bar belongs to web pages, not the start page.
        browserBar = new LinearLayout(this);
        browserBar.setPadding(dp(14), dp(9), dp(14), dp(8));
        browserBar.setGravity(Gravity.CENTER_VERTICAL);
        browserBar.setBackgroundColor(color("#070707", "#0B0710"));
        TextView tek = tekMark();
        browserBar.addView(tek, new LinearLayout.LayoutParams(dp(51), dp(44)));

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(13.5f);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(0xff88888e);
        address.setHint("Pesquisar ou digitar URL");
        address.setSelectAllOnFocus(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setPadding(dp(15), 0, dp(15), 0);
        address.setBackground(bg(color("#19191C", "#21182B"), color("#29292D", "#493457"), 17));
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        addressParams.setMargins(dp(3), 0, dp(7), 0);
        browserBar.addView(address, addressParams);
        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                search(address.getText().toString());
                return true;
            }
            return false;
        });
        ToolButton refresh = new ToolButton("refresh");
        browserBar.addView(refresh, new LinearLayout.LayoutParams(dp(40), dp(44)));
        refresh.setOnClickListener(v -> {
            WebView w = current();
            if (w != null) w.reload();
        });
        root.addView(browserBar, new LinearLayout.LayoutParams(-1, dp(61)));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setIndeterminate(false);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent()));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(2)));

        pageHolder = new FrameLayout(this);
        pageHolder.setBackgroundColor(Color.BLACK);
        root.addView(pageHolder, new LinearLayout.LayoutParams(-1, 0, 1));
        for (WebView tab : attached) {
            pageHolder.addView(tab, new FrameLayout.LayoutParams(-1, -1));
        }

        // No big rounded rectangles around every button: quiet black toolbar.
        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(11), dp(4), dp(11), dp(4));
        bottomBar.setBackground(bg(color("#09090A", "#0C0911"), Color.TRANSPARENT, 0));

        ToolButton back = new ToolButton("back");
        ToolButton forward = new ToolButton("forward");
        homeButton = new ToolButton("tek");
        tabButton = new ToolButton("tabs");
        ToolButton menu = new ToolButton("menu");
        addBottom(back);
        addBottom(forward);
        addBottom(homeButton);
        addBottom(tabButton);
        addBottom(menu);
        root.addView(bottomBar, new LinearLayout.LayoutParams(-1, dp(60)));

        back.setOnClickListener(v -> {
            WebView w = current();
            if (w != null && w.canGoBack()) w.goBack();
        });
        forward.setOnClickListener(v -> {
            WebView w = current();
            if (w != null && w.canGoForward()) w.goForward();
        });
        homeButton.setOnClickListener(v -> {
            WebView w = current();
            if (w != null) w.loadUrl(homeUrl());
        });
        tabButton.setOnClickListener(v -> showTabs());
        menu.setOnClickListener(this::showMenu);
        syncChrome();
    }

    private void addBottom(ToolButton b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(51), 1);
        bottomBar.addView(b, lp);
    }
    private String homeUrl() {
        return HOME + (purple ? "?theme=purple" : "?theme=black");
    }
    private WebView current() {
        return activeTab >= 0 && activeTab < tabs.size() ? tabs.get(activeTab) : null;
    }
    private boolean isHome(WebView w) {
        String u = w == null ? null : w.getUrl();
        return u == null || u.startsWith(HOME);
    }
    private void syncChrome() {
        if (browserBar == null || pageHolder == null) return;
        WebView w = current();
        boolean homepage = isHome(w);
        browserBar.setVisibility(homepage ? View.GONE : View.VISIBLE);
        if (progress != null) {
            progress.setVisibility(homepage || w == null || w.getProgress() >= 100 ?
                View.GONE : View.VISIBLE);
            if (w != null) progress.setProgress(w.getProgress());
        }
        if (address != null) address.setText(homepage ? "" : w.getUrl());
        if (tabButton != null) {
            tabButton.count = Math.max(tabs.size(), 1);
            tabButton.invalidate();
        }
        for (int i = 0; i < tabs.size(); i++)
            tabs.get(i).setVisibility(i == activeTab ? View.VISIBLE : View.GONE);
    }

    private void openTab(String url) {
        if (tabs.size() >= 8) {
            Toast.makeText(this, "Limite de 8 abas no modo leve", Toast.LENGTH_SHORT).show();
            return;
        }
        WebView w = new WebView(this);
        w.setBackgroundColor(Color.BLACK);
        WebSettings settings = w.getSettings();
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
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String scheme = req.getUrl().getScheme();
                return !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) ||
                    ("file".equalsIgnoreCase(scheme) && req.getUrl().toString().startsWith(HOME)));
            }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap icon) {
                if (v == current()) syncChrome();
            }
            @Override public void onPageFinished(WebView v, String u) {
                if (v == current()) syncChrome();
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int newProgress) {
                if (view == current()) syncChrome();
            }
        });
        w.setDownloadListener((downloadUrl, userAgent, disposition, mime, size) ->
            systemDownload(downloadUrl, userAgent, disposition, mime));
        tabs.add(w);
        activeTab = tabs.size() - 1;
        pageHolder.addView(w, new FrameLayout.LayoutParams(-1, -1));
        w.loadUrl(HOME.equals(url) ? homeUrl() : url);
        syncChrome();
    }

    private void search(String raw) {
        String text = raw.trim();
        WebView w = current();
        if (w == null || text.isEmpty()) return;
        String destination;
        if (text.startsWith("https://") || text.startsWith("http://")) {
            destination = text;
        } else if (!text.contains(" ") &&
                   text.matches("(?i)^[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}(:[0-9]+)?(/.*)?$")) {
            destination = "https://" + text;
        } else {
            destination = "https://www.google.com/search?q=" + Uri.encode(text);
        }
        w.loadUrl(destination);
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(address.getWindowToken(), 0);
        address.clearFocus();
    }

    private void showTabs() {
        String[] opts = new String[tabs.size() + 1];
        for (int i = 0; i < tabs.size(); i++) {
            String title = tabs.get(i).getTitle();
            if (title == null || title.isEmpty()) title = "Nova aba";
            opts[i] = (i == activeTab ? "●  " : "○  ") +
                title.substring(0, Math.min(48, title.length()));
        }
        opts[tabs.size()] = "＋  Nova aba";
        new AlertDialog.Builder(this).setTitle("Abas abertas")
            .setItems(opts, (dialog, index) -> {
                if (index == tabs.size()) openTab(HOME);
                else { activeTab = index; syncChrome(); }
            }).setNeutralButton("Fechar aba atual", (dialog, which) -> closeTab())
            .setNegativeButton("Cancelar", null).show();
    }

    private void closeTab() {
        WebView w = current();
        if (w == null) return;
        tabs.remove(activeTab);
        if (w.getParent() != null) ((ViewGroup)w.getParent()).removeView(w);
        w.stopLoading();
        w.destroy();
        if (tabs.isEmpty()) { activeTab = -1; openTab(HOME); }
        else { activeTab = Math.min(activeTab, tabs.size()-1); syncChrome(); }
    }

    private void changeTheme(boolean toPurple) {
        purple = toPurple;
        prefs.edit().putBoolean("tek_purple", purple).apply();
        buildShell();
        for (WebView w : tabs)
            if (isHome(w)) w.loadUrl(homeUrl());
        syncChrome();
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add("Nova aba");
        popup.getMenu().add("Fechar aba");
        popup.getMenu().add("Compartilhar página");
        popup.getMenu().add("Downloads");
        popup.getMenu().add(purple ? "Aparência: TEK Black" : "Aparência: TEK Purple");
        popup.getMenu().add("Sobre o TEK BROWSER");
        popup.setOnMenuItemClickListener(item -> {
            String value = item.getTitle().toString();
            switch (value) {
                case "Nova aba": openTab(HOME); return true;
                case "Fechar aba": closeTab(); return true;
                case "Compartilhar página":
                    WebView w = current();
                    if (w != null && !isHome(w)) {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, w.getUrl());
                        startActivity(Intent.createChooser(send, "Compartilhar link"));
                    }
                    return true;
                case "Downloads":
                    try { startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); }
                    catch (Exception e) { Toast.makeText(this, "Downloads indisponíveis", Toast.LENGTH_SHORT).show(); }
                    return true;
                case "Aparência: TEK Black": changeTheme(false); return true;
                case "Aparência: TEK Purple": changeTheme(true); return true;
                case "Sobre o TEK BROWSER":
                    new AlertDialog.Builder(this).setTitle("TEK BROWSER 0.2.0 Alpha")
                        .setMessage("Desenvolvido para a GATTEK.\n\nTemas: TEK Black e TEK Purple.\nMotor atual: Android System WebView (Chromium).\nDownloads: Android DownloadManager.\n\nFork Chromium e TEK Download Engine multiconexão ainda não integrados.")
                        .setPositiveButton("OK", null).show();
                    return true;
                default: return false;
            }
        });
        popup.show();
    }

    private void systemDownload(String url, String agent, String disposition, String mime) {
        if (url == null || !url.startsWith("https://")) {
            Toast.makeText(this, "Apenas downloads HTTPS nesta versão", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            String name = URLUtil.guessFileName(url, disposition, mime);
            name = name.replaceAll("[/\\\\\\p{Cntrl}]", "_");
            if (name.isEmpty()) name = "arquivo";
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setTitle(name);
            req.setDescription("TEK BROWSER");
            if (mime != null && !mime.isEmpty()) req.setMimeType(mime);
            if (agent != null) req.addRequestHeader("User-Agent", agent);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null && !cookie.isEmpty()) req.addRequestHeader("Cookie", cookie);
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager)getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(req);
            Toast.makeText(this, "Download iniciado: " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível iniciar o download", Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onBackPressed() {
        WebView w = current();
        if (w != null && w.canGoBack()) w.goBack();
        else if (tabs.size() > 1) closeTab();
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        for (WebView w : tabs) {
            w.stopLoading();
            if (w.getParent() != null) ((ViewGroup)w.getParent()).removeView(w);
            w.destroy();
        }
        tabs.clear();
        super.onDestroy();
    }

    /** Hand-drawn vector toolbar icons to avoid fonts/emoji looking different per phone. */
    private class ToolButton extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String type;
        int count = 1;
        ToolButton(String icon) {
            super(MainActivity.this);
            type = icon;
            setContentDescription(icon);
            setClickable(true);
            setFocusable(true);
        }
        private void line(Canvas c, float... xy) {
            Path path = new Path();
            path.moveTo(xy[0], xy[1]);
            for (int i = 2; i + 1 < xy.length; i += 2)
                path.lineTo(xy[i], xy[i+1]);
            c.drawPath(path, p);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save();
            float unit = dp(25) / 24f;
            canvas.translate((getWidth() - 24*unit)/2f, (getHeight()-24*unit)/2f);
            canvas.scale(unit, unit);
            p.reset(); p.setAntiAlias(true); p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(1.9f);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color("#CBCBD0", "#C9A1F3"));
            if ("back".equals(type)) {
                line(canvas, 19,12,5,12,11,6);
                line(canvas,5,12,11,18);
            } else if ("forward".equals(type)) {
                line(canvas,5,12,19,12,13,6);
                line(canvas,19,12,13,18);
            } else if ("tabs".equals(type)) {
                canvas.drawRoundRect(3.5f,4,20.5f,20,3.4f,3.4f,p);
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(count >= 10 ? 10 : 12);
                canvas.drawText(String.valueOf(count), 12, 16.2f, p);
            } else if ("menu".equals(type)) {
                line(canvas,4,6,20,6);
                line(canvas,4,12,20,12);
                line(canvas,4,18,20,18);
            } else if ("refresh".equals(type)) {
                canvas.drawArc(4,4,20,20,55,295,false,p);
                line(canvas,19,6,20,12,14,10);
            } else if ("tek".equals(type)) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0,0,24,24,
                        color("#F0F0F0", "#DAAEFF"),
                        color("#68696E", "#71349F"), Shader.TileMode.CLAMP));
                canvas.drawCircle(12,12,12,p);
                p.setShader(null);
                p.setColor(Color.BLACK);
                p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC));
                p.setTextSize(20);
                p.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("T",11.5f,18.8f,p);
            }
            canvas.restore();
        }
    }
}
