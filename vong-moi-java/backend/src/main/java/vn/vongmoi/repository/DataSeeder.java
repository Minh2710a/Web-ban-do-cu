package vn.vongmoi.repository;

import java.time.Instant;
import java.util.*;
import static vn.vongmoi.config.AppConfig.env;
import static vn.vongmoi.model.ApiError.error;
import static vn.vongmoi.util.Values.*;
import static vn.vongmoi.util.Passwords.passwordHash;

/** Initial data and one-time demo upgrades; never called by HTTP controllers. */
final class DataSeeder {
    private Map<String,Object> data;
    private final boolean demo;

    DataSeeder(Map<String,Object> data, boolean demo) {
        this.data = data;
        this.demo = demo;
    }
    public Map<String,Object> initializeData() throws Exception {
        data=obj("schema",1,"demo",demo);
        for(String table:new String[] {
            "users","listings","favorites","conversations","messages","reviews","reports"
        }) data.put(table,new ArrayList<Map<String,Object>>());
        if(demo) seed();
        else {
            String email=env("ADMIN_EMAIL","").trim().toLowerCase(Locale.ROOT),pass=env("ADMIN_PASSWORD","");
            if(!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || pass.length()<12) throw new IllegalStateException("Lần chạy production đầu tiên cần ADMIN_EMAIL và ADMIN_PASSWORD tối thiểu 12 ký tự.");
            rows("users").add(user("admin","Quản trị viên",email,pass,"admin"));
        }
        return data;
    }
    public boolean seedDemoChats() {
        if(number(data,"demoChatVersion")>=1) return false;
        for(String[] u:new String[][] {
            {
                "demo","Bạn mới"
            }, {
                "minh","Minh Anh"
            }, {
                "linh","Linh Nguyễn"
            }, {
                "nam","Hoàng Nam"
            }
        }) {
            if(rows("users").stream().noneMatch(row->str(row,"id").equals(u[0]))) rows("users").add(user(u[0],u[1],u[0]+"@vongmoi.vn","Demo@123","user"));
        }
        seedChat("demo-chat-minh","demo","minh","p1",new String[] {
            "Chào Minh Anh, máy Fujifilm còn không bạn? Mình mới tập chụp ảnh.","Chào bạn! Máy còn nhé. Mình có kèm pin, sạc và lens kit, bạn có thể thử trực tiếp.","Cuối tuần mình ghé Bình Thạnh xem máy được không?","Được bạn nhé. Bạn nhắn mình giờ phù hợp, mình sắp xếp mang máy ra quán cà phê."
        });
        seedChat("demo-chat-linh","demo","linh","p2",new String[] {
            "Chào Linh, ghế gỗ sồi còn không? Mình muốn đặt ở góc đọc sách.","Ghế còn bạn nhé, đệm sạch và khung rất chắc. Mình nhượng lại vì chuyển nhà.","Ghế có tháo rời để chở bằng xe máy được không?","Bạn nên dùng xe chở hàng nhỏ nhé. Mình sẽ gửi kích thước để bạn sắp xếp trước."
        });
        seedChat("demo-chat-nam","demo","nam","p3",new String[] {
            "Chào Nam, tai nghe Sony của bạn pin còn tốt không?","Chào bạn, pin dùng khoảng 25 giờ. Đệm tai vừa thay nên đeo khá thoải mái.","Mình có thể thử chống ồn khi đến xem không?","Được chứ! Bạn mang điện thoại theo để kết nối và thử trước khi quyết định nhé."
        });
        seedChat("demo-chat-balo","minh","demo","p10",new String[] {
            "Chào bạn, balo canvas có đựng vừa laptop 14 inch không?","Có nhé Minh Anh, ngăn laptop vừa máy 14 inch, khóa kéo còn tốt.","Mình quan tâm. Bạn cho mình hẹn xem balo cuối tuần nhé.","Được bạn, mình sẽ chuẩn bị balo để bạn kiểm tra trực tiếp."
        });
        data.put("demoChatVersion",1);
        return true;
    }
    private void seedChat(String chatId,String buyer,String seller,String listingId,String[] texts) {
        if(rows("listings").stream().noneMatch(l->str(l,"id").equals(listingId) && str(l,"sellerId").equals(seller) && str(l,"status").equals("approved"))) return;
        if(rows("conversations").stream().anyMatch(c->str(c,"id").equals(chatId) || (str(c,"buyerId").equals(buyer) && str(c,"listingId").equals(listingId) && str(c,"offerId").isEmpty()))) return;
        Instant start=Instant.now().minusSeconds(3600);
        rows("conversations").add(obj("id",chatId,"buyerId",buyer,"sellerId",seller,"listingId",listingId,"offerId","","status","open","created",start.toString()));
        for(int i=0;i<texts.length;i++) rows("messages").add(obj("id",chatId+"-"+i,"conversationId",chatId,"senderId",i%2==0?buyer:seller,"text",texts[i],"created",start.plusSeconds(i*90L).toString()));
    }
    private Map<String,Object> user(String id,String name,String email,String password,String role) {
        return obj("id",id,"name",name,"email",email,"password",passwordHash(password),"role",role,"verified",true,"blocked",false,"created",now());
    }
    private void seed() {
        rows("users").add(user("admin","Quản trị viên","admin@vongmoi.vn","Admin@123","admin"));
        rows("users").add(user("demo","Bạn mới","demo@vongmoi.vn","Demo@123","user"));
        rows("users").add(user("minh","Minh Anh","minh@vongmoi.vn","Demo@123","user"));
        rows("users").add(user("linh","Linh Nguyễn","linh@vongmoi.vn","Demo@123","user"));
        rows("users").add(user("nam","Hoàng Nam","nam@vongmoi.vn","Demo@123","user"));
        seedListing("p1","minh","Máy ảnh Fujifilm X-T20 + lens kit","electronics",6800000,92,"TP. Hồ Chí Minh","both","photo-1516035069371-29a1b244cc32","Máy ảnh hoạt động tốt, màu ảnh đẹp, phù hợp cho người mới tập chụp. Ngoại hình có vài vết xước nhỏ. Kèm pin, sạc và dây đeo. Có thể xem máy trực tiếp tại Bình Thạnh.");
        seedListing("p2","linh","Ghế thư giãn gỗ sồi phong cách Bắc Âu","furniture",1250000,95,"TP. Hồ Chí Minh","sell","photo-1567538096630-e0c55bd6374c","Ghế gỗ sồi chắc chắn, đệm êm. Mình chuyển nhà nên cần tìm chủ mới. Đã vệ sinh sạch, không mối mọt. Người mua tự vận chuyển.");
        seedListing("p3","nam","Tai nghe Sony WH-1000XM4","electronics",2300000,90,"Hà Nội","both","photo-1546435770-a3e426bf472b","Tai nghe chống ồn còn dùng tốt, pin khoảng 25 giờ. Đệm tai vừa thay. Có hộp và cáp sạc. Sẵn sàng đổi lấy bàn phím cơ tương đương.");
        seedListing("p4","minh","Bộ sách cho những ngày chậm lại","books",180000,98,"Đà Nẵng","exchange","photo-1544947950-fa07a98d237f","Bộ 4 cuốn sách tản văn và lối sống, đã đọc một lần. Không ghi chú, không rách. Muốn đổi lấy sách văn học hoặc sách thiết kế.");
        seedListing("p5","linh","Đèn bàn làm việc phong cách tối giản","home",350000,95,"TP. Hồ Chí Minh","sell","photo-1507473885765-e6ed057f782c","Đèn bàn ánh sáng ấm, phù hợp bàn làm việc hoặc đầu giường. Dây và công tắc nguyên vẹn. Dùng khoảng 6 tháng.");
        seedListing("p6","nam","Giày Converse Chuck 70 màu kem","fashion",650000,88,"Hà Nội","both","photo-1525966222134-fcfa99b8ae77","Giày size 38, chính chủ sử dụng. Đế còn tốt, đã giặt sạch. Có thể xem trực tiếp trước khi quyết định mua.");
        seedListing("p7","minh","Xe đạp thành phố — cùng bạn dạo phố","sports",1900000,85,"Đà Nẵng","sell","photo-1485965120184-e220f721d03e","Xe đạp khung nhẹ, phanh và bộ truyền động vừa bảo dưỡng. Phù hợp chiều cao 1m60–1m75. Có giỏ và chân chống.");
        seedListing("p8","linh","Chậu cây Monstera cho góc nhà xanh","home",220000,100,"TP. Hồ Chí Minh","both","photo-1501004318641-b39e6451bec6","Cây khỏe, lá xanh, tặng kèm chậu. Cần ánh sáng gián tiếp và tưới 1–2 lần mỗi tuần. Đổi được lấy chậu cây nhỏ khác.");
        seedListing("p9","nam","Bàn phím cơ không dây gọn nhẹ","electronics",780000,94,"Hà Nội","both","photo-1587829741301-dc798b83add3","Bàn phím layout nhỏ gọn, kết nối Bluetooth và USB. Mọi phím hoạt động tốt. Kèm cáp và dụng cụ tháo keycap.");
        seedListing("p10","demo","Balo canvas đi học màu nâu","fashion",240000,90,"TP. Hồ Chí Minh","both","photo-1553062407-98eeb64c6a62","Balo vải canvas bền, ngăn đựng laptop 14 inch. Đã vệ sinh sạch, khóa kéo tốt. Có thể trao đổi sách hoặc đồ trang trí.");
        seedListing("p11","linh","Bộ ly gốm thủ công màu đất","home",180000,98,"Đà Nẵng","sell","photo-1514228742587-6b1558fcca3d","Bộ 2 ly gốm men mờ, không sứt mẻ. Ít dùng nên muốn nhượng lại cho người yêu gốm. Đóng gói cẩn thận khi giao.");
        seedListing("p12","minh","Sách ảnh và cảm hứng thiết kế","books",150000,96,"Hà Nội","exchange","photo-1491841550275-ad7854e35ca6","Sách ảnh bìa cứng, giấy đẹp, giữ gìn cẩn thận. Mong trao đổi cùng người yêu thiết kế. Có thể hẹn tại quán cà phê.");
        Map<String,Object> pending=new LinkedHashMap<>(find("listings","p5"));
        pending.put("id","pending-demo");
        pending.put("title","Đèn đọc sách để bàn — chờ kiểm duyệt");
        pending.put("status","pending");
        rows("listings").add(pending);
    }
    private void seedListing(String id,String seller,String title,String category,long price,int condition,String location,String mode,String photo,String description) {
        rows("listings").add(obj("id",id,"sellerId",seller,"title",title,"category",category,"price",price,"condition",condition,"location",location,"mode",mode,"description",description,"images",new ArrayList<>(Arrays.asList("https://images.unsplash.com/"+photo+"?auto=format&fit=crop&w=800&q=85")),"status","approved","created",Instant.now().minusSeconds(rows("listings").size()*1800L).toString()));
    }
    @SuppressWarnings("unchecked")
    private List<Map<String,Object>> rows(String table) {
        return (List<Map<String,Object>>)data.get(table);
    }
    private Map<String,Object> find(String table,String id) {
        return rows(table).stream().filter(v->str(v,"id").equals(id)).findFirst().orElseThrow(()->error(404,"Không tìm thấy dữ liệu"));
    }
}
