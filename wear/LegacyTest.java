package io.github.terry.gframe;
class LegacyTest {
 public static void main(String[] args){
  assert LegacyFace.allowed(43,37,true,true);
  assert LegacyFace.allowed(44,37,true,true);
  assert !LegacyFace.allowed(42,37,true,true);
  assert !LegacyFace.allowed(43,42,true,true);
  assert !LegacyFace.allowed(43,37,false,true);
  assert !LegacyFace.allowed(43,37,true,false);
  assert !LegacyFace.allowed(0,37,true,true);
  assert !LegacyFace.allowed(43,0,true,true);
  System.out.println("PASS legacy removal gates");
 }
}
