package vn.vongmoi.controller;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import vn.vongmoi.config.AppConfig;
import vn.vongmoi.model.ApiError;
import vn.vongmoi.model.RequestContext;
import vn.vongmoi.service.MarketplaceService;
import vn.vongmoi.util.Json;
import static vn.vongmoi.model.ApiError.error;
import static vn.vongmoi.util.Values.*;

/** Spring MVC API boundary; Spring Boot serves the packaged static frontend. */
@RestController
public final class HttpController {
    private final AppConfig config;
    private final MarketplaceService service;

    public HttpController(AppConfig config, MarketplaceService service) {
        this.config = config;
        this.service = service;
    }

    @RequestMapping("/api/**")
    public void handle(HttpServletRequest x, HttpServletResponse response) throws IOException {
        try {
            if(!x.getMethod().equals("GET")) {
                if(!x.getMethod().equals("POST")) throw error(405,"Phương thức không hỗ trợ");
                String origin=x.getHeader("Origin");
                if(origin!=null && !origin.equals("http://"+x.getHeader("Host")) && !origin.equals(config.publicOrigin)) throw error(403,"Nguồn yêu cầu không hợp lệ");
                if(!Optional.ofNullable(x.getHeader("Content-Type")).orElse("").startsWith("application/json")) throw error(415,"Yêu cầu nội dung JSON");
            }
            Map<String,Object> body=x.getMethod().equals("POST") ? object(Json.parse(new String(readLimited(x.getInputStream(),6_000_000),StandardCharsets.UTF_8))) : obj();
            RequestContext request = new RequestContext(x.getRemoteAddr(), cookie(x));
            Object result = service.inTransaction(x.getMethod().equals("POST"), () -> route(x, request, body));
            if (request.responseSessionToken != null) {
                String token = request.responseSessionToken;
                response.addHeader("Set-Cookie", "vm_session=" + token + "; Path=/; HttpOnly; SameSite=Lax; Max-Age="
                    + (token.isEmpty() ? "0" : "86400") + (config.secureCookie ? "; Secure" : ""));
            }
            send(response,200,result);
        } catch(ApiError e) {
            sendJsonError(response,e.status,e.getMessage());
        }
        catch(IllegalArgumentException e) {
            sendJsonError(response,400,"Dữ liệu gửi lên không hợp lệ");
        }
        catch(Exception e) {
            System.err.println("Request failed: "+e.getClass().getSimpleName()+": "+e.getMessage());
            sendJsonError(response,500,"Không thể xử lý yêu cầu. Vui lòng thử lại.");
        }
    }

    private Object route(HttpServletRequest exchange, RequestContext request, Map<String,Object> body) throws Exception {
        String path = exchange.getRequestURI().substring(exchange.getContextPath().length() + 5);
        String[] parts = path.split("/");
        boolean post = exchange.getMethod().equals("POST");
        Map<String,Object> user = service.current(request);

        if (path.equals("me") && !post) return service.me(user);
        if (path.equals("register") && post) return service.register(request, body);
        if (path.equals("verify") && post) return service.verify(request, body);
        if (path.equals("resend") && post) return service.resend(request, body);
        if (path.equals("login") && post) return service.login(request, body);
        if (path.equals("logout") && post) return service.logout(request);
        if (path.equals("listings") && !post) return service.listings();
        if (parts.length == 2 && parts[0].equals("listings") && !post) return service.listing(parts[1], user);
        if (path.equals("reviews") && !post) return service.reviews(query(exchange, "user"));

        user = service.requireUser(user);
        String uid = str(user, "id");
        if (path.equals("listings") && post) return service.createListing(uid, body);
        if (path.equals("mine") && !post) return service.mine(uid);
        if (parts.length == 3 && parts[0].equals("listings") && parts[2].equals("sold") && post) {
            return service.markSold(uid, parts[1]);
        }
        if (path.equals("favorites") && !post) return service.favorites(uid);
        if (parts.length == 2 && parts[0].equals("favorites") && post) return service.toggleFavorite(uid, parts[1]);
        if (path.equals("conversations") && !post) return service.conversations(uid);
        if (path.equals("conversations") && post) return service.createConversation(uid, body);
        if (parts.length == 3 && parts[0].equals("conversations")) {
            service.requireMember(parts[1], uid);
            if (parts[2].equals("messages")) return service.messages(uid, parts[1], post, body);
            if (parts[2].equals("complete") && post) return service.completeConversation(uid, parts[1]);
        }
        if (path.equals("reviews") && post) return service.createReview(uid, body);
        if (path.equals("reports") && post) return service.createReport(uid, body);
        if (parts[0].equals("admin")) {
            service.requireAdmin(user);
            if (parts.length == 1 && !post) return service.dashboard(user);
            if (parts.length == 3 && post) return service.moderate(user, parts[1], parts[2], body);
        }
        throw error(404, "Không tìm thấy chức năng");
    }
    private static byte[] readLimited(InputStream in,int max) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];
        int n;
        while((n=in.read(buf))!=-1) {
            if(out.size()+n>max) throw error(413,"Dung lượng dữ liệu quá lớn");
            out.write(buf,0,n);
        }
        return out.toByteArray();
    }
    private static void send(HttpServletResponse response,int status,Object value) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=utf-8");
        response.getOutputStream().write(Json.stringify(value).getBytes(StandardCharsets.UTF_8));
    }
    private static void sendJsonError(HttpServletResponse response,int status,String message) throws IOException {
        send(response,status,obj("error",message));
    }
    private String cookie(HttpServletRequest x) {
        String c=x.getHeader("Cookie");
        if(c!=null) for(String p:c.split(";")) if(p.trim().startsWith("vm_session=")) return p.trim().substring(11);
        return "";
    }
    private static String query(HttpServletRequest x,String key) {
        String q=x.getQueryString();
        if(q!=null) for(String part:q.split("&")) {
            String[] pair=part.split("=",2);
            if(pair.length==2 && pair[0].equals(key)) return URLDecoder.decode(pair[1],StandardCharsets.UTF_8);
        }
        return "";
    }
}
