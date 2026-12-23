package io.github.terry.gframe;
class CaptionToneTest {
 public static void main(String[] args){
  for(int c:new int[]{0xff39ff14,0xff00f4ff}){
   for(int t:new int[]{0,9000,9999,10000})if(CaptionTone.at(c,t)!=c)throw new AssertionError();
   int mid=CaptionTone.at(c,10150);
   if(mid==c||mid==-1||CaptionTone.at(c,10300)!=-1||CaptionTone.at(c,30000)!=-1)throw new AssertionError();
  }
  System.out.println("PASS: hold and fade");
 }
}
