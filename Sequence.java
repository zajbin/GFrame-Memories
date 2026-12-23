package io.github.terry.gframe;
import java.util.*;
final class Sequence {
 static final long SECOND=1000000L;
 static final int GAP=6;
 static final class Part {
  final long from,to;
  final Part next;
  Part(long a,long b,Part n){from=a;to=b;next=n;}
 }
 static Part plan(long duration,Random rng){
  if(duration<=40*SECOND)return new Part(0,duration,null);
  if(duration<=60*SECOND)return new Part(0,duration/2,new Part(duration/2,duration,null));
  int max=(int)Math.min(duration/(30*SECOND),duration<=120*SECOND?3:duration<=180*SECOND?4:duration<=300*SECOND?5:6);
  int count=Math.max(2,max-rng.nextInt(2));
  long left=duration-count*30*SECOND;
  long[] gaps=new long[count];
  for(int i=0;i<count;i++)gaps[i]=(long)(rng.nextDouble()*left);
  Arrays.sort(gaps);
  Part p=null;
  for(int i=count-1;i>=0;i--){
   long a=gaps[i]+i*30*SECOND;
   p=new Part(a,a+30*SECOND,p);
  }
  return p;
 }
 static final class Slot {
  final Album.Item item; final long due;final Part part;
  Slot(Album.Item i,long d,Part p){item=i;due=d;part=p;}
 }
 final LinkedHashMap<String,Slot> slots=new LinkedHashMap<>();
 long turn;
 private int photos;
 synchronized boolean videoDue(){return photos>=10;}
 synchronized void shown(Disk.Shot shot){
  turn++;
  photos=shot!=null&&shot.item.video?0:Math.min(10,photos+1);
  if(shot!=null&&shot.item.video){
   slots.remove(shot.item.id);
   slots.put(shot.item.id,new Slot(shot.item,turn+GAP,shot.continuation));
  }
  Iterator<Slot> it=slots.values().iterator();
  while(it.hasNext()){
   Slot s=it.next();if(s.due<=turn&&s.part==null)it.remove();
  }
 }
 synchronized Slot upcoming(int ahead,Set<String> queued){
  for(Slot s:slots.values())if(s.part!=null&&s.due<=turn+1+ahead&&!queued.contains(s.item.id))return s;
  return null;
 }
 synchronized boolean allowed(String id,int ahead){
  Slot s=slots.get(id);return s==null||s.due<=turn+1+ahead;
 }
 synchronized boolean stale(Disk.Shot shot){
  Slot s=slots.get(shot.item.id);
  return s!=null&&s.part!=null&&s.part!=shot.requested;
 }
 synchronized boolean hasPart(String id){Slot s=slots.get(id);return s!=null&&s.part!=null;}
 synchronized void failed(Slot s){
  if(slots.get(s.item.id)==s)slots.put(s.item.id,new Slot(s.item,s.due,null));
 }
 synchronized boolean due(String id){
  Slot s=slots.get(id);return s!=null&&s.part!=null&&s.due<=turn+1;
 }
}
