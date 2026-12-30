package io.github.terry.gframe;
import java.util.*;
import java.util.regex.*;
import java.net.*;
import java.io.*;
import org.json.*;
public class Album {
 static boolean valid(String s){
 return s.matches("https://(photos[.]app[.]goo[.]gl/|photos[.]google[.]com/share/|goo[.]gl/photos/)[A-Za-z0-9_-]+[/?#&%a-zA-Z0-9._=+-]*");
 }
 static HttpURLConnection open(String s,boolean photo)throws IOException{
 return open(s,photo,false);
 }
 static HttpURLConnection open(String s,boolean photo,boolean header)throws IOException{
 URL url=new URL(s);
 for(int i=0;i<6;i++){
 String host=url.getHost();
 if(!url.getProtocol().equals("https")||url.getUserInfo()!=null||url.getPort()!=-1||
 !(photo?host.matches("lh[0-9]+[.]googleusercontent[.]com"):Arrays.asList("photos.app.goo.gl","goo.gl","photos.google.com").contains(host)))throw new IOException();
 HttpURLConnection c=(HttpURLConnection)url.openConnection();
 c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-store, no-cache");
 c.setConnectTimeout(9000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);
 c.setRequestProperty("User-Agent","Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36");
 try{
 if(header){
 c.setRequestProperty("Range","bytes=0-65535");
 c.setRequestProperty("Accept-Encoding","identity");
 c.setReadTimeout(6500);
 }
 int status=c.getResponseCode();
 if(header&&status==206)return c;
 if(status==200 && (photo||url.getPath().startsWith("/share/")))return c;
 if(status<300||status>=400)throw new IOException();
 String location=c.getHeaderField("Location");if(location==null||location.trim().isEmpty())throw new IOException();url=new URL(url,location);
 }catch(IOException e){c.disconnect();throw e;}
 c.disconnect();
 }
 throw new IOException();
 }
 private static final ThreadLocal<java.text.SimpleDateFormat> clock=new ThreadLocal<>();
 static String date(long stamp,int offset){
 if(Math.abs((long)offset)>50400000L)return "";
 java.text.SimpleDateFormat f=clock.get();
 if(f==null){
  f=new java.text.SimpleDateFormat("HH:mm - dd/MM/yyyy",Locale.US);
  f.setTimeZone(new SimpleTimeZone(offset,"Photo"));clock.set(f);
 }else if(f.getTimeZone().getRawOffset()!=offset)f.setTimeZone(new SimpleTimeZone(offset,"Photo"));
 return f.format(new Date(stamp));
 }
 static String body(HttpURLConnection c)throws IOException{
 try(Reader r=new InputStreamReader(c.getInputStream(),"UTF-8")){
 StringBuilder b=new StringBuilder();char[] buf=new char[8192];int n;
 while((n=r.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();b.append(buf,0,n);if(b.length()>12000000)throw new IOException();}
 return b.toString();
 }finally{c.disconnect();}
 }
 static class Item{
 final String id,url,day;
 final boolean video;final int width,height;
 Item(String id,String url,String day){this(id,url,day,false);}
 Item(String id,String url,String day,boolean video){this(id,url,day,video,0,0);}
 Item(String id,String url,String day,boolean video,int w,int h){width=w;height=h;this.id=id;this.url=url;this.day=day;this.video=video;}
 }
 final ArrayList<Item> all=new ArrayList<>(),bag=new ArrayList<>();
 final Set<String> keys=new HashSet<>(),urls=new HashSet<>(),played=new HashSet<>(),cursors=new HashSet<>();
 final Map<String,Integer> fetchErrors=new HashMap<>();
 final Random rng=new Random();
 String album,key;
 String title="";
 volatile String token;
 int total;
 int mode;
 boolean separateVideos;
 synchronized void playback(int choice){separateVideos=choice==1;select(choice);}
 boolean accepts(Item item){if(separateVideos&&mode==1)return !item.video;return mode==1||item.video==(mode==2);}
 synchronized void select(int choice){
  mode=choice;bag.clear();
  for(Item item:all)if(accepts(item)&&!played.contains(item.id))bag.add(item);
 }
 private static final Pattern PHOTO=Pattern.compile("https://lh[0-9]+[.]googleusercontent[.]com/[a-zA-Z0-9_/-]+");
 private static final Pattern DS=Pattern.compile("(?:['\"]?key['\"]?)\\s*:\\s*(['\"])ds:1\\1");
 private static final Pattern DATA=Pattern.compile("(?:['\"]?data['\"]?)\\s*:\\s*(?=\\[)");
 boolean hasMore(){return token!=null&&!token.isEmpty();}
 // Only the current shuffle round is inherited, not all historical plays.
 synchronized void inheritCycle(Album old){
  synchronized(old){played.addAll(old.played);fetchErrors.putAll(old.fetchErrors);}
  fetchErrors.keySet().retainAll(keys);
  played.retainAll(keys);
  int keep=0;
  for(int i=0;i<bag.size();i++)if(!played.contains(bag.get(i).id))bag.set(keep++,bag.get(i));
  bag.subList(keep,bag.size()).clear();
 }
 synchronized boolean hasPhoto(){for(Item i:all)if(!i.video)return true;return false;}
 synchronized ArrayList<Item> videos(){
  ArrayList<Item> result=new ArrayList<>();
  for(Item it:all)if(it.video)result.add(it);
  return result;
 }
 synchronized String status(){
 return Integer.toString(all.size())+(total>0?" / "+total:"");
 }
 synchronized Item pick(String last){
  if(bag.isEmpty()){
   if(hasMore()||all.isEmpty())return null;
   played.clear();fetchErrors.clear();for(Item it:all)if(accepts(it))bag.add(it);
   if(bag.isEmpty())return null;
  }
  int n=bag.size(),i=rng.nextInt(n);
  if(n>1&&bag.get(i).url.equals(last))i=(i+1+rng.nextInt(n-1))%n;
  Collections.swap(bag,i,n-1);Item item=bag.remove(n-1);played.add(item.id);return item;
 }
 // Retry transient image failures twice; a permanently broken image must not block a round.
 synchronized void retry(Item item){
  if(!played.contains(item.id))return;
  Integer previous=fetchErrors.get(item.id);int attempts=previous==null?1:previous+1;
  if(attempts<3){fetchErrors.put(item.id,attempts);played.remove(item.id);bag.add(item);}
  else fetchErrors.remove(item.id);
 }
 synchronized void fetched(Item item){fetchErrors.remove(item.id);}
 // Album display name from the share page (og:title / <title>),
 // e.g. "Gia đình - Google Photos" -> "Gia đình". Empty when the
 // page carries no usable name; callers fall back to the link.
 static String parseTitle(String html){
  String t="";
  Matcher m=Pattern.compile("<meta[^>]+(?:property|name)=[\"']og:title[\"'][^>]+content=[\"']([^\"']*)[\"']",Pattern.CASE_INSENSITIVE).matcher(html);
  if(m.find())t=m.group(1);
  if(t.trim().isEmpty()){
   m=Pattern.compile("<meta[^>]+content=[\"']([^\"']*)[\"'][^>]+(?:property|name)=[\"']og:title[\"']",Pattern.CASE_INSENSITIVE).matcher(html);
   if(m.find())t=m.group(1);
  }
  if(t.trim().isEmpty()){
   m=Pattern.compile("<title[^>]*>([^<]*)</title>",Pattern.CASE_INSENSITIVE).matcher(html);
   if(m.find())t=m.group(1);
  }
  t=t.replace("&quot;","\"").replace("&#39;","'").replace("&apos;","'")
     .replace("&lt;","<").replace("&gt;",">").replace("&amp;","&").trim();
  for(String suf:new String[]{" - Google Photos"," \u2013 Google Photos"," | Google Photos"})
   if(t.endsWith(suf))t=t.substring(0,t.length()-suf.length()).trim();
  if(t.equalsIgnoreCase("Google Photos"))t="";
  if(t.length()>120)t=t.substring(0,120).trim();
  return t;
 }
 // Album link history: most-recent first, at most 20 entries of
 // {url,title} (title may be empty until the album page is read).
 // Stored in prefs as "url<TAB>title" lines. Pure helpers so the
 // cap/dedupe/delete rules are unit-testable without Android.
 static final int HISTORY_MAX=20;
 static ArrayList<String[]> historyParse(String raw){
  ArrayList<String[]> out=new ArrayList<>();
  if(raw==null)return out;
  for(String line:raw.split("\n")){
   if(line.trim().isEmpty())continue;
   String[] parts=line.split("\t",2);
   String url=parts[0].trim();
   if(valid(url)&&historyIndex(out,url)<0&&out.size()<HISTORY_MAX)
    out.add(new String[]{url,parts.length>1?parts[1].trim():""});
  }
  return out;
 }
 static String historyEncode(List<String[]> list){
  StringBuilder b=new StringBuilder();
  for(String[] e:list){
   if(b.length()>0)b.append("\n");
   b.append(e[0]).append("\t")
    .append(e[1].replace("\t"," ").replace("\n"," ").trim());
  }
  return b.toString();
 }
 static int historyIndex(List<String[]> list,String url){
  for(int i=0;i<list.size();i++)if(list.get(i)[0].equals(url))return i;
  return -1;
 }
 // Record/refresh an album at the head of the history. A known
 // title is kept when the new one is empty.
 static ArrayList<String[]> historyRemember(List<String[]> list,String url,String title){
  ArrayList<String[]> out=new ArrayList<>(list);
  if(url==null||!valid(url))return out;
  String keep=title==null?"":title.trim();
  int old=historyIndex(out,url);
  if(old>=0){if(keep.isEmpty())keep=out.get(old)[1];out.remove(old);}
  out.add(0,new String[]{url,keep});
  while(out.size()>HISTORY_MAX)out.remove(out.size()-1);
  return out;
 }
 static ArrayList<String[]> historyRemove(List<String[]> list,String url){
  ArrayList<String[]> out=new ArrayList<>();
  for(String[] e:list)if(!e[0].equals(url))out.add(e);
  return out;
 }
 void first(String html)throws IOException{
  title=parseTitle(html);
  // Parse structured data even if the callback's quoting/spacing changes.
  // Never accept a URL-only HTML scrape as a complete album: it has no cursor.
  Matcher ds=DS.matcher(html);
  if(ds.find()){
   Matcher data=DATA.matcher(html);data.region(ds.end(),html.length());
   int end=html.indexOf("AF_initDataCallback",ds.end());
   if(data.find()&&(end<0||data.start()<end)){
    try{firstPage(html,data.end(),false);return;}catch(Exception e){throw new IOException("Invalid album page",e);}
   }
   throw new IOException("Missing album data");
  }
  // Fallback: locate an album-shaped data array without relying on ds:1.
  Matcher data=DATA.matcher(html);
  while(data.find()){
   try{firstPage(html,data.end(),true);return;}catch(Exception ignored){}
  }
  throw new IOException("Album pagination metadata unavailable");
 }
 private void firstPage(String html,int start,boolean fallback)throws JSONException,IOException{
  Object value=new JSONTokener(html.substring(start)).nextValue();
  if(!(value instanceof JSONArray))throw new IOException("Missing page array");
  JSONArray page=(JSONArray)value,info=page.getJSONArray(3);
  Object identity=info.get(0);
  if(!(identity instanceof String))throw new IOException("Missing album identity");
  String a=(String)identity,k=info.optString(19,"");int count=info.optInt(21);
  // Preserve the standard callback's optional share key. For an unknown callback,
  // require a recognizable album metadata layout before accepting it.
  if(a.isEmpty()||count<0||(fallback&&(info.length()<=21||k.isEmpty())))throw new IOException("Missing album identity");
  album=a;key=k;total=count;
  accept(page);
 }
 void accept(JSONArray page)throws JSONException,IOException{
  JSONArray rows=page.getJSONArray(1);
  if(page.length()<=2)throw new IOException("Missing continuation field");
  Object cursor=page.get(2);
  if(cursor!=JSONObject.NULL&&!(cursor instanceof String))throw new IOException("Invalid continuation field");
  String next=cursor==JSONObject.NULL?null:(String)cursor;
  if(next!=null&&next.isEmpty())next=null;
  List<Item> items=new ArrayList<>();
  for(int i=0;i<rows.length();i++){
   JSONArray row=rows.optJSONArray(i);if(row==null||row.optJSONArray(1)==null)continue;
   String url=row.getJSONArray(1).optString(0,"");
   if(!PHOTO.matcher(url).matches())continue;
   String id=row.getString(0);if(id.isEmpty())continue;
   long ts=row.optLong(2);
   String day=row.isNull(2)?"":date(ts,row.optInt(4,TimeZone.getDefault().getOffset(ts)));
   boolean video=false;
   for(int j=9;j<row.length();j++){
    JSONObject fields=row.optJSONObject(j);
    if(fields!=null&&fields.optJSONArray("76647426")!=null){video=true;break;}
   }
   JSONArray media=row.getJSONArray(1);
   items.add(new Item(id,url,day,video,media.optInt(1),media.optInt(2)));
  }
  synchronized(this){
   if(next!=null&&cursors.contains(next))throw new IOException("Repeated continuation token");
   Set<String> newKeys=new HashSet<>(),newUrls=new HashSet<>();
   List<Item> added=new ArrayList<>();
   for(Item item:items)if(!keys.contains(item.id)&&newKeys.add(item.id)){
    if(!urls.contains(item.url)&&newUrls.add(item.url))added.add(item);
   }
   if(all.isEmpty()&&added.isEmpty())throw new IOException("No playable photos");
   if(next==null&&total>0&&keys.size()+newKeys.size()<total)throw new IOException("Album ended before reported total");
   // Commit a page only after validation, so a failed page can be retried.
   keys.addAll(newKeys);urls.addAll(newUrls);
   for(Item item:added){all.add(item);if(accepts(item)&&!played.contains(item.id))bag.add(item);}
   if(next!=null)cursors.add(next);
   token=next;
  }
 }
 void response(String raw)throws IOException{
 try{
 JSONArray outer=(JSONArray)new JSONTokener(raw.substring(raw.indexOf("[["))).nextValue();
 for(int i=0;i<outer.length();i++){
 JSONArray r=outer.getJSONArray(i);
 if("snAcKc".equals(r.optString(1))){accept(new JSONArray(r.getString(2)));return;}
 }
 throw new IOException();
 }catch(Exception e){throw new IOException(e);}
 }
 void more()throws IOException{
 if(!hasMore())return;
 JSONArray args=new JSONArray().put(album).put(token).put(JSONObject.NULL).put(key);
 JSONArray call=new JSONArray().put("snAcKc").put(args.toString()).put(JSONObject.NULL).put("generic");
 String req=new JSONArray().put(new JSONArray().put(call)).toString();
 HttpURLConnection c=(HttpURLConnection)new URL("https://photos.google.com/_/PhotosUi/data/batchexecute?rpcids=snAcKc").openConnection();
 c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
 c.setRequestMethod("POST");c.setDoOutput(true);
 c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
 try{
 try(OutputStream out=c.getOutputStream()){out.write(("f.req="+URLEncoder.encode(req,"UTF-8")).getBytes("UTF-8"));}
 response(body(c));
 }finally{c.disconnect();}
 }
 static Album read(String url)throws IOException{
 Album a=new Album();a.first(body(open(url,false)));return a;
 }
}
