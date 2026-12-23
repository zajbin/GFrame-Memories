package io.github.terry.gframe;
import java.io.*;
import java.util.*;
final class Disk {
 final File dir;
 final String album;
 static Disk owner;
 static class Shot{
  File clip;
  boolean recycled;
  volatile String videoPlace="";
  Sequence.Part continuation,requested;
  final Album.Item item;final PhotoData bytes;final boolean fresh;
  Shot(Album.Item item,PhotoData bytes,boolean fresh){this.item=item;this.bytes=bytes;this.fresh=fresh;}
 }
 Disk(File root,String album){
  this.album=album;dir=new File(root,"frames");
  synchronized(Disk.class){
   owner=this;dir.mkdirs();
   for(File f:files())try(DataInputStream in=new DataInputStream(new FileInputStream(f))){
    if(!album.equals(in.readUTF())||!f.getName().endsWith(".frame"))f.delete();
   }catch(IOException e){f.delete();}
  }
 }
 File[] files(){File[] fs=dir.listFiles();return fs==null?new File[0]:fs;}
 static synchronized void clear(File root){
  owner=null;File[] fs=new File(root,"frames").listFiles();
  if(fs!=null)for(File f:fs)f.delete();
 }
 void save(Shot s){
  synchronized(Disk.class){
   if(owner!=this||!s.fresh)return;
   dir.mkdirs();
   File tmp=new File(dir,"new.tmp");
   try{
    File[] fs=files();Arrays.sort(fs);
    long seq=System.currentTimeMillis();
    for(File f:fs){
     if(!f.getName().endsWith(".frame")){f.delete();continue;}
     try{seq=Math.max(seq,Long.parseLong(f.getName().split("[.]")[0])+1);}catch(NumberFormatException ignored){}
     try(DataInputStream in=new DataInputStream(new FileInputStream(f))){
      in.readUTF();String id=in.readUTF();String url=in.readUTF();
      if(url.equals(s.item.url)||(!id.isEmpty()&&id.equals(s.item.id)))f.delete();
     }catch(IOException e){f.delete();}
    }
    try(DataOutputStream out=new DataOutputStream(new FileOutputStream(tmp))){
     out.writeUTF(album);out.writeUTF(s.item.id);out.writeUTF(s.item.url);out.writeUTF(s.item.day);
     out.writeInt(s.bytes.size);out.write(s.bytes.data,0,s.bytes.size);
    }
    int count=files().length;
    for(File f:fs)if(count>10&&f.exists()&&!f.equals(tmp)&&f.delete())count--;
    if(count<=10)tmp.renameTo(new File(dir,seq+".frame"));
   }catch(IOException ignored){}finally{tmp.delete();}
  }
 }
 Shot find(String exact,String last){
  synchronized(Disk.class){
   if(owner!=this)return null;
   List<File> fs=Arrays.asList(files());Collections.shuffle(fs);
   for(File f:fs)try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
    if(!album.equals(in.readUTF()))continue;
    String id=in.readUTF(),url=in.readUTF(),day=in.readUTF();
    if(exact!=null?!exact.equals(url):url.equals(last))continue;
    int n=in.readInt();if(n<=0||n>PhotoData.LIMIT)throw new IOException();
    return new Shot(new Album.Item(id,url,day),new PhotoData(in,n),false);
   }catch(IOException e){f.delete();}
   return null;
  }
 }
}
