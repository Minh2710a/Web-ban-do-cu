package vn.vongmoi.util;

import java.time.Instant;
import java.util.*;
import static vn.vongmoi.model.ApiError.error;

/** Map values and input validation for the existing JSON contract. */
public final class Values {
    private Values() {
    }
    @SuppressWarnings("unchecked") public static Map<String,Object> object(Object o) {
        if(!(o instanceof Map)) throw error(400,"Nội dung phải là JSON object");
        return (Map<String,Object>)o;
    }
    public static Map<String,Object> obj(Object... kv) {
        Map<String,Object> m=new LinkedHashMap<>();
        for(int i=0;i<kv.length;i+=2) m.put(kv[i].toString(),kv[i+1]);
        return m;
    }
    public static String str(Map<String,Object> m,String key) {
        Object v=m.get(key);
        return v instanceof String?(String)v:"";
    }
    public static long number(Map<String,Object> m,String key) {
        Object v=m.get(key);
        return v instanceof Number?((Number)v).longValue():0;
    }
    public static String text(Map<String,Object> b,String key,int min,int max) {
        String s=str(b,key).trim();
        if(s.length()<min || s.length()>max) throw error(400,"Trường "+key+" cần từ "+min+" đến "+max+" ký tự");
        return s;
    }
    public static long integer(Map<String,Object> b,String key,long min,long max) {
        Object v=b.get(key);
        if(!(v instanceof Number) || ((Number)v).doubleValue()!=((Number)v).longValue() || ((Number)v).longValue()<min || ((Number)v).longValue()>max) throw error(400,"Giá trị "+key+" không hợp lệ");
        return ((Number)v).longValue();
    }
    public static String choice(Map<String,Object> b,String key,String... values) {
        String s=str(b,key);
        if(!Arrays.asList(values).contains(s)) throw error(400,"Giá trị "+key+" không hợp lệ");
        return s;
    }
    public static String location(Map<String,Object> b) {
        return choice(b,"location","TP. Hồ Chí Minh","Hà Nội","Đà Nẵng","Hải Phòng","Cần Thơ","Bình Dương","Đồng Nai","Khác");
    }
    public static String email(Map<String,Object> b) {
        String s=text(b,"email",5,254).toLowerCase(Locale.ROOT);
        if(!s.matches("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")) throw error(400,"Email không hợp lệ");
        return s;
    }
    public static String now() {
        return Instant.now().toString();
    }
    public static String id() {
        return UUID.randomUUID().toString();
    }
}
