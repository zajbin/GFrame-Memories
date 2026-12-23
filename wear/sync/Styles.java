package io.github.terry.gframe;
import java.util.Random;
final class Styles {
 static final int COUNT=6;
 private final Random rng=new Random();
 int value;
 void choose(int fixed){
  if(fixed>=1&&fixed<=COUNT){value=fixed;return;}
  int n=1+rng.nextInt(value==0?COUNT:COUNT-1);
  value=value!=0&&n>=value?n+1:n;
 }
}
