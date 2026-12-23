package io.github.terry.gframe;
final class Highlights {
 static int count(int ms){return ms<=60000?1:6;}
 static int start(int ms,int i){return (int)Math.round(i*(ms-10000L)/5.0);}
 static int end(int ms,int i){return count(ms)==1?ms:start(ms,i)+10000;}
}
