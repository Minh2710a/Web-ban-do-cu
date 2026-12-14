package vn.vongmoi.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import vn.vongmoi.config.AppConfig;
import vn.vongmoi.model.RequestContext;
import vn.vongmoi.repository.ApplicationRepository;
import static vn.vongmoi.model.ApiError.error;
import static vn.vongmoi.util.Values.*;
import static vn.vongmoi.util.Passwords.*;

/** Marketplace rules, authorization and in-memory sessions in one application. */
@Service
public final class MarketplaceService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final ApplicationRepository repository;
    private final boolean demo;
    private final Map<String,Session> sessions = new HashMap<>();
    private final Map<String,List<Long>> attempts = new HashMap<>();

    public MarketplaceService(ApplicationRepository repository, AppConfig config) {
        this.repository = repository;
        this.demo = config.demo;
    }

    // All operations, including session changes, share the repository lock.
    public Object inTransaction(boolean write, ApplicationRepository.Operation operation) throws Exception {
        return repository.transaction(write, operation);
    }

    public Object logout(RequestContext request) {
        sessions.remove(request.sessionToken);
        request.responseSessionToken = "";
        return obj("ok", true);
    }

    public void requireAdmin(Map<String,Object> user) {
        if (!admin(user)) throw error(403, "Chỉ quản trị viên được truy cập");
    }

    public void requireMember(String conversationId, String uid) {
        if (!member(find("conversations", conversationId), uid)) {
            throw error(403, "Bạn không thuộc cuộc trò chuyện này");
        }
    }

    private List<Map<String,Object>> rows(String table) {
        return repository.rows(table);
    }
    private Map<String,Object> find(String table, String id) {
        return repository.find(table, id);
    }
    public Object register(RequestContext x, Map<String,Object> b) throws Exception {
        String ip=x.clientIp;
        throttle("register:"+ip,12,3600000);
        String name=text(b,"name",2,60),email=email(b),password=text(b,"password",8,128);
        if(!demo && !Mailer.configured()) throw error(503,"Dịch vụ email chưa được cấu hình. Vui lòng liên hệ quản trị viên.");
        if(rows("users").stream().anyMatch(u->str(u,"email").equals(email))) throw error(409,"Email đã được sử dụng");
        String code=String.format("%06d",RANDOM.nextInt(1000000));
        Map<String,Object> user=obj("id",id(),"name",name,"email",email,"password",passwordHash(password),"role","user","verified",false,"blocked",false,"created",now(),"verifyHash",sha(code),"verifyUntil",System.currentTimeMillis()+900000);
        if(Mailer.configured()) {
            try {
                Mailer.sendVerification(email,code);
            } catch(IOException ex) {
                throw error(503,"Chưa gửi được email xác thực. Vui lòng thử lại sau.");
            }
        }
        rows("users").add(user);
        repository.changed();
        return obj("email",email,"developmentCode",demo && !Mailer.configured()?code:null,"message","Vui lòng xác thực email để đăng nhập.");
    }

    public Object verify(RequestContext x, Map<String,Object> b) throws Exception {
        String ip=x.clientIp;
        String email=email(b);
        throttle("verify:"+ip+":"+email,8,900000);
        String code=text(b,"code",6,6);
        Map<String,Object> user=rows("users").stream().filter(u->str(u,"email").equals(email)).findFirst().orElse(null);
        if(user==null || Boolean.TRUE.equals(user.get("verified")) || number(user,"verifyUntil")<System.currentTimeMillis() || !secureEqual(str(user,"verifyHash"),sha(code))) throw error(400,"Mã xác thực không đúng hoặc đã hết hạn");
        user.put("verified",true);
        user.remove("verifyHash");
        user.remove("verifyUntil");
        repository.changed();
        return loginSession(x,user);
    }

    public Object resend(RequestContext x, Map<String,Object> b) throws Exception {
        String ip=x.clientIp;
        String email=email(b);
        throttle("resend:"+ip,4,900000);
        Map<String,Object> user=rows("users").stream().filter(u->str(u,"email").equals(email) && !Boolean.TRUE.equals(u.get("verified"))).findFirst().orElse(null);
        String code=String.format("%06d",RANDOM.nextInt(1000000));
        if(user!=null) {
            if(Mailer.configured()) {
                try {
                    Mailer.sendVerification(email,code);
                } catch(IOException ex) {
                    throw error(503,"Chưa gửi được email. Vui lòng thử lại sau.");
                }
            }
            else if(!demo) throw error(503,"Dịch vụ email chưa được cấu hình");
            user.put("verifyHash",sha(code));
            user.put("verifyUntil",System.currentTimeMillis()+900000);
            repository.changed();
        }
        return obj("message","Nếu tài khoản đang chờ xác thực, mã mới đã được gửi.","developmentCode",demo && !Mailer.configured() && user!=null?code:null);
    }

    public Object login(RequestContext x, Map<String,Object> b) throws Exception {
        String ip=x.clientIp;
        throttle("login:"+ip,30,900000);
        String email=email(b),password=text(b,"password",1,128);
        Map<String,Object> user=rows("users").stream().filter(u->str(u,"email").equals(email)).findFirst().orElse(null);
        if(user==null || !verifyPassword(password,str(user,"password"))) throw error(401,"Email hoặc mật khẩu không đúng");
        if(Boolean.TRUE.equals(user.get("blocked"))) throw error(403,"Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.");
        if(!Boolean.TRUE.equals(user.get("verified"))) throw error(403,"Bạn cần xác thực email trước khi đăng nhập.");
        return loginSession(x,user);
    }

    public Object listing(String listingId, Map<String,Object> me) throws Exception {
        Map<String,Object> l=find("listings",listingId);
        if(!visible(l) && (me==null || (!str(l,"sellerId").equals(str(me,"id")) && !admin(me)))) throw error(404,"Tin đăng không còn khả dụng");
        return obj("listing",listingView(l),"reviews",reviewsFor(str(l,"sellerId")));
    }

    public Object createListing(String uid, Map<String,Object> b) throws Exception {
        throttle("post:"+uid,30,3600000);
        String category=choice(b,"category","electronics","furniture","books","fashion","home","sports"),mode=choice(b,"mode","sell","exchange","both");
        long price=integer(b,"price",0,10000000000L),condition=integer(b,"condition",1,100);
        if(!mode.equals("exchange") && price<1000) throw error(400,"Giá bán tối thiểu là 1.000đ");
        Object raw=b.get("images");
        if(!(raw instanceof List) || ((List<?>)raw).isEmpty() || ((List<?>)raw).size()>4) throw error(400,"Vui lòng thêm từ 1 đến 4 ảnh sản phẩm");
        List<String> images=new ArrayList<>();
        for(Object v:(List<?>)raw) {
            String s=String.valueOf(v);
            if(s.length()>1_400_000 || !s.matches("data:image/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+")) throw error(400,"Ảnh phải là JPG, PNG hoặc WebP, tối đa 1 MB/ảnh");
            byte[] bytes;
            try {
                bytes=Base64.getDecoder().decode(s.substring(s.indexOf(',')+1));
            } catch(Exception e) {
                throw error(400,"Ảnh không hợp lệ");
            }
            if(!validImage(bytes,s)) throw error(400,"Định dạng ảnh không hợp lệ");
            images.add(s);
        }
        Map<String,Object> l=obj("id",id(),"sellerId",uid,"title",text(b,"title",5,120),"description",text(b,"description",20,4000),"category",category,"mode",mode,"price",price,"condition",condition,"location",location(b),"images",images,"status","pending","created",now());
        rows("listings").add(l);
        repository.changed();
        return obj("listing",listingView(l));
    }

    public Object markSold(String uid, String listingId) throws Exception {
        Map<String,Object> l=find("listings",listingId);
        if(!str(l,"sellerId").equals(uid)) throw error(403,"Bạn không sở hữu tin đăng này");
        if(!str(l,"status").equals("approved")) throw error(409,"Chỉ có thể đánh dấu đã bán cho tin đã duyệt");
        l.put("status","sold");
        repository.changed();
        return obj("ok",true);
    }

    public Object toggleFavorite(String uid, String listingId) throws Exception {
        Map<String,Object> listing=find("listings",listingId);
        if(!visible(listing)) throw error(404,"Tin đăng không còn khả dụng");
        boolean removed=rows("favorites").removeIf(f->str(f,"userId").equals(uid) && str(f,"listingId").equals(listingId));
        if(!removed) rows("favorites").add(obj("id",id(),"userId",uid,"listingId",listingId));
        repository.changed();
        return obj("saved",!removed);
    }

    public Object createConversation(String uid, Map<String,Object> b) throws Exception {
        Map<String,Object> l=find("listings",text(b,"listingId",1,80));
        if(!visible(l)) throw error(409,"Sản phẩm không còn được giao dịch");
        if(str(l,"sellerId").equals(uid)) throw error(400,"Đây là tin đăng của bạn");
        String offerId=str(b,"offerId");
        if(!offerId.isEmpty()) {
            if(str(l,"mode").equals("sell")) throw error(400,"Người bán không nhận trao đổi");
            Map<String,Object> offer=find("listings",offerId);
            if(!str(offer,"sellerId").equals(uid) || !visible(offer)) throw error(400,"Sản phẩm trao đổi phải thuộc bạn và đã được duyệt");
        }
        Optional<Map<String,Object>> existing=rows("conversations").stream().filter(c->str(c,"buyerId").equals(uid) && str(c,"listingId").equals(str(l,"id")) && str(c,"offerId").equals(offerId)).findFirst();
        if(existing.isPresent()) return obj("conversation",conversationView(existing.get(),uid));
        Map<String,Object> c=obj("id",id(),"buyerId",uid,"sellerId",str(l,"sellerId"),"listingId",str(l,"id"),"offerId",offerId,"status","open","created",now());
        rows("conversations").add(c);
        repository.changed();
        rows("messages").add(obj("id",id(),"conversationId",str(c,"id"),"senderId",uid,"text",offerId.isEmpty()?"Chào bạn, sản phẩm này còn không ạ?":"Chào bạn, mình muốn trao đổi sản phẩm của mình với món đồ này.","created",now()));
        return obj("conversation",conversationView(c,uid));
    }

    public Object messages(String uid, String conversationId, boolean post, Map<String,Object> b) throws Exception {
        Map<String,Object> c=find("conversations",conversationId);
        if(!member(c,uid)) throw error(403,"Bạn không thuộc cuộc trò chuyện này");
        if(post) {
            throttle("message:"+uid,90,60000);
            Map<String,Object> other=find("users",str(c,uid.equals(str(c,"buyerId"))?"sellerId":"buyerId"));
            if(Boolean.TRUE.equals(other.get("blocked"))) throw error(403,"Người nhận hiện đã bị khóa");
            rows("messages").add(obj("id",id(),"conversationId",conversationId,"senderId",uid,"text",text(b,"text",1,2000),"created",now()));
            repository.changed();
        }
        return obj("messages",rows("messages").stream().filter(m->str(m,"conversationId").equals(conversationId)).collect(Collectors.toList()),"conversation",conversationView(c,uid));
    }

    public Object completeConversation(String uid, String conversationId) throws Exception {
        Map<String,Object> c=find("conversations",conversationId);
        if(!member(c,uid)) throw error(403,"Bạn không thuộc cuộc trò chuyện này");
        if(!uid.equals(str(c,"sellerId"))) throw error(403,"Chỉ người bán được xác nhận giao dịch");
        if(!str(c,"status").equals("open")) throw error(409,"Giao dịch đã được hoàn tất");
        Map<String,Object> l=find("listings",str(c,"listingId"));
        if(!visible(l)) throw error(409,"Sản phẩm không còn khả dụng");
        Map<String,Object> buyer=find("users",str(c,"buyerId"));
        if(Boolean.TRUE.equals(buyer.get("blocked"))) throw error(409,"Tài khoản người mua đã bị khóa");
        if(!str(c,"offerId").isEmpty()) {
            Map<String,Object> offer=find("listings",str(c,"offerId"));
            if(!visible(offer)) throw error(409,"Sản phẩm trao đổi không còn khả dụng");
            offer.put("status","sold");
        }
        l.put("status","sold");
        c.put("status","completed");
        c.put("completedAt",now());
        repository.changed();
        return obj("ok",true);
    }

    public Object createReview(String uid, Map<String,Object> b) throws Exception {
        Map<String,Object> c=find("conversations",text(b,"conversationId",1,80));
        if(!str(c,"buyerId").equals(uid) || !str(c,"status").equals("completed")) throw error(403,"Chỉ người mua được đánh giá sau khi giao dịch hoàn tất");
        if(rows("reviews").stream().anyMatch(r->str(r,"conversationId").equals(str(c,"id")))) throw error(409,"Bạn đã đánh giá giao dịch này");
        rows("reviews").add(obj("id",id(),"conversationId",str(c,"id"),"sellerId",str(c,"sellerId"),"buyerId",uid,"rating",integer(b,"rating",1,5),"comment",text(b,"comment",3,1000),"created",now()));
        repository.changed();
        return obj("ok",true);
    }

    public Object createReport(String uid, Map<String,Object> b) throws Exception {
        throttle("reports:"+uid,10,3600000);
        Map<String,Object> l=find("listings",text(b,"listingId",1,80));
        if(!visible(l)) throw error(404,"Tin đăng không còn khả dụng");
        if(rows("reports").stream().anyMatch(r->str(r,"listingId").equals(str(l,"id")) && str(r,"reporterId").equals(uid) && str(r,"status").equals("open"))) throw error(409,"Bạn đã báo cáo tin này. Quản trị viên đang xem xét.");
        rows("reports").add(obj("id",id(),"listingId",str(l,"id"),"reporterId",uid,"reason",text(b,"reason",5,1000),"status","open","created",now()));
        repository.changed();
        return obj("ok",true);
    }

    public Object moderate(Map<String,Object> me, String resource, String resourceId, Map<String,Object> b) throws Exception {
        requireAdmin(me);
        if(resource.equals("listings")) {
            Map<String,Object> l=find("listings",resourceId);
            if(str(l,"status").equals("sold")) throw error(409,"Không thể kiểm duyệt tin đã giao dịch");
            String status=choice(b,"status","approved","rejected");
            l.put("status",status);
            l.put("reason",status.equals("rejected")?text(b,"reason",5,500):"");
        }
        else if(resource.equals("users")) {
            Map<String,Object> u=find("users",resourceId);
            if(admin(u)) throw error(400,"Không thể khóa tài khoản quản trị viên");
            if(!(b.get("blocked") instanceof Boolean)) throw error(400,"Trạng thái tài khoản không hợp lệ");
            u.put("blocked",b.get("blocked"));
            if(Boolean.TRUE.equals(b.get("blocked"))) sessions.entrySet().removeIf(e->e.getValue().userId.equals(resourceId));
        }
        else if(resource.equals("reports")) {
            Map<String,Object> r=find("reports",resourceId);
            r.put("status",choice(b,"status","resolved","dismissed"));
        }
        else throw error(404,"Không tìm thấy chức năng");
        repository.changed();
        return obj("ok",true);
    }

    public Object me(Map<String,Object> me) {
        return obj("user",me==null?null:publicUser(me),"demo",demo,"emailConfigured",Mailer.configured());
    }

    public Object listings() {
        return obj("listings",rows("listings").stream().filter(this::visible).sorted(Comparator.comparing((Map<String,Object> l)->str(l,"created")).reversed()).map(this::listingView).collect(Collectors.toList()));
    }

    public Object reviews(String sellerId) {
        return obj("reviews",reviewsFor(sellerId));
    }

    public Object mine(String uid) {
        return obj("listings",rows("listings").stream().filter(l->str(l,"sellerId").equals(uid)).map(this::listingView).collect(Collectors.toList()));
    }

    public Object favorites(String uid) {
        return obj("ids",rows("favorites").stream().filter(f->str(f,"userId").equals(uid)).map(f->str(f,"listingId")).collect(Collectors.toList()));
    }

    public Object conversations(String uid) {
        return obj("conversations",rows("conversations").stream().filter(c->member(c,uid)).map(c->conversationView(c,uid)).collect(Collectors.toList()));
    }

    public Object dashboard(Map<String,Object> me) {
        requireAdmin(me);
        return obj("users",rows("users").stream().map(this::publicUser).collect(Collectors.toList()),"listings",rows("listings").stream().map(this::listingView).collect(Collectors.toList()),"reports",rows("reports"),"stats",obj("posts",rows("listings").size(),"users",rows("users").size(),"completed",rows("conversations").stream().filter(c->str(c,"status").equals("completed")).count(),"revenue",0));
    }
    private boolean validImage(byte[] b,String s) {
        if(b.length<12 || b.length>1_048_576) return false;
        if(s.startsWith("data:image/jpeg")) return (b[0]&255)==255 && (b[1]&255)==216 && (b[2]&255)==255;
        if(s.startsWith("data:image/png")) return (b[0]&255)==137 && b[1]==80 && b[2]==78 && b[3]==71 && b[4]==13 && b[5]==10 && b[6]==26 && b[7]==10;
        return new String(b,0,4,StandardCharsets.US_ASCII).equals("RIFF") && new String(b,8,4,StandardCharsets.US_ASCII).equals("WEBP");
    }
    private List<Map<String,Object>> reviewsFor(String sellerId) {
        return rows("reviews").stream().filter(r->str(r,"sellerId").equals(sellerId)).map(r-> {
            Map<String,Object> v=new LinkedHashMap<>(r);
            v.put("buyer",publicUser(find("users",str(r,"buyerId"))));
            return v;
        }).collect(Collectors.toList());
    }
    private Map<String,Object> conversationView(Map<String,Object> c,String uid) {
        Map<String,Object> v=new LinkedHashMap<>(c);
        v.put("listing",listingView(find("listings",str(c,"listingId"))));
        v.put("other",publicUser(find("users",str(c,uid.equals(str(c,"buyerId"))?"sellerId":"buyerId"))));
        if(!str(c,"offerId").isEmpty()) v.put("offer",listingView(find("listings",str(c,"offerId"))));
        List<Map<String,Object>> messages=rows("messages").stream().filter(m->str(m,"conversationId").equals(str(c,"id"))).collect(Collectors.toList());
        v.put("lastMessage",messages.isEmpty()?"":str(messages.get(messages.size()-1),"text"));
        v.put("reviewed",rows("reviews").stream().anyMatch(r->str(r,"conversationId").equals(str(c,"id"))));
        return v;
    }
    private Map<String,Object> listingView(Map<String,Object> l) {
        Map<String,Object> v=new LinkedHashMap<>(l);
        v.put("seller",publicUser(find("users",str(l,"sellerId"))));
        return v;
    }
    private Map<String,Object> publicUser(Map<String,Object> u) {
        List<Map<String,Object>> reviews=rows("reviews").stream().filter(r->str(r,"sellerId").equals(str(u,"id"))).collect(Collectors.toList());
        double rating=reviews.stream().mapToLong(r->number(r,"rating")).average().orElse(0);
        return obj("id",str(u,"id"),"name",str(u,"name"),"role",str(u,"role"),"blocked",u.get("blocked"),"verified",u.get("verified"),"rating",Math.round(rating*10)/10.0,"reviewCount",reviews.size(),"created",u.get("created"));
    }
    private boolean visible(Map<String,Object> l) {
        return str(l,"status").equals("approved") && !Boolean.TRUE.equals(find("users",str(l,"sellerId")).get("blocked"));
    }
    private boolean member(Map<String,Object> c,String uid) {
        return uid.equals(str(c,"buyerId")) || uid.equals(str(c,"sellerId"));
    }
    private static boolean admin(Map<String,Object> u) {
        return str(u,"role").equals("admin");
    }
    public Map<String,Object> current(RequestContext x) {
        long t=System.currentTimeMillis();
        sessions.entrySet().removeIf(e->e.getValue().expires<t);
        Session s=sessions.get(x.sessionToken);
        if(s==null) return null;
        Map<String,Object> u=find("users",s.userId);
        return Boolean.TRUE.equals(u.get("blocked"))?null:u;
    }
    public Map<String,Object> requireUser(Map<String,Object> u) {
        if(u==null) throw error(401,"Vui lòng đăng nhập để tiếp tục");
        return u;
    }
    private Object loginSession(RequestContext x,Map<String,Object> u) {
        sessions.remove(x.sessionToken);
        String token=token();
        sessions.put(token,new Session(str(u,"id"),System.currentTimeMillis()+86400000));
        x.responseSessionToken=token;
        return obj("user",publicUser(u));
    }
    private void throttle(String key,int max,long window) {
        long cutoff=System.currentTimeMillis()-window;
        attempts.entrySet().removeIf(e->e.getValue().isEmpty() || e.getValue().get(e.getValue().size()-1)<System.currentTimeMillis()-3600000);
        List<Long> hits=attempts.computeIfAbsent(key,k->new ArrayList<>());
        hits.removeIf(t->t<cutoff);
        if(hits.size()>=max) throw error(429,"Bạn thao tác quá nhanh. Vui lòng thử lại sau.");
        hits.add(System.currentTimeMillis());
    }
    private static class Session {
        final String userId;
        final long expires;
        Session(String userId, long expires) {
            this.userId = userId;
            this.expires = expires;
        }
    }
}
