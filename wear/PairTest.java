package io.github.terry.gframe;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import io.nayuki.qrcodegen.QrCode;
import java.util.concurrent.*;
class PairTest {
 static String http(String url,String body)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setReadTimeout(4000);
  if(body!=null){
   c.setDoOutput(true);
   c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
   try(OutputStream out=c.getOutputStream()){out.write(("album="+URLEncoder.encode(body,"UTF-8")).getBytes("UTF-8"));}
  }
  int code=c.getResponseCode();
  assert "strict-origin".equals(c.getHeaderField("Referrer-Policy"));
  try(InputStream in=code==200?c.getInputStream():c.getErrorStream()){
   return code+" "+(in==null?"":new java.util.Scanner(in,"UTF-8").useDelimiter("\\A").next());
  }finally{c.disconnect();}
 }
 public static void main(String[] args)throws Exception{
  assert PairServer.WINDOW_MS==300000L;
  assert PairServer.remaining(PairServer.WINDOW_MS).equals("5:00");
  assert PairServer.remaining(299000).equals("4:59");
  assert PairServer.remaining(60001).equals("1:01");
  assert PairServer.remaining(1).equals("0:01");
  assert PairServer.remaining(0).equals("0:00");
  Inet4Address ip=(Inet4Address)InetAddress.getByName("127.0.0.1");
  try(PairServer s=new PairServer(ip,true,v->v.startsWith("https://photos.app.goo.gl/"))){
   QrCode q=s.qr();assert q.size>0;
   FutureTask<String> f=new FutureTask<>(s::receive);new Thread(f).start();
   assert http(s.url()+"x",null).startsWith("404");
   assert http(s.url(),null).contains("Gửi đến đồng hồ");
   assert http(s.url(),"https://example.com").startsWith("400");
   assert http(s.url(),"abcdef123").startsWith("200");
   assert f.get(2,TimeUnit.SECONDS).equals("https://photos.app.goo.gl/abcdef123");
  }
  System.out.println("PASS QR countdown and local HTTP form, invalid token, invalid album, valid album");
 }
}
