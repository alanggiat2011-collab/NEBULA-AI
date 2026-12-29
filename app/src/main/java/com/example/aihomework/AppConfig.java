package com.example.aihomework;

/** Public endpoints only. Never put Gemini or Supabase service secrets in the Android app. */
public final class AppConfig {
    private AppConfig() { }
    public static final String WORKER_BASE_URL = "https://YOUR-NEBULA-WORKER.workers.dev";
    /** Public GetKey landing page; Admin is intentionally hosted separately and is not linked here. */
    public static final String GETKEY_URL = "https://nebula-getkey.pages.dev";
    public static final int NETWORK_TIMEOUT_MS = 120000;
}
