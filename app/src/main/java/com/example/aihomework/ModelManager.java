package com.example.aihomework;

import java.util.ArrayList;
import java.util.List;

/** Lọc model Gemini từ ListModels API và nhận diện model hỗ trợ hình ảnh. */
public final class ModelManager {
    private ModelManager() {
    }

    public static boolean isChatModel(String id) {
        if (id == null || id.length() == 0) {
            return false;
        }
        String s = id.toLowerCase();
        return !(s.contains("whisper") || s.contains("tts") || s.contains("guard")
			|| s.contains("embed") || s.contains("playai") || s.contains("orpheus")
			|| s.contains("imagen") || s.contains("veo") || s.contains("lyria")
			|| s.contains("aqa"));
    }

    public static boolean isVisionModel(String id) {
        if (id == null) {
            return false;
        }
        String s = id.toLowerCase();
        return s.contains("gemini") || s.contains("flash") || s.contains("pro")
			|| s.contains("neon") || s.contains("carbon") || s.contains("hydrogen")
			|| s.contains("vision") || s.contains("llama-4") || s.contains("scout")
			|| s.contains("maverick") || s.contains("llava") || s.contains("pixtral")
			|| s.contains("-vl");
    }

    public static List<String> filterChat(List<String> ids) {
        List<String> out = new ArrayList<String>();
        for (String id : ids) {
            if (id != null && id.toLowerCase().startsWith("gemini-") && isChatModel(id)) {
                out.add(id);
            }
        }
        return out;
    }

    public static String pickDefault(List<String> ids) {
        for (String id : ids) {
            String s = id.toLowerCase();
            if (s.contains("flash") || s.contains("scout") || s.contains("neon")) {
                return id;
            }
        }
        for (String id : ids) {
            if (isVisionModel(id)) {
                return id;
            }
        }
        return ids.isEmpty() ? "" : ids.get(0);
    }

    public static void saveCache(AppPreferences p, List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(id);
        }
        p.setModelsCache(sb.toString());
    }

    public static List<String> loadCache(AppPreferences p) {
        List<String> out = new ArrayList<String>();
        String s = p.getModelsCache();
        if (s.length() > 0) {
            for (String line : s.split("\n")) {
                if (line.length() > 0) {
                    out.add(line);
                }
            }
        }
        return out;
    }
}

