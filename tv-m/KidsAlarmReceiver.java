package io.github.terry.gframetv.m;
import android.content.*;
// Grant-deadline alarm (see Kids.scheduleAlarm): if the weak TV
// killed our process while the limited app played, this restarts
// us at zero to lock. Skips only when provably in another app.
// Boot-recheck alarm (Kids.scheduleBootRecheck): after TV
// power-on, restart the watcher and lock a blocked app/input
// that auto-resumed or opened before the first observation;
// retry while the foreground is still unknown (first minutes).
public class KidsAlarmReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
  if(i!=null&&i.getBooleanExtra("boot_recheck",false)){
   if(!Kids.enabled(c)||!Kids.anyLimit(c))return;
   IdleWatcherService.start(c);
   String raw=IdleService.serviceAlive
    ?IdleService.foregroundPkg:IdleWatcherService.fgPkg;
   String eff=Kids.resolveEff(c,
    (IdleService.inputActive||IdleService.isTvPlayer(c,raw))
     ?Kids.EXT:raw);
   if(Kids.blocked(c,eff)){Kids.lockNow(c,eff);return;}
   boolean unknown=raw==null||raw.isEmpty()
    ||raw.equals("com.android.systemui")||raw.equals("android");
   if(unknown&&android.os.SystemClock.elapsedRealtime()<180000)
    Kids.scheduleBootRecheck(c,10000);
   return;
  }
  String pkg=i==null?"":i.getStringExtra("pkg");
  if(pkg==null||pkg.isEmpty())pkg=Kids.sessionPkg(c);
  if(pkg.isEmpty()||!Kids.blocked(c,pkg))return;
  String obs=Kids.resolveEff(c,IdleService.serviceAlive
   ?IdleService.foregroundPkg:IdleWatcherService.fgPkg);
  if(!pkg.equals(obs)&&Kids.otherRealApp(c,obs,pkg))return;
  // Provably at Home/Settings/stock: no lock page over Home
  // (boot-restore alarm for a grant that expired while off).
  if(obs.equals(c.getPackageName())||IdleService.STOCK.contains(obs)
    ||Kids.isTvSettings(c,obs))return;
  Kids.lockNow(c,pkg);
 }
}
