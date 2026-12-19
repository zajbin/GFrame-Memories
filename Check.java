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
 System.out.println("PASS: eviction, duplicate, restart, 300 offline picks, dates, album switch, forget, stale writes");
 }}
