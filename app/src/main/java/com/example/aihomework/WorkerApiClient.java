package com.example.aihomework;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** All authenticated requests go through Cloudflare Worker. Gemini secrets stay server-side. */
public final class WorkerApiClient {
    private WorkerApiClient() { }
    private static final ExecutorService SYNC = Executors.newSingleThreadExecutor();

    public static class ApiException extends Exception {
        public final int code;
        public ApiException(int code, String message) { super(message); this.code = code; }
    }

    public static JSONObject verifyToken(String token) throws ApiException {
        JSONObject body = new JSONObject();
        try { body.put("token", token); } catch (Exception ignored) { }
        return request("POST", "/auth/verify", body, null, 18000);
    }

    public static JSONObject chatHistory(JSONArray history, String model) throws ApiException {
        JSONObject body = new JSONObject();
        try { body.put("history", history); body.put("model", cleanModel(model)); }
        catch (Exception e) { throw new ApiException(-2, "Không thể tạo yêu cầu chat."); }
        return request("POST", "/ai/chat", body, SessionManager.token(AppContext.get()), AppConfig.NETWORK_TIMEOUT_MS);
    }

    public static JSONObject generate(String system, String user, String imageBase64, String model) throws ApiException {
        return generate(system, user, imageBase64, model, "");
    }

    public static JSONObject generate(String system, String user, String imageBase64, String model, String thinkingLevel) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("system", system == null ? "" : system);
            body.put("user", user == null ? "" : user);
            body.put("imageBase64", imageBase64 == null ? "" : imageBase64);
            body.put("model", cleanModel(model));
            if (thinkingLevel != null && thinkingLevel.length() > 0) body.put("thinkingLevel", thinkingLevel.toLowerCase(java.util.Locale.ROOT));
        } catch (Exception e) { throw new ApiException(-2, "Không thể tạo yêu cầu AI."); }
        return request("POST", "/ai/generate", body, SessionManager.token(AppContext.get()), AppConfig.NETWORK_TIMEOUT_MS);
    }

    private static String cleanModel(String model) {
        if (model == null) return "";
        String value = model.trim();
        return value.length() == 0 || "server-managed".equalsIgnoreCase(value) ? "" : value;
    }

    public static JSONObject request(String method, String path, JSONObject body, String token, int timeout) throws ApiException {
        HttpURLConnection c = null;
        try {
            String base = AppConfig.WORKER_BASE_URL;
            if (base == null || base.indexOf("YOUR-NEBULA-WORKER") >= 0)
                throw new ApiException(-10, "Chưa cấu hình WORKER_BASE_URL trong AppConfig.java.");
            c = (HttpURLConnection) new URL(base.replaceAll("/$", "") + path).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(12000);
            c.setReadTimeout(timeout);
            c.setRequestProperty("Accept", "application/json");
            if (token != null && token.length() > 0) c.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                byte[] bytes = body.toString().getBytes("UTF-8");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(bytes.length);
                OutputStream out = c.getOutputStream(); out.write(bytes); out.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) > 0) data.write(buffer, 0, n);
                in.close();
            }
            JSONObject result = new JSONObject(data.toString("UTF-8"));
            if (code < 200 || code >= 300 || !result.optBoolean("success", code < 400)) {
                String message = result.optString("message", result.optString("error", "Máy chủ từ chối yêu cầu."));
                throw new ApiException(code, message);
            }
            return result;
        } catch (ApiException e) { throw e; }
        catch (Exception e) {
            String m = e.getMessage();
            throw new ApiException(-1, m == null ? "Không thể kết nối NEBULA Worker." : "Lỗi kết nối: " + m);
        } finally { if (c != null) c.disconnect(); }
    }

    public static JSONObject uploadFile(Context context, android.net.Uri uri, String name, String mime) throws ApiException {
        try {
            InputStream in = context.getContentResolver().openInputStream(uri);
            if (in == null) throw new ApiException(-2, "Không đọc được tệp đã chọn.");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) {
                if (out.size() + n > 5 * 1024 * 1024) throw new ApiException(-3, "Tệp vượt quá giới hạn 5 MB.");
                out.write(buf, 0, n);
            }
            in.close();
            String b64 = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
            JSONObject body = new JSONObject();
            body.put("name", name); body.put("mime", mime == null ? "application/octet-stream" : mime); body.put("base64", b64);
            return request("POST", "/files/upload", body, SessionManager.token(context), 45000);
        } catch (ApiException e) { throw e; }
        catch (Exception e) { throw new ApiException(-2, "Không thể tải tệp lên: " + e.getMessage()); }
    }

    public static JSONObject listFiles(Context context) throws ApiException {
        return request("GET", "/files", null, SessionManager.token(context), 20000);
    }

    /** Best-effort cloud history backup; local history remains available offline. */
    public static void syncConversation(final Context context, final JSONObject conversation) {
        if (conversation == null || !SessionManager.isLoggedIn(context)) return;
        try {
            String remoteId = conversation.optString("remote_id", "");
            if (remoteId.length() == 0) {
                remoteId = UUID.randomUUID().toString();
                conversation.put("remote_id", remoteId);
                ChatStore.put(context, conversation.optLong("id"), conversation);
            }
            final String id = remoteId;
            final JSONObject body = new JSONObject();
            body.put("id", id);
            body.put("title", conversation.optString("title", "Cuộc trò chuyện mới"));
            JSONArray cleanMessages = new JSONArray();
            JSONArray messages = conversation.optJSONArray("messages");
            if (messages != null) for (int i = 0; i < messages.length(); i++) {
                JSONObject message = messages.optJSONObject(i);
                if (message == null) continue;
                JSONObject clean = new JSONObject();
                clean.put("role", message.optString("role", "user"));
                clean.put("content", message.optString("content", ""));
                if (message.has("image")) clean.put("image_attached", true);
                cleanMessages.put(clean);
            }
            body.put("messages", cleanMessages);
            final String token = SessionManager.token(context);
            SYNC.execute(new Runnable() { @Override public void run() {
                try { request("POST", "/history", body, token, 25000); } catch (Exception ignored) { }
            }});
        } catch (Exception ignored) { }
    }

    public static byte[] downloadFile(Context context, String fileId) throws ApiException {
        HttpURLConnection c = null;
        try {
            String base = AppConfig.WORKER_BASE_URL;
            if (base.indexOf("YOUR-NEBULA-WORKER") >= 0) throw new ApiException(-10, "Chưa cấu hình Worker URL.");
            c = (HttpURLConnection) new URL(base.replaceAll("/$", "") + "/files/" + fileId).openConnection();
            c.setConnectTimeout(12000); c.setReadTimeout(30000);
            c.setRequestProperty("Authorization", "Bearer " + SessionManager.token(context));
            int code = c.getResponseCode();
            if (code >= 400) throw new ApiException(code, "Không thể tải tệp từ máy chủ.");
            ByteArrayOutputStream out = new ByteArrayOutputStream(); InputStream in = c.getInputStream();
            byte[] buffer = new byte[8192]; int n;
            while ((n = in.read(buffer)) > 0) { if (out.size() + n > 5 * 1024 * 1024) throw new ApiException(413, "Tệp vượt giới hạn tải xuống 5 MB."); out.write(buffer, 0, n); }
            in.close(); return out.toByteArray();
        } catch (ApiException e) { throw e; }
        catch (Exception e) { throw new ApiException(-1, "Lỗi tải tệp: " + e.getMessage()); }
        finally { if (c != null) c.disconnect(); }
    }
}
