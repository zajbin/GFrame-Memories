package io.github.terry.gframe;
import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import static io.github.terry.gframe.Fetch.tr;
public class Sync extends Activity {
 // Static QR for https://zajbin.github.io/GFrame-Memories/#donate
 void support(){
  byte[] bytes=android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAPYAAAD2AQAAAADNaUdlAAACEklEQVR4nO1ZS6rcQAwsjQxZypADzFHkmz1ypNyg5yjvAAH1MqCmsuj2m6z8hhAybjJaGNy1cCGqSx8LcRTtcggDL/yFz46LiMjW1ltbISLADVVEZDkJv89wJRnQAKrAiPoGOMmz8PsUr7IAS31brGSVdi0LILKdht9BLL+/sK5KLD9E/9n3/x7erkWu5adsaSWf8P0/w0FSSYYrqQEYNZzh/Tyfze8RvInICtQNcH3fACy4ichZ+B0G9wCcAYanlY/D0+cf7LKBkyWBNJJlP5mEP5nGofkArDCQ8Bn0j16n+s0lC8NhhFEDs+SfcXehUXaNHZqDfxe8lZ5/hsMKrMyiH2VRdvF0/0fCE5iB/wVAW5F1a7K11fkuCe9dRZ6E32GQTCtKajiMygJjAhP5JwO6NwywouFd/DPoByQT3s0z4QBgJYGcJ//amweSLGlMuLJM5P+5Nw8aDnhauUPP5vdo/eqVy0rPvHIu/+8lzHvbk1YYnjbN/e2y6RLa55cBTcIfwzbHdUAvwfPwd4ZrYNhmOPpSZRL++/yFtDJGYFJjiv7/gn3/xvAvAcCzCuqGefqfsX8I6Khl6M8Z9HMBxv6trZ64Zd3S2ETQq9gp+B3Eff+mifb1u1gseYOFAEs+n9+D/qnhui9Pso8wNo3/jMk3MPp/eMIn6f8v2PdvHzOXBhbc0r6dhd9RyOv/3Qv/j/FfrvHv5IYqekMAAAAASUVORK5CYII=",0);
  ImageView qr=new ImageView(this);
  qr.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length));
  qr.setContentDescription(tr("Quét bằng điện thoại để ủng hộ Terry","Scan with your phone to support Terry"));
  Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(0xff000000);
  int size=(int)(getResources().getDisplayMetrics().widthPixels*.69);
  frame.addView(qr,new FrameLayout.LayoutParams(size,size,Gravity.CENTER));
  frame.setOnClickListener(v->d.dismiss());d.setContentView(frame);d.show();
 }
 Button install; LinearLayout box;TextView info;EditText input;
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 TextView label(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(17);v.setPadding(0,dp(5),0,dp(5));box.addView(v,-1,-2);return v;}
 void button(String s,Runnable r,int color){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(13);b.setTextColor(color==0xff65efcc?0xff032d34:0xffffffff);GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(24));g.setColor(color);b.setBackground(g);b.setOnClickListener(v->r.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(6);box.addView(b,p);}
 Runnable tick=new Runnable(){public void run(){info.setText(Fetch.active==null?tr("Đã dừng","Stopped"):Fetch.active.progress());info.postDelayed(this,1000);}};
 protected void onResume(){super.onResume();if(!getSharedPreferences("service",0).contains("enabled")&&Album.valid(Photos.prefs(this).getString("url","")))Recover.enable(this,true);Recover.resume(this,false);install.setVisibility(Install.present(this)?View.GONE:View.VISIBLE);tick.run();}
 protected void onPause(){info.removeCallbacks(tick);super.onPause();}
 public void onCreate(Bundle b){
 super.onCreate(b);ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff00171c);box=new LinearLayout(this);box.setOrientation(1);
 box.setPadding(dp(23),dp(30),dp(23),dp(40));scroll.addView(box);setContentView(scroll);
 label("GWatch Memories 1.35",16,0xff65efcc);
 button(tr("Cập nhật mặt đồng hồ","Update watch face"),()->startActivity(new Intent(this,Install.class)),0xff65efcc);install=(Button)box.getChildAt(box.getChildCount()-1);
 RadioGroup modes=new RadioGroup(this);
 RadioButton digital=new RadioButton(this),analog=new RadioButton(this);
 digital.setId(View.generateViewId());analog.setId(View.generateViewId());
 digital.setText("Digital");analog.setText("Analog");
 RadioButton mix=new RadioButton(this);
 mix.setId(View.generateViewId());mix.setText(tr("Ngẫu nhiên · 12 kiểu","Shuffle · 12 styles"));
 for(RadioButton choice:new RadioButton[]{digital,analog,mix}){
  choice.setTextColor(0xffffffff);choice.setButtonTintList(android.content.res.ColorStateList.valueOf(0xff65efcc));
  modes.addView(choice);
 }
 box.addView(modes);
 modes.check(Style.mixed(this)?mix.getId():Analog.enabled(this)?analog.getId():digital.getId());
 String[] names={tr("Ngẫu nhiên","Random"),"01 Neon","02 Cyber","03 Dot Cyan","04 Dot Green","05 Outline","06 Minimal"};
 button("",()->{},0xff164248);
 Button style=(Button)box.getChildAt(box.getChildCount()-1);
 Runnable title=()->{style.setVisibility(Style.mixed(this)?View.GONE:View.VISIBLE);style.setText(tr("Kiểu · ","Style · ")+names[Style.setting(this,Analog.enabled(this))]);};
 title.run();
 style.setOnClickListener(v->{
  boolean a=Analog.enabled(this);
  new AlertDialog.Builder(this).setSingleChoiceItems(names,Style.setting(this,a),(dialog,index)->{
   getSharedPreferences("dial_style",0).edit().putInt(Style.key(a),index).apply();
   Style.change(this,a);if(a)Analog.refresh(this);title.run();dialog.dismiss();
  }).show();
 });
 modes.setOnCheckedChangeListener((group,id)->{
  boolean shuffle=id==mix.getId();
  boolean on=id==analog.getId()||(shuffle&&new java.util.Random().nextBoolean());
  if((shuffle||on)&&(!Install.present(this)||Fetch.active==null)){
   group.check(digital.getId());
   Toast.makeText(this,tr("Cập nhật mặt và bật album trước","Update face and start album first"),Toast.LENGTH_LONG).show();return;
  }
  getSharedPreferences("dial_style",0).edit().putBoolean("analog",on).putBoolean("mixed",shuffle).apply();
  title.run();Style.change(this,on);Analog.reset();
  if(Fetch.active!=null)Fetch.active.cancel();
  Analog.refresh(this);Recover.send(this);
 });
 info=label("",12,0xffffffff);
 button(tr("Bật / Đổi ảnh","Start / Next"),()->{
 String s=input.getText().toString().trim();
 if(s.matches("[a-zA-Z0-9_-]+"))s="https://photos.app.goo.gl/"+s;
 if(!Album.valid(s)){Toast.makeText(this,tr("Sai liên kết","Invalid link"),0).show();return;}
 startForegroundService(new Intent(this,Fetch.class).putExtra("url",s));
 },0xff65efcc);
 button(tr("Kiểm tra cập nhật","Check for updates")+Ota.hint(this),()->Ota.open(this,tr("vi","en").equals("vi")),0xff164248);
 button(tr("Dừng","Stop"),()->{Recover.enable(this,false);stopService(new Intent(this,Fetch.class));},0xff164248);
 button(tr("Khôi phục ảnh","Restore photos"),()->{if(Photos.prefs(this).getString("url","").isEmpty()){Toast.makeText(this,"Album?",0).show();return;}else Recover.resume(this,true);Toast.makeText(this,tr("Đã yêu cầu làm mới","Refresh requested"),0).show();},0xff164248);
 label(tr("Nhập liên kết hoặc mã album G Photo","Enter a G Photo album link or code"),12,0xffbfd6d6);
 input=new EditText(this);input.setSingleLine(true);input.setHint("Album");String old=Photos.prefs(this).getString("url","");input.setText(old);box.addView(input,-1,-2);
 button(tr("♡ Ủng hộ Terry · QR","♡ Support Terry · QR"),this::support,0xff164248);
 button(tr("Xuất cho ADB","Export for ADB"),()->startActivity(new Intent(this,Install.class).setAction("export")),0xff164248);
 button(tr("Xóa ảnh đã lưu","Clear photos"),()->{Recover.enable(this,false);stopService(new Intent(this,Fetch.class));if(Fetch.active!=null)Fetch.active.generation++;Fetch.clear(this);input.setText("");},0xff164248);
 }
}
