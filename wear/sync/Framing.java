package io.github.terry.gframe;
final class Framing {
 static final int SIZE=466, LANDSCAPE=SIZE-65;
 final float x,y,w,h;
 Framing(int width,int height){
  if(width>height){
   h=LANDSCAPE;w=width*h/height;x=(SIZE-w)/2;y=0;
  }else{
   w=SIZE;h=height*w/width;x=0;y=(SIZE-h)/2;
  }
 }
}
