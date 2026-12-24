package io.github.terry.videoa;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
public class Play extends Service {
 static volatile boolean running;
 volatile boolean quit;
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("test","Video A",NotificationManager.IMPORTANCE_LOW));
  startForeground(5,new Notification.Builder(this,"test").setSmallIcon(getApplicationInfo().icon).setContentTitle("GWatch Video A · 10 s").build());
  if(!running){running=true;Frames.sent=0;Frames.last=null;new Thread(()->run(i!=null&&i.getBooleanExtra("delay",false))).start();}
  return START_NOT_STICKY;
 }
 public void onDestroy(){quit=true;super.onDestroy();}
 void run(boolean delay){
  int decoded=0;String state="Xong";Bitmap image=null;
  PowerManager power=getSystemService(PowerManager.class);
  try(AssetFileDescriptor fd=getAssets().openFd("sample.mp4");MediaMetadataRetriever r=new MediaMetadataRetriever()){
   r.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
   if(delay)SystemClock.sleep(2000);
   long start=SystemClock.elapsedRealtime();
   int prev=-1;
   while(!quit){
    if(!power.isInteractive()){state="Tắt màn hình";break;}
    long ms=SystemClock.elapsedRealtime()-start;
    if(ms>=10000)break;
    int n=(int)(ms*12/1000);
    if(n<=prev){SystemClock.sleep(Math.max(1,((prev+1)*1000+11)/12-ms));continue;}
    prev=n;
    image=r.getFrameAtTime(n*1000000L/12,MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
    if(image==null)throw new java.io.IOException();
    decoded++;
    Frames.frame=Frames.card(image,String.format(java.util.Locale.US,"%03d / 120   ·   %.1f s",n+1,ms/1000f));
    Frames.update(this);
   }
  }catch(Exception e){state="Lỗi "+e.getClass().getSimpleName();android.util.Log.e("VideoA",state,e);}
  finally{
   running=false;
   String result=state+" · Đọc "+decoded+"/120 · Gửi "+Frames.sent;
   getSharedPreferences("test",0).edit().putString("result",result).apply();
   if(image==null)image=BitmapFactory.decodeResource(getResources(),getApplicationInfo().icon);
   Frames.frame=Frames.card(image,state+" · Chạm phát lại");Frames.last=null;
   Frames.update(this);stopSelf();
  }
 }
}
