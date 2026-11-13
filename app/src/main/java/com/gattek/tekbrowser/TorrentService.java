package com.gattek.tekbrowser;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import com.frostwire.jlibtorrent.SessionManager;
import com.frostwire.jlibtorrent.TorrentHandle;
import com.frostwire.jlibtorrent.TorrentInfo;
import com.frostwire.jlibtorrent.TorrentStatus;
import com.frostwire.jlibtorrent.Sha1Hash;
import com.frostwire.jlibtorrent.swig.torrent_flags_t;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Experimental in-app BitTorrent foreground service using the MIT-licensed jlibtorrent engine. */
public final class TorrentService extends Service {
    private static final String PREF="tek_torrents_v1";
    private static final String CHANNEL="tek_torrents";
    private static final int NOTIFY_ID=4204;
    private static final String ADD="tek.torrent.add",CONTROL="tek.torrent.control";
    private ScheduledExecutorService worker;
    private SessionManager engine;
    private final ArrayList<Task> tasks=new ArrayList<>();
    private volatile boolean stopped=false;
    private final Handler ui=new Handler(Looper.getMainLooper());

    public static class Task {
        public String id="",source="",name="",hash="",meta="",status="Na fila",error="";
        public long created=0,total=0,done=0;
        public int rate=0,peers=0;
        public boolean paused=false;
        public JSONObject json(){
            JSONObject x=new JSONObject();
            try{x.put("id",id).put("source",source).put("name",name)
                .put("hash",hash).put("meta",meta).put("status",status)
                .put("error",error).put("created",created).put("total",total)
                .put("done",done).put("rate",rate).put("peers",peers).put("paused",paused);}
            catch(Exception ignored){}return x;
        }
        public static Task parse(JSONObject x){
            Task t=new Task();
            t.id=x.optString("id");t.source=x.optString("source");t.name=x.optString("name");
            t.hash=x.optString("hash");t.meta=x.optString("meta");
            t.status=x.optString("status","Na fila");t.error=x.optString("error");
            t.created=x.optLong("created");t.total=x.optLong("total");t.done=x.optLong("done");
            t.rate=x.optInt("rate");t.peers=x.optInt("peers");t.paused=x.optBoolean("paused");
            return t;
        }
    }
    public static List<Task> list(Context ctx){
        ArrayList<Task> out=new ArrayList<>();
        String text=ctx.getSharedPreferences(PREF,MODE_PRIVATE).getString("list","[]");
        try{JSONArray json=new JSONArray(text);
            for(int i=0;i<json.length();i++){JSONObject obj=json.optJSONObject(i);if(obj!=null)out.add(Task.parse(obj));}
        }catch(Exception ignored){}
        return out;
    }
    public static void enqueue(Context ctx,String source){
        Intent i=new Intent(ctx,TorrentService.class);i.setAction(ADD);i.putExtra("source",source);
        if(Build.VERSION.SDK_INT>=26)ctx.startForegroundService(i);else ctx.startService(i);
    }
    public static void control(Context ctx,String id,String action){
        Intent i=new Intent(ctx,TorrentService.class);i.setAction(CONTROL);
        i.putExtra("id",id);i.putExtra("command",action);
        if(Build.VERSION.SDK_INT>=26)ctx.startForegroundService(i);else ctx.startService(i);
    }
    private synchronized void save(){
        JSONArray json=new JSONArray();for(Task task:tasks)json.put(task.json());
        getSharedPreferences(PREF,MODE_PRIVATE).edit().putString("list",json.toString()).apply();
    }
    private File destination(Task t){
        File root=getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if(root==null)root=getFilesDir();
        File folder=new File(new File(root,"TEK Torrents"),t.id);
        if(!folder.exists())folder.mkdirs();
        return folder;
    }
    public static File folder(Context ctx,Task t){
        File root=ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if(root==null)root=ctx.getFilesDir();
        return new File(new File(root,"TEK Torrents"),t.id);
    }
    private File metadata(String id){
        File dir=new File(getFilesDir(),"tek_torrent_metainfo");if(!dir.exists())dir.mkdirs();
        return new File(dir,id+".torrent");
    }
    private static String humanBytes(long value){
        double n=Math.max(0,value);
        String[] units={"B","KB","MB","GB","TB"};
        int i=0;while(n>=1024&&i<units.length-1){n/=1024;i++;}
        return String.format(Locale.forLanguageTag("pt-BR"),"%.1f %s",n,units[i]);
    }
    private PendingIntent notificationAction(Task t,String command,int request){
        Intent intent=new Intent(this,TorrentService.class);
        intent.setAction(CONTROL);
        intent.putExtra("id",t.id);
        intent.putExtra("command",command);
        return PendingIntent.getService(this,request,intent,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private void notifyForeground(String message){
        Notification.Builder n=Build.VERSION.SDK_INT>=26?
            new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        Intent open=new Intent(this,TorrentActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        n.setContentTitle("TEK Torrents").setContentText(message).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true);
        Task current=null;int active=0;
        for(Task task:tasks){
            if(!task.paused&&"Baixando".equals(task.status)){
                active++;
                if(current==null)current=task;
            }
        }
        if(current!=null){
            int percent=current.total>0?(int)Math.min(100,100.0*current.done/current.total):0;
            n.setContentTitle(active==1?current.name:"TEK Torrents • "+active+" ativos");
            n.setContentText(percent+"% • "+humanBytes(current.rate)+"/s • "+
                humanBytes(current.done)+(current.total>0?" / "+humanBytes(current.total):""));
            if(current.total>0)n.setProgress(100,percent,false);
            else n.setProgress(100,0,true);
            n.addAction(android.R.drawable.ic_media_pause,"Pausar",
                notificationAction(current,"pause",current.id.hashCode()&0x7fffffff));
            n.setStyle(new Notification.BigTextStyle().bigText(
                current.name+"\\n"+percent+"% • "+humanBytes(current.rate)+"/s • "+
                humanBytes(current.done)+(current.total>0?" / "+humanBytes(current.total):"")));
        }
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFY_ID,n.build());
    }
    @Override public void onCreate(){
        super.onCreate();
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel channel=new NotificationChannel(CHANNEL,"TEK Torrents",NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
        Notification.Builder n=Build.VERSION.SDK_INT>=26?
            new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        n.setContentTitle("TEK Torrents").setContentText("Preparando o motor BitTorrent")
            .setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true);
        startForeground(NOTIFY_ID,n.build());
        worker=Executors.newSingleThreadScheduledExecutor();
        worker.execute(()->{
            tasks.addAll(list(this));
            try{
                engine=new SessionManager();engine.start();
                for(Task t:tasks)if(!"Concluído".equals(t.status)&&
                    !"Removido".equals(t.status)&&!"Falhou".equals(t.status)&&!t.paused)load(t);
            }catch(Throwable e){
                for(Task t:tasks)if(!"Concluído".equals(t.status)){t.status="Falhou";t.error="Motor: "+e.getMessage();}
                save();
                stopIfIdle();
            }
        });
        worker.scheduleWithFixedDelay(this::tick,3,3,TimeUnit.SECONDS);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&worker!=null){
            String action=intent.getAction();
            if(ADD.equals(action)){
                String source=intent.getStringExtra("source");
                worker.execute(()->add(source));
            }else if(CONTROL.equals(action)){
                String id=intent.getStringExtra("id"),cmd=intent.getStringExtra("command");
                worker.execute(()->manage(id,cmd));
            }
        }
        return START_NOT_STICKY;
    }
    private void add(String source){
        if(source==null||source.length()>7000)return;
        boolean magnet=source.startsWith("magnet:?"),http=source.startsWith("https://"),
                local=source.startsWith("content://");
        if(!magnet&&!http&&!local)return;
        if(tasks.size()>=10){notifyForeground("Limite de 10 torrents por enquanto");return;}
        for(Task t:tasks)if(t.source.equals(source)){notifyForeground("Torrent já adicionado");return;}
        Task t=new Task();t.id=UUID.randomUUID().toString().replace("-","").substring(0,16);
        t.source=source;t.created=System.currentTimeMillis();
        String name="Novo Torrent";
        if(magnet){
            try{String n=magnetParameter(source,"dn");if(n!=null&&!n.isEmpty())name=n;}catch(Exception ignored){}
        }else if(http){
            String path=Uri.parse(source).getLastPathSegment();if(path!=null)name=path;
        }else name="Arquivo .torrent";
        t.name=name.replaceAll("[\\r\\n]"," ").substring(0,Math.min(name.length(),120));
        t.status="Preparando";tasks.add(0,t);save();load(t);
    }
    private void load(Task t){
        if(engine==null){t.status="Falhou";t.error="Motor não inicializado";save();return;}
        try{
            if(t.source.startsWith("magnet:?")){
                String hash=magnetParameter(t.source,"xt");
                if(hash!=null&&hash.toLowerCase(Locale.ROOT).startsWith("urn:btih:"))
                    t.hash=decodeHash(hash.substring(9));
                if(t.hash.length()!=40)throw new IllegalArgumentException("Magnet sem infohash v1 compatível");
                engine.download(t.source,destination(t),new torrent_flags_t());
            }else{
                File m=metadata(t.id);
                if(!m.exists()){
                    if(t.source.startsWith("content://"))copyUri(Uri.parse(t.source),m);
                    else fetchMetadata(t.source,m);
                }
                t.meta=m.getAbsolutePath();
                TorrentInfo info=new TorrentInfo(m);
                t.hash=info.infoHashV1().toHex();t.name=info.name();
                engine.download(info,destination(t));
            }
            t.status=t.paused?"Pausado":"Baixando";t.error="";save();
        }catch(Throwable e){
            t.status="Falhou";t.error=e.getMessage()==null?"Falha ao abrir torrent":e.getMessage();save();
        }
    }
    /** Magnet links use opaque URIs on Android, so parse query pairs directly. */
    private static String magnetParameter(String magnet,String name){
        if(magnet==null||!magnet.startsWith("magnet:?"))return null;
        String query=magnet.substring("magnet:?".length());
        for(String part:query.split("&")){
            int pos=part.indexOf('=');
            if(pos<1)continue;
            try{
                String key=java.net.URLDecoder.decode(part.substring(0,pos),"UTF-8");
                String value=java.net.URLDecoder.decode(part.substring(pos+1),"UTF-8");
                if(name.equals(key)&&(!"xt".equals(name)||
                    value.toLowerCase(Locale.ROOT).startsWith("urn:btih:")))return value;
            }catch(Exception ignored){}
        }
        return null;
    }
    private static String decodeHash(String hash){
        if(hash.matches("(?i)[0-9a-f]{40}"))return hash.toLowerCase(Locale.ROOT);
        if(!hash.matches("(?i)[a-z2-7]{32}"))return "";
        String alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        StringBuilder out=new StringBuilder();int buffer=0,bits=0;
        for(char ch:hash.toUpperCase(Locale.ROOT).toCharArray()){
            buffer=(buffer<<5)|alphabet.indexOf(ch);bits+=5;
            if(bits>=8){bits-=8;out.append(String.format(Locale.ROOT,"%02x",(buffer>>bits)&255));}
        }
        return out.toString();
    }
    private void copyUri(Uri uri,File file)throws Exception{
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IllegalArgumentException("Arquivo indisponível");
            copyLimited(in,file);
        }
    }
    private void fetchMetadata(String address,File file)throws Exception{
        String url=address;
        for(int redirects=0;redirects<5;redirects++){
            if(!url.startsWith("https://"))throw new IllegalArgumentException("Somente HTTPS");
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent","TEK-BROWSER/0.6.2");
            try{
                int status=c.getResponseCode();
                if(status>=300&&status<400){
                    String dest=c.getHeaderField("Location");
                    if(dest==null)throw new IllegalArgumentException("Redirecionamento inválido");
                    url=new URL(new URL(url),dest).toString();continue;
                }
                if(status!=200)throw new IllegalArgumentException("HTTP "+status);
                if(c.getContentLengthLong()>5242880)throw new IllegalArgumentException("Arquivo .torrent grande demais");
                try(InputStream stream=c.getInputStream()){copyLimited(stream,file);}
                return;
            }finally{c.disconnect();}
        }
        throw new IllegalArgumentException("Redirecionamentos demais");
    }
    private void copyLimited(InputStream in,File target)throws Exception{
        byte[] buf=new byte[8192];long total=0;
        try(FileOutputStream out=new FileOutputStream(target)){
            int read;while((read=in.read(buf))!=-1){
                total+=read;if(total>5242880)throw new IllegalArgumentException("Arquivo .torrent acima de 5 MB");
                out.write(buf,0,read);
            }
        }catch(Exception e){target.delete();throw e;}
    }
    private TorrentHandle handle(Task t){
        if(engine==null||t.hash==null||t.hash.length()!=40)return null;
        try{return engine.find(new Sha1Hash(t.hash));}catch(Throwable e){return null;}
    }
    private void manage(String id,String command){
        if(id==null||command==null)return;
        for(int i=0;i<tasks.size();i++){
            Task t=tasks.get(i);if(!id.equals(t.id))continue;
            TorrentHandle h=handle(t);
            if("pause".equals(command)){
                t.paused=true;t.status="Pausado";if(h!=null&&h.isValid())h.pause();
            }else if("resume".equals(command)){
                t.paused=false;t.status="Baixando";
                if(h!=null&&h.isValid())h.resume();
                else load(t);
            }else if("remove".equals(command)){
                if(h!=null&&h.isValid())engine.remove(h);
                tasks.remove(i);
            }
            save();
            if("pause".equals(command)){
                Notification.Builder n=Build.VERSION.SDK_INT>=26?
                    new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
                Intent open=new Intent(this,TorrentActivity.class);
                PendingIntent pi=PendingIntent.getActivity(this,0,open,
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                n.setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle(t.name).setContentText("Download pausado")
                    .setContentIntent(pi).setOnlyAlertOnce(true)
                    .addAction(android.R.drawable.ic_media_play,"Retomar",
                        notificationAction(t,"resume",t.id.hashCode()&0x7fffffff));
                ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFY_ID+1,n.build());
            }else{
                ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(NOTIFY_ID+1);
            }
            // Remove the foreground notification as soon as the last torrent is paused or removed.
            stopIfIdle();
            return;
        }
    }
    private void stopIfIdle(){
        if(stopped)return;
        for(Task t:tasks){
            if(!t.paused&&("Baixando".equals(t.status)||
                    "Preparando".equals(t.status)||"Na fila".equals(t.status)))return;
        }
        stopped=true;
        ui.post(()->{
            // The task history is retained; only the background service is stopped.
            stopForeground(STOP_FOREGROUND_REMOVE);
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            if(nm!=null)nm.cancel(NOTIFY_ID);
            stopSelf();
        });
    }
    private void tick(){
        if(stopped||engine==null)return;
        try{
            int active=0;
            for(Task t:tasks){
                if("Concluído".equals(t.status)||"Falhou".equals(t.status))continue;
                TorrentHandle h=handle(t);
                if(h==null||!h.isValid())continue;
                if(t.paused){h.pause();t.status="Pausado";continue;}
                TorrentStatus st=h.status();
                t.name=st.name().isEmpty()?t.name:st.name();
                t.total=Math.max(0,st.totalWanted());
                t.done=Math.max(0,st.totalWantedDone());
                t.rate=Math.max(0,st.downloadRate());t.peers=Math.max(0,st.numPeers());
                if(t.total>0&&t.done>=t.total){
                    t.status="Concluído";t.rate=0;
                    engine.remove(h); // stop seeding by default; retain downloaded files
                }else{t.status="Baixando";active++;}
            }
            save();
            if(active>0)notifyForeground(active+" torrent(s) em andamento");
            else stopIfIdle();
        }catch(Throwable ignored){}
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onDestroy(){
        stopped=true;
        if(worker!=null){
            worker.execute(()->{if(engine!=null){try{engine.stop();}catch(Throwable ignored){}}});
            worker.shutdown();
        }
        super.onDestroy();
    }
}
