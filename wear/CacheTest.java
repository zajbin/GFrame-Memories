package io.github.terry.gframe;
import java.io.*;
import java.nio.file.Files;
class CacheTest {
 static class Count extends Store {
  int calls;
  Count(File d){super(d);}
  File label(long n){calls++;return super.label(n);}
 }
 public static void main(String[] args)throws Exception{
  File d=Files.createTempDirectory("cache").toFile();
  Store s=new Store(d);
  for(int i=0;i<100;i++)s.putCaptioned(new byte[]{1},"a");
  Count c=new Count(d);
  for(int i=0;i<100;i++)if(c.needsPhotos())throw new AssertionError();
  System.out.println("100 checks: "+c.calls+" label probes");
  if(c.calls!=99)throw new AssertionError();
  c.label(42).delete();
  c=new Count(d);
  if(c.legacy()!=42)throw new AssertionError();
  c.putCaptioned(new byte[]{2},"b");
  if(c.needsPhotos())throw new AssertionError();
  c.wipe();d.delete();
 }
}
