package io.github.terry.gframe;
import android.app.*;
import android.os.*;
import android.content.*;
import android.net.*;
import android.graphics.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;
public class Fetch extends Service {
 static Fetch active;
 static String tr(String a,String b){return Language.vi()?a:b;}
 static Store store;
 static synchronized Store disk(Context c){
 if(store==null)store=new Store(new File(c.getFilesDir(),"frames15"));
 return store;
 }
 static synchronized void clear(Context c){
 disk(c).wipe();Photos.prefs(c).edit().clear().commit();
 for(int s=0;s<2;s++)Photos.file(c,s,0).delete();Photos.refresh(c);
 }
 static long lastTap=-1000;
 static void next(Context c){
  Fetch f=active;
  boolean analog=Analog.enabled(c);
  long now=SystemClock.elapsedRealtime();
  if(now-lastTap<300||!c.getSystemService(PowerManager.class).isInteractive())return;
  if(f==null)Recover.resume(c,false);
  if(analog){
   if(f==null||f.screenOff)return;
   if(Analog.session.reveal<0){
    lastTap=now;
    Analog.reveal(f);
    return;
   }
  }
  lastTap=now;
  try{
   synchronized(Fetch.class){
    Store s=disk(c);
    // Bound work per tap even if the cache contains corrupt or duplicate files.
    for(int i=0;i<4&&s.count>1;i++){
     String path=s.at(s.head+1).getPath();
     // Digital captions must reuse the same square composition as the final frame.
     Bitmap b=analog?Photos.decodeFrame(path):Photos.digital(path);
     if(b==null||s.identical()){s.discardNext();continue;}
     if(!s.next())return;
     if(f!=null)f.cancel(false);
     if(analog)Analog.showNext(f,b,s.caption());
     else{
      if(f!=null)f.showCaption(b);
      Recover.send(c);
     }
     return;
    }
   }
  }catch(IOException e){android.util.Log.w("GWatch","Next photo unavailable",e);}
  finally{if(f!=null)f.fill();}
 }
 final Handler main=new Handler(Looper.getMainLooper());
 final ExecutorService pool=Executors.newSingleThreadExecutor();
 volatile int generation;
 volatile boolean busy,dead;
 String link;volatile String[] status={"",""};
 void repair(File bad){
 synchronized(Fetch.class){
 Store s=disk(this);if(dead||!bad.equals(s.current()))return;
 try{if(!s.next()){s.save(s.head+1,0,100);bad.delete();}}catch(IOException e){return;}
 }
 if(disk(this).count>0)main.post(()->{if(!dead)Photos.refresh(this);});
 fill();
 }
 long retryAt;
 final WakeGate gate=new WakeGate();
 boolean screenOff,seenWake;
 boolean stalePhoto;
 // Handler never wakes a sleeping CPU. Recheck elapsed time on resume.
 void rotateIfDue(long now){
  if(dead||!gate.rotate(now))return;
  int old=Style.active(this);
  Style.hide(this);
  int next=Style.active(this);
  if(old!=next&&(Style.mixed(this)||old>6||next>6)&&(screenOff||next<=6))Analog.refresh(this);
 }
 final Runnable hiddenStyle=()->{
  if(screenOff&&!getSystemService(PowerManager.class).isInteractive())
   rotateIfDue(SystemClock.elapsedRealtime());
 };

 Bitmap prepared;
 long preparedHead;
 Bitmap blend;
 double mixed;
 void releaseFrames(){prepared=null;blend=null;mixed=0;}
 long blendStart;
 int ticket;
 final Runnable swap=()->{
  if(dead||!gate.take(getSystemService(PowerManager.class).isInteractive()))return;
  synchronized(Fetch.class){
   Store s=disk(this);
   if(s.count<2)return;
   Bitmap candidate=Photos.digital(s.at(s.head+1).getPath());
   if(candidate==null||s.identical()){
    try{s.discardNext();}catch(IOException ignored){}
    fill();return;
   }
   Bitmap previous=Photos.digital(s.current().getPath());
   try{if(!s.next())return;}catch(IOException e){return;}
   prepared=candidate;preparedHead=s.head;blend=previous;mixed=0;blendStart=-1;
  }
  int token=++ticket;
  Recover.send(this);
  main.postDelayed(()->{if(ticket==token&&blendStart<0)releaseFrames();},1600);
  fill();
 };
 long captionUntil,captionHead=-1;
 // Only the private, unpainted source is retained during the five-second caption.
 Bitmap captionSource;
 String captionText="";
 private void clearCaption(){
  main.removeCallbacks(hideCaption);
  captionUntil=0;captionHead=-1;captionSource=null;captionText="";
 }
 final Runnable hideCaption=()->{clearCaption();if(!dead)Recover.send(this);};
 void showCaption(){showCaption(null);}
 void showCaption(Bitmap source){
  clearCaption();
  if(dead||!getSystemService(PowerManager.class).isInteractive())return;
  synchronized(Fetch.class){
   Store s=disk(this);captionText=s.caption();if(captionText.isEmpty())return;
   captionHead=s.head;captionSource=source;
  }
  captionUntil=SystemClock.elapsedRealtime()+5000;
  main.postDelayed(hideCaption,5000);
  long until=captionUntil;
  int token=ticket;
  for(int i=1;i<=4;i++)main.postDelayed(()->{
   if(!dead&&ticket==token&&captionUntil==until)Photos.refresh(this);
  },4500+100*i);
 }
 void cancel(){cancel(true);}
 void cancel(boolean refreshOld){
  main.removeCallbacks(swap);gate.armed=false;
  boolean retry=prepared!=null||captionUntil>0;clearCaption();
  ++ticket;releaseFrames();
  if(refreshOld&&retry&&!dead)Recover.send(this);
 }
 final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
 long now=SystemClock.elapsedRealtime();
 boolean analog=Analog.enabled(c);
 if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
  if(!gate.off(now))return;
  screenOff=true;Recover.cancelRetry();
  stalePhoto=prepared!=null||captionUntil>0;
  cancel(false);
  if(analog){
   boolean restoreClock=Analog.session.reveal>=0;
   Analog.reset();
   if(restoreClock)Analog.refresh(c);
  }
  main.postDelayed(hiddenStyle,WakeGate.MIN_OFF);
  return;
 }
 if(!Intent.ACTION_SCREEN_ON.equals(i.getAction())){
  if(analog&&Analog.session.sent<0&&getSystemService(PowerManager.class).isInteractive())Analog.refresh(c);
  return;
 }
 if(!screenOff&&seenWake)return;
 seenWake=true;screenOff=false;
 main.removeCallbacks(hiddenStyle);
 rotateIfDue(now);
 analog=Analog.enabled(c);
 Style.rotation.wake();
 if(stalePhoto&&!analog)Recover.send(c);
 stalePhoto=false;
 boolean ready;
 synchronized(Fetch.class){ready=link!=null&&disk(Fetch.this).count>1;}
 if(analog){Analog.wake(Fetch.this,gate.wake(now,ready));if(!ready)fill();return;}
 if(gate.wake(now,ready)){
 main.postDelayed(swap,2000);
 }else if(!ready)fill();
 }};
 final BroadcastReceiver dialUpdate=new BroadcastReceiver(){public void onReceive(Context c,Intent intent){if(intent.getData()!=null&&Install.FACE.equals(intent.getData().getSchemeSpecificPart()))Recover.send(c);}};
 public IBinder onBind(Intent i){return null;}
 void notifyRunning(){
 startForeground(11,new Notification.Builder(this,"frame").setSmallIcon(getApplicationInfo().icon).setContentTitle("GWatch Memories").setContentText(tr("Chạm để quản lý ảnh","Tap to manage photos")).setOngoing(true).setContentIntent(PendingIntent.getActivity(this,2,new Intent(this,Sync.class),PendingIntent.FLAG_IMMUTABLE)).build());
 }
 public void onCreate(){
 super.onCreate();active=this;Style.rotation.clear();Style.rotation.wake();
 NotificationManager nm=getSystemService(NotificationManager.class);
 nm.createNotificationChannel(new NotificationChannel("frame","GWatch Memories",NotificationManager.IMPORTANCE_LOW));
 notifyRunning();

 IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_SCREEN_OFF);
 filter.addAction(Intent.ACTION_TIME_TICK);filter.addAction(Intent.ACTION_TIME_CHANGED);filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
 registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);
 IntentFilter packages=new IntentFilter(Intent.ACTION_PACKAGE_REPLACED);packages.addAction(Intent.ACTION_PACKAGE_ADDED);packages.addDataScheme("package");registerReceiver(dialUpdate,packages,Context.RECEIVER_NOT_EXPORTED);
 }
 public int onStartCommand(Intent i,int flags,int startId){
 SharedPreferences p=Photos.prefs(this);
 String url=i==null?p.getString("url",null):i.getStringExtra("url");
 if(url==null||!Album.valid(url)){stopSelf();return START_NOT_STICKY;}
 if(Analog.enabled(this)){Analog.reset();Analog.refresh(this);}
 cancel();boolean same=url.equals(p.getString("url",""));
 if(!same){synchronized(Fetch.class){generation++;busy=false;clear(this);p.edit().putString("url",url).commit();}}
 Recover.enable(this,true);boolean manual=link!=null&&same&&i!=null&&!i.getBooleanExtra("restore",false);
 // Manual entry, QR pairing and history picks all start here without
 // "restore"; boot/resume restores must not resurrect a deleted entry.
 if(i!=null&&!i.getBooleanExtra("restore",false))History.remember(this,url,"");
 link=url;retryAt=0;
 if(manual)advance();else{if(disk(this).count>0)Recover.send(this);fill();}
 return START_STICKY;
 }
 public void onDestroy(){main.removeCallbacksAndMessages(null);Recover.cancelRetry();Analog.reset();Analog.refresh(this);synchronized(Fetch.class){dead=true;generation++;if(active==this)active=null;}cancel();unregisterReceiver(receiver);unregisterReceiver(dialUpdate);pool.shutdownNow();super.onDestroy();}
 void advance(){
 if(link==null||dead)return;
 try{boolean changed;synchronized(Fetch.class){changed=disk(this).next();}
 if(changed){showCaption();Photos.refresh(this);}}catch(IOException e){status=new String[]{"Lỗi bộ nhớ","Storage error"};}
 fill();
 }
 String progress(){
 synchronized(Fetch.class){Store s=disk(this);return s.count+tr(" ảnh"," photos")+(busy&&s.left>0?" · "+(100-s.left)+"/100":"")+"\n"+status[Language.vi()?0:1];}
 }
 boolean low(){
 BatteryManager bm=getSystemService(BatteryManager.class);int n=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
 return n>=0&&n<20&&!bm.isCharging();
 }
 void fill(){
 if(busy||dead||link==null||SystemClock.elapsedRealtime()<retryAt)return;
 synchronized(Fetch.class){String known=History.titleFor(this,link);
  if(!disk(this).needsPhotos()&&known!=null&&!known.isEmpty()){status=new String[]{"Đã đủ ảnh","Ready"};return;}}
 if(low()){status=new String[]{"Pin yếu, chờ sạc","Low battery"};return;}
 busy=true;status=new String[]{"Đang tải Wi-Fi","Loading via Wi-Fi"};int gen=generation;String url=link;
 pool.execute(()->{
 String[] msg=new String[]{"Đã đủ ảnh","Ready"};boolean error=false;
 try{batch(url,gen);}catch(Exception e){error=true;msg=new String[]{"Tạm dừng • kiểm tra Wi-Fi","Paused • check Wi-Fi"};}
 boolean failed=error;String[] text=msg;
 main.post(()->{if(dead||gen!=generation)return;busy=false;status=text;if(failed)retryAt=SystemClock.elapsedRealtime()+1800000;else fill();});
 });
 }
 void batch(String url,int gen)throws Exception{
 ConnectivityManager cm=getSystemService(ConnectivityManager.class);
 ArrayBlockingQueue<Network> queue=new ArrayBlockingQueue<>(1);
 ConnectivityManager.NetworkCallback cb=new ConnectivityManager.NetworkCallback(){public void onAvailable(Network n){queue.offer(n);}};
 cm.requestNetwork(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),cb);
 try{
 Network net=queue.poll(14,TimeUnit.SECONDS);if(net==null)throw new TimeoutException();
 Album.network.set(net);if(gen!=generation)throw new IOException();
 Ota.auto(this,net);
 // Learn the album name (og:title) even when resuming from a saved
 // cursor or when enough photos are already cached: those paths
 // never read the share page, so the UI kept showing the link ID.
 String knownTitle=History.titleFor(this,url);
 if(knownTitle==null||knownTitle.isEmpty()){
  try{Album named=Album.read(url);
   if(!named.title.isEmpty())History.retitle(this,url,named.title);
  }catch(Exception ignored){}
 }

 SharedPreferences prefs=Photos.prefs(this);
 // Single worker, one buffer per Wi-Fi batch. Do not retain it after the batch.
 byte[] buf=new byte[8192];
 ByteArrayOutputStream raw=new ByteArrayOutputStream(32768);
 boolean paged=false; Album page=null;int picked=0,failures=0;String last="";
 while(true){
 synchronized(Fetch.class){if(gen!=generation||dead||!disk(this).needsPhotos())return;}
 if(low())return;
 if(page==null||(picked>=8||page.bag.isEmpty())&&(page.hasMore()||paged)){
 String cursor=page==null?prefs.getString("cursor",""):page.token;
 Album a=new Album();a.album=prefs.getString("album","");a.key=prefs.getString("key","");a.token=cursor;
 if(cursor!=null&&!cursor.isEmpty()&&!a.album.isEmpty()){
 try{a.more();paged=true;}catch(IOException ex){a=Album.read(url);}
 }else a=Album.read(url);
 page=a;picked=0;if(cursor==null||cursor.isEmpty())paged=false;
 if(!a.title.isEmpty())History.retitle(this,url,a.title);
 synchronized(Fetch.class){if(gen!=generation||dead)return;
 prefs.edit().putString("album",a.album).putString("key",a.key).putString("cursor",a.token==null?"":a.token).apply();}
 }
 if(page.bag.isEmpty())page.bag.addAll(page.all);
 int i=page.rng.nextInt(page.bag.size());if(page.bag.size()>1&&page.bag.get(i).url.equals(last))i=(i+1)%page.bag.size();
 Album.Item item=page.bag.remove(i);String src=item.url;byte[] data;
 String caption;try{Downloaded result=download(src,item.day,raw,buf);data=result.data;caption=result.caption;failures=0;}catch(IOException e){if(++failures>=3)throw e;continue;}
 if(dead||gen!=generation)return;

 if(raw.size()>131072)raw=new ByteArrayOutputStream(32768);
 last=src;picked++;
 synchronized(Fetch.class){
 if(gen!=generation||dead)return;
 Store s=disk(this);boolean first=s.count==0;s.putCaptioned(data,caption);
 if(first){for(int k=0;k<2;k++)Photos.file(this,k,0).delete();main.post(()->{if(!dead&&gen==generation){if(Analog.waitingForPhoto&&Analog.enabled(this))Analog.reveal(this);else{showCaption();Recover.send(this);}}});}
 }
 }
 }finally{Album.network.remove();cm.unregisterNetworkCallback(cb);}
 }
 static final class Downloaded {
  final byte[] data;final String caption;
  Downloaded(byte[] data,String caption){this.data=data;this.caption=caption;}
 }
 Downloaded download(String src,String day,ByteArrayOutputStream raw,byte[] buf)throws Exception{
 HttpURLConnection h=Album.open(src+"=w640-h640",true);
 try(InputStream in=h.getInputStream()){
 raw.reset();int n;
 while((n=in.read(buf))!=-1){if(raw.size()+n>750000)throw new IOException();raw.write(buf,0,n);}
 byte[] bytes=raw.toByteArray();String caption=Caption.from(day,bytes);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
 BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);if(o.outWidth<=0||o.outHeight<=0||o.outWidth>1024||o.outHeight>1024)throw new IOException();
 // Preserve aspect ratio for both renderers. Keep small JPEGs without a second lossy encode.
 if(Math.max(o.outWidth,o.outHeight)>640||bytes.length>100000||!"image/jpeg".equals(o.outMimeType)){
  o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.RGB_565;
  Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
  if(b==null)throw new IOException();
  float scale=Math.min(1f,640f/Math.max(b.getWidth(),b.getHeight()));
  if(scale<1){
   Bitmap small=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);
   if(small!=b)b.recycle();
   b=small;
  }
  try{raw.reset();if(!b.compress(Bitmap.CompressFormat.JPEG,78,raw))throw new IOException();bytes=raw.toByteArray();}
  finally{b.recycle();}
 }
 return new Downloaded(bytes,caption);
 }finally{h.disconnect();}
 }
}
