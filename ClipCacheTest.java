package io.github.terry.gframe;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
class ClipCacheTest {
 static void ok(boolean v){if(!v)throw new AssertionError();}
 static void full(ClipCache c)throws Exception{
  for(int i=0;i<200&&c.count()<3;i++)Thread.sleep(20);
  ok(c.count()==3);
 }
 public static void main(String[] args)throws Exception{
  File root=Files.createTempDirectory("gframe-test").toFile();
  Album a=new Album();
  for(int i=0;i<4;i++)a.all.add(new Album.Item("v"+i,"","",true,1920,1080));
  a.all.add(new Album.Item("photo","","",false));
  AtomicInteger calls=new AtomicInteger();
  CountDownLatch started=new CountDownLatch(1),go=new CountDownLatch(1);
  ClipCache cache=new ClipCache(root,1280,720,(item,q,file,last)->{
   ok(q==(calls.get()==1||calls.get()>=4?22:18)&&item.video&&file.getName().endsWith(".part"));
   int count=calls.incrementAndGet();
   try(FileOutputStream out=new FileOutputStream(file)){
    out.write(1);started.countDown();
    try{go.await();}catch(InterruptedException stop){throw new InterruptedIOException();}
    if(count==1)throw new IOException("Incomplete");
    out.write(2);
   }
   return 0;
  });
  try{
   cache.use(a);
   ok(started.await(2,TimeUnit.SECONDS));ok(cache.poll()==null);
   ok(cache.waitBriefly()==null);ok(cache.detail(true,"").contains("360p"));
   go.countDown();full(cache);Thread.sleep(450);ok(calls.get()==4);
   Disk.Shot now=cache.take();ok(now.clip.length()==2&&now.clip.getName().endsWith(".mp4"));
   full(cache);ok(calls.get()==5&&now.clip.exists());now.clip.delete();
  }finally{go.countDown();cache.close();}
  ok(new File(root,"previews").delete());ok(root.delete());
  System.out.println("PASS: withheld partial file, discarded failed attempt, two ready clips, refill, cleanup");
 }
}
