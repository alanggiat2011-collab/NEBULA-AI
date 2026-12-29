package com.example.aihomework;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parse JSON hoặc văn bản từ Gemini an toàn, phân biệt Trắc nghiệm và Tự luận. */
public final class AnswerParser {
    private AnswerParser() {
    }

    public static class Mc {
        public int question;
        public String answer;
        public String part = "";
        public String explanation = "";
        public float confidence;
        public float[] questionBox;
        public float[] answerBox;
    }

    public static class Essay {
        public int question;
        public String answer;
        public String part = "";
    }

    public static class Result {
        public final List<Mc> mc = new ArrayList<Mc>();
        public final List<Essay> essay = new ArrayList<Essay>();
        public boolean valid;
        public String raw = "";
        public int detectedQuestionCount;
        public int processedQuestionCount;
        public boolean complete = true;

        public boolean hasContent() {
            return !mc.isEmpty() || !essay.isEmpty();
        }

        public String toDisplayText() {
            if (!valid && !hasContent()) {
                String clean = cleanRaw(raw);
                return clean.length() > 0 ? clean : "";
            }
            StringBuilder sb = new StringBuilder();
            if (!mc.isEmpty()) {
                sb.append("Đáp án");
                for (int i = 0; i < mc.size(); i++) {
                    Mc m = mc.get(i);
                    int qNum = (m.question > 0) ? m.question : (i + 1);
                    String qPart = m.part == null ? "" : m.part.trim();
                    String ans = normLetter(m.answer);
                    if (ans != null) {
                        sb.append('\n').append("Câu ").append(qNum).append(qPart).append(": ").append(ans);
                        if (m.explanation != null && m.explanation.trim().length() > 0) {
                            sb.append("\nGiải thích: ").append(m.explanation.trim());
                        }
                    }
                }
            }
            if (!essay.isEmpty()) {
                for (int i = 0; i < essay.size(); i++) {
                    Essay e = essay.get(i);
                    String ans = cleanRaw(e.answer);
                    if (ans.length() == 0) {
                        continue;
                    }
                    if (sb.length() > 0) {
                        sb.append("\n\n");
                    }
                    int qNum = (e.question > 0) ? e.question : (i + 1);
                    sb.append("Tự luận\nCâu ").append(qNum).append(e.part == null ? "" : e.part).append("\nĐáp án\n").append(ans);
                }
            }
            return sb.toString().trim();
        }
    }

    public static Result parse(String raw) {
        Result r = new Result();
        r.raw = cleanRaw(raw);
        if (r.raw.length() == 0) {
            r.valid = false;
            return r;
        }

        String json = extractJson(r.raw);
        if (json != null) {
            try {
                JSONObject root = new JSONObject(json);
                r.detectedQuestionCount = root.optInt("detected_question_count", 0);
                r.processedQuestionCount = root.optInt("processed_question_count", 0);
                r.complete = root.optBoolean("complete", true);
                JSONArray mcArr = root.optJSONArray("multiple_choice");
                if (mcArr != null) {
                    for (int i = 0; i < mcArr.length(); i++) {
                        JSONObject o = mcArr.optJSONObject(i);
                        if (o == null) {
                            continue;
                        }
                        String letter = normLetter(str(o, "answer"));
                        if (letter == null) {
                            continue;
                        }
                        Mc m = new Mc();
                        m.question = o.optInt("question", i + 1);
                        m.part = o.optString("part", "");
                        m.answer = letter;
                        m.explanation = cleanRaw(str(o, "explanation"));
                        m.confidence = (float) o.optDouble("confidence", 0);
                        m.questionBox = readBox(o, "question_box");
                        m.answerBox = readBox(o, "answer_box");
                        r.mc.add(m);
                    }
                }

                JSONArray esArr = root.optJSONArray("essay");
                if (esArr != null) {
                    for (int i = 0; i < esArr.length(); i++) {
                        JSONObject o = esArr.optJSONObject(i);
                        if (o == null) {
                            continue;
                        }
                        String a = cleanRaw(str(o, "answer"));
                        if (a.length() == 0) {
                            continue;
                        }
                        Essay e = new Essay();
                        e.question = o.optInt("question", i + 1);
                        e.part = o.optString("part", "");
                        e.answer = a;
                        r.essay.add(e);
                    }
                }
                r.valid = r.hasContent();
                if (r.processedQuestionCount <= 0) r.processedQuestionCount = r.mc.size() + r.essay.size();
                if (r.detectedQuestionCount <= 0) r.detectedQuestionCount = r.processedQuestionCount;
                if (r.hasContent()) {
                    return r;
                }
            } catch (JSONException ignored) {
            }
        }

        parsePlainFallback(r);
        return r;
    }

    private static void parsePlainFallback(Result r) {
        if (r.raw == null || r.raw.length() == 0) {
            r.valid = false;
            return;
        }

        int qNum = 0;
        Matcher qMatcher = Pattern.compile("(?im)(?:^|[\\r\\n])\\s*(?:câu\\s*)?(\\d+)\\s*[.:)]").matcher(r.raw);
        if (qMatcher.find()) {
            try {
                qNum = Integer.parseInt(qMatcher.group(1));
            } catch (NumberFormatException ignored) {
                qNum = 0;
            }
        }

        Map<String, String> optionMap = new LinkedHashMap<String, String>();
        Matcher optMatcher = Pattern
			.compile("(?im)(?:^|[\\r\\n])\\s*(?:\\*\\s*)?([A-D])\\s*[.)]\\s+([^\\r\\n]{1,120})")
			.matcher(r.raw);
        while (optMatcher.find()) {
            String lt = normLetter(optMatcher.group(1));
            String content = optMatcher.group(2).trim();
            if (lt != null && !isGeometryPhrase(content) && !optionMap.containsKey(lt)) {
                optionMap.put(lt, content);
            }
        }

        boolean hasMcqOptions = optionMap.size() >= 2;

        Matcher explicitAns = Pattern
			.compile("(?im)(?:đáp\\s*án(?:\\s+đúng)?(?:\\s+là)?|chọn(?:\\s+đáp\\s*án)?|answer(?:\\s+is)?|correct\\s+option(?:\\s+is)?)\\s*[:=]?\\s*[\"'`*]*([A-D])[\"'`*]*\\b")
			.matcher(r.raw);
        String lastChoice = null;
        while (explicitAns.find()) {
            String letter = normLetter(explicitAns.group(1));
            if (letter != null) {
                lastChoice = letter;
            }
        }

        if (lastChoice == null && hasMcqOptions) {
            Matcher lineChoice = Pattern
				.compile("(?m)^\\s*(?:câu\\s*\\d+\\s*[:.\\-]?\\s*)?([A-D])\\s*$")
				.matcher(r.raw);
            while (lineChoice.find()) {
                String letter = normLetter(lineChoice.group(1));
                if (letter != null) {
                    lastChoice = letter;
                }
            }
        }

        if (lastChoice != null) {
            Mc m = new Mc();
            m.question = (qNum > 0) ? qNum : 1;
            m.answer = lastChoice;
            r.mc.add(m);
        }

        if (r.mc.isEmpty() && r.raw.length() > 0) {
            Essay e = new Essay();
            e.question = (qNum > 0) ? qNum : 1;
            e.answer = r.raw;
            r.essay.add(e);
        }
        r.valid = r.hasContent();
        r.processedQuestionCount = r.mc.size() + r.essay.size();
        r.detectedQuestionCount = r.processedQuestionCount;
        r.complete = true;
    }

    private static boolean isGeometryPhrase(String text) {
        if (text == null) {
            return false;
        }
        String low = text.toLowerCase(Locale.ROOT).trim();
        return low.startsWith("đường cao")
			|| low.startsWith("đường trung tuyến")
			|| low.startsWith("đường phân giác")
			|| low.startsWith("đường trung trực")
			|| low.startsWith("tam giác")
			|| low.startsWith("tứ giác")
			|| low.startsWith("hình chóp")
			|| low.startsWith("hình lăng trụ")
			|| low.startsWith("mặt phẳng")
			|| low.startsWith("cạnh ");
    }

    private static String cleanRaw(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace("```json", "").replace("```", "").trim();
        if (t.length() == 0 || "null".equalsIgnoreCase(t)) {
            return "";
        }
        return t;
    }

    private static String str(JSONObject o, String key) {
        if (o.isNull(key)) {
            return "";
        }
        return o.optString(key, "");
    }

    private static String normLetter(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim().toUpperCase(Locale.ROOT);
        if (t.length() == 0) {
            return null;
        }
        char c = t.charAt(0);
        return (c >= 'A' && c <= 'F') ? String.valueOf(c) : null;
    }

    private static float[] readBox(JSONObject o, String key) {
        if (o.isNull(key)) {
            return null;
        }
        JSONArray a = o.optJSONArray(key);
        if (a == null || a.length() != 4) {
            return null;
        }
        float[] b = new float[4];
        for (int i = 0; i < 4; i++) {
            double v = a.optDouble(i, Double.NaN);
            if (Double.isNaN(v) || v < 0 || v > 1) {
                return null;
            }
            b[i] = (float) v;
        }
        if (b[0] >= b[2] || b[1] >= b[3]) {
            return null;
        }
        return b;
    }

    private static String extractJson(String s) {
        int a = s.indexOf('{');
        int b = s.lastIndexOf('}');
        if (a < 0 || b <= a) {
            return null;
        }
        return s.substring(a, b + 1);
    }
}

