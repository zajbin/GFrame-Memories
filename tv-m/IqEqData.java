package io.github.terry.gframetv.m;
import android.content.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
// IQ/EQ online pack (Terry 2026-12-31): questions live in
// iqeq-data/questions.json in the GitHub repo and update
// without an APK, like the English pack. Only verified
// open/free sources may be added to that pack, each row
// carrying source+license; see iqeq-data/LICENSES.md.
// No verified Vietnamese IQ/EQ API with an open licence was
// found, so upstream items are curated into the pack rather
// than scraped live. Foreground-only download, 6h throttle,
// cache in filesDir; any failure keeps cache, then the
// built-in 68-question fallback in KidsQuiz.
final class IqEqData{
 static final String URL=
  "https://raw.githubusercontent.com/zajbin/GFrame-Memories"
  +"/main/iqeq-data/questions.json";
 static volatile int generation;
 static volatile HttpURLConnection active;
 static volatile boolean busy;
 static volatile List<String[]> iqRows=new ArrayList<>();
 static volatile List<String[]> eqRows=new ArrayList<>();
 static File cache(Context c){
  return new File(c.getFilesDir(),"iqeq-questions.json");}
 static void cancel(){
  generation++;
  HttpURLConnection c=active;active=null;
  if(c!=null)c.disconnect();
 }
 static List<String[]> rows(String subj){
  return subj.equals("IQ")?iqRows:eqRows;}
 static void checkAsync(final Context ctx){
  final Context c=ctx.getApplicationContext();
  loadCached(c);
  SharedPreferences p=c.getSharedPreferences("Main",0);
  long last=p.getLong("iqeq_checked",0);
  if(busy||System.currentTimeMillis()-last<6*3600*1000L)return;
  busy=true;final int gen=generation;
  new Thread(()->{
   try{
    String body=download(gen);
    List<String[]> iq=new ArrayList<>(),eq=new ArrayList<>();
    parse(body,iq,eq);
    if(gen!=generation)throw new IOException("cancelled");
    File tmp=new File(c.getCacheDir(),"iqeq-questions.tmp");
    FileOutputStream o=new FileOutputStream(tmp);
    o.write(body.getBytes("UTF-8"));o.close();
    if(!tmp.renameTo(cache(c))){tmp.delete();
     throw new IOException("cache");}
    iqRows=iq;eqRows=eq;
    p.edit().putLong("iqeq_checked",
     System.currentTimeMillis()).apply();
   }catch(Exception ignored){
    // Keep previous cache / built-in fallback.
   }finally{busy=false;}
  },"iqeq-data").start();
 }
 static void loadCached(Context c){
  if(!iqRows.isEmpty()||!eqRows.isEmpty())return;
  try{
   File f=cache(c);if(!f.exists())return;
   List<String[]> iq=new ArrayList<>(),eq=new ArrayList<>();
   parse(new String(readAll(f),"UTF-8"),iq,eq);
   iqRows=iq;eqRows=eq;
  }catch(Exception ignored){}
 }
 static String download(int gen)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(URL).openConnection();
  active=c;c.setConnectTimeout(10000);c.setReadTimeout(20000);
  c.setRequestProperty("User-Agent","GFrameTVMemories");
  try{
   if(c.getResponseCode()!=200)
    throw new IOException("HTTP "+c.getResponseCode());
   InputStream in=c.getInputStream();
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   byte[] buf=new byte[8192];int n;
   while((n=in.read(buf))>0){
    if(gen!=generation)throw new IOException("cancelled");
    if(out.size()+n>2*1024*1024)throw new IOException("too large");
    out.write(buf,0,n);
   }
   in.close();
   return new String(out.toByteArray(),"UTF-8");
  }finally{if(active==c)active=null;c.disconnect();}
 }
 static byte[] readAll(File f)throws Exception{
  if(f.length()>2*1024*1024)throw new IOException("too large");
  FileInputStream in=new FileInputStream(f);
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  byte[] buf=new byte[8192];int n;
  while((n=in.read(buf))>0)out.write(buf,0,n);
  in.close();return out.toByteArray();
 }
 // Strict validation: schema v1, IQ/EQ only, age 4-18,
 // 3-5 distinct wrong options (4-5 feed yellow/red
 // 5/6-answer variants), concept+source+license
 // required on every row so unattributed items never enter.
 static void parse(String body,List<String[]> iq,
                   List<String[]> eq)throws Exception{
  JSONObject root=new JSONObject(body);
  if(root.optInt("version",0)!=1)throw new IOException("version");
  JSONArray qs=root.getJSONArray("questions");
  if(qs.length()>2000)throw new IOException("too many");
  Set<String> seen=new HashSet<>();
  for(int i=0;i<qs.length();i++){
   JSONObject q=qs.getJSONObject(i);
   String subj=q.getString("subject");
   if(!subj.equals("IQ")&&!subj.equals("EQ"))
    throw new IOException("subject");
   int age=q.getInt("age");
   String text=q.getString("question").trim();
   String ok=q.getString("correct").trim();
   String concept=q.getString("concept").trim();
   String why=q.optString("why","").trim();
   if(age<4||age>18||text.isEmpty()||text.length()>300
      ||ok.isEmpty()||concept.isEmpty()
      ||q.getString("source").trim().isEmpty()
      ||q.getString("license").trim().isEmpty()
      ||!seen.add(concept))
    throw new IOException("row");
   JSONArray w=q.getJSONArray("wrong");
   if(w.length()<3||w.length()>5)throw new IOException("wrong");
   String[] row=new String[10];
   java.util.Arrays.fill(row,"");
   row[0]=String.valueOf(age);row[1]=text;row[2]=ok;
   Set<String> opts=new HashSet<>();opts.add(ok.toLowerCase());
   for(int j=0;j<w.length();j++){
    row[j<3?3+j:8+(j-3)]=w.getString(j).trim();
    String opt=row[j<3?3+j:8+(j-3)];
    if(opt.isEmpty()||opt.length()>160
       ||!opts.add(opt.toLowerCase()))
     throw new IOException("option");
   }
   row[6]=concept;row[7]=why;
   (subj.equals("IQ")?iq:eq).add(row);
  }
 }
}
