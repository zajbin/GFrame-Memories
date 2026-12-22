package io.github.terry.gframe;
import android.support.wearable.complications.*;
import android.os.SystemClock;
import android.content.Context;
public class Fade extends ComplicationProviderService {
 static long until;
 static void show(Context c){
 until=SystemClock.elapsedRealtime()+1080;
 Photos.refresh(c,Fade.class);
 }
 static void hide(Context c){
 if(until==0)return;
 until=0;Photos.refresh(c,Fade.class);
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
 long remaining=until-SystemClock.elapsedRealtime();
 if(type!=ComplicationData.TYPE_SHORT_TEXT||remaining<920||Fetch.active==null){
 m.updateComplicationData(id,new ComplicationData.Builder(ComplicationData.TYPE_NO_DATA).build());return;
 }
 m.updateComplicationData(id,new ComplicationData.Builder(type)
 .setShortText(ComplicationText.plainText("1"))
 .setEndTime(System.currentTimeMillis()+remaining).build());
 }
}
