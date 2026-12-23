package io.github.terry.gframe;
public class NeonTest {
 public static void main(String[] args){
  if(Neon.HOUR*5!=Neon.MINUTE*4)throw new AssertionError();
  for(double t:new double[]{0,.25,.5,.75,.9,.95,1})
   if(Math.abs(Neon.glow(t)-(t>=.9?0:1-t))>1e-6)throw new AssertionError();
  if(Neon.alpha(2999)!=0||Neon.alpha(3450)!=128||Neon.alpha(3900)!=255)throw new AssertionError();
  Neon.Session s=new Neon.Session();
  if(!s.canTap(false,0)||s.canTap(true,60001))throw new AssertionError();
  s.begin(100,false);s.firstFrame(200);
  if(s.canTap(true,3199)||!s.canTap(true,4100)||!s.canTap(true,12000))throw new AssertionError();
  s.reset();
  for(int delay:new int[]{0,800,2500}){
   s.begin(100,true);
   long submit=100+delay;
   if(s.elapsed(submit)!=0||!s.firstFrame(submit)||s.firstFrame(submit+900))throw new AssertionError();
   if(s.elapsed(submit+2999)>=Neon.HOLD||s.elapsed(submit+3000)!=Neon.HOLD)throw new AssertionError();
   s.reset();
   if(s.firstFrame(submit+5000)||s.pending()||s.advance)throw new AssertionError();
  }
  if(Neon.FRAMES!=9||Neon.frameDelay(0)!=0||Neon.frameDelay(8)!=900)throw new AssertionError();
  for(int i=1;i<9;i++)if(Neon.frameDelay(i)<=Neon.frameDelay(i-1))throw new AssertionError();
  System.out.println("Neon OK");
 }
}
