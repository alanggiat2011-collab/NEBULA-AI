package com.example.aihomework;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.app.Service;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Nút nổi kiểu AssistiveTouch + bảng thao tác nhanh NEBULA AI, phát triển bởi zinzon.
 * - Chạm một lần: bắt đầu giải; chạm khi đang giải: dừng xử lý.
 * - Nhấn giữ: mở bảng kết quả và chế độ giải.
 * - Nút sáng xanh khi đang xử lý, trở về trắng khi hoàn tất.
 * - Kéo thả: di chuyển và tự hít vào cạnh màn hình.
 */
public class FloatingService extends Service {
    public static final String ACTION_SHOW = "com.example.aihomework.SHOW";
    public static final String ACTION_HIDE = "com.example.aihomework.HIDE";
    public static final String ACTION_TOGGLE = "com.example.aihomework.TOGGLE";
    public static final String ACTION_OPEN_PANEL = "com.example.aihomework.OPEN_PANEL";
    public static final String ACTION_QUIT = "com.example.aihomework.QUIT";
    public static final String ACTION_CAPTURE_READY = "com.example.aihomework.CAPTURE_READY";
    public static final String ACTION_CAPTURE_DENIED = "com.example.aihomework.CAPTURE_DENIED";
    public static final String ACTION_SOLVE_GALLERY = "com.example.aihomework.SOLVE_GALLERY";

    private static final int NOTIF_ID = 1001;
    private static final int IDLE = 0;
    private static final int BUSY = 1;
    private static final int SHOWING = 2;
    private static final long LONG_PRESS_MS = 650L;

    public static volatile boolean buttonShown = false;
    public static volatile Bitmap galleryBitmap;

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private AppPreferences prefs;
    private Point screen = new Point();

    private FloatButtonView btn;
    private WindowManager.LayoutParams btnLp;
    private AnswerPanelView panel;
    private WindowManager.LayoutParams panelLp;
    private AlertDialog menuDialog;

    private int state = IDLE;
    private int currentSolveMode = AnswerPanelView.MODE_ALL;
    private int activeSolveMode = AnswerPanelView.MODE_ALL;
    private volatile int token = 0;
    private boolean pendingSolve = false;
    private String solveModel = "";
    private AnswerParser.Result lastResult;
    private String panelMessage;
    private String status = "Sẵn sàng";
    private boolean statusError = false;

    private float downX;
    private float downY;
    private int startX;
    private int startY;
    private boolean moved;
    private boolean longFired;

    public static void start(Context c, String action) {
        Intent i = new Intent(c, FloatingService.class).setAction(action);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                c.startForegroundService(i);
            } else {
                c.startService(i);
            }
        } catch (Exception e) {
            UiUtil.toast(c, "Không thể khởi động dịch vụ nút nổi: " + e.getMessage());
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        prefs = new AppPreferences(this);
        currentSolveMode = prefs.getInt("solve_mode", AnswerPanelView.MODE_ALL);
        startFg();
    }

    private void startFg() {
        try {
            startForeground(NOTIF_ID, NotificationHelper.floating(this));
        } catch (Exception e) {
            UiUtil.toast(this, "Lỗi thông báo dịch vụ: " + e.getMessage());
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startFg();
        String a = intent == null ? null : intent.getAction();
        if (a == null) {
            return START_NOT_STICKY;
        }
        if (ACTION_QUIT.equals(a)) {
            quit();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            UiUtil.toast(this, "Chưa cấp quyền hiển thị trên ứng dụng khác.");
            quit();
            return START_NOT_STICKY;
        }
        screen = UiUtil.realSize(this);
        if (ACTION_SHOW.equals(a)) {
            addButton();
        } else if (ACTION_HIDE.equals(a)) {
            removeButton();
        } else if (ACTION_TOGGLE.equals(a)) {
            if (btn == null) addButton(); else removeButton();
        } else if (ACTION_OPEN_PANEL.equals(a)) {
            addButton();
            openPanel();
        } else if (ACTION_CAPTURE_READY.equals(a)) {
            addButton();
            if (pendingSolve && state == BUSY) {
                pendingSolve = false;
                captureAndSolve(token, 350);
            }
        } else if (ACTION_CAPTURE_DENIED.equals(a)) {
            pendingSolve = false;
            fail("Bạn đã từ chối quyền chụp màn hình. Bạn có thể chọn ảnh từ thư viện (menu ⋮).");
        } else if (ACTION_SOLVE_GALLERY.equals(a)) {
            addButton();
            solveGallery();
        }
        return START_NOT_STICKY;
    }

    // ------------------------------------------------------------------ nút nổi

    private void addButton() {
        if (btn != null) {
            return;
        }
        btn = new FloatButtonView(this);
        int size = UiUtil.dp(this, FloatButtonView.SIZE_DP);
        btnLp = new WindowManager.LayoutParams(size, size, UiUtil.overlayType(),
											   WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
											   | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
											   | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
											   PixelFormat.TRANSLUCENT);
        btnLp.gravity = Gravity.TOP | Gravity.START;
        btnLp.x = prefs.getInt("btn_x", screen.x - size);
        btnLp.y = prefs.getInt("btn_y", screen.y / 3);
        clampButton();
        btn.setOnTouchListener(btnTouch);
        try {
            wm.addView(btn, btnLp);
        } catch (Exception e) {
            btn = null;
            UiUtil.toast(this, "Không thể hiển thị nút nổi.");
            return;
        }
        buttonShown = true;
        prefs.setFloatingEnabled(true);
        syncButtonMode();
        wakeButton();
    }

    private void removeButton() {
        h.removeCallbacks(longPress);
        h.removeCallbacks(dimButton);
        safeRemove(btn);
        btn = null;
        buttonShown = false;
        prefs.setFloatingEnabled(false);
    }

    private void safeRemove(View v) {
        if (v == null) {
            return;
        }
        try {
            wm.removeViewImmediate(v);
        } catch (Exception ignored) {
        }
    }

    private void clampButton() {
        int inset = UiUtil.dp(this, 4);
        int maxX = Math.max(inset, screen.x - btnLp.width - inset);
        int maxY = Math.max(0, screen.y - btnLp.height);
        btnLp.x = Math.max(inset, Math.min(btnLp.x, maxX));
        btnLp.y = Math.max(0, Math.min(btnLp.y, maxY));
    }

    private void savePos() {
        prefs.putInt("btn_x", btnLp.x);
        prefs.putInt("btn_y", btnLp.y);
    }

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (!moved && btn != null) {
                longFired = true;
                btn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                openPanel();
            }
        }
    };

    private final Runnable dimButton = new Runnable() {
        @Override
        public void run() {
            if (btn != null && state != BUSY) {
                btn.animate().alpha(0.58f).setDuration(420).start();
            }
        }
    };

    private void wakeButton() {
        h.removeCallbacks(dimButton);
        if (btn != null) {
            btn.animate().alpha(0.96f).setDuration(120).start();
            h.postDelayed(dimButton, 2800L);
        }
    }

    private final View.OnTouchListener btnTouch = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (btn == null) {
                return false;
            }
            int slop = ViewConfiguration.get(FloatingService.this).getScaledTouchSlop() * 2;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    wakeButton();
                    downX = e.getRawX();
                    downY = e.getRawY();
                    startX = btnLp.x;
                    startY = btnLp.y;
                    moved = false;
                    longFired = false;
                    if (prefs.isZoom()) {
                        btn.setZoomed(true);
                    }
                    btn.setPressedGlow(true);
                    h.removeCallbacks(longPress);
                    h.postDelayed(longPress, LONG_PRESS_MS);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - downX;
                    float dy = e.getRawY() - downY;
                    if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                        moved = true;
                        h.removeCallbacks(longPress);
                    }
                    if (moved) {
                        btnLp.x = (int) (startX + dx);
                        btnLp.y = (int) (startY + dy);
                        clampButton();
                        try {
                            wm.updateViewLayout(btn, btnLp);
                        } catch (Exception ignored) {
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(longPress);
                    btn.setZoomed(false);
                    btn.setPressedGlow(false);
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                        if (moved) {
                            snapToEdge();
                            wakeButton();
                        } else if (!longFired) {
                            btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                            onTap();
                        }
                    }
                    return true;
                default:
                    return false;
            }
        }
    };

    private void snapToEdge() {
        int target = (btnLp.x + btnLp.width / 2 < screen.x / 2) ? 0 : screen.x - btnLp.width;
        ValueAnimator va = ValueAnimator.ofInt(btnLp.x, target);
        va.setDuration(160);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
				@Override
				public void onAnimationUpdate(ValueAnimator a) {
					if (btn == null) {
						return;
					}
					btnLp.x = (Integer) a.getAnimatedValue();
					try {
						wm.updateViewLayout(btn, btnLp);
					} catch (Exception ignored) {
					}
				}
			});
        va.addListener(new AnimatorListenerAdapter() {
				@Override
				public void onAnimationEnd(Animator animation) {
					if (btn != null) {
						savePos();
					}
				}
			});
        va.start();
    }

    private void onTap() {
        // Preserve original behavior: tap starts solving; tap again while busy stops it.
        if (state == BUSY) {
            stopSolve();
        } else {
            startSolve();
        }
    }

    // ------------------------------------------------------------------ giải bài

    private boolean precheck() {
        if (!SessionManager.isLoggedIn(this)) {
            fail("Phiên đăng nhập không còn hợp lệ. Hãy đăng nhập lại bằng token.");
            return false;
        }
        String model = prefs.getModel();
        solveModel = (model == null || model.trim().length() == 0)
			? GroqApiClient.DEFAULT_GEMINI_MODEL
			: model.trim();
        return true;
    }

    private void startSolve() {
        if (state == BUSY || !precheck()) {
            return;
        }
        token++;
        panelMessage = null;
        activeSolveMode = currentSolveMode;
        prefs.putInt("solve_mode", currentSolveMode);
        status = "Đang quét toàn bộ đề và phân tích câu hỏi…";
        statusError = false;
        setState(BUSY);
        openPanel();
        if (!CaptureService.isReady()) {
            pendingSolve = true;
            status = "Đang chờ cấp quyền chụp màn hình…";
            refreshPanel();
            if (!launch(CaptureActivity.intent(this, CaptureActivity.MODE_PROJECTION))) {
                pendingSolve = false;
                fail("Không thể mở màn hình xin quyền chụp màn hình.");
            }
            return;
        }
        captureAndSolve(token, 150);
    }

    private void stopSolve() {
        token++;
        pendingSolve = false;
        status = "Đã dừng";
        statusError = false;
        setState(IDLE);
        UiUtil.toast(this, "Đã dừng xử lý.");
    }

    private void solveGallery() {
        Bitmap b = galleryBitmap;
        galleryBitmap = null;
        if (b == null || state == BUSY || !precheck()) {
            return;
        }
        token++;
        panelMessage = null;
        activeSolveMode = currentSolveMode;
        prefs.putInt("solve_mode", currentSolveMode);
        status = "Đang quét toàn bộ ảnh và phân tích câu hỏi…";
        statusError = false;
        setState(BUSY);
        openPanel();
        analyzeAsync(b, token);
    }

    private void captureAndSolve(final int my, int delayMs) {
        setOverlaysVisible(false);
        h.postDelayed(new Runnable() {
				@Override
				public void run() {
					GroqApiClient.IO.execute(new Runnable() {
							@Override
							public void run() {
								Bitmap shot = CaptureService.grab();
								h.post(new Runnable() {
										@Override
										public void run() {
											setOverlaysVisible(true);
										}
									});
								if (my != token) {
									if (shot != null) shot.recycle();
									return;
								}
								if (shot == null) {
									failLater(my, "Không chụp được màn hình. Hãy thử lại hoặc chọn ảnh từ thư viện.");
									return;
								}
								if (ImageUtil.looksBlank(shot)) {
									shot.recycle();
									failLater(my, "Màn hình bị chặn chụp. Hãy chọn ảnh bài tập từ thư viện.");
									return;
								}
								analyze(shot, my);
							}
						});
				}
			}, delayMs);
    }

    private void analyzeAsync(final Bitmap b, final int my) {
        GroqApiClient.IO.execute(new Runnable() {
				@Override
				public void run() {
					analyze(b, my);
				}
			});
    }

    private void analyze(Bitmap shot, final int my) {
        try {
            AnswerParser.Result r = HomeworkAnalyzer.analyze(prefs.getApiKey(), solveModel, shot, activeSolveMode,
                    new HomeworkAnalyzer.ProgressListener() {
                        @Override public void onProgress(final String message) {
                            h.post(new Runnable() {
                                @Override public void run() {
                                    if (my != token || state != BUSY) return;
                                    status = message;
                                    refreshPanel();
                                }
                            });
                        }
                    });
            deliver(my, r);
        } catch (GroqApiClient.ApiException e) {
            failLater(my, e.getMessage());
        } catch (OutOfMemoryError e) {
            failLater(my, "Không đủ bộ nhớ để xử lý ảnh.");
        } catch (Exception e) {
            String message = e.getMessage();
            failLater(my, message == null || message.length() == 0
                    ? "Đã xảy ra lỗi khi phân tích ảnh. Vui lòng thử lại." : message);
        } finally {
            if (!shot.isRecycled()) {
                shot.recycle();
            }
        }
    }

    private String cleanText(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        if (t.length() == 0 || "null".equalsIgnoreCase(t)) {
            return "";
        }
        return t;
    }

    private String formatByMode(AnswerParser.Result r, int mode) {
        if (r == null) {
            return "Không đọc được kết quả từ ảnh.";
        }
        if (mode == AnswerPanelView.MODE_MCQ) {
            if (r.mc == null || r.mc.isEmpty()) {
                return "Không có đáp án trắc nghiệm (chuyển sang Tự luận hoặc Tất cả để xem).";
            }
            StringBuilder sb = new StringBuilder("Đáp án");
            for (int i = 0; i < r.mc.size(); i++) {
                AnswerParser.Mc m = r.mc.get(i);
                int qNum = (m != null && m.question > 0) ? m.question : (i + 1);
                String ans = (m != null) ? cleanText(m.answer).toUpperCase(Locale.ROOT) : "";
                if (ans.length() > 0) {
                    sb.append("\nCâu ").append(qNum).append(m != null && m.part != null ? m.part : "")
                            .append(": ").append(ans);
                    if (m != null && m.explanation != null && m.explanation.trim().length() > 0) {
                        sb.append("\nGiải thích: ").append(m.explanation.trim());
                    }
                }
            }
            return sb.toString().trim();
        }
        if (mode == AnswerPanelView.MODE_ESSAY) {
            if (r.essay == null || r.essay.isEmpty()) {
                return "Không có lời giải tự luận (chuyển sang Trắc nghiệm hoặc Tất cả để xem).";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < r.essay.size(); i++) {
                AnswerParser.Essay e = r.essay.get(i);
                String ans = (e != null) ? cleanText(e.answer) : "";
                if (ans.length() == 0) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                int qNum = (e != null && e.question > 0) ? e.question : (i + 1);
                sb.append("Tự luận\nCâu ").append(qNum).append(e != null && e.part != null ? e.part : "").append("\nĐáp án\n").append(ans);
            }
            return sb.toString().trim();
        }
        return formatAll(r);
    }

    private static final class AnswerDisplayRow {
        final int question;
        final String part;
        final String text;
        AnswerDisplayRow(int question, String part, String text) {
            this.question = question;
            this.part = part == null ? "" : part;
            this.text = text == null ? "" : text;
        }
    }

    private String formatAll(AnswerParser.Result r) {
        if (r == null) return "Không đọc được kết quả từ ảnh.";
        List<AnswerDisplayRow> rows = new ArrayList<AnswerDisplayRow>();
        if (r.mc != null) {
            for (int i = 0; i < r.mc.size(); i++) {
                AnswerParser.Mc m = r.mc.get(i);
                if (m == null) continue;
                int q = m.question > 0 ? m.question : (i + 1);
                String part = m.part == null ? "" : m.part;
                String answer = cleanText(m.answer).toUpperCase(Locale.ROOT);
                if (answer.length() == 0) continue;
                String text = "Câu " + q + part + ": " + answer;
                if (m.explanation != null && m.explanation.trim().length() > 0) {
                    text += "\nGiải thích: " + m.explanation.trim();
                }
                rows.add(new AnswerDisplayRow(q, part, text));
            }
        }
        if (r.essay != null) {
            for (int i = 0; i < r.essay.size(); i++) {
                AnswerParser.Essay e = r.essay.get(i);
                if (e == null) continue;
                int q = e.question > 0 ? e.question : (i + 1);
                String part = e.part == null ? "" : e.part;
                String answer = cleanText(e.answer);
                if (answer.length() == 0) continue;
                rows.add(new AnswerDisplayRow(q, part, "Câu " + q + part + " (Tự luận):\n" + answer));
            }
        }
        Collections.sort(rows, new Comparator<AnswerDisplayRow>() {
            @Override public int compare(AnswerDisplayRow a, AnswerDisplayRow b) {
                if (a.question != b.question) return a.question < b.question ? -1 : 1;
                return a.part.compareToIgnoreCase(b.part);
            }
        });
        if (rows.isEmpty()) {
            String fallback = cleanText(r.raw);
            return fallback.length() > 0 ? fallback : "Không đọc được kết quả từ ảnh.";
        }
        StringBuilder sb = new StringBuilder("KẾT QUẢ ĐÃ KIỂM TRA ĐỦ\n");
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) sb.append("\n\n");
            sb.append(rows.get(i).text);
        }
        return sb.toString().trim();
    }

    private void deliver(final int my, final AnswerParser.Result r) {
        h.post(new Runnable() {
				@Override
				public void run() {
					if (my != token) {
						return;
					}
					lastResult = r;
					statusError = false;
					panelMessage = null;
					status = "Hoàn thành • Đã kiểm tra " + r.detectedQuestionCount
                            + " câu, xử lý đủ " + r.processedQuestionCount + " mục";
					String histText = formatAll(r);
					HistoryManager.add(FloatingService.this, solveModel, "Hoàn thành", histText);
					// Display the result but return the floating button to its idle white state.
					setState(IDLE);
					openPanel();
				}
			});
    }

    private void failLater(final int my, final String msg) {
        h.post(new Runnable() {
				@Override
				public void run() {
					if (my != token) {
						return;
					}
					HistoryManager.add(FloatingService.this, solveModel, "Thất bại", msg);
					fail(msg);
				}
			});
    }

    private void fail(String msg) {
        pendingSolve = false;
        panelMessage = msg;
        status = "Lỗi";
        statusError = true;
        setState(IDLE);
        openPanel();
    }

    private boolean launch(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void setState(int s) {
        state = s;
        syncButtonMode();
        refreshPanel();
    }

    private void syncButtonMode() {
        if (btn == null) {
            return;
        }
        btn.setMode(state == BUSY ? FloatButtonView.MODE_BUSY
					: state == SHOWING ? FloatButtonView.MODE_DONE : FloatButtonView.MODE_IDLE);
        wakeButton();
    }

    private void setOverlaysVisible(boolean v) {
        int vis = v ? View.VISIBLE : View.INVISIBLE;
        if (btn != null) btn.setVisibility(vis);
        if (panel != null) panel.setVisibility(vis);
    }

    // ------------------------------------------------------------------ bảng đáp án

    private void openPanel() {
        screen = UiUtil.realSize(this);
        if (panel == null) {
            panel = new AnswerPanelView(this);
            panel.setSolveMode(currentSolveMode);
            panel.setListener(panelListener);
            int w = Math.min(UiUtil.dp(this, prefs.getPanelW()), screen.x - UiUtil.dp(this, 16));
            int hh = Math.min(UiUtil.dp(this, prefs.getPanelH()), screen.y - UiUtil.dp(this, 48));
            panelLp = new WindowManager.LayoutParams(w, hh, UiUtil.overlayType(),
													 WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
													 | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
													 | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
													 PixelFormat.TRANSLUCENT);
            panelLp.gravity = Gravity.TOP | Gravity.START;
            panelLp.x = prefs.getInt("panel_x", (screen.x - w) / 2);
            panelLp.y = prefs.getInt("panel_y", screen.y / 6);
            clampPanel();
            panel.setAlpha(0f);
            try {
                wm.addView(panel, panelLp);
            } catch (Exception e) {
                panel = null;
                return;
            }
            panel.animate().alpha(prefs.getPanelAlpha() / 100f).setDuration(140).start();
        }
        refreshPanel();
    }

    private void closePanel() {
        safeRemove(panel);
        panel = null;
    }

    private void clampPanel() {
        panelLp.width = Math.min(panelLp.width, screen.x);
        panelLp.height = Math.min(panelLp.height, screen.y);
        panelLp.x = Math.max(0, Math.min(panelLp.x, screen.x - panelLp.width));
        panelLp.y = Math.max(0, Math.min(panelLp.y, screen.y - panelLp.height));
    }

    private void refreshPanel() {
        if (panel == null) {
            return;
        }
        panel.setSolveMode(currentSolveMode);
        panel.setModeEnabled(state != BUSY);
        panel.setStatus(status, statusError);
        if (panelMessage != null && cleanText(panelMessage).length() > 0) {
            panel.showMessage(panelMessage);
        } else if (state == BUSY) {
            panel.showMessage("Đang kiểm kê toàn bộ câu hỏi. Kết quả chỉ hiển thị sau khi đã rà soát xong tất cả câu.");
        } else if (lastResult != null && lastResult.hasContent()) {
            String out = formatByMode(lastResult, currentSolveMode);
            panel.showMessage(out);
        } else {
            panel.showMessage("Nhấn nút để giải • Nhấn giữ nút để mở bảng");
        }
    }

    private final AnswerPanelView.Listener panelListener = new AnswerPanelView.Listener() {
        @Override
        public void onCollapse() {
            closePanel();
        }

        @Override
        public void onMenu() {
            showMenu();
        }

        @Override
        public void onRefresh() {
            if (state == BUSY) {
                stopSolve();
                return;
            }
            startSolve();
        }

        @Override
        public void onCopy() {
            String t = (panelMessage != null && cleanText(panelMessage).length() > 0)
				? panelMessage
				: (lastResult != null ? formatByMode(lastResult, currentSolveMode) : "");
            if (t.length() > 0) {
                UiUtil.copy(FloatingService.this, t);
            }
        }

        @Override
        public void onModeChange(int mode) {
            if (state == BUSY) {
                UiUtil.toast(FloatingService.this, "Đang phân tích đề. Vui lòng đợi hoàn tất rồi đổi chế độ.");
                return;
            }
            currentSolveMode = mode;
            prefs.putInt("solve_mode", mode);
            refreshPanel();
        }

        @Override
        public void onMove(int dx, int dy) {
            if (panel == null) return;
            panelLp.x += dx;
            panelLp.y += dy;
            clampPanel();
            try {
                wm.updateViewLayout(panel, panelLp);
            } catch (Exception ignored) {
            }
        }

        @Override
        public void onResize(int dw, int dh) {
            if (panel == null) return;
            panelLp.width = Math.max(UiUtil.dp(FloatingService.this, 190),
									 Math.min(panelLp.width + dw, screen.x - panelLp.x));
            panelLp.height = Math.max(UiUtil.dp(FloatingService.this, 160),
									  Math.min(panelLp.height + dh, screen.y - panelLp.y));
            try {
                wm.updateViewLayout(panel, panelLp);
            } catch (Exception ignored) {
            }
        }

        @Override
        public void onDragEnd() {
            if (panel == null) return;
            float d = getResources().getDisplayMetrics().density;
            prefs.setPanelSize(Math.round(panelLp.width / d), Math.round(panelLp.height / d));
            prefs.putInt("panel_x", panelLp.x);
            prefs.putInt("panel_y", panelLp.y);
        }
    };

    // ------------------------------------------------------------------ menu

    private void showMenu() {
        if (menuDialog != null && menuDialog.isShowing()) {
            return;
        }
        wakeButton();
        ContextThemeWrapper ctx = new ContextThemeWrapper(this,
                android.R.style.Theme_Material_Dialog_Alert);

        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiUtil.dp(this, 16), UiUtil.dp(this, 16),
                UiUtil.dp(this, 16), UiUtil.dp(this, 12));
        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xF21B2436, 0xF20D1423});
        panelBg.setCornerRadius(UiUtil.dp(this, 26));
        panelBg.setStroke(UiUtil.dp(this, 1), 0x557B8CA9);
        content.setBackground(panelBg);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brand = new LinearLayout(ctx);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView title = menuText(ctx, "NEBULA TOUCH", 16, 0xFFF7F8FF, true);
        TextView subtitle = menuText(ctx, "Truy cập nhanh • zinzon", 11, 0xFF9CAAC4, false);
        brand.addView(title);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-2, -2);
        subLp.topMargin = UiUtil.dp(this, 3);
        brand.addView(subtitle, subLp);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));

        FrameLayout close = new FrameLayout(ctx);
        close.setBackground(menuCircle(0x334B5B78, 0x557E8EAA));
        NebulaIconView closeIcon = new NebulaIconView(ctx, NebulaIconView.CLOSE, 0xFFE8EDFA);
        close.addView(closeIcon, new FrameLayout.LayoutParams(UiUtil.dp(this, 18),
                UiUtil.dp(this, 18), Gravity.CENTER));
        header.addView(close, new LinearLayout.LayoutParams(UiUtil.dp(this, 40), UiUtil.dp(this, 40)));
        close.setContentDescription("Đóng menu");
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismissMenu(); }
        });
        content.addView(header);

        TextView stateLine = menuText(ctx,
                statusError ? "●  Có lỗi cần chú ý" : state == BUSY ? "●  Đang xử lý" : "●  Sẵn sàng",
                11, statusError ? 0xFFFF8797 : state == BUSY ? 0xFF6BD9FF : 0xFF7AE1B8, false);
        stateLine.setPadding(0, UiUtil.dp(this, 12), 0, UiUtil.dp(this, 10));
        content.addView(stateLine);

        LinearLayout rowOne = menuRow(ctx);
        addMenuAction(rowOne, state == BUSY ? NebulaIconView.STOP : NebulaIconView.SOLVE,
                state == BUSY ? "Dừng giải" : "Giải nhanh", new Runnable() {
                    @Override public void run() {
                        if (state == BUSY) stopSolve(); else startSolve();
                    }
                });
        addMenuAction(rowOne, NebulaIconView.FILE, "Bảng đáp án", new Runnable() {
            @Override public void run() { openPanel(); }
        });
        addMenuAction(rowOne, NebulaIconView.IMAGE, "Chọn ảnh", new Runnable() {
            @Override public void run() {
                if (!launch(CaptureActivity.intent(FloatingService.this, CaptureActivity.MODE_GALLERY))) {
                    UiUtil.toast(FloatingService.this, "Không mở được thư viện ảnh.");
                }
            }
        });
        content.addView(rowOne);

        LinearLayout rowTwo = menuRow(ctx);
        addMenuAction(rowTwo, NebulaIconView.CHAT, "AI Chat", new Runnable() {
            @Override public void run() {
                launch(new Intent(FloatingService.this, ChatActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        });
        addMenuAction(rowTwo, NebulaIconView.SETTINGS, "Cài đặt", new Runnable() {
            @Override public void run() {
                launch(new Intent(FloatingService.this, SettingsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        });
        addMenuAction(rowTwo, NebulaIconView.CLOSE, "Ẩn nút nổi", new Runnable() {
            @Override public void run() {
                removeButton();
                UiUtil.toast(FloatingService.this, "Đã ẩn nút nổi.");
            }
        });
        content.addView(rowTwo);

        LinearLayout footer = new LinearLayout(ctx);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(0, UiUtil.dp(this, 12), 0, 0);
        TextView copy = menuText(ctx, "Sao chép kết quả", 11, 0xFFB9C5DB, true);
        copy.setPadding(UiUtil.dp(this, 8), UiUtil.dp(this, 8), UiUtil.dp(this, 8), UiUtil.dp(this, 8));
        copy.setBackground(menuTileBackground());
        copy.setGravity(Gravity.CENTER);
        footer.addView(copy, new LinearLayout.LayoutParams(0, UiUtil.dp(this, 38), 1f));
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String allText = (lastResult != null && lastResult.hasContent())
                        ? formatAll(lastResult) : (panelMessage != null ? panelMessage : "");
                if (allText.length() > 0) {
                    UiUtil.copy(FloatingService.this, allText);
                    UiUtil.toast(FloatingService.this, "Đã sao chép kết quả.");
                } else {
                    UiUtil.toast(FloatingService.this, "Chưa có kết quả để sao chép.");
                }
                dismissMenu();
            }
        });
        TextView exit = menuText(ctx, "Tắt dịch vụ", 11, 0xFFFFA1AE, true);
        exit.setGravity(Gravity.CENTER);
        exit.setPadding(UiUtil.dp(this, 8), UiUtil.dp(this, 8), UiUtil.dp(this, 8), UiUtil.dp(this, 8));
        LinearLayout.LayoutParams exitLp = new LinearLayout.LayoutParams(0, UiUtil.dp(this, 38), 1f);
        exitLp.leftMargin = UiUtil.dp(this, 8);
        footer.addView(exit, exitLp);
        exit.setBackground(menuTileBackground());
        exit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dismissMenu();
                quit();
            }
        });
        content.addView(footer);

        menuDialog = new AlertDialog.Builder(ctx).setView(content).create();
        menuDialog.setCancelable(true);
        menuDialog.setCanceledOnTouchOutside(true);
        Window window = menuDialog.getWindow();
        if (window != null) {
            window.setType(UiUtil.overlayType());
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.28f;
            window.setAttributes(lp);
        }
        try {
            menuDialog.show();
            if (menuDialog.getWindow() != null) {
                int maxWidth = Math.max(UiUtil.dp(this, 220), screen.x - UiUtil.dp(this, 28));
                menuDialog.getWindow().setLayout(Math.min(UiUtil.dp(this, 316), maxWidth),
                        WindowManager.LayoutParams.WRAP_CONTENT);
            }
        } catch (Exception e) {
            menuDialog = null;
        }
    }

    private TextView menuText(Context c, String text, int size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private LinearLayout menuRow(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = UiUtil.dp(this, 5);
        row.setLayoutParams(lp);
        return row;
    }

    private GradientDrawable menuCircle(int color, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(UiUtil.dp(this, 1), stroke);
        return d;
    }

    private GradientDrawable menuTileBackground() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x333C4D68, 0x22202C43});
        d.setCornerRadius(UiUtil.dp(this, 15));
        d.setStroke(UiUtil.dp(this, 1), 0x334D5C76);
        return d;
    }

    private void addMenuAction(LinearLayout row, int iconType, String label, final Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(UiUtil.dp(this, 4), UiUtil.dp(this, 8),
                UiUtil.dp(this, 4), UiUtil.dp(this, 7));
        tile.setBackground(menuTileBackground());

        FrameLayout iconBox = new FrameLayout(this);
        GradientDrawable iconBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x886F5BEB, 0x5540B7D5});
        iconBg.setShape(GradientDrawable.OVAL);
        iconBg.setStroke(UiUtil.dp(this, 1), 0x557C9BFF);
        iconBox.setBackground(iconBg);
        NebulaIconView icon = new NebulaIconView(this, iconType, 0xFFF5F7FF);
        iconBox.addView(icon, new FrameLayout.LayoutParams(UiUtil.dp(this, 22), UiUtil.dp(this, 22), Gravity.CENTER));
        tile.addView(iconBox, new LinearLayout.LayoutParams(UiUtil.dp(this, 42), UiUtil.dp(this, 42)));

        TextView text = menuText(this, label, 10, 0xFFE5EAF5, true);
        text.setGravity(Gravity.CENTER);
        text.setSingleLine(true);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(-1, -2);
        textLp.topMargin = UiUtil.dp(this, 7);
        tile.addView(text, textLp);

        LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(0, UiUtil.dp(this, 94), 1f);
        tileLp.setMargins(UiUtil.dp(this, 3), UiUtil.dp(this, 3),
                UiUtil.dp(this, 3), UiUtil.dp(this, 3));
        row.addView(tile, tileLp);
        tile.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dismissMenu();
                if (action != null) action.run();
            }
        });
        tile.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                }
                return false;
            }
        });
    }

    private void dismissMenu() {
        if (menuDialog != null) {
            try { menuDialog.dismiss(); } catch (Exception ignored) { }
            menuDialog = null;
        }
    }

    // ------------------------------------------------------------------ vòng đời

    private void quit() {
        token++;
        pendingSolve = false;
        h.removeCallbacksAndMessages(null);
        dismissMenu();
        closePanel();
        removeButton();
        CaptureService.stopSession(this);
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        screen = UiUtil.realSize(this);
        if (btn != null) {
            clampButton();
            try {
                wm.updateViewLayout(btn, btnLp);
            } catch (Exception ignored) {
            }
        }
        if (panel != null) {
            clampPanel();
            try {
                wm.updateViewLayout(panel, panelLp);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onDestroy() {
        token++;
        h.removeCallbacksAndMessages(null);
        closePanel();
        safeRemove(btn);
        btn = null;
        buttonShown = false;
        if (menuDialog != null) {
            try {
                menuDialog.dismiss();
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

