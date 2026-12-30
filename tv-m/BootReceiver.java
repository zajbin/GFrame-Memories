package io.github.terry.gframetv.m;
import android.content.*;
// Draft v1.8: restart the idle/Home watcher after boot (no accessibility).
// Draft after v3.7 (Terry 2026-12-29): cold boot landed on the stock
// launcher, although Home still returned to GFrameTV. If the user
// has explicitly set up Home-to-GFrameTV (home_to_gframe=true;
// restoring the stock launcher sets it false, so that choice is
// respected), flag a one-shot boot return and try to bring Main up
// at once. If the
// background start is blocked, IdleWatcherService/IdleService use the
// flag to pull Main over the stock launcher during the first minutes
// after boot only - never later, when opening stock may be deliberate.
// The old "start with device" HDMI/app choice was removed at Terry's
// request (2026-12-29); this receiver no longer opens any port/app.
public class BootReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
  android.content.SharedPreferences p=c.getSharedPreferences("Main",0);
  // Kids enforcement must restart even if the idle watcher
  // was switched off with the stock-launcher restore.
  if(p.getBoolean("watcher_on",true)||Kids.anyLimit(c))
   IdleWatcherService.start(c);
  Kids.bootRestore(c); // alarms/handlers died with the reboot
  // Cold boot: arm the home-first window (5 min, boot is slow)
  // and try at once; watcher/accessibility retry while armed.
  // Wake-from-standby (the common power-on, no BOOT_COMPLETED)
  // is handled by WakeHome's SCREEN_ON receiver instead.
  // Deliberate stock rollback leaves home_to_gframe=false and
  // WakeHome stays silent.
  if(WakeHome.enabled(c)){
   p.edit().remove("boot_locale_pending")
    .remove("boot_choice").remove("boot_pending").remove("boot_done")
    .remove("boot_app_pkg").remove("boot_app_label").apply();
   WakeHome.arm(c,"boot",WakeHome.BOOT_WINDOW_MS);
   WakeHome.tryLaunch(c,"","boot");
  }
 }
}
