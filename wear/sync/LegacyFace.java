package io.github.terry.gframe;
import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;
import static io.github.terry.gframe.Fetch.tr;

public final class LegacyFace extends Activity {
 static final String OLD="io.github.terry.gframe.dial";
 static final int NOTICE=142;
 static boolean allowed(long face,long old,boolean trustedNew,boolean trustedOld){
  return face>=43 && old==37 && trustedNew && trustedOld;
 }
 static boolean eligible(Context c){
  try{
   PackageManager pm=c.getPackageManager();
   byte[] cert=new java.math.BigInteger("63d945d97469b948908f970ecb7d678c7a0696dcae2b57936bfce7ea49f8d09f",16).toByteArray();
   return allowed(pm.getPackageInfo(Install.FACE,0).getLongVersionCode(),
    pm.getPackageInfo(OLD,0).getLongVersionCode(),
    pm.checkSignatures(c.getPackageName(),Install.FACE)==PackageManager.SIGNATURE_MATCH,
    pm.hasSigningCertificate(OLD,cert,PackageManager.CERT_INPUT_SHA256));
  }catch(PackageManager.NameNotFoundException|SecurityException e){return false;}
 }
 static boolean needed(Context c){return !FaceUpdate.prefs(c).getBoolean("old37Shown",false)&&eligible(c);}
 static boolean offer(Activity a){
  if(!needed(a))return false;
  a.startActivity(new Intent(a,LegacyFace.class));return true;
 }
 static void notifyReady(Context c){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!needed(c)||!nm.areNotificationsEnabled())return;
  nm.createNotificationChannel(new NotificationChannel(FaceUpdate.CHANNEL,"GWatch Memories",NotificationManager.IMPORTANCE_HIGH));
  PendingIntent tap=PendingIntent.getActivity(c,NOTICE,new Intent(c,LegacyFace.class),PendingIntent.FLAG_IMMUTABLE);
  nm.notify(NOTICE,new Notification.Builder(c,FaceUpdate.CHANNEL).setSmallIcon(c.getApplicationInfo().icon)
   .setContentTitle("GWatch Memories v1.49").setContentText(tr("Đã cập nhật. Gỡ mặt cũ v1.36?","Updated. Remove old face v1.36?"))
   .setAutoCancel(true).setContentIntent(tap).build());
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  getSystemService(NotificationManager.class).cancel(NOTICE);
  if(!eligible(this)){finish();return;}
  FaceUpdate.prefs(this).edit().putBoolean("old37Shown",true).apply();
  new AlertDialog.Builder(this).setTitle("GWatch Memories")
   .setMessage(tr("Đã cài mặt mới. Gỡ riêng mặt cũ v1.36? Album và cài đặt được giữ lại.","New face installed. Remove only the old v1.36 face? Your album and settings stay."))
   .setPositiveButton(tr("Gỡ bản cũ","Remove old"),(d,w)->removeOld())
   .setNegativeButton(tr("Để sau","Later"),null).setOnDismissListener(d->finish()).show();
 }
 private void removeOld(){
  if(!eligible(this))return;
  Uri target=Uri.fromParts("package",OLD,null);
  try{startActivity(new Intent(Intent.ACTION_DELETE,target));return;}
  catch(ActivityNotFoundException|SecurityException ignored){}
  try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,target));}
  catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,tr("Máy không hỗ trợ gỡ trực tiếp","Uninstaller unavailable"),Toast.LENGTH_LONG).show();}
 }
}
