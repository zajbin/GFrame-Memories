package io.github.terry.gframe;

final class Neon {
 static final int MINUTE=180, HOUR=144;
 static final long HOLD=3000, FADE=900, CAPTION=5000;
 static double glow(double t){return Math.max(0,Math.min(1-t,(.9-t)/.6));}
 static int alpha(long time){
  double t=Math.max(0,Math.min(1,(time-HOLD)/(double)FADE));
  return (int)Math.round(255*t*t*(3-2*t));
 }
}
