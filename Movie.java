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
  view=new TextureView(root.getContext());view.setSurfaceTextureListener(this);
 }
 File file;
 void start(File local){
  file=local;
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
      double ratio=Math.min(1.0,Math.min(root.getWidth()/(double)w,root.getHeight()/(double)h));
      view.setLayoutParams(new FrameLayout.LayoutParams((int)(w*ratio),(int)(h*ratio),Gravity.CENTER));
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
  root.removeView(view);
 }
 public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){
  if(stopped)return;
  surface=new Surface(t);bg.post(this::prepare);
 }
 public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(!stopped)ui.post(this::stop);return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture t){}
 public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
}
