package io.github.terry.gframe;
import java.util.*;
class HistoryTest {
 static String url(int n){return "https://photos.app.goo.gl/Code"+n;}
 public static void main(String[] args){
  // Remember: most-recent first, capped at 10, oldest dropped.
  List<String[]> list=new ArrayList<>();
  for(int i=0;i<12;i++)list=History.remember(list,url(i),"Album "+i);
  assert list.size()==History.MAX&&History.MAX==10;
  assert list.get(0)[0].equals(url(11))&&list.get(9)[0].equals(url(2));
  // Re-remembering moves to head without duplicating; a known
  // title survives an empty one, a new title replaces it.
  list=History.remember(list,url(5),"");
  assert list.size()==10&&list.get(0)[0].equals(url(5))&&list.get(0)[1].equals("Album 5");
  list=History.remember(list,url(5),"Renamed");
  assert list.get(0)[1].equals("Renamed");
  // Invalid links never enter the history.
  assert History.remember(list,"https://example.com/x","x").size()==10;
  assert History.remember(list,null,"x").size()==10;
  // Retitle fills a learned name in place; it neither moves the
  // entry nor resurrects a deleted one.
  List<String[]> named=History.retitle(list,url(3),"Gia đình");
  assert named!=null;
  boolean found=false;
  for(int i=0;i<named.size();i++)
   if(named.get(i)[0].equals(url(3))){found=true;assert named.get(i)[1].equals("Gia đình");}
  assert found;
  assert History.retitle(named,url(3),"Gia đình")==null;
  assert History.retitle(named,url(99),"Ghost")==null;
  assert History.retitle(named,url(3),"")==null;
  // Long-press delete removes only that entry.
  List<String[]> after=History.remove(named,url(5));
  assert after.size()==9&&History.titleFor(after,url(5))==null;
  assert History.titleFor(after,url(3)).equals("Gia đình");
  // Serialize/parse round-trip; tabs/newlines in titles are
  // sanitized, invalid and duplicate lines are dropped, cap holds.
  String raw=History.serialize(History.remember(after,url(7),"A\tB\nC"));
  List<String[]> back=History.parse(raw);
  assert back.get(0)[0].equals(url(7))&&back.get(0)[1].equals("A B C");
  StringBuilder many=new StringBuilder("junk\nhttps://example.com/x\tNo\n");
  for(int i=0;i<15;i++)many.append(url(i)).append("\tT").append(i).append("\n");
  many.append(url(0)).append("\tDupe\n");
  List<String[]> capped=History.parse(many.toString());
  assert capped.size()==10&&capped.get(0)[1].equals("T0");
  assert History.parse("").isEmpty()&&History.parse(null).isEmpty();
  // Display: title when known, else a generic name, never the ID.
  assert History.display(new String[]{url(1),"Gia đình"}).equals("Gia đình");
  assert History.display(new String[]{url(1),""}).equals("Album Google Photos");
  assert History.display(new String[]{"https://photos.google.com/share/AbC?key=xyz",""}).equals("Album Google Photos");
  // Album name parsing from the share page.
  assert Album.parseTitle("<meta property=\"og:title\" content=\"Gia đình - Google Photos\">").equals("Gia đình");
  assert Album.parseTitle("<meta content='Trip &amp; Food' property='og:title'>").equals("Trip & Food");
  assert Album.parseTitle("<title>Beach | Google Photos</title>").equals("Beach");
  assert Album.parseTitle("<title>Google Photos</title>").isEmpty();
  assert Album.parseTitle("<html>no name</html>").isEmpty();
  System.out.println("PASS history max10, dedupe, retitle, delete, round-trip, display, album title");
 }
}
