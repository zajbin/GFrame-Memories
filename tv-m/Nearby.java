package io.github.terry.gframetv.m;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;

// OpenFreeMap / OpenMapTiles / OpenStreetMap. Resolve proximity locally.
final class Nearby {
 static final String ROOT="https://tiles.openfreemap.org/planet";
 static String template="",cached="";
 static long expires,retry;
 static byte[] tile;
 static byte[] get(String url,int cap)throws IOException{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(4000);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);
  c.setRequestProperty("Accept-Encoding","gzip");
  c.setRequestProperty("User-Agent","GFrameTVMemories/3.25 (github.com/zajbin/GFrame-Memories)");
  try{
   int status=c.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);
   try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw){
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    byte[] b=new byte[8192];int n;
    while((n=in.read(b))!=-1){
     if(Thread.currentThread().isInterrupted()||out.size()+n>cap)throw new IOException("Size");
     out.write(b,0,n);
    }
    return out.toByteArray();
   }
  }finally{c.disconnect();}
 }
 static String template(String json)throws IOException{
  // Quote every placeholder literally. ICU rejects unescaped closing braces.
  Matcher m=Pattern.compile(Pattern.quote(ROOT+"/")+"[A-Za-z0-9_-]+"+Pattern.quote("/{z}/{x}/{y}.pbf")).matcher(json);
  if(!m.find())throw new IOException("Template");
  return m.group();
 }
 static String stage=""; 
 static String lastError="";
 static String reason(Exception e){
  if(e instanceof java.net.SocketTimeoutException)return "Timeout";
  if(e instanceof java.net.UnknownHostException)return "DNS";
  if(e instanceof javax.net.ssl.SSLException)return "TLS";
  if(e instanceof java.util.zip.ZipException)return "GZIP";
  String m=e.getMessage();
  if(m!=null&&m.matches("HTTP [0-9]+|Template|Size"))return m;
  return e.getClass().getSimpleName();
 }
 final double x,y,scale;
 String road="",poi="";
 double streetDistance=35,poiDistance=20;
 Nearby(double lat,double lon){
  x=(180+lon)/360*16384;
  double rad=Math.toRadians(lat);
  y=(1-Math.log(Math.tan(Math.PI/4+rad/2))/Math.PI)*8192;
  scale=40075016.69*Math.cos(rad)/16384;
 }
 static synchronized String find(double lat,double lon)throws IOException{
  if(Math.abs(lat)>85||Math.abs(lon)>=180)return "";
  Nearby map=new Nearby(lat,lon);
  long now=System.currentTimeMillis();
  if(now<retry)throw new IOException(lastError);
  try{
   if(now>=expires){
    stage="TileJSON";
    template=template(new String(get(ROOT,262144),"UTF-8"));
    expires=now+86400000L;
   }
   String key=template.replace("{z}","14").replace("{x}",""+(int)map.x).replace("{y}",""+(int)map.y);
   if(!key.equals(cached)){
    stage="PBF";
    byte[] fresh=get(key,2097152);
    stage="Decode";
    String result=map.read(fresh);
    tile=fresh;cached=key;return result;
   }
   stage="Decode";return map.read(tile);
  }catch(IOException|RuntimeException bad){
   lastError=stage+" · "+reason(bad);
   retry=System.currentTimeMillis()+10000;
   if("TileJSON".equals(stage)||"HTTP 404".equals(reason(bad)))expires=0;
   if("Decode".equals(stage)){cached="";tile=null;}
   throw new IOException(lastError,bad);
  }
 }
 // Bounded protobuf reader for the two relevant vector layers.
 static final class Buf {
  final byte[] b; int p,end;
  Buf(byte[] data,int start,int stop){b=data;p=start;end=stop;}
  int num()throws IOException{
   int value=0;
   for(int i=0;i<35&&p<end;i+=7){
    int v=b[p++]&255;value|=(v&127)<<i;if(v<128)return value;
   }
   throw new IOException();
  }
  int delta()throws IOException{int n=num();return (n>>>1)^-(n&1);}
  int advance(int n)throws IOException{
   if(n<0||n>end-p)throw new IOException();
   int a=p;p+=n;return a;
  }
  Buf block()throws IOException{int n=num();return new Buf(b,advance(n),p);}
  String string()throws IOException{int n=num();int a=advance(n);return n>360?"":new String(b,a,n,"UTF-8");}
  void skip(int tag)throws IOException{
   switch(tag&7){
    case 0:while(p<end)if(b[p++]>=0)return;throw new IOException();
    case 1:advance(8);break;
    case 2:advance(num());break;
    case 5:advance(4);break;
    default:throw new IOException();
   }
  }
 }
 String read(byte[] bytes)throws IOException{
  Buf root=new Buf(bytes,0,bytes.length);
  while(root.p<root.end){
   int t=root.num();if(t==26)layer(root.block());else root.skip(t);
  }
  return !poi.isEmpty()?poi:road;
 }
 void layer(Buf l)throws IOException{
  int start=l.p,extent=4096;
  String name="";
  while(l.p<l.end){
   int t=l.num();if(t==10){name=l.string();break;}l.skip(t);
  }
  boolean point=name.equals("poi");
  if(!point&&!name.equals("transportation_name"))return;
  List<String> keys=new ArrayList<>(),vals=new ArrayList<>();
  l.p=start;
  while(l.p<l.end){
   int t=l.num();
   if(t==26)keys.add(l.string());
   else if(t==34){
    Buf v=l.block();vals.add(v.p<v.end&&v.num()==10?v.string():"");
   }else if(t==40)extent=l.num();else l.skip(t);
   if(keys.size()+vals.size()>50000)throw new IOException();
  }
  if(extent<1||extent>65536)return;
  l.p=start;
  while(l.p<l.end){
   int t=l.num();if(t!=18){l.skip(t);continue;}
   Buf f=l.block(),tags=null,geom=null;int type=0;
   while(f.p<f.end){
    int k=f.num();if(k==18)tags=f.block();else if(k==24)type=f.num();else if(k==34)geom=f.block();else f.skip(k);
   }
   if(type!=(point?1:2)||tags==null||geom==null)continue;
   String label="",vi="",kind="";
   while(tags.p<tags.end){
    int a=tags.num(),b=tags.num();
    if(a<0||b<0||a>=keys.size()||b>=vals.size())throw new IOException();
    String key=keys.get(a);
    if(key.equals("name"))label=vals.get(b);
    if(key.equals("name:vi"))vi=vals.get(b);
    if(key.equals("class"))kind=vals.get(b);
   }
   if(!vi.isEmpty())label=vi;
   if(label.isEmpty()||label.length()>75||label.contains("\n")||label.contains("\r"))continue;
   if(!point&&!ROADS.contains(kind))continue;
   double d=distance(geom,extent,point);
   if(point&&d<poiDistance){poi=label;poiDistance=d;}
   if(!point&&d<streetDistance){road=label;streetDistance=d;}
  }
 }
 static final Set<String> ROADS=new HashSet<>(Arrays.asList("motorway","trunk","primary","secondary","tertiary","minor","service","residential","pedestrian","living_street"));
 double distance(Buf g,int extent,boolean point)throws IOException{
  double a=-(x-(int)x)*extent,b=-(y-(int)y)*extent,best=Double.MAX_VALUE;
  while(g.p<g.end){
   int cmd=g.num(),id=cmd&7,count=cmd>>>3;
   if(id!=1&&id!=2)break;
   for(int i=0;i<count;i++){
    double dx=g.delta(),dy=g.delta(),len=dx*dx+dy*dy;
    if(point||id==2){
     double t=point||len==0?1:Math.min(1,Math.max(0,-(a*dx+b*dy)/len));
     best=Math.min(best,Math.hypot(a+t*dx,b+t*dy));
    }
    a+=dx;b+=dy;
   }
  }
  return best*scale/extent;
 }
}
