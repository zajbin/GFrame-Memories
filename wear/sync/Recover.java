package io.github.terry.gframe;
import android.content.*;
import android.os.*;
public class Recover extends BroadcastReceiver {
 static final Handler UI=new Handler(Looper.getMainLooper());
 static Runnable retry;
 static void cancelRetry(){
  if(retry!=null)UI.removeCallbacks(retry);
  retry=null;
 }
 static void send(Context ctx){
 Context c=ctx.getApplicationContext();
 if(retry!=null)UI.removeCallbacks(retry);
 int seq=Photos.delivered;
 retry=new Runnable(){int n=0;public void run(){
 if(Photos.delivered!=seq||(n>0&&!c.getSystemService(PowerManager.class).isInteractive()))return;
 Photos.refresh(c);
 if(n<3)UI.postDelayed(this,new long[]{1200,3500,8000}[n++]);
 }};
 retry.run();
 }
 static void enable(Context c,boolean value){c.getSharedPreferences("service",0).edit().putBoolean("enabled",value).commit();}
 static void resume(Context ctx,boolean manual){
 Context c=ctx.getApplicationContext();
 String url=Photos.prefs(c).getString("url","");
 if(manual){enable(c,true);if(Fetch.active!=null){Fetch.active.retryAt=0;Fetch.active.fill();}}
 if((manual||c.getSharedPreferences("service",0).getBoolean("enabled",false))&&Album.valid(url)&&Fetch.active==null){
 try{c.startForegroundService(new Intent(c,Fetch.class).putExtra("url",url).putExtra("restore",true));}catch(IllegalStateException ignored){}
 }
 send(c);
 }
 public void onReceive(Context c,Intent i){if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())){FaceUpdate.check(c);resume(c,false);}}
}
