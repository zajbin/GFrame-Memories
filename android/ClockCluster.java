package io.github.terry.gframe;
import android.content.Context;
import android.graphics.*;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.text.TextUtils;
import android.widget.*;
import java.util.*;

// Draft after v2.2 (Terry 2026-12-27 evening): whole cluster shrunk to
// ~72% of the v2.2 size (time 44->32sp, lines 18->13sp, icon 24->17sp,
// block 56->40sp), same proportions and position; not yet built/released.
// Shared top-right clock cluster for
// home (Main) and the screensaver (IdleSlideshow). Draft after v2.5
// (Terry 2026-12-28): whole cluster right-aligned to the right margin;
// weekday/date and weather are two smaller same-size lines stacked on the
// LEFT, big time on their RIGHT, the two lines' right edges aligned
// toward the time, combined height exactly the time block height.
// Weather carries a small icon drawn in code (sun / partly cloudy / cloud /
// fog / rain / snow / thunder by WMO weather_code). No background pill,
// text/icon shadows only, neon-green/cyan identity.
final class ClockCluster extends LinearLayout{
 static final int LIME=0xffaeff62,CYAN=0xff00f4ff;
 // Date/weather line size; the photo caption location line matches it
 // (Terry 2026-12-28), so both read this one constant.
 static final int LINE_SP=13;
 // Time size (Terry 2026-12-28): 32sp read shorter than the two 13sp
 // lines stacked (each row half the block, ~21sp apart incl. spacing),
 // so 38sp puts the digit cap height level with the combined
 // date+weather span.
 static final int TIME_SP=38;
 final TextView time,date,weather;
 final WeatherIcon icon;
 final LinearLayout weatherRow;
 int sp(float x){
  return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,x,
   getResources().getDisplayMetrics()));
 }
 ClockCluster(Context c){
  super(c);setOrientation(0);setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
  setFocusable(false);
  int screenW=getResources().getDisplayMetrics().widthPixels;
  int screenDp=Math.round(screenW/getResources().getDisplayMetrics().density);
  // Auto-scale by available width: portrait phones/tablets shrink,
  // landscape tablets grow slightly; time itself is never ellipsized.
  float scale=screenDp<600?0.80f:(screenDp>1000?1.15f:1.0f);
  float lineSp=LINE_SP*scale,timeSp=TIME_SP*scale;
  int blockH=sp(42*scale); // time block height; the two left lines split it
  LinearLayout left=new LinearLayout(c);left.setOrientation(1);
  left.setFocusable(false);
  date=label("",lineSp,CYAN);date.setIncludeFontPadding(false);
  date.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
  date.setShadowLayer(sp(4),0,sp(1),0xdd000000);
  left.addView(date,new LayoutParams(-1,0,1f));
  weatherRow=new LinearLayout(c);weatherRow.setOrientation(0);
  weatherRow.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
  weatherRow.setFocusable(false);
  icon=new WeatherIcon(c);
  LayoutParams ip=new LayoutParams(sp(17*scale),sp(17*scale));
  ip.rightMargin=sp(4);
  weatherRow.addView(icon,ip);
  weather=label("",lineSp,LIME);weather.setIncludeFontPadding(false);
  weather.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
  weather.setShadowLayer(sp(4),0,sp(1),0xdd000000);
  weatherRow.addView(weather);
  left.addView(weatherRow,new LayoutParams(-1,0,1f));
  LayoutParams lp=new LayoutParams(0,blockH,1f);addView(left,lp);
  time=label("",timeSp,Color.WHITE);time.setTypeface(Typeface.DEFAULT_BOLD);
  time.setIncludeFontPadding(false);
  time.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
  time.setPadding(sp(10),0,0,0);time.setEllipsize(null);time.setMinWidth(sp(104*scale));
  time.setShadowLayer(sp(4),0,sp(1),0xdd000000);
  addView(time,new LayoutParams(-2,blockH));
 }
 protected void onMeasure(int wSpec,int hSpec){
  int maxW=getResources().getDisplayMetrics().widthPixels-sp(40);
  int capped=MeasureSpec.makeMeasureSpec(Math.max(sp(180),maxW),MeasureSpec.AT_MOST);
  super.onMeasure(capped,hSpec);
 }
 TextView label(String s,float size,int color){
  TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);
  t.setTextColor(color);t.setPadding(0,0,0,0);t.setSingleLine(true);
  t.setEllipsize(TextUtils.TruncateAt.END);
  return t;
 }
 void update(boolean vi,String weatherText,int weatherCode){
  Calendar c=Calendar.getInstance();
  time.setText(String.format(Locale.US,"%02d:%02d",
   c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE)));
  String[] viDays={"Chủ Nhật","Thứ Hai","Thứ Ba","Thứ Tư","Thứ Năm","Thứ Sáu","Thứ Bảy"};
  String[] enDays={"Sunday","Monday","Tuesday","Wednesday","Thursday","Friday","Saturday"};
  int dow=c.get(Calendar.DAY_OF_WEEK)-1;
  date.setText((vi?viDays[dow]:enDays[dow])+", "+String.format(Locale.US,"%02d/%02d/%04d",
   c.get(Calendar.DAY_OF_MONTH),c.get(Calendar.MONTH)+1,c.get(Calendar.YEAR)));
  weather.setText(weatherText);
  icon.setCode(weatherCode);
  // Keep the row's height reserved so the two lines stay aligned with
  // the time even before weather arrives.
  weatherRow.setVisibility(weatherText.isEmpty()?View.INVISIBLE:View.VISIBLE);
 }
 // WMO weather_code -> icon kind.
 static int kind(int code){
  if(code==0)return 0;                 // clear / sun
  if(code==1||code==2)return 1;        // partly cloudy
  if(code==3)return 2;                 // overcast cloud
  if(code==45||code==48)return 3;      // fog
  if(code>=51&&code<=67)return 4;      // drizzle / rain
  if(code>=71&&code<=77)return 5;      // snow
  if(code>=80&&code<=82)return 4;      // showers
  if(code==85||code==86)return 5;      // snow showers
  if(code>=95)return 6;                // thunderstorm
  return 2;
 }
 final class WeatherIcon extends View{
  int code=-1;
  WeatherIcon(Context c){super(c);setFocusable(false);}
  void setCode(int c){if(c!=code){code=c;invalidate();}}
  Paint paint(int color,Paint.Style style,float stroke){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);
   p.setStyle(style);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);
   p.setStrokeJoin(Paint.Join.ROUND);
   p.setShadowLayer(getWidth()*0.10f,0,getHeight()*0.05f,0xcc000000);
   return p;
  }
  void sun(Canvas c,float cx,float cy,float r){
   Paint ray=paint(LIME,Paint.Style.STROKE,Math.max(1.5f,r*0.22f));
   for(int i=0;i<8;i++){
    double a=Math.PI/4*i;
    c.drawLine(cx+(float)Math.cos(a)*r*1.25f,cy+(float)Math.sin(a)*r*1.25f,
     cx+(float)Math.cos(a)*r*1.75f,cy+(float)Math.sin(a)*r*1.75f,ray);
   }
   c.drawCircle(cx,cy,r,paint(LIME,Paint.Style.FILL,0));
  }
  void cloud(Canvas c,float x,float y,float w,float h){
   Paint fill=paint(0xe6dff6ff,Paint.Style.FILL,0);
   Paint edge=paint(CYAN,Paint.Style.STROKE,Math.max(1.2f,w*0.045f));
   Path p=new Path();
   float base=y+h*0.82f;
   p.moveTo(x+w*0.18f,base);
   p.arcTo(new RectF(x+w*0.02f,y+h*0.38f,x+w*0.42f,base),180,150,false);
   p.arcTo(new RectF(x+w*0.28f,y+h*0.05f,x+w*0.78f,y+h*0.75f),180,180,false);
   p.arcTo(new RectF(x+w*0.62f,y+h*0.32f,x+w*0.98f,base),270,150,false);
   p.lineTo(x+w*0.18f,base);p.close();
   c.drawPath(p,fill);c.drawPath(p,edge);
  }
  protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
   int k=kind(code);
   if(k==0){sun(c,w*0.5f,h*0.5f,w*0.26f);return;}
   if(k==1){ // sun peeking behind a cloud: "Ít mây"
    sun(c,w*0.34f,h*0.34f,w*0.19f);
    cloud(c,w*0.16f,h*0.30f,w*0.82f,h*0.62f);
    return;
   }
   cloud(c,w*0.04f,h*0.02f,w*0.92f,h*0.66f);
   if(k==3){ // fog: lines under the cloud
    Paint p=paint(CYAN,Paint.Style.STROKE,Math.max(1.5f,w*0.07f));
    c.drawLine(w*0.16f,h*0.80f,w*0.84f,h*0.80f,p);
    c.drawLine(w*0.28f,h*0.94f,w*0.72f,h*0.94f,p);
   }else if(k==4){ // rain drops
    Paint p=paint(CYAN,Paint.Style.STROKE,Math.max(1.5f,w*0.08f));
    for(int i=0;i<3;i++){
     float x=w*(0.28f+0.22f*i);
     c.drawLine(x,h*0.74f,x-w*0.07f,h*0.94f,p);
    }
   }else if(k==5){ // snow dots
    Paint p=paint(Color.WHITE,Paint.Style.FILL,0);
    for(int i=0;i<3;i++)c.drawCircle(w*(0.28f+0.22f*i),h*0.84f,w*0.055f,p);
    c.drawCircle(w*0.39f,h*0.96f,w*0.045f,p);
    c.drawCircle(w*0.61f,h*0.96f,w*0.045f,p);
   }else if(k==6){ // lightning bolt
    Path bolt=new Path();
    bolt.moveTo(w*0.56f,h*0.62f);bolt.lineTo(w*0.36f,h*0.92f);
    bolt.lineTo(w*0.50f,h*0.92f);bolt.lineTo(w*0.42f,h*1.0f);
    bolt.lineTo(w*0.68f,h*0.76f);bolt.lineTo(w*0.53f,h*0.76f);
    bolt.close();
    c.drawPath(bolt,paint(LIME,Paint.Style.FILL,0));
   }
  }
 }
}

// Weather refresh gate: no continuous polling. A new fetch happens
// only when weather is missing or >=1 hour old; the first fix may
// fetch immediately. Location itself updates at >=5 km and >=1 hour.
final class WxGate{
 static boolean shouldFetch(long last,long now,boolean movedFar,boolean empty){
  return empty||movedFar||now-last>=60*60*1000L;
 }
 static double distanceM(double lat1,double lon1,double lat2,double lon2){
  if(lat1==0&&lon1==0)return Double.MAX_VALUE;
  double dLat=Math.toRadians(lat2-lat1),dLon=Math.toRadians(lon2-lon1);
  double a=Math.sin(dLat/2)*Math.sin(dLat/2)
   +Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))
   *Math.sin(dLon/2)*Math.sin(dLon/2);
  return 6371000*2*Math.atan2(Math.sqrt(a),Math.sqrt(1-a));
 }
}
