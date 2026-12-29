package com.example.aihomework;

import android.graphics.RectF;

/**
 * Kiểm tra và chuẩn hóa tọa độ AI trả về. Trả về null (= KHÔNG vẽ) khi không đủ tin cậy.
 */
public final class CoordinateDetector {
    public static final float MIN_CONFIDENCE = 0.6f;

    private CoordinateDetector() {
    }

    public static RectF locate(AnswerParser.Mc m, int screenW, int screenH) {
        if (m == null || m.answerBox == null || m.confidence < MIN_CONFIDENCE) {
            return null;
        }
        float[] a = m.answerBox;
        float w = a[2] - a[0];
        float h = a[3] - a[1];
        // Nhãn đáp án phải nhỏ; hộp quá lớn/quá nhỏ thường là tọa độ bịa.
        if (w > 0.35f || h > 0.12f || w < 0.004f || h < 0.004f) {
            return null;
        }
        if (m.questionBox != null) {
            float[] q = m.questionBox;
            float cx = (a[0] + a[2]) / 2f;
            float cy = (a[1] + a[3]) / 2f;
            if (cx < q[0] - 0.03f || cx > q[2] + 0.03f || cy < q[1] - 0.03f || cy > q[3] + 0.03f) {
                return null;
            }
        }
        return new RectF(a[0] * screenW, a[1] * screenH, a[2] * screenW, a[3] * screenH);
    }

    public static RectF locateQuestion(AnswerParser.Mc m, int screenW, int screenH) {
        if (m == null || m.questionBox == null || m.confidence < MIN_CONFIDENCE) {
            return null;
        }
        float[] q = m.questionBox;
        if ((q[3] - q[1]) > 0.7f || (q[2] - q[0]) < 0.05f) {
            return null;
        }
        return new RectF(q[0] * screenW, q[1] * screenH, q[2] * screenW, q[3] * screenH);
    }
}
