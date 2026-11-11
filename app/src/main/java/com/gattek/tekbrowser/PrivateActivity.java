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
    private static boolean profileConfigured=false;
    private final ArrayList<WebView> tabs=new ArrayList<>();
    private FrameLayout holder;
    private EditText address;
    private TextView tabCount;
    private int selected=-1;
    private boolean closing=false;
    private TekShields shields;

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
        getWindow().setStatusBarColor(TekTheme.base(this));
        getWindow().setNavigationBarColor(TekTheme.base(this));
        shields=new TekShields(this);
        makeUI();
        CookieManager.getInstance().removeAllCookies(ok->{
            CookieManager.getInstance().flush();
            WebStorage.getInstance().deleteAllData();
            if(!isFinishing()&&!isDestroyed())addTab("https://www.google.com");
        });
    }
    private void tool(LinearLayout bar,String kind,String description,Runnable action){
        LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);cell.setGravity(Gravity.CENTER);
        bar.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
        FrameLayout iconHolder=new FrameLayout(this);
        cell.addView(iconHolder,new LinearLayout.LayoutParams(dp(42),dp(35)));
        TekIcon icon=new TekIcon(this,kind,TekTheme.accent(this));
        iconHolder.addView(icon,new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER));
        if("tabs".equals(kind)){
            tabCount=text("1",10,TekTheme.base(this),true);tabCount.setGravity(Gravity.CENTER);
            tabCount.setBackground(bg(TekTheme.accent(this),0,9));
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(19),dp(19),Gravity.TOP|Gravity.RIGHT);
            p.topMargin=dp(1);iconHolder.addView(tabCount,p);
        }
        TextView label=text(description,10,0xffb4bdcd,false);label.setGravity(Gravity.CENTER);
        cell.addView(label);cell.setContentDescription(description);
        cell.setOnClickListener(v->action.run());
    }
    private void makeUI(){
        int accent=TekTheme.accent(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(TekTheme.base(this));
        setContentView(root);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(18),dp(13),dp(18),dp(9));
        root.addView(heading,new LinearLayout.LayoutParams(-1,dp(64)));
        FrameLayout marker=new FrameLayout(this);marker.setBackground(bg(TekTheme.surface(this),accent,13));
        heading.addView(marker,new LinearLayout.LayoutParams(dp(43),dp(43)));
        TekIcon privacy=new TekIcon(this,"private",accent);
        marker.addView(privacy,new FrameLayout.LayoutParams(dp(30),dp(30),Gravity.CENTER));
        LinearLayout texts=new LinearLayout(this);texts.setOrientation(1);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.setMargins(dp(13),0,0,0);
        heading.addView(texts,tp);
        texts.addView(text("TEK PRIVATE",17,Color.WHITE,true));
        TextView detail=text(TekLocale.tr(this,"Sessão isolada"),11,0xffb0bfd2,false);
        detail.setPadding(0,dp(3),0,0);texts.addView(detail);
        LinearLayout addressBox=new LinearLayout(this);addressBox.setGravity(Gravity.CENTER_VERTICAL);
        addressBox.setBackground(bg(TekTheme.surface(this),accent,17));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(49));
        ap.setMargins(dp(15),dp(1),dp(15),dp(11));root.addView(addressBox,ap);
        address=new EditText(this);address.setSingleLine(true);address.setTextColor(Color.WHITE);
        address.setTextSize(13);address.setHint(TekLocale.tr(this,"Pesquisar em modo privado"));
        address.setHintTextColor(0xffa3afbc);address.setSelectAllOnFocus(true);
        address.setBackgroundColor(Color.TRANSPARENT);address.setPadding(dp(13),0,dp(8),0);
        addressBox.addView(address,new LinearLayout.LayoutParams(0,-1,1));
        TekIcon mic=new TekIcon(this,"mic",accent);
        addressBox.addView(mic,new LinearLayout.LayoutParams(dp(43),dp(39)));
        mic.setOnClickListener(v->startVoice());
        mic.setContentDescription(TekLocale.tr(this,"Pesquisa por voz"));
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnEditorActionListener((v,act,event)->{
            if(act==EditorInfo.IME_ACTION_GO||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER)){
                navigate(address.getText().toString());return true;
            }return false;
        });
        holder=new FrameLayout(this);root.addView(holder,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setBackgroundColor(TekTheme.surface(this));footer.setPadding(dp(8),dp(5),dp(8),dp(5));
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(64)));
        tool(footer,"back","Voltar",()->{WebView w=current();if(w!=null&&w.canGoBack())w.goBack();});
        tool(footer,"forward","Avançar",()->{WebView w=current();if(w!=null&&w.canGoForward())w.goForward();});
        tool(footer,"plus",TekLocale.tr(this,"Nova aba"),()->addTab("https://www.google.com"));
        tool(footer,"tabs",TekLocale.tr(this,"Abas"),this::showTabs);
        tool(footer,"close",TekLocale.tr(this,"Fechar"),this::finish);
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
            if(words!=null&&!words.isEmpty()){address.setText(words.get(0));address.requestFocus();address.setSelection(address.length());}
        }
    }
    private WebView current(){return selected>=0&&selected<tabs.size()?tabs.get(selected):null;}
    private void addTab(String url){
        if(tabs.size()>=8){Toast.makeText(this,"Limite de 8 abas privadas",Toast.LENGTH_SHORT).show();return;}
        WebView w=new WebView(this);w.setBackgroundColor(TekTheme.base(this));
        WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSafeBrowsingEnabled(true);s.setMediaPlaybackRequiresUserGesture(true);
        w.setWebViewClient(new WebViewClient(){
            @Override public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest req){
                return shields.filter(view,req);
            }
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap favicon){
                shields.opened(view,url);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                String scheme=req.getUrl().getScheme();
                return !("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme));
            }
            @Override public void onPageFinished(WebView v,String url){
                shields.cosmetic(v,url);if(v==current())sync();
            }
        });
        w.setWebChromeClient(new WebChromeClient(){});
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
        if(!address.hasFocus())address.setText(w.getUrl()==null?"":w.getUrl());
        if(tabCount!=null)tabCount.setText(String.valueOf(tabs.size()));
        for(int i=0;i<tabs.size();i++)tabs.get(i).setVisibility(i==selected?View.VISIBLE:View.GONE);
    }
    private void showTabs(){
        String[] names=new String[tabs.size()+1];
        for(int i=0;i<tabs.size();i++)names[i]=(i==selected?"● ":"○ ")+
            (tabs.get(i).getTitle()==null?TekLocale.tr(this,"Nova aba privada")+" "+(i+1):tabs.get(i).getTitle());
        names[tabs.size()]="+ "+TekLocale.tr(this,"Nova aba privada");
        new AlertDialog.Builder(this).setTitle(TekLocale.tr(this,"Abas privadas")).setItems(names,(d,i)->{
            if(i==tabs.size())addTab("https://www.google.com");
            else{selected=i;sync();}
        }).setNeutralButton(TekLocale.tr(this,"Fechar aba"),(d,which)->closeTab())
        .setNegativeButton(TekLocale.tr(this,"Cancelar"),null).show();
    }
    private void closeTab(){
        WebView w=current();if(w==null)return;
        tabs.remove(selected);holder.removeView(w);shields.forget(w);w.stopLoading();w.destroy();
        if(tabs.isEmpty())finish();else{selected=Math.min(selected,tabs.size()-1);sync();}
    }
    private void cleanup(){
        if(closing)return;closing=true;
        for(WebView w:tabs){shields.forget(w);w.stopLoading();holder.removeView(w);w.clearHistory();w.clearCache(true);w.destroy();}
        tabs.clear();
        CookieManager.getInstance().removeAllCookies(ok->CookieManager.getInstance().flush());
        WebStorage.getInstance().deleteAllData();
    }
    @Override public void onBackPressed(){
        WebView w=current();if(w!=null&&w.canGoBack())w.goBack();else finish();
    }
    @Override protected void onDestroy(){cleanup();super.onDestroy();}
}
