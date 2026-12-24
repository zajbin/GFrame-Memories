package io.github.terry.gframe;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import static io.github.terry.gframe.Fetch.tr;

public class Install extends Activity {
 static final String FACE="io.github.terry.gframe.face";
 static boolean present(Context c){
 try{return c.getPackageManager().getPackageInfo(FACE,0).getLongVersionCode()>=47;}
 catch(PackageManager.NameNotFoundException e){return false;}
 }
 void screen(String msg,String action,Runnable act){
 ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(1);
 int d=(int)(getResources().getDisplayMetrics().density*26);box.setPadding(d,d+15,d,d+15);
 TextView text=new TextView(this);text.setGravity(17);text.setTextSize(14);text.setTextColor(0xff98ffe4);text.setText(msg);box.addView(text,-1,-2);
 if(action!=null){Button b=new Button(this);b.setText(action);b.setAllCaps(false);b.setTextSize(13);b.setOnClickListener(v->{b.setEnabled(false);act.run();});box.addView(b,-1,-2);}
 scroll.addView(box);setContentView(scroll);
 }
 void fallback(){
 screen(tr("Wear OS chưa cài mặt đồng hồ. Có thể xuất tệp để cài qua ADB.","Face not installed. Export for ADB installation."),tr("Xuất cho ADB","Export for ADB"),this::export);
 }
 void export(){
 ContentResolver r=getContentResolver();Uri u=null;
 try{
 ContentValues data=new ContentValues();data.put("_display_name","GWatch-Memories-Dial-1.46.apk");data.put("mime_type","application/vnd.android.package-archive");data.put("relative_path","Download/");data.put("is_pending",1);
 u=r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,data);
 try(OutputStream out=r.openOutputStream(u)){copy(out);}
 data.clear();data.put("is_pending",0);r.update(u,data,null,null);
 String name="GWatch-Memories-Dial-1.46.apk";
 try(android.database.Cursor cursor=r.query(u,new String[]{"_display_name"},null,null,null)){if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);}
 screen(tr("Đã xuất trên đồng hồ","Saved on watch")+"\nDownload/"+name,tr("Đóng","Close"),this::finish);
 }catch(Exception e){if(u!=null)try{r.delete(u,null,null);}catch(Exception ignored){}screen(tr("Không xuất được tệp","Export failed"),"OK",this::finish);}
 }
 void copy(OutputStream out)throws IOException{
 try(InputStream in=getAssets().open("dial.apk")){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
 }
 public void onCreate(Bundle state){
 super.onCreate(state);
 Intent result=getIntent();
 if("export".equals(result.getAction())){export();return;}if(present(this)){done();return;}
 if(result.hasExtra(PackageInstaller.EXTRA_STATUS)){
 int status=result.getIntExtra(PackageInstaller.EXTRA_STATUS,-1);
 if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
 Intent confirm=result.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class);
 if(confirm!=null)try{screen(tr("Xác nhận trên đồng hồ","Confirm installation"),"ADB",this::fallback);startActivityForResult(confirm,9);return;}catch(Exception ignored){}
 }else if(status==PackageInstaller.STATUS_SUCCESS){done();return;}
 fallback();return;
 }
 if(state!=null){fallback();return;}
 screen(tr("Đang mở bộ cài…","Opening installer…"),"ADB",this::fallback);
 PackageInstaller pi=getPackageManager().getPackageInstaller();int id=-1;
 try{
 PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
 params.setAppPackageName(FACE);params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
 id=pi.createSession(params);
 try(PackageInstaller.Session session=pi.openSession(id)){
 try(OutputStream out=session.openWrite("base.apk",0,-1)){copy(out);session.fsync(out);}
 PendingIntent pending=PendingIntent.getActivity(this,id,new Intent(this,Install.class).setAction("result").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE);
 session.commit(pending.getIntentSender());
 }
 }catch(Exception e){if(id>=0)try{pi.abandonSession(id);}catch(Exception ignored){}fallback();}
 }
 void done(){if(!present(this)){fallback();return;}FaceUpdate.clear(this);Recover.resume(this,false);if(LegacyFace.offer(this)){finish();return;}FaceUpdate.askNotifications(this);screen(tr("Đã cài. Hãy chọn GWatch Memories trong danh sách mặt đồng hồ.","Installed. Select GWatch Memories in the watch face picker."),"OK",this::finish);}
 protected void onActivityResult(int r,int c,Intent i){super.onActivityResult(r,c,i);if(present(this))done();else fallback();}
}
