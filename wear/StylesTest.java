package io.github.terry.gframe;
class StylesTest {
 public static void main(String[] args){
  Styles s=new Styles();int mask=0;
  for(int i=0;i<10000;i++){int prev=s.value;s.choose(0);if(s.value==prev)throw new AssertionError();mask|=1<<s.value;}
  if(mask!=126)throw new AssertionError();
  for(int i=1;i<=6;i++){s.choose(i);s.choose(i);if(s.value!=i)throw new AssertionError();}
  System.out.println("PASS 10000 random choices and six fixed styles");
 }
}
