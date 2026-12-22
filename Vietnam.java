package io.github.terry.gframe;
import java.io.*;
import java.util.zip.InflaterInputStream;
import java.nio.charset.StandardCharsets;
/** Scan bounding boxes once per lookup, inflating only candidate polygons. */
final class Vietnam {
 static String find(InputStream source,double latitude,double longitude)throws IOException {
  int x=(int)Math.round(longitude*100000), y=(int)Math.round(latitude*100000);
  DataInputStream in=new DataInputStream(new BufferedInputStream(source,16384));
  int n=in.readInt(),pos=4+24*n;
  int[] offsets=new int[32],sizes=new int[32];int count=0;
  for(int i=0;i<n;i++){
   int l=in.readInt(),b=in.readInt(),r=in.readInt(),t=in.readInt(),off=in.readInt(),size=in.readInt();
   if(x<l||x>r||y<b||y>t)continue;
   if(count==offsets.length)throw new IOException();
   offsets[count]=off;sizes[count++]=size;
  }
  String ward=null,province=null,district=null;
  for(int i=0;i<count;i++){
   while(pos<offsets[i]){
    int step=in.skipBytes(offsets[i]-pos);
    if(step<=0)throw new EOFException();
    pos+=step;
   }
   byte[] bytes=new byte[sizes[i]];in.readFully(bytes);pos+=bytes.length;
   try(DataInputStream part=new DataInputStream(new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(bytes))))){
    ByteArrayOutputStream name=new ByteArrayOutputStream();
    int c;while((c=part.readUnsignedByte())!=10)name.write(c);
    boolean inside=false;
    while(true){
     int m;try{m=part.readInt();}catch(EOFException done){break;}
     int a=part.readInt(),b=part.readInt();
     for(int j=1;j<m;j++){
      int u=part.readInt(),v=part.readInt();
      if((b>y)!=(v>y)&&x<a+(double)(u-a)*(y-b)/(v-b))inside=!inside;
      a=u;b=v;
     }
    }
    if(!inside)continue;
    String label=new String(name.toByteArray(),StandardCharsets.UTF_8);
    int split=label.indexOf('|');
    if(split<0)district=label;
    else{ward=label.substring(0,split);province=label.substring(split+1);}
   }
  }
  if(ward==null)return "";
  return ward+(district==null?"":", "+district+" (cũ)")+", "+province;
 }
}
