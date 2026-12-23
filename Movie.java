package io.github.terry.gframe;
import android.media.*;
import android.graphics.SurfaceTexture;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;

final class Movie implements TextureView.SurfaceTextureListener {
 final FrameLayout root;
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
 volatile boolean stopped,done,repeating;
 final ClipCache repeatUntil;
 volatile String error="";

 boolean started;
 MediaPlayer player;
 Surface surface;

 final Runnable ready;
 Movie(FrameLayout root,ClipCache repeatUntil,Runnable ready){
  this.repeatUntil=repeatUntil;
  this.ready=ready;
  this.root=root;
  thread.start();bg=new Handler(thread.getLooper());
  backdrop=new View(root.getContext());
  backdrop.setBackgroundColor(0xff000000);
  backdrop.setVisibility(View.GONE);
  view=new TextureView(root.getContext());view.setSurfaceTextureListener(this);
 }
 File file;
 void start(File local){
  file=local;
  root.addOnLayoutChangeListener(resized);
  root.addView(backdrop,new FrameLayout.LayoutParams(-1,-1));
  view.setAlpha(0.01f);root.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
 }
 void releasePlayer(){

  if(player!=null){player.release();player=null;}
  if(file!=null)file.delete();
 }
 void finish(String why){
  if(stopped||done)return;
  error=why;done=true;
 }
 // Keep the same decoder, surface and local file when a replacement is still downloading.
 final Runnable end=this::endPart;
 void endPart(){
  if(stopped||done)return;
  if(repeatUntil==null||repeatUntil.canAdvance()){finish("");return;}
  try{
   repeating=true;
   if(player.isPlaying()){player.pause();player.seekTo(0);}
   player.start();
   armEnd();
  }catch(RuntimeException e){finish("Decoder");}
 }
 void armEnd(){
  bg.removeCallbacks(end);
  bg.postDelayed(end,Math.min(60500,player.getDuration()+500));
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
      ready.run();view.setAlpha(1f);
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
  stopped=true;done=true;
  bg.removeCallbacksAndMessages(null);
  bg.post(()->{releasePlayer();if(surface!=null)surface.release();thread.quitSafely();});
  root.removeOnLayoutChangeListener(resized);
  root.removeView(view);
  root.removeView(backdrop);
 }
 public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){
  if(stopped)return;
  surface=new Surface(t);bg.post(this::prepare);
 }
 public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(!stopped)ui.post(this::stop);return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture t){}
 public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
}
