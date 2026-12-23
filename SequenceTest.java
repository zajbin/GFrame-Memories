package io.github.terry.gframe;
import java.util.*;
import java.io.*;
import java.nio.file.*;
class SequenceTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Random rng=new Random(91);
  for(int seconds=1;seconds<=720;seconds++){
   long duration=seconds*Sequence.SECOND;
   Sequence.Part p=Sequence.plan(duration,rng);
   int count=0;long end=0;
   for(;p!=null;p=p.next){
    check(p.from>=end&&p.to<=duration&&p.to>p.from);
    if(seconds>60)check(p.to-p.from==30000000L);
    if(seconds<=60)check(p.from==end);
    end=p.to;count++;
   }
   check(seconds<=40?count==1:seconds<=60?count==2:count>=2&&count<=6);
   if(seconds<=60)check(end==duration);
  }
  for(boolean mixed:new boolean[]{false,true}){
   Album a=new Album();a.select(mixed?1:2);
   a.all.add(new Album.Item("pic","pic","",false));
   for(int i=0;i<12;i++)a.all.add(new Album.Item("v"+i,"v"+i,"",true,1280+i,720));
   File dir=Files.createTempDirectory("schedule").toFile();
   ClipCache c=new ClipCache(dir,1280,720,(item,q,f,last)->{Files.write(f.toPath(),new byte[]{1});return 0;});
   try{
    c.use(a);
    ClipCacheTest.full(c);
    Disk.Shot first=c.nextReady();
    first.continuation=Sequence.plan(90000000L,rng).next;
    c.sequence.shown(first);first.clip.delete();
    for(int i=0;i<5;i++){
     ClipCacheTest.full(c);
     if(mixed){c.sequence.shown(null);Thread.sleep(320);}
     else{
      Disk.Shot s=c.nextReady();check(s!=null&&!s.item.id.equals(first.item.id));
      c.sequence.shown(s);s.clip.delete();
     }
    }
    ClipCacheTest.full(c);
    Disk.Shot next=c.nextReady();check(next.item.id.equals(first.item.id));next.clip.delete();
   }finally{c.close();}
  }
  System.out.println("PASS: 720 durations, no overlapping segments, turn 1 to 7 with photos or videos, capacity 3");
 }
}
