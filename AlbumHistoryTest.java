package io.github.terry.gframe;
import java.util.*;
class AlbumHistoryTest{
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static String link(int n){return "https://photos.app.goo.gl/Album"+n;}
 public static void main(String[] args){
  // Album name from the share page, link fallback handled by caller.
  ok(Album.parseTitle("<meta property=\"og:title\" content=\"Gia đình - Google Photos\">").equals("Gia đình"));
  ok(Album.parseTitle("<meta content='Trip &amp; food | Google Photos' name='og:title'>").equals("Trip & food"));
  ok(Album.parseTitle("<title>Beach \u2013 Google Photos</title>").equals("Beach"));
  ok(Album.parseTitle("<title>Google Photos</title>").isEmpty());
  ok(Album.parseTitle("<html>no title</html>").isEmpty());
  ok(Album.parseTitle("<meta property=\"og:title\" content=\"  \"><title>Fallback - Google Photos</title>").equals("Fallback"));

  // History: most-recent first, capped at 20, deduped by link.
  ArrayList<String[]> list=new ArrayList<>();
  for(int i=0;i<25;i++)list=Album.historyRemember(list,link(i),"Album "+i);
  ok(list.size()==20);
  ok(list.get(0)[0].equals(link(24))&&list.get(19)[0].equals(link(5)));
  // Re-picking an old album moves it to the head; a known title
  // survives an empty refresh, a new title replaces it.
  list=Album.historyRemember(list,link(5),"");
  ok(list.size()==20&&list.get(0)[0].equals(link(5))&&list.get(0)[1].equals("Album 5"));
  list=Album.historyRemember(list,link(5),"Renamed");
  ok(list.get(0)[1].equals("Renamed"));
  // Invalid links never enter the history.
  ok(Album.historyRemember(list,"https://example.com/x","x").size()==20);
  ok(Album.historyRemember(list,null,"x").size()==20);

  // Delete one entry; deleting an absent link changes nothing.
  list=Album.historyRemove(list,link(5));
  ok(list.size()==19&&Album.historyIndex(list,link(5))<0);
  ok(Album.historyRemove(list,link(5)).size()==19);

  // Encode/parse round-trip; junk, duplicates and overflow in the
  // stored value are dropped on parse.
  ArrayList<String[]> back=Album.historyParse(Album.historyEncode(list));
  ok(back.size()==list.size());
  for(int i=0;i<list.size();i++)
   ok(back.get(i)[0].equals(list.get(i)[0])&&back.get(i)[1].equals(list.get(i)[1]));
  StringBuilder raw=new StringBuilder("junk\n\n"+link(1)+"\tOne\n"+link(1)+"\tDupe\n");
  for(int i=0;i<30;i++)raw.append(link(100+i)).append("\tT").append(i).append("\n");
  ArrayList<String[]> parsed=Album.historyParse(raw.toString());
  ok(parsed.size()==20&&parsed.get(0)[1].equals("One"));
  ok(Album.historyParse(null).isEmpty()&&Album.historyParse("").isEmpty());
  System.out.println("PASS: album title + history max20/dedupe/delete");
 }
}
