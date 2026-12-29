package com.example.aihomework;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Legacy-compatible AI facade. All requests go through the authenticated NEBULA Worker. */
public class GroqApiClient {
    public static final String DEFAULT_GEMINI_MODEL = "server-managed";
    public static final ExecutorService IO = Executors.newFixedThreadPool(2);
    public static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static class ApiException extends Exception {
        public final int code;
        public ApiException(int code, String message) { super(message); this.code = code; }
    }

    /** The old key parameter is intentionally ignored; provider keys are server-only. */
    public static String chat(String ignoredKey, String ignoredModel, String system,
                              String userText, String imageB64) throws ApiException {
        try {
            JSONObject result = WorkerApiClient.generate(system, userText, imageB64, DEFAULT_GEMINI_MODEL);
            String answer = result.optString("text", "").trim();
            if (answer.length() == 0) throw new ApiException(-2, "AI trả về nội dung rỗng.");
            return stripCodeFences(answer);
        } catch (WorkerApiClient.ApiException e) {
            throw new ApiException(e.code, e.getMessage());
        }
    }

    /** Multi-turn chat. History items use {role, content}; a system role is an instruction. */
    public static String chatHistory(String ignoredKey, String ignoredModel, JSONArray history) throws ApiException {
        try {
            JSONObject result = WorkerApiClient.chatHistory(history, DEFAULT_GEMINI_MODEL);
            String answer = result.optString("text", "").trim();
            if (answer.length() == 0) throw new ApiException(-2, "AI trả về nội dung rỗng.");
            return stripCodeFences(answer);
        } catch (WorkerApiClient.ApiException e) {
            throw new ApiException(e.code, e.getMessage());
        }
    }

    public static String extractChoiceLetter(String text) {
        if (text == null || text.length() == 0) return "";
        Matcher m = Pattern.compile("(?im)(?:answer|đáp\\s*án|chọn)\\s*[:=]?\\s*[\\\"'`]?([A-F])[\\\"'`]?\\b").matcher(text);
        return m.find() ? m.group(1).toUpperCase(Locale.ROOT) : "";
    }

    private static String stripCodeFences(String text) {
        if (text == null) return "";
        String s = text.trim();
        if (s.startsWith("```json")) s = s.substring(7).trim();
        else if (s.startsWith("```")) s = s.substring(3).trim();
        if (s.endsWith("```")) s = s.substring(0, s.length() - 3).trim();
        return s;
    }
}
