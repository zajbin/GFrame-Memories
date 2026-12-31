package io.github.terry.gframe;
import android.app.Activity;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.text.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import java.util.*;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;
public class Main extends Activity{
 Handler h=new Handler(Looper.getMainLooper());
 volatile int generation;
 Thread worker;
 volatile Thread pager;
 volatile String progress="";

 String link;
 boolean playing,clockOn;
 boolean lockArmed,pinDialogOpen;long lastPinAttempt;
 ClockCluster clock;FrameLayout playFrame;
 volatile String wxText="";volatile int wxCode=-1;volatile long wxAt,wxLocAt;
 volatile double wxLat,wxLon;volatile String wxPlace="";volatile boolean wxBusy;
 volatile Thread wxThread;android.location.LocationListener locListener;
 final Runnable clockTick=()->{updateClock();fetchWeather(false);
  long now=System.currentTimeMillis();h.postDelayed(this.clockTick,60000-now%60000+1000);};

 int mode;
 volatile Movie movie;
 Motion screen;
 String displayed="";
 volatile String videoDiagnostic="",addressDiagnostic="";

 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 TextView label(String text,int size,int color){
 TextView t=new TextView(this); t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(6),0,dp(8));return t;
 }
 GradientDrawable box(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;}
 final ThreadPoolExecutor places=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,
   new ArrayBlockingQueue<Runnable>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
 final BoundedLookup geocoder=new BoundedLookup();
 volatile String lastLookup="";
 volatile boolean resolving;
 void finishLookup(String msg){
  lastLookup=msg;addressDiagnostic=msg;resolving=false;
 }
 protected void onStop(){
  if(playing){cancel();if(screen!=null&&displayed.isEmpty())screen.current=null;}
  super.onStop();
 }
 protected void onDestroy(){if(worker!=null)cancel();geocoder.close();places.shutdownNow();super.onDestroy();}
 void cancel(){stopClock();generation++;if(movie!=null){movie.stop();movie=null;}places.getQueue().clear();
 if(resolving){
  resolving=false;
  addressDiagnostic=tr("Lookup stopped when leaving playback","Đã dừng tra cứu khi rời trình chiếu");
 }
 if(screen!=null){screen.previous=null;screen.active=false;screen.index++;}
 Thread page=pager;pager=null;if(page!=null)page.interrupt();
 Thread run=worker;worker=null;if(run!=null)run.interrupt();h.removeCallbacksAndMessages(null);}

 // Private to a playback worker. Only this scratch bitmap may be recycled.
 static final class FaceScratch {
  Bitmap copy;
  final Rect rect=new Rect();
  final Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
  final PointF mid=new PointF();
  void clear(){if(copy!=null){copy.recycle();copy=null;}}
  float[] faces(Bitmap photo){

  int w=photo.getWidth(),h=photo.getHeight();
  float scale=Math.min(1f,640f/Math.max(w,h));
  int x=Math.round(w*scale)&~1,y=Math.round(h*scale);
  if(x<32||y<32)return null;
  try{
   if(copy==null||copy.getWidth()!=x||copy.getHeight()!=y){
    clear();copy=Bitmap.createBitmap(x,y,Bitmap.Config.RGB_565);
   }else if(photo.hasAlpha())copy.eraseColor(Color.BLACK);
   rect.set(0,0,x,y);
   new Canvas(copy).drawBitmap(photo,null,rect,filter);
   android.media.FaceDetector.Face[] found=new android.media.FaceDetector.Face[16];
   int count=new android.media.FaceDetector(x,y,found.length).findFaces(copy,found);

   float l=x,r=0,t=y,b=0;int accepted=0;
   for(int i=0;i<count;i++){
    android.media.FaceDetector.Face f=found[i];
    if(f==null||f.confidence()<0.45f)continue;
    float d=f.eyesDistance();
    if(d<5)continue;
    f.getMidPoint(mid);accepted++;
    l=Math.min(l,mid.x-1.65f*d);r=Math.max(r,mid.x+1.65f*d);
    t=Math.min(t,mid.y-1.8f*d);b=Math.max(b,mid.y+2.3f*d);
   }
   if(r<=l||b<=t)return null;
   return new float[]{Math.max(0,l)*w/x,Math.max(0,t)*h/y,Math.min(x,r)*w/x,Math.min(y,b)*h/y,accepted};
  }catch(RuntimeException|LinkageError unavailable){return null;}
  catch(OutOfMemoryError low){clear();return null;}
  }
 }
 volatile boolean vi;
 String tr(String en,String vn){return vi?vn:en;}
 protected void onCreate(Bundle b){
  super.onCreate(b);
  mode=getPreferences(0).getInt("mediaMode",0);clockOn=getPreferences(0).getBoolean("clockWeather",true);
  vi=getPreferences(0).getBoolean("vietnamese","vi".equals(Locale.getDefault().getLanguage()));
  Ota.auto(this,null);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  getWindow().setStatusBarColor(Color.BLACK);
  getWindow().setNavigationBarColor(Color.BLACK);
  link=getPreferences(0).getString("album_v2","");
  lockArmed=getPreferences(0).getBoolean("lock_armed",false)&&hasPin();
  playing=!link.isEmpty();
  if(!playing){if(lockArmed)lockedGate();else form("");}
 }
 protected void onStart(){super.onStart();if(playing)play();}
 protected void onResume(){
  super.onResume();
  // If the lock was unpinned via the system gesture and the app is
  // brought back, re-pin (with a cooldown so declining the system
  // pin prompt does not loop). Settings still needs the PIN.
  if(lockArmed&&playing)applyImmersive();
  if(lockArmed&&playing&&!pinDialogOpen&&!inLockTask()
   &&SystemClock.elapsedRealtime()-lastPinAttempt>2000)startPinning();
 }
 public void onBackPressed(){
  if(playing&&lockArmed){askUnlock();return;}
  super.onBackPressed();
 }
 static final int CYAN=0xff00f4ff,LIME=0xffaeff62,MUTED=0xffabb5bd,PANEL=0xff101315;
 EditText albumField;
 // Underlying link behind the settings field when it shows the
 // album name instead of the raw link (formName), so mode changes
 // and rebuilds (rotation/language) still resolve to the link.
 String formLink="",formName="";
 String resolveField(String text){
  String s=text==null?"":text.trim();
  if(!formName.isEmpty()&&s.equals(formName)&&Album.valid(formLink))return formLink;
  return s;
 }
 // Album link history (max 20, most-recent first): dropdown beside
 // the link field to re-pick a previous album, shown by album name
 // when known. Forgetting the current album keeps its history
 // entry; the ✕ in the list removes an entry for good (and forgets
 // it too when it is the current album).
 synchronized java.util.List<String[]> albumHistory(){
  return Album.historyParse(getPreferences(0).getString("album_history",""));
 }
 synchronized void saveAlbumHistory(java.util.List<String[]> list){
  getPreferences(0).edit().putString("album_history",Album.historyEncode(list)).apply();
 }
 synchronized void rememberAlbum(String url,String title){
  if(url==null||!Album.valid(url))return;
  saveAlbumHistory(Album.historyRemember(albumHistory(),url,title));
 }
 synchronized String albumTitleFor(String url){
  if(url==null)return "";
  for(String[] e:albumHistory())if(e[0].equals(url))return e[1];
  return "";
 }
 // No Play button: a valid link (pasted, typed, picked from
 // history) or a mode change starts playback at once.
 String linkError(){return tr("Please use an album sharing link from G Photo.","Hãy sao chép liên kết chia sẻ album từ G Photo.");}
 void startAlbum(String s){
  if(albumField!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(albumField.getWindowToken(),0);
  rememberAlbum(s,"");
  progress="";link=s;screen=null;displayed="";play();
 }
 void albumHistoryDialog(){
  java.util.List<String[]> list=albumHistory();
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(6),dp(22),dp(10));
  box.addView(label(tr("Pick an album to play it. ✕ removes it from this list.","Chọn album để phát ngay. ✕ xoá khỏi danh sách này."),14,MUTED));
  ScrollView scroll=new ScrollView(this);
  LinearLayout rows=new LinearLayout(this);rows.setOrientation(1);scroll.addView(rows);
  int maxH=getResources().getDisplayMetrics().heightPixels*55/100;
  box.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(maxH,dp(58)*Math.max(1,list.size()))));
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  for(String[] e:list){
   final String url=e[0];
   boolean current=url.equals(link);
   LinearLayout row=new LinearLayout(this);row.setOrientation(0);
   Button pick=action((current?"✓ ":"")+(e[1].isEmpty()?url:e[1]),current?LIME:Color.WHITE);
   pick.setBackground(box(PANEL));pick.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
   pick.setPadding(dp(18),0,dp(18),0);pick.setSingleLine(true);
   pick.setEllipsize(TextUtils.TruncateAt.MIDDLE);
   pick.setOnClickListener(x->{if(dlg[0]!=null)dlg[0].dismiss();startAlbum(url);});
   Button del=action("✕",0xffff9d8a);
   del.setBackground(box(PANEL));del.setPadding(0,0,0,0);
   del.setOnClickListener(x->{
    saveAlbumHistory(Album.historyRemove(albumHistory(),url));
    if(url.equals(link)){
     Disk.clear(getCacheDir());
     getPreferences(0).edit().remove("album_v2").apply();
     link="";progress="";
    }
    if(dlg[0]!=null)dlg[0].dismiss();
    form("");
   });
   LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,dp(52));
   rowLp.topMargin=dp(6);rows.addView(row,rowLp);
   row.addView(pick,new LinearLayout.LayoutParams(0,dp(52),1));
   LinearLayout.LayoutParams delLp=new LinearLayout.LayoutParams(dp(64),dp(52));
   delLp.leftMargin=dp(8);row.addView(del,delLp);
  }
  dlg[0]=new android.app.AlertDialog.Builder(this)
   .setTitle(tr("Previous albums","Album đã dùng")).setView(box)
   .setNegativeButton(tr("Close","Đóng"),null).show();
 }
 public void onConfigurationChanged(android.content.res.Configuration config){
  super.onConfigurationChanged(config);
  if(!playing&&albumField!=null)form("",resolveField(albumField.getText().toString()));
 }
 TextView heading(String s,int size){
  TextView t=label(s,size,Color.WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);return t;
 }
 Button action(String s,int color){
  Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextColor(color);
  b.setTextSize(15);b.setBackgroundResource(android.R.drawable.list_selector_background);
  b.setMinHeight(dp(52));return b;
 }
 void styleModes(RadioGroup group){
  for(int j=0;j<group.getChildCount();j++){
   RadioButton b=(RadioButton)group.getChildAt(j);boolean on=j==mode;
   GradientDrawable d=box(on?0xff042024:PANEL);d.setStroke(dp(1),on?CYAN:0xff30363a);
   b.setBackground(d);b.setButtonTintList(android.content.res.ColorStateList.valueOf(on?CYAN:MUTED));
  }
 }
 void form(String error){form(error,link);}
 void form(String error,String draft){
 cancel();playing=false;screen=null;displayed="";
 getWindow().getDecorView().setSystemUiVisibility(0);
 int width=getResources().getDisplayMetrics().widthPixels;
 boolean wide=width>=dp(740)&&width>getResources().getDisplayMetrics().heightPixels;
 FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
 ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
 FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(-1,-1);area.topMargin=dp(54);root.addView(scroll,area);
 LinearLayout col=new LinearLayout(this);col.setGravity(Gravity.CENTER);col.setOrientation(1);scroll.addView(col);
 LinearLayout body=new LinearLayout(this);body.setOrientation(wide?0:1);body.setGravity(Gravity.CENTER);
 int span=Math.min(width,dp(wide?1100:534));col.addView(body,span,-2);
 LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setGravity(Gravity.CENTER);
 body.addView(brand,wide?span*43/100:-1,-2);
 ImageView mark=new ImageView(this);mark.setImageResource(getResources().getIdentifier("icon","drawable",getPackageName()));
 int logo=dp(wide?236:108);brand.addView(mark,logo,logo);
 TextView brandTitle=heading("GFrame Memories",wide?30:26);brandTitle.setGravity(Gravity.CENTER);brandTitle.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
 brand.addView(brandTitle,new LinearLayout.LayoutParams(-1,-2));
 TextView brandCredit=label(tr("Developed by Terry","Phát triển bởi Terry"),14,MUTED);brandCredit.setGravity(Gravity.CENTER);brandCredit.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
 brand.addView(brandCredit,new LinearLayout.LayoutParams(-1,-2));
 LinearLayout v=new LinearLayout(this);v.setOrientation(1);v.setPadding(dp(22),dp(14),dp(22),dp(12));
 body.addView(v,wide?span-span*43/100:-1,-2);
 if(!progress.isEmpty())v.addView(label(tr("Album items loaded · ","Đã đọc số mục trong album · ")+progress,14,CYAN));
 v.addView(heading("Album Google Photos",17));
 TextView info=label(error,14,0xffffbe99);info.setVisibility(error.isEmpty()?View.GONE:View.VISIBLE);
 if(Album.valid(link))rememberAlbum(link,"");
 formLink=draft==null?"":draft.trim();
 formName=Album.valid(formLink)?albumTitleFor(formLink):"";
 LinearLayout field=new LinearLayout(this);field.setGravity(Gravity.CENTER_VERTICAL);field.setBackground(box(PANEL));
 EditText input=new EditText(this);albumField=input;input.setSingleLine();input.setInputType(17);
 input.setHint("https://photos.app.goo.gl/…");
 // Show the album name instead of the raw link when known; the
 // link itself stays in formLink for mode changes/rebuilds.
 input.setText(formName.isEmpty()?draft:formName);input.setTextSize(15);input.setTextColor(Color.WHITE);
 input.setHintTextColor(MUTED);input.setBackground(null);input.setPadding(dp(14),0,0,0);
 input.setEllipsize(TextUtils.TruncateAt.END);
 input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
 input.setOnEditorActionListener((view,actionId,event)->{
  String s=resolveField(input.getText().toString());
  if(Album.valid(s)){startAlbum(s);return true;}
  if(!s.isEmpty()){info.setVisibility(View.VISIBLE);info.setText(linkError());}
  return false;
 });
 field.addView(input,new LinearLayout.LayoutParams(0,dp(54),1));
 if(!albumHistory().isEmpty()){
  Button drop=action("▾",CYAN);drop.setTextSize(20);drop.setPadding(0,0,0,0);
  drop.setBackground(box(0xff213539));drop.setMinWidth(0);
  drop.setOnClickListener(x->albumHistoryDialog());
  LinearLayout.LayoutParams dropLp=new LinearLayout.LayoutParams(dp(76),dp(44));
  dropLp.leftMargin=dp(8);field.addView(drop,dropLp);
 }
 if(!link.isEmpty()){
  // Same Delete button beside the album field as GFrameTV;
  // equal size to the history drop-list button.
  Button reset=action(tr("Delete","Xoá"),0xff86e4c7);
  reset.setBackground(box(0xff213539));reset.setMinWidth(0);reset.setPadding(0,0,0,0);
  LinearLayout.LayoutParams resetLp=new LinearLayout.LayoutParams(dp(76),dp(44));
  resetLp.leftMargin=dp(8);field.addView(reset,resetLp);
  reset.setOnClickListener(x->{
   Disk.clear(getCacheDir());
   getPreferences(0).edit().remove("album_v2").apply();
   link="";progress="";form("");
  });
 }
 Button paste=action(tr("Paste","Dán"),CYAN);
 paste.setOnClickListener(x->{
  android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  android.content.ClipData data=cm.getPrimaryClip();
  if(data!=null&&data.getItemCount()>0){
   String s=String.valueOf(data.getItemAt(0).coerceToText(this)).trim();
   if(Album.valid(s)){startAlbum(s);return;}
   input.setText(s);input.setSelection(input.length());
   if(!s.isEmpty()){info.setVisibility(View.VISIBLE);info.setText(linkError());}
  }
 });
 field.addView(paste,dp(76),-2);v.addView(field,-1,-2);
 // Typing/pasting a valid link plays it after a short pause (the
 // pause keeps a half-typed link from starting early). The initial
 // text is set before this watcher, so opening settings, rotating
 // or switching language never autoplays on its own.
 final Runnable[] pendingAutoplay=new Runnable[1];
 input.addTextChangedListener(new TextWatcher(){
  public void beforeTextChanged(CharSequence s,int start,int count,int after){}
  public void onTextChanged(CharSequence s,int start,int before,int count){}
  public void afterTextChanged(Editable s){
   if(pendingAutoplay[0]!=null)h.removeCallbacks(pendingAutoplay[0]);
   final String text=s.toString();
   pendingAutoplay[0]=()->{
    if(playing||albumField!=input||!text.equals(input.getText().toString()))return;
    String resolved=resolveField(text);
    // Only a link literally entered in the field autoplays here;
    // the displayed album name plays via mode change/history.
    if(Album.valid(text.trim()))startAlbum(text.trim());
    else if(resolved.isEmpty())info.setVisibility(View.GONE);
    else if(!Album.valid(resolved)){info.setVisibility(View.VISIBLE);info.setText(linkError());}
   };
   h.postDelayed(pendingAutoplay[0],1200);
  }
 });
 v.addView(label(tr("Anyone with this link can view the album.","Ai có liên kết đều có thể xem album này."),13,MUTED));
 LinearLayout languages=new LinearLayout(this);languages.setBackground(box(PANEL));
 for(int i=0;i<2;i++){
  boolean vn=i==0,active=vn==vi;
  Button btn=action(vn?"VI":"EN",active?Color.BLACK:MUTED);btn.setPadding(0,0,0,0);
  if(active)btn.setBackground(box(CYAN));languages.addView(btn,dp(52),dp(42));
  btn.setOnClickListener(x->{if(!active){vi=vn;getPreferences(0).edit().putBoolean("vietnamese",vi).apply();form("",resolveField(input.getText().toString()));}});
 }
 FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
 corner.rightMargin=dp(16);corner.topMargin=dp(6);root.addView(languages,corner);
 TextView credit=label("GFrame · v3.31",14,MUTED);credit.setPadding(dp(20),dp(17),0,0);root.addView(credit,new FrameLayout.LayoutParams(-2,-2));
 v.addView(info);
 v.addView(heading(tr("Playback mode","Chế độ phát"),17));
 RadioGroup choices=new RadioGroup(this);
 String[] modes={tr("Photos only","Chỉ hình"),tr("Shuffle photos and videos","Hình và video ngẫu nhiên"),tr("Videos only","Chỉ video")};
 for(int i=0;i<modes.length;i++){
  RadioButton option=new RadioButton(this);option.setText(modes[i]);option.setTextColor(Color.WHITE);option.setTextSize(15);
  option.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);option.setTextDirection(View.TEXT_DIRECTION_LTR);
  option.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);option.setPadding(dp(14),dp(4),dp(9),dp(4));
  option.setCompoundDrawablesWithIntrinsicBounds(getResources().getIdentifier("mode"+i,"drawable",getPackageName()),0,0,0);
  option.setCompoundDrawablePadding(dp(10));option.setId(View.generateViewId());option.setMinHeight(dp(54));
  RadioGroup.LayoutParams row=new RadioGroup.LayoutParams(-1,-2);row.bottomMargin=dp(9);choices.addView(option,row);
 }
 choices.check(choices.getChildAt(mode).getId());styleModes(choices);
 choices.setOnCheckedChangeListener((group,selected)->{
  int index=group.indexOfChild(group.findViewById(selected));if(index<0||index==mode)return;
  mode=index;styleModes(group);getPreferences(0).edit().putInt("mediaMode",mode).apply();
  // Changing mode plays the current album at once; with no valid
  // link yet the mode is simply saved for when one is entered.
  String s=resolveField(input.getText().toString());
  if(Album.valid(s))startAlbum(s);
  else if(!s.isEmpty()){info.setVisibility(View.VISIBLE);info.setText(linkError());}
 });
 v.addView(choices,-1,-2);
 CheckBox clockToggle=new CheckBox(this);
 clockToggle.setText(tr("Clock & weather","Giờ & thời tiết"));
 clockToggle.setTextColor(Color.WHITE);clockToggle.setTextSize(15);clockToggle.setChecked(clockOn);
 clockToggle.setPadding(dp(14),dp(8),dp(9),dp(8));clockToggle.setMinHeight(dp(54));
 clockToggle.setBackground(box(PANEL));
 clockToggle.setOnCheckedChangeListener((b,on)->{clockOn=on;
  getPreferences(0).edit().putBoolean("clockWeather",on).apply();
  if(on)requestLocationPermission();});
 v.addView(clockToggle,-1,-2);
 Button lockBtn=action(hasPin()
  ?tr("Slideshow lock: lock now / change PIN","Khóa trình chiếu: khóa ngay / đổi PIN")
  :tr("Slideshow lock: set a PIN","Khóa trình chiếu: đặt mã PIN"),CYAN);
 lockBtn.setBackground(box(PANEL));lockBtn.setGravity(Gravity.CENTER);
 lockBtn.setOnClickListener(x->lockSettings());
 LinearLayout.LayoutParams lockLp=new LinearLayout.LayoutParams(-1,-2);
 lockLp.topMargin=dp(9);v.addView(lockBtn,lockLp);
 TextView hint=label(tr("Photos 30s · Muted clips up to 40s","Ảnh 30 giây · Video tối đa 40 giây, tắt tiếng"),13,MUTED);hint.setGravity(Gravity.CENTER);v.addView(hint);
 LinearLayout foot=new LinearLayout(this);foot.setOrientation(wide?0:1);foot.setPadding(dp(14),0,dp(14),dp(10));col.addView(foot,span,-2);
 Button help=action(tr("Help and cache","Hướng dẫn và bộ nhớ đệm"),Color.WHITE);
 help.setOnClickListener(x->new android.app.AlertDialog.Builder(this).setTitle(help.getText()).setMessage(tr(
 "Hold for settings. Tap or swipe left to advance. Slideshow lock (PIN + screen pinning) is in settings: while locked, single tap = next, double tap = previous, swipes are ignored and the PIN is needed for settings. Note: Android lets the user unpin with its own gesture (device lock applies if set); returning to the app re-pins. Forgot PIN: use the recovery code. Double tap or swipe right to go back. Cache holds 10 photos and up to 3 upcoming clips. Mixed mode shows at least 10 photos per clip and keeps showing photos while the clip downloads.",
 "Nhấn giữ để cài đặt. Chạm hoặc vuốt trái để xem tiếp. Khóa trình chiếu (PIN + ghim màn hình) nằm trong cài đặt: khi đã khóa, chạm 1 lần = ảnh sau, chạm đúp = ảnh trước, vuốt bị bỏ qua, vào cài đặt cần PIN. Lưu ý: Android vẫn cho gỡ ghim bằng thao tác của hệ thống (có khóa máy thì phải mở khóa máy); quay lại app sẽ ghim lại. Quên PIN: dùng mã khôi phục. Chạm đúp hoặc vuốt phải để quay lại. Bộ nhớ đệm lưu 10 ảnh và tối đa 3 đoạn video sắp phát. Chế độ kết hợp chiếu ít nhất 10 ảnh trước mỗi video. Nếu video chưa tải xong, ảnh vẫn tiếp tục chạy.")+tr("\n\nNearby names · OpenFreeMap © OpenMapTiles © OpenStreetMap contributors (ODbL)\nopenstreetmap.org/copyright","\n\nĐịa danh lân cận · OpenFreeMap © OpenMapTiles © OpenStreetMap contributors (ODbL)\nopenstreetmap.org/copyright")+(addressDiagnostic.isEmpty()?"":"\n\n"+addressDiagnostic)+(lastLookup.isEmpty()||lastLookup.equals(addressDiagnostic)?"":"\n"+tr("Previous result · ","Kết quả trước · ")+lastLookup)+(videoDiagnostic.isEmpty()?"":"\n\n"+tr("Last video · ","Video gần nhất · ")+videoDiagnostic)).setPositiveButton("OK",null).show());
 foot.addView(help,new LinearLayout.LayoutParams(wide?0:-1,-2,wide?1:0));
 Button update=new Button(this);update.setAllCaps(false);update.setText(tr("Check for updates","Kiểm tra cập nhật")+Ota.hint(this));update.setOnClickListener(x->Ota.open(this,vi));update.setBackgroundColor(Color.TRANSPARENT);update.setTextColor(CYAN);foot.addView(update,new LinearLayout.LayoutParams(wide?0:-1,-2,wide?1:0));
 Button support=new Button(this);support.setAllCaps(false);
 support.setText(tr("♡ Support Terry","♡ Ủng hộ Terry"));
 support.setOnClickListener(x->{
  String url="https://zajbin.github.io/GFrame-Memories/?lang="+(vi?"vi":"en")+"#donate";
  try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}
  catch(android.content.ActivityNotFoundException e){new android.app.AlertDialog.Builder(this).setMessage(url).setPositiveButton("OK",null).show();}
 });support.setTextColor(LIME);support.setBackgroundColor(Color.TRANSPARENT);foot.addView(support,new LinearLayout.LayoutParams(wide?0:-1,-2,wide?1:0));
 setContentView(root);
 }

 // ---- Slideshow lock (PIN + Android screen pinning) ----
 // While locked, tap/swipe only change the photo; long-press or Back
 // asks for the PIN before settings/Home. Screen pinning blocks the
 // Home/Recents gestures. Without Device Owner, Android still lets
 // the user unpin with its own gesture (and the device lock, if set)
 // — that is an Android limit; returning to the app re-pins and the
 // PIN is still required for settings. Recovery: the 8-digit code
 // shown once when the PIN is set, or clear app data/reinstall
 // (album link is then lost).
 interface PinCallback{void onPin(String pin);}
 boolean hasPin(){return !getPreferences(0).getString("lock_pin_hash","").isEmpty();}
 boolean inLockTask(){
  try{return ((android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE))
   .isInLockTaskMode();}catch(Exception e){return false;}
 }
 void startPinning(){
  lastPinAttempt=SystemClock.elapsedRealtime();
  try{if(!inLockTask())startLockTask();}catch(Exception ignored){}
 }
 void stopPinning(){try{if(inLockTask())stopLockTask();}catch(Exception ignored){}}
 void applyImmersive(){
  try{getWindow().getDecorView().setSystemUiVisibility(
   View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN
   |View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE
   |View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
  }catch(Exception ignored){}
 }
 public void onWindowFocusChanged(boolean hasFocus){
  super.onWindowFocusChanged(hasFocus);
  if(hasFocus&&lockArmed&&playing){applyImmersive();
   if(!pinDialogOpen&&!inLockTask()
    &&SystemClock.elapsedRealtime()-lastPinAttempt>2000)startPinning();}
 }
 void setArmed(boolean on){
  lockArmed=on;getPreferences(0).edit().putBoolean("lock_armed",on).apply();
 }
 void lockedGate(){
  FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
  TextView t=label(tr("Slideshow locked\nTap to enter PIN","Đã khóa trình chiếu\nChạm để nhập PIN"),20,Color.WHITE);
  t.setGravity(Gravity.CENTER);root.addView(t,new FrameLayout.LayoutParams(-1,-1));
  root.setOnClickListener(x->askUnlock());
  setContentView(root);
 }
 void unlockToSettings(){
  setArmed(false);stopPinning();form("");
 }
 void askUnlock(){
  if(pinDialogOpen)return;
  askVerifiedPin(tr("Enter PIN to unlock","Nhập PIN để mở khóa"),()->unlockToSettings());
 }
 void lockSettings(){
  if(!hasPin()){askNewPin(()->lockSettings());return;}
  String[] items={tr("Lock slideshow now","Khóa trình chiếu ngay"),
   tr("Change PIN","Đổi mã PIN"),
   tr("Remove PIN (turn lock off)","Xoá PIN (tắt khóa)")};
  new android.app.AlertDialog.Builder(this)
   .setTitle(tr("Slideshow lock","Khóa trình chiếu"))
   .setItems(items,(d,which)->{
    if(which==0){
     if(!Album.valid(link)){
      Toast.makeText(this,tr("Set an album first","Hãy chọn album trước"),Toast.LENGTH_LONG).show();
      return;
     }
     setArmed(true);play();
    }else if(which==1){
     askVerifiedPin(tr("Enter current PIN","Nhập PIN hiện tại"),()->askNewPin(null));
    }else{
     askVerifiedPin(tr("Enter PIN to remove it","Nhập PIN để xoá"),()->{
      getPreferences(0).edit().remove("lock_pin_hash").remove("lock_pin_salt")
       .remove("lock_rec_hash").remove("lock_rec_salt").apply();
      setArmed(false);stopPinning();form("");
     });
    }
   }).setNegativeButton(tr("Close","Đóng"),null).show();
 }
 EditText pinField(String hint){
  EditText e=new EditText(this);e.setHint(hint);e.setSingleLine();
  e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
   |android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
  e.setTextSize(20);e.setGravity(Gravity.CENTER);
  return e;
 }
 void pinDialog(String title,EditText[] fields,PinCallback cb,Runnable onForgot){
  pinDialogOpen=true;
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(10),dp(22),dp(4));
  for(EditText f:fields)box.addView(f,-1,-2);
  android.app.AlertDialog.Builder b=new android.app.AlertDialog.Builder(this)
   .setTitle(title).setView(box).setCancelable(false)
   .setPositiveButton("OK",(d,w)->{pinDialogOpen=false;
    StringBuilder joined=new StringBuilder();
    for(EditText f:fields){if(joined.length()>0)joined.append('\n');
     joined.append(f.getText().toString().trim());}
    cb.onPin(joined.toString());})
   .setNegativeButton(tr("Cancel","Huỷ"),(d,w)->pinDialogOpen=false);
  if(onForgot!=null)b.setNeutralButton(tr("Forgot PIN","Quên PIN"),
   (d,w)->{pinDialogOpen=false;onForgot.run();});
  android.app.AlertDialog dlg=b.show();
  fields[0].requestFocus();
  dlg.getWindow().setSoftInputMode(
   WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
 }
 long lockoutLeft(){
  return SlideLock.lockoutRemaining(
   getPreferences(0).getLong("lock_until",0),System.currentTimeMillis());
 }
 void notePinFail(){
  android.content.SharedPreferences p=getPreferences(0);
  int fails=p.getInt("lock_fails",0)+1;
  android.content.SharedPreferences.Editor e=p.edit();
  if(fails>=SlideLock.MAX_FAILS){
   e.putInt("lock_fails",0)
    .putLong("lock_until",System.currentTimeMillis()+SlideLock.LOCKOUT_MS);
  }else e.putInt("lock_fails",fails);
  e.apply();
 }
 void askVerifiedPin(String title,Runnable onOk){
  long left=lockoutLeft();
  if(left>0){
   Toast.makeText(this,tr("Too many wrong PINs. Try again in ",
    "Sai PIN quá nhiều lần. Thử lại sau ")+((left+59999)/60000)
    +tr(" min"," phút"),Toast.LENGTH_LONG).show();
   return;
  }
  pinDialog(title,new EditText[]{pinField("PIN")},pin->{
   android.content.SharedPreferences p=getPreferences(0);
   if(SlideLock.verify(pin,p.getString("lock_pin_salt",""),
     p.getString("lock_pin_hash",""))){
    p.edit().remove("lock_fails").remove("lock_until").apply();
    onOk.run();
   }else{
    notePinFail();
    Toast.makeText(this,tr("Wrong PIN","Sai mã PIN"),Toast.LENGTH_SHORT).show();
    if(lockArmed&&playing)askUnlock();
   }
  },()->askRecovery());
 }
 void askRecovery(){
  long left=lockoutLeft();
  if(left>0){
   Toast.makeText(this,tr("Locked out. Try again in ","Đang tạm khóa. Thử lại sau ")
    +((left+59999)/60000)+tr(" min"," phút"),Toast.LENGTH_LONG).show();
   return;
  }
  EditText field=pinField("XXXX-XXXX");
  field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
  pinDialog(tr("Forgot PIN: enter recovery code","Quên PIN: nhập mã khôi phục"),
   new EditText[]{field},code->{
   android.content.SharedPreferences p=getPreferences(0);
   java.util.Calendar nowCal=java.util.Calendar.getInstance();
   if(SlideLock.isTimeCode(code,nowCal.get(java.util.Calendar.HOUR_OF_DAY),nowCal.get(java.util.Calendar.MINUTE))
    ||SlideLock.verify(SlideLock.normalizeRecovery(code),
     p.getString("lock_rec_salt",""),p.getString("lock_rec_hash",""))){
    p.edit().remove("lock_pin_hash").remove("lock_pin_salt")
     .remove("lock_rec_hash").remove("lock_rec_salt")
     .remove("lock_fails").remove("lock_until").apply();
    Toast.makeText(this,tr("PIN removed. Set a new PIN in settings.",
     "Đã xoá PIN. Hãy đặt PIN mới trong cài đặt."),Toast.LENGTH_LONG).show();
    unlockToSettings();
   }else{
    notePinFail();
    Toast.makeText(this,tr("Wrong recovery code","Sai mã khôi phục"),
     Toast.LENGTH_SHORT).show();
   }
  },null);
 }
 void askNewPin(Runnable onDone){
  pinDialog(tr("Set PIN (4-8 digits)\nIf you forget it, enter the current time as HHMM (e.g. 0940) on the Forgot PIN screen.",
    "Đặt mã PIN (4-8 số)\nNếu quên PIN, hãy nhập giờ hiện tại dạng HHMM (ví dụ 0940) ở màn hình Quên PIN."),
   new EditText[]{pinField(tr("New PIN","PIN mới")),
    pinField(tr("Repeat PIN","Nhập lại PIN"))},joined->{
   String[] parts=joined.split("\n",-1);
   String pin=parts[0],again=parts.length>1?parts[1]:"";
   if(!SlideLock.validPin(pin)){
    Toast.makeText(this,tr("PIN must be 4-8 digits","PIN phải gồm 4-8 số"),
     Toast.LENGTH_LONG).show();return;
   }
   if(!pin.equals(again)){
    Toast.makeText(this,tr("PINs do not match","Hai lần nhập PIN không khớp"),
     Toast.LENGTH_LONG).show();return;
   }
   String salt=SlideLock.newSaltHex(),recSalt=SlideLock.newSaltHex();
   String recovery=SlideLock.newRecoveryCode();
   getPreferences(0).edit()
    .putString("lock_pin_salt",salt)
    .putString("lock_pin_hash",SlideLock.hash(pin,salt))
    .putString("lock_rec_salt",recSalt)
    .putString("lock_rec_hash",
     SlideLock.hash(SlideLock.normalizeRecovery(recovery),recSalt))
    .remove("lock_fails").remove("lock_until").apply();
   pinDialogOpen=true;
   new android.app.AlertDialog.Builder(this)
    .setTitle(tr("Recovery code","Mã khôi phục"))
    .setMessage(tr("Save this code somewhere safe. It is shown only once "
     +"and unlocks the slideshow if you forget the PIN:\n\n",
     "Hãy lưu mã này ở nơi an toàn. Mã chỉ hiện một lần và dùng để mở "
     +"khóa khi quên PIN:\n\n")+recovery)
    .setCancelable(false)
    .setPositiveButton(tr("Saved","Đã lưu"),(d,w)->{pinDialogOpen=false;
     if(onDone!=null)onDone.run();else form("");})
    .show();
  },null);
 }
 void controls(FrameLayout frame,int id,java.util.concurrent.BlockingQueue<Integer> moves){
  class Touch extends GestureDetector.SimpleOnGestureListener {
   float startX,startY;
   boolean held,twice;
   void move(int direction){if(id==generation && screen!=null && (screen.current!=null||movie!=null)){
    if(moves.offer(direction)){Thread run=worker;if(run!=null)java.util.concurrent.locks.LockSupport.unpark(run);}
   }}
   public boolean onDown(MotionEvent e){startX=e.getX();startY=e.getY();held=false;return true;}
   public boolean onSingleTapConfirmed(MotionEvent e){move(1);return true;}
   public boolean onDoubleTap(MotionEvent e){twice=true;return true;}
   public boolean onDoubleTapEvent(MotionEvent e){
    if(e.getActionMasked()==MotionEvent.ACTION_UP&&!held)move(-1);
    return true;
   }
   public void onLongPress(MotionEvent e){held=true;if(id==generation){if(lockArmed)askUnlock();else form("");}}
  }
  Touch touch=new Touch();
  GestureDetector detector=new GestureDetector(this,touch);
  frame.setOnTouchListener((v,e)->{
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN)touch.twice=false;
   detector.onTouchEvent(e);
   if(!lockArmed&&e.getActionMasked()==MotionEvent.ACTION_UP&&!touch.held&&!touch.twice){
    float dx=e.getX()-touch.startX,dy=e.getY()-touch.startY;
    if(Math.abs(dx)>=dp(48)&&Math.abs(dx)>Math.abs(dy)*1.3f)touch.move(dx<0?1:-1);
   }
   return true;
  });
 }

 boolean hasLocationPermission(){
  return checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
   ==android.content.pm.PackageManager.PERMISSION_GRANTED
   ||checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
   ==android.content.pm.PackageManager.PERMISSION_GRANTED;
 }
 void requestLocationPermission(){
  if(!hasLocationPermission())requestPermissions(new String[]{
   android.Manifest.permission.ACCESS_COARSE_LOCATION,
   android.Manifest.permission.ACCESS_FINE_LOCATION},77);
 }
 public void onRequestPermissionsResult(int code,String[] perms,int[] grants){
  super.onRequestPermissionsResult(code,perms,grants);
  if(code==77&&playing&&clockOn)startLocation();
 }
 void startClock(FrameLayout frame){
  if(!clockOn)return;
  clock=new ClockCluster(this);
  FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
  cp.topMargin=dp(20);cp.rightMargin=dp(20);frame.addView(clock,cp);
  android.content.SharedPreferences p=getPreferences(0);
  wxLat=p.getFloat("wx_lat",0);wxLon=p.getFloat("wx_lon",0);
  wxPlace=p.getString("wx_place","");wxText=p.getString("wx_text","");
  wxCode=p.getInt("wx_code",-1);wxAt=p.getLong("wx_at",0);wxLocAt=p.getLong("wx_loc_at",0);
  updateClock();h.removeCallbacks(clockTick);
  long now=System.currentTimeMillis();
  h.postDelayed(clockTick,60000-now%60000+1000);
  if(hasLocationPermission())startLocation();else requestLocationPermission();
  fetchWeather(false);
 }
 void stopClock(){
  h.removeCallbacks(clockTick);
  if(locListener!=null){
   try{((android.location.LocationManager)getSystemService(LOCATION_SERVICE))
    .removeUpdates(locListener);}catch(Exception ignored){}
   locListener=null;
  }
  Thread t=wxThread;wxThread=null;if(t!=null)t.interrupt();
  clock=null;playFrame=null;
 }
 void updateClock(){if(clock!=null)clock.update(vi,wxText,wxCode);}
 void startLocation(){
  if(!clockOn||!hasLocationPermission()||locListener!=null)return;
  android.location.LocationManager lm=
   (android.location.LocationManager)getSystemService(LOCATION_SERVICE);
  locListener=new android.location.LocationListener(){
   public void onLocationChanged(android.location.Location loc){handleLocation(loc);}
   public void onProviderEnabled(String p){}
   public void onProviderDisabled(String p){}
   public void onStatusChanged(String p,int s,Bundle e){}
  };
  android.location.Location best=null;
  String[] providers={android.location.LocationManager.PASSIVE_PROVIDER,
   android.location.LocationManager.NETWORK_PROVIDER,
   android.location.LocationManager.GPS_PROVIDER};
  for(String provider:providers){
   try{
    android.location.Location loc=lm.getLastKnownLocation(provider);
    if(loc!=null&&(best==null||loc.getTime()>best.getTime()))best=loc;
   }catch(Exception ignored){}
  }
  if(best!=null)handleLocation(best);
  // No continuous GPS polling: passive/network updates only wake the
  // app after >=1 hour AND >=5 km movement. One single GPS fix is
  // requested only when there is no cached position at all.
  try{lm.requestLocationUpdates(android.location.LocationManager.PASSIVE_PROVIDER,
   60*60*1000L,5000f,locListener);}catch(Exception ignored){}
  try{lm.requestLocationUpdates(android.location.LocationManager.NETWORK_PROVIDER,
   60*60*1000L,5000f,locListener);}catch(Exception ignored){}
  if(best==null&&wxLat==0){
   try{lm.requestSingleUpdate(android.location.LocationManager.GPS_PROVIDER,
    locListener,Looper.getMainLooper());}catch(Exception ignored){}
  }
 }
 void handleLocation(android.location.Location loc){
  if(loc==null||!clockOn)return;
  double lat=loc.getLatitude(),lon=loc.getLongitude();
  double moved=WxGate.distanceM(wxLat,wxLon,lat,lon);
  boolean first=wxLat==0&&wxLon==0;
  long now=System.currentTimeMillis();
  if(!first&&(moved<5000||now-wxLocAt<60*60*1000L))return;
  wxLat=lat;wxLon=lon;wxLocAt=now;
  getPreferences(0).edit().putFloat("wx_lat",(float)lat)
   .putFloat("wx_lon",(float)lon).putLong("wx_loc_at",now).apply();
  fetchWeather(first);
 }
 void fetchWeather(boolean movedFar){
  if(!clockOn||wxBusy||(wxLat==0&&wxLon==0))return;
  if(!WxGate.shouldFetch(wxAt,System.currentTimeMillis(),movedFar,wxText.isEmpty()))return;
  wxBusy=true;
  final double lat=wxLat,lon=wxLon;
  wxThread=new Thread(()->{
   try{
    String place=wxPlace;
    try{
     java.util.List<android.location.Address> rows=
      new android.location.Geocoder(this,Locale.getDefault()).getFromLocation(lat,lon,1);
     if(rows!=null&&!rows.isEmpty()){
      android.location.Address a=rows.get(0);
      place=a.getLocality()!=null?a.getLocality():
       a.getSubAdminArea()!=null?a.getSubAdminArea():
       a.getAdminArea()!=null?a.getAdminArea():"";
     }
    }catch(Exception ignored){}
    HttpURLConnection c=(HttpURLConnection)new URL(
     "https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon
     +"&current=temperature_2m,weather_code,precipitation").openConnection();
    c.setConnectTimeout(8000);c.setReadTimeout(8000);
    c.setRequestProperty("User-Agent","GFrameMemories/3.31");
    String body;
    try{
     if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
     ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
     InputStream in=c.getInputStream();while((n=in.read(buf))>0)out.write(buf,0,n);
     body=out.toString("UTF-8");
    }finally{c.disconnect();}
    org.json.JSONObject cur=new org.json.JSONObject(body).getJSONObject("current");
    double temp=cur.getDouble("temperature_2m");int code=cur.getInt("weather_code");
    double precip=cur.optDouble("precipitation",0);
    if(code>=51&&code<=67&&precip<=0.1)code=3;
    if(code>=80&&code<=82&&precip<=0.1)code=3;
    String cond;
    if(code==0)cond=tr("Clear","Trời quang");
    else if(code<=2)cond=tr("Partly cloudy","Ít mây");
    else if(code==3)cond=tr("Overcast","Nhiều mây");
    else if(code==45||code==48)cond=tr("Fog","Sương mù");
    else if(code>=51&&code<=57)cond=tr("Drizzle","Mưa phùn");
    else if(code>=61&&code<=67)cond=tr("Rain","Mưa");
    else if(code>=71&&code<=77)cond=tr("Snow","Tuyết");
    else if(code>=80&&code<=82)cond=tr("Showers","Mưa rào");
    else if(code>=95)cond=tr("Thunderstorm","Dông");
    else cond="";
    wxPlace=place;wxCode=code;wxAt=System.currentTimeMillis();
    wxText=Math.round(temp)+"°C"+(cond.isEmpty()?"":" · "+cond)
     +(place.isEmpty()?"":" · "+place);
    getPreferences(0).edit().putString("wx_place",wxPlace)
     .putString("wx_text",wxText).putInt("wx_code",wxCode)
     .putLong("wx_at",wxAt).apply();
    h.post(()->updateClock());
   }catch(Exception ignored){/* clock/date remain, weather retries later */}
   finally{wxBusy=false;wxThread=null;}
  });
  wxThread.start();
 }
 void play(){
 cancel();albumField=null;final int choice=mode;playing=true;int id=generation;String url=link;
 getWindow().getDecorView().setSystemUiVisibility(5894);
 FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);
 Motion motion=new Motion();
 if(screen!=null && screen.current!=null)motion.show(screen.current,screen.caption,screen.focus);
 screen=motion;frame.addView(motion);
 ImageView still=new ImageView(this);
 still.setBackgroundColor(Color.BLACK);still.setScaleType(ImageView.ScaleType.FIT_CENTER);
 still.setVisibility(View.GONE);frame.addView(still,new FrameLayout.LayoutParams(-1,-1));
 Runnable clearStill=()->{
    if(still.getAlpha()>0.5f)return; // A newer freeze frame replaced the fading one.
    still.setVisibility(View.GONE);
    android.graphics.drawable.Drawable old=still.getDrawable();still.setImageDrawable(null);
    if(old instanceof android.graphics.drawable.BitmapDrawable){
     android.graphics.Bitmap prior=((android.graphics.drawable.BitmapDrawable)old).getBitmap();
     if(prior!=null)prior.recycle();
    }
   };
 String openingName=albumTitleFor(url);
 TextView loading=label(tr("Opening album…","Đang mở album…")+(openingName.isEmpty()?"":"\n"+openingName),18,Color.WHITE);loading.setGravity(Gravity.CENTER);frame.addView(loading);
 if(motion.current!=null)loading.setVisibility(View.GONE);
 String initial=displayed;
 java.util.concurrent.BlockingQueue<Integer> moves=new java.util.concurrent.ArrayBlockingQueue<>(8);
 controls(frame,id,moves);playFrame=frame;setContentView(frame);startClock(frame);
 if(lockArmed){applyImmersive();startPinning();
  Toast.makeText(this,tr("Slideshow locked · tap next · double-tap previous · hold to unlock",
   "Đã khóa · chạm: ảnh sau · chạm đúp: ảnh trước · nhấn giữ để mở khóa"),Toast.LENGTH_LONG).show();
  h.postDelayed(()->{if(lockArmed&&playing&&!inLockTask()&&!pinDialogOpen){
   Toast.makeText(this,tr("Please accept screen pinning / enable it in Android Settings > Security to block Home swipe",
    "Hãy chấp nhận ghim màn hình / bật Ghim màn hình trong Cài đặt Android > Bảo mật để chặn vuốt về Home"),Toast.LENGTH_LONG).show();
   startPinning();}},2500);}
 Disk disk=new Disk(getCacheDir(),url);
 android.graphics.Point pixels=new android.graphics.Point();
 getWindowManager().getDefaultDisplay().getRealSize(pixels);
 final int width=Math.max(1,pixels.x),height=Math.max(1,pixels.y);
 worker=new Thread(()->{
 final FaceScratch scratch=new FaceScratch();
 final ClipCache clips=choice==0?null:new ClipCache(getCacheDir(),width,height);
 ExecutorService net=Executors.newSingleThreadExecutor();
 class Source {
  Album album;
  volatile Album replacement;
  volatile boolean paging;
  volatile long retryAt;
  long refresh;
  int failures;

  void startPager(Album current,boolean reload){
   paging=true;
   Thread loader=new Thread(()->{
    try{
     Album a=reload?Album.read(url):current;if(reload){a.playback(choice);rememberAlbum(url,a.title);}
     int errors=0;
     while(id==generation&&a.hasMore()&&!Thread.currentThread().isInterrupted()){
      try{
       Thread.sleep(600);a.more();errors=0;
       if(!reload&&id==generation)progress=a.status();
      }catch(IOException e){
       if(++errors>=3)throw e;
       Thread.sleep(5000L*errors);
      }
     }
     // Never replace an active album with an incomplete refresh.
     if(reload&&id==generation&&!Thread.currentThread().isInterrupted()&&!a.hasMore())replacement=a;
    }catch(IOException ignored){
     // Keep the current list; a later attempt obtains a fresh cursor.
    }catch(InterruptedException stop){Thread.currentThread().interrupt();}
    finally{retryAt=SystemClock.elapsedRealtime()+60000; paging=false;}
   });
   h.post(()->{
    if(id!=generation)return;
    if(pager!=null)pager.interrupt();
    pager=loader;loader.start();
   });
  }
  Disk.Shot load(String last)throws Exception{
   if(choice==1)clips.photoBusy=true;
   try{return loadNext(last);}finally{if(choice==1)clips.photoBusy=false;}
  }
  Disk.Shot loadNext(String last)throws Exception{
   if(id!=generation||Thread.currentThread().isInterrupted())throw new InterruptedException();
   if(album==null){
    Album a=Album.read(url);a.playback(choice);rememberAlbum(url,a.title);
    if(id!=generation||Thread.currentThread().isInterrupted())throw new InterruptedException();
    album=a;if(clips!=null)clips.use(a);refresh=SystemClock.elapsedRealtime()+3600000;
    progress=a.status();
    if(a.hasMore())startPager(a,false);
   }
   // The network executor alone adopts the replacement and chooses photos.
   Album next=replacement;
   if(next!=null&&!paging){
    next.inheritCycle(album);album=next;if(clips!=null)clips.use(next);replacement=null;
    refresh=SystemClock.elapsedRealtime()+3600000;progress=album.status();
   }
   long now=SystemClock.elapsedRealtime();
   if(!paging&&replacement==null&&now>=retryAt&&(album.hasMore()||now>=refresh))startPager(album,true);
   if(choice==2)return clips.videoTurn();
   Album.Item item=album.pick(last);
   if(item==null)throw new IOException();
   try{
    Disk.Shot s=new Disk.Shot(item,fetch(item,width,height),true);
    album.fetched(item);failures=0;return s;
   }catch(IOException e){album.retry(item);if(++failures>=3){refresh=0;failures=0;}throw e;}
  }
 }
 Source source=new Source();
 Future<Disk.Shot> pending=null;
 try{
 String last=initial;
 ArrayList<Album.Item> history=new ArrayList<>();
 int cursor=-1,videoErrors=0;
 if(!initial.isEmpty()){history.add(new Album.Item("",initial,motion.caption.split("\n",-1)[0]));cursor=0;}
 long due=0;
 while(id==generation){
  long now=SystemClock.elapsedRealtime();
  Integer cmd=moves.poll(Math.max(0,due-now-20000),TimeUnit.MILLISECONDS);
  if(id!=generation)return;
  if(pending==null){
   String prior=last;
   pending=net.submit(()->source.load(prior));
  }
  if(cmd==null&&due>0)cmd=moves.poll(Math.max(0,due-SystemClock.elapsedRealtime()-650),TimeUnit.MILLISECONDS);
  int target=cursor+(cmd==null?1:cmd);
  if(target<0){
   h.post(()->{if(id==generation)Toast.makeText(Main.this,tr("This is the first photo","Đây là ảnh đầu tiên"),Toast.LENGTH_SHORT).show();});
   if(due>0)due=SystemClock.elapsedRealtime()+30000;continue;
  }
  boolean replay=target<history.size();
  Disk.Shot shot=null;
  if(replay){
   Album.Item old=history.get(target);
   if(old.video&&cmd==null&&choice==1){
    // A historical video cannot bypass the automatic ten-photo interval.
    shot=clips.mixedReady();
    if(shot==null)shot=clips.fallback(disk,last);
    if(shot!=null)history.set(target,shot.item);
   }else if(old.video){
    try{shot=clips.prepare(old);}catch(IOException bad){if(id!=generation)return;}
   }else shot=disk.find(old.url,last);
   if(!old.video&&shot==null&&cmd!=null){
    Future<Disk.Shot> request=net.submit(()->new Disk.Shot(old,fetch(old,width,height),true));
    try{shot=request.get(4,TimeUnit.SECONDS);}catch(ExecutionException|TimeoutException e){request.cancel(true);}
   }
   if(shot==null&&cmd!=null&&cmd<0){
    h.post(()->{if(id==generation)Toast.makeText(Main.this,tr("Could not reload the photo","Chưa tải lại được ảnh"),Toast.LENGTH_SHORT).show();});
    continue;
   }
   if(shot==null){history.subList(target,history.size()).clear();replay=false;}
  }
  // Decide at the transition, keeping the prefetched photo for after the video.
  if(!replay&&choice==1)shot=clips.mixedReady();
  if(shot==null){
   try{
    shot=pending.get(cmd!=null?1400:due==0?600:0,TimeUnit.MILLISECONDS);
    pending=null;
   }catch(ExecutionException e){pending=null;if(choice==2){clips.lastError="Album · "+e.getCause().getClass().getSimpleName();Thread.sleep(2000);}}catch(TimeoutException ignored){}
   if(choice!=2&&(shot==null||(!shot.item.video&&shot.item.url.equals(last)))){
    Disk.Shot backup=disk.find(null,last);
    if(backup!=null)shot=backup;
   }
  }
  if(shot==null){
   if(last.isEmpty()||choice==2)h.post(()->{if(id==generation&&still.getVisibility()!=View.VISIBLE){loading.setVisibility(View.VISIBLE);loading.setText(choice==2?tr("Preparing video… Hold for settings","Đang lưu video… Nhấn giữ để cài đặt")+"\n"+clips.detail(vi,progress):tr("Waiting for photos…\nPress and hold to change albums","Đang chờ ảnh…\nNhấn giữ để đổi album"));}});
   Integer retry=moves.poll(choice==2?300:pending==null?4000:500,TimeUnit.MILLISECONDS);
   if(retry!=null)moves.offer(retry);
   due=0;continue;
  }
  Album.Item item=shot.item;
  String src=item.url,day=item.day;
  if(item.video){
   if(cmd==null&&due>0){
    long wait=due-SystemClock.elapsedRealtime();if(wait>0)Thread.sleep(wait);
   }
   if(id!=generation)return;

   final Disk.Shot playingShot=shot;
   final File local=shot.clip;
   if(local==null||!local.isFile())continue;
   CountDownLatch launched=new CountDownLatch(1);
   h.post(()->{
    if(id==generation){
     if(!url.equals(getPreferences(0).getString("album_v2","")))getPreferences(0).edit().putString("album_v2",url).apply();
     displayed="";loading.setText(tr("Opening video…","Đang mở video…"));
     if(motion.current==null&&still.getVisibility()!=View.VISIBLE)loading.setVisibility(View.VISIBLE);
     Motion labels=new Motion(){
      @Override protected void onDraw(Canvas c){caption(c,caption,1f,SystemClock.uptimeMillis()-start,layoutNow);}
     };
     labels.caption=day+(playingShot.videoPlace.isEmpty()?"":"\n"+playingShot.videoPlace);
     Movie clip=new Movie(frame,worker,()->{
     if(id!=generation)return;
     loading.setVisibility(View.GONE);
     labels.start=SystemClock.uptimeMillis();
     labels.invalidate();
     labels.postDelayed(labels.whiten,CaptionTone.HOLD);
     if(!playingShot.recycled)clips.shown(playingShot);
     if(playingShot.videoPlace.isEmpty()){
      videoDiagnostic=tr("Reading GPS","Đang đọc GPS");
      locate(src,new float[]{Float.NaN,Float.NaN},labels,id,labels.index,day,playingShot);
     }else videoDiagnostic=tr("Cached location","Địa điểm đã lưu");
    });
    labels.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
     public void onViewAttachedToWindow(View v){}
     public void onViewDetachedFromWindow(View v){labels.removeCallbacks(labels.whiten);labels.index++;}
    });
    movie=clip;clip.start(local,labels);
    }
    launched.countDown();
   });
   launched.await();
   Movie clip=movie;if(clip==null||id!=generation)return;

   Integer skip=null;
   while(id==generation&&!clip.done){
    skip=moves.poll();
    if(skip!=null)break;
    java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(5));
    if(Thread.interrupted())throw new InterruptedException();
   }
   if(id!=generation)return;
   String reason=skip!=null?"":clip.error;
   h.post(()->{
    if(id==generation&&clip.freeze(still)){
     motion.current=null;motion.previous=null;motion.focus=null;motion.oldFocus=null;
     motion.index++;motion.invalidate();
    }
    clip.stop();if(movie==clip)movie=null;
    if(id!=generation)return;
    if(!reason.isEmpty()&&choice==2){
     loading.setText(tr("Cannot stream video","Chưa phát được video")+" ("+reason+")\n"+tr("Hold for settings","Nhấn giữ để cài đặt"));
     loading.setVisibility(View.VISIBLE);
    }else loading.setVisibility(View.GONE);
   });
   clip.released.await();
   if(choice==2&&!replay)clips.finished(shot,reason.isEmpty()&&clip.revealed,skip==null);
   else local.delete();
   due=0;
   if(reason.isEmpty()){
    videoErrors=0;
    if(shot.recycled){if(skip!=null)moves.offer(skip);continue;}
    if(!replay)history.add(item);
    cursor=target;if(history.size()>500){history.remove(0);cursor--;}
    last=src;
   }else{
    if(shot.recycled)continue;
    if(replay)history.remove(target);
    if(target<=cursor)cursor--;
    if(choice==2)Thread.sleep(++videoErrors>=3?30000:4000);
   }
   if(skip!=null)moves.offer(skip);
   continue;
  }
  float[] gps={Float.NaN,Float.NaN};
  Bitmap bmp;
  try{bmp=decode(shot.bytes,gps,motion);}catch(IOException|RuntimeException bad){Thread.sleep(300);continue;}
  float[] bounds=scratch.faces(bmp);
  if(cmd==null&&due>0){
   long remaining=due-SystemClock.elapsedRealtime();
   if(remaining>0)Thread.sleep(remaining);
  }
  if(id!=generation)return;
  boolean first=last.isEmpty();
  h.post(()->{
   if(id!=generation)return;
   if(first)getPreferences(0).edit().putString("album_v2",url).apply();
   loading.setVisibility(View.GONE);
   if(clips!=null)clips.shown(null);
   if(still.getVisibility()==View.VISIBLE){
    motion.current=null;
    Movie.fade(still,0f,clearStill);
   }
   displayed=src;motion.show(bmp,day,bounds);
   locate(src,gps,motion,id,motion.index,day,null);
  });
  due=SystemClock.elapsedRealtime()+30000;
  disk.save(shot);
  if(!replay)history.add(item);
  cursor=target;if(history.size()>500){history.remove(0);cursor--;}
  last=src;
 }
 }catch(InterruptedException stopped){return;}finally{scratch.clear();net.shutdownNow();if(clips!=null)clips.close();}
 });worker.start();
 }
 // The resized JPEG can lack GPS. Read only a bounded prefix of the original.
 String videoError(Exception e){
 String m=e.getMessage();
 if(m!=null&&m.matches("HTTP [0-9]{3}"))return tr("Original video · ","Video gốc · ")+m;
 if("Prefix".equals(m))return tr("Metadata outside sequential read window","Máy chủ chỉ cho đọc tuần tự, dữ liệu cần đọc nằm ngoài giới hạn 512 KiB");
 if("MP4".equals(m))return tr("Unrecognized video header","Không nhận diện được đầu tệp video");
 if("Range".equals(m))return tr("Invalid byte range","Phạm vi dữ liệu không hợp lệ");
 if("Host".equals(m))return tr("Unsupported video host","Máy chủ video chưa được hỗ trợ");
 if("Limit".equals(m)||e instanceof java.net.SocketTimeoutException)return tr("Metadata time or size limit","Quá thời gian hoặc giới hạn đọc dữ liệu");
 return tr("Cannot read video metadata","Không đọc được dữ liệu video");
 }
 static boolean originalGps(String src,float[] gps)throws IOException{
 if(!src.matches("https://lh[0-9]+[.]googleusercontent[.]com/[a-zA-Z0-9_/-]+"))return false;
 HttpURLConnection c=Album.open(src+"=d",true,true);
 try(InputStream in=c.getInputStream()){
 byte[] prefix=new byte[65536];int used=0;
 while(used<prefix.length){
 int n=in.read(prefix,used,prefix.length-used);
 if(n<=0)break;
 used+=n;
 }
 if(used<4)return false;
 android.media.ExifInterface exif=new android.media.ExifInterface(new ByteArrayInputStream(prefix,0,used));
 return exif.getLatLong(gps)&&Math.abs(gps[0])<=90&&Math.abs(gps[1])<=180&&(gps[0]!=0||gps[1]!=0);
 }finally{c.disconnect();}
 }
 static final class Place {
  String poi,streetName,area,ward,city,province;
  static String clean(String s){
   if(s==null)return "";
   return s.trim().replaceFirst("\\s+[0-9]{5,6}$","").replaceFirst("(?iu)^thành phố ","TP. ").trim();
  }
  static String key(String s){
   return clean(s).toLowerCase(Locale.ROOT).replaceFirst("^(tp[.]|huyện|tỉnh|xã|phường|quận|thị xã|thị trấn|p[.]|q[.]|tx[.])\\s*","").replaceFirst(" (province|district|city|ward|commune)$","");
  }
  static boolean named(String s){
   return s.matches("(?iu)^(?:trường học|trường tiểu học|trường trung học|trường đại học|bệnh viện|khu vui chơi|khu công nghiệp|trung tâm thương mại|sân vận động|khách sạn|nhà hàng|hồ|biển|bãi biển|bãi tắm|bãi|chùa|nhà thờ|khu du lịch|đảo|vịnh|công viên|thác|đỉnh|bảo tàng|sân bay|cầu|chợ|vườn quốc gia|quảng trường|nhà hát|khu nghỉ dưỡng|suối|đền|lăng|ga|núi) .+|(?iu).+ (?:resort|beach|park|museum|temple|island|lake|airport|pagoda|waterfall|mountain)$");
  }
  void part(String raw){
   String n=clean(raw).replaceFirst("(?iu)^(?:số +)?[0-9]+[a-z]?(?:[/\\-][0-9]+[a-z]?)* +(?=(?:đường|đ[.]|phố|đại lộ|quốc lộ|tỉnh lộ) +)","");
   if(n.isEmpty()||n.length()>85)return;
   if(rejected(n)||n.equalsIgnoreCase("Unnamed Road")||n.equalsIgnoreCase("Đường không tên"))return;
   if(n.matches("(?iu)^(khu phố|kp[.]?|tổ [0-9]+ khu phố|ấp|thôn|xóm|khu dân cư|tổ dân phố|bản|khóm) .+")){
    if(area==null)area=n;
   }else if(n.matches("(?iu)^(đường|đ[.]|phố|đại lộ|quốc lộ|tỉnh lộ|hương lộ) .+")){
    if(streetName==null)streetName=n;
   }else if(named(n)){if(poi==null)poi=n;}
   else if(n.matches("(?iu)^(phường |xã |thị trấn |p[.] ?|tt[.] ?).+|.+ (ward|commune)")){if(ward==null)ward=n;}
   else if(n.matches("(?iu)^tỉnh .+|.+ province")){if(province==null)province=n;}
  }
  static boolean rejected(String s){
   return s==null||s.isEmpty()||s.matches("(?iu).*(?:\\b(?:quận|huyện|quan|huyen|district|county|borough)\\b|thị xã |thi xa |cũ|\\b[QH]\\.).*");
  }
  void add(String feature,String street,String sub,String local,String admin,String address,boolean vietnam){
   String road=clean(street);
   if(vietnam)part(road);
   if(vietnam&&streetName==null&&!rejected(road)&&road.length()<=75&&
      road.matches(".*\\p{L}.*")&&!road.matches("(?iu)^(phường|xã|tỉnh|thành phố|TP[.]|unnamed road|đường không tên|việt nam|vietnam)( .*)?")&&
      !road.matches("(?iu)^[0-9]+[a-z]?(?:/.*)?$")&&!road.contains("+")&&!road.contains(","))streetName=road;
   if(!rejected(feature)&&!feature.equalsIgnoreCase(street))part(feature);
   for(String part:address.split(","))part(part);
   if(!rejected(admin)&&province==null)province=clean(admin);
   if(!rejected(sub))part(sub);
   if(!rejected(local))part(local);
   if(!vietnam){
    if(ward==null&&!rejected(sub))ward=clean(sub);
    if(city==null&&!rejected(local))city=clean(local);
   }
  }
  String detail(String admin){
   Set<String> used=new HashSet<>();
   for(String component:admin.split(","))used.add(key(component));
   String result="";
   for(int i=0;i<3;i++){
    String candidate=i==0?poi:i==1?streetName:area;
    if(i==2&&!result.isEmpty())break;
    if(!rejected(candidate)&&used.add(key(candidate)))result+=result.isEmpty()?candidate:", "+candidate;
   }
   return result;
  }
  String grouped(String admin){
   String first=detail(admin);
   return first.isEmpty()?admin:admin.isEmpty()?first:first+"\n"+admin;
  }
  String label(){return grouped(adminLabel()).replace("\n",", ");}
  String adminLabel(){
   StringBuilder out=new StringBuilder();Set<String> used=new HashSet<>();
   for(String item:new String[]{ward,city!=null?city:province}){
    if(rejected(item)||!used.add(key(item)))continue;
    if(out.length()>0)out.append(", ");
    out.append(item);
   }
   return out.toString();
  }
  boolean missingDetail(String local){return detail(local.isEmpty()?adminLabel():local).isEmpty();}
 }
 int lookup(Place place,double lat,double lon,Locale language,boolean knownVN){
  try{
   android.location.Geocoder geo=new android.location.Geocoder(getApplicationContext(),language);
   List<android.location.Address> rows=geo.getFromLocation(lat,lon,8);
   if(rows==null)return 0;
   for(android.location.Address a:rows){
    StringBuilder address=new StringBuilder();
    for(int i=0;i<=a.getMaxAddressLineIndex();i++)address.append(a.getAddressLine(i)).append(',');
    place.part(a.getPremises());
    place.add(a.getFeatureName(),a.getThoroughfare(),a.getSubLocality(),a.getLocality(),a.getAdminArea(),address.toString(),knownVN||"VN".equalsIgnoreCase(a.getCountryCode()));
   }
   return rows.size();
  }catch(Exception unavailable){return -1;}
 }
 // Only accessed on the single places worker. Never cache failed lookups.
 final LinkedHashMap<String,String> detailCache=new LinkedHashMap<>();
 long detailExpiry;
 void locate(String src,float[] gps,Motion target,int id,int seq,String day,Disk.Shot shot){
 File video=shot==null?null:shot.clip;
 if(video==null&&Build.VERSION.SDK_INT<24)return;
 if(resolving){resolving=false;addressDiagnostic=tr("Media changed during lookup","Đã đổi nội dung khi đang tra cứu");}
 places.execute(()->{
 try{
 if(generation!=id||target.index!=seq)return;
 if(video==null){
  if(Float.isNaN(gps[0])&&!originalGps(src,gps))return;
 }else if(!VideoGps.read(video,null,gps)){
  if(generation!=id||target.index!=seq||!video.isFile())return;
  try(VideoStream metadata=new VideoStream(src,0)){
   if(!VideoGps.read(null,metadata,gps)){
    if(generation==id&&target.index==seq)videoDiagnostic=metadata.prefixOnly&&!metadata.sawMovie&&
     (metadata.failure==null||"Prefix".equals(metadata.failure.getMessage()))?
     tr("Movie metadata not reached · sequential response","Chưa đọc tới thông tin video · máy chủ chỉ gửi tuần tự"):
     metadata.failure==null?
     tr("No readable GPS tag","Không đọc được thẻ GPS"):videoError(metadata.failure);
    return;
   }
  }
 }
 if(generation!=id||target.index!=seq)return;
 if(shot!=null)videoDiagnostic=tr("GPS found, waiting for address","Đã có GPS, đang tra địa chỉ");
 long clock=SystemClock.elapsedRealtime();
 if(clock>=detailExpiry){detailCache.clear();detailExpiry=clock+3600000L;}
 String cacheKey=(vi?"vi":"en")+gps[0]+","+gps[1];
 String saved=detailCache.get(cacheKey);
 if(saved!=null){
  if(shot!=null){shot.videoPlace=saved;videoDiagnostic=tr("Cached location","Địa điểm đã lưu");}
  finishLookup(tr("Detailed location from cache","Địa chỉ chi tiết từ bộ nhớ đệm"));
  h.post(()->{if(generation==id&&target.index==seq){target.caption=day+"\n"+saved;target.invalidate();}});
  return;
 }
 String found="";
 if(gps[0]>7&&gps[0]<24&&gps[1]>101&&gps[1]<118){
  try{found=Vietnam.find(gps[0],gps[1]);}catch(IOException|RuntimeException unavailable){}
 }
 final String local=found;
 if(shot!=null&&generation==id&&target.index==seq){
  shot.videoPlace=local;
  videoDiagnostic=local.isEmpty()?tr("GPS found, no address returned","Đã có GPS, chưa có địa chỉ"):tr("Location available","Đã có địa điểm");
 }
 if(!local.isEmpty())h.post(()->{if(generation==id&&target.index==seq){target.caption=day+"\n"+local;target.invalidate();}});
 if(generation!=id||target.index!=seq)return;
 final String kind=shot==null?tr("Photo · ","Ảnh · "):tr("Video · ","Video · ");
 resolving=true;
 addressDiagnostic=kind+tr("Looking up details","Đang tra địa chỉ chi tiết");
 double lat=Math.round(gps[0]*10000d)/10000d,lon=Math.round(gps[1]*10000d)/10000d;
 Locale vn=new Locale("vi","VN");
 final Place candidate=new Place();
 boolean knownVN=!local.isEmpty();
 Locale primary=vi||knownVN?vn:Locale.ENGLISH;
 Integer count=geocoder.run(()->{
  if(!android.location.Geocoder.isPresent())return -1;
  int first=lookup(candidate,lat,lon,primary,knownVN);
  if(!Thread.currentThread().isInterrupted()&&generation==id&&target.index==seq&&candidate.missingDetail(local)){
   int other=lookup(candidate,lat,lon,primary==vn?Locale.ENGLISH:vn,knownVN);
   if(other>0)return Math.max(0,first)+other;
   if(other<0&&first==0)return -1;
  }
  return first;
 },2000);
 if(generation!=id||target.index!=seq)return;
 // A late worker can only mutate its own discarded candidate.
 Place place=count==null?new Place():candidate;
 int hits=count==null?-1:count;
 String source=kind+(count==null?tr("Android busy or timed out · ","Android bận hoặc quá 2 giây · "):"");
 String detail=place.detail(local.isEmpty()?place.adminLabel():local);
 String outcome=source+(hits<0?tr("Address service error","Lỗi dịch vụ tra địa chỉ"):
  hits==0?tr("No addresses returned","Dịch vụ không trả về địa chỉ"):
  hits+tr(" results · "," kết quả · ")+(detail.isEmpty()?tr("No usable details","Không lọc được đường hoặc địa danh"):tr("Details found","Đã có địa chỉ chi tiết")));
 if(detail.isEmpty()){
  addressDiagnostic=source+tr("Checking OpenFreeMap","Đang tra OpenFreeMap");
  try{
   String nearby=Nearby.find(lat,lon);
   if(generation!=id||target.index!=seq)return;
   String admin=local.isEmpty()?place.adminLabel():local;
   if(!Place.rejected(nearby)&&!Place.key(nearby).isEmpty()&&!Place.key(admin).contains(Place.key(nearby))){
    place.poi=tr("Near ","Gần ")+nearby;
    detail=place.detail(admin);
   }
   outcome=source+(detail.isEmpty()?tr("OpenFreeMap · No nearby name","OpenFreeMap · Không có tên đủ gần"):tr("OpenFreeMap · Nearby name found","OpenFreeMap · Đã tìm thấy tên gần đây"));
  }catch(IOException|RuntimeException err){
   if(generation!=id||target.index!=seq)return;
   outcome=source+"OpenFreeMap · "+(err instanceof IOException?err.getMessage():Nearby.reason(err));
  }
 }
 if(generation!=id||target.index!=seq)return;
 finishLookup(outcome);
 if(!local.isEmpty()&&detail.isEmpty())return;
 String label=place.grouped(local.isEmpty()?place.adminLabel():local);
 if(label.isEmpty())return;
 if(shot!=null&&generation==id&&target.index==seq){
  shot.videoPlace=label;videoDiagnostic=tr("Location available","Đã có địa điểm");
 }
 if(!detail.isEmpty()){
  if(detailCache.size()>=64)detailCache.remove(detailCache.keySet().iterator().next());
  detailCache.put(cacheKey,label);
 }
 String title=day+"\n"+label;
 h.post(()->{if(generation==id&&target.index==seq){target.caption=title;target.invalidate();}});
 }catch(Exception ignored){
  if(resolving&&generation==id&&target.index==seq)finishLookup(tr("Detail lookup failed","Tra địa chỉ chi tiết thất bại"));
  if(shot!=null&&generation==id&&target.index==seq&&shot.videoPlace.isEmpty())
   videoDiagnostic=Float.isNaN(gps[0])?videoError(ignored):tr("Address lookup failed","Tra địa chỉ thất bại");
 }
 });
 }
 static class Modern {
  static Bitmap decode(PhotoData file,int sw,int sh)throws IOException{
   ImageDecoder.Source input=ImageDecoder.createSource(java.nio.ByteBuffer.wrap(file.data,0,file.size));
   return ImageDecoder.decodeBitmap(input,(decoder,info,source)->{
    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
    double ratio=PhotoData.scale(w,h,sw,sh);
    if(ratio<1)decoder.setTargetSize((int)Math.ceil(w*ratio),(int)Math.ceil(h*ratio));
    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
   });
  }
 }
 PhotoData fetch(Album.Item item,int width,int height)throws IOException{
  HttpURLConnection c=Album.open(item.url+Highlights.photo(width,height,item.width,item.height),true);
  PhotoData file;
  try(InputStream stream=c.getInputStream()){
   file=new PhotoData(stream,c.getContentEncoding()==null?c.getContentLength():-1);
  }finally{c.disconnect();}
  return file;
 }
 Bitmap decode(PhotoData file,float[] gps,Motion view)throws IOException{
  if(Build.VERSION.SDK_INT>=24)try{
   android.media.ExifInterface exif=new android.media.ExifInterface(new ByteArrayInputStream(file.data,0,file.size));
   if(!exif.getLatLong(gps)||(gps[0]==0&&gps[1]==0))gps[0]=Float.NaN;
  }catch(Exception ignored){gps[0]=Float.NaN;}
  int sw=view.vw,sh=view.vh;
  if(sw<1||sh<1){
   android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
   sw=metrics.widthPixels;sh=metrics.heightPixels;
  }
  if(Build.VERSION.SDK_INT>=28)try{return Modern.decode(file,sw,sh);}catch(IOException ignored){}
  BitmapFactory.Options opt=new BitmapFactory.Options();
  opt.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(file.data,0,file.size,opt);
  double ratio=PhotoData.scale(opt.outWidth,opt.outHeight,sw,sh);
  opt.inSampleSize=1;
  while(opt.inSampleSize<512&&opt.inSampleSize*2*ratio<=1)opt.inSampleSize*=2;
  opt.inJustDecodeBounds=false;opt.inPreferredConfig=Bitmap.Config.ARGB_8888;
  Bitmap b=BitmapFactory.decodeByteArray(file.data,0,file.size,opt);
  if(b==null)throw new IOException();
  return b;
 }
 class Motion extends View {
  boolean active=true;
  volatile int vw,vh;
  protected void onSizeChanged(int w,int h,int oldW,int oldH){vw=w;vh=h;}
  Bitmap current,previous;
  final Runnable release=()->{previous=null;oldCaption="";invalidate();};
  long start,oldStart;
  volatile int index;
  boolean reverse,oldReverse;
  final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  final RectF dst=new RectF(),source=new RectF();
  final Matrix matrix=new Matrix();
  final Pan pan=new Pan();
  Motion(){super(Main.this);}
  String caption="",oldCaption="";
  final android.text.TextPaint text=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
  final Typeface dateFace=Typeface.create("sans-serif-medium",Typeface.NORMAL);
  final Paint marker=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path pin=new Path();
  {
   pin.setFillType(Path.FillType.EVEN_ODD);
   pin.moveTo(0,10);
   pin.cubicTo(-2,7,-7,2,-7,-3);
   pin.cubicTo(-7,-12.3f,7,-12.3f,7,-3);
   pin.cubicTo(7,2,2,7,0,10);
   pin.close();
   pin.addCircle(0,-3,2.9f,Path.Direction.CW);
  }
  final Runnable whiten=this::invalidate;
  final class Row {
   String line="";
   float font;
   void fit(String value,float size,float available,boolean date){
    text.setTypeface(date?dateFace:Typeface.DEFAULT);
    text.setTextSize(size);
    float width=text.measureText(value);
    font=width>available?Math.max(dp(12),size*available/width):size;
    text.setTextSize(font);
    line=width>available?android.text.TextUtils.ellipsize(value,text,available,android.text.TextUtils.TruncateAt.END).toString():value;
   }
  }
  final class CaptionLayout {
   final Row date=new Row(),first=new Row(),second=new Row();
   String value;
   int width,height;
   float locSize;
   void prepare(String title){
    if(value==title&&width==getWidth()&&height==getHeight())return;
    value=title;width=getWidth();height=getHeight();
    float size=Math.min(dp(24),Math.max(dp(17),Math.min(width,height)*.045f));
    float step=getResources().getDisplayMetrics().scaledDensity;
    locSize=Math.max(dp(12),Math.max(dp(14),size*.82f)-step);
    float available=width-2*dp(21);
    int split=title.indexOf('\n');
    date.fit(split<0?title:title.substring(0,split),size+step,available,true);
    first.line=second.line="";
    if(split<0)return;
    available-=locSize*1.08f;
    String location=title.substring(split+1);
    int boundary=location.indexOf('\n');
    String single=boundary<0?location:location.replace("\n",", ");
    text.setTypeface(Typeface.DEFAULT);text.setTextSize(locSize);
    if(boundary>=0&&text.measureText(single)>available){
     second.fit(location.substring(boundary+1),locSize,available,false);
     single=location.substring(0,boundary);
    }
    first.fit(single,locSize,available,false);
   }
  }
  final CaptionLayout layoutNow=new CaptionLayout(),layoutOld=new CaptionLayout();
  float captionRow(Canvas c,Row row,float bottom,float size,boolean isDate,boolean drawPin,float opacity,int color){
   if(row.line.isEmpty())return bottom;
   float left=dp(21),gap=isDate?0:size*1.08f;
   text.setTypeface(isDate?dateFace:Typeface.DEFAULT);
   text.setTextSize(row.font);
   float base=bottom-text.descent(),top=base+text.ascent();
   int alpha=Math.round(255*opacity);
   text.setColor(color);text.setAlpha(alpha);
   text.setShadowLayer(dp(3),0,dp(1),Color.argb(Math.round(225*opacity),0,0,0));
   if(drawPin){
    marker.setColor(color);marker.setAlpha(alpha);
    marker.setShadowLayer(3,0,1.2f,Color.argb(Math.round(225*opacity),0,0,0));
    c.save();
    c.translate(left+size*.36f,base-text.getTextSize()*.36f);
    c.scale(size/21f,size/21f);
    c.drawPath(pin,marker);
    c.restore();
   }
   c.drawText(row.line,left+gap,base,text);
   return top;
  }
  void caption(Canvas c,String title,float opacity,long age,CaptionLayout layout){
   if(title.isEmpty()||opacity<=0||getWidth()<dp(80))return;
   layout.prepare(title);
   float bottom=getHeight()-dp(19);
   int location=CaptionTone.at(CYAN,age);
   if(!layout.second.line.isEmpty())
    bottom=captionRow(c,layout.second,bottom,layout.locSize,false,false,opacity,location)-dp(2);
   if(!layout.first.line.isEmpty())
    bottom=captionRow(c,layout.first,bottom,layout.locSize,false,true,opacity,location)-dp(3);
   captionRow(c,layout.date,bottom,0,true,false,opacity,CaptionTone.at(0xff39ff14,age));
   if(current==null&&age>=CaptionTone.HOLD&&age<CaptionTone.END)postInvalidateOnAnimation();
  }
  float[] focus,oldFocus;
  void show(Bitmap next,String title,float[] bounds){
   oldFocus=focus;focus=bounds;
   h.removeCallbacks(release);h.postDelayed(release,Movie.FADE);
   oldCaption=caption;caption=title;
   oldReverse=reverse;reverse=java.util.concurrent.ThreadLocalRandom.current().nextBoolean();
   previous=current;oldStart=start;current=next;start=SystemClock.uptimeMillis();index++;invalidate();
  }
  float captionAlpha;
  void layer(Canvas c,Bitmap photo,long age,boolean backwards,int alpha){
   int w=getWidth(),h=getHeight();
   if(w==0||h==0)return;
   float[] group=photo==current?focus:oldFocus;
   boolean closeup=pan.canZoom(photo.getWidth(),photo.getHeight(),w,h,group);
   pan.frame(photo.getWidth(),photo.getHeight(),w,h,age,backwards,closeup);
   captionAlpha=closeup?Math.max(0f,Math.min(1f,(28000-age)/800f)):1f;
   pan.focus(photo.getWidth(),photo.getHeight(),age,group);
   dst.set(0,0,w,h);
   source.set((float)pan.left,(float)pan.top,(float)(pan.left+pan.width),(float)(pan.top+pan.height));
   matrix.setRectToRect(source,dst,Matrix.ScaleToFit.FILL);
   paint.setAlpha(alpha);
   c.drawBitmap(photo,matrix,paint);
  }
  protected void onDraw(Canvas c){
   if(!active||current==null)return;
   long now=SystemClock.uptimeMillis(),age=now-start;
   if(age>=Movie.FADE)previous=null;
   if(previous!=null){
    layer(c,previous,now-oldStart,oldReverse,255);
    float a=(float)(0.5-0.5*Math.cos(Math.PI*age/Movie.FADE));
    caption(c,oldCaption,captionAlpha,now-oldStart,layoutOld);
    layer(c,current,age,reverse,Math.round(a*255));
    caption(c,caption,a*captionAlpha,age,layoutNow);
   }else {layer(c,current,age,reverse,255);caption(c,caption,captionAlpha,age,layoutNow);}
   // No movement before pan starts, or after it and the last caption change finish.
   if(previous==null&&age<1500){postInvalidateDelayed(1500-age);return;}
   if(age< (pan.canZoom(current.getWidth(),current.getHeight(),getWidth(),getHeight(),focus)?28000:29000))
    postInvalidateOnAnimation();
  }
 }
}

final class BoundedLookup {
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,
   new SynchronousQueue<Runnable>(),new ThreadPoolExecutor.AbortPolicy());
 <T> T run(Callable<T> job,long millis)throws InterruptedException{
  Future<T> result;
  try{result=worker.submit(job);}catch(RejectedExecutionException busy){return null;}
  try{return result.get(millis,TimeUnit.MILLISECONDS);}
  catch(TimeoutException|ExecutionException unavailable){return null;}
  finally{result.cancel(true);}
 }
 void close(){worker.shutdownNow();}
}

final class CaptionTone {
 static final long HOLD=10000,END=10300;
 static int at(int color,long age){
  if(age<=HOLD)return color;
  if(age>=END)return 0xffffffff;
  float t=(age-HOLD)/(float)(END-HOLD);
  t=t*t*(3-2*t);
  int rgb=0xff000000;
  for(int shift=0;shift<=16;shift+=8){
   int channel=(color>>>shift)&255;
   rgb|=Math.round(channel+(255-channel)*t)<<shift;
  }
  return rgb;
 }
}
