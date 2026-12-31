package io.github.terry.gframe;
import java.io.*;import java.nio.file.*;import java.util.*;
class Check{
 static Disk.Shot sample(int n)throws Exception{
 byte[] data=new byte[4096];Arrays.fill(data,(byte)n);
 return new Disk.Shot(new Album.Item("id"+n,"url"+n,"day"+n),new PhotoData(new ByteArrayInputStream(data),data.length),true);
 }
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 File root=Files.createTempDirectory("frames").toFile();
 Disk d=new Disk(root,"a");ok(d.find(null,"")==null);
 d.save(sample(1));ok(d.find(null,"url1")==null);
 for(int n=2;n<=50;n++){d.save(sample(n));ok(d.files().length==Math.min(n,10));}
 d=new Disk(root,"a");
 for(int n=1;n<=50;n++)ok((d.find("url"+n,"")!=null)==(n>40));
 String last="";
 for(int i=0;i<300;i++){
 Disk.Shot s=d.find(null,last);ok(!s.fresh&&!s.item.url.equals(last));last=s.item.url;
 ok(s.item.day.equals("day"+s.bytes.data[0]));}
 d.save(sample(47));ok(d.files().length==10);
 Disk next=new Disk(root,"b");ok(next.files().length==0);
 d.save(sample(8));ok(next.files().length==0);
 next.save(sample(4));Disk.clear(root);next.save(sample(9));ok(next.files().length==0);
 ok(WxGate.shouldFetch(0,1000,false,true));
 ok(!WxGate.shouldFetch(1000000,1000000+59*60*1000L,false,false));
 ok(WxGate.shouldFetch(1000000,1000000+60*60*1000L,false,false));
 ok(WxGate.shouldFetch(1000000,1000000,true,false));
 ok(WxGate.distanceM(10.9,106.8,10.9,106.8)<1);
 ok(WxGate.distanceM(10.9,106.8,11.0,106.8)>10000);
 String salt=SlideLock.newSaltHex(),hash=SlideLock.hash("1234",salt);
 ok(SlideLock.verify("1234",salt,hash));ok(!SlideLock.verify("1235",salt,hash));
 ok(!SlideLock.verify("1234",SlideLock.newSaltHex(),hash));
 ok(SlideLock.validPin("1234")&&SlideLock.validPin("12345678"));
 ok(!SlideLock.validPin("123")&&!SlideLock.validPin("123456789")&&!SlideLock.validPin("12a4"));
 String rec=SlideLock.newRecoveryCode();
 ok(rec.matches("[0-9]{4}-[0-9]{4}"));
 ok(SlideLock.normalizeRecovery(rec).length()==8);
 ok(SlideLock.lockoutRemaining(10000,4000)==6000);
  ok(SlideLock.isTimeCode("0940",9,40));ok(SlideLock.isTimeCode("0939",9,40));ok(!SlideLock.isTimeCode("0942",9,40));ok(SlideLock.isTimeCode("0000",23,59));
 ok(SlideLock.lockoutRemaining(4000,10000)==0);
 System.out.println("PASS: eviction, duplicate, restart, 300 offline picks, dates, album switch, forget, stale writes");
 }}
