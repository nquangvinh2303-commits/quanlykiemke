package com.example.quanlykiemke;

import android.content.Context;
import android.content.SharedPreferences;

/** Lưu thông tin người dùng đang đăng nhập. */
public final class Session {

    private static final String PREF = "session";

    private Session() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static void login(Context c, int userId, String username,
                             String fullName, String role) {
        prefs(c).edit()
                .putInt("userId", userId)
                .putString("username", username)
                .putString("fullName", fullName)
                .putString("role", role)
                .apply();
    }

    public static void logout(Context c) {
        prefs(c).edit().clear().apply();
    }

    public static boolean isLoggedIn(Context c) {
        return prefs(c).getInt("userId", 0) > 0;
    }

    public static int userId(Context c) {
        return prefs(c).getInt("userId", 0);
    }

    public static String displayName(Context c) {
        String full = prefs(c).getString("fullName", "");
        if (full != null && !full.trim().isEmpty()) return full;
        return prefs(c).getString("username", "");
    }

    public static boolean isAdmin(Context c) {
        return "admin".equals(prefs(c).getString("role", "staff"));
    }
}
