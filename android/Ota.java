package io.github.terry.gframe;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.*;
import android.widget.*;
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
   if(h.getResponseCode()!=200||!"https".equals(h.getURL().getProtocol()))throw new IOException();
   try(InputStream in=h.getInputStream()){
    byte[] b=new byte[8192];int n;
    while((n=in.read(b))!=-1){
     if((limit-=n)<0)throw new IOException();
     out.write(b,0,n);
    }
   }
  }finally{h.disconnect();}
 }
 static JSONObject latest(Context c,Network n)throws Exception{
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  transfer(n,"https://raw.githubusercontent.com/"+REPO+"/main/updates/"+(watch(c)?"wear":"android")+".json",buf,16384);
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
 void screen(String msg,String action,Runnable f){
  if(isFinishing()||isDestroyed())return;
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setGravity(17);
  int pad=getResources().getDisplayMetrics().widthPixels/7;l.setPadding(pad,pad,pad,pad);
  TextView t=new TextView(this);t.setGravity(17);t.setText(msg);t.setTextSize(15);l.addView(t);
  if(f!=null){Button b=new Button(this);b.setText(action);b.setAllCaps(false);b.setOnClickListener(v->f.run());l.addView(b);}
  ScrollView s=new ScrollView(this);s.setFillViewport(true);s.addView(l);setContentView(s);
 }
 void error(){screen(tr("Update failed. Check Wi-Fi and installation permissions.","Cập nhật chưa thành công. Kiểm tra Wi-Fi và quyền cài đặt."),"OK",this::finish);}
 protected void onCreate(Bundle b){
  super.onCreate(b);Intent i=getIntent();vi=i.getBooleanExtra("vi",false);
  if("ota.result".equals(i.getAction())){
   int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,1);
   if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
    try{startActivity((Intent)i.getParcelableExtra(Intent.EXTRA_INTENT));finish();}catch(Exception e){error();}
   }else if(status==0)finish();else error();
   return;
  }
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
     if(code<=current(this))screen(tr("Up to date","Đang dùng bản mới nhất")+" · v"+name,"OK",this::finish);
     else screen("GFrame "+(watch(this)?"Wear":"Memories")+" v"+name,tr("Update","Cập nhật"),()->download(j));
    });
   }catch(Exception e){runOnUiThread(()->error());}
  }).start();
 }
 JSONObject pending;
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==17&&pending!=null){
   JSONObject j=pending;pending=null;
   if(Build.VERSION.SDK_INT>=26&&getPackageManager().canRequestPackageInstalls())download(j);
   else screen(tr("Installation permission required","Cần quyền cài ứng dụng"),"OK",this::finish);
  }
 }
 void download(JSONObject j){
  if(Build.VERSION.SDK_INT>=26&&!watch(this)&&!getPackageManager().canRequestPackageInstalls()){
   try{pending=j;startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),17);}
   catch(Exception e){error();}
   return;
  }
  screen(tr("Downloading…","Đang tải…"),null,null);
  new Thread(()->{
   File file=null;
   try{
    String v=j.getString("versionName");
    // Use the feed URL verbatim when present (tag/asset naming may change
    // between releases; hard-coding the path 404'd on GFrameTV v3.23).
    // Still pin the origin to this repo's release downloads. Feeds without
    // a url field (wear) keep the historical hard-coded path.
    String url=j.optString("url","");
    if(url.isEmpty()){
     String path=(watch(this)?"wear-v"+v+"/GFrame-Wear-":"v"+v+"/GFrame-Memories-")+v+".apk";
     url="https://github.com/"+REPO+"/releases/download/"+path;
    }else if(!url.startsWith("https://github.com/"+REPO+"/releases/download/")){
     throw new IOException();
    }
    file=File.createTempFile("update-",".apk",getCacheDir());
    MessageDigest d=MessageDigest.getInstance("SHA-256");
    try(OutputStream out=new java.security.DigestOutputStream(new FileOutputStream(file),d)){
     transfer(wifi,url,out,12*1024*1024);
    }
    String hash=String.format(Locale.US,"%064x",new java.math.BigInteger(1,d.digest()));
    if(!hash.equals(j.getString("sha256")))throw new IOException();
    PackageManager pm=getPackageManager();
    PackageInfo a=pm.getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNATURES);
    PackageInfo b=pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNATURES);
    if(a==null||!b.packageName.equals(a.packageName)||a.versionCode<=b.versionCode||
       a.versionCode!=j.getInt("versionCode")||!v.equals(a.versionName)||a.signatures==null||
       a.signatures.length!=1||!Arrays.equals(a.signatures,b.signatures))throw new IOException();
    if(!isDestroyed()&&!isFinishing())install(file);
   }catch(Exception e){runOnUiThread(()->error());}
   finally{if(file!=null)file.delete();}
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
