package com.gattek.tekbrowser;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Consistent vector icons for sheets and settings; no Unicode/font glyph dependencies. */
public final class TekIcon extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String kind;
    private final int tint;
    public TekIcon(Context c,String kind,int color){
        super(c);this.kind=kind;this.tint=color;
        setContentDescription(kind);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void path(Canvas c,float... a){
        Path x=new Path();x.moveTo(a[0],a[1]);
        for(int i=2;i<a.length;i+=2)x.lineTo(a[i],a[i+1]);
        c.drawPath(x,p);
    }
    @Override protected void onDraw(Canvas original){
        super.onDraw(original);
        Canvas c=original;
        c.save();float scale=Math.min(getWidth(),getHeight())/31f;
        c.translate((getWidth()-24*scale)/2,(getHeight()-24*scale)/2);c.scale(scale,scale);
        p.setColor(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        switch(kind){
            case "home":path(c,3,11,12,4,21,11);path(c,6,10,6,20,18,20,18,10);path(c,10,20,10,14,14,14,14,20);break;
            case "plus":path(c,12,4,12,20);path(c,4,12,20,12);break;
            case "tabs":c.drawRoundRect(3,4,19,18,3,3,p);path(c,9,21,21,21,21,9);break;
            case "private":
                p.setStyle(Paint.Style.FILL);path(c,9,4,16,4,19,12,6,12,9,4);
                p.setStyle(Paint.Style.STROKE);path(c,3,14,21,14);
                c.drawCircle(8,18,3,p);c.drawCircle(16,18,3,p);
                path(c,11,18,13,18);break;
            case "bookmark":path(c,6,3,18,3,18,21,12,16,6,21,6,3);break;
            case "history":c.drawCircle(12,12,9,p);path(c,12,6,12,12,16,14);break;
            case "download":path(c,12,3,12,16,7,11);path(c,12,16,17,11);path(c,4,18,4,21,20,21,20,18);break;
            case "shield":path(c,12,2,20,6,19,15,12,22,5,15,4,6,12,2);path(c,8,12,11,15,16,9);break;
            case "extensions":c.drawRoundRect(4,4,20,20,3,3,p);path(c,12,4,12,9,15,9,15,12,20,12);break;
            case "connections":c.drawCircle(12,12,8,p);c.drawOval(8,4,16,20,p);path(c,4,12,20,12);break;
            case "palette":c.drawCircle(12,12,9,p);c.drawCircle(8,9,1,p);c.drawCircle(13,7,1,p);c.drawCircle(17,11,1,p);c.drawCircle(8,15,1,p);break;
            case "share":path(c,12,16,12,3,7,8);path(c,12,3,17,8);path(c,5,13,5,20,19,20,19,13);break;
            case "close":path(c,5,5,19,19);path(c,19,5,5,19);break;
            case "search":c.drawCircle(10,10,6.5f,p);path(c,15,15,21,21);break;
            case "image":c.drawRoundRect(3,4,21,20,2,2,p);c.drawCircle(9,9,1.5f,p);path(c,4,18,10,12,14,16,17,13,21,18);break;
            case "settings":c.drawCircle(12,12,8,p);c.drawCircle(12,12,3,p);break;
            case "info":c.drawCircle(12,12,9,p);path(c,12,11,12,17);c.drawPoint(12,7,p);break;
            case "copy":c.drawRoundRect(7,7,20,21,2,2,p);path(c,5,17,3,17,3,3,17,3,17,5);break;
            case "play":path(c,8,5,19,12,8,19,8,5);break;
            case "pause":c.drawRoundRect(6,5,9,19,1,1,p);c.drawRoundRect(15,5,18,19,1,1,p);break;
            case "trash":path(c,5,7,19,7);path(c,9,4,15,4);path(c,7,8,8,20,16,20,17,8);break;
            case "mic":c.drawRoundRect(9,3,15,14,3,3,p);c.drawArc(5,8,19,19,0,180,false,p);path(c,12,19,12,22);path(c,8,22,16,22);break;
            case "globe":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);path(c,3,12,21,12);break;
            case "translate":path(c,2,5,14,5);path(c,8,2,8,8);path(c,4,8,8,13,12,8);path(c,4,16,10,10);path(c,15,21,19,10,23,21);path(c,17,17,21,17);break;
            case "back":path(c,14,5,7,12,14,19);path(c,8,12,22,12);break;
            case "forward":path(c,10,5,17,12,10,19);path(c,16,12,2,12);break;
            default:c.drawCircle(12,12,8,p);c.drawCircle(12,12,1.2f,p);break;
        }
        c.restore();
    }
}
