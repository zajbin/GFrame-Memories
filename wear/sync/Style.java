package io.github.terry.gframe;
import android.content.*;
import android.support.wearable.complications.*;
public class Style extends ComplicationProviderService {
 static final Styles analog=new Styles(),digital=new Styles();
 static final Rotation rotation=new Rotation();
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("dial_style",0);}
 static boolean mixed(Context c){return prefs(c).getBoolean("mixed",false);}
 static boolean hands(Context c){return prefs(c).getBoolean("analog",false);}
 static int active(Context c){
  boolean a=hands(c);
  return (a?6:0)+current(c,a);
 }
 static void photo(Context c){rotation.photo(active(c),mixed(c),setting(c,true)!=0);}
 static void hide(Context c){
  int old=active(c);
  int next=rotation.hide(old,mixed(c),setting(c,old>6)!=0);
  if(old==next)return;
  if(!mixed(c)&&old>6&&next<=6)Photos.refresh(c);
  boolean a=next>6;
  int value=a?next-6:next;
  (a?analog:digital).value=value;
  // Random selections are transient. Persist only a mode change.
  if((old>6)!=a)prefs(c).edit().putBoolean("analog",a).apply();
  if(!a&&!mixed(c))Photos.refresh(c,Style.class);
 }
 static String key(boolean a){return a?"hands":"digits";}
 static int setting(Context c,boolean a){return c.getSharedPreferences("dial_style",0).getInt(key(a),0);}
 static int current(Context c,boolean a){
  Styles s=a?analog:digital;
  if(s.value==0){
   int fixed=mixed(c)?0:setting(c,a);
   s.choose(fixed==0?prefs(c).getInt("last_"+key(a),0):fixed);
  }
  return s.value;
 }
 static void change(Context c,boolean a){
  rotation.clear();
  Styles s=a?analog:digital;
  s.choose(mixed(c)?0:setting(c,a));
  prefs(c).edit().putInt("last_"+key(a),s.value).apply();
  if(!a&&!mixed(c))Photos.refresh(c,Style.class);
 }
 public void onComplicationUpdate(int id,int type,ComplicationManager m){
  if(type!=ComplicationData.TYPE_SHORT_TEXT){m.noUpdateRequired(id);return;}
  m.updateComplicationData(id,new ComplicationData.Builder(type)
   .setShortText(ComplicationText.plainText("S"+current(this,false)))
   .setTapAction(Photos.tap(this)).build());
 }
}
