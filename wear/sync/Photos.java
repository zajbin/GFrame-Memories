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
 if(n==0&&!p.getString("url","").isEmpty()){m.noUpdateRequired(id);return;}if(n==0||type!=ComplicationData.TYPE_LARGE_IMAGE){m.updateComplicationData(id,new ComplicationData.Builder(ComplicationData.TYPE_EMPTY).build());return;}
 int i=0;
 BitmapFactory.Options o=new BitmapFactory.Options();o.inPreferredConfig=Bitmap.Config.RGB_565;
 Fetch f=Fetch.active;
 boolean staged=f!=null&&f.prepared!=null&&f.preparedHead==Fetch.disk(this).head;
 Bitmap b=staged?f.prepared:BitmapFactory.decodeFile(cur.getPath(),o);
 if(b==null){m.noUpdateRequired(id);if(Fetch.active!=null)Fetch.active.repair(cur);return;}
 Intent intent=new Intent(this,Next.class);
 ComplicationData data=new ComplicationData.Builder(type).setLargeImage(Icon.createWithBitmap(b)).setTapAction(android.app.PendingIntent.getBroadcast(this,0,intent,android.app.PendingIntent.FLAG_IMMUTABLE)).build();
 if(staged&&f.pendingFade&&f.getSystemService(android.os.PowerManager.class).isInteractive()){
  f.pendingFade=false;
  int token=f.ticket;
  Fade.show(this);
  f.main.postDelayed(f.endFade,1080);
  f.main.postDelayed(()->{
   if(f.ticket!=token||f.dead)return;
   try{m.updateComplicationData(id,data);delivered++;}
   catch(RuntimeException ignored){}
   finally{f.prepared=null;Recover.send(f);}
  },420);
  return;
 }
 if(staged&&!f.pendingFade){m.noUpdateRequired(id);return;}
 m.updateComplicationData(id,data);
 delivered++;
 }
 public static class Next extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){Fetch.next();}
 }
}
