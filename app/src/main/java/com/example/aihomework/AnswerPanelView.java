package com.example.aihomework;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Bảng kết quả NEBULA AI: ba chế độ Trắc nghiệm, Tự luận và Giải toàn bộ. */
public class AnswerPanelView extends LinearLayout {
    public static final int MODE_ALL = 0;
    public static final int MODE_MCQ = 1;
    public static final int MODE_ESSAY = 2;

    public interface Listener {
        void onCollapse();
        void onMenu();
        void onRefresh();
        void onCopy();
        void onModeChange(int mode);
        void onMove(int dx, int dy);
        void onResize(int dw, int dh);
        void onDragEnd();
    }

    private static final int COLOR_BLUE = 0xFF38BDF8;
    private static final int COLOR_WHITE = Color.WHITE;

    private final TextView titleView;
    private final TextView statusView;
    private final TextView bodyView;
    private final ScrollView scrollView;
    private final TextView btnMcq;
    private final TextView btnEssay;
    private final TextView btnAll;

    private ValueAnimator titleColorAnim;
    private Listener listener;
    private int solveMode = MODE_ALL;
    private boolean modeEnabled = true;

    private float lastRawX;
    private float lastRawY;
    private boolean draggingMove = false;
    private boolean draggingResize = false;

    public AnswerPanelView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        int pad = UiUtil.dp(context, 12);
        setPadding(pad, pad, pad, pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE60F172A);
        bg.setCornerRadius(UiUtil.dp(context, 18));
        bg.setStroke(UiUtil.dp(context, 1.2f), 0x4438BDF8);
        setBackground(bg);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UiUtil.dp(context, 4), 0, 0, UiUtil.dp(context, 6));

        titleView = new TextView(context);
        titleView.setText("NEBULA AI  •  KẾT QUẢ");
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(COLOR_BLUE);
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        View btnCopy = makeIconBtn(context, NebulaIconView.COPY, "Sao chép");
        btnCopy.setOnClickListener(new OnClickListener() {
				@Override
				public void onClick(View v) {
					if (listener != null) listener.onCopy();
				}
			});
        header.addView(btnCopy);

        View btnMenu = makeIconBtn(context, NebulaIconView.MORE, "Menu");
        btnMenu.setOnClickListener(new OnClickListener() {
				@Override
				public void onClick(View v) {
					if (listener != null) listener.onMenu();
				}
			});
        header.addView(btnMenu);

        View btnHide = makeIconBtn(context, NebulaIconView.CLOSE, "Thu gọn");
        btnHide.setOnClickListener(new OnClickListener() {
				@Override
				public void onClick(View v) {
					if (listener != null) listener.onCollapse();
				}
			});
        header.addView(btnHide);

        header.setOnTouchListener(new OnTouchListener() {
				@Override
				public boolean onTouch(View v, MotionEvent e) {
					switch (e.getActionMasked()) {
						case MotionEvent.ACTION_DOWN:
							lastRawX = e.getRawX();
							lastRawY = e.getRawY();
							draggingMove = true;
							return true;
						case MotionEvent.ACTION_MOVE:
							if (!draggingMove) return false;
							int dx = Math.round(e.getRawX() - lastRawX);
							int dy = Math.round(e.getRawY() - lastRawY);
							lastRawX = e.getRawX();
							lastRawY = e.getRawY();
							if (listener != null && (dx != 0 || dy != 0)) {
								listener.onMove(dx, dy);
							}
							return true;
						case MotionEvent.ACTION_UP:
						case MotionEvent.ACTION_CANCEL:
							draggingMove = false;
							if (listener != null) listener.onDragEnd();
							return true;
						default:
							return false;
					}
				}
			});
        addView(header);

        // Ba chế độ giải: Trắc nghiệm / Tự luận / Giải toàn bộ
        LinearLayout modeRow = new LinearLayout(context);
        modeRow.setOrientation(HORIZONTAL);
        modeRow.setPadding(0, 0, 0, UiUtil.dp(context, 6));

        btnMcq = makeModeChip(context, "Trắc nghiệm", MODE_MCQ);
        btnEssay = makeModeChip(context, "Tự luận", MODE_ESSAY);
        btnAll = makeModeChip(context, "Giải toàn bộ", MODE_ALL);

        modeRow.addView(btnMcq, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        modeRow.addView(new View(context), new LinearLayout.LayoutParams(UiUtil.dp(context, 6), 1));
        modeRow.addView(btnEssay, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        modeRow.addView(new View(context), new LinearLayout.LayoutParams(UiUtil.dp(context, 6), 1));
        modeRow.addView(btnAll, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        addView(modeRow);
        updateModeChips();

        statusView = new TextView(context);
        statusView.setText("Sẵn sàng");
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusView.setTextColor(0xFF94A3B8);
        statusView.setSingleLine(true);
        statusView.setEllipsize(TextUtils.TruncateAt.END);
        statusView.setPadding(UiUtil.dp(context, 4), 0, UiUtil.dp(context, 4), UiUtil.dp(context, 6));
        addView(statusView);

        LinearLayout bodyCard = new LinearLayout(context);
        bodyCard.setOrientation(VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xCC1E293B);
        cardBg.setCornerRadius(UiUtil.dp(context, 12));
        cardBg.setStroke(UiUtil.dp(context, 1f), 0x33FFFFFF);
        bodyCard.setBackground(cardBg);
        int cardPad = UiUtil.dp(context, 10);
        bodyCard.setPadding(cardPad, cardPad, cardPad, cardPad);

        scrollView = new ScrollView(context);
        bodyView = new TextView(context);
        bodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        bodyView.setLineSpacing(UiUtil.dp(context, 3), 1.15f);
        bodyView.setTextColor(0xFFF1F5F9);
        bodyView.setTextIsSelectable(true);
        scrollView.addView(bodyView);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
        bodyCard.addView(scrollView, cardLp);
        addView(bodyCard, cardLp);

        TextView resizeHandle = new TextView(context);
        resizeHandle.setText("Kéo để đổi kích thước");
        resizeHandle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        resizeHandle.setTextColor(0xFF94A3B8);
        resizeHandle.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        resizeHandle.setPadding(0, UiUtil.dp(context, 4), UiUtil.dp(context, 4), 0);
        resizeHandle.setOnTouchListener(new OnTouchListener() {
				@Override
				public boolean onTouch(View v, MotionEvent e) {
					switch (e.getActionMasked()) {
						case MotionEvent.ACTION_DOWN:
							lastRawX = e.getRawX();
							lastRawY = e.getRawY();
							draggingResize = true;
							return true;
						case MotionEvent.ACTION_MOVE:
							if (!draggingResize) return false;
							int dw = Math.round(e.getRawX() - lastRawX);
							int dh = Math.round(e.getRawY() - lastRawY);
							lastRawX = e.getRawX();
							lastRawY = e.getRawY();
							if (listener != null && (dw != 0 || dh != 0)) {
								listener.onResize(dw, dh);
							}
							return true;
						case MotionEvent.ACTION_UP:
						case MotionEvent.ACTION_CANCEL:
							draggingResize = false;
							if (listener != null) listener.onDragEnd();
							return true;
						default:
							return false;
					}
				}
			});
        addView(resizeHandle);

    }

    private TextView makeModeChip(Context context, String label, final int targetMode) {
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        int hp = UiUtil.dp(context, 8);
        int vp = UiUtil.dp(context, 6);
        tv.setPadding(hp, vp, hp, vp);
        tv.setOnClickListener(new OnClickListener() {
				@Override
				public void onClick(View v) {
					if (!modeEnabled) return;
					setSolveMode(targetMode);
					if (listener != null) {
						listener.onModeChange(targetMode);
					}
				}
			});
        return tv;
    }

    private void updateModeChips() {
        styleChip(btnMcq, solveMode == MODE_MCQ);
        styleChip(btnEssay, solveMode == MODE_ESSAY);
        styleChip(btnAll, solveMode == MODE_ALL);
    }

    private void styleChip(TextView chip, boolean active) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(UiUtil.dp(getContext(), 9));
        if (active) {
            d.setColor(0xFF0284C7);
            d.setStroke(UiUtil.dp(getContext(), 1f), 0xFF7DD3FC);
            chip.setTextColor(Color.WHITE);
        } else {
            d.setColor(0x661E293B);
            d.setStroke(UiUtil.dp(getContext(), 1f), 0x33FFFFFF);
            chip.setTextColor(0xFFCBD5E1);
        }
        chip.setBackground(d);
    }

    public void setSolveMode(int mode) {
        solveMode = (mode == MODE_MCQ || mode == MODE_ESSAY || mode == MODE_ALL) ? mode : MODE_ALL;
        updateModeChips();
    }

    public int getSolveMode() {
        return solveMode;
    }

    public void setModeEnabled(boolean enabled) {
        modeEnabled = enabled;
        btnMcq.setEnabled(enabled);
        btnEssay.setEnabled(enabled);
        btnAll.setEnabled(enabled);
        btnMcq.setAlpha(enabled ? 1f : 0.48f);
        btnEssay.setAlpha(enabled ? 1f : 0.48f);
        btnAll.setAlpha(enabled ? 1f : 0.48f);
    }

    private View makeIconBtn(Context context, int iconType, String desc) {
        FrameLayout button = new FrameLayout(context);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0x332A3A55);
        bg.setStroke(UiUtil.dp(context, 1), 0x554F607E);
        button.setBackground(bg);
        button.setMinimumWidth(UiUtil.dp(context, 40));
        button.setMinimumHeight(UiUtil.dp(context, 40));
        button.setFocusable(true);
        button.setClickable(true);
        NebulaIconView icon = new NebulaIconView(context, iconType, 0xFFEAF1FF);
        button.addView(icon, new FrameLayout.LayoutParams(UiUtil.dp(context, 18),
                UiUtil.dp(context, 18), Gravity.CENTER));
        button.setContentDescription(desc);
        button.setFocusable(true);
        button.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { /* listener is attached by caller */ }
        });
        return button;
    }

    private void startTitleColorLoop() {
        if (titleColorAnim != null) {
            titleColorAnim.cancel();
        }
        titleColorAnim = ValueAnimator.ofObject(new ArgbEvaluator(), COLOR_BLUE, COLOR_WHITE);
        titleColorAnim.setDuration(750);
        titleColorAnim.setRepeatCount(ValueAnimator.INFINITE);
        titleColorAnim.setRepeatMode(ValueAnimator.REVERSE);
        titleColorAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
				@Override
				public void onAnimationUpdate(ValueAnimator animation) {
					Integer val = (Integer) animation.getAnimatedValue();
					if (val != null) {
						titleView.setTextColor(val);
					}
				}
			});
        titleColorAnim.start();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setStatus(String text, boolean isError) {
        statusView.setText(text == null ? "" : text);
        statusView.setTextColor(isError ? 0xFFF87171 : 0xFF94A3B8);
    }

    public void showMessage(String msg) {
        bodyView.setText(msg == null ? "" : msg);
        scrollView.scrollTo(0, 0);
    }

    public void setResult(AnswerParser.Result r) {
        if (r == null) {
            showMessage("");
            return;
        }
        showMessage(r.toDisplayText());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startTitleColorLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (titleColorAnim != null) {
            titleColorAnim.cancel();
            titleColorAnim = null;
        }
        super.onDetachedFromWindow();
    }
}

