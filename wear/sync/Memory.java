package io.github.terry.gframe;
import android.graphics.*;
import java.io.*;
import java.net.HttpURLConnection;
final class Memory {
 static boolean originalGps(String src,float[] gps)throws IOException{
 if(!src.matches("https://lh[0-9]+[.]googleusercontent[.]com/[a-zA-Z0-9_/-]+"))return false;
 HttpURLConnection c=Album.open(src+"=d",true,true);
 try(InputStream in=c.getInputStream()){
 byte[] prefix=new byte[65536];int used=0;
 while(used<prefix.length){
 int n=in.read(prefix,used,prefix.length-used);
 if(n<=0)break;
 used+=n;
 }
 if(used<4)return false;
 android.media.ExifInterface exif=new android.media.ExifInterface(new ByteArrayInputStream(prefix,0,used));
 return exif.getLatLong(gps)&&Math.abs(gps[0])<=90&&Math.abs(gps[1])<=180&&(gps[0]!=0||gps[1]!=0);
 }finally{c.disconnect();}
 }
 static String describe(android.content.Context context,Album.Item item,byte[] bytes){
  String day=item.day==null?"":item.day,place="";
  try{
   float[] gps=new float[2];
   boolean present=false;
   try{present=new android.media.ExifInterface(new ByteArrayInputStream(bytes)).getLatLong(gps);}
   catch(Exception ignored){}
   if(!present&&!originalGps(item.url,gps))return day;
   if(gps[0]==0&&gps[1]==0)return day;
   try{if(gps[0]>7&&gps[0]<24&&gps[1]>101&&gps[1]<118)place=Vietnam.find(gps[0],gps[1]);}catch(IOException ignored){}
   if(place.isEmpty()&&android.location.Geocoder.isPresent()){
    java.util.List<android.location.Address> rows=new android.location.Geocoder(context,new java.util.Locale("vi","VN")).getFromLocation(Math.round(gps[0]*1000d)/1000d,Math.round(gps[1]*1000d)/1000d,1);
    if(rows!=null&&!rows.isEmpty()){
     android.location.Address a=rows.get(0);
     String area=a.getAdminArea(),town=a.getLocality();
     if(area!=null)place=area;
     if(town!=null&&!town.isEmpty()&&!town.equalsIgnoreCase(place)&&!town.matches("(?iu).*(quận |huyện |district|county|thị xã ).*"))
      place=town+(place.isEmpty()?"":", "+place);
    }
   }
   place=place.replaceAll("(?iu)(^|, )(phường |xã |tỉnh |TP[.] |thành phố )","$1");
  }catch(Exception ignored){}
  return place.isEmpty()?day:day.isEmpty()?place:day+" - "+place;
 }
 static void draw(Bitmap b,String label,long left){draw(b,label,left,268);}
 static void draw(Bitmap b,String label,long left,int cy){
  if(left<=0)return;
  Canvas c=new Canvas(b);
  // Face places the 450-unit image at y=-43, so its visible center is (225,268).
  c.scale(b.getWidth()/450f,b.getHeight()/450f);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  p.setColor(Color.BLACK);p.setAlpha((int)Math.min(255,left*255/500));
  p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  float r=195,max=(float)Math.toRadians(119)*r;
  p.setTextSize(20);float w=p.measureText(label);
  if(w>max)p.setTextSize(Math.max(15,20*max/w));
  if(p.measureText(label)>max)label=label.substring(0,p.breakText(label,true,max-p.measureText("…"),null))+"…";
  Path arc=new Path();arc.addArc(new RectF(30,cy-195,420,cy+195),210,120);
  c.drawTextOnPath(label,arc,(float)(Math.PI*r/3)-p.measureText(label)/2,0,p);
 }
}
