import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.geom.*;
import javax.imageio.ImageIO;
import java.io.*;
import static java.lang.Math.*;
class Orbit {
 public static void main(String[] args)throws Exception{
  for(int n=0;n<120;n++){
   BufferedImage b=new BufferedImage(360,360,BufferedImage.TYPE_INT_RGB);Graphics2D g=b.createGraphics();
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   g.setPaint(new RadialGradientPaint(180,180,192,new float[]{0,1},new Color[]{new Color(0x123c52),new Color(0x01040e)}));g.fillRect(0,0,360,360);
   double t=n*PI/60;
   for(int i=0;i<155;i++){double x=(i*159.3+n*.4*(1+i%4))%360,y=(i*i*7.71)%360;
    g.setColor(new Color(173,239,255,(int)(80+70*cos(t+i))));g.fill(new Ellipse2D.Double(x,y,1+i%2,1+i%2));}
   for(int j=0;j<3;j++){
    g.setColor(new Color(130,232,255,52));g.drawOval(29+j*8,29+j*8,302-j*16,302-j*16);
    for(int i=64;i>=0;i--){
     double a=t*(j==1?-2:1)+j*2.094-i*.022*(j==1?-1:1),r=151-8*j,x=180+r*cos(a),y=180+r*sin(a);
     Color c=new Color(new int[]{0x95ff18,0x00efff,0xffac54}[j]);g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),255-3*i));
     double s=7-i*.095;if(i==0)s=10;g.fill(new Ellipse2D.Double(x-s,y-s,s*2,s*2));
    }
   }
   g.translate(180,180);g.rotate(-.32);
   g.setPaint(new RadialGradientPaint(-24,-32,94,new float[]{0,.55f,1},new Color[]{new Color(0xd6ffbe),new Color(0x00d9cf),new Color(0x032745)}));
   g.fillOval(-63,-63,126,126);g.setClip(new Ellipse2D.Double(-63,-63,126,126));
   for(int i=-62;i<=62;i+=3){g.setColor(new Color(0,36,71,82));g.drawLine(-64,i,64,i+(int)(7*cos(t*2+i*.08)));}
   g.setClip(null);g.setStroke(new BasicStroke(4));g.setColor(new Color(0xb5fff3));g.drawArc(-109,-21,218,42,165,210);
   int x=(int)(109*cos(t*3)),y=(int)(21*sin(t*3));if(y>=0||abs(x)>63){g.setColor(Color.WHITE);g.fillOval(x-6,y-6,12,12);}
   g.dispose();ImageIO.write(b,"png",new File(String.format("frames/%03d.png",n)));
  }
 }
}
