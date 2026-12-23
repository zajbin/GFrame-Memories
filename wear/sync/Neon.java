package io.github.terry.gframe;

final class Neon {
 static final int FRAMES=9;
 static long frameDelay(int i){return Math.round(FADE*i/(double)(FRAMES-1));}
 static final class Session {
  long wake=-1, sent=-1;
  boolean advance;
  void reset(){wake=sent=-1;advance=false;}
  void begin(long now,boolean next){wake=now;sent=-1;advance=next;}
  boolean pending(){return wake>=0&&sent<0;}
  boolean firstFrame(long now){
   if(!pending())return false;
   sent=now;
   return true;
  }
  boolean canTap(boolean analog,long now){
   return !analog || (sent>=0 && elapsed(now)>HOLD);
  }
  long elapsed(long now){return sent<0?0:Math.max(0,now-sent);}
 }
 static final int MINUTE=195, HOUR=156;
 static final long HOLD=3000, FADE=900, CAPTION=5000;
 static double glow(double t){return Math.max(0,Math.min(1-t,(.9-t)/.6));}
 static int alpha(long time){
  double t=Math.max(0,Math.min(1,(time-HOLD)/(double)FADE));
  return (int)Math.round(255*t*t*(3-2*t));
 }
}
