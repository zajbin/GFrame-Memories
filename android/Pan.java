package io.github.terry.gframe;
final class Pan {
 double left,top,width,height;
 void frame(int bw,int bh,int w,int h,long age,boolean reverse,boolean faces){
  double travel=Math.min(age-1500,(faces?21000:29000)-age);
  double u=Math.max(0,Math.min(1,travel/(faces?9500.0:13500.0)));
  double ramp=.08;
  double p=u<ramp?u*u/(2*ramp):u>1-ramp?1-ramp-(1-u)*(1-u)/(2*ramp):u-ramp/2;
  p/=1-ramp;
  if(reverse)p=1-p;
  if((long)bw*h>(long)bh*w){
   height=bh;width=(double)bh*w/h;top=0;left=(bw-width)*p;
  }else{
   width=bw;height=(double)bw*h/w;left=0;top=(bh-height)*p;
  }
 }

 boolean canZoom(int bw,int bh,int w,int h,float[] box){
  if(box==null)return false;
  double scale=Math.min((double)bw/w,(double)bh/h);
  return ratio(scale*w,scale*h,box)>1.01;
 }
 double ratio(double cw,double ch,float[] box){
  double fw=box[2]-box[0],fh=box[3]-box[1];
  if(!(fw>0&&fh>0))return 1;
  return Math.min(cw/fw,ch/fh);
 }
 void focus(int bw,int bh,long age,float[] box){
  if(box==null||age<=21500)return;
  double zoom=ratio(width,height,box);
  if(!(zoom>1.01))return;
  double k=Math.min(1,(age-21500)/6500.0);
  double mix=k*k*(3-2*k);
  double zw=width/zoom,zh=height/zoom;
  double tx=zw>=bw?(bw-zw)/2:Math.max(0,Math.min(bw-zw,(box[0]+box[2])/2-zw/2));
  double ty=zh>=bh?(bh-zh)/2:Math.max(0,Math.min(bh-zh,(box[1]+box[3])/2-zh/2));
  left+=(tx-left)*mix;top+=(ty-top)*mix;
  width+=(zw-width)*mix;height+=(zh-height)*mix;
 }
}
