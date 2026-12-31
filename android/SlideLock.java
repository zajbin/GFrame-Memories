package io.github.terry.gframe;
import java.security.MessageDigest;
import java.security.SecureRandom;
// Slideshow-lock PIN storage helpers. Only salted, iterated SHA-256
// hashes are stored (never the PIN or recovery code themselves),
// in the app-private preferences with allowBackup=false.
final class SlideLock{
 static final int ITERATIONS=20000;
 static final int MAX_FAILS=10;
 static final long LOCKOUT_MS=5*60*1000L;
 private SlideLock(){}
 static boolean validPin(String pin){
  if(pin==null||pin.length()<4||pin.length()>8)return false;
  for(int i=0;i<pin.length();i++)if(!Character.isDigit(pin.charAt(i)))return false;
  return true;
 }
 static String newSaltHex(){
  byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
  return hex(salt);
 }
 static String hash(String secret,String saltHex){
  try{
   MessageDigest md=MessageDigest.getInstance("SHA-256");
   byte[] data=(saltHex+":"+secret).getBytes("UTF-8");
   for(int i=0;i<ITERATIONS;i++)data=md.digest(data);
   return hex(data);
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 static boolean verify(String secret,String saltHex,String expectedHex){
  if(secret==null||saltHex==null||saltHex.isEmpty()
   ||expectedHex==null||expectedHex.isEmpty())return false;
  String actual=hash(secret,saltHex);
  int diff=actual.length()^expectedHex.length();
  for(int i=0;i<Math.min(actual.length(),expectedHex.length());i++)
   diff|=actual.charAt(i)^expectedHex.charAt(i);
  return diff==0;
 }
 // 8-digit recovery code shown once when the PIN is set; only its
 // hash is kept. Grouped XXXX-XXXX for reading aloud/saving.
 static String newRecoveryCode(){
  SecureRandom r=new SecureRandom();StringBuilder b=new StringBuilder();
  for(int i=0;i<8;i++){if(i==4)b.append('-');b.append(r.nextInt(10));}
  return b.toString();
 }
 static String normalizeRecovery(String code){
  if(code==null)return "";
  return code.replaceAll("[^0-9]","");
 }
 // Forgot-PIN fallback requested by Terry: current local time HHMM,
 // accepting one minute either side for typing across a minute edge.
 static boolean isTimeCode(String code,int hour,int minute){
  if(code==null)return false;String c=code.replaceAll("[^0-9]","");
  if(c.length()!=4)return false;
  int cur=hour*60+minute;
  for(int d=-1;d<=1;d++){int t=(cur+d+1440)%1440;
   if(c.equals(String.format("%02d%02d",t/60,t%60)))return true;}
  return false;
 }
 static long lockoutRemaining(long lockUntil,long now){
  return Math.max(0,lockUntil-now);
 }
 private static String hex(byte[] data){
  StringBuilder b=new StringBuilder(data.length*2);
  for(byte x:data)b.append(String.format("%02x",x&0xff));
  return b.toString();
 }
}
