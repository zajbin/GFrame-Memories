package io.github.terry.gframe;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class ShuffleTest{
 static void add(Album a,int from,int to){
  synchronized(a){for(int i=from;i<to;i++)a.all.add(new Album.Item("v"+i,"url"+i,"",true,1280,720));}
 }
 public static void main(String[] args)throws Exception{
  Album album=new Album();album.select(2);add(album,0,30);
  File root=Files.createTempDirectory("shuffle").toFile();
  List<String> trace=Collections.synchronizedList(new ArrayList<>());
  ClipCache c=new ClipCache(root,1280,720,(item,q,f,last)->{
   trace.add(item.id);Files.write(f.toPath(),new byte[]{1});return 0;
  });
  try{
   c.use(album);ClipCacheTest.full(c);add(album,30,300);
   for(int i=0;i<12;i++){
    Disk.Shot shot=c.nextReady();if(shot==null)throw new AssertionError();
    c.sequence.shown(shot);shot.clip.delete();ClipCacheTest.full(c);
   }
   int later=0;for(String s:trace)if(Integer.parseInt(s.substring(1))>=30)later++;
   System.out.println(trace+" later pages: "+later+"/12");
   if(args.length>0&&(later==0||new HashSet<>(trace).size()!=15))throw new AssertionError();
  }finally{c.close();}
 }
}
