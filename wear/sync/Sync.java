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
 int page;
 ScrollView scroll;
 LinearLayout[] pages=new LinearLayout[4];
 public static class Submenu extends Sync {}
 void showPage(int n){
  if(n==0){finish();return;}
  startActivity(new Intent(this,Submenu.class).putExtra("menu",n));
 }
 void renderPage(int n){
  page=n;scroll.removeAllViews();box=pages[n];scroll.addView(box);
  scroll.scrollTo(0,0);
  updateProgress();
 }
 public void onBackPressed(){if(page!=0)showPage(0);else super.onBackPressed();}
 void section(int n,String title){
  box=pages[n]=new LinearLayout(this);box.setOrientation(1);box.setGravity(Gravity.CENTER_HORIZONTAL);
  box.setPadding(dp(24),dp(14),dp(24),dp(28));
  if(n>0){
   TextView b=label(title,15,0xffffffff);
   Drawable back=getDrawable(getResources().getIdentifier("back_arrow","drawable",getPackageName())).mutate();
   back.setBounds(0,0,dp(30),dp(30));
   b.setCompoundDrawablesRelative(back,null,null,null);
   b.setCompoundDrawablePadding(dp(5));
   b.setMinHeight(dp(44));
   b.setContentDescription(tr("Quay lại","Back")+" · "+title);
   box.removeView(b);
   FrameLayout header=new FrameLayout(this);
   header.setOnClickListener(v->showPage(0));
   FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(-2,-2);
   params.gravity=Gravity.CENTER_HORIZONTAL;
   header.addView(b,params);box.addView(header,-1,-2);
  }
 }
 Button install,legacy; LinearLayout box,historyBox;TextView info,albumName,homeName,historyTitle,historyHint;EditText input;
 boolean qrAutoShown;String historySig="";
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 TextView label(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(17);v.setPadding(0,dp(5),0,dp(5));box.addView(v,-1,-2);return v;}
 Button button(String s,Runnable r,int color){return buttonIn(box,s,r,color);}
 Button buttonIn(LinearLayout parent,String s,Runnable r,int color){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(13);b.setTextColor(color==0xff65efcc?0xff032d34:0xffffffff);GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(24));if(color==0xff65efcc){g.setColors(new int[]{0xffaeff62,0xff00f4ff});g.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);}else g.setColor(0xff171b1f);b.setMinHeight(dp(38));b.setMinimumHeight(dp(38));b.setPadding(dp(8),0,dp(8),0);b.setBackground(g);b.setOnClickListener(v->r.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(6);parent.addView(b,p);return b;}
 // Current album's display name: learned title, else link code.
 String albumLabel(){
  String url=Photos.prefs(this).getString("url","");
  if(!Album.valid(url))return tr("Chưa có album","No album yet");
  return History.display(new String[]{url,History.titleFor(this,url)});
 }
 void refreshAlbumName(){
  String name=albumLabel();
  if(albumName!=null&&!name.contentEquals(albumName.getText()))albumName.setText(name);
  if(homeName!=null){
   boolean none=name.equals(tr("Chưa có album","No album yet"));
   homeName.setVisibility(none?View.GONE:View.VISIBLE);
   if(!none&&!name.contentEquals(homeName.getText()))homeName.setText(name);
  }
 }
 // Start (or resume) syncing an album right away: manual entry, QR
 // pairing and history picks all funnel through here.
 void syncNow(String url){
  History.remember(this,url,"");
  String saved=Photos.prefs(this).getString("url","");
  if(url.equals(saved)&&Fetch.active!=null){Fetch.active.retryAt=0;Fetch.active.fill();}
  else startForegroundService(new Intent(this,Fetch.class).putExtra("url",url));
  Toast.makeText(this,tr("Đang đồng bộ","Syncing")+" · "
   +History.display(new String[]{url,History.titleFor(this,url)}),0).show();
  refreshHistory();refreshAlbumName();updateProgress();
 }
 // History list (max 10): tap selects and auto-syncs, long-press
 // deletes the entry only; the current album keeps playing.
 void refreshHistory(){
  if(historyBox==null)return;
  java.util.List<String[]> list=History.load(this);
  String current=Photos.prefs(this).getString("url","");
  String sig=History.serialize(list)+"|"+current;
  if(sig.equals(historySig))return;
  historySig=sig;
  historyBox.removeAllViews();
  int visible=list.isEmpty()?View.GONE:View.VISIBLE;
  historyTitle.setVisibility(visible);historyHint.setVisibility(visible);
  for(String[] entry:list){
   final String url=entry[0];
   boolean isCurrent=url.equals(current);
   Button b=buttonIn(historyBox,(isCurrent?"✓ ":"")+History.display(entry),
    ()->{input.setText(url);input.clearFocus();syncNow(url);},
    isCurrent?0xff65efcc:0xff171b1f);
   b.setSingleLine(true);
   b.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
   b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
   b.setPadding(dp(14),0,dp(14),0);
   b.setContentDescription(History.display(entry)+". "
    +tr("Chạm để đồng bộ, nhấn giữ để xoá","Tap to sync, long-press to delete"));
   b.setOnLongClickListener(v->{
    History.forget(this,url);historySig="";
    Toast.makeText(this,tr("Đã xoá khỏi lịch sử","Removed from history"),0).show();
    refreshHistory();return true;
   });
  }
 }
 void openQr(){
  if(pairing!=null&&pairing.isShowing())return;
  pairing=new PairDialog(this,link->{
   input.setText(link);input.clearFocus();
   syncNow(link);
  });
  pairing.setOnDismissListener(d->{if(pairing==d)pairing=null;updateProgress();});
  pairing.show();updateProgress();
 }
 private boolean resumed;
 private final Runnable tick=this::updateProgress;
 private void updateProgress(){
  scroll.removeCallbacks(tick);
  if(!resumed||page!=2||(pairing!=null&&pairing.isShowing()))return;
  String value=Fetch.active==null?tr("Đã dừng","Stopped"):Fetch.active.progress();
  if(!value.contentEquals(info.getText()))info.setText(value);
  refreshAlbumName();refreshHistory();
  scroll.postDelayed(tick,1000);
 }
 protected void onResume(){super.onResume();if(!getSharedPreferences("service",0).contains("enabled")&&Album.valid(Photos.prefs(this).getString("url","")))Recover.enable(this,true);Recover.resume(this,false);install.setVisibility(Install.present(this)?View.GONE:View.VISIBLE);legacy.setVisibility(LegacyFace.eligible(this)?View.VISIBLE:View.GONE);resumed=true;History.seed(this,Photos.prefs(this).getString("url",""));refreshAlbumName();refreshHistory();updateProgress();FaceUpdate.prompt(this);
  // QR auto: opening the album page with no album yet shows the
  // pairing QR once per visit; tap dismisses it for manual entry.
  if(page==2&&!qrAutoShown&&!Album.valid(Photos.prefs(this).getString("url",""))){qrAutoShown=true;openQr();}
 }
 PairDialog pairing;
 protected void onPause(){resumed=false;if(pairing!=null){pairing.dismiss();pairing=null;}scroll.removeCallbacks(tick);super.onPause();}
 public void onCreate(Bundle state){
 super.onCreate(state);scroll=new ScrollView(this);scroll.setBackgroundColor(0xff000000);setContentView(scroll);
 section(2,tr("Album ảnh","Photo album"));
 albumName=label("",13,0xff00f4ff);
 button(tr("Kết nối bằng QR","Connect by QR"),this::openQr,0xff65efcc);
 label(tr("Nhập liên kết hoặc mã album G Photo","Enter a G Photo album link or code"),12,0xffbfd6d6);
 input=new EditText(this);input.setSingleLine(true);input.setHint("Album");String old=Photos.prefs(this).getString("url","");input.setText(old);box.addView(input,-1,-2);
 Runnable next=()->{
 String s=input.getText().toString().trim();
 if(s.matches("[a-zA-Z0-9_-]+"))s="https://photos.app.goo.gl/"+s;
 if(!Album.valid(s)){Toast.makeText(this,tr("Sai liên kết","Invalid link"),0).show();return;}
 syncNow(s);
 };

 button(tr("Đồng bộ ngay","Sync now"),next,0xff65efcc);
 info=label("",12,0xff00f4ff);
 historyTitle=label(tr("Album đã dùng","Previous albums"),12,0xffbfd6d6);
 historyBox=new LinearLayout(this);historyBox.setOrientation(1);box.addView(historyBox,-1,-2);
 historyHint=label(tr("Chạm để đồng bộ · Nhấn giữ để xoá","Tap to sync · Long-press to delete"),11,0xffabb5bd);
 button(tr("Dừng","Stop"),()->{Recover.enable(this,false);stopService(new Intent(this,Fetch.class));},0xff164248);
 button(tr("Xóa ảnh đã lưu","Clear photos"),()->new AlertDialog.Builder(this).setMessage(tr("Xóa ảnh trên đồng hồ?","Clear local photos?")).setNegativeButton(tr("Hủy","Cancel"),null).setPositiveButton(android.R.string.ok,(d,n)->{Recover.enable(this,false);stopService(new Intent(this,Fetch.class));if(Fetch.active!=null)Fetch.active.generation++;Fetch.clear(this);input.setText("");historySig="";refreshAlbumName();refreshHistory();}).show(),0xff164248);

 section(1,tr("Mặt đồng hồ","Watch face"));
 RadioGroup modes=new RadioGroup(this);
 RadioButton digital=new RadioButton(this),analog=new RadioButton(this);
 digital.setId(View.generateViewId());analog.setId(View.generateViewId());
 digital.setText(tr("Điện tử","Digital"));analog.setText(tr("Mặt kim","Analog"));
 RadioButton mix=new RadioButton(this);
 mix.setId(View.generateViewId());mix.setText(tr("Đa phong cách","Hybrid"));
 for(RadioButton choice:new RadioButton[]{analog,digital,mix}){
  choice.setTextColor(0xffffffff);choice.setButtonTintList(android.content.res.ColorStateList.valueOf(0xff00f4ff));
  GradientDrawable row=new GradientDrawable();row.setCornerRadius(dp(24));row.setColor(0xff171b1f);choice.setBackground(row);
  choice.setTextSize(13);choice.setMinHeight(dp(40));RadioGroup.LayoutParams lp=new RadioGroup.LayoutParams(-1,-2);lp.bottomMargin=dp(5);modes.addView(choice,lp);
 }
 box.addView(modes);
 modes.check(Style.mixed(this)?mix.getId():Analog.enabled(this)?analog.getId():digital.getId());
 String[] names={tr("Ngẫu nhiên","Random"),"01 Neon","02 Cyber","03 Dot Cyan","04 Dot Green","05 Outline","06 Minimal"};
 button("",()->{},0xff164248);
 Button style=(Button)box.getChildAt(box.getChildCount()-1);
 TextView summary=label(tr("12 kiểu ngẫu nhiên","12 random styles"),12,0xff00f4ff);
 Runnable title=()->{summary.setVisibility(Style.mixed(this)?View.VISIBLE:View.GONE);for(RadioButton b:new RadioButton[]{analog,digital,mix}){b.setTextColor(b.isChecked()?0xff00f4ff:0xffffffff);((GradientDrawable)b.getBackground()).setStroke(dp(1),b.isChecked()?0xff00f4ff:0xff171b1f);}style.setVisibility(Style.mixed(this)?View.GONE:View.VISIBLE);style.setText(tr("Kiểu · ","Style · ")+names[Style.setting(this,Analog.enabled(this))]);};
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
  if((shuffle||on)&&(!FaceUpdate.usable(this)||Fetch.active==null)){
   group.check(digital.getId());
   Toast.makeText(this,tr("Cập nhật mặt và bật album trước","Update face and start album first"),Toast.LENGTH_LONG).show();return;
  }
  getSharedPreferences("dial_style",0).edit().putBoolean("analog",on).putBoolean("mixed",shuffle).apply();
  title.run();Style.change(this,on);Analog.reset();
  if(Fetch.active!=null)Fetch.active.cancel();
  Analog.refresh(this);Recover.send(this);
 });

 section(3,tr("Cài đặt","Settings"));
 button(tr("Kiểm tra cập nhật","Check for updates")+Ota.hint(this),()->Ota.open(this,tr("vi","en").equals("vi")),0xff164248);
 button(tr("Cập nhật mặt đồng hồ","Update watch face"),()->startActivity(new Intent(this,Install.class)),0xff164248);install=(Button)box.getChildAt(box.getChildCount()-1);
 button(tr("Gỡ mặt cũ v1.36","Remove old face v1.36"),()->startActivity(new Intent(this,LegacyFace.class)),0xff164248);legacy=(Button)box.getChildAt(box.getChildCount()-1);
 button(tr("♡ Ủng hộ Terry · QR","♡ Support Terry · QR"),this::support,0xff164248);
 button(tr("Xuất cho ADB","Export for ADB"),()->startActivity(new Intent(this,Install.class).setAction("export")),0xff164248);

 label("v3.24",12,0xffabb5bd);
 section(0,"");
 ImageView mark=new ImageView(this);mark.setImageResource(getApplicationInfo().icon);box.addView(mark,dp(46),dp(46));
 label("GWatch Memories",15,0xffffffff);
 homeName=label("",12,0xff00f4ff);
 LinearLayout langs=new LinearLayout(this);
 langs.setGravity(Gravity.CENTER);box.addView(langs);
 for(String code:new String[]{"vi","en"}){
  boolean selected=Language.vi()==code.equals("vi");
  Button b=new Button(this);b.setText(code.toUpperCase(java.util.Locale.ROOT));
  b.setTextSize(13);b.setTextColor(selected?0xff032d34:0xffffffff);
  b.setContentDescription(code.equals("vi")?"Tiếng Việt":"English");
  GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(20));
  bg.setColor(selected?0xff00f4ff:0xff171b1f);b.setBackground(bg);
  b.setPadding(0,0,0,0);b.setSelected(selected);
  b.setOnClickListener(v->Language.select(this,code));langs.addView(b,dp(50),dp(36));
 }
 button(tr("Đổi ảnh","Next photo"),()->{String saved=Photos.prefs(this).getString("url","");if(!Album.valid(saved))showPage(2);else startForegroundService(new Intent(this,Fetch.class).putExtra("url",saved));},0xff65efcc);
 button(tr("Mặt đồng hồ","Watch face"),()->showPage(1),0xff171b1f);
 button(tr("Album ảnh","Photo album"),()->showPage(2),0xff171b1f);
 label(tr("Cài đặt","Settings"),13,0xff00f4ff).setOnClickListener(v->showPage(3));
 int requested=this instanceof Submenu?getIntent().getIntExtra("menu",0):0;
 renderPage(requested>=1&&requested<=3?requested:0);
 }
}
