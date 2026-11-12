package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.net.Uri;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebChromeClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;

/** Isolated Android process and separate WebView profile for private browsing. */
public class PrivateActivity extends Activity {
    private static final int VOICE_REQUEST=2031;
    private static final String HOME="file:///android_asset/home.html";
    private static final int PRIVATE_BASE=0xff030304,PRIVATE_SURFACE=0xff141416,PRIVATE_SILVER=0xffd6d6dc;
    private String privateHomeUrl(){return HOME+"?private=1&theme=black&lang="+TekLocale.code(this)+"&suggest=0";}
    private boolean isHome(WebView w){return w!=null&&w.getUrl()!=null&&w.getUrl().startsWith(HOME);}
    private static boolean profileConfigured=false;
    private final ArrayList<WebView> tabs=new ArrayList<>();
    private FrameLayout holder;
    private EditText address;
    private TextView tabCount;
    private int selected=-1;
    private boolean closing=false;
    private TekShields shields;
    private final java.util.WeakHashMap<WebView,android.graphics.Bitmap> previews=new java.util.WeakHashMap<>();
    private LinearLayout topBar,footer;
    private boolean privateTabsVisible=false;

    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable bg(int color,int border,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));
        if(border!=0)g.setStroke(dp(1),border);return g;
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    @Override public void onCreate(Bundle b){
        // This must happen before any WebView / CookieManager is instantiated.
        if(!profileConfigured){WebView.setDataDirectorySuffix("tek_private");profileConfigured=true;}
        super.onCreate(b);
        getWindow().setStatusBarColor(PRIVATE_BASE);
        getWindow().setNavigationBarColor(PRIVATE_BASE);
        if(android.os.Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        shields=new TekShields(this);
        makeUI();
        CookieManager.getInstance().removeAllCookies(ok->{
            CookieManager.getInstance().flush();
            WebStorage.getInstance().deleteAllData();
            if(!isFinishing()&&!isDestroyed())addTab(privateHomeUrl());
        });
    }
    private void tool(LinearLayout bar,String kind,String description,Runnable action){
        FrameLayout cell=new FrameLayout(this);
        bar.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
        TekIcon icon=new TekIcon(this,kind,PRIVATE_SILVER);
        cell.addView(icon,new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER));
        if("tabs".equals(kind)){
            tabCount=text("1",10,PRIVATE_BASE,true);tabCount.setGravity(Gravity.CENTER);
            tabCount.setBackground(bg(PRIVATE_SILVER,0,9));
            FrameLayout.LayoutParams countLp=new FrameLayout.LayoutParams(dp(19),dp(19),Gravity.TOP|Gravity.RIGHT);
            countLp.setMargins(0,dp(8),dp(17),0);cell.addView(tabCount,countLp);
        }
        cell.setContentDescription(description);
        cell.setOnClickListener(v->action.run());
    }
    private void makeUI(){
        int base=PRIVATE_BASE,surface=PRIVATE_SURFACE,accent=PRIVATE_SILVER;
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(base);
        setContentView(root);
        topBar=new LinearLayout(this);topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(10),dp(6),dp(10),dp(6));
        root.addView(topBar,new LinearLayout.LayoutParams(-1,dp(62)));
        FrameLayout badge=new FrameLayout(this);
        topBar.addView(badge,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TekIcon incognito=new TekIcon(this,"private",accent);
        badge.addView(incognito,new FrameLayout.LayoutParams(dp(30),dp(30),Gravity.CENTER));
        badge.setContentDescription("Modo anônimo");
        address=new EditText(this);address.setSingleLine(true);address.setTextColor(Color.WHITE);
        address.setTextSize(13);address.setHint("Pesquisar ou digitar endereço");
        address.setHintTextColor(0xffa3a3ad);address.setSelectAllOnFocus(true);
        address.setBackground(bg(surface,0xff72727d,17));address.setPadding(dp(13),0,dp(12),0);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(45),1);
        ap.setMargins(dp(4),0,dp(6),0);topBar.addView(address,ap);
        TekIcon mic=new TekIcon(this,"mic",accent);
        topBar.addView(mic,new LinearLayout.LayoutParams(dp(34),dp(38)));
        mic.setOnClickListener(v->startVoice());mic.setContentDescription("Pesquisa por voz");
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnEditorActionListener((v,act,event)->{
            if(act==EditorInfo.IME_ACTION_GO||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER)){
                navigate(address.getText().toString());return true;
            }return false;
        });
        holder=new FrameLayout(this);root.addView(holder,new LinearLayout.LayoutParams(-1,0,1));
        footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setBackgroundColor(base);footer.setPadding(dp(8),0,dp(8),0);
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(65)));
        tool(footer,"download","Downloads privados",()->new AlertDialog.Builder(this)
            .setTitle("Downloads no modo anônimo")
            .setMessage("Para evitar misturar downloads com a navegação normal, os downloads privados ainda não estão disponíveis nesta versão.")
            .setPositiveButton("OK",null).show());
        tool(footer,"private","Início privado",()->{WebView w=current();if(w!=null)w.loadUrl(privateHomeUrl());});
        tool(footer,"tabs","Abas privadas",this::showTabs);
        tool(footer,"menu","Menu privado",this::showPrivateMenu);
        final View rootView=root;
        root.getViewTreeObserver().addOnGlobalLayoutListener(()->{
            android.graphics.Rect rect=new android.graphics.Rect();
            rootView.getWindowVisibleDisplayFrame(rect);
            boolean keyboard=getResources().getDisplayMetrics().heightPixels-rect.bottom>dp(145);
            footer.setVisibility(keyboard?View.GONE:View.VISIBLE);
        });
    }
    private void showPrivateMenu(){
        new TekSheet(this,false)
            .section("TEK PRIVATE")
            .item("plus","Nova aba privada","Sessão isolada",()->addTab(privateHomeUrl()))
            .item("tabs","Gerenciar abas privadas",tabs.size()+" abertas",this::showTabs)
            .item("back","Voltar", "Página anterior",()->{
                WebView w=current();if(w!=null&&w.canGoBack())w.goBack();
            })
            .item("forward","Avançar","Próxima página",()->{
                WebView w=current();if(w!=null&&w.canGoForward())w.goForward();
            })
            .item("refresh","Recarregar","Atualizar página",()->{
                WebView w=current();if(w!=null)w.reload();
            })
            .item("close","Fechar aba privada","Encerrar a aba atual",this::closeTab)
            .item("shield","Privacidade","Histórico e senhas não são salvos nesta sessão",()->
                new AlertDialog.Builder(this).setTitle("Navegação privada")
                    .setMessage("O TEK PRIVATE usa um perfil WebView separado. Cookies e dados locais são limpos ao encerrar a sessão. Isso não oculta sua navegação dos sites ou da rede.")
                    .setPositiveButton("OK",null).show())
            .show("TEK PRIVATE");
    }
    private void showPrivacyInfo(){
        new AlertDialog.Builder(this).setTitle("Modo anônimo do TEK BROWSER")
            .setMessage("Os atalhos desta sessão não são salvos. Os cookies e dados de sites usam um perfil separado e são limpos ao fechar a navegação privada. Isso não torna a navegação invisível para os sites ou para a rede.")
            .setPositiveButton("Entendi",null).show();
    }
    private void startVoice(){
        try{
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,TekLocale.speech(this));
            i.putExtra(RecognizerIntent.EXTRA_PROMPT,TekLocale.tr(this,"Pesquisa por voz"));
            startActivityForResult(i,VOICE_REQUEST);
        }catch(Exception e){Toast.makeText(this,"Reconhecimento de voz não disponível no Android.",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==VOICE_REQUEST&&result==RESULT_OK&&data!=null){
            ArrayList<String> words=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(words!=null&&!words.isEmpty()){
                WebView w=current();String spoken=words.get(0);
                if(isHome(w))w.evaluateJavascript("window.tekVoiceResult("+org.json.JSONObject.quote(spoken)+")",null);
                else{address.setText(spoken);address.requestFocus();address.setSelection(address.length());}
            }
        }
    }
    private WebView current(){return selected>=0&&selected<tabs.size()?tabs.get(selected):null;}
    private void addTab(String url){
        if(tabs.size()>=8){Toast.makeText(this,"Limite de 8 abas privadas",Toast.LENGTH_SHORT).show();return;}
        WebView w=new WebView(this);w.setBackgroundColor(PRIVATE_BASE);
        w.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w,false);
        WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSafeBrowsingEnabled(true);s.setMediaPlaybackRequiresUserGesture(true);
        s.setSaveFormData(false);
        w.setWebViewClient(new WebViewClient(){
            @Override public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest req){
                return shields.filter(view,req);
            }
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap favicon){
                shields.opened(view,url);
                if(view==current())sync();
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                String scheme=req.getUrl().getScheme();
                if("tek".equalsIgnoreCase(scheme)){
                    if(isHome(v)&&"privacy".equalsIgnoreCase(req.getUrl().getHost()))showPrivacyInfo();
                    return true;
                }
                return !("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme)
                    ||("file".equalsIgnoreCase(scheme)&&req.getUrl().toString().startsWith(HOME)));
            }
            @Override public void onPageFinished(WebView v,String url){
                shields.cosmetic(v,url);if(v==current())sync();
            }
        });
        w.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onJsPrompt(WebView view,String url,String message,
                    String defaultValue,android.webkit.JsPromptResult result){
                if(url!=null&&url.startsWith(HOME)&&isHome(view)&&message!=null){
                    if(message.startsWith("tek-voice:")){result.confirm("");startVoice();return true;}
                    if(message.startsWith("tek-ime:")||message.startsWith("tek-suggest:")){
                        result.confirm("");return true;
                    }
                }
                return super.onJsPrompt(view,url,message,defaultValue,result);
            }
        });
        w.setDownloadListener((u,agent,disposition,mime,size)->
            new AlertDialog.Builder(PrivateActivity.this).setTitle("Download privado")
            .setMessage("Downloads ficam fora da sessão privada. Use o navegador normal para baixar nesta versão.")
            .setPositiveButton("OK",null).show());
        tabs.add(w);selected=tabs.size()-1;holder.addView(w,new FrameLayout.LayoutParams(-1,-1));
        w.loadUrl(url);sync();
    }
    private void navigate(String text){
        String s=text.trim();if(s.isEmpty())return;
        String url=s.matches("(?i)^https?://.*")?s:
            s.matches("(?i)^[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}(:[0-9]+)?(/.*)?$")?"https://"+s:
            "https://www.google.com/search?q="+Uri.encode(s);
        WebView w=current();if(w!=null)w.loadUrl(url);
        address.clearFocus();
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(address.getWindowToken(),0);
    }
    private void sync(){
        WebView w=current();if(w==null)return;
        if(!address.hasFocus()){
            String url=w.getUrl()==null?"":w.getUrl();
            if(!url.contentEquals(address.getText()))address.setText(url);
        }
        if(tabCount!=null)tabCount.setText(String.valueOf(tabs.size()));
        if(topBar!=null)topBar.setVisibility(isHome(w)?View.GONE:View.VISIBLE);
        // Keep private tabs measured; do not force WebView surface recreation on switches.
        if(w.getVisibility()!=View.VISIBLE){w.setVisibility(View.VISIBLE);w.bringToFront();}
        for(WebView tab:tabs)if(tab!=w&&tab.getVisibility()!=View.INVISIBLE)
            tab.setVisibility(View.INVISIBLE);
    }
    private void showTabs(){
        WebView w=current();if(w!=null){
            android.graphics.Bitmap b=TekTabs.snapshot(w);if(b!=null)previews.put(w,b);
        }
        privateTabsVisible=true;
        new TekTabs(this,tabs,previews,false,selected,
            index->{selected=index;sync();},
            index->closeTabAt(index),
            ()->addTab(privateHomeUrl()),
            ()->{while(tabs.size()>1)closeTabAt(tabs.size()-1);
                if(!tabs.isEmpty())closeTabAt(0);},
            ()->{WebView active=current();if(active!=null)active.loadUrl(privateHomeUrl());},
            ()->{privateTabsVisible=false;sync();}
        ).show();
    }
    private void closeTabAt(int index){
        if(index<0||index>=tabs.size())return;
        WebView w=tabs.remove(index);holder.removeView(w);shields.forget(w);
        previews.remove(w);w.stopLoading();w.clearHistory();w.destroy();
        if(tabs.isEmpty()){selected=-1;finish();}
        else{if(index<selected)selected--;selected=Math.min(selected,tabs.size()-1);sync();}
    }
    private void closeTab(){closeTabAt(selected);}
    private void cleanup(){
        if(closing)return;closing=true;
        for(WebView w:tabs){shields.forget(w);w.stopLoading();holder.removeView(w);w.clearHistory();w.clearCache(true);w.destroy();}
        tabs.clear();previews.clear();
        CookieManager.getInstance().removeAllCookies(ok->CookieManager.getInstance().flush());
        WebStorage.getInstance().deleteAllData();
    }
    @Override public void onBackPressed(){
        WebView w=current();if(w!=null&&w.canGoBack())w.goBack();else finish();
    }
    @Override protected void onDestroy(){cleanup();super.onDestroy();}
}
