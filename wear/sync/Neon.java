package io.github.terry.gframe;

final class Neon {
 static final int FRAMES=9;
 static long frameDelay(int i){return Math.round(FADE*i/(double)(FRAMES-1));}
 static final class Session {
  long wake=-1, sent=-1, reveal=-1;
  boolean advance;
  void reset(){wake=sent=reveal=-1;advance=false;}
  void begin(long now,boolean next){wake=now;sent=reveal=-1;advance=next;}
  boolean pending(){return wake>=0&&sent<0;}
  boolean firstFrame(long now){
   if(!pending())return false;
   sent=now;
   return true;
  }
  // Start the fade only once, after the photo is ready, even on a slow decode.
  boolean startPhoto(long now){
   if(reveal>=0)return false;
   if(sent<0)sent=now;
   reveal=now;
   return true;
  }
  long elapsed(long now){
   if(reveal>=0)return HOLD+Math.max(0,now-reveal);
   return sent<0?0:Math.min(HOLD-1,Math.max(0,now-sent));
  }
 }
 static float topBaseline(float halfWidth,float inkTop){
  float radius=233-1;
  return 225-(float)Math.sqrt(radius*radius-halfWidth*halfWidth)-inkTop;
 }
 static final int MINUTE=195, HOUR=156;
 static final long HOLD=3000, FADE=900, CAPTION=5000;
 static double glow(double t){return Math.max(0,Math.min(1-t,(.9-t)/.6));}
 static int alpha(long time){
  double t=Math.max(0,Math.min(1,(time-HOLD)/(double)FADE));
  return (int)Math.round(255*t*t*(3-2*t));
 }
}
