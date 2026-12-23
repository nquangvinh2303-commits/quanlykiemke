package com.example.quanlykiemke;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/** Băm mật khẩu SHA-256 kèm salt ngẫu nhiên. Định dạng lưu: salt:hash (hex). */
public final class PasswordUtil {

    private PasswordUtil() {
    }

    public static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltHex = toHex(salt);
        return saltHex + ":" + sha256(saltHex + password);
    }

    public static boolean verify(String password, String stored) {
        if (stored == null) return false;
        int idx = stored.indexOf(':');
        if (idx <= 0) {
            // Dữ liệu cũ chưa băm
            return stored.equals(password);
        }
        String saltHex = stored.substring(0, idx);
        String expected = stored.substring(idx + 1);
        return expected.equals(sha256(saltHex + password));
    }

    private static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String toHex(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (byte b : data) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
