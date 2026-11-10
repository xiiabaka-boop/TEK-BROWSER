package com.gattek.tekbrowser;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.function.Consumer;

/** Native address-bar suggestions with local history and opt-in network completions. */
public final class TekAddressSuggest {
    private final Activity a;
    private final EditText input;
    private final BrowserStore store;
    private final Consumer<String> choose;
    private final Handler h=new Handler(Looper.getMainLooper());
    private PopupWindow popup;
    private Runnable waiting;
    private int generation=0;
    public TekAddressSuggest(Activity a,EditText input,BrowserStore store,Consumer<String> choose){
        this.a=a;this.input=input;this.store=store;this.choose=choose;
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){changed(s.toString());}
            public void afterTextChanged(Editable e){}
        });
        input.setOnFocusChangeListener((v,focus)->{if(!focus)dismiss();});
    }
    private int dp(int n){return (int)(n*a.getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable background(int color){GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(14));d.setStroke(dp(1),0xff35353d);return d;}
    private void changed(String value){
        generation++;int seq=generation;
        if(waiting!=null)h.removeCallbacks(waiting);
        String query=value.trim();
        if(!input.hasFocus()||query.length()<2){dismiss();return;}
        ArrayList<String> items=new ArrayList<>();
        for(BrowserStore.Item item:store.history(query)){if(items.size()>=3)break;items.add(item.url);}
        display(items,query,seq);
        boolean allowed=a.getSharedPreferences("tek_settings",0).getBoolean("tek_suggestions",true);
        if(allowed){
            waiting=()->TekSuggest.fetch(query,result->{
                if(seq!=generation||!input.hasFocus())return;
                ArrayList<String> combined=new ArrayList<>(items);
                for(int i=0;i<result.length();i++)combined.add(result.optString(i));
                display(combined,query,seq);
            });
            h.postDelayed(waiting,330);
        }
    }
    private void display(ArrayList<String> options,String query,int seq){
        if(seq!=generation||!input.hasFocus()||!input.getText().toString().trim().equals(query))return;
        HashSet<String> unique=new HashSet<>();
        LinearLayout content=new LinearLayout(a);content.setOrientation(1);content.setPadding(dp(8),dp(7),dp(8),dp(7));
        content.setBackground(background(0xff18181e));
        int count=0;
        for(String s:options){
            if(s==null||s.isEmpty()||!unique.add(s))continue;
            TextView row=new TextView(a);
            row.setText("⌕    "+s);row.setTextSize(13);row.setTextColor(Color.WHITE);
            row.setSingleLine(true);row.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(14),0,dp(12),0);
            content.addView(row,new LinearLayout.LayoutParams(-1,dp(43)));
            row.setOnClickListener(v->{dismiss();choose.accept(s);});
            if(++count>=6)break;
        }
        if(count==0){if(popup!=null){popup.dismiss();popup=null;}return;}
        if(popup!=null)popup.dismiss();
        popup=new PopupWindow(content,input.getWidth(),dp(14+43*count),false);
        popup.setBackgroundDrawable(background(0xff18181e));
        popup.setOutsideTouchable(false);popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
        popup.setElevation(dp(10));
        try{popup.showAsDropDown(input,0,dp(3));}catch(Exception ignored){}
    }
    public void dismiss(){generation++;if(waiting!=null)h.removeCallbacks(waiting);
        if(popup!=null){popup.dismiss();popup=null;}}
}
