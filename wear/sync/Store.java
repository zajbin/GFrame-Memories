package io.github.terry.gframe;
import java.io.*;
final class Store {
 final File dir,state;
 long head=0; int count=0,left=100;
 Store(File dir){
 this.dir=dir;dir.mkdirs();state=new File(dir,"state");
 try(DataInputStream in=new DataInputStream(new FileInputStream(state))){
 long h=in.readLong();int n=in.readInt(),l=in.readInt();
 if(h>=0&&n>=0&&n<=110&&l>=0&&l<=100&&l+n<=110){head=h;count=n;left=l;}
 }catch(IOException ignored){}
 }
 File at(long i){return new File(dir,(i%110)+".jpg");}
 File current(){return count==0?null:at(head);}
 void save(long h,int n,int l)throws IOException{
 File tmp=new File(dir,"state.tmp");
 try(DataOutputStream out=new DataOutputStream(new FileOutputStream(tmp))){out.writeLong(h);out.writeInt(n);out.writeInt(l);}
 if(!tmp.renameTo(state))throw new IOException();
 head=h;count=n;left=l;
 }
 void put(byte[] bytes)throws IOException{
 if(left==0||count>=110)throw new IOException();
 File tmp=new File(dir,"photo.tmp");
 try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);}
 if(!tmp.renameTo(at(head+count)))throw new IOException();
 save(head,count+1,left-1);
 }
 boolean next()throws IOException{
 if(count<=1)return false;
 File old=current();int n=count-1;
 save(head+1,n,(n<=10&&left==0)?100:left);old.delete();return true;
 }
 boolean identical(){
  File a=current(),b=at(head+1);
  if(a.length()!=b.length())return false;
  try(InputStream x=new BufferedInputStream(new FileInputStream(a));InputStream y=new BufferedInputStream(new FileInputStream(b))){
   for(int k;(k=x.read())!=-1;)if(k!=y.read())return false;
   return true;
  }catch(IOException e){return false;}
 }
 void discardNext()throws IOException{
  if(count<2)return;
  if(count>2&&!at(head+count-1).renameTo(at(head+1)))throw new IOException();
  save(head,count-1,count<=11&&left==0?100:left);
 }
 void wipe(){File[] files=dir.listFiles();if(files!=null)for(File f:files)f.delete();head=0;count=0;left=100;}
}
