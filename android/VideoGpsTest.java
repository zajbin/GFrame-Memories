package io.github.terry.gframe;
import java.net.*;
import java.io.*;
class VideoGpsTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  float[] gps=new float[2];
  ok(Album.date(0,0).equals("00:00 - 01/01/1970"));
  ok(Album.date(0,25200000).equals("07:00 - 01/01/1970"));
  ok(Album.date(0,-18000000).equals("19:00 - 31/12/1969"));
  ok(VideoGps.parse("+10.1234+106.8765/",gps)&&gps[0]==10.1234f&&gps[1]==106.8765f);
  ok(VideoGps.parse("-33.1000-070.1234+12.0/",gps)&&gps[1]==-70.1234f);
  for(String bad:new String[]{null,"","+00+000/","+91.2+106.5/","+10.0+181.1/","10,106"})ok(!VideoGps.parse(bad,gps));
  String url="https://lh3.googleusercontent.com/mock";
  try(VideoStream s=new VideoStream(url,0,u->new VideoTest.Server(u,206))){
   ok(s.url.toString().equals(url+"=dv"));
   for(int i=1;i<8;i++)s.read(i*65536,new byte[1],0,1);
   try{s.read(524288,new byte[1],0,1);throw new AssertionError();}catch(IOException e){ok(s.received==524288);}
  }
  for(int offset:new int[]{85000,460000,600000}){
   byte[] data=GeoBoxTest.pack(GeoBoxTest.box("ftyp",GeoBoxTest.str("isom")),
    GeoBoxTest.box("moov",GeoBoxTest.pack(GeoBoxTest.box("free",new byte[offset]),
     GeoBoxTest.box("udta",GeoBoxTest.box("©xyz",GeoBoxTest.pack(0,GeoBoxTest.str("+10.2500+106.7500/")))))),
    GeoBoxTest.box("mdat",new byte[150000]));
   ByteArrayInputStream input=new ByteArrayInputStream(data);
   try(VideoStream s=new VideoStream(url,0,u->new VideoTest.Server(u,200){
    public String getHeaderField(String n){return null;}
    public InputStream getInputStream(){return input;}
   })){
    ok(VideoGps.read(null,s,gps)==(offset<524288));
    ok(data.length-input.available()<=524288);
   }
  }
  for(int i=-1;i<args.length;i++){
   byte[] bytes=i>=0?java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[i])):
    GeoBoxTest.pack(GeoBoxTest.box("ftyp",GeoBoxTest.str("isom")),
     GeoBoxTest.box("moov",GeoBoxTest.box("udta",GeoBoxTest.box("©xyz",GeoBoxTest.pack(0,GeoBoxTest.str("+10.2500+106.7500/"))))),
     GeoBoxTest.box("mdat",new byte[100000]));
   for(boolean known:new boolean[]{true,false}){
    ByteArrayInputStream in=new ByteArrayInputStream(bytes);
    try(VideoStream s=new VideoStream(url,0,u->new VideoTest.Server(u,200){
     public String getHeaderField(String n){return known?String.valueOf(bytes.length):null;}
     public InputStream getInputStream(){return in;}
    })){
     ok(VideoGps.read(null,s,gps));
     ok(bytes.length-in.available()==Math.min(bytes.length,65536));
     ok(s.received<=65536);
    }
   }
  }
  try{new VideoStream(url,18,u->new VideoTest.Server(u,200));throw new AssertionError();}catch(IOException expected){}
  System.out.println("PASS: date, GPS, invalid or missing position, metadata cap, bounded metadata, full playback response rejected");
 }
}

