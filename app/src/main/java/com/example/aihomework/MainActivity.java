package com.example.aihomework;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

/** Runtime controls. Provider credentials are intentionally not exposed in the Android app. */
public class MainActivity extends Activity {
    private static final int RC_NOTIF = 77;
    private Switch swFloating;
    private boolean ignoreSwitch;

    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(Nav.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!SessionManager.isLoggedIn(this)) { startActivity(new Intent(this, LoginActivity.class)); finish(); return; }
        setContentView(R.layout.activity_main);
        Nav.attach(this, -1);
        UiUtil.applyInsets(findViewById(R.id.root));
        swFloating = (Switch) findViewById(R.id.swFloating);
        ((TextView)findViewById(R.id.tvAccount)).setText("Tài khoản: " + getSharedPreferences("nebula_token_session", MODE_PRIVATE).getString("account", "Đã xác thực"));
        findViewById(R.id.btnStart).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startFlow(); }});
        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }});
        findViewById(R.id.btnChat).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, ChatActivity.class)); }});
        findViewById(R.id.btnHistory).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, ResultActivity.class)); }});
        findViewById(R.id.btnFiles).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, FileVaultActivity.class)); }});
        swFloating.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton view, boolean checked) {
                if (ignoreSwitch) return;
                if (checked) {
                    if (!Settings.canDrawOverlays(MainActivity.this)) { setSwitch(false); askOverlayPermission(); return; }
                    FloatingService.start(MainActivity.this, FloatingService.ACTION_SHOW);
                } else if (FloatingService.buttonShown) {
                    startService(new Intent(MainActivity.this, FloatingService.class).setAction(FloatingService.ACTION_HIDE));
                }
            }
        });
        checkConnection();
    }

    @Override protected void onResume() { super.onResume(); Nav.refresh(this); if (swFloating != null) setSwitch(FloatingService.buttonShown); }

    private void checkConnection() {
        final TextView status = (TextView)findViewById(R.id.tvStatus);
        status.setText("Đang kiểm tra kết nối NEBULA…");
        // A small worker check is intentionally asynchronous to keep this screen responsive.
        GroqApiClient.IO.execute(new Runnable() { @Override public void run() {
            String text;
            try { WorkerApiClient.request("GET", "/health", null, null, 10000); text = "Đã kết nối máy chủ NEBULA"; }
            catch (Exception e) { text = e.getMessage() == null ? "Chưa kết nối Worker" : e.getMessage(); }
            final String result = text;
            GroqApiClient.MAIN.post(new Runnable() { @Override public void run() { if (!isFinishing()) status.setText(result); }});
        }});
    }

    private void setSwitch(boolean value) { ignoreSwitch = true; swFloating.setChecked(value); ignoreSwitch = false; }
    private void startFlow() {
        if (!SessionManager.isLoggedIn(this)) { startActivity(new Intent(this, LoginActivity.class)); finish(); return; }
        if (!Settings.canDrawOverlays(this)) { askOverlayPermission(); return; }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, RC_NOTIF); return;
        }
        proceedStart();
    }
    private void proceedStart() { FloatingService.start(this, FloatingService.ACTION_SHOW); startActivity(CaptureActivity.intent(this, CaptureActivity.MODE_PROJECTION)); }
    private void askOverlayPermission() {
        if (Build.VERSION.SDK_INT >= 23) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        }
    }
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results); if (code == RC_NOTIF) proceedStart();
    }
}
