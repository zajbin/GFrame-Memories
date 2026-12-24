import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
class Brighten {
 static int gain(int v){return Math.min(255,(v*5+2)/4);}
 public static void main(String[] args)throws Exception{
  if(args.length!=46)throw new AssertionError(args.length);
  for(String path:args){
   File f=new File(path);
   BufferedImage a=ImageIO.read(f),b=new BufferedImage(a.getWidth(),a.getHeight(),BufferedImage.TYPE_INT_ARGB);
   int changed=0;
   for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++){
    int p=a.getRGB(x,y),alpha=p>>>24,r=p>>16&255,g=p>>8&255,h=p&255;
    if(alpha>0&&g>r&&g>32){
     int v=gain(alpha);
     int q=v<<24|(alpha==255?gain(r):r)<<16|(alpha==255?gain(g):g)<<8|(alpha==255?gain(h):h);
     if(q!=p)changed++;
     p=q;
    }
    b.setRGB(x,y,p);
   }
   if(changed==0&&!path.endsWith("h10.png"))throw new AssertionError(path);
   ImageIO.write(b,"png",f);
  }
 }
}
