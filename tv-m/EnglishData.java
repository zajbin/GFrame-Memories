package io.github.terry.gframetv.m;
import android.content.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.json.*;
// English content/audio live online, not in the APK (Terry
// 2026-12-30: a TV launcher always has network, so use the
// connection; new lessons/audio ship by updating the data
// pack in the GitHub repo, no APK/OTA needed). The pack is
// english-data-v3.zip asset on release gframetv-m-v3.21,
// containing manifest.json + content.json + audio-index.tsv
// + audio/*.m4a. Downloads happen ONLY while
// GFrameTV/KidsBlock is in front: checkAsync is called from
// foreground screens and cancel() (onPause/coverStop)
// disconnects anything in flight, so nothing loads or runs
// behind another app. Downloaded files are SHA-256 verified
// against the manifest and cached in filesDir; audio is
// fetched on demand per word/sentence and cached (LRU cap).
final class EnglishData{
 static final String ZIP_URL=
  "https://github.com/zajbin/GFrame-Memories/releases/download/"
  +"gframetv-m-v3.21/english-data-v3.zip";
 static final int PACK_VERSION=3;
 static volatile int generation;
 static volatile HttpURLConnection active;
 static volatile boolean busy;
 static Map<String,String> index;
 interface Done{void run(boolean ok);}
 static File dir(Context c){File d=new File(c.getFilesDir(),"english-data");
  d.mkdirs();return d;}
 static File audioDir(Context c){File d=new File(dir(c),"audio");
  d.mkdirs();return d;}
 static void cancel(){
  generation++;
  HttpURLConnection c=active;active=null;
  if(c!=null)c.disconnect();
 }
 // Foreground-only update check, throttled to 6h unless forced
 // (first run / missing cache). Never called from a service.
 static void checkAsync(final Context ctx,final boolean force,
                        final Done done){
  final Context c=ctx.getApplicationContext();
  SharedPreferences p=c.getSharedPreferences("Main",0);
  long last=p.getLong("eng_data_checked",0);
  boolean have=new File(dir(c),"content.json").exists()
   &&new File(dir(c),"audio-index.tsv").exists()
   &&p.getInt("eng_data_version",0)==PACK_VERSION;
  if(busy||(!force&&have
     &&System.currentTimeMillis()-last<6*3600*1000L)){
   if(done!=null)done.run(have);return;}
  if(have){p.edit().putLong("eng_data_checked",
   System.currentTimeMillis()).apply();
   if(done!=null)done.run(true);return;}
  busy=true;final int gen=generation;
  new Thread(()->{
   boolean ok=false;
   File zip=new File(c.getCacheDir(),"english-data-v3.zip.tmp");
   File staging=new File(c.getFilesDir(),"english-data-staging");
   try{
    download(ZIP_URL,zip,gen);
    if(gen!=generation)throw new IOException("cancelled");
    deleteTree(staging);staging.mkdirs();
    unzip(zip,staging,gen);
    File root=packRoot(staging);
    JSONObject m=new JSONObject(new String(
     readAll(new File(root,"manifest.json")),"UTF-8"));
    if(m.optInt("version",0)!=PACK_VERSION)
     throw new IOException("pack version");
    File content=new File(root,m.optString("content","content.json"));
    File idx=new File(root,m.optString("audioIndex","audio-index.tsv"));
    if(!sha(readAll(content)).equals(m.optString("contentSha256"))
       ||!sha(readAll(idx)).equals(m.optString("audioIndexSha256")))
     throw new IOException("pack sha");
    verifyAudio(root,idx);
    if(gen!=generation)throw new IOException("cancelled");
    installPack(c,root);
    index=null;
    p.edit().putInt("eng_data_version",PACK_VERSION)
     .putLong("eng_data_checked",System.currentTimeMillis()).apply();
    KidsEnglish.loadCached(c);
    ok=true;
   }catch(Exception ignored){
    // Keep any previous cache; with none, KidsEnglish seed remains.
   }finally{
    zip.delete();deleteTree(staging);busy=false;
   }
   if(done!=null&&gen==generation)done.run(ok);
  },"english-data").start();
 }
 static void download(String url,File out,int gen)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  active=c;c.setConnectTimeout(10000);c.setReadTimeout(30000);
  c.setInstanceFollowRedirects(true);
  c.setRequestProperty("User-Agent","GFrameTVMemories/3.25");
  try{
   if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
   InputStream in=c.getInputStream();
   FileOutputStream o=new FileOutputStream(out);
   byte[] buf=new byte[16384];int n;long total=0;
   while((n=in.read(buf))>0){
    if(gen!=generation)throw new IOException("cancelled");
    total+=n;if(total>64L*1024*1024)throw new IOException("too large");
    o.write(buf,0,n);
   }
   o.close();in.close();
  }finally{if(active==c)active=null;c.disconnect();}
 }
 static void unzip(File zip,File staging,int gen)throws Exception{
  String base=staging.getCanonicalPath()+File.separator;
  ZipInputStream in=new ZipInputStream(new FileInputStream(zip));
  ZipEntry e;int count=0;long total=0;byte[] buf=new byte[16384];
  while((e=in.getNextEntry())!=null){
   if(gen!=generation)throw new IOException("cancelled");
   if(++count>2000)throw new IOException("too many entries");
   File out=new File(staging,e.getName());
   if(!out.getCanonicalPath().startsWith(base))
    throw new IOException("zip path");
   if(e.isDirectory()){out.mkdirs();continue;}
   out.getParentFile().mkdirs();
   FileOutputStream o=new FileOutputStream(out);int n;
   while((n=in.read(buf))>0){
    if(gen!=generation)throw new IOException("cancelled");
    total+=n;if(total>128L*1024*1024)throw new IOException("too large");
    o.write(buf,0,n);
   }
   o.close();in.closeEntry();
  }
  in.close();
 }
 static File packRoot(File staging)throws Exception{
  if(new File(staging,"manifest.json").exists())return staging;
  File[] fs=staging.listFiles();
  if(fs!=null)for(File f:fs)
   if(f.isDirectory()&&new File(f,"manifest.json").exists())return f;
  throw new IOException("manifest missing");
 }
 static byte[] readAll(File f)throws Exception{
  if(f.length()>8*1024*1024)throw new IOException("too large");
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  FileInputStream in=new FileInputStream(f);
  byte[] buf=new byte[8192];int n;
  while((n=in.read(buf))>0)out.write(buf,0,n);
  in.close();return out.toByteArray();
 }
 static void verifyAudio(File root,File idx)throws Exception{
  BufferedReader r=new BufferedReader(new InputStreamReader(
   new FileInputStream(idx),"UTF-8"));String line;int count=0;
  while((line=r.readLine())!=null){
   int tab=line.indexOf('\t');if(tab<=0)continue;
   File a=new File(new File(root,"audio"),line.substring(0,tab));
   if(!a.exists()||a.length()==0)throw new IOException("audio missing");
   count++;
  }
  r.close();if(count==0)throw new IOException("audio empty");
 }
 static void installPack(Context c,File root)throws Exception{
  File target=dir(c),backup=new File(c.getFilesDir(),"english-data-old");
  deleteTree(backup);
  boolean had=target.exists();
  if(had&&!target.renameTo(backup))throw new IOException("backup");
  if(!root.renameTo(target)){
   if(had)backup.renameTo(target);
   throw new IOException("install");
  }
  deleteTree(backup);
 }
 static void deleteTree(File f){
  if(f==null||!f.exists())return;
  File[] fs=f.listFiles();if(fs!=null)for(File x:fs)deleteTree(x);
  f.delete();
 }
 static String sha(byte[] data)throws Exception{
  byte[] h=MessageDigest.getInstance("SHA-256").digest(data);
  StringBuilder b=new StringBuilder();
  for(byte x:h)b.append(String.format("%02x",x));
  return b.toString();
 }
 static Map<String,String> audioIndex(Context c){
  if(index!=null)return index;
  Map<String,String> m=new HashMap<>();
  try{
   BufferedReader r=new BufferedReader(new InputStreamReader(
    new FileInputStream(new File(dir(c),"audio-index.tsv")),"UTF-8"));
   String line;
   while((line=r.readLine())!=null){
    int tab=line.indexOf('\t');
    if(tab>0)m.put(line.substring(tab+1),line.substring(0,tab));
   }
   r.close();
  }catch(Exception ignored){}
  index=m;return m;
 }
 // Cached audio file for text, downloading it first if needed.
 // Callback runs on the download thread; caller posts to UI.
 // Returns via Done-like file callback; null = unavailable.
 interface FileDone{void run(File f);}
 static void audioAsync(final Context ctx,final String text,
                        final FileDone done){
  final Context c=ctx.getApplicationContext();
  String file=audioIndex(c).get(text);
  if(file==null){
   // No index yet (first run): fetch the pack, then retry once.
   waitPack(c,()->{
    index=null;String f2=audioIndex(c).get(text);
    if(f2==null)done.run(null);else fetchAudio(c,f2,done);});
   return;
  }
  fetchAudio(c,file,done);
 }
 static void fetchAudio(final Context c,final String file,
                        final FileDone done){
  final File out=new File(audioDir(c),file);
  if(out.exists()&&out.length()>0){
   out.setLastModified(System.currentTimeMillis());done.run(out);return;}
  // Audio ships inside the verified zip; if absent, fetch pack once.
  waitPack(c,()->{
   File f=new File(audioDir(c),file);
   done.run(f.exists()&&f.length()>0?f:null);});
 }
 static void waitPack(final Context c,final Runnable next){
  if(!busy){checkAsync(c,true,ok->next.run());return;}
  final int gen=generation;
  new Thread(()->{
   while(busy&&gen==generation){
    try{Thread.sleep(200);}catch(Exception e){return;}}
   if(gen==generation)next.run();
  },"english-wait").start();
 }
 // Keep at most ~64MB of cached audio (oldest first out).
 static void trimCache(Context c){
  File[] fs=audioDir(c).listFiles();if(fs==null)return;
  long total=0;for(File f:fs)total+=f.length();
  if(total<=64L*1024*1024)return;
  Arrays.sort(fs,(a,b)->Long.compare(a.lastModified(),b.lastModified()));
  for(File f:fs){
   if(total<=64L*1024*1024)break;
   total-=f.length();f.delete();
  }
 }
}
