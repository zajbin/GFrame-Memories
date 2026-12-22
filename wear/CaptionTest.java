package io.github.terry.gframe;
import java.io.*;
import java.nio.file.Files;
class CaptionTest{
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 File dir=Files.createTempDirectory("watch").toFile();
 Store s=new Store(dir);
 for(int i=0;i<100;i++)s.put(new byte[]{(byte)i});
 for(int i=1;i<100;i++){
  s.putCaptioned(new byte[]{(byte)(100+i)},"Ảnh "+i);
  if(i==39)s=new Store(dir);
 }
 check(s.count==100&&!s.needsPhotos()&&Files.readAllBytes(s.current().toPath())[0]==0);
 for(int i=1;i<=90;i++){check(s.next());check(s.caption().equals("Ảnh "+i));}
 check(s.left==100);
 for(int i=100;i<200;i++)s.putCaptioned(new byte[]{(byte)i},"Ảnh "+i);
 check(s.count==110);s.discardNext();s.next();check(s.caption().equals("Ảnh 199"));
 s.wipe();check(dir.delete());System.out.println("PASS: upgrade, metadata, restart, refill, wrap, discard, wipe");
 }}
