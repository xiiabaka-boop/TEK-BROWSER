package com.gattek.tekbrowser;

import android.content.Context;
import android.graphics.Color;

/** Six dark TEK palettes. The selection is stored locally; no analytics or ads. */
public final class TekTheme {
    public static final String[] NAMES={"TEK Black","TEK Purple","TEK Blue","TEK Red","TEK Green","TEK Gold"};
    public static final String[] IDS={"black","purple","blue","red","green","gold"};
    private static final String[] ACCENTS={"#D8D8DC","#C38DFF","#60A5FA","#FF6674","#4ADEA0","#F4C66B"};
    private static final String[] BASES={"#050506","#0B0710","#07111F","#18090E","#071710","#171209"};
    private static final String[] SURFACES={"#1B1B20","#24172E","#17283E","#30191F","#183328","#302819"};
    private TekTheme(){}
    public static int index(Context c) {
        android.content.SharedPreferences p=c.getSharedPreferences("tek_settings",Context.MODE_PRIVATE);
        return Math.max(0,Math.min(NAMES.length-1,p.getInt("tek_theme",p.getBoolean("tek_purple",false)?1:0)));
    }
    public static int accent(Context c){return Color.parseColor(ACCENTS[index(c)]);}
    public static int accent(int i){return Color.parseColor(ACCENTS[Math.max(0,Math.min(5,i))]);}
    public static int base(Context c){return Color.parseColor(BASES[index(c)]);}
    public static int base(int i){return Color.parseColor(BASES[Math.max(0,Math.min(5,i))]);}
    public static int surface(Context c){return Color.parseColor(SURFACES[index(c)]);}
    public static int surface(int i){return Color.parseColor(SURFACES[Math.max(0,Math.min(5,i))]);}
    public static String id(Context c){return IDS[index(c)];}
    public static void set(Context c,int i){
        c.getSharedPreferences("tek_settings",Context.MODE_PRIVATE).edit()
            .putInt("tek_theme",i).putBoolean("tek_purple",i==1).apply();
    }
}
