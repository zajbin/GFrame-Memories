package io.github.terry.gframe;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.os.*;
import android.support.wearable.complications.*;
import java.io.File;
import java.util.*;

public class Analog extends ComplicationProviderService {
 static boolean enabled(Context c){return c.getSharedPreferences("dial_style",0).getBoolean("analog",false);}
 static void refresh(Context c){Photos.refresh(c,Analog.class);}
 static final Neon.Session session=new Neon.Session();
 static Bitmap photo;
 static String label="";
 static PowerManager.WakeLock keep;
 static final Handler ui=new Handler(Looper.getMainLooper());
 static void reset(){
  ui.removeCallbacksAndMessages(null);
  if(session.wake>=0)android.util.Log.d("GWatch","Wake duration ms="+(SystemClock.elapsedRealtime()-session.wake));
  session.reset();photo=null;label="";
  if(keep!=null&&keep.isHeld())keep.release();
  keep=null;
 }
 static void wake(Fetch f,boolean advance){
  reset();
  session.begin(SystemClock.elapsedRealtime(),advance);
  try{
   PowerManager pm=f.getSystemService(PowerManager.class);
   if(pm.isInteractive()){
    keep=pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK,"GWatch:Analog");
    keep.setReferenceCounted(false);
    keep.acquire(Neon.KEEP);
   }
  }catch(RuntimeException e){android.util.Log.w("GWatch","WakeLock unavailable",e);}
  refresh(f);
  for(int retry:new int[]{350,1000,2000})ui.postDelayed(()->{
   if(session.pending()&&Fetch.active==f&&enabled(f)&&f.getSystemService(PowerManager.class).isInteractive())refresh(f);
  },retry);
 }
 static void schedule(Fetch f,boolean advance){
  ui.postDelayed(()->{
   if(Fetch.active!=f||!enabled(f)||session.sent<0)return;
   android.util.Log.d("GWatch","Clock hold ms="+session.elapsed(SystemClock.elapsedRealtime()));
   if(!f.getSystemService(PowerManager.class).isInteractive())return;
   synchronized(Fetch.class){
    Store s=Fetch.disk(f);
    if(advance&&f.gate.take(true)&&s.count>1){
     File next=s.at(s.head+1);
     Bitmap candidate=BitmapFactory.decodeFile(next.getPath());
     try{
      if(candidate==null||s.identical())s.discardNext();
      else if(s.next())photo=candidate;
     }catch(java.io.IOException ignored){}
    }
    if(photo==null&&s.current()!=null)photo=BitmapFactory.decodeFile(s.current().getPath());
    label=s.caption();
   }
   if(advance)f.fill();
   if(photo==null)return;
   for(int i=0;i<=12;i++)ui.postDelayed(()->refresh(f),75*i);
   ui.postDelayed(()->refresh(f),Neon.FADE+Neon.CAPTION);
   ui.postDelayed(()->{photo=null;refresh(f);},Neon.FADE+Neon.CAPTION+450);
  },Neon.HOLD);
 }
 static Bitmap green,cyan;
 static Bitmap hand(int len,int color){
  int w=81;
  int[] pixels=new int[w*(len+1)];
  for(int y=0;y<=len;y++){
   double k=Neon.glow(1-y/(double)len);
   if(k<=0)continue;
   for(int x=-40;x<=40;x++){
    int a=(int)(210*k*Math.exp(-x*x/(2*110*k*k)));
    pixels[y*w+x+40]=(a<<24)|(color&0xffffff);
   }
  }
  Bitmap b=Bitmap.createBitmap(w,len+1,Bitmap.Config.ARGB_8888);
  b.setPixels(pixels,0,w,0,0,w,len+1);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);
  Path path=new Path();path.moveTo(40.5f,0);path.lineTo(45.5f,len);
  path.lineTo(35.5f,len);path.close();
  new Canvas(b).drawPath(path,p);
  return b;
 }
 static void needle(Canvas c,Bitmap b,float angle,Paint p){
  c.save();c.rotate(angle,225,225);c.drawBitmap(b,184.5f,226-b.getHeight(),p);c.restore();
 }
 void clock(Canvas c){
  c.save();c.scale(450f/466,450f/466);c.translate(8,8);
  Calendar now=Calendar.getInstance();
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  p.setColor(Color.WHITE);
  for(int i=1;i<=11;i++){
   c.save();c.rotate(i*30,225,225);
   if(i==6)c.drawRoundRect(222,-8,228,18,3,3,p);
   else if(i%3!=0)c.drawCircle(225,-5,3,p);
   c.restore();
  }
  if(green==null){green=hand(Neon.HOUR,0xffa5ff00);cyan=hand(Neon.MINUTE,0xff00faff);}
  int minute=now.get(Calendar.MINUTE);
  needle(c,green,now.get(Calendar.HOUR)*30+minute*.5f,p);
  needle(c,cyan,minute*6,p);
  p.setColor(Color.BLACK);c.drawCircle(225,225,9,p);
  p.setTypeface(Typeface.DEFAULT_BOLD);
  String time=String.format(Locale.US,"%02d:%02d",now.get(Calendar.HOUR_OF_DAY),minute);
  int level=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
  edge(c,p,time,106,32,0);
  edge(c,p,String.format(Locale.US,"%1$td/%1$tm",now),74,25,-1);
  if(level>=0&&level<=100)edge(c,p,level+"%",54,21,1);
  c.restore();
 }
 // Fit each ink box inside a 1px inset circle on the 466px reference dial.
 static void edge(Canvas c,Paint p,String text,float w,float h,int side){
  p.setTextSize(40);Rect r=new Rect();p.getTextBounds(text,0,text.length(),r);
  float d=(float)Math.sqrt(232*232-(side==0?w*w:h*h)/4);
  c.save();c.translate(225+side*(d-w/2),side==0?225-d+h/2:225);
  c.scale(w/r.width(),h/r.height());c.translate(-r.exactCenterX(),-r.exactCenterY());
  p.setColor(Color.WHITE);
  if(side!=0)c.drawText(text,0,0,p);
  else{
   p.setColor(0xffa5ff00);c.drawText(text,0,2,0,0,p);
   p.setColor(Color.WHITE);c.drawText(":",p.measureText(text,0,2),0,p);
   p.setColor(0xff00faff);c.drawText(text,3,5,p.measureText(text,0,3),0,p);
  }
  c.restore();
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
  if(!enabled(this)||Fetch.active==null||type!=ComplicationData.TYPE_LARGE_IMAGE){
   green=cyan=null;
   m.updateComplicationData(id,new ComplicationData.Builder(ComplicationData.TYPE_NO_DATA).build());return;
  }
  long elapsed=session.elapsed(SystemClock.elapsedRealtime());
  Bitmap src=photo;
  if(src==null&&elapsed>=Neon.HOLD){
   synchronized(Fetch.class){
    Store s=Fetch.disk(this);
    File file=s.current();
    if(file!=null)src=BitmapFactory.decodeFile(file.getPath());
    label=s.caption();
   }
  }
  Bitmap b=Bitmap.createBitmap(450,450,Bitmap.Config.RGB_565);
  Canvas c=new Canvas(b);c.drawColor(Color.BLACK);
  if(src==null||elapsed<Neon.HOLD)clock(c);
  else{
   Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);p.setAlpha(Neon.alpha(elapsed));
   c.drawBitmap(src,null,new Rect(0,0,450,450),p);
   if(!label.isEmpty())Memory.draw(b,label,Neon.HOLD+Neon.FADE+Neon.CAPTION-elapsed,225);
  }
  m.updateComplicationData(id,new ComplicationData.Builder(type).setLargeImage(Icon.createWithBitmap(b)).build());
  // Start once after submitting the clock, never on SCREEN_ON or repeated refresh.
  Fetch f=Fetch.active;
  if(f!=null&&session.pending()&&getSystemService(PowerManager.class).isInteractive()
     &&session.firstFrame(SystemClock.elapsedRealtime())){
   android.util.Log.d("GWatch","First clock submitted after ms="+(session.sent-session.wake));
   schedule(f,session.advance);
  }
 }
}
