package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Compact tab overview. Closing a tab redraws this dialog without closing/reopening it. */
public final class TekTabs {
    private final Activity a;
    private final ArrayList<WebView> tabs;
    private final WeakHashMap<WebView,Bitmap> previews;
    private int selected;
    private final java.util.function.IntConsumer onSelect, onClose;
    private final Runnable onNew, onCloseAll, onHome, onDismiss;
    private Dialog dialog;
    private LinearLayout body;
    private TextView count;

    public TekTabs(Activity a,ArrayList<WebView> tabs,WeakHashMap<WebView,Bitmap> previews,
                   boolean purple,int selected,java.util.function.IntConsumer select,
                   java.util.function.IntConsumer close,Runnable onNew,Runnable onCloseAll,Runnable onHome,Runnable onDismiss){
        this.a=a;this.tabs=tabs;this.previews=previews;this.selected=selected;
        this.onSelect=select;this.onClose=close;this.onNew=onNew;this.onCloseAll=onCloseAll;this.onHome=onHome;this.onDismiss=onDismiss;
    }
    private int dp(float x){return (int)(x*a.getResources().getDisplayMetrics().density+.5f);}
    private boolean privateMode(){return a instanceof PrivateActivity;}
    private int accent(){return privateMode()?0xffd6d6dc:TekTheme.accent(a);}
    private int base(){return privateMode()?0xff030304:TekTheme.base(a);}
    private int surface(){return privateMode()?0xff141416:TekTheme.surface(a);}
    private GradientDrawable bg(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView label(String value,int sp,int color,boolean bold){
        TextView v=new TextView(a);v.setText(value);v.setTextSize(sp);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    public static Bitmap snapshot(WebView w){
        if(w==null||w.getWidth()<50||w.getHeight()<50)return null;
        try{
            Bitmap out=Bitmap.createBitmap(400,620,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(out);c.drawColor(0xff0b0b10);
            c.scale(400f/w.getWidth(),400f/w.getWidth());
            w.draw(c);return out;
        }catch(Exception e){return null;}
    }
    private void refresh(){
        if(body==null)return;
        body.removeAllViews();
        selected=Math.max(0,Math.min(selected,tabs.size()-1));
        int n=tabs.size();
        count.setText(n+" "+(n==1?TekLocale.tr(a,"aba"):TekLocale.tr(a,"abas")));
        // Keep the new-tab action in the header. Cards occupy a balanced grid.
        int total=tabs.size();
        float density=a.getResources().getDisplayMetrics().density;
        int availableDp=(int)(a.getResources().getDisplayMetrics().widthPixels/density)-32;
        int cardDp=Math.max(130,(availableDp-12)/2);
        int rowHeight=Math.min(315,Math.max(205,(int)(cardDp*1.40f)));
        for(int start=0;start<total;start+=2){
            LinearLayout row=new LinearLayout(a);row.setOrientation(0);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(rowHeight));
            rp.setMargins(0,dp(9),0,dp(3));body.addView(row,rp);
            final boolean single=total-start==1;
            // Half-width spacer on each side centers a single/last odd card.
            if(single)row.addView(new View(a),new LinearLayout.LayoutParams(0,-1,total==1?.15f:.5f));
            for(int col=0;col<(single?1:2);col++){
                int index=start+col;
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
                if(single)lp.setMargins(dp(6),0,dp(6),0);
                else lp.setMargins(col==0?0:dp(6),0,col==0?dp(6):0,0);
                final WebView web=tabs.get(index);
                LinearLayout card=new LinearLayout(a);card.setOrientation(1);
                card.setClipToOutline(true);
                card.setBackground(bg(surface(),index==selected?accent():0xff343943,17));
                row.addView(card,lp);
                FrameLayout image=new FrameLayout(a);
                card.addView(image,new LinearLayout.LayoutParams(-1,0,1));
                Bitmap preview=previews.get(web);
                // Never snapshot a live WebView while redrawing cards: on some GPUs
                // WebView.draw() can cause a visible black frame.
                if(preview!=null){
                    ImageView shot=new ImageView(a);shot.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    shot.setImageBitmap(preview);shot.setBackgroundColor(base());
                    image.addView(shot,new FrameLayout.LayoutParams(-1,-1));
                    View shade=new View(a);shade.setBackgroundColor(0x17000000);
                    image.addView(shade,new FrameLayout.LayoutParams(-1,-1));
                }else if(privateMode()){
                    TekIcon mark=new TekIcon(a,"private",accent());
                    image.addView(mark,new FrameLayout.LayoutParams(dp(54),dp(54),Gravity.CENTER));
                }else{
                    TextView mark=label("T",49,accent(),true);
                    mark.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC));
                    mark.setGravity(Gravity.CENTER);
                    image.addView(mark,new FrameLayout.LayoutParams(-1,-1));
                }
                TextView x=label("×",23,Color.WHITE,false);
                x.setGravity(Gravity.CENTER);x.setBackground(bg(0xdb10141e,0,30));
                FrameLayout.LayoutParams xp=new FrameLayout.LayoutParams(dp(34),dp(34),Gravity.TOP|Gravity.RIGHT);
                xp.setMargins(0,dp(6),dp(6),0);image.addView(x,xp);
                x.setContentDescription(TekLocale.tr(a,"Fechar aba"));
                x.setOnClickListener(v->{
                    // Never dismiss the overview: a visible Home flash used to occur here.
                    onClose.accept(index);
                    if(index<selected)selected--;
                    refresh();
                });
                LinearLayout detail=new LinearLayout(a);detail.setOrientation(1);
                detail.setPadding(dp(10),dp(8),dp(10),dp(8));
                card.addView(detail,new LinearLayout.LayoutParams(-1,dp(56)));
                String name=web.getTitle();
                if(name==null||name.trim().isEmpty())name=TekLocale.tr(a,"Nova aba");
                TextView title=label(name,13,Color.WHITE,true);title.setSingleLine();
                title.setEllipsize(TextUtils.TruncateAt.END);detail.addView(title);
                String url=web.getUrl();String host=TekLocale.tr(a,"Página inicial");
                if(url!=null&&url.startsWith("http"))try{host=android.net.Uri.parse(url).getHost();}catch(Exception ignored){}
                TextView sub=label(host==null?"":host,11,0xffa4abb7,false);
                sub.setSingleLine();sub.setEllipsize(TextUtils.TruncateAt.END);
                sub.setPadding(0,dp(4),0,0);detail.addView(sub);
                card.setOnClickListener(v->{onSelect.accept(index);dialog.dismiss();});
            }
            if(single)row.addView(new View(a),new LinearLayout.LayoutParams(0,-1,total==1?.15f:.5f));
        }

    }
    public void show(){
        dialog=new Dialog(a,android.R.style.Theme_Black_NoTitleBar);
        LinearLayout root=new LinearLayout(a);root.setOrientation(1);root.setBackgroundColor(base());
        root.setPadding(dp(16),dp(12),dp(16),dp(8));
        if(android.os.Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,insets)->{
                int nav=insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
                root.setPadding(dp(16),dp(12),dp(16),Math.max(dp(8),nav));
                return insets;
            });
        }
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);root.addView(head);
        TextView title=label(TekLocale.tr(a,"Abas"),25,Color.WHITE,true);
        head.addView(title,new LinearLayout.LayoutParams(0,dp(50),1));
        count=label("",12,accent(),false);count.setGravity(Gravity.CENTER);
        count.setPadding(dp(13),0,dp(13),0);count.setBackground(bg(surface(),accent(),24));
        head.addView(count,new LinearLayout.LayoutParams(-2,dp(31)));
        TextView addTab=label("+",25,Color.WHITE,true);
        addTab.setGravity(Gravity.CENTER);addTab.setContentDescription(TekLocale.tr(a,"Nova aba"));
        addTab.setBackground(bg(surface(),accent(),14));
        LinearLayout.LayoutParams addLp=new LinearLayout.LayoutParams(dp(42),dp(37));
        addLp.setMargins(dp(12),0,0,0);head.addView(addTab,addLp);
        addTab.setOnClickListener(v->{onNew.run();dialog.dismiss();});
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=new LinearLayout(a);body.setOrientation(1);scroll.addView(body);
        refresh();
        // Fixed button: outside the ScrollView so it stays near bottom above navigation.
        TextView closeAll=label("⋮",26,Color.WHITE,true);
        closeAll.setGravity(Gravity.CENTER);
        head.addView(closeAll,new LinearLayout.LayoutParams(dp(40),dp(42)));
        closeAll.setOnClickListener(v->new android.app.AlertDialog.Builder(a)
            .setItems(new String[]{TekLocale.tr(a,"Fechar todas as abas")},(d,i)->
                new android.app.AlertDialog.Builder(a)
                    .setTitle(TekLocale.tr(a,"Fechar todas as abas")+"?")
                    .setNegativeButton(TekLocale.tr(a,"Cancelar"),null)
                    .setPositiveButton(TekLocale.tr(a,"Fechar"),(dd,ww)->{onCloseAll.run();refresh();}).show())
            .show());
        dialog.setContentView(root);dialog.setOnDismissListener(d->onDismiss.run());dialog.show();
        Window w=dialog.getWindow();
        if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(-1,-1);w.setStatusBarColor(base());w.setNavigationBarColor(base());
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}
    }
}
