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
  p=new Main.Place();
  p.add("123","Đường Nguyễn Ái Quốc","Khu phố 2",null,"Tỉnh Đồng Nai","Phường Trấn Biên",true);
  check(p,"Đường Nguyễn Ái Quốc, Phường Trấn Biên, Tỉnh Đồng Nai");
  p.add("Công viên A",null,null,null,null,"",true);
  check(p,"Công viên A, Đường Nguyễn Ái Quốc, Phường Trấn Biên, Tỉnh Đồng Nai");
  if(!p.grouped(p.adminLabel()).equals("Công viên A, Đường Nguyễn Ái Quốc\nPhường Trấn Biên, Tỉnh Đồng Nai"))throw new AssertionError();
  p=new Main.Place();
  p.add(null,"Unnamed Road","Ấp 3",null,"Tỉnh A","Xã B",true);
  check(p,"Ấp 3, Xã B, Tỉnh A");
  if(!p.detail("Ấp 3, Xã B").isEmpty())throw new AssertionError();
  p=new Main.Place();
  p.part("Phường A");p.part("Tỉnh B");
  if(!p.missingDetail("Phường A, Tỉnh B"))throw new AssertionError();
  p.part("123/4 Đường Nguyễn Huệ");
  check(p,"Đường Nguyễn Huệ, Phường A, Tỉnh B");
  if(p.missingDetail("Phường A, Tỉnh B"))throw new AssertionError();
  System.out.println("PASS: POI, ward, province, historical districts, empty");
 }
}
