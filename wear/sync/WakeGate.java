package io.github.terry.gframe;
final class WakeGate {
 static final long MIN_OFF=60000L;
 private long offAt=-1;
 private boolean rotated;
 boolean armed;
 boolean off(long now){
  if(offAt>=0)return false;
  offAt=now;armed=false;rotated=false;return true;
 }
 boolean due(long now){return offAt>=0&&now-offAt>=MIN_OFF;}
 boolean rotate(long now){
  if(rotated||!due(now))return false;
  rotated=true;return true;
 }
 boolean wake(long now,boolean ready){
  if(offAt<0)return false;
  armed=ready&&due(now);offAt=-1;
  return armed;
 }
 boolean take(boolean awake){boolean ok=armed&&awake;armed=false;return ok;}
}
