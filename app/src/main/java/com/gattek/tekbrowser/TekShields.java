package com.gattek.tekbrowser;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TEK Shields: offline domains, weekly EasyList/EasyPrivacy hostname subsets,
 * cautious cosmetic hiding. Advanced ABP rules are NOT fully implemented.
 */
public final class TekShields {
    private static final String[] ADS={
        "doubleclick.net","googlesyndication.com","googleadservices.com",
        "adnxs.com","adsrvr.org","criteo.com","criteo.net","rubiconproject.com",
        "openx.net","pubmatic.com","smartadserver.com","taboola.com","outbrain.com",
        "media.net","adsafeprotected.com","casalemedia.com","sharethrough.com",
        "amazon-adsystem.com","yieldmo.com","bidswitch.net","contextweb.com",
        "indexww.com","advertising.com","adform.net","adcolony.com",
        "unityads.unity3d.com","moatads.com","quantserve.com","lijit.com",
        "revcontent.com","mgid.com","zedo.com","inmobi.com",
        "applovin.com","smaato.net","appnexus.com","sovrn.com"
    };
    private static final String[] TRACKERS={
        "google-analytics.com","analytics.google.com","googletagmanager.com",
        "hotjar.com","scorecardresearch.com","segment.io","segment.com",
        "mixpanel.com","amplitude.com","fullstory.com","mouseflow.com",
        "newrelic.com","chartbeat.com","branch.io","adjust.com",
        "appsflyer.com","matomo.cloud","clarity.ms","facebook.net",
        "connect.facebook.net","pixel.facebook.com","bat.bing.com",
        "clicktale.net","demdex.net","krxd.net","bluekai.com",
        "lotame.com","pendo.io","tealiumiq.com","optimizely.com"
    };
    private static final String[] URLS={
        "https://easylist.to/easylist/easylist.txt",
        "https://easylist.to/easylist/easyprivacy.txt"
    };
    private static final String[] CACHE={"tek_easylist_hosts.txt","tek_easyprivacy_hosts.txt"};
    private static final int MAX_BYTES=5*1024*1024;
    private static final long WEEK=7L*24*60*60*1000;
    private final Context app;
    private final SharedPreferences prefs;
    private final ConcurrentHashMap<WebView,String> pages=new ConcurrentHashMap<>();
    private final ConcurrentHashMap<WebView,AtomicInteger> counters=new ConcurrentHashMap<>();
    private final AtomicBoolean updating=new AtomicBoolean(false);
    private volatile Set<String> downloadedAds=Collections.emptySet();
    private volatile Set<String> downloadedTrackers=Collections.emptySet();
    private volatile Set<String> userDomains=Collections.emptySet();

    public TekShields(Context context){
        app=context.getApplicationContext();
        prefs=app.getSharedPreferences("tek_shields",Context.MODE_PRIVATE);
        userDomains=readCustom();
        refreshInternal(false);
    }
    public boolean enabled(){return prefs.getBoolean("enabled",true);}
    public boolean ads(){return prefs.getBoolean("ads",true);}
    public boolean trackers(){return prefs.getBoolean("trackers",true);}
    public String mode(){return prefs.getString("mode","equilibrado");}
    public void setMode(String value){
        if("basico".equals(value)||"equilibrado".equals(value)||"rigoroso".equals(value))
            prefs.edit().putString("mode",value).apply();
    }
    public void toggle(String what){prefs.edit().putBoolean(what,!prefs.getBoolean(what,true)).apply();}
    public void opened(WebView web,String url){
        if(web==null)return;
        pages.put(web,host(url));
        counters.put(web,new AtomicInteger());
    }
    public void forget(WebView web){pages.remove(web);counters.remove(web);}
    public int count(WebView web){AtomicInteger n=counters.get(web);return n==null?0:n.get();}
    public String hostFor(WebView web){return web==null?"":pages.getOrDefault(web,"");}
    public int rulesLoaded(){return downloadedAds.size()+downloadedTrackers.size();}
    public boolean updating(){return updating.get();}
    public boolean excepted(String domain){
        return domain!=null&&!domain.isEmpty()&&prefs.getBoolean("except_"+domain,false);
    }
    public void setException(String domain,boolean exception){
        if(domain!=null&&!domain.isEmpty())prefs.edit().putBoolean("except_"+domain,exception).apply();
    }
    private static String host(String url){
        try{
            String h=android.net.Uri.parse(url).getHost();
            return h==null?"":h.toLowerCase(Locale.ROOT);
        }catch(Exception e){return "";}
    }
    private static boolean validHost(String h){
        if(h==null||h.length()<4||h.length()>253||h.startsWith(".")||h.endsWith(".")
                ||!h.contains(".")||h.contains(".."))return false;
        for(int i=0;i<h.length();i++){
            char c=h.charAt(i);
            if(!((c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='.'||c=='-'))return false;
        }
        return true;
    }
    private static boolean has(Set<String> domains,String host){
        if(domains.isEmpty())return false;
        while(true){
            if(domains.contains(host))return true;
            int pos=host.indexOf('.');
            if(pos<0)return false;
            host=host.substring(pos+1);
        }
    }
    private static boolean has(String[] domains,String host){
        for(String d:domains)if(host.equals(d)||host.endsWith("."+d))return true;
        return false;
    }
    private Set<String> readCustom(){
        Set<String> out=new HashSet<>();
        for(String d:prefs.getString("custom_domains","").split(","))
            if(validHost(d))out.add(d);
        return Collections.unmodifiableSet(out);
    }
    public boolean addCustomDomain(String text){
        String domain=text==null?"":text.trim().toLowerCase(Locale.ROOT);
        if(!validHost(domain))return false;
        Set<String> out=new HashSet<>(userDomains);out.add(domain);
        userDomains=Collections.unmodifiableSet(out);
        prefs.edit().putString("custom_domains",String.join(",",out)).apply();
        return true;
    }
    public void clearCustomDomains(){
        userDomains=Collections.emptySet();prefs.edit().remove("custom_domains").apply();
    }
    public WebResourceResponse filter(WebView web,WebResourceRequest request){
        if(web==null||!enabled()||request.isForMainFrame())return null;
        String scheme=request.getUrl().getScheme();
        if(!"http".equalsIgnoreCase(scheme)&&!"https".equalsIgnoreCase(scheme))return null;
        String hostname=request.getUrl().getHost();
        if(hostname==null)return null;
        hostname=hostname.toLowerCase(Locale.ROOT);
        String top=pages.getOrDefault(web,"");
        if(excepted(top))return null;
        // Never intercept resources served by the page's own origin.
        // This avoids self-blocking on ad-tech domains and reduces site breakage.
        if(!top.isEmpty()&&(hostname.equals(top)||top.endsWith("."+hostname)))return null;
        boolean block=(ads()&&has(ADS,hostname))||(trackers()&&has(TRACKERS,hostname));
        if(!block&&!"basico".equals(mode()))
            block=(ads()&&has(downloadedAds,hostname))||(trackers()&&has(downloadedTrackers,hostname))
                ||has(userDomains,hostname);
        if(!block&&"rigoroso".equals(mode())&&!top.isEmpty()
                &&!hostname.equals(top)&&!hostname.endsWith("."+top)&&!top.endsWith("."+hostname)){
            String path=request.getUrl().getPath();
            if(path!=null)block=path.toLowerCase(Locale.ROOT)
                .matches(".*/(ads?|advertising|banners?|popups?)/.*");
        }
        if(!block)return null;
        counters.computeIfAbsent(web,w->new AtomicInteger()).incrementAndGet();
        return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
    }
    public void cosmetic(WebView web,String url){
        if(web==null||!enabled()||"basico".equals(mode())||excepted(host(url)))return;
        if(url==null||!(url.startsWith("https://")||url.startsWith("http://")))return;
        String js="(function(){if(document.getElementById('tek-shields-css'))return;"
            +"var e=document.createElement('style');e.id='tek-shields-css';"
            +"e.textContent='.adsbygoogle,.advertisement,[id^=\"google_ads_\"],"
            +"[id^=\"div-gpt-ad\"],[data-ad-slot],.ad-banner"
            +"{display:none!important;}';"
            +"(document.head||document.documentElement).appendChild(e);})();";
        web.evaluateJavascript(js,null);
    }
    public void refresh(){refreshInternal(true);}
    private void refreshInternal(boolean force){
        if(!updating.compareAndSet(false,true))return;
        Thread t=new Thread(()->{
            try{
                downloadedAds=load(CACHE[0]);downloadedTrackers=load(CACHE[1]);
                if(!force&&System.currentTimeMillis()-prefs.getLong("lists_updated",0)<WEEK)return;
                boolean success=false;
                for(int i=0;i<2;i++){
                    try{
                        Set<String> list=download(URLS[i]);
                        if(!list.isEmpty()){
                            save(CACHE[i],list);
                            if(i==0)downloadedAds=list;else downloadedTrackers=list;
                            success=true;
                        }
                    }catch(Exception ignored){}
                }
                if(success)prefs.edit().putLong("lists_updated",System.currentTimeMillis()).apply();
            }finally{updating.set(false);}
        },"TEK Shields filter update");
        t.setDaemon(true);t.start();
    }
    private Set<String> load(String name){
        File f=app.getFileStreamPath(name);
        if(!f.exists()||f.length()>MAX_BYTES)return Collections.emptySet();
        Set<String> out=new HashSet<>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(
                new FileInputStream(f),StandardCharsets.UTF_8))){
            String line;
            while((line=r.readLine())!=null&&out.size()<100000)if(validHost(line))out.add(line);
        }catch(Exception ignored){}
        return Collections.unmodifiableSet(out);
    }
    private void save(String name,Set<String> domains)throws IOException{
        File f=app.getFileStreamPath(name);
        File tmp=app.getFileStreamPath(name+".tmp");
        try(BufferedWriter w=new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(tmp),StandardCharsets.UTF_8))){
            for(String h:domains){w.write(h);w.newLine();}
        }
        if(f.exists()&&!f.delete())throw new IOException("Cache locked");
        if(!tmp.renameTo(f))throw new IOException("Cache rename failed");
    }
    private static Set<String> download(String address)throws Exception{
        String link=address;
        for(int redirects=0;redirects<4;redirects++){
            if(!link.startsWith("https://"))throw new IOException("Filter must use HTTPS");
            HttpURLConnection con=(HttpURLConnection)new URL(link).openConnection();
            con.setConnectTimeout(12000);con.setReadTimeout(15000);
            con.setInstanceFollowRedirects(false);
            try{
                int status=con.getResponseCode();
                if(status>=300&&status<400){
                    String redirect=con.getHeaderField("Location");
                    if(redirect==null)throw new IOException("Redirect missing");
                    link=new URL(new URL(link),redirect).toString();continue;
                }
                if(status!=200)throw new IOException("HTTP "+status);
                Set<String> out=new HashSet<>();
                try(InputStream stream=con.getInputStream();
                    BufferedReader rd=new BufferedReader(new InputStreamReader(
                        new LimitedInputStream(stream,MAX_BYTES),StandardCharsets.UTF_8))){
                    String rule;
                    while((rule=rd.readLine())!=null&&out.size()<100000){
                        // Supported ABP host rules: ||domain^ and ||domain^$third-party.
                        // Skip exception, path, and other scoped rules rather than misapply them.
                        if(!rule.startsWith("||"))continue;
                        int suffix=rule.endsWith("^")?1:rule.endsWith("^$third-party")?13:0;
                        if(suffix==0)continue;
                        String host=rule.substring(2,rule.length()-suffix).toLowerCase(Locale.ROOT);
                        if(validHost(host))out.add(host);
                    }
                }
                return Collections.unmodifiableSet(out);
            }finally{con.disconnect();}
        }
        return Collections.emptySet();
    }
    private static final class LimitedInputStream extends FilterInputStream{
        private int remaining;
        LimitedInputStream(InputStream source,int max){super(source);remaining=max;}
        @Override public int read()throws IOException{
            if(remaining<=0)throw new IOException("Filter too big");
            int n=super.read();if(n>=0)remaining--;return n;
        }
        @Override public int read(byte[] b,int off,int count)throws IOException{
            if(remaining<=0)throw new IOException("Filter too big");
            int n=super.read(b,off,Math.min(count,remaining));if(n>0)remaining-=n;return n;
        }
    }
}
