package io.github.terry.gframe;
import java.util.Random;

// 1..6 Digital, 7..12 Analog. Zero means no pending change.
final class Rotation {
 private final Random random=new Random();
 private int pending;
 private boolean asleep;
 void wake(){asleep=false;}
 void clear(){pending=0;}
 private int pick(int current,boolean mixed){
  int offset=mixed||current<=6?0:6;
  int draw=offset+1+random.nextInt(mixed?11:5);
  return draw>=current?draw+1:draw;
 }
 void photo(int current,boolean mixed,boolean fixed){
  if(!asleep&&current>6&&pending==0&&(mixed||!fixed))pending=pick(current,mixed);
 }
 int hide(int current,boolean mixed,boolean fixed){
  if(asleep)return current;
  asleep=true;
  int next=current;
  if(mixed||!fixed){
   if(current<=6)next=pick(current,mixed);
   else if(pending!=0)next=pending;
  }
  clear();
  return next;
 }
}
