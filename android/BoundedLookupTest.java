package io.github.terry.gframe;
import java.util.concurrent.*;
class BoundedLookupTest {
 public static void main(String[] args)throws Exception{
  BoundedLookup g=new BoundedLookup();
  CountDownLatch latch=new CountDownLatch(1);
  try{
   long start=System.nanoTime();
   String value=g.run(()->{
    for(;;)try{latch.await();return "late";}catch(InterruptedException ignored){}
   },2000);
   long elapsed=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);
   if(value!=null||elapsed<1800||elapsed>4000)throw new AssertionError();
   if(g.run(()->"queued",2000)!=null)throw new AssertionError();
   System.out.println("PASS: fallback after "+elapsed+" ms, blocked worker skipped");
  }finally{latch.countDown();g.close();}
  BoundedLookup fast=new BoundedLookup();
  try{if(!"road".equals(fast.run(()->"road",2000)))throw new AssertionError();}
  finally{fast.close();}
 }
}
