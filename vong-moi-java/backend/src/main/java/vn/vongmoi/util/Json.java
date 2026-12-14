package vn.vongmoi.util;


import java.util.*;

/** Small strict JSON codec; no runtime libraries required. */
public final class Json {
    public static Object parse(String text) {
        Parser p = new Parser(text);
        Object value = p.value(0); p.ws();
        if (p.i != text.length()) throw new IllegalArgumentException("JSON không hợp lệ");
        return value;
    }
    public static String stringify(Object value) {
        if (value == null) return "null";
        if (value instanceof Boolean || value instanceof Number) return value.toString();
        if (value instanceof Map) {
            StringJoiner j = new StringJoiner(",", "{", "}");
            ((Map<?, ?>)value).forEach((k,v) -> j.add(stringify(k.toString()) + ":" + stringify(v)));
            return j.toString();
        }
        if (value instanceof Collection) {
            StringJoiner j = new StringJoiner(",", "[", "]");
            for (Object v : (Collection<?>)value) j.add(stringify(v));
            return j.toString();
        }
        StringBuilder b = new StringBuilder("\"");
        for (char c : value.toString().toCharArray()) {
            switch(c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default: if (c < 32) b.append(String.format("\\u%04x", (int)c)); else b.append(c);
            }
        }
        return b.append('"').toString();
    }
    private static class Parser {
        final String s; int i;
        Parser(String s) { this.s=s; }
        void ws() { while(i<s.length() && " \n\r\t".indexOf(s.charAt(i))>=0) i++; }
        RuntimeException bad() { return new IllegalArgumentException("JSON không hợp lệ tại " + i); }
        Object value(int depth) {
            ws(); if (depth>30 || i>=s.length()) throw bad(); char c=s.charAt(i);
            if(c=='"') return string();
            if(c=='{') {
                i++; Map<String,Object> m=new LinkedHashMap<>(); ws(); if(take('}')) return m;
                do { ws(); if(i>=s.length() || s.charAt(i)!='"') throw bad(); String k=string(); ws(); if(!take(':') || m.containsKey(k)) throw bad(); m.put(k,value(depth+1)); ws(); if(take('}')) return m; } while(take(',')); throw bad();
            }
            if(c=='[') {
                i++; List<Object> a=new ArrayList<>(); ws(); if(take(']')) return a;
                do { a.add(value(depth+1)); ws(); if(take(']')) return a; } while(take(',')); throw bad();
            }
            for(String lit: new String[]{"true","false","null"}) if(s.startsWith(lit,i)) { i+=lit.length(); return lit.equals("null") ? null : lit.equals("true"); }
            int start=i; if(take('-') && i>=s.length()) throw bad();
            if(!take('0')) { if(i>=s.length() || s.charAt(i)<'1' || s.charAt(i)>'9') throw bad(); while(i<s.length() && Character.isDigit(s.charAt(i))) i++; }
            if(take('.')) { int n=i; while(i<s.length() && Character.isDigit(s.charAt(i))) i++; if(i==n) throw bad(); }
            if(take('e') || take('E')) { if(!take('+')) take('-'); int n=i; while(i<s.length() && Character.isDigit(s.charAt(i))) i++; if(n==i) throw bad(); }
            try { String n=s.substring(start,i); if(n.contains(".") || n.contains("e") || n.contains("E")) { double d=Double.parseDouble(n); if(!Double.isFinite(d)) throw bad(); return d; } return Long.parseLong(n); } catch(NumberFormatException ex) { throw bad(); }
        }
        boolean take(char c) { if(i<s.length() && s.charAt(i)==c) { i++; return true; } return false; }
        String string() {
            if(!take('"')) throw bad(); StringBuilder b=new StringBuilder();
            while(i<s.length()) {
                char c=s.charAt(i++); if(c=='"') return b.toString(); if(c<32) throw bad();
                if(c=='\\') { if(i>=s.length()) throw bad(); c=s.charAt(i++); switch(c) {
                    case '"': case '\\': case '/': b.append(c); break;
                    case 'n': b.append('\n'); break; case 'r': b.append('\r'); break; case 't': b.append('\t'); break;
                    case 'b': b.append('\b'); break; case 'f': b.append('\f'); break;
                    case 'u': if(i+4>s.length()) throw bad(); try { b.append((char)Integer.parseInt(s.substring(i,i+4),16)); i+=4; } catch(NumberFormatException e) { throw bad(); } break;
                    default: throw bad();
                }} else b.append(c);
            } throw bad();
        }
    }
}
