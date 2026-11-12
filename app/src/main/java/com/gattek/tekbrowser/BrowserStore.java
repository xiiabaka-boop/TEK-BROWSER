package com.gattek.tekbrowser;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.content.ContentValues;
import java.util.ArrayList;

public final class BrowserStore extends SQLiteOpenHelper {
    public static final class Item {
        public final long id;
        public final String title, url, folder;
        public final long time;
        Item(long id, String title, String url, String folder, long time) {
            this.id=id; this.title=title; this.url=url; this.folder=folder; this.time=time;
        }
    }
    public BrowserStore(Context c) { super(c, "tek_browser.db", null, 1); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, url TEXT NOT NULL, visited INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX history_time ON history(visited DESC)");
        db.execSQL("CREATE TABLE bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, url TEXT NOT NULL UNIQUE, folder TEXT NOT NULL DEFAULT '', saved INTEGER NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) {}
    public void visit(String title, String url) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) return;
        ContentValues v=new ContentValues();
        v.put("title",title==null||title.trim().isEmpty()?url:title);
        v.put("url",url);v.put("visited",System.currentTimeMillis());
        SQLiteDatabase db=getWritableDatabase();
        // WebView can report the same navigation at start, URL update and finish.
        // Update the newest visit rather than creating three identical rows.
        long now=System.currentTimeMillis();
        try(Cursor recent=db.rawQuery("SELECT id,url,visited FROM history ORDER BY id DESC LIMIT 1",null)){
            if(recent.moveToFirst()&&url.equals(recent.getString(1))
                    &&now-recent.getLong(2)>=0&&now-recent.getLong(2)<15000){
                db.update("history",v,"id=?",new String[]{String.valueOf(recent.getLong(0))});
                return;
            }
        }
        db.insert("history",null,v);
        db.execSQL("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY id DESC LIMIT 1500)");
    }
    public ArrayList<Item> history(String query) { return list("history", query); }
    public ArrayList<Item> bookmarks(String query) { return list("bookmarks", query); }
    private ArrayList<Item> list(String table,String query) {
        ArrayList<Item> items=new ArrayList<>();
        boolean bookmark="bookmarks".equals(table);
        String q=query==null?"":query.trim();
        String selection=q.isEmpty()?null:bookmark?"title LIKE ? OR url LIKE ? OR folder LIKE ?":"title LIKE ? OR url LIKE ?";
        String[] args=null;
        if(!q.isEmpty()) {
            String like="%"+q.replace("%","\\%").replace("_","\\_")+"%";
            args=bookmark?new String[]{like,like,like}:new String[]{like,like};
        }
        try(Cursor c=getReadableDatabase().query(table,
                bookmark?new String[]{"id","title","url","folder","saved"}:new String[]{"id","title","url","visited"},
                selection,args,null,null,bookmark?"folder COLLATE NOCASE, title COLLATE NOCASE":"visited DESC","1500")) {
            while(c.moveToNext()) items.add(new Item(c.getLong(0),c.getString(1),c.getString(2),
                    bookmark?c.getString(3):"",c.getLong(bookmark?4:3)));
        }
        return items;
    }
    public boolean isBookmarked(String url) {
        if(url==null)return false;
        try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM bookmarks WHERE url=? LIMIT 1",new String[]{url})){return c.moveToFirst();}
    }
    public void bookmark(String title,String url,String folder) {
        if(url==null||!(url.startsWith("https://")||url.startsWith("http://")))return;
        ContentValues v=new ContentValues();
        v.put("title",title==null||title.trim().isEmpty()?url:title);
        v.put("url",url);v.put("folder",folder==null?"":folder.trim());
        v.put("saved",System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("bookmarks",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    public void removeBookmark(long id){getWritableDatabase().delete("bookmarks","id=?",new String[]{String.valueOf(id)});}
    public void removeHistory(long id){getWritableDatabase().delete("history","id=?",new String[]{String.valueOf(id)});}
    public void clearHistory(){getWritableDatabase().delete("history",null,null);}
    public ArrayList<Item> historyBetween(long start,long end){
        ArrayList<Item> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().query("history",
            new String[]{"id","title","url","visited"},"visited >= ? AND visited < ?",
            new String[]{String.valueOf(start),String.valueOf(end)},null,null,"visited DESC","500")){
            while(c.moveToNext())out.add(new Item(c.getLong(0),c.getString(1),c.getString(2),"",c.getLong(3)));
        }
        return out;
    }
    public void clearHistoryBetween(long start,long end){
        getWritableDatabase().delete("history","visited >= ? AND visited < ?",
            new String[]{String.valueOf(start),String.valueOf(end)});
    }
}
