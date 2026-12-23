package io.github.terry.gframe;

final class VideoLayout {
 final int width,height;
 final boolean bars;
 VideoLayout(int screenW,int screenH,int w,int h){
  double fit=Math.min(screenW/(double)w,screenH/(double)h);
  width=Math.max(1,(int)Math.round(w*fit));
  height=Math.max(1,(int)Math.round(h*fit));
  bars=width<screenW||height<screenH;
 }
}
