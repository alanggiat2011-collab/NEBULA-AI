package com.example.aihomework;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lưu hội thoại cục bộ: [{id,title,model,created,updated,messages:[{role,content}]}] */
public final class ChatStore {
    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("ai_chat", Context.MODE_PRIVATE);
    }

    public static synchronized JSONArray all(Context c) {
        try {
            return new JSONArray(sp(c).getString("items", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public static synchronized JSONObject get(Context c, long id) {
        JSONArray a = all(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optLong("id") == id) return o;
        }
        return null;
    }

    /** Ghi cuộc trò chuyện lên đầu danh sách; chat == null nghĩa là xóa id. */
    public static synchronized void put(Context c, long id, JSONObject chat) {
        JSONArray old = all(c), out = new JSONArray();
        if (chat != null) out.put(chat);
        for (int i = 0; i < old.length(); i++) {
            JSONObject o = old.optJSONObject(i);
            if (o != null && o.optLong("id") != id) out.put(o);
        }
        sp(c).edit().putString("items", out.toString()).apply();
    }
}
