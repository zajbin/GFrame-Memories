package io.github.terry.gframetv.m;
import android.app.Activity;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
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
 boolean playing;
 int mode;
 volatile Movie movie;
 Motion screen;
 String displayed="";
 // --- GFrameTV launcher additions ---
 volatile java.util.concurrent.BlockingQueue<Integer> moveQueue;
 volatile int moveGen=-1;
 boolean rowOpen,launchedApp,rowSnap;
 Motion videoLabels; // caption overlay of the playing clip, if any
 FrameLayout playFrame;LinearLayout rowBox,rowStrip;HorizontalScrollView rowScroll;
 TextView rowTitle,rowHint;LinearLayout menuBox;boolean menuOpen,showingHidden;
 java.util.List<Button> menuBtns=new ArrayList<>();int menuSel;
 ClockCluster clock;
 Button idleBtn,qrBtn,setupBtn,tvSettingsBtn,uninstallSelfBtn,wxBtn,kidsBtn,modeBtn;
 boolean selfUninstallPending; // restore done, system uninstall dialog shown
 String lastPermResult="";
 boolean qrOpen,aiSetupOpen;PairServerTv pairServer;Thread pairThread;String qrDraft;
 static final String AI_WORKER_CODE_URL=
  "https://github.com/zajbin/GFrame-Memories/blob/main/iqeq-data/ai-proxy/worker.js";
 boolean dreamInfoOpen;String dreamDraft;
 static volatile boolean panOnly; // photo motion: false=Pan & Zoom (face), true=Pan only
 static volatile String weatherText="";static volatile long weatherAt;static volatile int weatherCode=-1;
 // Draft after v2.3 (Terry 2026-12-27, weak-TV optimisation): one weather
 // fetch at a time across Home + screensaver, and handles to the running
 // playback's download executor / clip producer so cancel() can stop them
 // the moment Home leaves the foreground instead of whenever the worker
 // thread happens to notice.
 static volatile boolean weatherBusy;
 volatile ExecutorService activeNet;
 volatile Thread weatherThread,trayThread;boolean qrCovered;
 volatile ClipCache activeClips;
 // Tray art cache: loadBanner/loadIcon decode on every tray open before;
 // now each package's banner/icon is loaded once and reused (bounded).
 final Map<String,android.graphics.drawable.Drawable> artCache=new HashMap<>();
 final Set<String> bannerPkgs=new HashSet<>();
 boolean paintAll=true;int lastPaintedSel=-1;
 // Draft after v2.6 (Terry 2026-12-28): aurora border on selected card.
 AuroraDrawable auroraBg,formAurora;android.animation.ValueAnimator auroraAnim;View formFocus;
 final Map<String,Integer> accentCache=new HashMap<>();
 final Runnable clockTick=()->{updateClock();h.postDelayed(this.clockTick,20000);};
 final java.util.List<AppEntry> apps=new ArrayList<>();
 java.util.List<AppEntry> trayCache;
 int sel;
 // Draft after v2.3 (Terry 2026-12-27): infinite-loop tray. `apps` holds
 // the display list replicated loopCopies times (odd count, same AppEntry
 // objects), sel lives in the middle copy (starting at loopMid) so Left
 // at the first app / Right at the last app just keep scrolling the same
 // way into the next copy. Once scrolling settles with sel outside the
 // middle copy, scheduleRecenter() silently shifts sel back to the
 // identical middle-copy card - the picture does not change.
 int loopN,loopMid,settleToken;
 long okDownAt;boolean okLongFired;
 final Runnable okLong=()->{okLongFired=true;openAppMenu();};
 final Runnable rowHide=()->closeRow();
 static final class AppEntry{
  String pkg,label;android.content.ComponentName comp;
  android.graphics.drawable.Drawable art;boolean banner;boolean pinned;boolean hidden;boolean special;int hiddenCount;
  // Draft after v2.4: TV input shortcut (HDMI/AV/TV...) living in the
  // tray like an app. pkg holds the pin/hidden key "input:<inputId>".
  boolean input;String inputId;int inputType=-1;
  // Draft after v2.5: ONE external-input card for every physical port.
  // ports = all detected ports (for the long-press chooser); inputId/
  // inputType = the auto-detected port OK switches to; subLabel is
  // "Auto · connected" (or the connected device name) - never a port
  // number, the external source auto-scans (Terry 2026-12-28).
  // portLabel keeps the specific port name internally (toast/token)
  // and for the long-press manual chooser.
  java.util.List<AppEntry> ports;String subLabel;boolean connected;int inputState=-1;
  String portLabel;String deviceName;
  String servicePkg;
 }
 // Small neon pin marker drawn in code (no emoji): round head + needle.
 final class PinView extends View{
  PinView(){super(Main.this);}
  protected void onDraw(Canvas c){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(LIME);
   float w=getWidth(),h=getHeight(),cx=w*0.62f,cy=h*0.34f,r=w*0.30f;
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1.5f,w*0.14f));
   p.setStrokeCap(Paint.Cap.ROUND);
   c.drawLine(cx,cy,w*0.16f,h*0.92f,p);
   p.setStyle(Paint.Style.FILL);c.drawCircle(cx,cy,r,p);
   p.setColor(0xff0a1408);c.drawCircle(cx,cy,r*0.42f,p);
  }
 }
 // Eye with slash, drawn in code, for the hidden-apps tray card.
 final class HiddenView extends View{
  HiddenView(){super(Main.this);}
  protected void onDraw(Canvas c){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(CYAN);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(2f,getWidth()*0.07f));
   p.setStrokeCap(Paint.Cap.ROUND);
   float w=getWidth(),h=getHeight();
   Path eye=new Path();
   eye.moveTo(w*0.06f,h*0.5f);
   eye.quadTo(w*0.5f,h*0.08f,w*0.94f,h*0.5f);
   eye.quadTo(w*0.5f,h*0.92f,w*0.06f,h*0.5f);
   c.drawPath(eye,p);
   p.setStyle(Paint.Style.FILL);c.drawCircle(w*0.5f,h*0.5f,w*0.13f,p);
   p.setColor(LIME);p.setStyle(Paint.Style.STROKE);
   c.drawLine(w*0.14f,h*0.86f,w*0.86f,h*0.14f,p);
  }
 }
 // Input-port glyph drawn in code (no emoji), per TvInputInfo type:
 // HDMI/DP/DVI connector, tuner antenna, composite/component AV plugs.
 final class InputView extends View{
  final int type;InputView(int t){super(Main.this);type=t;}
  protected void onDraw(Canvas c){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
   p.setStrokeJoin(Paint.Join.ROUND);
   float w=getWidth(),h=getHeight();
   if(type==android.media.tv.TvInputInfo.TYPE_TUNER){
    p.setColor(Color.WHITE);p.setStrokeWidth(Math.max(2f,w*0.045f));
    c.drawLine(w*0.5f,h*0.92f,w*0.5f,h*0.55f,p);
    c.drawLine(w*0.5f,h*0.55f,w*0.16f,h*0.10f,p);
    c.drawLine(w*0.5f,h*0.55f,w*0.84f,h*0.10f,p);
    p.setStyle(Paint.Style.FILL);c.drawCircle(w*0.5f,h*0.55f,w*0.05f,p);
   }else if(type==android.media.tv.TvInputInfo.TYPE_COMPOSITE
    ||type==android.media.tv.TvInputInfo.TYPE_COMPONENT
    ||type==android.media.tv.TvInputInfo.TYPE_SVIDEO
    ||type==android.media.tv.TvInputInfo.TYPE_SCART){
    int[] cols={0xffffd54f,0xffffffff,0xffff5252};
    p.setStrokeWidth(Math.max(2f,w*0.04f));
    for(int i=0;i<3;i++){
     float cx=w*(0.24f+0.26f*i),cy=h*0.5f,r=h*0.30f;
     p.setColor(cols[i]);p.setStyle(Paint.Style.STROKE);
     c.drawCircle(cx,cy,r,p);
     p.setStyle(Paint.Style.FILL);c.drawCircle(cx,cy,r*0.34f,p);
    }
   }else{ // HDMI / DisplayPort / VGA / DVI / other connector
    p.setColor(Color.WHITE);p.setStrokeWidth(Math.max(2f,w*0.04f));
    Path plug=new Path();
    plug.moveTo(w*0.08f,h*0.24f);plug.lineTo(w*0.92f,h*0.24f);
    plug.lineTo(w*0.92f,h*0.52f);plug.lineTo(w*0.78f,h*0.80f);
    plug.lineTo(w*0.22f,h*0.80f);plug.lineTo(w*0.08f,h*0.52f);
    plug.close();c.drawPath(plug,p);
    p.setStrokeWidth(Math.max(1.5f,w*0.03f));
    for(int i=0;i<5;i++){
     float x=w*(0.30f+0.10f*i);
     c.drawLine(x,h*0.40f,x,h*0.56f,p);
    }
   }
  }
 }
 // One corner radius everywhere (Terry 2026-12-28): tray cards,
 // settings/menu buttons, aurora border and every bloom layer are
 // concentric around this radius (layer radius = CORNER_DP + its
 // outward offset, inner art = CORNER_DP - card padding).
 static final int CORNER_DP=16;
 // Aurora (cuc quang) border, vivid pass (Terry 2026-12-28): drawn as
 // the card FOREGROUND so it wraps the whole card incl. the banner art
 // (as background it hid behind the white banner, only the bottom showed).
 // Thick saturated stroke + strong glow, and the gradient leads with the
 // app icon/banner dominant colour so the halo matches the app.
 final class AuroraDrawable extends android.graphics.drawable.Drawable{
  float angle=-30f;int accent=0xff76ff03;
  // Breathing pulse state, driven by startAurora()'s throttled
  // animator: halo bitmap alpha + slight outward scale. The cached
  // bitmap itself is NEVER regenerated for the pulse.
  float haloAlpha=1f,haloGrow=0f;
  // Wide halo marker: tray >0, menu/settings 0 = aurora border only.
  int bloomDp=48;
  final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint bmpPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  // Draft after v3.1 (Terry 2026-12-28 18:39): Aurora Mist was
  // invisible on the real TV and made the tray lag (animator
  // invalidating the selected card + neighbours every frame, 24
  // cached drift bitmaps). Replaced with Wide Halo: ONE static
  // pre-rendered blurred rounded-rect glow bitmap, cached per
  // card size + accent, drawn expanded around the card. No
  // animator invalidating every frame. Draft after v3.1 (Terry
  // 2026-12-28 18:40: wants motion, light + smooth): the halo now
  // BREATHES - alpha 0.72..1.0 and ~6dp outward grow on a 2.4s
  // sine, applied to the cached bitmap at draw time (no regen) -
  // and the aurora border gradient rotates one turn per 6s.
  // Updates are throttled to ~25fps and invalidate ONLY the
  // selected card / focused button, so a weak TV redraws one
  // small foreground, not the tray. Colours lead with app accent.
  int haloPad(){return dp(48);}
  Bitmap haloBmp;int cacheW,cacheH,cacheAccent;
  // Halo OUTSIDE the card only (Terry 2026-12-28 19:33, iMedia/BB
  // Racing photos): the blurred bitmap also glowed INSIDE the
  // rectangle, tinting/covering the banner icon and label. Clip it
  // with an inverse-winding rounded-rect path matching the card
  // bounds, so only the outward spread shows; the sharp aurora
  // border is still drawn unclipped on top. Path cached per bounds
  // (rebuilt only when the card size changes), breathing alpha/grow
  // unchanged - the clip stays glued to the card edge while the
  // bitmap grows underneath it, so no gap opens at peak breath.
  final Path haloClip=new Path();final Rect haloClipBounds=new Rect();
  AuroraDrawable(){stroke.setStyle(Paint.Style.STROKE);stroke.setStrokeCap(Paint.Cap.ROUND);}
  Bitmap haloBitmap(int w,int h,int[] cols){
   if(haloBmp!=null&&w==cacheW&&h==cacheH&&accent==cacheAccent)return haloBmp;
   if(haloBmp!=null)haloBmp.recycle();
   cacheW=w;cacheH=h;cacheAccent=accent;
   int pad=haloPad();float sc=0.5f;
   int bw=Math.max(1,Math.round((w+2*pad)*sc));
   int bh=Math.max(1,Math.round((h+2*pad)*sc));
   Bitmap bm=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
   Canvas cv=new Canvas(bm); // software canvas: BlurMaskFilter applies
   cv.scale(sc,sc);cv.translate(pad,pad);
   float cx=w/2f,cy=h/2f;
   SweepGradient g=new SweepGradient(cx,cy,cols,null);
   Matrix m=new Matrix();m.setRotate(angle,cx,cy);g.setLocalMatrix(m);
   Paint hp=new Paint(Paint.ANTI_ALIAS_FLAG);
   hp.setStyle(Paint.Style.STROKE);hp.setStrokeCap(Paint.Cap.ROUND);
   hp.setShader(g);
   float inset=dp(3),r=dp(CORNER_DP)-inset;
   RectF rect=new RectF(inset,inset,w-inset,h-inset);
   // Wide soft spread, clearly visible: three blurred strokes,
   // widest faintest outside, strongest hugging the border.
   int[][] layers={{36,110,26},{20,165,14},{9,220,6}}; // width dp, alpha, blur dp
   for(int[] L:layers){
    hp.setStrokeWidth(dp(L[0]));hp.setAlpha(L[1]);
    hp.setMaskFilter(new BlurMaskFilter(dp(L[2]),BlurMaskFilter.Blur.NORMAL));
    cv.drawRoundRect(rect,r,r,hp);
   }
   haloBmp=bm;return bm;
  }
  public void draw(Canvas c){
   Rect b=getBounds();if(b.width()<=0||b.height()<=0)return;
   float cx=b.exactCenterX(),cy=b.exactCenterY();
   int[] cols={accent,0xff76ff03,0xff00e5ff,0xffd500f9,0xffffea00,accent};
   // Wide halo first, behind/around the card (tray only; bloomDp=0
   // in menu/settings keeps just the clean aurora border)
   if(bloomDp>0){
    Bitmap bm=haloBitmap(b.width(),b.height(),cols);
    bmpPaint.setAlpha(Math.round(255*haloAlpha));
    int pad=haloPad()+Math.round(dp(6)*haloGrow);
    if(!haloClipBounds.equals(b)){
     haloClipBounds.set(b);haloClip.reset();
     haloClip.setFillType(Path.FillType.INVERSE_WINDING);
     float cr=dp(CORNER_DP);
     haloClip.addRoundRect(new RectF(b),cr,cr,Path.Direction.CW);
    }
    int save=c.save();c.clipPath(haloClip);
    c.drawBitmap(bm,null,new RectF(b.left-pad,b.top-pad,b.right+pad,b.bottom+pad),bmpPaint);
    c.restoreToCount(save);
    bmpPaint.setAlpha(255);
   }
   // Sharp aurora border on top, gradient angle rotates slowly
   SweepGradient g=new SweepGradient(cx,cy,cols,null);
   Matrix m=new Matrix();m.setRotate(angle,cx,cy);g.setLocalMatrix(m);
   float inset=dp(3),r=dp(CORNER_DP)-inset;
   RectF rect=new RectF(b.left+inset,b.top+inset,b.right-inset,b.bottom-inset);
   stroke.setShader(g);
   stroke.setStrokeWidth(dp(bloomDp>0?3:5));stroke.setAlpha(255);c.drawRoundRect(rect,r,r,stroke);
   stroke.setShader(null);stroke.setColor(0xffffffff);
   stroke.setStrokeWidth(dp(1));stroke.setAlpha(bloomDp>0?120:170);c.drawRoundRect(rect,r,r,stroke);
   stroke.setAlpha(255);
  }
  public void setAlpha(int a){}
  public void setColorFilter(ColorFilter f){}
  public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 // Dominant saturated colour of the app art, cached per package. Renders
 // the drawable tiny once, averages saturated pixels weighted by
 // saturation, then boosts saturation/brightness so the halo is vivid
 // even for pastel banners. Falls back to lime.
 int accentOf(AppEntry e){
  if(e==null)return 0xff76ff03;
  Integer hit=accentCache.get(e.pkg);if(hit!=null)return hit;
  int col=0xff76ff03;
  if(e.input)col=0xff2196f3;
  else if(e.art!=null){
   try{
    Bitmap bm=Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888);
    Canvas cv=new Canvas(bm);
    android.graphics.drawable.Drawable d=e.art.mutate();
    Rect old=d.copyBounds();d.setBounds(0,0,24,24);d.draw(cv);d.setBounds(old);
    double rs=0,gs=0,bs=0,ws=0;float[] hsv=new float[3];
    for(int y=0;y<24;y++)for(int x=0;x<24;x++){
     int px=bm.getPixel(x,y);if(Color.alpha(px)<128)continue;
     Color.colorToHSV(px,hsv);
     if(hsv[1]<0.35f||hsv[2]<0.15f)continue;
     double w=hsv[1]*hsv[1];
     rs+=Color.red(px)*w;gs+=Color.green(px)*w;bs+=Color.blue(px)*w;ws+=w;
    }
    bm.recycle();
    if(ws>0){
     int avg=Color.rgb((int)(rs/ws),(int)(gs/ws),(int)(bs/ws));
     Color.colorToHSV(avg,hsv);
     hsv[1]=Math.max(hsv[1],0.9f);hsv[2]=1f;
     col=Color.HSVToColor(hsv);
    }
   }catch(Exception ignored){}
  }
  if(accentCache.size()>200)accentCache.clear();
  accentCache.put(e.pkg,col);return col;
 }
 // Bloom draws outside the view bounds, so a plain invalidate() (dirty
 // rect = view bounds) would leave the outer glow stale/trails behind.
 void invalidateBloom(View v){
  int m=dp(64); // wide halo pad 48dp (x1.30 scale) + margin
  v.invalidate(-m,-m,v.getWidth()+m,v.getHeight()+m);
  // Bloom is drawn OUTSIDE the view bounds (in the parent's canvas);
  // invalidating only the view can leave the outer glow smeared on
  // the parent when focus moves (Terry 2026-12-28, boot dialog rows
  // below the focused one stayed a solid block). Dirty the expanded
  // rect in parent coordinates too, for previous AND current row.
  android.view.ViewParent par=v.getParent();
  if(par instanceof View){
   View pv=(View)par;
   pv.invalidate(v.getLeft()-m,v.getTop()-m,v.getRight()+m,v.getBottom()+m);
  }
 }
 long auroraLastFrame;
 void startAurora(){
  // Light motion (Terry 2026-12-28 18:40): ONE ValueAnimator drives
  // the wide-halo breathing pulse (2.4s sine: alpha + grow on the
  // cached bitmap, no regen) and the aurora border rotation (one
  // turn / 6s). The update listener throttles to ~25fps (40ms) and
  // invalidates ONLY the selected tray card and/or the focused
  // menu/settings button - never neighbours, never the whole tray
  // (that per-frame neighbour invalidation is what made the mist
  // lag). Hardware-accelerated canvas draws the cached bitmap +
  // one gradient stroke, so each frame is cheap on a weak TV.
  if(auroraBg==null)auroraBg=new AuroraDrawable();
  if(auroraAnim!=null&&auroraAnim.isRunning())return;
  if(auroraAnim==null){
   auroraAnim=android.animation.ValueAnimator.ofFloat(0f,1f);
   auroraAnim.setDuration(2400);
   auroraAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
   auroraAnim.setInterpolator(new android.view.animation.LinearInterpolator());
   auroraAnim.addUpdateListener(a->{
    long now=android.os.SystemClock.uptimeMillis();
    if(now-auroraLastFrame<40)return; // ~25fps cap
    auroraLastFrame=now;
    float t=(Float)a.getAnimatedValue();
    float pulse=0.5f-0.5f*(float)Math.cos(t*2*Math.PI); // 0..1..0
    float ang=-30f+360f*((now%6000)/6000f);
    if(auroraBg!=null){auroraBg.haloAlpha=0.72f+0.28f*pulse;
     auroraBg.haloGrow=pulse;auroraBg.angle=ang;}
    if(formAurora!=null)formAurora.angle=ang;
    if(rowOpen&&!menuOpen&&rowStrip!=null&&sel>=0&&sel<rowStrip.getChildCount())
     invalidateBloom(rowStrip.getChildAt(sel));
    if(formFocus!=null)invalidateBloom(formFocus);
    if(!rowOpen&&formFocus==null)stopAurora();
   });
  }
  auroraLastFrame=0;
  auroraAnim.start();
 }
 void stopAurora(){
  if(auroraAnim!=null)auroraAnim.cancel();
  // Rest state: full alpha, no grow, so a static repaint (tray
  // reopening before the animator's first frame) looks right.
  if(auroraBg!=null){auroraBg.haloAlpha=1f;auroraBg.haloGrow=0f;}
 }
 // Draft v2.8 (Terry 2026-12-28): aurora halo on the focused settings
 // button, same drawable/animator as the tray card. Foreground layer so
 // it wraps over the button fill; accent matches the button text colour.
 // Animator stops on pause / leaving settings (form() and play() call
 // stopAurora), and only the one focused button is invalidated.
 void auroraOn(View v,int accent){
  if(formAurora==null){formAurora=new AuroraDrawable();formAurora.bloomDp=0;}
  if(formFocus!=null&&formFocus!=v){formFocus.setForeground(null);formFocus.setTranslationZ(0);invalidateBloom(formFocus);}
  formAurora.accent=accent;formFocus=v;v.setForeground(formAurora);
  v.setTranslationZ(dp(2));
  invalidateBloom(v);
  startAurora();
 }
 void auroraOff(View v){
  if(formFocus==v){formFocus=null;v.setForeground(null);v.setTranslationZ(0);
   v.invalidate();invalidateBloom(v);}
 }
 void auroraRing(View v,int fill,int accent){
  v.setFocusable(true);
  v.setOnFocusChangeListener((x,has)->{
   x.setBackground(box(fill));
   if(has)auroraOn(x,accent);else auroraOff(x);
  });
 }
 // Settings column buttons get a clear vertical gap (Terry 2026-12-28:
 // they were stuck together as one block).
 LinearLayout.LayoutParams btnLp(int h){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(h));
  lp.topMargin=dp(10);return lp;
 }
 // Draft after v2.2 (Terry 2026-12-27): tray scroll that (a) never lets a
 // focus change yank the scroll position - centerSel() owns it, so the
 // selected card can sit dead centre - and (b) fades both ends of the card
 // row out (DST_OUT gradients) instead of hard-clipping at the screen edge.
 final class TrayScroll extends HorizontalScrollView{
  TrayScroll(){super(Main.this);}
  public boolean requestChildRectangleOnScreen(View child,Rect rect,boolean immediate){
   return true; // centring is centerSel()'s job; focus must not scroll
  }
  protected void dispatchDraw(Canvas c){
   int x=getScrollX(),w=getWidth(),hgt=getHeight();
   if(w<=0||hgt<=0){super.dispatchDraw(c);return;}
   // Layer taller than the scroll view so the lifted, scaled-up selected
   // card (clipChildren=false) is not cut off by the fade layer.
   // Draft after v2.8: taller still for the neon bloom (~29dp on screen
   // past the card, which is itself lifted/scaled above the strip).
   int save=c.saveLayer(new RectF(x,-dp(96),x+w,hgt+dp(96)),null);
   super.dispatchDraw(c);
   // Draft after v2.3 (Terry 2026-12-27): wider, steeper fade so the row
   // ends dissolve fully into the background. Capped at 22% of the width
   // per side so the centred selected card is never touched.
   float fade=Math.min(dp(140),w*0.22f);
   Paint p=new Paint();
   p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
   int[] cols={0xff000000,0xd9000000,0x80000000,0x00000000};
   float[] stops={0f,0.35f,0.7f,1f};
   p.setShader(new LinearGradient(x,0,x+fade,0,cols,stops,Shader.TileMode.CLAMP));
   c.drawRect(x,-dp(96),x+fade,hgt+dp(96),p);
   int[] colsR={0x00000000,0x80000000,0xd9000000,0xff000000};
   float[] stopsR={0f,0.3f,0.65f,1f};
   p.setShader(new LinearGradient(x+w-fade,0,x+w,0,colsR,stopsR,Shader.TileMode.CLAMP));
   c.drawRect(x+w-fade,-dp(96),x+w,hgt+dp(96),p);
   c.restoreToCount(save);
  }
 }
 java.util.List<String> pinList(){
  java.util.List<String> out=new ArrayList<>();
  String raw=getPreferences(0).getString("tv_pins","");
  if(raw!=null)for(String x:raw.split(","))if(!x.trim().isEmpty()&&!out.contains(x.trim()))out.add(x.trim());
  return out;
 }
 void savePins(java.util.List<String> pins){
  getPreferences(0).edit().putString("tv_pins",String.join(",",pins)).apply();
 }
 java.util.List<String> hiddenList(){
  java.util.List<String> out=new ArrayList<>();
  String raw=getPreferences(0).getString("tv_hidden","");
  if(raw!=null)for(String x:raw.split(","))if(!x.trim().isEmpty()&&!out.contains(x.trim()))out.add(x.trim());
  return out;
 }
 void saveHidden(java.util.List<String> hidden){
  getPreferences(0).edit().putString("tv_hidden",String.join(",",hidden)).apply();
 }
 // Display list: visible apps (+ tray-end hidden card), or hidden apps only.
 java.util.List<AppEntry> displayList(java.util.List<AppEntry> all){
  java.util.List<String> hidden=hiddenList();
  java.util.List<AppEntry> out=new ArrayList<>();
  int hiddenCount=0;
  for(AppEntry e:all){
   e.hidden=hidden.contains(e.pkg);
   if(e.hidden)hiddenCount++;
   if(showingHidden==e.hidden)out.add(e);
  }
  if(hiddenCount>0){
   AppEntry card=new AppEntry();card.special=true;card.pkg="";card.hiddenCount=hiddenCount;
   card.label=showingHidden?tr("Back to apps","Quay lại ứng dụng")
    :tr("Hidden apps (","App \u0111\u00e3 \u1ea9n (")+hiddenCount+")";
   out.add(card);
  }
  return out;
 }
 void refreshRow(String keepPkg){refreshRow(keepPkg,false);}
 // keepPos: after hide/uninstall the selected app is gone, so land on the
 // card that took its place (same logical index, clamped) instead of
 // jumping back to the first app.
 void refreshRow(String keepPkg,boolean keepPos){
  int keepLogical=keepPos&&loopN>0?((sel%loopN)+loopN)%loopN:-1;
  java.util.List<AppEntry> all=loadApps();
  showApps(displayList(all),keepPkg,keepLogical);
  if(rowTitle!=null)rowTitle.setText(showingHidden
   ?tr("Hidden apps","\u1ee8ng d\u1ee5ng \u0111\u00e3 \u1ea9n"):tr("Apps","\u1ee8ng d\u1ee5ng"));
  pokeRow();
 }
 void toggleHide(){
  if(sel<0||sel>=apps.size())return;
  AppEntry e=apps.get(sel);if(e.special)return;
  java.util.List<String> hidden=hiddenList();
  boolean now;
  if(hidden.contains(e.pkg)){hidden.remove(e.pkg);now=false;}
  else{hidden.add(e.pkg);now=true;}
  saveHidden(hidden);
  if(hidden.isEmpty())showingHidden=false;
  Toast.makeText(this,tr(now?"Hidden ":"Shown again ",now?"\u0110\u00e3 \u1ea9n ":"\u0110\u00e3 hi\u1ec7n l\u1ea1i ")+e.label,Toast.LENGTH_SHORT).show();
  refreshRow(null,true);
 }
 void togglePin(){
  if(sel<0||sel>=apps.size())return;
  AppEntry e=apps.get(sel);if(e.special)return;
  java.util.List<String> pins=pinList();
  boolean now;
  if(pins.contains(e.pkg)){pins.remove(e.pkg);now=false;}
  else{pins.add(e.pkg);now=true;}
  savePins(pins);
  Toast.makeText(this,tr(now?"Pinned ":"Unpinned ",now?"\u0110\u00e3 ghim ":"B\u1ecf ghim ")+e.label,Toast.LENGTH_SHORT).show();
  refreshRow(e.pkg);
 }
 void sortApps(java.util.List<AppEntry> list){
  java.util.List<String> pins=pinList();
  for(AppEntry e:list)e.pinned=pins.contains(e.pkg);
  String last=getPreferences(0).getString("tv_last","");
  list.sort((a,b)->{
   if(a.pinned!=b.pinned)return a.pinned?-1:1;
   if(a.pinned)return pins.indexOf(a.pkg)-pins.indexOf(b.pkg);
   // Unpinned input shortcuts sit right after the pins, like the stock
   // launcher's Inputs row; pinning/hiding them works like any app.
   if(a.input!=b.input)return a.input?-1:1;
   if(a.input)return a.label.compareToIgnoreCase(b.label);
   boolean la=a.pkg.equals(last),lb=b.pkg.equals(last);
   if(la!=lb)return la?-1:1;
   int ca=getPreferences(0).getInt("tv_count_"+a.pkg,0),cb=getPreferences(0).getInt("tv_count_"+b.pkg,0);
   if(ca!=cb)return cb-ca;
   return a.label.compareToIgnoreCase(b.label);
  });
 }
 void advance(int dir){
  java.util.concurrent.BlockingQueue<Integer> q=moveQueue;
  if(q!=null&&moveGen==generation&&screen!=null&&(screen.current!=null||movie!=null)){
   if(q.offer(dir)){Thread run=worker;if(run!=null)java.util.concurrent.locks.LockSupport.unpark(run);}
  }
 }
 void ring(View v,int fill){
  // Draft after v2.8 (Terry 2026-12-28): neon bloom + aurora on every
  // focused menu/settings control, not just the tray card.
  v.setFocusable(true);
  v.setOnFocusChangeListener((x,has)->{
   x.setBackground(box(has&&fill==0?0xff16241a:fill));
   if(has)auroraOn(x,LIME);else auroraOff(x);
  });
 }
 // Dialogs (boot/launcher/app radio lists): dark themed like Settings
 // (Terry 2026-12-28: the stock light dialog + rows that only turned
 // dark AFTER losing focus smeared into a solid dark-blue block under
 // the focused row). Window/box/scroll all dark, rows dark from the
 // start (radioRow), padding room + no clipping so bloom is not cut.
 android.app.AlertDialog.Builder darkDialog(){
  return new android.app.AlertDialog.Builder(this,
   android.R.style.Theme_Material_Dialog_Alert);
 }
 // Draft after v2.9 (Terry 2026-12-28 photo, play-mode radio): bloom
 // was cut into a hard SQUARE left edge inside the menu. clipChildren=
 // false on the immediate containers is not enough - the ScrollView
 // viewport / dialog content panel still clips at its own bounds, and
 // the row sat only 22dp from that edge while the mist spreads ~34dp.
 // Fix both ways: (1) unclip the WHOLE ancestor chain up to the decor,
 // (2) give every focusable row/button >=38dp clear room inside its
 // scroll/dialog container so the falloff finishes before any edge
 // that might still clip (settings column, radio dialogs, app menu).
 void unclipChain(View v){
  while(v!=null){
   if(v instanceof android.view.ViewGroup){
    ((android.view.ViewGroup)v).setClipChildren(false);
    ((android.view.ViewGroup)v).setClipToPadding(false);
   }
   android.view.ViewParent par=v.getParent();
   v=par instanceof View?(View)par:null;
  }
 }
 void bloomDialog(android.app.AlertDialog dlg,android.view.ViewGroup scroll,android.view.ViewGroup box){
  unclipChain(scroll);unclipChain(box);
  scroll.setBackgroundColor(0xff0a0f0c);
  box.setBackgroundColor(0xff0a0f0c);
  try{
   GradientDrawable bg=box(0xff0a0f0c);bg.setStroke(dp(1),0xff2a3a2e);
   dlg.getWindow().setBackgroundDrawable(bg);
   unclipChain(dlg.getWindow().getDecorView());
   unclipChain(scroll); // again now attached: content panel parents too
   TextView title=dlg.findViewById(android.R.id.title);
   if(title!=null)title.setTextColor(Color.WHITE);
   Button neg=dlg.getButton(android.app.AlertDialog.BUTTON_NEGATIVE);
   if(neg!=null)neg.setTextColor(CYAN);
  }catch(Exception ignored){}
  // Dismissing with a row still focused must not leave formFocus
  // pointing at a detached view (animator invalidating a dead row,
  // stale foreground on reopen).
  dlg.setOnDismissListener(d->{
   if(formFocus==null)return;
   View v=formFocus;
   while(v!=null){
    if(v==scroll||v==box){auroraOff(formFocus);break;}
    android.view.ViewParent par=v.getParent();
    v=par instanceof View?(View)par:null;
   }
  });
 }
 // Fixed dialog header: title left, Close pinned top-right inside the
 // custom view (Terry 2026-12-28: the stock bottom-right "Đóng" button
 // overlapped the last rows of the long Kids list and was awkward to
 // reach). Long dialogs (Kids, Guide) use this instead of the AlertDialog
 // title + negative button; Back still closes (cancelable).
 Button dialogHeader(LinearLayout box,String title,
   final android.app.AlertDialog[] dlg){
  LinearLayout header=new LinearLayout(this);header.setOrientation(0);
  header.setGravity(Gravity.CENTER_VERTICAL);
  header.setClipChildren(true);header.setClipToPadding(true);
  // Header stays above scrolling content (Terry photos
  // 2026-12-30: Kids title overlapped, then Close covered by
  // rows): opaque background + high Z (above the focused-row
  // aurora at Z=2) so rows/halos scrolling under it never
  // paint over the title or Close; title single-line
  // ellipsized so it cannot run under the Close button.
  // Bottom padding (not margin) keeps the opaque band closed
  // right up to the scroll viewport - no transparent gap for
  // a row halo to show through.
  header.setBackgroundColor(0xff0b100d);
  header.setPadding(0,0,0,dp(8));
  header.setElevation(dp(24));
  header.setTranslationZ(dp(24));
  TextView t=heading(title,20);
  t.setSingleLine(true);
  t.setEllipsize(android.text.TextUtils.TruncateAt.END);
  header.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  Button close=action(tr("✕ Close","✕ Đóng"),CYAN);
  close.setId(View.generateViewId());
  auroraRing(close,PANEL,CYAN);close.setBackground(box(PANEL));
  close.setOnClickListener(x->{if(dlg[0]!=null)dlg[0].dismiss();});
  close.setElevation(dp(24));
  close.setTranslationZ(dp(24));
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(dp(132),dp(52));
  clp.leftMargin=dp(16);header.addView(close,clp);
  box.addView(header,new LinearLayout.LayoutParams(-1,-2));
  return close;
 }
 // Re-pin a dialogHeader dialog AFTER bloomDialog: bloom
 // unclips the whole ancestor chain for the aurora halo, which
 // let scrolling rows/halos paint over the fixed header and
 // cover Close (Terry photo 2026-12-30). Clip the scroll
 // viewport, its content and the outer box again, and raise
 // header+Close above every row. No bringToFront: the header
 // is a LinearLayout child, reordering would move it in the
 // layout; elevation/translationZ alone sets the draw order.
 void pinDialogHeader(Button close,android.view.ViewGroup... clips){
  for(android.view.ViewGroup g:clips){
   if(g==null)continue;
   g.setClipChildren(true);g.setClipToPadding(true);
  }
  View header=(View)close.getParent();
  if(header!=null){
   header.setElevation(dp(24));
   header.setTranslationZ(dp(24));
   if(header instanceof android.view.ViewGroup){
    ((android.view.ViewGroup)header).setClipChildren(true);
    ((android.view.ViewGroup)header).setClipToPadding(true);
   }
   header.invalidate();
  }
  close.setElevation(dp(24));
  close.setTranslationZ(dp(24));
  close.invalidate();
 }
 // One radio row in a dialog list: consistent height + gap so rows
 // read as separate dark pills on the dark dialog, never one block.
 void addRadioRow(LinearLayout box,RadioButton r){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
  lp.topMargin=dp(6);box.addView(r,lp);
 }
 void addTvUi(FrameLayout frame){
  rowOpen=false;
  // Neon bloom spreads above the tray band into the photo - no parent
  // in the chain may clip it (rowBox/rowScroll/rowStrip already don't).
  frame.setClipChildren(false);frame.setClipToPadding(false);
  addClock(frame);
  rowBox=new LinearLayout(this);rowBox.setOrientation(1);
  // Draft v2.0: GWatch Digital-style black gradient band, straight on TV:
  // transparent at the top fading to solid black at the bottom edge.
  // No rounded sheet corners, no cyan top border.
  // v2.6 (Terry 2026-12-28): softer boundary - max 80% black at the
  // bottom fading smoothly to 0% (transparent) at the top; more stops
  // keep the transition gradual instead of a visible edge.
  // Draft after v2.7 (Terry 2026-12-28): a bit darker (max 88% black)
  // and a softer, wider fade - 14 ease-curve stops starting near-zero
  // for longer at the top, over a taller band (below), so no visible
  // boundary line against the photo. Caption fade unchanged.
  GradientDrawable band=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{0x00000000,0x08000000,0x12000000,0x1f000000,0x2e000000,0x42000000,0x59000000,0x73000000,0x8f000000,0xab000000,0xc4000000,0xd9000000,0xe0000000,0xe0000000});
  rowBox.setBackground(band);rowBox.setVisibility(View.GONE);rowBox.setFocusable(false);
  rowBox.setGravity(Gravity.BOTTOM);
  // Terry 2026-12-30: no tray header labels ("Apps" left, OK/Back hint
  // right) - cards only. rowTitle/rowHint stay null; setters null-check.
  rowBox.setClipChildren(false);rowBox.setClipToPadding(false);
  rowScroll=new TrayScroll();rowScroll.setHorizontalScrollBarEnabled(false);
  rowScroll.setClipChildren(false);rowScroll.setClipToPadding(false);
  rowScroll.setFocusable(false);
  rowStrip=new LinearLayout(this);rowStrip.setOrientation(0);
  // Draft after v2.2: end padding = half the screen minus half a card, so
  // even the first/last card can scroll to the exact centre (centerSel
  // re-checks against the real scroll width once laid out).
  int endPad=Math.max(dp(24),(getResources().getDisplayMetrics().widthPixels-dp(88))/2);
  rowStrip.setPadding(endPad,dp(18),endPad,dp(20));rowStrip.setGravity(Gravity.CENTER_VERTICAL);
  rowStrip.setClipChildren(false);rowStrip.setClipToPadding(false);
  rowScroll.addView(rowStrip);rowBox.addView(rowScroll,new LinearLayout.LayoutParams(-1,-2));
  // Taller than the content so the gradient fades into the photo above.
  // Draft after v2.7: 196 -> 216dp widens the fade zone; content stays
  // bottom-anchored so card position/size are unchanged.
  FrameLayout.LayoutParams rp=new FrameLayout.LayoutParams(-1,dp(216),Gravity.BOTTOM);
  frame.addView(rowBox,rp);
 }
 void addClock(FrameLayout frame){
  // Shared ClockCluster, right-aligned top-right (overscan margin):
  // weekday/date + weather (code-drawn icon) as two same-size lines on
  // the left, big time on their right, heights equal. No background pill.
  clock=new ClockCluster(this);
  if(rowOpen){clock.setAlpha(0f);clock.setVisibility(View.INVISIBLE);}
  FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
  cp.topMargin=dp(32);cp.rightMargin=dp(32);frame.addView(clock,cp);
  h.removeCallbacks(clockTick);updateClock();h.postDelayed(clockTick,20000);
  fetchWeather();
 }
 void updateClock(){
  if(clock!=null)clock.update(vi,weatherText,weatherCode);
 }
 String httpGet(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(8000);c.setReadTimeout(8000);
  c.setRequestProperty("User-Agent","GFrameTVMemories/3.35");
  try{
   if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
   ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   InputStream in=c.getInputStream();while((n=in.read(buf))>0)out.write(buf,0,n);
   return out.toString("UTF-8");
  }finally{c.disconnect();}
 }
 void fetchWeather(){
  if(System.currentTimeMillis()-weatherAt<30*60*1000L&&!weatherText.isEmpty())return;
  if(weatherBusy)return;weatherBusy=true;
  weatherThread=new Thread(()->{
   try{
    android.content.SharedPreferences p=getPreferences(0);
    // Manual city (Terry 2026-12-28): IP geolocation put the TV in
    // HCMC while it is in Bien Hoa - a chosen city always wins and
    // is never overwritten by the daily IP refresh.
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
    org.json.JSONObject w=new org.json.JSONObject(httpGet(
     "https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon
     +"&current=temperature_2m,weather_code,precipitation"));
    org.json.JSONObject cur=w.getJSONObject("current");
    double temp=cur.getDouble("temperature_2m");int code=cur.getInt("weather_code");
    double precip=cur.optDouble("precipitation",0);
    // Rain code with only trace precipitation is overcast, not rain.
    if(code>=51&&code<=67&&precip<=0.1)code=3;
    if(code>=80&&code<=82&&precip<=0.1)code=3;
    String cond;
    if(code==0)cond=tr("Clear","Tr\u1eddi quang");
    else if(code<=2)cond=tr("Partly cloudy","\u00cdt m\u00e2y");
    else if(code==3)cond=tr("Overcast","Nhi\u1ec1u m\u00e2y");
    else if(code==45||code==48)cond=tr("Fog","S\u01b0\u01a1ng m\u00f9");
    else if(code>=51&&code<=57)cond=tr("Drizzle","M\u01b0a ph\u00f9n");
    else if(code>=61&&code<=67)cond=tr("Rain","M\u01b0a");
    else if(code>=71&&code<=77)cond=tr("Snow","Tuy\u1ebft");
    else if(code>=80&&code<=82)cond=tr("Showers","M\u01b0a r\u00e0o");
    else if(code>=95)cond=tr("Thunderstorm","D\u00f4ng");
    else cond="";
    String text=Math.round(temp)+"\u00b0C"+(cond.isEmpty()?"":" \u00b7 "+cond)
     +(city.isEmpty()?"":" \u00b7 "+city);
    weatherText=text;weatherCode=code;weatherAt=System.currentTimeMillis();
    h.post(()->updateClock());
   }catch(Exception ignored){/* weather hidden silently, clock/date remain */}
   finally{weatherBusy=false;weatherThread=null;}
  });weatherThread.start();
 }
 // Terry 2026-12-30: while the app tray is open, hide the top-right
 // clock/weather cluster too (photo only behind the cards). Fades in
 // step with the tray slide, like the caption; restored on close.
 void fadeClock(boolean hidden,long ms){
  if(clock==null)return;
  clock.animate().cancel();
  if(hidden){
   if(clock.getVisibility()==View.VISIBLE)
    clock.animate().alpha(0f).setDuration(ms)
     .withEndAction(()->{if(rowOpen)clock.setVisibility(View.INVISIBLE);}).start();
  }else{
   clock.setVisibility(View.VISIBLE);
   clock.animate().alpha(1f).setDuration(ms).start();
  }
 }
 void openRow(){
  if(rowOpen||rowBox==null)return;
  rowOpen=true;showingHidden=false;closeAppMenu();fadeCaption(true,240);fadeClock(true,240);advance(1);
  rowBox.setVisibility(View.VISIBLE);
  rowBox.post(()->{rowBox.setTranslationY(dp(48));rowBox.setAlpha(0f);
   rowBox.animate().translationY(0).alpha(1f).setDuration(240).start();});
  // First press must select immediately (Terry 2026-12-28): show the
  // cached list synchronously with sel+aurora, refresh in background.
  if(trayCache!=null&&!trayCache.isEmpty())showApps(trayCache);
  else{
   rowStrip.removeAllViews();
   TextView wait=label(tr("Loading apps\u2026","\u0110ang t\u1ea3i \u1ee9ng d\u1ee5ng\u2026"),12,Color.WHITE);
   rowStrip.addView(wait);
  }
  pokeRow();
  final int id=generation;
  trayThread=new Thread(()->{
   java.util.List<AppEntry> found=loadApps();
   h.post(()->{if(id==generation&&rowOpen){
    java.util.List<AppEntry> disp=displayList(found);
    boolean same=trayCache!=null&&trayCache.size()==disp.size();
    if(same)for(int i=0;i<disp.size();i++)
     if(!disp.get(i).pkg.equals(trayCache.get(i).pkg)){same=false;break;}
    trayCache=disp;
    if(!same)showApps(disp);
    else if(sel<rowStrip.getChildCount()){paintRow();
     rowStrip.getChildAt(sel).requestFocus();}
    if(rowTitle!=null)rowTitle.setText(tr("Apps","\u1ee8ng d\u1ee5ng"));}});
  });trayThread.start();
 }
 void pokeRow(){h.removeCallbacks(rowHide);h.postDelayed(rowHide,15000);}
 // Draft after v2.6 (Terry 2026-12-28): the 80%-black tray band makes
 // the photo date/location caption show through and clash with the app
 // cards. Fade the caption out while the tray (or its long-press menu)
 // is up, back in when it closes/auto-hides, in step with the tray
 // slide (240ms open / 200ms close). Photo changes under an open tray
 // keep the caption hidden because the fade state lives on the Motion
 // view, not on the photo.
 void fadeCaption(boolean hidden,long ms){
  if(screen!=null)screen.setCaptionHidden(hidden,ms);
  if(videoLabels!=null)videoLabels.setCaptionHidden(hidden,ms);
 }
 void closeRow(){
  stopAurora();
  h.removeCallbacks(okLong);okDownAt=0;
  boolean was=rowOpen;rowOpen=false;showingHidden=false;closeAppMenu();h.removeCallbacks(rowHide);
  if(was){fadeCaption(false,200);fadeClock(false,200);}
  if(rowBox!=null&&was&&rowBox.getVisibility()==View.VISIBLE){
   rowBox.animate().translationY(dp(48)).alpha(0f).setDuration(200)
    .withEndAction(()->{if(!rowOpen){rowBox.setVisibility(View.GONE);rowBox.setTranslationY(0);rowBox.setAlpha(1f);
     // Tray closed: drop the ~75-90 card views so they do not sit in
     // memory behind the slideshow / another app. Rebuilt on next open.
     if(rowStrip!=null)rowStrip.removeAllViews();}}).start();
  }else if(rowBox!=null&&rowBox.getVisibility()!=View.VISIBLE){
   rowBox.setVisibility(View.GONE);
   if(!rowOpen&&rowStrip!=null)rowStrip.removeAllViews();}
  if(playing&&playFrame!=null)playFrame.post(()->playFrame.requestFocus());
 }
 java.util.List<AppEntry> loadApps(){
  android.content.pm.PackageManager pm=getPackageManager();
  Map<String,AppEntry> map=new LinkedHashMap<>();
  String[] cats={android.content.Intent.CATEGORY_LEANBACK_LAUNCHER,android.content.Intent.CATEGORY_LAUNCHER};
  for(String cat:cats){
   android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(cat);
   for(android.content.pm.ResolveInfo ri:pm.queryIntentActivities(i,0)){
    String pkg=ri.activityInfo.packageName;
    if(pkg.equals(getPackageName())||map.containsKey(pkg))continue;
    if(!ri.activityInfo.enabled||!ri.activityInfo.applicationInfo.enabled)continue;
    AppEntry e=new AppEntry();e.pkg=pkg;
    e.label=String.valueOf(ri.loadLabel(pm));
    e.comp=new android.content.ComponentName(pkg,ri.activityInfo.name);
    if(artCache.containsKey(pkg)){e.art=artCache.get(pkg);e.banner=bannerPkgs.contains(pkg);}
    else{
     try{e.art=ri.activityInfo.loadBanner(pm);}catch(Exception ignored){}
     if(e.art==null)try{e.art=ri.activityInfo.applicationInfo.loadBanner(pm);}catch(Exception ignored){}
     e.banner=e.art!=null;
     if(e.art==null)try{e.art=ri.loadIcon(pm);}catch(Exception ignored){}
     if(artCache.size()>=256){artCache.clear();bannerPkgs.clear();}
     artCache.put(pkg,e.art);if(e.banner)bannerPkgs.add(pkg);
    }
    map.put(pkg,e);
   }
  }
  java.util.List<AppEntry> list=new ArrayList<>(map.values());
  // Draft after v2.4: real TV inputs (HDMI/AV/TV...) as tray shortcuts.
  // Listed only here, i.e. when the tray opens/refreshes - never polled.
  list.addAll(loadInputs());
  java.util.Set<String> keys=new HashSet<>(map.keySet());
  for(AppEntry e:list)keys.add(e.pkg);
  // Draft after v2.5: per-port pins/hidden ("input:<id>") migrate to the
  // single external-input card key so pinning/hiding a port before still
  // applies to the merged card.
  java.util.List<String> pins=migrateInputKeys(pinList());
  if(pins.retainAll(keys))savePins(pins); // drop uninstalled pins
  java.util.List<String> hidden=migrateInputKeys(hiddenList());
  if(hidden.retainAll(keys))saveHidden(hidden); // drop uninstalled hidden
  sortApps(list);
  return list;
 }
 // Draft after v2.5 (Terry 2026-12-28): the tray showed one blue card
 // per port (HDMI1-4, a custom-labelled port, ...) and OK did not switch.
 // Terry asked for ONE external-input card that auto-detects which port
 // is connected. Physical inputs only (tuner/HDMI/AV/...), never app
 // inputs. No TvInputManager or no inputs -> no card, tray unchanged.
 java.util.List<String> migrateInputKeys(java.util.List<String> in){
  java.util.List<String> out=new ArrayList<>();
  for(String k:in){
   String v=k.startsWith("input:")?"input:external":k;
   if(!out.contains(v))out.add(v);
  }
  return out;
 }
 // A label mangled by the TV firmware ("TV ph?ng kh?ch") must never be
 // shown: '?' or replacement/control chars mean the bytes were already
 // lost on the TV side, so fall back to a clean type name (+ port number
 // parsed from the label/id when present, e.g. HDMI3).
 boolean cleanLabel(String n){
  if(n==null||n.trim().isEmpty())return false;
  for(int i=0;i<n.length();i++){
   char c=n.charAt(i);
   if(c=='?'||c=='\ufffd'||c<0x20)return false;
  }
  return true;
 }
 String inputTypeName(int t,String id,String raw){
  String base=t==android.media.tv.TvInputInfo.TYPE_TUNER?tr("TV","TV / Anten")
   :t==android.media.tv.TvInputInfo.TYPE_HDMI?"HDMI"
   :t==android.media.tv.TvInputInfo.TYPE_COMPOSITE
     ||t==android.media.tv.TvInputInfo.TYPE_COMPONENT
     ||t==android.media.tv.TvInputInfo.TYPE_SVIDEO
     ||t==android.media.tv.TvInputInfo.TYPE_SCART?"AV"
   :t==android.media.tv.TvInputInfo.TYPE_DISPLAY_PORT?"DisplayPort"
   :t==android.media.tv.TvInputInfo.TYPE_VGA?"VGA"
   :t==android.media.tv.TvInputInfo.TYPE_DVI?"DVI"
   :tr("Input","Đầu vào");
  if(t==android.media.tv.TvInputInfo.TYPE_HDMI){
   String src=((raw==null?"":raw)+" "+(id==null?"":id)).toLowerCase();
   java.util.regex.Matcher m=java.util.regex.Pattern
    .compile("hdmi\\s*([1-9])").matcher(src);
   if(m.find())return "HDMI"+m.group(1);
  }
  return base;
 }
 java.util.List<AppEntry> loadInputs(){
  java.util.List<AppEntry> out=new ArrayList<>();
  try{
   android.media.tv.TvInputManager tm=
    (android.media.tv.TvInputManager)getSystemService(
     android.content.Context.TV_INPUT_SERVICE);
   if(tm==null)return out;
   java.util.List<android.media.tv.TvInputInfo> infos=tm.getTvInputList();
   if(infos==null)return out;
   java.util.List<AppEntry> ports=new ArrayList<>();
   java.util.Set<String> seen=new HashSet<>();
   for(android.media.tv.TvInputInfo info:infos){
    int t=info.getType();
    if(t!=android.media.tv.TvInputInfo.TYPE_TUNER
     &&t!=android.media.tv.TvInputInfo.TYPE_HDMI
     &&t!=android.media.tv.TvInputInfo.TYPE_COMPOSITE
     &&t!=android.media.tv.TvInputInfo.TYPE_COMPONENT
     &&t!=android.media.tv.TvInputInfo.TYPE_SVIDEO
     &&t!=android.media.tv.TvInputInfo.TYPE_SCART
     &&t!=android.media.tv.TvInputInfo.TYPE_DISPLAY_PORT
     &&t!=android.media.tv.TvInputInfo.TYPE_VGA
     &&t!=android.media.tv.TvInputInfo.TYPE_DVI)continue;
    String id=info.getId();
    if(id==null||!seen.add(id))continue;
    AppEntry e=new AppEntry();
    e.input=true;e.inputId=id;e.inputType=t;e.pkg="input:"+id;
    try{e.servicePkg=info.getServiceInfo().packageName;}
    catch(Exception ignored){}
    // Connected state is the auto-detection signal (INPUT_STATE_CONNECTED
    // or ..._STANDBY = something is plugged in / CEC standby).
    try{
     int st=tm.getInputState(id);e.inputState=st;
     e.connected=st==android.media.tv.TvInputManager.INPUT_STATE_CONNECTED
      ||st==android.media.tv.TvInputManager.INPUT_STATE_CONNECTED_STANDBY;
    }catch(Exception ignored){}
    CharSequence custom=null,label=null;
    try{custom=info.loadCustomLabel(this);}catch(Exception ignored){}
    try{label=info.loadLabel(this);}catch(Exception ignored){}
    String c=custom==null?null:String.valueOf(custom);
    String l=label==null?null:String.valueOf(label);
    e.label=cleanLabel(c)?c.trim()
     :cleanLabel(l)?l.trim()
     :inputTypeName(t,id,(c==null?"":c)+" "+(l==null?"":l));
    // Connected device name (CEC/custom label) for the card sublabel,
    // only when clean and not itself a port name like "HDMI2".
    for(String cand:new String[]{c,l}){
     if(!cleanLabel(cand))continue;
     String v=cand.trim();
     if(v.matches("(?i)^(hdmi|av|tv|input|displayport|vga|dvi|scart)"
      +"\\s*\\d*$"))continue;
     e.deviceName=v;break;
    }
    if(t==android.media.tv.TvInputInfo.TYPE_HDMI){
     // Port name for the long-press manual chooser/boot list only -
     // trust the input id over the label there (Hdmi2InputService, or
     // HW6=HDMI2, HW5=HDMI1 on Xiaomi/DroidLogic). The tray card itself
     // never shows a port number: the external source auto-scans.
     java.util.regex.Matcher hm=java.util.regex.Pattern
      .compile("(?i)hdmi(\\d+)input").matcher(id);
     int n=0;
     if(hm.find())n=Integer.parseInt(hm.group(1));
     else{java.util.regex.Matcher wm=java.util.regex.Pattern
      .compile("HW(\\d+)").matcher(id);
      if(wm.find()){int hw=Integer.parseInt(wm.group(1));if(hw>=5)n=hw-4;}}
     if(n>0)e.label="HDMI"+n;
    }
    ports.add(e);
   }
   if(ports.isEmpty())return out;
   ports.sort((a,b)->a.label.compareToIgnoreCase(b.label));
   // Auto-detect the port OK switches to: connected HDMI first (the
   // last-used one wins among connected), then any connected port, then
   // the last port the user switched to, then the first HDMI, then any.
   String last=getPreferences(0).getString("tv_input_last","");
   AppEntry pick=null;
   int conn=android.media.tv.TvInputManager.INPUT_STATE_CONNECTED;
   for(AppEntry e:ports)if(e.inputState==conn
    &&e.inputType==android.media.tv.TvInputInfo.TYPE_HDMI
    &&e.inputId.equals(last))pick=e;
   if(pick==null)for(AppEntry e:ports)if(e.inputState==conn
    &&e.inputType==android.media.tv.TvInputInfo.TYPE_HDMI){pick=e;break;}
   if(pick==null)for(AppEntry e:ports)if(e.connected
    &&e.inputType==android.media.tv.TvInputInfo.TYPE_HDMI
    &&e.inputId.equals(last))pick=e;
   if(pick==null)for(AppEntry e:ports)if(e.connected
    &&e.inputType==android.media.tv.TvInputInfo.TYPE_HDMI){pick=e;break;}
   if(pick==null)for(AppEntry e:ports)if(e.connected){pick=e;break;}
   if(pick==null)for(AppEntry e:ports)if(e.inputId.equals(last))pick=e;
   if(pick==null)for(AppEntry e:ports)
    if(e.inputType==android.media.tv.TvInputInfo.TYPE_HDMI){pick=e;break;}
   if(pick==null)pick=ports.get(0);
   AppEntry card=new AppEntry();
   card.input=true;card.pkg="input:external";
   card.inputId=pick.inputId;card.inputType=pick.inputType;
   card.servicePkg=pick.servicePkg;card.connected=pick.connected;
   card.ports=ports;
   card.label=tr("External input","Cổng ngoài");
   card.portLabel=pick.label;
   // Sublabel is always just Auto + state (Terry 2026-12-28): the
   // CEC device name (e.g. Playback_1) truncated ugly on the card.
   card.subLabel=tr("Auto","Tự động")+(pick.connected
    ?tr(" · connected"," · đã kết nối")
    :tr(" · not connected"," · chưa kết nối"));
   out.add(card);
  }catch(Exception ignored){} // not a TV / service missing: no card
  return out;
 }
 // Switch the TV to a port. Terry 2026-12-28: OK on a port card did not
 // switch at all - the old code trusted the first ACTION_VIEW candidate
 // that resolved and did not throw, a false success exactly like the
 // v2.4 TV-settings bug. Now every candidate is VERIFIED ~1.2s later
 // against the real foreground package; still us -> next candidate:
 //  1) ACTION_VIEW on the passthrough channel URI (standard route),
 //     then the same URI aimed at the input's own service package and
 //     the known TV-player packages.
 //  2) In-app ADB `am start -a VIEW -d <uri>` (shell can start the TV
 //     player even when it refuses third-party intents), verified from
 //     the am output + focused window.
 // Idle pausing (noteInputLaunched) and the last-used port are only
 // recorded on a verified switch; total failure toasts the last route.
 boolean inputBusy;
 boolean inputBackSent;long lastBackHandledAt;
 java.util.List<String> inputRoutes=new ArrayList<>();
 String inputToken(String inputId,String portLabel,int inputType){
  String src=((inputId==null?"":inputId)+" "+(portLabel==null?"":portLabel));
  java.util.regex.Matcher m=java.util.regex.Pattern
   .compile("(?i)hdmi\\s*([1-9])").matcher(src);
  if(m.find())return "HDMI"+m.group(1);
  if(inputType==android.media.tv.TvInputInfo.TYPE_TUNER)return "TV";
  if(inputType==android.media.tv.TvInputInfo.TYPE_COMPOSITE
   ||inputType==android.media.tv.TvInputInfo.TYPE_COMPONENT
   ||inputType==android.media.tv.TvInputInfo.TYPE_SVIDEO
   ||inputType==android.media.tv.TvInputInfo.TYPE_SCART)return "AV";
  return "HDMI1";
 }
 // TV-player packages/activities discovered on THIS TV (generic brands):
 // any installed package whose name looks like a TV player, plus the
 // input's own service package; activities named *ExternalSource* /
 // *Source* / *Input* / *Atv* / *TvPlayer* first. HomeTV reference
 // (strings only, Terry 2026-12-28): com.xiaomi.mitv.tvplayer with
 // actions .ATV_PLAY / .EXTSC_PLAY, activity .ExternalSourceActivity,
 // extra name INPUT_MODE_KEY and values HDMI1/HDMI2/HDMI3 - i.e. the
 // vendor player is started explicitly with the port as an extra, NOT
 // via the standard passthrough VIEW that failed on Terry's TV
 // (am start VIEW passthrough/...Hdmi1InputService/HW5 tvplayer
 // printed "Starting:" then closed). No HomeTV code copied.
 java.util.List<String> tvPlayerPkgs(String servicePkg){
  java.util.List<String> out=new ArrayList<>();
  if(servicePkg!=null&&!servicePkg.isEmpty())out.add(servicePkg);
  try{
   for(android.content.pm.PackageInfo pi:
    getPackageManager().getInstalledPackages(0)){
    String n=pi.packageName.toLowerCase();
    if((n.contains("tvplayer")||n.contains("tv.player")
     ||n.endsWith(".tv")||n.contains("livetv")||n.contains("live.tv"))
     &&!out.contains(pi.packageName))out.add(pi.packageName);
   }
  }catch(Exception ignored){}
  for(String p:new String[]{"com.xiaomi.mitv.tvplayer","com.mitv.tvplayer",
   "com.google.android.tv","com.android.tv"})
   if(!out.contains(p))try{getPackageManager().getPackageInfo(p,0);out.add(p);}
   catch(Exception ignored){}
  return out;
 }
 java.util.List<android.content.ComponentName> tvPlayerComps(String servicePkg){
  java.util.List<android.content.ComponentName> out=new ArrayList<>();
  android.content.pm.PackageManager pm=getPackageManager();
  for(String pkg:tvPlayerPkgs(servicePkg)){
   try{
    android.content.pm.PackageInfo pi=pm.getPackageInfo(pkg,
     android.content.pm.PackageManager.GET_ACTIVITIES);
    if(pi.activities==null)continue;
    java.util.List<android.content.pm.ActivityInfo> acts=
     new ArrayList<>(java.util.Arrays.asList(pi.activities));
    acts.sort((a,b)->inputActRank(a.name)-inputActRank(b.name));
    for(android.content.pm.ActivityInfo ai:acts){
     if(inputActRank(ai.name)>4)continue;
     android.content.ComponentName cn=
      new android.content.ComponentName(pkg,ai.name);
     if(!out.contains(cn)&&out.size()<8)out.add(cn);
    }
   }catch(Exception ignored){}
  }
  return out;
 }
 int inputActRank(String name){
  String n=name.toLowerCase();
  if(n.contains("externalsource"))return 0;
  if(n.contains("source"))return 1;
  if(n.contains("input"))return 2;
  if(n.contains("atv"))return 3;
  if(n.contains("tvplayer")||n.endsWith(".mainactivity"))return 4;
  return 9;
 }
 // Terry 2026-12-28: reference the installed "TV external source" app
 // (on his TV: com.liskovsoft.tvexternalsource, confirmed by shell)
 // and equivalents on other brands: any installed package whose
 // label says external source / TV input / source, or whose package
 // name contains tvexternalsource/tvplayer/tvinput/external.
 // Returns {label,pkg,comp} ranked tvexternalsource package /
 // "external source" label first. Name lookalikes that are not input
 // apps (external storage, Wi-Fi resources) are excluded outright.
 // Diagnostics carry label+package so a failure toast names what
 // was tried.
 java.util.List<String[]> externalSourceApps(){
  java.util.List<String[]> out=new ArrayList<>();
  android.content.pm.PackageManager pm=getPackageManager();
  try{
   for(android.content.pm.PackageInfo pi:pm.getInstalledPackages(0)){
    String pkg=pi.packageName;
    if(pkg.equals(getPackageName())||pi.applicationInfo==null
     ||!pi.applicationInfo.enabled)continue;
    String p=pkg.toLowerCase();
    if(p.contains("externalstorage")||p.contains("wifi.resources")
     ||p.endsWith(".resources"))continue;
    String label=String.valueOf(pi.applicationInfo.loadLabel(pm));
    String l=label.toLowerCase();
    int rank=p.contains("tvexternalsource")||l.contains("external source")?0
     :l.contains("tv input")?1
     :p.contains("external")?2
     :p.contains("tvinput")?3
     :p.contains("tvplayer")?4
     :l.contains("source")?5:-1;
    if(rank<0)continue;
    android.content.Intent li=null;
    try{li=pm.getLeanbackLaunchIntentForPackage(pkg);}catch(Exception ignored){}
    if(li==null)try{li=pm.getLaunchIntentForPackage(pkg);}catch(Exception ignored){}
    if(li==null||li.getComponent()==null)continue;
    out.add(new String[]{label,pkg,li.getComponent().flattenToString(),
     String.valueOf(rank)});
   }
  }catch(Exception ignored){}
  out.sort((a,b)->Integer.parseInt(a[3])-Integer.parseInt(b[3]));
  return out;
 }
 // Plain explicit external-source route (reference only, own code,
// Terry 2026-12-28): start .ExternalSourceActivity in a discovered
// TV-player package with NO action and NO extras - the activity
// itself is the external-source entry, unlike the EXTSC/EXTSRC
// action+extra variants above it. Exact flags:
// CLEAR_TOP|SINGLE_TOP|EXCLUDE_FROM_RECENTS|NO_ANIMATION|CLEAR_TASK
// = 0x24818000 (612466688), reused verbatim for the ADB equivalent
// `am start -n <pkg>/.ExternalSourceActivity -f 612466688`.
// Only packages that actually declare that activity are tried,
// tvplayer-named packages first.
static final int PLAIN_EXT_SRC_FLAGS=
 android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
 |android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
 |android.content.Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
 |android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION
 |android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK;
java.util.List<android.content.ComponentName> plainExtSrcComps(
 String servicePkg){
 java.util.List<android.content.ComponentName> out=new ArrayList<>();
 android.content.pm.PackageManager pm=getPackageManager();
 for(String pkg:tvPlayerPkgs(servicePkg)){
  android.content.ComponentName cn=new android.content.ComponentName(
   pkg,pkg+".ExternalSourceActivity");
  try{pm.getActivityInfo(cn,0);}catch(Exception ignored){continue;}
  if(!out.contains(cn))out.add(cn);
 }
 out.sort((a,b)->{
  int ra=a.getPackageName().toLowerCase().contains("tvplayer")
   ||a.getPackageName().toLowerCase().contains("tv.player")?0:1;
  int rb=b.getPackageName().toLowerCase().contains("tvplayer")
   ||b.getPackageName().toLowerCase().contains("tv.player")?0:1;
  return ra-rb;
 });
 return out;
}
void addInputCand(java.util.List<android.content.Intent> cands,
  java.util.List<String> labels,android.content.Intent it,String label){
  // Dedupe identical component+action+extras-key set.
  String key=String.valueOf(it.getComponent())+"|"+it.getAction()+"|"
   +it.getPackage()+"|"+(it.getExtras()==null?"":it.getExtras().toString());
  for(int i=0;i<cands.size();i++){
   android.content.Intent e=cands.get(i);
   String ek=String.valueOf(e.getComponent())+"|"+e.getAction()+"|"
    +e.getPackage()+"|"+(e.getExtras()==null?"":e.getExtras().toString());
   if(ek.equals(key))return;
  }
  cands.add(it);labels.add(label);
 }
 // Terry 2026-12-28 v2.7 photo: Cổng ngoài opened "TV channel tuner
 // setup" (ATV) instead of HDMI1. Root cause: the vendor action is
 // EXTSRC_PLAY (not EXTSC_PLAY) and the port extra is the INTEGER
 // "input" with Xiaomi source codes HDMI1=23/HDMI2=24/HDMI3=25/AV=2/
 // ATV=1 (verified on several Xiaomi firmwares in public device
 // notes); a wrong action/extra defaults the player to the tuner.
 // Variants are tried systematically and a tuner top activity is
 // REJECTED (Back, next variant) instead of accepted on foreground
 // package alone; the winning variant is cached per port token.
 int inputCode(String token,String inputId,int inputType){
  if(token.startsWith("HDMI")){
   try{return 22+Integer.parseInt(token.substring(4));}
   catch(Exception ignored){}
  }
  if("AV".equals(token))return 2;
  if("TV".equals(token))return 1;
  java.util.regex.Matcher m=java.util.regex.Pattern
   .compile("HW(\\d+)").matcher(inputId==null?"":inputId);
  if(m.find()){int hw=Integer.parseInt(m.group(1));if(hw>=5)return 18+hw;}
  return 23;
 }
 String inputVariantName(int v,String token,int code){
  switch(v){
   case 0:return "ei input="+code;
   case 1:return "ei INPUT_MODE_KEY="+code;
   case 2:return "es INPUT_MODE_KEY="+token;
   case 3:return "es input="+token.toLowerCase();
   case 4:return "es INPUT_MODE_KEY="
    +token.replaceFirst("(HDMI)(\\d)","$1_$2");
   case 5:return "ei input="+(token.replaceAll("\\D","").isEmpty()
    ?code:Integer.parseInt(token.replaceAll("\\D","")));
   case 6:return "es source="+token;
   case 7:return "es input_mode="+token;
   default:return "no extra";
  }
 }
 android.content.Intent inputExtra(android.content.Intent it,String token,
  int code,int variant){
  String num=token.replaceAll("\\D","");
  switch(variant){
   case 0:return it.putExtra("input",code);
   case 1:return it.putExtra("INPUT_MODE_KEY",code);
   case 2:return it.putExtra("INPUT_MODE_KEY",token);
   case 3:return it.putExtra("input",token.toLowerCase());
   case 4:return it.putExtra("INPUT_MODE_KEY",
    token.replaceFirst("(HDMI)(\\d)","$1_$2"));
   case 5:return it.putExtra("input",
    num.isEmpty()?code:Integer.parseInt(num));
   case 6:return it.putExtra("source",token);
   case 7:return it.putExtra("input_mode",token);
   default:return it;
  }
 }
 // Top resumed activity component from an ADB dumpsys probe, "" if none.
 String topCompOf(String result){
  for(String line:result.split("\n")){
   String l=line.toLowerCase();
   if(!l.contains("resumedactivity")&&!l.contains("mcurrentfocus")
    &&!l.contains("mfocusedapp")&&!l.startsWith("activity "))continue;
   java.util.regex.Matcher m=java.util.regex.Pattern
    .compile("([a-z][\\w.]*)/([.\\w$]+)").matcher(line);
   while(m.find()){
    if(m.group(1).equals("android"))continue;
    String cls=m.group(2);
    return m.group(1)+"/"+(cls.startsWith(".")?m.group(1)+cls:cls);
   }
  }
  return "";
 }
 boolean isTunerTop(String top){
  String t=top.toLowerCase();
  // Broad on purpose (v2.9 still landed on tuner setup): any
  // tuner/scan/setup/atv component is never an HDMI switch.
  return t.contains("tuner")||t.contains("scan")
   ||t.contains("setup")||t.contains("atv")
   ||t.contains("dtmb")||t.contains("channel");
 }
 // Lightweight async verification (Terry 2026-12-28: external port
 // worked but laggy): ONE dumpsys, not four. The old probe ran
 // activity+top+window+tv_input dumpsys over ADB after every route
 // and visibly stalled the TV. Plain routes skip probing entirely.
 void probeTop(LocalAdbM.Done done){
  LocalAdbM.run(this,new String[]{
   "dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity' | head -n 4"},
   done);
 }
 // At most ONE synthetic Back per input-switch attempt: repeated
 // tuner rejects used to send Back again and again (and each Back
 // could re-trigger watcher transitions). Later rejects just move
 // to the next route; the winning route replaces the screen anyway.
 void inputBackOnce(Runnable next){
  if(inputBackSent){h.postDelayed(next,300);return;}
  inputBackSent=true;
  LocalAdbM.run(this,new String[]{"input keyevent 4"},
   r->h.postDelayed(next,500));
 }
 void launchInput(AppEntry e){launchInput(e,e.inputId,e.inputType,
  e.servicePkg,e.portLabel==null?e.label:e.portLabel);}
 void launchInput(AppEntry card,String inputId,int inputType,
  String servicePkg,String portLabel){
  // Kids limit on the external input covers every route in (tray
  // card, long-press specific port, boot action): expired -> PIN
  // extension screen instead of switching. After extension the
  // block lifts, so KidsBlock reopening passes straight through.
  if(Kids.blocked(this,Kids.EXT)){
   closeRow();
   android.content.Intent bi=new android.content.Intent(this,KidsBlock.class);
   bi.putExtra("pkg",Kids.EXT);startActivity(bi);return;}
  // Exact-expiry timer for the input from the switch moment
  // (Terry 2026-12-29): HDMI locks in place at zero too.
  Kids.arm(this,Kids.EXT,false);
  if(inputBusy)return;
  inputBusy=true;inputBackSent=false;inputRoutes.clear();
  android.net.Uri uri;
  try{
   uri=inputType==android.media.tv.TvInputInfo.TYPE_TUNER
    ?android.media.tv.TvContract.Channels.CONTENT_URI
    :android.media.tv.TvContract.buildChannelUriForPassthroughInput(inputId);
  }catch(Exception ex){uri=null;}
  String token=inputToken(inputId,portLabel,inputType);
  boolean tuner=inputType==android.media.tv.TvInputInfo.TYPE_TUNER;
  Toast.makeText(this,tr("Switching to ","Đang chuyển sang ")+portLabel+"…",
   Toast.LENGTH_SHORT).show();
  java.util.List<android.content.Intent> cands=new ArrayList<>();
  java.util.List<String> labels=new ArrayList<>();
  android.content.pm.PackageManager pm=getPackageManager();
  java.util.List<android.content.ComponentName> comps=
   tvPlayerComps(servicePkg);
  int code=inputCode(token,inputId,inputType);
  // Order (Terry 2026-12-28, v2.9 still opened tuner setup):
  // plain routes FIRST - plain explicit ExternalSourceActivity
  // (proven: TV external source app goes straight to the
  // connected HDMI), then that app itself plain launch - then the system source picker key,
  // and only then the EXTSC/EXTSRC variant sweep (which may be
  // what defaults the player to ATV). Every route is top-probed;
  // a tuner/scan/setup/atv top is rejected, never accepted.
  if(!tuner){
   for(android.content.ComponentName cn:plainExtSrcComps(servicePkg))
    addInputCand(cands,labels,new android.content.Intent()
     .setComponent(cn).setFlags(PLAIN_EXT_SRC_FLAGS),
     "plain explicit "+cn.flattenToShortString()
      +" no-action/no-extras flags=0x24818000");
   for(String[] app:externalSourceApps()){
    android.content.ComponentName cn=
     android.content.ComponentName.unflattenFromString(app[2]);
    if(cn==null)continue;
    addInputCand(cands,labels,new android.content.Intent(
     android.content.Intent.ACTION_MAIN).setComponent(cn),
     "external-source app "+app[0]+" ("+app[1]+") plain launch");
   }
   addInputCand(cands,labels,
    new android.content.Intent("gframe.keycode_tv_input"),
    "KEYCODE_TV_INPUT source picker (early)");
  }
  // Explicit TV-player component + vendor action + port extra
  // variants, full sweep only on the best-ranked components.
  String[] acts=tuner?new String[]{".ATV_PLAY",".EXTSC_PLAY"}
   :new String[]{".EXTSC_PLAY",".EXTSRC_PLAY"};
  for(int ci=0;ci<comps.size();ci++){
   android.content.ComponentName cn=comps.get(ci);
   String base=cn.getPackageName();
   int vmax=ci<3?9:1;
   for(int v=0;v<vmax;v++)for(String suf:acts)
    addInputCand(cands,labels,inputExtra(
     new android.content.Intent(base+suf).setComponent(cn),token,code,v),
     "explicit "+cn.flattenToShortString()+" "+base+suf+" "
      +inputVariantName(v,token,code));
  }
  // External-source app with port extras, after the sweep.
  for(String[] app:externalSourceApps()){
   android.content.ComponentName cn=
    android.content.ComponentName.unflattenFromString(app[2]);
   if(cn==null)continue;
   String who="external-source app "+app[0]+" ("+app[1]+")";
   addInputCand(cands,labels,new android.content.Intent(
    android.content.Intent.ACTION_MAIN).setComponent(cn)
    .putExtra("input",code),who+" launch ei input="+code);
   addInputCand(cands,labels,new android.content.Intent(
    android.content.Intent.ACTION_MAIN).setComponent(cn)
    .putExtra("INPUT_MODE_KEY",token),
    who+" launch es INPUT_MODE_KEY="+token);
  }
  // 1c) Explicit-component VIEW passthrough on the TV-player comps.
  for(android.content.ComponentName cn:comps)
   if(uri!=null)addInputCand(cands,labels,
    new android.content.Intent(android.content.Intent.ACTION_VIEW,uri)
     .setComponent(cn),
    "explicit "+cn.flattenToShortString()+" VIEW passthrough");
  // 2) Standard VIEW passthrough, no package, then every handler the
  //    system itself lists for that URI, explicitly.
  if(uri!=null){
   android.content.Intent view=new android.content.Intent(
    android.content.Intent.ACTION_VIEW,uri);
   addInputCand(cands,labels,view,"ACTION_VIEW passthrough (no package)");
   try{
    for(android.content.pm.ResolveInfo ri:
     pm.queryIntentActivities(view,0)){
     if(ri.activityInfo==null)continue;
     String pkg=ri.activityInfo.packageName;
     if(pkg.equals(getPackageName())||pkg.equals("android"))continue;
     addInputCand(cands,labels,
      new android.content.Intent(android.content.Intent.ACTION_VIEW,uri)
       .setComponent(new android.content.ComponentName(pkg,
        ri.activityInfo.name)),
      "VIEW handler "+pkg+"/"+ri.activityInfo.name);
    }
   }catch(Exception ignored){}
   // 3) VIEW aimed at each TV-player/service package + action variants.
   for(String p:tvPlayerPkgs(servicePkg)){
    addInputCand(cands,labels,
     new android.content.Intent(android.content.Intent.ACTION_VIEW,uri)
      .setPackage(p),"ACTION_VIEW "+p);
    for(String suf:acts)for(int v=0;v<3;v++)
     addInputCand(cands,labels,inputExtra(
      new android.content.Intent(p+suf).setPackage(p),token,code,v),
      "action "+p+suf+" "+inputVariantName(v,token,code));
   }
  }
  // 4) Leanback/launcher entry of the input service + TV-player pkgs.
  for(String p:tvPlayerPkgs(servicePkg)){
   android.content.Intent li=null;
   try{li=pm.getLeanbackLaunchIntentForPackage(p);}catch(Exception ignored){}
   if(li==null)try{li=pm.getLaunchIntentForPackage(p);}catch(Exception ignored){}
   if(li!=null)addInputCand(cands,labels,li,"launch entry "+p);
  }
  // Cached winning variant for this port goes first.
  String cachedRoute=getPreferences(0)
   .getString("tv_input_route2_"+token,"");
  int ci2=labels.indexOf(cachedRoute);
  if(ci2>0){
   cands.add(0,cands.remove(ci2));labels.add(0,labels.remove(ci2));
  }
  tryInputIntent(cands,labels,0,inputId,portLabel,uri,servicePkg,token,
   tr("no handler","không có trang nào nhận"));
 }
 void inputSwitched(String inputId,String portLabel,String route,String tk){
  inputBusy=false;
  if(route.startsWith("ADB "))
   getPreferences(0).edit().putString("tv_input_adb2_"+tk,
    route.substring(4).replace(" ✓","")).apply();
  else getPreferences(0).edit()
   // Cache the EXACT candidate label (strip any " (fg)" suffix) so
   // labels.indexOf(cached) hits and the winning plain route is
   // tried first next time.
   .putString("tv_input_route2_"+tk,
    route.replaceFirst(" \\([^)]*\\)$","")).apply();
  getPreferences(0).edit().putString("tv_input_last",inputId).apply();
  IdleService.noteInputLaunched(portLabel);
  lastPermResult=tr("External input ","Cổng ngoài ")+portLabel+" -> "+route
   +" | "+tr("routes tried: ","đường đã thử: ")
   +String.join(" ; ",inputRoutes);
 }
 void tryInputIntent(java.util.List<android.content.Intent> cands,
  java.util.List<String> labels,int i,String inputId,String portLabel,
  android.net.Uri uri,String servicePkg,String token,String lastErr){
  android.content.pm.PackageManager pm=getPackageManager();
  boolean tuner="TV".equals(token);
  while(i<cands.size()){
   android.content.Intent it=cands.get(i);
   // HomeTV startInput flags: NEW_TASK|CLEAR_TOP|SINGLE_TOP plus
   // 0x04000000|0x00800000|0x00008000 - clears a stale tuner task.
   // Exception: the plain ExternalSourceActivity candidate carries
   // its exact PLAIN_EXT_SRC_FLAGS (marked by NO_ANIMATION, which no
   // other candidate sets) and must not gain NEW_TASK on top.
   if((it.getFlags()
    &android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION)==0)
    it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
     |android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
     |android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
     |0x04000000|0x00800000|0x00008000);
   final int at=i;
   try{
    if("gframe.keycode_tv_input".equals(it.getAction())){
     inputRoutes.add(labels.get(i));
     LocalAdbM.run(this,new String[]{"input keyevent 178"},
      r->h.postDelayed(()->probeTop(result->h.post(()->{
       String top=topCompOf(result);String fg=foregroundNow();
       inputRoutes.set(inputRoutes.size()-1,
        labels.get(at)+" top="+(top.isEmpty()?"?":top));
       boolean opened=!result.contains("ERROR")
        &&!isTunerTop(top)
        &&((!top.isEmpty()&&!top.startsWith(getPackageName()+"/"))
         ||(!fg.isEmpty()&&!fg.equals("android")
          &&!fg.equals(getPackageName())));
       if(opened){
        inputBusy=false;IdleService.noteInputLaunched(portLabel);
        lastPermResult=tr("External input ","Cổng ngoài ")+portLabel
         +" -> KEYCODE_TV_INPUT source picker | "
         +tr("routes tried: ","đường đã thử: ")
         +String.join(" ; ",inputRoutes);
        Toast.makeText(this,tr("Choose ","Hãy chọn ")+portLabel
         +tr(" in the source list"," trong danh sách nguồn"),
         Toast.LENGTH_LONG).show();
       }else tryInputIntent(cands,labels,at+1,inputId,portLabel,uri,
        servicePkg,token,labels.get(at)+" (no picker)");
      })),1200));
     return;
    }
    if(it.getComponent()==null&&pm.resolveActivity(it,0)==null){
     inputRoutes.add(labels.get(i)+" (no resolve)");i++;continue;
    }
    inputRoutes.add(labels.get(i));
    startActivity(it);
    // Plain route success = stop immediately (Terry 2026-12-28:
    // works, but laggy + repeated Back). No 1.2s wait, no ADB
    // dumpsys probe, no synthetic Back sends: startActivity not
    // throwing is success, cache it first for next time, done.
    if(labels.get(i).startsWith("plain explicit")
      ||labels.get(i).contains("plain launch")){
     inputSwitched(inputId,portLabel,labels.get(i),token);
     return;
    }
    h.postDelayed(()->{
     String fg=foregroundNow();
     boolean canVerify=IdleService.serviceAlive||IdleWatcherService.alive;
     if(fg.isEmpty()&&canVerify){
      tryInputIntent(cands,labels,at+1,inputId,portLabel,uri,
       servicePkg,token,
       labels.get(at)+tr(" opened then closed"," mở rồi tự đóng"));
      return;
     }
     // Something is in front: probe the real top activity over ADB
     // so a tuner-setup screen is not accepted as an HDMI switch.
     probeTop(result->h.post(()->{
      String top=topCompOf(result);
      inputRoutes.set(inputRoutes.size()-1,
       labels.get(at)+" top="+(top.isEmpty()?"?":top));
      if(result.contains("ERROR")){
       // No probe: only the plain reference routes may be accepted
       // on foreground alone; an EXTSC variant landing on the
       // tvplayer package could be tuner setup (v2.9 bug).
       boolean plain=labels.get(at).startsWith("plain explicit")
        ||labels.get(at).contains("plain launch");
       if(plain&&((!fg.isEmpty()&&!fg.equals("android"))||!canVerify))
        inputSwitched(inputId,portLabel,labels.get(at)
         +(fg.isEmpty()?"":" ("+fg+")"),token);
       else tryInputIntent(cands,labels,at+1,inputId,portLabel,uri,
        servicePkg,token,labels.get(at)+" (unverified, probe ERROR)");
       return;
      }
      boolean ours=top.startsWith(getPackageName()+"/")
       ||top.contains("ResolverActivity");
      if(!tuner&&isTunerTop(top)){
       // Wrong input (ATV tuner setup): Back out ONCE, next variant.
       inputBackOnce(()->tryInputIntent(cands,labels,at+1,
         inputId,portLabel,uri,servicePkg,token,
         labels.get(at)+tr(" opened tuner setup "," mở màn hình dò kênh ")
          +top));
      }else if(!top.isEmpty()&&!ours){
       inputSwitched(inputId,portLabel,labels.get(at),token);
      }else if(top.isEmpty()&&!fg.isEmpty()&&!fg.equals("android")
       &&!fg.toLowerCase().contains("tvplayer")
       &&!fg.toLowerCase().contains("tvinput")){
       // Top unknown but foreground is not a TV player: accept.
       // tvplayer foreground with unknown top is NOT accepted -
       // it may be tuner setup the probe failed to name.
       inputSwitched(inputId,portLabel,labels.get(at)+" ("+fg+")",token);
      }else tryInputIntent(cands,labels,at+1,inputId,portLabel,uri,
       servicePkg,token,
       labels.get(at)+tr(" opened then closed"," mở rồi tự đóng"));
     }));
    },700);
    return;
   }catch(Exception e){
    lastErr=labels.get(i)+": "+e.getClass().getSimpleName();
    inputRoutes.add(lastErr);i++;
   }
  }
  tryInputAdb(0,inputId,portLabel,uri,servicePkg,token,lastErr);
 }
 // ADB variants: explicit component + vendor action + extras (shell can
 // start non-exported player activities), VIEW without/with package,
 // then the generic source-picker key as the last resort.
 java.util.List<String> inputAdbCmds(android.net.Uri uri,String servicePkg,
  String token){
  java.util.List<String> cmds=new ArrayList<>();
  boolean tuner="TV".equals(token);
  int code=inputCode(token,"",tuner
   ?android.media.tv.TvInputInfo.TYPE_TUNER:-1);
  String num=token.replaceAll("\\D","");
  String under=token.replaceFirst("(HDMI)(\\d)","$1_$2");
  java.util.List<android.content.ComponentName> comps=
   tvPlayerComps(servicePkg);
  // Plain routes first, same order as launchInput: external-source
  // app itself, plain ExternalSourceActivity, source picker key,
  // then the EXTSC/EXTSRC sweep.
  if(!tuner){
   for(android.content.ComponentName cn:plainExtSrcComps(servicePkg))
    cmds.add("am start -n "+cn.flattenToShortString()
     +" -f "+PLAIN_EXT_SRC_FLAGS);
   for(String[] app:externalSourceApps())
    cmds.add("am start -n "+app[2]+" # "+app[0]+" ("+app[1]+") plain");
   cmds.add("input keyevent 178 # KEYCODE_TV_INPUT source picker (early)");
  }
  for(int ci=0;ci<comps.size();ci++){
   android.content.ComponentName cn=comps.get(ci);
   String comp=cn.flattenToString();
   String[] acts=tuner?new String[]{".ATV_PLAY",".EXTSC_PLAY"}
    :new String[]{".EXTSC_PLAY",".EXTSRC_PLAY"};
   for(String suf:acts){
    String act=cn.getPackageName()+suf;
    cmds.add("am start -n "+comp+" -a "+act+" --ei input "+code);
    if(ci<3){
     cmds.add("am start -n "+comp+" -a "+act
      +" --ei INPUT_MODE_KEY "+code);
     cmds.add("am start -n "+comp+" -a "+act
      +" --es INPUT_MODE_KEY "+token);
     cmds.add("am start -n "+comp+" -a "+act
      +" --es input "+under);
     cmds.add("am start -n "+comp+" -a "+act
      +" --es input "+token.toLowerCase());
     if(!num.isEmpty())cmds.add("am start -n "+comp+" -a "+act
      +" --ei input "+num);
     cmds.add("am start -n "+comp+" -a "+act
      +" --es source "+token);
    }
   }
  }
  // External-source app with port extra via ADB, after the sweep.
  for(String[] app:externalSourceApps())
   cmds.add("am start -n "+app[2]+" --ei input "+code
    +" # "+app[0]+" ("+app[1]+")");
  // Passthrough VIEW last among the ADB starts: explicit component,
  // then no package, then aimed at each TV-player/service package.
  if(uri!=null){
   for(android.content.ComponentName cn:comps)
    cmds.add("am start -n "+cn.flattenToString()
     +" -a android.intent.action.VIEW -d '"+uri+"'");
   cmds.add("am start -a android.intent.action.VIEW -d '"+uri+"'");
   for(String p:tvPlayerPkgs(servicePkg))
    cmds.add("am start -a android.intent.action.VIEW -d '"+uri+"' "+p);
  }
  String cached=getPreferences(0).getString("tv_input_adb2_"+token,"");
  int ix=cmds.indexOf(cached);
  if(ix>0)cmds.add(0,cmds.remove(ix));
  return cmds;
 }
 void tryInputAdb(int i,String inputId,String portLabel,
  android.net.Uri uri,String servicePkg,String token,String lastErr){
  java.util.List<String> cmds=inputAdbCmds(uri,servicePkg,token);
  if(i>=cmds.size()){tryInputSourceKey(inputId,portLabel,lastErr);return;}
  final String cmd=cmds.get(i);
  inputRoutes.add("ADB "+cmd);
  // Plain ADB route: run it alone, no sleep/dumpsys verification;
  // "Starting:" without error = success, stop immediately.
  boolean plainAdb=cmd.contains(".ExternalSourceActivity")
   ||cmd.contains(") plain");
  String[] script=plainAdb?new String[]{cmd}
   :new String[]{cmd,
   "sleep 0.7; dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity' | head -n 4"};
  LocalAdbM.run(this,script,
   result->h.post(()->{
    String am=adbSection(result,cmd);
    String focus=adbSection(result,"sleep 0.7");
    boolean started=!result.contains("ERROR")
     &&(cmd.startsWith("input keyevent")
      ||(cmd.startsWith("monkey")
      ?am.contains("Events injected:")
      :am.contains("Starting:")))
     &&!am.toLowerCase().contains("error")
     &&!am.toLowerCase().contains("exception");
    boolean focused=!focus.isEmpty()
     &&!focus.contains(getPackageName())
     &&!focus.contains("ResolverActivity");
    String fg=foregroundNow();
    String top=topCompOf(result);
    inputRoutes.set(inputRoutes.size()-1,
     "ADB "+cmd+" top="+(top.isEmpty()?"?":top));
    if(plainAdb&&started){
     inputSwitched(inputId,portLabel,"ADB "+cmd+" ✓",token);
     return;
    }
    if(started&&!"TV".equals(token)&&isTunerTop(top)){
     inputBackOnce(()->tryInputAdb(i+1,inputId,portLabel,uri,
       servicePkg,token,"ADB "+cmd
        +tr(" opened tuner setup "," mở màn hình dò kênh ")+top));
     return;
    }
    boolean topOk=!top.isEmpty()
     &&!top.startsWith(getPackageName()+"/")
     &&!top.contains("ResolverActivity");
    boolean fgOk=top.isEmpty()&&!fg.isEmpty()&&!fg.equals("android")
     &&!fg.toLowerCase().contains("tvplayer")
     &&!fg.toLowerCase().contains("tvinput");
    if(started&&(topOk||fgOk)){
     inputSwitched(inputId,portLabel,"ADB "+cmd+" ✓"
      +(fg.isEmpty()?"":" ("+fg+")"),token);
     return;
    }
    String why=result.contains("ERROR")
     ?tr("ADB not reachable (grant it via Choose default launcher > GFrameTV Memories)",
        "ADB chưa kết nối được (cấp qua Chọn Launcher mặc định > GFrameTV Memories)")
     :started?tr("started then closed","mở rồi tự đóng")
     :am.isEmpty()?tr("no output","không có kết quả")
     :am.length()>90?am.substring(0,90)+"…":am;
    if(result.contains("ERROR")){
     // No ADB at all: source key needs ADB too, go straight to report.
     inputFailed(portLabel,"ADB "+cmd+" ("+why+")");
    }else tryInputAdb(i+1,inputId,portLabel,uri,servicePkg,token,
     "ADB "+cmd+" ("+why+")");
   }));
 }
 // Last resort, generic on every Android TV: KEYCODE_TV_INPUT (178)
 // opens the system source picker; the user picks the port with the
 // remote. Verified by focus/foreground leaving GFrameTV.
 void tryInputSourceKey(String inputId,String portLabel,String lastErr){
  String cmd="input keyevent 178";
  inputRoutes.add("ADB "+cmd+" (KEYCODE_TV_INPUT source picker)");
  LocalAdbM.run(this,new String[]{cmd,
   "sleep 0.7; dumpsys window windows | grep -E 'mCurrentFocus'"},
   result->h.post(()->{
    String focus=adbSection(result,"sleep 0.7");
    String fg=foregroundNow();
    boolean opened=!result.contains("ERROR")
     &&((!focus.isEmpty()&&!focus.contains(getPackageName()))
      ||(!fg.isEmpty()&&!fg.equals("android")));
    if(opened){
     inputBusy=false;
     IdleService.noteInputLaunched(portLabel);
     lastPermResult=tr("External input ","Cổng ngoài ")+portLabel
      +" -> KEYCODE_TV_INPUT source picker | "
      +tr("routes tried: ","đường đã thử: ")
      +String.join(" ; ",inputRoutes);
     Toast.makeText(this,tr("Choose ","Hãy chọn ")+portLabel
      +tr(" in the source list"," trong danh sách nguồn"),
      Toast.LENGTH_LONG).show();
     return;
    }
    inputFailed(portLabel,lastErr+" ; ADB "+cmd
     +(result.contains("ERROR")?" (ADB unreachable)":" (no picker)"));
   }));
 }
 void inputFailed(String portLabel,String lastErr){
  inputBusy=false;
  lastPermResult=tr("External input ","Cổng ngoài ")+portLabel+" -> "
   +tr("blocked, last route ","bị chặn, đường cuối ")+lastErr
   +" | "+tr("routes tried: ","đường đã thử: ")
   +String.join(" ; ",inputRoutes);
  Toast.makeText(this,tr("Could not switch to ","Không chuyển được sang ")
   +portLabel+tr(". Last route: ",". Đường cuối đã thử: ")+lastErr
   +tr(". Routes tried: ",". Các đường đã thử: ")
   +String.join(" ; ",inputRoutes),
   Toast.LENGTH_LONG).show();
 }
 void showApps(java.util.List<AppEntry> found){showApps(found,null,-1);}
 void showApps(java.util.List<AppEntry> found,String keepPkg,int keepLogical){
  // Infinite loop: replicate the display list an odd number of times so
  // there is a middle copy to live in, enough copies that the strip holds
  // ~75+ cards (holding Left/Right a long time still never reaches an
  // end; scheduleRecenter recentres after every pause anyway). A single
  // app cannot loop - one card, Left/Right do nothing. With 2-3 apps the
  // neighbours on both sides are necessarily the other app(s) repeating,
  // which is what a centred loop looks like at that size.
  loopN=found.size();
  int copies=1;
  if(loopN>1){copies=3;while(copies*loopN<75)copies+=2;}
  loopMid=(copies/2)*loopN;
  apps.clear();
  for(int c=0;c<copies;c++)apps.addAll(found);
  sel=loopMid+(keepLogical>0&&loopN>0?Math.min(keepLogical,loopN-1):0);
  if(keepPkg!=null)for(int i=loopMid;i<loopMid+loopN;i++)
   if(apps.get(i).pkg.equals(keepPkg)){sel=i;break;}
  rowStrip.removeAllViews();
  if(apps.isEmpty()){
   rowStrip.addView(label(tr("No apps found","Kh\u00f4ng t\u00ecm th\u1ea5y \u1ee9ng d\u1ee5ng"),12,Color.WHITE));
   return;
  }
  for(int i=0;i<apps.size();i++){
   AppEntry e=apps.get(i);final int idx=i;
   LinearLayout card=new LinearLayout(this);card.setOrientation(1);
   card.setGravity(Gravity.CENTER);card.setPadding(dp(4),dp(4),dp(4),dp(4));
   card.setFocusable(true);card.setClickable(true);
   card.setOnFocusChangeListener((x,has)->{if(has&&rowOpen&&sel!=idx){sel=idx;paintRow();pokeRow();}});
   card.setOnClickListener(v->{sel=idx;paintRow();launchApp();});
   card.setOnLongClickListener(v->{sel=idx;paintRow();openAppMenu();return true;});
   ImageView img=new ImageView(this);
   if(e.art!=null)img.setImageDrawable(e.art);
   img.setScaleType(e.banner?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_INSIDE);
   img.setClipToOutline(true);
   img.setOutlineProvider(new ViewOutlineProvider(){public void getOutline(View v,Outline o){
    o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(CORNER_DP-4));}});
   FrameLayout artBox=new FrameLayout(this);
   artBox.addView(img,new FrameLayout.LayoutParams(dp(80),dp(45)));
   if(e.input){
    // Blue port card like the stock Inputs row: gradient + drawn glyph.
    GradientDrawable portBg=new GradientDrawable(
     GradientDrawable.Orientation.TOP_BOTTOM,
     new int[]{0xff1e88e5,0xff0d47a1});
    portBg.setCornerRadius(dp(CORNER_DP-4));
    View portFill=new View(this);portFill.setBackground(portBg);
    artBox.addView(portFill,new FrameLayout.LayoutParams(dp(80),dp(45)));
    InputView glyph=new InputView(e.inputType);
    FrameLayout.LayoutParams gp=new FrameLayout.LayoutParams(
     dp(56),dp(32),Gravity.CENTER);
    artBox.addView(glyph,gp);
   }
   if(e.special){
    HiddenView eye=new HiddenView();
    FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.CENTER);
    artBox.addView(eye,ep);
   }
   if(e.pinned){
    PinView pin=new PinView();
    FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(14),dp(14),Gravity.TOP|Gravity.RIGHT);
    pp.topMargin=dp(1);pp.rightMargin=dp(1);artBox.addView(pin,pp);
   }
   card.addView(artBox,new LinearLayout.LayoutParams(dp(80),dp(45)));
   TextView name=label(e.label,11,Color.WHITE);name.setGravity(Gravity.CENTER);
   name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
   name.setPadding(0,dp(2),0,0);
   card.addView(name,new LinearLayout.LayoutParams(dp(80),-2));
   if(e.subLabel!=null){
    TextView sub=label(e.subLabel,9,CYAN);sub.setGravity(Gravity.CENTER);
    sub.setSingleLine(true);
    sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
    card.addView(sub,new LinearLayout.LayoutParams(dp(80),-2));
   }
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(88),-2);
   cp.rightMargin=dp(6);rowStrip.addView(card,cp);
  }
  rowSnap=true; // fresh list: jump straight to centre, no sweep across
  paintAll=true;lastPaintedSel=sel;
  paintRow();
  // Ensure aurora/selection visible on the very first press even if
  // cards had no layout/focus yet when first painted.
  if(rowOpen&&sel<rowStrip.getChildCount()){
   View c=rowStrip.getChildAt(sel);
   c.post(()->{if(rowOpen){paintAll=true;paintRow();c.requestFocus();}});
  }
 }
 void paintRow(){
  // Only cards near the selection (and near the previous selection, whose
  // zoom/alpha must settle back) change on a move; the loop strip holds
  // ~75-90 cards and repainting all of them per Left/Right press is the
  // tray's main CPU cost on a weak TV. First paint after a list rebuild
  // still covers every card once.
  int n=rowStrip.getChildCount();
  int lo=paintAll?0:Math.max(0,Math.min(sel,lastPaintedSel)-8);
  int hi=paintAll?n-1:Math.min(n-1,Math.max(sel,lastPaintedSel)+8);
  paintAll=false;lastPaintedSel=sel;
  for(int i=lo;i<=hi;i++){
   View card=rowStrip.getChildAt(i);boolean on=i==sel;
   int accent=0xff76ff03;
   if(on){
    if(auroraBg==null)auroraBg=new AuroraDrawable();
    accent=accentOf(i<apps.size()?apps.get(i):null);auroraBg.accent=accent;
    GradientDrawable d=box(PANEL);d.setStroke(dp(1),0xff232a2e);card.setBackground(d);
    card.setForeground(auroraBg); // above banner art, wraps whole card
   }else{
    GradientDrawable d=box(PANEL);d.setStroke(dp(1),0xff232a2e);card.setBackground(d);
    card.setForeground(null);
   }
   card.setElevation(on?dp(6):0);
   if(Build.VERSION.SDK_INT>=28)card.setOutlineAmbientShadowColor(LIME);
   if(card instanceof LinearLayout&&((LinearLayout)card).getChildCount()>1){
    TextView nm=(TextView)((LinearLayout)card).getChildAt(1);
    nm.setTextColor(on?LIME:Color.WHITE);
    nm.setTypeface(on?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
    if(on)nm.setShadowLayer(dp(7),0,0,accent);else nm.setShadowLayer(0,0,0,0);
   }
   // macOS Dock-style magnification (transform only, layout never jumps):
   // focused card largest, neighbours taper by distance, smooth lift.
   // Draft after v2.3 (Terry 2026-12-27): unselected cards shrink below
   // 1.0 (pivot is the card bottom, so they sink as they shrink) for a
   // stronger size contrast against the centred selected card.
   int dist=Math.abs(i-sel);
   float scale=dist==0?1.30f:dist==1?0.97f:dist==2?0.90f:0.84f;
   float lift=dist==0?-dp(12):0;
   card.setPivotX(card.getWidth()>0?card.getWidth()/2f:dp(44));
   card.setPivotY(card.getHeight()>0?card.getHeight():dp(72));
   float alpha=dist==0?1f:dist==1?0.85f:dist==2?0.72f:0.58f;
   if(dist>6){ // loop strip is long; far cards are off-screen, set direct
    card.animate().cancel();
    card.setScaleX(scale);card.setScaleY(scale);
    card.setTranslationY(lift);card.setAlpha(alpha);
   }else card.animate().scaleX(scale).scaleY(scale).translationY(lift)
    .alpha(alpha).setDuration(180).start();
   card.setTranslationZ(dist==0?dp(12):dist==1?dp(6):0);
   if(dist<=2)invalidateBloom(card); // clear/paint bloom past bounds
  }
  if(rowOpen)startAurora();
  if(sel<rowStrip.getChildCount()){
   View card=rowStrip.getChildAt(sel);
   if(rowOpen&&!card.hasFocus())card.requestFocus();
   final boolean smooth=!rowSnap;rowSnap=false;
   rowScroll.post(()->centerSel(smooth));
  }
 }
 // Draft after v2.2 (Terry 2026-12-27): selected card always dead centre,
 // Dock zoom symmetric around it. End padding (half viewport - half card)
 // lets the first and last cards centre exactly too; the target is still
 // clamped to the scrollable range as a safety net. Smooth on Left/Right,
 // instant after a list refresh (open/pin/hide/uninstall).
 void centerSel(boolean smooth){
  if(rowScroll==null||rowStrip==null||sel<0||sel>=rowStrip.getChildCount())return;
  int vw=rowScroll.getWidth();
  if(vw<=0){rowScroll.post(()->centerSel(smooth));return;}
  int pad=Math.max(dp(24),(vw-dp(88))/2);
  if(rowStrip.getPaddingLeft()!=pad){
   rowStrip.setPadding(pad,dp(18),pad,dp(20));
   rowStrip.post(()->centerSel(smooth)); // wait for relayout, lefts move
   return;
  }
  View card=rowStrip.getChildAt(sel);
  int target=card.getLeft()+card.getWidth()/2-vw/2;
  int max=Math.max(0,rowStrip.getWidth()-vw);
  target=Math.max(0,Math.min(max,target));
  if(smooth)rowScroll.smoothScrollTo(target,0);
  else rowScroll.scrollTo(target,0);
 }
 void moveSel(int dir){
  if(apps.isEmpty())return;
  pokeRow();
  if(loopN<=1)return; // single app: nothing to loop to
  // No end stops: Right past the last app enters the next copy (the
  // first app again), Left past the first enters the previous copy.
  // The wrap below only fires if a held key outruns the whole strip
  // before a settle-recentre could happen.
  sel+=dir;
  if(sel<0)sel+=loopN;
  else if(sel>=apps.size())sel-=loopN;
  paintRow();scheduleRecenter();
 }
 // After scrolling settles, if sel wandered out of the middle copy, shift
 // it to the identical card in the middle copy and jump the scroll there
 // instantly (rowSnap). Neighbours, zoom and fade are identical, so the
 // shift is invisible; the strip is effectively endless both ways.
 void scheduleRecenter(){
  final int tok=++settleToken;
  h.postDelayed(()->{
   if(tok!=settleToken||!rowOpen||menuOpen||loopN<=1)return;
   if(sel>=loopMid&&sel<loopMid+loopN)return;
   if(sel<0||sel>=rowStrip.getChildCount())return;
   View card=rowStrip.getChildAt(sel);
   int vw=rowScroll.getWidth();if(vw<=0)return;
   int target=card.getLeft()+card.getWidth()/2-vw/2;
   if(Math.abs(rowScroll.getScrollX()-target)>2){scheduleRecenter();return;}
   sel=loopMid+((sel%loopN)+loopN)%loopN;
   rowSnap=true;paintRow();
  },380);
 }

 String wxLabel(){
  android.content.SharedPreferences p=getPreferences(0);
  if(p.getBoolean("wx_manual",false)){
   String n=p.getString("wx_mname","");
   if(!n.isEmpty())return n;
  }
  String c=p.getString("wx_city","");
  return tr("Auto (IP)","T\u1ef1 \u0111\u1ed9ng (IP)")+(c.isEmpty()?"":" \u00b7 "+c);
 }
 void refreshWxBtn(){
  rowIcon(wxBtn,"weather");
  if(wxBtn!=null)wxBtn.setText(
   tr("Weather location: ","V\u1ecb tr\u00ed th\u1eddi ti\u1ebft: ")+wxLabel());
 }
 void wxDialog(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(14),dp(22),dp(14));
  ScrollView scroll=new ScrollView(this);scroll.addView(box);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  TextView cur=label(tr("Current: ","Hi\u1ec7n t\u1ea1i: ")+wxLabel(),15,CYAN);
  cur.setPadding(dp(4),dp(2),dp(4),dp(8));box.addView(cur,-1,-2);
  LinearLayout row=new LinearLayout(this);row.setOrientation(0);
  row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(box(PANEL));
  EditText q=new EditText(this);q.setSingleLine();
  q.setHint(tr("Type a city, e.g. Bien Hoa","G\u00f5 th\u00e0nh ph\u1ed1, vd: Bi\u00ean Ho\u00e0"));
  q.setTextSize(16);q.setTextColor(Color.WHITE);q.setHintTextColor(MUTED);
  q.setBackground(null);q.setPadding(dp(14),0,0,0);
  q.setId(View.generateViewId());ring(q,0);
  row.addView(q,new LinearLayout.LayoutParams(0,dp(54),1));
  Button find=action(tr("Search","T\u00ecm"),LIME);
  find.setId(View.generateViewId());ring(find,0);
  row.addView(find,dp(110),-2);box.addView(row,-1,-2);
  LinearLayout results=new LinearLayout(this);results.setOrientation(1);
  box.addView(results,-1,-2);
  RadioButton auto=radioRow(tr("Auto by IP address","T\u1ef1 \u0111\u1ed9ng theo IP"),
   !getPreferences(0).getBoolean("wx_manual",false));
  auto.setOnClickListener(x->{
   getPreferences(0).edit().putBoolean("wx_manual",false)
    .putLong("wx_loc_at",0).apply();
   weatherText="";weatherAt=0;refreshWxBtn();fetchWeather();
   if(dlg[0]!=null)dlg[0].dismiss();});
  addRadioRow(box,auto);
  find.setOnClickListener(x->{
   String name=q.getText().toString().trim();
   if(name.isEmpty())return;
   ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
    .hideSoftInputFromWindow(q.getWindowToken(),0);
   results.removeAllViews();
   results.addView(label(tr("Searching\u2026","\u0110ang t\u00ecm\u2026"),15,MUTED),-1,-2);
   new Thread(()->{
    java.util.List<String[]> found=new ArrayList<>();
    String err="";
    try{
     String url="https://geocoding-api.open-meteo.com/v1/search?name="
      +java.net.URLEncoder.encode(name,"UTF-8")
      +"&count=10&language="+(vi?"vi":"en")+"&format=json";
     org.json.JSONArray arr=new org.json.JSONObject(httpGet(url))
      .optJSONArray("results");
     if(arr!=null)for(int i=0;i<arr.length();i++){
      org.json.JSONObject r=arr.getJSONObject(i);
      String label=r.optString("name","");
      String admin=r.optString("admin1","");
      String country=r.optString("country","");
      String full=label+(admin.isEmpty()||admin.equals(label)?"":", "+admin)
       +(country.isEmpty()?"":", "+country);
      found.add(new String[]{label,full,
       String.valueOf(r.getDouble("latitude")),
       String.valueOf(r.getDouble("longitude"))});
     }
    }catch(Exception e){err=String.valueOf(e.getMessage());}
    final String ferr=err;
    h.post(()->{
     if(dlg[0]==null||!dlg[0].isShowing())return;
     results.removeAllViews();
     if(found.isEmpty()){
      results.addView(label(ferr.isEmpty()
       ?tr("No city found. Try without accents.","Kh\u00f4ng th\u1ea5y th\u00e0nh ph\u1ed1. Th\u1eed g\u00f5 kh\u00f4ng d\u1ea5u.")
       :tr("Search failed: ","T\u00ecm l\u1ed7i: ")+ferr,15,MUTED),-1,-2);
      q.requestFocus();return;
     }
     RadioButton first=null;
     for(String[] f:found){
      final String[] ff=f;
      RadioButton r=radioRow(ff[1],false);
      r.setOnClickListener(y->{
       getPreferences(0).edit().putBoolean("wx_manual",true)
        .putString("wx_mname",ff[0])
        .putFloat("wx_mlat",Float.parseFloat(ff[2]))
        .putFloat("wx_mlon",Float.parseFloat(ff[3])).apply();
       weatherText="";weatherAt=0;refreshWxBtn();fetchWeather();
       Toast.makeText(this,tr("Weather: ","Th\u1eddi ti\u1ebft: ")+ff[0],
        Toast.LENGTH_SHORT).show();
       if(dlg[0]!=null)dlg[0].dismiss();});
      if(first==null)first=r;
      addRadioRow(results,r);
     }
     if(first!=null)first.requestFocus();
    });
   }).start();
  });
  q.setOnEditorActionListener((v,act,ev)->{find.performClick();return true;});
  dlg[0]=darkDialog()
   .setTitle(tr("Weather location","V\u1ecb tr\u00ed th\u1eddi ti\u1ebft"))
   .setView(scroll)
   .setNegativeButton(tr("Cancel","Hu\u1ef7"),null).show();
  bloomDialog(dlg[0],scroll,box);
  q.requestFocus();
 }
 // Guide (Terry 2026-12-28): button under Support Terry in the fixed
 // left column; scrollable dark dialog, remote Up/Down scrolls.
 void guideDialog(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(26),dp(16),dp(26),dp(20));
  String[][] sections={
   {tr("1. Remote & Home screen","1. Remote & màn hình Home"),
    tr("• Photos change every 30s. Left = previous photo, Right = next photo.\n• OK / Up / Down opens the app tray. Long-press OK on the photo opens Settings.\n• Short-press Home returns to GFrameTV; hold Home for recent apps. Back closes the tray/menu or goes back one step.",
       "• Ảnh tự đổi mỗi 30 giây. Trái = ảnh trước, Phải = ảnh tiếp theo.\n• OK / Lên / Xuống mở khay ứng dụng. Nhấn giữ OK trên ảnh để vào Cài đặt.\n• Bấm Home ngắn về GFrameTV; giữ Home hiện ứng dụng gần đây. Back đóng khay/menu hoặc lùi một bước.")},
   {tr("2. App tray: pin, hide, uninstall","2. Khay ứng dụng: ghim, ẩn, gỡ"),
    tr("• In the tray: Left/Up = previous app, Right/Down = next app, OK opens it. The tray loops endlessly.\n• Hold OK on an app for options: Pin to front, Hide app, Uninstall app.\n• Hidden apps sit in the “Hidden apps” card at the end of the tray; open it to unhide.",
       "• Trong khay: Trái/Lên = app trước, Phải/Xuống = app sau, OK mở app. Khay chạy vòng vô hạn.\n• Nhấn giữ OK trên app để ghim lên đầu, ẩn app hoặc gỡ cài đặt app đó.\n• App đã ẩn nằm ở thẻ “App đã ẩn” cuối khay; mở thẻ đó để hiện lại.")},
   {tr("3. Album & playback","3. Album & phát ảnh/video"),
    tr("• Use “Scan QR” and send the link from your phone (same Wi-Fi). Tap ▾ beside the link to re-pick a previous album (shows its title when readable).\n• Anyone with the link can view the album — only share links you are happy for the TV to show.\n• Transition mode: tap to cycle Pan & Zoom / Pan only combined with Photos only / Shuffle photos and videos / Videos only (Pan only is gentler on big TVs).",
       "• Bấm “Quét mã QR” rồi gửi link từ điện thoại (cùng Wi-Fi). Bấm nút ▾ cạnh ô link để chọn lại album đã dùng (hiện tên album nếu đọc được).\n• Ai có link đều xem được album — chỉ dùng link bạn sẵn sàng chiếu trên TV.\n• Chế độ chuyển ảnh: bấm để đổi phối hợp Pan & Zoom / Chỉ Pan với Chỉ hình / Hình và video ngẫu nhiên / Chỉ video (Chỉ Pan đỡ ngộp trên TV to).")},
   {tr("4. Default launcher & screensaver","4. Launcher mặc định & màn hình chờ"),
    tr("• “Choose default launcher” sets GFrameTV as Home and enables the idle screensaver in one go; pick the stock launcher there to hand Home back.\n• “Screensaver time” cycles 1–60 minutes of no remote use. Any key wakes back to the app you were in.\n• No screensaver over HDMI/AV input (that remote cannot reach the TV).",
       "• “Chọn Launcher mặc định” đặt GFrameTV làm Home và bật màn hình chờ trong một lần; chọn launcher gốc ở đó để trả Home lại.\n• “Thời gian màn hình chờ” chọn 1–60 phút không dùng remote. Bấm phím bất kỳ để quay lại app đang xem.\n• Không hiện màn hình chờ khi đang xem HDMI/AV (remote thiết bị ngoài không tới được TV).")},
   {tr("5. External port","5. Cổng ngoài"),
    tr("• The “External port” card auto-detects the connected HDMI/AV source and switches to it; hold OK to pick a specific port.",
       "• Thẻ “Cổng ngoài” tự nhận cổng HDMI/AV đang kết nối và chuyển vào; nhấn giữ OK để chọn cổng cụ thể.")},
   {tr("6. Weather location","6. Vị trí thời tiết"),
    tr("• Weather follows your network IP by default, which can name the wrong city.\n• In Settings, “Weather location” lets you search and pick your real city; it then stays fixed on Home and the screensaver.",
       "• Thời tiết mặc định theo IP mạng nên có thể sai thành phố.\n• Trong Cài đặt, “Vị trí thời tiết” cho tìm và chọn đúng thành phố của bạn; sau đó cố định ở Home và màn hình chờ.")},
   {tr("7. Install & the one-time ADB step","7. Cài đặt & bước ADB một lần"),
    tr("• Install the APK and allow “install unknown apps” for GFrameTV when Android asks (needed for OTA updates too).\n• Setting the default launcher/screensaver uses ADB inside the app: turn on ADB debugging in the TV settings once and approve the key prompt on the TV. The connection stays inside your TV; no computer or shell commands needed.\n• Some TVs turn ADB off after a reboot — if setup stops working, turn ADB debugging on again.",
       "• Cài APK và cho phép “cài ứng dụng không rõ nguồn” cho GFrameTV khi Android hỏi (cập nhật OTA cũng cần quyền này).\n• Đặt launcher mặc định/màn hình chờ dùng ADB ngay trong app: bật gỡ lỗi ADB trong cài đặt TV một lần và chấp nhận khóa hiện trên TV. Kết nối chỉ ở trong TV của bạn; không cần máy tính hay gõ lệnh.\n• Một số TV tắt ADB sau khi khởi động lại — nếu thiết lập không còn chạy, hãy bật lại gỡ lỗi ADB.")},
   {tr("8. Notes for weak TVs","8. Lưu ý cho TV yếu"),
    tr("• When another app (YouTube, TV app…) covers Home, GFrameTV stops its slideshow, downloads and animations and frees RAM for that app; returning Home resumes as normal.\n• Photos load at TV resolution, videos up to 1080p, muted. A slow network can delay the next photo/clip.",
       "• Khi app khác (YouTube, app TV…) che Home, GFrameTV dừng trình chiếu, tải ảnh/video và hiệu ứng, giải phóng RAM cho app đó; quay lại Home thì chạy tiếp bình thường.\n• Ảnh tải theo độ phân giải TV, video tối đa 1080p, tắt tiếng. Mạng chậm có thể làm ảnh/clip tiếp theo tới trễ.")},
   {tr("10. English sources, cert-style tracks & optional AI","10. Nguồn English, lộ trình chứng chỉ & AI tùy chọn"),
    tr("• English data is online/cache and updates without an APK. Sources: NGSL/TSL/NAWL 1.2 by Browne, Culligan & Phillips (CC BY-SA 4.0, derived selection shared alike); CEFR-J Wordlist 1.5 compiled by Yukio Tono, Tokyo University of Foreign Studies (free research/commercial use with citation); Tatoeba sentences (CC BY 2.0 FR, part CC0). Vietnamese meanings, grammar and reading are original.\n• IQ/EQ questions also update online/cache without an APK from iqeq-data/questions.json; every added row must name a verified open/free source and licence (see iqeq-data/LICENSES.md: IPIP public domain, Open Trivia DB CC BY-SA 4.0), with the built-in set as offline fallback.\n• TOEIC/TOEFL/IELTS tracks are gradual cert-style practice only — no official or copied exam questions, no score promise, not affiliated with ETS or IELTS partners.\n• Optional AI is off by default and no API key is embedded. A parent may configure an HTTPS endpoint/key (stored encrypted with Android Keystore, never in the APK/repo); generated/evaluated items must pass schema, answer, level and safety validation or the offline open-data pack is used. Adaptive AI questions (IQ/EQ) send only aggregate progress buckets (subject, target level, accuracy/streak) to the parent proxy/VPS AI team — never name or birth date — and fall back to the built-in/open packs on any failure.",
       "• Dữ liệu English tải online/cache, cập nhật không cần APK. Nguồn: NGSL/TSL/NAWL 1.2 của Browne, Culligan & Phillips (CC BY-SA 4.0, danh sách phái sinh chia sẻ cùng giấy phép); CEFR-J Wordlist 1.5 do Yukio Tono, Tokyo University of Foreign Studies biên soạn (dùng nghiên cứu/thương mại miễn phí kèm trích dẫn); câu Tatoeba (CC BY 2.0 FR, một phần CC0). Nghĩa tiếng Việt, ngữ pháp và đọc hiểu là nội dung gốc.\n• Câu hỏi IQ/EQ cũng cập nhật online/cache không cần APK từ iqeq-data/questions.json; mỗi câu thêm vào phải ghi nguồn mở/miễn phí đã kiểm chứng và giấy phép (xem iqeq-data/LICENSES.md: IPIP public domain, Open Trivia DB CC BY-SA 4.0), bộ câu trong app là dự phòng offline.\n• TOEIC/TOEFL/IELTS chỉ là lộ trình luyện tập kiểu chứng chỉ tăng dần — không dùng đề chính thức/sao chép, không hứa điểm, không liên kết ETS hay đối tác IELTS.\n• AI tùy chọn mặc định tắt và không nhúng API key. Phụ huynh có thể cấu hình endpoint HTTPS/key (lưu mã hóa bằng Android Keystore, không nằm trong APK/repo); câu AI tạo/chấm phải qua kiểm tra schema, đáp án, trình độ và an toàn, nếu không sẽ dùng gói dữ liệu mở offline.")},
   {tr("11. Create your own Cloudflare AI (optional)","11. Tự tạo Cloudflare AI (tùy chọn)"),
    tr("Each family uses its own free Cloudflare account/quota; no shared key is built into GFrameTV. There are two different QR codes:\nQR 1 - GET THE CODE (no expiry): On TV open Settings → Kids mode (admin PIN), then press “AI setup guide” right beside “AI questions (Cloudflare)”. Scan QR 1 with your phone to open the worker.js file directly:\n"+AI_WORKER_CODE_URL+"\nOn GitHub mobile, tap the copy icon for the file (or Raw, then Select all → Copy).\n1. On the phone/computer open dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World!, name it gframetv-ai-questions and Deploy.\n2. Open Edit code, select all, paste the copied worker.js code, then Deploy.\n3. Back in the Worker: Settings → Bindings → Add binding → Workers AI; set the variable name exactly to AI and save/deploy.\n4. Settings → Runtime variables and secrets → Add variable → Secret; name it DEVICE_TOKEN and invent a private pairing password of at least 16 characters. Never share it or put it in chat/GitHub.\n5. Copy the Worker address (https://gframetv-ai-questions.<your-subdomain>.workers.dev).\nQR 2 - PAIR WITH TV (5 minutes, same Wi-Fi): return to the TV setup screen and press “Worker ready - show QR 2”. Scan QR 2 with the phone, enter the Cloudflare Worker URL + DEVICE_TOKEN password, then Pair with TV. The TV checks /health first and only saves after success. AI questions carry a ✦ AI label in the question header and appear in about 1 of every 20 questions (every other IQ/EQ slot) when the cache has unused AI questions; the status line under the AI row in Kids mode shows pairing/fetch outcome, how many AI questions are on the TV and when the last AI question appeared. No AI provider API key is needed; if pairing/quota fails, offline/open questions still work.",
       "Mỗi gia đình dùng tài khoản/quota Cloudflare miễn phí riêng; GFrameTV không gắn sẵn khóa dùng chung. Có hai mã QR khác nhau:\nQR 1 - LẤY CODE (không hết hạn): Trên TV mở Cài đặt → Chế độ trẻ em (mật khẩu admin), rồi bấm “Hướng dẫn nhập AI” ngay cạnh “Câu hỏi AI (Cloudflare)”. Dùng điện thoại quét QR 1 để mở trực tiếp file worker.js:\n"+AI_WORKER_CODE_URL+"\nTrên GitHub điện thoại, bấm biểu tượng sao chép của file (hoặc Raw → Chọn tất cả → Sao chép).\n1. Trên điện thoại/máy tính mở dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World!, đặt tên gframetv-ai-questions rồi Deploy.\n2. Mở Edit code, chọn tất cả, dán code worker.js đã sao chép, rồi Deploy.\n3. Quay lại Worker: Settings → Bindings → Add binding → Workers AI; đặt tên biến đúng là AI rồi lưu/deploy.\n4. Settings → Runtime variables and secrets → Add variable → Secret; đặt tên DEVICE_TOKEN và tự nghĩ mật khẩu ghép nối riêng ít nhất 16 ký tự. Không chia sẻ mật khẩu, không đưa vào chat/GitHub.\n5. Sao chép địa chỉ Worker (https://gframetv-ai-questions.<subdomain-của-bạn>.workers.dev).\nQR 2 - GHÉP VỚI TV (5 phút, cùng Wi-Fi): quay lại màn hình thiết lập trên TV, bấm “Đã tạo Worker - hiện QR 2”. Dùng điện thoại quét QR 2, nhập đường dẫn Cloudflare Worker + mật khẩu DEVICE_TOKEN, rồi bấm Ghép nối với TV. TV kiểm tra /health trước, thành công mới lưu. Câu AI có nhãn ✦ Câu AI ở góc câu hỏi và xuất hiện khoảng 1/20 câu (cứ hai lượt IQ/EQ thì một lượt là câu AI) khi trong máy còn câu AI chưa dùng; dòng trạng thái ngay dưới mục AI trong Chế độ trẻ em cho biết ghép nối/tải thành công hay lỗi, số câu AI trong máy và lần gần nhất câu AI xuất hiện. Không cần API key của nhà cung cấp AI; ghép nối/quota lỗi thì câu hỏi offline/nguồn mở vẫn chạy.")},
   {tr("9. Safe uninstall","9. Gỡ cài đặt an toàn"),
    tr("• Use “Uninstall GFrameTV” in Settings: it first restores the stock launcher and turns off Home/screensaver, then opens the system uninstall screen.\n• Do not uninstall from the TV app list before restoring the stock launcher, or Home may be left with no launcher.",
       "• Hãy dùng nút “Gỡ GFrameTV” trong Cài đặt: app khôi phục launcher gốc, tắt Home/màn hình chờ trước, rồi mới mở màn hình gỡ của hệ thống.\n• Đừng gỡ thẳng từ danh sách app của TV trước khi khôi phục launcher gốc, kẻo Home không còn launcher nào.")},
  };
  for(String[] s:sections){
   TextView head=heading(s[0],17);head.setTextColor(LIME);
   LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);
   hp.topMargin=dp(14);box.addView(head,hp);
   TextView body=label(s[1],15,Color.WHITE);
   body.setLineSpacing(0,1.25f);
   LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);
   bp.topMargin=dp(4);box.addView(body,bp);
  }
  box.addView(label(tr("Use Up/Down to scroll · Back to close",
   "Dùng Lên/Xuống để cuộn · Back để đóng"),13,MUTED));
  ScrollView scroll=new ScrollView(this);scroll.addView(box);
  scroll.setId(View.generateViewId());
  scroll.setFocusable(true);scroll.setFocusableInTouchMode(true);
  scroll.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
  scroll.setOnKeyListener((v,code,ev)->{
   if(ev.getAction()!=android.view.KeyEvent.ACTION_DOWN)return false;
   int step=Math.max(dp(120),scroll.getHeight()*2/3);
   if(code==android.view.KeyEvent.KEYCODE_DPAD_DOWN
    ||code==android.view.KeyEvent.KEYCODE_PAGE_DOWN
    ||code==android.view.KeyEvent.KEYCODE_CHANNEL_DOWN){
    scroll.smoothScrollBy(0,step);return true;}
   if(code==android.view.KeyEvent.KEYCODE_DPAD_UP
    ||code==android.view.KeyEvent.KEYCODE_PAGE_UP
    ||code==android.view.KeyEvent.KEYCODE_CHANNEL_UP){
    scroll.smoothScrollBy(0,-step);return true;}
   return false;
  });
  LinearLayout outer=new LinearLayout(this);outer.setOrientation(1);
  outer.setPadding(dp(22),dp(14),dp(22),dp(14));
  outer.setClipChildren(false);outer.setClipToPadding(false);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  Button close=dialogHeader(outer,tr("Guide","Hướng dẫn"),dlg);
  outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  close.setNextFocusDownId(scroll.getId());
  scroll.setNextFocusUpId(close.getId());
  scroll.setNextFocusRightId(close.getId());
  dlg[0]=darkDialog().setView(outer).setCancelable(true).show();
  android.app.AlertDialog dlgShown=dlg[0];
  bloomDialog(dlgShown,scroll,outer);
  pinDialogHeader(close,scroll,box,outer);
  try{
   android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
   dlgShown.getWindow().setLayout((int)(dm.widthPixels*0.86),(int)(dm.heightPixels*0.9));
  }catch(Exception ignored){}
  scroll.requestFocus();
 }
 RadioButton radioRow(String text,boolean checked){
  RadioButton r=new RadioButton(this);r.setText(text);
  r.setTextColor(Color.WHITE);r.setTextSize(16);r.setChecked(checked);
  r.setFocusable(true);r.setPadding(dp(12),dp(4),dp(12),dp(4));
  // Dark row from the START, not only after losing focus: before,
  // unvisited rows were transparent on the light dialog and visited
  // rows turned PANEL, so moving down smeared a dark block behind.
  r.setBackground(box(PANEL));
  r.setButtonTintList(android.content.res.ColorStateList.valueOf(
   checked?CYAN:MUTED));
  r.setOnFocusChangeListener((x,has)->{
   x.setBackground(box(has?0xff16241a:PANEL));
   if(has)auroraOn(x,LIME);else auroraOff(x);});
  return r;
 }
 void launchApp(){
  if(sel<0||sel>=apps.size())return;
  AppEntry e=apps.get(sel);
  if(e.special){showingHidden=!showingHidden;refreshRow(null);return;}
  String effPkg=Kids.resolveEff(this,e.pkg);
  if(Kids.blocked(this,effPkg)){
   closeRow();
   android.content.Intent bi=new android.content.Intent(this,KidsBlock.class);
   // Grant key = resolved limited package (alias: tray pkg may
   // be an unlimited YouTube variant); launch_pkg = tapped app.
   bi.putExtra("pkg",effPkg);bi.putExtra("launch_pkg",e.pkg);
   startActivity(bi);return;}
  // Master toggle OFF opens limited apps by design; say so on
  // the tray instead of silently looking like a bypass.
  if(!Kids.enabled(this)&&Kids.limitMin(this,effPkg)!=0)
   Toast.makeText(this,tr("Kids limit is OFF","Giới hạn trẻ em đang TẮT"),
    Toast.LENGTH_SHORT).show();
  // Exact-expiry timer from the launch moment (Terry
  // 2026-12-29): a limited app locks in place at zero even if
  // it is never left; ticks keep the deadline current.
  if(!e.input)Kids.arm(this,e.pkg,false);
  getPreferences(0).edit().putString("tv_last",e.pkg)
   .putInt("tv_count_"+e.pkg,getPreferences(0).getInt("tv_count_"+e.pkg,0)+1).apply();
  closeRow();advance(1);launchedApp=true;
  if(e.input){launchInput(e);return;}
  try{
   android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_MAIN)
    .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
    .setComponent(e.comp).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
   startActivity(i);
  }catch(Exception ex){
   launchedApp=false;
   Toast.makeText(this,tr("Could not open ","Ch\u01b0a m\u1edf \u0111\u01b0\u1ee3c ")+e.label,Toast.LENGTH_SHORT).show();
  }
 }
 // Long-press menu over the tray: Pin/Unpin + Hide/Show, remote focusable.
 void openAppMenu(){
  if(!rowOpen||sel<0||sel>=apps.size())return;
  AppEntry e=apps.get(sel);if(e.special)return;
  closeAppMenu();menuOpen=true;pokeRow();fadeCaption(true,180);
  menuBox=new LinearLayout(this);menuBox.setOrientation(1);
  menuBox.setPadding(dp(22),dp(18),dp(22),dp(18));
  menuBox.setClipChildren(false);menuBox.setClipToPadding(false);
  GradientDrawable bg=box(0xf20a0f0c);bg.setStroke(dp(2),LIME);
  menuBox.setBackground(bg);menuBox.setElevation(dp(16));
  TextView title=label(e.label,15,LIME);title.setTypeface(Typeface.DEFAULT_BOLD);
  title.setGravity(Gravity.CENTER);title.setSingleLine(true);
  title.setEllipsize(android.text.TextUtils.TruncateAt.END);
  menuBox.addView(title,new LinearLayout.LayoutParams(dp(260),-2));
  menuBtns.clear();
  String pinLabel=e.pinned?tr("Unpin from front","B\u1ecf ghim kh\u1ecfi \u0111\u1ea7u khay")
   :tr("Pin to front","Ghim l\u00ean \u0111\u1ea7u khay");
  String hideLabel=e.input
   ?(e.hidden?tr("Show again","Hiện lại cổng")
     :tr("Hide input","Ẩn cổng khỏi khay"))
   :(e.hidden?tr("Show again","Hi\u1ec7n l\u1ea1i app")
     :tr("Hide app","\u1ea8n app kh\u1ecfi khay"));
  final int at=sel;
  // Draft after v2.5: the single external-input card lists every port in
  // its long-press menu (connected ones marked) so a specific port can
  // still be chosen when several are plugged in; OK alone auto-detects.
  if(e.input&&e.ports!=null&&e.ports.size()>1)
   for(AppEntry port:e.ports){
    final AppEntry pp=port;
    String mark=pp.inputId.equals(e.inputId)?"✓ ":"";
    String state=pp.connected?tr(" · connected"," · đã kết nối"):"";
    addMenuButton(mark+tr("Switch to ","Chuyển sang ")+pp.label+state,
     ()->{closeAppMenu();closeRow();advance(1);launchedApp=true;
      launchInput(e,pp.inputId,pp.inputType,pp.servicePkg,pp.label);},36);
   }
  addMenuButton(pinLabel,()->{sel=at;closeAppMenu();togglePin();});
  addMenuButton(hideLabel,()->{sel=at;closeAppMenu();toggleHide();});
  // Draft after v2.2: uninstall entry (never for GFrameTV itself; own
  // package is already excluded from the tray in loadApps, guard anyway).
  // Draft after v2.4: input shortcuts have no uninstall entry.
  if(!e.input&&!e.pkg.equals(getPackageName()))
   addMenuButton(tr("Uninstall app","G\u1ee1 c\u00e0i \u0111\u1eb7t app"),
    ()->{closeAppMenu();uninstallApp(e);});
  addMenuButton(tr("Cancel","Hu\u1ef7"),()->closeAppMenu());
  FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
  mp.bottomMargin=dp(150);
  if(playFrame!=null)playFrame.addView(menuBox,mp);
  menuBox.setAlpha(0f);menuBox.setTranslationY(dp(16));
  menuBox.animate().alpha(1f).translationY(0).setDuration(180).start();
  menuSel=0;paintMenu();
 }
 void addMenuButton(String text,Runnable action){addMenuButton(text,action,48);}
 void addMenuButton(String text,Runnable action,int heightDp){
  Button b=new Button(this);b.setText(text);
  b.setTextSize(heightDp<48?13:15);
  b.setTextColor(Color.WHITE);b.setAllCaps(false);
  b.setFocusable(true);b.setBackground(box(PANEL));
  b.setOnClickListener(v->action.run());
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(260),dp(heightDp));
  bp.topMargin=dp(8);menuBox.addView(b,bp);menuBtns.add(b);
 }
 void paintMenu(){
  for(int i=0;i<menuBtns.size();i++){
   Button b=menuBtns.get(i);boolean on=i==menuSel;
   b.setBackground(box(on?0xff16241a:PANEL));
   b.setTextColor(on?LIME:Color.WHITE);
   // Neon bloom + aurora on the selected menu button (shared animator
   // with the tray card behind it).
   if(on)auroraOn(b,LIME);else auroraOff(b);
   if(on&&!b.hasFocus())b.requestFocus();
  }
 }
 void moveMenu(int dir){
  if(menuBtns.isEmpty())return;
  menuSel=Math.max(0,Math.min(menuBtns.size()-1,menuSel+dir));
  paintMenu();pokeRow();
 }
 void closeAppMenu(){
  menuOpen=false;
  for(Button b:menuBtns)auroraOff(b);
  menuBtns.clear();
  if(menuBox!=null&&menuBox.getParent()!=null)
   ((android.view.ViewGroup)menuBox.getParent()).removeView(menuBox);
  menuBox=null;
  if(rowOpen&&sel<rowStrip.getChildCount())rowStrip.getChildAt(sel).requestFocus();
 }
 // Draft after v2.2: hand over to the system uninstall confirmation;
 // never uninstall silently. System apps: the system flow itself reports
 // they cannot be removed; only an intent failure toasts here.
 String uninstallLabel;
 void uninstallApp(AppEntry e){
  if(e==null||e.special||e.input||e.pkg.equals(getPackageName()))return;
  uninstallLabel=e.label;
  String[] actions={android.content.Intent.ACTION_DELETE,
   android.content.Intent.ACTION_UNINSTALL_PACKAGE};
  for(String a:actions){
   try{
    android.content.Intent i=new android.content.Intent(a,
     android.net.Uri.parse("package:"+e.pkg));
    i.putExtra(android.content.Intent.EXTRA_RETURN_RESULT,true);
    startActivityForResult(i,42);
    return;
   }catch(Exception ignored){}
  }
  uninstallLabel=null;
  Toast.makeText(this,tr("Could not open uninstall for ",
   "Kh\u00f4ng m\u1edf \u0111\u01b0\u1ee3c m\u00e0n h\u00ecnh g\u1ee1 c\u00e0i \u0111\u1eb7t cho ")
   +e.label,Toast.LENGTH_SHORT).show();
 }
 boolean isHomeHeld(){
  try{
   if(Build.VERSION.SDK_INT>=29){
    android.app.role.RoleManager rm=getSystemService(android.app.role.RoleManager.class);
    if(rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME))
     return rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
   }
   android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_MAIN)
    .addCategory(android.content.Intent.CATEGORY_HOME);
   android.content.pm.ResolveInfo ri=getPackageManager().resolveActivity(i,0);
   return ri!=null&&getPackageName().equals(ri.activityInfo.packageName);
  }catch(Exception ex){return false;}
 }
 String statusText(){
  boolean home=isHomeHeld();
  boolean saver=idleServiceOn()&&getPreferences(0).getBoolean("idle_on",true);
  boolean homeKey=saver&&getPreferences(0).getBoolean("home_to_gframe",true);
  return tr("Home ","Màn hình chính ")+(home?"✓":"✗")
   +" · "+tr("Screensaver ","Màn hình chờ ")+(saver?"✓ "+idleMinutes()+tr(" min"," phút"):"✗")
   +" · "+tr("Home button ","Nút Home ")+(homeKey?"✓":"✗");
 }
 boolean setupDone(){
  return isHomeHeld()&&idleServiceOn()
   &&getPreferences(0).getBoolean("idle_on",true)
   &&getPreferences(0).getBoolean("home_to_gframe",true)
   &&IdleWatcherService.hasUsage(this)
   &&android.provider.Settings.canDrawOverlays(this);
 }
 // Package the HOME intent resolves to ("" = chooser/none).
 // RoleManager.getRoleHolders is a hidden API, so resolve like
 // isHomeHeld does; ours is confirmed separately via isRoleHeld.
 String currentHomePkg(){
  try{
   android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_MAIN)
    .addCategory(android.content.Intent.CATEGORY_HOME);
   android.content.pm.ResolveInfo ri=getPackageManager().resolveActivity(i,0);
   if(ri==null||"android".equals(ri.activityInfo.packageName))return "";
   return ri.activityInfo.packageName;
  }catch(Exception ex){return "";}
 }
 void refreshStatus(){
  if(setupBtn==null)return;
  String cur=currentHomePkg();
  android.content.ComponentName stock=stockLauncher();
  String who;
  if(isHomeHeld()||getPackageName().equals(cur))
   who="GFrameTV Memories"+(setupDone()?" \u2713":"");
  else if(stock!=null&&stock.getPackageName().equals(cur))
   who=tr("Stock launcher","Trình mặc định gốc của máy");
  else if(cur!=null&&!cur.isEmpty()){
   try{who=String.valueOf(getPackageManager().getApplicationLabel(
    getPackageManager().getApplicationInfo(cur,0)));}
   catch(Exception e){who=cur;}
  }else who="";
  rowIcon(setupBtn,"launcher");
  setupBtn.setText(tr("Choose default launcher","Chọn Launcher mặc định")
   +(who.isEmpty()?"":": "+who));
 }
 // Terry 2026-12-28: the setup line becomes a launcher chooser.
 // GFrameTV Memories runs the existing one-tap ADB setup; the stock
 // launcher choice reuses the restore half of the uninstall flow
 // (restoreStockLauncher) without uninstalling. Back/Cancel changes
 // nothing. The radio + check mark show the current default.
 void chooseLauncherDialog(){
  boolean ours=isHomeHeld()||getPackageName().equals(currentHomePkg());
  android.content.ComponentName stock=stockLauncher();
  boolean stockCur=!ours&&stock!=null
   &&stock.getPackageName().equals(currentHomePkg());
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(14),dp(22),dp(14));
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  RadioButton gRow=radioRow("GFrameTV Memories"
   +(ours?" \u2713 "+tr("in use","đang dùng"):""),ours);
  gRow.setOnClickListener(x->{
   if(dlg[0]!=null)dlg[0].dismiss();adbExplain();});
  addRadioRow(box,gRow);
  RadioButton sRow=radioRow(tr("Stock launcher","Trình mặc định gốc của máy")
   +(stockCur?" \u2713 "+tr("in use","đang dùng"):""),stockCur);
  sRow.setOnClickListener(x->{
   if(dlg[0]!=null)dlg[0].dismiss();
   // Kids admin PIN set: changing launcher away needs the PIN.
   requireKidsPin(()->restoreStockLauncher(false),true);});
  addRadioRow(box,sRow);
  dlg[0]=darkDialog()
   .setTitle(tr("Choose default launcher","Chọn Launcher mặc định"))
   .setView(box)
   .setNegativeButton(tr("Cancel","Huỷ"),null).show();
  bloomDialog(dlg[0],box,box);
  (ours?gRow:stockCur?sRow:gRow).requestFocus();
 }
 void refreshHomeBtn(){refreshStatus();}
 void requestHome(){
  if(isHomeHeld()){refreshHomeBtn();
   Toast.makeText(this,tr("Already the home screen","\u0110\u00e3 l\u00e0 m\u00e0n h\u00ecnh ch\u00ednh"),Toast.LENGTH_SHORT).show();return;}
  if(Build.VERSION.SDK_INT>=29){
   try{
    android.app.role.RoleManager rm=getSystemService(android.app.role.RoleManager.class);
    if(rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)){
     startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),41);
     return;
    }
   }catch(Exception ignored){}
  }
  String[] actions={android.provider.Settings.ACTION_HOME_SETTINGS,
   android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS};
  for(String a:actions){
   try{startActivity(new android.content.Intent(a));return;}catch(Exception ignored){}
  }
  try{startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
   android.net.Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}
 }
 protected void onActivityResult(int req,int res,android.content.Intent data){
  super.onActivityResult(req,res,data);
  if(req==41)refreshStatus();
  if(req==43){ // back from uninstalling ourselves: still alive = cancelled
   if(selfUninstallPending)
    Toast.makeText(this,tr("Uninstall cancelled. The stock launcher is now the default; tap \u201cChoose default launcher\u201d and pick GFrameTV Memories if you want it as launcher again.",
     "Đã huỷ gỡ. Launcher gốc hiện là mặc định; bấm \u201cChọn Launcher mặc định\u201d rồi chọn GFrameTV Memories nếu muốn dùng lại làm launcher."),
     Toast.LENGTH_LONG).show();
   selfUninstallPending=false;
  }
  if(req==42){ // back from system uninstall: tray reloads, loadApps prunes
   // pin/hidden state of the removed package; if row already auto-closed,
   // next openRow() reloads anyway.
   if(res==RESULT_OK&&uninstallLabel!=null)
    Toast.makeText(this,tr("Uninstalled ","\u0110\u00e3 g\u1ee1 ")+uninstallLabel,
     Toast.LENGTH_SHORT).show();
   uninstallLabel=null;
   if(rowOpen){
    refreshRow(null,true);
    if(showingHidden&&hiddenList().isEmpty()){showingHidden=false;refreshRow(null);}
   }
  }
  if(!playing){refreshStatus();refreshIdleBtn();refreshDiag();}
 }
 // Home from anywhere inside GFrameTV (Terry 2026-12-30): the
 // accessibility Home intercept relaunches Main with CLEAR_TOP|
 // SINGLE_TOP, which only delivers onNewIntent when Main is already
 // in front - without this, pressing Home on the settings page did
 // nothing and the form stayed up. Every Main launch means "go
 // Home", so return to the slideshow (settings form, tray and app
 // menu all close). No valid album yet: stay on the form, there is
 // nothing to play.
 void goHomeSlideshow(){
  if(menuOpen)closeAppMenu();
  if(rowOpen)closeRow();
  if(qrOpen){closeQr();qrCovered=false;}
  dreamInfoOpen=false;
  if(!playing&&Album.valid(link))play();
 }
 protected void onNewIntent(android.content.Intent i){
  super.onNewIntent(i);setIntent(i);WakeHome.clear(this);
  goHomeSlideshow();
 }
 protected void onResume(){super.onResume();WakeHome.clear(this); // home-first window done
  // Foreground-only English data-pack check (throttled 6h).
  EnglishData.checkAsync(this,false,null);IqEqData.checkAsync(this);AiQuiz.checkAsync(this);
  // KidsBlock extension for the external input: reopen it now.
  if(getPreferences(0).getLong("kids_open_input_until",0)
    >System.currentTimeMillis()){
   getPreferences(0).edit().remove("kids_open_input_until").apply();
   h.postDelayed(()->{for(AppEntry c:loadInputs())
    if(c.input){launchedApp=true;launchInput(c);break;}},600);
   return;}
  if(qrCovered){qrCovered=false;form("",qrDraft);return;}
  if(playing&&worker==null&&!link.isEmpty()){play();return;}
  if(rowOpen||formFocus!=null)startAurora();
  if(playing&&clock!=null){h.removeCallbacks(clockTick);updateClock();h.postDelayed(clockTick,20000);}
  if(!playing){refreshStatus();refreshIdleBtn();refreshDiag();}}
 protected void onPause(){
  // Old weak-TV rule (Terry 2026-12-28): Home covered by another app
  // (YouTube, TV app, Settings, screensaver) = stop EVERYTHING now, not
  // at onStop: slideshow worker, pager/album refresh, clip producer,
  // downloads, weather/tray threads, clock, halo animator; release
  // bitmaps/caches to yield RAM. onResume/onStart play() resumes.
  coverStop();
  super.onPause();
 }
 void coverStop(){
  tvSettingsBusy=false;
  EnglishData.cancel();IqEqData.cancel();AiEnglish.cancel();AiQuiz.cancel(); // no data downloads behind other apps
  h.removeCallbacks(clockTick);stopAurora();rowOpen=false;menuOpen=false;
  Thread w=weatherThread;weatherThread=null;if(w!=null)w.interrupt();
  Thread t=trayThread;trayThread=null;if(t!=null)t.interrupt();
  if(qrOpen){qrCovered=true;closeQr();if(pairThread!=null)pairThread.interrupt();}
  if(playing)cancel();else h.removeCallbacksAndMessages(null);
  // Release RAM for the foreground app: tray art/accent caches, tray
  // views, halo bitmap, retained photo bitmaps. Return Home reloads.
  artCache.clear();bannerPkgs.clear();accentCache.clear();trayCache=null;
  if(rowStrip!=null)rowStrip.removeAllViews();
  if(auroraBg!=null&&auroraBg.haloBmp!=null){auroraBg.haloBmp.recycle();auroraBg.haloBmp=null;auroraBg.cacheW=0;}
  if(formAurora!=null&&formAurora.haloBmp!=null){formAurora.haloBmp.recycle();formAurora.haloBmp=null;formAurora.cacheW=0;}
  if(screen!=null){
   if(screen.previous!=null&&screen.previous!=screen.current)screen.previous.recycle();
   screen.previous=null;
   if(screen.current!=null){screen.current.recycle();screen.current=null;}
  }
 }
 boolean dreamChosen(){
  try{
   String s=android.provider.Settings.Secure.getString(getContentResolver(),"screensaver_components");
   return s!=null&&s.contains(getPackageName())&&s.contains("Screensaver");
  }catch(Exception ex){return false;}
 }
 int idleMinutes(){int m=getPreferences(0).getInt("idle_minutes",10);return m>0?m:10;}
 boolean idleServiceOn(){
  try{
   String s=android.provider.Settings.Secure.getString(getContentResolver(),
    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
   return s!=null&&s.contains(getPackageName())&&s.contains("IdleService");
  }catch(Exception ex){return false;}
 }
 void refreshDreamBtn(){refreshStatus();}
 void refreshIdleBtn(){
  rowIcon(idleBtn,"screensaver");
  if(idleBtn==null)return;
  idleBtn.setText(tr("Set screensaver time: ","Thiết lập thời gian màn hình chờ: ")
   +idleMinutes()+tr(" minutes"," phút"));
 }
 android.content.Intent act(String a){return new android.content.Intent(a);}
 android.content.Intent actPkg(String a){
  return new android.content.Intent(a,android.net.Uri.parse("package:"+getPackageName()));}
 android.content.Intent comp(String pkg,String cls){
  return new android.content.Intent().setComponent(new android.content.ComponentName(pkg,cls));}
 // Try each settings intent in order; Toast + diagnostics record which one
 // the TV accepted, so a silently-closing Xiaomi settings page is visible.
 void openSettingsChain(String what,android.content.Intent[] intents,String[] labels){
  for(int i=0;i<intents.length;i++){
   try{
    if(getPackageManager().resolveActivity(intents[i],0)==null)continue;
    startActivity(intents[i]);
    lastPermResult=what+" -> "+labels[i];
    Toast.makeText(this,tr("Opened: ","\u0110\u00e3 m\u1edf: ")+labels[i],Toast.LENGTH_LONG).show();
    refreshDiag();return;
   }catch(Exception ignored){}
  }
  lastPermResult=what+" -> "+tr("TV blocked every page","TV ch\u1eb7n m\u1ecdi trang");
  Toast.makeText(this,tr("TV would not open this page. Use TV Settings > Apps > GFrameTV Memories > special access.",
   "TV kh\u00f4ng m\u1edf \u0111\u01b0\u1ee3c trang n\u00e0y. V\u00e0o C\u00e0i \u0111\u1eb7t TV > \u1ee8ng d\u1ee5ng > GFrameTV Memories > quy\u1ec1n \u0111\u1eb7c bi\u1ec7t."),
   Toast.LENGTH_LONG).show();
  refreshDiag();
 }
 void openUsageSettings(){
  openSettingsChain(tr("usage access","quy\u1ec1n s\u1eed d\u1ee5ng"),
   new android.content.Intent[]{
    act(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS),
    actPkg(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS),
    comp("com.android.settings","com.android.settings.Settings$UsageAccessSettingsActivity"),
    comp("com.android.settings","com.android.settings.UsageAccessSettings"),
    comp("com.android.settings","com.android.settings.applications.UsageAccessSettings"),
    comp("com.xiaomi.mitv.settings","com.xiaomi.mitv.settings.entry.MainActivity"),
    comp("com.xiaomi.mitv.settings","com.xiaomi.mitv.settings.MainActivity"),
    act(android.provider.Settings.ACTION_SECURITY_SETTINGS),
    actPkg(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
    act(android.provider.Settings.ACTION_SETTINGS)},
   new String[]{"Usage access","Usage access (app)","UsageAccessSettingsActivity",
    "UsageAccessSettings","applications.UsageAccessSettings","Xiaomi Settings",
    "Xiaomi Settings (main)","Security settings","App details","TV Settings"});
 }
 void openOverlaySettings(){
  openSettingsChain(tr("overlay","v\u1ebd \u0111\u00e8"),
   new android.content.Intent[]{
    actPkg(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    act(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    comp("com.android.settings","com.android.settings.Settings$ManageOverlaySettingsActivity"),
    comp("com.android.settings","com.android.settings.applications.ManageOverlaySettings"),
    comp("com.android.settings","com.android.settings.Settings$DrawOverlaySettingsActivity"),
    comp("com.xiaomi.mitv.settings","com.xiaomi.mitv.settings.entry.MainActivity"),
    comp("com.xiaomi.mitv.settings","com.xiaomi.mitv.settings.MainActivity"),
    actPkg(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
    act(android.provider.Settings.ACTION_SETTINGS)},
   new String[]{"Draw over apps (app)","Draw over apps","ManageOverlaySettingsActivity",
    "applications.ManageOverlaySettings","DrawOverlaySettingsActivity","Xiaomi Settings",
    "Xiaomi Settings (main)","App details","TV Settings"});
 }
 void openAccessibilitySettings(){
  openSettingsChain(tr("accessibility","tr\u1ee3 n\u0103ng"),
   new android.content.Intent[]{
    act(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),
    comp("com.android.settings","com.android.settings.Settings$AccessibilitySettingsActivity"),
    comp("com.android.settings","com.android.settings.accessibility.AccessibilitySettingsActivity"),
    comp("com.android.settings","com.android.settings.AccessibilitySettings"),
    comp("com.xiaomi.mitv.settings","com.xiaomi.mitv.settings.entry.MainActivity"),
    comp("com.xiaomi.mitv.settings","com.xiaomi.mitv.settings.MainActivity"),
    actPkg(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
    act(android.provider.Settings.ACTION_SETTINGS)},
   new String[]{"Accessibility","AccessibilitySettingsActivity",
    "accessibility.AccessibilitySettingsActivity","AccessibilitySettings","Xiaomi Settings",
    "Xiaomi Settings (main)","App details","TV Settings"});
 }
 void openDreamSettings(){
  String[] actions={android.provider.Settings.ACTION_DREAM_SETTINGS,
   android.provider.Settings.ACTION_SETTINGS};
  for(String a:actions){
   try{startActivity(new android.content.Intent(a));return;}catch(Exception ignored){}
  }
 }

 // --- In-app ADB: one automatic setup (home + screensaver + Home key) ---
 void adbExplain(){
  String title=tr("Choose default launcher","Chọn Launcher mặc định");
  String body=tr("One tap does everything Xiaomi settings block: set GFrameTV as the home screen, enable accessibility so the Home button returns here and the idle screensaver runs, and grant usage-access + overlay. GFrameTV connects to this TV itself (127.0.0.1) over ADB."
    +"\n\nBefore the first run, turn on ADB debugging on the TV: Settings > About (tap the build/model line repeatedly if needed) > Developer options > ADB debugging / USB debugging. The TV will show an \u201cAllow debugging\u201d prompt once \u2014 choose Allow (tick \u201calways allow\u201d if shown). The connection is local only; no data leaves the TV.",
    "Một lần bấm tự động làm hết: đặt GFrameTV làm launcher mặc định, bật màn hình chờ và nút Home, cấp quyền cần thiết. GFrameTV kết nối tới chính TV này (127.0.0.1) qua ADB."
    +"\n\nTrước lần đầu, bật gỡ lỗi ADB trên TV: Cài đặt > Giới thiệu (bấm liên tục vào dòng phiên bản/mẫu máy nếu cần) > Tùy chọn nhà phát triển > Gỡ lỗi ADB / Gỡ lỗi USB. TV sẽ hiện hộp \u201cCho phép gỡ lỗi\u201d một lần \u2014 chọn Cho phép (tick \u201cluôn cho phép\u201d nếu có). Kết nối chỉ trong TV, không dữ liệu nào rời khỏi TV.");
  new android.app.AlertDialog.Builder(this).setTitle(title).setMessage(body)
   .setPositiveButton(tr("Run","Chạy"),(d,w)->adbRunAll())
   .setNegativeButton(tr("Later","Để sau"),null).show();
 }
 void adbRunAll(){
  String pkg="io.github.terry.gframetv.m";
  String[] cmds={
    "cmd package set-home-activity --user current '"+pkg+"/.Main'",
    "cmd role add-role-holder android.app.role.HOME "+pkg,
    "settings get secure enabled_accessibility_services",
    "cmd appops set "+pkg+" GET_USAGE_STATS allow",
    "cmd appops set "+pkg+" SYSTEM_ALERT_WINDOW allow"};
  Toast.makeText(this,tr("Setting up\u2026 approve the prompt if it appears","Đang thiết lập\u2026 hãy cho phép nếu TV hiện hộp hỏi"),Toast.LENGTH_LONG).show();
  LocalAdbM.run(this,cmds,result->h.post(()->{
   if(result.contains("ERROR")){adbDone(result);return;}
   String cur="";
   for(String line:result.split("\n")){line=line.trim();
    if(!line.startsWith("$")&&!line.isEmpty()&&!line.equals("null")
     &&!line.equals("Success")){cur=line;break;}}
   String comp=pkg+"/.IdleService";
   String next=cur.contains(comp)?cur:(cur.isEmpty()?comp:cur+":"+comp);
   LocalAdbM.run(this,new String[]{
    "settings put secure enabled_accessibility_services "+next,
    "settings put secure accessibility_enabled 1",
    "settings get secure enabled_accessibility_services",
    "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"},
    r2->h.post(()->adbDone(result+"\n"+r2)));
  }));
 }
 void adbDone(String result){
  boolean ok=!result.contains("ERROR");
  if(ok){
   getPreferences(0).edit().putBoolean("idle_on",true)
    .putBoolean("home_to_gframe",true).putBoolean("watcher_on",true).apply();
   IdleWatcherService.start(this);
  }
  refreshStatus();refreshIdleBtn();refreshDiag();
  String msg;
  if(!ok)msg=tr("Setup could not run. Turn on ADB debugging on the TV (Settings > Developer options) and approve the prompt, then tap again.\n\nDetails: ",
     "Chưa thiết lập được. Hãy bật gỡ lỗi ADB trên TV (Cài đặt > Tùy chọn nhà phát triển) và cho phép hộp hỏi, rồi bấm lại.\n\nChi tiết: ")+result;
  else if(statusText().contains("✗"))
   msg=tr("Setup ran, but something is still off: ","Đã chạy thiết lập, nhưng còn mục chưa bật: ")+statusText()
    +tr("\nTap once more; if it stays off, the details below help diagnose.\n\nDetails: ",
        "\nBấm thêm một lần; nếu vẫn chưa bật, phần chi tiết dưới đây giúp chẩn đoán.\n\nChi tiết: ")+result;
  else msg=tr("All set \u2713\n","Đã thiết lập xong \u2713\n")+statusText()
    +tr("\nPress Home from any app to return here; leave the remote idle and the screensaver starts by itself.",
        "\nBấm Home ở app nào cũng về đây; để yên remote, màn hình chờ tự chạy.");
  if(!ok||statusText().contains("✗"))msg+="\n\n"+diagText();
  new android.app.AlertDialog.Builder(this)
   .setTitle(tr("Choose default launcher","Chọn Launcher mặc định")).setMessage(msg)
   .setPositiveButton("OK",null).show();
 }

 // --- TV settings (Terry 2026-12-27, draft after v2.2; chain in draft
 // after v2.3; verified chain + ADB fallback in draft after v2.4) ---
 // Third settings line: opens the Android TV system Settings.
 // v2.3 tried ACTION_SETTINGS alone: failure toast on the MiTV-ASTR0.
 // v2.4 tried a resolve-checked chain but stopped at the first candidate
 // that did not throw - and Terry still could not enter Settings, so a
 // Xiaomi settings activity most likely starts and immediately finishes
 // (or opens behind us) without any exception: a false success. The old
 // permission chains never proved the Xiaomi component names either
 // (com.xiaomi.mitv.settings MainSettingsActivity/MainActivity were only
 // last-resort fallbacks behind specific pages), so no candidate here is
 // trusted on startActivity() alone any more:
 //  1) Each intent candidate is verified ~1s later against the real
 //     foreground package (accessibility/watcher). Still us -> next.
 //  2) If every intent fails verification, the in-app ADB channel
 //     (LocalAdbM, same as setup/uninstall) runs `am start ...` one
 //     candidate at a time - the shell can start non-exported settings
 //     activities - and each run is verified from the `am start` output
 //     plus the focused window (`dumpsys window windows`).
 //  3) The final toast and the diagnostics line name the last route
 //     tried and its error/focus, so the next TV test is conclusive.
 boolean tvSettingsBusy;long tvSettingsBusyAt;
 String foregroundNow(){
  String a=IdleService.foregroundPkg,b=IdleWatcherService.fgPkg;
  if(a!=null&&!a.isEmpty()&&!a.equals(getPackageName()))return a;
  if(b!=null&&!b.isEmpty()&&!b.equals(getPackageName()))return b;
  return "";
 }
 int settingsPkgRank(String pkg){
  if(pkg.contains("mitv")||pkg.contains("xiaomi"))return 0;
  if(pkg.equals("com.android.tv.settings"))return 1;
  if(pkg.equals("com.android.settings"))return 3;
  return 2;
 }
 // Terry 2026-12-28 v2.7 photo: settings packages on his TV are
 // com.xiaomi.mitv.settings (MiTVSettings3, priv-app) and
 // com.android.providers.settings (no UI - exclude). ACTION_SETTINGS
 // resolves to nothing on Xiaomi firmware; the real entry is an
 // activity like .entry.MainActivity that declares no settings
 // action and may not be exported, so enumerate each settings
 // package's activities, rank entry/main ones, and start them
 // explicitly (intent first, shell ADB for non-exported).
 boolean isSettingsUiPkg(String pkg){
  return pkg!=null&&pkg.toLowerCase().contains("settings")
   &&!pkg.contains(".providers.")&&!pkg.endsWith(".providers.settings")
   &&!pkg.equals(getPackageName());
 }
 // Terry 2026-12-31 photo: Cài đặt TV landed on "User Manual".
 // The settings package's leanback/launch entry can be its manual/
 // help page, so manual/help/guide activities (by class or label)
 // are never a settings entry, and a cached one is invalidated.
 static boolean isManualHelpName(String s){
  if(s==null)return false;
  String n=s.toLowerCase().replace("_","").replace("-","")
   .replace(" ","");
  return n.contains("usermanual")||n.contains("manual")
   ||n.contains("helpactivity")||n.contains(".help.")
   ||n.endsWith("help")||n.contains("guideactivity")
   ||n.contains("instruction")||n.contains("tutorial")
   ||n.contains("faq")||s.contains("说明书")
   ||s.contains("使用手册")||s.contains("帮助")
   ||s.toLowerCase().contains("hướng dẫn");
 }
 static int settingsActRank(String cls){
  String n=cls.toLowerCase();
  if(isManualHelpName(cls))return 99;
  if(n.contains("fallbackhome"))return 99;
  if(n.endsWith(".entry.mainactivity"))return 0;
  if(n.contains("mainsettings"))return 1;
  if(n.endsWith(".mainactivity"))return 2;
  if(n.endsWith(".settingsactivity"))return 3;
  if(n.contains(".entry."))return 4;
  if(n.contains("settingshome")||n.contains("homeactivity"))return 5;
  if(n.contains("main"))return 6;
  if(n.contains("settings"))return 7;
  return 20;
 }
 java.util.List<String> tvSettingsPkgs=new ArrayList<>();
 java.util.List<String> tvSettingsLaunchComps=new ArrayList<>();
 // Generic across TV brands (draft after v2.6, Terry: wide release).
 // HomeTV reference (strings/manifest only, no code copied): it carries
 // android.settings.SETTINGS, com.xiaomi.mitv.settings,
 // com.xiaomi.mitv.settings.WIFI_SETTINGS and
 // getLeanbackLaunchIntentForPackage - i.e. the standard action aimed
 // at the vendor settings package / its leanback entry, no secret
 // route. So discovery, not brand hardcoding, is the answer: query
 // PackageManager for every activity that claims the settings actions,
 // enumerate every installed *settings* package and its launch entry,
 // try each explicitly with foreground verification, then ADB
 // discovery as fallback. Works on Xiaomi/Google/TCL/Sony/... alike.
 java.util.List<String> tvSettingsCands=new ArrayList<>();
 void addSettingsCand(java.util.List<android.content.Intent> cands,
  java.util.List<String> labels,android.content.Intent it,String label){
  android.content.ComponentName cn=it.getComponent();
  String key=cn!=null?cn.flattenToString()
   :it.getAction()+"|"+it.getPackage();
  for(android.content.Intent e:cands){
   android.content.ComponentName ec=e.getComponent();
   String ek=ec!=null?ec.flattenToString():e.getAction()+"|"+e.getPackage();
   if(ek.equals(key))return;
  }
  cands.add(it);labels.add(label);
 }
 void openTvSettings(){
  // Draft 2026-12-31 (Terry): intermittent hang on Xiaomi loading
  // circle. Cause: the old verified chain launched candidate after
  // candidate (launch entry, leanback entry, entry.MainActivity,
  // ranked activities...) every 2.5s whenever foreground detection
  // lagged, re-launching Settings while it was still loading and
  // resetting it to the spinner; ADB dumpsys probes added load.
  // Now: ONE direct intent to the stock Settings main page,
  // discovered generically, launched once. No verify chain, no
  // probe, no re-launch. CLEAR_TOP|SINGLE_TOP brings the existing
  // Settings task forward and pops subpages back to its main page
  // (Back then steps inside Settings as usual).
  if(tvSettingsBusy&&System.currentTimeMillis()-tvSettingsBusyAt<6000)return;
  tvSettingsBusy=true;tvSettingsBusyAt=System.currentTimeMillis();
  android.content.pm.PackageManager pm=getPackageManager();
  android.content.Intent direct=null;String label="";
  // 1) Cached proven entry component.
  String cached=getPreferences(0).getString("tv_settings_comp","");
  if(cached!=null&&cached.contains("/")){
   String[] cp=cached.split("/",2);
   String cls=cp[1].startsWith(".")?cp[0]+cp[1]:cp[1];
   if(settingsActRank(cls)<=2&&pkgExists(cp[0])){
    direct=comp(cp[0],cls);label="cached "+cached;
   }else getPreferences(0).edit().remove("tv_settings_comp").apply();
  }
  // 2) Launch/leanback entry of the best-ranked installed settings
  // package (generic discovery: Xiaomi/Google/TCL/Sony/...).
  if(direct==null){
   java.util.List<String> spkgs=new ArrayList<>();
   try{
    for(android.content.pm.PackageInfo pi:pm.getInstalledPackages(0))
     if(isSettingsUiPkg(pi.packageName))spkgs.add(pi.packageName);
   }catch(Exception ignored){}
   spkgs.sort((a,b)->settingsPkgRank(a)-settingsPkgRank(b));
   tvSettingsPkgs=new ArrayList<>(spkgs);
   for(String pkg:spkgs){
    // Enumerate the package's activities and take the best-ranked
    // real settings main/entry page. The leanback/launch entry is
    // only a candidate when it is not manual/help (on Terry's TV
    // it opened User Manual) and ranks as an entry/main page.
    String bestCls=null;int bestRank=99;
    try{
     android.content.pm.PackageInfo pi=pm.getPackageInfo(pkg,
      android.content.pm.PackageManager.GET_ACTIVITIES);
     if(pi.activities!=null)
      for(android.content.pm.ActivityInfo ai:pi.activities){
       if(!ai.enabled)continue;
       CharSequence lb=ai.loadLabel(pm);
       if(isManualHelpName(ai.name)
        ||(lb!=null&&isManualHelpName(lb.toString())))continue;
       int r=settingsActRank(ai.name);
       if(r<bestRank){bestRank=r;bestCls=ai.name;}
      }
    }catch(Exception ignored){}
    if(bestCls==null||bestRank>7){
     android.content.Intent li=pm.getLeanbackLaunchIntentForPackage(pkg);
     if(li==null)li=pm.getLaunchIntentForPackage(pkg);
     if(li!=null&&li.getComponent()!=null
      &&settingsActRank(li.getComponent().getClassName())<=2){
      bestCls=li.getComponent().getClassName();
      bestRank=settingsActRank(bestCls);
     }else bestCls=null;
    }
    if(bestCls!=null){
     direct=comp(pkg,bestCls);
     label="entry "+direct.getComponent().flattenToString();break;
    }
   }
  }
  // 3) Whatever claims the standard settings action.
  if(direct==null){
   try{
    android.content.pm.ResolveInfo ri=pm.resolveActivity(
     act(android.provider.Settings.ACTION_SETTINGS),0);
    if(ri!=null&&ri.activityInfo!=null
     &&!ri.activityInfo.packageName.equals(getPackageName())
     &&!ri.activityInfo.packageName.equals("android")
     &&settingsActRank(ri.activityInfo.name)<=7){
     direct=comp(ri.activityInfo.packageName,ri.activityInfo.name);
     label="ACTION_SETTINGS "+direct.getComponent().flattenToString();
    }
   }catch(Exception ignored){}
  }
  if(direct!=null){
   direct.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
    |android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
    |android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
   try{
    startActivity(direct);
    android.content.ComponentName cn=direct.getComponent();
    if(cn!=null&&settingsActRank(cn.getClassName())<=2)
     getPreferences(0).edit().putString("tv_settings_comp",
      cn.getPackageName()+"/"+cn.getClassName()).apply();
    lastPermResult=tr("TV settings","Cài đặt TV")+" -> "+label;
    refreshDiag();return;
   }catch(Exception e){
    // Non-exported entry: one ADB am start of the same component,
    // no dumpsys probe and no further candidates.
    String c=direct.getComponent().flattenToString();
    lastPermResult=tr("TV settings","Cài đặt TV")+" -> ADB "+c;
    LocalAdbM.run(this,new String[]{
     "am start -f 0x34000000 -n "+c},r->h.post(()->{
      if(r.contains("ERROR")){
       tvSettingsBusy=false;
       Toast.makeText(this,tr("Could not open TV settings.",
        "Không mở được Cài đặt TV."),Toast.LENGTH_LONG).show();
      }
      refreshDiag();
     }));
    return;
   }
  }
  // Nothing discovered: plain standard action once, then give up
  // with a toast instead of hanging.
  try{
   startActivity(act(android.provider.Settings.ACTION_SETTINGS)
    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
   lastPermResult=tr("TV settings","Cài đặt TV")+" -> ACTION_SETTINGS";
  }catch(Exception e){
   tvSettingsBusy=false;
   lastPermResult=tr("TV settings","Cài đặt TV")+" -> "
    +tr("no handler","không có trang nào nhận");
   Toast.makeText(this,tr("Could not open TV settings.",
    "Không mở được Cài đặt TV."),Toast.LENGTH_LONG).show();
  }
  refreshDiag();
 }
 boolean pkgExists(String pkg){
  try{getPackageManager().getPackageInfo(pkg,0);return true;}
  catch(Exception e){return false;}
 }

 // --- Uninstall GFrameTV (Terry 2026-12-27, draft after v2.2) ---
 // Restore the stock launcher FIRST over the in-app ADB channel, verify
 // the HOME role really moved, only then open the system uninstall flow
 // for our own package. Any failure rolls back and does not uninstall.
 void uninstallSelfExplain(){
  new android.app.AlertDialog.Builder(this)
   .setTitle(tr("Uninstall GFrameTV","Gỡ GFrameTV"))
   .setMessage(tr("GFrameTV will first hand the default-launcher role back to the TV's stock launcher and turn off the Home-button intercept and screensaver, then open the system uninstall screen. Nothing is removed until you confirm there.",
    "GFrameTV sẽ trả vai trò launcher mặc định về launcher gốc của TV và tắt chặn nút Home + màn hình chờ trước, rồi mới mở màn hình gỡ cài đặt của hệ thống. Chưa có gì bị xoá cho tới khi bạn xác nhận ở màn hình đó."))
   .setPositiveButton(tr("Restore and uninstall","Khôi phục rồi gỡ"),
    (d,w)->uninstallSelfRun())
   .setNegativeButton(tr("Cancel","Huỷ"),null).show();
 }
 // Stock launcher = a HOME activity that is not us; prefer the known
 // Xiaomi/Google TV launchers, then any system app, then anything else.
 android.content.ComponentName stockLauncher(){
  try{
   android.content.Intent i=new android.content.Intent(
    android.content.Intent.ACTION_MAIN)
    .addCategory(android.content.Intent.CATEGORY_HOME);
   java.util.List<android.content.pm.ResolveInfo> all=
    getPackageManager().queryIntentActivities(i,0);
   String[] pref={"com.mitv.tvhome","com.xiaomi.mitv.tvhome",
    "com.xiaomi.tvhome","com.google.android.tvlauncher",
    "com.google.android.leanbacklauncher"};
   android.content.pm.ResolveInfo best=null;int bestRank=99;
   for(android.content.pm.ResolveInfo ri:all){
    String p=ri.activityInfo.packageName;
    if(p.equals(getPackageName()))continue;
    int rank=50;
    for(int k=0;k<pref.length;k++)if(pref[k].equals(p))rank=k;
    if(rank==50&&(ri.activityInfo.applicationInfo.flags
     &android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0)rank=10;
    if(rank<bestRank){bestRank=rank;best=ri;}
   }
   if(best==null)return null;
   return new android.content.ComponentName(
    best.activityInfo.packageName,best.activityInfo.name);
  }catch(Exception e){return null;}
 }
 // Lines of one command's output inside a LocalAdbM result ("$ cmd" echoes).
 String adbSection(String result,String cmdStart){
  StringBuilder sb=new StringBuilder();boolean in=false;
  for(String line:result.split("\n")){
   if(line.startsWith("$ ")){in=line.startsWith("$ "+cmdStart);continue;}
   if(in)sb.append(line.trim()).append('\n');
  }
  return sb.toString().trim();
 }
 void restoreStockFail(String detail,boolean uninstallAfter){
  refreshStatus();refreshIdleBtn();
  new android.app.AlertDialog.Builder(this)
   .setTitle(uninstallAfter?tr("Uninstall GFrameTV","Gỡ GFrameTV")
    :tr("Choose default launcher","Chọn Launcher mặc định"))
   .setMessage((uninstallAfter?tr("The stock launcher could not be restored, so GFrameTV was NOT uninstalled and nothing was changed. Tap \u201cChoose default launcher\u201d and pick GFrameTV Memories once to grant ADB, then try again \u2014 or uninstall GFrameTV from TV settings instead (Android then returns to the stock launcher by itself).\n\nDetails: ",
     "Chưa khôi phục được launcher gốc nên GFrameTV CHƯA bị gỡ và không có gì thay đổi. Hãy bấm \u201cChọn Launcher mặc định\u201d rồi chọn GFrameTV Memories một lần để cấp ADB rồi thử lại \u2014 hoặc gỡ GFrameTV trong Cài đặt TV (Android sẽ tự về launcher gốc).\n\nChi tiết: ")
    :tr("The stock launcher could not be restored, so nothing was changed. Tap \u201cChoose default launcher\u201d and pick GFrameTV Memories once to grant ADB, then try again.\n\nDetails: ",
     "Chưa khôi phục được launcher gốc nên không có gì thay đổi. Hãy bấm \u201cChọn Launcher mặc định\u201d rồi chọn GFrameTV Memories một lần để cấp ADB rồi thử lại.\n\nChi tiết: "))+detail)
   .setPositiveButton("OK",null).show();
 }
 void openStockLauncher(android.content.ComponentName stock){
  try{
   android.content.Intent i=new android.content.Intent(
    android.content.Intent.ACTION_MAIN)
    .addCategory(android.content.Intent.CATEGORY_HOME)
    .setComponent(stock)
    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
     |android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
   startActivity(i);return;
  }catch(Exception ignored){}
  try{
   android.content.Intent i=getPackageManager()
    .getLaunchIntentForPackage(stock.getPackageName());
   if(i!=null){i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
    startActivity(i);return;}
  }catch(Exception ignored){}
  Toast.makeText(this,tr("Stock launcher is the default now; press Home to go there.",
   "Launcher gốc đã là mặc định; bấm Home để về đó."),
   Toast.LENGTH_LONG).show();
 }
 void uninstallSelfRun(){restoreStockLauncher(true);}
 // Shared by "Uninstall GFrameTV" (uninstallAfter=true) and the
 // "Stock launcher" choice in Choose default launcher (false: the
 // app stays installed, only the HOME role + intercept move back).
 void restoreStockLauncher(final boolean uninstallAfter){
  final String pkg=getPackageName();
  final android.content.ComponentName stock=stockLauncher();
  if(stock==null){
   restoreStockFail(tr("No other launcher found on this TV.",
    "Không tìm thấy launcher nào khác trên TV này."),uninstallAfter);return;
  }
  final String stockPkg=stock.getPackageName();
  final String stockComp=stockPkg+"/"+stock.getClassName();
  Toast.makeText(this,tr("Restoring the stock launcher\u2026",
   "Đang khôi phục launcher gốc\u2026"),Toast.LENGTH_LONG).show();
  // Step 1: move HOME to the stock launcher and read the state back.
  // Nothing else is touched yet, so a failure here changes nothing.
  LocalAdbM.run(this,new String[]{
   "cmd package set-home-activity --user current '"+stockComp+"'",
   "cmd role add-role-holder android.app.role.HOME "+stockPkg,
   "settings get secure enabled_accessibility_services",
   "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME",
   "cmd role get-role-holders android.app.role.HOME"},
   result->h.post(()->{
   String resolved=adbSection(result,"cmd package resolve-activity");
   String holders=adbSection(result,"cmd role get-role-holders");
   boolean moved=!result.contains("ERROR")
    &&resolved.contains(stockPkg)&&!resolved.contains(pkg)
    &&(holders.isEmpty()||holders.contains(stockPkg)
       ||holders.toLowerCase().contains("error")
       ||holders.toLowerCase().contains("unknown"))
    &&!isHomeHeld();
   if(!moved){
    // Best-effort rollback in case the role half-moved, then stop.
    LocalAdbM.run(this,new String[]{
     "cmd package set-home-activity --user current '"+pkg+"/.Main'",
     "cmd role add-role-holder android.app.role.HOME "+pkg},
     r2->h.post(()->restoreStockFail(result,uninstallAfter)));
    return;
   }
   // Step 2: HOME is verified on the stock launcher; now switch off
   // our accessibility service (keep other apps' services untouched).
   String cur=adbSection(result,"settings get secure");
   java.util.List<String> keep=new ArrayList<>();
   if(!cur.isEmpty()&&!cur.equals("null"))
    for(String s:cur.split(":"))if(!s.contains(pkg))keep.add(s);
   String[] off=keep.isEmpty()?new String[]{
     "settings delete secure enabled_accessibility_services",
     "settings put secure accessibility_enabled 0",
     "settings get secure enabled_accessibility_services"}
    :new String[]{
     "settings put secure enabled_accessibility_services "
      +String.join(":",keep),
     "settings get secure enabled_accessibility_services"};
   LocalAdbM.run(this,off,r2->h.post(()->{
    String after=adbSection(r2,"settings get secure");
    if(r2.contains("ERROR")||after.contains(pkg)){
     // Roll the HOME role back so the TV is exactly as before.
     LocalAdbM.run(this,new String[]{
      "cmd package set-home-activity --user current '"+pkg+"/.Main'",
      "cmd role add-role-holder android.app.role.HOME "+pkg},
      r3->h.post(()->restoreStockFail(result+"\n"+r2,uninstallAfter)));
     return;
    }
    // Restored + verified: stop our watcher/screensaver flags, then
    // hand over to the system uninstall confirmation for ourselves.
    getPreferences(0).edit().putBoolean("idle_on",false)
     .putBoolean("home_to_gframe",false)
     .putBoolean("watcher_on",false).apply();
    try{stopService(new android.content.Intent(this,IdleWatcherService.class));}
    catch(Exception ignored){}
    refreshStatus();refreshIdleBtn();
    if(!uninstallAfter){
     new android.app.AlertDialog.Builder(this)
      .setTitle(tr("Choose default launcher","Chọn Launcher mặc định"))
      .setMessage(tr("The stock launcher is the default now. GFrameTV's Home-button intercept and screensaver are off; the app and your album stay on the TV. Pick GFrameTV Memories here any time to switch back.",
       "Launcher gốc đã là mặc định. Chặn nút Home và màn hình chờ của GFrameTV đã tắt; app và album vẫn giữ nguyên trên TV. Chọn lại GFrameTV Memories ở đây bất cứ lúc nào để quay lại."))
      .setPositiveButton(tr("Go to stock launcher","Về launcher gốc"),
       (d,w)->openStockLauncher(stock))
      .setNegativeButton(tr("Stay here","Ở lại đây"),null).show();
     return;
    }
    selfUninstallPending=true;
    String[] actions={android.content.Intent.ACTION_DELETE,
     android.content.Intent.ACTION_UNINSTALL_PACKAGE};
    for(String a:actions){
     try{
      android.content.Intent i=new android.content.Intent(a,
       android.net.Uri.parse("package:"+pkg));
      i.putExtra(android.content.Intent.EXTRA_RETURN_RESULT,true);
      startActivityForResult(i,43);
      return;
     }catch(Exception ignored){}
    }
    selfUninstallPending=false;
    Toast.makeText(this,tr("Stock launcher restored, but the uninstall screen could not open. Uninstall GFrameTV from TV settings, or tap \u201cChoose default launcher\u201d and pick GFrameTV Memories to keep using it.",
     "Đã khôi phục launcher gốc nhưng không mở được màn hình gỡ. Hãy gỡ GFrameTV trong Cài đặt TV, hoặc bấm \u201cChọn Launcher mặc định\u201d rồi chọn GFrameTV Memories để dùng tiếp."),
     Toast.LENGTH_LONG).show();
   }));
  }));
 }

 String diagText(){
  long idle=(System.currentTimeMillis()-IdleService.lastInteraction)/1000;
  return tr("Diagnostics: accessibility ","Chẩn đoán: trợ năng ")
   +(idleServiceOn()?tr("on","đã bật"):tr("OFF","CHƯA bật"))
   +tr(" · service "," · dịch vụ ")+(IdleService.serviceAlive?tr("alive","đang chạy"):tr("not running","không chạy"))
   +tr(" · idle "," · chờ ")+idle+"s/"+(idleMinutes()*60)+"s"
   +tr(" · front app: "," · app phía trước: ")
   +(IdleService.foregroundPkg.isEmpty()?"?":IdleService.foregroundPkg)
   +tr(" · state: "," · trạng thái: ")+IdleService.blockReason
   +"\n"+tr("Home intercept: ","Chặn nút Home: ")+IdleService.homeInterceptCount
   +tr(" times · last key "," lần · phím gần nhất ")
   +(IdleService.lastKeyAt==0?"-":((System.currentTimeMillis()-IdleService.lastKeyAt)/1000)+"s")
   +tr(" · accessibility connected: "," · trợ năng đã kết nối: ")
   +(IdleService.serviceAlive?"✓":"✗")
   +tr(" · last key code "," · mã phím gần nhất ")+IdleService.lastKeyCode
   +tr(" · Recents (long Home): "," · App gần đây (giữ Home): ")+IdleService.recentsCount
   +"\n"+tr("Last event: ","Sự kiện gần nhất: ")
   +(IdleService.lastEventPkg.isEmpty()?"-":IdleService.lastEventPkg
     +"/"+IdleService.lastEventClass+" "
     +((System.currentTimeMillis()-IdleService.lastEventAt)/1000)+"s")
   +"\n"+tr("Watcher (no accessibility): ","Dịch vụ chờ (không trợ năng): ")
   +(IdleWatcherService.alive?tr("alive","đang chạy"):tr("not running","không chạy"))
   +tr(" · usage access "," · quyền sử dụng ")+(IdleWatcherService.hasUsage(this)?"✓":"✗")
   +tr(" · overlay "," · vẽ đè ")+(android.provider.Settings.canDrawOverlays(this)?"✓":"✗")
   +tr(" · front: "," · phía trước: ")
   +(IdleWatcherService.fgPkg.isEmpty()?"?":IdleWatcherService.fgPkg)
   +" · "+IdleWatcherService.reason
   +(lastPermResult.isEmpty()?"":"\n"+tr("Last permission page: ","Trang quyền gần nhất: ")+lastPermResult)
   +(LocalAdbM.lastResult.isEmpty()?"":"\nADB: "+LocalAdbM.lastResult);
 }
 void refreshDiag(){} // diagnostics only in the setup error dialog
 void refreshPermBtns(){refreshStatus();}
 void refreshHomeToggle(){refreshStatus();}
 java.net.Inet4Address lanAddress(){
  try{
   java.util.Enumeration<java.net.NetworkInterface> ifs=java.net.NetworkInterface.getNetworkInterfaces();
   java.net.Inet4Address fallback=null;
   while(ifs.hasMoreElements()){
    java.net.NetworkInterface ni=ifs.nextElement();
    if(!ni.isUp()||ni.isLoopback()||ni.isVirtual())continue;
    java.util.Enumeration<java.net.InetAddress> addrs=ni.getInetAddresses();
    while(addrs.hasMoreElements()){
     java.net.InetAddress a=addrs.nextElement();
     if(a instanceof java.net.Inet4Address&&a.isSiteLocalAddress()){
      if(ni.getName().startsWith("wlan"))return (java.net.Inet4Address)a;
      if(fallback==null)fallback=(java.net.Inet4Address)a;
     }
    }
   }
   return fallback;
  }catch(Exception e){return null;}
 }
 void closeQr(){
  qrOpen=false;
  PairServerTv ps=pairServer;pairServer=null;
  if(ps!=null)ps.close();
 }
 void qrPage(){
  qrDraft=link;
  java.net.Inet4Address addr=lanAddress();
  if(addr==null){form(tr("TV is not on Wi-Fi/LAN, cannot show QR pairing.",
   "TV chưa nối Wi-Fi/mạng LAN nên không hiện mã QR được."),qrDraft);return;}
  try{pairServer=new PairServerTv(addr,vi,Album::valid);}
  catch(Exception e){form(tr("Could not start QR pairing.","Không mở được ghép nối QR."),qrDraft);return;}
  qrOpen=true;playing=false;rowOpen=false;
  getWindow().getDecorView().setSystemUiVisibility(0);
  LinearLayout col=new LinearLayout(this);col.setOrientation(1);
  col.setGravity(Gravity.CENTER);col.setBackgroundColor(0xff050807);
  col.setPadding(dp(48),dp(32),dp(48),dp(32));
  col.addView(heading(tr("Scan to paste the album link","Quét mã để dán link album"),24));
  col.addView(label(tr("Point your phone camera at the code, paste the Google Photos shared album link, and send. Phone and TV must be on the same Wi-Fi.",
   "Đưa camera điện thoại vào mã, dán link chia sẻ album Google Photos rồi gửi. Điện thoại và TV phải cùng một Wi-Fi."),16,Color.WHITE));
  final io.nayuki.qrcodegen.QrCode qr=pairServer.qr();
  View qrView=new View(this){
   protected void onDraw(Canvas c){
    int n=qr.size,quiet=4,total=n+quiet*2;
    float cell=Math.min(getWidth(),getHeight())/(float)total;
    float ox=(getWidth()-cell*total)/2,oy=(getHeight()-cell*total)/2;
    Paint paint=new Paint();
    paint.setColor(Color.WHITE);
    c.drawRect(ox,oy,ox+cell*total,oy+cell*total,paint);
    paint.setColor(Color.BLACK);
    for(int y=0;y<n;y++)for(int x=0;x<n;x++)
     if(qr.getModule(x,y))
      c.drawRect(ox+(x+quiet)*cell,oy+(y+quiet)*cell,
       ox+(x+quiet+1)*cell+1,oy+(y+quiet+1)*cell+1,paint);
   }
  };
  int side=Math.min(getResources().getDisplayMetrics().heightPixels*55/100,dp(420));
  LinearLayout.LayoutParams qp=new LinearLayout.LayoutParams(side,side);
  qp.topMargin=dp(12);qp.bottomMargin=dp(12);col.addView(qrView,qp);
  col.addView(label(pairServer.url(),15,CYAN));
  final TextView count=label("",15,LIME);col.addView(count);
  col.addView(label(tr("Back to cancel","Bấm Back để huỷ"),14,MUTED));
  setContentView(col);
  final long deadline=System.currentTimeMillis()+PairServerTv.WINDOW_MS;
  final Runnable tick=new Runnable(){public void run(){
   if(!qrOpen)return;
   long left=deadline-System.currentTimeMillis();
   if(left<=0){closeQr();form(tr("QR pairing expired. Try again.",
    "Mã QR đã hết hạn. Hãy thử lại."),qrDraft);return;}
   long sec=(left+999)/1000;
   count.setText(tr("Expires in ","Hết hạn sau ")+(sec/60)+":"+(sec%60<10?"0":"")+(sec%60));
   h.postDelayed(this,500);
  }};
  h.post(tick);
  final PairServerTv server=pairServer;
  pairThread=new Thread(()->{
   String value=null;
   try{value=server.receive();}catch(Exception ignored){}
   final String got=value;
   h.post(()->{
    if(!qrOpen)return;
    closeQr();
    if(got!=null&&Album.valid(got)){
     getPreferences(0).edit().putString("album_v2",got).apply();
     rememberAlbum(got,"");
     link=got;progress="";screen=null;displayed="";play();
     android.widget.Toast.makeText(this,tr("Album link received ✓","Đã nhận link album ✓"),
      android.widget.Toast.LENGTH_LONG).show();
    }else form("",qrDraft);
   });
  });
  pairThread.setDaemon(true);pairThread.start();
 }
 View qrCodeView(io.nayuki.qrcodegen.QrCode qr){
  return new View(this){
   protected void onDraw(Canvas c){
    int n=qr.size,quiet=4,total=n+quiet*2;
    float cell=Math.min(getWidth(),getHeight())/(float)total;
    float ox=(getWidth()-cell*total)/2,oy=(getHeight()-cell*total)/2;
    Paint paint=new Paint();paint.setColor(Color.WHITE);
    c.drawRect(ox,oy,ox+cell*total,oy+cell*total,paint);
    paint.setColor(Color.BLACK);
    for(int y=0;y<n;y++)for(int x=0;x<n;x++)
     if(qr.getModule(x,y))
      c.drawRect(ox+(x+quiet)*cell,oy+(y+quiet)*cell,
       ox+(x+quiet+1)*cell+1,oy+(y+quiet+1)*cell+1,paint);}};
 }
 // Step 1 of AI setup (Terry 2026-12-31): QR 1 opens the
 // exact GitHub worker.js page on the phone so the parent can
 // copy the code. It never expires and needs no same Wi-Fi.
 // The 5-minute pairing server (QR 2) starts only after the
 // parent presses the ready button, so creating the Worker
 // cannot make the pairing QR expire.
 void aiSetupPage(){
  qrDraft=link;aiSetupOpen=true;playing=false;rowOpen=false;
  getWindow().getDecorView().setSystemUiVisibility(0);
  LinearLayout col=new LinearLayout(this);col.setOrientation(1);
  col.setGravity(Gravity.CENTER);col.setBackgroundColor(0xff050807);
  col.setPadding(dp(48),dp(24),dp(48),dp(24));
  col.addView(heading(tr("AI questions - Step 1: get worker.js",
   "Câu hỏi AI - Bước 1: lấy file worker.js"),24));
  LinearLayout row=new LinearLayout(this);row.setOrientation(0);
  row.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout left=new LinearLayout(this);left.setOrientation(1);
  left.setGravity(Gravity.CENTER);
  TextView qr1=label(tr("QR 1 · WORKER CODE","QR 1 · CODE WORKER"),17,LIME);
  qr1.setGravity(Gravity.CENTER);left.addView(qr1);
  int side=Math.min(getResources().getDisplayMetrics().heightPixels*48/100,dp(380));
  LinearLayout.LayoutParams qp=new LinearLayout.LayoutParams(side,side);
  qp.topMargin=dp(6);qp.bottomMargin=dp(8);
  left.addView(qrCodeView(io.nayuki.qrcodegen.QrCode.encodeText(
   AI_WORKER_CODE_URL,io.nayuki.qrcodegen.QrCode.Ecc.MEDIUM)),qp);
  TextView direct=label(AI_WORKER_CODE_URL,13,CYAN);
  direct.setGravity(Gravity.CENTER);left.addView(direct);
  row.addView(left,new LinearLayout.LayoutParams(0,-2,1.05f));
  LinearLayout right=new LinearLayout(this);right.setOrientation(1);
  right.setPadding(dp(36),0,0,0);
  TextView steps=label(tr(
   "1. Scan QR 1 with your phone. GitHub opens worker.js - tap its copy icon (or Raw → Select all → Copy).\n"
   +"2. Open dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World!; name it gframetv-ai-questions, then Deploy.\n"
   +"3. Edit code → select all → paste worker.js → Deploy.\n"
   +"4. Settings → Bindings → Add binding → Workers AI; variable name: AI.\n"
   +"5. Settings → Runtime variables and secrets → Add variable → Secret; name DEVICE_TOKEN, invent a pairing password of 16+ characters.\n"
   +"6. Copy the https://…workers.dev address, then press the button below for QR 2.",
   "1. Quét QR 1 bằng điện thoại. GitHub mở worker.js - bấm biểu tượng sao chép của file (hoặc Raw → Chọn tất cả → Sao chép).\n"
   +"2. Mở dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World!; đặt tên gframetv-ai-questions, rồi Deploy.\n"
   +"3. Edit code → chọn tất cả → dán worker.js → Deploy.\n"
   +"4. Settings → Bindings → Add binding → Workers AI; tên biến: AI.\n"
   +"5. Settings → Runtime variables and secrets → Add variable → Secret; tên DEVICE_TOKEN, tự nghĩ mật khẩu ghép nối từ 16 ký tự.\n"
   +"6. Sao chép địa chỉ https://…workers.dev, rồi bấm nút dưới đây để hiện QR 2."),15,Color.WHITE);
  steps.setLineSpacing(0,1.18f);right.addView(steps);
  Button next=action(tr("Worker ready - show QR 2 to pair",
   "Đã tạo Worker - hiện QR 2 để ghép nối"),LIME);
  next.setId(View.generateViewId());auroraRing(next,PANEL,LIME);
  next.setBackground(box(PANEL));
  next.setOnClickListener(x->{aiSetupOpen=false;aiQrPage();});
  LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(56));
  np.topMargin=dp(12);right.addView(next,np);
  TextView back=label(tr("Back to cancel · QR 1 never expires",
   "Bấm Back để huỷ · QR 1 không hết hạn"),13,MUTED);
  back.setGravity(Gravity.CENTER);right.addView(back);
  row.addView(right,new LinearLayout.LayoutParams(0,-2,1.25f));
  LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,0,1);
  col.addView(row,rp);
  setContentView(col);
  next.post(next::requestFocus);
 }
 // QR pairing for the Cloudflare AI-question Worker. Same
 // one-time LAN page as album pairing; phone sends Worker
 // URL + DEVICE_TOKEN, TV health-checks (no AI quota) and
 // only then stores the token encrypted via AiEnglish.
 void aiQrPage(){
  qrDraft=link;
  java.net.Inet4Address addr=lanAddress();
  if(addr==null){form(tr("TV is not on Wi-Fi/LAN, cannot show QR pairing.",
   "TV chưa nối Wi-Fi/mạng LAN nên không hiện mã QR được."),qrDraft);return;}
  try{pairServer=new PairServerTv(addr,vi,AiQuiz::pairValueOk,true);}
  catch(Exception e){form(tr("Could not start QR pairing.","Không mở được ghép nối QR."),qrDraft);return;}
  qrOpen=true;playing=false;rowOpen=false;
  getWindow().getDecorView().setSystemUiVisibility(0);
  LinearLayout col=new LinearLayout(this);col.setOrientation(1);
  col.setGravity(Gravity.CENTER);col.setBackgroundColor(0xff050807);
  col.setPadding(dp(48),dp(32),dp(48),dp(32));
  col.addView(heading(tr("AI questions - Step 2: scan QR 2 to pair","Câu hỏi AI - Bước 2: quét QR 2 để ghép nối"),24));
  col.addView(label(tr("QR 2 · PAIR WITH TV - scan with your phone (same Wi-Fi), enter the Cloudflare Worker URL and DEVICE_TOKEN password. Never enter an AI provider API key.",
   "QR 2 · GHÉP VỚI TV - quét bằng điện thoại (cùng Wi-Fi), nhập đường dẫn Cloudflare Worker và mật khẩu DEVICE_TOKEN. Không nhập API key của nhà cung cấp AI."),16,Color.WHITE));
  final io.nayuki.qrcodegen.QrCode qr=pairServer.qr();
  View qrView=new View(this){
   protected void onDraw(Canvas c){
    int n=qr.size,quiet=4,total=n+quiet*2;
    float cell=Math.min(getWidth(),getHeight())/(float)total;
    float ox=(getWidth()-cell*total)/2,oy=(getHeight()-cell*total)/2;
    Paint paint=new Paint();paint.setColor(Color.WHITE);
    c.drawRect(ox,oy,ox+cell*total,oy+cell*total,paint);
    paint.setColor(Color.BLACK);
    for(int y=0;y<n;y++)for(int x=0;x<n;x++)
     if(qr.getModule(x,y))
      c.drawRect(ox+(x+quiet)*cell,oy+(y+quiet)*cell,
       ox+(x+quiet+1)*cell+1,oy+(y+quiet+1)*cell+1,paint);}};
  int side=Math.min(getResources().getDisplayMetrics().heightPixels*55/100,dp(420));
  LinearLayout.LayoutParams qp=new LinearLayout.LayoutParams(side,side);
  qp.topMargin=dp(12);qp.bottomMargin=dp(12);col.addView(qrView,qp);
  col.addView(label(pairServer.url(),15,CYAN));
  final TextView count=label("",15,LIME);col.addView(count);
  col.addView(label(tr("Back to cancel","Bấm Back để huỷ"),14,MUTED));
  setContentView(col);
  final long deadline=System.currentTimeMillis()+PairServerTv.WINDOW_MS;
  final Runnable tick=new Runnable(){public void run(){
   if(!qrOpen)return;
   long left=deadline-System.currentTimeMillis();
   if(left<=0){closeQr();form(tr("QR pairing expired. Try again.",
    "Mã QR đã hết hạn. Hãy thử lại."),qrDraft);return;}
   long sec=(left+999)/1000;
   count.setText(tr("Expires in ","Hết hạn sau ")+(sec/60)+":"+(sec%60<10?"0":"")+(sec%60));
   h.postDelayed(this,500);}};
  h.post(tick);
  final PairServerTv server=pairServer;
  pairThread=new Thread(()->{
   String value=null;
   try{value=server.receive();}catch(Exception ignored){}
   final String got=value;
   if(got!=null&&AiQuiz.pairValueOk(got)){
    String[] f=got.split("\t",2);
    final boolean ok=AiQuiz.testPair(f[0].trim(),f[1].trim());
    h.post(()->{
     if(!qrOpen)return;closeQr();
     if(ok&&AiQuiz.configure(this,f[0].trim(),f[1].trim())){
      getPreferences(0).edit().remove("ai_quiz_checked").apply();
      AiQuiz.checkAsync(this);
      Toast.makeText(this,tr("AI questions paired \u2713","Đã ghép nối câu hỏi AI \u2713"),
       Toast.LENGTH_LONG).show();
     }else Toast.makeText(this,tr("Worker/token check failed - not saved. Check the Worker URL, DEVICE_TOKEN secret and /health.",
       "Kiểm tra Worker/mã thất bại - chưa lưu. Hãy kiểm tra địa chỉ Worker, secret DEVICE_TOKEN và /health."),
       Toast.LENGTH_LONG).show();
     form("",qrDraft);});
   }else h.post(()->{if(!qrOpen)return;closeQr();form("",qrDraft);});
  });
  pairThread.setDaemon(true);pairThread.start();
 }
 void dreamInfo(){
  dreamDraft=link;
  dreamInfoOpen=true;playing=false;rowOpen=false;
  getWindow().getDecorView().setSystemUiVisibility(0);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setFocusable(false);
  scroll.setBackgroundColor(0xff050807);
  scroll.setClipChildren(false);scroll.setClipToPadding(false);
  LinearLayout col=new LinearLayout(this);col.setOrientation(1);col.setGravity(Gravity.CENTER);
  col.setClipChildren(false);col.setClipToPadding(false);
  int pad=Math.max(dp(48),getResources().getDisplayMetrics().widthPixels/8);
  col.setPadding(pad,dp(40),pad,dp(40));scroll.addView(col);
  col.addView(heading(tr("Screensaver","M\u00e0n h\u00ecnh ch\u1edd"),24));
  boolean on=idleServiceOn();
  TextView state=label(on?tr("Status: on \u2713 \u00b7 photos after ","Tr\u1ea1ng th\u00e1i: \u0111\u00e3 b\u1eadt \u2713 \u00b7 \u1ea3nh hi\u1ec7n sau ")
    +idleMinutes()+tr(" minutes without remote use"," ph\u00fat kh\u00f4ng b\u1ea5m remote")
   :tr("Status: off","Tr\u1ea1ng th\u00e1i: ch\u01b0a b\u1eadt"),16,on?LIME:CYAN);
  col.addView(state);
  col.addView(label(tr(
   "When the remote is not used for the chosen time, GFrameTV shows your photos over any app, like a phone lock screen. Pressing any remote key returns to the app underneath, which continues as before. Photos never interrupt a playing video or music.",
   "Khi remote kh\u00f4ng \u0111\u01b0\u1ee3c b\u1ea5m trong th\u1eddi gian \u0111\u00e3 ch\u1ecdn, GFrameTV hi\u1ec7n \u1ea3nh c\u1ee7a b\u1ea1n tr\u00ean m\u1ecdi app, nh\u01b0 m\u00e0n h\u00ecnh kho\u00e1 \u0111i\u1ec7n tho\u1ea1i. B\u1ea5m b\u1ea5t k\u1ef3 n\u00fat n\u00e0o tr\u00ean remote s\u1ebd quay l\u1ea1i app b\u00ean d\u01b0\u1edbi, app ti\u1ebfp t\u1ee5c nh\u01b0 c\u0169. \u1ea2nh kh\u00f4ng bao gi\u1edd chen ngang video ho\u1eb7c nh\u1ea1c \u0111ang ph\u00e1t."),16,Color.WHITE));
  col.addView(label(tr(
   "To detect remote inactivity, Android requires enabling GFrameTV once in Accessibility settings. GFrameTV does not read screen content, text or passwords of other apps; it only notices remote key presses and which app is in front, and stores neither.",
   "\u0110\u1ec3 nh\u1eadn bi\u1ebft remote kh\u00f4ng \u0111\u01b0\u1ee3c b\u1ea5m, Android y\u00eau c\u1ea7u b\u1eadt GFrameTV m\u1ed9t l\u1ea7n trong c\u00e0i \u0111\u1eb7t Tr\u1ee3 n\u0103ng. GFrameTV kh\u00f4ng \u0111\u1ecdc n\u1ed9i dung m\u00e0n h\u00ecnh, v\u0103n b\u1ea3n hay m\u1eadt kh\u1ea9u c\u1ee7a app kh\u00e1c; app ch\u1ec9 nh\u1eadn bi\u1ebft ph\u00edm remote \u0111\u01b0\u1ee3c b\u1ea5m v\u00e0 app n\u00e0o \u0111ang \u1edf ph\u00eda tr\u01b0\u1edbc, v\u00e0 kh\u00f4ng l\u01b0u l\u1ea1i c\u1ea3 hai."),16,0xffd7e0da));
  col.addView(label(tr(
   "Steps: choose Enable below, find GFrameTV Memories in the list, turn it on, then press Back. On standard Android TVs you can also pick GFrameTV in the system screensaver settings.",
   "C\u00e1c b\u01b0\u1edbc: ch\u1ecdn B\u1eadt b\u00ean d\u01b0\u1edbi, t\u00ecm GFrameTV Memories trong danh s\u00e1ch, b\u1eadt l\u00ean, r\u1ed3i b\u1ea5m Back. Tr\u00ean TV Android chu\u1ea9n, b\u1ea1n c\u0169ng c\u00f3 th\u1ec3 ch\u1ecdn GFrameTV trong c\u00e0i \u0111\u1eb7t m\u00e0n h\u00ecnh ch\u1edd c\u1ee7a h\u1ec7 th\u1ed1ng."),16,0xffd7e0da));
  Button ok=action(on?tr("Open Accessibility settings","M\u1edf c\u00e0i \u0111\u1eb7t Tr\u1ee3 n\u0103ng")
   :tr("Enable screensaver","B\u1eadt m\u00e0n h\u00ecnh ch\u1edd"),Color.BLACK);
  ok.setId(View.generateViewId());
  GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{LIME,CYAN});
  grad.setCornerRadius(dp(CORNER_DP));ok.setBackground(grad);
  ok.setOnFocusChangeListener((x,has)->{GradientDrawable g=new GradientDrawable(
   GradientDrawable.Orientation.LEFT_RIGHT,new int[]{LIME,CYAN});g.setCornerRadius(dp(CORNER_DP));
   x.setBackground(g);if(has)auroraOn(x,CYAN);else auroraOff(x);});
  ok.setFocusable(true);
  ok.setOnClickListener(x->{getPreferences(0).edit().putBoolean("idle_on",true).apply();
   dreamInfoOpen=false;form("",dreamDraft);openAccessibilitySettings();});
  LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,dp(56));op.topMargin=dp(20);
  col.addView(ok,op);
  Button tv=action(tr("Open TV screensaver settings","M\u1edf c\u00e0i \u0111\u1eb7t m\u00e0n h\u00ecnh ch\u1edd c\u1ee7a TV"),CYAN);
  tv.setId(View.generateViewId());ring(tv,PANEL);tv.setBackground(box(PANEL));
  tv.setOnClickListener(x->{dreamInfoOpen=false;form("",dreamDraft);openDreamSettings();});
  LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(52));tp.topMargin=dp(9);
  col.addView(tv,tp);
  Button close=action(tr("Back","Quay l\u1ea1i"),Color.WHITE);
  close.setId(View.generateViewId());ring(close,PANEL);close.setBackground(box(PANEL));
  close.setOnClickListener(x->{dreamInfoOpen=false;form("",dreamDraft);});
  LinearLayout.LayoutParams cp2=new LinearLayout.LayoutParams(-1,dp(52));cp2.topMargin=dp(9);
  col.addView(close,cp2);
  ok.setNextFocusDownId(tv.getId());tv.setNextFocusUpId(ok.getId());
  tv.setNextFocusDownId(close.getId());close.setNextFocusUpId(tv.getId());
  setContentView(scroll);
  ok.post(ok::requestFocus);
 }
 public boolean dispatchKeyEvent(KeyEvent e){
  if(e.getAction()==KeyEvent.ACTION_DOWN)IdleService.poke();
  // Back debounce (Terry 2026-12-28): one physical Back must act
  // once - ignore the auto-repeat stream and any second Back
  // within 500ms, so holding/double Back cannot cascade
  // menu -> tray -> settings -> home in one press.
  if(e.getKeyCode()==KeyEvent.KEYCODE_BACK
    &&e.getAction()==KeyEvent.ACTION_DOWN){
   long now=System.currentTimeMillis();
   if(e.getRepeatCount()>0||now-lastBackHandledAt<500)return true;
   lastBackHandledAt=now;
  }
  // Home fallback for TVs that deliver the key to the app (normally
  // the accessibility intercept consumes it and relaunches Main,
  // handled in onNewIntent). Short press only, on release, so a
  // long press still belongs to Recents.
  if(e.getKeyCode()==KeyEvent.KEYCODE_HOME){
   if(e.getAction()==KeyEvent.ACTION_UP
     &&e.getEventTime()-e.getDownTime()<500)goHomeSlideshow();
   return true;
  }
  if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_A){
   e=new KeyEvent(e.getDownTime(),e.getEventTime(),e.getAction(),KeyEvent.KEYCODE_DPAD_CENTER,e.getRepeatCount());
  }
  if(aiSetupOpen&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_BACK){
   aiSetupOpen=false;form("",qrDraft);return true;}
  if(qrOpen&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_BACK){
   closeQr();form("",qrDraft);return true;}
  if(dreamInfoOpen&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_BACK){
   dreamInfoOpen=false;form("",dreamDraft);return true;}
  if(menuOpen){
   int k=e.getKeyCode();
   if(e.getAction()==KeyEvent.ACTION_DOWN){
    if(k==KeyEvent.KEYCODE_DPAD_UP){moveMenu(-1);return true;}
    if(k==KeyEvent.KEYCODE_DPAD_DOWN){moveMenu(1);return true;}
    if(k==KeyEvent.KEYCODE_BACK){closeAppMenu();pokeRow();return true;}
    if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER
       ||k==KeyEvent.KEYCODE_NUMPAD_ENTER){
     if(e.getRepeatCount()==0&&menuSel<menuBtns.size())menuBtns.get(menuSel).performClick();
     return true;
    }
    pokeRow();return true;
   }
   if(e.getAction()==KeyEvent.ACTION_UP)return true;
  }
  if(!playing&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_BACK
     &&Album.valid(link)&&(albumField==null||!albumField.hasFocus())){play();return true;}
  if(playing&&rowOpen&&e.getAction()==KeyEvent.ACTION_UP){
   int k=e.getKeyCode();
   if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER){
    h.removeCallbacks(okLong);
    if(!okLongFired&&okDownAt>0)launchApp();
    okDownAt=0;okLongFired=false;return true;
   }
  }
  if(playing&&e.getAction()==KeyEvent.ACTION_DOWN){
   int k=e.getKeyCode();
   if(rowOpen){
    // In tray Up=Left, Down=Right (Terry 2026-12-28); Back closes.
    if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_UP){moveSel(-1);return true;}
    if(k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_DPAD_DOWN){moveSel(1);return true;}
    if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER){
     if(e.getRepeatCount()==0){okDownAt=e.getEventTime();okLongFired=false;
      h.removeCallbacks(okLong);h.postDelayed(okLong,600);}
     pokeRow();return true;
    }
    if(k==KeyEvent.KEYCODE_BACK&&showingHidden){showingHidden=false;refreshRow(null);return true;}
    if(k==KeyEvent.KEYCODE_BACK){closeRow();return true;}
    if(k==KeyEvent.KEYCODE_MENU){closeRow();form("");return true;}
    pokeRow();return true;
   }
   if(k==KeyEvent.KEYCODE_DPAD_DOWN||k==KeyEvent.KEYCODE_DPAD_UP
     ||k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER){openRow();return true;}
   if(k==KeyEvent.KEYCODE_DPAD_RIGHT){advance(1);return true;}
   if(k==KeyEvent.KEYCODE_DPAD_LEFT){advance(-1);return true;}
   if(k==KeyEvent.KEYCODE_MENU){form("");return true;}
   if(k==KeyEvent.KEYCODE_BACK)return true;
  }
  return super.dispatchKeyEvent(e);
 }

 volatile String videoDiagnostic="",addressDiagnostic="";

 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 TextView label(String text,int size,int color){
 TextView t=new TextView(this); t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(6),0,dp(8));return t;
 }
 GradientDrawable box(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(CORNER_DP));return d;}
 final ThreadPoolExecutor places=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,
   new ArrayBlockingQueue<Runnable>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
 final BoundedLookup geocoder=new BoundedLookup();
 volatile String lastLookup="";
 volatile boolean resolving;
 void finishLookup(String msg){
  lastLookup=msg;addressDiagnostic=msg;resolving=false;
 }
 protected void onStop(){coverStop();super.onStop();}
 protected void onDestroy(){if(worker!=null)cancel();geocoder.close();places.shutdownNow();super.onDestroy();}
 // Weak TV (1-2GB): when the system asks for memory back while another
 // app is in front, drop the tray art cache and crossfade bitmap first;
 // under complete pressure also drop the retained current photo (Home
 // reloads on return instead of holding a full-screen bitmap for hours).
 public void onTrimMemory(int level){
  super.onTrimMemory(level);
  if(level>=TRIM_MEMORY_BACKGROUND){
   artCache.clear();bannerPkgs.clear();
   if(screen!=null&&screen.previous!=null&&screen.previous!=screen.current){
    screen.previous.recycle();screen.previous=null;
   }
   if(!rowOpen&&rowStrip!=null)rowStrip.removeAllViews();
  }
  if(level>=TRIM_MEMORY_COMPLETE&&screen!=null&&screen.current!=null){
   screen.current.recycle();screen.current=null;
  }
 }
 void cancel(){generation++;if(movie!=null){movie.stop();movie=null;}places.getQueue().clear();
 // Stop downloads NOW, not when the worker next checks the generation:
 // interrupt the photo-download executor (PhotoData checks the interrupt
 // between reads) and close the clip producer (interrupts it and closes
 // any in-flight video stream). Nothing keeps loading behind another app.
 ExecutorService net=activeNet;activeNet=null;if(net!=null)net.shutdownNow();
 ClipCache clips=activeClips;activeClips=null;if(clips!=null)clips.close();
 if(resolving){
  resolving=false;
  addressDiagnostic=tr("Lookup stopped when leaving playback","Đã dừng tra cứu khi rời trình chiếu");
 }
 if(screen!=null){
  // Free the crossfade bitmap; keep only the current photo so returning
  // Home is instant without reloading. One full-screen bitmap retained,
  // never two, while another app is in front.
  Bitmap old=screen.previous;screen.previous=null;
  if(old!=null&&old!=screen.current)old.recycle();
  screen.active=false;screen.index++;
 }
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
  // Lucky Star: exactly one at fresh app-process start
  // (normally TV boot/first open). Static process flag in
  // KidsQuiz prevents Settings/quiz reopen refills.
  KidsQuiz.ensureStarAtProcessStart(this);
  mode=getPreferences(0).getInt("mediaMode",0);
  panOnly=getPreferences(0).getBoolean("photo_pan_only",false);
  vi=getPreferences(0).getBoolean("vietnamese","vi".equals(Locale.getDefault().getLanguage()));
  Ota.auto(this,null);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  getWindow().setStatusBarColor(Color.BLACK);
  getWindow().setNavigationBarColor(Color.BLACK);
  if(getPreferences(0).getBoolean("watcher_on",true)
    ||Kids.anyLimit(this))IdleWatcherService.start(this);
  link=getPreferences(0).getString("album_v2","");
  playing=Album.valid(link);
  if(!playing)form("");
  // Boot-startup choice removed (Terry 2026-12-29): clear its
  // legacy prefs so an old HDMI/app choice can never fire again.
  // Boot Home return below is unaffected.
  getPreferences(0).edit().remove("boot_choice").remove("boot_pending")
   .remove("boot_done").remove("boot_app_pkg")
   .remove("boot_app_label").apply();
  // Boot language restore removed (Terry 2026-12-30): it did not
  // work reliably on his TV; a different approach will be found
  // later. Clear its legacy prefs so no parked guide can appear,
  // and clear boot_home_pending - we are Home again. The boot
  // Home return itself (BootReceiver + watchers) is kept.
  getPreferences(0).edit().remove("boot_home_pending")
   .remove("boot_locale_pending").remove("saved_system_locales")
   .remove("locale_attempt_boot").remove("locale_guide_target")
   .remove("locale_guide_written").remove("tv_language_comp").apply();
 }
 protected void onStart(){super.onStart();if(playing)play();}
 static final int CYAN=0xff00f4ff,LIME=0xffaeff62,MUTED=0xffabb5bd,PANEL=0xff101315;
 TextView albumField;
 public void onConfigurationChanged(android.content.res.Configuration config){
  super.onConfigurationChanged(config);
  if(!playing&&albumField!=null)form("",link);
 }
 TextView heading(String s,int size){
  TextView t=label(s,size,Color.WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);return t;
 }
 // Settings button with the icon pinned at one fixed left inset and
 // the text centred on the WHOLE button (Terry 2026-12-29, still
 // lệch in the v3.17 photo). A compound drawable cannot do this:
 // TextView centres icon+text as one group, so the icon column
 // moves with each label's length. Draw the icon manually, forced
 // to exactly 22x22dp at a 12dp left inset on every row (intrinsic
 // drawable sizes differ per icon, which also shifted centres).
 // Text padding must be SYMMETRIC (44dp both sides): the previous
 // 44 left / 12 right shifted every text centre 16dp right of the
 // button centre, so full rows, half rows and no-icon rows never
 // shared one centre line. Symmetric padding keeps the text centre
 // exactly on the button centre on every row, icon or not.
 class RowButton extends Button{
  android.graphics.drawable.Drawable rowIcon;
  RowButton(){super(Main.this);}
  void setRowIcon(android.graphics.drawable.Drawable d){
   rowIcon=d;setCompoundDrawables(null,null,null,null);
   setPadding(dp(44),0,dp(44),0);invalidate();
  }
  protected void onDraw(Canvas c){
   super.onDraw(c);
   if(rowIcon==null)return;
   int s=dp(22),left=dp(12),top=(getHeight()-s)/2;
   rowIcon.setBounds(left,top,left+s,top+s);rowIcon.draw(c);
  }
 }
 Button action(String s,int color){
  Button b=new RowButton();b.setAllCaps(false);b.setText(s);b.setTextColor(color);
  b.setTextSize(15);b.setBackgroundResource(android.R.drawable.list_selector_background);
  b.setGravity(Gravity.CENTER);b.setPadding(dp(16),0,dp(16),0);
  b.setIncludeFontPadding(false);
  b.setMinHeight(dp(52));return b;
 }
 // Terry 2026-12-29: playback mode + photo motion merged into one
 // "Chế độ chuyển ảnh" row cycling all 3x2 combinations (no dialog).
 // mediaMode (0 photos, 1 shuffle, 2 videos) and photo_pan_only
 // prefs are unchanged, so existing settings carry over.
 String[] modeNames(){
  return new String[]{tr("Photos only","Chỉ hình"),
   tr("Shuffle photos and videos","Hình và video ngẫu nhiên"),
   tr("Videos only","Chỉ video")};
 }
 void rowIcon(Button b,String name){
  if(!(b instanceof RowButton))return;
  int id=getResources().getIdentifier("row_"+name,"drawable",getPackageName());
  if(id!=0)((RowButton)b).setRowIcon(getDrawable(id));
 }
 void refreshModeBtn(){
  if(modeBtn==null)return;
  if(mode<0||mode>2)mode=0;
  modeBtn.setText(tr("Transition mode: ","Chế độ chuyển ảnh: ")
   +(panOnly?tr("Pan only","Chỉ Pan"):"Pan & Zoom")+" · "+modeNames()[mode]);
  int id=getResources().getIdentifier("mode"+mode,"drawable",getPackageName());
  if(id!=0&&modeBtn instanceof RowButton)((RowButton)modeBtn).setRowIcon(getDrawable(id));
 }
 // --- Kids time limit (Terry 2026-12-28) ---
 void refreshKidsBtn(){
  rowIcon(kidsBtn,"kids");
  if(kidsBtn!=null)kidsBtn.setText(tr("Kids mode","Chế độ trẻ em")
   +(Kids.hasPin(this)?(Kids.enabled(this)
      ?tr(" · ON"," · ĐANG BẬT"):tr(" · OFF"," · ĐANG TẮT"))
     :tr(" · set admin PIN first"," · đặt mật khẩu admin trước"))
   +(Kids.hasChild(this)?" · "+Kids.childName(this)+" "
      +Kids.childAge(this)+tr(" years old"," tuổi")
     :tr(" · child profile not set"," · chưa khai báo hồ sơ bé")));
 }
 // Flip the master kids lock; PIN + limits are kept either way.
 void flipKidsLock(){
  Kids.setEnabled(this,!Kids.enabled(this));refreshKidsBtn();
  Toast.makeText(this,Kids.enabled(this)
   ?tr("Kids limit ON","Đã bật giới hạn trẻ em")
   :tr("Kids limit OFF - PIN and limits kept","Đã tắt tạm giới hạn - mật khẩu và giới hạn vẫn giữ"),
   Toast.LENGTH_LONG).show();
 }
 // One Chế độ trẻ em entry (Terry 2026-12-29): always PIN first
 // (set PIN if none), even while lock OFF, then detail dialog
 // with limits + child profile + lock toggle.
 void kidsEntry(){
  if(!Kids.hasPin(this))setKidsPin(()->kidsDialog());
  else pinVerify(()->kidsDialog());
 }
 // Set/change admin PIN on the two-frame circle: length 4-8 first
 // (length is not secret), then enter the sequence twice; entry
 // auto-submits at the chosen length with zero visual feedback.
 void setKidsPin(Runnable after){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(14),dp(22),dp(14));
  TextView note=label(tr("Choose PIN length. You will enter it on the remote circle: digits 0-9 are shuffled across two frames (press Menu to switch frame) and the layout changes every time, so look at the number on screen and press that remote position. Pressing digits gives no on-screen feedback, so nobody watching can guess it.",
   "Chọn độ dài mật khẩu. Sau đó nhập bằng vòng tròn remote: số 0-9 xếp lộn xộn ở hai khung (bấm Menu chuyển khung) và đổi layout mỗi lần, hãy nhìn số trên màn hình rồi bấm đúng vị trí remote đó. Bấm số không hiện hiệu ứng gì trên màn hình nên người xem không đoán được."),15,MUTED);
  box.addView(note);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  Button first=null;
  for(int len=4;len<=8;len++){
   final int n=len;
   Button b=action(n+tr(" digits"," số"),Color.WHITE);
   b.setId(View.generateViewId());auroraRing(b,PANEL,LIME);b.setBackground(box(PANEL));
   b.setOnClickListener(x->{if(dlg[0]!=null)dlg[0].dismiss();
    pinPad(tr("Set admin PIN","Đặt mật khẩu admin"),n,pin->
     pinPad(tr("Enter PIN again to confirm","Nhập lại mật khẩu để xác nhận"),n,pin2->{
      if(pin.equals(pin2)){Kids.setPin(this,pin);refreshKidsBtn();
       Toast.makeText(this,tr("PIN set","Đã đặt mật khẩu"),Toast.LENGTH_LONG).show();
       if(after!=null)after.run();}
      else Toast.makeText(this,tr("PINs do not match","Hai lần nhập chưa khớp"),Toast.LENGTH_LONG).show();}));});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
   lp.topMargin=dp(10);box.addView(b,lp);if(first==null)first=b;
  }
  dlg[0]=darkDialog().setTitle(tr("Admin PIN length","Độ dài mật khẩu admin"))
   .setView(box).setNegativeButton(tr("Cancel","Huỷ"),null).show();
  bloomDialog(dlg[0],box,box);
  if(first!=null)first.requestFocus();
 }
 void requireKidsPin(Runnable ok,boolean guardWindow){
  // Master OFF (Terry 2026-12-29): uninstall / launcher change
  // proceed without PIN and without deleting it; PIN + limits
  // stay saved for when it is turned back on.
  if(!Kids.hasPin(this)||!Kids.enabled(this)){ok.run();return;}
  pinVerify(()->{
   // Authorise the accessibility guard for 5 min ONLY for the
   // PIN-approved uninstall/launcher flow (audit 2026-12-29: opening
   // the kids dialog also disabled the guard for 5 minutes).
   if(guardWindow)getPreferences(0).edit().putLong("kids_guard_ok_until",
    System.currentTimeMillis()+300000).apply();
   ok.run();});
 }
 interface PinDone{void done(String pin);}
 // Chromecast-style circle PIN (PinCircle): simulated remote disc,
 // two Menu-toggled frames, digits 0-9 shuffled fresh each time, NO visual feedback on
 // digit press. target>0 auto-submits
 // at that length; target=0 (legacy PIN) tries each length 4..8.
 void pinPad(String title,int target,PinDone done){
  pinCircleDialog(title,target,pin->{done.done(pin);return true;},null);
 }
 // Verify the existing admin PIN; wrong full sequence shows one
 // message and resets silently (nothing per-digit is ever shown).
 void pinVerify(Runnable ok){
  if(Kids.entryLockedSec(this)>0){
   Toast.makeText(this,tr("Too many wrong entries. Wait a few minutes.",
    "Nhập sai quá nhiều lần. Chờ vài phút nữa."),Toast.LENGTH_LONG).show();
   return;}
  pinCircleDialog(tr("Enter admin PIN","Nhập mật khẩu admin"),Kids.pinLen(this),
   pin->{
    if(Kids.checkPin(this,pin)){Kids.recordEntryOk(this);ok.run();return true;}
    if(Kids.pinLen(this)>0||pin.length()>=8){
     Kids.recordEntryFail(this);
     Toast.makeText(this,tr("Wrong PIN","Sai mật khẩu"),Toast.LENGTH_LONG).show();}
    return false;},
   ()->kidsMathReset());
 }
 void pinCircleDialog(String title,int target,
   java.util.function.Predicate<String> onPin,Runnable onForgot){
  // Circle LEFT, guidance RIGHT (same fix as KidsBlock: stacked
  // disc + long note clipped on the TV).
  LinearLayout box=new LinearLayout(this);box.setOrientation(0);
  box.setGravity(Gravity.CENTER_VERTICAL);
  box.setPadding(dp(22),dp(14),dp(22),dp(14));
  TextView note=label(tr("Digits 0-9 are shuffled across two frames and change every time. Look at the number, press that remote position; Menu switches frame. No feedback is shown while you press. Back deletes the last digit; hold Menu: options.",
   "Số 0-9 xếp lộn xộn ở hai khung và đổi mỗi lần. Nhìn số trên màn hình rồi bấm đúng vị trí remote; Menu chuyển khung. Bấm không hiện hiệu ứng gì. Back xoá số cuối; giữ Menu: tuỳ chọn."),14,MUTED);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  // Kids lock toggle on this PIN page (Terry 2026-12-29): the
  // button below is always visible on verify dialogs; hold Menu
  // and pick the toggle to arm it, then the lock only flips
  // after the correct admin PIN is entered on this same page.
  final boolean[] pendingToggle={false};
  final Button[] toggleBtn=new Button[1];
  Runnable paintToggle=()->{if(toggleBtn[0]!=null)toggleBtn[0].setText(
   pendingToggle[0]
    ?(Kids.enabled(this)
      ?tr("Will turn OFF after correct PIN","Sẽ TẮT khoá sau khi nhập đúng mật khẩu")
      :tr("Will turn ON after correct PIN","Sẽ BẬT khoá sau khi nhập đúng mật khẩu"))
    :(Kids.enabled(this)
      ?tr("Kids lock: ON (hold Menu, pick turn OFF, enter PIN)","Khoá trẻ em: ĐANG BẬT (giữ Menu chọn TẮT, rồi nhập mật khẩu)")
      :tr("Kids lock: OFF (hold Menu, pick turn ON, enter PIN)","Khoá trẻ em: ĐANG TẮT (giữ Menu chọn BẬT, rồi nhập mật khẩu)")));};
  PinCircle circle=new PinCircle(this,target,new PinCircle.Listener(){
   public boolean onPin(String pin){
    if(pendingToggle[0]){
     if(Kids.checkPin(Main.this,pin)){
      Kids.recordEntryOk(Main.this);pendingToggle[0]=false;
      flipKidsLock();
      if(dlg[0]!=null)dlg[0].dismiss();
      return true;}
     if(Kids.pinLen(Main.this)>0||pin.length()>=8){
      Kids.recordEntryFail(Main.this);
      Toast.makeText(Main.this,tr("Wrong PIN","Sai mật khẩu"),Toast.LENGTH_LONG).show();}
     return false;}
    boolean done=onPin.test(pin);
    if(done&&dlg[0]!=null)dlg[0].dismiss();
    return done;}
   public void onCancel(){if(dlg[0]!=null)dlg[0].dismiss();}
   public void onMenu(){
    if(onForgot==null){if(dlg[0]!=null)dlg[0].dismiss();return;}
    new android.app.AlertDialog.Builder(Main.this,
     android.R.style.Theme_Material_Dialog_Alert)
     .setTitle(tr("Options","Tuỳ chọn"))
     .setItems(new String[]{
      Kids.enabled(Main.this)
       ?tr("Turn kids lock OFF (enter PIN next)","Tắt khoá trẻ em (nhập mật khẩu tiếp theo)")
       :tr("Turn kids lock ON (enter PIN next)","Bật khoá trẻ em (nhập mật khẩu tiếp theo)"),
      tr("Forgot PIN? Solve a math problem","Quên mật khẩu? Giải bài toán"),
      tr("Cancel","Huỷ")},
      (d,w)->{
       if(w==0){pendingToggle[0]=true;paintToggle.run();
        Toast.makeText(Main.this,tr("Enter the admin PIN to confirm","Nhập mật khẩu admin để xác nhận"),Toast.LENGTH_LONG).show();}
       else{if(dlg[0]!=null)dlg[0].dismiss();
        if(w==1)onForgot.run();}}).show();}
  });
  int side=Math.min(dp(300),Math.min(
   getResources().getDisplayMetrics().heightPixels*42/100,
   getResources().getDisplayMetrics().widthPixels*32/100));
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(side,side*142/100);
  clp.gravity=Gravity.CENTER_VERTICAL;box.addView(circle,clp);
  // Password dot boxes like KidsBlock (Terry 2026-12-29): show
  // how many digits entered. Known target = that many boxes;
  // legacy unknown length starts at 4 and expands while typing.
  LinearLayout right=new LinearLayout(this);right.setOrientation(1);
  right.setGravity(Gravity.CENTER_VERTICAL);
  right.addView(note);
  LinearLayout pinBoxes=new LinearLayout(this);pinBoxes.setOrientation(0);
  pinBoxes.setPadding(0,dp(14),0,dp(4));
  right.addView(pinBoxes);
  Runnable updateBoxes=()->{
   int entered=circle.buf.length();
   int n=target>0?target:Math.max(4,entered);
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
    pinBoxes.addView(b,lp);}};
  circle.onCountChanged=updateBoxes;updateBoxes.run();
  if(onForgot!=null){
   // Visible but not focusable: D-pad keys are PIN digits on
   // this page, so the remote path is hold Menu -> toggle ->
   // enter PIN (touch/click arms it the same way).
   Button tb=action("",0xffffd166);
   tb.setId(View.generateViewId());auroraRing(tb,PANEL,0xffffd166);
   tb.setBackground(box(PANEL));tb.setFocusable(false);
   tb.setMaxLines(2);tb.setTextSize(15);tb.setPadding(dp(10),0,dp(10),0);
   toggleBtn[0]=tb;paintToggle.run();
   tb.setOnClickListener(x->{pendingToggle[0]=true;paintToggle.run();
    Toast.makeText(this,tr("Enter the admin PIN to confirm","Nhập mật khẩu admin để xác nhận"),Toast.LENGTH_LONG).show();});
   LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(-1,dp(56));
   tlp.topMargin=dp(14);right.addView(tb,tlp);
  }
  LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(0,-2,1f);
  nlp.leftMargin=dp(24);nlp.gravity=Gravity.CENTER_VERTICAL;
  box.addView(right,nlp);
  dlg[0]=darkDialog().setTitle(title).setView(box).setCancelable(false).show();
  if(dlg[0].getWindow()!=null)dlg[0].getWindow().setLayout(
   Math.min(dp(920),
    getResources().getDisplayMetrics().widthPixels*92/100),-2);
  bloomDialog(dlg[0],box,box);
  circle.requestFocus();
 }
 void kidsMathReset(){
  if(Kids.entryLockedSec(this)>0){
   Toast.makeText(this,tr("Too many wrong entries. Wait a few minutes.",
    "Nhập sai quá nhiều lần. Chờ vài phút nữa."),Toast.LENGTH_LONG).show();
   return;}
  String[] qa=Kids.mathChallenge();
  EditText in=new EditText(this);
  in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
   |android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
  in.setHint(tr("Answer","Đáp án"));in.setTextColor(Color.WHITE);
  darkDialog().setTitle(tr("Forgot PIN","Quên mật khẩu"))
   .setMessage(tr("Solve this to clear the admin PIN, then set a new one.\n\n",
     "Giải bài toán này để xoá mật khẩu admin, rồi đặt mật khẩu mới.\n\n")+qa[0])
   .setView(in)
   .setPositiveButton("OK",(d,w)->{
    if(in.getText().toString().trim().equals(qa[1])){
     Kids.recordEntryOk(this);Kids.clearPin(this);Kids.setEnabled(this,true);refreshKidsBtn();
     Toast.makeText(this,tr("PIN cleared","Đã xoá mật khẩu"),Toast.LENGTH_LONG).show();
    }else{Kids.recordMathFail(this);Toast.makeText(this,tr("Wrong answer","Đáp án chưa đúng"),Toast.LENGTH_LONG).show();}})
   .setNegativeButton(tr("Cancel","Huỷ"),null).show();
 }
 void childProfileDialog(Runnable done){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(14),dp(22),dp(14));
  box.addView(label(tr("Child name and birth date. Questions start one year above the child age, English 40% on its own CEFR path (A1-B2, placement, mastery and spaced review, listening via the TV speaker, no speaking/typing); other subjects rise in difficulty every correct answer; a white question (4 answers) earns +1 minute, an occasional harder yellow question (5 answers) +2 minutes and a rarer red question (6 answers) +3 minutes. A glowing Lucky Star in the top-right corner can be selected with the remote and bet before answering; it flies beside the question when placed and returns to the corner when withdrawn. Five hearts at the top-left replace the wrong-count text; each wrong answer loses one heart. A green +N badge at the top-right corner of the Stop square counts correct answers (earned minutes stay under Stop), with a fireworks burst at the badge each time it increases. A Lucky Star can be bet before answering: correct doubles the reward, wrong subtracts the base reward (white +2/-1, yellow +4/-2, red +6/-3); one star is available when the TV/app first opens; after it is spent, finishing a run with 5 wrong answers regains exactly 1 persistent Lucky Star use for the next run (never stacks, and reopening Settings/the quiz does not refill it); stopping voluntarily earns none. 5 wrong ends the run keeping earned minutes. Topics: math, history, physics, biology, Vietnamese, geography, technology, life skills, safety, environment, arts, sports and logic. A correct question never repeats; a wrong question returns after 20 more answered questions and keeps returning until answered correctly, across runs and sessions. An admin can reset question history in Kids mode.",
   "Tên và ngày sinh của bé. Câu hỏi ở trình độ tuổi bé +1, tiếng Anh 40% theo lộ trình CEFR riêng (A1–B2, kiểm tra trình độ, thành thạo và ôn lặp lại, nghe qua loa TV, không nói/gõ chữ); các môn khác mỗi câu đúng độ khó tăng dần; câu trắng (4 đáp án) +1 phút, thỉnh thoảng có câu vàng khó hơn (5 đáp án) +2 phút và hiếm hơn nữa câu đỏ đặc biệt (6 đáp án) +3 phút. Ngôi sao may mắn phát sáng ở góc trên bên phải, bé di chuyển bằng remote để chọn và đặt trước khi trả lời; khi đặt, sao bay tới đứng cạnh câu hỏi, bấm lại thì sao quay về góc. Năm trái tim ở góc trên bên trái thay cho chữ đếm câu sai; sai một câu mất một trái tim. Huy hiệu +N màu xanh lá ở góc trên bên phải của nút Dừng đếm số câu đúng (phút đã đạt vẫn hiện dưới nút Dừng), mỗi lần tăng có pháo hoa tại huy hiệu. Bé có thể đặt Ngôi sao may mắn trước khi trả lời: đúng được gấp đôi, sai bị trừ bằng mức thưởng gốc (trắng +2/-1, vàng +4/-2, đỏ +6/-3); khi mới mở TV/app bé có sẵn 1 sao; dùng hết rồi thì sai đủ 5 câu để kết thúc một lượt sẽ nhận lại đúng 1 lượt dùng Ngôi sao may mắn lưu bền vững cho lượt sau (không cộng dồn, mở lại Cài đặt/câu hỏi không tự bổ sung); tự dừng giữa chừng không nhận sao. Sai 5 câu dừng nhưng giữ phút đã đạt. Chủ đề: Toán, Lịch sử, Vật lý, Sinh học, Tiếng Việt, Địa lý, Công nghệ, Kỹ năng sống, An toàn, Môi trường, Nghệ thuật, Thể thao, Tư duy logic. Câu trả lời đúng sẽ không bao giờ lặp lại; câu trả lời sai sẽ lặp lại sau 20 câu nữa và tiếp tục quay lại cho tới khi bé trả lời đúng, kể cả qua lượt/phiên khác. Admin có thể đặt lại lịch sử câu hỏi trong Chế độ trẻ em."),14,MUTED));
  EditText name=new EditText(this);name.setSingleLine();
  name.setHint(tr("Child name","Tên bé"));name.setText(Kids.childName(this));
  name.setTextColor(Color.WHITE);box.addView(name);
  EditText dob=new EditText(this);dob.setSingleLine();
  dob.setInputType(android.text.InputType.TYPE_CLASS_DATETIME
   |android.text.InputType.TYPE_DATETIME_VARIATION_DATE);
  dob.setHint("dd/mm/yyyy");
  if(Kids.hasChild(this)){
   android.content.SharedPreferences p=getSharedPreferences("Main",0);
   dob.setText(String.format("%02d/%02d/%04d",p.getInt("kids_child_d",1),
    p.getInt("kids_child_m",1),p.getInt("kids_child_y",0)));}
  dob.setTextColor(Color.WHITE);box.addView(dob);
  TextView err=label("",14,0xffff9d8a);box.addView(err);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  Button save=action(tr("Save","Lưu"),0xffaeff62);
  save.setOnClickListener(x->{
   String n=name.getText().toString().trim();
   String[] parts=dob.getText().toString().trim().split("[/\\-.]");
   try{
    if(n.isEmpty()||parts.length!=3)throw new Exception();
    int d=Integer.parseInt(parts[0]),m=Integer.parseInt(parts[1]),
        y=Integer.parseInt(parts[2]);
    java.util.Calendar cal=java.util.Calendar.getInstance();
    cal.setLenient(false);cal.set(y,m-1,d);
    cal.getTimeInMillis(); // throws on impossible dates
    int nowY=java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
    if(y<nowY-18||y>nowY)throw new Exception();
    Kids.setChild(this,n,y,m,d);
    if(dlg[0]!=null)dlg[0].dismiss();
    if(done!=null)done.run();
   }catch(Exception e){
    err.setText(tr("Enter a name and a valid birth date dd/mm/yyyy.",
     "Nhập tên và ngày sinh hợp lệ dd/mm/yyyy."));}});
  box.addView(save,new LinearLayout.LayoutParams(-1,dp(52)));
  dlg[0]=darkDialog().setTitle(tr("Child profile","Hồ sơ bé"))
   .setView(box).setNegativeButton(tr("Cancel","Huỷ"),null).show();
  name.requestFocus();
 }
 void kidsDialog(){
  Kids.pruneOldUsage(this);
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setPadding(dp(22),dp(14),dp(22),dp(14));
  box.setClipChildren(false);box.setClipToPadding(false);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  Button close=dialogHeader(box,
   tr("Kids mode","Chế độ trẻ em"),dlg);
  // Whole body scrolls under the fixed header (Terry 2026-12-29):
  // previously only the app list scrolled with clipping disabled,
  // so rows painted over the guidance text and the last rows fell
  // off the bottom of the TV. One clipped ScrollView, sequential
  // content, bottom padding: nothing overlaps, everything reachable.
  ScrollView scroll=new ScrollView(this);scroll.setFocusable(false);
  scroll.setClipChildren(true);scroll.setClipToPadding(true);
  scroll.setFillViewport(true);
  LinearLayout content=new LinearLayout(this);content.setOrientation(1);
  content.setPadding(0,0,dp(6),dp(28));
  // Clip content to the scroll viewport: unclipped row halos
  // painted over the fixed header (Terry photo 2026-12-30).
  content.setClipChildren(true);content.setClipToPadding(true);
  scroll.addView(content);
  int screenH=getResources().getDisplayMetrics().heightPixels;
  int scrollH=Math.max(dp(300),Math.min(dp(760),screenH*88/100-dp(96)));
  box.addView(scroll,new LinearLayout.LayoutParams(-1,scrollH));
  // Child profile FIRST in this dialog (Terry 2026-12-29):
  // name + birth date for quiz age; this dialog is PIN-gated.
  Button child=action("",0xffaeff62);
  child.setId(View.generateViewId());auroraRing(child,PANEL,0xffaeff62);child.setBackground(box(PANEL));
  child.setTextSize(16);child.setTypeface(Typeface.DEFAULT_BOLD);
  Runnable paintChild=()->child.setText(Kids.hasChild(this)
   ?tr("Child profile: ","Hồ sơ bé: ")+Kids.childName(this)
    +" · "+Kids.childAge(this)+tr(" years old"," tuổi")
    +tr(" (tap to edit)"," (bấm để sửa)")
   :tr("Child profile: not set - tap to enter name & birth date",
     "Hồ sơ bé: chưa khai báo - bấm để nhập tên & ngày sinh"));
  paintChild.run();
  child.setOnClickListener(x->childProfileDialog(()->{paintChild.run();refreshKidsBtn();}));
  LinearLayout.LayoutParams chlp=new LinearLayout.LayoutParams(-1,dp(56));
  chlp.topMargin=dp(10);chlp.bottomMargin=dp(10);content.addView(child,chlp);
  // Master on/off (Terry 2026-12-29): this dialog is already
  // behind the admin PIN, so turning OFF here is PIN-approved;
  // PIN + limits are kept, only locking/guard stops (uninstall
  // and launcher change then work). Turning ON restores locking
  // with the same PIN/limits. Entry to this dialog always asks
  // the PIN, on or off, so a child cannot toggle it.
  Button master=action("",0xffffd166);
  master.setId(View.generateViewId());auroraRing(master,PANEL,0xffffd166);
  master.setBackground(box(PANEL));
  Runnable paintMaster=()->master.setText(Kids.enabled(this)
   ?tr("Kids limit: ON (tap to turn OFF, keep PIN)","Giới hạn trẻ em: ĐANG BẬT (bấm để TẮT tạm, giữ mật khẩu)")
   :tr("Kids limit: OFF (tap to turn ON)","Giới hạn trẻ em: ĐANG TẮT (bấm để BẬT lại)"));
  paintMaster.run();
  master.setOnClickListener(x->{
   Kids.setEnabled(this,!Kids.enabled(this));
   paintMaster.run();refreshKidsBtn();
   Toast.makeText(this,Kids.enabled(this)
    ?tr("Kids limit ON","Đã bật giới hạn trẻ em")
    :tr("Kids limit OFF - PIN and limits kept","Đã tắt tạm giới hạn - mật khẩu và giới hạn vẫn giữ"),
    Toast.LENGTH_LONG).show();});
  LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(-1,dp(52));
  mlp.topMargin=dp(14);content.addView(master,mlp);
  TextView note=label(tr("Every app is \"Always limited\" by default; tap an app to set it manually (first tap: No limit, then daily limits). \"Always limited\" means a parent PIN extension is needed every time it is opened. When time is up, a parent PIN is needed to add 1/15/30/45/60 minutes, 12h or 24h. One-time unlock codes (all 4 digits, entered on the block screen, none affects the admin PIN): DDMM date code (e.g. 2812 on 28/12) unlocks that app for the rest of today and relocks tomorrow. DDHH hour code (day, hour; e.g. at 21:04 on 28/12 enter 2821) unlocks until the end of that hour (22:00), then relocks. HHMM 15-minute code (hour, minute; e.g. at 21:04 enter 2104) unlocks for 15 minutes; the minute may be off by +-5 (at 21:04 codes 2059 and 2100-2109 work -- the 59 code carries the previous hour), then it relocks. If one code matches several, the shortest time wins (15 minutes, then rest of hour, then rest of today). TV Settings is never locked: it can always be opened freely (e.g. to change Wi-Fi); only uninstalling GFrameTV or changing the default launcher needs the admin PIN.",
   "Mọi app mặc định \"Luôn giới hạn\"; bấm một app để thiết lập thủ công (bấm lần đầu: Không giới hạn, rồi các mức mỗi ngày). \"Luôn giới hạn\" nghĩa là mỗi lần mở đều phải xin mật khẩu người lớn để gia hạn. Hết giờ, cần mật khẩu người lớn để gia hạn 1/15/30/45/60 phút, 12 giờ hoặc 24 giờ. Mã mở khoá 1 lần (tất cả chỉ 4 số, nhập ở màn hình khoá, không ảnh hưởng mật khẩu admin): mã ngày DDMM (vd ngày 28/12 là 2812) mở app đó hết ngày hôm nay, qua ngày mai khoá lại. Mã giờ DDHH (ngày, giờ; vd lúc 21:04 ngày 28/12 nhập 2821) mở tới hết giờ đó (22:00) rồi khoá lại. Mã 15 phút HHMM (giờ, phút; vd lúc 21:04 nhập 2104) mở 15 phút; số phút được lệch +-5 (lúc 21:04 nhập 2059 hoặc 2100-2109 đều được -- mã 59 đi với giờ trước), hết 15 phút khoá lại. Nếu một mã trùng nhiều dạng thì ưu tiên thời gian ít hơn (15 phút, rồi hết giờ, rồi hết ngày). Cài đặt TV không bị khoá: luôn vào tự do (vd đổi Wi-Fi); chỉ gỡ GFrameTV hoặc đổi launcher mặc định mới cần mật khẩu admin."),14,MUTED);
  content.addView(note);
  LinearLayout list=content;
  // Default is Always limited; first tap sets manual No limit
  // (stored explicitly), then daily limits, then back to Always.
  int[] steps={Kids.ALWAYS,0,30,60,120,180,240,360};
  Button first=null;
  java.util.List<AppEntry> kidsApps=loadApps();
  // External input first: it is a limitable item like any app.
  kidsApps.sort((a,b)->Boolean.compare(b.input,a.input));
  for(AppEntry e:kidsApps){
   if(Kids.isExempt(this,e.pkg))continue; // Settings/stock/installer: never limited
   Button row=action("",Color.WHITE);row.setId(View.generateViewId());
   auroraRing(row,PANEL,0xffffd166);row.setBackground(box(PANEL));
   row.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);row.setPadding(dp(16),0,dp(16),0);
   Runnable paint=()->row.setText(e.label+"  ·  "
    +Kids.fmtMin(Kids.limitMin(this,e.pkg),vi)
    +(Kids.limitMin(this,e.pkg)!=0?"  ·  "+Kids.fmtUsed(Kids.usedSec(this,e.pkg),vi):""));
   paint.run();
   row.setOnClickListener(x->{
    int cur=Kids.limitMin(this,e.pkg),next=steps[0];
    for(int i=0;i<steps.length;i++)
     if(steps[i]==cur){next=steps[(i+1)%steps.length];break;}
    Kids.setLimitMin(this,e.pkg,next);paint.run();});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));
   lp.topMargin=dp(8);list.addView(row,lp);
   if(first==null)first=row;
  }
  Button change=action(tr("Change admin PIN","Đổi mật khẩu admin"),CYAN);
  change.setId(View.generateViewId());auroraRing(change,PANEL,CYAN);change.setBackground(box(PANEL));
  change.setOnClickListener(x->{if(dlg[0]!=null)dlg[0].dismiss();
   setKidsPin(null);});
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,dp(52));
  clp.topMargin=dp(14);content.addView(change,clp);
  // Correct questions never repeat; wrong questions queue
  // for a repeat after 20 answered questions (Terry
  // 2026-12-31). History/queue persist across sessions and
  // reset only here by the admin (behind the admin PIN).
  Button quizReset=action("",CYAN);
  quizReset.setId(View.generateViewId());auroraRing(quizReset,PANEL,CYAN);
  quizReset.setBackground(box(PANEL));
  Runnable paintQuizReset=()->quizReset.setText(
   tr("Reset quiz question history (","Đặt lại lịch sử câu hỏi (")
   +KidsQuiz.usedCount(this)
   +tr(" recorded, repeats allowed again)"," mục đã ghi, cho phép lặp lại từ đầu)"));
  paintQuizReset.run();
  quizReset.setOnClickListener(x->{
   KidsQuiz.resetUsed(this);paintQuizReset.run();
   Toast.makeText(this,tr("Quiz questions reset",
    "Đã đặt lại câu hỏi, bé sẽ gặp lại từ đầu"),
    Toast.LENGTH_LONG).show();});
  LinearLayout.LayoutParams qlp=new LinearLayout.LayoutParams(-1,dp(52));
  qlp.topMargin=dp(10);content.addView(quizReset,qlp);
  // English curriculum progress (Terry 2026-12-30): CEFR
  // level/unit/XP/mastered/streak, reset only here behind PIN.
  Button engReset=action("",CYAN);
  engReset.setId(View.generateViewId());auroraRing(engReset,PANEL,CYAN);
  engReset.setBackground(box(PANEL));
  Runnable paintEng=()->engReset.setText(KidsEnglish.summary(this,vi)
   +tr(" (tap to reset English progress)",
       " (bấm để đặt lại tiến độ English)"));
  paintEng.run();
  engReset.setOnClickListener(x->{
   KidsEnglish.reset(this);paintEng.run();
   Toast.makeText(this,tr("English progress reset",
    "Đã đặt lại tiến độ English, bé kiểm tra trình độ lại từ đầu"),
    Toast.LENGTH_LONG).show();});
  LinearLayout.LayoutParams elp=new LinearLayout.LayoutParams(-1,dp(52));
  elp.topMargin=dp(10);content.addView(engReset,elp);
  // AI questions via parent Cloudflare Worker (Terry
  // 2026-12-31): pairing only here behind admin PIN; phone
  // sends Worker URL + device token by QR, no provider key.
  Button aiQuiz=action("",CYAN);
  aiQuiz.setId(View.generateViewId());auroraRing(aiQuiz,PANEL,CYAN);
  aiQuiz.setBackground(box(PANEL));
  Runnable paintAi=()->aiQuiz.setText(AiQuiz.enabled(this)
   ?tr("AI questions (Cloudflare): ON - tap to re-pair or turn off",
       "Câu hỏi AI (Cloudflare): ĐANG BẬT - bấm để ghép lại hoặc tắt")
   :tr("AI questions (Cloudflare): OFF - tap for QR setup",
       "Câu hỏi AI (Cloudflare): ĐANG TẮT - bấm để thiết lập bằng QR"));
  paintAi.run();
  aiQuiz.setOnClickListener(x->{
   if(!AiQuiz.enabled(this)){if(dlg[0]!=null)dlg[0].dismiss();aiSetupPage();return;}
   new android.app.AlertDialog.Builder(this)
    .setTitle(tr("AI questions","Câu hỏi AI"))
    .setMessage(tr("Re-pair with a new Worker/token, or turn AI questions off? Offline/open questions keep working either way.",
     "Ghép lại Worker/mã mới, hay tắt câu hỏi AI? Câu hỏi offline/nguồn mở vẫn dùng bình thường."))
    .setPositiveButton(tr("Re-pair by QR","Ghép lại bằng QR"),(d,w)->{
     if(dlg[0]!=null)dlg[0].dismiss();aiSetupPage();})
    .setNegativeButton(tr("Turn off","Tắt"),(d,w)->{
     AiQuiz.disable(this);AiEnglish.disable(this);paintAi.run();
     Toast.makeText(this,tr("AI questions off","Đã tắt câu hỏi AI"),
      Toast.LENGTH_LONG).show();})
    .setNeutralButton(tr("Cancel","Huỷ"),null).show();});
  LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(-1,dp(52));
  alp.topMargin=dp(10);content.addView(aiQuiz,alp);
  // Parent-visible AI diagnostics right under the AI row:
  // pairing/fetch outcome, cached+unused AI count, last AI
  // question used. No token or endpoint is shown.
  TextView aiDiag=label(AiQuiz.diagnosticText(this,vi),13,MUTED);
  LinearLayout.LayoutParams adlp=new LinearLayout.LayoutParams(-1,-2);
  adlp.topMargin=dp(6);adlp.leftMargin=dp(16);adlp.rightMargin=dp(16);
  content.addView(aiDiag,adlp);
  // AI setup guide beside the AI row (Terry 2026-12-31):
  // parents should not have to hunt through the general
  // Guide. This opens the same Step 1 page (QR 1 worker.js
  // link/copy + Cloudflare steps, then QR 2 pairing); Back
  // cancels without changing the current AI pairing.
  Button aiGuide=action(tr(
   "AI setup guide - QR 1 code, Cloudflare steps, QR 2 pairing",
   "Hướng dẫn nhập AI - QR 1 lấy code, các bước Cloudflare, QR 2 ghép nối"),LIME);
  aiGuide.setId(View.generateViewId());auroraRing(aiGuide,PANEL,LIME);
  aiGuide.setBackground(box(PANEL));
  aiGuide.setOnClickListener(x->{
   if(dlg[0]!=null)dlg[0].dismiss();aiSetupPage();});
  LinearLayout.LayoutParams aglp=new LinearLayout.LayoutParams(-1,dp(52));
  aglp.topMargin=dp(8);content.addView(aiGuide,aglp);
  Button remove=action(tr("Remove admin PIN and all limits","Xoá mật khẩu admin và mọi giới hạn"),0xffff9d8a);
  remove.setId(View.generateViewId());auroraRing(remove,PANEL,0xffff9d8a);remove.setBackground(box(PANEL));
  remove.setOnClickListener(x->{
   for(String k:new ArrayList<>(getPreferences(0).getAll().keySet()))
    if(k.startsWith("kids_limit_")||k.startsWith("kids_ext_"))
     getPreferences(0).edit().remove(k).apply();
   Kids.recordEntryOk(this);Kids.clearPin(this);Kids.setEnabled(this,true);refreshKidsBtn();
   if(dlg[0]!=null)dlg[0].dismiss();});
  LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,dp(52));
  rlp.topMargin=dp(10);content.addView(remove,rlp);
  // Focus chain: first row Up -> Close (top-right), Close Down ->
  // first row; last row Down wraps to Close. Back closes too.
  close.setNextFocusDownId(child.getId());
  child.setNextFocusUpId(close.getId());
  child.setNextFocusDownId(master.getId());
  master.setNextFocusUpId(child.getId());
  if(first!=null){
   master.setNextFocusDownId(first.getId());
   first.setNextFocusUpId(master.getId());
  }
  engReset.setNextFocusDownId(aiQuiz.getId());
  aiQuiz.setNextFocusUpId(engReset.getId());
  aiQuiz.setNextFocusDownId(aiGuide.getId());
  aiGuide.setNextFocusUpId(aiQuiz.getId());
  aiGuide.setNextFocusDownId(remove.getId());
  remove.setNextFocusUpId(aiGuide.getId());
  remove.setNextFocusDownId(close.getId());
  close.setNextFocusUpId(remove.getId());
  dlg[0]=darkDialog().setView(box).setCancelable(true).show();
  bloomDialog(dlg[0],scroll,box);
  // bloomDialog unclips for the halo; re-clip scroll/content/
  // box and pin header+Close above the rows, or scrolling
  // rows paint over the header and cover Close.
  pinDialogHeader(close,scroll,content,box);
  child.requestFocus();
 }

 // Album link history (Terry 2026-12-29): dropdown beside the link
 // field to re-pick a previously entered album. Stored most-recent
 // first in prefs as "url<TAB>title" lines (title may be empty until
 // the album page is read; display falls back to the link). Deleting
 // the current link keeps its history entry; the ✕ in the list
 // removes an entry for good.
 synchronized java.util.List<String[]> albumHistory(){
  java.util.List<String[]> out=new ArrayList<>();
  String raw=getPreferences(0).getString("album_history","");
  for(String line:raw.split("\n")){
   if(line.trim().isEmpty())continue;
   String[] parts=line.split("\t",2);
   if(Album.valid(parts[0].trim()))
    out.add(new String[]{parts[0].trim(),parts.length>1?parts[1].trim():""});
  }
  return out;
 }
 synchronized void saveAlbumHistory(java.util.List<String[]> list){
  StringBuilder b=new StringBuilder();
  for(String[] e:list){
   if(b.length()>0)b.append("\n");
   b.append(e[0]).append("\t")
    .append(e[1].replace("\t"," ").replace("\n"," ").trim());
  }
  getPreferences(0).edit().putString("album_history",b.toString()).apply();
 }
 // Record/refresh an album at the head of the history. A known
 // title is kept when the new one is empty (e.g. QR re-pairing).
 synchronized void rememberAlbum(String url,String title){
  if(url==null||!Album.valid(url))return;
  java.util.List<String[]> list=albumHistory();
  String keep=title==null?"":title.trim();
  for(int i=list.size()-1;i>=0;i--)
   if(list.get(i)[0].equals(url)){
    if(keep.isEmpty())keep=list.get(i)[1];
    list.remove(i);
   }
  list.add(0,new String[]{url,keep});
  while(list.size()>20)list.remove(list.size()-1);
  saveAlbumHistory(list);
 }
 synchronized String albumTitleFor(String url){
  if(url==null)return "";
  for(String[] e:albumHistory())if(e[0].equals(url))return e[1];
  return "";
 }
 // Display name for an album: its title when parseable, else link.
 String albumDisplay(String url){
  String t=albumTitleFor(url);
  return t.isEmpty()?url:t;
 }
 void selectAlbum(String url){
  rememberAlbum(url,"");
  getPreferences(0).edit().putString("album_v2",url).apply();
  link=url;progress="";screen=null;displayed="";
  Toast.makeText(this,tr("Album: ","Album: ")+albumDisplay(url),
   Toast.LENGTH_LONG).show();
  play();
 }
 void albumHistoryDialog(){
  java.util.List<String[]> list=albumHistory();
  LinearLayout outer=new LinearLayout(this);outer.setOrientation(1);
  outer.setPadding(dp(22),dp(14),dp(22),dp(14));
  outer.setClipChildren(false);outer.setClipToPadding(false);
  final android.app.AlertDialog[] dlg=new android.app.AlertDialog[1];
  Button close=dialogHeader(outer,
   tr("Previous albums","Album đã dùng"),dlg);
  outer.addView(label(tr(
   "Pick an album to play it. ✕ removes it from this list.",
   "Chọn album để phát ngay. ✕ xoá khỏi danh sách này."),14,MUTED));
  ScrollView scroll=new ScrollView(this);scroll.setFocusable(false);
  scroll.setClipChildren(false);scroll.setClipToPadding(false);
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);
  box.setClipChildren(false);box.setClipToPadding(false);
  scroll.addView(box);
  int maxH=getResources().getDisplayMetrics().heightPixels*55/100;
  outer.addView(scroll,new LinearLayout.LayoutParams(-1,
   Math.min(maxH,dp(52)*Math.max(1,list.size())+dp(12))));
  Button first=null,prev=null;
  for(String[] e:list){
   final String url=e[0];
   boolean current=url.equals(link);
   LinearLayout row=new LinearLayout(this);row.setOrientation(0);
   row.setClipChildren(false);row.setClipToPadding(false);
   Button pick=action((current?"✓ ":"")
    +(e[1].isEmpty()?url:e[1]),current?LIME:Color.WHITE);
   pick.setId(View.generateViewId());
   auroraRing(pick,PANEL,current?LIME:CYAN);pick.setBackground(box(PANEL));
   pick.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
   pick.setPadding(dp(18),0,dp(18),0);pick.setSingleLine(true);
   pick.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
   pick.setOnClickListener(x->{
    if(dlg[0]!=null)dlg[0].dismiss();
    selectAlbum(url);
   });
   Button del=action("✕",0xffff9d8a);
   del.setId(View.generateViewId());
   auroraRing(del,PANEL,0xffff9d8a);del.setBackground(box(PANEL));
   del.setPadding(0,0,0,0);
   del.setOnClickListener(x->{
    java.util.List<String[]> cur=albumHistory();
    for(int i=cur.size()-1;i>=0;i--)
     if(cur.get(i)[0].equals(url))cur.remove(i);
    saveAlbumHistory(cur);
    if(url.equals(link)){
     Disk.clear(getCacheDir());
     getPreferences(0).edit().remove("album_v2").apply();
     link="";progress="";
    }
    if(dlg[0]!=null)dlg[0].dismiss();
    form("");
   });
   pick.setNextFocusRightId(del.getId());
   del.setNextFocusLeftId(pick.getId());
   if(prev!=null){
    prev.setNextFocusDownId(pick.getId());
    pick.setNextFocusUpId(prev.getId());
   }
   LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,dp(52));
   rowLp.topMargin=dp(6);box.addView(row,rowLp);
   row.addView(pick,new LinearLayout.LayoutParams(0,dp(52),1));
   LinearLayout.LayoutParams delLp=new LinearLayout.LayoutParams(dp(64),dp(52));
   delLp.leftMargin=dp(8);row.addView(del,delLp);
   if(first==null||current)first=pick;
   prev=pick;
  }
  if(first!=null){
   close.setNextFocusDownId(first.getId());
   first.setNextFocusUpId(close.getId());
  }
  dlg[0]=darkDialog().setView(outer).create();
  dlg[0].show();
  bloomDialog(dlg[0],scroll,box);
  pinDialogHeader(close,scroll,box,outer);
  final Button focus=first!=null?first:close;
  outer.post(()->focus.requestFocus());
 }
 void form(String error){form(error,link);}
 void form(String error,String draft){
 cancel();if(qrOpen)closeQr();aiSetupOpen=false;playing=false;rowOpen=false;stopAurora();formFocus=null;dreamInfoOpen=false;screen=null;displayed="";
 getWindow().getDecorView().setSystemUiVisibility(0);
 int width=getResources().getDisplayMetrics().widthPixels;
 boolean wide=width>=dp(740)&&width>getResources().getDisplayMetrics().heightPixels;
 FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
 int span=Math.min(width,dp(wide?1100:534));
 // Wide (TV): left brand panel is FIXED outside the ScrollView; only the
 // right column scrolls on Up/Down. Narrow keeps the old single scroll.
 LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setGravity(Gravity.CENTER);
 brand.setClipChildren(false);brand.setClipToPadding(false);
 ImageView mark=new ImageView(this);mark.setImageResource(getResources().getIdentifier("icon","drawable",getPackageName()));
 int logo=dp(wide?236:108);
 LinearLayout.LayoutParams logoLp=new LinearLayout.LayoutParams(logo,logo);logoLp.gravity=Gravity.CENTER_HORIZONTAL;brand.addView(mark,logoLp);
 TextView brandTitle=heading("GFrameTV Memories",wide?30:26);brandTitle.setGravity(Gravity.CENTER);brandTitle.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
 brand.addView(brandTitle,new LinearLayout.LayoutParams(-1,-2));
 TextView brandCredit=label(tr("Developed by Terry","Phát triển bởi Terry"),14,MUTED);brandCredit.setGravity(Gravity.CENTER);brandCredit.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
 brand.addView(brandCredit,new LinearLayout.LayoutParams(-1,-2));
 // Fixed left column: update + support under credit (Terry 2026-12-27).
 Button update=new Button(this);update.setAllCaps(false);update.setId(View.generateViewId());ring(update,0);
 update.setText(tr("Check for updates","Kiểm tra cập nhật")+Ota.hint(this));
 update.setOnClickListener(x->Ota.open(this,vi));update.setBackgroundColor(Color.TRANSPARENT);update.setTextColor(CYAN);
 update.setGravity(Gravity.CENTER);update.setPadding(dp(16),0,dp(16),0);update.setIncludeFontPadding(false);LinearLayout.LayoutParams upLp=new LinearLayout.LayoutParams(dp(260),dp(48));upLp.gravity=Gravity.CENTER_HORIZONTAL;upLp.topMargin=dp(18);brand.addView(update,upLp);
 Button support=new Button(this);support.setAllCaps(false);support.setId(View.generateViewId());ring(support,0);
 support.setText(tr("♡ Support Terry","♡ Ủng hộ Terry"));
 support.setOnClickListener(x->{
  String url="https://zajbin.github.io/GFrame-Memories/?lang="+(vi?"vi":"en")+"#donate";
  try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}
  catch(android.content.ActivityNotFoundException e){new android.app.AlertDialog.Builder(this).setMessage(url).setPositiveButton("OK",null).show();}
 });support.setTextColor(LIME);support.setBackgroundColor(Color.TRANSPARENT);
 support.setGravity(Gravity.CENTER);support.setPadding(dp(16),0,dp(16),0);support.setIncludeFontPadding(false);LinearLayout.LayoutParams supLp=new LinearLayout.LayoutParams(dp(260),dp(48));supLp.gravity=Gravity.CENTER_HORIZONTAL;supLp.topMargin=dp(6);brand.addView(support,supLp);
 Button guide=new Button(this);guide.setAllCaps(false);guide.setId(View.generateViewId());ring(guide,0);
 guide.setText(tr("Guide","Hướng dẫn"));
 guide.setOnClickListener(x->guideDialog());
 guide.setTextColor(CYAN);guide.setBackgroundColor(Color.TRANSPARENT);
 guide.setGravity(Gravity.CENTER);guide.setPadding(dp(16),0,dp(16),0);guide.setIncludeFontPadding(false);LinearLayout.LayoutParams guideLp=new LinearLayout.LayoutParams(dp(260),dp(48));guideLp.gravity=Gravity.CENTER_HORIZONTAL;guideLp.topMargin=dp(6);brand.addView(guide,guideLp);
 LinearLayout v=new LinearLayout(this);v.setOrientation(1);v.setPadding(dp(22),dp(14),dp(22),dp(14));
 // Neon bloom on the focused button spreads past its bounds - no
 // container in the settings chain may clip it.
 root.setClipChildren(false);root.setClipToPadding(false);
 v.setClipChildren(false);v.setClipToPadding(false);
 LinearLayout col=new LinearLayout(this);col.setOrientation(1);
 col.setClipChildren(false);col.setClipToPadding(false);
 LinearLayout rightWrap=null;
 if(wide){
  LinearLayout body=new LinearLayout(this);body.setOrientation(0);
  FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(span,-1,Gravity.CENTER_HORIZONTAL);
  area.topMargin=dp(54);area.bottomMargin=dp(10);root.addView(body,area);
  body.addView(brand,new LinearLayout.LayoutParams(span*43/100,-1));
  rightWrap=new LinearLayout(this);rightWrap.setOrientation(1);
  body.addView(rightWrap,new LinearLayout.LayoutParams(0,-1,1));
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setFocusable(false);
  scroll.setClipChildren(false);scroll.setClipToPadding(false);
  body.setClipChildren(false);body.setClipToPadding(false);
  rightWrap.setClipChildren(false);rightWrap.setClipToPadding(false);
  rightWrap.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  scroll.addView(col);col.addView(v,-1,-2);
 }else{
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setFocusable(false);
  scroll.setClipChildren(false);scroll.setClipToPadding(false);
  FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(-1,-1);area.topMargin=dp(54);root.addView(scroll,area);
  col.setGravity(Gravity.CENTER);scroll.addView(col);
  LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setGravity(Gravity.CENTER);
  col.addView(body,span,-2);
  body.addView(brand,-1,-2);
  body.addView(v,-1,-2);
 }
 if(!progress.isEmpty())v.addView(label(tr("Album items loaded · ","Đã đọc số mục trong album · ")+progress,14,CYAN));
 v.addView(heading("Album Google Photos",17));
 // QR button above the album link (Terry 2026-12-29).
 qrBtn=action(tr("Scan QR to paste album link","Quét mã QR để dán link album"),LIME);
 qrBtn.setId(View.generateViewId());auroraRing(qrBtn,PANEL,LIME);qrBtn.setBackground(box(PANEL));
 rowIcon(qrBtn,"qr");qrBtn.setOnClickListener(x->qrPage());
 qrBtn.setMaxLines(2);
 LinearLayout.LayoutParams qrLp=new LinearLayout.LayoutParams(-1,dp(52));
 qrLp.topMargin=dp(6);qrLp.bottomMargin=dp(10);v.addView(qrBtn,qrLp);
 LinearLayout field=new LinearLayout(this);field.setGravity(Gravity.CENTER_VERTICAL);field.setBackground(box(PANEL));
 field.setClipChildren(false);field.setClipToPadding(false);
 // Album link is display-only (Terry 2026-12-29): nobody can type a
 // long link with a TV remote, so no keyboard ever opens here; the
 // link only arrives by scanning the QR code with a phone.
 if(Album.valid(link))rememberAlbum(link,"");
 TextView input=new TextView(this);albumField=input;input.setSingleLine();
 input.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
 // Show the album title instead of the raw link when known.
 input.setText(draft.trim().isEmpty()?tr("No album yet — scan the QR code above to send the link from your phone.","Chưa có album — quét mã QR phía trên để gửi link từ điện thoại."):albumDisplay(draft.trim()));
 input.setTextSize(15);input.setTextColor(draft.trim().isEmpty()?MUTED:Color.WHITE);
 input.setGravity(Gravity.CENTER_VERTICAL);input.setPadding(dp(14),0,dp(14),0);
 input.setFocusable(false);input.setClickable(false);
 field.addView(input,new LinearLayout.LayoutParams(0,dp(54),1));
 Button[] resetRef=new Button[1];
 Button[] dropRef=new Button[1];
 if(!albumHistory().isEmpty()){
  // Drop-list button in the link field: re-pick a previous album.
  Button drop=action("▾",CYAN);
  dropRef[0]=drop;drop.setId(View.generateViewId());
  auroraRing(drop,0xff213539,CYAN);drop.setBackground(box(0xff213539));
  drop.setPadding(0,0,0,0);drop.setTextSize(20);drop.setMinWidth(0);
  // Same size as Delete beside it (Terry 2026-12-30).
  LinearLayout.LayoutParams dropLp=new LinearLayout.LayoutParams(dp(112),dp(44));
  dropLp.leftMargin=dp(8);field.addView(drop,dropLp);
  drop.setOnClickListener(x->albumHistoryDialog());
 }
 if(!link.isEmpty()){
  // Delete-link button sits beside the link field, where the old
  // Paste button was (Terry 2026-12-29); QR is the full row above.
  Button reset=action(tr("Delete","Xoá"),0xff86e4c7);
  resetRef[0]=reset;reset.setId(View.generateViewId());auroraRing(reset,0xff213539,0xff86e4c7);
  reset.setBackground(box(0xff213539));reset.setMinWidth(0);
  // Same 112x44dp size as the drop-list button (Terry 2026-12-30);
  // narrower text padding than a full row so icon + label fit.
  LinearLayout.LayoutParams resetLp=new LinearLayout.LayoutParams(dp(112),dp(44));
  resetLp.leftMargin=dp(8);resetLp.rightMargin=dp(6);field.addView(reset,resetLp);
  rowIcon(reset,"trash");reset.setPadding(dp(40),0,dp(8),0);
  reset.setOnClickListener(x->{
   Disk.clear(getCacheDir());
   getPreferences(0).edit().remove("album_v2").apply();
   link="";progress="";form("");
  });
 }
 v.addView(field,-1,-2);
 v.addView(label(tr("Anyone with this link can view the album.","Ai có liên kết đều có thể xem album này."),13,MUTED));
 LinearLayout languages=new LinearLayout(this);languages.setBackground(box(PANEL));
 languages.setClipChildren(false);languages.setClipToPadding(false);
 Button[] langBtns=new Button[2];
 for(int i=0;i<2;i++){
  boolean vn=i==0,active=vn==vi;
  Button btn=action(vn?"VI":"EN",active?Color.BLACK:MUTED);btn.setPadding(0,0,0,0);
  btn.setId(View.generateViewId());ring(btn,active?CYAN:0);langBtns[i]=btn;
  if(active)btn.setBackground(box(CYAN));languages.addView(btn,dp(52),dp(42));
  btn.setOnClickListener(x->{if(!active){vi=vn;getPreferences(0).edit().putBoolean("vietnamese",vi).apply();form("",draft);}});
 }
 FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
 corner.rightMargin=dp(16);corner.topMargin=dp(6);root.addView(languages,corner);
 TextView credit=label("GFrameTV Memories · v3.35",14,MUTED);credit.setPadding(dp(20),dp(17),0,0);root.addView(credit,new FrameLayout.LayoutParams(-2,-2));
 TextView info=label(error,14,0xffffbe99);info.setVisibility(error.isEmpty()?View.GONE:View.VISIBLE);v.addView(info);
 modeBtn=action("",CYAN);
 modeBtn.setId(View.generateViewId());auroraRing(modeBtn,PANEL,CYAN);
 modeBtn.setBackground(box(PANEL));refreshModeBtn();
 modeBtn.setOnClickListener(x->{
  int combo=(mode*2+(panOnly?1:0)+1)%6;mode=combo/2;panOnly=combo%2==1;
  getPreferences(0).edit().putInt("mediaMode",mode)
   .putBoolean("photo_pan_only",panOnly).apply();refreshModeBtn();});
 v.addView(modeBtn,btnLp(52));
 // Weather location + screensaver time below the merged row.
 wxBtn=action("",CYAN);
 wxBtn.setId(View.generateViewId());auroraRing(wxBtn,PANEL,CYAN);
 wxBtn.setBackground(box(PANEL));refreshWxBtn();
 wxBtn.setOnClickListener(x->wxDialog());
 v.addView(wxBtn,btnLp(52));
 idleBtn=action("",CYAN);idleBtn.setId(View.generateViewId());auroraRing(idleBtn,PANEL,CYAN);
 idleBtn.setBackground(box(PANEL));refreshIdleBtn();
 idleBtn.setOnClickListener(x->{
  int[] mins={1,5,10,20,30,45,60};int cur=idleMinutes(),next=mins[0];
  for(int m:mins)if(m>cur){next=m;break;}
  getPreferences(0).edit().putInt("idle_minutes",next).apply();
  refreshIdleBtn();});
 v.addView(idleBtn,btnLp(52));
 // No Play button (Terry 2026-12-29): a valid album link plays
 // automatically (on launch and on QR pairing); Back from settings
 // returns to the slideshow.
 TextView hint=label(tr("Photos 30s · Muted clips up to 40s","Ảnh 30 giây · Video tối đa 40 giây, tắt tiếng"),13,MUTED);hint.setGravity(Gravity.CENTER);v.addView(hint);
 setupBtn=action("",LIME);
 setupBtn.setId(View.generateViewId());auroraRing(setupBtn,PANEL,LIME);
 setupBtn.setBackground(box(PANEL));setupBtn.setTextSize(16);
 setupBtn.setTypeface(Typeface.DEFAULT_BOLD);
 setupBtn.setOnClickListener(x->chooseLauncherDialog());
 v.addView(setupBtn,btnLp(56));refreshStatus();
 // Kids mode full row; TV settings (left) + Uninstall (right)
 // share row below (Terry 2026-12-29 20:31, swapped 20:56).
 kidsBtn=action("",0xffffd166);
 kidsBtn.setId(View.generateViewId());auroraRing(kidsBtn,PANEL,0xffffd166);
 kidsBtn.setBackground(box(PANEL));refreshKidsBtn();
 kidsBtn.setMaxLines(2);kidsBtn.setTextSize(15);
 kidsBtn.setOnClickListener(x->kidsEntry());
 v.addView(kidsBtn,btnLp(52));
 LinearLayout kidsRow=new LinearLayout(this);kidsRow.setOrientation(0);
 kidsRow.setClipChildren(false);kidsRow.setClipToPadding(false);
 LinearLayout.LayoutParams kidsRowLp=new LinearLayout.LayoutParams(-1,dp(52));
 kidsRowLp.topMargin=dp(10);v.addView(kidsRow,kidsRowLp);
 uninstallSelfBtn=action(tr("Uninstall GFrameTV","Gỡ GFrameTV"),0xffff9d8a);
 uninstallSelfBtn.setId(View.generateViewId());auroraRing(uninstallSelfBtn,PANEL,0xffff9d8a);
 uninstallSelfBtn.setBackground(box(PANEL));
 uninstallSelfBtn.setMaxLines(2);uninstallSelfBtn.setTextSize(15);
 // Admin PIN set: uninstalling GFrameTV requires the correct PIN
 // (requireKidsPin passes straight through when no PIN is set).
 rowIcon(uninstallSelfBtn,"trash");uninstallSelfBtn.setOnClickListener(x->requireKidsPin(()->uninstallSelfExplain(),true));
 LinearLayout.LayoutParams uninstallLp=new LinearLayout.LayoutParams(0,dp(52),1);
 uninstallLp.leftMargin=dp(10);
 tvSettingsBtn=action(tr("TV settings","Cài đặt TV"),CYAN);
 tvSettingsBtn.setId(View.generateViewId());auroraRing(tvSettingsBtn,PANEL,CYAN);
 tvSettingsBtn.setBackground(box(PANEL));
 // No kids PIN here on purpose: TV Settings stays freely accessible
 // even with an admin PIN set (Terry 2026-12-29, e.g. change Wi-Fi).
 rowIcon(tvSettingsBtn,"gear");tvSettingsBtn.setOnClickListener(x->openTvSettings());
 LinearLayout.LayoutParams tvLp=new LinearLayout.LayoutParams(0,dp(52),1);
 kidsRow.addView(tvSettingsBtn,tvLp);
 kidsRow.addView(uninstallSelfBtn,uninstallLp);
 TextView remoteHint=label(tr("Remote: OK/Up/Down opens apps \u00b7 Left/Right changes photo","Remote: OK/L\u00ean/Xu\u1ed1ng m\u1edf \u1ee9ng d\u1ee5ng \u00b7 Tr\u00e1i/Ph\u1ea3i chuy\u1ec3n \u1ea3nh"),13,MUTED);
 remoteHint.setGravity(Gravity.CENTER);remoteHint.setPadding(0,dp(6),0,dp(2));
 if(wide)rightWrap.addView(remoteHint,-1,-2);else col.addView(remoteHint,span,-2);
 langBtns[0].setNextFocusRightId(langBtns[1].getId());langBtns[0].setNextFocusDownId(qrBtn.getId());
 langBtns[1].setNextFocusLeftId(langBtns[0].getId());langBtns[1].setNextFocusDownId(qrBtn.getId());
 modeBtn.setNextFocusUpId(qrBtn.getId());modeBtn.setNextFocusDownId(wxBtn.getId());
 wxBtn.setNextFocusUpId(modeBtn.getId());wxBtn.setNextFocusDownId(idleBtn.getId());
 idleBtn.setNextFocusUpId(wxBtn.getId());idleBtn.setNextFocusDownId(setupBtn.getId());
 setupBtn.setNextFocusLeftId(update.getId());
 setupBtn.setNextFocusUpId(idleBtn.getId());
 setupBtn.setNextFocusDownId(kidsBtn.getId());
 kidsBtn.setNextFocusUpId(setupBtn.getId());
 kidsBtn.setNextFocusDownId(tvSettingsBtn.getId());
 tvSettingsBtn.setNextFocusRightId(uninstallSelfBtn.getId());
 tvSettingsBtn.setNextFocusUpId(kidsBtn.getId());
 tvSettingsBtn.setNextFocusDownId(update.getId());
 uninstallSelfBtn.setNextFocusLeftId(tvSettingsBtn.getId());
 uninstallSelfBtn.setNextFocusUpId(kidsBtn.getId());
 uninstallSelfBtn.setNextFocusDownId(update.getId());
 update.setNextFocusDownId(support.getId());update.setNextFocusRightId(setupBtn.getId());
 support.setNextFocusUpId(update.getId());support.setNextFocusRightId(setupBtn.getId());
 support.setNextFocusDownId(guide.getId());
 guide.setNextFocusUpId(support.getId());guide.setNextFocusRightId(setupBtn.getId());
 guide.setNextFocusDownId(update.getId());
 qrBtn.setNextFocusUpId(langBtns[0].getId());
 // QR above link: Down QR -> ▾ history -> Delete -> Transition.
 Button fieldFirst=dropRef[0]!=null?dropRef[0]:resetRef[0];
 if(fieldFirst!=null){
  qrBtn.setNextFocusDownId(fieldFirst.getId());
  qrBtn.setNextFocusRightId(fieldFirst.getId());
  fieldFirst.setNextFocusLeftId(qrBtn.getId());
  fieldFirst.setNextFocusUpId(qrBtn.getId());
  fieldFirst.setNextFocusDownId(modeBtn.getId());
  modeBtn.setNextFocusUpId(resetRef[0]!=null
   ?resetRef[0].getId():fieldFirst.getId());
  if(dropRef[0]!=null&&resetRef[0]!=null){
   dropRef[0].setNextFocusRightId(resetRef[0].getId());
   resetRef[0].setNextFocusLeftId(dropRef[0].getId());
   resetRef[0].setNextFocusUpId(qrBtn.getId());
   resetRef[0].setNextFocusDownId(modeBtn.getId());
  }
 }else{
  qrBtn.setNextFocusDownId(modeBtn.getId());
  modeBtn.setNextFocusUpId(qrBtn.getId());
 }
 setContentView(root);
 View first=draft.trim().isEmpty()?qrBtn:modeBtn;
 root.post(()->first.requestFocus());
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
   public void onLongPress(MotionEvent e){held=true;if(id==generation)form("");}
  }
  Touch touch=new Touch();
  GestureDetector detector=new GestureDetector(this,touch);
  frame.setOnTouchListener((v,e)->{
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN)touch.twice=false;
   detector.onTouchEvent(e);
   if(e.getActionMasked()==MotionEvent.ACTION_UP&&!touch.held&&!touch.twice){
    float dx=e.getX()-touch.startX,dy=e.getY()-touch.startY;
    if(Math.abs(dx)>=dp(48)&&Math.abs(dx)>Math.abs(dy)*1.3f)touch.move(dx<0?1:-1);
   }
   return true;
  });
 }
 void play(){
 cancel();albumField=null;final int choice=mode;playing=true;int id=generation;String url=link;
 getWindow().getDecorView().setSystemUiVisibility(5894);
 FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);
 frame.setFocusable(true);playFrame=frame;
 Motion motion=new Motion();
 if(screen!=null && screen.current!=null)motion.show(screen.current,screen.caption,screen.focus);
 screen=motion;frame.addView(motion);
 ImageView still=new ImageView(this);
 still.setBackgroundColor(Color.BLACK);still.setScaleType(ImageView.ScaleType.FIT_CENTER);
 still.setVisibility(View.GONE);frame.addView(still,new FrameLayout.LayoutParams(-1,-1));
 Runnable clearStill=()->{still.setVisibility(View.GONE);still.setImageDrawable(null);};
 TextView loading=label(tr("Opening album…","Đang mở album…"),18,Color.WHITE);loading.setGravity(Gravity.CENTER);frame.addView(loading);
 if(motion.current!=null)loading.setVisibility(View.GONE);
 String initial=displayed;
 java.util.concurrent.BlockingQueue<Integer> moves=new java.util.concurrent.ArrayBlockingQueue<>(8);
 controls(frame,id,moves);moveQueue=moves;moveGen=id;
 if(launchedApp){launchedApp=false;moves.offer(1);}
 addTvUi(frame);setContentView(frame);frame.post(()->frame.requestFocus());
 Disk disk=new Disk(getCacheDir(),url);
 android.graphics.Point pixels=new android.graphics.Point();
 getWindowManager().getDefaultDisplay().getRealSize(pixels);
 final int width=Math.max(1,pixels.x),height=Math.max(1,pixels.y);
 worker=new Thread(()->{
 final FaceScratch scratch=new FaceScratch();
 final ClipCache clips=choice==0?null:new ClipCache(getCacheDir(),width,height);
 ExecutorService net=Executors.newSingleThreadExecutor();
 activeClips=clips;activeNet=net;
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
     Album a=reload?Album.read(url):current;if(reload)a.playback(choice);
     if(reload)rememberAlbum(url,a.title);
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
    Album a=Album.read(url);a.playback(choice);
    rememberAlbum(url,a.title);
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
      @Override protected void onDraw(Canvas c){caption(c,caption,trayAlpha,SystemClock.uptimeMillis()-start,layoutNow);}
     };
     videoLabels=labels;if(rowOpen)labels.trayAlpha=0f;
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
     public void onViewDetachedFromWindow(View v){labels.removeCallbacks(labels.whiten);labels.index++;if(videoLabels==labels)videoLabels=null;}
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
 }catch(InterruptedException stopped){return;}finally{scratch.clear();net.shutdownNow();
  if(activeNet==net)activeNet=null;
  if(clips!=null){if(activeClips==clips)activeClips=null;clips.close();}}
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
  final Runnable release=()->{Bitmap old=previous;previous=null;oldCaption="";
   if(old!=null&&old!=current)old.recycle();invalidate();};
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
    // Location line = weather line size (ClockCluster.LINE_SP, Terry
    // 2026-12-28); pin + gap in captionRow scale from locSize. Date
    // caption size above is unchanged.
    locSize=ClockCluster.LINE_SP*step;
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
   Bitmap replaced=previous;
   previous=current;oldStart=start;current=next;start=SystemClock.uptimeMillis();index++;
   if(replaced!=null&&replaced!=current&&replaced!=previous)replaced.recycle();
   invalidate();
  }
  float captionAlpha;
  // Caption fade for the app tray (see fadeCaption): 1 = shown.
  float trayAlpha=1f;
  android.animation.ValueAnimator trayAnim;
  void setCaptionHidden(boolean hidden,long ms){
   float target=hidden?0f:1f;
   if(trayAnim!=null)trayAnim.cancel();
   if(trayAlpha==target){invalidate();return;}
   trayAnim=android.animation.ValueAnimator.ofFloat(trayAlpha,target);
   trayAnim.setDuration(ms);
   trayAnim.addUpdateListener(a->{trayAlpha=(float)a.getAnimatedValue();invalidate();});
   trayAnim.start();
  }
  void layer(Canvas c,Bitmap photo,long age,boolean backwards,int alpha){
   int w=getWidth(),h=getHeight();
   if(w==0||h==0)return;
   float[] group=photo==current?focus:oldFocus;
   boolean closeup=!panOnly&&pan.canZoom(photo.getWidth(),photo.getHeight(),w,h,group);
   pan.frame(photo.getWidth(),photo.getHeight(),w,h,age,backwards,closeup);
   captionAlpha=closeup?Math.max(0f,Math.min(1f,(28000-age)/800f)):1f;
   if(closeup)pan.focus(photo.getWidth(),photo.getHeight(),age,group);
   dst.set(0,0,w,h);
   source.set((float)pan.left,(float)pan.top,(float)(pan.left+pan.width),(float)(pan.top+pan.height));
   matrix.setRectToRect(source,dst,Matrix.ScaleToFit.FILL);
   paint.setAlpha(alpha);
   c.drawBitmap(photo,matrix,paint);
  }
  protected void onDraw(Canvas c){
   if(!active||current==null)return;
   long now=SystemClock.uptimeMillis(),age=now-start;
   if(age>=Movie.FADE&&previous!=null){Bitmap old=previous;previous=null;
    if(old!=current)old.recycle();}
   if(previous!=null){
    layer(c,previous,now-oldStart,oldReverse,255);
    float a=(float)(0.5-0.5*Math.cos(Math.PI*age/Movie.FADE));
    caption(c,oldCaption,captionAlpha*trayAlpha,now-oldStart,layoutOld);
    layer(c,current,age,reverse,Math.round(a*255));
    caption(c,caption,a*captionAlpha*trayAlpha,age,layoutNow);
   }else {layer(c,current,age,reverse,255);caption(c,caption,captionAlpha*trayAlpha,age,layoutNow);}
   // No movement before pan starts, or after it and the last caption change finish.
   if(previous==null&&age<1500){postInvalidateDelayed(1500-age);return;}
   if(age< (!panOnly&&pan.canZoom(current.getWidth(),current.getHeight(),getWidth(),getHeight(),focus)?28000:29000))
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
