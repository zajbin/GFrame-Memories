package io.github.terry.gframe;
class PowerTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  WakeGate g=new WakeGate(); Rotation r=new Rotation();long t=0;int id=8;
  for(int i=0;i<100;i++){
   r.photo(id,true,false);
   check(g.off(t));check(!g.off(t+500));
   t+=59999;check(!g.rotate(t));check(!g.wake(t,true));r.wake();
   t+=7200000;check(!g.rotate(t)&&!g.take(true));
  }
  for(int i=0;i<12000;i++){
   r.photo(id,true,false);
   check(g.off(t));check(!g.rotate(t+59999));
   t+=(i%2==0?60000:3600000);
   check(g.rotate(t));int next=r.hide(id,true,false);check(next!=id);id=next;
   check(!g.rotate(t+10));check(g.wake(t,true));r.wake();
   check(g.take(true));check(!g.take(true));
   t+=3600000;check(!g.rotate(t));
  }
  check(g.off(t)&&g.rotate(t+60000)&&!g.wake(t+60000,false));
  System.out.println("PASS: 100 short sleeps, 12000 eligible cycles, long awake, no second advance, empty cache");
 }
}
