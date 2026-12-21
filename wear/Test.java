package io.github.terry.gframe;
import java.io.*;
import java.nio.file.*;
class Test{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 File dir=Files.createTempDirectory("GF15").toFile();Store s=new Store(dir);
 int id=0,display=0;
 for(int j=0;j<12;j++){
 check(s.left==100);for(int i=0;i<100;i++){s.put(new byte[]{(byte)id++});if(i==47){s=new Store(dir);check(s.left==52);}}
 check(s.count==(j==0?100:110));check(s.left==0);
 while(s.count>10){check(Files.readAllBytes(s.current().toPath())[0]==(byte)display++);check(s.left==0);check(s.next());}
 check(s.count==10&&s.left==100);check(dir.list().length==11);
 }
 while(s.count>1)check(s.next());check(!s.next());check(s.current().isFile()&&s.left==100);
 s.put(new byte[]{55});s.next();check(s.count==1&&s.left==99);
 s.put(new byte[]{55});s.put(new byte[]{56});check(s.identical());s.discardNext();s=new Store(dir);check(!s.identical()&&s.count==2);check(s.next()&&Files.readAllBytes(s.current().toPath())[0]==56);
 s.wipe();check(dir.list().length==0);dir.delete();System.out.println("PASS 12 cycles, 1200 files, restart at 48, 10-trigger, offline, resume, clear");
 }
}
