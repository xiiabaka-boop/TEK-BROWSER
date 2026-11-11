package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Calendar;
import java.util.Locale;
import java.util.List;
import java.util.Map;

/** Full screen download library inspired by Chrome's file list, with TEK controls. */
public final class DownloadActivity extends Activity {
    private boolean purple;
    private int filter=0;
    private String query="";
    private LinearLayout root,content,chips;
    private ScrollView scroll;
    private final Handler refreshHandler=new Handler(Looper.getMainLooper());
    private boolean visible=false;
    private final Map<String,Long> lastBytes=new HashMap<>();
    private long lastSample=0;
    private final Runnable tick=new Runnable(){
        public void run(){if(!visible)return;drawItems();refreshHandler.postDelayed(this,1700);}
    };
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private int color(){return TekTheme.accent(this);}
    private int background(){return TekTheme.base(this);}
    private GradientDrawable bg(int fill,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView text(String s,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    private String format(long n){
        if(n<0)return "—";
        String[] units={"B","KB","MB","GB","TB"};
        double x=n;int i=0;while(x>=1024&&i<units.length-1){x/=1024;i++;}
        return new DecimalFormat("0.#").format(x)+" "+units[i];
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        purple=getSharedPreferences("tek_settings",MODE_PRIVATE).getBoolean("tek_purple",false);
        getWindow().setStatusBarColor(background());getWindow().setNavigationBarColor(background());
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(background());
        setContentView(root);
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(16),dp(16),dp(14),dp(8));root.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(76)));
        TextView back=text("‹",35,color(),false);back.setGravity(Gravity.CENTER);
        toolbar.addView(back,new LinearLayout.LayoutParams(dp(35),-1));back.setOnClickListener(v->finish());
        TextView title=text("Downloads",25,Color.WHITE,true);
        title.setPadding(dp(11),0,0,0);toolbar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView torrents=text("⇩",25,color(),true);
        torrents.setGravity(Gravity.CENTER);
        torrents.setContentDescription("TEK Torrents");
        toolbar.addView(torrents,new LinearLayout.LayoutParams(dp(42),dp(52)));
        torrents.setOnClickListener(v->startActivity(new Intent(this,TorrentActivity.class)));
        TextView search=text("⌕",34,0xffccccd3,false);
        search.setGravity(Gravity.CENTER);toolbar.addView(search,new LinearLayout.LayoutParams(dp(44),dp(52)));
        search.setOnClickListener(v->showSearch());
        TextView settings=text("⚙",25,0xffccccd3,false);
        settings.setGravity(Gravity.CENTER);toolbar.addView(settings,new LinearLayout.LayoutParams(dp(44),dp(52)));
        settings.setOnClickListener(v->new TekSheet(this,purple)
            .item("download","TEK Torrents","Magnet, .torrent e downloads P2P",()->startActivity(new Intent(this,TorrentActivity.class)))
            .item("⇄","Conexões por download","Configure no menu principal do navegador",()->finish())
            .item("ⓘ","Informações","TEK Download Engine • experimental",()->new AlertDialog.Builder(this)
                .setTitle("TEK Downloads").setMessage("Downloads HTTPS em até 32 conexões. A retomada e a velocidade dependem do servidor. Recomenda-se começar com 4 ou 8 conexões no Galaxy M12.")
                .setPositiveButton("OK",null).show())
            .show("Ajustes de downloads"));
        chips=new LinearLayout(this);chips.setPadding(dp(15),dp(6),dp(15),dp(13));
        root.addView(chips,new LinearLayout.LayoutParams(-1,dp(58)));drawChips();
        View divider=new View(this);divider.setBackgroundColor(purple?0xff352540:0xff28282d);
        root.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content=new LinearLayout(this);content.setOrientation(1);
        content.setPadding(dp(17),dp(8),dp(17),dp(30));scroll.addView(content);
    }
    private void showSearch(){
        EditText entry=new EditText(this);entry.setSingleLine(true);entry.setTextSize(15);
        entry.setTextColor(Color.WHITE);entry.setHintTextColor(0xff9999a2);
        entry.setHint("Pesquisar downloads");entry.setText(query);
        entry.setBackground(bg(purple?0xff201628:0xff1e1e23,purple?0xff463451:0xff383840,12));
        entry.setPadding(dp(16),0,dp(16),0);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(49));
        lp.setMargins(dp(16),0,dp(16),dp(7));
        root.addView(entry,1,lp);
        entry.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();drawItems();}
            public void afterTextChanged(Editable s){}
        });
        entry.requestFocus();
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
            .showSoftInput(entry,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }
    private void drawChips(){
        chips.removeAllViews();
        String[] labels={"Todos","Baixando","Concluídos","Falhas"};
        for(int i=0;i<labels.length;i++){
            final int chosen=i;
            TextView v=text(labels[i],12,i==filter?background():0xffb9b9c2,i==filter);
            v.setGravity(Gravity.CENTER);v.setPadding(dp(13),0,dp(13),0);
            v.setBackground(bg(i==filter?color():(purple?0xff1b1424:0xff1b1c20),0,22));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(35),1);
            p.setMargins(dp(2),0,dp(2),0);chips.addView(v,p);
            v.setOnClickListener(w->{filter=chosen;drawChips();drawItems();});
        }
    }
    private boolean accepts(TekDownloadService.Task t){
        if(!t.name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))return false;
        if(filter==1)return t.status.equals("Baixando")||t.status.equals("Na fila")||t.status.equals("Pausado");
        if(filter==2)return t.status.equals("Concluído");
        if(filter==3)return t.status.equals("Falhou")||t.status.equals("Cancelado");
        return true;
    }
    private String groupDate(long time){
        Calendar now=Calendar.getInstance(),then=Calendar.getInstance();
        then.setTimeInMillis(time>0?time:System.currentTimeMillis());
        if(now.get(Calendar.YEAR)==then.get(Calendar.YEAR)&&now.get(Calendar.DAY_OF_YEAR)==then.get(Calendar.DAY_OF_YEAR))return "Hoje";
        now.add(Calendar.DAY_OF_YEAR,-1);
        if(now.get(Calendar.YEAR)==then.get(Calendar.YEAR)&&now.get(Calendar.DAY_OF_YEAR)==then.get(Calendar.DAY_OF_YEAR))return "Ontem";
        return new SimpleDateFormat("d 'de' MMM 'de' yyyy",new Locale("pt","BR")).format(new Date(time));
    }
    private void drawItems(){
        if(content==null)return;
        int scrollY=scroll==null?0:scroll.getScrollY();
        content.removeAllViews();
        List<TekDownloadService.Task> list=TekDownloadService.list(this);
        String prev="";int count=0;long now=System.currentTimeMillis();
        for(TekDownloadService.Task t:list){
            if(!accepts(t))continue;
            count++;
            String day=groupDate(t.created);
            if(!day.equals(prev)){
                prev=day;
                TextView date=text(day,13,0xffafafb9,true);
                date.setPadding(dp(3),dp(20),0,dp(14));content.addView(date);
            }
            addDownloadCard(t,now);
        }
        if(count==0){
            TextView empty=text("Nenhum download encontrado",16,0xffaaaab3,false);
            empty.setGravity(Gravity.CENTER);empty.setPadding(dp(8),dp(66),dp(8),dp(40));
            content.addView(empty);
        }
        if(scroll!=null)scroll.post(()->scroll.scrollTo(0,scrollY));
        lastSample=now;
    }
    private void addDownloadCard(TekDownloadService.Task t,long time){
        LinearLayout card=new LinearLayout(this);card.setOrientation(0);card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10),dp(12),dp(5),dp(12));
        content.addView(card,new LinearLayout.LayoutParams(-1,-2));
        String name=t.name==null?"arquivo":t.name;
        String ext=name.contains(".")?name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT):"";
        String symbol=(ext.equals("apk")?"▣":ext.equals("zip")||ext.equals("rar")||ext.equals("7z")?"▤":
            ext.equals("mp4")||ext.equals("mkv")?"▶":ext.equals("mp3")?"♫":"▧");
        TextView icon=text(symbol,27,color(),true);icon.setGravity(Gravity.CENTER);
        icon.setBackground(bg(purple?0xff21162c:0xff212228,0,14));
        card.addView(icon,new LinearLayout.LayoutParams(dp(53),dp(59)));
        LinearLayout middle=new LinearLayout(this);middle.setOrientation(1);
        LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,-2,1);mp.setMargins(dp(13),0,dp(7),0);
        card.addView(middle,mp);
        TextView filename=text(name,14,Color.WHITE,true);
        filename.setSingleLine(true);filename.setEllipsize(TextUtils.TruncateAt.MIDDLE);middle.addView(filename);
        String state=t.status;
        String p=t.length>0?Math.min(100,Math.max(0,Math.round(t.downloaded*100.0/t.length)))+"% • ":"";
        long prev=lastBytes.containsKey(t.id)?lastBytes.get(t.id):t.downloaded;
        long delta=Math.max(0,t.downloaded-prev);
        double seconds=lastSample<=0?0:Math.max(.1,(time-lastSample)/1000.);
        String speed=t.status.equals("Baixando")&&seconds>0?" • "+format((long)(delta/seconds))+"/s":"";
        lastBytes.put(t.id,t.downloaded);
        TextView subtitle=text(t.status.equals("Concluído")?format(t.downloaded)+" • Concluído":
            p+format(t.downloaded)+(t.length>0?" / "+format(t.length):"")+" • "+state+speed,11,0xffa9a9b2,false);
        subtitle.setSingleLine();subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setPadding(0,dp(5),0,dp(3));middle.addView(subtitle);
        if(t.length>0&&(t.status.equals("Baixando")||t.status.equals("Pausado")||t.status.equals("Na fila"))){
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            progress.setMax(1000);progress.setProgress((int)Math.min(1000,1000d*t.downloaded/t.length));
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(color()));
            progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff34343b));
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(4));
            pp.setMargins(0,dp(7),0,dp(5));middle.addView(progress,pp);
        }
        TextView details=text("Conexões: "+(t.parts>0?t.parts:t.requested)+" • "+
            (t.error.isEmpty()?t.status:t.error),10,0xff80808b,false);
        details.setSingleLine(true);details.setEllipsize(TextUtils.TruncateAt.END);middle.addView(details);
        TextView menu=text("⋮",24,0xffc4c4cc,false);
        menu.setGravity(Gravity.CENTER);card.addView(menu,new LinearLayout.LayoutParams(dp(36),dp(55)));
        menu.setOnClickListener(v->options(t));
        card.setOnClickListener(v->{if(t.status.equals("Concluído"))openFile(t);else options(t);});
        View line=new View(this);line.setBackgroundColor(purple?0xff2d2138:0xff222228);
        LinearLayout.LayoutParams lineP=new LinearLayout.LayoutParams(-1,dp(1));
        lineP.setMargins(dp(70),dp(4),dp(8),dp(3));content.addView(line,lineP);
    }
    private void openFile(TekDownloadService.Task t){
        try{
            Uri uri=Uri.parse(t.savedUri);
            String ext=MimeTypeMap.getFileExtensionFromUrl(t.name.toLowerCase(Locale.ROOT));
            String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            Intent intent=new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri,mime==null?"application/octet-stream":mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent,"Abrir arquivo"));
        }catch(Exception e){
            new AlertDialog.Builder(this).setTitle("Arquivo indisponível")
                .setMessage("Abra Downloads/TEK BROWSER pelo gerenciador de arquivos.")
                .setPositiveButton("OK",null).show();
        }
    }
    private void options(TekDownloadService.Task t){
        TekSheet sheet=new TekSheet(this,purple);
        if(t.status.equals("Concluído"))sheet.item("↗","Abrir arquivo","Visualizar ou instalar",()->openFile(t));
        if(t.status.equals("Baixando")||t.status.equals("Na fila"))
            sheet.item("Ⅱ","Pausar","Interromper temporariamente",()->control(t,"pause"));
        if(t.status.equals("Pausado")||t.status.equals("Falhou"))
            sheet.item("▶","Continuar","Retomar quando possível",()->control(t,"resume"));
        if(!t.status.equals("Concluído")&&!t.status.equals("Cancelado"))
            sheet.item("×","Cancelar download","Interromper e descartar arquivo parcial",()->control(t,"cancel"));
        sheet.item("ⓘ","Detalhes","Estado e conexões",()->new AlertDialog.Builder(this)
                .setTitle(t.name).setMessage("Status: "+t.status+
                "\nRecebido: "+format(t.downloaded)+"\nTotal: "+format(t.length)+
                "\nConexões: "+t.parts+"/"+t.requested+
                (t.error.isEmpty()?"":"\nErro: "+t.error)+"\nURL: "+t.url)
                .setPositiveButton("OK",null).show());
        if(!t.status.equals("Baixando")&&!t.status.equals("Na fila"))
            sheet.item("⌫","Remover da lista","Não apaga downloads concluídos",()->
                new AlertDialog.Builder(this).setTitle("Remover da lista?")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Remover",(d,w)->{
                        TekDownloadService.removeRecord(this,t.id);drawItems();
                    }).show());
        sheet.show(t.name);
    }
    private void control(TekDownloadService.Task t,String command){
        TekDownloadService.control(this,t.id,command);
        refreshHandler.postDelayed(this::drawItems,500);
    }
    @Override protected void onResume(){super.onResume();visible=true;lastSample=0;refreshHandler.removeCallbacks(tick);tick.run();}
    @Override protected void onPause(){visible=false;refreshHandler.removeCallbacks(tick);super.onPause();}
}
