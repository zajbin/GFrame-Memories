package io.github.terry.gframetv.m;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

// Draft after v2.1 (Terry 2026-12-27): the screensaver IS the home
// slideshow. Shared by IdleActivity (accessibility idle) and Screensaver
// (DreamService): same album, photos only, 30s/photo, two-way Ken Burns
// pan + face zoom (Pan), 1,100ms crossfade, date/time + location caption
// like home (bounded GPS/EXIF, Vietnam index, Geocoder <=2s, Nearby
// fallback, 64-entry cache), and the top-right clock/date/weather cluster.
// It never touches power: no WakeLock, no sleep/off calls anywhere; the
// host window carries FLAG_KEEP_SCREEN_ON while photos are showing.
final class IdleSlideshow extends FrameLayout{
 static final int LIME=0xffaeff62,CYAN=0xff00f4ff;
 final Handler h=new Handler(Looper.getMainLooper());
 final boolean vi;
 final PhotoView photo;
 final ClockCluster clock;
 volatile boolean running;
 Thread worker;
 final ThreadPoolExecutor places=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,
   new ArrayBlockingQueue<Runnable>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
 final BoundedLookup geocoder=new BoundedLookup();
 final LinkedHashMap<String,String> detailCache=new LinkedHashMap<>();
 long detailExpiry;
 final Runnable clockTick=()->{updateClock();if(running)h.postDelayed(this.clockTick,20000);};
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 String tr(String en,String vn){return vi?vn:en;}

 IdleSlideshow(Context c,boolean vietnamese){
  super(c);vi=vietnamese;setBackgroundColor(Color.BLACK);
  photo=new PhotoView(c);
  addView(photo,new LayoutParams(-1,-1));
  // Clock cluster shared with home (ClockCluster), right-aligned
  // top-right: weekday/date + weather-with-icon two lines on the left,
  // big time on their right, heights equal. No background pill.
  clock=new ClockCluster(c);
  LayoutParams cp=new LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
  cp.topMargin=dp(32);cp.rightMargin=dp(32);addView(clock,cp);
 }
 TextView label(String s,int size,int color){
  TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);
  t.setTextColor(color);t.setPadding(0,0,0,0);return t;
 }
 void start(String url){
  Main.panOnly=getContext().getSharedPreferences("Main",0).getBoolean("photo_pan_only",false);
  if(running)return;running=true;
  updateClock();h.removeCallbacks(clockTick);h.postDelayed(clockTick,20000);
  fetchWeather();
  worker=new Thread(()->loop(url),"idle-home-slideshow");worker.start();
 }
 void stop(){
  running=false;
  Thread t=worker;worker=null;if(t!=null)t.interrupt();
  h.removeCallbacksAndMessages(null);
  // Clear queued lookups but keep the executors reusable: stop() is also
  // called when the screensaver is merely covered, and start() must work
  // again on the same instance. Their threads idle out after 10s.
  places.getQueue().clear();
  photo.releaseAll();
 }
 void updateClock(){
  clock.update(vi,Main.weatherText,Main.weatherCode);
 }
 void fetchWeather(){
  if(!Main.weatherText.isEmpty()
     &&System.currentTimeMillis()-Main.weatherAt<30*60*1000L)return;
  if(Main.weatherBusy)return;Main.weatherBusy=true;
  new Thread(()->{
   try{
    SharedPreferences p=getContext().getSharedPreferences("Main",0);
    boolean manual=p.getBoolean("wx_manual",false);
    double lat=manual?p.getFloat("wx_mlat",0):p.getFloat("wx_lat",0);
    double lon=manual?p.getFloat("wx_mlon",0):p.getFloat("wx_lon",0);
    String city=manual?p.getString("wx_mname",""):p.getString("wx_city","");
    if(!manual&&(lat==0||System.currentTimeMillis()-p.getLong("wx_loc_at",0)>24*3600*1000L)){
     try{
      org.json.JSONObject j=new org.json.JSONObject(httpGet("https://ipwho.is/"));
      lat=j.getDouble("latitude");lon=j.getDouble("longitude");city=j.optString("city","");
     }catch(Exception e1){
      org.json.JSONObject j=new org.json.JSONObject(httpGet("https://ipapi.co/json/"));
      lat=j.getDouble("latitude");lon=j.getDouble("longitude");city=j.optString("city","");
     }
     p.edit().putFloat("wx_lat",(float)lat).putFloat("wx_lon",(float)lon)
      .putString("wx_city",city).putLong("wx_loc_at",System.currentTimeMillis()).apply();
    }
    org.json.JSONObject cur=new org.json.JSONObject(httpGet(
     "https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon
     +"&current=temperature_2m,weather_code,precipitation")).getJSONObject("current");
    double temp=cur.getDouble("temperature_2m");int code=cur.getInt("weather_code");
    double precip=cur.optDouble("precipitation",0);
    if(code>=51&&code<=67&&precip<=0.1)code=3; // trace precip is not rain
    if(code>=80&&code<=82&&precip<=0.1)code=3;
    String cond;
    if(code==0)cond=tr("Clear","Trời quang");
    else if(code<=2)cond=tr("Partly cloudy","Ít mây");
    else if(code==3)cond=tr("Overcast","Nhiều mây");
    else if(code==45||code==48)cond=tr("Fog","Sương mù");
    else if(code>=51&&code<=57)cond=tr("Drizzle","Mưa phùn");
    else if(code>=61&&code<=67)cond=tr("Rain","Mưa");
    else if(code>=71&&code<=77)cond=tr("Snow","Tuyết");
    else if(code>=80&&code<=82)cond=tr("Showers","Mưa rào");
    else if(code>=95)cond=tr("Thunderstorm","Dông");
    else cond="";
    Main.weatherText=Math.round(temp)+"°C"+(cond.isEmpty()?"":" · "+cond)
     +(city.isEmpty()?"":" · "+city);
    Main.weatherCode=code;Main.weatherAt=System.currentTimeMillis();
    h.post(this::updateClock);
   }catch(Exception ignored){/* clock/date remain, weather hidden */}
   finally{Main.weatherBusy=false;}
  }).start();
 }
 String httpGet(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(8000);c.setReadTimeout(8000);
  c.setRequestProperty("User-Agent","GFrameTVMemories/3.25");
  try{
   if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
   ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   InputStream in=c.getInputStream();while((n=in.read(buf))>0)out.write(buf,0,n);
   return out.toString("UTF-8");
  }finally{c.disconnect();}
 }
 void loop(String url){
  android.util.DisplayMetrics m=getResources().getDisplayMetrics();
  int w=Math.max(1,m.widthPixels),hh=Math.max(1,m.heightPixels);
  Album album=null;String last="";
  Main.FaceScratch scratch=new Main.FaceScratch();
  while(running){
   try{
    if(album==null){album=Album.read(url);album.playback(0);} // photos only
    Album.Item item=album.pick(last);
    if(item==null){
     if(album.hasMore()){album.more();continue;}
     Thread.sleep(5000);continue;
    }
    float[] gps={Float.NaN,Float.NaN};
    Bitmap bmp=fetch(item,w,hh,gps);
    album.fetched(item);last=item.url;
    float[] bounds=scratch.faces(bmp);
    final String day=item.day,src=item.url;
    final int seq=photo.index+1;
    h.post(()->{if(running){photo.show(bmp,day,bounds);locate(src,gps,seq,day);}
               else bmp.recycle();});
    Thread.sleep(30000); // 30s per photo, same as home
   }catch(InterruptedException e){break;}
   catch(Exception e){
    album=null;
    try{Thread.sleep(5000);}catch(InterruptedException x){break;}
   }
  }
  scratch.clear();
 }
 Bitmap fetch(Album.Item item,int w,int h,float[] gps)throws IOException{
  HttpURLConnection c=Album.open(item.url+Highlights.photo(w,h,item.width,item.height),true);
  PhotoData file;
  try(InputStream in=c.getInputStream()){
   file=new PhotoData(in,c.getContentEncoding()==null?c.getContentLength():-1);
  }finally{c.disconnect();}
  if(Build.VERSION.SDK_INT>=24)try{
   android.media.ExifInterface exif=
    new android.media.ExifInterface(new ByteArrayInputStream(file.data,0,file.size));
   if(!exif.getLatLong(gps)||(gps[0]==0&&gps[1]==0))gps[0]=Float.NaN;
  }catch(Exception ignored){gps[0]=Float.NaN;}
  if(Build.VERSION.SDK_INT>=28)try{return Main.Modern.decode(file,w,h);}catch(IOException ignored){}
  BitmapFactory.Options opt=new BitmapFactory.Options();
  opt.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(file.data,0,file.size,opt);
  double ratio=PhotoData.scale(opt.outWidth,opt.outHeight,w,h);
  opt.inSampleSize=1;
  while(opt.inSampleSize<512&&opt.inSampleSize*2*ratio<=1)opt.inSampleSize*=2;
  opt.inJustDecodeBounds=false;opt.inPreferredConfig=Bitmap.Config.ARGB_8888;
  Bitmap b=BitmapFactory.decodeByteArray(file.data,0,file.size,opt);
  if(b==null)throw new IOException();
  return b;
 }
 // Bounded location lookup, same rules as home: cache, Vietnam ward index,
 // Geocoder capped at 2s, Nearby/OpenFreeMap fallback, no invented address.
 void locate(String src,float[] gps,int seq,String day){
  if(Build.VERSION.SDK_INT<24)return;
  places.execute(()->{
   try{
    if(!running||photo.index!=seq)return;
    if(Float.isNaN(gps[0])&&!Main.originalGps(src,gps))return;
    if(!running||photo.index!=seq)return;
    long clock=SystemClock.elapsedRealtime();
    if(clock>=detailExpiry){detailCache.clear();detailExpiry=clock+3600000L;}
    String cacheKey=(vi?"vi":"en")+gps[0]+","+gps[1];
    String saved=detailCache.get(cacheKey);
    if(saved!=null){postCaption(seq,day+"\n"+saved);return;}
    String local="";
    if(gps[0]>7&&gps[0]<24&&gps[1]>101&&gps[1]<118){
     try{local=Vietnam.find(gps[0],gps[1]);}catch(IOException|RuntimeException ignored){}
    }
    if(!local.isEmpty())postCaption(seq,day+"\n"+local);
    if(!running||photo.index!=seq)return;
    double lat=Math.round(gps[0]*10000d)/10000d,lon=Math.round(gps[1]*10000d)/10000d;
    Locale vn=new Locale("vi","VN");
    boolean knownVN=!local.isEmpty();
    Locale primary=vi||knownVN?vn:Locale.ENGLISH;
    final Main.Place candidate=new Main.Place();
    final String localF=local;
    Integer count=geocoder.run(()->{
     if(!android.location.Geocoder.isPresent())return -1;
     int first=lookup(candidate,lat,lon,primary,knownVN);
     if(!Thread.currentThread().isInterrupted()&&running&&photo.index==seq
        &&candidate.missingDetail(localF)){
      int other=lookup(candidate,lat,lon,primary==vn?Locale.ENGLISH:vn,knownVN);
      if(other>0)return Math.max(0,first)+other;
      if(other<0&&first==0)return -1;
     }
     return first;
    },2000);
    if(!running||photo.index!=seq)return;
    Main.Place place=count==null?new Main.Place():candidate;
    String detail=place.detail(local.isEmpty()?place.adminLabel():local);
    if(detail.isEmpty()){
     try{
      String nearby=Nearby.find(lat,lon);
      if(!running||photo.index!=seq)return;
      String admin=local.isEmpty()?place.adminLabel():local;
      if(!Main.Place.rejected(nearby)&&!Main.Place.key(nearby).isEmpty()
         &&!Main.Place.key(admin).contains(Main.Place.key(nearby))){
       place.poi=tr("Near ","Gần ")+nearby;
       detail=place.detail(admin);
      }
     }catch(IOException|RuntimeException ignored){}
    }
    if(!running||photo.index!=seq)return;
    if(!local.isEmpty()&&detail.isEmpty())return;
    String label=place.grouped(local.isEmpty()?place.adminLabel():local);
    if(label.isEmpty())return;
    if(!detail.isEmpty()){
     if(detailCache.size()>=64)detailCache.remove(detailCache.keySet().iterator().next());
     detailCache.put(cacheKey,label);
    }
    postCaption(seq,day+"\n"+label);
   }catch(Exception ignored){}
  });
 }
 void postCaption(int seq,String title){
  h.post(()->{if(running&&photo.index==seq){photo.caption=title;photo.invalidate();}});
 }
 int lookup(Main.Place place,double lat,double lon,Locale language,boolean knownVN){
  try{
   android.location.Geocoder geo=
    new android.location.Geocoder(getContext().getApplicationContext(),language);
   List<android.location.Address> rows=geo.getFromLocation(lat,lon,8);
   if(rows==null)return 0;
   for(android.location.Address a:rows){
    StringBuilder address=new StringBuilder();
    for(int i=0;i<=a.getMaxAddressLineIndex();i++)address.append(a.getAddressLine(i)).append(',');
    place.part(a.getPremises());
    place.add(a.getFeatureName(),a.getThoroughfare(),a.getSubLocality(),a.getLocality(),
     a.getAdminArea(),address.toString(),knownVN||"VN".equalsIgnoreCase(a.getCountryCode()));
   }
   return rows.size();
  }catch(Exception unavailable){return -1;}
 }

 // Home Motion view, generalised: two-way pan, face zoom, crossfade,
 // neon date + cyan location caption fading to white after 10s.
 final class PhotoView extends View{
  Bitmap current,previous;
  long start,oldStart;
  volatile int index;
  boolean reverse,oldReverse;
  final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  final RectF dst=new RectF(),source=new RectF();
  final Matrix matrix=new Matrix();
  final Pan pan=new Pan();
  String caption="",oldCaption="";
  float[] focus,oldFocus;
  float captionAlpha;
  final android.text.TextPaint text=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
  final Typeface dateFace=Typeface.create("sans-serif-medium",Typeface.NORMAL);
  final Paint marker=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path pin=new Path();
  final Runnable release=()->{
   Bitmap old=previous;previous=null;oldCaption="";
   if(old!=null&&old!=current)old.recycle();
   invalidate();
  };
  PhotoView(Context c){
   super(c);
   pin.setFillType(Path.FillType.EVEN_ODD);
   pin.moveTo(0,10);
   pin.cubicTo(-2,7,-7,2,-7,-3);
   pin.cubicTo(-7,-12.3f,7,-12.3f,7,-3);
   pin.cubicTo(7,2,2,7,0,10);
   pin.close();
   pin.addCircle(0,-3,2.9f,Path.Direction.CW);
  }
  void show(Bitmap next,String title,float[] bounds){
   oldFocus=focus;focus=bounds;
   h.removeCallbacks(release);h.postDelayed(release,Movie.FADE);
   oldCaption=caption;caption=title;
   oldReverse=reverse;reverse=java.util.concurrent.ThreadLocalRandom.current().nextBoolean();
   Bitmap replaced=previous;
   previous=current;oldStart=start;current=next;start=SystemClock.uptimeMillis();index++;
   if(replaced!=null&&replaced!=current&&replaced!=previous)replaced.recycle();
   invalidate();
  }
  void releaseAll(){
   h.removeCallbacks(release);
   if(previous!=null&&previous!=current)previous.recycle();
   if(current!=null)current.recycle();
   previous=null;current=null;caption="";oldCaption="";
  }
  final class Row{
   String line="";float font;
   void fit(String value,float size,float available,boolean date){
    text.setTypeface(date?dateFace:Typeface.DEFAULT);
    text.setTextSize(size);
    float width=text.measureText(value);
    font=width>available?Math.max(dp(12),size*available/width):size;
    text.setTextSize(font);
    line=width>available?android.text.TextUtils.ellipsize(value,text,available,
     android.text.TextUtils.TruncateAt.END).toString():value;
   }
  }
  final class CaptionLayout{
   final Row date=new Row(),first=new Row(),second=new Row();
   String value;int width,height;float locSize;
   void prepare(String title){
    if(value==title&&width==getWidth()&&height==getHeight())return;
    value=title;width=getWidth();height=getHeight();
    float size=Math.min(dp(24),Math.max(dp(17),Math.min(width,height)*.045f));
    float step=getResources().getDisplayMetrics().scaledDensity;
    // Location line = weather line size (ClockCluster.LINE_SP, Terry
    // 2026-12-28); pin + gap in captionRow scale from locSize. Date
    // caption size above is unchanged.
    locSize=ClockCluster.LINE_SP*step;
    float available=width-2*dp(21);
    int split=title.indexOf('\n');
    date.fit(split<0?title:title.substring(0,split),size+step,available,true);
    first.line=second.line="";
    if(split<0)return;
    available-=locSize*1.08f;
    String location=title.substring(split+1);
    int boundary=location.indexOf('\n');
    String single=boundary<0?location:location.replace("\n",", ");
    text.setTypeface(Typeface.DEFAULT);text.setTextSize(locSize);
    if(boundary>=0&&text.measureText(single)>available){
     second.fit(location.substring(boundary+1),locSize,available,false);
     single=location.substring(0,boundary);
    }
    first.fit(single,locSize,available,false);
   }
  }
  final CaptionLayout layoutNow=new CaptionLayout(),layoutOld=new CaptionLayout();
  float captionRow(Canvas c,Row row,float bottom,float size,boolean isDate,
                   boolean drawPin,float opacity,int color){
   if(row.line.isEmpty())return bottom;
   float left=dp(21),gap=isDate?0:size*1.08f;
   text.setTypeface(isDate?dateFace:Typeface.DEFAULT);
   text.setTextSize(row.font);
   float base=bottom-text.descent(),top=base+text.ascent();
   int alpha=Math.round(255*opacity);
   text.setColor(color);text.setAlpha(alpha);
   text.setShadowLayer(dp(3),0,dp(1),Color.argb(Math.round(225*opacity),0,0,0));
   if(drawPin){
    marker.setColor(color);marker.setAlpha(alpha);
    marker.setShadowLayer(3,0,1.2f,Color.argb(Math.round(225*opacity),0,0,0));
    c.save();
    c.translate(left+size*.36f,base-text.getTextSize()*.36f);
    c.scale(size/21f,size/21f);
    c.drawPath(pin,marker);
    c.restore();
   }
   c.drawText(row.line,left+gap,base,text);
   return top;
  }
  void caption(Canvas c,String title,float opacity,long age,CaptionLayout layout){
   if(title.isEmpty()||opacity<=0||getWidth()<dp(80))return;
   layout.prepare(title);
   float bottom=getHeight()-dp(19);
   int location=CaptionTone.at(CYAN,age);
   if(!layout.second.line.isEmpty())
    bottom=captionRow(c,layout.second,bottom,layout.locSize,false,false,opacity,location)-dp(2);
   if(!layout.first.line.isEmpty())
    bottom=captionRow(c,layout.first,bottom,layout.locSize,false,true,opacity,location)-dp(3);
   captionRow(c,layout.date,bottom,0,true,false,opacity,CaptionTone.at(0xff39ff14,age));
   if(age>=CaptionTone.HOLD&&age<CaptionTone.END)postInvalidateOnAnimation();
  }
  void layer(Canvas c,Bitmap photoBmp,long age,boolean backwards,int alpha){
   int w=getWidth(),hh=getHeight();
   if(w==0||hh==0||photoBmp.isRecycled())return;
   float[] group=photoBmp==current?focus:oldFocus;
   boolean closeup=!Main.panOnly&&pan.canZoom(photoBmp.getWidth(),photoBmp.getHeight(),w,hh,group);
   pan.frame(photoBmp.getWidth(),photoBmp.getHeight(),w,hh,age,backwards,closeup);
   captionAlpha=closeup?Math.max(0f,Math.min(1f,(28000-age)/800f)):1f;
   if(closeup)pan.focus(photoBmp.getWidth(),photoBmp.getHeight(),age,group);
   dst.set(0,0,w,hh);
   source.set((float)pan.left,(float)pan.top,
    (float)(pan.left+pan.width),(float)(pan.top+pan.height));
   matrix.setRectToRect(source,dst,Matrix.ScaleToFit.FILL);
   paint.setAlpha(alpha);
   c.drawBitmap(photoBmp,matrix,paint);
  }
  protected void onDraw(Canvas c){
   if(current==null)return;
   long now=SystemClock.uptimeMillis(),age=now-start;
   if(age>=Movie.FADE&&previous!=null){Bitmap old=previous;previous=null;
    if(old!=current)old.recycle();}
   if(previous!=null){
    layer(c,previous,now-oldStart,oldReverse,255);
    float a=(float)(0.5-0.5*Math.cos(Math.PI*age/Movie.FADE));
    caption(c,oldCaption,captionAlpha,now-oldStart,layoutOld);
    layer(c,current,age,reverse,Math.round(a*255));
    caption(c,caption,a*captionAlpha,age,layoutNow);
   }else{layer(c,current,age,reverse,255);caption(c,caption,captionAlpha,age,layoutNow);}
   if(previous==null&&age<1500){postInvalidateDelayed(1500-age);return;}
   if(age<(!Main.panOnly&&pan.canZoom(current.getWidth(),current.getHeight(),getWidth(),getHeight(),focus)
      ?28000:29000))postInvalidateOnAnimation();
  }
 }
}
