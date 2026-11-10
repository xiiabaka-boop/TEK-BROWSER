package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.net.Uri;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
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

/** Runs in its own Android process and WebView profile, isolated from normal tabs. */
public class PrivateActivity extends Activity {
    private final ArrayList<WebView> tabs=new ArrayList<>();
    private FrameLayout holder;
    private EditText address;
    private TextView tabCount;
    private int selected=-1;
    private boolean closing=false;
    private static boolean profileConfigured=false;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle b) {
        // Must run before using any WebView or CookieManager in this dedicated process.
        if(!profileConfigured){WebView.setDataDirectorySuffix("tek_private");profileConfigured=true;}
        super.onCreate(b);
        getWindow().setStatusBarColor(TekTheme.base(this));
        getWindow().setNavigationBarColor(TekTheme.base(this));
        makeUI();
        // Previous private session is cleared before any new website is loaded.
        CookieManager.getInstance().removeAllCookies(ok->{
            CookieManager.getInstance().flush();
            WebStorage.getInstance().deleteAllData();
            if(!isFinishing()&&!isDestroyed())addTab("https://www.google.com");
        });
    }
    private TextView button(String text,LinearLayout bar,Runnable action){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(17);
        v.setTextColor(TekTheme.accent(this));v.setGravity(Gravity.CENTER);
        bar.addView(v,new LinearLayout.LayoutParams(0,dp(52),1));
        v.setOnClickListener(w->action.run());return v;
    }
    private void makeUI(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(TekTheme.base(this));setContentView(root);
        TextView title=new TextView(this);title.setText(" ◈  TEK PRIVATE   •   SESSÃO ISOLADA");
        title.setTextColor(TekTheme.accent(this));title.setTypeface(null,Typeface.BOLD);title.setTextSize(12);
        title.setPadding(dp(15),dp(12),dp(12),dp(7));root.addView(title);
        address=new EditText(this);address.setSingleLine(true);address.setTextColor(Color.WHITE);
        address.setTextSize(13);address.setHint("Pesquisar em modo privado");
        address.setHintTextColor(0xffa29bac);address.setSelectAllOnFocus(true);
        address.setBackgroundColor(0xff21172a);address.setPadding(dp(14),0,dp(14),0);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(48));ap.setMargins(dp(12),0,dp(12),dp(8));
        root.addView(address,ap);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnEditorActionListener((v,act,event)->{
            if(act==EditorInfo.IME_ACTION_GO||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER)){
                navigate(address.getText().toString());return true;
            }return false;
        });
        holder=new FrameLayout(this);root.addView(holder,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bar=new LinearLayout(this);bar.setBackgroundColor(TekTheme.surface(this));root.addView(bar);
        button("‹",bar,()->{WebView w=current();if(w!=null&&w.canGoBack())w.goBack();});
        button("›",bar,()->{WebView w=current();if(w!=null&&w.canGoForward())w.goForward();});
        button("+",bar,()->addTab("https://www.google.com"));
        tabCount=button("1",bar,this::showTabs);
        button("✕",bar,this::finish);
    }
    private WebView current(){return selected>=0&&selected<tabs.size()?tabs.get(selected):null;}
    private void addTab(String url){
        if(tabs.size()>=8){Toast.makeText(this,"Limite de 8 abas privadas",Toast.LENGTH_SHORT).show();return;}
        WebView w=new WebView(this);w.setBackgroundColor(0xff08050e);
        WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSafeBrowsingEnabled(true);s.setMediaPlaybackRequiresUserGesture(true);
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                String scheme=req.getUrl().getScheme();
                return !("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme));
            }
            @Override public void onPageFinished(WebView v,String url){if(v==current())sync();}
        });
        w.setWebChromeClient(new WebChromeClient(){});
        w.setDownloadListener((u,agent,disposition,mime,size)->
            new AlertDialog.Builder(PrivateActivity.this).setTitle("Download privado")
            .setMessage("Downloads ficam salvos fora da sessão privada. Use o navegador normal para baixar arquivos nesta versão.")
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
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(address.getWindowToken(),0);
    }
    private void sync(){
        WebView w=current();if(w==null)return;
        address.setText(w.getUrl()==null?"":w.getUrl());
        tabCount.setText(String.valueOf(tabs.size()));
        for(int i=0;i<tabs.size();i++)tabs.get(i).setVisibility(i==selected?View.VISIBLE:View.GONE);
    }
    private void showTabs(){
        String[] names=new String[tabs.size()+1];
        for(int i=0;i<tabs.size();i++)names[i]=(i==selected?"● ":"○ ")+
            (tabs.get(i).getTitle()==null?"Aba privada "+(i+1):tabs.get(i).getTitle());
        names[tabs.size()]="+ Nova aba privada";
        new AlertDialog.Builder(this).setTitle("Abas privadas").setItems(names,(d,i)->{
            if(i==tabs.size())addTab("https://www.google.com");
            else{selected=i;sync();}
        }).setNeutralButton("Fechar aba",(d,which)->closeTab()).setNegativeButton("Cancelar",null).show();
    }
    private void closeTab(){
        WebView w=current();if(w==null)return;
        tabs.remove(selected);holder.removeView(w);w.stopLoading();w.destroy();
        if(tabs.isEmpty())finish();else{selected=Math.min(selected,tabs.size()-1);sync();}
    }
    private void cleanup(){
        if(closing)return;closing=true;
        for(WebView w:tabs){w.stopLoading();holder.removeView(w);w.clearHistory();w.clearCache(true);w.destroy();}
        tabs.clear();
        CookieManager.getInstance().removeAllCookies(ok->CookieManager.getInstance().flush());
        WebStorage.getInstance().deleteAllData();
    }
    @Override public void onBackPressed(){
        WebView w=current();if(w!=null&&w.canGoBack())w.goBack();else finish();
    }
    @Override protected void onDestroy(){cleanup();super.onDestroy();}
}
