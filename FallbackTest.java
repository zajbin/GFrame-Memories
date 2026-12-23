package io.github.terry.gframe;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

class FallbackTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static void waitFor(ClipCache c)throws Exception{
  for(int i=0;i<200&&!c.hasNext();i++)Thread.sleep(20);
  ok(c.hasNext());
 }
 public static void main(String[] args)throws Exception{
  File root=Files.createTempDirectory("fallback").toFile();
  Disk disk=new Disk(root,"album");
  Album album=new Album();
  album.all.add(new Album.Item("v1","v1","",true,1280,720));
  album.all.add(new Album.Item("v2","v2","",true,1280,720));
  AtomicInteger n=new AtomicInteger();
  CountDownLatch partial=new CountDownLatch(1),resume=new CountDownLatch(1),stop=new CountDownLatch(1);
  ClipCache c=new ClipCache(root,1280,720,(item,q,f,last)->{
   int order=n.incrementAndGet();
   try(FileOutputStream out=new FileOutputStream(f)){
    out.write(order);
    if(order==2){partial.countDown();resume.await();}
    if(order>2)stop.await();
    out.write(9);
   }catch(InterruptedException e){throw new InterruptedIOException();}
   return 0;
  });
  try{
   c.use(album);waitFor(c);Disk.Shot current=c.take();
   ok(partial.await(3,TimeUnit.SECONDS));
   ok(c.fallback(disk,"")==null);
   disk.save(Check.sample(1));
   ok(c.fallback(disk,"url1").item.url.equals("url1"));
   disk.save(Check.sample(2));
   for(int i=0;i<10;i++){
    ok(!c.hasNext()&&c.poll()==null);
    ok(c.fallback(disk,"url1").item.url.equals("url2"));
    ok(current.clip.isFile()&&current.clip.length()==2&&n.get()==2);
   }
   resume.countDown();waitFor(c);
   ok(current.clip.isFile());Disk.Shot next=c.take();
   ok(next.clip.length()==2&&!next.item.id.equals(current.item.id));
   ok(ClipCache.complete(current));ok(current.clip.delete());ok(!ClipCache.complete(current));next.clip.delete();
  }finally{c.close();resume.countDown();stop.countDown();}
  Disk.clear(root);
  for(File d:root.listFiles()){if(d.isDirectory())for(File f:d.listFiles())f.delete();d.delete();}
  root.delete();
  System.out.println("PASS: mixed cached photos, 10 checks during partial download, current file retained, next ready");
 }
}
