package com.gattek.tekbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** TEK's integrated torrent list and controls (experimental BitTorrent engine). */
public final class TorrentActivity extends Activity {
    private static final int PICK=7801,EXPORT=7802;
    private LinearLayout content;
    private ScrollView scroll;
    private boolean resumed;
    private File exportFile;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){
        public void run(){if(!resumed)return;draw();handler.postDelayed(this,2000);}
    };
    public static void openMagnet(Context c,String magnet){
        Intent i=new Intent(c,TorrentActivity.class);i.putExtra("source",magnet);c.startActivity(i);
    }
    public static void openUrl(Context c,String url){
        Intent i=new Intent(c,TorrentActivity.class);i.putExtra("source",url);c.startActivity(i);
    }
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private GradientDrawable bg(int fill,int line,int r){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(r));
        if(line!=0)d.setStroke(dp(1),line);return d;
    }
    private TextView text(String s,int size,int col,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(col);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    private String bytes(long v){
        if(v<0)return "—";String[] unit={"B","KB","MB","GB","TB"};
        double n=v;int i=0;while(n>=1024&&i<unit.length-1){n/=1024;i++;}
        return String.format(Locale.getDefault(),"%.1f %s",n,unit[i]);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(TekTheme.base(this));
        getWindow().setNavigationBarColor(TekTheme.base(this));
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);
        root.setBackgroundColor(TekTheme.base(this));setContentView(root);
        if(Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,insets)->{
                int nav=insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                if(root.getPaddingBottom()!=nav)root.setPadding(0,0,0,nav);
                return insets;
            });
        }
        LinearLayout titleBar=new LinearLayout(this);titleBar.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.setPadding(dp(16),dp(15),dp(15),dp(12));
        root.addView(titleBar,new LinearLayout.LayoutParams(-1,dp(73)));
        TextView back=text("‹",33,TekTheme.accent(this),false);
        back.setGravity(Gravity.CENTER);titleBar.addView(back,new LinearLayout.LayoutParams(dp(43),-1));
        back.setOnClickListener(v->finish());
        TextView title=text("TEK Torrents",23,Color.WHITE,true);
        titleBar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView plus=text("+",32,TekTheme.accent(this),false);plus.setGravity(Gravity.CENTER);
        titleBar.addView(plus,new LinearLayout.LayoutParams(dp(48),-1));
        plus.setOnClickListener(v->addOptions());

        TextView note=text("BitTorrent integrado • Magnet / .torrent",12,0xffa9b1bc,false);
        note.setPadding(dp(20),0,dp(16),dp(12));root.addView(note);
        View line=new View(this);line.setBackgroundColor(0xff3a414b);
        root.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content=new LinearLayout(this);content.setOrientation(1);
        content.setPadding(dp(16),dp(15),dp(16),dp(35));scroll.addView(content);
        draw();
        String incoming=getIntent()==null?null:getIntent().getStringExtra("source");
        if(incoming!=null&&!incoming.trim().isEmpty())getWindow().getDecorView().post(()->confirmAdd(incoming.trim()));
    }
    private void addOptions(){
        new AlertDialog.Builder(this).setTitle("Adicionar torrent")
            .setItems(new String[]{"Colar link magnet","Abrir arquivo .torrent","Adicionar URL HTTPS de .torrent"},(d,which)->{
                if(which==1){
                    Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    pick.setType("*/*");pick.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(pick,PICK);
                }else input(which==2);
            }).show();
    }
    private void input(boolean url){
        EditText e=new EditText(this);e.setSingleLine(false);e.setMinLines(2);e.setMaxLines(4);
        e.setTextColor(Color.WHITE);e.setHint(url?"https://site/arquivo.torrent":"magnet:?xt=urn:btih:...");
        e.setHintTextColor(0xff949ca9);e.setTextSize(13);e.setPadding(dp(16),dp(8),dp(16),dp(8));
        new AlertDialog.Builder(this).setTitle(url?"URL do arquivo .torrent":"Link magnet")
            .setView(e).setNegativeButton("Cancelar",null)
            .setPositiveButton("Continuar",(d,w)->confirmAdd(e.getText().toString().trim())).show();
    }
    private void confirmAdd(String source){
        if(!(source.startsWith("magnet:?")||source.startsWith("https://")||source.startsWith("content://"))){
            Toast.makeText(this,"Use link magnet, URL HTTPS ou arquivo .torrent.",Toast.LENGTH_LONG).show();return;
        }
        String name=source.startsWith("magnet:?")?"Link magnet":
            source.startsWith("content://")?"Arquivo .torrent":"URL HTTPS";
        new AlertDialog.Builder(this).setTitle("Iniciar torrent • "+name)
            .setMessage("BitTorrent compartilha seu endereço IP com outros participantes e pode consumir dados e bateria. Baixe apenas conteúdos que você tem direito de compartilhar.\n\nArquivos ficam na pasta privada do TEK até serem exportados.")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Iniciar",(d,w)->{
                try{TorrentService.enqueue(this,source);Toast.makeText(this,"Adicionado ao TEK Torrents",Toast.LENGTH_SHORT).show();}
                catch(Exception e){Toast.makeText(this,"Não foi possível iniciar: "+e.getMessage(),Toast.LENGTH_LONG).show();}
                handler.postDelayed(this::draw,750);
            }).show();
    }
    private void draw(){
        if(content==null)return;
        content.removeAllViews();
        List<TorrentService.Task> tasks=TorrentService.list(this);
        if(tasks.isEmpty()){
            TextView empty=text("Nenhum torrent adicionado.\n\nToque em + para começar.",15,0xffadb6c4,false);
            empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(70),0,dp(50));content.addView(empty);
            return;
        }
        for(TorrentService.Task task:tasks){
            LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(14),dp(14),dp(14),dp(13));
            card.setBackground(bg(TekTheme.surface(this),0xff3c4452,17));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);
            cp.setMargins(0,0,0,dp(11));content.addView(card,cp);
            TextView name=text(task.name==null?"Torrent":task.name,15,Color.WHITE,true);
            name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            card.addView(name);
            int percentage=task.total>0?(int)Math.max(0,Math.min(100,Math.round(100f*task.done/task.total))):0;
            TextView details=text(task.status+" • "+percentage+"% • "+bytes(task.done)+
                (task.total>0?" / "+bytes(task.total):"")+"\n"+
                bytes(task.rate)+"/s • "+task.peers+" peers",11,0xffb0b9c8,false);
            details.setPadding(0,dp(7),0,dp(8));card.addView(details);
            if(task.error!=null&&!task.error.isEmpty()){
                TextView error=text(task.error,11,0xffffaab0,false);card.addView(error);
            }
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            progress.setMax(1000);progress.setProgress(percentage*10);
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(TekTheme.accent(this)));
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(4));
            pp.setMargins(0,dp(3),0,dp(12));card.addView(progress,pp);
            LinearLayout buttons=new LinearLayout(this);buttons.setOrientation(0);
            card.addView(buttons,new LinearLayout.LayoutParams(-1,dp(43)));
            boolean finished="Concluído".equals(task.status);
            boolean failed="Falhou".equals(task.status);
            action(buttons,finished?"Arquivos":failed?"Tentar novamente":task.paused?"Continuar":"Pausar",()->{
                if(finished)showFiles(task);
                else TorrentService.control(this,task.id,failed||task.paused?"resume":"pause");
                handler.postDelayed(this::draw,500);
            });
            action(buttons,"Remover",()->new AlertDialog.Builder(this).setTitle("Remover torrent?")
                .setMessage("Remove da lista, mas preserva os arquivos já baixados.")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Remover",(d,w)->{
                    TorrentService.control(this,task.id,"remove");handler.postDelayed(this::draw,650);
                }).show());
        }
    }
    private void action(LinearLayout row,String title,Runnable run){
        TextView v=text(title,12,TekTheme.accent(this),true);v.setGravity(Gravity.CENTER);
        v.setBackground(bg(TekTheme.base(this),0xff404754,11));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(3),0,dp(3),0);row.addView(v,lp);v.setOnClickListener(w->run.run());
    }
    private void showFiles(TorrentService.Task t){
        File dir=TorrentService.folder(this,t);
        ArrayList<File> files=new ArrayList<>();collect(dir,files,0);
        if(files.isEmpty()){
            new AlertDialog.Builder(this).setTitle("Arquivos")
                .setMessage("Não foi possível localizar os arquivos. Pasta: "+dir.getAbsolutePath())
                .setPositiveButton("OK",null).show();return;
        }
        String[] names=new String[files.size()];
        for(int i=0;i<files.size();i++)names[i]=files.get(i).getName()+" • "+bytes(files.get(i).length());
        new AlertDialog.Builder(this).setTitle("Exportar para Downloads")
            .setItems(names,(d,which)->{
                exportFile=files.get(which);
                Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.setType("application/octet-stream");i.addCategory(Intent.CATEGORY_OPENABLE);
                i.putExtra(Intent.EXTRA_TITLE,exportFile.getName());
                startActivityForResult(i,EXPORT);
            }).setNegativeButton("Cancelar",null).show();
    }
    private void collect(File f,List<File> files,int depth){
        if(f==null||!f.exists()||depth>6||files.size()>100)return;
        if(f.isFile()){files.add(f);return;}
        File[] child=f.listFiles();if(child!=null)for(File one:child)collect(one,files,depth+1);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==PICK){
            try{getContentResolver().takePersistableUriPermission(data.getData(),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(SecurityException ignored){}
            confirmAdd(data.getData().toString());
        }
        if(request==EXPORT&&exportFile!=null){
            final File file=exportFile;final Uri target=data.getData();
            new Thread(()->{
                try(InputStream in=new FileInputStream(file);
                    OutputStream out=getContentResolver().openOutputStream(target)){
                    if(out==null)throw new IllegalStateException("Destino indisponível");
                    byte[] buf=new byte[32768];int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                    runOnUiThread(()->Toast.makeText(this,"Arquivo exportado!",Toast.LENGTH_LONG).show());
                }catch(Exception e){
                    runOnUiThread(()->Toast.makeText(this,"Falha ao exportar: "+e.getMessage(),Toast.LENGTH_LONG).show());
                }
            },"TEK Torrent Export").start();
        }
    }
    @Override protected void onResume(){super.onResume();resumed=true;handler.removeCallbacks(tick);tick.run();}
    @Override protected void onPause(){resumed=false;handler.removeCallbacks(tick);super.onPause();}
}
