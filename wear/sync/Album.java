package io.github.terry.gframe;
import java.util.*;
import java.util.regex.*;
import java.net.*;
import java.io.*;
import org.json.*;
public class Album {
static final ThreadLocal<android.net.Network> network=new ThreadLocal<>();
 static boolean valid(String s){
 return s.matches("https://(photos[.]app[.]goo[.]gl/|photos[.]google[.]com/share/|goo[.]gl/photos/)[A-Za-z0-9_-]+[/?#&%a-zA-Z0-9._=+-]*");
 }
 static HttpURLConnection open(String s,boolean photo)throws IOException{
 URL url=new URL(s);
 for(int i=0;i<6;i++){
 String host=url.getHost();
 if(!url.getProtocol().equals("https")||url.getUserInfo()!=null||url.getPort()!=-1||
 !(photo?host.matches("lh[0-9]+[.]googleusercontent[.]com"):Arrays.asList("photos.app.goo.gl","goo.gl","photos.google.com").contains(host)))throw new IOException();
 HttpURLConnection c=(HttpURLConnection)network.get().openConnection(url);
 c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-store, no-cache");
 c.setConnectTimeout(9000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);
 c.setRequestProperty("User-Agent","Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36");
 try{
 int status=c.getResponseCode();
 if(status==200 && (photo||url.getPath().startsWith("/share/")))return c;
 if(status<300||status>=400)throw new IOException();
 url=new URL(url,c.getHeaderField("Location"));
 }catch(IOException e){c.disconnect();throw e;}
 c.disconnect();
 }
 throw new IOException();
 }
 private final java.text.SimpleDateFormat formatter=new java.text.SimpleDateFormat("dd/MM/yyyy",Locale.US);
 String date(long stamp,int offset){
 if(Math.abs((long)offset)>50400000L)return "";
 if(formatter.getTimeZone().getRawOffset()!=offset||!formatter.getTimeZone().getID().equals("Photo"))formatter.setTimeZone(new SimpleTimeZone(offset,"Photo"));
 return formatter.format(new Date(stamp));
 }
 static String body(HttpURLConnection c)throws IOException{
 try(Reader r=new InputStreamReader(c.getInputStream(),"UTF-8")){
 StringBuilder b=new StringBuilder();char[] buf=new char[8192];int n;
 while((n=r.read(buf))!=-1){b.append(buf,0,n);if(b.length()>5000000)throw new IOException();}
 return b.toString();
 }finally{c.disconnect();}
 }
 static class Item{
 final String id,url,day;
 Item(String id,String url,String day){this.id=id;this.url=url;this.day=day;}
 }
 final ArrayList<Item> all=new ArrayList<>(),bag=new ArrayList<>();
 final Set<String> keys=new HashSet<>(),urls=new HashSet<>(),cursors=new HashSet<>();
 final Random rng=new Random();
 String album,key;
 String title="";
 volatile String token;
 private static final Pattern PHOTO=Pattern.compile("https://lh[0-9]+[.]googleusercontent[.]com/[a-zA-Z0-9_/-]+");
 private static final Pattern DS=Pattern.compile("(?:['\"]?key['\"]?)\\s*:\\s*(['\"])ds:1\\1");
 private static final Pattern DATA=Pattern.compile("(?:['\"]?data['\"]?)\\s*:\\s*(?=\\[)");
 boolean hasMore(){return token!=null&&!token.isEmpty();}
 // Album display name from the share page (og:title / <title>),
 // e.g. "Gia đình - Google Photos" -> "Gia đình". Empty when the
 // page carries no usable name; callers fall back to the link code.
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
  album=a;key=k;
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
   String day=ts<=0?"":date(ts,row.optInt(4,TimeZone.getDefault().getOffset(ts)));
   items.add(new Item(id,url,day));
  }
  synchronized(this){
   if(next!=null&&cursors.contains(next))throw new IOException("Repeated continuation token");
   Set<String> newKeys=new HashSet<>(),newUrls=new HashSet<>();
   List<Item> added=new ArrayList<>();
   for(Item item:items)if(!keys.contains(item.id)&&newKeys.add(item.id)){
    if(!urls.contains(item.url)&&newUrls.add(item.url))added.add(item);
   }
   if(all.isEmpty()&&added.isEmpty())throw new IOException("No playable photos");
   // Commit a page only after validation, so a failed page can be retried.
   keys.addAll(newKeys);urls.addAll(newUrls);
   for(Item item:added){all.add(item);bag.add(item);}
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
 HttpURLConnection c=(HttpURLConnection)network.get().openConnection(new URL("https://photos.google.com/_/PhotosUi/data/batchexecute?rpcids=snAcKc"));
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
