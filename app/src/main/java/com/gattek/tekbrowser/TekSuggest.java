package com.gattek.tekbrowser;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Optional, privacy-controlled online suggestions. No cookies or identifiers sent. */
public final class TekSuggest {
    private TekSuggest(){}
    public static void fetch(String query,Consumer<JSONArray> callback){
        new Thread(()->{
            JSONArray words=new JSONArray();
            HttpURLConnection c=null;
            try{
                String endpoint="https://suggestqueries.google.com/complete/search?client=firefox&q="+
                    URLEncoder.encode(query,"UTF-8");
                c=(HttpURLConnection)new URL(endpoint).openConnection();
                c.setConnectTimeout(4500);c.setReadTimeout(4500);
                c.setRequestProperty("Accept","application/json");
                c.setRequestProperty("User-Agent","TEK-BROWSER/0.5");
                try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] b=new byte[4096];int n;
                    while((n=in.read(b))!=-1&&out.size()<65536)out.write(b,0,n);
                    JSONArray response=new JSONArray(out.toString("UTF-8"));
                    JSONArray suggestions=response.optJSONArray(1);
                    if(suggestions!=null)for(int i=0;i<Math.min(7,suggestions.length());i++)
                        words.put(suggestions.optString(i));
                }
            }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
            final JSONArray result=words;
            new Handler(Looper.getMainLooper()).post(()->callback.accept(result));
        },"TEK Suggest").start();
    }
}
