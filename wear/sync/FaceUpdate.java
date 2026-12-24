package io.github.terry.gframe;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import java.io.*;
import static io.github.terry.gframe.Fetch.tr;

public final class FaceUpdate extends BroadcastReceiver {
 static final int ID=141;
 static final String CHANNEL="face_updates";
 static boolean usable(Context c){
  if(Install.present(c))return true;
  try{if(c.getPackageManager().getPackageInfo(Install.FACE,0).getLongVersionCode()>=42)return true;}catch(PackageManager.NameNotFoundException ignored){}
  try{return c.getPackageManager().getPackageInfo("io.github.terry.gframe.dial",0).getLongVersionCode()>=37;}
  catch(PackageManager.NameNotFoundException e){return false;}
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences(CHANNEL,0);}
 static void clear(Context c){
  c.getSystemService(NotificationManager.class).cancel(ID);
  
 }
 static void askNotifications(Activity a){
  if(!a.getSystemService(NotificationManager.class).areNotificationsEnabled()&&!prefs(a).getBoolean("permissionAsked",false)){
   prefs(a).edit().putBoolean("permissionAsked",true).apply();
   a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},141);
  }
 }
 static void prompt(Activity a){
  boolean ota=a instanceof Ota;
  if(Install.present(a)){clear(a);boolean offered=LegacyFace.offer(a);if(ota)a.finish();else if(!offered)askNotifications(a);return;}
  if(!ota&&prefs(a).getInt("asked",0)==50)return;
  prefs(a).edit().putInt("asked",50).apply();
  new AlertDialog.Builder(a).setTitle("GWatch Memories")
   .setMessage(tr("Cài mặt 1.49 rồi chọn GWatch Memories một lần. Album được giữ nguyên.","Install face 1.49 and select GWatch Memories once. Your album is kept."))
   .setPositiveButton(tr("Cập nhật ngay","Update now"),(d,w)->a.startActivity(new Intent(a,Install.class)))
   .setNegativeButton(tr("Để sau","Later"),null).setOnDismissListener(d->{if(ota)a.finish();}).show();
 }
 static void notifyUser(Context c,Intent confirm){
  if(Install.present(c)){clear(c);return;}
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!nm.areNotificationsEnabled())return;
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"GWatch Memories",NotificationManager.IMPORTANCE_HIGH));
  Intent open=confirm==null?new Intent(c,Install.class):confirm;
  PendingIntent tap=PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  String action=tr("Cập nhật ngay","Update now");
  nm.notify(ID,new Notification.Builder(c,CHANNEL).setSmallIcon(c.getApplicationInfo().icon)
   .setContentTitle("GWatch Memories").setContentText(tr("Có mặt đồng hồ mới","New watch face available"))
   .setContentIntent(tap).setAutoCancel(true).addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,action,tap).build()).build());
 }
 static void check(Context c){
  if(Install.present(c)){clear(c);LegacyFace.notifyReady(c);Photos.refresh(c,Style.class);Analog.refresh(c);return;}
  try{
   PackageManager pm=c.getPackageManager();
   pm.getPackageInfo(Install.FACE,0);
   if(c.getPackageName().equals(pm.getInstallSourceInfo(Install.FACE).getInstallingPackageName())
      &&pm.canRequestPackageInstalls()&&c.getSystemService(NotificationManager.class).areNotificationsEnabled()){
    submit(c,pm.getPackageInstaller());return;
   }
  }catch(Exception ignored){}
  notifyUser(c,null);
 }
 static void submit(Context c,PackageInstaller pi)throws IOException{
  PackageInstaller.SessionParams p=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
  p.setAppPackageName(Install.FACE);p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
  int id=pi.createSession(p);boolean sent=false;
  try(PackageInstaller.Session s=pi.openSession(id)){
   try(InputStream in=c.getAssets().open("dial.apk");OutputStream out=s.openWrite("base.apk",0,-1)){
    byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);s.fsync(out);
   }
   PendingIntent cb=PendingIntent.getBroadcast(c,id,new Intent(c,FaceUpdate.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE);
   s.commit(cb.getIntentSender());sent=true;
  }finally{if(!sent)pi.abandonSession(id);}
 }
 public void onReceive(Context c,Intent i){
  int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
  if(status==PackageInstaller.STATUS_SUCCESS){clear(c);LegacyFace.notifyReady(c);Recover.resume(c,false);Photos.refresh(c,Style.class);Analog.refresh(c);}
  else notifyUser(c,status==PackageInstaller.STATUS_PENDING_USER_ACTION?i.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class):null);
 }
}
