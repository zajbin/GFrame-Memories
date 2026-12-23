package io.github.terry.gframe;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class ClipCache implements AutoCloseable {
 interface Writer {long write(Album.Item item,int quality,File file,long previous)throws IOException;}
 private final Writer writer;
 private final File dir;
 private final int width,height;
 private final Random random=new Random();
 private final LinkedHashMap<String,Long> last=new LinkedHashMap<String,Long>(128,.75f,true){
  protected boolean removeEldestEntry(Map.Entry<String,Long> entry){return size()>256;}
 };
 private final BlockingQueue<Disk.Shot> ready=new ArrayBlockingQueue<>(2);
 private final ArrayList<Album.Item> bag=new ArrayList<>();
 private volatile Album album;
 private volatile boolean closed;
 private final Thread producer;
 private volatile VideoStream downloading;
 volatile String status="";
 private String prior="";
 ClipCache(File cache,int width,int height){
  this(cache,width,height,null);
 }
 ClipCache(File cache,int width,int height,Writer injected){
  writer=injected==null?this::download:injected;
  this.width=width;this.height=height;
  dir=new File(cache,"previews");dir.mkdirs();
  File[] old=dir.listFiles();if(old!=null)for(File f:old)f.delete();
  producer=new Thread(this::fill,"GFrame-clips");producer.start();
 }
 void use(Album a){album=a;}
 int count(){return ready.size();}
 static boolean complete(Disk.Shot s){
  return s!=null&&s.clip!=null&&s.clip.isFile()&&s.clip.length()>0&&s.clip.getName().endsWith(".mp4");
 }
 boolean hasNext(){
  Disk.Shot s;
  while((s=ready.peek())!=null){
   if(complete(s))return true;
   ready.remove(s);
  }
  return false;
 }
 Disk.Shot take()throws InterruptedException{
  while(!closed){Disk.Shot s=ready.take();if(complete(s))return s;}
  throw new InterruptedException();
 }
 Disk.Shot poll(){
  Disk.Shot s;
  while((s=ready.poll())!=null)if(complete(s))return s;
  return null;
 }
 Disk.Shot fallback(Disk disk,String last){
  Disk.Shot shot=disk.find(null,last);
  return shot!=null?shot:disk.find(null,"");
 }
 private void fill(){
  Album current=null;
  int errors=0;
  while(!closed){
   try{
    if(ready.remainingCapacity()==0||album==null){Thread.sleep(400);continue;}
    if(current!=album){current=album;bag.clear();}
    if(bag.isEmpty()){
     bag.addAll(current.videos());Collections.shuffle(bag,random);
     if(bag.size()>1&&bag.get(0).id.equals(prior))Collections.swap(bag,0,1);
    }
    if(bag.isEmpty()){status=current.hasMore()?"":"No video";Thread.sleep(2000);continue;}
    Album.Item item=bag.remove(0);prior=item.id;
    Disk.Shot clip=prepare(item);
    if(closed){clip.clip.delete();return;}
    if(!ready.offer(clip))clip.clip.delete();
    if(closed&&ready.remove(clip))clip.clip.delete();
    status="";errors=0;
   }catch(InterruptedException e){return;}
   catch(IOException|RuntimeException e){
    if(closed)return;
    String msg=e.getMessage();
    status=msg!=null&&msg.matches("HTTP [0-9]+|Storage|Range|Incomplete|Limit|Format|Size")?msg:"Retry";
    try{Thread.sleep(Math.min(30000,2000L<<Math.min(4,errors++)));}catch(InterruptedException stop){return;}
   }
  }
 }
 private long download(Album.Item item,int quality,File file,long previous)throws IOException{
  try(VideoStream data=new VideoStream(item.url,quality)){
   downloading=data;
   return LocalClip.write(data,file,previous,random,quality);
  }finally{downloading=null;}
 }
 synchronized Disk.Shot prepare(Album.Item item)throws IOException{
  Long old=last.get(item.id);
  IOException failed=new IOException("Format");
  for(int quality:Highlights.formats(width,height,item.width,item.height)){
   LocalClip.check();
   if(closed)throw new InterruptedIOException();
   if(dir.getUsableSpace()<LocalClip.RESERVE)throw new IOException("Storage");
   File tmp=File.createTempFile("clip-", ".part",dir);
   try{
    long start=writer.write(item,quality,tmp,old==null?-1:old);
    LocalClip.check();
    if(closed)throw new InterruptedIOException();
    File mp4=new File(dir,tmp.getName()+".mp4");
    if(!tmp.renameTo(mp4))throw new IOException("Storage");
    last.put(item.id,start);
    Disk.Shot shot=new Disk.Shot(item,null,false);shot.clip=mp4;return shot;
   }catch(IOException e){failed=e;if("Storage".equals(e.getMessage()))throw e;}
   catch(RuntimeException e){failed=new IOException("Format");}
   finally{tmp.delete();}
  }
  throw failed;
 }
 public void close(){
  closed=true;producer.interrupt();VideoStream data=downloading;if(data!=null)data.close();
  Disk.Shot clip;while((clip=ready.poll())!=null)clip.clip.delete();
 }
}
