package io.github.terry.gframe;
import android.media.*;
import android.graphics.SurfaceTexture;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;

final class Movie implements TextureView.SurfaceTextureListener {
 static final int FADE=1100;
 final FrameLayout root,layer;
 final java.util.concurrent.CountDownLatch released=new java.util.concurrent.CountDownLatch(1);
 volatile boolean revealed;
 static void fade(View v,float alpha,Runnable after){
  v.animate().alpha(alpha).setDuration(FADE).setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator()).withEndAction(after).start();
 }
 boolean freeze(ImageView still){
  if(!revealed||!view.isAvailable())return false;
  try{
   double scale=Math.min(1,960.0/Math.max(view.getWidth(),view.getHeight()));
   android.graphics.Bitmap b=view.getBitmap(Math.max(1,(int)(view.getWidth()*scale)),Math.max(1,(int)(view.getHeight()*scale)));
   if(b!=null){
    still.animate().cancel();
    android.graphics.drawable.Drawable old=still.getDrawable();
    still.setImageBitmap(b);still.setAlpha(1f);still.setVisibility(View.VISIBLE);
    if(old instanceof android.graphics.drawable.BitmapDrawable){
     android.graphics.Bitmap prior=((android.graphics.drawable.BitmapDrawable)old).getBitmap();
     if(prior!=null&&prior!=b)prior.recycle();
    }
    return true;
   }
  }catch(RuntimeException|OutOfMemoryError unavailable){ /* Allow playback to continue on low-memory devices. */ }
  return false;
 }
 final TextureView view;
 final View backdrop;
 int videoWidth,videoHeight;
 final View.OnLayoutChangeListener resized=(v,l,t,r,b,ol,ot,or,ob)->{
  if(r-l!=or-ol||b-t!=ob-ot)layoutVideo();
 };
 void layoutVideo(){
  if(stopped||videoWidth<=0||videoHeight<=0||root.getWidth()==0||root.getHeight()==0)return;
  VideoLayout fit=new VideoLayout(root.getWidth(),root.getHeight(),videoWidth,videoHeight);
  backdrop.setVisibility(fit.bars?View.VISIBLE:View.GONE);
  view.setLayoutParams(new FrameLayout.LayoutParams(fit.width,fit.height,Gravity.CENTER));
 }
 final Handler ui=new Handler(Looper.getMainLooper());
 final HandlerThread thread=new HandlerThread("Preview");
 final Handler bg;
 volatile boolean stopped,done;

 volatile String error="";

 boolean started;
 MediaPlayer player;
 Surface surface;

 final Runnable ready;
 final Thread playback;
 Movie(FrameLayout root,Thread playback,Runnable ready){
  this.playback=playback;

  this.ready=ready;
  this.root=root;
  layer=new FrameLayout(root.getContext());layer.setBackgroundColor(0xff000000);layer.setAlpha(0.01f);
  thread.start();bg=new Handler(thread.getLooper());
  backdrop=new View(root.getContext());
  backdrop.setBackgroundColor(0xff000000);
  backdrop.setVisibility(View.GONE);
  view=new TextureView(root.getContext());view.setSurfaceTextureListener(this);
 }
 File file;
 void start(File local,View labels){
  file=local;
  root.addOnLayoutChangeListener(resized);
  root.addView(layer,new FrameLayout.LayoutParams(-1,-1));
  layer.addView(backdrop,new FrameLayout.LayoutParams(-1,-1));
  layer.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  // Draw captions above the black bars and the video, inside the same crossfade.
  layer.addView(labels,new FrameLayout.LayoutParams(-1,-1));
 }
 void releasePlayer(){

  if(player!=null){player.release();player=null;}
  file=null; // File ownership belongs to ClipCache.
 }
 void finish(String why){
  if(stopped||done)return;
  error=why;done=true;java.util.concurrent.locks.LockSupport.unpark(playback);
 }
 final Runnable end=()->finish("");
 void armEnd(){
  bg.removeCallbacks(end);
  int duration=player.getDuration();bg.postDelayed(end,duration>0?Math.min(60500,duration+500):60500);
 }
 void prepare(){
  if(stopped)return;
  try{
   MediaPlayer p=new MediaPlayer();player=p;
   p.setVolume(0,0);p.setSurface(surface);
   p.setOnErrorListener((q,what,extra)->{
    if(q==player)bg.post(()->{if(q==player)finish("MP4 "+extra);});
    return true;
   });
   p.setOnCompletionListener(q->{if(q==player){bg.removeCallbacks(end);end.run();}});
   p.setOnPreparedListener(q->{
    if(stopped||q!=player)return;
    try{
     int w=q.getVideoWidth(),h=q.getVideoHeight(),d=q.getDuration();
     if(w<=0||h<=0||d<=0){finish("Format");return;}

     ui.post(()->{
      if(stopped)return;

      videoWidth=w;videoHeight=h;layoutVideo();
     });
     q.start();started=true;
     armEnd();
    }catch(RuntimeException e){finish("Decoder");}
   });
   p.setDataSource(file.getAbsolutePath());
   p.prepareAsync();
   // Only the local decoder has a start watchdog. Downloads have no overall deadline.
   bg.postDelayed(()->{if(!done&&!stopped&&!started)finish("Decoder");},15000);
  }catch(IOException|RuntimeException e){finish("Decoder");}
 }
 void stop(){
  if(stopped)return;
  stopped=true;done=true;java.util.concurrent.locks.LockSupport.unpark(playback);
  bg.removeCallbacksAndMessages(null);
  bg.post(()->{
   try{releasePlayer();}catch(RuntimeException ignored){}
   finally{
    try{if(surface!=null)surface.release();}
    finally{surface=null;released.countDown();thread.quitSafely();}
   }
  });
  root.removeOnLayoutChangeListener(resized);
  layer.animate().cancel();root.removeView(layer);
 }
 public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){
  if(stopped)return;
  surface=new Surface(t);bg.post(this::prepare);
 }
 public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(!stopped)ui.post(this::stop);return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture t){
  if(stopped||revealed||videoWidth<=0)return;
  revealed=true;
  ready.run();
  fade(layer,1f,()->{if(!stopped)root.invalidate();});
 }
 public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
}
