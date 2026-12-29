package com.example.aihomework;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ScrollView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import org.json.JSONObject;

/** NEBULA token gate. Every saved session is revalidated against Worker on launch. */
public class LoginActivity extends Activity {
    private EditText tokenInput;
    private Button loginButton;
    private TextView status;
    private CheckBox rememberCheck;
    private boolean showing;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Nav.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setSystemBars();
        if (SessionManager.isLoggedIn(this)) { revalidateSavedSession(); return; }
        buildScreen();
    }

    private void setSystemBars() {
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(getResources().getColor(R.color.bg));
            getWindow().setNavigationBarColor(getResources().getColor(R.color.bg));
        }
        if (Build.VERSION.SDK_INT >= 23 && !Nav.dark(this))
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                    (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
    }

    private void revalidateSavedSession() {
        status = new TextView(this);
        status.setText("Đang kiểm tra phiên đăng nhập…");
        status.setTextColor(getColorCompat(R.color.text_sub));
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        LinearLayout page = new LinearLayout(this); page.setGravity(Gravity.CENTER); page.setOrientation(1);
        page.setPadding(dp(24), dp(24), dp(24), dp(24)); page.setBackgroundColor(getColorCompat(R.color.bg));
        ProgressBar bar = new ProgressBar(this); page.addView(bar, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(16); page.addView(status, lp);
        setContentView(page);
        final String saved = SessionManager.token(this);
        new Thread(new Runnable() { @Override public void run() {
            boolean valid = false;
            boolean revoked = false;
            String message = "Phiên đăng nhập đã hết hạn. Nhập lại token.";
            try {
                JSONObject r = WorkerApiClient.verifyToken(saved);
                valid = r.optBoolean("success", false);
                message = r.optString("message", message);
            } catch (WorkerApiClient.ApiException e) {
                revoked = e.code == 401;
                message = e.getMessage() == null ? message : e.getMessage();
            } catch (Exception e) {
                message = "Không thể xác minh phiên. Kiểm tra mạng và Worker rồi thử lại.";
            }
            final boolean ok = valid;
            final boolean clear = revoked;
            final String msg = message;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (ok) openHome(); else {
                    if (clear) SessionManager.logout(LoginActivity.this);
                    buildScreen();
                    status.setText(msg);
                }
            }});
        }}).start();
    }

    private void buildScreen() {
        final int bg = getColorCompat(R.color.bg), card = getColorCompat(R.color.card);
        final int fg = getColorCompat(R.color.text), sub = getColorCompat(R.color.text_sub);
        final int accent = getColorCompat(R.color.blue);
        LinearLayout page = new LinearLayout(this); page.setOrientation(1); page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(24), dp(30), dp(24), dp(24)); page.setBackgroundColor(bg);
        TextView logo = text("N", 30, 0xFFFFFFFF, true); logo.setGravity(Gravity.CENTER);
        GradientDrawable logoGradient = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF735DFF, 0xFF25BFCB});
        logoGradient.setCornerRadius(dp(21)); logo.setBackground(logoGradient); logo.setElevation(dp(7));
        page.addView(logo, new LinearLayout.LayoutParams(dp(68), dp(68)));
        TextView brand = text("NEBULA AI", 27, fg, true); LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2); bp.topMargin = dp(17); page.addView(brand, bp);
        page.addView(text("HỌC TẬP  ·  LẬP TRÌNH  ·  SÁNG TẠO", 10, accent, true));
        page.addView(text("Một tài khoản, hai không gian làm việc", 13, sub, false));

        LinearLayout panel = new LinearLayout(this); panel.setOrientation(1); panel.setPadding(dp(20), dp(22), dp(20), dp(20));
        panel.setBackground(shape(card, dp(22), getColorCompat(R.color.text_sub) & 0x22FFFFFF));
        if (Build.VERSION.SDK_INT >= 21) panel.setElevation(dp(8));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.topMargin = dp(34); page.addView(panel, pp);
        panel.addView(text("Đăng nhập bằng Token", 21, fg, true));
        panel.addView(text("Nhập token đã nhận từ Admin hoặc trang GetKey chính thức.", 13, sub, false));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) panel.getChildAt(1).getLayoutParams(); lp.topMargin = dp(6); panel.getChildAt(1).setLayoutParams(lp);
        TextView caption = text("TOKEN TRUY CẬP", 11, sub, true); lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(22); panel.addView(caption, lp);

        LinearLayout field = new LinearLayout(this); field.setGravity(Gravity.CENTER_VERTICAL); field.setPadding(dp(12), 0, dp(8), 0);
        field.setBackground(shape(bg, dp(13), getColorCompat(R.color.text_sub) & 0x44FFFFFF));
        tokenInput = new EditText(this); tokenInput.setSingleLine(true); tokenInput.setTextColor(fg); tokenInput.setHintTextColor(sub);
        tokenInput.setHint("NBL-XXXX-XXXX-XXXX"); tokenInput.setBackgroundColor(0x00000000);
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tokenInput.setPadding(dp(3), dp(13), dp(3), dp(13));
        field.addView(tokenInput, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView eye = text("HIỆN", 11, accent, true); eye.setPadding(dp(8), dp(14), dp(2), dp(14));
        eye.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            showing = !showing;
            tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS |
                    (showing ? 0 : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            tokenInput.setSelection(tokenInput.length()); eye.setText(showing ? "ẨN" : "HIỆN");
        }});
        field.addView(eye); lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(9); panel.addView(field, lp);

        status = text("Token sẽ được xác thực trực tuyến trước khi mở ứng dụng.", 12, sub, false);
        lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12); panel.addView(status, lp);
        loginButton = new Button(this); loginButton.setText("ĐĂNG NHẬP  →"); loginButton.setAllCaps(false); loginButton.setTextColor(0xFFFFFFFF);
        loginButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        GradientDrawable loginGradient = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF735DFF, 0xFF25BFCB});
        loginGradient.setCornerRadius(dp(14)); loginButton.setBackground(loginGradient);
        lp = new LinearLayout.LayoutParams(-1, dp(52)); lp.topMargin = dp(20); panel.addView(loginButton, lp);
        loginButton.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { verify(); }});

        rememberCheck = new CheckBox(this);
        rememberCheck.setText("Lưu đăng nhập trên thiết bị này");
        rememberCheck.setTextSize(12);
        rememberCheck.setTextColor(sub);
        if (Build.VERSION.SDK_INT >= 21) rememberCheck.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));
        rememberCheck.setChecked(true);
        lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(10); panel.addView(rememberCheck, lp);

        TextView getToken = text("Chưa có token?  Nhận token tại GetKey  ↗", 13, accent, true);
        getToken.setGravity(Gravity.CENTER);
        getToken.setPadding(dp(8), dp(15), dp(8), dp(8));
        getToken.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            try {
                if (AppConfig.GETKEY_URL == null || AppConfig.GETKEY_URL.contains("YOUR-")) {
                    showStatus("Chưa cấu hình địa chỉ trang GetKey trong AppConfig.java.", false); return;
                }
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(AppConfig.GETKEY_URL)));
            } catch (Exception e) { showStatus("Không mở được trang GetKey. Hãy thử lại trong Chrome.", false); }
        }});
        panel.addView(getToken, new LinearLayout.LayoutParams(-1, -2));

        TextView footer = text("GETKEY VÀ ADMIN LÀ HAI TRANG RIÊNG BIỆT", 10, sub, true);
        lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(22); page.addView(footer, lp);
        ScrollView wrapper = new ScrollView(this);
        wrapper.setFillViewport(true);
        wrapper.addView(page);
        setContentView(wrapper);
        panel.setAlpha(0f); panel.setTranslationY(dp(16)); panel.animate().alpha(1f).translationY(0).setDuration(360).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void verify() {
        final String token = tokenInput.getText().toString().trim();
        final boolean remember = rememberCheck != null && rememberCheck.isChecked();
        if (token.length() < 10) { showStatus("Token chưa đúng định dạng.", false); return; }
        loginButton.setEnabled(false); loginButton.setText("ĐANG XÁC THỰC…");
        showStatus("Đang kiểm tra quyền truy cập…", true);
        new Thread(new Runnable() { @Override public void run() {
            boolean ok = false; String account = ""; String message = "Token không hợp lệ, đã hết hạn hoặc bị thu hồi.";
            try {
                JSONObject result = WorkerApiClient.verifyToken(token);
                ok = result.optBoolean("success", false); account = result.optString("account", "");
                message = result.optString("message", message);
                if (ok) SessionManager.save(LoginActivity.this, token, account, remember);
            } catch (Exception e) { message = e.getMessage() == null ? "Không thể kết nối máy chủ." : e.getMessage(); }
            final boolean passed = ok; final String msg = message;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (loginButton == null) return;
                loginButton.setEnabled(true); loginButton.setText("ĐĂNG NHẬP  →"); showStatus(msg, passed);
                if (passed) loginButton.postDelayed(new Runnable() { @Override public void run() { openHome(); }}, 350);
            }});
        }}).start();
    }

    private void showStatus(String message, boolean neutralOrSuccess) {
        if (status != null) { status.setText(message); status.setTextColor(getColorCompat(neutralOrSuccess ? R.color.green : R.color.red)); }
    }
    private void openHome() { startActivity(new Intent(this, HomeActivity.class)); finish(); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius);
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private int getColorCompat(int id) { return Build.VERSION.SDK_INT >= 23 ? getColor(id) : getResources().getColor(id); }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
}
