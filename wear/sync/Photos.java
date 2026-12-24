package io.github.terry.gframe;
import android.support.wearable.complications.*;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.content.*;
import java.io.*;
public class Photos extends ComplicationProviderService {
static int delivered=0;
 static File file(Context c,int set,int i){return new File(c.getFilesDir(),set+"_"+i+".jpg");}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("gallery",0);}
 static void refresh(Context c){refresh(c,Photos.class);}
 static void refresh(Context c,Class<?> provider){
 String prefix="android.support.wearable.complications.";
 Intent update=new Intent(prefix+"ACTION_REQUEST_UPDATE_ALL").setPackage("com.google.android.wearable.app");
 update.putExtra(prefix+"EXTRA_PROVIDER_COMPONENT",new ComponentName(c,provider));
 update.putExtra(prefix+"EXTRA_PENDING_INTENT",android.app.PendingIntent.getActivity(c,1,new Intent(c,Sync.class),android.app.PendingIntent.FLAG_IMMUTABLE));
 c.sendBroadcast(update);
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
 SharedPreferences p=prefs(this);File cur; synchronized(Fetch.class){cur=Fetch.disk(this).current();}if(cur==null&&p.getInt("count",0)>0)cur=file(this,p.getInt("set",0),0);int n=cur==null?0:1;
 if(n==0&&!p.getString("url","").isEmpty()){m.noUpdateRequired(id);return;}if(n==0||type!=ComplicationData.TYPE_LARGE_IMAGE){m.updateComplicationData(id,new ComplicationData.Builder(ComplicationData.TYPE_NO_DATA).build());return;}

 Fetch f=Fetch.active;
 String caption="";
 if(f!=null&&f.captionUntil>android.os.SystemClock.elapsedRealtime()){
  synchronized(Fetch.class){Store s=Fetch.disk(this);if(s.head==f.captionHead)caption=f.captionText;}
 }

 boolean staged=f!=null&&f.prepared!=null&&f.preparedHead==Fetch.disk(this).head;

 Bitmap b;
 if(staged)b=f.prepared;
 else if(!caption.isEmpty()){
  if(f.captionSource==null)f.captionSource=digital(cur.getPath());
  b=f.captionSource==null?null:f.captionSource.copy(Bitmap.Config.RGB_565,true);
  if(b==null&&f.captionSource!=null)b=f.captionSource;
 }else b=digital(cur.getPath());
 if(b==null){m.noUpdateRequired(id);if(Fetch.active!=null)Fetch.active.repair(cur);return;}

 // Blend the committed photo into the previous bitmap, never through black.
 if(staged&&f.blend!=null&&f.blend.isMutable()&&f.getSystemService(android.os.PowerManager.class).isInteractive()){
  long now=android.os.SystemClock.elapsedRealtime();
  if(f.blendStart<0){
   f.blendStart=now;
   int token=f.ticket;
   for(int i=1;i<=18;i++){
    final boolean last=i==18;
    f.main.postDelayed(()->{
     if(f.ticket!=token||f.dead||f.blend==null)return;
     if(last){Bitmap source=f.prepared;f.releaseFrames();f.showCaption(source);Recover.send(f);}
     else refresh(f);
    },i*100L);
   }
  }
  double t=Math.min(1,(now-f.blendStart)/1800.0);
  double target=t*t*(3-2*t);
  if(target<1&&f.mixed<1){
   Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);
   int alpha=(int)Math.round(255*(target-f.mixed)/(1-f.mixed));
   if(alpha>0){
    paint.setAlpha(alpha);
    new Canvas(f.blend).drawBitmap(b,null,new Rect(0,0,f.blend.getWidth(),f.blend.getHeight()),paint);
    f.mixed+=(1-f.mixed)*alpha/255.0;
   }
   b=f.blend;
  }
 }else if(staged){f.releaseFrames();f.showCaption(b);refresh(f);}
 if(!staged&&!caption.isEmpty()&&b!=f.captionSource&&b.isMutable())Memory.draw(b,caption,f.captionUntil-android.os.SystemClock.elapsedRealtime());
 ComplicationData data=new ComplicationData.Builder(type).setLargeImage(Icon.createWithBitmap(b)).setTapAction(tap(this)).build();
 m.updateComplicationData(id,data);
 delivered++;
 }
 // Compose before blending so transitions between orientations never stretch the image.
 static Bitmap digital(String path){
  Bitmap src=decodeFrame(path);
  if(src==null)return null;
  Framing f=new Framing(src.getWidth(),src.getHeight());
  Bitmap frame=Bitmap.createBitmap(Framing.SIZE,Framing.SIZE,Bitmap.Config.RGB_565);
  Canvas canvas=new Canvas(frame);
  canvas.drawColor(Color.BLACK);
  canvas.drawBitmap(src,null,new RectF(f.x,f.y,f.x+f.w,f.y+f.h),new Paint(Paint.FILTER_BITMAP_FLAG));
  src.recycle();
  return frame;
 }
 static Bitmap decodeFrame(String path){
  BitmapFactory.Options options=new BitmapFactory.Options();
  options.inPreferredConfig=Bitmap.Config.RGB_565;
  return BitmapFactory.decodeFile(path,options);
 }
 static android.app.PendingIntent tap(Context c){
  return android.app.PendingIntent.getBroadcast(c,0,new Intent(c,Next.class),android.app.PendingIntent.FLAG_IMMUTABLE);
 }
 public static class Next extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){Fetch.next(c);}
 }
}
