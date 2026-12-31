package io.github.terry.gframetv.m;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Predicate;
import io.nayuki.qrcodegen.QrCode;

// Draft v1.8: QR album pairing for TV, same pattern as GWatch PairServer.
// Server exists only while the QR page is open; random token path required.
final class PairServerTv implements Closeable{
 static final long WINDOW_MS=300000L;
 private final ServerSocket server;
 private volatile Socket current;
 private final String host,path;
 private final boolean vi;
 private final Predicate<String> valid;
 private final boolean aiPair;
 PairServerTv(Inet4Address address,boolean vi,Predicate<String> valid)throws IOException{
  this(address,vi,valid,false);}
 // AI pairing mode: phone sends Cloudflare Worker URL + device
 // token (never a provider key) over the same one-time QR page.
 PairServerTv(Inet4Address address,boolean vi,Predicate<String> valid,
   boolean aiPair)throws IOException{
  this.vi=vi;this.valid=valid;this.aiPair=aiPair;
  server=new ServerSocket(0,4,address);
  host=address.getHostAddress()+":"+server.getLocalPort();
  path="/"+UUID.randomUUID().toString().replace("-","");
 }
 String url(){return "http://"+host+path;}
 QrCode qr(){return QrCode.encodeText(url(),QrCode.Ecc.MEDIUM);}
 public void close(){
  try{server.close();}catch(IOException ignored){}
  Socket c=current;
  if(c!=null)try{c.close();}catch(IOException ignored){}
 }
 String receive()throws IOException{
  while(!server.isClosed()){
   Socket s;
   try{s=server.accept();}catch(IOException e){if(server.isClosed())return null;throw e;}
   current=s;
   try(Socket client=s){
    if(server.isClosed())break;
    client.setSoTimeout(3000);
    String value=request(client);
    if(value!=null)return value;
   }catch(IOException|IllegalArgumentException ignored){
   }finally{current=null;}
  }
  return null;
 }
 private String request(Socket s)throws IOException{
  BufferedInputStream in=new BufferedInputStream(s.getInputStream());
  StringBuilder h=new StringBuilder();
  while(h.length()<8192){
   int b=in.read();if(b<0)return null;
   h.append((char)b);
   if(b==10&&h.length()>=4&&h.substring(h.length()-4).equals("\r\n\r\n"))break;
  }
  if(h.length()>=8192)return null;
  String[] lines=h.toString().split("\r\n");
  if(lines.length==0)return null;
  boolean post=lines[0].equals("POST "+path+" HTTP/1.1");
  boolean match=false,form=false;
  int length=-1;
  for(int i=1;i<lines.length;i++){
   int at=lines[i].indexOf(':');if(at<1)return null;
   String k=lines[i].substring(0,at),v=lines[i].substring(at+1).trim();
   if(k.equalsIgnoreCase("Host")){if(!host.equals(v)||match)return null;match=true;}
   if(k.equalsIgnoreCase("Content-Type"))form=v.equalsIgnoreCase("application/x-www-form-urlencoded");
   if(k.equalsIgnoreCase("Origin")&&!v.equals("http://"+host)){
    reply(s,403,vi?"Hãy quét lại mã QR.":"Scan the QR again.");return null;}
   if(k.equalsIgnoreCase("Transfer-Encoding"))return null;
   if(k.equalsIgnoreCase("Content-Length")){if(length!=-1)return null;length=Integer.parseInt(v);}
  }
  if(!match)return null;
  if(!post){
   if(lines[0].equals("GET "+path+" HTTP/1.1"))reply(s,200,page(false));
   else reply(s,404,"");
   return null;
  }
  if(!form||length<7||length>8192){reply(s,400,page(true));return null;}
  byte[] body=new byte[length];new DataInputStream(in).readFully(body);
  String data=new String(body,StandardCharsets.US_ASCII);
  if(aiPair){
   String endpoint=null,token=null;
   for(String part:data.split("&")){
    int eq=part.indexOf('=');if(eq<1)continue;
    String v=URLDecoder.decode(part.substring(eq+1),"UTF-8").trim();
    if(part.startsWith("endpoint="))endpoint=v;
    if(part.startsWith("token="))token=v;}
   String value=endpoint==null||token==null?null:endpoint+"\t"+token;
   if(value==null||value.length()>1200||!valid.test(value)){
    reply(s,400,page(true));return null;}
   reply(s,200,vi?"<h2>Đã gửi ghép nối AI</h2>Kiểm tra TV."
    :"<h2>AI pairing sent</h2>Check the TV.");
   return value;}
  if(!data.startsWith("album=")||data.indexOf('&')>=0){reply(s,400,page(true));return null;}
  String value=URLDecoder.decode(data.substring(6),"UTF-8").trim();
  if(value.matches("[A-Za-z0-9_-]{6,128}"))value="https://photos.app.goo.gl/"+value;
  if(value.length()>2048||!valid.test(value)){reply(s,400,page(true));return null;}
  reply(s,200,vi?"<h2>Đã gửi liên kết</h2>Kiểm tra album trên TV."
   :"<h2>Link sent</h2>Check the album on your TV.");
  return value;
 }
 private String page(boolean error){
  if(aiPair)return (error?(vi?"Địa chỉ Worker hoặc mã ghép nối không hợp lệ. Địa chỉ phải bắt đầu https:// và mã dài ít nhất 16 ký tự."
    :"Invalid Worker URL or pairing token. URL must start https:// and token be at least 16 characters."):"")
   +"<p>"+(vi?"QR 2 · Ghép với TV. Chưa có code Worker? Mở <a href='https://github.com/zajbin/GFrame-Memories/blob/main/iqeq-data/ai-proxy/worker.js'>worker.js trên GitHub</a> để sao chép."
    :"QR 2 · Pair with TV. Need the Worker code? Open <a href='https://github.com/zajbin/GFrame-Memories/blob/main/iqeq-data/ai-proxy/worker.js'>worker.js on GitHub</a> to copy it.")+"</p>"
   +"<form method=post><label>"+(vi?"Đường dẫn Cloudflare Worker":"Cloudflare Worker URL")+"<input required maxlength=300 name=endpoint "
   +"placeholder='https://gframetv-ai.…workers.dev' autocomplete=off autocapitalize=off spellcheck=false></label>"
   +"<label>"+(vi?"Mật khẩu ghép nối (DEVICE_TOKEN)":"Pairing password (DEVICE_TOKEN)")
   +"<input required minlength=16 maxlength=200 type=password name=token autocomplete=off></label>"
   +"<p>"+(vi?"TV sẽ kiểm tra Worker trước, thành công mới lưu mã hoá. Gửi trực tiếp qua Wi-Fi nhà bạn. Không nhập API key của nhà cung cấp AI."
    :"The TV checks the Worker first and only saves encrypted after success. Sent over your local Wi-Fi. Never enter an AI provider API key.")+"</p>"
   +"<button>"+(vi?"Ghép nối với TV":"Pair with TV")+"</button></form>";
  return (error?(vi?"Liên kết không hợp lệ. Hãy dán link chia sẻ album Google Photos."
    :"Invalid link. Paste a Google Photos shared album link."):"")
   +"<form method=post><label>Google Photos<input required maxlength=2048 name=album "
   +"placeholder='https://photos.app.goo.gl/…' autocomplete=off autocapitalize=off spellcheck=false></label>"
   +"<p>"+(vi?"Gửi trực tiếp qua Wi-Fi nhà bạn. Album mới sẽ thay thế album hiện tại trên TV."
    :"Sent over your local Wi-Fi. A new album replaces the current album on the TV.")+"</p>"
   +"<button>"+(vi?"Gửi đến TV":"Send to TV")+"</button></form>";
 }
 private void reply(Socket s,int code,String html)throws IOException{
  byte[] content=("<!doctype html><meta charset=utf-8>"
   +"<meta name=viewport content='width=device-width,initial-scale=1'><title>GFrameTV Memories</title>"
   +"<style>body{font:17px system-ui;color:white;background:#050807;max-width:420px;margin:12vh auto;padding:24px}"
   +"h2{color:#00f4ff}p{color:#bbcccf}a{color:#aeff62}input,button{width:100%;box-sizing:border-box;padding:16px;border:0;"
   +"border-radius:16px;font:inherit;margin:12px 0}button{background:linear-gradient(90deg,#aeff62,#00f4ff);"
   +"font-weight:bold;color:#032d34}</style><h2>GFrameTV Memories</h2>"+html).getBytes(StandardCharsets.UTF_8);
  OutputStream out=s.getOutputStream();
  out.write(("HTTP/1.1 "+code+(code==200?" OK":" Error")
   +"\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\n"
   +"Referrer-Policy: strict-origin\r\n"
   +"Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'\r\n"
   +"Connection: close\r\nContent-Length: "+content.length+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
  out.write(content);out.flush();
 }
}
