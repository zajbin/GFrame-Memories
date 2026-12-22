package io.github.terry.gframe;
class PlaceTest{
 static void test(Main.Place p,String expected){String got=p.label();if(!expected.equals(got))throw new AssertionError(got);System.out.println("OK "+got);}
 public static void main(String[] args){
  Main.Place p=new Main.Place();
  p.add(null,null,null,null,null,"Tiền Giang",null);test(p,"Tiền Giang");
  p.add("Biển Tân Thành",null,null,"Gò Công",null,"Tiền Giang",null);test(p,"Biển Tân Thành, Gò Công, Tiền Giang");
  p=new Main.Place();
  p.add(null,null,null,null,null,"Đồng Nai","123 Đường A, Phường Tân Mai, Thành phố Biên Hòa, Đồng Nai, Việt Nam");test(p,"Phường Tân Mai, TP. Biên Hòa, Đồng Nai");
  p=new Main.Place();
  p.add(null,null,null,null,null,null,null);test(p,"");
  p.add(null,null,"Phường 1","TP. Đà Lạt","Đà Lạt","Lâm Đồng",null);test(p,"Phường 1, TP. Đà Lạt, Lâm Đồng");
 }
}
