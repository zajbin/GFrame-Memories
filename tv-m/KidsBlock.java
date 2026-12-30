package io.github.terry.gframetv.m;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.media.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
// Full-screen block shown when a kids-limited app runs out of time
// (Terry 2026-12-28). Chromecast-style circle PIN (PinCircle): two
// frames on a simulated remote disc (Menu toggles, digits 0-9 shuffled fresh each time),
// NO visual feedback on digit press. All unlock codes are 4
// digits: HHMM minute code (+-5 minutes) for 15 minutes, DDHH
// hour code until the end of the hour, DDMM date code for the
// rest of today; a collision grants the shortest time first.
// None touches the admin PIN. The formulas are NOT shown here.
// Correct admin PIN -> choose extension 1/15/30/45/60m, 12h or 24h,
// then return to the app. Forgot PIN -> hard math challenge; solving
// it clears the PIN (adult then sets a new one in Settings).
// Back deletes a digit; Home goes to GFrameTV Home, never back
// into the blocked app. Guidance is only Menu/Back (no Home line,
// Terry 2026-12-28 23:04). Four password boxes show a filled dot
// per digit entered (expanding past 4 for a longer admin PIN),
// clearing when a wrong entry resets.
public class KidsBlock extends Activity{
 String pkg="",launchPkg="",label="";boolean vi=true;
 TextView msg,sub,title,quizMsg;String quizFeedback="";LinearLayout root,right,padBox,extBox,pinBoxes,quizBox,choiceBox;PinCircle circle;ClockCluster clock;
 Button quizBtn,choicePin,choiceQuiz;KidsQuiz.Q quiz;int mode=2;boolean quizLevels=true; //2 quiz default 1 PIN
 CelebrateView celebrate;android.animation.ValueAnimator celebrateAnim;
 int quizCorrect=0,quizWrong=0,quizAsked=0;boolean quizRunning=false;
 boolean quizStarted=false;int quizPage=0;String quizResultText=""; //0 intro 1 question 2 confirm 3 result
 // English curriculum (KidsEnglish): TTS listening through the
 // TV speaker (no speaking/recording, no typing), word-tile
 // sentence building and pair matching, all remote-only.
 MediaPlayer engPlayer;
 int engGen;final ArrayDeque<String> engQueue=new ArrayDeque<>();
 String engFullText="";
 final java.util.List<Integer> orderSel=new ArrayList<>();
 int matchSel=-1,matchErrors=0;boolean[] matchDone;
 final Handler h=new Handler(Looper.getMainLooper());
 final Runnable clockTick=()->{updateClock();h.postDelayed(this.clockTick,20000);};
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 String tr(String en,String vn){return vi?vn:en;}
 protected void onCreate(Bundle b){
  super.onCreate(b);
  vi=getSharedPreferences("Main",0).getBoolean("vietnamese",true);
  pkg=getIntent().getStringExtra("pkg");if(pkg==null)pkg="";
  launchPkg=getIntent().getStringExtra("launch_pkg");
  if(launchPkg==null||launchPkg.isEmpty())launchPkg=pkg;
  if(Kids.EXT.equals(pkg))label=tr("External input","Cổng ngoài");
  else try{label=String.valueOf(getPackageManager().getApplicationLabel(
   getPackageManager().getApplicationInfo(pkg,0)));}
  catch(Exception e){label=pkg;}
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  // Circle LEFT, title/guidance RIGHT (Terry 2026-12-28 photo:
  // stacked layout clipped the disc top/bottom and the guidance
  // ran off both sides). Disc is sized to fit the screen height.
  root=new LinearLayout(this);root.setOrientation(0);
  root.setGravity(Gravity.CENTER_VERTICAL);
  root.setBackgroundColor(0xff050807);
  root.setPadding(dp(48),dp(32),dp(48),dp(32));
  root.setClipChildren(false);root.setClipToPadding(false);
  padBox=new LinearLayout(this);padBox.setOrientation(1);
  padBox.setGravity(Gravity.CENTER);
  int side=Math.min(dp(400),Math.min(
   (getResources().getDisplayMetrics().heightPixels-dp(80))*100/142,
   getResources().getDisplayMetrics().widthPixels*38/100));
  root.addView(padBox,new LinearLayout.LayoutParams(side,-1));
  right=new LinearLayout(this);right.setOrientation(1);
  right.setGravity(Gravity.CENTER_VERTICAL);
  right.setPadding(dp(36),0,0,0);
  right.setClipChildren(false);right.setClipToPadding(false);
  root.addView(right,new LinearLayout.LayoutParams(0,-1,1f));
  title=new TextView(this);
  title.setText(Kids.limitMin(this,pkg)<0
   ?tr("Parent approval needed","Cần người lớn gia hạn")
   :tr("Time is up","Đã hết thời gian"));
  title.setTextColor(0xffaeff62);title.setTextSize(34);
  title.setTypeface(Typeface.DEFAULT_BOLD);
  right.addView(title,new LinearLayout.LayoutParams(-1,-2));
  sub=new TextView(this);
  // Concise guidance only: Menu changes the digit layout, Back
  // deletes a digit. No Home line (Terry 2026-12-28 23:04).
  sub.setText(label+" · "+Kids.fmtUsed(Kids.usedSec(this,pkg),vi)
   +" / "+Kids.fmtMin(Kids.limitMin(this,pkg),vi));
  sub.setTextColor(0xffd7dee2);sub.setTextSize(18);
  sub.setPadding(0,dp(10),0,dp(6));
  right.addView(sub,new LinearLayout.LayoutParams(-1,-2));
  pinBoxes=new LinearLayout(this);pinBoxes.setOrientation(0);
  pinBoxes.setPadding(0,dp(14),0,dp(4));
  right.addView(pinBoxes,new LinearLayout.LayoutParams(-1,-2));
  msg=new TextView(this);msg.setTextColor(0xffffbe99);msg.setTextSize(16);
  msg.setMinHeight(dp(28));
  right.addView(msg,new LinearLayout.LayoutParams(-1,-2));
  // Quiz self-extension (Terry 2026-12-29 18:01): run of
  // questions one year above the child's age, English 40%,
  // +1 minute per correct answer accumulated, difficulty up
  // every correct answer, stop any time, 3 wrong ends the run
  // keeping the minutes earned, no question limit.
  quizBox=new LinearLayout(this);quizBox.setOrientation(1);
  quizBox.setClipChildren(false);quizBox.setClipToPadding(false);
  quizBox.setVisibility(View.GONE);
  right.addView(quizBox,new LinearLayout.LayoutParams(-1,-2));
  // First screen: two choices (Terry 2026-12-29 16:57) —
  // 1 enter password to extend, 2 answer a question to extend.
  // Remote Up/Down + OK; PIN disc / quiz appear only after choice.
  choiceBox=new LinearLayout(this);choiceBox.setOrientation(1);
  choiceBox.setClipChildren(false);choiceBox.setClipToPadding(false);
  right.addView(choiceBox,new LinearLayout.LayoutParams(-1,-2));
  choicePin=key(tr("1. Enter password to extend","1. Nhập mật khẩu gia hạn"));
  choicePin.setTextSize(22);choicePin.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
  choicePin.setPadding(dp(24),0,dp(24),0);
  choicePin.setOnClickListener(x->showPin());
  LinearLayout.LayoutParams c1=new LinearLayout.LayoutParams(dp(560),dp(64));
  c1.topMargin=dp(18);choiceBox.addView(choicePin,c1);
  boolean hasChild=Kids.hasChild(this);
  choiceQuiz=key(hasChild?tr("2. Answer a question to extend","2. Làm câu hỏi gia hạn")
   :tr("2. Answer a question (no child profile yet)","2. Làm câu hỏi gia hạn (chưa khai báo hồ sơ bé)"));
  choiceQuiz.setTextSize(22);choiceQuiz.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
  choiceQuiz.setPadding(dp(24),0,dp(24),0);
  choiceQuiz.setOnClickListener(x->{
   if(Kids.hasChild(this))showQuizLevels();
   else msg.setText(tr("Declare the child profile in Settings first.",
    "Khai báo hồ sơ bé trong Cài đặt trước nhé."));});
  LinearLayout.LayoutParams c2=new LinearLayout.LayoutParams(dp(560),dp(64));
  c2.topMargin=dp(14);choiceBox.addView(choiceQuiz,c2);
  quizBtn=choiceQuiz;
  circle=new PinCircle(this,Kids.pinLen(this),new PinCircle.Listener(){
   public boolean onPin(String pin){return submit(pin);}
   public void onCancel(){goHome();}
   public void onMenu(){
    new android.app.AlertDialog.Builder(KidsBlock.this,
     android.R.style.Theme_Material_Dialog_Alert)
     .setTitle(tr("Options","Tuỳ chọn"))
     .setItems(new String[]{
      tr("Forgot PIN? Solve a math problem","Quên mật khẩu? Giải bài toán"),
      tr("Back to Home","Về màn hình chính")},
      (d,w)->{if(w==0)mathDialog();else goHome();}).show();}
  });
  circle.onCountChanged=()->updatePinBoxes();
  updatePinBoxes();
  circle.unlockCheck=true; // all unlock codes checked at 4 digits
  circle.backDeleteOnly=true; // Back only deletes; Home goes Home
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(side,side*142/100);
  clp.gravity=Gravity.CENTER;padBox.addView(circle,clp);
  extBox=new LinearLayout(this);extBox.setOrientation(1);
  extBox.setClipChildren(false);extBox.setClipToPadding(false);
  extBox.setGravity(Gravity.CENTER_VERTICAL);
  extBox.setVisibility(View.GONE);
  right.addView(extBox,new LinearLayout.LayoutParams(-1,-2));
  // Clock/date/weather cluster exactly as Home (Terry 2026-12-28):
  // same ClockCluster, top-right, 32dp overscan margins, so a parent
  // can glance at time/date and enter the unlock code easily.
  FrameLayout frame=new FrameLayout(this);
  frame.addView(root,new FrameLayout.LayoutParams(-1,-1));
  clock=new ClockCluster(this);
  FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
  cp.topMargin=dp(32);cp.rightMargin=dp(32);frame.addView(clock,cp);
  // Clock/weather only on the adult password page (Terry
  // 2026-12-30): on quiz pages a long question header ran
  // under the cluster and the text overlapped. Quiz is the
  // default page, so start hidden; showPin() reveals it.
  clock.setVisibility(View.GONE);
  // Correct-answer celebration popup (Terry 2026-12-30):
  // non-focusable overlay, so the next question is already
  // rendered behind it and remote focus never leaves the
  // answers; it pops, holds briefly, then fades by itself.
  celebrate=new CelebrateView(this);
  celebrate.setFocusable(false);celebrate.setClickable(false);
  celebrate.setVisibility(View.GONE);
  FrameLayout.LayoutParams celp=new FrameLayout.LayoutParams(
   dp(560),dp(300),Gravity.CENTER);
  frame.addView(celebrate,celp);
  setContentView(frame);
  updateClock();h.postDelayed(clockTick,20000);fetchWeather();
  padBox.setVisibility(View.GONE);pinBoxes.setVisibility(View.GONE);
  choiceBox.setVisibility(View.GONE);
  // Quiz first by default (Terry 2026-12-29 17:00): difficulty
  // choices prominent, parent password a smaller secondary button.
  showQuizLevels();
  // Foreground-only data-pack update (throttled inside).
  EnglishData.checkAsync(this,false,null);
 }

 void setClockVisible(boolean v){
  if(clock!=null)clock.setVisibility(v?View.VISIBLE:View.GONE);
  if(v)updateClock();
 }
 void showPin(){
  hideCelebrate();
  setClockVisible(true);
  mode=1;choiceBox.setVisibility(View.GONE);quizBox.setVisibility(View.GONE);
  padBox.setVisibility(View.VISIBLE);pinBoxes.setVisibility(View.VISIBLE);
  sub.setText(label+" · "+Kids.fmtUsed(Kids.usedSec(this,pkg),vi)
   +" / "+Kids.fmtMin(Kids.limitMin(this,pkg),vi)+"\n"
   +tr("Menu: change digit layout\nBack: delete digit",
       "Menu: đổi layout số\nQuay lại: xoá số"));
  msg.setVisibility(View.VISIBLE);msg.setText("");circle.requestFocus();
 }
 void showChoices(){showQuizLevels();}
 // No visible Password button anywhere on quiz/result/
 // no-profile pages (Terry 2026-12-30): hide it from the
 // child; a parent opens the PIN page with remote Menu only.
 // Four password boxes, filled dot per digit entered; expands
 // past 4 while a longer admin PIN is being entered, and clears
 // back to four empty boxes when a wrong entry resets.
 void updatePinBoxes(){
  if(pinBoxes==null||circle==null)return;
  int entered=circle.buf.length(),n=Math.max(4,entered);
  pinBoxes.removeAllViews();
  for(int i=0;i<n;i++){
   TextView b=new TextView(this);
   b.setText(i<entered?"●":"");
   b.setTextColor(0xffaeff62);b.setTextSize(26);
   b.setGravity(Gravity.CENTER);
   GradientDrawable d=new GradientDrawable();d.setColor(0xff10161a);
   d.setCornerRadius(dp(10));d.setStroke(dp(2),0xff3d5a43);
   b.setBackground(d);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(56),dp(64));
   if(i>0)lp.leftMargin=dp(12);
   pinBoxes.addView(b,lp);
  }
 }
 void updateClock(){if(clock!=null)clock.update(vi,Main.weatherText,Main.weatherCode);}
 protected void onPause(){stopGlow();hideCelebrate();stopEngAudio();
  // Covered by another app: cancel every download/thread so
  // nothing runs behind it (Terry 2026-12-30).
  EnglishData.cancel();AiEnglish.cancel();
  h.removeCallbacks(clockTick);
  HttpURLConnection wc=weatherConn;weatherConn=null;
  if(wc!=null)wc.disconnect();
  super.onPause();}
 protected void onDestroy(){stopGlow();hideCelebrate();EnglishData.cancel();AiEnglish.cancel();h.removeCallbacks(clockTick);
  h.removeCallbacks(extTimeout);
  stopEngAudio();
  super.onDestroy();}
 // Online English audio (Terry 2026-12-30): TV always has
 // network as a launcher, so audio/content download from
 // the data pack and cache on the TV (EnglishData) instead
 // of bloating the APK; new lessons need no APK update.
 // Downloads run only while this page is in front:
 // onPause cancels them, nothing loads behind another app.
 void stopEngAudio(){
  engGen++;engQueue.clear();
  releaseEngPlayer();
 }
 void releaseEngPlayer(){
  if(engPlayer!=null){
   try{engPlayer.stop();}catch(Exception ignored){}
   try{engPlayer.release();}catch(Exception ignored){}
   engPlayer=null;
  }
 }
 // Long passages play sentence by sentence (Terry 2026-12-30):
 // each sentence has its own natural-voice audio file in the
 // online pack, downloaded on demand and cached; the next
 // sentence prefetches while the current one plays, so a long
 // text never needs one huge file or the TV's robotic TTS.
 static List<String> splitSentences(String text){
  List<String> out=new ArrayList<>();
  for(String p:text.trim().split("(?<=[.!?])\\s+(?=[A-Z0-9\"'])"))
   if(!p.trim().isEmpty())out.add(p.trim());
  return out;
 }
 void showAudioFallback(String text){
  if(mode==2&&quizPage==1)
   setQuizMsg(tr("Could not play the sound. Read: ",
    "Chưa phát được âm thanh. Đọc nhé: ")+text);
 }
 void speak(String text){
  if(text==null||text.isEmpty())return;
  try{
   AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
   int vol=am==null?-1:am.getStreamVolume(AudioManager.STREAM_MUSIC);
   if(vol==0){
    setQuizMsg(tr("TV volume is 0. Turn the volume up, then tap Listen again.",
     "Âm lượng TV đang 0. Tăng âm lượng rồi bấm Nghe lại nhé."));
    return;
   }
  }catch(Exception ignored){}
  stopEngAudio();
  engFullText=text;
  engQueue.addAll(splitSentences(text));
  playNextSentence(engGen);
 }
 void playNextSentence(final int gen){
  if(gen!=engGen)return;
  final String text=engQueue.poll();
  if(text==null){releaseEngPlayer();return;}
  // Prefetch the following sentence into cache while this
  // one downloads/plays (foreground only; onPause cancels).
  String next=engQueue.peek();
  if(next!=null)EnglishData.audioAsync(this,next,f->{});
  EnglishData.audioAsync(this,text,f->h.post(()->{
   if(gen!=engGen)return;
   if(f==null){showAudioFallback(engFullText);
    playNextSentence(gen);return;}
   try{
    releaseEngPlayer();
    engPlayer=new MediaPlayer();
    engPlayer.setAudioAttributes(new AudioAttributes.Builder()
     .setUsage(AudioAttributes.USAGE_MEDIA)
     .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
    engPlayer.setDataSource(f.getAbsolutePath());
    engPlayer.setOnCompletionListener(mp->{
     releaseEngPlayer();playNextSentence(gen);});
    engPlayer.setOnErrorListener((mp,what,extra)->{
     releaseEngPlayer();showAudioFallback(engFullText);
     playNextSentence(gen);return true;});
    engPlayer.prepare();
    engPlayer.start();
   }catch(Exception e){releaseEngPlayer();
    showAudioFallback(engFullText);playNextSentence(gen);}
  }));
 }
 // singleTop: a lock for a DIFFERENT app while this page is open
 // must not extend the stale pkg (audit 2026-12-29).
 protected void onNewIntent(Intent i){
  super.onNewIntent(i);
  String p=i==null?null:i.getStringExtra("pkg");
  if(p!=null&&!p.equals(pkg)){setIntent(i);recreate();}
 }
 volatile HttpURLConnection weatherConn;
 void fetchWeather(){
  if(!Main.weatherText.isEmpty()
     &&System.currentTimeMillis()-Main.weatherAt<30*60*1000L)return;
  if(Main.weatherBusy)return;Main.weatherBusy=true;
  new Thread(()->{
   try{
    SharedPreferences p=getSharedPreferences("Main",0);
    boolean manual=p.getBoolean("wx_manual",false);
    double lat=manual?p.getFloat("wx_mlat",0):p.getFloat("wx_lat",0);
    double lon=manual?p.getFloat("wx_mlon",0):p.getFloat("wx_lon",0);
    String city=manual?p.getString("wx_mname",""):p.getString("wx_city","");
    if(!manual&&(lat==0||System.currentTimeMillis()-p.getLong("wx_loc_at",0)>24*3600*1000L)){
     try{
      org.json.JSONObject j=new org.json.JSONObject(httpGet("https://ipwho.is/"));
      lat=j.getDouble("latitude");lon=j.getDouble("longitude");city=j.optString("city","");
     }catch(Exception e1){
      org.json.JSONObject j=new org.json.JSONObject(httpGet("https://ipapi.co/json/"));
      lat=j.getDouble("latitude");lon=j.getDouble("longitude");city=j.optString("city","");
     }
     p.edit().putFloat("wx_lat",(float)lat).putFloat("wx_lon",(float)lon)
      .putString("wx_city",city).putLong("wx_loc_at",System.currentTimeMillis()).apply();
    }
    org.json.JSONObject cur=new org.json.JSONObject(httpGet(
     "https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon
     +"&current=temperature_2m,weather_code,precipitation")).getJSONObject("current");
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
    Main.weatherText=Math.round(temp)+"°C"+(cond.isEmpty()?"":" · "+cond)
     +(city.isEmpty()?"":" · "+city);
    Main.weatherCode=code;Main.weatherAt=System.currentTimeMillis();
    h.post(this::updateClock);
   }catch(Exception ignored){/* clock/date remain, weather hidden */}
   finally{Main.weatherBusy=false;}
  }).start();
 }
 String httpGet(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  weatherConn=c;
  c.setConnectTimeout(8000);c.setReadTimeout(8000);
  c.setRequestProperty("User-Agent","GFrameTVMemories/3.24");
  try{
   if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
   ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   InputStream in=c.getInputStream();while((n=in.read(buf))>0)out.write(buf,0,n);
   return out.toString("UTF-8");
  }finally{if(weatherConn==c)weatherConn=null;c.disconnect();}
 }

 // Animated focus halo + aurora border for quiz answers (and the
 // other key() buttons on this page), same language as the tray
 // card / countdown pill: breathing wide halo OUTSIDE the button
 // only (inverse clip, feathered bitmap edges so no square frame),
 // rotating lime->cyan->violet->yellow border + white core.
 // One shared drawable + animator, ~25fps, invalidates only the
 // focused button; stops when focus leaves / page pauses.
 final class FocusGlow extends android.graphics.drawable.Drawable{
  float angle=-30f,haloAlpha=1f,haloGrow=0f;
  final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint bmpPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  Bitmap haloBmp;int cacheW,cacheH;
  final Path clip=new Path();final Rect clipBounds=new Rect();
  FocusGlow(){stroke.setStyle(Paint.Style.STROKE);
   stroke.setStrokeCap(Paint.Cap.ROUND);}
  int pad(){return dp(30);}
  Bitmap haloBitmap(int w,int h,int[] cols){
   if(haloBmp!=null&&w==cacheW&&h==cacheH)return haloBmp;
   if(haloBmp!=null)haloBmp.recycle();
   cacheW=w;cacheH=h;
   int pad=pad();float sc=0.5f;
   int bw=Math.max(1,Math.round((w+2*pad)*sc));
   int bh=Math.max(1,Math.round((h+2*pad)*sc));
   Bitmap bm=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
   Canvas cv=new Canvas(bm); // software: BlurMaskFilter applies
   cv.scale(sc,sc);cv.translate(pad,pad);
   float cx=w/2f,cy=h/2f;
   SweepGradient g=new SweepGradient(cx,cy,cols,null);
   Matrix m=new Matrix();m.setRotate(angle,cx,cy);g.setLocalMatrix(m);
   Paint hp=new Paint(Paint.ANTI_ALIAS_FLAG);
   hp.setStyle(Paint.Style.STROKE);hp.setStrokeCap(Paint.Cap.ROUND);
   hp.setShader(g);
   float inset=dp(3),r=dp(16)-inset;
   RectF rect=new RectF(inset,inset,w-inset,h-inset);
   int[][] layers={{24,90,14},{14,140,8},{7,200,4}};
   for(int[] L:layers){
    hp.setStrokeWidth(dp(L[0]));hp.setAlpha(L[1]);
    hp.setMaskFilter(new BlurMaskFilter(dp(L[2]),BlurMaskFilter.Blur.NORMAL));
    cv.drawRoundRect(rect,r,r,hp);
   }
   // Feather alpha to zero before every bitmap edge (no square
   // frame, same fix as the countdown pill).
   cv.setMatrix(new Matrix());
   float f=pad*0.9f*sc,W=bw,H=bh;
   int[] ramp={0x00000000,0x42000000,0xbd000000,0xff000000,
    0xff000000,0xbd000000,0x42000000,0x00000000};
   Paint fp=new Paint();
   fp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
   fp.setShader(new LinearGradient(0,0,W,0,ramp,
    new float[]{0f,f*0.33f/W,f*0.66f/W,f/W,
     1f-f/W,1f-f*0.66f/W,1f-f*0.33f/W,1f},Shader.TileMode.CLAMP));
   cv.drawRect(0,0,W,H,fp);
   fp.setShader(new LinearGradient(0,0,0,H,ramp,
    new float[]{0f,f*0.33f/H,f*0.66f/H,f/H,
     1f-f/H,1f-f*0.66f/H,1f-f*0.33f/H,1f},Shader.TileMode.CLAMP));
   cv.drawRect(0,0,W,H,fp);
   haloBmp=bm;return bm;
  }
  public void draw(Canvas c){
   Rect b=getBounds();if(b.width()<=0||b.height()<=0)return;
   float cx=b.exactCenterX(),cy=b.exactCenterY();
   int[] cols={0xffaeff62,0xff76ff03,0xff00e5ff,0xffd500f9,
    0xffffea00,0xffaeff62};
   Bitmap bm=haloBitmap(b.width(),b.height(),cols);
   bmpPaint.setAlpha(Math.round(255*haloAlpha));
   int pad=pad()+Math.round(dp(4)*haloGrow);
   if(!clipBounds.equals(b)){
    clipBounds.set(b);clip.reset();
    clip.setFillType(Path.FillType.INVERSE_WINDING);
    clip.addRoundRect(new RectF(b),dp(16),dp(16),Path.Direction.CW);
   }
   int save=c.save();c.clipPath(clip);
   c.drawBitmap(bm,null,new RectF(b.left-pad,b.top-pad,
    b.right+pad,b.bottom+pad),bmpPaint);
   c.restoreToCount(save);bmpPaint.setAlpha(255);
   SweepGradient g=new SweepGradient(cx,cy,cols,null);
   Matrix m=new Matrix();m.setRotate(angle,cx,cy);g.setLocalMatrix(m);
   float inset=dp(3),r=dp(16)-inset;
   RectF rect=new RectF(b.left+inset,b.top+inset,
    b.right-inset,b.bottom-inset);
   stroke.setShader(g);stroke.setStrokeWidth(dp(3));
   stroke.setAlpha(255);c.drawRoundRect(rect,r,r,stroke);
   stroke.setShader(null);stroke.setColor(0xffffffff);
   stroke.setStrokeWidth(dp(1));stroke.setAlpha(140);
   c.drawRoundRect(rect,r,r,stroke);stroke.setAlpha(255);
  }
  public void setAlpha(int a){}
  public void setColorFilter(ColorFilter f){}
  public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 FocusGlow glow;View glowView;
 android.animation.ValueAnimator glowAnim;long glowLastFrame;
 void invalidateGlow(View v){
  int m=dp(40);
  v.invalidate(-m,-m,v.getWidth()+m,v.getHeight()+m);
  android.view.ViewParent par=v.getParent();
  if(par instanceof View){
   View pv=(View)par;
   pv.invalidate(v.getLeft()-m,v.getTop()-m,
    v.getRight()+m,v.getBottom()+m);
  }
 }
 void glowOn(View v){
  if(glow==null)glow=new FocusGlow();
  if(glowView!=null&&glowView!=v){
   glowView.setForeground(null);glowView.setTranslationZ(0);
   invalidateGlow(glowView);
  }
  glowView=v;v.setForeground(glow);v.setTranslationZ(dp(2));
  invalidateGlow(v);
  if(glowAnim!=null&&glowAnim.isRunning())return;
  if(glowAnim==null){
   glowAnim=android.animation.ValueAnimator.ofFloat(0f,1f);
   glowAnim.setDuration(2400);
   glowAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
   glowAnim.setInterpolator(
    new android.view.animation.LinearInterpolator());
   glowAnim.addUpdateListener(a->{
    long now=SystemClock.uptimeMillis();
    if(now-glowLastFrame<40)return; // ~25fps cap, weak TV
    glowLastFrame=now;
    float t=(Float)a.getAnimatedValue();
    float pulse=0.5f-0.5f*(float)Math.cos(t*2*Math.PI);
    if(glow!=null){
     glow.haloAlpha=0.72f+0.28f*pulse;glow.haloGrow=pulse;
     glow.angle=-30f+360f*((now%6000)/6000f);
    }
    if(glowView!=null)invalidateGlow(glowView);
    else stopGlow();
   });
  }
  glowLastFrame=0;glowAnim.start();
 }
 void glowOff(View v){
  if(glowView==v){
   glowView=null;v.setForeground(null);v.setTranslationZ(0);
   invalidateGlow(v);stopGlow();
  }
 }
 void stopGlow(){
  if(glowAnim!=null)glowAnim.cancel();
  if(glow!=null){glow.haloAlpha=1f;glow.haloGrow=0f;}
 }
 Button key(String k){
  Button b=new Button(this);b.setAllCaps(false);b.setText(k);
  b.setTextColor(Color.WHITE);b.setTextSize(24);b.setFocusable(true);
  GradientDrawable d=new GradientDrawable();d.setColor(0xff101315);
  d.setCornerRadius(dp(16));d.setStroke(dp(1),0xff2a3a2e);b.setBackground(d);
  b.setOnFocusChangeListener((x,has)->{
   GradientDrawable g=new GradientDrawable();
   g.setColor(has?0xff16241a:0xff101315);g.setCornerRadius(dp(16));
   g.setStroke(dp(has?3:1),has?0xffaeff62:0xff2a3a2e);x.setBackground(g);
   if(has)glowOn(x);else glowOff(x);});
  return b;
 }
 // Auto-submit from the circle. A correct 4-digit code unlocks at
 // once; a wrong entry is silently cleared to re-enter from the
 // start (no wrong message, Terry 2026-12-28 23:01). A longer
 // admin PIN still works: its first 4 digits keep collecting
 // (they may be the PIN prefix), and a wrong full-length PIN
 // clears silently inside PinCircle.
 final Runnable extTimeout=()->goHome();
 boolean submit(String pin){
  long locked=Kids.entryLockedSec(this);
  if(locked>0){
   msg.setText(tr("Too many wrong entries. Wait ","Nhập sai quá nhiều lần. Chờ ")
    +locked+tr(" seconds."," giây nữa."));
   return true; // clear buffer, no code/PIN check while locked
  }
  // All unlock codes are 4 digits (Terry 2026-12-28 22:41):
  // HHMM = 15 minutes (minute +-5), DDHH = rest of this hour,
  // DDMM = rest of today. On a collision the SHORTEST grant
  // wins, so check minute first, then hour, then day. A code
  // also wins over a 4-digit admin PIN that happens to equal it
  // (as before), and over the first 4 digits of a longer PIN.
  if(Kids.isMinuteCode(this,pin)){
   Kids.recordEntryOk(this);Kids.unlock15Minutes(this,pkg);
   msg.setText("");
   backToApp();
   return true;
  }
  if(Kids.isHourCode(this,pin)){
   Kids.recordEntryOk(this);Kids.unlockRestOfHour(this,pkg);
   msg.setText("");
   backToApp();
   return true;
  }
  if(Kids.isDateCode(this,pin)){
   Kids.recordEntryOk(this);Kids.unlockRestOfToday(this,pkg);
   msg.setText("");
   backToApp();
   return true;
  }
  if(!Kids.checkPin(this,pin)){
   // No wrong message: PinCircle clears the buffer once the
   // full entry length is reached, ready to re-enter. A 4-digit
   // probe with a longer/legacy admin PIN keeps collecting.
   // Count one failure per entry (at the 4-digit probe) for the
   // brute-force throttle; a longer wrong PIN is not double-counted.
   if(pin.length()==4)Kids.recordEntryFail(this);
   msg.setText("");
   return false;
  }
  Kids.recordEntryOk(this);
  msg.setText("");
  // Extension page centred on the whole screen (Terry photo
  // 2026-12-29 06:34: the block sat right because the hidden
  // disc column kept its width, and the title overlapped the
  // clock cluster). Drop the disc column entirely, centre the
  // title / "Add time for" line / button column horizontally,
  // and reserve the clock zone at the top (32dp margin + 42dp
  // cluster + 12dp gap = 86dp) so the title always starts
  // below the clock, at any TV resolution. The PIN page layout
  // (disc left, guidance right) is untouched.
  setClockVisible(false);
  padBox.setVisibility(View.GONE);
  right.setPadding(0,0,0,0);right.setGravity(Gravity.CENTER);
  title.setGravity(Gravity.CENTER);
  sub.setVisibility(View.GONE);pinBoxes.setVisibility(View.GONE);
  // guidance no longer needed; frees
  // vertical room so all 7 extension buttons fit (Terry photo:
  // +1 clipped at top, 12h/24h clipped at bottom)
  msg.setMinHeight(0);
  extBox.setGravity(Gravity.CENTER_HORIZONTAL);
  extBox.setVisibility(View.VISIBLE);extBox.removeAllViews();
  TextView t=new TextView(this);
  t.setText(tr("Add time for ","Gia hạn cho ")+label);
  t.setTextColor(Color.WHITE);t.setTextSize(20);
  t.setGravity(Gravity.CENTER);
  extBox.addView(t,new LinearLayout.LayoutParams(-1,-2));
  // Today's watched total right where the parent decides
  // (Terry 2026-12-29), centred like the rest of the page.
  Kids.pruneOldUsage(this);
  TextView watched=new TextView(this);
  watched.setText(Kids.fmtUsed(Kids.usedSec(this,pkg),vi));
  watched.setTextColor(0xffaeff62);watched.setTextSize(18);
  watched.setTypeface(Typeface.DEFAULT_BOLD);
  watched.setGravity(Gravity.CENTER);
  extBox.addView(watched,new LinearLayout.LayoutParams(-1,-2));
  int[] mins={1,15,30,45,60,720,1440};
  String[] names={"1 "+tr("minute","phút"),"15 "+tr("minutes","phút"),"30 "+tr("minutes","phút"),
   "45 "+tr("minutes","phút"),"60 "+tr("minutes","phút"),"12 "+tr("hours","giờ"),
   "24 "+tr("hours","giờ")};
  // Compact buttons sized from the real screen height so all 7
  // (1/15/30/45/60m, 12h, 24h) are visible at once, no scrolling:
  // clock zone 86dp + bottom padding 32dp + title ~52dp + ext
  // title ~34dp reserved, so the centred block never reaches
  // up into the clock cluster.
  int heightDp=Math.round(getResources().getDisplayMetrics().heightPixels
   /getResources().getDisplayMetrics().density);
  int availDp=heightDp-86-32-52-34-34;
  int bh=Math.max(30,Math.min(52,availDp/7-6));
  // Tall screen: block centred on the true screen centre (top
  // padding back to 32dp) because its top already clears the
  // clock; short screen: 86dp top padding pushes the centred
  // block below the clock zone.
  int contentDp=52+34+34+7*(bh+6);
  root.setPadding(dp(48),dp((heightDp-contentDp)/2>=86?32:86),dp(48),dp(32));
  int bw=Math.min(320,Math.round(getResources().getDisplayMetrics().widthPixels
   /getResources().getDisplayMetrics().density)-96);
  Button first=null;
  for(int i=0;i<mins.length;i++){
   final int m=mins[i];
   Button b=key("+"+names[i]);b.setTextSize(18);
   b.setMinHeight(0);b.setMinimumHeight(0);
   b.setPadding(dp(16),0,dp(16),0);
   b.setOnClickListener(x->{h.removeCallbacks(extTimeout);Kids.extend(this,pkg,m);backToApp();});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(bw),dp(bh));
   lp.topMargin=dp(6);lp.gravity=Gravity.CENTER_HORIZONTAL;
   extBox.addView(b,lp);if(first==null)first=b;
  }
  if(first!=null)first.requestFocus();
  // Extension page must not sit open indefinitely after the parent
  // entered the PIN (audit 2026-12-29): 2 minutes, then Home.
  h.removeCallbacks(extTimeout);h.postDelayed(extTimeout,120000);
  return true;
 }
 // Quiz run start (Terry 2026-12-29 18:01): no difficulty
 // choice. Questions at child age + 1, English 40%, +2
 // minutes per correct answer accumulated, difficulty steps
 // up every correct answer, child may stop any time and watch
 // with what was earned, 3 wrong ends the run keeping the
 // earned minutes, unlimited questions.
 void showQuizLevels(){
  setClockVisible(false);
  // Expiry goes straight to the first question (Terry
  // 2026-12-29 20:33): no "Start answering" step. Menu from
  // the quiz opens the password page (20:56, no Password
  // button on the question page); Back there (empty PIN)
  // resumes the same quiz page/question.
  if(Kids.hasChild(this)){
   if(!quizStarted){
    quizStarted=true;quizCorrect=0;quizWrong=0;quizAsked=0;quizRunning=true;
    Kids.recordQuizOk(this); // clear any legacy quiz lock
    msg.setText("");showQuiz();
   }else if(quizPage==2)showQuizConfirm();
   else if(quizPage==3)showQuizResult(quizResultText);
   else if(quizPage==1&&quiz!=null)renderQuiz();
   else showQuiz();
   return;
  }
  mode=2;quizLevels=true;quizRunning=false;quizPage=0;choiceBox.setVisibility(View.GONE);
  padBox.setVisibility(View.GONE);pinBoxes.setVisibility(View.GONE);
  right.setPadding(dp(36),0,0,0);right.setGravity(Gravity.CENTER_VERTICAL);
  title.setGravity(Gravity.LEFT);title.setTextSize(34);
  title.setText(Kids.limitMin(this,pkg)<0
   ?tr("Parent approval needed","Cần người lớn gia hạn")
   :tr("Time is up","Đã hết thời gian"));
  sub.setVisibility(View.VISIBLE);
  sub.setText(label+" \u00b7 "+Kids.fmtUsed(Kids.usedSec(this,pkg),vi)
   +" / "+Kids.fmtMin(Kids.limitMin(this,pkg),vi));
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  TextView t=new TextView(this);
  t.setText(tr("Declare the child profile in Settings first.",
    "Khai báo hồ sơ bé trong Cài đặt trước nhé."));
  t.setTextColor(Color.WHITE);t.setTextSize(20);t.setPadding(0,dp(12),0,0);
  quizBox.addView(t,new LinearLayout.LayoutParams(-1,-2));
  quizBox.setFocusable(true);quizBox.requestFocus();
 }
 String fmtLevel(){
  double lv=Kids.childAge(this)+1+quizCorrect/2.0;
  return lv==Math.floor(lv)?String.valueOf((int)lv)
   :(int)lv+(vi?",5":".5");}
 void showQuiz(){
  quiz=KidsQuiz.nextRun(this,Kids.childAge(this),quizCorrect,quizAsked);
  renderQuiz();
 }
 void answerQuiz(boolean correct){
  stopEngAudio(); // cancel guard: no old audio over next question
  quizAsked++;
  KidsEnglish.record(this,quiz,correct);
  String ex=quiz.explain==null||quiz.explain.isEmpty()?""
   :" "+quiz.explain;
  String correctAns="order".equals(quiz.kind)?quiz.answerText
   :"match".equals(quiz.kind)?quiz.explain
   :quiz.opts!=null&&quiz.ok>=0&&quiz.ok<quiz.opts.length
    ?quiz.opts[quiz.ok]:"";
  String why=quiz.why==null||quiz.why.isEmpty()?""
   :" "+tr("Why: ","Vì sao: ")+quiz.why;
  if(correct){
   quizCorrect++;
   setQuizMsg(tr("Correct! +1 minute (","Đúng! +1 phút (")
    +(quizCorrect)+tr(" minutes earned)."," phút đã đạt).")+ex);
   showQuiz();
   showCelebrate(quizCorrect);
  }else{
   quizWrong++;
   if(quizWrong>=3){
    quizRunning=false;
    showQuizResult(tr("3 wrong answers. Run ended, you keep ",
     "Sai 3 câu. Dừng tại mức đã đạt: ")+(quizCorrect)
     +tr(" minutes."," phút.")
     +tr(" Correct answer: "," Đáp án đúng: ")+correctAns+"."+why);
    showWrongPopup(quizWrong,quizCorrect);
   }else{
    setQuizMsg(tr("Not correct (","Chưa đúng (")+quizWrong
     +tr("/3 wrong). Correct answer: ","/3 câu sai). Đáp án đúng: ")
     +correctAns+"."+why
     +(quiz.english?tr(" This will return later for review.",
       " Mục này sẽ quay lại ôn sau."):"")
     +tr(" Try the next question."," Thử câu tiếp nhé."));
    showQuiz();
    showWrongPopup(quizWrong,quizCorrect);
   }
  }
 }

 // Lightweight celebration for a correct answer: one small
 // custom view (no bitmaps, ~28 confetti pieces drawn from a
 // fixed table), 1s pop -> hold -> fade. It never takes
 // focus or clicks, so remote answering is not interrupted;
 // answering again quickly simply restarts the popup.
 void showCelebrate(int earned){
  if(celebrate==null)return;
  String[] praiseVi={"Giỏi quá!","Đúng rồi!","Xuất sắc!","Làm tốt lắm!"};
  String[] praiseEn={"Great job!","Correct!","Excellent!","Well done!"};
  celebrate.correct=true;
  celebrate.praise=(vi?praiseVi:praiseEn)[Math.abs(earned-1)%4];
  celebrate.reward=tr("+1 minute","+1 phút");
  celebrate.total=tr("Earned ","Đã đạt ")+earned
   +tr(" minutes"," phút");
  if(celebrateAnim!=null)celebrateAnim.cancel();
  celebrate.progress=0f;celebrate.setVisibility(View.VISIBLE);
  celebrate.bringToFront();celebrate.invalidate();
  celebrateAnim=android.animation.ValueAnimator.ofFloat(0f,1f);
  celebrateAnim.setDuration(2000);
  celebrateAnim.addUpdateListener(a->{
   celebrate.progress=(Float)a.getAnimatedValue();
   celebrate.invalidate();});
  celebrateAnim.addListener(new android.animation.AnimatorListenerAdapter(){
   public void onAnimationEnd(android.animation.Animator a){
    if(celebrate!=null)celebrate.setVisibility(View.GONE);}});
  celebrateAnim.start();
 }

 void showWrongPopup(int wrong,int earned){
  if(celebrate==null)return;
  celebrate.correct=false;
  celebrate.praise=tr("Not quite","Chưa đúng");
  celebrate.reward=tr("Wrong ","Sai ")+wrong+"/3";
  celebrate.total=wrong>=3
   ?tr("You keep ","Giữ ")+earned+tr(" minutes earned"," phút đã đạt")
   :tr("See the explanation below","Xem giải thích bên dưới");
  if(celebrateAnim!=null)celebrateAnim.cancel();
  celebrate.progress=0f;celebrate.setVisibility(View.VISIBLE);
  celebrate.bringToFront();celebrate.invalidate();
  celebrateAnim=android.animation.ValueAnimator.ofFloat(0f,1f);
  celebrateAnim.setDuration(2000);
  celebrateAnim.addUpdateListener(a->{
   celebrate.progress=(Float)a.getAnimatedValue();
   celebrate.invalidate();});
  celebrateAnim.addListener(new android.animation.AnimatorListenerAdapter(){
   public void onAnimationEnd(android.animation.Animator a){
    if(celebrate!=null)celebrate.setVisibility(View.GONE);}});
  celebrateAnim.start();
 }
 void hideCelebrate(){
  if(celebrateAnim!=null){celebrateAnim.cancel();celebrateAnim=null;}
  if(celebrate!=null)celebrate.setVisibility(View.GONE);
 }
 final class CelebrateView extends View{
  float progress=0f;String praise="",reward="",total="";boolean correct=true;
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  // Fixed confetti table: angle, distance, size, colour, spin.
  final float[][] confetti={
   {0.2f,1.0f,9,0},{0.7f,0.8f,7,1},{1.1f,1.05f,8,2},
   {1.6f,0.85f,10,3},{2.0f,1.0f,7,0},{2.5f,0.75f,9,1},
   {2.9f,1.05f,8,2},{3.4f,0.85f,7,3},{3.8f,1.0f,10,0},
   {4.3f,0.8f,8,1},{4.7f,1.05f,7,2},{5.2f,0.85f,9,3},
   {5.7f,1.0f,8,0},{6.0f,0.75f,7,1},{0.45f,0.6f,6,2},
   {1.35f,0.62f,6,3},{2.25f,0.6f,6,1},{3.15f,0.62f,6,0},
   {4.05f,0.6f,6,3},{4.95f,0.62f,6,2},{5.85f,0.6f,6,1},
   {0.95f,0.45f,5,0},{2.75f,0.45f,5,2},{4.55f,0.45f,5,3},
   {5.45f,0.45f,5,0},{1.85f,0.45f,5,1},{3.65f,0.45f,5,2},
   {0.1f,0.55f,5,3}};
  final int[] confettiCols={0xffaeff62,0xff35e0ff,0xffffc46b,0xffff7ad9};
  CelebrateView(Context c){super(c);}
  protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight(),cx=w/2f,cy=h/2f;
   float t=Math.max(0f,Math.min(1f,progress));
   // Pop in with a small overshoot, hold, fade out at the end.
   float pop=t<0.28f?0.72f+0.38f*(t/0.28f)
    :t<0.42f?1.10f-0.10f*((t-0.28f)/0.14f):1f;
   float alpha=t<0.12f?t/0.12f:t>0.78f?Math.max(0f,(1f-t)/0.22f):1f;
   int a=Math.round(255*alpha);
   // Confetti bursts outward and drifts down, fading with popup.
   float burst=Math.min(1f,t/0.55f);
   float ease=1f-(1f-burst)*(1f-burst);
   if(correct)for(float[] cf:confetti){
    float dist=dp(150)*cf[1]*ease;
    float x=cx+(float)Math.cos(cf[0])*dist;
    float y=cy+(float)Math.sin(cf[0])*dist*0.62f
     +dp(34)*t*t;
    float sz=dp(Math.round(cf[2]));
    p.setStyle(Paint.Style.FILL);
    p.setColor(confettiCols[(int)cf[3]]);
    p.setAlpha(Math.round(a*(1f-t*0.55f)));
    c.save();c.translate(x,y);c.rotate(cf[0]*57f+t*260f);
    c.drawRoundRect(new RectF(-sz/2,-sz/4,sz/2,sz/4),
     sz/4,sz/4,p);c.restore();
   }
   float shake=correct?0f:(float)Math.sin(t*28f)*dp(7)*(1f-t);
   c.save();c.translate(cx+shake,cy);c.scale(pop,pop);c.translate(-cx,-cy);
   RectF box=new RectF(dp(70),dp(52),w-dp(70),h-dp(52));
   p.setStyle(Paint.Style.FILL);p.setColor(0xff0a1710);p.setAlpha(a);
   c.drawRoundRect(box,dp(28),dp(28),p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));
   p.setColor(correct?0xffaeff62:0xffff6b6b);p.setAlpha(a);
   c.drawRoundRect(box,dp(28),dp(28),p);
   p.setStrokeWidth(dp(1));
   p.setColor(correct?0xff35e0ff:0xffffc46b);
   p.setAlpha(Math.round(a*0.75f));
   RectF inner=new RectF(box.left+dp(7),box.top+dp(7),
    box.right-dp(7),box.bottom-dp(7));
   c.drawRoundRect(inner,dp(22),dp(22),p);
   // Check badge.
   float bx=cx,by=box.top+dp(48),br=dp(27);
   p.setStyle(Paint.Style.FILL);
   p.setColor(correct?0xffaeff62:0xffff6b6b);p.setAlpha(a);
   c.drawCircle(bx,by,br,p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(6));
   p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
   p.setColor(0xff07130a);p.setAlpha(a);
   Path tick=new Path();
   if(correct){
    tick.moveTo(bx-dp(14),by+dp(1));
    tick.lineTo(bx-dp(4),by+dp(11));
    tick.lineTo(bx+dp(16),by-dp(12));
   }else{
    tick.moveTo(bx-dp(11),by-dp(11));tick.lineTo(bx+dp(11),by+dp(11));
    tick.moveTo(bx+dp(11),by-dp(11));tick.lineTo(bx-dp(11),by+dp(11));
   }
   c.drawPath(tick,p);
   p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
   p.setTypeface(Typeface.DEFAULT_BOLD);
   p.setColor(0xffffffff);p.setAlpha(a);p.setTextSize(dp(38));
   c.drawText(praise,cx,box.top+dp(122),p);
   p.setColor(correct?0xffaeff62:0xffffc46b);
   p.setAlpha(a);p.setTextSize(dp(34));
   c.drawText(reward,cx,box.top+dp(162),p);
   p.setTypeface(Typeface.DEFAULT);
   p.setColor(0xffd7dee2);p.setAlpha(a);p.setTextSize(dp(19));
   c.drawText(total,cx,box.top+dp(190),p);
   c.restore();
  }
 }
 void setQuizMsg(String t){
  quizFeedback=t==null?"":t;
  if(quizMsg!=null)quizMsg.setText(quizFeedback);
 }
 void renderQuiz(){
  stopEngAudio(); // new question: cancel previous playback/queue
  setClockVisible(false);
  mode=2;quizLevels=false;quizPage=1;choiceBox.setVisibility(View.GONE);
  padBox.setVisibility(View.GONE);
  sub.setVisibility(View.GONE);pinBoxes.setVisibility(View.GONE);
  msg.setVisibility(View.GONE);
  String head=quiz.english&&quiz.label!=null&&!quiz.label.isEmpty()
   ?quiz.label:quiz.subject+" · "+tr("level ","trình độ ")+fmtLevel();
  title.setText(tr("Question ","Câu ")+(quizAsked+1)+" · "+head
   +" · "+tr("correct ","đúng ")+quizCorrect
   +" · "+tr("wrong ","sai ")+quizWrong+"/3"
   +" · "+tr("earned ","đã đạt ")+(quizCorrect)+tr(" minutes"," phút"));
  title.setTextSize(24);
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  orderSel.clear();matchSel=-1;matchErrors=0;
  matchDone=quiz.matchWords==null?null:new boolean[quiz.matchWords.length];
  TextView q=new TextView(this);q.setText(quiz.text);
  q.setTextColor(Color.WHITE);q.setTextSize(24);
  q.setTypeface(Typeface.DEFAULT_BOLD);
  quizBox.addView(q,new LinearLayout.LayoutParams(-1,-2));
  Button first=null;Button listenBtn=null;
  // Listen button for every English exercise (auto-plays only
  // for listening questions); TV speaker only, no recording.
  // Nghe lại repeats UNLIMITED (Terry 2026-12-30): no counter,
  // no disable while playing -- each press restarts playback
  // from the beginning via speak()/stopEngAudio() generation
  // guard, so rapid repeats never overlap or queue stale audio.
  if(quiz.english&&quiz.speak!=null&&!quiz.speak.isEmpty()){
   Button listen=key(tr("Listen again","Nghe lại"));
   listenBtn=listen;listen.setId(View.generateViewId());
   listen.setFocusable(true);listen.setFocusableInTouchMode(true);
   listen.setTextSize(17);listen.setGravity(Gravity.CENTER);
   listen.setPadding(dp(18),0,dp(18),0);
   listen.setMinHeight(0);listen.setMinimumHeight(0);
   listen.setOnClickListener(x->{speak(quiz.speak);
    listen.requestFocus();}); // keep remote focus for repeats
   LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(dp(220),dp(44));
   llp.topMargin=dp(10);quizBox.addView(listen,llp);
   if("listen".equals(quiz.kind))speak(quiz.speak);
  }
  // Answers left, Stop square far right vertically centred on
  // the answer block (between B and C on a 4-choice question,
  // Terry 2026-12-30) instead of below the answers.
  LinearLayout answerRow=new LinearLayout(this);answerRow.setOrientation(0);
  answerRow.setClipChildren(false);answerRow.setClipToPadding(false);
  quizBox.addView(answerRow,new LinearLayout.LayoutParams(-1,-2));
  // Feedback/explanation BELOW the answers (under D), Terry
  // 2026-12-30, in a distinct amber so it stands out from the
  // question/answers; carries over to the next question.
  quizMsg=new TextView(this);quizMsg.setText(quizFeedback);
  quizMsg.setTextColor(0xffffc46b);quizMsg.setTextSize(17);
  quizMsg.setPadding(0,dp(14),0,0);
  quizBox.addView(quizMsg,new LinearLayout.LayoutParams(dp(760),-2));
  LinearLayout answersCol=new LinearLayout(this);answersCol.setOrientation(1);
  answersCol.setClipChildren(false);answersCol.setClipToPadding(false);
  answerRow.addView(answersCol,new LinearLayout.LayoutParams(0,-2,1f));
  LinearLayout stopCol=new LinearLayout(this);stopCol.setOrientation(1);
  stopCol.setGravity(Gravity.CENTER_HORIZONTAL);
  stopCol.setClipChildren(false);stopCol.setClipToPadding(false);
  LinearLayout.LayoutParams stopColLp=
   new LinearLayout.LayoutParams(dp(156),-2);
  stopColLp.gravity=Gravity.CENTER_VERTICAL;
  // Shift down so the square itself (not square+info) centres
  // on the B/C boundary; info sits below, outside the square.
  stopColLp.topMargin=dp(44);
  answerRow.addView(stopCol,stopColLp);
  java.util.List<Button> answerBtns=new ArrayList<>();
  if("order".equals(quiz.kind)){
   TextView built=new TextView(this);
   built.setTextColor(0xffaeff62);built.setTextSize(22);
   built.setTypeface(Typeface.DEFAULT_BOLD);
   built.setPadding(0,dp(12),0,dp(4));
   built.setText(tr("Your sentence: ","Câu của bé: ")+"…");
   answersCol.addView(built,new LinearLayout.LayoutParams(-1,-2));
   LinearLayout tiles=new LinearLayout(this);tiles.setOrientation(0);
   tiles.setClipChildren(false);tiles.setClipToPadding(false);
   answersCol.addView(tiles,new LinearLayout.LayoutParams(-1,-2));
   Button[] tileBtns=new Button[quiz.opts.length];
   Runnable paintBuilt=()->{
    StringBuilder b=new StringBuilder();
    for(int ix:orderSel){
     if(b.length()>0)b.append(' ');
     b.append(quiz.opts[ix]);}
    built.setText(tr("Your sentence: ","Câu của bé: ")
     +(b.length()==0?"…":b.toString()));};
   for(int i=0;i<quiz.opts.length;i++){
    final int idx=i;
    Button b=key(quiz.opts[i]);b.setTextSize(19);
    b.setGravity(Gravity.CENTER);b.setPadding(dp(16),0,dp(16),0);
    b.setMinHeight(0);b.setMinimumHeight(0);
    b.setOnClickListener(x->{
     if(orderSel.contains(idx))return;
     orderSel.add(idx);b.setEnabled(false);b.setAlpha(0.35f);
     paintBuilt.run();
     // Move focus to the next unused tile, else Check.
     for(Button nb:tileBtns)
      if(nb!=null&&nb.isEnabled()){nb.requestFocus();break;}
    });
    tileBtns[i]=b;
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(52));
    lp.topMargin=dp(10);if(i>0)lp.leftMargin=dp(10);
    tiles.addView(b,lp);
    if(first==null)first=b;
   }
   LinearLayout row=new LinearLayout(this);row.setOrientation(0);
   row.setClipChildren(false);row.setClipToPadding(false);
   answersCol.addView(row,new LinearLayout.LayoutParams(-1,-2));
   Button undo=key(tr("Undo word","Bỏ từ cuối"));
   undo.setTextSize(17);undo.setGravity(Gravity.CENTER);
   undo.setMinHeight(0);undo.setMinimumHeight(0);
   undo.setOnClickListener(x->undoOrder(tileBtns,paintBuilt));
   LinearLayout.LayoutParams ulp=new LinearLayout.LayoutParams(dp(220),dp(48));
   ulp.topMargin=dp(12);row.addView(undo,ulp);
   Button check=key(tr("Check sentence","Kiểm tra câu"));
   check.setTextSize(17);check.setGravity(Gravity.CENTER);
   check.setMinHeight(0);check.setMinimumHeight(0);
   check.setOnClickListener(x->{
    if(orderSel.size()<quiz.opts.length){
     setQuizMsg(tr("Choose every word first.",
      "Chọn hết các từ trước nhé."));return;}
    StringBuilder b=new StringBuilder();
    for(int ix:orderSel){
     if(b.length()>0)b.append(' ');
     b.append(quiz.opts[ix]);}
    answerQuiz(b.toString().equalsIgnoreCase(quiz.answerText));
   });
   LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(dp(260),dp(48));
   clp.topMargin=dp(12);clp.leftMargin=dp(12);row.addView(check,clp);
   // Back undoes the last tile (see onBackPressed).
   quizBox.setTag(new Object[]{tileBtns,paintBuilt});
  }else if("match".equals(quiz.kind)){
   LinearLayout cols=new LinearLayout(this);cols.setOrientation(0);
   cols.setClipChildren(false);cols.setClipToPadding(false);
   answersCol.addView(cols,new LinearLayout.LayoutParams(-1,-2));
   LinearLayout leftCol=new LinearLayout(this);leftCol.setOrientation(1);
   leftCol.setClipChildren(false);leftCol.setClipToPadding(false);
   LinearLayout rightCol=new LinearLayout(this);rightCol.setOrientation(1);
   rightCol.setClipChildren(false);rightCol.setClipToPadding(false);
   cols.addView(leftCol,new LinearLayout.LayoutParams(dp(300),-2));
   LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(dp(340),-2);
   rlp.leftMargin=dp(28);cols.addView(rightCol,rlp);
   Button[] leftBtns=new Button[quiz.matchWords.length];
   Button[] rightBtns=new Button[quiz.opts.length];
   for(int i=0;i<quiz.matchWords.length;i++){
    final int idx=i;
    Button b=key(quiz.matchWords[i]);b.setTextSize(19);
    b.setGravity(Gravity.CENTER);b.setPadding(dp(14),0,dp(14),0);
    b.setMinHeight(0);b.setMinimumHeight(0);
    b.setOnClickListener(x->{
     if(matchDone[idx])return;
     matchSel=idx;speak(quiz.matchWords[idx]);
     setQuizMsg(tr("Now choose the meaning of \"",
      "Giờ chọn nghĩa của \"")+quiz.matchWords[idx]+"\"");
     for(Button rb:rightBtns)
      if(rb!=null&&rb.isEnabled()){rb.requestFocus();break;}
    });
    leftBtns[i]=b;
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
    lp.topMargin=dp(10);leftCol.addView(b,lp);
    if(first==null)first=b;
   }
   for(int i=0;i<quiz.opts.length;i++){
    final int idx=i;
    Button b=key(quiz.opts[i]);b.setTextSize(19);
    b.setGravity(Gravity.CENTER);b.setPadding(dp(14),0,dp(14),0);
    b.setMinHeight(0);b.setMinimumHeight(0);
    b.setOnClickListener(x->{
     if(matchSel<0){
      setQuizMsg(tr("Choose a word on the left first.",
       "Chọn một từ bên trái trước nhé."));return;}
     if(quiz.matchOk[matchSel]==idx){
      matchDone[matchSel]=true;
      leftBtns[matchSel].setEnabled(false);
      leftBtns[matchSel].setAlpha(0.35f);
      b.setEnabled(false);b.setAlpha(0.35f);
      matchSel=-1;
      boolean all=true;
      for(boolean d:matchDone)if(!d)all=false;
      if(all)answerQuiz(matchErrors<3);
      else{
       setQuizMsg(tr("Correct pair! Keep matching.",
        "Ghép đúng rồi! Ghép tiếp nhé."));
       for(Button lb:leftBtns)
        if(lb!=null&&lb.isEnabled()){lb.requestFocus();break;}
      }
     }else{
      matchErrors++;
      setQuizMsg(tr("Not that pair (","Chưa đúng cặp (")
       +matchErrors+tr("/3). Try again.","/3). Thử lại nhé."));
      if(matchErrors>=3)answerQuiz(false);
     }
    });
    rightBtns[i]=b;
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
    lp.topMargin=dp(10);rightCol.addView(b,lp);
   }
  }else{
   for(int i=0;i<quiz.opts.length;i++){
    final int idx=i;
    Button b=key((char)('A'+i)+". "+quiz.opts[i]);b.setTextSize(20);
    b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
    b.setPadding(dp(20),0,dp(20),0);
    b.setOnClickListener(x->answerQuiz(idx==quiz.ok));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(560),dp(54));
    lp.topMargin=dp(10);answersCol.addView(b,lp);answerBtns.add(b);
    if(first==null)first=b;
   }
  }
  // Stop any time: square at the far right, centred between
  // answers B and C (Terry 2026-12-30). Only the stop icon and
  // "Dừng" are inside the square; earned-minutes info is a
  // separate line below, outside the square. No Password button
  // on this page; Menu opens the password page instead.
  Button stop=key(tr("Stop","Dừng"));stop.setId(View.generateViewId());
  // Prettier stop square (Terry 2026-12-30): deep-red gradient
  // card, octagon stop-sign icon, white bold label; focus
  // brightens the card and the aurora halo takes over outside.
  stop.setTextSize(23);stop.setTypeface(Typeface.DEFAULT_BOLD);
  stop.setTextColor(0xffffffff);
  stop.setGravity(Gravity.CENTER);
  stop.setPadding(dp(8),dp(12),dp(8),dp(12));
  stop.setCompoundDrawablePadding(dp(7));
  java.util.function.Consumer<Boolean> paintStop=has->{
   GradientDrawable g=new GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    has?new int[]{0xff8e2434,0xff5c1220}
       :new int[]{0xff6e1a29,0xff42101b});
   g.setCornerRadius(dp(24));
   g.setStroke(dp(has?3:2),has?0xffff8a80:0xffa34a56);
   stop.setBackground(g);};
  paintStop.accept(false);
  stop.setOnFocusChangeListener((x,has)->{
   paintStop.accept(has);
   if(has)glowOn(x);else glowOff(x);});
  android.graphics.drawable.Drawable stopIcon=
   new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){
     Rect b=getBounds();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     float cx=b.exactCenterX(),cy=b.exactCenterY();
     float r=Math.min(b.width(),b.height())/2f;
     Path oct=new Path();
     for(int i=0;i<8;i++){
      double a=Math.PI/8+i*Math.PI/4;
      float x=cx+(float)(r*Math.cos(a)),y=cy+(float)(r*Math.sin(a));
      if(i==0)oct.moveTo(x,y);else oct.lineTo(x,y);}
     oct.close();
     p.setColor(0xffffffff);c.drawPath(oct,p);
     Matrix m=new Matrix();m.setScale(0.86f,0.86f,cx,cy);
     Path inner=new Path();oct.transform(m,inner);
     p.setColor(0xffd32f2f);c.drawPath(inner,p);
     p.setColor(0xffffffff);
     float q=r*0.34f;
     c.drawRoundRect(new RectF(cx-q,cy-q,cx+q,cy+q),q*0.35f,q*0.35f,p);}
    public void setAlpha(int a){}
    public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
   };
  stopIcon.setBounds(0,0,dp(42),dp(42));
  stop.setCompoundDrawables(null,stopIcon,null,null);
  stop.setMinHeight(0);stop.setMinimumHeight(0);
  stop.setOnClickListener(x->{
   if(quizCorrect>0)showQuizConfirm();
   else goHome();});
  LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(120),dp(120));
  sp.gravity=Gravity.CENTER_HORIZONTAL;stopCol.addView(stop,sp);
  TextView stopInfo=new TextView(this);
  stopInfo.setText(quizCorrect>0
   ?tr("watch with ","xem với ")+(quizCorrect)+tr(" min earned"," phút đã đạt")
   :tr("no minutes yet","chưa đạt phút nào"));
  stopInfo.setTextColor(0xffd7dee2);stopInfo.setTextSize(14);
  stopInfo.setGravity(Gravity.CENTER);
  LinearLayout.LayoutParams sip=new LinearLayout.LayoutParams(dp(156),-2);
  sip.topMargin=dp(6);sip.gravity=Gravity.CENTER_HORIZONTAL;
  stopCol.addView(stopInfo,sip);
  if(first!=null){
   for(Button b:answerBtns)b.setNextFocusRightId(stop.getId());
   if(answerBtns.isEmpty())first.setNextFocusRightId(stop.getId());
   Button backTo=answerBtns.size()>1?answerBtns.get(1):first;
   stop.setNextFocusLeftId(backTo.getId());
   // Explicit remote chain for Nghe lại: Up from first answer
   // reaches it, Down returns to first answer, Right goes to
   // Dừng (geometric search alone could skip it / land on title).
   if(listenBtn!=null){
    if(first.getId()==View.NO_ID)first.setId(View.generateViewId());
    listenBtn.setNextFocusDownId(first.getId());
    listenBtn.setNextFocusRightId(stop.getId());
    first.setNextFocusUpId(listenBtn.getId());
   }
   first.requestFocus();
  }
 }
 void undoOrder(Button[] tileBtns,Runnable paintBuilt){
  if(orderSel.isEmpty())return;
  int idx=orderSel.remove(orderSel.size()-1);
  if(tileBtns!=null&&idx<tileBtns.length&&tileBtns[idx]!=null){
   tileBtns[idx].setEnabled(true);tileBtns[idx].setAlpha(1f);
   tileBtns[idx].requestFocus();}
  if(paintBuilt!=null)paintBuilt.run();
 }
 // Confirm stopping: watch now with the earned minutes, or
 // keep answering to earn more (no question limit).
 void showQuizConfirm(){
  stopEngAudio();hideCelebrate();
  setClockVisible(false);
  mode=2;quizLevels=false;quizPage=2;msg.setText("");quizFeedback="";
  title.setText(tr("Stop and watch?","Dừng để xem nhé?"));
  title.setTextSize(28);
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  TextView t=new TextView(this);
  t.setText(tr("You answered ","Bé đã đúng ")+quizCorrect
   +tr(" correct = "," câu = ")+(quizCorrect)
   +tr(" minutes. Watch now, or keep answering to earn more.",
       " phút. Xem ngay, hoặc trả lời tiếp để đạt thêm."));
  t.setTextColor(Color.WHITE);t.setTextSize(20);
  quizBox.addView(t,new LinearLayout.LayoutParams(dp(680),-2));
  Button watch=key(tr("Watch now with ","Xem ngay với ")+(quizCorrect)
   +tr(" minutes"," phút"));
  watch.setTextSize(22);watch.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
  watch.setPadding(dp(24),0,dp(24),0);
  watch.setOnClickListener(x->grantQuiz());
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(620),dp(64));
  lp.topMargin=dp(16);quizBox.addView(watch,lp);
  Button more=key(tr("Keep answering","Trả lời tiếp"));
  more.setTextSize(22);more.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
  more.setPadding(dp(24),0,dp(24),0);
  more.setOnClickListener(x->{msg.setText("");showQuiz();});
  LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(dp(620),dp(64));
  lp2.topMargin=dp(12);quizBox.addView(more,lp2);
  watch.requestFocus();
 }
 // Run ended (3 wrong): keep the earned minutes.
 void showQuizResult(String text){
  stopEngAudio();hideCelebrate();
  setClockVisible(false);
  mode=2;quizLevels=false;quizPage=3;quizResultText=text;msg.setText("");quizFeedback="";
  title.setText(tr("Quiz run ended","Đã dừng câu hỏi"));
  title.setTextSize(28);
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  TextView t=new TextView(this);t.setText(text);
  t.setTextColor(Color.WHITE);t.setTextSize(20);
  quizBox.addView(t,new LinearLayout.LayoutParams(dp(680),-2));
  Button first;
  if(quizCorrect>0){
   first=key(tr("Watch now with ","Xem ngay với ")+(quizCorrect)
    +tr(" minutes"," phút"));
   first.setOnClickListener(x->grantQuiz());
  }else{
   first=key(tr("Back to Home","Về màn hình chính"));
   first.setOnClickListener(x->goHome());
  }
  first.setTextSize(22);first.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
  first.setPadding(dp(24),0,dp(24),0);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(620),dp(64));
  lp.topMargin=dp(16);quizBox.addView(first,lp);
  first.requestFocus();
 }
 void grantQuiz(){
  int minutes=quizCorrect;
  quizRunning=false;msg.setText("");
  if(minutes>0)Kids.extend(this,pkg,minutes);
  backToApp();
 }
 void backToApp(){
  // Extension just granted: arm the exact-expiry timer now so
  // the app/input locks in place the second it runs out, even
  // if it stays in front the whole time (Terry 2026-12-29).
  Kids.arm(this,pkg,false);
  KidsCountdown.grantStarted(this,pkg);
  if(Kids.EXT.equals(pkg)){
   // Extension granted: Main reopens the external input on resume.
   getSharedPreferences("Main",0).edit().putLong(
    "kids_open_input_until",System.currentTimeMillis()+60000).apply();
   goHome();return;}
  try{
   Intent i=getPackageManager().getLeanbackLaunchIntentForPackage(launchPkg);
   if(i==null)i=getPackageManager().getLaunchIntentForPackage(launchPkg);
   if(i==null)i=getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
   if(i==null)i=getPackageManager().getLaunchIntentForPackage(pkg);
   if(i!=null){i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);}
  }catch(Exception ignored){}
  finish();
 }
 void mathDialog(){
  if(Kids.entryLockedSec(this)>0){
   msg.setText(tr("Too many wrong entries. Wait a few minutes.",
    "Nhập sai quá nhiều lần. Chờ vài phút nữa."));return;}
  String[] qa=Kids.mathChallenge();
  EditText in=new EditText(this);
  in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
   |android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
  in.setHint(tr("Answer","Đáp án"));in.setTextColor(Color.WHITE);
  new android.app.AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
   .setTitle(tr("Forgot PIN","Quên mật khẩu"))
   .setMessage(tr("Solve this to clear the admin PIN. Then set a new PIN in Settings.\n\n",
     "Giải bài toán này để xoá mật khẩu admin. Sau đó đặt mật khẩu mới trong Cài đặt.\n\n")+qa[0])
   .setView(in)
   .setPositiveButton("OK",(d,w)->{
    if(in.getText().toString().trim().equals(qa[1])){
     Kids.recordEntryOk(this);Kids.clearPin(this);
     msg.setText(tr("PIN cleared. Set a new PIN in Settings, or press Back.",
       "Đã xoá mật khẩu. Đặt mật khẩu mới trong Cài đặt, hoặc bấm Back."));
     padBox.setVisibility(View.INVISIBLE); // keep left column width
    }else{Kids.recordMathFail(this);msg.setText(tr("Wrong answer","Đáp án chưa đúng"));}
   })
   .setNegativeButton(tr("Cancel","Huỷ"),null).show();
 }
 public void onBackPressed(){
  // Menu from the quiz = password page (Terry 2026-12-29
  // 20:56); Back on empty PIN resumes the same question.
  // Back on the question page stops (confirm if minutes were
  // earned, else Home); it no longer opens the password page.
  if(mode==2){
   if(quizPage==1&&quiz!=null&&"order".equals(quiz.kind)
      &&!orderSel.isEmpty()){
    Object tag=quizBox.getTag();
    if(tag instanceof Object[]){
     Object[] a=(Object[])tag;
     undoOrder((Button[])a[0],(Runnable)a[1]);}
    return;}
   if(quizPage==1&&quiz!=null&&"match".equals(quiz.kind)
      &&matchSel>=0){matchSel=-1;msg.setText("");return;}
   if(quizPage==1&&quizCorrect>0)showQuizConfirm();
   else if(quizPage==2&&quiz!=null)renderQuiz();
   else goHome();
   return;}
  if(mode==1&&circle.buf.length()==0){showChoices();return;}
  goHome();}
 // Home key goes straight Home, nothing else (Terry 2026-12-28
 // 23:01). Android usually keeps HOME for the system/launcher
 // (IdleService intercepts it to Main); handle it here too for
 // remotes/TVs that do deliver it to the foreground activity.
 public boolean dispatchKeyEvent(KeyEvent e){
  if(e.getKeyCode()==KeyEvent.KEYCODE_MENU
     &&e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0
     &&mode==2){
   showPin();
   return true;}
  if(e.getKeyCode()==KeyEvent.KEYCODE_BACK
     &&e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0
     &&(mode==2||(mode==1&&circle.buf.length()==0))){
   onBackPressed();
   return true;}
  if(e.getKeyCode()==KeyEvent.KEYCODE_HOME){
   if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)goHome();
   return true;
  }
  return super.dispatchKeyEvent(e);
 }
 void goHome(){
  Intent i=new Intent(this,Main.class);
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP
   |Intent.FLAG_ACTIVITY_SINGLE_TOP);
  try{startActivity(i);}catch(Exception ignored){}
  finish();
 }
}
