package io.github.terry.gframe;
import android.media.*;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.Random;

// Copy compressed video samples only. Never decode or re-encode on the download thread.
final class LocalClip {
 // Reuse only the normal 1 MiB sample buffer. Larger outliers must not stay pinned.
 private static final ThreadLocal<ByteBuffer> samples=new ThreadLocal<>();
 private static ByteBuffer sampleBuffer(int capacity){
  if(capacity>1048576)return ByteBuffer.allocateDirect(Math.min(4194304,capacity));
  ByteBuffer b=samples.get();
  if(b==null){b=ByteBuffer.allocateDirect(1048576);samples.set(b);}
  b.clear();return b;
 }
 static final long RESERVE=64L*1024*1024;
 static void check()throws InterruptedIOException{
  if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
 }
 static long write(VideoStream stream,File file,long previous,Random rng,int quality,boolean preferShort,Sequence.Part[] plan)throws IOException{
  if(preferShort&&stream.length>8L*1024*1024)throw new ClipCache.Defer();
  float[] coordinates=new float[2];
  boolean located=stream.bufferedLocation(coordinates);
  MediaExtractor ex=new MediaExtractor();
  try{
   ex.setDataSource(new MediaDataSource(){
    public int readAt(long pos,byte[] b,int offset,int n)throws IOException{return stream.read(pos,b,offset,n);}
    public long getSize(){return stream.length;}
    public void close(){stream.close();}
   });
   MediaFormat format=null;
   for(int i=0;i<ex.getTrackCount();i++){
    MediaFormat candidate=ex.getTrackFormat(i);
    if(candidate.getString(MediaFormat.KEY_MIME).startsWith("video/")){
     format=candidate;ex.selectTrack(i);break;
    }
   }
   if(format==null||!format.containsKey(MediaFormat.KEY_DURATION))throw new IOException("Format");
   int w=format.getInteger(MediaFormat.KEY_WIDTH),h=format.getInteger(MediaFormat.KEY_HEIGHT);
   int limit=quality==37?1920:quality==22?1280:640;
   if(Math.max(w,h)>limit||Math.min(w,h)>limit*9/16)throw new IOException("Size");
   long duration=format.getLong(MediaFormat.KEY_DURATION);
   if(duration<=0)throw new IOException("Duration");
   if(preferShort&&!ClipCache.lightweight(duration,stream.length))throw new ClipCache.Defer();
   Sequence.Part segment=plan[0]==null?Sequence.plan(duration,rng):plan[0];
   plan[1]=segment.next;
   if(duration<=40*Sequence.SECOND&&stream.length<=32L*1024*1024&&file.getParentFile().getUsableSpace()>RESERVE+stream.length){
    stream.copyTo(file);
    MediaExtractor local=new MediaExtractor();
    try{
     local.setDataSource(file.getAbsolutePath());
     for(int i=0;i<local.getTrackCount();i++){
      MediaFormat f=local.getTrackFormat(i);
      if(f.getString(MediaFormat.KEY_MIME).startsWith("video/")&&f.getLong(MediaFormat.KEY_DURATION)==duration){
       local.selectTrack(i);
       if(local.getSampleTime()>=0)return 0;
      }
     }
     throw new IOException("Incomplete");
    }finally{local.release();}
   }
   long target=segment.from;
   ex.seekTo(target,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   if(ex.getSampleTime()<target&&target>0)ex.seekTo(target,MediaExtractor.SEEK_TO_NEXT_SYNC);
   long first=ex.getSampleTime();
   if(first<0||(ex.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)==0)throw new IOException("Keyframe");
   long wanted=Math.min(segment.to,duration)-first;
   if(wanted<=0)throw new IOException("Keyframe");
   // Keep the whole middle GOP for two-part clips.
   if(duration<=60*Sequence.SECOND&&segment.next!=null){
    ex.seekTo(segment.to,MediaExtractor.SEEK_TO_NEXT_SYNC);
    if(ex.getSampleTime()>first&&ex.getSampleTime()<duration)wanted=ex.getSampleTime()-first;
    ex.seekTo(first,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   }
   int capacity=format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)?format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE):0;
   ByteBuffer block=sampleBuffer(capacity);
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
   MediaMuxer mux=new MediaMuxer(file.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
   long latest=-1;
   try{
    if(format.containsKey("rotation-degrees"))mux.setOrientationHint(format.getInteger("rotation-degrees"));
    // Only inspect bytes already buffered for the rendition. A missing tag must never fail playback.
    if(located||stream.bufferedLocation(coordinates)){
     try{mux.setLocation(coordinates[0],coordinates[1]);}catch(IllegalArgumentException ignored){}
    }
    format.setLong(MediaFormat.KEY_DURATION,wanted);
    int track=mux.addTrack(format);mux.start();
    for(int i=0;;i++){
     check();
     long pts=ex.getSampleTime()-first;
     if(pts<0||pts>=wanted)break;
     if(i%120==0&&file.getParentFile().getUsableSpace()<RESERVE)throw new IOException("Storage");
     block.clear();
     int n=ex.readSampleData(block,0);
     if(n<=0||n>block.capacity())throw new IOException("Incomplete");
     int flags=(ex.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0;
     info.set(0,n,pts,flags);mux.writeSampleData(track,block,info);
     latest=Math.max(latest,pts);
     if(!ex.advance())break;
    }
    if(stream.failure!=null)throw stream.failure;
    if(latest<0||latest+250000<wanted)throw new IOException("Incomplete");
    mux.stop();
   }finally{mux.release();}
   check();
   MediaExtractor verify=new MediaExtractor();
   try{
    verify.setDataSource(file.getAbsolutePath());
    if(verify.getTrackCount()!=1||verify.getTrackFormat(0).getLong(MediaFormat.KEY_DURATION)<wanted-250000)throw new IOException("Incomplete");
   }finally{verify.release();}
   return first;
  }finally{ex.release();}
 }
}
