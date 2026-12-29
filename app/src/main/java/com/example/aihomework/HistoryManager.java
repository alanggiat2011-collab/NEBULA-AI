package com.example.aihomework;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Lịch sử chỉ lưu văn bản (không lưu ảnh màn hình). */
public final class HistoryManager {
    private static final int MAX = 100;

    private HistoryManager() {
    }

    public static class Entry {
        public long id;
        public long time;
        public String model;
        public String status;
        public String text;
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("ai_homework_history", Context.MODE_PRIVATE);
    }

    private static JSONArray read(Context c) {
        try {
            return new JSONArray(sp(c).getString("items", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public static synchronized void add(Context c, String model, String status, String text) {
        try {
            JSONArray old = read(c);
            JSONArray out = new JSONArray();
            JSONObject e = new JSONObject();
            e.put("id", System.currentTimeMillis());
            e.put("time", System.currentTimeMillis());
            e.put("model", model == null ? "" : model);
            e.put("status", status);
            e.put("text", text == null ? "" : text);
            out.put(e);
            for (int i = 0; i < old.length() && out.length() < MAX; i++) {
                out.put(old.opt(i));
            }
            sp(c).edit().putString("items", out.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public static synchronized List<Entry> list(Context c) {
        List<Entry> res = new ArrayList<Entry>();
        JSONArray a = read(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Entry e = new Entry();
            e.id = o.optLong("id");
            e.time = o.optLong("time");
            e.model = o.optString("model");
            e.status = o.optString("status");
            e.text = o.optString("text");
            res.add(e);
        }
        return res;
    }

    public static synchronized void delete(Context c, long id) {
        JSONArray old = read(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < old.length(); i++) {
            JSONObject o = old.optJSONObject(i);
            if (o != null && o.optLong("id") != id) {
                out.put(o);
            }
        }
        sp(c).edit().putString("items", out.toString()).apply();
    }

    public static synchronized void clear(Context c) {
        sp(c).edit().remove("items").apply();
    }
}
