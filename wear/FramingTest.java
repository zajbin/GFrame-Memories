package io.github.terry.gframe;
import java.io.*;
import java.nio.file.Files;
public class FramingTest {
 public static void main(String[] args)throws Exception{
  for(int w=1;w<=640;w++)for(int h=1;h<=640;h++){
   Framing f=new Framing(w,h);
   assert Math.abs((f.w/f.h)/(w/(float)h)-1)<0.00001;
   assert Math.abs(f.x+f.w/2-233)<0.01;
   if(w>h)assert f.y==0&&466-f.h==65;
   else assert f.x==0&&f.w==466&&Math.abs(f.y+f.h/2-233)<0.01;
  }
  File dir=Files.createTempDirectory("upgrade").toFile();
  Store s=new Store(dir);
  for(int i=0;i<100;i++){
   s.put(new byte[]{(byte)i});
   try(DataOutputStream out=new DataOutputStream(new FileOutputStream(s.oldLabel(i)))){out.writeUTF("old"+i);}
  }
  s=new Store(dir);
  assert s.caption().equals("old0")&&s.needsPhotos();
  for(int i=1;i<100;i++)s.putCaptioned(new byte[]{(byte)i},"new"+i);
  s=new Store(dir);
  assert s.caption().equals("old0")&&!s.needsPhotos()&&s.count==100;
  assert s.next()&&s.caption().equals("new1");
  s.wipe();assert dir.delete();
  System.out.println("PASS 409600 aspect ratios, offline caption and queued cache migration");
 }
}
