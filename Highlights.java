package io.github.terry.gframe;
import java.util.Random;

final class Highlights {
 static final long MAX=60000000L;
 // Microseconds. Keep repeats apart if the source is long enough.
 static long start(long duration,long prior,Random random){
  long range=duration-MAX;
  if(range<=0)return 0;
  long gap=Math.min(MAX,range/3);
  long a=prior<0?0:Math.max(0,prior-gap);
  long b=prior<0?0:Math.min(range,prior+gap);
  long pick=(long)(random.nextDouble()*(range-b+a+1));
  return pick<a?pick:b+pick-a;
 }
 static int[] formats(int w,int h,int sourceW,int sourceH){
  int large=Math.max(w,h),small=Math.min(w,h);
  if(sourceW>0&&sourceH>0){
   large=Math.min(large,Math.max(sourceW,sourceH));
   small=Math.min(small,Math.min(sourceW,sourceH));
  }
  if(large>=1920&&small>=1080)return new int[]{37,22,18};
  if(large>=1280&&small>=720)return new int[]{22,18};
  return new int[]{18};
 }
 static String photo(int w,int h,int sourceW,int sourceH){
  int edge=Math.max(1,Math.max(w,h));
  int limit=Math.max(sourceW,sourceH);
  if(limit>0)edge=Math.min(edge,limit);
  return "=w"+edge+"-h"+edge;
 }
}
