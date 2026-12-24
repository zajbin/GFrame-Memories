package io.github.terry.gframe;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
final class Caption {
 static int split(String s){
  return s.length()>=10 && s.charAt(2)=='/' && s.charAt(5)=='/' ? 10:0;
 }
 static final String XMP="http://ns.adobe.com/xap/1.0/\0";
 static String clean(String v){
  return v.replace("&amp;","&").replace("&apos;","'").replace("&quot;","\"").replaceAll("\\s+"," ").trim();
 }
 static String field(String packet,String key){
  String tag="(?:[\\w.-]+:)?"+key;
  Matcher m=Pattern.compile("(?:\\s"+tag+"\\s*=\\s*(?:\"([^\"]{1,90})\"|'([^']{1,90})')|<"+tag+"(?:\\s[^>]{0,100})?>([^<>]{1,90})</"+tag+">)").matcher(packet);
  while(m.find())for(int i=1;i<=3;i++)if(m.group(i)!=null){
   String v=clean(m.group(i));if(!v.isEmpty())return v;
  }
  return "";
 }
 static String format(String day,String[] parts){
  String place="";
  for(String v:parts)if(!v.isEmpty()&&!place.equalsIgnoreCase(v)){
   place+=place.isEmpty()?v:", "+v;
   if(place.contains(", "))break;
  }
  return place.isEmpty()?day:day.isEmpty()?place:day+" · "+place;
 }
 static int u16(byte[] b,int i){return (b[i]&255)*256+(b[i+1]&255);}
 // Photoshop APP13, resource 0x0404 (IPTC IIM). Read only named locality fields.
 static void iptc(byte[] b,int i,int end,String[] parts){
  if(end-i<14||!"Photoshop 3.0\0".equals(new String(b,i,14,StandardCharsets.US_ASCII)))return;
  i+=14;
  while(i+12<=end&&u16(b,i)==0x3842&&u16(b,i+2)==0x494d){
   int id=u16(b,i+4);i+=6+(((b[i+6]&255)+2)&~1);
   if(i+4>end||u16(b,i)!=0)return;
   int len=u16(b,i+2);i+=4;if(i+len>end)return;
   if(id==0x404)for(int j=i;j+5<=i+len&&b[j]==28;){
    int t=b[j+2]&255,n=u16(b,j+3),slot=t==92?0:t==90?1:t==95?2:-1;
    if(j+5+n>i+len)break;
    if(b[j+1]==2&&slot>=0&&n>0&&n<=270&&parts[slot].isEmpty()){
     String v=clean(new String(b,j+5,n,StandardCharsets.UTF_8));
     if(v.length()<=90&&v.indexOf('\ufffd')<0)parts[slot]=v;
    }
    j+=5+n;
   }
   i+=len+(len&1);
  }
 }
 static String from(String day,byte[] jpeg){
  if(day==null)day="";
  String[] parts={"","",""};
  for(int i=2;i+4<=jpeg.length&&jpeg[0]==-1&&jpeg[1]==(byte)216&&jpeg[i]==-1;){
   int tag=jpeg[i+1]&255,n=((jpeg[i+2]&255)<<8)|(jpeg[i+3]&255);
   if(tag==218||tag==217||n<2||i+2+n>jpeg.length)break;
   if(tag==237)iptc(jpeg,i+4,i+2+n,parts);
   if(tag==225&&n>2+XMP.length()){
    int j=0;while(j<XMP.length()&&jpeg[i+4+j]==XMP.charAt(j))j++;
    if(j==XMP.length()){
     String xml=new String(jpeg,i+4+j,n-2-j,StandardCharsets.UTF_8);
     String[] keys={"(?:Location|Sublocation|SubLocation)","City","(?:State|ProvinceState)"};
     for(int k=0;k<3;k++){
      String v=field(xml,keys[k]);if(!v.isEmpty())parts[k]=v;
     }
    }
   }
   i+=2+n;
  }
  return format(day,parts);
 }
}
