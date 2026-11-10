package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;
import java.text.DecimalFormat;

public final class DownloadPanel {
    private final Activity activity;
    private final boolean purple;
    public DownloadPanel(Activity a, boolean purple){activity=a;this.purple=purple;}
    private int dp(float n){return (int)(n*activity.getResources().getDisplayMetrics().density+0.5f);}
    private int accent(){return purple?0xffd6a8ff:0xffdedee2;}
    private String size(long n){
        if(n<0)return "Tamanho desconhecido";
        double value=n;String[] units={"B","KB","MB","GB"};
        int i=0;while(value>=1024&&i<3){value/=1024;i++;}
        return new DecimalFormat("0.#").format(value)+" "+units[i];
    }
    private TextView text(String s,int size,int color){
        TextView v=new TextView(activity);v.setText(s);v.setTextColor(color);v.setTextSize(size);
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    public void show(){
        List<TekDownloadService.Task> tasks=TekDownloadService.list(activity);
        ScrollView scroll=new ScrollView(activity);
        LinearLayout root=new LinearLayout(activity);root.setOrientation(1);root.setPadding(dp(15),dp(15),dp(15),dp(14));
        scroll.addView(root);
        TextView description=text("Downloads TEK • HTTPS • 1–32 conexões, conforme o servidor.\nArquivos concluídos: Downloads/TEK BROWSER",12,0xff9999a2);
        root.addView(description);
        if(tasks.isEmpty()){
            TextView empty=text("Nenhum download ainda.\nBaixe um arquivo em qualquer página HTTPS.",14,accent());
            empty.setPadding(0,dp(28),0,dp(28));root.addView(empty);
        }
        for(TekDownloadService.Task t:tasks){
            LinearLayout card=new LinearLayout(activity);card.setOrientation(1);card.setPadding(dp(13),dp(12),dp(13),dp(11));
            GradientDrawable bg=new GradientDrawable();bg.setColor(purple?0xff21172a:0xff19191d);
            bg.setCornerRadius(dp(14));bg.setStroke(dp(1),purple?0xff4b335c:0xff343438);card.setBackground(bg);
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,dp(12),0,0);root.addView(card,cp);
            TextView title=text(t.name,15,accent());title.setMaxLines(2);card.addView(title);
            String percentage=t.length>0?(" • "+Math.min(100,t.downloaded*100/t.length)+"%"):"";
            TextView state=text(t.status+percentage+" • "+size(t.downloaded)+(t.length>0?" / "+size(t.length):""),12,0xffc2c1c7);
            state.setPadding(0,dp(5),0,dp(5));card.addView(state);
            TextView details=text("Conexões: "+(t.parts>0?t.parts:t.requested)+" / "+t.requested+
                (!t.error.isEmpty()?"\n"+t.error:""),11,0xff93939d);
            details.setMaxLines(3);card.addView(details);
            card.setOnClickListener(v->actions(t));
        }
        new AlertDialog.Builder(activity).setTitle("TEK Download Manager")
            .setView(scroll)
            .setNeutralButton("Downloads do Android",(dialog,w)->{
                try{activity.startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS));}
                catch(Exception e){}
            })
            .setNegativeButton("Fechar",null)
            .setPositiveButton("Atualizar",(dialog,w)->show()).show();
    }
    private void actions(TekDownloadService.Task t){
        boolean active=t.status.equals("Baixando")||t.status.equals("Na fila");
        boolean done=t.status.equals("Concluído");
        String[] choices=done?new String[]{"Abrir arquivo","Ver detalhes"}:
            active?new String[]{"Pausar","Cancelar","Ver detalhes"}:
            t.status.equals("Cancelado")?new String[]{"Ver detalhes"}:
            new String[]{"Continuar / tentar novamente","Cancelar","Ver detalhes"};
        new AlertDialog.Builder(activity).setTitle(t.name).setItems(choices,(d,index)->{
            String action=choices[index];
            if(action.equals("Abrir arquivo")){
                try{
                    Intent intent=new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(Uri.parse(t.savedUri),"application/octet-stream");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    activity.startActivity(intent);
                }catch(Exception e){
                    new AlertDialog.Builder(activity).setMessage("Abra a pasta Downloads/TEK BROWSER no gerenciador de arquivos.").setPositiveButton("OK",null).show();
                }
            }else if(action.equals("Ver detalhes")){
                new AlertDialog.Builder(activity).setTitle(t.name)
                    .setMessage("Estado: "+t.status+"\nTamanho: "+size(t.downloaded)+(t.length>0?" / "+size(t.length):"")+
                        "\nConexões solicitadas: "+t.requested+"\nConexões usadas: "+t.parts+
                        "\nURL: "+t.url+(t.error.isEmpty()?"":"\nErro: "+t.error))
                    .setPositiveButton("OK",null).show();
            }else {
                String cmd=action.equals("Pausar")?"pause":action.equals("Cancelar")?"cancel":"resume";
                try{TekDownloadService.control(activity,t.id,cmd);}
                catch(Exception e){}
            }
        }).setNegativeButton("Fechar",null).show();
    }
}
