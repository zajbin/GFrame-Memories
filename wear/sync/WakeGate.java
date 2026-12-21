package io.github.terry.gframe;
final class WakeGate {
 static final long MIN_OFF=60000L;
 private long offAt=-1;
 boolean armed;
 void off(long now){offAt=now;armed=false;}
 boolean wake(long now,boolean ready){
 if(offAt<0)return false;
 long asleep=now-offAt;offAt=-1;
 armed=ready&&asleep>=MIN_OFF;
 return armed;
 }
 boolean take(boolean awake){boolean ok=armed&&awake;armed=false;return ok;}
}
