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
 volatile boolean stopped,done;
 volatile String error="";
 volatile VideoStream stream;
 MediaPlayer player;
 Surface surface;
 int part,duration,format;
 long deadline;
 final Runnable ready;
 Movie(FrameLayout root,Runnable ready){
  this.ready=ready;
  this.root=root;
  thread.start();bg=new Handler(thread.getLooper());
  view=new TextureView(root.getContext());view.setSurfaceTextureListener(this);
 }
 String url;
 void start(String base){
  url=base;
  view.setAlpha(0.01f);root.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
 }
 void releasePlayer(){
  if(stream!=null)stream.close();
  if(player!=null){player.release();player=null;}
  stream=null;
 }
 void finish(String why){
  if(stopped||done)return;
  error=why;done=true;
 }
 void fail(String why){
  if(stopped||done)return;
  if(format==22&&duration==0){prepare(18);return;}
  finish(why);
 }
 void prepare(int quality){
  if(stopped)return;
  releasePlayer();format=quality;
  try{
   VideoStream data=new VideoStream(url,quality);stream=data;
   if(stopped){data.close();return;}
   MediaPlayer p=new MediaPlayer();player=p;
   p.setVolume(0,0);p.setSurface(surface);
   p.setOnErrorListener((q,what,extra)->{
    if(q==player)bg.post(()->{if(q==player)fail("MP4 "+extra);});
    return true;
   });
   p.setOnCompletionListener(q->{if(q==player)finish("");});
   p.setOnPreparedListener(q->{
    if(stopped||q!=player)return;
    try{
     int w=q.getVideoWidth(),h=q.getVideoHeight(),d=q.getDuration();
     if(w<=0||h<=0||Math.max(w,h)>1280||Math.min(w,h)>720||d<=0){fail("Format");return;}
     duration=d;
     ui.post(()->{
      if(stopped)return;
      ready.run();view.setAlpha(1f);
      double ratio=Math.min(root.getWidth()/(double)w,root.getHeight()/(double)h);
      view.setLayoutParams(new FrameLayout.LayoutParams((int)(w*ratio),(int)(h*ratio),Gravity.CENTER));
     });
     playPart();
    }catch(RuntimeException e){finish("Decoder");}
   });
   p.setOnSeekCompleteListener(q->{if(!stopped&&player==q)playPart();});
   p.setDataSource(new MediaDataSource(){
    public long getSize(){return data.length;}
    public int readAt(long pos,byte[] b,int off,int size)throws IOException{return data.read(pos,b,off,size);}
    public void close(){data.close();}
   });
   p.prepareAsync();
  }catch(IOException e){String msg=e.getMessage();fail(msg!=null&&msg.matches("HTTP [0-9]+|Range|MP4")?msg:"Network");}
  catch(RuntimeException e){fail("Decoder");}
 }
 void playPart(){
  if(stopped||done)return;
  try{
   player.start();deadline=SystemClock.elapsedRealtime()+Math.min(duration,Highlights.count(duration)==1?60000:10000);
   bg.removeCallbacks(tick);bg.postDelayed(tick,80);
  }catch(RuntimeException e){finish("Decoder");}
 }
 final Runnable tick=new Runnable(){
  public void run(){
   if(stopped||done)return;
   try{
    if(player.getCurrentPosition()<Highlights.end(duration,part)&&SystemClock.elapsedRealtime()<deadline){
     bg.postDelayed(this,50);return;
    }
    player.pause();
    if(++part>=Highlights.count(duration)){finish("");return;}
    int target=Highlights.start(duration,part);
    if(Build.VERSION.SDK_INT>=26)player.seekTo(target,MediaPlayer.SEEK_CLOSEST);
    else player.seekTo(target);
   }catch(RuntimeException e){finish("Seek");}
  }
 };
 void stop(){
  if(stopped)return;
  stopped=true;done=true;
  bg.removeCallbacksAndMessages(null);
  bg.post(()->{releasePlayer();if(surface!=null)surface.release();thread.quitSafely();});
  root.removeView(view);
 }
 public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){
  if(stopped)return;
  surface=new Surface(t);bg.post(()->prepare(22));
 }
 public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(!stopped)ui.post(this::stop);return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture t){}
 public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
}
