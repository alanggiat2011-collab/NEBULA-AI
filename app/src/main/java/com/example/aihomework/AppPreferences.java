package com.example.aihomework;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;

/** Cấu hình model máy chủ và tùy chọn ứng dụng (tương thích Java 7). */
public class AppPreferences {
    public static final String DEFAULT_MODEL = "server-managed";

    private final SharedPreferences sp;

    public AppPreferences(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("ai_homework_prefs", Context.MODE_PRIVATE);
        // The updated app proxies AI through the Worker. Remove any old client-side key.
        sp.edit().remove("api_key").putString("model", DEFAULT_MODEL).apply();
        String savedModel = sp.getString("model", "");
        if (savedModel == null || savedModel.trim().length() == 0
                || savedModel.trim().toLowerCase().startsWith("openrouter/")
                || savedModel.trim().toLowerCase().startsWith("groq/")) {
            sp.edit().putString("model", DEFAULT_MODEL).apply();
        }
    }

    /** Compatibility shim for old homework flow; the key is no longer stored on device. */
    public String getApiKey() { return ""; }

    /** Ignored intentionally: Gemini credentials are configured only on Cloudflare Worker. */
    public void setApiKey(String ignored) { sp.edit().remove("api_key").apply(); }

    public void clearApiKey() {
        sp.edit().remove("api_key").apply();
    }

    /** The model is selected by the Worker environment, never by the APK. */
    public String getModel() {
        return DEFAULT_MODEL;
    }

    public void setModel(String m) {
        // Kept for compatibility with old screens; the backend selects the live model.
        sp.edit().putString("model", DEFAULT_MODEL).apply();
    }

    public String getModelsCache() {
        return sp.getString("models_cache", "");
    }

    public void setModelsCache(String s) {
        sp.edit().putString("models_cache", s).apply();
    }

    public boolean isZoom() {
        return sp.getBoolean("zoom", true);
    }

    public void setZoom(boolean v) {
        sp.edit().putBoolean("zoom", v).apply();
    }

    public boolean isHighlight() {
        return sp.getBoolean("highlight", true);
    }

    public void setHighlight(boolean v) {
        sp.edit().putBoolean("highlight", v).apply();
    }

    public int getPanelAlpha() {
        return sp.getInt("panel_alpha", 94);
    }

    public void setPanelAlpha(int v) {
        sp.edit().putInt("panel_alpha", v).apply();
    }

    public int getPanelW() {
        return sp.getInt("panel_w", 300);
    }

    public int getPanelH() {
        return sp.getInt("panel_h", 360);
    }

    public void setPanelSize(int wDp, int hDp) {
        sp.edit().putInt("panel_w", wDp).putInt("panel_h", hDp).apply();
    }

    public int getMarkColor() {
        return sp.getInt("mark_color", 0xFF22C55E);
    }

    public void setMarkColor(int c) {
        sp.edit().putInt("mark_color", c).apply();
    }

    public boolean isFloatingEnabled() {
        return sp.getBoolean("floating", false);
    }

    public void setFloatingEnabled(boolean v) {
        sp.edit().putBoolean("floating", v).apply();
    }

    public int getInt(String k, int d) {
        return sp.getInt(k, d);
    }

    public void putInt(String k, int v) {
        sp.edit().putInt(k, v).apply();
    }
}

