package com.gattek.tekbrowser;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.provider.MediaStore;
import android.webkit.CookieManager;
import android.webkit.MimeTypeMap;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Experimental HTTPS multiconnection download service.
 * Files are assembled in app-private temporary storage, then copied to MediaStore Downloads.
 * Pause/resume uses per-segment byte offsets and requires reliable server Range responses.
 */
public final class TekDownloadService extends Service {
    private static final String CHANNEL="tek_downloads";
    private static final String PREF="tek_download_tasks";
    private static final String ACTION_NEW="tek.new",ACTION_REMOVE="tek.remove",ACTION_PAUSE="tek.pause",
        ACTION_RESUME="tek.resume",ACTION_CANCEL="tek.cancel";
    private final Map<String,Task> tasks=Collections.synchronizedMap(new LinkedHashMap<>());
    private ExecutorService queue;

    public static final class Task {
        public String id,url,name,status,error="",savedUri="",etag="";
        public int requested,parts;
        public long length=-1,downloaded=0,created;
        public long[] offsets;
        public volatile boolean stop=false;
        public transient String cookie="";
        public transient long speedBps=0,lastSpeedTime=0,lastSpeedBytes=0,lastNotifyTime=0;
        JSONObject json(){
            JSONObject o=new JSONObject();
            try {
                o.put("id",id);o.put("url",url);o.put("name",name);o.put("status",status);
                o.put("error",error);o.put("savedUri",savedUri);o.put("etag",etag);
                o.put("requested",requested);o.put("parts",parts);o.put("length",length);
                o.put("created",created);o.put("downloaded",downloaded);
                JSONArray a=new JSONArray();
                if(offsets!=null)for(long x:offsets)a.put(x);
                o.put("offsets",a);
            }catch(Exception ignored){}
            return o;
        }
        static Task parse(JSONObject o){
            Task t=new Task();t.id=o.optString("id");t.url=o.optString("url");t.name=o.optString("name");
            t.status=o.optString("status","Pausado");t.error=o.optString("error");
            t.savedUri=o.optString("savedUri");t.etag=o.optString("etag");
            t.requested=o.optInt("requested",8);t.parts=o.optInt("parts",0);
            t.length=o.optLong("length",-1);t.created=o.optLong("created");
            t.downloaded=o.optLong("downloaded");
            JSONArray a=o.optJSONArray("offsets");
            if(a!=null){t.offsets=new long[a.length()];for(int i=0;i<a.length();i++)t.offsets[i]=a.optLong(i);}
            return t;
        }
    }
    public static List<Task> list(Context ctx){
        ArrayList<Task> result=new ArrayList<>();
        String source=ctx.getSharedPreferences(PREF,MODE_PRIVATE).getString("all","[]");
        try {
            JSONArray arr=new JSONArray(source);
            for(int i=arr.length()-1;i>=0;i--) result.add(Task.parse(arr.getJSONObject(i)));
        }catch(Exception ignored){}
        return result;
    }
    public static void enqueue(Context ctx,String url,String name,int requested){
        if(url==null||!url.startsWith("https://"))throw new IllegalArgumentException("HTTPS required");
        Intent i=new Intent(ctx,TekDownloadService.class).setAction(ACTION_NEW)
            .putExtra("url",url).putExtra("name",name).putExtra("connections",Math.max(1,Math.min(32,requested)));
        ctx.startForegroundService(i);
    }
    public static void control(Context ctx,String id,String command){
        String action=command.equals("pause")?ACTION_PAUSE:command.equals("resume")?ACTION_RESUME:ACTION_CANCEL;
        ctx.startForegroundService(new Intent(ctx,TekDownloadService.class).setAction(action).putExtra("id",id));
    }
    public static void removeRecord(Context ctx,String id){
        ctx.startForegroundService(new Intent(ctx,TekDownloadService.class)
            .setAction(ACTION_REMOVE).putExtra("id",id));
    }
    @Override public void onCreate(){
        super.onCreate();
        queue=Executors.newFixedThreadPool(2); // Allow two downloads simultaneously; no B/s cap.
        for(Task t:list(this)){
            if(t.status.equals("Baixando")||t.status.equals("Na fila"))t.status="Pausado";
            tasks.put(t.id,t);
        }
        persist();
        NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(CHANNEL,"TEK Downloads",NotificationManager.IMPORTANCE_LOW));
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        // Every startForegroundService call (including Resume/Cancel) must promptly
        // promote this service, or Android may kill it with a timeout exception.
        foreground("Gerenciador de downloads");
        if(intent==null){
            stopForeground(STOP_FOREGROUND_REMOVE);stopSelf(startId);
            return START_NOT_STICKY;
        }
        String action=intent.getAction();String id=intent.getStringExtra("id");
        if(ACTION_NEW.equals(action)){
            Task t=new Task();t.id=UUID.randomUUID().toString();
            t.url=intent.getStringExtra("url");
            t.name=sanitize(intent.getStringExtra("name"));
            t.requested=Math.max(1,Math.min(32,intent.getIntExtra("connections",8)));
            t.status="Na fila";t.created=System.currentTimeMillis();
            try {t.cookie=CookieManager.getInstance().getCookie(t.url);} catch(Exception ignored){}
            tasks.put(t.id,t);persist();notifyTask(t,true);queue.execute(()->runDownload(t));
        }else if(id!=null){
            Task t=tasks.get(id);
            if(t!=null){
                if(ACTION_PAUSE.equals(action) && ("Baixando".equals(t.status)||"Na fila".equals(t.status))){
                    t.stop=true;t.status="Pausado";persist();notifyTask(t,true);
                }else if(ACTION_CANCEL.equals(action) && !t.status.equals("Concluído")){
                    String prior=t.status;
                    t.stop=true;t.status="Cancelado";persist();notifyTask(t,true);
                    ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(notificationId(t));
                    if(!"Baixando".equals(prior))staging(t).delete();
                    boolean busy=false;
                    for(Task other:tasks.values())
                        if("Baixando".equals(other.status)||"Na fila".equals(other.status))busy=true;
                    if(!busy){((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(1303);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
                }else if(ACTION_REMOVE.equals(action) &&
                        !"Baixando".equals(t.status)&&!"Na fila".equals(t.status)){
                    tasks.remove(t.id);persist();
                    ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(notificationId(t));
                    boolean busy=false;
                    for(Task running:tasks.values())if("Baixando".equals(running.status)||"Na fila".equals(running.status))busy=true;
                    if(!busy){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
                }else if(ACTION_RESUME.equals(action) &&
                        (t.status.equals("Pausado")||t.status.equals("Falhou"))){
                    t.stop=false;t.status="Na fila";t.error="";
                    persist();notifyTask(t,true);queue.execute(()->runDownload(t));
                }
            }
        }
        // Do not leave a foreground notification behind after a control-only action.
        boolean pending=false;
        synchronized(tasks){
            for(Task task:tasks.values()){
                if("Baixando".equals(task.status)||"Na fila".equals(task.status)){
                    pending=true;break;
                }
            }
        }
        if(!pending){
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf(startId);
        }
        return START_NOT_STICKY;
    }
    private static String sanitize(String raw){
        String n=raw==null?"arquivo":raw.replaceAll("[/\\\\\\p{Cntrl}]","_").trim();
        if(n.isEmpty())n="arquivo";
        return n.length()>130?n.substring(n.length()-130):n;
    }
    private File staging(Task t){
        File dir=getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if(dir==null)dir=getFilesDir();
        return new File(dir,"tek_"+t.id+".part");
    }
    private synchronized void persist(){
        JSONArray a=new JSONArray();
        synchronized(tasks){for(Task t:tasks.values())a.put(t.json());}
        getSharedPreferences(PREF,MODE_PRIVATE).edit().putString("all",a.toString()).apply();
    }
    private void foreground(String status){
        PendingIntent content=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification note=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("TEK Download Manager").setContentText(status)
            .setContentIntent(content).setOngoing(true).build();
        startForeground(1303,note);
    }
    private int notificationId(Task t){return 2000+(t.id.hashCode()&0x3fffffff);}
    private String bytes(long n){
        if(n<0)return "—";
        String[] u={"B","KB","MB","GB"};double v=n;int i=0;
        while(v>=1024&&i<u.length-1){v/=1024;i++;}
        return String.format(java.util.Locale.US,"%.1f %s",v,u[i]);
    }
    private PendingIntent taskAction(Task t,String action,int offset){
        Intent i=new Intent(this,TekDownloadService.class)
            .setAction(action).putExtra("id",t.id);
        int request=(t.id.hashCode()&0x3fffffff)/4+offset;
        return PendingIntent.getForegroundService(this,request,i,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private void notifyTask(Task t,boolean force){
        NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(manager==null)return;
        if("Cancelado".equals(t.status)){
            manager.cancel(notificationId(t));return;
        }
        boolean running="Baixando".equals(t.status)||"Na fila".equals(t.status);
        boolean finished="Concluído".equals(t.status);
        int progress=t.length>0?(int)Math.min(100,100.0*t.downloaded/t.length):0;
        String detail=(t.length>0?progress+"% • ":"")+bytes(t.downloaded)+
            (t.length>0?" / "+bytes(t.length):"");
        if(running && t.speedBps>0)detail+=" • "+bytes(t.speedBps)+"/s";
        String label=finished?"Download concluído":t.status;
        Intent open=new Intent(this,DownloadActivity.class);
        PendingIntent content=PendingIntent.getActivity(this,notificationId(t),open,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(finished?android.R.drawable.stat_sys_download_done:android.R.drawable.stat_sys_download)
            .setContentTitle(t.name)
            .setContentText(label+" • "+detail)
            .setContentIntent(content)
            .setOnlyAlertOnce(running)
            .setOngoing(running)
            .setAutoCancel(!running)
            .setShowWhen(true)
            .setWhen(t.created>0?t.created:System.currentTimeMillis())
            .setSubText("TEK Download Manager");
        if(t.length>0&&running)builder.setProgress(100,progress,false);
        else if(running)builder.setProgress(0,0,true);
        if("Baixando".equals(t.status)||"Na fila".equals(t.status)){
            builder.addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,
                "Pausar",taskAction(t,ACTION_PAUSE,1)).build());
            builder.addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,
                "Cancelar",taskAction(t,ACTION_CANCEL,3)).build());
        }else if("Pausado".equals(t.status)||"Falhou".equals(t.status)){
            builder.addAction(new Notification.Action.Builder(android.R.drawable.ic_media_play,
                "Continuar",taskAction(t,ACTION_RESUME,2)).build());
            builder.addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,
                "Cancelar",taskAction(t,ACTION_CANCEL,3)).build());
        }
        manager.notify(notificationId(t),builder.build());
    }
    private HttpURLConnection connect(Task t,String method,String range) throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(t.url).openConnection();
        c.setConnectTimeout(15000);c.setReadTimeout(25000);
        c.setRequestMethod(method);c.setInstanceFollowRedirects(true);
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("User-Agent","TEK-BROWSER/0.6.5");
        if(t.cookie!=null&&!t.cookie.isEmpty())c.setRequestProperty("Cookie",t.cookie);
        if(range!=null){c.setRequestProperty("Range",range);
            if(t.etag!=null&&!t.etag.isEmpty())c.setRequestProperty("If-Range",t.etag);}
        c.connect();
        if(!"https".equalsIgnoreCase(c.getURL().getProtocol())){
            c.disconnect();throw new IOException("Redirecionamento não seguro");
        }
        return c;
    }
    private void runDownload(Task t){
        if(t.stop||!"Na fila".equals(t.status))return;
        t.status="Baixando";persist();notifyTask(t,true);foreground("Baixando: "+t.name);
        try{
            File file=staging(t);
            HttpURLConnection head=null;
            long length=-1;boolean ranges=false;String etag="";
            try{
                head=connect(t,"HEAD",null);
                if(head.getResponseCode()/100==2){
                    length=head.getHeaderFieldLong("Content-Length",-1);
                    ranges="bytes".equalsIgnoreCase(head.getHeaderField("Accept-Ranges"));
                    etag=head.getHeaderField("ETag")==null?"":head.getHeaderField("ETag");
                }
            }catch(Exception ignored){}finally{if(head!=null)head.disconnect();}
            if(t.stop)throw new InterruptedIOException();
            if(t.parts>0 && (t.length!=length||!t.etag.equals(etag)||!file.exists())){
                t.parts=0;t.offsets=null;t.downloaded=0;file.delete();
            }
            if(t.parts<=0){
                t.length=length;t.etag=etag;
                t.parts=length>0&&ranges?(int)Math.min(Math.min(t.requested,32),Math.max(1,length/262144)):1;
                t.offsets=new long[t.parts];
                file.delete();
                persist();
            }
            if(t.parts>1) {
                try(RandomAccessFile raf=new RandomAccessFile(file,"rw")){raf.setLength(length);}
                ExecutorService workers=Executors.newFixedThreadPool(t.parts);
                List<Future<?>> futures=new ArrayList<>();
                try{
                    final int total=t.parts;
                    for(int i=0;i<total;i++){
                        final int part=i;futures.add(workers.submit(()->{
                            try{runPart(t,file,part,total);}catch(Exception e){throw new RuntimeException(e);}
                        }));
                    }
                    Exception failure=null;
                    for(Future<?> f:futures){
                        try{f.get();}catch(Exception e){t.stop=true;if(failure==null)failure=e;}
                    }
                    if(failure!=null)throw failure;
                }finally{workers.shutdownNow();}
            }else runSingle(t,file,length);
            if(t.stop)throw new InterruptedIOException();
            if(length>=0&&file.length()!=length)throw new IOException("Tamanho final inesperado");
            Uri published=publish(file,t.name);
            t.savedUri=published.toString();t.status="Concluído";t.error="";
            t.downloaded=file.length();file.delete();
            notifyTask(t,true);foreground("Concluído: "+t.name);
        }catch(Exception e){
            if("Cancelado".equals(t.status)){staging(t).delete();}
            else if("Pausado".equals(t.status))t.status="Pausado";
            else{t.status="Falhou";t.error=e.getCause()==null?e.toString():e.getCause().toString();}
        }finally {
            if("Cancelado".equals(t.status))staging(t).delete();
            persist();notifyTask(t,true);
            if(!"Cancelado".equals(t.status))foreground(t.status+": "+t.name);
            boolean pending=false;
            synchronized(tasks){
                for(Task other:tasks.values()){
                    if("Baixando".equals(other.status)||"Na fila".equals(other.status)){
                        pending=true;break;
                    }
                }
            }
            if(!pending){((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(1303);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
        }
    }
    private void runPart(Task t,File file,int i,int n)throws Exception{
        long start=t.length*i/n, end=t.length*(i+1)/n-1;
        long next=start+t.offsets[i];
        if(next>end)return;
        HttpURLConnection c=connect(t,"GET","bytes="+next+"-"+end);
        try{
            if(c.getResponseCode()!=206)throw new IOException("Servidor não aceitou conexões parciais");
            String range=c.getHeaderField("Content-Range");
            if(range==null||!range.startsWith("bytes "+next+"-"+end+"/"))
                throw new IOException("Content-Range incorreto");
            try(RandomAccessFile raf=new RandomAccessFile(file,"rw"); InputStream in=c.getInputStream()){
                raf.seek(next);byte[] buffer=new byte[65536];long remaining=end-next+1;long lastSave=0;
                while(remaining>0){
                    if(t.stop)throw new InterruptedIOException();
                    int count=in.read(buffer,0,(int)Math.min(buffer.length,remaining));
                    if(count<0)throw new IOException("Download interrompido pelo servidor");
                    raf.write(buffer,0,count);t.offsets[i]+=count;remaining-=count;
                    if(System.currentTimeMillis()-lastSave>1000){
                        lastSave=System.currentTimeMillis();
                        updateProgress(t);
                    }
                }
            }
        }finally{c.disconnect();}
    }
    private void runSingle(Task t,File file,long length)throws Exception{
        long offset=t.offsets[0];
        boolean tryResume=offset>0;
        HttpURLConnection c=connect(t,"GET",tryResume?"bytes="+offset+"-":null);
        try{
            int code=c.getResponseCode();
            if(tryResume&&code==200) {
                offset=0;t.offsets[0]=0;
            }else if(tryResume&&code==206){
                String range=c.getHeaderField("Content-Range");
                if(range==null||!range.startsWith("bytes "+offset+"-"))
                    throw new IOException("Resposta de retomada inválida");
            }else if(!tryResume&&code!=200&&code!=206)
                throw new IOException("HTTP "+code);
            try(RandomAccessFile raf=new RandomAccessFile(file,"rw"); InputStream in=c.getInputStream()){
                if(offset==0)raf.setLength(0);raf.seek(offset);
                byte[] buffer=new byte[65536];int count;long lastSave=0;
                while((count=in.read(buffer))>=0){
                    if(t.stop)throw new InterruptedIOException();
                    if(count==0)continue;
                    raf.write(buffer,0,count);t.offsets[0]+=count;
                    if(System.currentTimeMillis()-lastSave>1000){
                        lastSave=System.currentTimeMillis();updateProgress(t);
                    }
                }
            }
        }finally{c.disconnect();}
    }
    private void updateProgress(Task t){
        long sum=0;
        if(t.offsets!=null)for(long n:t.offsets)sum+=n;
        t.downloaded=sum;
        long now=System.currentTimeMillis();
        synchronized(t){
            if(t.lastSpeedTime==0){t.lastSpeedTime=now;t.lastSpeedBytes=sum;}
            else if(now-t.lastSpeedTime>=900){
                t.speedBps=Math.max(0,(sum-t.lastSpeedBytes)*1000/Math.max(1,now-t.lastSpeedTime));
                t.lastSpeedTime=now;t.lastSpeedBytes=sum;
            }
            if(now-t.lastNotifyTime<950)return;
            t.lastNotifyTime=now;
        }
        persist();notifyTask(t,false);
    }
    private Uri publish(File file,String name)throws Exception{
        ContentValues values=new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME,name);
        values.put(MediaStore.Downloads.MIME_TYPE,"application/octet-stream");
        values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/TEK BROWSER");
        values.put(MediaStore.Downloads.IS_PENDING,1);
        Uri u=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(u==null)throw new IOException("Não foi possível salvar em Downloads");
        try{
            try(InputStream in=new FileInputStream(file);OutputStream out=getContentResolver().openOutputStream(u)){
                if(out==null)throw new IOException("Não foi possível abrir destino");
                byte[] b=new byte[131072];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            }
            ContentValues finished=new ContentValues();finished.put(MediaStore.Downloads.IS_PENDING,0);
            getContentResolver().update(u,finished,null,null);
            return u;
        }catch(Exception e){getContentResolver().delete(u,null,null);throw e;}
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onDestroy(){if(queue!=null)queue.shutdownNow();super.onDestroy();}
}
