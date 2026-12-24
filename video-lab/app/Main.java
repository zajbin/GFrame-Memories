package io.github.terry.videoa;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import java.io.*;
public class Main extends Activity {
 static final String FACE="io.github.terry.videoa.face";
 LinearLayout box;
 boolean installed(){try{return getPackageManager().getPackageInfo(FACE,0)!=null;}catch(Exception e){return false;}}
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 void line(String s,int color){
  TextView v=new TextView(this);v.setTextSize(14);v.setGravity(17);v.setTextColor(color);v.setText(s);box.addView(v,-1,-2);
 }
 void button(String s,Runnable act){
  Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(0xff00151b);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff5bffce));b.setOnClickListener(v->act.run());box.addView(b,-1,-2);
 }
 void draw(String msg){
  box.removeAllViews();line("GWatch Video A",0xff00fbff);
  if(!msg.isEmpty())line(msg,0xffffbb72);
  if(installed()){
   line("Chọn mặt GWatch Video A rồi chạm giữa mặt để phát.",-1);
   button("Phát sau 2 giây",()->{startForegroundService(new Intent(this,Play.class).putExtra("delay",true));finishAffinity();});
   line(getSharedPreferences("test",0).getString("result","360 × 360 · 12 fps · 10 s"),0xffb0ff6e);
   button("Xem lại kết quả",()->draw(""));
  }else{
   line("Mặt thử độc lập · 10 giây", -1);
   button("Cài mặt thử",this::install);
  }
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);ScrollView scroll=new ScrollView(this);box=new LinearLayout(this);box.setOrientation(1);box.setGravity(17);box.setPadding(dp(28),dp(37),dp(28),dp(42));scroll.addView(box);setContentView(scroll);
  Intent i=getIntent();draw("");
  if("result".equals(i.getAction())&&!installed()){
   Intent next=i.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class);
   if(i.getIntExtra(PackageInstaller.EXTRA_STATUS,-1)==PackageInstaller.STATUS_PENDING_USER_ACTION&&next!=null){
    try{startActivityForResult(next,9);}catch(Exception e){draw("Không mở được bộ cài");}
   }else draw("Chưa cài được mặt thử");
  }
 }
 protected void onActivityResult(int r,int code,Intent data){super.onActivityResult(r,code,data);draw(installed()?"":"Chưa cài mặt thử");}
 void install(){
  PackageInstaller pi=getPackageManager().getPackageInstaller();int id=-1;
  try{
   PackageInstaller.SessionParams p=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
   p.setAppPackageName(FACE);p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
   id=pi.createSession(p);
   try(PackageInstaller.Session s=pi.openSession(id)){
    try(InputStream in=getAssets().open("dial.apk");OutputStream out=s.openWrite("base.apk",0,-1)){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);s.fsync(out);}
    PendingIntent cb=PendingIntent.getActivity(this,id,new Intent(this,Main.class).setAction("result").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE);
    s.commit(cb.getIntentSender());
   }
  }catch(Exception e){if(id>=0)try{pi.abandonSession(id);}catch(Exception ignored){}draw("Cài mặt thử qua ADB");}
 }
}
