package io.github.terry.gframe;
import java.nio.file.*;
import java.util.concurrent.*;
import java.io.*;
class MixedTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Album a=new Album();
  for(int i=0;i<5;i++)a.all.add(new Album.Item("p"+i,"p"+i,""));
  a.all.add(new Album.Item("v","v","",true,640,360));
  a.playback(1);
  Semaphore permits=new Semaphore(0);
  CountDownLatch downloading=new CountDownLatch(1);
  ClipCache c=new ClipCache(Files.createTempDirectory("mix").toFile(),640,360,(item,q,file,last)->{
   downloading.countDown();
   try{permits.acquire();}catch(InterruptedException e){throw new InterruptedIOException();}
   Files.write(file.toPath(),new byte[]{1,2});return 0;
  });
  try{
   c.use(a);check(downloading.await(3,TimeUnit.SECONDS));
   String last="";
   for(int count:new int[]{13,10,10}){
    if(count==10)permits.release();
    for(int i=0;i<count;i++){
     check(c.mixedReady()==null);
     Album.Item photo=a.pick(last);
     check(!photo.video&&!photo.url.equals(last));last=photo.url;
     c.sequence.shown(null);
    }
    if(count==13){check(c.mixedReady()==null);permits.release();}
    for(int j=0;j<200&&c.count()==0;j++)Thread.sleep(20);
    Disk.Shot s=c.mixedReady();check(s!=null&&s.item.video);
    c.sequence.shown(s);s.clip.delete();check(!c.sequence.videoDue());
   }
  }finally{c.close();}
  System.out.println("PASS: parallel loading, late clip after 13 photos, then 10 and 10, single ready clip");
 }
}
