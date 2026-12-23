package io.github.terry.gframe;
import android.content.*;
import android.support.wearable.complications.*;
public class Style extends ComplicationProviderService {
 static final Styles analog=new Styles(),digital=new Styles();
 static String key(boolean a){return a?"hands":"digits";}
 static int setting(Context c,boolean a){return c.getSharedPreferences("dial_style",0).getInt(key(a),0);}
 static int current(Context c,boolean a){
  Styles s=a?analog:digital;
  if(s.value==0)s.choose(setting(c,a));
  return s.value;
 }
 static void change(Context c,boolean a){
  (a?analog:digital).choose(setting(c,a));
  if(!a)Photos.refresh(c,Style.class);
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
  if(type!=ComplicationData.TYPE_SHORT_TEXT){m.noUpdateRequired(id);return;}
  m.updateComplicationData(id,new ComplicationData.Builder(type)
   .setShortText(ComplicationText.plainText("S"+current(this,false)))
   .setTapAction(Photos.tap(this)).build());
 }
}
