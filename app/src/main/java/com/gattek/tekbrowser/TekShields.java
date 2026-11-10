package com.gattek.tekbrowser;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import java.io.ByteArrayInputStream;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Locale;

/** Local, domain-based subresource blocking. Not Brave's full filter engine. */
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
    private final SharedPreferences preferences;
    private final ConcurrentHashMap<WebView,String> contexts=new ConcurrentHashMap<>();
    private final ConcurrentHashMap<WebView,AtomicInteger> counters=new ConcurrentHashMap<>();
    public TekShields(Context ctx){preferences=ctx.getSharedPreferences("tek_shields",Context.MODE_PRIVATE);}
    public boolean enabled(){return preferences.getBoolean("enabled",true);}
    public boolean ads(){return preferences.getBoolean("ads",true);}
    public boolean trackers(){return preferences.getBoolean("trackers",true);}
    public void toggle(String what){
        boolean current=preferences.getBoolean(what,true);
        preferences.edit().putBoolean(what,!current).apply();
    }
    public void opened(WebView w,String url){
        String host=host(url);
        contexts.put(w,host);
        counters.put(w,new AtomicInteger());
    }
    public void forget(WebView w){contexts.remove(w);counters.remove(w);}
    public int count(WebView w){
        AtomicInteger n=counters.get(w);
        return n==null?0:n.get();
    }
    public String hostFor(WebView w){return contexts.getOrDefault(w,"");}
    private static String host(String url){
        try{
            String h=android.net.Uri.parse(url).getHost();
            return h==null?"":h.toLowerCase(Locale.ROOT);
        }catch(Exception e){return "";}
    }
    public boolean excepted(String host){
        return host!=null&&!host.isEmpty()&&preferences.getBoolean("except_"+host,false);
    }
    public void setException(String host,boolean except){
        if(host!=null&&!host.isEmpty())preferences.edit().putBoolean("except_"+host,except).apply();
    }
    private boolean matches(String host,String[] domains){
        if(host==null)return false;
        for(String domain:domains){
            if(host.equals(domain)||host.endsWith("."+domain))return true;
        }
        return false;
    }
    public WebResourceResponse filter(WebView web,WebResourceRequest req){
        if(!enabled()||req.isForMainFrame())return null;
        String reqHost=req.getUrl().getHost();
        if(reqHost==null)return null;
        reqHost=reqHost.toLowerCase(Locale.ROOT);
        String top=contexts.getOrDefault(web,"");
        if(excepted(top))return null;
        boolean block=(ads()&&matches(reqHost,ADS))||(trackers()&&matches(reqHost,TRACKERS));
        if(!block)return null;
        counters.computeIfAbsent(web,w->new AtomicInteger()).incrementAndGet();
        return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
    }
}
