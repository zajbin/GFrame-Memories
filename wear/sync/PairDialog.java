package io.github.terry.gframe;

import android.app.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.net.Inet4Address;
import java.util.function.Consumer;
import io.nayuki.qrcodegen.QrCode;
import static io.github.terry.gframe.Fetch.tr;

final class PairDialog extends Dialog {
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final ConnectivityManager cm;
 private final Consumer<String> accept;
 private final TextView status;
 private final ImageView image;
 private final int size;
 private final boolean vi;
 private boolean requested,started;
 private volatile boolean done;
 private volatile PairServer server;
 private Network chosen;
 private long deadline;
 private final Runnable countdown=new Runnable(){
  public void run(){
   if(done)return;
   long left=deadline-SystemClock.elapsedRealtime();
   if(left<=0){finish(null);return;}
   status.setText("Wi-Fi · "+PairServer.remaining(left));
   ui.postDelayed(this,1+(left-1)%1000);
  }
 };
 private final Runnable expired=()->finish(null);
 private final ConnectivityManager.NetworkCallback callback=new ConnectivityManager.NetworkCallback(){
  public void onLinkPropertiesChanged(Network n,LinkProperties props){
   if(started||done)return;
   for(LinkAddress link:props.getLinkAddresses()){
    if(!(link.getAddress() instanceof Inet4Address)||!link.getAddress().isSiteLocalAddress())continue;
    started=true;chosen=n;
    Inet4Address address=(Inet4Address)link.getAddress();
    new Thread(()->listen(address),"GWatch-QR").start();
    return;
   }
  }
  public void onUnavailable(){finish(null);}
  public void onLost(Network n){if(n.equals(chosen))finish(null);}
 };
 PairDialog(Activity a,Consumer<String> accept){
  super(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  this.accept=accept;
  vi=tr("vi","en").equals("vi");
  cm=a.getSystemService(ConnectivityManager.class);
  android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();
  size=Math.min(m.widthPixels,m.heightPixels);
  FrameLayout frame=new FrameLayout(a);frame.setBackgroundColor(Color.BLACK);
  image=new ImageView(a);image.setScaleType(ImageView.ScaleType.CENTER);
  image.setContentDescription(tr("Quét bằng điện thoại","Scan with your phone"));
  frame.addView(image,new FrameLayout.LayoutParams(size,size,Gravity.CENTER));
  status=new TextView(a);status.setTextSize(12);status.setGravity(Gravity.CENTER);status.setTextColor(0xff00f4ff);
  status.setText(tr("Đang kết nối Wi-Fi…","Connecting to Wi-Fi…"));
  frame.addView(status,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
  setContentView(frame);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  frame.setOnClickListener(v->dismiss());
  setOnDismissListener(d->stopPairing());
 }
 protected void onStart(){
  super.onStart();
  ui.postDelayed(expired,20000);
  try{
   NetworkRequest req=new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
   cm.requestNetwork(req,callback,ui,18000);requested=true;
  }catch(RuntimeException e){ui.post(()->finish(null));}
 }
 protected void onStop(){stopPairing();super.onStop();}
 private void stopPairing(){
  done=true;ui.removeCallbacksAndMessages(null);
  if(requested){requested=false;try{cm.unregisterNetworkCallback(callback);}catch(IllegalArgumentException ignored){}}
  PairServer s=server;if(s!=null)s.close();
 }
 private void finish(String link){
  if(done)return;
  dismiss();
  if(link!=null)accept.accept(link);
  else Toast.makeText(getContext(),started?tr("Phiên QR đã đóng. Thử lại.","QR session closed. Try again."):tr("Kiểm tra Wi-Fi và địa chỉ IPv4","Check Wi-Fi and IPv4"),Toast.LENGTH_LONG).show();
 }
 private void listen(Inet4Address ip){
  try(PairServer s=new PairServer(ip,vi,Album::valid)){
   server=s;if(done)return;
   QrCode qr=s.qr();
   int scale=Math.max(1,(int)(size*.70)/(qr.size+8));
   int side=(qr.size+8)*scale;
   Bitmap b=Bitmap.createBitmap(side,side,Bitmap.Config.RGB_565);
   Canvas c=new Canvas(b);c.drawColor(Color.WHITE);Paint ink=new Paint();
   for(int y=0;y<qr.size;y++)for(int x=0;x<qr.size;x++)if(qr.getModule(x,y))
    c.drawRect((x+4)*scale,(y+4)*scale,(x+5)*scale,(y+5)*scale,ink);
   ui.post(()->{
    if(done)return;
    image.setImageBitmap(b);status.setTranslationY(size*.39f);
    ui.removeCallbacks(expired);
    deadline=SystemClock.elapsedRealtime()+PairServer.WINDOW_MS;
    countdown.run();
   });
   String value=s.receive();
   ui.post(()->finish(value));
  }catch(Exception e){ui.post(()->finish(null));}
 }
}
