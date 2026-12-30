package io.github.terry.gframetv.m;
import android.content.*;
import android.os.*;
import android.util.Log;

// Power-on home return (Terry 2026-12-31): opening the TV often
// lands on the stock launcher; Home then returns to GFrameTV.
// Most "power on" on a TV is wake from standby, NOT a reboot, so
// BOOT_COMPLETED never fires and the old boot-only flag did
// nothing. This helper arms a short "home first" window on every
// wake (SCREEN_ON / USER_PRESENT, dynamically registered -
// neither can be received from the manifest) and on boot, then
// pulls Main to the front, retrying while the window lasts in
// case the first background start is blocked or the stock
// launcher comes up after us. Main clears the window when it
// reaches the front, so retries never pull the user back after
// they have opened an app from GFrameTV. Deliberate stock
// rollback (home_to_gframe=false, set by the restore flow) and
// never-set-up (key absent) are both respected: no window is
// armed at all. OTA/installer in front is never covered.
class WakeHome{
 static final String TAG="GFrameTV-Wake";
 static final long WAKE_WINDOW_MS=90000;   // standby wake
 static final long BOOT_WINDOW_MS=300000;  // cold boot is slow
 static volatile long lastLaunchAt;
 static BroadcastReceiver receiver;
 static boolean enabled(Context c){
  SharedPreferences p=c.getSharedPreferences("Main",0);
  return p.contains("home_to_gframe")
   &&p.getBoolean("home_to_gframe",false);
 }
 static boolean otaActive(Context c){
  return System.currentTimeMillis()
   <c.getSharedPreferences("Main",0).getLong("ota_install_until",0);
 }
 // Pure decision, unit-tested in Check: inside the armed window
 // launch over anything except ourselves (Main/KidsBlock/Idle)
 // and the installer; unknown foreground still launches - do
 // not wait to identify the stock launcher, that wait was the
 // old failure. Outside the window / rollback / OTA: never.
 static boolean decision(boolean enabled,long nowElapsed,
   long untilElapsed,String fg,String ownPkg,boolean ota){
  if(!enabled||ota||untilElapsed<=nowElapsed)return false;
  if(fg!=null&&fg.equals(ownPkg))return false;
  if(IdleService.isInstaller(fg==null?"":fg,""))return false;
  return true;
 }
 static boolean pending(Context c){
  return c.getSharedPreferences("Main",0)
   .getLong("wake_home_until",0)>SystemClock.elapsedRealtime();
 }
 static void arm(Context c,String why,long windowMs){
  if(!enabled(c))return;
  long now=System.currentTimeMillis();
  c.getSharedPreferences("Main",0).edit()
   .putLong("wake_home_until",
     SystemClock.elapsedRealtime()+windowMs)
   .putLong("wake_home_armed_at",now)
   .putBoolean("boot_home_pending",true).apply();
  Log.i(TAG,"armed ("+why+")");
 }
 static void clear(Context c){
  c.getSharedPreferences("Main",0).edit()
   .remove("wake_home_until").remove("boot_home_pending").apply();
 }
 // One launch attempt if the window is armed. fg may be ""
 // (receiver path, foreground unknown). Returns true if a
 // launch was issued. Deduped to one attempt per 3s across
 // receiver/watcher/accessibility paths sharing this process.
 static boolean tryLaunch(Context c,String fg,String why){
  SharedPreferences p=c.getSharedPreferences("Main",0);
  if(!decision(enabled(c),SystemClock.elapsedRealtime(),
      p.getLong("wake_home_until",0),fg,c.getPackageName(),
      otaActive(c)))return false;
  long now=System.currentTimeMillis();
  if(now-lastLaunchAt<3000)return false;
  lastLaunchAt=now;
  Log.i(TAG,"launch Main: "+why+" fg="+(fg==null||fg.isEmpty()?"?":fg));
  Intent i=new Intent(c,Main.class);
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
   |Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  try{c.startActivity(i);return true;}
  catch(Exception e){Log.w(TAG,"launch blocked "+e);return false;}
 }
 // Wake happened while our process was dead: SCREEN_OFF was
 // recorded before the kill, no arm since, screen now on.
 // Called when watcher/accessibility (re)starts.
 static void checkMissedWake(Context c){
  if(!enabled(c)||pending(c))return;
  SharedPreferences p=c.getSharedPreferences("Main",0);
  long offAt=p.getLong("wake_screen_off_at",0);
  if(offAt==0||offAt<=p.getLong("wake_home_armed_at",0))return;
  PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
  boolean on=pm==null||pm.isInteractive();
  if(on&&System.currentTimeMillis()-offAt<3600000){
   arm(c,"missed wake, service restarted",WAKE_WINDOW_MS);
   tryLaunch(c,"","missed wake");
  }
 }
 // Dynamic SCREEN_ON/OFF + USER_PRESENT receiver, registered
 // once per process by whichever service is alive (watcher FGS
 // and/or accessibility). Stays registered for the process
 // life; every event re-checks enabled(), so a deliberate
 // stock rollback silences it without unregistering.
 static void register(final Context c){
  if(receiver!=null)return;
  receiver=new BroadcastReceiver(){
   public void onReceive(Context ctx,Intent i){
    String a=i.getAction();
    if(Intent.ACTION_SCREEN_OFF.equals(a)){
     ctx.getSharedPreferences("Main",0).edit()
      .putLong("wake_screen_off_at",System.currentTimeMillis())
      .remove("wake_home_until").apply();
     return;
    }
    if(!enabled(ctx))return;
    if(Intent.ACTION_USER_PRESENT.equals(a)){
     // Backup path only: USER_PRESENT also follows SCREEN_ON;
     // arm from it only if a screen-off was seen since the
     // last arm, so it cannot re-arm mid-use.
     SharedPreferences p=ctx.getSharedPreferences("Main",0);
     if(p.getLong("wake_screen_off_at",0)
       <=p.getLong("wake_home_armed_at",0))return;
    }
    arm(ctx,a,WAKE_WINDOW_MS);
    // Stock launcher may come up after us, or the first
    // background start may be dropped: retry a few times.
    // Main clears the window on reaching the front, so a
    // retry after the user opened an app does nothing.
    final Context app=ctx.getApplicationContext();
    Handler h=new Handler(Looper.getMainLooper());
    for(final long d:new long[]{600,2500,6000,15000})
     h.postDelayed(()->tryLaunch(app,"","wake retry +"+d+"ms"),d);
    tryLaunch(ctx,"","wake "+a);
   }
  };
  IntentFilter f=new IntentFilter();
  f.addAction(Intent.ACTION_SCREEN_ON);
  f.addAction(Intent.ACTION_SCREEN_OFF);
  f.addAction(Intent.ACTION_USER_PRESENT);
  try{c.getApplicationContext().registerReceiver(receiver,f);}
  catch(Exception e){Log.w(TAG,"register "+e);receiver=null;}
 }
}
