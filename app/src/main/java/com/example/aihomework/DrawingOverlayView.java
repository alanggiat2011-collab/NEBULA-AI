package com.example.aihomework;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Vẽ vòng tròn xanh lá viền mỏng ôm gọn chữ cái đáp án đúng. */
public class DrawingOverlayView extends View {
    public static final int GREEN_CIRCLE_COLOR = 0xFF22C55E;

    private final List<RectF> circles = new ArrayList<RectF>();
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color = GREEN_CIRCLE_COLOR;

    public DrawingOverlayView(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(UiUtil.dp(c, 2f));
    }

    public void setMarks(List<RectF> circleRects, List<RectF> ignoredHighlights, int markColor) {
        circles.clear();
        if (circleRects != null) {
            circles.addAll(circleRects);
        }
        color = (markColor == 0) ? GREEN_CIRCLE_COLOR : markColor;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        Context ctx = getContext();
        stroke.setColor(color);
        stroke.setStrokeWidth(UiUtil.dp(ctx, 2f));
        stroke.setAlpha(250);
        float minRadius = UiUtil.dp(ctx, 15f);
        float maxRadius = UiUtil.dp(ctx, 22f);
        float pad = UiUtil.dp(ctx, 2f);
        for (RectF r : circles) {
            if (r == null) {
                continue;
            }
            float rawRadius = Math.max(r.width(), r.height()) / 2f + pad;
            float rad = Math.max(minRadius, Math.min(maxRadius, rawRadius));
            c.drawCircle(r.centerX(), r.centerY(), rad, stroke);
        }
    }
}

