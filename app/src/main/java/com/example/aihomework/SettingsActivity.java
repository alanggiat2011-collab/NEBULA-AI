package com.example.aihomework;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    private static final int[] COLORS = {0xFF22C55E, 0xFF3B82F6, 0xFFEF4444, 0xFFF59E0B};
    private static final String[] COLOR_NAMES = {"Xanh lá", "Xanh dương", "Đỏ", "Vàng"};
    private static final int ALPHA_MIN = 30;
    private static final int W_MIN = 200;
    private static final int H_MIN = 200;

    private AppPreferences prefs;
    private TextView tvAlpha;
    private TextView tvW;
    private TextView tvH;

    private abstract static class Seek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar s) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar s) {
        }
    }

    @Override
    protected void onActivityResult(int code, int result, android.content.Intent data) {
        super.onActivityResult(code, result, data);
        Backup.handle(this, code, result, data);
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Nav.wrap(base));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refresh(this);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!SessionManager.isLoggedIn(this)) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_settings);
        Nav.attach(this, 3);
        UiUtil.applyInsets(findViewById(R.id.root));
        prefs = new AppPreferences(this);

        Switch swZoom = (Switch) findViewById(R.id.swZoom);
        swZoom.setChecked(prefs.isZoom());
        swZoom.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean c) {
                prefs.setZoom(c);
            }
        });
        Switch swHl = (Switch) findViewById(R.id.swHighlight);
        swHl.setChecked(prefs.isHighlight());
        swHl.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean c) {
                prefs.setHighlight(c);
            }
        });

        Spinner spColor = (Spinner) findViewById(R.id.spColor);
        ArrayAdapter<String> ca = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, COLOR_NAMES);
        ca.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spColor.setAdapter(ca);
        int cur = 0;
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i] == prefs.getMarkColor()) cur = i;
        }
        spColor.setSelection(cur, false);
        spColor.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                prefs.setMarkColor(COLORS[pos]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> p) {
            }
        });

        tvAlpha = (TextView) findViewById(R.id.tvAlpha);
        SeekBar sbAlpha = (SeekBar) findViewById(R.id.sbAlpha);
        sbAlpha.setMax(100 - ALPHA_MIN);
        sbAlpha.setProgress(prefs.getPanelAlpha() - ALPHA_MIN);
        showAlpha(prefs.getPanelAlpha());
        sbAlpha.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                prefs.setPanelAlpha(p + ALPHA_MIN);
                showAlpha(p + ALPHA_MIN);
            }
        });

        tvW = (TextView) findViewById(R.id.tvPanelW);
        SeekBar sbW = (SeekBar) findViewById(R.id.sbW);
        sbW.setMax(360 - W_MIN);
        sbW.setProgress(Math.max(0, prefs.getPanelW() - W_MIN));
        showW(prefs.getPanelW());
        sbW.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                prefs.setPanelSize(p + W_MIN, prefs.getPanelH());
                showW(p + W_MIN);
            }
        });

        tvH = (TextView) findViewById(R.id.tvPanelH);
        SeekBar sbH = (SeekBar) findViewById(R.id.sbH);
        sbH.setMax(480 - H_MIN);
        sbH.setProgress(Math.max(0, prefs.getPanelH() - H_MIN));
        showH(prefs.getPanelH());
        sbH.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                prefs.setPanelSize(prefs.getPanelW(), p + H_MIN);
                showH(p + H_MIN);
            }
        });

        findViewById(R.id.btnClearHistory).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm("Xóa toàn bộ lịch sử?", new Runnable() {
                    @Override
                    public void run() {
                        HistoryManager.clear(SettingsActivity.this);
                        UiUtil.toast(SettingsActivity.this, "Đã xóa lịch sử");
                    }
                });
            }
        });
        findViewById(R.id.btnAbout).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this, android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle("NEBULA AI")
                        .setMessage("Trợ lý học tập, giải bài tập, quản lý lịch và lưu trữ tệp.\n\n"
                                + "• AI được xử lý qua NEBULA Worker; khóa Gemini không nằm trong APK.\n"
                                + "• Mỗi yêu cầu được kiểm tra token và quyền tài khoản ở máy chủ.\n"
                                + "• Hãy sử dụng ứng dụng để học tập và ôn luyện có trách nhiệm.\n\n"
                                + "NEBULA AI — Learning Workspace.")
                        .setPositiveButton("Đóng", null)
                        .show();
            }
        });
    }

    private void showAlpha(int v) {
        tvAlpha.setText("Độ trong suốt bảng đáp án: " + v + "%");
    }

    private void showW(int v) {
        tvW.setText("Chiều rộng bảng: " + v + " dp");
    }

    private void showH(int v) {
        tvH.setText("Chiều cao bảng: " + v + " dp");
    }

    private void confirm(String msg, final Runnable onYes) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setMessage(msg)
                .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        onYes.run();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
