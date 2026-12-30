package io.github.terry.gframe;
import android.content.*;
import java.util.*;
// Album link history (draft): most-recent first, max 10, stored as
// "url<TAB>title" lines in its own prefs file so Fetch.clear() wiping
// the gallery prefs (album switch / Clear photos) never erases it.
// Title may be empty until the album page is read; display falls back
// to the link code. Deleting an entry never stops the current album.
final class History {
 static final int MAX=10;
 private History(){}
 static List<String[]> parse(String raw){
  List<String[]> out=new ArrayList<>();
  if(raw==null)return out;
  for(String line:raw.split("\n")){
   if(line.trim().isEmpty())continue;
   String[] parts=line.split("\t",2);
   String url=parts[0].trim();
   if(!Album.valid(url)||titleFor(out,url)!=null)continue;
   out.add(new String[]{url,parts.length>1?parts[1].trim():""});
   if(out.size()>=MAX)break;
  }
  return out;
 }
 static String serialize(List<String[]> list){
  StringBuilder b=new StringBuilder();
  for(String[] e:list){
   if(b.length()>0)b.append("\n");
   b.append(e[0]).append("\t")
    .append(e[1].replace("\t"," ").replace("\n"," ").trim());
  }
  return b.toString();
 }
 // Record/refresh an album at the head. A known title is kept when
 // the new one is empty (e.g. QR re-pairing before the page is read).
 static List<String[]> remember(List<String[]> list,String url,String title){
  List<String[]> out=new ArrayList<>(list);
  if(url==null||!Album.valid(url))return out;
  String keep=title==null?"":title.trim();
  for(int i=out.size()-1;i>=0;i--)
   if(out.get(i)[0].equals(url)){
    if(keep.isEmpty())keep=out.get(i)[1];
    out.remove(i);
   }
  out.add(0,new String[]{url,keep});
  while(out.size()>MAX)out.remove(out.size()-1);
  return out;
 }
 static List<String[]> remove(List<String[]> list,String url){
  List<String[]> out=new ArrayList<>();
  for(String[] e:list)if(!e[0].equals(url))out.add(e);
  return out;
 }
 // Fill in a learned title in place, without moving or resurrecting
 // an entry the user deleted. Returns null when nothing changed.
 static List<String[]> retitle(List<String[]> list,String url,String title){
  if(title==null||title.trim().isEmpty())return null;
  for(int i=0;i<list.size();i++)
   if(list.get(i)[0].equals(url)){
    if(list.get(i)[1].equals(title.trim()))return null;
    List<String[]> out=new ArrayList<>(list);
    out.set(i,new String[]{url,title.trim()});
    return out;
   }
  return null;
 }
 static String titleFor(List<String[]> list,String url){
  if(url==null)return null;
  for(String[] e:list)if(e[0].equals(url))return e[1];
  return null;
 }
 // Display name: album title when known, else the link's code part
 // (the full URL is too long for the watch face list).
 static String display(String[] entry){
  if(!entry[1].isEmpty())return entry[1];
  String url=entry[0];
  int cut=url.lastIndexOf('/');
  String code=cut>=0?url.substring(cut+1):url;
  int end=code.length();
  for(char c:new char[]{'?','#','&'}){int i=code.indexOf(c);if(i>=0)end=Math.min(end,i);}
  code=code.substring(0,end);
  return code.isEmpty()?url:code;
 }
 private static SharedPreferences prefs(Context c){
  return c.getSharedPreferences("album_history",0);
 }
 static synchronized List<String[]> load(Context c){
  return parse(prefs(c).getString("entries",""));
 }
 private static synchronized void save(Context c,List<String[]> list){
  prefs(c).edit().putString("entries",serialize(list)).apply();
 }
 // One-time upgrade seed: an album set before history existed gets
 // its entry (and later its learned title) without a manual re-entry.
 // The flag keeps a later delete of that entry deleted.
 static synchronized void seed(Context c,String url){
  if(prefs(c).getBoolean("seeded",false))return;
  prefs(c).edit().putBoolean("seeded",true).apply();
  if(Album.valid(url==null?"":url)&&load(c).isEmpty())remember(c,url,"");
 }
 static synchronized void remember(Context c,String url,String title){
  save(c,remember(load(c),url,title));
 }
 static synchronized void retitle(Context c,String url,String title){
  List<String[]> next=retitle(load(c),url,title);
  if(next!=null)save(c,next);
 }
 static synchronized void forget(Context c,String url){
  save(c,remove(load(c),url));
 }
 static synchronized String titleFor(Context c,String url){
  String t=titleFor(load(c),url);
  return t==null?"":t;
 }
}
