package com.gattek.tekbrowser;

import android.content.Context;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Inspector only: parses CRX/XPI/ZIP/manifest.json, never installs or executes extension code. */
public final class ExtensionInspector {
    private static int le(byte[] b,int i){
        return (b[i]&255)|((b[i+1]&255)<<8)|((b[i+2]&255)<<16)|((b[i+3]&255)<<24);
    }
    private static void skipFully(InputStream in,long n)throws IOException{
        while(n>0){
            long s=in.skip(n);
            if(s<=0){if(in.read()<0)throw new IOException("Pacote incompleto");s=1;}
            n-=s;
        }
    }
    private static byte[] readBounded(InputStream in,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] bytes=new byte[4096];
        int len,total=0;
        while((len=in.read(bytes))!=-1){
            total+=len;if(total>limit)throw new IOException("Manifesto excede o limite de "+limit+" bytes");
            out.write(bytes,0,len);
        }
        return out.toByteArray();
    }
    public static String inspect(Context context,Uri uri)throws Exception{
        String name="Arquivo selecionado";
        try(Cursor cursor=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
        }catch(Exception ignored){}
        if(name==null)name="Extensão";
        boolean json=name.toLowerCase(java.util.Locale.ROOT).endsWith(".json");
        try(InputStream raw=context.getContentResolver().openInputStream(uri)){
            if(raw==null)throw new IOException("Não foi possível abrir este arquivo");
            if(json)return describe(name,new JSONObject(new String(readBounded(raw,65536),StandardCharsets.UTF_8)));
            BufferedInputStream in=new BufferedInputStream(raw);
            in.mark(16);
            byte[] header=new byte[16];int len=0;
            while(len<16){
                int n=in.read(header,len,16-len);
                if(n<0)break;len+=n;
            }
            in.reset();
            boolean crx=len>=16&&header[0]=='C'&&header[1]=='r'&&header[2]=='2'&&header[3]=='4';
            if(crx){
                int ver=le(header,4);
                long skip;
                if(ver==2)skip=16L+(le(header,8)&0xffffffffL)+(le(header,12)&0xffffffffL);
                else if(ver==3)skip=12L+(le(header,8)&0xffffffffL);
                else throw new IOException("Versão CRX não reconhecida: "+ver);
                if(skip<12||skip>8*1024*1024)throw new IOException("Cabeçalho CRX inválido");
                skipFully(in,skip);
            }
            try(ZipInputStream zip=new ZipInputStream(in)){
                ZipEntry entry;int count=0;
                while((entry=zip.getNextEntry())!=null){
                    if(++count>1000)throw new IOException("Pacote com entradas demais");
                    String path=entry.getName();
                    if(path.equals("manifest.json")||path.endsWith("/manifest.json")){
                        byte[] data=readBounded(zip,65536);
                        return describe(name,new JSONObject(new String(data,StandardCharsets.UTF_8)));
                    }
                    zip.closeEntry();
                }
            }
        }
        throw new IOException("manifest.json não encontrado. Selecione um pacote CRX, XPI, ZIP ou manifesto JSON.");
    }
    private static String describe(String filename,JSONObject manifest){
        String name=manifest.optString("name","Nome não informado");
        String version=manifest.optString("version","?");
        String description=manifest.optString("description","");
        int versionManifest=manifest.optInt("manifest_version",0);
        if(!manifest.has("manifest_version"))throw new IllegalArgumentException("O JSON não parece ser o manifesto de uma extensão");
        StringBuilder message=new StringBuilder();
        message.append("Arquivo: ").append(filename);
        message.append("\nNome: ").append(name);
        message.append("\nVersão: ").append(version);
        message.append("\nManifest V").append(versionManifest);
        if(!description.isEmpty())message.append("\nDescrição: ").append(description);
        JSONArray permissions=manifest.optJSONArray("permissions");
        JSONArray hosts=manifest.optJSONArray("host_permissions");
        if(permissions!=null)message.append("\nPermissões: ").append(permissions.toString());
        if(hosts!=null)message.append("\nSites: ").append(hosts.toString());
        message.append("\n\n✓ Pacote reconhecido para inspeção.");
        message.append("\n⚠ A extensão NÃO foi instalada ou executada.");
        message.append("\nO Android System WebView não implementa as APIs de extensões Chrome/Firefox.");
        return message.toString();
    }
}
