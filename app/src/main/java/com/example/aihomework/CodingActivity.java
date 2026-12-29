package com.example.aihomework;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Separate coding workspace. It does not display or start the homework floating button. */
public class CodingActivity extends Activity {
    private static final int REQUEST_ZIP = 810;
    private static final String SYSTEM_PROMPT =
            "Bạn là NEBULA CODE, trợ lý lập trình chuyên nghiệp. Hãy làm rõ yêu cầu, chọn kiến trúc đơn giản " +
            "và tạo dự án có thể chạy được. Khi người dùng yêu cầu tạo website hoặc dự án nhiều tệp, " +
            "bắt buộc xuất từng tệp theo định dạng: một dòng FILE: đường/dẫn/tên_tệp, ngay sau đó là một " +
            "code fence chỉ chứa nội dung tệp. Ví dụ: FILE: index.html rồi đến ```html ... ```. " +
            "Không gộp nhiều tệp vào một code fence. Đặt tên tệp an toàn, tạo README.md hướng dẫn chạy, " +
            "không dùng placeholder cho phần cốt lõi. Nếu thiếu thông tin nhỏ, hãy chọn mặc định hợp lý. " +
            "Không đưa API key, mật khẩu hay secret thật vào mã nguồn. Trả lời bằng tiếng Việt, nêu cách chạy " +
            "và các giới hạn cần biết sau phần mã. Không hiển thị suy nghĩ nội bộ.";

    private EditText prompt;
    private Spinner modelSpinner;
    private Spinner typeSpinner;
    private CheckBox thinking;
    private Button generateButton;
    private Button zipButton;
    private TextView status;
    private TextView result;
    private String lastAnswer = "";
    private List<String> modelIds = new ArrayList<String>();
    private boolean busy;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Nav.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FloatingService.buttonShown) startService(new Intent(this, FloatingService.class).setAction(FloatingService.ACTION_HIDE));
        if (!SessionManager.isLoggedIn(this)) {
            startActivity(new Intent(this, LoginActivity.class)); finish(); return;
        }
        buildUi();
        loadModels();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = col();
        page.setPadding(dp(17), dp(15), dp(17), dp(28));
        scroll.addView(page);

        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = txt("N", 21, 0xFFFFFFFF, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(gradient(15, 0xFF735DFF, 0xFF25BFCB));
        header.addView(mark, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout names = col(); names.setPadding(dp(11), 0, 0, 0);
        names.addView(txt("NEBULA AI", 17, color(R.color.text), true));
        names.addView(txt("CODING WORKSPACE", 10, color(R.color.text_sub), true));
        header.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        TextView back = txt("Trang chủ", 12, color(R.color.text_sub), true);
        back.setPadding(dp(10), dp(10), dp(3), dp(10));
        back.setOnClickListener(v -> finish());
        header.addView(back);
        page.addView(header);

        LinearLayout tabs = row();
        tabs.setPadding(dp(5), dp(5), dp(5), dp(5));
        tabs.setBackground(gradient(15, color(R.color.card), color(R.color.card)));
        TextView studyTab = tab("✦  Giải bài tập", false);
        studyTab.setOnClickListener(v -> { startActivity(new Intent(this, HomeActivity.class)); finish(); });
        TextView codeTab = tab("⌘  Lập trình", true);
        tabs.addView(studyTab, new LinearLayout.LayoutParams(0, -2, 1));
        tabs.addView(codeTab, new LinearLayout.LayoutParams(0, -2, 1));
        add(page, tabs, 16);

        LinearLayout hero = col();
        hero.setPadding(dp(19), dp(20), dp(19), dp(20));
        hero.setBackground(gradient(22, 0xFF242D4E, 0xFF343365));
        hero.addView(txt("NEBULA STUDIO", 10, 0xFFBFCBFF, true));
        TextView title = txt("Biến ý tưởng thành sản phẩm.", 23, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2); tlp.topMargin = dp(8); hero.addView(title, tlp);
        TextView desc = txt("Tạo website, công cụ, API và dự án nhiều tệp. Xuất toàn bộ mã nguồn thành ZIP để lưu hoặc chia sẻ.", 13, 0xFFD4D9EA, false);
        tlp = new LinearLayout.LayoutParams(-1, -2); tlp.topMargin = dp(7); hero.addView(desc, tlp);
        add(page, hero, 17);

        add(page, txt("Bạn muốn xây dựng gì?", 17, color(R.color.text), true), 20);
        prompt = new EditText(this);
        prompt.setTextSize(14); prompt.setTextColor(color(R.color.text)); prompt.setHintTextColor(color(R.color.text_sub));
        prompt.setHint("Ví dụ: Tạo website bán hàng responsive, có trang sản phẩm, giỏ hàng, trang quản trị demo và hướng dẫn chạy…");
        prompt.setMinLines(5); prompt.setMaxLines(10); prompt.setGravity(Gravity.TOP | Gravity.LEFT);
        prompt.setPadding(dp(14), dp(13), dp(14), dp(13)); prompt.setBackground(gradient(15, color(R.color.card), color(R.color.card)));
        add(page, prompt, 8);

        add(page, txt("LOẠI DỰ ÁN", 10, color(R.color.text_sub), true), 16);
        typeSpinner = new Spinner(this);
        String[] types = {"Website / Web app", "Android app", "Python / Automation", "API / Backend", "HTML · CSS · JavaScript", "Dự án tùy chỉnh"};
        typeSpinner.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, types));
        add(page, typeSpinner, 5);

        add(page, txt("GEMINI MODEL", 10, color(R.color.text_sub), true), 14);
        modelSpinner = new Spinner(this);
        modelIds.add("gemini-helium"); modelIds.add("gemini-4-hydrogen"); modelIds.add("gemini-4-neon");
        modelIds.add("gemini-4-carbon"); modelIds.add("gemini-4-argon"); modelIds.add("gemini-3.8-flash"); modelIds.add("gemini-3.5-flash-lite");
        setModelAdapter(modelIds);
        add(page, modelSpinner, 5);

        thinking = new CheckBox(this);
        thinking.setText("Bật suy luận chuyên sâu (Thinking · HIGH)");
        thinking.setTextSize(12); thinking.setTextColor(color(R.color.text)); thinking.setChecked(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) thinking.setButtonTintList(android.content.res.ColorStateList.valueOf(color(R.color.blue)));
        add(page, thinking, 9);

        generateButton = new Button(this); generateButton.setText("TẠO MÃ NGUỒN  ✦"); generateButton.setAllCaps(false);
        generateButton.setTextColor(0xFFFFFFFF); generateButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        generateButton.setBackground(gradient(14, 0xFF735DFF, 0xFF25BFCB));
        add(page, generateButton, 13);
        generateButton.setOnClickListener(v -> generate());

        status = txt("Chọn model, mô tả dự án và nhấn Tạo mã nguồn.", 12, color(R.color.text_sub), false);
        add(page, status, 10);

        LinearLayout resultHead = row(); resultHead.setGravity(Gravity.CENTER_VERTICAL);
        resultHead.addView(txt("KẾT QUẢ", 10, color(R.color.text_sub), true), new LinearLayout.LayoutParams(0, -2, 1));
        zipButton = new Button(this); zipButton.setText("TẢI ZIP"); zipButton.setAllCaps(false); zipButton.setTextSize(11);
        zipButton.setEnabled(false); zipButton.setOnClickListener(v -> saveZip());
        resultHead.addView(zipButton, new LinearLayout.LayoutParams(-2, dp(42)));
        add(page, resultHead, 18);

        result = txt("Mã nguồn sau khi tạo sẽ hiển thị tại đây. Bạn có thể nhấn giữ để chọn và sao chép.", 13, color(R.color.text), false);
        result.setTextIsSelectable(true); result.setPadding(dp(14), dp(14), dp(14), dp(14));
        result.setBackground(gradient(15, color(R.color.card), color(R.color.card)));
        add(page, result, 8);

        TextView info = txt("Không có nút nổi trong khu vực Lập trình. NEBULA TOUCH chỉ dành cho tab Giải bài tập.", 11, color(R.color.text_sub), false);
        add(page, info, 16);
        setContentView(scroll);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(color(R.color.bg));
            getWindow().setNavigationBarColor(color(R.color.bg));
        }
    }

    private void loadModels() {
        status.setText("Đang đồng bộ danh sách model từ máy chủ…");
        GroqApiClient.IO.execute(() -> {
            final List<String> found = new ArrayList<String>();
            final boolean[] thinkingAllowed = new boolean[]{true};
            final String[] preferredModel = new String[]{"gemini-helium"};
            try {
                JSONObject data = WorkerApiClient.request("GET", "/ai/models", null, SessionManager.token(this), 15000);
                JSONArray arr = data.optJSONArray("models");
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    String id = arr.optString(i, ""); if (id.matches("[A-Za-z0-9._-]{3,80}")) found.add(id);
                }
                thinkingAllowed[0] = data.optBoolean("thinking_enabled", true);
                preferredModel[0] = data.optString("default_model", "gemini-helium");
            } catch (Exception ignored) { }
            GroqApiClient.MAIN.post(() -> {
                if (isFinishing()) return;
                if (!found.isEmpty()) {
                    modelIds.clear(); modelIds.addAll(found); setModelAdapter(modelIds);
                    int index = modelIds.indexOf(preferredModel[0]); modelSpinner.setSelection(index >= 0 ? index : 0);
                    status.setText("Đã tải " + modelIds.size() + " model được máy chủ cho phép.");
                } else status.setText("Không tải được danh sách model. Kiểm tra quyền Gemini của tài khoản và token.");
                thinking.setEnabled(thinkingAllowed[0]);
                thinking.setChecked(thinkingAllowed[0]);
                thinking.setText(thinkingAllowed[0] ? "Bật suy luận chuyên sâu (Thinking · HIGH)" : "Thinking đã tắt bởi Admin");
            });
        });
    }

    private void setModelAdapter(List<String> ids) {
        List<String> labels = new ArrayList<String>();
        for (String id : ids) {
            String label = id;
            if ("gemini-helium".equals(id)) label += " · Mặc định";
            else if ("gemini-4-hydrogen".equals(id)) label += " · Cân bằng";
            else if ("gemini-4-neon".equals(id)) label += " · Nhanh";
            else if ("gemini-4-carbon".equals(id)) label += " · Suy luận sâu";
            else if ("gemini-4-argon".equals(id)) label += " · Nhanh gọn";
            else if ("gemini-3.8-flash".equals(id)) label += " · Nhanh";
            else if ("gemini-3.5-flash-lite".equals(id)) label += " · Tiết kiệm";
            labels.add(label);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modelSpinner.setAdapter(adapter);
    }

    private void generate() {
        if (busy) return;
        final String idea = prompt.getText().toString().trim();
        if (idea.length() < 8) { status.setText("Hãy mô tả dự án cụ thể hơn (ít nhất 8 ký tự)."); return; }
        int selectedModel = modelSpinner.getSelectedItemPosition();
        final String model = selectedModel >= 0 && selectedModel < modelIds.size() ? modelIds.get(selectedModel) : "gemini-helium";
        final String type = String.valueOf(typeSpinner.getSelectedItem());
        final String level = thinking.isChecked() ? "high" : "low";
        final String userPrompt = "Loại dự án: " + type + "\nYêu cầu của khách hàng:\n" + idea +
                "\nHãy tạo mã nguồn đầy đủ cho dự án. Với website nhiều trang, tạo index.html, style.css, app.js và README.md nếu phù hợp. " +
                "Đảm bảo bố cục responsive trên điện thoại, giao diện hiện đại, các nút có hành vi thực tế và không giả vờ tích hợp thanh toán/API khi chưa có khóa.";
        busy = true; generateButton.setEnabled(false); generateButton.setText("ĐANG TẠO…");
        zipButton.setEnabled(false); status.setText("Đang gửi yêu cầu đến " + model + "…");
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(prompt.getWindowToken(), 0);
        GroqApiClient.IO.execute(() -> {
            String answer = null; String error = null;
            try {
                JSONObject response = WorkerApiClient.generate(SYSTEM_PROMPT, userPrompt, "", model, level);
                answer = response.optString("text", "");
                if (answer.trim().length() == 0) error = "Model không trả về mã nguồn.";
            } catch (Exception e) { error = e.getMessage() == null ? "Không thể kết nối Gemini." : e.getMessage(); }
            final String output = answer; final String failure = error;
            GroqApiClient.MAIN.post(() -> {
                busy = false; generateButton.setEnabled(true); generateButton.setText("TẠO MÃ NGUỒN  ✦");
                if (isFinishing()) return;
                if (output != null && output.trim().length() > 0) {
                    lastAnswer = output; result.setText(output);
                    int count = ZipExport.files(output).size();
                    zipButton.setEnabled(true);
                    status.setText("Hoàn tất · " + count + " tệp có thể đóng gói · Model: " + model + (thinking.isChecked() ? " · Thinking HIGH" : ""));
                } else status.setText(failure == null ? "Tạo mã nguồn thất bại." : failure);
            });
        });
    }

    private void saveZip() {
        if (lastAnswer.length() == 0) return;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "nebula-project.zip");
        startActivityForResult(intent, REQUEST_ZIP);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ZIP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                ZipExport.write(getContentResolver().openOutputStream(data.getData()), lastAnswer);
                Toast.makeText(this, "Đã lưu tệp ZIP dự án.", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "Không tạo được ZIP: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        }
    }

    private TextView tab(String text, boolean active) {
        TextView view = txt(text, 12, active ? 0xFFFFFFFF : color(R.color.text_sub), true);
        view.setGravity(Gravity.CENTER); view.setPadding(dp(9), dp(12), dp(9), dp(12));
        if (active) view.setBackground(gradient(12, 0xFF735DFF, 0xFF25BFCB));
        return view;
    }
    private LinearLayout col() { LinearLayout l = new LinearLayout(this); l.setOrientation(1); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(0); return l; }
    private void add(LinearLayout parent, View child, int top) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(top); parent.addView(child, lp); }
    private TextView txt(String s, int size, int color, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t; }
    private GradientDrawable gradient(int radius, int a, int b) { GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a,b}); d.setCornerRadius(dp(radius)); return d; }
    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private int color(int id) { return getResources().getColor(id); }
}
