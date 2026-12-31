package io.github.terry.gframetv.m;
import android.content.*;
import java.security.*;
import java.text.SimpleDateFormat;
import java.util.*;
// Kids time limit (Terry 2026-12-28): per-app daily limit, admin PIN
// (salted hash only, never stored in clear), extension grants, and a
// hard math challenge to reset a forgotten PIN. Usage is accumulated
// by IdleService from foreground-package observations (accessibility
// events + its 5s check); no content of other apps is read.
// Honest limit: without Device Owner / device-admin, Android does not
// let an ordinary app fully block system uninstall or a launcher
// change made in TV Settings. We guard our own buttons with the PIN
// and, via IdleService, bounce the system uninstaller / launcher
// chooser back while a PIN is set (best effort, see IdleService).
final class Kids{
 // External input card key (same pkg the tray card uses): HDMI/AV
 // viewing is limitable too, so kids cannot bypass via HDMI.
 static final String EXT="input:external";
 // Limit sentinel: 0 = no limit, ALWAYS = 0 min/day (opening always
 // needs a parent PIN extension), >0 = minutes per day.
 static final int ALWAYS=-1;
 static SharedPreferences p(Context c){return c.getSharedPreferences("Main",0);}
 static boolean hasPin(Context c){return !p(c).getString("kids_pin_hash","").isEmpty();}
 // Master on/off (Terry 2026-12-29 15:52: could not uninstall,
 // guard bounced it like before; deleting the PIN each time is
 // not acceptable). Turning OFF (admin PIN required, inside the
 // PIN-gated dialog) keeps PIN + limits + child profile intact
 // but disables every lock/guard so the app can be uninstalled
 // or the launcher changed; turning back ON restores locking
 // with the same PIN/limits. Default ON for existing installs.
 static boolean enabled(Context c){
  return p(c).getBoolean("kids_enabled",true);}
 static void setEnabled(Context c,boolean on){
  p(c).edit().putBoolean("kids_enabled",on).commit(); // commit: survive power cut
  if(!on){cancelArm();cancelAlarm(c);cancelBootRecheck(c);
   KidsCountdown.hide();}
 }
 // TV Settings is never kids-locked (Terry 2026-12-29): a child may
 // open it freely, e.g. to change Wi-Fi, even with an admin PIN set.
 // Only uninstalling GFrameTV / changing the default launcher stays
 // guarded (Main PIN-gated buttons + IdleService bounce of the real
 // uninstall / launcher-chooser screens). Settings packages follow
 // the same naming rule as IdleService.isSettingsPkg.
 static boolean isTvSettings(String pkg){
  return pkg!=null&&(pkg.equals("com.android.settings")
   ||pkg.endsWith(".settings")||pkg.contains(".settings."));
 }
 // Audit 2026-12-29: the name rule alone is spoofable -- a sideloaded
 // app named e.g. com.foo.settings would be exempt from every limit
 // and could not even be listed. Real TV Settings is a system app;
 // require that wherever a Context is available.
 static boolean isTvSettings(Context c,String pkg){
  if(!isTvSettings(pkg))return false;
  try{return (c.getPackageManager().getApplicationInfo(pkg,0).flags
   &android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0;}
  catch(Exception e){return false;}
 }
 // Corrected clock (audit 2026-12-29): TV Settings is deliberately
 // free for kids (Wi-Fi), which also exposes date/time/timezone.
 // Changing the clock must not reset today's allowance, stretch an
 // extension, or mint a fresh unlock code. Anchor wall time to
 // elapsedRealtime per boot: a wall jump >10 min within the boot is
 // ignored (corrected time keeps advancing in real time), small
 // NTP steps are accepted but never re-anchor, so repeated small
 // rollbacks cannot accumulate. A new boot (BOOT_COUNT change, or
 // elapsedRealtime going backwards on API 23) re-anchors to the
 // wall clock, so a TV off overnight still starts the new day.
 // Residual: setting a fake future date AND rebooting is accepted
 // as the new day (no trusted clock without Device Owner/NTP pin).
 static long now(Context c){
  long wall=System.currentTimeMillis();
  long el=android.os.SystemClock.elapsedRealtime();
  SharedPreferences p=p(c);
  long aw=p.getLong("kids_clock_wall",0),ae=p.getLong("kids_clock_elapsed",-1);
  int boot=-1;
  try{if(android.os.Build.VERSION.SDK_INT>=24)
   boot=android.provider.Settings.Global.getInt(
    c.getContentResolver(),android.provider.Settings.Global.BOOT_COUNT,-1);
  }catch(Exception ignored){}
  int ab=p.getInt("kids_clock_boot",-2);
  if(aw==0||ae<0||el<ae||(boot>=0&&ab>=0&&boot!=ab)){
   // Boot re-anchor clamp (audit 2026-12-30): TV Settings is
   // free, so a fake future date + reboot used to mint a fresh
   // day/allowance/code. Credit at most one day past the last
   // anchored wall time (legit overnight off still works; a
   // longer legit off period converges one day per boot, each
   // with a fresh allowance anyway), and never go backwards.
   if(aw>0){
    if(wall>aw+36*3600000L)wall=aw+24*3600000L;
    else if(wall<aw-600000)wall=aw;
   }
   p.edit().putLong("kids_clock_wall",wall)
    .putLong("kids_clock_elapsed",el).putInt("kids_clock_boot",boot)
    .putString("kids_tz",TimeZone.getDefault().getID()).apply();
   return wall;
  }
  long expected=aw+(el-ae),drift=wall-expected;
  if(Math.abs(drift)<=5000&&el-ae>60000) // normal passage: re-anchor
   p.edit().putLong("kids_clock_wall",wall)
    .putLong("kids_clock_elapsed",el).apply();
  return Math.abs(drift)>600000?expected:wall;
 }
 static TimeZone kidsTz(Context c){
  String id=p(c).getString("kids_tz","");
  return id.isEmpty()?TimeZone.getDefault():TimeZone.getTimeZone(id);
 }
 static SimpleDateFormat fmt(Context c,String pat){
  SimpleDateFormat f=new SimpleDateFormat(pat,Locale.US);
  f.setTimeZone(kidsTz(c));return f;
 }
 // Brute-force throttle (audit 2026-12-29): the circle pad had no
 // attempt limit, so a 4-digit PIN / HHMM code (11 valid codes in
 // 10000) could be guessed by rapid re-entry. 10 consecutive wrong
 // entries lock PIN/code entry for 5 minutes; any success resets.
 // Math-reset failures share the counter (3 wrong answers lock too
 // via recordMathFail). Parent typos never reach 10 in a row.
 static long entryLockedSec(Context c){
  long until=p(c).getLong("kids_fail_until",0)-now(c);
  return until<=0?0:(until+999)/1000;
 }
 static void recordEntryFail(Context c){
  int n=p(c).getInt("kids_fail_count",0)+1;
  SharedPreferences.Editor e=p(c).edit().putInt("kids_fail_count",n);
  if(n>=10)e.putLong("kids_fail_until",now(c)+300000).putInt("kids_fail_count",0);
  e.apply();
 }
 static void recordMathFail(Context c){
  int n=p(c).getInt("kids_fail_count",0)+3;
  SharedPreferences.Editor e=p(c).edit().putInt("kids_fail_count",n);
  if(n>=10)e.putLong("kids_fail_until",now(c)+300000).putInt("kids_fail_count",0);
  e.apply();
 }
 static void recordEntryOk(Context c){
  p(c).edit().remove("kids_fail_count").remove("kids_fail_until").apply();
 }
 static String hash(String salt,String pin){
  try{
   MessageDigest md=MessageDigest.getInstance("SHA-256");
   byte[] b=(salt+":"+pin).getBytes("UTF-8");
   for(int i=0;i<20000;i++)b=md.digest(b);
   StringBuilder s=new StringBuilder();
   for(byte x:b)s.append(String.format("%02x",x));
   return s.toString();
  }catch(Exception e){return "";}
 }
 static void setPin(Context c,String pin){
  byte[] raw=new byte[16];new SecureRandom().nextBytes(raw);
  StringBuilder salt=new StringBuilder();
  for(byte x:raw)salt.append(String.format("%02x",x));
  p(c).edit().putString("kids_pin_salt",salt.toString())
   .putString("kids_pin_hash",hash(salt.toString(),pin))
   .putInt("kids_pin_len",pin.length()).apply();
 }
 // PIN length for auto-submit on the circle pad; 0 = legacy PIN set
 // before lengths were stored (entry then tries each length 4..8).
 static int pinLen(Context c){return p(c).getInt("kids_pin_len",0);}
 static boolean checkPin(Context c,String pin){
  if(!hasPin(c))return false;
  String want=p(c).getString("kids_pin_hash","");
  String got=hash(p(c).getString("kids_pin_salt",""),pin);
  return MessageDigest.isEqual(want.getBytes(),got.getBytes());
 }
 static void clearPin(Context c){
  p(c).edit().remove("kids_pin_hash").remove("kids_pin_salt")
   .remove("kids_pin_len").apply();
 }
 // Child profile for quiz self-extension (Terry 2026-12-29):
 // parent declares name + date of birth inside the PIN-gated
 // kids dialog; questions start one year above the child's
 // age, each correct answer earns +1 minute accumulated in
 // the run (granted via extend() when the child stops or
 // after 5 wrong answers, keeping what was earned).
 static String childName(Context c){return p(c).getString("kids_child_name","");}
 static boolean hasChild(Context c){
  return !childName(c).isEmpty()&&p(c).getInt("kids_child_y",0)>0;}
 static void setChild(Context c,String name,int y,int m,int d){
  p(c).edit().putString("kids_child_name",name)
   .putInt("kids_child_y",y).putInt("kids_child_m",m)
   .putInt("kids_child_d",d).apply();}
 static int childAge(Context c){
  int y=p(c).getInt("kids_child_y",0);if(y<=0)return 0;
  Calendar n=Calendar.getInstance(kidsTz(c));
  n.setTimeInMillis(now(c));
  int age=n.get(Calendar.YEAR)-y;
  int m=p(c).getInt("kids_child_m",1),d=p(c).getInt("kids_child_d",1);
  if(n.get(Calendar.MONTH)+1<m
   ||(n.get(Calendar.MONTH)+1==m&&n.get(Calendar.DAY_OF_MONTH)<d))age--;
  return Math.max(3,Math.min(18,age));}
 static long quizLockedSec(Context c){
  long left=p(c).getLong("kids_quiz_until",0)-now(c);
  return left>0?(left+999)/1000:0;}
 static void recordQuizWrong(Context c){
  int n=p(c).getInt("kids_quiz_wrong",0)+1;
  SharedPreferences.Editor e=p(c).edit().putInt("kids_quiz_wrong",n);
  if(n>=3)e.putLong("kids_quiz_until",now(c)+600000)
   .putInt("kids_quiz_wrong",0);
  e.apply();}
 static void recordQuizOk(Context c){
  p(c).edit().remove("kids_quiz_wrong").remove("kids_quiz_until").apply();}
 static String today(Context c){
  return fmt(c,"yyyyMMdd").format(new Date(now(c)));
 }
 // Default-always (Terry 2026-12-30 23:22): once Kids mode is
 // configured (admin PIN set), EVERY launchable TV app and the
 // external input is "Luôn giới hạn" unless Terry manually set
 // that app to No limit / a daily limit. New apps therefore
 // need no setup to be covered. An explicit stored value --
 // including 0 = manually unlimited -- always wins and is
 // preserved; only the absent-key default changed. Before a
 // PIN exists nothing defaults (fresh install must not lock
 // every app with no parent credential to unlock), and the
 // remove-PIN action clears explicit keys, so defaults stop
 // with the PIN. Exempt: GFrameTV itself, TV Settings, stock
 // launchers (rollback/navigation), SystemUI/resolver and the
 // system installer (OTA) -- locking those would break Home,
 // Wi-Fi setup or updates, not protect viewing.
 static boolean isExempt(Context c,String pkg){
  return pkg==null||pkg.isEmpty()||pkg.equals(c.getPackageName())
   ||pkg.equals("com.android.systemui")||pkg.equals("android")
   ||IdleService.STOCK.contains(pkg)||isTvSettings(c,pkg)
   ||IdleService.isInstaller(pkg,"");
 }
 // Positive-only launchable cache: a package checked before it
 // was installed must not stay "not launchable" forever, so
 // negatives are rechecked; bootRestore clears the cache too.
 private static final java.util.Set<String> launchableCache=
  new java.util.HashSet<String>();
 static boolean launchable(Context c,String pkg){
  if(EXT.equals(pkg))return true;
  if(launchableCache.contains(pkg))return true;
  try{
   boolean ok=c.getPackageManager()
     .getLeanbackLaunchIntentForPackage(pkg)!=null
    ||c.getPackageManager().getLaunchIntentForPackage(pkg)!=null;
   if(ok)launchableCache.add(pkg);
   return ok;
  }catch(Exception e){return false;}
 }
 // Pure default decision, unit-tested in Check.
 static int limitDecision(boolean exempt,boolean hasPin,
   boolean explicit,int stored,boolean launchable){
  if(exempt)return 0;
  if(explicit)return stored; // manual setting, incl. unlimited
  return hasPin&&launchable?ALWAYS:0;
 }
 static boolean hasExplicitLimit(Context c,String pkg){
  return pkg!=null&&p(c).contains("kids_limit_"+pkg);
 }
 static int limitMin(Context c,String pkg){
  boolean explicit=hasExplicitLimit(c,pkg);
  return limitDecision(isExempt(c,pkg),hasPin(c),explicit,
   explicit?p(c).getInt("kids_limit_"+pkg,ALWAYS):0,
   launchable(c,pkg));
 }
 static void setLimitMin(Context c,String pkg,int min){
  SharedPreferences.Editor e=p(c).edit();
  // Store 0 explicitly: absent now means default-always, so
  // removing the key would silently re-limit a manually
  // unlimited app. Exempt packages keep no key at all.
  if(isExempt(c,pkg))e.remove("kids_limit_"+pkg);
  else e.putInt("kids_limit_"+pkg,min);
  // Changing the limit ends any running extension session, so a
  // stale grant cannot keep blocking under the new limit.
  e.remove("kids_ext_"+pkg).remove("kids_ext_expday_"+pkg)
   .remove("kids_ext_paused_"+pkg)
   .remove("kids_ext_paused_day_"+pkg);
  e.commit(); // manual setting must survive a power cut
 }
 static boolean anyLimit(Context c){
  if(!enabled(c))return false;
  if(hasPin(c))return true; // default-always covers every app
  for(String k:p(c).getAll().keySet())
   if(k.startsWith("kids_limit_")
     &&p(c).getInt(k,0)!=0&&!isExempt(c,k.substring(11)))return true;
  return false;
 }
 static long usedSec(Context c,String pkg){
  return p(c).getLong("kids_used_"+today(c)+"_"+pkg,0);
 }
 static long extUntil(Context c,String pkg){
  return p(c).getLong("kids_ext_"+pkg,0);
 }
 // An extension grant is a hard session deadline (Terry
 // 2026-12-29 07:01: admin extended YouTube +1 minute, but no
 // countdown showed and it did not lock after 1 minute -- the
 // daily allowance still left was larger, and remainingSec took
 // max(extension, daily), so the 1-minute grant was invisible).
 // While a grant runs, ITS deadline alone drives remainingSec /
 // countdown / expiry lock; when it passes the app blocks again
 // that day even if daily allowance remains. The expiry day is
 // stored so yesterday's grant never blocks a fresh day.
 // Paused grant (Terry 2026-12-29 07:15): child exits to Home
 // with e.g. 35s left -- the countdown pauses at 35s so the time
 // can be saved for later; re-entering the app resumes from 35s.
 // kids_ext_paused_<pkg> = remaining ms while paused (0/absent =
 // running). Daily-limit time already pauses naturally (tick
 // only credits foreground); only the grant wall deadline needed
 // this. Alarm is cancelled on pause and re-set shifted on resume.
 // Paused-grant expiry (audit 2026-12-30, Terry v3.23: an
 // always-limited app opened normally): pausedMs had NO expiry,
 // so blocked() returned false forever once a grant was paused
 // at Home -- a rest-of-today (DDMM) or 12h grant paused in the
 // evening still opened the app normally the next day/week,
 // contradicting "relocks tomorrow", and the stale paused
 // session also latched sessionPkg/arm() against other apps.
 // Saved time now expires at the end of the grant's deadline
 // day (kids_ext_paused_day_<pkg>, set at first pause and never
 // extended by resume; legacy paused grants fall back to the
 // stored expiry day). Same-day pause/resume is unchanged.
 static boolean pausedValid(long paused,String day,String today){
  return paused>0&&(day==null||day.isEmpty()
   ||today.compareTo(day)<=0);}
 static long pausedMs(Context c,String pkg){
  long raw=p(c).getLong("kids_ext_paused_"+pkg,0);
  String day=p(c).getString("kids_ext_paused_day_"+pkg,"");
  if(day.isEmpty())day=p(c).getString("kids_ext_expday_"+pkg,"");
  return pausedValid(raw,day,today(c))?raw:0;}
 static void pauseGrant(Context c,String pkg){
  if(pkg==null||pkg.isEmpty()||pausedMs(c,pkg)>0)return;
  long left=extUntil(c,pkg)-now(c);if(left<=0)return;
  SharedPreferences.Editor e=p(c).edit()
   .putLong("kids_ext_paused_"+pkg,left);
  if(p(c).getString("kids_ext_paused_day_"+pkg,"").isEmpty()){
   String day=p(c).getString("kids_ext_expday_"+pkg,"");
   e.putString("kids_ext_paused_day_"+pkg,
    day.isEmpty()?today(c):day);}
  e.commit();
  cancelAlarm(c);cancelArm();KidsCountdown.hide();
 }
 static void resumeGrant(Context c,String pkg){
  long left=pausedMs(c,pkg);if(left<=0)return;
  long until=now(c)+left;
  p(c).edit().remove("kids_ext_paused_"+pkg)
   .remove("kids_ext_paused_day_"+pkg)
   .putLong("kids_ext_"+pkg,until)
   .putString("kids_ext_expday_"+pkg,
    fmt(c,"yyyyMMdd").format(new Date(until)))
   .commit();
  scheduleAlarm(c,pkg,until);
  KidsCountdown.grantStarted(c,pkg);
 }
 // Foreground is Home (our Main or stock launcher) while a grant
 // runs -> pause it. Grace 10s after grant: own-package ticks
 // then are the KidsBlock->app reopen transition, not leaving.
 static void pauseIfHome(Context c,String eff){
  String sess=sessionPkg(c);if(sess.isEmpty())return;
  if(!eff.equals(c.getPackageName())
    &&!IdleService.STOCK.contains(eff))return;
  if(now(c)-p(c).getLong("kids_grant_start",0)<10000)return;
  if(IdleService.lastEventClass.contains("KidsBlock"))return;
  pauseGrant(c,sess);
 }
 static long grantBase(Context c,String pkg){
  long paused=pausedMs(c,pkg);
  return paused>0?now(c)+paused:extUntil(c,pkg);}
 static void grantUntil(Context c,String pkg,long until){
  p(c).edit().remove("kids_ext_paused_"+pkg)
   .putLong("kids_ext_"+pkg,until)
   .putString("kids_ext_expday_"+pkg,
    fmt(c,"yyyyMMdd").format(new Date(until)))
   .putString("kids_grant_pkg",pkg)
   .putLong("kids_grant_start",now(c)).commit();
  scheduleAlarm(c,pkg,until);
 }
 // Sticky grant session (Terry 2026-12-29 07:12, v3.10 still
 // broken: +1 minute showed the countdown a few seconds, then it
 // vanished and never locked). The pill/timer were driven by the
 // foreground key each tick reported; one tick reporting anything
 // but the granted package (own package stale from the KidsBlock
 // event, a YouTube variant package, EXT from a stuck inputActive,
 // stock/system flash) hid the pill and cancelled the expiry
 // timer, and nothing ever re-armed it. Now the grant itself is
 // the session: it stays latched until its deadline unless the
 // child is provably in a different real app.
 static String sessionPkg(Context c){
  if(!enabled(c))return "";
  String pkg=p(c).getString("kids_grant_pkg","");
  if(pkg.isEmpty()||limitMin(c,pkg)==0)return "";
  if(pausedMs(c,pkg)>0)return pkg; // paused at Home: still latched
  long until=extUntil(c,pkg);
  // Running, or expired within 2 minutes (lock still owed).
  return until>0&&now(c)<until+120000?pkg:"";
 }
 static boolean aliasMatch(String a,String b){
  if(a==null||b==null)return false;
  // Cross-family (audit 2026-12-30, TizenTube Luon gioi han
  // bypass after reboot): the limit key may be the TizenTube
  // package while the foreground reports a youtube.tv variant
  // (or vice versa); requiring the SAME substring in both
  // never matched, so resolveEff returned the unlimited
  // foreground package and nothing counted or locked once
  // the grant session latch had expired. Any two packages
  // from the YouTube-client family are the same app here.
  String[] fam={"youtube","tizentube","smarttube","smarttubeapp"};
  boolean fa=false,fb=false;
  for(String f:fam){if(a.contains(f))fa=true;if(b.contains(f))fb=true;}
  return fa&&fb;
 }
 // Foreground key -> limited key it should count as. YouTube on
 // TV ships as several packages (youtube.tv, youtube.tvkids,
 // vendor stubs) and the tray/limit key may differ from the
 // package that actually comes to front.
 static String resolveEff(Context c,String eff){
  if(eff==null||eff.isEmpty()||EXT.equals(eff)||isExempt(c,eff))
   return eff;
  // An explicit setting on the foreground package itself wins,
  // including manual unlimited. Without one, the grant session
  // and any explicit alias setting win over the default-always
  // value of this variant -- otherwise a grant given under the
  // tray package (TizenTube) would not unlock the foreground
  // variant (youtube.tv), which now defaults to ALWAYS too.
  if(hasExplicitLimit(c,eff))return eff;
  String sess=sessionPkg(c);
  if(!sess.isEmpty()&&aliasMatch(eff,sess))return sess;
  String unlimitedAlias=null;
  for(String key:p(c).getAll().keySet())
   if(key.startsWith("kids_limit_")){
    String pkg=key.substring(11);
    if(!aliasMatch(eff,pkg))continue;
    if(p(c).getInt(key,0)!=0)return pkg; // limited alias: safest
    unlimitedAlias=pkg; // manual unlimited alias, if no limited one
   }
  return unlimitedAlias!=null?unlimitedAlias:eff;
 }
 // Provably a different real app in front (child really left):
 // launchable, and not own/stock/system/settings/tvplayer/EXT.
 static boolean otherRealApp(Context c,String eff,String sess){
  if(eff==null||eff.isEmpty()||eff.equals(sess)||EXT.equals(eff)
    ||eff.equals(c.getPackageName())||isTvSettings(c,eff)
    ||IdleService.STOCK.contains(eff)||IdleService.isTvPlayer(c,eff)
    ||eff.equals("com.android.systemui")||eff.equals("android"))
   return false;
  try{return c.getPackageManager()
    .getLeanbackLaunchIntentForPackage(eff)!=null
   ||c.getPackageManager().getLaunchIntentForPackage(eff)!=null;}
  catch(Exception e){return false;}
 }
 // Alarm backup: weak TV may kill our process while YouTube
 // plays, taking the handler timer + overlay with it. An alarm
 // at the grant deadline restarts us to lock (KidsAlarmReceiver).
 static void scheduleAlarm(Context c,String pkg,long until){
  try{
   long delay=until-now(c);if(delay<=0)return;
   android.app.AlarmManager am=(android.app.AlarmManager)
    c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
   Intent i=new Intent(c,KidsAlarmReceiver.class);
   i.putExtra("pkg",pkg);
   android.app.PendingIntent pi=android.app.PendingIntent
    .getBroadcast(c,77,i,android.app.PendingIntent.FLAG_UPDATE_CURRENT
     |android.app.PendingIntent.FLAG_IMMUTABLE);
   long at=System.currentTimeMillis()+delay;
   if(android.os.Build.VERSION.SDK_INT>=23)
    am.setExactAndAllowWhileIdle(
     android.app.AlarmManager.RTC_WAKEUP,at,pi);
   else am.setExact(android.app.AlarmManager.RTC_WAKEUP,at,pi);
  }catch(Exception ignored){}
 }
 static void cancelAlarm(Context c){
  try{android.app.AlarmManager am=(android.app.AlarmManager)
    c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
   android.app.PendingIntent pi=android.app.PendingIntent
    .getBroadcast(c,77,new Intent(c,KidsAlarmReceiver.class),
     android.app.PendingIntent.FLAG_UPDATE_CURRENT
      |android.app.PendingIntent.FLAG_IMMUTABLE);
   am.cancel(pi);}catch(Exception ignored){}
 }
 // Boot foreground recheck (Terry 2026-12-30 23:22: bypass
 // mostly right after opening / TV power-on). Separate alarm
 // (request 78) so it never overwrites the grant alarm: it
 // restarts the watcher and locks whatever blocked app/input
 // auto-resumed or was opened before the first watcher /
 // accessibility observation. The receiver retries while the
 // foreground is still unknown in the first minutes after boot.
 static void scheduleBootRecheck(Context c,long delayMs){
  try{
   android.app.AlarmManager am=(android.app.AlarmManager)
    c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
   Intent i=new Intent(c,KidsAlarmReceiver.class);
   i.putExtra("boot_recheck",true);
   android.app.PendingIntent pi=android.app.PendingIntent
    .getBroadcast(c,78,i,android.app.PendingIntent.FLAG_UPDATE_CURRENT
     |android.app.PendingIntent.FLAG_IMMUTABLE);
   long at=System.currentTimeMillis()+Math.max(0,delayMs);
   if(android.os.Build.VERSION.SDK_INT>=23)
    am.setExactAndAllowWhileIdle(
     android.app.AlarmManager.RTC_WAKEUP,at,pi);
   else am.setExact(android.app.AlarmManager.RTC_WAKEUP,at,pi);
  }catch(Exception ignored){}
 }
 static void cancelBootRecheck(Context c){
  try{android.app.AlarmManager am=(android.app.AlarmManager)
    c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
   Intent i=new Intent(c,KidsAlarmReceiver.class);
   i.putExtra("boot_recheck",true);
   android.app.PendingIntent pi=android.app.PendingIntent
    .getBroadcast(c,78,i,android.app.PendingIntent.FLAG_UPDATE_CURRENT
     |android.app.PendingIntent.FLAG_IMMUTABLE);
   am.cancel(pi);}catch(Exception ignored){}
 }
 static void rearmSession(Context c){
  String sess=sessionPkg(c);if(sess.isEmpty())return;
  if(pausedMs(c,sess)>0)return; // paused at Home: do not resume
  if(remainingSec(c,sess)>0){arm(c,sess,false);
   KidsCountdown.grantStarted(c,sess);}
 }
 // Boot restore (audit 2026-12-30, Terry: bypass after TV
 // off/on): alarms and handler timers die at reboot and
 // rearmSession only ran on accessibility connect, which
 // Xiaomi may never grant. Called from BootReceiver and the
 // watcher start: re-arm a running grant + its alarm, and if
 // the grant expired while the TV was off, schedule a near
 // alarm so an auto-resumed app/input locks even before the
 // first watcher tick identifies the foreground. The alarm
 // receiver skips when provably at Home/Settings/stock.
 static void bootRestore(Context c){
  try{
   if(!enabled(c)||!anyLimit(c))return;
   launchableCache.clear(); // re-derive defaults after boot
   now(c); // apply the boot clock clamp before any date math
   // Default-always recheck: an app opened/auto-resumed before
   // any observer identified it must still lock (see above).
   // First minutes after boot only: bootRestore is also called
   // on watcher ticks, and must not alarm forever.
   if(android.os.SystemClock.elapsedRealtime()<180000)
    scheduleBootRecheck(c,5000);
   String sess=sessionPkg(c);
   // sessionPkg drops a grant expired >2 min ago; after a
   // long power-off that is exactly the auto-resume case.
   if(sess.isEmpty())sess=p(c).getString("kids_grant_pkg","");
   if(!sess.isEmpty()&&limitMin(c,sess)!=0&&pausedMs(c,sess)==0){
    if(remainingSec(c,sess)>0){
     scheduleAlarm(c,sess,extUntil(c,sess));arm(c,sess,false);
    }else if(blocked(c,sess)){
     scheduleAlarm(c,sess,now(c)+20000);
    }
   }
  }catch(Exception ignored){}
 }
 static void extend(Context c,String pkg,int minutes){
  long base=Math.max(now(c),grantBase(c,pkg));
  grantUntil(c,pkg,base+minutes*60000L);
 }
 // One-time date unlock (Terry 2026-12-28): a parent can give the
 // child today's DDMM code (e.g. 2812 on 28/12); entering it on the
 // block screen unlocks that app / external input for the REST OF
 // TODAY only and it relocks tomorrow. It never touches the admin
 // PIN or the limits. Implemented as an extension until end of
 // today, so every blocked()/tick()/expiry path behaves as usual
 // (at midnight the extension is over and "Always limited" / a used
 // -up limit blocks again). A longer running extension is kept.
 static String dateCode(Context c){
  return fmt(c,"ddMM").format(new Date(now(c)));
 }
 static boolean isDateCode(Context c,String pin){
  return pin!=null&&pin.length()==4&&pin.equals(dateCode(c));
 }
 static void unlockRestOfToday(Context c,String pkg){
  Calendar end=Calendar.getInstance(kidsTz(c));
  end.setTimeInMillis(now(c));
  end.set(Calendar.HOUR_OF_DAY,23);end.set(Calendar.MINUTE,59);
  end.set(Calendar.SECOND,59);end.set(Calendar.MILLISECOND,999);
  long until=Math.max(grantBase(c,pkg),end.getTimeInMillis());
  grantUntil(c,pkg,until);
 }
 // One-hour unlock (Terry 2026-12-28, shortened 22:41): DDHH
 // (day, hour; e.g. at 21:04 on 28/12 the code is 2821) unlocks
 // that app / external input until the end of this hour (22:00),
 // then it relocks as before. Like the date code it never touches
 // the admin PIN or the limits, and a longer running extension is
 // kept.
 static String hourCode(Context c){
  return fmt(c,"ddHH").format(new Date(now(c)));
 }
 static boolean isHourCode(Context c,String pin){
  return pin!=null&&pin.length()==4&&pin.equals(hourCode(c));
 }
 static void unlockRestOfHour(Context c,String pkg){
  Calendar end=Calendar.getInstance(kidsTz(c));
  end.setTimeInMillis(now(c));
  end.set(Calendar.MINUTE,59);end.set(Calendar.SECOND,59);
  end.set(Calendar.MILLISECOND,999);
  long until=Math.max(grantBase(c,pkg),end.getTimeInMillis());
  grantUntil(c,pkg,until);
 }
 // 15-minute unlock (Terry 2026-12-28, shortened 22:41): HHMM
 // (hour, minute; e.g. at 21:04 the code is 2104) unlocks that
 // app / external input for 15 minutes, then it relocks as
 // before. The minute may be off by +-5: every code for a
 // timestamp from 5 minutes before to 5 minutes after now is
 // accepted (at 21:04 the codes 2059, 2100..2109 work -- the 59
 // code carries the previous hour), so hour rollover is handled
 // by generating candidate codes from real timestamps. Like the
 // date/hour codes it never touches the admin PIN or the limits,
 // and a longer running extension is kept.
 // All three unlock codes are 4 digits now; when one entry
 // matches several, KidsBlock grants the SHORTEST time first
 // (15 minutes, then rest of hour, then rest of today).
 static java.util.List<String> minuteCodes(Context c){
  java.util.List<String> out=new java.util.ArrayList<String>();
  SimpleDateFormat f=fmt(c,"HHmm");
  long now=now(c);
  for(int i=-5;i<=5;i++)out.add(f.format(new Date(now+i*60000L)));
  return out;
 }
 static boolean isMinuteCode(Context c,String pin){
  return pin!=null&&pin.length()==4&&minuteCodes(c).contains(pin);
 }
 static void unlock15Minutes(Context c,String pkg){
  long until=Math.max(grantBase(c,pkg),
   now(c)+15*60000L);
  grantUntil(c,pkg,until);
 }
 // True when pkg has used up today's limit and no extension is running.
 // Pure lock decision, unit-tested in Check. Note PIN state is
 // deliberately NOT an input: a limit locks whether or not a
 // PIN is currently set (limits are only set inside the
 // PIN-gated dialog; clearing the PIN must not unlock apps).
 static boolean blockedDecision(boolean enabled,int lim,long paused,
   long now,long extUntil,String expDay,String today,long usedSec){
  if(!enabled)return false; // master off: nothing locks
  if(lim==0)return false;
  if(paused>0)return false; // saved time, not expired (same day)
  if(now<extUntil)return false;
  // Extension session expired today: relock even if daily
  // allowance remains (the grant was the session deadline).
  if(extUntil>0&&today.equals(expDay))return true;
  if(lim<0)return true; // Luôn giới hạn: always needs an extension.
  return usedSec>=lim*60L;
 }
 static boolean blocked(Context c,String pkg){
  if(isTvSettings(c,pkg))return false; // settings always opens freely
  return blockedDecision(enabled(c),limitMin(c,pkg),pausedMs(c,pkg),
   now(c),extUntil(c,pkg),
   p(c).getString("kids_ext_expday_"+pkg,""),today(c),
   usedSec(c,pkg));
 }
 // Seconds left before pkg blocks, assuming it stays in front;
 // -1 = no limit (or TV Settings, never limited). With an
 // extension running its deadline ALONE counts (never max with
 // the daily allowance left: a +1 minute grant must count down
 // 60->0 and lock at 60s even with hours of daily allowance
 // unused, Terry 2026-12-29 07:01). Daily allowance only drives
 // the countdown when no grant is running.
 static long remainingSec(Context c,String pkg){
  if(!enabled(c))return -1;
  if(pkg==null||isTvSettings(c,pkg))return -1;
  int lim=limitMin(c,pkg);if(lim==0)return -1;
  // Ceil, not floor: the countdown pill must read "1" until the
  // lock lands, not vanish up to a second early (Terry 2026-12-29).
  long paused=pausedMs(c,pkg);
  if(paused>0)return (paused+999)/1000; // frozen while at Home
  long extMs=extUntil(c,pkg)-now(c);
  long ext=extMs<=0?0:(extMs+999)/1000;
  if(extMs>0)return ext; // grant deadline drives countdown/lock
  if(lim<0)return 0;
  long daily=Math.max(0,lim*60L-usedSec(c,pkg));
  return Math.max(Math.max(0,ext),daily);
 }
 // Accumulate foreground time; returns pkg if it just became blocked.
 static String tick(Context c,String fg,long elapsedSec){
  if(!enabled(c))return null; // off: no usage counted either
  if(fg==null||fg.isEmpty()||elapsedSec<=0)return null;
  if(fg.equals(c.getPackageName())||fg.equals("com.android.systemui")
   ||fg.equals("android")||isTvSettings(c,fg))return null;
  if(limitMin(c,fg)==0)return null;
  if(now(c)<extUntil(c,fg)){
   // Extension time does not eat into tomorrow's allowance beyond
   // today: still count it so the block returns when it expires.
  }
  String key="kids_used_"+today(c)+"_"+fg;
  long used=p(c).getLong(key,0)+elapsedSec;
  p(c).edit().putLong(key,used).apply();
  return blocked(c,fg)?fg:null;
 }
 // Exact-expiry lock (Terry 2026-12-29 06:42: a 1-minute extension
 // on YouTube/TizenTube did NOT lock while the app stayed in front;
 // it only locked after leaving and reopening). The 5s usage ticks
 // alone are not enforcement: they only pulled Home, and a dropped
 // background launch left the app playing. Now, while a limited app
 // / external input is in front, one handler timer is armed for the
 // exact remaining time (no polling, no wakelock); at zero the
 // KidsBlock PIN/extension page is launched over the app itself.
 // Re-armed by every usage tick, app/input launch and extension
 // grant, so switching app, a new extension or a limit change
 // moves the deadline. At fire time the real foreground is
 // re-checked: app already gone -> no stray lock page (the blocked
 // state still applies on next open); extension meanwhile -> re-arm.
 private static android.os.Handler expiryH;
 private static android.os.Handler expiryH(){
  if(expiryH==null)expiryH=new android.os.Handler(
   android.os.Looper.getMainLooper());
  return expiryH;
 }
 private static String armedPkg="";private static long armedAt;
 private static Context armedCtx;
 private static final Runnable expiryFire=new Runnable(){
  public void run(){
   Context c=armedCtx;String pkg=armedPkg;
   armedPkg="";armedAt=0;
   if(c==null||pkg.isEmpty())return;
   if(pausedMs(c,pkg)>0)return; // paused at Home, resumes later
   // OTA/installer in front is never locked; re-check shortly.
   if(System.currentTimeMillis()<p(c).getLong("ota_install_until",0)
     ||IdleService.isInstaller(observedFg(),"")){
    armedPkg=pkg;armedCtx=c;armedAt=System.currentTimeMillis()+30000;
    expiryH().postDelayed(this,30000);return;}
   String obs=resolveEff(c,observedEff());
   // Only a provably different real app (or deliberate Home in
   // Main after the grant) means the child left. Stale own-package
   // from the KidsBlock event, stock/system flashes, EXT and
   // YouTube-variant packages are the 07:12 failure: lock anyway.
   if(!pkg.equals(obs)&&otherRealApp(c,obs,pkg))return;
   if(obs.equals(c.getPackageName())
     &&IdleService.lastEventClass.contains("Main")
     &&IdleService.lastEventAt>p(c).getLong("kids_grant_start",0)
       +10000)return;
   if(remainingSec(c,pkg)>5){arm(c,pkg,false);return;} // extended meanwhile
   lockNow(c,pkg);
  }};
 // Foreground as last observed by whichever path is alive:
 // accessibility events first, usage-stats watcher as fallback.
 private static String observedFg(){
  return IdleService.serviceAlive?IdleService.foregroundPkg
   :IdleWatcherService.fgPkg;}
 private static String observedEff(){
  String fg=observedFg();
  return (IdleService.inputActive||IdleService.isTvPlayer(fg))?EXT:fg;}
 // primary=true (accessibility tick): eff is authoritative, leaving
 // to an unlimited app cancels. primary=false (watcher tick while
 // accessibility lives, app/input launch, extension grant): only
 // arm a limited eff, never cancel another path's timer on a
 // possibly stale observation.
 static void arm(Context c,String eff,boolean primary){
  if(!enabled(c)){cancelArm();return;}
  try{
   if(KidsCountdown.transientEff(eff))return; // never cancel on a flash
   eff=resolveEff(c,eff);
   if(primary)pauseIfHome(c,eff);
   String sess=sessionPkg(c);
   // Resume a paused grant whenever the granted app is the
   // effective foreground, primary or not: tray launch
   // (Main.launchApp) and KidsBlock.backToApp arm non-primary,
   // and after a reboot the boot Home return pauses the grant;
   // without this the paused grant never resumed, blocked()
   // stayed false and expiryFire returned on pausedMs forever
   // (audit 2026-12-30, reboot bypass).
   if(!sess.isEmpty()&&eff.equals(sess)&&pausedMs(c,sess)>0)
    resumeGrant(c,sess); // back in the app: countdown continues
   // A blocked app in front locks even when a different grant
   // session is latched/paused (audit 2026-12-30: the sess
   // mismatch return below left e.g. BB Racing unarmed while a
   // TizenTube grant was paused, and tick() credits elapsed=0
   // on its first/restarted tick, so nothing locked it).
   if(blocked(c,eff)){lockNow(c,eff);return;}
   if(!sess.isEmpty()&&!eff.equals(sess)){
    // Grant session latched: a mismatched tick never cancels it;
    // only provably leaving to another real app does.
    if(primary&&otherRealApp(c,eff,sess))cancelArm();
    return;
   }
   if(eff.equals(c.getPackageName())
     ||isTvSettings(c,eff)||remainingSec(c,eff)<0){
    if(primary)cancelArm();return;}
   long rem=remainingSec(c,eff);
   long target=System.currentTimeMillis()+rem*1000L;
   if(eff.equals(armedPkg)&&Math.abs(target-armedAt)<=2000)return;
   cancelArm();
   armedPkg=eff;armedAt=target;armedCtx=c.getApplicationContext();
   expiryH().postDelayed(expiryFire,Math.max(0,rem*1000L));
  }catch(Exception ignored){}
 }
 static void cancelArm(){
  expiryH().removeCallbacks(expiryFire);armedPkg="";armedAt=0;}
 // Lock in place: KidsBlock over the app/input, not just Home.
 // A background startActivity can be silently dropped (BAL), so
 // verify the app actually left the front: retry the lock page
 // once, then fall back to Home (app off screen; reopening it
 // shows KidsBlock as before). Fresh-observation guards keep a
 // stale foreground reading from bouncing a lock page that did land.
 private static String lastLockPkg="";private static long lastLockAt;
 static void lockNow(final Context c,final String pkg){
  if(!enabled(c))return;
  long t=System.currentTimeMillis();
  if(pkg.equals(lastLockPkg)&&t-lastLockAt<2000)return; // no lock loops
  lastLockPkg=pkg;lastLockAt=t;
  cancelArm();KidsCountdown.hide();
  if(EXT.equals(pkg)){IdleService.inputActive=false;IdleService.inputWhy="";}
  final long launchAt=System.currentTimeMillis();
  launchBlock(c,pkg);
  expiryH().postDelayed(new Runnable(){public void run(){
   if(stillFront(pkg,launchAt,false))launchBlock(c,pkg);
  }},2500);
  expiryH().postDelayed(new Runnable(){public void run(){
   if(stillFront(pkg,launchAt,true)){
    android.util.Log.w("GFrameTV-Kids","lock page did not land for "
     +pkg+", falling back to Home");
    Intent i=new Intent(c,Main.class);
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
     |Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    try{c.startActivity(i);}catch(Exception ignored){}
   }
  }},6000);
 }
 private static void launchBlock(Context c,String pkg){
  Intent i=new Intent(c,KidsBlock.class);
  i.putExtra("pkg",pkg);
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
   |Intent.FLAG_ACTIVITY_CLEAR_TOP);
  try{c.startActivity(i);}catch(Exception e){
   android.util.Log.w("GFrameTV-Kids","lock launch failed "+e);}
 }
 private static boolean stillFront(String pkg,long launchAt,boolean last){
  if(!pkg.equals(observedEff()))return false;
  if(IdleService.serviceAlive)
   // KidsBlock coming to front fires an own-package window event;
   // still reading pkg after a fresh event means it never landed.
   return IdleService.lastEventAt>launchAt;
  // Usage-stats path ticks every 5s: by the last check it has had
  // a tick to observe KidsBlock (own package) if it landed.
  return last||IdleWatcherService.fgSince>launchAt;
 }
 // Forgotten-PIN challenge: multi-step arithmetic an adult is expected
 // to solve with help (Terry: "buộc người lớn phải dùng AI để giải").
 // Returns {question, answer}. Numbers are large, mixed operations,
 // exact integer result.
 static String[] mathChallenge(){
  Random r=new Random();
  int a=137+r.nextInt(800),b=23+r.nextInt(70),c2=11+r.nextInt(40);
  int d=1000+r.nextInt(9000),e=7+r.nextInt(20);
  // (a*b + c^3 - d) * e + a  -- keep positive, exact.
  long ans=((long)a*b+(long)c2*c2*c2-d)*e+a;
  String q="( "+a+" × "+b+" + "+c2+"³ − "+d+" ) × "+e+" + "+a+" = ?";
  return new String[]{q,String.valueOf(ans)};
 }
 static String fmtMin(int min,boolean vi){
  if(min<0)return vi?"Luôn giới hạn":"Always limited";
  if(min==0)return vi?"Không giới hạn":"No limit";
  if(min<60)return min+(vi?" phút/ngày":" min/day");
  int h=min/60,m=min%60;
  return h+(vi?" giờ":" h")+(m>0?" "+m+(vi?" phút":" min"):"")+(vi?"/ngày":"/day");
 }
 // "Watched today" statistic for the parent deciding on an
 // extension (Terry 2026-12-29): foreground time of this limited
 // app/input today, accumulated by tick() into kids_used_<date>_*
 // prefs (survives reboot/OTA, new date = new key = reset at
 // midnight, old keys pruned). Time on the KidsBlock page itself
 // never counts (own package is excluded in tick); viewing after
 // an extension keeps adding to the same total.
 static String fmtUsed(long sec,boolean vi){
  long m=sec/60;
  String t;
  if(sec<60)t=sec+(vi?" giây":" s");
  else if(m<60)t=m+(vi?" phút":" min");
  else t=(m/60)+(vi?" giờ ":" h ")+(m%60)+(vi?" phút":" min");
  return (vi?"Hôm nay đã xem: ":"Watched today: ")+t;
 }
 static void pruneOldUsage(Context c){
  String keep="kids_used_"+today(c)+"_";
  SharedPreferences.Editor e=null;
  for(String k:p(c).getAll().keySet())
   if(k.startsWith("kids_used_")&&!k.startsWith(keep)){
    if(e==null)e=p(c).edit();e.remove(k);}
  if(e!=null)e.apply();
 }
}
