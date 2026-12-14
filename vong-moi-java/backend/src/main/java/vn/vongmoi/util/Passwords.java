package vn.vongmoi.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;

public final class Passwords {
    private static final SecureRandom RANDOM = new SecureRandom();
    private Passwords() {
    }
    public static String token() {
        byte[] b=new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
    public static String sha(String s) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch(Exception e) {
            throw new IllegalStateException(e);
        }
    }
    public static boolean secureEqual(String a,String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));
    }
    public static String passwordHash(String password) {
        byte[] salt=new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt)+":"+derive(password,salt);
    }
    private static String derive(String password,byte[] salt) {
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,210000,256);
        try {
            return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
        } catch(Exception e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }
    public static boolean verifyPassword(String password,String stored) {
        String[] parts=stored.split(":");
        return parts.length==2 && secureEqual(parts[1],derive(password,Base64.getDecoder().decode(parts[0])));
    }
}
