package io.github.terry.gframe;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class ClipCache implements AutoCloseable {
 interface Writer {long write(Album.Item item,int quality,File file,long previous)throws IOException;}
 final Sequence sequence=new Sequence();
 private final Sequence.Part[] plan=new Sequence.Part[2];
 volatile boolean limited;
 private final Writer writer;
 private final File dir;
 private final int width,height;
 private final Random random=new Random();
 private final LinkedHashMap<String,Long> last=new LinkedHashMap<String,Long>(128,.75f,true){
  protected boolean removeEldestEntry(Map.Entry<String,Long> entry){return size()>256;}
 };
 private final BlockingQueue<Disk.Shot> ready=new ArrayBlockingQueue<>(3);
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
  File root=new File(cache,"previews");root.mkdirs();
  File[] old=root.listFiles();
  if(old!=null)for(File f:old){
   if(!f.isDirectory())f.delete(); // Legacy flat clips from older versions.
   else if(f.lastModified()<System.currentTimeMillis()-7*86400000L){
    File[] stale=f.listFiles();if(stale!=null)for(File x:stale)x.delete();f.delete();
   }
  }
  // Per-session directory: a restarted playback must not delete the previous
  // session's clips while its worker/producer is still winding down.
  dir=new File(root,"s"+System.nanoTime());dir.mkdirs();
  producer=new Thread(this::fill,"GFrame-clips");producer.start();
 }
 volatile String lastError="";
 private volatile boolean started;
 // Use a separate lock for the replay ring. Never wait on prepare()'s network lock.
 private final ArrayDeque<Disk.Shot> recent=new ArrayDeque<>();
 private volatile boolean slow;
 private int replayCount,clean;
 boolean reduced(){return slow;}
 void finished(Disk.Shot shot,boolean success,boolean automatic){
  synchronized(recent){
  if(!success||closed||!complete(shot)){
   if(shot.clip!=null)shot.clip.delete();
   return;
  }
  if(shot.recycled&&automatic)replayCount++;
  recent.addLast(shot);
  trimRecent();
  }
 }
 private void trimRecent(){
  for(Iterator<Disk.Shot> it=recent.iterator();it.hasNext();)if(!complete(it.next()))it.remove();
  while(recent.size()>3-ready.size())recent.removeFirst().clip.delete();
 }
 Disk.Shot videoTurn(){
  synchronized(recent){
  if(closed)return null;
  Disk.Shot fresh=nextReady();
  if(fresh!=null){
   if(replayCount>0)clean=0;
   replayCount=0;
   if(slow&&++clean>=2){slow=false;clean=0;}
   return fresh;
  }
  trimRecent();
  if(recent.isEmpty())return null;
  clean=0;
  if(replayCount>=recent.size())slow=true;
  Disk.Shot replay=recent.removeFirst();
  replay.recycled=true;
  return replay;
  }
 }

 private int produced,deferred;
 private boolean preferShort;
 static final class Defer extends IOException {}
 static boolean lightweight(long duration,long bytes){
  return duration>0&&duration<Highlights.MAX&&bytes>0&&bytes<=8L*1024*1024;
 }
 volatile boolean photoBusy;
 Disk.Shot mixedReady(){return sequence.videoDue()?nextReady():null;}
 boolean canAdvance(){
  for(Disk.Shot s:ready)if(!complete(s)&&ready.remove(s))wake();
  if(ready.size()<(started&&album!=null&&album.mode==0?2:1))return false;
  for(Disk.Shot s:ready)if(limited||(!sequence.stale(s)&&sequence.allowed(s.item.id,0)))return true;
  return false;
 }
 Disk.Shot nextReady(){
  if(!canAdvance())return null;
  Disk.Shot best=null;
  for(Disk.Shot s:ready){
   if(!limited&&sequence.stale(s))continue;
   if(sequence.due(s.item.id)){best=s;break;}
   if(best==null&&(limited||sequence.allowed(s.item.id,0)))best=s;
  }
  if(best==null||!ready.remove(best))return null;
  started=true;wake();return best;
 }
 String detail(boolean vi,String progress){
  VideoStream data=downloading;
  String extra=data==null?"":" · "+data.received/1024+" KiB";
  String phase=status;
  if(phase.isEmpty())phase=(vi?"Đang tìm video · ":"Scanning · ")+progress;
  if(phase.equals("No video")&&vi)phase="Album không có video";
  return phase+extra+(lastError.isEmpty()?"":"\n"+(vi?"Lỗi gần nhất · ":"Last error · ")+lastError);
 }
 Disk.Shot waitBriefly()throws InterruptedException{
  for(int i=0;i<10&&!closed;i++){
   Disk.Shot s=nextReady();if(s!=null)return s;
   Thread.sleep(100);
  }
  return null;
 }
 // Keep one pending notification even if another blocking operation parks the producer.
 private final Semaphore changedQueue=new Semaphore(0);
 private void wake(){if(changedQueue.availablePermits()==0)changedQueue.release();}
 void shown(Disk.Shot s){sequence.shown(s);wake();}
 void use(Album a){if(a.mode==1)producer.setPriority(Thread.MIN_PRIORITY);album=a;wake();}
 int count(){return ready.size();}
 static boolean complete(Disk.Shot s){
  return s!=null&&s.clip!=null&&s.clip.isFile()&&s.clip.length()>0&&s.clip.getName().endsWith(".mp4");
 }
 boolean hasNext(){
  Disk.Shot s;
  while((s=ready.peek())!=null){
   if(complete(s))return true;
   if(ready.remove(s))wake();
  }
  return false;
 }
 Disk.Shot take()throws InterruptedException{
  while(!closed){Disk.Shot s=ready.take();wake();if(complete(s))return s;}
  throw new InterruptedException();
 }
 Disk.Shot poll(){
  Disk.Shot s;
  while((s=ready.poll())!=null){wake();if(complete(s))return s;}
  return null;
 }
 Disk.Shot fallback(Disk disk,String last){
  Disk.Shot shot=disk.find(null,last);
  return shot!=null?shot:disk.find(null,"");
 }
 private static long area(Album.Item i){
  return i.width>0&&i.height>0?(long)i.width*i.height:Long.MAX_VALUE;
 }
 private void fill(){
  Album current=null;
  int scanned=0;
  int errors=0;
  while(!closed){
   try{
    if(album==null){changedQueue.acquire();continue;}
    if(current!=album){current=album;bag.clear();scanned=0;limited=false;}
    if(album.mode==1&&!limited){
     for(Disk.Shot s:ready)if(sequence.stale(s)&&ready.remove(s))s.clip.delete();
    }
    if(ready.remainingCapacity()==0){
     if(album.mode==1){
      Set<String> waiting=new HashSet<>();
      Disk.Shot tail=null;
      for(Disk.Shot s:ready){
       waiting.add(s.item.id);
       if(!sequence.hasPart(s.item.id))tail=s;
      }
      if(tail!=null&&sequence.upcoming(1,waiting)!=null&&ready.remove(tail)){
       tail.clip.delete();bag.add(tail.item);
       continue;
      }
     }
     // Wake on consumption, album replacement or sequence advance.
     changedQueue.tryAcquire(30,TimeUnit.SECONDS);
     continue;
    }
    // Album pages append in place. Mix new videos into the unplayed pool immediately.
    boolean changed=false;
    synchronized(current){
     for(;scanned<current.all.size();scanned++){
      Album.Item incoming=current.all.get(scanned);
      if(!incoming.video)continue;
      bag.add(incoming);changed=true;
      Collections.swap(bag,bag.size()-1,random.nextInt(bag.size()));
     }
    }
    if(bag.isEmpty()){
     synchronized(current){bag.addAll(current.videos());scanned=current.all.size();}
     Collections.shuffle(bag,random);changed=true;
    }
    if(changed){
     if(bag.size()>=Sequence.GAP)limited=false;
     // Stable sort retains a random order for videos of the same resolution.
     if(produced<3)Collections.sort(bag,(a,b)->Long.compare(area(a),area(b)));
     if(bag.size()>1&&bag.get(0).id.equals(prior))Collections.swap(bag,0,1);
    }
    if(bag.isEmpty()){status=current.hasMore()?"":"No video";Thread.sleep(2000);continue;}
    Set<String> queued=new HashSet<>();
    for(Disk.Shot s:ready)queued.add(s.item.id);
    int ahead=ready.size();
    Sequence.Slot due=sequence.upcoming(ahead,queued);
    Album.Item item=null;
    if(due!=null)item=due.item;
    else{
     for(Album.Item candidate:bag)if(!queued.contains(candidate.id)&&sequence.allowed(candidate.id,ahead)){item=candidate;break;}
     if(item==null){
      ArrayList<Album.Item> pool=current.videos();
      limited=pool.size()<Sequence.GAP&&(current.mode!=1||!current.hasPhoto());
      Collections.shuffle(pool,random);
      for(Album.Item candidate:pool)if(!queued.contains(candidate.id)&&sequence.allowed(candidate.id,ahead)){item=candidate;break;}
      if(item==null&&limited)item=bag.get(0);
      if(item==null&&!limited&&pool.size()<Sequence.GAP){
       for(Album.Item candidate:pool)if(!sequence.hasPart(candidate.id)){item=candidate;break;}
       if(item==null&&ready.size()<2){
        due=sequence.upcoming(6,Collections.emptySet());
        if(due!=null)item=due.item;
       }
      }
      if(item==null){changedQueue.tryAcquire(2,TimeUnit.SECONDS);continue;}
     }
    }
    bag.remove(item);prior=item.id;
    Disk.Shot clip;
    try{clip=prepare(item,due==null&&produced<3&&deferred<3&&!bag.isEmpty(),due==null?null:due.part);}
    catch(Defer skip){bag.add(item);deferred++;continue;}
    catch(IOException e){if(due!=null)sequence.failed(due);throw e;}
    if(closed){clip.clip.delete();return;}
    synchronized(recent){
     if(!ready.offer(clip))clip.clip.delete();
     else if(current.mode==2)trimRecent();
    }
    if(closed&&ready.remove(clip))clip.clip.delete();
    if(++produced==3){Collections.shuffle(bag,random);}deferred=0;lastError="";status="";errors=0;
   }catch(InterruptedException e){return;}
   catch(IOException|RuntimeException e){
    if(closed)return;
    String msg=e.getMessage();
    lastError=msg!=null&&msg.matches("HTTP [0-9]+|Storage|Range|Incomplete|Limit|Format|Size|MP4|Host|Duration|Keyframe|Timeout")?msg:"Retry";
    status="↻ "+(errors+1);
    try{Thread.sleep(Math.min(30000,2000L<<Math.min(4,errors++)));}catch(InterruptedException stop){return;}
   }
  }
 }
 private long download(Album.Item item,int quality,File file,long previous)throws IOException{
  try(VideoStream data=new VideoStream(item.url,quality,u->{
   if(photoBusy)try{Thread.sleep(150);}catch(InterruptedException e){
    Thread.currentThread().interrupt();throw new InterruptedIOException();
   }
   return (java.net.HttpURLConnection)u.openConnection();
  })){
   downloading=data;
   return LocalClip.write(data,file,previous,random,quality,preferShort,plan);
  }finally{downloading=null;}
 }
 Disk.Shot prepare(Album.Item item)throws IOException{return prepare(item,false,null);}
 private synchronized Disk.Shot prepare(Album.Item item,boolean prefer,Sequence.Part part)throws IOException{
  plan[0]=part;plan[1]=null;
  preferShort=prefer;
  Long old=last.get(item.id);
  IOException failed=new IOException("Format");
  int[] options=Highlights.formats(width,height,item.width,item.height);
  if(slow)options=new int[]{18};
  else if(produced<3)options=options.length==3?new int[]{18,22,37}:options.length==2?new int[]{18,22}:options;
  for(int quality:options){
   if(slow&&quality!=18)continue;
   status=quality==37?"1080p":quality==22?"720p":"360p";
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
    Disk.Shot shot=new Disk.Shot(item,null,false);shot.clip=mp4;shot.requested=part;shot.continuation=plan[1];return shot;
   }catch(Defer skip){throw skip;}catch(IOException e){failed=e;lastError=e instanceof java.net.SocketTimeoutException?"Timeout":e.getMessage()!=null&&e.getMessage().matches("HTTP [0-9]+|Storage|Range|Incomplete|Limit|Format|Size|MP4|Host|Duration|Keyframe")?e.getMessage():e.getClass().getSimpleName();if("Storage".equals(e.getMessage()))throw e;}
   catch(RuntimeException e){lastError=e.getClass().getSimpleName();failed=new IOException("Format");}
   finally{tmp.delete();}
  }
  throw failed;
 }
 public void close(){
  closed=true;producer.interrupt();wake();VideoStream data=downloading;if(data!=null)data.close();
  synchronized(recent){while(!recent.isEmpty())recent.removeFirst().clip.delete();}
  Disk.Shot clip;while((clip=ready.poll())!=null)clip.clip.delete();
  File[] left=dir.listFiles();if(left!=null)for(File f:left)f.delete();dir.delete();
 }
}
