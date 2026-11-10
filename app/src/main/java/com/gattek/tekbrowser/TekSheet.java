package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;

/** TEK-themed bottom sheet replacing default grey Android popup menus. */
public final class TekSheet {
    public static final class Action {
        final String icon, title, subtitle;
        final Runnable run;
        final boolean heading;
        Action(String icon,String title,String subtitle,Runnable run,boolean heading){
            this.icon=icon;this.title=title;this.subtitle=subtitle;this.run=run;this.heading=heading;
        }
    }
    private final Activity activity;
    private final boolean purple;
    private final int theme;
    private final ArrayList<Action> actions=new ArrayList<>();
    public TekSheet(Activity a,boolean purple){this.activity=a;this.theme=TekTheme.index(a);this.purple=theme==1;}
    private int dp(float n){return (int)(n*activity.getResources().getDisplayMetrics().density+.5f);}
    private int fg(){return TekTheme.accent(activity);}
    public TekSheet section(String title){
        actions.add(new Action("",title,"",null,true));return this;
    }
    public TekSheet item(String icon,String name,String subtitle,Runnable action){
        actions.add(new Action(icon,name,subtitle,action,false));return this;
    }
    public void show(String title){
        Dialog dialog=new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background=new GradientDrawable();
        background.setColor(TekTheme.base(activity));
        float r=dp(25);
        background.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        root.setBackground(background);
        root.setPadding(dp(18),dp(12),dp(18),dp(24));
        TextView handle=new TextView(activity);
        GradientDrawable handleBg=new GradientDrawable();
        handleBg.setColor(fg());handleBg.setCornerRadius(dp(6));
        handle.setBackground(handleBg);
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(39),dp(4));
        hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,0,0,dp(18));
        root.addView(handle,hlp);
        TextView heading=new TextView(activity);heading.setText(title);
        heading.setTextColor(0xfff3f3f4);heading.setTextSize(19);
        heading.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        heading.setPadding(dp(7),0,0,dp(12));
        root.addView(heading);
        ScrollView scroll=new ScrollView(activity);
        scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list=new LinearLayout(activity);list.setOrientation(1);scroll.addView(list);
        int estimated=0;
        for(Action entry:actions)estimated+=entry.heading?dp(39):dp(entry.subtitle.isEmpty()?58:69);
        int available=(int)(activity.getResources().getDisplayMetrics().heightPixels*.62f);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(estimated,available)));
        for(Action a:actions){
            if(a.heading){
                TextView section=new TextView(activity);section.setText(a.title.toUpperCase());
                section.setTextColor(fg());
                section.setTextSize(10);section.setLetterSpacing(.11f);
                section.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
                section.setPadding(dp(12),dp(17),0,dp(8));list.addView(section);
                continue;
            }
            LinearLayout row=new LinearLayout(activity);row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(10),dp(6),dp(10),dp(6));
            GradientDrawable rowbg=new GradientDrawable();
            rowbg.setColor(TekTheme.surface(activity));rowbg.setCornerRadius(dp(13));row.setBackground(rowbg);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(a.subtitle.isEmpty()?53:64));
            rp.setMargins(0,0,0,dp(7));list.addView(row,rp);
            android.widget.FrameLayout iconWrap=new android.widget.FrameLayout(activity);
            GradientDrawable iconBg=new GradientDrawable();
            iconBg.setColor(TekTheme.surface(activity));
            iconBg.setCornerRadius(dp(12));
            iconWrap.setBackground(iconBg);
            row.addView(iconWrap,new LinearLayout.LayoutParams(dp(40),dp(40)));
            String type=a.icon;
            if("＋".equals(type))type="plus";
            else if("☆".equals(type))type="bookmark";
            else if("↓".equals(type))type="download";
            else if("ⓘ".equals(type))type="info";
            else if("⇄".equals(type))type="connections";
            else if("✧".equals(type))type="extensions";
            else if("×".equals(type))type="close";
            else if("▣".equals(type))type="tabs";
            else if("☾".equals(type))type="private";
            else if("◷".equals(type))type="history";
            else if("⬡".equals(type))type="shield";
            else if("◐".equals(type))type="palette";
            else if("↗".equals(type))type="share";
            else if("Ⅱ".equals(type))type="pause";
            else if("▶".equals(type))type="play";
            else if("⌫".equals(type))type="trash";
            TekIcon icon=new TekIcon(activity,type,fg());
            android.widget.FrameLayout.LayoutParams ip=new android.widget.FrameLayout.LayoutParams(dp(30),dp(30),Gravity.CENTER);
            iconWrap.addView(icon,ip);
            LinearLayout labels=new LinearLayout(activity);labels.setOrientation(1);labels.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(9),0,0,0);row.addView(labels,lp);
            TextView t=new TextView(activity);t.setText(a.title);t.setTextColor(0xffefeff1);
            t.setTextSize(14);t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(t);
            if(!a.subtitle.isEmpty()){
                TextView sub=new TextView(activity);sub.setText(a.subtitle);sub.setTextSize(11);
                sub.setSingleLine();sub.setTextColor(0xff9998a1);labels.addView(sub);
            }
            TextView chevron=new TextView(activity);chevron.setText("›");chevron.setTextColor(0xff85838c);
            chevron.setTextSize(22);row.addView(chevron);
            row.setOnClickListener(v->{dialog.dismiss();if(a.run!=null)a.run.run();});
        }
        dialog.setContentView(root);
        Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attr=window.getAttributes();
            attr.gravity=Gravity.BOTTOM;attr.width=-1;attr.height=-2;attr.dimAmount=.64f;
            window.setAttributes(attr);
        }
        dialog.show();
        if(window!=null){
            window.setLayout(-1,-2);
            window.getDecorView().setSystemUiVisibility(0);
        }
    }
}
