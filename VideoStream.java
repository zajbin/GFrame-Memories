package io.github.terry.gframe;

import java.io.*;
import java.net.*;
import java.util.regex.*;

// One open MP4. Playback requires partial responses. Metadata may inspect a bounded prefix.
final class VideoStream implements Closeable {
 static final int BLOCK=512*1024;
 static final Pattern RANGE=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)",Pattern.CASE_INSENSITIVE);
 interface Network { HttpURLConnection open(URL u)throws IOException; }
 final Network network;
 URL url;
 volatile HttpURLConnection active;
 volatile boolean closed;
 long length=-1; volatile long received;
 final byte[][] buffers;
 final boolean metadata;
 boolean prefixOnly,sawMovie;
 private InputStream sequential;
 private boolean unknownLength;
 private int advance(long pos)throws IOException{
  if(pos>=524288)throw new IOException("Prefix");
  while(received<=pos){
   int i=victim;
   int n=(int)Math.min(buffers[i].length,length-received),used=0;
   starts[i]=-1;
   while(used<n){
    if(closed||owner.isInterrupted())throw new InterruptedIOException();
    if(System.nanoTime()>=deadline)throw new IOException("Limit");
    int k=sequential.read(buffers[i],used,n-used);
    if(k<=0){
     if(!unknownLength)throw new EOFException();
     length=received+used;break;
    }
    used+=k;
   }
   starts[i]=received;sizes[i]=used;received+=used;victim=1-i;
   if(pos>=length)throw new EOFException();
   if(pos<received)return i;
  }
  throw new IOException("Prefix");
 }
 final long deadline=System.nanoTime()+6000000000L;
 final long[] starts={-1,-1};
 final int[] sizes=new int[2];
 int victim;
 VideoStream(String base,int format)throws IOException{
  this(base,format,u->(HttpURLConnection)u.openConnection());
 }
 VideoStream(String base,int format,Network network)throws IOException{
  metadata=format==0;
  int size=metadata?65536:BLOCK;
  buffers=new byte[2][size];
  if(!metadata&&format!=37&&format!=22&&format!=18)throw new IOException();
  this.network=network;
  url=new URL(base+(metadata?"=dv":"=m"+format));
  load(0);
 }
 static boolean allowed(URL u){
  String host=u.getHost().toLowerCase(java.util.Locale.US);
  return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&u.getPort()==-1&&
   (host.matches("lh[0-9]+[.]googleusercontent[.]com")||host.endsWith(".googlevideo.com")||host.equals("video-downloads.googleusercontent.com"));
 }
 volatile IOException failure;
 final Thread owner=Thread.currentThread();
 int load(long start)throws IOException{
  for(int attempt=0;;attempt++){
   if(closed||owner.isInterrupted())throw new InterruptedIOException();
   try{return request(start);}
   catch(IOException e){
    String msg=e.getMessage();
    if(!(e instanceof java.net.SocketTimeoutException||e instanceof java.net.SocketException||e instanceof EOFException||
       e instanceof UnknownHostException||"HTTP 429".equals(msg)||msg!=null&&msg.startsWith("HTTP 5"))||metadata||attempt>=3){
     failure=e;throw e;
    }
    try{Thread.sleep(500L<<attempt);}catch(InterruptedException stop){
     Thread.currentThread().interrupt();throw new InterruptedIOException();
    }
   }
  }
 }
 int request(long start)throws IOException{
  if(prefixOnly)return advance(start);
  long end=Math.min(start+buffers[0].length-1,length<0?Long.MAX_VALUE:length-1);
  for(int redirect=0;redirect<5;redirect++){
   if(metadata&&(received>=524288||System.nanoTime()-deadline>=0))throw new IOException("Limit");
   if(closed||!allowed(url))throw new IOException("Host");
   HttpURLConnection c=network.open(url);active=c;
   try{
    if(closed)throw new IOException("Stopped");
    c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(metadata?2500:7000);c.setReadTimeout(metadata?2500:9000);
    c.setRequestProperty("Range","bytes="+start+"-"+end);
    c.setRequestProperty("Accept-Encoding","identity");
    c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/130.0 Mobile Safari/537.36");
    int code=c.getResponseCode();
    if(code==301||code==302||code==303||code==307||code==308){
     String to=c.getHeaderField("Location");if(to==null)throw new IOException("Redirect");
     url=new URL(url,to);continue;
    }
    if(metadata&&code==200&&start==0){
     // Some Google originals ignore Range. Never seek or reopen this response.
     prefixOnly=true;
     String raw=c.getHeaderField("Content-Length");
     long total=raw==null?Long.MAX_VALUE:Long.parseLong(raw);
     if(total<12)throw new IOException("MP4");
     byte[] b=buffers[0];
     length=total;unknownLength=raw==null;
     sequential=c.getInputStream();
     try{
      int slot=advance(0);
      if(sizes[slot]<12||b[4]!='f'||b[5]!='t'||b[6]!='y'||b[7]!='p')throw new IOException("MP4");
      return slot;
     }catch(IOException|RuntimeException e){close();throw e;}
    }
    if(code!=206)throw new IOException("HTTP "+code);
    String h=c.getHeaderField("Content-Range");
    Matcher m=RANGE.matcher(h==null?"":h);
    if(!m.matches())throw new IOException("Range");
    long first=Long.parseLong(m.group(1)),last=Long.parseLong(m.group(2)),total=Long.parseLong(m.group(3));
    if(first!=start||last<first||last>end||total<=last||(length!=-1&&length!=total))throw new IOException("Range");
    int size=(int)(last-first+1);
    if(received+size>(metadata?524288:128L*1024*1024))throw new IOException("Limit");
    int i=victim;starts[i]=-1;sizes[i]=0;
    try(DataInputStream in=new DataInputStream(c.getInputStream())){in.readFully(buffers[i],0,size);}
    if(start==0&&(size<12||buffers[i][4]!='f'||buffers[i][5]!='t'||buffers[i][6]!='y'||buffers[i][7]!='p'))throw new IOException("MP4");
    length=total;received+=size;starts[i]=start;sizes[i]=size;victim=1-i;return i;
   }catch(NumberFormatException bad){throw new IOException("Range");}
   finally{if(sequential==null){active=null;c.disconnect();}}
  }
  throw new IOException("Redirects");
 }
 void copyTo(File file)throws IOException{
  byte[] bytes=new byte[65536];
  try(FileOutputStream out=new FileOutputStream(file)){
   for(long pos=0;pos<length;){
    if(owner.isInterrupted())throw new InterruptedIOException();
    int n=read(pos,bytes,0,bytes.length);
    if(n<=0)throw new EOFException();
    out.write(bytes,0,n);pos+=n;
   }
  }
  if(file.length()!=length)throw new IOException("Incomplete");
 }
 synchronized boolean bufferedLocation(float[] gps){
  try{
   return new VideoGps.Atoms((pos,b,off,n)->{
    for(int i=0;i<2;i++)if(starts[i]>=0&&pos>=starts[i]&&pos<starts[i]+sizes[i]){
     int d=(int)(pos-starts[i]),k=Math.min(n,sizes[i]-d);
     System.arraycopy(buffers[i],d,b,off,k);return k;
    }
    return -1;
   }).scan(0,length,"root",-1,gps);
  }catch(IOException|RuntimeException e){return false;}
 }
 synchronized int read(long pos,byte[] dst,int offset,int size)throws IOException{
  if(closed||pos<0)throw new IOException("Stopped");
  if(size==0)return 0;
  if(pos>=length)return -1;
  int i=0;
  while(i<2&&(starts[i]<0||pos<starts[i]||pos>=starts[i]+sizes[i]))i++;
  if(i==2)i=load(pos);
  int delta=(int)(pos-starts[i]),n=Math.min(size,sizes[i]-delta);
  System.arraycopy(buffers[i],delta,dst,offset,n);return n;
 }
 public void close(){closed=true;HttpURLConnection c=active;if(c!=null)c.disconnect();
  if(sequential!=null)try{sequential.close();}catch(IOException ignored){}
 }
}
