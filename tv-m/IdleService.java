package io.github.terry.gframetv.m;
import android.accessibilityservice.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.util.*;

// Draft v1.8: idle screensaver + Home-key handling, no ADB.
// Privacy: canRetrieveWindowContent=false; no content of other apps is read
// or stored. Foreground package is kept in memory only for exclusion and
// the stock-launcher watcher, and shown in settings diagnostics.
public class IdleService extends AccessibilityService{
 static final String TAG="GFrameTV-Idle";
 static volatile long lastInteraction=System.currentTimeMillis();
 static volatile long lastKeyAt,connectedAt,lastHomeLaunchAt;
 // Last BACK press seen (observed, never consumed outside the
 // screensaver). A Back-exit can flash the stock launcher / resolver
 // in front exactly like a Home press; the watchers below must not
 // misread that transition and pull GFrameTV home (Terry 2026-12-28:
 // Back inside TV Settings exited to GFrameTV instead of going back
 // within the settings page).
 static volatile long lastBackKeyAt;
 static volatile int backSuppressCount;
 static volatile long lastSettingsAt;
 static volatile String lastSettingsClass="";
 static boolean isSettingsPkg(String pkg){return pkg!=null&&(pkg.equals("com.android.settings")||pkg.endsWith(".settings")||pkg.contains(".settings."));}
 static volatile long suppressedBackAt;
 static volatile int homeInterceptCount,lastKeyCode,recentsCount;
 // Long-press HOME opens Recents (Terry 2026-12-28): consuming HOME
 // down+up for the short-press intercept also killed the system's
 // long-press Recents. Now short press acts on release, holding
 // >=500ms fires GLOBAL_ACTION_RECENTS instead of going Home.
 static final long HOME_LONG_MS=500;
 static volatile long recentsSuppressUntil;
 static volatile boolean idleShowing,serviceAlive;
 // Package in front when the screensaver launched, and when it last woke.
 // Watchers use idleWakeAt as a grace window so the wake transition back
 // to the previous app is never misread as a Home press (Terry 21:11).
 static volatile String idlePrevPkg="";
 static volatile long idleWakeAt;
 static volatile String foregroundPkg="",blockReason="not connected";
 static volatile String lastEventPkg="",lastEventClass="";
 static volatile long lastEventAt;
 static final Set<String> STOCK=new HashSet<>(Arrays.asList(
  "com.mitv.tvhome","com.xiaomi.mitv.tvhome","com.xiaomi.tvhome",
  "com.google.android.tvlauncher","com.google.android.leanbacklauncher",
  "com.dinhlap.hometv"));
 // External inputs (HDMI/AV/antenna) are displayed by the TV-player app,
 // and the remote in the user's hand controls the EXTERNAL device, so no
 // key ever reaches the TV: idle detection read that as "nobody watching"
 // and covered the HDMI picture with the screensaver, unwakeable from
 // that remote (Terry 2026-12-27 21:37). Rule: while a TV-player package
 // is in front, the input counts as continuously active and the
 // screensaver never launches. Signal = foreground package (accessibility
 // events here, usage-stats in IdleWatcherService), plus an optimistic
 // mark when the user picks an input card in the tray (Main.launchInput).
 // TvInputManager alone cannot say which input is on screen (only which
 // are connected), so it is not used for this. HDMI-CEC keys, when the TV
 // forwards them, already arrive as ordinary key events: onKeyEvent pokes
 // the idle clock and wakes the screensaver with any key, CEC included.
 static final Set<String> TVPLAYER=new HashSet<>(Arrays.asList(
  "com.mitv.tvplayer","com.xiaomi.mitv.tvplayer",
  "com.google.android.tv","com.android.tv"));
 // Stock-launcher return (Terry 2026-12-29 07:04): sometimes the TV
 // is ejected to the stock launcher and stays there. If a stock
 // launcher stays in front continuously for 5 minutes while
 // GFrameTV is still installed and set up as Home (home_to_gframe),
 // bring GFrameTV back without needing a Home press. Leaving to any
 // real app/Settings/GFrameTV cancels the timer; transient system
 // UI/resolver flashes do not. If GFrameTV is uninstalled this code
 // is gone with it; restoring the stock launcher clears
 // home_to_gframe, which also cancels. Shared by both watcher paths
 // (accessibility events here, usage-stats in IdleWatcherService)
 // so the timer is one continuous observation, not two.
 static volatile long stockSince,stockLaunchTry;
 static void stockReturnReset(){stockSince=0;}
 static boolean stockReturnDue(String fg,String ownPkg,boolean enabled){
  if(!enabled){stockSince=0;return false;}
  if(fg==null||fg.isEmpty())return false; // unknown: keep, do not guess
  if(fg.equals("com.android.systemui")||fg.equals("android"))
   return false; // transient overlay/chooser flash, still on stock
  if(fg.equals(ownPkg)||!STOCK.contains(fg)){stockSince=0;return false;}
  long now=System.currentTimeMillis();
  if(stockSince==0){stockSince=now;return false;}
  if(now-stockSince>=300000&&now-stockLaunchTry>=30000){
   stockLaunchTry=now;return true; // retry at most every 30s if blocked
  }
  return false;
 }
 static volatile boolean inputActive;
 static volatile long inputSince;
 static volatile String inputWhy="";
 // Own OTA in progress (Ota.markOta): installer/chooser/stock
 // transitions are our update, never bounce/pull Home/screensaver.
 boolean otaActive(){return System.currentTimeMillis()
  <getSharedPreferences("Main",0).getLong("ota_install_until",0);}
 // Audit 2026-12-29: substring rules were spoofable (any app with
 // "packageinstaller" in its package, or an InstallActivity class,
 // suppressed locking forever; any *.tvplayer counted as HDMI).
 // Installer = known system installer packages only; class hints
 // count only inside them. TV player = known packages; the
 // *.tvplayer suffix counts only for a system app (checked where a
 // Context exists, see isTvPlayer(Context,String)).
 static boolean isInstaller(String pkg,String cls){
  if(pkg==null)return false;
  boolean known=pkg.equals("com.android.packageinstaller")
   ||pkg.equals("com.google.android.packageinstaller")
   ||pkg.equals("com.miui.packageinstaller")
   ||pkg.equals("com.samsung.android.packageinstaller");
  if(!known)return false;
  return cls==null||cls.isEmpty()||cls.contains("PackageInstaller")
   ||cls.contains("InstallStart")||cls.contains("InstallActivity")
   ||cls.contains("Uninstaller")||cls.contains("UninstallActivity");
 }
 static boolean isTvPlayer(String pkg){
  return pkg!=null&&TVPLAYER.contains(pkg);
 }
 static boolean isTvPlayer(Context c,String pkg){
  if(isTvPlayer(pkg))return true;
  if(pkg==null||!pkg.endsWith(".tvplayer"))return false;
  try{return (c.getPackageManager().getApplicationInfo(pkg,0).flags
   &android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0;}
  catch(Exception e){return false;}
 }
 // Tray input card tapped: mark active at once so the idle clock pauses
 // during the switch; foreground events confirm (tvplayer) or clear it.
 static void noteInputLaunched(String label){
  inputActive=true;inputSince=System.currentTimeMillis();
  inputWhy="tray input "+label;poke();
  if(idleShowing)IdleActivity.wake();
 }
 // Feed every foreground-package observation (both watcher paths) here.
 // Returns true while an external input is (still) considered active.
 static boolean noteForeground(String fg,String ownPkg){
  if(fg==null||fg.isEmpty())return inputActive;
  if(isTvPlayer(fg)){
   if(!inputActive){
    inputActive=true;inputSince=System.currentTimeMillis();
    inputWhy="tvplayer in front: "+fg;
    Log.i(TAG,"external input active: "+fg);
   }
   poke(); // watching an input = active, keep the idle clock at zero
   // Screensaver already up and the user switched to HDMI: hand the
   // screen back to the input instead of covering it.
   if(idleShowing)IdleActivity.wake();
   return true;
  }
  if(!inputActive)return false;
  // Transient overlays (input menu, resolver) do not end the input.
  if(fg.equals("com.android.systemui")||fg.equals("android"))return true;
  // Our own package: the screensaver itself, or Home during the switch
  // transition. Only clear after a grace period back at Home.
  if(fg.equals(ownPkg)){
   if(idleShowing)return true;
   if(System.currentTimeMillis()-inputSince<8000)return true;
  }
  inputActive=false;inputWhy="";
  poke(); // idle clock restarts from leaving the input
  Log.i(TAG,"external input ended, fg="+fg);
  return false;
 }
 final Handler h=new Handler(Looper.getMainLooper());
 volatile String foreground="",previousFg="";
 volatile long lastHomeKeyAt,homeDownAt;
 volatile boolean homeLongFired;
 final Runnable homeLong=new Runnable(){public void run(){fireRecents();}};
 volatile boolean bound;
 long kidsLastTick;String kidsPrevEff="";
 final Runnable check=new Runnable(){
  public void run(){
   if(!bound)return;
   long delay=5000;
   try{delay=maybeLaunch();}catch(Exception e){blockReason="error: "+e;}
   // Kids time limit: accumulate foreground app time every check;
   // check at most 5s apart while any limit exists so the block
   // lands promptly. Blocked app -> full-screen PIN/extension page.
   try{
    long now=System.currentTimeMillis();
    if(Kids.anyLimit(IdleService.this)){
     // App already in front when accessibility (re)connected
     // after boot fires no window event: identify it from the
     // active window or it stays uncounted/unlocked (bypass
     // right after TV power-on, Terry 2026-12-30 23:22).
     if(foreground.isEmpty())refreshForeground();
     long elapsed=(kidsLastTick==0||now-kidsLastTick>35000)?0
      :Math.min(30,(now-kidsLastTick)/1000);
     // External input showing (tvplayer in front, incl. switched
     // via TV source key bypassing the tray) counts as Cổng ngoài.
     String eff=Kids.resolveEff(IdleService.this,(inputActive||isTvPlayer(IdleService.this,foreground))?Kids.EXT:foreground);
     // PiP / split-screen (audit 2026-12-29): a limited app visible
     // in a PiP or split window while another app is "foreground"
     // kept playing uncounted and unlocked. If a limited app window
     // is on screen besides the effective one, count/lock that.
     if(Kids.limitMin(IdleService.this,eff)==0||Kids.isTvSettings(IdleService.this,eff)){
      String vis=visibleLimitedPkg();
      if(vis!=null)eff=vis;
     }
     if(KidsCountdown.transientEff(eff)&&!kidsPrevEff.isEmpty())
      eff=kidsPrevEff; // volume/system flash: app still in front
     // Credit the elapsed interval to the app that was in front
     // DURING it, not the one just switched to: today's watched
     // total stays accurate across open/leave cycles.
     String credit=kidsPrevEff.isEmpty()?eff:kidsPrevEff;
     String hit=Kids.tick(IdleService.this,credit,elapsed);
     kidsPrevEff=eff;
     // Countdown pill on the limited app (10m/5m for 30s, last
     // 60s continuous); hidden on expiry/screensaver/OTA.
     if(hit==null&&!idleShowing&&!otaActive())
      KidsCountdown.update(IdleService.this,eff);
     else KidsCountdown.hide();
     if(hit!=null&&hit.equals(eff)&&!otaActive()
       &&!isInstaller(foreground,lastEventClass)){
      // Terry 2026-12-29 06:42: expiry locks in place with the
      // KidsBlock PIN/extension page over the app/input itself
      // (supersedes the 19:51 Home-only return, which left a
      // playing app untouched when the launch was dropped).
      Kids.lockNow(IdleService.this,hit);
     }else{
      // Arm/re-arm the exact-expiry timer for the app in front;
      // leaving to an unlimited app cancels it (primary path).
      // A hit on the app just left needs no page: it is blocked
      // on next open.
      Kids.arm(IdleService.this,eff,true);
     }
     delay=Math.min(delay,5000);
    }
    // Carry the sub-second remainder: resetting to now each tick
    // lost up to a second per tick, so daily usage (and the exact
    // deadline derived from it) drifted late. A long gap (sleep)
    // resets instead of crediting capped time repeatedly.
    if(kidsLastTick==0||now-kidsLastTick>35000)kidsLastTick=now;
    else kidsLastTick+=Math.min(30,(now-kidsLastTick)/1000)*1000;
   }catch(Exception ignored){}
   if(stockSince>0)delay=Math.min(delay,15000);
   h.postDelayed(this,delay);
  }
 };
 static void poke(){lastInteraction=System.currentTimeMillis();}
 protected void onServiceConnected(){
  super.onServiceConnected();
  Kids.rearmSession(this); // process was killed mid-grant: re-latch
  try{
   AccessibilityServiceInfo info=getServiceInfo();
   if(info!=null){
    info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
     // getWindows() (PiP/split detection) returns nothing
     // without this flag (audit 2026-12-30).
     |AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
    info.notificationTimeout=100;
    info.eventTypes|=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
     |AccessibilityEvent.TYPE_WINDOWS_CHANGED;
    setServiceInfo(info);
   }
  }catch(Exception ignored){}
  bound=true;serviceAlive=true;connectedAt=System.currentTimeMillis();poke();
  blockReason="connected, waiting idle";
  Log.i(TAG,"connected");
  Kids.bootRestore(this); // default-always + boot foreground recheck
  WakeHome.register(this); // SCREEN_ON home-first (standby wake)
  WakeHome.checkMissedWake(this);
  refreshForeground(); // lock an already-front blocked app now
  h.removeCallbacks(check);h.postDelayed(check,500);
 }
 public boolean onUnbind(Intent intent){
  bound=false;serviceAlive=false;blockReason="service unbound";
  h.removeCallbacks(check);h.removeCallbacks(homeLong);
  return super.onUnbind(intent);
 }
 public void onDestroy(){bound=false;serviceAlive=false;h.removeCallbacks(check);h.removeCallbacks(homeLong);super.onDestroy();}
 boolean homeToggle(){
  return getSharedPreferences("Main",0).getBoolean("home_to_gframe",true);
 }
 void launchMain(String why){
  long now=System.currentTimeMillis();
  if(now-lastHomeLaunchAt<5000)return;
  lastHomeLaunchAt=now;poke();
  Log.i(TAG,"launch Main: "+why);
  Intent i=new Intent(this,Main.class);
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP
   |Intent.FLAG_ACTIVITY_SINGLE_TOP);
  try{startActivity(i);}catch(Exception e){Log.w(TAG,"launch failed "+e);}
 }
 void fireRecents(){
  if(homeLongFired||idleShowing)return;
  homeLongFired=true;recentsCount++;
  // Recents (systemui/android) coming to front, or the user picking an
  // app/stock launcher from it, must not be misread by either watcher
  // as a Home press for a few seconds.
  recentsSuppressUntil=System.currentTimeMillis()+6000;
  boolean ok=false;
  try{ok=performGlobalAction(GLOBAL_ACTION_RECENTS);}catch(Exception e){}
  Log.i(TAG,"HOME long-press recents #"+recentsCount+" ok="+ok);
 }
 protected boolean onKeyEvent(KeyEvent event){
  poke();lastKeyAt=System.currentTimeMillis();lastKeyCode=event.getKeyCode();
  if(event.getKeyCode()==KeyEvent.KEYCODE_BACK
    &&event.getAction()==KeyEvent.ACTION_DOWN
    &&event.getRepeatCount()==0
    &&lastKeyAt-lastBackKeyAt>=500)
   lastBackKeyAt=lastKeyAt; // observe only, debounced: one physical
   // Back = one timestamp; auto-repeat must not extend the guard
   // window or retrigger watcher handling. Never ours to eat.
  // Stale flag guard: idleShowing with no live IdleActivity (launch
  // blocked / activity already gone) must not swallow keys forever.
  if(idleShowing&&IdleActivity.instance==null)idleShowing=false;
  if(idleShowing){
   // Screensaver is up: ANY key (Home included, short or long) only
   // wakes back to the app that was in front before it. Consume down+up
   // so the press never reaches that app, never triggers the Home
   // intercept and never opens Recents over the wake transition.
   h.removeCallbacks(homeLong);homeDownAt=0;homeLongFired=false;
   if(event.getAction()==KeyEvent.ACTION_DOWN)IdleActivity.wake();
   return true;
  }
  // BACK belongs to the foreground app (TV Settings sub-pages, TV
  // player, any app): never intercept it here. Inside GFrameTV itself
  // Main.dispatchKeyEvent closes the tray/menu; that path is untouched.
  if(event.getKeyCode()==KeyEvent.KEYCODE_BACK)return false;
  if(event.getKeyCode()==KeyEvent.KEYCODE_HOME&&homeToggle()){
   lastHomeKeyAt=lastKeyAt;
   // Short press (<500ms): go GFrameTV Home on RELEASE. Long press
   // (>=500ms): system Recents via performGlobalAction, no Home launch.
   // Both consume down+up so the stock launcher never sees the press.
   if(event.getAction()==KeyEvent.ACTION_DOWN){
    if(event.getRepeatCount()==0){
     homeDownAt=System.currentTimeMillis();homeLongFired=false;
     h.removeCallbacks(homeLong);h.postDelayed(homeLong,HOME_LONG_MS);
    }else if(homeDownAt>0
      &&System.currentTimeMillis()-homeDownAt>=HOME_LONG_MS){
     fireRecents(); // repeat stream proves the hold even if timer lagged
    }
   }else if(event.getAction()==KeyEvent.ACTION_UP){
    h.removeCallbacks(homeLong);
    boolean fired=homeLongFired;
    boolean wasLong=fired
     ||(homeDownAt>0&&System.currentTimeMillis()-homeDownAt>=HOME_LONG_MS);
    homeDownAt=0;
    if(wasLong){
     // Released after the threshold but timer had not fired yet.
     if(!fired)fireRecents();
     homeLongFired=false;
    }else{
     homeInterceptCount++;
     launchMain("HOME key intercept #"+homeInterceptCount);
    }
   }
   return true;
  }
  return false; // other keys are never consumed, only reset idle timer
 }
 public void onAccessibilityEvent(AccessibilityEvent event){
  if(event==null)return;
  CharSequence pkg=event.getPackageName();
  if(pkg==null||pkg.length()==0)return;
  String now=pkg.toString();
  CharSequence cls=event.getClassName();
  String clsName=cls==null?"":cls.toString();
  // Our own countdown overlay fires a window event in our package
  // (TextView class): it must never read as "GFrameTV in front",
  // or the kids tick hides the pill, stops counting usage and
  // cancels the expiry timer while the limited app keeps playing
  // (Terry 2026-12-29 06:46). Only our real activities count.
  if(now.equals(getPackageName())
    &&!clsName.contains("Main")&&!clsName.contains("KidsBlock")
    &&!clsName.contains("IdleActivity")&&!clsName.contains("Ota"))
   return;
  lastEventPkg=now;lastEventAt=System.currentTimeMillis();
  lastEventClass=clsName;
  // External input (HDMI/...): pause idle, and if the screensaver is up
  // while the user switches to an input, wake it off the input picture.
  noteForeground(now,getPackageName());
  stockReturnDue(now,getPackageName(),homeToggle()&&!otaActive()&&!idleShowing);
  if(isSettingsPkg(now)){lastSettingsAt=System.currentTimeMillis();
   lastSettingsClass=lastEventClass;}
  // Kids admin PIN set: bounce the system uninstaller and the
  // launcher chooser back to GFrameTV (best effort - Android gives an
  // ordinary app no true block without Device Owner; our own
  // uninstall/launcher buttons are PIN-gated in Main).
  try{
   if(Kids.enabled(this)&&Kids.hasPin(this)&&!now.equals(getPackageName())&&!otaActive()
     &&System.currentTimeMillis()>getSharedPreferences("Main",0).getLong("kids_guard_ok_until",0)){
    String kcls=lastEventClass==null?"":lastEventClass;
    // ONLY a real uninstall screen. Matching any "packageinstaller"
    // package also matched our own OTA install confirmation and
    // looped staging/back forever (Terry v3.4->v3.5 video).
    // Terry 2026-12-29: after PIN set, Back inside TV Settings
    // exited to GFrameTV, and TV Settings must stay freely usable
    // (Wi-Fi etc.) despite the PIN. See the narrowed guard below.
    boolean backNav=System.currentTimeMillis()-lastBackKeyAt<3000;
    // Terry 2026-12-29: TV Settings itself is NOT locked by the PIN
    // (kids may change Wi-Fi etc. freely). Settings navigation is
    // never bounced; the guard covers ONLY a real uninstall screen
    // and the launcher chooser / default-home page. An uninstall
    // screen hosted by Settings still counts (that is uninstalling,
    // not settings navigation); ordinary Settings pages, Wi-Fi
    // included, never match. Packageinstaller alone is not enough
    // (install confirmations / OTA must pass).
    // Final uninstall confirmation only. A Settings-hosted page
    // whose class merely contains UninstallApp is app-info/settings
    // navigation (bouncing it broke Back, Terry 2026-12-29); the
    // real uninstall step still lands on the system uninstaller.
    boolean uninstaller=kcls.contains("Uninstaller")
     ||kcls.contains("UninstallActivity");
    boolean defaultHome=isSettingsPkg(now)
     &&(kcls.contains("DefaultHome")||kcls.contains("HomeSettings")
      ||kcls.contains("DefaultLauncher"));
    // ResolverActivity is a generic chooser: from ordinary Settings
    // pages (Wi-Fi etc.) it must pass freely. Bounce it only as a
    // launcher chooser: opened from outside Settings, or from a
    // Settings default-home/launcher page. A resolver flash while
    // backing out of Settings is navigation, never a bounce.
    boolean fromSettings=isSettingsPkg(foreground)
     ||System.currentTimeMillis()-lastSettingsAt<10000;
    boolean settingsLauncherPage=lastSettingsClass.contains("Default")
     ||lastSettingsClass.contains("Home")
     ||lastSettingsClass.contains("Launcher");
    boolean chooser=now.equals("android")
     &&kcls.contains("ResolverActivity")&&!backNav
     &&(!fromSettings||settingsLauncherPage);
    if(uninstaller||defaultHome||chooser){
     Log.i(TAG,"kids guard bounce "+now+"/"+kcls);
     performGlobalAction(GLOBAL_ACTION_BACK);
     launchMain("kids guard");
     return;
    }
   }
  }catch(Exception ignored){}
  // Immediate lock (audit 2026-12-29): a blocked app resumed via
  // Recents / stock launcher / voice / deep link previously got up
  // to a tick interval (5s+) of free play before enforcement. A
  // foreground event for a blocked app/input locks at once.
  try{
   String effNow=Kids.resolveEff(this,(inputActive||isTvPlayer(this,now))?Kids.EXT:now);
   if(!now.equals(getPackageName())&&!otaActive()
     &&!isInstaller(now,lastEventClass)
     &&Kids.blocked(this,effNow)){
    Kids.lockNow(this,effNow);
    foreground=now;foregroundPkg=now;return;
   }
  }catch(Exception ignored){}
  // Cold-boot return (Terry 2026-12-29), accessibility path: stock
  // launcher/resolver in front during the first minutes after boot,
  // with BootReceiver's one-shot flag set, is the TV landing on stock
  // - pull GFrameTV up even though no previous app exists yet (the
  // Home watcher below needs a previous app). Main clears the flag.
  // Home-first window armed by boot or wake-from-standby
  // (WakeHome): any foreground except our own/installer is
  // pulled to GFrameTV first, stock launcher included, with
  // no need to identify it. Main clears the window on arrival.
  if(WakeHome.pending(this)){
   if(now.equals(getPackageName()))WakeHome.clear(this);
   else if(WakeHome.tryLaunch(this,now,"wake/boot event")){
    homeInterceptCount++;
    foreground=now;foregroundPkg=now;return;
   }
  }
  // Wake grace: while the screensaver shows, and for 4s after it wakes,
  // foreground transitions are the screensaver coming/going — never Home.
  boolean wakeGrace=idleShowing
   ||System.currentTimeMillis()-idleWakeAt<4000
   ||System.currentTimeMillis()<recentsSuppressUntil;
  // HOME with no default (isDefault=false) opens ResolverActivity in
  // package "android" instead of a stock launcher: treat that as Home.
  boolean backRecent=System.currentTimeMillis()-lastBackKeyAt<3000;
  if(!wakeGrace&&!backRecent&&!otaActive()&&homeToggle()&&now.equals("android")
    &&lastEventClass.contains("ResolverActivity")
    &&!foreground.isEmpty()&&!foreground.equals(getPackageName())
    &&!isTvPlayer(foreground)
    &&!isSettingsPkg(foreground)
    &&System.currentTimeMillis()-lastSettingsAt>=10000
    &&!isInstaller(foreground,"")){
   homeInterceptCount++;launchMain("HOME resolver watcher from "+foreground);
   foreground=now;foregroundPkg=now;return;
  }
  if(now.equals(foreground))return;
  previousFg=foreground;foreground=now;foregroundPkg=now;
  // Watcher fallback: HOME not delivered as a key, but the stock launcher
  // coming to front right after another app (or right after a HOME key)
  // means Home was pressed. Never hijack from Settings/our own app/boot.
  if(!wakeGrace&&homeToggle()&&STOCK.contains(now)&&!now.equals(getPackageName())){
   long t=System.currentTimeMillis();
   boolean afterHomeKey=t-lastHomeKeyAt<3000;
   // Back-exit guard: the stock launcher appearing right after a
   // BACK press is the user backing out of an app/settings page,
   // not pressing Home - never pull GFrameTV over it. Settings and
   // the TV player as previous foreground never count either.
   boolean backExit=t-lastBackKeyAt<3000;
   boolean fromApp=!previousFg.isEmpty()&&!STOCK.contains(previousFg)
    &&!previousFg.equals(getPackageName())
    &&!isTvPlayer(previousFg)
    &&!isSettingsPkg(previousFg)
    &&!(backExit&&t-lastSettingsAt<10000)
    &&!previousFg.equals("com.android.systemui")
    &&!isInstaller(previousFg,"")&&!otaActive();
   if(backExit&&(afterHomeKey||fromApp)){
    // One suppression per physical Back press, however many
    // window events the transition fires.
    if(suppressedBackAt!=lastBackKeyAt){
     suppressedBackAt=lastBackKeyAt;backSuppressCount++;
     Log.i(TAG,"stock watcher suppressed by BACK from "+previousFg
      +" (#"+backSuppressCount+")");
    }
   }else if(afterHomeKey||fromApp){homeInterceptCount++;launchMain("stock launcher watcher from "+previousFg);}
  }
 }
 // Identify the app already in front (no window event fires
 // for it when accessibility reconnects after boot/process
 // kill). Application windows only, focused/active first; our
 // own countdown overlay is not an application window. A
 // blocked app/input locks immediately, same as the event path.
 void refreshForeground(){
  try{
   String found=null,fallback=null;
   java.util.List<android.view.accessibility.AccessibilityWindowInfo> ws=getWindows();
   if(ws!=null)for(android.view.accessibility.AccessibilityWindowInfo w:ws){
    if(w.getType()!=android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)continue;
    android.view.accessibility.AccessibilityNodeInfo root=w.getRoot();
    if(root==null||root.getPackageName()==null)continue;
    String p=root.getPackageName().toString();root.recycle();
    if(fallback==null)fallback=p;
    if(w.isFocused()||w.isActive()){found=p;break;}
   }
   if(found==null)found=fallback;
   if(found==null){
    android.view.accessibility.AccessibilityNodeInfo root=getRootInActiveWindow();
    if(root!=null&&root.getPackageName()!=null){
     found=root.getPackageName().toString();root.recycle();}
   }
   if(found==null||found.isEmpty())return;
   previousFg=foreground;foreground=found;foregroundPkg=found;
   noteForeground(found,getPackageName());
   String eff=Kids.resolveEff(this,
    (inputActive||isTvPlayer(this,found))?Kids.EXT:found);
   if(!found.equals(getPackageName())&&!otaActive()
     &&!isInstaller(found,"")&&Kids.blocked(this,eff))
    Kids.lockNow(this,eff);
  }catch(Exception ignored){}
 }
 // Limited app visible in PiP or split-screen (see kids tick).
 String visibleLimitedPkg(){
  try{
   java.util.List<android.view.accessibility.AccessibilityWindowInfo> ws=getWindows();
   if(ws==null)return null;
   int appWindows=0;String found=null;boolean foundPip=false;
   for(android.view.accessibility.AccessibilityWindowInfo w:ws){
    if(w.getType()!=android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)continue;
    android.view.accessibility.AccessibilityNodeInfo root=w.getRoot();
    if(root==null||root.getPackageName()==null)continue;
    String p=root.getPackageName().toString();root.recycle();
    if(p.equals(getPackageName()))continue;
    appWindows++;
    if(Kids.limitMin(this,p)!=0&&!Kids.isTvSettings(this,p)){
     found=p;
     if(Build.VERSION.SDK_INT>=26&&w.isInPictureInPictureMode())foundPip=true;
    }
   }
   return (foundPip||appWindows>1)?found:null;
  }catch(Exception e){return null;}
 }
 public void onInterrupt(){}
 // Returns the delay until the next check: 5s near the idle threshold,
 // up to 15s when far from it / screensaver showing / feature off, so a
 // weak TV is not woken 12x a minute for nothing. Key events still reset
 // the idle clock instantly; only the launch check is spaced out.
 long maybeLaunch(){
  if(idleShowing)stockReturnReset();
  else if(stockReturnDue(foreground,getPackageName(),
    homeToggle()&&!otaActive())){
   homeInterceptCount++;
   launchMain("stock launcher 5min return from "+foreground);
   blockReason="stock launcher 5min -> GFrameTV";return 5000;
  }
  if(idleShowing){
   // Switched to an external input under the screensaver: uncover it.
   if(inputActive||isTvPlayer(foreground))IdleActivity.wake();
   blockReason="screensaver already showing";return 15000;
  }
  // Watching HDMI/AV/antenna: the remote controls the external device,
  // no key reaches the TV, so never cover the input with the
  // screensaver. poke() keeps the idle clock at zero; leaving the input
  // (noteForeground) restarts the full idle minutes from there.
  if(noteForeground(foreground,getPackageName())){
   blockReason="external input in front ("+inputWhy+"), idle paused";
   return 15000;
  }
  SharedPreferences p=getSharedPreferences("Main",0);
  if(!p.getBoolean("idle_on",true)){blockReason="idle_on pref off";return 30000;}
  int minutes=p.getInt("idle_minutes",10);
  if(minutes<=0)minutes=10;
  long idleMs=System.currentTimeMillis()-lastInteraction;
  if(idleMs<minutes*60000L){
   blockReason="idle "+(idleMs/1000)+"s / "+(minutes*60)+"s";
   long remaining=minutes*60000L-idleMs;
   return Math.max(5000,Math.min(15000,remaining/2));
  }
  String fg=foreground;
  // v1.7 bug: fg stayed empty when the service connected while another app
  // was already in front (no window event until a switch), blocking forever.
  // Unknown foreground now counts as "some other app".
  if(fg.equals(getPackageName())){blockReason="GFrameTV in front";return 15000;}
  if(otaActive()||isInstaller(fg,lastEventClass)){
   blockReason="OTA/installer in front";poke();return 15000;}
  if(isSettingsPkg(fg)){
   blockReason="Settings in front";return 15000;}
  if(fg.equals("com.android.systemui")){blockReason="system UI in front";return 15000;}
  AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
  if(am!=null&&am.isMusicActive()){blockReason="audio playing";return 15000;}
  String link=p.getString("album_v2","");
  if(link==null||link.isEmpty()||!Album.valid(link)){blockReason="no valid album";return 30000;}
  blockReason="launching screensaver";
  Log.i(TAG,"idle launch fg="+fg);
  idleShowing=true;idlePrevPkg=fg;
  Intent i=new Intent(this,IdleActivity.class);
  i.putExtra("prev_pkg",fg);
  // Own task (manifest taskAffinity "...m.idle") + CLEAR_TASK: the
  // screensaver never stacks on Main, so wake reveals fg's task again.
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
  startActivity(i);
  return 15000;
 }
}
