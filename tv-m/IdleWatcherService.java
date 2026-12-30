package io.github.terry.gframetv.m;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.util.Log;
import java.util.*;

// Draft v1.8 (Terry 2026-12-27): Xiaomi locks Accessibility for GFrameTV,
// so this foreground service is the no-accessibility, no-ADB fallback.
// UsageStatsManager tells which app is in front; idle is approximated by
// "foreground app unchanged + no audio playing + no key seen by our own
// activity" for the chosen minutes. Remote presses inside another app
// (e.g. browsing YouTube) are invisible without accessibility, so browsing
// idle can trigger early; the audio guard covers actually watching.
// Overlay permission (SYSTEM_ALERT_WINDOW) exempts the background launch
// of IdleActivity/Main on API 29+. Accessibility (IdleService) remains an
// optional, more accurate path on TVs that allow it.
public class IdleWatcherService extends Service{
 static final String TAG="GFrameTV-Watch";
 static volatile boolean alive;
 static volatile String fgPkg="",reason="not started";
 static volatile long fgSince;
 final Handler h=new Handler(Looper.getMainLooper());
 String lastFg="";long lastFgChange,lastHomeLaunch,kidsLastTick,lastBootLaunch;
 String kidsPrevEff="";
 final Runnable tick=new Runnable(){
  public void run(){
   long delay=5000;
   try{delay=step();}catch(Exception e){reason="error: "+e;}
   h.postDelayed(this,delay);
  }
 };
 long lastFallbackAt;String fallbackFg="";
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent intent,int flags,int startId){
  alive=true;
  NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
  if(Build.VERSION.SDK_INT>=26){
   NotificationChannel ch=new NotificationChannel("idle",
    "GFrameTV Memories",NotificationManager.IMPORTANCE_MIN);
   ch.setShowBadge(false);nm.createNotificationChannel(ch);
  }
  Notification.Builder b=Build.VERSION.SDK_INT>=26
   ?new Notification.Builder(this,"idle"):new Notification.Builder(this);
  boolean vi=getSharedPreferences("Main",0).getBoolean("vietnamese",true);
  b.setContentTitle("GFrameTV Memories")
   .setContentText(vi?"Đang chờ để hiện ảnh khi không dùng remote"
    :"Waiting to show photos when the remote is idle")
   .setSmallIcon(android.R.drawable.ic_menu_gallery)
   .setOngoing(true);
  try{
   if(Build.VERSION.SDK_INT>=34)startForeground(7,b.build(),
    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
   else startForeground(7,b.build());
  }catch(Exception e){Log.w(TAG,"startForeground "+e);}
  if(lastFgChange==0)lastFgChange=System.currentTimeMillis();
  Kids.bootRestore(this); // reboot/process-kill: re-arm grant+alarm
  WakeHome.register(this); // SCREEN_ON home-first (standby wake)
  WakeHome.checkMissedWake(this);
  h.removeCallbacks(tick);h.postDelayed(tick,500);
  return START_STICKY;
 }
 public void onDestroy(){alive=false;h.removeCallbacks(tick);super.onDestroy();}
 static boolean hasUsage(Context c){
  try{
   AppOpsManager ops=(AppOpsManager)c.getSystemService(APP_OPS_SERVICE);
   int mode=ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
    android.os.Process.myUid(),c.getPackageName());
   return mode==AppOpsManager.MODE_ALLOWED;
  }catch(Exception e){return false;}
 }
 String foregroundApp(){
  UsageStatsManager us=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);
  if(us==null)return "";
  long now=System.currentTimeMillis();
  // Tick is 5s; a 30s event window is plenty and far cheaper to scan
  // than the old 120s window on a weak TV.
  // After a reboot the auto-resumed app/input may have come to
  // front minutes before this service started; a 30s window
  // then misses it entirely and the daily-stats fallback can
  // name the wrong package (audit 2026-12-30). Widen the
  // window while uptime is short.
  long win=SystemClock.elapsedRealtime()<600000?600000:30000;
  UsageEvents events=us.queryEvents(now-win,now);
  UsageEvents.Event e=new UsageEvents.Event();
  String fg="";
  while(events.hasNextEvent()){
   events.getNextEvent(e);
   if(e.getEventType()==UsageEvents.Event.MOVE_TO_FOREGROUND
     ||e.getEventType()==UsageEvents.Event.ACTIVITY_RESUMED)
    fg=e.getPackageName();
  }
  if(!fg.isEmpty())return fg;
  // Fallback (daily usage stats) is the expensive query: at most 1/min,
  // cached in between. It only matters when no foreground event arrived.
  if(now-lastFallbackAt<60000)return fallbackFg;
  lastFallbackAt=now;
  List<UsageStats> stats=us.queryUsageStats(
   UsageStatsManager.INTERVAL_DAILY,now-3600000,now);
  long best=0;
  if(stats!=null)for(UsageStats s:stats)
   if(s.getLastTimeUsed()>best){best=s.getLastTimeUsed();fg=s.getPackageName();}
  fallbackFg=fg==null?"":fg;
  return fallbackFg;
 }
 void launch(Class<?> cls,String why){launch(cls,why,"");}
 void launch(Class<?> cls,String why,String prevPkg){
  Log.i(TAG,"launch "+cls.getSimpleName()+": "+why);
  Intent i=new Intent(this,cls);
  if(cls==IdleActivity.class){
   // Screensaver in its OWN task (manifest taskAffinity "...m.idle"):
   // wake removes only that task and the previous app resumes. Before,
   // NEW_TASK|CLEAR_TOP|singleTop could stack it over Main, so any key
   // landed on GFrameTV home instead of the previous app (Terry 21:11).
   i.putExtra("prev_pkg",prevPkg==null?"":prevPkg);
   i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
  }else{
   i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP
    |Intent.FLAG_ACTIVITY_SINGLE_TOP);
  }
  try{startActivity(i);}catch(Exception e){reason="launch blocked: "+e;}
 }
 // Returns next-tick delay. 5s while the Home watcher must react to the
 // stock launcher appearing; slower when the screensaver is up, the
 // watcher is off, or only idle detection is pending far from threshold.
 long step(){
  SharedPreferences p=getSharedPreferences("Main",0);
  // Home-first window (boot/wake): retry pulling Main up even
  // if the idle watcher is off or usage access is missing -
  // foreground unknown still launches (WakeHome.decision).
  // Kids lock page is our own package, so it is never covered;
  // Main clears the window when it reaches the front.
  if(WakeHome.pending(this)){
   String fg0=hasUsage(this)?foregroundApp():"";
   if(fg0.equals(getPackageName()))WakeHome.clear(this);
   else if(WakeHome.tryLaunch(this,fg0,"watcher wake retry")){
    reason="wake home-first: fg="+(fg0.isEmpty()?"?":fg0);
    return 3000;
   }
  }
  if(!p.getBoolean("watcher_on",true)&&!Kids.anyLimit(this)){
   reason="watcher off";
   IdleService.stockReturnReset();return 30000;}
  if(IdleService.idleShowing){
   IdleService.stockReturnReset(); // screensaver covers stock: not continuous
   KidsCountdown.hide();
   // Still watch the foreground (10s cadence, events window only): if
   // the user switches to an external input (HDMI/...) while the
   // screensaver is up, noteForeground wakes it off the input picture —
   // the external remote cannot. Tracking lastFg here also keeps the
   // Home watcher from misreading the wake transition afterwards.
   if(hasUsage(this)){
    String fgNow=foregroundApp();
    if(!fgNow.isEmpty()){
     IdleService.noteForeground(fgNow,getPackageName());
     if(!fgNow.equals(lastFg)){lastFg=fgNow;lastFgChange=System.currentTimeMillis();fgPkg=fgNow;fgSince=lastFgChange;}
    }
   }
   reason="screensaver showing";return 10000;
  }
  if(!hasUsage(this)){reason="no usage-access permission";
   Kids.bootRestore(this); // grant timer/alarm still enforced
   return 15000;}
  String fg=foregroundApp();
  // Publish the observation before the kids section so
  // Kids.observedEff()/expiryFire see this tick's foreground,
  // not the previous change (first tick after boot was "").
  if(!fg.isEmpty()&&!fg.equals(fgPkg)){fgPkg=fg;fgSince=System.currentTimeMillis();}
  long now=System.currentTimeMillis();
  if(IdleService.isSettingsPkg(fg))IdleService.lastSettingsAt=now;
  boolean ota=now<p.getLong("ota_install_until",0)
   ||IdleService.isInstaller(fg,"");
  // Kids limit fallback counting (accessibility path counts in
  // IdleService; never both). External input = tvplayer/inputActive.
  if(Kids.anyLimit(this)){
   String eff=Kids.resolveEff(this,(IdleService.inputActive||IdleService.isTvPlayer(this,fg))?Kids.EXT:fg);
   if(!IdleService.serviceAlive&&KidsCountdown.transientEff(eff)&&!kidsPrevEff.isEmpty())
    eff=kidsPrevEff; // transient reading: app still in front
   if(!IdleService.serviceAlive){
    long elapsed=(kidsLastTick==0||now-kidsLastTick>35000)?0
     :Math.min(30,(now-kidsLastTick)/1000);
    // Credit the interval to the app in front during it (see
    // IdleService) so today's watched total is accurate.
    String credit=kidsPrevEff.isEmpty()?eff:kidsPrevEff;
    String hit=Kids.tick(this,credit,elapsed);
    kidsPrevEff=eff;
    if(hit==null&&!ota)KidsCountdown.update(this,eff);
    else KidsCountdown.hide();
    if(hit!=null&&hit.equals(eff)&&!ota){
     // Lock in place over the app/input (Terry 2026-12-29 06:42),
     // not Home-only; see Kids.lockNow retry/Home fallback.
     Kids.lockNow(this,hit);return 5000;}
    Kids.arm(this,eff,true);
   }else{
    // Accessibility path counts usage; still re-arm the exact
    // expiry timer from here (non-primary: never cancels on a
    // possibly stale usage-stats reading) so enforcement does
    // not depend on one service's tick loop alone.
    Kids.arm(this,eff,false);
   }
  }
  // Carry the sub-second remainder (see IdleService): daily
  // usage must not drift late tick by tick.
  if(kidsLastTick==0||now-kidsLastTick>35000)kidsLastTick=now;
  else kidsLastTick+=Math.min(30,(now-kidsLastTick)/1000)*1000;
  // Cold-boot return (Terry 2026-12-29): the TV booted into the stock
  // launcher although GFrameTV is the set-up Home. BootReceiver flags
  // boot_home_pending; while it is set and uptime is still short, the
  // stock launcher/resolver in front means "boot landed on stock", so
  // bring Main up (retrying every 10s if the background start was
  // blocked). Main clears the flag when it starts; after 5 minutes the
  // flag expires so deliberately opening stock later is never hijacked.
  if(p.getBoolean("boot_home_pending",false)){
   if(fg.equals(getPackageName())
     ||SystemClock.elapsedRealtime()>300000)
    p.edit().remove("boot_home_pending").apply();
   else if(!ota&&p.getBoolean("home_to_gframe",true)
     &&(IdleService.STOCK.contains(fg)||fg.equals("android"))
     &&now-lastBootLaunch>10000){
    lastBootLaunch=now;IdleService.poke();
    reason="boot return: stock launcher "+fg+" -> GFrameTV";
    launch(Main.class,reason);return 5000;
   }
  }
  // Stock launcher in front continuously 5 minutes -> back to
  // GFrameTV (Terry 2026-12-29 07:04), even with no Home press.
  // Shared timer with IdleService; leaving stock cancels it, OTA
  // and home_to_gframe=false (stock restored / uninstall flow)
  // cancel it too. Uninstalled GFrameTV runs no watcher at all.
  if(IdleService.stockReturnDue(fg,getPackageName(),
    p.getBoolean("home_to_gframe",true)&&!ota)){
   lastHomeLaunch=now;IdleService.poke();
   reason="stock launcher 5min return: "+fg+" -> GFrameTV";
   launch(Main.class,reason);return 5000;
  }
  if(!fg.isEmpty()&&!fg.equals(lastFg)){
   String prev=lastFg;lastFg=fg;lastFgChange=now;fgPkg=fg;fgSince=now;
   // Home watcher without accessibility: stock launcher coming to front
   // right after another app means Home was pressed. Never while the
   // screensaver shows or within 4s of it waking: that transition is the
   // screensaver handing the screen back to the previous app, and usage
   // events can lag enough to make it look like prev-app -> stock.
   boolean wakeGrace=IdleService.idleShowing
    ||now-IdleService.idleWakeAt<4000
    ||now<IdleService.recentsSuppressUntil;
   // Back-exit guard (Terry 2026-12-28): stock launcher/resolver
   // appearing right after a BACK press is the user backing out of
   // TV Settings/an app, not Home - do not pull GFrameTV over it.
   // Settings and the TV player as previous foreground never count.
   boolean backExit=now-IdleService.lastBackKeyAt<3000;
   if(!wakeGrace&&!backExit&&!ota&&!IdleService.isInstaller(prev,"")
     &&p.getBoolean("home_to_gframe",true)&&(IdleService.STOCK.contains(fg)||fg.equals("android"))
     &&!prev.isEmpty()&&!IdleService.STOCK.contains(prev)
     &&!prev.equals(getPackageName())
     &&!IdleService.isTvPlayer(prev)
     &&!IdleService.isSettingsPkg(prev)
     &&!(backExit&&now-IdleService.lastSettingsAt<10000)
     &&!IdleService.isSettingsPkg(fg)
     &&!prev.equals("com.android.systemui")
     &&now-lastHomeLaunch>5000){
    lastHomeLaunch=now;IdleService.poke();
    reason="Home watcher: "+prev+" -> "+fg;
    launch(Main.class,reason);return 5000;
   }
  }
  // Watching an external input (HDMI/AV/antenna via the TV-player app):
  // the remote controls the external device and no key reaches the TV,
  // so this is NOT idle — never cover the input with the screensaver
  // (Terry 2026-12-27 21:37). noteForeground pokes the idle clock, so
  // leaving the input restarts the full idle minutes from there. Keep
  // the 5s cadence while the Home watcher is on so Home from the input
  // still reacts promptly.
  if(IdleService.noteForeground(fg,getPackageName())){
   reason="external input in front ("+IdleService.inputWhy+"), idle paused";
   return p.getBoolean("home_to_gframe",true)?5000:15000;
  }
  if(!p.getBoolean("idle_on",true)){reason="idle_on off";
   return p.getBoolean("home_to_gframe",true)?5000:30000;}
  int minutes=p.getInt("idle_minutes",10);if(minutes<=0)minutes=10;
  long lastActive=Math.max(lastFgChange,IdleService.lastInteraction);
  long idleMs=now-lastActive;
  if(idleMs<minutes*60000L){
   reason="idle "+(idleMs/1000)+"s/"+(minutes*60)+"s fg="+(fg.isEmpty()?"?":fg);
   // Home watcher needs the 5s cadence; idle-only can space out.
   if(p.getBoolean("home_to_gframe",true))return 5000;
   return Math.max(5000,Math.min(15000,(minutes*60000L-idleMs)/2));
  }
  if(fg.equals(getPackageName())){reason="GFrameTV in front";return 15000;}
  if(ota){reason="OTA/installer in front";IdleService.poke();return 15000;}
  if(IdleService.isSettingsPkg(fg)){
   reason="Settings in front";return 15000;}
  if(fg.equals("com.android.systemui")){reason="system UI in front";return 15000;}
  AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
  if(am!=null&&am.isMusicActive()){reason="audio playing";return 15000;}
  String link=p.getString("album_v2","");
  if(link==null||link.isEmpty()||!Album.valid(link)){reason="no valid album";return 30000;}
  reason="launching screensaver (usage-stats path)";
  IdleService.idleShowing=true;IdleService.idlePrevPkg=fg;
  launch(IdleActivity.class,reason,fg);
  return 10000;
 }
 static void start(Context c){
  try{
   Intent i=new Intent(c,IdleWatcherService.class);
   if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);
   else c.startService(i);
  }catch(Exception e){Log.w(TAG,"start "+e);}
 }
}
