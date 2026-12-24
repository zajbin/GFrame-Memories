package io.github.terry.gframe;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.os.*;
import android.support.wearable.complications.*;
import java.io.File;
import java.util.*;

public class Analog extends ComplicationProviderService {
 static boolean enabled(Context c){return Style.mixed(c)||Style.hands(c);}
 static void refresh(Context c){Photos.refresh(c,Analog.class);}
 static final Neon.Session session=new Neon.Session();
 static Bitmap photo;
 static Bitmap clockFrame; // Read-only while blending. Never mutate a submitted frame.
 static long manualUntil;
 static void showNext(Fetch f,Bitmap image,String caption){
  ui.removeCallbacksAndMessages(null);
  releaseSource();clockFrame=null;photo=image;label=caption;
  manualUntil=SystemClock.elapsedRealtime()+Neon.CAPTION;
  refresh(f);
  ui.postDelayed(()->{if(!label.isEmpty())drawIfAwake(f);releaseSource();},Neon.CAPTION);
 }
 static String label="";
 static boolean marked,waitingForPhoto;
 // Private source only. Never recycle a frame delivered to Wear OS.
 static Bitmap scratch;
 static Bitmap decode(String path){
  BitmapFactory.Options o=new BitmapFactory.Options();
  o.inMutable=true;o.inPreferredConfig=Bitmap.Config.RGB_565;
  o.inBitmap=scratch;scratch=null;
  try{return BitmapFactory.decodeFile(path,o);}
  catch(IllegalArgumentException mismatch){
   o.inBitmap=null;return BitmapFactory.decodeFile(path,o);
  }
 }
 static void releaseSource(){
  if(photo!=null&&photo.isMutable()&&photo.getAllocationByteCount()<=360*360*4)scratch=photo;
  photo=null;
 }
 static void drawIfAwake(Fetch f){
  if(Fetch.active==f&&session.sent>=0&&enabled(f)&&f.getSystemService(PowerManager.class).isInteractive())refresh(f);
 }
 static final Handler ui=new Handler(Looper.getMainLooper());
 static void reset(){
  ui.removeCallbacksAndMessages(null);
  manualUntil=0;clockFrame=null;session.reset();waitingForPhoto=marked=false;releaseSource();label="";
 }
 static void wake(Fetch f,boolean advance){
  reset();
  session.begin(SystemClock.elapsedRealtime(),advance);
  refresh(f);
  for(int retry:new int[]{350,1000,2000})ui.postDelayed(()->{
   if(session.pending()&&Fetch.active==f&&enabled(f)&&f.getSystemService(PowerManager.class).isInteractive())refresh(f);
  },retry);
 }
 static void reveal(Fetch f){
   if(Fetch.active!=f||!enabled(f)||session.reveal>=0)return;
   if(!f.getSystemService(PowerManager.class).isInteractive())return;
   ui.removeCallbacksAndMessages(null);
   boolean advance=session.advance;
   synchronized(Fetch.class){
    Store s=Fetch.disk(f);
    if(advance&&f.gate.take(true)&&s.count>1){
     File next=s.at(s.head+1);
     Bitmap candidate=decode(next.getPath());
     try{
      if(candidate==null||s.identical())s.discardNext();
      else if(s.next())photo=candidate;
     }catch(java.io.IOException ignored){}
    }
    if(photo==null&&s.current()!=null)photo=decode(s.current().getPath());
    label=s.caption();
   }
   waitingForPhoto=photo==null;
   if(advance||waitingForPhoto)f.fill();
   if(waitingForPhoto)return;
   session.startPhoto(SystemClock.elapsedRealtime());
   // The existing clock is frame zero. Only send the eight changed frames.
   for(int i=1;i<Neon.FRAMES;i++)ui.postDelayed(()->drawIfAwake(f),Neon.frameDelay(i));
   long captionEnd=Neon.FADE+Neon.CAPTION;
   if(!label.isEmpty())ui.postDelayed(()->drawIfAwake(f),captionEnd);
   ui.postDelayed(()->{clockFrame=null;releaseSource();},captionEnd+450);
 }
 static final int TAIL=40;
 static Bitmap green,cyan;
 static Bitmap hand(int len,int color){
  int w=81;
  int[] pixels=new int[w*(len+1+TAIL)];
  for(int y=0;y<=len+TAIL;y++){
   double k=Neon.glow(Math.max(0,1-y/(double)len));
   double tail=Math.max(0,y-len);
   if(k<=0)continue;
   for(int x=-40;x<=40;x++){
    int a=(int)(210*k*Math.exp(-(x*x+tail*tail)/(2*110*k*k)));
    pixels[y*w+x+40]=(a<<24)|(color&0xffffff);
   }
  }
  Bitmap b=Bitmap.createBitmap(w,len+1+TAIL,Bitmap.Config.ARGB_8888);
  b.setPixels(pixels,0,w,0,0,w,len+1+TAIL);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);
  Path path=new Path();path.moveTo(40.5f,0);path.lineTo(45.5f,len);
  path.lineTo(35.5f,len);path.close();
  new Canvas(b).drawPath(path,p);
  return b;
 }
 static void needle(Canvas c,Bitmap b,float angle,Paint p){
  c.save();c.rotate(angle,225,225);c.drawBitmap(b,184.5f,226+TAIL-b.getHeight(),p);c.restore();
 }
 static int cachedStyle;
 static Bitmap atlas;
 Bitmap asset(String id)throws java.io.IOException{
  try(java.io.InputStream stream=getAssets().open("art/"+id+".png")){
   Bitmap b=BitmapFactory.decodeStream(stream);
   if(b==null)throw new java.io.IOException(id);
   return b;
  }
 }
 int loadStyle(int k){
  if(cachedStyle==k&&green!=null)return k;
  if(k>1)try{
   green=asset("arm"+k+"h");cyan=asset("arm"+k+"m");atlas=asset("num"+k);
   return cachedStyle=k;
  }catch(java.io.IOException missing){android.util.Log.w("GWatch","Style unavailable",missing);}
  green=hand(Neon.HOUR,0xffa5ff00);cyan=hand(Neon.MINUTE,0xff00faff);atlas=null;
  return cachedStyle=1;
 }
 static void arm(Canvas c,Bitmap b,float degrees,Paint p){
  c.save();c.rotate(degrees,225,225);c.drawBitmap(b,193,13,p);c.restore();
 }
 static void digits(Canvas c,String time,Paint p){
  int x=162;
  for(int i=0;i<5;i++){
   int d=i==2?10:time.charAt(i)-'0',w=i==2?14:28,y=i>2?40:0;
   c.drawBitmap(atlas,new Rect(d*28,y,d*28+w,y+40),new Rect(x,-7,x+w,33),p);
   x+=w;
  }
 }
 private Hybrid hybrid;
 void clock(Canvas c){
  boolean mixed=Style.mixed(this);
  Calendar now=Calendar.getInstance();
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  p.setTypeface(Typeface.DEFAULT_BOLD);
  String time=String.format(Locale.US,"%02d:%02d",now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE));
  String date=String.format(Locale.US,"%1$td/%1$tm",now);
  String day=Hybrid.weekday(now.get(Calendar.DAY_OF_WEEK),Language.vi());
  int level=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
  String battery=level>=0&&level<=100?level+"%":"";
  if(mixed&&!Style.hands(this)){
   if(hybrid==null)hybrid=new Hybrid();
   try{hybrid.draw(this,c,p,Style.current(this,false),time,day,date,battery);return;}
   catch(java.io.IOException e){android.util.Log.w("GWatch","Missing digit",e);}
  }
  hybrid=null;
  c.save();c.scale(450f/466,450f/466);c.translate(8,8);
  int k=loadStyle(Style.current(this,true));
  p.setColor(Color.WHITE);
  for(int i=1;i<=11;i++){
   c.save();c.rotate(i*30,225,225);
   if(i==6)c.drawRoundRect(222,-8,228,18,3,3,p);
   else if(i%3!=0){
    if(k==2||k==6)c.drawRoundRect(223,-8,227,3,2,2,p);
    else if(k==5){c.rotate(45,225,-1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);c.drawRect(222.5f,-3.5f,227.5f,1.5f,p);p.setStyle(Paint.Style.FILL);}
    else c.drawCircle(225,-5.5f,2.5f,p);
   }
   c.restore();
  }

  int minute=now.get(Calendar.MINUTE);
  float hour=now.get(Calendar.HOUR)*30+minute*.5f;
  if(k==1){needle(c,green,hour,p);needle(c,cyan,minute*6,p);}
  else{arm(c,green,hour,p);arm(c,cyan,minute*6,p);}
  p.setColor(Color.BLACK);c.drawCircle(225,225,11,p);
  if(mixed){
   Hybrid.info(p); // Reset the black hub paint before drawing battery and weekday.
   if(!battery.isEmpty()){
    p.setTextAlign(Paint.Align.LEFT);p.setTextSize(28);
    Rect ink=new Rect();p.getTextBounds(battery,0,battery.length(),ink);
    c.drawText(battery,225-ink.exactCenterX(),Neon.topBaseline(ink.width()/2f,ink.top),p);
   }
   sideLabel(c,p,day,-1);
  }else{
  // 2px requested drop plus a fixed rim allowance per atlas, so digits never jump between minutes.
  int rim=k==1?0:(k==3||k==4)?1:k==5?3:2;
  c.save();c.translate(0,2+rim);
  if(k==1)edge(c,p,time,106,32,0);else digits(c,time,p);
  c.restore();
  Hybrid.info(p);
  if(!battery.isEmpty())sideLabel(c,p,battery,-1);
  }
  Hybrid.info(p);
  sideLabel(c,p,date,1);
  c.restore();
 }
 // Fit each ink box inside a 1px inset circle on the 466px reference dial.
 static void sideLabel(Canvas c,Paint p,String text,int side){
  p.setTextAlign(Paint.Align.LEFT);
  p.setTextSize(28);
  Rect ink=new Rect();
  p.getTextBounds(text,0,text.length(),ink);
  float radius=(float)Math.sqrt(232*232-ink.height()*ink.height()/4f);
  float sx=Math.min(1f,110f/ink.width());
  c.save();
  c.translate(225+side*radius,225);
  c.scale(sx,1);
  c.drawText(text,side<0?-ink.left:-ink.right,-ink.exactCenterY(),p);
  c.restore();
 }
 static void edge(Canvas c,Paint p,String text,float w,float h,int side){
  p.setTextSize(40);Rect r=new Rect();p.getTextBounds(text,0,text.length(),r);
  float d=(float)Math.sqrt(232*232-(side==0?w*w:h*h)/4);
  c.save();c.translate(225+side*(d-w/2),side==0?225-d+h/2:225);
  c.scale(w/r.width(),h/r.height());c.translate(-r.exactCenterX(),-r.exactCenterY());
  if(side!=0)c.drawText(text,0,0,p);
  else{
   p.setColor(0xffa5ff00);c.drawText(text,0,2,0,0,p);
   p.setColor(Color.WHITE);c.drawText(":",p.measureText(text,0,2),0,p);
   p.setColor(0xff00faff);c.drawText(text,3,5,p.measureText(text,0,3),0,p);
  }
  c.restore();
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
  // Slot 3 sits over the digital slot, so both must forward the same tap.
  if(!enabled(this)&&type==ComplicationData.TYPE_LARGE_IMAGE){
   clockFrame=null;hybrid=null;green=cyan=atlas=scratch=null;
   Bitmap clear=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
   m.updateComplicationData(id,new ComplicationData.Builder(type)
     .setLargeImage(Icon.createWithBitmap(clear)).setTapAction(Photos.tap(this)).build());
   return;
  }
  if(!enabled(this)||Fetch.active==null||type!=ComplicationData.TYPE_LARGE_IMAGE){
   clockFrame=null;hybrid=null;green=cyan=atlas=scratch=null;
   m.updateComplicationData(id,new ComplicationData.Builder(ComplicationData.TYPE_NO_DATA).build());return;
  }
  long elapsed=session.elapsed(SystemClock.elapsedRealtime());
  Bitmap src=photo;
  if(src==null&&elapsed>=Neon.HOLD){
   synchronized(Fetch.class){
    Store s=Fetch.disk(this);
    File file=s.current();
    if(file!=null)src=Photos.decodeFrame(file.getPath());
    label=s.caption();
   }
  }
  Bitmap b=Bitmap.createBitmap(450,450,Bitmap.Config.RGB_565);
  Canvas c=new Canvas(b);c.drawColor(Color.BLACK);
  boolean showingPhoto=src!=null&&elapsed>=Neon.HOLD;
  if(!showingPhoto){
   clock(c);
   if(session.wake>=0)clockFrame=b;
  }
  else{
   Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);p.setAlpha(manualUntil>0?255:Neon.alpha(elapsed));
   if(p.getAlpha()<255){
    if(clockFrame!=null)c.drawBitmap(clockFrame,0,0,null);
    else clock(c);
   }else clockFrame=null;
   // Keep the original centered square framing for Analog and Hybrid.
   int side=Math.min(src.getWidth(),src.getHeight());
   int left=(src.getWidth()-side)/2,top=(src.getHeight()-side)/2;
   c.drawBitmap(src,new Rect(left,top,left+side,top+side),new Rect(0,0,450,450),p);
   if(!label.isEmpty())Memory.draw(b,label,manualUntil>0?manualUntil-SystemClock.elapsedRealtime():Neon.HOLD+Neon.FADE+Neon.CAPTION-elapsed,225);
  }
  ComplicationData.Builder data=new ComplicationData.Builder(type).setLargeImage(Icon.createWithBitmap(b));
  data.setTapAction(Photos.tap(this));
  m.updateComplicationData(id,data.build());
  if(showingPhoto&&session.sent>=0&&!marked){Style.photo(this);marked=true;}
  // Start once after submitting the clock, never on SCREEN_ON or repeated refresh.
  Fetch f=Fetch.active;
  if(f!=null&&session.pending()&&getSystemService(PowerManager.class).isInteractive()
     &&session.firstFrame(SystemClock.elapsedRealtime())){
   ui.postDelayed(()->reveal(f),Neon.HOLD);
  }
 }
}
