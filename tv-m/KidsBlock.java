package io.github.terry.gframetv.m;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.text.style.ForegroundColorSpan;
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
 TextView msg,sub,title,quizMsg,quizMeta;String quizFeedback="";LinearLayout root,right,padBox,extBox,pinBoxes,quizBox,choiceBox;PinCircle circle;ClockCluster clock;
 Button quizBtn,choicePin,choiceQuiz;KidsQuiz.Q quiz;int mode=2;boolean quizLevels=true; //2 quiz default 1 PIN
 int quizCorrect=0,quizWrong=0,quizAsked=0;boolean quizRunning=false;
 // Gamification (Terry 2026-12-31): minutes are no longer
 // 1-per-correct (yellow +2, red +3, Lucky Star bet doubles
 // or subtracts). One Lucky Star is granted at fresh app
 // process start; after it is spent, exactly one persistent
 // star/use is regained only when a run ends at 5 wrong.
 int quizMinutes=0,quizStars=0;boolean quizBet=false;
 boolean quizStarted=false;int quizPage=0;String quizResultText=""; //0 intro 1 question 2 confirm 3 result
 boolean quizReview=false,quizAdvancing=false;String quizPendingResult=null;
 int quizMarkIdx=-1;boolean quizSwallowUp=false;
 // English curriculum (KidsEnglish): TTS listening through the
 // TV speaker (no speaking/recording, no typing), word-tile
 // sentence building and pair matching, all remote-only.
 MediaPlayer engPlayer;
 int engGen;final ArrayDeque<String> engQueue=new ArrayDeque<>();
 String engFullText="";
 // Terry 2026-12-31: listening audio sounded clipped at the
 // start (TV audio path waking up), so wait 1s before the
 // first actual playback of every auto-play / Nghe press.
 static final int ENG_AUDIO_START_DELAY_MS=1000;
 Runnable engStartRunnable;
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
  // Quiz header (Terry 2026-12-30): "Câu N: <question>" runs
  // contiguously on the left; subject/level/score/minutes are
  // secondary info, small in the top-right corner. The meta
  // column reserves its width so a long question wraps clear
  // of it instead of running underneath.
  LinearLayout headerRow=new LinearLayout(this);headerRow.setOrientation(0);
  headerRow.setClipChildren(false);headerRow.setClipToPadding(false);
  right.addView(headerRow,new LinearLayout.LayoutParams(-1,-2));
  headerRow.addView(title,new LinearLayout.LayoutParams(0,-2,1f));
  quizMeta=new TextView(this);
  quizMeta.setTextColor(0xff9fd8e8);quizMeta.setTextSize(14);
  quizMeta.setGravity(Gravity.RIGHT|Gravity.TOP);
  quizMeta.setPadding(dp(24),dp(4),0,0);
  quizMeta.setVisibility(View.GONE);
  headerRow.addView(quizMeta,new LinearLayout.LayoutParams(dp(340),-2));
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
  // every correct answer, stop any time, 5 wrong ends the run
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
  setContentView(frame);
  updateClock();h.postDelayed(clockTick,20000);fetchWeather();
  padBox.setVisibility(View.GONE);pinBoxes.setVisibility(View.GONE);
  choiceBox.setVisibility(View.GONE);
  // Quiz first by default (Terry 2026-12-29 17:00): difficulty
  // choices prominent, parent password a smaller secondary button.
  showQuizLevels();
  // Foreground-only data-pack update (throttled inside).
  EnglishData.checkAsync(this,false,null);IqEqData.checkAsync(this);AiQuiz.checkAsync(this);
 }

 void setClockVisible(boolean v){
  if(clock!=null)clock.setVisibility(v?View.VISIBLE:View.GONE);
  if(v)updateClock();
 }
 void hideQuizMeta(){
  if(quizMeta!=null)quizMeta.setVisibility(View.GONE);
  if(title!=null)title.setTextColor(0xffaeff62);
 }
 void showPin(){
  stopEngAudio(); // leaving quiz: cancel pending delayed audio
  hideQuizMeta();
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
 protected void onPause(){stopGlow();stopEngAudio();
  // Covered by another app: cancel every download/thread so
  // nothing runs behind it (Terry 2026-12-30).
  EnglishData.cancel();IqEqData.cancel();AiEnglish.cancel();AiQuiz.cancel();
  h.removeCallbacks(clockTick);
  HttpURLConnection wc=weatherConn;weatherConn=null;
  if(wc!=null)wc.disconnect();
  super.onPause();}
 protected void onDestroy(){stopGlow();EnglishData.cancel();IqEqData.cancel();AiEnglish.cancel();AiQuiz.cancel();h.removeCallbacks(clockTick);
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
  if(engStartRunnable!=null){
   h.removeCallbacks(engStartRunnable);engStartRunnable=null;}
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
    setQuizMsg(tr("TV volume is 0. Turn the volume up, then tap Listen.",
     "Âm lượng TV đang 0. Tăng âm lượng rồi bấm Nghe nhé."));
    return;
   }
  }catch(Exception ignored){}
  stopEngAudio();
  engFullText=text;
  engQueue.addAll(splitSentences(text));
  playNextSentence(engGen,true);
 }
 // delayStart applies only until the first sentence actually
 // starts: the file is fetched/prepared during the 1s wait,
 // then playback begins. Later sentences in the same passage
 // start immediately (audio path already awake). A missing /
 // broken first file keeps the delay for the next sentence.
 void playNextSentence(final int gen,final boolean delayStart){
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
    playNextSentence(gen,delayStart);return;}
   try{
    releaseEngPlayer();
    final MediaPlayer player=new MediaPlayer();
    engPlayer=player;
    player.setAudioAttributes(new AudioAttributes.Builder()
     .setUsage(AudioAttributes.USAGE_MEDIA)
     .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
    player.setDataSource(f.getAbsolutePath());
    player.setOnCompletionListener(mp->{
     if(engPlayer==player)releaseEngPlayer();
     playNextSentence(gen,false);});
    player.setOnErrorListener((mp,what,extra)->{
     if(engPlayer==player)releaseEngPlayer();
     showAudioFallback(engFullText);
     playNextSentence(gen,delayStart);return true;});
    player.prepare();
    if(!delayStart){player.start();return;}
    // Cancellable 1s silence before first sound: answering,
    // leaving, cover/onPause, a new question or another Nghe
    // press all run stopEngAudio(), which removes this
    // runnable and bumps engGen, so it can never double-play
    // or fire over the next question.
    engStartRunnable=()->{
     engStartRunnable=null;
     if(gen!=engGen||engPlayer!=player)return;
     try{player.start();}
     catch(Exception e){releaseEngPlayer();
      showAudioFallback(engFullText);
      playNextSentence(gen,true);}
    };
    h.postDelayed(engStartRunnable,ENG_AUDIO_START_DELAY_MS);
   }catch(Exception e){releaseEngPlayer();
    showAudioFallback(engFullText);playNextSentence(gen,delayStart);}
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
  c.setRequestProperty("User-Agent","GFrameTVMemories/3.25");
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
  // Simple mode (Dừng button, Terry photo 2026-12-31): the
  // rainbow halo hard-codes a 16dp corner radius, but the stop
  // card is 30dp, so border + halo sat misaligned/offset from
  // the card. Simple mode draws only a clean white border and
  // a soft red glow following the card's own radius.
  boolean simple;int radiusDp=16;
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
   if(simple){
    // Soft outer glow: concentric rounded rects expanding
    // outward from the card edge, radius growing with the
    // expansion so every layer stays parallel to the card.
    int[][] layers={{10,36},{6,64},{3,96}};
    stroke.setShader(null);stroke.setColor(0xffff6e63);
    for(int[] L:layers){
     float e=dp(L[0])+dp(2)*haloGrow;
     stroke.setStrokeWidth(dp(3));
     stroke.setAlpha(Math.round(L[1]*haloAlpha));
     c.drawRoundRect(new RectF(b.left-e,b.top-e,b.right+e,
      b.bottom+e),dp(radiusDp)+e,dp(radiusDp)+e,stroke);
    }
    // Clean white focus border just inside the card edge.
    float inset=dp(2);
    stroke.setColor(0xffffffff);stroke.setStrokeWidth(dp(3));
    stroke.setAlpha(255);
    c.drawRoundRect(new RectF(b.left+inset,b.top+inset,
     b.right-inset,b.bottom-inset),
     dp(radiusDp)-inset,dp(radiusDp)-inset,stroke);
    return;
   }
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
 void glowOn(View v){glowOn(v,16,false);}
 void glowOn(View v,int radiusDp,boolean simple){
  if(glow==null)glow=new FocusGlow();
  glow.radiusDp=radiusDp;glow.simple=simple;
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
  setClockVisible(false);hideQuizMeta();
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
 // with what was earned, 5 wrong ends the run keeping the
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
    quizMinutes=0;quizBet=false;
    // Fresh-process grant (once only): if KidsBlock is the
    // first screen after TV boot/app start, this replenishes
    // to 1. Reopening the quiz in the same process does not.
    quizStars=KidsQuiz.ensureStarAtProcessStart(this);
    Kids.recordQuizOk(this); // clear any legacy quiz lock
    msg.setText("");showQuiz();
   }else if(quizPage==2)showQuizConfirm();
   else if(quizPage==3)showQuizResult(quizResultText);
   else if(quizPage==1&&quiz!=null)renderQuiz();
   else showQuiz();
   return;
  }
  hideQuizMeta();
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
  quizReview=false;quizAdvancing=false;quizPendingResult=null;quizFeedback="";quizMarkIdx=-1;quizBet=false;
  quiz=KidsQuiz.nextRun(this,Kids.childAge(this),quizCorrect,quizAsked);
  renderQuiz();
 }
 void continueQuiz(){
  if(quizPendingResult!=null){String r=quizPendingResult;quizPendingResult=null;quizReview=false;showQuizResult(r);}
  else showQuiz();
 }
 // No popup (Terry 2026-12-30): correct paints the chosen
 // answer green with a check and auto-advances after 1s;
 // wrong paints it red with an X after the answer, shows the
 // explanation below the answers, stays on the question, and
 // ANY remote button press moves to the next question
 // (dispatchKeyEvent). chosenIdx is the A-D index or -1 for
 // order/match, where the pressed button itself is painted.
 void saveStars(){
  getSharedPreferences("Main",0).edit()
   .putInt("kids_quiz_stars_v2",quizStars).commit();}
 int tierColor(){
  return quiz==null||quiz.tier==0?Color.WHITE
   :quiz.tier==1?0xffffea00:0xffff6e63;}
 String tierLabel(){
  if(quiz==null||quiz.tier==0)
   return tr("White question · +1 minute","Câu trắng · +1 phút");
  if(quiz.tier==1)
   return tr("Yellow question · 5 answers · +2 minutes",
    "Câu vàng · 5 đáp án · +2 phút");
  return tr("Red question · 6 answers · +3 minutes",
   "Câu đỏ · 6 đáp án · +3 phút");}
 void answerQuiz(boolean correct,int chosenIdx,Button chosen){
  if(quizReview||quizAdvancing)return;
  stopEngAudio(); // cancel guard: no old audio over next question
  quizAsked++;quizMarkIdx=chosenIdx;
  KidsQuiz.recordAnswer(this,quiz,correct);
  KidsEnglish.record(this,quiz,correct);if(!quiz.english)AiQuiz.record(this,quiz.subject,correct);
  String ex=quiz.explain==null||quiz.explain.isEmpty()?""
   :" "+quiz.explain;
  String correctAns="order".equals(quiz.kind)?quiz.answerText
   :"match".equals(quiz.kind)?quiz.explain
   :quiz.opts!=null&&quiz.ok>=0&&quiz.ok<quiz.opts.length
    ?quiz.opts[quiz.ok]:"";
  String why=quiz.why==null||quiz.why.isEmpty()?""
   :"\n"+tr("Why: ","Vì sao: ")
    +quiz.why.replace(". Ví dụ: ",".\nVí dụ: ")
     .replace(". Example: ",".\nExample: ");
  boolean bet=quizBet;quizBet=false;
  if(bet&&quizStars>0)quizStars--; // wagered star is spent
  int delta=KidsQuiz.payout(quiz.tier,correct,bet);
  if(correct){
   quizCorrect++;quizMinutes+=delta;
   if(bet)saveStars(); // only consumption changes balance here
   markAnswer(chosen,true);
   setQuizMsg(tr("Correct! +","Đúng! +")+delta
    +tr(" minute(s) ("," phút (")
    +(quizMinutes)+tr(" minutes earned)."," phút đã đạt).")
    +ex);
   quizAdvancing=true;updateQuizTitle();
   h.postDelayed(()->{if(quizPage==1&&quizAdvancing)showQuiz();},1000);
  }else{
   quizWrong++;
   if(bet){quizMinutes=Math.max(0,quizMinutes+delta);saveStars();}
   // Stay on SAME question with explanation below the answers
   // (Terry 2026-12-30); any remote button advances.
   quizReview=true;
   markAnswer(chosen,false);
   setQuizMsg((bet?tr("Lucky Star lost: ","Mất Ngôi sao may mắn: ")
     +delta+tr(" minute(s). "," phút. "):"")
    +tr("Correct answer: ","Đáp án đúng: ")
    +correctAns+"."+why
    +tr("\nThis question will return after 20 more questions until you answer it correctly.",
      "\nCâu này sẽ lặp lại sau 20 câu nữa, cho tới khi bé trả lời đúng."));
   if(quizWrong==KidsQuiz.WRONG_LIMIT){
    quizRunning=false;
    int before=quizStars;
    quizStars=KidsQuiz.starsAfterRunEnd(quizStars,true);
    saveStars();
    quizPendingResult=tr("5 wrong answers. Run ended, you keep ",
     "Sai 5 câu. Dừng tại mức đã đạt: ")+(quizMinutes)
     +tr(" minutes."," phút.")
     +(quizStars>before
      ?tr(" +1 Lucky Star for the next run (now ",
          " +1 Ngôi sao may mắn cho lượt sau (hiện có ")
       +quizStars+")."
      :tr(" You already have your 1 Lucky Star use for the next run.",
          " Bé đã có sẵn 1 lượt dùng Ngôi sao may mắn cho lượt sau."));
   }
   updateQuizTitle();
  }
 }
 void markAnswer(Button b,boolean ok){
  if(b==null)return;
  b.setAlpha(1f);
  String t=String.valueOf(b.getText());
  String mark=ok?" ✓":" ✗";
  if(!t.endsWith(mark))b.setText(t+mark);
  b.setTextColor(Color.WHITE);b.setTypeface(Typeface.DEFAULT_BOLD);
  // Keep the green/red paint even if focus moves: replace the
  // key() focus listener, which would repaint the plain card.
  b.setOnFocusChangeListener((x,has)->{
   GradientDrawable g=new GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    ok?new int[]{0xff2e7d32,0xff1b5e20}
      :new int[]{0xffb71c1c,0xff7f1010});
   g.setCornerRadius(dp(16));
   g.setStroke(dp(has?3:2),ok?0xffaeff62:0xffff8a80);
   x.setBackground(g);
   if(has)glowOn(x);else glowOff(x);});
  GradientDrawable g=new GradientDrawable(
   GradientDrawable.Orientation.TOP_BOTTOM,
   ok?new int[]{0xff2e7d32,0xff1b5e20}
     :new int[]{0xffb71c1c,0xff7f1010});
  g.setCornerRadius(dp(16));
  g.setStroke(dp(3),ok?0xffaeff62:0xffff8a80);
  b.setBackground(g);
 }
 void updateQuizTitle(){
  String head=quiz.english&&quiz.label!=null&&!quiz.label.isEmpty()
   ?quiz.label:quiz.subject+" · "+tr("level ","trình độ ")+fmtLevel();
  // Main line: "Câu N: <question>" contiguous (Terry
  // 2026-12-30); only the "Câu N:" prefix is green, the
  // question itself stays white.
  String prefix=tr("Question ","Câu ")
   +((quizReview||quizAdvancing)?quizAsked:quizAsked+1)+": ";
  SpannableString line=new SpannableString(prefix+quiz.text);
  line.setSpan(new ForegroundColorSpan(0xffaeff62),0,prefix.length(),0);
  line.setSpan(new ForegroundColorSpan(tierColor()),
   prefix.length(),line.length(),0);
  title.setGravity(Gravity.LEFT);title.setText(line);title.setTextSize(26);
  // Secondary info small in the top-right corner.
  // Earned minutes live only under the Dừng button
  // (Terry 2026-12-30) — not repeated in the header info.
  quizMeta.setText(head
   +(quiz.ai?tr(" · ✦ AI question"," · ✦ Câu AI"):"")
   +"\n"+tierLabel()+"\n"
   +tr("correct ","đúng ")+quizCorrect
   +" · "+tr("wrong ","sai ")+quizWrong+"/"+KidsQuiz.WRONG_LIMIT);
  quizMeta.setVisibility(View.VISIBLE);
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
  updateQuizTitle();
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  orderSel.clear();matchSel=-1;matchErrors=0;
  matchDone=quiz.matchWords==null?null:new boolean[quiz.matchWords.length];
  // Question text lives in the header title (updateQuizTitle).
  Button first=null;Button listenBtn=null;
  // Listen button for every English exercise (auto-plays only
  // for listening questions); TV speaker only, no recording.
  // Nghe lại repeats UNLIMITED (Terry 2026-12-30): no counter,
  // no disable while playing -- each press restarts playback
  // from the beginning via speak()/stopEngAudio() generation
  // guard, so rapid repeats never overlap or queue stale audio.
  if(quiz.english&&quiz.speak!=null&&!quiz.speak.isEmpty()){
   Button listen=key(tr("\u25B6 Listen","\u25B6 Nghe"));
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
  // Choice answers are fixed-width: do NOT let the column
  // stretch (weight) or Dừng is pushed to the far right edge
  // with a huge empty gap (Terry photo 2026-12-30). Dừng sits
  // just right of the answers, centred on the B/C boundary.
  boolean choiceKind=!"order".equals(quiz.kind)&&!"match".equals(quiz.kind);
  answerRow.addView(answersCol,choiceKind
   ?new LinearLayout.LayoutParams(dp(560),-2)
   :new LinearLayout.LayoutParams(0,-2,1f));
  LinearLayout stopCol=new LinearLayout(this);stopCol.setOrientation(1);
  stopCol.setGravity(Gravity.CENTER_HORIZONTAL);
  stopCol.setClipChildren(false);stopCol.setClipToPadding(false);
  LinearLayout.LayoutParams stopColLp=
   new LinearLayout.LayoutParams(dp(140),-2);
  stopColLp.gravity=Gravity.CENTER_VERTICAL;
  stopColLp.leftMargin=dp(56);
  // Shift down so the square itself (not square+info) centres
  // on the B/C boundary; info sits below, outside the square.
  stopColLp.topMargin=dp(36);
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
    answerQuiz(b.toString().equalsIgnoreCase(quiz.answerText),-1,check);
   });
   LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(dp(260),dp(48));
   clp.topMargin=dp(12);clp.leftMargin=dp(12);row.addView(check,clp);
   // Back undoes the last tile (see onBackPressed).
   quizBox.setTag(new Object[]{tileBtns,paintBuilt});
  }else if("match".equals(quiz.kind)){
   // Matching visual (Terry 2026-12-30, simplified same day):
   // no pair colours or numbers — just a plain arrow from the
   // selected word and a plain line joining each matched pair.
   LinearLayout cols=new LinearLayout(this);cols.setOrientation(0);
   cols.setClipChildren(false);cols.setClipToPadding(false);
   answersCol.addView(cols,new LinearLayout.LayoutParams(-1,-2));
   LinearLayout leftCol=new LinearLayout(this);leftCol.setOrientation(1);
   leftCol.setClipChildren(false);leftCol.setClipToPadding(false);
   LinearLayout rightCol=new LinearLayout(this);rightCol.setOrientation(1);
   rightCol.setClipChildren(false);rightCol.setClipToPadding(false);
   cols.addView(leftCol,new LinearLayout.LayoutParams(dp(300),-2));
   Button[] leftBtns=new Button[quiz.matchWords.length];
   Button[] rightBtns=new Button[quiz.opts.length];
   // Connector strip between the columns: one plain line per
   // matched pair plus a dashed arrow from the selected word.
   View wires=new View(this){
    protected void onDraw(Canvas c){
     super.onDraw(c);
     Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
     float w=getWidth();
     for(int i=0;i<quiz.matchWords.length;i++){
      if(matchDone==null||!matchDone[i])continue;
      // Endpoint centres from the cards' real laid-out bounds,
      // exactly on each card edge (Terry photo 2026-12-31:
      // hard-coded rows left the dots visibly offset).
      if(leftBtns[i]==null||rightBtns[quiz.matchOk[i]]==null)
       continue;
      float y1=leftBtns[i].getTop()+leftBtns[i].getHeight()/2f;
      float y2=rightBtns[quiz.matchOk[i]].getTop()
       +rightBtns[quiz.matchOk[i]].getHeight()/2f;
      p.setColor(0xffcfd8dc);
      p.setStrokeWidth(dp(4));
      c.drawLine(dp(6),y1,w-dp(6),y2,p);
      p.setStyle(Paint.Style.FILL);
      c.drawCircle(dp(6),y1,dp(6),p);
      c.drawCircle(w-dp(6),y2,dp(6),p);
      p.setStyle(Paint.Style.STROKE);
     }
     if(matchSel>=0&&(matchDone==null||!matchDone[matchSel])
      &&leftBtns[matchSel]!=null){
      float y=leftBtns[matchSel].getTop()
       +leftBtns[matchSel].getHeight()/2f;
      p.setColor(Color.WHITE);
      p.setStrokeWidth(dp(4));
      p.setPathEffect(new DashPathEffect(
       new float[]{dp(8),dp(7)},0));
      c.drawLine(dp(6),y,w-dp(20),y,p);
      p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
      c.drawCircle(dp(6),y,dp(6),p);
      Path tri=new Path();
      tri.moveTo(w-dp(22),y-dp(9));tri.lineTo(w-dp(6),y);
      tri.lineTo(w-dp(22),y+dp(9));tri.close();
      c.drawPath(tri,p);
     }
    }
   };
   // Strip overlaps both card edges by one dot radius so each
   // dot centre sits exactly on the edge, unclipped.
   LinearLayout.LayoutParams wlp=
    new LinearLayout.LayoutParams(dp(76),-1);
   wlp.leftMargin=-dp(6);wlp.rightMargin=-dp(6);
   cols.addView(wires,wlp);
   cols.addView(rightCol,new LinearLayout.LayoutParams(dp(320),-2));
   wires.bringToFront(); // dots straddle both card edges
   // Paint one card: state 0 plain, 1 selected (white outline),
   // 2 matched (dimmed), 3 wrong flash. No pair colours.
   java.util.function.BiConsumer<Button,int[]> paintCard=(b,st)->{
    int color=Color.WHITE;
    b.setOnFocusChangeListener((x,has)->{
     GradientDrawable g=new GradientDrawable(
      GradientDrawable.Orientation.TOP_BOTTOM,
      st[0]==1?new int[]{0xff263238,0xff263238}
       :st[0]==2?new int[]{0xff1d2b33,0xff16222a}
       :st[0]==3?new int[]{0xffb71c1c,0xff7f1010}
       :new int[]{0xff101315,0xff101315});
     g.setCornerRadius(dp(16));
     g.setStroke(dp(has?3:st[0]==0?1:3),
      has?0xffaeff62:st[0]==0?0xff2a3a2e:color);
     x.setBackground(g);
     if(has)glowOn(x);else glowOff(x);});
    GradientDrawable g=new GradientDrawable(
     GradientDrawable.Orientation.TOP_BOTTOM,
     st[0]==1?new int[]{0xff263238,0xff263238}
      :st[0]==2?new int[]{0xff1d2b33,0xff16222a}
      :st[0]==3?new int[]{0xffb71c1c,0xff7f1010}
      :new int[]{0xff101315,0xff101315});
    g.setCornerRadius(dp(16));
    g.setStroke(dp(st[0]==0?1:3),st[0]==0?0xff2a3a2e:color);
    b.setBackground(g);
    b.setTextColor(Color.WHITE);
    b.setTypeface(st[0]==0?Typeface.DEFAULT:Typeface.DEFAULT_BOLD);
   };
   Runnable[] paintAll=new Runnable[1];
   paintAll[0]=()->{
    for(int i=0;i<leftBtns.length;i++){
     if(leftBtns[i]==null)continue;
     int state=matchDone[i]?2:(i==matchSel?1:0);
     leftBtns[i].setText(quiz.matchWords[i]
      +(matchDone[i]?"  ✓":""));
     paintCard.accept(leftBtns[i],new int[]{state,i});
     leftBtns[i].setAlpha(matchDone[i]?0.75f:1f);
    }
    for(int j=0;j<rightBtns.length;j++){
     if(rightBtns[j]==null)continue;
     int pair=-1;
     for(int i=0;i<quiz.matchWords.length;i++)
      if(matchDone[i]&&quiz.matchOk[i]==j)pair=i;
     if(pair>=0){
      rightBtns[j].setText(quiz.opts[j]+"  ✓");
      paintCard.accept(rightBtns[j],new int[]{2,pair});
      rightBtns[j].setAlpha(0.75f);
     }else{
      rightBtns[j].setText(quiz.opts[j]);
      paintCard.accept(rightBtns[j],new int[]{0,0});
      rightBtns[j].setAlpha(1f);
     }
    }
    wires.invalidate();
   };
   for(int i=0;i<quiz.matchWords.length;i++){
    final int idx=i;
    Button b=key(quiz.matchWords[i]);b.setTextSize(19);
    b.setGravity(Gravity.CENTER);b.setPadding(dp(14),0,dp(14),0);
    b.setMinHeight(0);b.setMinimumHeight(0);
    b.setOnClickListener(x->{
     if(matchDone[idx])return;
     matchSel=idx;speak(quiz.matchWords[idx]);
     paintAll[0].run();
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
      b.setEnabled(false);
      matchSel=-1;
      paintAll[0].run();
      boolean all=true;
      for(boolean d:matchDone)if(!d)all=false;
      if(all)answerQuiz(matchErrors<3,-1,b);
      else{
       setQuizMsg(tr("Correct pair! Keep matching.",
        "Ghép đúng rồi! Ghép tiếp nhé."));
       for(Button lb:leftBtns)
        if(lb!=null&&lb.isEnabled()){lb.requestFocus();break;}
      }
     }else{
      matchErrors++;
      paintCard.accept(b,new int[]{3,matchSel});
      h.postDelayed(()->paintAll[0].run(),700);
      setQuizMsg(tr("Not that pair (","Chưa đúng cặp (")
       +matchErrors+tr("/3). Try again.","/3). Thử lại nhé."));
      if(matchErrors>=3)answerQuiz(false,-1,b);
     }
    });
    rightBtns[i]=b;
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
    lp.topMargin=dp(10);rightCol.addView(b,lp);
   }
   paintAll[0].run();
   // Back cancels the selection: repaint via this hook.
   quizBox.setTag(paintAll[0]);
  }else{
   int nOpts=quiz.opts.length;
   int heightDp=Math.round(getResources().getDisplayMetrics()
    .heightPixels/getResources().getDisplayMetrics().density);
   int bh=Math.max(40,Math.min(54,(heightDp-230)/Math.max(1,nOpts)-10));
   for(int i=0;i<nOpts;i++){
    final int idx=i;
    Button b=key((char)('A'+i)+". "+quiz.opts[i]);
    b.setTextSize(nOpts>4?18:20);
    b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
    b.setPadding(dp(20),0,dp(20),0);
    b.setMinHeight(0);b.setMinimumHeight(0);
    b.setOnClickListener(x->answerQuiz(idx==quiz.ok,idx,b));
    if(quiz.tier>0&&!(quizReview&&idx==quizMarkIdx)){
     // Tier-coloured border (yellow/red) kept on focus change.
     final int tc=tierColor();
     b.setOnFocusChangeListener((x,has)->{
      GradientDrawable g=new GradientDrawable();
      g.setColor(has?0xff2a2410:0xff181510);
      g.setCornerRadius(dp(16));
      g.setStroke(dp(has?3:2),tc);x.setBackground(g);
      if(has)glowOn(x);else glowOff(x);});
     GradientDrawable g=new GradientDrawable();
     g.setColor(0xff181510);g.setCornerRadius(dp(16));
     g.setStroke(dp(2),tc);b.setBackground(g);
     b.setTextColor(tc);}
    if(quizReview&&idx==quizMarkIdx)markAnswer(b,false);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(560),dp(bh));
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
  // brightens the card; focus glow is the simple aligned
  // white border + soft red glow (rainbow halo misaligned
  // with this 30dp-radius card, Terry photo 2026-12-31).
  stop.setTextSize(23);stop.setTypeface(Typeface.DEFAULT_BOLD);
  stop.setTextColor(0xffffffff);
  stop.setGravity(Gravity.CENTER);
  stop.setPadding(dp(8),dp(12),dp(8),dp(12));
  stop.setCompoundDrawablePadding(dp(7));
  java.util.function.Consumer<Boolean> paintStop=has->{
   GradientDrawable g=new GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    has?new int[]{0xffb03a48,0xff7a1f2b}
       :new int[]{0xff8a2a38,0xff571824});
   g.setCornerRadius(dp(30));
   // Focused: no card stroke of its own — the simple glow's
   // white border is the single focus outline (no double line).
   g.setStroke(dp(2),has?0x00000000:0xffa34a56);
   stop.setBackground(g);};
  paintStop.accept(false);
  stop.setOnFocusChangeListener((x,has)->{
   paintStop.accept(has);
   if(has)glowOn(x,30,true);else glowOff(x);});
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
   if(quizMinutes>0)showQuizConfirm();
   else goHome();});
  LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(112),dp(112));
  sp.gravity=Gravity.CENTER_HORIZONTAL;stopCol.addView(stop,sp);
  TextView stopInfo=new TextView(this);
  stopInfo.setText(quizMinutes>0
   ?tr("watch with ","xem với ")+(quizMinutes)+tr(" min earned"," phút đã đạt")
   :tr("no minutes yet","chưa đạt phút nào"));
  stopInfo.setTextColor(0xffd7dee2);stopInfo.setTextSize(14);
  stopInfo.setGravity(Gravity.CENTER);
  LinearLayout.LayoutParams sip=new LinearLayout.LayoutParams(dp(140),-2);
  sip.topMargin=dp(6);sip.gravity=Gravity.CENTER_HORIZONTAL;
  stopCol.addView(stopInfo,sip);
  // Lucky Star bet toggle (before answering only): correct
  // doubles the reward, wrong subtracts the base reward.
  Button star=key("");
  star.setId(View.generateViewId());
  star.setTextSize(14);star.setGravity(Gravity.CENTER);
  star.setPadding(dp(6),dp(6),dp(6),dp(6));
  star.setMinHeight(0);star.setMinimumHeight(0);
  Runnable paintStar=()->{
   int r=KidsQuiz.reward(quiz.tier);
   star.setText(quizBet
    ?tr("★ Bet placed!\nCorrect +","★ Đã đặt sao!\nĐúng +")
     +(2*r)+tr(" · Wrong -"," · Sai -")+r
    :quizStars>0
     ?tr("☆ Lucky Star ×","☆ Ngôi sao may mắn ×")+quizStars
      +"\n"+tr("Bet: correct +","Đặt sao: đúng +")+(2*r)
      +tr(" · wrong -"," · sai -")+r
     :tr("☆ Lucky Star ×0\nUsed: finish a run with 5 wrong to regain 1",
         "☆ Ngôi sao may mắn ×0\nĐã dùng: sai đủ 5 câu để nhận lại 1 sao"));
   star.setTextColor(quizBet?0xffffea00:0xffd7dee2);};
  paintStar.run();
  // Keep focusable at 0 so remote users can select it and
  // hear/see why it is locked; it cannot place a bet.
  star.setEnabled(true);
  star.setAlpha(quizStars>0||quizBet?1f:0.65f);
  star.setOnClickListener(x->{
   if(quizReview||quizAdvancing)return;
   if(!quizBet&&quizStars<=0){
    setQuizMsg(tr("No Lucky Star left. Finish a run with 5 wrong answers to regain 1 star for the next run.",
     "Đã hết Ngôi sao may mắn. Sai đủ 5 câu để kết thúc một lượt và nhận lại 1 sao cho lượt sau nhé."));
    return;}
   quizBet=!quizBet;paintStar.run();
   setQuizMsg(quizBet
    ?tr("Lucky Star placed. Now choose your answer!",
       "Đã đặt Ngôi sao may mắn. Giờ chọn đáp án nhé!")
    :tr("Lucky Star taken back.","Đã rút Ngôi sao may mắn lại."));});
  LinearLayout.LayoutParams stlp=
   new LinearLayout.LayoutParams(dp(150),dp(72));
  stlp.topMargin=dp(10);stlp.gravity=Gravity.CENTER_HORIZONTAL;
  stopCol.addView(star,stlp);
  stop.setNextFocusDownId(star.getId());
  star.setNextFocusUpId(stop.getId());
  if(first!=null){
   for(Button b:answerBtns)b.setNextFocusRightId(stop.getId());
   if(answerBtns.isEmpty())first.setNextFocusRightId(stop.getId());
   Button backTo=answerBtns.size()>1?answerBtns.get(1):first;
   stop.setNextFocusLeftId(backTo.getId());
   star.setNextFocusLeftId(backTo.getId());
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
   if(quizAdvancing)h.postDelayed(()->{if(quizPage==1&&quizAdvancing)showQuiz();},1000);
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
  stopEngAudio();
  setClockVisible(false);
  hideQuizMeta();
  mode=2;quizLevels=false;quizPage=2;msg.setText("");quizFeedback="";
  title.setText(tr("Stop and watch?","Dừng để xem nhé?"));
  title.setTextSize(28);
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  TextView t=new TextView(this);
  t.setText(tr("You answered ","Bé đã đúng ")+quizCorrect
   +tr(" correct = "," câu = ")+(quizMinutes)
   +tr(" minutes. Watch now, or keep answering to earn more.",
       " phút. Xem ngay, hoặc trả lời tiếp để đạt thêm."));
  t.setTextColor(Color.WHITE);t.setTextSize(20);
  quizBox.addView(t,new LinearLayout.LayoutParams(dp(680),-2));
  Button watch=key(tr("Watch now with ","Xem ngay với ")+(quizMinutes)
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
 // Run ended (5 wrong): keep the earned minutes.
 void showQuizResult(String text){
  stopEngAudio();
  setClockVisible(false);
  hideQuizMeta();
  mode=2;quizLevels=false;quizPage=3;quizResultText=text;msg.setText("");quizFeedback="";
  title.setText(tr("Quiz run ended","Đã dừng câu hỏi"));
  title.setTextSize(28);
  quizBox.removeAllViews();quizBox.setVisibility(View.VISIBLE);
  TextView t=new TextView(this);t.setText(text);
  t.setTextColor(Color.WHITE);t.setTextSize(20);
  quizBox.addView(t,new LinearLayout.LayoutParams(dp(680),-2));
  Button first;
  if(quizMinutes>0){
   first=key(tr("Watch now with ","Xem ngay với ")+(quizMinutes)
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
  int minutes=quizMinutes;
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
   if(quizPage==1&&!quizReview&&quiz!=null&&"order".equals(quiz.kind)
      &&!orderSel.isEmpty()){
    Object tag=quizBox.getTag();
    if(tag instanceof Object[]){
     Object[] a=(Object[])tag;
     undoOrder((Button[])a[0],(Runnable)a[1]);}
    return;}
   if(quizPage==1&&quiz!=null&&"match".equals(quiz.kind)
      &&matchSel>=0){matchSel=-1;msg.setText("");
     Object t=quizBox.getTag();
     if(t instanceof Runnable)((Runnable)t).run();
     return;}
   if(quizPage==1&&quizMinutes>0)showQuizConfirm();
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
  // Wrong-answer review (Terry 2026-12-30): ANY remote button
  // press moves to the next question (or the result after the
  // 3rd wrong). The matching key-up is swallowed so the same
  // press cannot also click an answer on the new question.
  if(mode==2&&quizPage==1&&quizReview){
   if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
    quizSwallowUp=true;continueQuiz();}
   return true;
  }
  if(quizSwallowUp&&e.getAction()==KeyEvent.ACTION_UP){
   quizSwallowUp=false;return true;}
  // Correct-answer 1s paint: ignore keys until auto-advance.
  if(mode==2&&quizPage==1&&quizAdvancing)return true;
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
  stopEngAudio();
  Intent i=new Intent(this,Main.class);
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP
   |Intent.FLAG_ACTIVITY_SINGLE_TOP);
  try{startActivity(i);}catch(Exception ignored){}
  finish();
 }
}
