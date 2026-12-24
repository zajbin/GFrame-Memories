package io.github.terry.gframe;
import java.io.*;
import java.util.*;
class LocationTest{
 static byte[] segment(int tag,String prefix,byte[] bytes)throws Exception{
  ByteArrayOutputStream buf=new ByteArrayOutputStream();DataOutputStream d=new DataOutputStream(buf);
  d.writeShort(0xffd8);d.writeShort(0xff00+tag);d.writeShort(2+prefix.length()+bytes.length);d.writeBytes(prefix);d.write(bytes);d.writeShort(0xffd9);return buf.toByteArray();
 }
 static void test(String xml,String expected)throws Exception{
  String v=Caption.from("",segment(225,Caption.XMP,xml.getBytes("UTF-8")));if(!v.equals(expected))throw new AssertionError(v+" != "+expected);
 }
 public static void main(String[] args)throws Exception{
  test("<photoshop:City>Quận 1</photoshop:City>","Quận 1");
  test("<x a:City='Thị xã A' b:ProvinceState='Tỉnh B'/>","Thị xã A, Tỉnh B");
  test("<x Iptc4xmpCore:Location=\"Huyện A\" photoshop:City='Huyện A' photoshop:State='B'/>","Huyện A, B");
  test("<x exif:GPSLatitude='12' exif:GPSLongitude='13'/>","");test("","");
  byte[] b=segment(237,"Photoshop 3.0\0"+"8BIM\004\004\0\0\0\0\0\010",new byte[]{28,2,90,0,3,72,67,77});
  if(!Caption.from("24/12/2026",b).equals("24/12/2026 · HCM"))throw new AssertionError();
  for(int i=0;i<b.length;i++)Caption.from("",Arrays.copyOf(b,i));
  System.out.println("Location OK");
 }
}
