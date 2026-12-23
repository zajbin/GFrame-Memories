package io.github.terry.gframe;
class LayoutTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void fit(int sw,int sh,int w,int h,int x,int y){
  VideoLayout v=new VideoLayout(sw,sh,w,h);
  check(v.width==x&&v.height==y&&v.bars==(x<sw||y<sh));
 }
 public static void main(String[] args){
  fit(1920,1080,640,360,1920,1080);
  fit(1080,1920,360,640,1080,1920);
  fit(1920,1080,360,640,608,1080);
  fit(1080,1920,640,360,1080,608);
  fit(1280,800,1920,1080,1280,720);
  fit(720,1600,360,640,720,1280);
  System.out.println("PASS: six video fits and letterbox bounds");
 }
}
