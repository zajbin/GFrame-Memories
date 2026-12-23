package io.github.terry.gframe;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
class VideoTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static class Server extends HttpURLConnection{
  int code;long from,to;boolean read;
  Server(URL u,int status){super(u);code=status;}
  public int getResponseCode(){
   String[] parts=getRequestProperty("Range").substring(6).split("-");
   from=Long.parseLong(parts[0]);to=Long.parseLong(parts[1]);return code;
  }
  public String getHeaderField(String name){return "bytes "+from+"-"+to+"/100000000";}
  public InputStream getInputStream(){
   read=true;byte[] b=new byte[(int)(to-from+1)];
   for(int i=0;i<b.length;i++)b[i]=(byte)((from+i)%251);
   if(from==0)System.arraycopy(new byte[]{102,116,121,112},0,b,4,4);
   return new ByteArrayInputStream(b);
  }
  public void connect(){}public void disconnect(){}public boolean usingProxy(){return false;}
 }
 public static void main(String[] args)throws Exception{
  if(args.length>0){
   Album a=new Album();a.first(new String(Files.readAllBytes(Paths.get(args[0])),"UTF-8"));
   System.out.println("First page "+a.all.size()+" / "+a.total);
   for(int mode=0;mode<3;mode++){
    a.played.clear();a.select(mode);int count=0,video=0;Album.Item it;
    while((it=a.pick(""))!=null){count++;if(it.video)video++;check(count<=300);}
    System.out.println("mode="+mode+" items="+count+" videos="+video);
    check(count==new int[]{290,300,10}[mode]&&video==(mode==0?0:10));
   }
  }
  for(int d:new int[]{100,59999,60000,60001,68845,77821,316253,3600000}){
   int last=0,sum=0;
   for(int i=0;i<Highlights.count(d);i++){
    int start=Highlights.start(d,i),end=Highlights.end(d,i);
    check(start>=last&&end<=d);sum+=end-start;last=end;
   }
   check(last==d&&sum==Math.min(60000,d));
  }
  String url="https://lh3.googleusercontent.com/video";
  for(int status:new int[]{200,403,416}){
   Server server=new Server(new URL(url),status);
   try{new VideoStream(url,22,u->server);throw new AssertionError();}catch(IOException expected){check(!server.read);}
  }
  VideoStream v=new VideoStream(url,22,u->new Server(u,206));
  byte[] b=new byte[8192];
  for(long pos:new long[]{0,10000000,25000000,50000000,75000000,99999900}){
   int n=v.read(pos,b,0,b.length);check(n==Math.min(8192,100000000-pos));
   check(b[0]==(byte)(pos%251));long before=v.received;
   check(v.read(pos,b,0,n)==n&&before==v.received);
  }
  check(v.read(100000000,b,0,1)==-1);
  System.out.println("PASS: timing, HTTP 200/403/416 rejected, 206 simulated random reads and cache hits, bytes="+v.received);
  v.close();
 }
}
