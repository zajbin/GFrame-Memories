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
 int status=c.getResponseCode();
 if(status==200 && (photo||url.getPath().startsWith("/share/")))return c;
 if(status<300||status>=400)throw new IOException();
 url=new URL(url,c.getHeaderField("Location"));
 }catch(IOException e){c.disconnect();throw e;}
 c.disconnect();
 }
 throw new IOException();
 }
 static List<String> parse(String html){return parse(html,new HashMap<>());}
 static String date(long stamp,int offset){
 if(Math.abs((long)offset)>50400000L)return "";
 java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("dd/MM/yyyy",Locale.US);
 f.setTimeZone(new SimpleTimeZone(offset,"Photo"));
 return f.format(new Date(stamp));
 }
 static List<String> parse(String html,Map<String,String> dates){
 html=html.replace("\\/","/");

 Matcher m=Pattern.compile("\\[\"([a-zA-Z0-9_-]+)\",\\[\"(https://lh[0-9]+[.]googleusercontent[.]com/[a-zA-Z0-9_/-]+)\",[0-9]+,[0-9]+").matcher(html.replace("\\/","/"));
 Map<String,String> photos=new LinkedHashMap<>();
 while(m.find()){
 photos.put(m.group(1),m.group(2));
 int depth=1;boolean quoted=false;
 for(int i=m.end();i<Math.min(html.length(),m.end()+4096);i++){
 char c=html.charAt(i);
 if(quoted&&c=='\\'){i++;continue;}
 if(c=='"')quoted=!quoted;
 if(quoted)continue;
 if(c=='[')depth++;
 if(c==']'&&--depth==0){
 String tail=html.substring(i+1,Math.min(i+256,html.length()));
 Matcher t=Pattern.compile("^,(-?[0-9]{1,13}),(?:null|\"[^\"]*\"),(-?[0-9]{1,8}|null),").matcher(tail);
 if(t.find()){
 long ts=Long.parseLong(t.group(1));
 int offset=t.group(2).equals("null")?TimeZone.getDefault().getOffset(ts):Integer.parseInt(t.group(2));
 dates.put(m.group(2),date(ts,offset));
 }
 break;
 }
 }
 }
 return new ArrayList<>(new LinkedHashSet<>(photos.values()));
 }
 static String body(HttpURLConnection c)throws IOException{
 try(Reader r=new InputStreamReader(c.getInputStream(),"UTF-8")){
 StringBuilder b=new StringBuilder();char[] buf=new char[8192];int n;
 while((n=r.read(buf))!=-1){b.append(buf,0,n);if(b.length()>12000000)throw new IOException();}
 return b.toString();
 }finally{c.disconnect();}
 }
 static class Item{
 final String id,url,day;
 Item(String id,String url,String day){this.id=id;this.url=url;this.day=day;}
 }
 final ArrayList<Item> all=new ArrayList<>(),bag=new ArrayList<>();
 final Set<String> keys=new HashSet<>();
 final Random rng=new Random();
 String album,key,token;
 int total;
 final Set<String> excluded=new HashSet<>();
 synchronized void exclude(Set<String> played){
 excluded.addAll(played);
 for(int i=bag.size()-1;i>=0;i--)if(excluded.contains(bag.get(i).id))bag.remove(i);
 }
 synchronized String status(){
 return Integer.toString(all.size())+(total>0?" / "+total:"");
 }
 synchronized Item pick(String last){
 if(bag.isEmpty()&&token!=null&&!token.isEmpty())return null;
 if(bag.isEmpty())bag.addAll(all);
 int n=bag.size(),i=rng.nextInt(n);
 if(n>1&&bag.get(i).url.equals(last))i=(i+1+rng.nextInt(n-1))%n;
 Collections.swap(bag,i,n-1);return bag.remove(n-1);
 }
 void first(String html)throws IOException{
 try{
 int pos=html.indexOf("key: 'ds:1'");
 if(pos<0)throw new IOException();
 int start=html.indexOf("data:",pos);
 JSONArray page=(JSONArray)new JSONTokener(html.substring(start+5)).nextValue();
 JSONArray info=page.getJSONArray(3);
 album=info.getString(0);key=info.optString(19,"");total=info.optInt(21);
 accept(page);
 }catch(Exception e){
 if(!all.isEmpty())return;
 Map<String,String> dates=new HashMap<>();
 for(String url:parse(html,dates))all.add(new Item(url,url,dates.containsKey(url)?dates.get(url):""));
 if(all.isEmpty())throw new IOException(e);
 }
 }
 void accept(JSONArray page)throws JSONException,IOException{
 JSONArray rows=page.getJSONArray(1);
 List<Item> items=new ArrayList<>();
 for(int i=0;i<rows.length();i++){
 JSONArray row=rows.optJSONArray(i);if(row==null||row.optJSONArray(1)==null)continue;
 String url=row.getJSONArray(1).optString(0,"");
 if(!url.matches("https://lh[0-9]+[.]googleusercontent[.]com/[a-zA-Z0-9_/-]+"))continue;
 long ts=row.optLong(2);
 String day=row.isNull(2)?"":date(ts,row.optInt(4,TimeZone.getDefault().getOffset(ts)));
 items.add(new Item(row.getString(0),url,day));
 }
 String next=page.isNull(2)?null:page.optString(2,"");
 if(next!=null&&next.equals(token))throw new IOException();
 synchronized(this){
 for(Item item:items)if(keys.add(item.id)){all.add(item);if(!excluded.contains(item.id))bag.add(item);}
 if(all.isEmpty())throw new IOException();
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
 static void shuffle(List<String> a,String last){
 Collections.shuffle(a);if(a.size()>1&&a.get(0).equals(last))Collections.swap(a,0,1);
 }
}
