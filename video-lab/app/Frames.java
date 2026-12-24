package io.github.terry.videoa;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.support.wearable.complications.*;
public class Frames extends ComplicationProviderService {
 static volatile Bitmap frame;
 static volatile int sent;
 static Bitmap last;
 static Bitmap card(Bitmap source,String msg){
  Bitmap b=Bitmap.createBitmap(360,360,Bitmap.Config.RGB_565);
  Canvas c=new Canvas(b);
  c.drawBitmap(source,null,new Rect(0,0,360,360),new Paint(Paint.FILTER_BITMAP_FLAG));
  Paint p=new Paint(3);p.setColor(0xe600070e);c.drawRoundRect(62,260,298,300,20,20,p);
  p.setTextSize(19);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setColor(0xff83ffe0);c.drawText(msg,180,287,p);
  return b;
 }
 static void update(Context c){
  String s="android.support.wearable.complications.";
  c.sendBroadcast(new Intent(s+"ACTION_REQUEST_UPDATE_ALL").setPackage("com.google.android.wearable.app")
   .putExtra(s+"EXTRA_PROVIDER_COMPONENT",new ComponentName(c,Frames.class))
   .putExtra(s+"EXTRA_PENDING_INTENT",PendingIntent.getActivity(c,3,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE)));
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
  if(type!=ComplicationData.TYPE_LARGE_IMAGE){m.noUpdateRequired(id);return;}
  Bitmap b=frame;
  if(b==null)b=card(BitmapFactory.decodeResource(getResources(),getApplicationInfo().icon),"CHẠM ĐỂ PHÁT");
  PendingIntent tap=PendingIntent.getForegroundService(this,1,new Intent(this,Play.class),PendingIntent.FLAG_IMMUTABLE);
  m.updateComplicationData(id,new ComplicationData.Builder(type).setLargeImage(Icon.createWithBitmap(b)).setTapAction(tap).build());
  if(last!=b&&Play.running){sent++;last=b;}
 }
}
