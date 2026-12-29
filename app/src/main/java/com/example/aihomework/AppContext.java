package com.example.aihomework;

import android.app.Application;
import android.content.Context;

/** Application context holder for the legacy static AI pipeline. */
public class AppContext extends Application {
    private static Context instance;
    @Override public void onCreate() {
        super.onCreate();
        instance = getApplicationContext();
        // Purge API credentials saved by older app versions; all provider secrets now stay server-side.
        getSharedPreferences("ai_homework_prefs", Context.MODE_PRIVATE).edit().remove("api_key").apply();
    }
    public static Context get() {
        if (instance == null) throw new IllegalStateException("Application context is unavailable.");
        return instance;
    }
}
