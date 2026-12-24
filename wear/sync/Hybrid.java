package io.github.terry.gframe;
import android.graphics.*;


final class Hybrid {
 static void info(Paint p){
  p.setColor(Color.WHITE);
  p.setTypeface(Typeface.DEFAULT);
 }
 private static final String[] VI={"Chủ Nhật","Thứ Hai","Thứ Ba","Thứ Tư","Thứ Năm","Thứ Sáu","Thứ Bảy"};
 private static final String[] EN={"Sunday","Monday","Tuesday","Wednesday","Thursday","Friday","Saturday"};
 static String weekday(int day,boolean vi){return (vi?VI:EN)[day-1];}
 static String glyph(int k,int i,char ch){
  return "cy"+k+(i>2&&k!=3&&k!=4?"m":"h")+(i==2?10:ch-'0');
 }
 static final float R=228f*450/466;
 private final Bitmap[] digits=new Bitmap[5];
 private final String[] keys=new String[5];
 private final Rect[] bounds=new Rect[5];
 private static Rect ink(Bitmap b){
  int w=b.getWidth(),h=b.getHeight();
  int[] row=new int[w];Rect rect=new Rect(w,h,0,0);
  for(int y=0;y<h;y++){
   b.getPixels(row,0,w,0,y,w,1);
   for(int x=0;x<w;x++)if(Color.alpha(row[x])>32&&
    Math.max(Color.red(row[x]),Math.max(Color.green(row[x]),Color.blue(row[x])))>32){
    rect.left=Math.min(rect.left,x);rect.right=Math.max(rect.right,x+1);
    rect.top=Math.min(rect.top,y);rect.bottom=Math.max(rect.bottom,y+1);
   }
  }
  if(rect.isEmpty())rect.set(0,0,w,h);
  return rect;
 }
 private static final float[] X={-121,-66.5f,-12,12,66.5f};
 private static final float[] W={54.5f,54.5f,24,54.5f,54.5f};
 void draw(Analog a,Canvas c,Paint p,int k,String time,String day,String date,String battery)throws java.io.IOException{
  for(int i=0;i<5;i++){
   String key=glyph(k,i,time.charAt(i));
   if(!key.equals(keys[i])){digits[i]=a.asset(key);bounds[i]=ink(digits[i]);keys[i]=key;}
  }
  c.save();c.translate(225,225);
  RectF box=new RectF();
  for(int i=0;i<5;i++){
   Rect b=bounds[i];float sx=W[i]/digits[i].getWidth(),sy=77f/digits[i].getHeight();
   box.union(X[i]+b.left*sx,-38.5f+b.top*sy,X[i]+b.right*sx,-38.5f+b.bottom*sy);
  }
  float scale=R/(float)Math.hypot(box.width()/2,box.height()/2);
  c.scale(scale,scale);c.translate(-box.centerX(),-box.centerY());
  for(int i=0;i<5;i++)c.drawBitmap(digits[i],null,new RectF(X[i],-38.5f,X[i]+W[i],38.5f),p);
  c.restore();
  info(p);
  text(c,p,day,151,359,27,158);
  text(c,p,battery,225,116,27,180);
  text(c,p,date,298,359,27,117);
 }
 static void text(Canvas c,Paint p,String s,int x,int y,int size,int width){
  p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);
  float w=p.measureText(s);
  c.save();c.scale(w>width?width/w:1f,1f,x,y);
  c.drawText(s,x,y,p);c.restore();
 }
}
