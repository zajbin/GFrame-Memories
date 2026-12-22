package io.github.terry.gframe;
import java.io.*;
import java.net.*;
import java.util.zip.*;
import android.util.JsonReader;

final class Vietnam {
 static final String ROOT="https://raw.githubusercontent.com/";
 static final String INDEX=ROOT+"zajbin/GFrame-Memories/main/updates/wards.gz";
 static final String DATA=ROOT+"ThangLeQuoc/vietnamese-provinces-database/master/json/vn_provinces_wards_geojson.zip";
 static byte[] index;
 static long expires;
 static HttpURLConnection open(String url)throws IOException{
  HttpURLConnection c=(HttpURLConnection)Album.network.get().openConnection(new URL(url));
  c.setConnectTimeout(4500);c.setReadTimeout(5500);c.setRequestProperty("Accept-Encoding","identity");c.setUseCaches(false);return c;
 }
 static synchronized byte[] load()throws IOException{
  if(index!=null&&System.currentTimeMillis()<expires)return index;
  HttpURLConnection c=open(INDEX);
  try(InputStream raw=c.getInputStream();InputStream in=new GZIPInputStream(raw)){
   ByteArrayOutputStream buf=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;
   while((n=in.read(b))!=-1){if(buf.size()+n>200000)throw new IOException();buf.write(b,0,n);}
   index=buf.toByteArray();expires=System.currentTimeMillis()+86400000L;return index;
  }finally{c.disconnect();}
 }
 static final java.util.LinkedHashMap<String,String> labels=new java.util.LinkedHashMap<>();
 static synchronized String find(double y,double x)throws IOException{
  String key=Double.toString(y)+","+x;
  if(System.currentTimeMillis()>=expires)labels.clear();
  if(labels.containsKey(key))return labels.get(key);
  String value=resolve(y,x);
  if(!value.isEmpty()){if(labels.size()>=32)labels.remove(labels.keySet().iterator().next());labels.put(key,value);}
  return value;
 }
 static String resolve(double y,double x)throws IOException{
  DataInputStream in=new DataInputStream(new ByteArrayInputStream(load()));
  int length=in.readInt(),np=in.readInt(),n=in.readInt();
  if(np<1||np>100||n<1||n>7000)throw new IOException();
  String[] names=new String[np];for(int i=0;i<np;i++)names[i]=in.readUTF();
  double xx=x*1e6,yy=y*1e6;
  long deadline=System.nanoTime()+16000000000L;
  for(int i=0;i<n;i++){
   // The upstream local ZIP header has a 9-byte extended timestamp in addition to the indexed length.
   int l=in.readInt(),b=in.readInt(),r=in.readInt(),t=in.readInt(),off=in.readInt(),size=in.readInt()+9,id=in.readUnsignedByte();
   if(xx<l||xx>r||yy<b||yy>t)continue;
   if(System.nanoTime()>deadline||id>=np||size<=0||size>400000)break;
   HttpURLConnection c=open(DATA);
   String range=off+"-"+(off+size-1);
   c.setRequestProperty("Range","bytes="+range);
   try{
    if(c.getResponseCode()!=206||!("bytes "+range+"/"+length).equals(c.getHeaderField("Content-Range")))throw new IOException();
    try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(c.getInputStream()))){
     ZipEntry z=zip.getNextEntry();
     if(z==null||!z.getName().contains("/wards/"))throw new IOException();
     String ward=parse(new JsonReader(new InputStreamReader(zip,"UTF-8")),x,y);
     if(ward!=null)return ward+", "+names[id];
    }
   }finally{c.disconnect();}
  }
  return "";
 }
 static String parse(JsonReader j,double x,double y)throws IOException{
  j.beginObject();
  while(j.hasNext()){
   if(!j.nextName().equals("features")){j.skipValue();continue;}
   j.beginArray();
   while(j.hasNext()){
    boolean inside=false;String name=null;
    j.beginObject();
    while(j.hasNext()){
     String k=j.nextName();
     if(!k.equals("geometry")&&!k.equals("properties")){j.skipValue();continue;}
     j.beginObject();
     while(j.hasNext()){
      String field=j.nextName();
      if(field.equals("fullName"))name=j.nextString();
      else if(field.equals("coordinates")){
       j.beginArray();
       while(j.hasNext()){
        j.beginArray();boolean hit=false;
        while(j.hasNext()){
         j.beginArray();double a=0,b=0;boolean first=true;
         while(j.hasNext()){
          j.beginArray();double u=j.nextDouble(),v=j.nextDouble();while(j.hasNext())j.skipValue();j.endArray();
          if(!first&&(b>y)!=(v>y)&&x<a+(u-a)*(y-b)/(v-b))hit=!hit;
          a=u;b=v;first=false;
         }
         j.endArray();
        }
        j.endArray();inside|=hit;
       }
       j.endArray();
      }else j.skipValue();
     }
     j.endObject();
    }
    j.endObject();if(inside&&name!=null)return name;
   }
   j.endArray();
  }
  j.endObject();return null;
 }
}
