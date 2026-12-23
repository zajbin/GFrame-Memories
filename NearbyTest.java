package io.github.terry.gframe;
import java.nio.file.*;
class NearbyTest{
 public static void main(String[] args)throws Exception{
  if(!Nearby.template("{\"tiles\":[\"https://tiles.openfreemap.org/planet/test/{z}/{x}/{y}.pbf\"]}").endsWith(".pbf"))throw new AssertionError();
  Nearby m=new Nearby(0,0);
  byte[] line={9,19,0,10,40,0};
  if(m.distance(new Nearby.Buf(line,0,line.length),4096,false)!=0)throw new AssertionError();
  if(!m.read(new byte[0]).isEmpty())throw new AssertionError();
  try{m.read(new byte[]{26,99});throw new AssertionError();}catch(java.io.IOException expected){}
  if(args.length>0){
   byte[] b=Files.readAllBytes(Paths.get(args[0]));
   for(double lat:new double[]{10.7725,10.7720,10.7717,10.7730}){
    Nearby map=new Nearby(lat,106.698);
    System.out.println(map.read(b)+" / "+map.road+" / "+map.streetDistance);
   }
  }
 }
}
