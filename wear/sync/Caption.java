package io.github.terry.gframe;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
final class Caption {
 static int split(String s){
  return s.length()>=10 && s.charAt(2)=='/' && s.charAt(5)=='/' ? 10:0;
 }
 static final String XMP="http://ns.adobe.com/xap/1.0/\0";
 static String field(String packet,String key){
  Matcher m=Pattern.compile("(?:\\s"+key+"\\s*=\\s*[\"']|<"+key+">)([^\"'<>]{1,90})[\"'<]").matcher(packet);
  if(!m.find())return "";
  String v=m.group(1).trim().replace("&amp;","&").replaceAll("\\s+"," ");
  return v.matches("(?iu).*(quận |huyện |district|county|thị xã ).*")?"":v;
 }
 static String from(String day,byte[] jpeg){
  if(day==null)day="";
  for(int i=2;i+4<=jpeg.length&&jpeg[0]==-1&&jpeg[1]==(byte)216&&jpeg[i]==-1;){
   int tag=jpeg[i+1]&255,n=((jpeg[i+2]&255)<<8)|(jpeg[i+3]&255);
   if(tag==218||tag==217||n<2||i+2+n>jpeg.length)break;
   if(tag==225&&n>2+XMP.length()){
    int j=0;while(j<XMP.length()&&jpeg[i+4+j]==XMP.charAt(j))j++;
    if(j==XMP.length()){
     String xml=new String(jpeg,i+4+j,n-2-j,StandardCharsets.UTF_8);
     String place=field(xml,"Iptc4xmpCore:Location");
     for(String key:new String[]{"photoshop:City","photoshop:State"}){
      String v=field(xml,key);
      if(!v.isEmpty()&&!place.equalsIgnoreCase(v))place+=place.isEmpty()?v:", "+v;
     }
     return place.isEmpty()?day:day.isEmpty()?place:day+" · "+place;
    }
   }
   i+=2+n;
  }
  return day;
 }
}
