package io.github.terry.gframe;
public class NeonTest {
 public static void main(String[] args){
  if(Neon.HOUR*5!=Neon.MINUTE*4)throw new AssertionError();
  for(double t:new double[]{0,.25,.5,.75,.9,.95,1})
   if(Math.abs(Neon.glow(t)-(t>=.9?0:1-t))>1e-6)throw new AssertionError();
  if(Neon.alpha(2999)!=0||Neon.alpha(3450)!=128||Neon.alpha(3900)!=255)throw new AssertionError();
  System.out.println("Neon OK");
 }
}
