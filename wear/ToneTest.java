package io.github.terry.gframe;
class ToneTest {
 public static void main(String[] args)throws Exception{
  String d="24/12/2026";
  byte[] x=(Caption.XMP+"<rdf:Description photoshop:City=\"Biên Hòa\" photoshop:State=\"Đồng Nai\"/>").getBytes("UTF-8");
  byte[] b=new byte[6+x.length];b[0]=b[2]=-1;b[1]=(byte)216;b[3]=(byte)225;b[5]=(byte)(x.length+2);System.arraycopy(x,0,b,6,x.length);
  assert Caption.from(d,b).equals(d+" · Biên Hòa, Đồng Nai");
  assert Caption.from("",b).equals("Biên Hòa, Đồng Nai");
  for(int i=0;i<b.length;i++)assert Caption.from(d,java.util.Arrays.copyOf(b,i)).equals(d);
  assert Caption.split(d+" - Đồng Nai")==10;
  assert Caption.split("Đồng Nai")==0;
  System.out.println("PASS metadata, date and place");
 }
}
