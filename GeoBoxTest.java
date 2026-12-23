package io.github.terry.gframe;
import java.io.*;
import java.nio.file.Files;
class GeoBoxTest {
 static byte[] str(String s)throws Exception{return s.getBytes("ISO-8859-1");}
 static byte[] pack(Object... segments)throws Exception{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  DataOutputStream out=new DataOutputStream(bytes);
  for(Object part:segments)if(part instanceof Integer)out.writeInt((Integer)part);else out.write((byte[])part);
  return bytes.toByteArray();
 }
 static byte[] box(String name,byte[] body)throws Exception{return pack(body.length+8,str(name),body);}
 static void test(byte[] data,boolean expected)throws Exception{
  File f=File.createTempFile("test",".mp4");
  try{
   Files.write(f.toPath(),data);float[] gps=new float[2];
   if(VideoGps.atoms(f,null,gps)!=expected||expected&&(gps[0]!=10.25f||gps[1]!=106.75f))throw new AssertionError();
  }finally{f.delete();}
 }
 public static void main(String[] args)throws Exception{
  byte[] iso=str("+10.2500+106.7500+002.0/"),head=box("ftyp",str("isom"));
  byte[] xyz=box("©xyz",pack(0,iso));
  test(pack(head,box("mdat",new byte[800000]),box("moov",box("udta",xyz))),true);
  byte[] name=str("com.apple.quicktime.location.ISO6709");
  byte[] keys=box("keys",pack(0,1,box("mdta",name)));
  byte[] list=box("ilst",box("\0\0\0\1",box("data",pack(1,0,iso))));
  test(pack(head,box("moov",box("meta",pack(0,keys,list)))),true);
  test(pack(head,box("moov",box("meta",pack(0,list)))),false);
  test(pack(head,box("moov",box("udta",box("loci",pack(0,0,6995968,671744,0))))),true);
  test(pack(head,box("mdat",xyz)),false);
  test(pack(head,2147483647,str("moov"),xyz),false);
  if(args.length>0&&!VideoGps.atoms(new File(args[0]),null,new float[2]))throw new AssertionError();
  System.out.println("PASS: MP4 location, QuickTime ISO6709, trailing moov, media and invalid boxes ignored");
 }
}
