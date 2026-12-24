package io.github.terry.gframe;
public class NeonTest {
 public static void main(String[] args){
  if(Neon.HOUR*5!=Neon.MINUTE*4)throw new AssertionError();
  for(double t:new double[]{0,.25,.5,.75,.9,.95,1})
   if(Math.abs(Neon.glow(t)-(t>=.9?0:1-t))>1e-6)throw new AssertionError();
  if(Neon.alpha(2999)!=0||Neon.alpha(3450)!=128||Neon.alpha(3900)!=255)throw new AssertionError();
  Neon.Session s=new Neon.Session();
  for(int width=20;width<=100;width++){
   float top=Neon.topBaseline(width/2f,-22)-22;
   assert Math.abs(Math.hypot(width/2f,225-top)-232)<0.001;
  }
  for(boolean next:new boolean[]{false,true})for(int tap:new int[]{0,50,500,2999,3000,3200}){
   s.begin(100,next);
   if(tap>0)assert s.firstFrame(100);
   long start=100+tap;
   assert s.startPhoto(start);
   assert !s.pending()&&!s.firstFrame(start+10);
   assert s.reveal==start&&s.advance==next;
   assert Neon.alpha(s.elapsed(start))==0;
   assert Neon.alpha(s.elapsed(start+450))==128;
   assert !s.startPhoto(start+600);
   assert Neon.alpha(s.elapsed(start+900))==255;
   s.reset();
   assert s.reveal<0&&s.sent<0;
  }
  for(int delay:new int[]{0,800,2500}){
   s.begin(100,true);
   long submit=100+delay;
   if(s.elapsed(submit)!=0||!s.firstFrame(submit)||s.firstFrame(submit+900))throw new AssertionError();
   if(s.elapsed(submit+2999)>=Neon.HOLD||!s.startPhoto(submit+3000)||s.elapsed(submit+3000)!=Neon.HOLD)throw new AssertionError();
   s.reset();
   if(s.firstFrame(submit+5000)||s.pending()||s.advance)throw new AssertionError();
  }
  if(Neon.FRAMES!=9||Neon.frameDelay(0)!=0||Neon.frameDelay(8)!=900)throw new AssertionError();
  for(int i=1;i<9;i++)if(Neon.frameDelay(i)<=Neon.frameDelay(i-1))throw new AssertionError();
  System.out.println("Neon OK");
 }
}
