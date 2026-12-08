package com.pmdeveloper.wavetrim;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

public final class AppLang {
    private static final String PREFS = "wavetrim_prefs";
    private static final String KEY_LANG = "app_lang";
    private static final String KEY_DARK = "dark_theme";
    private AppLang() {}
    public static boolean isThai(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_LANG, "");
        if ("th".equals(saved)) return true;
        if ("en".equals(saved)) return false;
        return "th".equalsIgnoreCase(Locale.getDefault().getLanguage());
    }
    public static void toggleLang(Context ctx) {
        boolean next = !isThai(ctx);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANG, next ? "th" : "en").apply();
    }
    public static boolean isDark(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DARK, true);
    }
    public static void toggleDark(Context ctx) {
        boolean next = !isDark(ctx);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK, next).apply();
    }
    public static String t(boolean thai, String th, String en) { return thai ? th : en; }
}
