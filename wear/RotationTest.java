package io.github.terry.gframe;
class RotationTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Rotation r=new Rotation();
  for(int i=1;i<=12;i++){
   r.wake();r.photo(i,false,true);check(r.hide(i,false,true)==i);
   r.wake();if(i>6){check(r.hide(i,true,false)==i);r.wake();}
   r.photo(i,false,false);
   int next=r.hide(i,false,false);
   check(next!=i&&(next<=6)==(i<=6));
   check(r.hide(next,false,false)==next);
  }
  int current=1,mask=0;
  for(int i=0;i<12000;i++){
   r.wake();r.photo(current,true,true);r.photo(current,true,true);
   int next=r.hide(current,true,true);
   check(next!=current&&next>=1&&next<=12);
   check(r.hide(next,true,true)==next);
   mask|=1<<(next-1);current=next;
  }
  check(mask==4095);
  System.out.println("PASS: fixed, early off, duplicate events, 12000 mixed cycles, all 12 styles");
 }
}
