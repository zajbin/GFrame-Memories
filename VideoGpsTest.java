package io.github.terry.gframe;
import java.net.*;
import java.io.*;
class VideoGpsTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  float[] gps=new float[2];
  ok(Album.date(0,0).equals("01/01/1970"));
  ok(VideoGps.parse("+10.1234+106.8765/",gps)&&gps[0]==10.1234f&&gps[1]==106.8765f);
  ok(VideoGps.parse("-33.1000-070.1234+12.0/",gps)&&gps[1]==-70.1234f);
  for(String bad:new String[]{null,"","+00+000/","+91.2+106.5/","+10.0+181.1/","10,106"})ok(!VideoGps.parse(bad,gps));
  String url="https://lh3.googleusercontent.com/mock";
  try(VideoStream s=new VideoStream(url,0,u->new VideoTest.Server(u,206))){
   ok(s.url.toString().equals(url+"=dv"));
   for(int i=1;i<8;i++)s.read(i*65536,new byte[1],0,1);
   try{s.read(524288,new byte[1],0,1);throw new AssertionError();}catch(IOException e){ok(s.received==524288);}
  }
  try{new VideoStream(url,0,u->new VideoTest.Server(u,200));throw new AssertionError();}catch(IOException expected){}
  System.out.println("PASS: date, GPS, invalid or missing position, metadata cap, full response rejected");
 }
}
