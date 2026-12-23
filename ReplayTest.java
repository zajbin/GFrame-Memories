package io.github.terry.gframe;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
class ReplayTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void waitFor(ClipCache c,int size)throws Exception{
  for(int i=0;i<300&&c.count()<size;i++)Thread.sleep(10);
  check(c.count()==size);
 }
 static Disk.Shot play(ClipCache c,boolean repeat,String id){
  Disk.Shot s=c.videoTurn();
  check(s!=null&&ClipCache.complete(s)&&s.recycled==repeat);
  if(id!=null)check(id.equals(s.item.id));
  if(!repeat)c.sequence.shown(s);
  c.finished(s,true,true);
  return s;
 }
 public static void main(String[] args)throws Exception{
  File root=Files.createTempDirectory("ring").toFile();
  Album album=new Album();
  for(int j=0;j<20;j++)album.all.add(new Album.Item("v"+j,"","",true,1920,1080));
  album.select(2);
  Semaphore permits=new Semaphore(3);
  BlockingQueue<Integer> qualities=new LinkedBlockingQueue<>();
  ClipCache c=new ClipCache(root,1920,1080,(item,q,f,p)->{
   qualities.add(q);
   try{permits.acquire();}catch(InterruptedException e){throw new InterruptedIOException();}
   Files.write(f.toPath(),new byte[]{1});return 0;
  });
  try{
   c.use(album);waitFor(c,3);
   String[] ids=new String[3];
   for(int j=0;j<3;j++){ids[j]=play(c,false,null).item.id;check(qualities.poll(2,TimeUnit.SECONDS)==18);}
   check(qualities.poll(2,TimeUnit.SECONDS)==37);
   for(int j=0;j<3;j++){play(c,true,ids[j]);check(!c.reduced());}
   play(c,true,ids[0]);check(c.reduced()&&c.sequence.turn==3);
   permits.release();waitFor(c,1);
   check(qualities.poll(2,TimeUnit.SECONDS)==18);
   play(c,false,null);check(c.reduced());
   permits.release();waitFor(c,1);
   check(qualities.poll(2,TimeUnit.SECONDS)==18);
   play(c,false,null);check(!c.reduced());
   permits.release();waitFor(c,1);check(qualities.poll(2,TimeUnit.SECONDS)==37);
   play(c,false,null);check(c.sequence.turn==6);
   System.out.println("PASS: A B C A B C A, pending transfer retained, next downloads 360p, recovery to 1080p, no sequence drift");
  }finally{c.close();}
 }
}
