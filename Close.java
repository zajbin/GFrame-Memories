package io.github.terry.gframe;
class Close{
 public static void main(String[] args){
 int n=0;Pan p=new Pan();
 for(int w:new int[]{720,1080,1920})for(int h:new int[]{720,1080,1920})
 for(boolean rev:new boolean[]{true,false})for(float[] box:new float[][]{null,{0,0,100,100,1},{1780,900,1920,1080,1},{600,300,1200,740,2},{0,0,1920,1080,6},{25,50,1900,800,5}}){
 boolean z=p.canZoom(1920,1080,w,h,box);
 double last=9999,x=0,y=0;
 for(int t=0;t<=32000;t+=20){
 p.frame(1920,1080,w,h,t,rev,z);double base=p.width;
 p.focus(1920,1080,t,box);
 if(t==0){x=p.left;y=p.top;}
 if(t==(z?11000:15000)&&(Math.abs(x+p.left+p.width-1920)>.01||Math.abs(y+p.top+p.height-1080)>.01))throw new Error();
 if(t==(z?21000:29000)&&(Math.abs(p.left-x)>.01||Math.abs(p.top-y)>.01))throw new Error();
 if((!z||t<=21500)&&base!=p.width)throw new Error();
 if(p.width>last+.001||p.left<-.001||p.top<-.001||p.left+p.width>1920.001||p.top+p.height>1080.001)throw new Error();
 if(t>=28000&&z){
 if(p.left>box[0]+.01||p.top>box[1]+.01||p.left+p.width<box[2]-.01||p.top+p.height<box[3]-.01||p.width>=base)throw new Error();
 if(t>28000&&Math.abs(last-p.width)>.001)throw new Error();
 }
 last=p.width;
 }n++;}
 System.out.println(n+" passed");}}
