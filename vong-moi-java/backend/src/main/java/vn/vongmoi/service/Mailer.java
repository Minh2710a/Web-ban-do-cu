package vn.vongmoi.service;


import javax.net.ssl.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** SMTP over authenticated TLS; all credentials supplied via environment. */
public final class Mailer {
    private static String env(String k, String fallback) { return System.getenv().getOrDefault(k,fallback); }
    public static boolean configured() { return !env("SMTP_HOST","").isEmpty() && !env("SMTP_FROM","").isEmpty(); }
    public static void sendVerification(String recipient, String code) throws IOException {
        String host=env("SMTP_HOST",""); int port=Integer.parseInt(env("SMTP_PORT","587"));
        Socket socket=new Socket(); socket.connect(new InetSocketAddress(host,port),8000); socket.setSoTimeout(8000);
        try {
            if(port==465) socket=tls(socket,host,port);
            Channel channel=new Channel(socket); channel.expect(220); channel.command("EHLO vongmoi.local",250);
            if(port!=465) { channel.command("STARTTLS",220); socket=tls(socket,host,port); channel=new Channel(socket); channel.command("EHLO vongmoi.local",250); }
            String user=env("SMTP_USER","");
            if(!user.isEmpty()) { channel.command("AUTH LOGIN",334); channel.command(b64(user),334); channel.command(b64(env("SMTP_PASSWORD","")),235); }
            String from=env("SMTP_FROM","");
            if(!from.matches("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+")) throw new IOException("SMTP_FROM không hợp lệ");
            channel.command("MAIL FROM:<"+from+">",250); channel.command("RCPT TO:<"+recipient+">",250); channel.command("DATA",354);
            channel.writer.write("From: Vong Moi <"+from+">\r\nTo: <"+recipient+">\r\nSubject: Vong Moi - Xac thuc tai khoan\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n"+b64("Mã xác thực Vòng Mới của bạn: "+code+"\nMã có hiệu lực 15 phút. Không chia sẻ mã này với người khác.")+"\r\n.\r\n");
            channel.writer.flush(); channel.expect(250); channel.command("QUIT",221);
        } finally { socket.close(); }
    }
    private static String b64(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    private static SSLSocket tls(Socket s,String host,int port) throws IOException {
        SSLSocket secure=(SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(s,host,port,true);
        SSLParameters params=secure.getSSLParameters(); params.setEndpointIdentificationAlgorithm("HTTPS"); secure.setSSLParameters(params); secure.setSoTimeout(8000); secure.startHandshake(); return secure;
    }
    private static class Channel {
        final BufferedReader reader; final BufferedWriter writer;
        Channel(Socket s) throws IOException { reader=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.US_ASCII)); writer=new BufferedWriter(new OutputStreamWriter(s.getOutputStream(),StandardCharsets.UTF_8)); }
        void command(String text,int code) throws IOException { writer.write(text+"\r\n"); writer.flush(); expect(code); }
        void expect(int expected) throws IOException { String line; int count=0; do { line=reader.readLine(); if(line==null || line.length()<3 || ++count>100) throw new IOException("Phản hồi SMTP không hợp lệ"); if(!line.startsWith(String.valueOf(expected))) throw new IOException("SMTP từ chối yêu cầu ("+line.substring(0,3)+")"); } while(line.length()>3 && line.charAt(3)=='-'); }
    }
}
