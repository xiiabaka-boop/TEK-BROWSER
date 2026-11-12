package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.speech.RecognizerIntent;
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
import java.util.WeakHashMap;
import android.graphics.Bitmap;
import android.view.WindowInsets;
import android.os.Build;
import android.view.WindowManager;
import org.json.JSONArray;
import android.widget.ScrollView;
import android.widget.Button;
import android.text.TextWatcher;
import android.text.Editable;
import android.webkit.WebResourceResponse;
import android.webkit.JsPromptResult;
import android.graphics.Rect;
import android.view.ViewTreeObserver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.net.URL;

/**
 * TEK BROWSER 0.6.4 alpha.
 *
 * Android WebView prototype (Chromium rendering via the system provider).
 * WebView renderer with experimental multiconnection downloader and local shields.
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
    private ToolButton bookmarkButton;
    private BrowserStore store;
    private TekShields shields;
    private ToolButton shieldButton;
    private final WeakHashMap<WebView,Bitmap> previews = new WeakHashMap<>();
    private static final int REQUEST_IMAGE=1045, REQUEST_VOICE=1046;
    private boolean voiceFromHome=false;
    private String translationOriginalUrl=null;
    private boolean translationErrorShown=false;
    private boolean chromeCollapsed=false, keyboardVisible=false, tabOverviewVisible=false;
    private boolean fingerScrolling=false;
    private long lastChromeChange=0;
    private TekAddressSuggest addressSuggestions;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("tek_settings", MODE_PRIVATE);
        store = new BrowserStore(this);
        shields = new TekShields(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        purple = TekTheme.index(this)==1;
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        buildShell();
        restoreTabs();
        if(Build.VERSION.SDK_INT>=33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},3005);
    }

    private void restoreTabs() {
        String stored = prefs.getString("tek_tabs", "");
        try {
            JSONArray urls = new JSONArray(stored);
            for (int i=0; i<Math.min(urls.length(),8); i++) {
                String u=urls.optString(i,HOME);
                openTab(u.startsWith("https://")||u.startsWith("http://") ? u : HOME);
            }
        } catch(Exception ignored) {}
        if(tabs.isEmpty())openTab(HOME);
        activeTab=Math.min(Math.max(0,prefs.getInt("tek_active_tab",0)),tabs.size()-1);
        syncChrome();
    }
    private void saveTabs() {
        JSONArray list=new JSONArray();
        for(WebView w:tabs) {
            String u=w.getUrl();
            list.put(u!=null&&(u.startsWith("https://")||u.startsWith("http://"))?u:HOME);
        }
        prefs.edit().putString("tek_tabs",list.toString()).putInt("tek_active_tab",activeTab).apply();
    }
    @Override protected void onPause(){saveTabs();super.onPause();}

    private int dp(float n) {
        return (int) (n * getResources().getDisplayMetrics().density + 0.5f);
    }
    private int color(String black, String violet) {
        return Color.parseColor(purple ? violet : black);
    }
    private int accent() { return TekTheme.accent(this); }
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
        root.setBackgroundColor(TekTheme.base(this));
        setContentView(root);
        // Android 11+ IME visibility: hide browser toolbar whenever the software keyboard is shown.
        if(Build.VERSION.SDK_INT>=30){
            root.setOnApplyWindowInsetsListener((view,insets)->{
                boolean ime=insets.isVisible(WindowInsets.Type.ime());
                keyboardVisible=ime;applyToolbarVisibility();
                if(Build.VERSION.SDK_INT>=35){
                    int nav=ime?0:insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                    if(root.getPaddingBottom()!=nav)root.setPadding(0,0,0,nav);
                }
                return insets;
            });
        }

        // Samsung / Android 13: layout resize detection works even when the IME
        // opens inside HTML inputs on the WebView homepage.
        final ViewTreeObserver.OnGlobalLayoutListener keyboardObserver=()->{
            if(bottomBar==null||!root.isAttachedToWindow())return;
            Rect visible=new Rect();
            root.getWindowVisibleDisplayFrame(visible);
            int screen=getResources().getDisplayMetrics().heightPixels;
            boolean ime=(screen-visible.bottom)>dp(145);
            if(keyboardVisible!=ime){keyboardVisible=ime;applyToolbarVisibility();}
        };
        root.getViewTreeObserver().addOnGlobalLayoutListener(keyboardObserver);
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){
                root.getViewTreeObserver().removeOnGlobalLayoutListener(keyboardObserver);
            }
        });

        // The address bar belongs to web pages, not the start page.
        browserBar = new LinearLayout(this);
        boolean narrow=getResources().getDisplayMetrics().widthPixels/
            getResources().getDisplayMetrics().density<400f;
        browserBar.setPadding(dp(narrow?7:14), dp(9), dp(narrow?7:14), dp(8));
        browserBar.setGravity(Gravity.CENTER_VERTICAL);
        browserBar.setBackgroundColor(TekTheme.base(this));
        TextView tek = tekMark();
        browserBar.addView(tek, new LinearLayout.LayoutParams(dp(narrow?37:51), dp(44)));

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(narrow?12.5f:13.5f);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(0xff88888e);
        address.setHint(TekLocale.tr(this,"Pesquisar ou digitar URL"));
        address.setSelectAllOnFocus(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setPadding(dp(narrow?9:15), 0, dp(narrow?9:15), 0);
        address.setBackground(bg(TekTheme.surface(this), TekTheme.accent(this), 17));
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        addressParams.setMargins(dp(3), 0, dp(7), 0);
        browserBar.addView(address, addressParams);
        TekIcon voiceButton=new TekIcon(this,"mic",accent());
        voiceButton.setContentDescription(TekLocale.tr(this,"Pesquisa por voz"));
        browserBar.addView(voiceButton,new LinearLayout.LayoutParams(dp(narrow?31:34),dp(40)));
        voiceButton.setOnClickListener(v->startVoiceSearch(false));
        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                search(address.getText().toString());
                return true;
            }
            return false;
        });
        addressSuggestions = new TekAddressSuggest(this,address,store,this::search);
        ToolButton refresh = new ToolButton("refresh");
        browserBar.addView(refresh, new LinearLayout.LayoutParams(dp(narrow?34:40), dp(44)));
        refresh.setOnClickListener(v -> {
            WebView w = current();
            if (w != null) w.reload();
        });
        shieldButton = new ToolButton("shield");
        browserBar.addView(shieldButton, new LinearLayout.LayoutParams(dp(narrow?33:37),dp(44)));
        shieldButton.setOnClickListener(v -> showShields());
        bookmarkButton = new ToolButton("bookmark");
        if(!narrow)browserBar.addView(bookmarkButton, new LinearLayout.LayoutParams(dp(38), dp(44)));
        bookmarkButton.setOnClickListener(v -> saveCurrentBookmark());
        root.addView(browserBar, new LinearLayout.LayoutParams(-1, dp(61)));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setIndeterminate(false);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent()));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(2)));

        pageHolder = new FrameLayout(this);
        pageHolder.setBackgroundColor(TekTheme.base(this));
        root.addView(pageHolder, new LinearLayout.LayoutParams(-1, 0, 1));
        for (WebView tab : attached) {
            pageHolder.addView(tab, new FrameLayout.LayoutParams(-1, -1));
        }

        // No big rounded rectangles around every button: quiet black toolbar.
        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(10), dp(3), dp(10), dp(3));
        bottomBar.setBackground(bg(TekTheme.base(this), Color.TRANSPARENT, 0));

        ToolButton downloads = new ToolButton("download");
        homeButton = new ToolButton("tek");
        tabButton = new ToolButton("tabs");
        ToolButton menu = new ToolButton("menu");
        addBottom(downloads);
        addBottom(homeButton);
        addBottom(tabButton);
        addBottom(menu);
        root.addView(bottomBar, new LinearLayout.LayoutParams(-1, dp(66)));
        downloads.setContentDescription(TekLocale.tr(this,"Downloads"));
        homeButton.setContentDescription(TekLocale.tr(this,"Início"));
        tabButton.setContentDescription(TekLocale.tr(this,"Abas"));
        menu.setContentDescription("Menu");
        downloads.setOnClickListener(v->startActivity(new Intent(this,DownloadActivity.class)));
        homeButton.setOnClickListener(v -> {
            WebView w = current();
            if (w != null) w.loadUrl(homeUrl());
        });
        tabButton.setOnClickListener(v -> showTabManager());
        menu.setOnClickListener(this::showMenu);
        syncChrome();
    }

    private void addBottom(ToolButton b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(60), 1);
        bottomBar.addView(b, lp);
    }
    private String homeUrl() {
        return HOME + "?theme="+TekTheme.id(this)+"&suggest="+
            (prefs.getBoolean("tek_suggestions",true)?"1":"0")+"&lang="+TekLocale.code(this);
    }
    private WebView current() {
        return activeTab >= 0 && activeTab < tabs.size() ? tabs.get(activeTab) : null;
    }
    private boolean isHome(WebView w) {
        String u = w == null ? null : w.getUrl();
        return u == null || u.startsWith(HOME);
    }
    private void applyToolbarVisibility(){
        if(browserBar==null||bottomBar==null)return;
        boolean home=isHome(current());
        // INVISIBLE keeps the toolbar slots measured: GONE was resizing the WebView,
        // generating scroll callbacks and a visible flash on some Samsung devices.
        boolean autoHide=prefs.getBoolean("tek_auto_hide",false);
        browserBar.setVisibility(home||autoHide&&chromeCollapsed?View.GONE:View.VISIBLE);
        bottomBar.setVisibility(keyboardVisible||autoHide&&!home&&chromeCollapsed?View.GONE:View.VISIBLE);
    }
    private void setChromeCollapsed(boolean hide){
        if(!prefs.getBoolean("tek_auto_hide",false)&&hide)return;
        if(chromeCollapsed==hide)return;
        long now=android.os.SystemClock.uptimeMillis();
        if(hide&&now-lastChromeChange<650)return;
        chromeCollapsed=hide;lastChromeChange=now;applyToolbarVisibility();
    }
    private void syncChrome() {
        if (browserBar == null || pageHolder == null) return;
        WebView w = current();
        boolean homepage = isHome(w);
        applyToolbarVisibility();
        if (progress != null) {
            // Keep this 2dp slot in the layout to avoid resizing the page on load events.
            progress.setVisibility(homepage || w == null || w.getProgress() >= 100 ?
                View.INVISIBLE : View.VISIBLE);
            if (w != null) progress.setProgress(w.getProgress());
        }
        if(address!=null&&!address.hasFocus()){
            String value=homepage||w==null?"":w.getUrl();
            if(value==null)value="";
            if(!value.contentEquals(address.getText()))address.setText(value);
        }
        if (tabButton != null) {
            tabButton.count = Math.max(tabs.size(), 1);
            tabButton.invalidate();
        }
        if (shieldButton != null) { shieldButton.selected=shields.enabled();shieldButton.invalidate(); }
        if (bookmarkButton != null) {
            bookmarkButton.selected = w != null && store != null && store.isBookmarked(w.getUrl());
            bookmarkButton.invalidate();
        }
        // Show the chosen WebView first, and keep background tabs measured.
        // GONE forced costly WebView relayouts during every tab transition.
        if(w!=null && w.getVisibility()!=View.VISIBLE){
            w.setVisibility(View.VISIBLE);
            w.bringToFront();
        }
        for(WebView tab:tabs){
            if(tab!=w && tab.getVisibility()!=View.INVISIBLE)
                tab.setVisibility(View.INVISIBLE);
        }
    }

    private void openTab(String url) {
        cachePreview(current());
        if (tabs.size() >= 8) {
            Toast.makeText(this, "Limite de 8 abas no modo leve", Toast.LENGTH_SHORT).show();
            return;
        }
        WebView w = new WebView(this);
        w.setBackgroundColor(TekTheme.base(this));
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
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
                if ("magnet".equalsIgnoreCase(scheme)) {
                    if(req.isForMainFrame())TorrentActivity.openMagnet(MainActivity.this,req.getUrl().toString());
                    return true;
                }
                if ("tek".equalsIgnoreCase(scheme)) {
                    String host=req.getUrl().getHost();
                    if("bookmarks".equalsIgnoreCase(host))showCollection(true);
                    if("shortcuts".equalsIgnoreCase(host)&&req.isForMainFrame()&&isHome(view)){
                        try{
                            String payload=req.getUrl().getQueryParameter("data");
                            if(payload!=null&&payload.length()<12000){
                                JSONArray source=new JSONArray(payload),safe=new JSONArray();
                                for(int i=0;i<Math.min(source.length(),20);i++){
                                    org.json.JSONObject item=source.optJSONObject(i);
                                    if(item==null)continue;
                                    String name=item.optString("name").trim(),link=item.optString("url").trim();
                                    if(name.length()>0&&name.length()<=25&&
                                        (link.startsWith("https://")||link.startsWith("http://"))&&link.length()<500){
                                        safe.put(new org.json.JSONObject().put("name",name).put("url",link));
                                    }
                                }
                                prefs.edit().putString("tek_shortcuts",safe.toString()).apply();
                            }
                        }catch(Exception ignored){}
                    }
                    return true;
                }
                return !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) ||
                    ("file".equalsIgnoreCase(scheme) && req.getUrl().toString().startsWith(HOME)));
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest request,
                    android.webkit.WebResourceError error){
                if(request.isForMainFrame()&&isTranslationUrl(request.getUrl().toString())&&
                        translationOriginalUrl!=null&&!translationErrorShown&&v==current()){
                    translationErrorShown=true;
                    new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Falha ao traduzir site")
                        .setMessage("O Google Tradutor não conseguiu carregar esta página. Abrir o site original?")
                        .setPositiveButton("Abrir original",(d,x)->v.loadUrl(translationOriginalUrl))
                        .setNegativeButton("Cancelar",null).show();
                }
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request) {
                return shields.filter(v,request);
            }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap icon) {
                shields.opened(v,u);
                // Record slow pages too; onPageFinished may never fire if interrupted.
                store.visit(u,u);
                if (v == current()){setChromeCollapsed(false);syncChrome();}
            }
            @Override public void doUpdateVisitedHistory(WebView v,String u,boolean isReload){
                // Includes same-document navigation (History API / pushState).
                if(!isReload)store.visit(v.getTitle(),u);
            }
            @Override public void onPageFinished(WebView v, String u) {
                if(u!=null&&u.startsWith(HOME)){
                    String saved=prefs.getString("tek_shortcuts",null);
                    if(saved!=null) v.evaluateJavascript("window.tekLoadShortcuts("+saved+")",null);
                }
                store.visit(v.getTitle(),u);
                shields.cosmetic(v,u);
                if (v == current()) {
                    syncChrome();
                    // Previews are captured only on tab switch/overview, not while browsing.
                    // Repeated WebView.draw() calls could cause a transient redraw on some GPUs.
                }
            }
        });
        w.setOnTouchListener((view,event)->{
            int action=event.getActionMasked();
            if(action==android.view.MotionEvent.ACTION_DOWN)fingerScrolling=true;
            else if(action==android.view.MotionEvent.ACTION_UP||
                    action==android.view.MotionEvent.ACTION_CANCEL)fingerScrolling=false;
            return false;
        });
        w.setOnScrollChangeListener((view,x,y,oldX,oldY)->{
            // Ignore layout-induced/programmatic scrolling. React to user drag only.
            if(!fingerScrolling||w!=current()||isHome(w)||address.hasFocus()||
                    keyboardVisible||tabOverviewVisible)return;
            int delta=y-oldY;
            if(delta>dp(20)&&y>dp(150))setChromeCollapsed(true);
            else if(delta< -dp(20))setChromeCollapsed(false);
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsPrompt(WebView view,String url,String message,
                                                 String defaultValue,JsPromptResult result){
                if(url!=null&&url.startsWith(HOME)&&view.getUrl()!=null&&
                    view.getUrl().startsWith(HOME)&&message!=null&&
                    (message.startsWith("tek-suggest:")||message.startsWith("tek-ime:")||message.startsWith("tek-voice:"))){
                    if(message.startsWith("tek-voice:")){result.confirm("");startVoiceSearch(true);return true;}
                    if(message.startsWith("tek-ime:")){
                        result.confirm("");
                        keyboardVisible=message.endsWith("1");applyToolbarVisibility();
                        return true;
                    }
                    result.confirm("");
                    String query=message.substring("tek-suggest:".length()).trim();
                    if(query.length()>1&&query.length()<=120&&prefs.getBoolean("tek_suggestions",true)){
                        TekSuggest.fetch(query,items->{
                            if(!isFinishing()&&isHome(view))
                                view.evaluateJavascript("window.tekReceiveSuggestions("+
                                    JSONObject.quote(query)+","+items.toString()+")",null);
                        });
                    }
                    return true;
                }
                return super.onJsPrompt(view,url,message,defaultValue,result);
            }
            @Override public void onProgressChanged(WebView view, int newProgress) {
                if (view == current()) syncChrome();
            }
        });
        w.setOnLongClickListener(v->{
            WebView.HitTestResult hit=w.getHitTestResult();
            if(hit!=null&&(hit.getType()==WebView.HitTestResult.IMAGE_TYPE ||
                hit.getType()==WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)){
                String imageUrl=hit.getExtra();
                if(imageUrl!=null&&imageUrl.startsWith("https://")){
                    imageActions(imageUrl);return true;
                }
            }
            return false;
        });
        w.setDownloadListener((downloadUrl, userAgent, disposition, mime, size) -> {
            if(downloadUrl!=null && downloadUrl.startsWith("https://") &&
                (downloadUrl.toLowerCase(Locale.ROOT).contains(".torrent") ||
                (mime!=null&&mime.toLowerCase(Locale.ROOT).contains("bittorrent")))){
                new AlertDialog.Builder(this).setTitle("Arquivo BitTorrent")
                    .setMessage("Abrir no TEK Torrents para baixar pelo protocolo BitTorrent?")
                    .setNegativeButton("Cancelar",null)
                    .setNeutralButton("Baixar .torrent",(d,which)->confirmDownload(downloadUrl,userAgent,disposition,mime))
                    .setPositiveButton("Abrir Torrent",(d,which)->TorrentActivity.openUrl(this,downloadUrl))
                    .show();
            }else confirmDownload(downloadUrl, userAgent, disposition, mime);
        });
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
        if(addressSuggestions!=null)addressSuggestions.dismiss();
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

    private void cachePreview(WebView w){
        if(w==null)return;
        Bitmap b=TekTabs.snapshot(w);
        if(b!=null)previews.put(w,b);
    }
    private void closeTab(){closeTabAt(activeTab);}
    private void closeTabAt(int index){
        if(index<0||index>=tabs.size())return;
        WebView w=tabs.remove(index);
        shields.forget(w);previews.remove(w);
        if(w.getParent()!=null)((ViewGroup)w.getParent()).removeView(w);
        w.stopLoading();w.destroy();
        if(tabs.isEmpty()){activeTab=-1;openTab(HOME);}
        else{
            if(index<activeTab)activeTab--;
            else if(index==activeTab)activeTab=Math.min(activeTab,tabs.size()-1);
            if(!tabOverviewVisible){setChromeCollapsed(false);syncChrome();}
        }
        saveTabs();
    }
    private void closeAllTabs(){
        for(WebView w:new ArrayList<>(tabs)){
            shields.forget(w);previews.remove(w);
            if(w.getParent()!=null)((ViewGroup)w.getParent()).removeView(w);
            w.stopLoading();w.destroy();
        }
        tabs.clear();activeTab=-1;openTab(HOME);saveTabs();
    }

    private void changeTheme(int theme) {
        if(addressSuggestions!=null)addressSuggestions.dismiss();
        TekTheme.set(this,theme);
        purple=theme==1;
        buildShell();
        for(WebView w:tabs)if(isHome(w))w.loadUrl(homeUrl());
        syncChrome();
    }
    private void showAppearance(){TekAppearance.show(this,this::changeTheme);}
    private void toggleSuggestions(){
        boolean enable=!prefs.getBoolean("tek_suggestions",true);
        prefs.edit().putBoolean("tek_suggestions",enable).apply();
        for(WebView w:tabs)if(isHome(w))w.loadUrl(homeUrl());
        Toast.makeText(this,enable?"Sugestões online ativadas":"Sugestões online desativadas",Toast.LENGTH_SHORT).show();
    }
    private void chooseImage(){
        Intent pick=new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("image/*");pick.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(pick,"Escolher imagem"),REQUEST_IMAGE);
    }
    private void imageActions(String url){
        new TekSheet(this,purple)
            .item("search","Pesquisar imagem","Abrir pesquisa visual pelo endereço",()->{
                WebView w=current();
                if(w!=null)w.loadUrl("https://lens.google.com/uploadbyurl?url="+Uri.encode(url));
            })
            .item("download","Baixar imagem","Salvar com TEK Downloads",()->confirmDownload(url,"","","image/*"))
            .item("copy","Copiar endereço","Link HTTPS da imagem",()->{
                ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Imagem",url));
                Toast.makeText(this,"Link copiado",Toast.LENGTH_SHORT).show();
            })
            .item("share","Compartilhar imagem","Enviar o endereço",()->{
                Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT,url);startActivity(Intent.createChooser(i,"Compartilhar"));
            }).show("Imagem da página");
    }

    private void startVoiceSearch(boolean fromHome){
        voiceFromHome=fromHome;
        try{
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,TekLocale.speech(this));
            i.putExtra(RecognizerIntent.EXTRA_PROMPT,TekLocale.tr(this,"Pesquisa por voz"));
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
            startActivityForResult(i,REQUEST_VOICE);
        }catch(Exception e){
            Toast.makeText(this,"Instale ou ative um serviço de reconhecimento de fala no Android.",Toast.LENGTH_LONG).show();
        }
    }
    private void chooseAppLanguage(){
        new AlertDialog.Builder(this).setTitle(TekLocale.tr(this,"Idioma do aplicativo"))
            .setSingleChoiceItems(TekLocale.NAMES,TekLocale.index(this),(dialog,index)->{
                dialog.dismiss();
                if(index==TekLocale.index(this))return;
                TekLocale.set(this,index);
                if(addressSuggestions!=null)addressSuggestions.dismiss();
                buildShell();
                for(WebView w:tabs)if(isHome(w))w.loadUrl(homeUrl());
                syncChrome();
                Toast.makeText(this,TekLocale.NAMES[index],Toast.LENGTH_SHORT).show();
            }).setNegativeButton(TekLocale.tr(this,"Cancelar"),null).show();
    }
    private boolean isTranslationUrl(String url){
        if(url==null)return false;
        try{
            String h=Uri.parse(url).getHost();
            return h!=null&&(h.equals("translate.google.com")||h.endsWith(".translate.goog"));
        }catch(Exception e){return false;}
    }
    private void showTranslatePage(){
        WebView page=current();String url=page==null?null:page.getUrl();
        if(isTranslationUrl(url)&&translationOriginalUrl!=null){
            new AlertDialog.Builder(this).setTitle("Tradução da página")
                .setMessage("Alguns sites não funcionam no proxy do Google Tradutor. Você pode voltar ao original ou tentar outro idioma.")
                .setPositiveButton("Abrir página original",(dialog,which)->{
                    WebView active=current();if(active!=null)active.loadUrl(translationOriginalUrl);
                })
                .setNeutralButton("Mudar idioma",(dialog,which)->chooseTranslationLanguage(translationOriginalUrl))
                .setNegativeButton("Cancelar",null).show();
            return;
        }
        if(url==null||!(url.startsWith("https://")||url.startsWith("http://"))){
            Toast.makeText(this,"Abra um site para traduzir a página.",Toast.LENGTH_SHORT).show();return;
        }
        chooseTranslationLanguage(url);
    }
    private void chooseTranslationLanguage(String originalUrl){
        int previous=prefs.getInt("tek_translate_lang",TekLocale.index(this));
        new AlertDialog.Builder(this).setTitle(TekLocale.tr(this,"Idioma da tradução"))
            .setSingleChoiceItems(TekLocale.NAMES,previous,(dialog,index)->{
                dialog.dismiss();prefs.edit().putInt("tek_translate_lang",index).apply();
                String language=TekLocale.CODES[index];
                translationOriginalUrl=originalUrl;
                translationErrorShown=false;
                String translated="https://translate.google.com/translate?sl=auto&tl="+
                    Uri.encode(language)+"&u="+Uri.encode(originalUrl);
                WebView active=current();if(active!=null)active.loadUrl(translated);
                Toast.makeText(this,"Tradução externa: se o site falhar, toque em Traduzir página para voltar ao original.",Toast.LENGTH_LONG).show();
            }).setNegativeButton(TekLocale.tr(this,"Cancelar"),null).show();
    }
    private void showMenu(View anchor) {
        new TekSheet(this,purple)
            .section(TekLocale.tr(this,"NAVEGAÇÃO"))
            .item("plus",TekLocale.tr(this,"Nova aba"),"Abrir uma nova página",()->openTab(HOME))
            .item("tabs",TekLocale.tr(this,"Gerenciar abas"),tabs.size()+" abertas",this::showTabManager)
            .item("private",TekLocale.tr(this,"Nova aba privada"),"Sessão separada",()->startActivity(new Intent(this,PrivateActivity.class)))
            .section(TekLocale.tr(this,"BIBLIOTECA"))
            .item("bookmark",TekLocale.tr(this,"Favoritos"),"Seus sites salvos",()->showCollection(true))
            .item("history",TekLocale.tr(this,"Histórico"),"Páginas visitadas",()->showCollection(false))
            .item("download",TekLocale.tr(this,"Downloads"),"TEK Download Manager",()->startActivity(new Intent(this,DownloadActivity.class)))
            .section(TekLocale.tr(this,"PERSONALIZAÇÃO"))
            .item("mic",TekLocale.tr(this,"Pesquisa por voz"),"Falar para preencher a pesquisa",()->startVoiceSearch(isHome(current())))
            .item("translate",TekLocale.tr(this,"Traduzir página"),"Tradução online da página atual",this::showTranslatePage)
            .item("globe",TekLocale.tr(this,"Idioma do aplicativo"),TekLocale.NAMES[TekLocale.index(this)],this::chooseAppLanguage)
            .item("palette",TekLocale.tr(this,"Aparência e temas"),TekTheme.NAMES[TekTheme.index(this)],this::showAppearance)
            .item("search",TekLocale.tr(this,"Sugestões de pesquisa"),prefs.getBoolean("tek_suggestions",true)?"Ativadas • Google":"Desativadas",this::toggleSuggestions)
            .item("image",TekLocale.tr(this,"Pesquisar por imagem"),"Galeria ou imagens de páginas",this::chooseImage)
            .section(TekLocale.tr(this,"PROTEÇÃO E AJUSTES"))
            .item("shield",TekLocale.tr(this,"TEK Shields"),shields.enabled()?"Proteção ativa":"Proteção desativada",this::showShields)
            .item("connections",TekLocale.tr(this,"Conexões de download"),prefs.getInt("tek_connections",8)+" conexões",this::chooseConnections)
            .item("tabs","Ocultar barras ao rolar",prefs.getBoolean("tek_auto_hide",false)?"Ativado":"Desativado (recomendado)",()->{
                boolean next=!prefs.getBoolean("tek_auto_hide",false);
                prefs.edit().putBoolean("tek_auto_hide",next).apply();
                setChromeCollapsed(false);applyToolbarVisibility();
                Toast.makeText(this,next?"Barras automáticas ativadas":"Barras fixas ativadas",Toast.LENGTH_SHORT).show();
            })
            .item("history","Limpar dados de navegação","Histórico, cookies e cache",this::showClearBrowsingData)
            .item("shield","Senhas e preenchimento automático","Gerenciador de senhas do Android",this::showPasswordOptions)
            .item("download","TEK Torrents","Links magnet e arquivos .torrent",()->startActivity(new Intent(this,TorrentActivity.class)))
            .section(TekLocale.tr(this,"PÁGINA"))
            .item("forward","Avançar página","Ir à próxima página do histórico",()->{
                WebView w=current();if(w!=null&&w.canGoForward())w.goForward();
            })
            .item("share",TekLocale.tr(this,"Compartilhar página"),"Enviar o endereço atual",this::shareCurrentPage)
            .item("close",TekLocale.tr(this,"Fechar aba atual"),"Encerrar a página selecionada",this::closeTab)
            .item("info",TekLocale.tr(this,"Sobre o TEK BROWSER"),"Versão 0.6.4 Alpha",this::showAbout)
            .show("TEK / BROWSER");
    }
    private void shareCurrentPage(){
        WebView w=current();
        if(w==null||isHome(w))return;
        Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT,w.getUrl());
        startActivity(Intent.createChooser(i,"Compartilhar página"));
    }
    private void showAbout(){
        new AlertDialog.Builder(this).setTitle("TEK BROWSER 0.6.4 Alpha")
            .setMessage("GATTEK • 6 temas • navegador gratuito e sem anúncios próprios.\\n\\nAbas reais com prévias, menu próprio, downloads com biblioteca em tela cheia, TEK Shields com EasyList, EasyPrivacy e proteção por site.\\n\\nMotor: Android System WebView. O bloqueio de anúncios ainda não equivale ao Brave Shields. Versão experimental.")
            .setPositiveButton("OK",null).show();
    }
    private void showShields(){
        WebView w=current();String host=shields.hostFor(w);
        String level=shields.mode();
        String levelName="basico".equals(level)?"Básico":"rigoroso".equals(level)?"Rigoroso":"Equilibrado";
        TekSheet sheet=new TekSheet(this,purple);
        sheet.section("PROTEÇÃO");
        sheet.item("shield","TEK Shields: "+(shields.enabled()?"Ligado":"Desligado"),
            shields.count(w)+" requisições bloqueadas",()->{shields.toggle("enabled");showShields();});
        sheet.item("shield","Nível: "+levelName,"Equilibrado é o padrão",()->
            new AlertDialog.Builder(this).setTitle("Nível de proteção")
                .setItems(new String[]{"Básico","Equilibrado","Rigoroso"},(d,which)->{
                    shields.setMode(new String[]{"basico","equilibrado","rigoroso"}[which]);
                    showShields();
                }).setNegativeButton("Cancelar",null).show());
        sheet.item("shield","Bloquear anúncios: "+(shields.ads()?"Sim":"Não"),
            "Regras de publicidade",()->{shields.toggle("ads");showShields();});
        sheet.item("shield","Bloquear rastreadores: "+(shields.trackers()?"Sim":"Não"),
            "Regras de privacidade",()->{shields.toggle("trackers");showShields();});
        sheet.item("download","Atualizar EasyList e EasyPrivacy",
            shields.updating()?"Atualizando listas...":shields.rulesLoaded()+" domínios carregados",
            ()->{shields.refresh();Toast.makeText(this,"Atualização de filtros iniciada",Toast.LENGTH_LONG).show();});
        sheet.item("plus","Bloquear domínio personalizado","Ex.: ads.exemplo.com",()->{
            EditText field=new EditText(this);field.setSingleLine(true);field.setHint("ads.exemplo.com");
            new AlertDialog.Builder(this).setTitle("Bloquear domínio")
                .setView(field).setNegativeButton("Cancelar",null)
                .setPositiveButton("Adicionar",(d,x)->Toast.makeText(this,
                    shields.addCustomDomain(field.getText().toString())?"Domínio adicionado":"Domínio inválido",
                    Toast.LENGTH_LONG).show()).show();
        });
        sheet.item("trash","Limpar domínios personalizados","Apagar regras adicionadas manualmente",()->
            new AlertDialog.Builder(this).setTitle("Remover suas regras?")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Limpar",(d,x)->shields.clearCustomDomains()).show());
        if(host!=null&&!host.isEmpty()){
            sheet.section("SITE ATUAL");
            sheet.item("shield",shields.excepted(host)?"Reativar proteção neste site":"Desativar neste site",
                host,()->{shields.setException(host,!shields.excepted(host));showShields();});
        }
        sheet.item("info","Sobre o bloqueador","Listas com suporte parcial",()->
            new AlertDialog.Builder(this).setTitle("TEK Shields")
                .setMessage("Bloqueia domínios conhecidos com regras compatíveis das listas EasyList e EasyPrivacy e esconde alguns elementos de anúncios. Regras avançadas ainda não são suportadas pelo Android WebView. Não equivale ao Brave Shields.")
                .setPositiveButton("OK",null).show());
        sheet.show("TEK Shields");
    }

    private void confirmDownload(String url,String agent,String disposition,String mime) {
        if(url==null||!url.startsWith("https://")){
            Toast.makeText(this,"Downloads TEK exigem HTTPS",Toast.LENGTH_LONG).show();return;
        }
        String name=URLUtil.guessFileName(url,disposition,mime);
        name=name.replaceAll("[/\\\\\\p{Cntrl}]","_");
        if(name.isEmpty())name="arquivo";
        final String finalName=name;
        final int connections=prefs.getInt("tek_connections",8);
        new AlertDialog.Builder(this).setTitle("Baixar com TEK")
            .setMessage(finalName+"\\n"+connections+" conexões configuradas (conforme suporte do servidor).\\n\\nOs arquivos finalizados aparecerão na pasta Downloads.")
            .setNegativeButton("Cancelar",null)
            .setNeutralButton("Conexões",(d,w)->chooseConnections())
            .setPositiveButton("Baixar",(d,w)->{
                try {
                    TekDownloadService.enqueue(this,url,finalName,connections);
                    Toast.makeText(this,"Adicionado aos downloads TEK",Toast.LENGTH_SHORT).show();
                } catch(Exception e) {
                    Toast.makeText(this,"Falha ao iniciar download",Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    private void chooseConnections() {
        final String[] labels={"1 conexão","4 conexões","8 conexões","16 conexões","32 conexões"};
        final int[] values={1,4,8,16,32};
        int chosen=2;int current=prefs.getInt("tek_connections",8);
        for(int i=0;i<values.length;i++)if(values[i]==current)chosen=i;
        new AlertDialog.Builder(this).setTitle("TEK Download Engine")
            .setSingleChoiceItems(labels,chosen,(dialog,which)->{
                prefs.edit().putInt("tek_connections",values[which]).apply();
                dialog.dismiss();Toast.makeText(this,labels[which]+" selecionadas",Toast.LENGTH_SHORT).show();
            }).setNegativeButton("Cancelar",null).show();
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==REQUEST_VOICE){
            if(result==RESULT_OK&&data!=null){
                ArrayList<String> heard=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if(heard!=null&&!heard.isEmpty()&&!heard.get(0).trim().isEmpty()){
                    String words=heard.get(0).trim();
                    if(voiceFromHome && isHome(current())){
                        WebView w=current();
                        if(w!=null)w.evaluateJavascript("window.tekVoiceResult("+JSONObject.quote(words)+")",null);
                    }else if(address!=null){
                        address.setText(words);address.requestFocus();address.setSelection(address.length());
                    }
                }
            }
            return;
        }
        if(request==REQUEST_IMAGE && result==RESULT_OK && data!=null && data.getData()!=null){
            Intent share=new Intent(Intent.ACTION_SEND);
            share.setType("image/*");share.putExtra(Intent.EXTRA_STREAM,data.getData());
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try{startActivity(Intent.createChooser(share,"Pesquisar imagem com app compatível"));}
            catch(Exception e){Toast.makeText(this,"Nenhum aplicativo compatível encontrado",Toast.LENGTH_LONG).show();}
            return;
        }
    }

    private void saveCurrentBookmark() {
        WebView w=current();
        if(w==null||isHome(w)||w.getUrl()==null)return;
        String u=w.getUrl();
        if(store.isBookmarked(u)){
            new AlertDialog.Builder(this).setTitle("Site já favoritado")
                .setMessage(w.getTitle()==null?u:w.getTitle())
                .setPositiveButton("Ver favoritos",(d,x)->showCollection(true))
                .setNegativeButton("Cancelar",null).show();return;
        }
        bookmarkEditor(w.getTitle(),u,"",0);
    }
    private void bookmarkEditor(String initialTitle,String initialUrl,String initialFolder,long oldId) {
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setPadding(dp(22),dp(8),dp(22),dp(4));
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint("Nome");name.setText(initialTitle);
        EditText link=new EditText(this);link.setSingleLine(true);link.setHint("Endereço HTTPS");link.setText(initialUrl);
        EditText folder=new EditText(this);folder.setSingleLine(true);folder.setHint("Pasta (opcional)");folder.setText(initialFolder);
        layout.addView(name);layout.addView(link);layout.addView(folder);
        new AlertDialog.Builder(this).setTitle(oldId==0?"Novo favorito":"Editar favorito")
            .setView(layout).setNegativeButton("Cancelar",null)
            .setPositiveButton("Salvar",(dialog,which)->{
                String u=link.getText().toString().trim();
                if(!u.startsWith("http://")&&!u.startsWith("https://")){
                    Toast.makeText(this,"Use um endereço HTTP ou HTTPS",Toast.LENGTH_SHORT).show();return;
                }
                if(oldId>0)store.removeBookmark(oldId);
                store.bookmark(name.getText().toString().trim(),u,folder.getText().toString().trim());
                syncChrome();Toast.makeText(this,"Favorito salvo",Toast.LENGTH_SHORT).show();
            }).show();
    }
    private void showCollection(boolean bookmarks) {
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(5),dp(12),dp(8));
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(14);
        search.setHint(bookmarks?"Pesquisar favoritos e pastas":"Pesquisar no histórico");
        root.addView(search,new LinearLayout.LayoutParams(-1,dp(51)));
        ScrollView scroll=new ScrollView(this);
        LinearLayout results=new LinearLayout(this);results.setOrientation(1);
        scroll.addView(results);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(370)));
        if(!bookmarks){
            TextView dateFilter=listText("Filtrar por data: todas");
            root.addView(dateFilter,new LinearLayout.LayoutParams(-1,dp(44)));
            dateFilter.setOnClickListener(v->{
                final java.util.Calendar today=java.util.Calendar.getInstance();
                new android.app.DatePickerDialog(this,(picker,year,month,day)->{
                    java.util.Calendar date=java.util.Calendar.getInstance();
                    date.set(year,month,day,0,0,0);date.set(java.util.Calendar.MILLISECOND,0);
                    long start=date.getTimeInMillis();
                    dateFilter.setText("Data: "+day+"/"+(month+1)+"/"+year+"  •  Toque para alterar");
                    showHistoryForDate(start,start+86400000L);
                },today.get(java.util.Calendar.YEAR),today.get(java.util.Calendar.MONTH),
                    today.get(java.util.Calendar.DAY_OF_MONTH)).show();
            });
        }
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(bookmarks?"TEK Bookmarks":"TEK History")
            .setView(root)
            .setPositiveButton("Fechar",null)
            .setNeutralButton(bookmarks?"Adicionar":"Apagar por período",(d,which)->{
                if(bookmarks)bookmarkEditor("","https://","",0);
                else showClearHistoryByPeriod();
            }).create();
        final int[] visibleCount={100};
        final Runnable[] populate={null};
        populate[0]=()->{
            results.removeAllViews();
            ArrayList<BrowserStore.Item> items=bookmarks?store.bookmarks(search.getText().toString()):store.history(search.getText().toString());
            int max=Math.min(items.size(),visibleCount[0]);
            if(items.isEmpty()){
                TextView empty=listText("Nenhum item encontrado");results.addView(empty);return;
            }
            String lastDay="";
            java.text.SimpleDateFormat dayFormat=new java.text.SimpleDateFormat("EEEE, dd 'de' MMMM 'de' yyyy",new Locale("pt","BR"));
            for(int idx=0;idx<max;idx++){
                BrowserStore.Item item=items.get(idx);
                if(!bookmarks){
                    String day=dayFormat.format(new java.util.Date(item.time));
                    if(!day.equals(lastDay)){
                        TextView group=listText(day);
                        group.setTextColor(TekTheme.accent(this));
                        group.setPadding(dp(12),dp(8),dp(8),dp(2));
                        results.addView(group,new LinearLayout.LayoutParams(-1,dp(39)));
                        lastDay=day;
                    }
                }
                String title=(bookmarks&&!item.folder.isEmpty()?"📁 "+item.folder+"  •  ":"")+item.title;
                TextView row=listText((bookmarks?"":new java.text.SimpleDateFormat("HH:mm",new Locale("pt","BR")).format(new java.util.Date(item.time))+"  •  ")+title+"\\n"+item.url);
                results.addView(row,new LinearLayout.LayoutParams(-1,dp(68)));
                row.setOnClickListener(v->{
                    WebView w=current();if(w!=null)w.loadUrl(item.url);
                    dialog.dismiss();
                });
                row.setOnLongClickListener(v->{
                    new AlertDialog.Builder(this).setTitle(item.title)
                        .setItems(bookmarks?new String[]{"Abrir","Editar","Excluir"}:new String[]{"Abrir","Remover visita"},
                            (d,which)->{
                                if(which==0){WebView w=current();if(w!=null)w.loadUrl(item.url);dialog.dismiss();}
                                else if(bookmarks&&which==1){dialog.dismiss();bookmarkEditor(item.title,item.url,item.folder,item.id);}
                                else{if(bookmarks)store.removeBookmark(item.id);else store.removeHistory(item.id);populateCollection(results,bookmarks,search.getText().toString(),dialog);}
                            }).show();return true;
                });
            }
            if(!bookmarks&&items.size()>max){
                TextView more=listText("Mostrar mais visitas ("+(items.size()-max)+" restantes)");
                more.setTextColor(TekTheme.accent(this));
                more.setOnClickListener(v->{visibleCount[0]+=100;populate[0].run();});
                results.addView(more,new LinearLayout.LayoutParams(-1,dp(55)));
            }
        };
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){visibleCount[0]=100;populate[0].run();}
            public void afterTextChanged(Editable s){}
        });
        populate[0].run();dialog.show();
    }
    private void showClearHistoryByPeriod(){
        final String[] periods={"Última hora","Últimas 24 horas","Últimos 7 dias",
            "Últimos 30 dias","Todo o período"};
        new AlertDialog.Builder(this).setTitle("Apagar histórico por período")
            .setItems(periods,(dialog,index)->{
                final long now=System.currentTimeMillis();
                final long[] durations={3600000L,86400000L,7L*86400000L,30L*86400000L};
                final long start=index==4?0:Math.max(0,now-durations[index]);
                new AlertDialog.Builder(this).setTitle("Apagar "+periods[index].toLowerCase(Locale.ROOT)+"?")
                    .setMessage("Remove somente o histórico local desse período. Favoritos e senhas não serão apagados.")
                    .setNegativeButton("Cancelar",null)
                    .setPositiveButton("Apagar",(d,w)->{
                        store.clearHistoryBetween(start,now+1);
                        Toast.makeText(this,"Histórico removido",Toast.LENGTH_SHORT).show();
                    }).show();
            }).show();
    }
    private void showHistoryForDate(long start,long end){
        ArrayList<BrowserStore.Item> items=store.historyBetween(start,end);
        LinearLayout list=new LinearLayout(this);list.setOrientation(1);
        ScrollView scroll=new ScrollView(this);scroll.addView(list);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Histórico da data")
            .setView(scroll).setPositiveButton("Fechar",null)
            .setNeutralButton("Apagar este dia",(d,w)->
                new AlertDialog.Builder(this).setTitle("Apagar histórico desta data?")
                    .setNegativeButton("Cancelar",null)
                    .setPositiveButton("Apagar",(dd,ww)->store.clearHistoryBetween(start,end)).show())
            .create();
        if(items.isEmpty())list.addView(listText("Nenhuma visita registrada nesta data."));
        for(BrowserStore.Item item:items){
            String when=new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new java.util.Date(item.time));
            TextView row=listText(when+"  •  "+item.title+"\n"+item.url);
            list.addView(row,new LinearLayout.LayoutParams(-1,dp(70)));
            row.setOnClickListener(v->{WebView web=current();if(web!=null)web.loadUrl(item.url);dialog.dismiss();});
        }
        dialog.show();
        dialog.getWindow().setLayout(-1,dp(480));
    }
    private void showClearBrowsingData(){
        final String[] choices={"Histórico de visitas","Cookies e dados de sites","Cache de páginas"};
        final boolean[] selected={true,true,true};
        new AlertDialog.Builder(this).setTitle("Limpar dados de navegação")
            .setMultiChoiceItems(choices,selected,(d,i,checked)->selected[i]=checked)
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Continuar",(d,w)->
                new AlertDialog.Builder(this).setTitle("Apagar os dados selecionados?")
                    .setMessage("Essa ação não pode ser desfeita. Favoritos não serão apagados.")
                    .setNegativeButton("Cancelar",null)
                    .setPositiveButton("Apagar",(dd,which)->{
                        if(selected[0])store.clearHistory();
                        if(selected[1]){
                            CookieManager.getInstance().removeAllCookies(ok->CookieManager.getInstance().flush());
                            android.webkit.WebStorage.getInstance().deleteAllData();
                        }
                        if(selected[2])for(WebView web:tabs)web.clearCache(true);
                        Toast.makeText(this,"Limpeza solicitada",Toast.LENGTH_SHORT).show();
                    }).show()).show();
    }
    private void showPasswordOptions(){
        new AlertDialog.Builder(this).setTitle("Senhas e preenchimento automático")
            .setMessage("Por segurança, o TEK BROWSER não armazena senhas em texto simples. Use o gerenciador de senhas e o preenchimento automático configurados no Android. O suporte depende do provedor de preenchimento e do WebView instalado.")
            .setPositiveButton("Configurar no Android",(d,w)->{
                try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE));}
                catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}
            }).setNegativeButton("Fechar",null).show();
    }

    private TextView listText(String text) {
        TextView v=new TextView(this);v.setText(text);v.setTextColor(color("#DFDFE3","#E2C9FA"));v.setTextSize(13);
        v.setMaxLines(3);v.setGravity(Gravity.CENTER_VERTICAL);v.setPadding(dp(12),dp(7),dp(9),dp(7));
        return v;
    }
    private void populateCollection(LinearLayout results,boolean bookmarks,String query,AlertDialog dialog){
        results.removeAllViews();
        ArrayList<BrowserStore.Item> items=bookmarks?store.bookmarks(query):store.history(query);
        if(items.isEmpty()){results.addView(listText("Nenhum item encontrado"));return;}
        for(int i=0;i<Math.min(100,items.size());i++){
            BrowserStore.Item item=items.get(i);
            TextView row=listText(item.title+"\\n"+item.url);results.addView(row,new LinearLayout.LayoutParams(-1,dp(68)));
            row.setOnClickListener(v->{WebView w=current();if(w!=null)w.loadUrl(item.url);dialog.dismiss();});
            row.setOnLongClickListener(v->{if(bookmarks)store.removeBookmark(item.id);else store.removeHistory(item.id);
                populateCollection(results,bookmarks,query,dialog);return true;});
        }
    }

    private void showTabManager() {
        cachePreview(current());
        tabOverviewVisible=true;
        new TekTabs(this,tabs,previews,purple,activeTab,
            index->{
                cachePreview(current());
                activeTab=index;setChromeCollapsed(false);syncChrome();saveTabs();
            },
            index->closeTabAt(index),
            ()->{openTab(HOME);saveTabs();},
            this::closeAllTabs,
            ()->{WebView w=current();if(w!=null)w.loadUrl(homeUrl());},
            ()->{tabOverviewVisible=false;syncChrome();}
        ).show();
    }

    @Override public void onBackPressed() {
        WebView w = current();
        if (w != null && w.canGoBack()) w.goBack();
        else if (tabs.size() > 1) closeTab();
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        saveTabs();
        if(store!=null)store.close();
        previews.clear();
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
        boolean selected = false;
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
            p.setColor(accent());
            if ("back".equals(type)) {
                line(canvas, 19,12,5,12,11,6);
                line(canvas,5,12,11,18);
            } else if ("forward".equals(type)) {
                line(canvas,5,12,19,12,13,6);
                line(canvas,19,12,13,18);
            } else if ("download".equals(type)) {
                line(canvas,12,3,12,16,7,11);
                line(canvas,12,16,17,11);
                line(canvas,4,18,4,21,20,21,20,18);
            } else if ("tabs".equals(type)) {
                canvas.drawRoundRect(3.5f,4,20.5f,20,3.4f,3.4f,p);
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(count >= 10 ? 10 : 12);
                canvas.drawText(String.valueOf(count), 12, 16.2f, p);
            } else if ("shield".equals(type)) {
                line(canvas,12,2,20,6,19,15,12,22,5,15,4,6,12,2);
                if(selected){line(canvas,8,12,11,15,16,9);}
            } else if ("bookmark".equals(type)) {
                line(canvas,6,3,18,3,18,21,12,16,6,21,6,3);
                if(selected){p.setStyle(Paint.Style.FILL);p.setColor(accent());line(canvas,6,3,18,3,18,21,12,16,6,21,6,3);}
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
