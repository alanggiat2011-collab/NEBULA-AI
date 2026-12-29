package com.example.aihomework;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Dedicated learning centre; every subject opens the existing guided AI workspace. */
public class StudyActivity extends Activity {
    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Nav.wrap(base)); }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!SessionManager.isLoggedIn(this)) { startActivity(new Intent(this, LoginActivity.class)); finish(); return; }
        ScrollView sc = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(18), dp(20), dp(18), dp(28));
        root.setBackgroundColor(getResources().getColor(R.color.bg)); sc.addView(root);
        TextView back = label("‹   Trang chủ", 14, R.color.text_sub, false); root.addView(back);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); }});
        gap(root, 24); root.addView(label("TRUNG TÂM HỌC TẬP", 11, R.color.blue, true));
        root.addView(label("Giải bài tập", 29, R.color.text, true));
        root.addView(label("Chọn đúng chế độ để nhận lời giải dễ hiểu và có cấu trúc.", 13, R.color.text_sub, false));
        gap(root, 16);
        addCard(root, "01", "Giải bài theo đề", "Nhập nội dung, nhận hướng dẫn từng bước.",
                "Hãy giải bài tập sau bằng tiếng Việt. Trình bày từng bước, nêu công thức và kiểm tra kết quả:\n\n");
        addCard(root, "02", "Giải bằng hình ảnh", "Chọn ảnh rõ nét để AI đọc đề và phân tích.",
                "Hãy đọc đề trong hình ảnh và giải thích từng bước bằng tiếng Việt.");
        addCard(root, "03", "Toán học", "Đại số, hình học, phương trình và bài toán thực tế.",
                "Bạn là gia sư Toán. Hãy giải bài sau từng bước, giải thích công thức và kiểm tra kết quả:\n\n");
        addCard(root, "04", "Ngữ văn & ngoại ngữ", "Đọc hiểu, dàn ý, ngữ pháp và cách diễn đạt.",
                "Hãy hướng dẫn bài tập Ngữ văn hoặc ngoại ngữ sau. Nêu cách làm, dàn ý và ví dụ phù hợp:\n\n");
        addCard(root, "05", "Khoa học", "Vật lý, hóa học, sinh học và kiến thức tự nhiên.",
                "Hãy giải thích và giải bài khoa học sau theo từng bước, kèm đơn vị và kiểm tra kết quả:\n\n");
        addCard(root, "06", "Trắc nghiệm", "Phân tích từng lựa chọn, giải thích đáp án.",
                "Hãy phân tích câu hỏi trắc nghiệm sau, chọn đáp án và giải thích từng lựa chọn:\n\n");
        setContentView(sc);
        if (Nav.animations(this)) { root.setAlpha(0f); root.animate().alpha(1f).setDuration(260).start(); }
    }
    private void addCard(LinearLayout root, String number, String name, String desc, final String prompt) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(1); card.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(getResources().getColor(R.color.card)); bg.setCornerRadius(dp(17));
        bg.setStroke(dp(1), getResources().getColor(R.color.text_sub) & 0x2AFFFFFF); card.setBackground(bg);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.topMargin = dp(9); root.addView(card, cp);
        card.addView(label(number, 11, R.color.blue, true));
        TextView heading = label(name, 17, R.color.text, true); LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2); hp.topMargin = dp(7); card.addView(heading, hp);
        TextView detail = label(desc, 12, R.color.text_sub, false); LinearLayout.LayoutParams dpv = new LinearLayout.LayoutParams(-1, -2); dpv.topMargin = dp(4); card.addView(detail, dpv);
        TextView action = label("Bắt đầu  →", 13, R.color.blue, true); LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2); ap.topMargin = dp(11); card.addView(action, ap);
        card.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            Intent i = new Intent(StudyActivity.this, ChatActivity.class); i.putExtra("prefill", prompt);
            if (prompt.startsWith("Hãy đọc đề")) i.putExtra("pick", true); startActivity(i);
        }});
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(getResources().getColor(color));
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return v;
    }
    private void gap(LinearLayout p, int h) { View v = new View(this); p.addView(v, new LinearLayout.LayoutParams(1, dp(h))); }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
}
