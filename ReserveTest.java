package io.github.terry.gframe;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
class ReserveTest {
 public static void main(String[] args)throws Exception{
  ClipCacheTest.ok(ClipCache.lightweight(59999999,8000000)&&!ClipCache.lightweight(60000000,1)&&!ClipCache.lightweight(1000,9000000));
  Album album=new Album();
  for(int i=5;i>0;i--)album.all.add(new Album.Item("v"+i,"","",true,1920+i,1080));
  File root=Files.createTempDirectory("reserve").toFile();
  CountDownLatch stalled=new CountDownLatch(1),resume=new CountDownLatch(1),fourth=new CountDownLatch(1);
  AtomicInteger n=new AtomicInteger();
  ClipCache c=new ClipCache(root,1920,1080,(item,q,file,last)->{
   int i=n.incrementAndGet();
   ClipCacheTest.ok(q==(i<=3?18:37));
   if(i<=3)ClipCacheTest.ok(item.id.equals("v"+i));
   if(i==3){stalled.countDown();try{resume.await();}catch(InterruptedException e){throw new InterruptedIOException();}}
   if(i==4)fourth.countDown();
   Files.write(file.toPath(),new byte[]{1});return 0;
  });
  try{
   c.use(album);ClipCacheTest.ok(stalled.await(3,TimeUnit.SECONDS));
   Disk.Shot first=c.nextReady();ClipCacheTest.ok(first.item.id.equals("v1"));
   ClipCacheTest.ok(stalled.await(3,TimeUnit.SECONDS));
   for(int i=0;i<30;i++)ClipCacheTest.ok(!c.canAdvance()&&c.nextReady()==null&&c.count()==1);
   resume.countDown();ClipCacheTest.full(c);Disk.Shot second=c.nextReady();
   ClipCacheTest.ok(second.item.id.equals("v2")&&fourth.await(3,TimeUnit.SECONDS));
   first.clip.delete();second.clip.delete();
  }finally{resume.countDown();c.close();}
  System.out.println("PASS: 3 low-resolution starts, last clip reserved, FIFO recovery, full quality restored");
 }
}
