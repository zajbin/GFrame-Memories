package io.github.terry.gframetv.m;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.JSONObject;

public class Ota extends Activity {
 static final String REPO="zajbin/GFrame-Memories";
 static boolean watch(Context c){return c.getPackageName().endsWith(".sync");}
 static SharedPreferences state(Context c){return c.getSharedPreferences("updates",0);}
 static String hint(Context c){
  return state(c).getInt("code",0)>current(c)?" · v"+state(c).getString("name",""):"";
 }
 static int current(Context c){
  try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}
  catch(Exception e){return Integer.MAX_VALUE;}
 }
 static void transfer(Network net,String url,OutputStream out,int limit)throws IOException{
  URL u=new URL(url);
  HttpURLConnection h=(HttpURLConnection)(net==null?u.openConnection():net.openConnection(u));
  h.setConnectTimeout(10000);h.setReadTimeout(20000);h.setUseCaches(false);
  try{
   int rc=h.getResponseCode();
   if(rc!=200||!"https".equals(h.getURL().getProtocol()))throw new IOException("HTTP "+rc+" "+h.getURL().getHost());
   try(InputStream in=h.getInputStream()){
    byte[] b=new byte[8192];int n;
    while((n=in.read(b))!=-1){
     if((limit-=n)<0)throw new IOException("file too large");
     out.write(b,0,n);
    }
   }
  }finally{h.disconnect();}
 }
 static JSONObject latest(Context c,Network n)throws Exception{
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  transfer(n,"https://raw.githubusercontent.com/"+REPO+"/main/updates/tv-m.json",buf,16384);
  JSONObject j=new JSONObject(buf.toString("UTF-8"));
  String name=j.getString("versionName");
  if(!name.matches("[0-9]{1,5}[.][0-9]{1,5}")||!j.getString("sha256").matches("[a-f0-9]{64}"))throw new IOException();
  state(c).edit().putLong("last",System.currentTimeMillis()).putString("name",name).putInt("code",j.getInt("versionCode")).apply();
  return j;
 }
 static void auto(Context c,Network n){
  Context app=c.getApplicationContext();
  if(System.currentTimeMillis()-state(app).getLong("last",0)<86400000L)return;
  Runnable r=()->{try{latest(app,n);}catch(Exception ignored){}};
  if(n==null)new Thread(r).start();else r.run();
 }
 static void open(Activity a,boolean vi){a.startActivity(new Intent(a,Ota.class).putExtra("vi",vi));}
 boolean vi;
 String tr(String en,String vn){return vi?vn:en;}
 Network wifi;
 ConnectivityManager cm;
 ConnectivityManager.NetworkCallback callback;
 static final int LIME=0xffaeff62,CYAN=0xff00f4ff,BG=0xff050807,PANEL=0xff101315;
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int fill,boolean focus){
  GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(16)); // unified CORNER_DP (Main)
  d.setStroke(dp(focus?3:1),focus?LIME:0xff30363a);return d;
 }
 Button tvButton(String text,boolean primary,Runnable f){
  Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(18);
  b.setTextColor(primary?0xff04140a:Color.WHITE);b.setFocusable(true);b.setFocusableInTouchMode(true);
  b.setMinHeight(dp(56));b.setPadding(dp(28),dp(12),dp(28),dp(12));
  int fill=primary?LIME:PANEL;b.setBackground(box(fill,false));
  b.setOnFocusChangeListener((v,has)->b.setBackground(box(fill,has)));
  b.setOnClickListener(v->f.run());return b;
 }
 void screen(String title,String body,String a1,Runnable f1,String a2,Runnable f2){
  if(isFinishing()||isDestroyed())return;
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setGravity(17);
  l.setBackgroundColor(BG);
  int padX=Math.max(dp(64),getResources().getDisplayMetrics().widthPixels/7);
  int padY=Math.max(dp(48),getResources().getDisplayMetrics().heightPixels/8);
  l.setPadding(padX,padY,padX,padY);
  TextView t=new TextView(this);t.setGravity(17);t.setText(title);t.setTextSize(22);
  t.setTextColor(Color.WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);l.addView(t);
  if(body!=null&&!body.isEmpty()){
   TextView m=new TextView(this);m.setGravity(17);m.setText(body);m.setTextSize(17);
   m.setTextColor(0xffd7e0da);m.setPadding(0,dp(16),0,0);l.addView(m);
  }
  Button first=null;
  if(f1!=null){first=tvButton(a1,true,f1);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.topMargin=dp(32);p.gravity=17;
   l.addView(first,p);}
  if(f2!=null){Button b=tvButton(a2,false,f2);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.topMargin=dp(16);p.gravity=17;
   l.addView(b,p);
   if(first!=null){first.setNextFocusDownId(b.getId()==View.NO_ID?View.generateViewId():b.getId());
    if(b.getId()==View.NO_ID)b.setId(first.getNextFocusDownId());
    b.setNextFocusUpId(first.getId()==View.NO_ID?View.generateViewId():first.getId());
    if(first.getId()==View.NO_ID)first.setId(b.getNextFocusUpId());}}
  setContentView(l);
  if(first!=null){Button focus=first;focus.post(focus::requestFocus);}
 }
 void screen(String msg,String action,Runnable f){screen(msg,null,action,f,null,null);}
 public boolean dispatchKeyEvent(KeyEvent e){
  if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_A){
   View v=getCurrentFocus();
   if(v instanceof Button){((Button)v).performClick();return true;}
  }
  return super.dispatchKeyEvent(e);
 }
 void error(String detail){
  Log.e("GFrameTV-Ota",detail);
  screen(tr("Update failed. Check Wi-Fi and installation permissions.","Cập nhật chưa thành công. Kiểm tra Wi-Fi và quyền cài đặt."),
   detail,"OK",this::finish,null,null);
 }
 void error(){error(tr("Unknown stage","Không rõ giai đoạn"));}
 String stage(String en,String vn,Exception e){
  String m=e.getMessage();return tr(en,vn)+": "+e.getClass().getSimpleName()+(m==null||m.isEmpty()?"":" - "+m);
 }
 File apkFile(){return new File(getCacheDir(),"update.apk");}
 boolean fallbackTried;
 // Own-OTA window: IdleService kids guard must never bounce the
 // system installer / pull Home while we update ourselves (v3.4->v3.5
 // loop: guard matched any "packageinstaller" package, sent BACK +
 // launchMain, staging restarted forever). 10 min, refreshed at each
 // install step; process death during install leaves it to expire.
 void markOta(){getSharedPreferences("Main",0).edit()
  .putLong("ota_install_until",System.currentTimeMillis()+600000).apply();}
 void clearOta(){getSharedPreferences("Main",0).edit()
  .remove("ota_install_until").apply();}
 void fallbackInstall(String why){
  markOta();
  File f=apkFile();
  if(fallbackTried||!f.exists()||f.length()==0){error(why);return;}
  fallbackTried=true;Log.w("GFrameTV-Ota","PackageInstaller failed ("+why+"), falling back to system installer");
  try{
   Intent i=new Intent(Intent.ACTION_VIEW);
   i.setDataAndType(ApkProvider.uri(),"application/vnd.android.package-archive");
   i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
   startActivity(i);
   screen(tr("Installing…","Đang cài đặt…"),
    tr("Confirm the installation in the system window.","Xác nhận cài đặt trong cửa sổ hệ thống."),
    "OK",this::finish,null,null);
  }catch(Exception e){error(stage("System installer","Trình cài đặt hệ thống",e)+" ("+why+")");}
 }
 boolean handleResult(Intent i){
  if(!"ota.result".equals(i.getAction()))return false;
  vi=i.getBooleanExtra("vi",vi);
  int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,1);
  String msg=i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
  Log.i("GFrameTV-Ota","install result status="+status+" "+msg);
  if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
   markOta();
   try{startActivity((Intent)i.getParcelableExtra(Intent.EXTRA_INTENT));}
   catch(Exception e){fallbackInstall(stage("Confirmation window","Cửa sổ xác nhận",e));}
  }else if(status==PackageInstaller.STATUS_SUCCESS){
   clearOta();apkFile().delete();finish();
  }else{
   fallbackInstall(tr("Install","Cài đặt")+": "+tr("status","trạng thái")+" "+status+(msg==null?"":" - "+msg));
  }
  return true;
 }
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleResult(i);}
 protected void onCreate(Bundle b){
  super.onCreate(b);Intent i=getIntent();vi=i.getBooleanExtra("vi",false);
  if(handleResult(i))return;
  apkFile().delete();
  screen(tr("Checking GitHub…","Đang kiểm tra GitHub…"),null,null);
  if(!watch(this)){check();return;}
  cm=getSystemService(ConnectivityManager.class);
  callback=new ConnectivityManager.NetworkCallback(){
   public void onAvailable(Network n){runOnUiThread(()->{if(wifi==null&&!isDestroyed()){wifi=n;check();}});}
   public void onUnavailable(){runOnUiThread(()->error());}
  };
  try{cm.requestNetwork(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),callback,20000);}
  catch(Exception e){error();}
 }
 protected void onDestroy(){
  if(callback!=null)try{cm.unregisterNetworkCallback(callback);}catch(Exception ignored){}
  super.onDestroy();
 }
 void check(){
  new Thread(()->{
   try{
    JSONObject j=latest(this,wifi);int code=j.getInt("versionCode");String name=j.getString("versionName");
    runOnUiThread(()->{
     if(code<=current(this))screen(tr("Up to date","Đang dùng bản mới nhất")+" · v"+name,null,"OK",this::finish,null,null);
     else screen("GFrameTV Memories v"+name,
      tr("A new version is ready to install.","Đã có bản mới sẵn sàng cài đặt."),
      tr("Update","Cập nhật"),()->download(j),tr("Later","Để sau"),this::finish);
    });
   }catch(Exception e){runOnUiThread(()->error(stage("Check for updates","Kiểm tra cập nhật",e)));}
  }).start();
 }
 JSONObject pending;
 boolean canInstall(){return Build.VERSION.SDK_INT<26||getPackageManager().canRequestPackageInstalls();}
 void permissionScreen(){
  screen(tr("Installation permission needed","Cần quyền cài ứng dụng"),
   tr("To update itself, GFrameTV Memories needs permission to install apps on this TV. Choose Allow installation, turn the permission on, then press Back — the update will continue by itself.",
      "Để tự cập nhật, GFrameTV Memories cần quyền cài ứng dụng trên TV này. Chọn Cho phép cài đặt, bật quyền lên, rồi bấm Back — bản cập nhật sẽ tự tiếp tục."),
   tr("Allow installation","Cho phép cài đặt"),this::openPermission,
   tr("Later","Để sau"),this::finish);
 }
 void openPermission(){
  markOta();
  Intent[] tries={
   new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),
   new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
   new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))};
  for(Intent i:tries){
   try{startActivityForResult(i,17);return;}
   catch(ActivityNotFoundException|SecurityException ignored){}
  }
  error(tr("Could not open permission settings","Không mở được cài đặt cấp quyền"));
 }
 File pendingInstall;
 protected void onResume(){
  super.onResume();
  if(pendingInstall!=null&&canInstall()){File f=pendingInstall;pendingInstall=null;installNow(f);}
  else if(pending!=null&&canInstall()){JSONObject j=pending;pending=null;download(j);}
 }
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==17&&(pending!=null||pendingInstall!=null)){
   if(canInstall()&&pendingInstall!=null){File f=pendingInstall;pendingInstall=null;installNow(f);}
   else if(canInstall()){JSONObject j=pending;pending=null;download(j);}
   else permissionScreen();
  }
 }
 void download(JSONObject j){
  if(!watch(this)&&!canInstall()){pending=j;permissionScreen();return;}
  screen(tr("Downloading…","Đang tải…"),null,null);
  new Thread(()->{
   String step=tr("Download","Tải file");
   try{
    String v=j.getString("versionName");
    // Use the feed URL verbatim: tag/asset naming may change between
    // releases (v3.23 dropped the -M suffix; hard-coding the old
    // gframetv-m-v<ver>/GFrameTV-Memories-M-<ver>.apk path 404'd).
    // Still pin the origin to this repo's release downloads.
    String url=j.getString("url");
    if(!url.startsWith("https://github.com/"+REPO+"/releases/download/"))
     throw new IOException("bad OTA url");
    File file=apkFile();file.delete();
    MessageDigest d=MessageDigest.getInstance("SHA-256");
    try(OutputStream out=new java.security.DigestOutputStream(new FileOutputStream(file),d)){
     transfer(wifi,url,out,12*1024*1024);
    }
    step=tr("Verify download","Kiểm tra file tải");
    String hash=String.format(Locale.US,"%064x",new java.math.BigInteger(1,d.digest()));
    if(!hash.equals(j.getString("sha256")))throw new IOException("SHA-256 mismatch");
    step=tr("Verify signature","Kiểm tra chữ ký");
    PackageManager pm=getPackageManager();
    int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
    PackageInfo a=pm.getPackageArchiveInfo(file.getPath(),flags);
    PackageInfo b=pm.getPackageInfo(getPackageName(),flags);
    if(a==null)throw new IOException("cannot read APK");
    if(!b.packageName.equals(a.packageName))throw new IOException("package "+a.packageName);
    if(a.versionCode<=b.versionCode||a.versionCode!=j.getInt("versionCode")||!v.equals(a.versionName))
     throw new IOException("version "+a.versionName+"/"+a.versionCode);
    List<byte[]> sa=signers(a),sb=signers(b);
    if(sa.size()!=1||sb.size()!=1||!Arrays.equals(sa.get(0),sb.get(0)))
     throw new IOException("signers "+sa.size()+"/"+sb.size());
    // Keep the file alive: the system-installer fallback needs it if the
    // PackageInstaller session fails. Deleted on success / next OTA open.
    runOnUiThread(()->{
     if(isDestroyed()||isFinishing())return;
     if(!watch(this)&&!canInstall()){pendingInstall=file;permissionScreen();return;}
     installNow(file);
    });
   }catch(Exception e){
    String detail=stage(step,step,e);
    runOnUiThread(()->error(detail));
   }
  }).start();
 }
 static List<byte[]> signers(PackageInfo info){
  List<byte[]> out=new ArrayList<>();
  if(Build.VERSION.SDK_INT>=28&&info.signingInfo!=null){
   Signature[] sigs=info.signingInfo.getApkContentsSigners();
   if(sigs!=null)for(Signature sig:sigs)out.add(sig.toByteArray());
  }else if(info.signatures!=null){
   for(Signature sig:info.signatures)out.add(sig.toByteArray());
  }
  return out;
 }
 void installNow(File file){
  markOta();
  screen(tr("Installing…","Đang cài đặt…"),null,null);
  new Thread(()->{
   try{install(file);}
   catch(Exception e){
    String detail=stage("Install session","Phiên cài đặt",e);
    runOnUiThread(()->fallbackInstall(detail));
   }
  }).start();
 }
 void install(File file)throws Exception{
  PackageInstaller pi=getPackageManager().getPackageInstaller();
  PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
  params.setAppPackageName(getPackageName());
  int id=pi.createSession(params);
  try(PackageInstaller.Session s=pi.openSession(id)){
   try(InputStream in=new FileInputStream(file);OutputStream out=s.openWrite("base.apk",0,file.length())){
    byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)out.write(b,0,n);s.fsync(out);
   }
   Intent result=new Intent(this,Ota.class).setAction("ota.result").putExtra("vi",vi).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
   PendingIntent p=PendingIntent.getActivity(this,id,result,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
   s.commit(p.getIntentSender());
  }catch(Exception e){pi.abandonSession(id);throw e;}
 }
}
