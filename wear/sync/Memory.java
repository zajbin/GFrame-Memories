package io.github.terry.gframe;
import android.graphics.*;
final class Memory {
 static void draw(Bitmap b,String label,long left){draw(b,label,left,268);}
 static void draw(Bitmap b,String label,long left,int cy){
  if(left<=0)return;
  Canvas c=new Canvas(b);
  // Face places the 450-unit image at y=-43, so its visible center is (225,268).
  c.scale(b.getWidth()/450f,b.getHeight()/450f);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  int alpha=(int)Math.min(255,left*255/500);
  p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  float r=195,max=(float)Math.toRadians(119)*r;
  p.setTextSize(20);float w=p.measureText(label);
  if(w>max)p.setTextSize(Math.max(15,20*max/w));
  int split=Caption.split(label);
  String time=label.substring(0,split),where=label.substring(split);
  float tw=p.measureText(time),avail=max-tw;
  if(p.measureText(where)>avail){
   int n=p.breakText(where,true,Math.max(0,avail-p.measureText("…")),null);
   where=n<=3?"":where.substring(0,n)+"…";
  }
  Path arc=new Path();arc.addArc(new RectF(30,cy-195,420,cy+195),210,120);
  float x=(float)(Math.PI*r/3)-(tw+p.measureText(where))/2;
  if(!time.isEmpty()){
   p.setColor(0xff39ff14);p.setAlpha(alpha);
   c.drawTextOnPath(time,arc,x,0,p);
  }
  if(!where.isEmpty()){
   p.setColor(0xff00f4ff);p.setAlpha(alpha);
   c.drawTextOnPath(where,arc,x+tw,0,p);
  }
 }
}
