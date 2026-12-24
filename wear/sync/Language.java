package io.github.terry.gframe;
import android.app.Application;
import java.util.Locale;

public final class Language extends Application {
 private static volatile String choice="";
 public void onCreate(){
  super.onCreate();
  choice=getSharedPreferences("ui",0).getString("language","");
 }
 static boolean vi(){return "vi".equals(choice.isEmpty()?Locale.getDefault().getLanguage():choice);}
 static void select(Sync a,String code){
  a.getSharedPreferences("ui",0).edit().putString("language",code).apply();
  choice=code;
  if(Fetch.active!=null)Fetch.active.notifyRunning();
  if(Style.mixed(a))Analog.refresh(a);
  a.recreate();
 }
}
