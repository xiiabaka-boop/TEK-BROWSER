package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import java.util.function.IntConsumer;

/** Visual palette picker with color previews, not a plain text choice list. */
public final class TekAppearance {
    private TekAppearance(){}
    private static int dp(Activity a,float n){return (int)(a.getResources().getDisplayMetrics().density*n+.5f);}
    private static GradientDrawable bg(Activity a,int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(a,radius));
        if(stroke!=0)d.setStroke(dp(a,1.5f),stroke);
        return d;
    }
    private static TextView text(Activity a,String s,int size,int color,boolean bold){
        TextView t=new TextView(a);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    public static void show(Activity a,IntConsumer change){
        final Dialog dialog=new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(a);root.setOrientation(1);
        root.setPadding(dp(a,20),dp(a,22),dp(a,20),dp(a,20));
        root.setBackground(bg(a,0xff101014,0xff34343c,25));
        TextView title=text(a,"Aparência e temas",22,Color.WHITE,true);root.addView(title);
        TextView desc=text(a,"Escolha a identidade do seu TEK BROWSER",12,0xffa4a4ae,false);
        desc.setPadding(0,dp(a,6),0,dp(a,15));root.addView(desc);
        ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(a,390)));
        LinearLayout list=new LinearLayout(a);list.setOrientation(1);scroll.addView(list);
        int selected=TekTheme.index(a);
        for(int i=0;i<6;i+=2){
            LinearLayout row=new LinearLayout(a);row.setOrientation(0);
            list.addView(row,new LinearLayout.LayoutParams(-1,dp(a,176)));
            for(int j=0;j<2;j++){
                int n=i+j;int accent=TekTheme.accent(n),base=TekTheme.base(n),surface=TekTheme.surface(n);
                LinearLayout card=new LinearLayout(a);card.setOrientation(1);
                card.setBackground(bg(a,base,n==selected?accent:0xff34343c,16));
                card.setPadding(dp(a,13),dp(a,13),dp(a,13),dp(a,12));
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(a,160),1);
                cp.setMargins(j==0?0:dp(a,5),0,j==0?dp(a,5):0,dp(a,12));
                row.addView(card,cp);
                TextView mark=text(a,"T   "+(n==selected?"✓":""),23,accent,true);
                card.addView(mark,new LinearLayout.LayoutParams(-1,dp(a,42)));
                TextView mock=text(a,"  ⌕  Pesquisar...",11,0xffe3e3eb,false);
                mock.setGravity(Gravity.CENTER_VERTICAL);mock.setBackground(bg(a,surface,0,10));
                card.addView(mock,new LinearLayout.LayoutParams(-1,dp(a,36)));
                LinearLayout strip=new LinearLayout(a);strip.setOrientation(0);strip.setPadding(0,dp(a,9),0,0);
                card.addView(strip,new LinearLayout.LayoutParams(-1,dp(a,27)));
                for(int k=0;k<3;k++){android.view.View v=new android.view.View(a);
                    v.setBackground(bg(a,k==0?accent:surface,0,7));
                    LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,dp(a,10),1);
                    x.setMargins(0,0,dp(a,5),0);strip.addView(v,x);}
                TextView name=text(a,TekTheme.NAMES[n],13,0xfff3f3f6,true);card.addView(name);
                card.setOnClickListener(v->{dialog.dismiss();change.accept(n);});
            }
        }
        TextView foot=text(a,"As cores são aplicadas aos controles e à página inicial.",11,0xff9797a1,false);
        foot.setPadding(0,dp(a,6),0,0);root.addView(foot);
        dialog.setContentView(root);dialog.show();
        Window win=dialog.getWindow();
        if(win!=null){win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels-dp(a,25),dp(a,470)),-2);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attrs=win.getAttributes();attrs.dimAmount=.7f;win.setAttributes(attrs);}
    }
}
