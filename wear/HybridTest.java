package io.github.terry.gframe;
import java.util.*;
public class HybridTest {
 public static void main(String[] args){
  assert Hybrid.weekday(5,true).equals("Thứ Năm");
  assert Hybrid.weekday(5,false).equals("Thursday");
  for(boolean vi:new boolean[]{true,false}){
   Set<String> names=new HashSet<>();
   for(int i=1;i<=7;i++)assert names.add(Hybrid.weekday(i,vi));
  }
  Set<String> files=new HashSet<>();
  for(int k=1;k<=6;k++)for(int t=0;t<1440;t++){
   String time=String.format(Locale.US,"%02d:%02d",t/60,t%60);
   for(int i=0;i<5;i++)files.add(Hybrid.glyph(k,i,time.charAt(i)));
  }
  for(String file:files)assert file.matches("cy[1-6][hm]([0-9]|10)");
  assert files.size()==106;
  assert Math.abs(Hybrid.R*466/450-228)<0.001;
  System.out.println("PASS 14 weekdays, 8640 clock combinations and 106 glyphs");
 }
}
