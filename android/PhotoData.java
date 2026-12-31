package io.github.terry.gframe;
import java.io.*;
import java.util.Arrays;
final class PhotoData {
 static final int LIMIT=16*1024*1024;
 byte[] data;
 int size;
 PhotoData(InputStream in,int length)throws IOException{
  if(length>LIMIT)throw new IOException();
  data=new byte[length>0?length:65536];
  while(true){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   if(size==data.length){
    int extra=in.read();
    if(extra<0)break;
    if(size==LIMIT)throw new IOException();
    data=Arrays.copyOf(data,Math.min(LIMIT,size*2));
    data[size++]=(byte)extra;
   }
   int n=in.read(data,size,data.length-size);
   if(n<0)break;
   size+=n;
  }
  if(size==0||length>0&&size<length)throw new IOException();
 }
 static double scale(int w,int h,int sw,int sh){
  if(sw<=0||sh<=0||w<=0||h<=0)return 1;
  return Math.min(1,Math.max((double)sw/w,(double)sh/h));
 }
}
