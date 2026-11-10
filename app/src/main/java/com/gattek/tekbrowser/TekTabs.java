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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Full-screen grid of real browser tabs, not independent preview-only cards. */
public final class TekTabs {
    private final Activity a;
    private final ArrayList<WebView> tabs;
    private final WeakHashMap<WebView,Bitmap> previews;
    private final boolean purple;
    private final int selected;
    private final java.util.function.IntConsumer onSelect, onClose;
    private final Runnable onNew, onCloseAll;
    private Dialog dialog;
    public TekTabs(Activity a,ArrayList<WebView> tabs,WeakHashMap<WebView,Bitmap> previews,
                   boolean purple,int selected,java.util.function.IntConsumer select,
                   java.util.function.IntConsumer close,Runnable onNew,Runnable onCloseAll){
        this.a=a;this.tabs=tabs;this.previews=previews;this.purple=purple;this.selected=selected;
        this.onSelect=select;this.onClose=close;this.onNew=onNew;this.onCloseAll=onCloseAll;
    }
    private int dp(float x){return (int)(x*a.getResources().getDisplayMetrics().density+.5f);}
    private int accent(){return TekTheme.accent(a);}
    private int base(){return TekTheme.base(a);}
    private GradientDrawable bg(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView label(String text,int sp,int color,boolean bold){
        TextView v=new TextView(a);v.setText(text);v.setTextSize(sp);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    public static Bitmap snapshot(WebView w){
        if(w==null||w.getWidth()<50||w.getHeight()<50)return null;
        try{
            Bitmap out=Bitmap.createBitmap(260,350,Bitmap.Config.RGB_565);
            Canvas c=new Canvas(out);c.drawColor(0xff0b0b10);
            float scale=260f/(float)w.getWidth();
            c.scale(scale,scale);
            w.draw(c);
            return out;
        }catch(Exception e){return null;}
    }
    public void show(){
        dialog=new Dialog(a,android.R.style.Theme_Black_NoTitleBar);
        LinearLayout root=new LinearLayout(a);root.setOrientation(1);root.setBackgroundColor(base());
        root.setPadding(dp(18),dp(23),dp(18),dp(12));
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);root.addView(head);
        TextView title=label("Abas",27,Color.WHITE,true);
        head.addView(title,new LinearLayout.LayoutParams(0,dp(50),1));
        TextView count=label(tabs.size()+(tabs.size()==1?" aba":" abas"),12,accent(),false);
        count.setGravity(Gravity.CENTER);count.setPadding(dp(14),0,dp(14),0);
        count.setBackground(bg(purple?0xff23182e:0xff252529,purple?0xff473154:0xff37373f,28));
        head.addView(count,new LinearLayout.LayoutParams(-2,dp(34)));
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(a);body.setOrientation(1);scroll.addView(body);
        for(int start=0;start<tabs.size();start+=2){
            LinearLayout row=new LinearLayout(a);row.setOrientation(0);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(226));
            rp.setMargins(0,dp(13),0,dp(4));body.addView(row,rp);
            for(int col=0;col<2;col++){
                int index=start+col;
                if(index>=tabs.size()){
                    View space=new View(a);row.addView(space,new LinearLayout.LayoutParams(0,-1,1));continue;
                }
                WebView web=tabs.get(index);
                LinearLayout card=new LinearLayout(a);card.setOrientation(1);
                card.setBackground(bg(TekTheme.surface(a),
                    index==selected?accent():(purple?0xff453154:0xff34343b),19));
                card.setClipToOutline(true);
                LinearLayout.LayoutParams cardLp=new LinearLayout.LayoutParams(0,-1,1);
                cardLp.setMargins(col==0?0:dp(6),0,col==0?dp(6):0,0);row.addView(card,cardLp);
                android.widget.FrameLayout frame=new android.widget.FrameLayout(a);
                card.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
                Bitmap bitmap=previews.get(web);
                if(index==selected){
                    Bitmap latest=snapshot(web);
                    if(latest!=null){bitmap=latest;previews.put(web,latest);}
                }
                if(bitmap!=null){
                    ImageView img=new ImageView(a);img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    img.setImageBitmap(bitmap);
                    frame.addView(img,new android.widget.FrameLayout.LayoutParams(-1,-1));
                    View tint=new View(a);tint.setBackgroundColor(0x16000000);
                    frame.addView(tint,new android.widget.FrameLayout.LayoutParams(-1,-1));
                }else{
                    TextView mark=label("T",58,accent(),true);mark.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC));
                    mark.setGravity(Gravity.CENTER);
                    frame.addView(mark,new android.widget.FrameLayout.LayoutParams(-1,-1));
                }
                TextView x=label("×",27,Color.WHITE,false);x.setGravity(Gravity.CENTER);
                x.setBackground(bg(0xaa101014,0,30));
                android.widget.FrameLayout.LayoutParams xp=new android.widget.FrameLayout.LayoutParams(dp(39),dp(39),Gravity.TOP|Gravity.RIGHT);
                xp.setMargins(0,dp(7),dp(7),0);frame.addView(x,xp);
                x.setOnClickListener(v->{dialog.dismiss();onClose.accept(index);});
                LinearLayout bottom=new LinearLayout(a);bottom.setOrientation(1);
                bottom.setPadding(dp(12),dp(9),dp(10),dp(11));
                card.addView(bottom,new LinearLayout.LayoutParams(-1,dp(71)));
                String name=web.getTitle();
                if(name==null||name.trim().isEmpty())name="Nova aba";
                TextView nameView=label(name,13,Color.WHITE,true);
                nameView.setSingleLine();nameView.setEllipsize(TextUtils.TruncateAt.END);
                bottom.addView(nameView);
                String uri=web.getUrl();
                String host="Página inicial";
                if(uri!=null&&uri.startsWith("http")){
                    try{host=android.net.Uri.parse(uri).getHost();}catch(Exception ignored){}
                }
                TextView url=label(host==null?"Página":host,11,0xffaaa9b2,false);
                url.setSingleLine();url.setEllipsize(TextUtils.TruncateAt.END);url.setPadding(0,dp(6),0,0);
                bottom.addView(url);
                card.setOnClickListener(v->{dialog.dismiss();onSelect.accept(index);});
            }
        }
        TextView newTab=label("+  Nova aba",16,purple?0xff120c18:0xff17171a,true);
        newTab.setGravity(Gravity.CENTER);
        newTab.setBackground(bg(accent(),0,16));
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(55));np.setMargins(0,dp(20),0,dp(7));body.addView(newTab,np);
        newTab.setOnClickListener(v->{dialog.dismiss();onNew.run();});
        TextView clear=label("Fechar todas as abas",13,0xffa5a4ae,false);
        clear.setGravity(Gravity.CENTER);body.addView(clear,new LinearLayout.LayoutParams(-1,dp(43)));
        clear.setOnClickListener(v->{dialog.dismiss();onCloseAll.run();});
        LinearLayout footer=new LinearLayout(a);footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(10),dp(3),dp(10),0);
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(61)));
        String[] icons={"home","tabs","tek","download","close"};
        String[] names={"Início","Abas","TEK","Downloads","Fechar"};
        for(int i=0;i<icons.length;i++){
            final int index=i;
            LinearLayout cell=new LinearLayout(a);cell.setOrientation(1);cell.setGravity(Gravity.CENTER);
            footer.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
            if(i==2){
                TextView logo=label("T",27,accent(),true);logo.setGravity(Gravity.CENTER);
                cell.addView(logo,new LinearLayout.LayoutParams(-1,dp(30)));
            }else{
                TekIcon icon=new TekIcon(a,icons[i],i==1?accent():0xff9998a2);
                cell.addView(icon,new LinearLayout.LayoutParams(dp(30),dp(30)));
            }
            TextView sub=label(names[i],10,i==1?accent():0xff9998a2,false);
            sub.setGravity(Gravity.CENTER);cell.addView(sub);
            cell.setOnClickListener(v->{
                dialog.dismiss();
                if(index==0)onSelect.accept(selected);
                else if(index==3)a.startActivity(new android.content.Intent(a,DownloadActivity.class));
                else if(index==4)onSelect.accept(selected);
            });
        }
        dialog.setContentView(root);
        dialog.show();
        Window w=dialog.getWindow();
        if(w!=null){
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(-1,-1);
            w.setStatusBarColor(base());w.setNavigationBarColor(base());
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }
}
