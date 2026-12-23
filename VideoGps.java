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
 static boolean read(File file,VideoStream remote,float[] gps){
  MediaMetadataRetriever r=new MediaMetadataRetriever();
  try{
   if(remote==null)r.setDataSource(file.getAbsolutePath());
   else r.setDataSource(new MediaDataSource(){
    public int readAt(long pos,byte[] data,int off,int n)throws IOException{return remote.read(pos,data,off,n);}
    public long getSize(){return remote.length;}
    public void close(){remote.close();}
   });
   return parse(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION),gps);
  }catch(RuntimeException bad){return false;}
  finally{try{r.release();}catch(Exception ignored){}}
 }
}
