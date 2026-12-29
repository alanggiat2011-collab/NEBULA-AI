package com.example.aihomework;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Bộ icon nét đồng nhất dùng chung cho thanh điều hướng, dashboard và thao tác Chat. */
public final class NebulaIconView extends View {
    public static final int HOME = 0;
    public static final int CHAT = 1;
    public static final int HISTORY = 2;
    public static final int SETTINGS = 3;
    public static final int CALENDAR = 4;
    public static final int SOLVE = 5;
    public static final int SCAN = 6;
    public static final int QUIZ = 7;
    public static final int IMAGE = 8;
    public static final int NOTE = 9;
    public static final int BOOKMARK = 10;
    public static final int SEARCH = 11;
    public static final int ATTACH = 12;
    public static final int SEND = 13;
    public static final int MENU = 14;
    public static final int ADD = 15;
    public static final int MORE = 16;
    public static final int CLOSE = 17;
    public static final int STOP = 18;
    public static final int COPY = 19;
    public static final int SHARE = 20;
    public static final int STAR = 21;
    public static final int CLOCK = 22;
    public static final int TASK = 23;
    public static final int FILE = 24;
    public static final int MIC = 25;

    private final int type;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public NebulaIconView(Context context, int type, boolean active) {
        this(context, type, active ? 0xFFFFFFFF : context.getResources().getColor(R.color.text_sub));
    }

    public NebulaIconView(Context context, int type, int tint) {
        super(context);
        this.type = type;
        paint.setColor(tint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setTint(int color) { paint.setColor(color); invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float sx = getWidth() / 24f;
        float sy = getHeight() / 24f;
        canvas.save();
        canvas.scale(sx, sy);
        Path p = new Path();
        switch (type) {
            case HOME:
                p.moveTo(3, 10); p.lineTo(12, 3); p.lineTo(21, 10);
                p.moveTo(5.5f, 9); p.lineTo(5.5f, 20); p.lineTo(18.5f, 20); p.lineTo(18.5f, 9);
                p.moveTo(10, 20); p.lineTo(10, 13); p.lineTo(14, 13); p.lineTo(14, 20);
                canvas.drawPath(p, paint); break;
            case CHAT:
                canvas.drawRoundRect(3, 3, 21, 17, 4, 4, paint);
                p.moveTo(7, 17); p.lineTo(6, 21); p.lineTo(11, 17); canvas.drawPath(p, paint);
                canvas.drawCircle(8, 10, .7f, paint); canvas.drawCircle(12, 10, .7f, paint); canvas.drawCircle(16, 10, .7f, paint); break;
            case HISTORY:
                canvas.drawArc(4, 4, 20, 20, 38, 300, false, paint);
                p.moveTo(4, 4); p.lineTo(4, 9); p.lineTo(9, 9); p.moveTo(12, 7); p.lineTo(12, 12); p.lineTo(16, 14);
                canvas.drawPath(p, paint); break;
            case SETTINGS:
                canvas.drawCircle(12, 12, 3.2f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4.0;
                    canvas.drawLine((float)(12 + Math.cos(a) * 6.2), (float)(12 + Math.sin(a) * 6.2),
                            (float)(12 + Math.cos(a) * 9), (float)(12 + Math.sin(a) * 9), paint);
                }
                break;
            case CALENDAR:
                canvas.drawRoundRect(3, 5, 21, 21, 3, 3, paint);
                p.moveTo(3, 9); p.lineTo(21, 9); p.moveTo(8, 3); p.lineTo(8, 7); p.moveTo(16, 3); p.lineTo(16, 7);
                canvas.drawPath(p, paint);
                canvas.drawCircle(8, 13, .55f, paint); canvas.drawCircle(12, 13, .55f, paint); canvas.drawCircle(16, 13, .55f, paint); break;
            case SOLVE:
                canvas.drawRoundRect(4, 3, 20, 21, 2, 2, paint);
                p.moveTo(8, 8); p.lineTo(16, 8); p.moveTo(8, 12); p.lineTo(16, 12); p.moveTo(8, 16); p.lineTo(12, 16);
                canvas.drawPath(p, paint); break;
            case SCAN:
                p.moveTo(8, 3); p.lineTo(3, 3); p.lineTo(3, 8); p.moveTo(16, 3); p.lineTo(21, 3); p.lineTo(21, 8);
                p.moveTo(3, 16); p.lineTo(3, 21); p.lineTo(8, 21); p.moveTo(16, 21); p.lineTo(21, 21); p.lineTo(21, 16);
                canvas.drawPath(p, paint); canvas.drawCircle(12, 12, 4, paint); break;
            case QUIZ:
            case TASK:
                for (int i = 0; i < 3; i++) {
                    float y = 6 + i * 6;
                    canvas.drawRoundRect(3, y - 2, 7, y + 2, 1, 1, paint);
                    p.moveTo(10, y); p.lineTo(21, y);
                }
                canvas.drawPath(p, paint); break;
            case IMAGE:
                canvas.drawRoundRect(2.5f, 4, 21.5f, 20, 3, 3, paint);
                canvas.drawCircle(8, 9, 1.6f, paint);
                p.moveTo(4, 18); p.lineTo(9, 13); p.lineTo(12, 16); p.lineTo(16, 11); p.lineTo(20, 17);
                canvas.drawPath(p, paint); break;
            case NOTE:
                canvas.drawRoundRect(4, 3, 20, 21, 2, 2, paint);
                p.moveTo(8, 8); p.lineTo(16, 8); p.moveTo(8, 12); p.lineTo(16, 12); p.moveTo(8, 16); p.lineTo(13, 16);
                canvas.drawPath(p, paint); break;
            case BOOKMARK:
                p.moveTo(6, 3); p.lineTo(18, 3); p.lineTo(18, 21); p.lineTo(12, 17); p.lineTo(6, 21); p.close();
                canvas.drawPath(p, paint); break;
            case SEARCH:
                canvas.drawCircle(10, 10, 6, paint); canvas.drawLine(14.5f, 14.5f, 21, 21, paint); break;
            case ATTACH:
                p.moveTo(8, 12); p.lineTo(14, 6); p.cubicTo(19, 1, 25, 8, 20, 13);
                p.lineTo(11, 22); p.cubicTo(5, 27, 0, 19, 5, 14); p.lineTo(14, 5);
                canvas.drawPath(p, paint); break;
            case SEND:
                p.moveTo(3, 11); p.lineTo(21, 3); p.lineTo(15, 21); p.lineTo(11, 13); p.close();
                p.moveTo(11, 13); p.lineTo(21, 3); canvas.drawPath(p, paint); break;
            case MENU:
                canvas.drawLine(4, 6, 20, 6, paint); canvas.drawLine(4, 12, 20, 12, paint); canvas.drawLine(4, 18, 20, 18, paint); break;
            case ADD:
                canvas.drawLine(12, 4, 12, 20, paint); canvas.drawLine(4, 12, 20, 12, paint); break;
            case MORE:
                canvas.drawCircle(5, 12, 1, paint); canvas.drawCircle(12, 12, 1, paint); canvas.drawCircle(19, 12, 1, paint); break;
            case CLOSE:
                canvas.drawLine(5, 5, 19, 19, paint); canvas.drawLine(19, 5, 5, 19, paint); break;
            case STOP:
                canvas.drawRoundRect(5, 5, 19, 19, 2, 2, paint); break;
            case COPY:
                canvas.drawRoundRect(8, 3, 20, 17, 2, 2, paint);
                p.moveTo(5, 7); p.lineTo(4, 7); p.lineTo(4, 21); p.lineTo(16, 21); p.lineTo(16, 19); canvas.drawPath(p, paint); break;
            case SHARE:
                canvas.drawCircle(6, 12, 2, paint); canvas.drawCircle(18, 5, 2, paint); canvas.drawCircle(18, 19, 2, paint);
                canvas.drawLine(8, 11, 16, 6, paint); canvas.drawLine(8, 13, 16, 18, paint); break;
            case STAR:
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float r = (i % 2 == 0) ? 9 : 4;
                    float x = (float)(12 + Math.cos(a) * r), y = (float)(12 + Math.sin(a) * r);
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                p.close(); canvas.drawPath(p, paint); break;
            case CLOCK:
                canvas.drawCircle(12, 12, 9, paint); p.moveTo(12, 6); p.lineTo(12, 12); p.lineTo(16, 14); canvas.drawPath(p, paint); break;
            case FILE:
                p.moveTo(6, 3); p.lineTo(15, 3); p.lineTo(19, 7); p.lineTo(19, 21); p.lineTo(6, 21); p.close();
                p.moveTo(15, 3); p.lineTo(15, 8); p.lineTo(19, 8); p.moveTo(9, 12); p.lineTo(16, 12); p.moveTo(9, 16); p.lineTo(16, 16);
                canvas.drawPath(p, paint); break;
            case MIC:
                canvas.drawRoundRect(9, 3, 15, 15, 3, 3, paint);
                canvas.drawArc(5, 7, 19, 21, 0, 180, false, paint);
                p.moveTo(12, 18); p.lineTo(12, 22); p.moveTo(8, 22); p.lineTo(16, 22); canvas.drawPath(p, paint); break;
            default:
                canvas.drawCircle(12, 12, 8, paint);
                break;
        }
        canvas.restore();
    }
}
