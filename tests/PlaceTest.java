package io.github.terry.gframe;
class PlaceTest {
 static void check(Main.Place p,String value){if(!p.label().equals(value))throw new AssertionError(p.label());}
 public static void main(String[] args){
  Main.Place p=new Main.Place();
  p.add("Chợ Bến Thành",null,"Phường Bến Thành","Quận 1","TP. Hồ Chí Minh","Quận 1, District 1",true);
  check(p,"Chợ Bến Thành, Phường Bến Thành, TP. Hồ Chí Minh");
  p=new Main.Place();
  p.add(null,null,"Huyện Gò Công Đông","Thị xã Gò Công","Tỉnh Đồng Tháp","Xã Tân Điền, Huyện Gò Công Đông (cũ)",true);
  check(p,"Xã Tân Điền, Tỉnh Đồng Tháp");
  p=new Main.Place();p.add(null,null,null,null,null,"",true);check(p,"");
  System.out.println("PASS: POI, ward, province, historical districts, empty");
 }
}
