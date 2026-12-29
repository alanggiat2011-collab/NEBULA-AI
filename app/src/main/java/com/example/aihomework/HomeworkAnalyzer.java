package com.example.aihomework;

import android.graphics.Bitmap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Quét toàn bộ đề, lập danh mục câu hỏi, giải theo chế độ và chỉ công bố khi đủ câu. */
public final class HomeworkAnalyzer {
    private static final int MAX_SIDE = 1280;
    private static final int MAX_COMPLETION_PASSES = 2;

    public interface ProgressListener {
        void onProgress(String message);
    }

    private static final class QuestionRef {
        final int number;
        final String part;
        final boolean multipleChoice;
        QuestionRef(int number, String part, boolean multipleChoice) {
            this.number = number;
            this.part = part == null ? "" : part;
            this.multipleChoice = multipleChoice;
        }
    }

    private HomeworkAnalyzer() { }

    public static AnswerParser.Result analyze(String apiKey, String model, Bitmap shot)
            throws GroqApiClient.ApiException {
        return analyze(apiKey, model, shot, AnswerPanelView.MODE_ALL, null);
    }

    public static AnswerParser.Result analyze(String apiKey, String model, Bitmap shot, int mode)
            throws GroqApiClient.ApiException {
        return analyze(apiKey, model, shot, mode, null);
    }

    public static AnswerParser.Result analyze(String apiKey, String model, Bitmap shot, int mode,
                                               ProgressListener listener)
            throws GroqApiClient.ApiException {
        if (shot == null || shot.isRecycled()) {
            throw new GroqApiClient.ApiException(-2, "Ảnh bài tập không hợp lệ.");
        }
        if (mode != AnswerPanelView.MODE_ALL && mode != AnswerPanelView.MODE_MCQ
                && mode != AnswerPanelView.MODE_ESSAY) {
            mode = AnswerPanelView.MODE_ALL;
        }

        String b64 = ImageUtil.toBase64Jpeg(shot, MAX_SIDE);
        if (b64 == null || b64.length() == 0) {
            throw new GroqApiClient.ApiException(-2, "Không thể mã hóa ảnh bài tập.");
        }

        // PASS 1: lập danh mục toàn bộ câu/ý trên cả trang; bước này tuyệt đối không đưa đáp án.
        report(listener, "Bước 1/3 • Đang quét toàn bộ trang và đếm câu hỏi…");
        String inventoryRaw = GroqApiClient.chat(apiKey, model,
                HomeworkPrompts.INVENTORY_SYSTEM, HomeworkPrompts.inventoryUser(mode), b64);
        JSONObject inventory = parseObject(inventoryRaw);
        if (inventory == null || inventory.optJSONArray("questions") == null) {
            throw new GroqApiClient.ApiException(-3,
                    "AI chưa kiểm kê được toàn bộ đề. Hãy chụp rõ toàn trang và thử lại.");
        }

        JSONArray questions = inventory.optJSONArray("questions");
        JSONArray unreadable = inventory.optJSONArray("unreadable_questions");
        if (unreadable != null && unreadable.length() > 0) {
            throw new GroqApiClient.ApiException(-3,
                    "Phát hiện " + unreadable.length() + " câu/ý chưa đọc rõ. Chưa hiển thị đáp án để tránh thiếu câu. "
                    + "Hãy chụp lại toàn bộ trang rõ nét, đủ sáng và không cắt mép đề.");
        }
        int declaredDetected = inventory.optInt("detected_question_count", questions.length());
        if (declaredDetected > questions.length()) {
            throw new GroqApiClient.ApiException(-3,
                    "AI phát hiện " + declaredDetected + " câu nhưng mới lập danh mục " + questions.length()
                    + " câu. Chưa đưa đáp án để tránh bỏ sót.");
        }

        List<QuestionRef> expected = collectQuestions(questions, mode);
        if (expected.isEmpty()) {
            String message = mode == AnswerPanelView.MODE_MCQ
                    ? "Không phát hiện câu trắc nghiệm rõ ràng trong ảnh."
                    : mode == AnswerPanelView.MODE_ESSAY
                    ? "Không phát hiện câu tự luận rõ ràng trong ảnh."
                    : "Không phát hiện câu hỏi đọc được trong ảnh.";
            throw new GroqApiClient.ApiException(-3, message);
        }

        final int totalDetected = questions.length();
        final int totalToSolve = expected.size();
        String inventoryJson = inventory.toString();
        report(listener, "Đã kiểm kê " + totalDetected + " câu • đang giải " + totalToSolve + " mục theo chế độ "
                + HomeworkPrompts.modeName(mode) + "…");

        // PASS 2 + controlled repair loop: không hiển thị bất kỳ câu trả lời dở dang nào.
        String resultRaw = GroqApiClient.chat(apiKey, model,
                HomeworkPrompts.solveSystem(mode),
                HomeworkPrompts.solveUser(inventoryJson, totalToSolve, mode), b64);
        AnswerParser.Result result = AnswerParser.parse(resultRaw);

        int repairPass = 0;
        while (!isComplete(result, expected) || hasMissingQuestions(resultRaw)) {
            if (repairPass >= MAX_COMPLETION_PASSES) {
                throw new GroqApiClient.ApiException(-4,
                        "Đã quét " + totalDetected + " câu nhưng AI chưa hoàn tất đủ " + totalToSolve
                        + " mục. Không hiển thị đáp án thiếu. Hãy chụp rõ toàn bộ trang và thử lại.");
            }
            repairPass++;
            report(listener, "Đã quét đủ đề • đang rà soát và bổ sung câu còn thiếu (lần "
                    + repairPass + "/" + MAX_COMPLETION_PASSES + ")…");
            String repairedRaw = GroqApiClient.chat(apiKey, model,
                    HomeworkPrompts.solveSystem(mode),
                    HomeworkPrompts.repairUser(inventoryJson, resultRaw, totalToSolve, mode), b64);
            resultRaw = repairedRaw;
            result = AnswerParser.parse(repairedRaw);
        }

        result.detectedQuestionCount = totalDetected;
        result.processedQuestionCount = expected.size();
        result.complete = true;
        report(listener, "Hoàn tất • đã kiểm tra đủ " + totalDetected + " câu và giải đủ " + totalToSolve + " mục.");
        return result;
    }

    private static void report(ProgressListener listener, String message) {
        if (listener != null) listener.onProgress(message);
    }

    private static List<QuestionRef> collectQuestions(JSONArray questions, int mode) {
        List<QuestionRef> out = new ArrayList<QuestionRef>();
        for (int i = 0; i < questions.length(); i++) {
            JSONObject q = questions.optJSONObject(i);
            if (q == null) continue;
            int number = q.optInt("question", i + 1);
            if (number <= 0) number = i + 1;
            String type = q.optString("type", "").toLowerCase(Locale.ROOT);
            JSONObject choiceObject = q.optJSONObject("choices");
            JSONArray choiceArray = q.optJSONArray("choices");
            boolean choices = choiceObject != null || (choiceArray != null && choiceArray.length() > 1);
            boolean explicitlyEssay = type.contains("essay") || type.contains("tu_luan")
                    || type.contains("tự luận") || type.contains("open");
            boolean explicitlyMcq = type.contains("multiple") || type.contains("mcq")
                    || type.contains("trac");
            boolean mcq = explicitlyMcq || (!explicitlyEssay && choices);
            boolean essay = explicitlyEssay || !mcq;
            if (mode == AnswerPanelView.MODE_MCQ && !mcq) continue;
            if (mode == AnswerPanelView.MODE_ESSAY && !essay) continue;
            out.add(new QuestionRef(number, q.optString("part", ""), mcq));
        }
        return out;
    }

    private static boolean hasMissingQuestions(String raw) {
        JSONObject root = parseObject(raw);
        if (root == null) return false;
        JSONArray missing = root.optJSONArray("missing_questions");
        return missing != null && missing.length() > 0;
    }

    private static boolean isComplete(AnswerParser.Result result, List<QuestionRef> expected) {
        if (result == null || !result.hasContent() || !result.complete) return false;
        if (result.mc.size() + result.essay.size() != expected.size()) return false;
        boolean[] mcUsed = new boolean[result.mc.size()];
        boolean[] essayUsed = new boolean[result.essay.size()];
        for (int i = 0; i < expected.size(); i++) {
            QuestionRef ref = expected.get(i);
            boolean found = false;
            if (ref.multipleChoice) {
                for (int j = 0; j < result.mc.size(); j++) {
                    AnswerParser.Mc answer = result.mc.get(j);
                    if (!mcUsed[j] && answer != null && answer.question == ref.number
                            && samePart(ref.part, answer.part)) {
                        mcUsed[j] = true;
                        found = true;
                        break;
                    }
                }
            } else {
                for (int j = 0; j < result.essay.size(); j++) {
                    AnswerParser.Essay answer = result.essay.get(j);
                    if (!essayUsed[j] && answer != null && answer.question == ref.number
                            && samePart(ref.part, answer.part)) {
                        essayUsed[j] = true;
                        found = true;
                        break;
                    }
                }
            }
            if (!found) return false;
        }
        if (result.processedQuestionCount > 0 && result.processedQuestionCount < expected.size()) return false;
        return true;
    }

    private static boolean samePart(String expected, String actual) {
        String a = normalizePart(expected);
        String b = normalizePart(actual);
        return a.equals(b) || a.length() == 0 || b.length() == 0;
    }

    private static String normalizePart(String value) {
        if (value == null) return "";
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{L}]", "");
    }

    private static JSONObject parseObject(String raw) {
        if (raw == null) return null;
        String s = raw.replace("```json", "").replace("```", "").trim();
        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try { return new JSONObject(s.substring(start, end + 1)); }
        catch (JSONException e) { return null; }
    }
}
