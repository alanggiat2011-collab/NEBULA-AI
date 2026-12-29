package com.example.aihomework;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** NEBULA AssistiveTouch: white glass at rest, animated cyan-blue while solving. */
public class FloatButtonView extends View {
    public static final int SIZE_DP = 58;
    public static final int MODE_IDLE = 0;
    public static final int MODE_BUSY = 1;
    public static final int MODE_DONE = 2;

    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coreFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulse = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mode = MODE_IDLE;
    private boolean pressed;
    private float pulseValue;
    private ValueAnimator pulseAnimator;

    public FloatButtonView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setContentDescription("NEBULA Touch – chạm để giải, chạm khi đang giải để dừng, nhấn giữ để mở bảng");
        setFocusable(true);
        setClickable(true);
        shadow.setStyle(Paint.Style.FILL);
        shadow.setColor(0xAA000000);
        outerFill.setStyle(Paint.Style.FILL);
        outerStroke.setStyle(Paint.Style.STROKE);
        outerStroke.setStrokeWidth(UiUtil.dp(context, 1.2f));
        ringFill.setStyle(Paint.Style.FILL);
        ringStroke.setStyle(Paint.Style.STROKE);
        ringStroke.setStrokeWidth(UiUtil.dp(context, 1.1f));
        coreFill.setStyle(Paint.Style.FILL);
        highlight.setStyle(Paint.Style.STROKE);
        highlight.setStrokeWidth(UiUtil.dp(context, 1f));
        pulse.setStyle(Paint.Style.STROKE);
        pulse.setStrokeWidth(UiUtil.dp(context, 2f));
    }

    public void setAccent(int ignoredColor) { invalidate(); }

    public void setMode(int newMode) {
        if (mode == newMode) return;
        mode = newMode;
        if (mode == MODE_BUSY) startPulse(); else stopPulse();
        invalidate();
    }

    public void setPressedGlow(boolean value) {
        pressed = value;
        invalidate();
    }

    public void setZoomed(boolean zoomed) {
        float scale = zoomed ? 1.10f : 1f;
        animate().scaleX(scale).scaleY(scale).alpha(zoomed ? 1f : 0.96f)
                .setDuration(135).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void startPulse() {
        stopPulse();
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f);
        pulseAnimator.setDuration(900);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                pulseValue = ((Float) a.getAnimatedValue()).floatValue();
                invalidate();
            }
        });
        pulseAnimator.start();
    }

    private void stopPulse() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
        pulseValue = 0f;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mode == MODE_BUSY && pulseAnimator == null) startPulse();
    }

    @Override protected void onDetachedFromWindow() {
        stopPulse();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float unit = Math.min(getWidth(), getHeight());
        float outer = unit * 0.455f;
        float ring = outer * 0.73f;
        float core = outer * 0.39f;
        boolean busy = mode == MODE_BUSY;

        shadow.setShadowLayer(UiUtil.dp(getContext(), pressed ? 9 : 6), 0,
                UiUtil.dp(getContext(), 2), 0x88000000);
        canvas.drawCircle(cx, cy, outer, shadow);

        int outerB = busy ? 0xE20B315F : 0xDDE7F2FA;
        outerFill.setShader(new RadialGradient(cx - outer * .27f, cy - outer * .30f,
                outer * 1.65f, new int[]{busy ? 0xEE66DFFF : 0xFFFFFFFF,
                busy ? 0xD62E83C5 : 0xFFF0F5FA, outerB},
                new float[]{0f, .56f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, outer, outerFill);
        outerFill.setShader(null);

        outerStroke.setColor(busy ? 0xF078E6FF : (pressed ? 0xFFFFFFFF : 0xD8FFFFFF));
        canvas.drawCircle(cx, cy, outer - UiUtil.dp(getContext(), .8f), outerStroke);

        int[] ringColors = busy
                ? new int[]{0xFFB8F2FF, 0xFF36BDF3, 0xFF1764B1}
                : new int[]{0xFFFFFFFF, 0xFFF6F9FC, 0xFFDCE5EF};
        ringFill.setShader(new RadialGradient(cx - ring * .25f, cy - ring * .28f,
                ring * 1.7f, ringColors, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, ring, ringFill);
        ringFill.setShader(null);
        ringStroke.setColor(busy ? 0xEEBDEFFF : 0xE6FFFFFF);
        canvas.drawCircle(cx, cy, ring - UiUtil.dp(getContext(), .5f), ringStroke);

        coreFill.setShader(new RadialGradient(cx - core * .25f, cy - core * .32f,
                core * 1.8f, new int[]{0xFFFFFFFF, 0xFFF8FAFC, 0xFFD8E0EA},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, core, coreFill);
        coreFill.setShader(null);

        highlight.setColor(0x99FFFFFF);
        canvas.drawArc(cx - outer * .76f, cy - outer * .76f,
                cx + outer * .76f, cy + outer * .76f, 205f, 112f, false, highlight);

        if (busy) {
            pulse.setColor(0x9957D9FF);
            float r = outer * (0.80f + pulseValue * .17f);
            pulse.setAlpha((int) (145 - pulseValue * 80));
            canvas.drawCircle(cx, cy, r, pulse);
        }
    }
}
