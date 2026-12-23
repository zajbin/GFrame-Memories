package io.github.terry.gframe;
import java.io.*;
import java.util.regex.*;
import android.media.*;

final class VideoGps {
 private static final Pattern ISO=Pattern.compile("([+-][0-9]{2}(?:[.][0-9]+)?)([+-][0-9]{3}(?:[.][0-9]+)?)(?:[+-][0-9]+(?:[.][0-9]+)?)?/?");
 static boolean parse(String tag,float[] gps){
  if(tag==null)return false;
  Matcher m=ISO.matcher(tag.trim());
  if(!m.matches())return false;
  float lat=Float.parseFloat(m.group(1)),lon=Float.parseFloat(m.group(2));
  if(Math.abs(lat)>90||Math.abs(lon)>180||(lat==0&&lon==0))return false;
  gps[0]=lat;gps[1]=lon;return true;
 }
 // Walk MP4 boxes by offset, skipping the media payload even for a trailing moov.
 interface Source {int read(long pos,byte[] data,int off,int n)throws IOException;}
 static final class Atoms {
  final Source src;
  int remaining=256;
  boolean sawMovie;
  Atoms(Source s){src=s;}
  byte[] bytes(long p,int n)throws IOException{
   byte[] b=new byte[n];
   for(int i=0;i<n;){
    int k=src.read(p+i,b,i,n-i);if(k<=0)throw new EOFException();i+=k;
   }
   return b;
  }
  long number(byte[] b,int i){
   return ((b[i]&255L)<<24)|((b[i+1]&255L)<<16)|((b[i+2]&255L)<<8)|(b[i+3]&255L);
  }
  String text(long pos,int n)throws IOException{
   return new String(bytes(pos,n),java.nio.charset.StandardCharsets.ISO_8859_1);
  }
  boolean scan(long pos,long end,String parent,int key,float[] gps)throws IOException{
   while(end-pos>=8&&--remaining>=0){
    byte[] h=bytes(pos,8);
    long size=number(h,0),start=pos+8;
    String type=new String(h,4,4,java.nio.charset.StandardCharsets.ISO_8859_1);
    if(size==0)size=end-pos;
    if(size==1){
     if(end-start<8)return false;
     byte[] ext=bytes(start,8);start+=8;size=(number(ext,0)<<32)|number(ext,4);
    }
    if(size<start-pos||size>end-pos)return false;
    long next=pos+size,n=next-start;
    if(("root".equals(parent)&&type.equals("moov"))||
       (parent.equals("moov")&&type.equals("udta"))||
       (parent.equals("meta")&&type.equals("ilst"))){
     if("moov".equals(type))sawMovie=true;
     if(scan(start,next,type,key,gps))return true;
     if("moov".equals(type))return false;
    }else if((parent.equals("moov")||parent.equals("udta"))&&type.equals("meta")&&n>=8){
     long skip=text(start+4,4).equals("hdlr")?0:4;
     if(scan(start+skip,next,"meta",-1,gps))return true;
    }else if(parent.equals("meta")&&type.equals("keys")&&n>=8){
     long count=number(bytes(start+4,4),0),at=start+8;
     for(int i=1;i<=count&&i<=128&&next-at>=8;i++){
      long len=number(bytes(at,4),0);if(len<8||len>next-at)break;
      if(len<140&&text(at+8,(int)len-8).equals("com.apple.quicktime.location.ISO6709"))key=i;
      at+=len;
     }
    }else if(parent.equals("ilst")&&(number(h,4)==key||type.equals("\u00a9xyz"))){
     if(scan(start,next,"location",-1,gps))return true;
    }else if(parent.equals("location")&&type.equals("data")&&n>8&&n<256){
     if(parse(text(start+8,(int)n-8),gps))return true;
    }else if(parent.equals("udta")&&type.equals("loci")&&n>=20&&n<=1024){
     // 3GPP location: full box, language, name, role, then signed 16.16 longitude/latitude.
     byte[] b=bytes(start,(int)n);int i=6;
     while(i<b.length&&b[i]!=0)i++;
     if(i+14<=b.length&&b[0]==0&&b[i+1]==0){
      float lon=(int)number(b,i+2)/65536f,lat=(int)number(b,i+6)/65536f;
      if(Math.abs(lat)<=90&&Math.abs(lon)<=180&&(lat!=0||lon!=0)){
       gps[0]=lat;gps[1]=lon;return true;
      }
     }
    }else if(parent.equals("udta")&&type.equals("\u00a9xyz")&&n>4&&n<256){
     if(parse(text(start+4,(int)n-4),gps))return true;
    }
    pos=next;
   }
   return false;
  }
 }
 static boolean atoms(File file,VideoStream stream,float[] gps){
  try{
   if(stream!=null){
    Atoms parser=new Atoms(stream::read);
    try{return parser.scan(0,stream.length,"root",-1,gps);}
    finally{stream.sawMovie=parser.sawMovie;}
   }
   try(RandomAccessFile f=new RandomAccessFile(file,"r")){
    return new Atoms((p,b,o,n)->{f.seek(p);return f.read(b,o,n);}).scan(0,f.length(),"root",-1,gps);
   }
  }catch(IOException|RuntimeException e){return false;}
 }
 static boolean read(File file,VideoStream remote,float[] gps){
  if(remote!=null&&atoms(null,remote,gps))return true;
  if(remote!=null&&remote.prefixOnly)return false;
  MediaMetadataRetriever r=new MediaMetadataRetriever();
  try{
   if(remote==null)r.setDataSource(file.getAbsolutePath());
   else r.setDataSource(new MediaDataSource(){
    public int readAt(long pos,byte[] data,int off,int n)throws IOException{return remote.read(pos,data,off,n);}
    public long getSize(){return remote.length;}
    public void close(){remote.close();}
   });
   if(parse(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION),gps))return true;
  }catch(RuntimeException bad){}
  finally{try{r.release();}catch(Exception ignored){}}
  return remote==null&&atoms(file,null,gps);
 }
}
