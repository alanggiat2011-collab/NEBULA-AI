package com.example.aihomework;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.net.Uri;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Trang chủ: lối tắt và số liệu thật từ dữ liệu trên máy. */
public class HomeActivity extends Activity {
    private LinearLayout live;
    private final List<ObjectAnimator> orbs = new ArrayList<ObjectAnimator>();

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Nav.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!SessionManager.isLoggedIn(this)) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        root.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(root);

        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout logo = new FrameLayout(this);
        logo.setBackground(gradient(24, 0xFF7568C9, 0xFF4A7B86));
        NebulaIconView logoIcon = new NebulaIconView(this, NebulaIconView.STAR, 0xFFFFFFFF);
        logo.addView(logoIcon, new FrameLayout.LayoutParams(dp(25), dp(25), Gravity.CENTER));
        header.addView(logo, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout titles = column();
        titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(bold("NEBULA AI", 20));
        titles.addView(label("Trợ lý học tập thông minh", 12, color(R.color.text_sub)));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        TextView logout = label("Thoát", 12, color(R.color.text_sub));
        logout.setPadding(dp(10), dp(10), dp(4), dp(10));
        logout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SessionManager.logout(HomeActivity.this);
                startActivity(new Intent(HomeActivity.this, LoginActivity.class));
                finish();
            }
        });
        header.addView(logout);
        root.addView(header);

        // Two clearly separated workspaces: solving and software development.
        LinearLayout workspaceTabs = row();
        workspaceTabs.setPadding(dp(5), dp(5), dp(5), dp(5));
        workspaceTabs.setBackground(gradient(16, color(R.color.card), color(R.color.card)));
        TextView solveTab = bold("✦  Giải bài tập", 13);
        solveTab.setGravity(Gravity.CENTER);
        solveTab.setTextColor(0xFFFFFFFF);
        solveTab.setPadding(dp(12), dp(12), dp(12), dp(12));
        solveTab.setBackground(gradient(12, 0xFF735DFF, 0xFF25BFCB));
        TextView codeTab = label("⌘  Lập trình", 13, color(R.color.text_sub));
        codeTab.setGravity(Gravity.CENTER);
        codeTab.setPadding(dp(12), dp(12), dp(12), dp(12));
        codeTab.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            if (FloatingService.buttonShown) startService(new Intent(HomeActivity.this, FloatingService.class).setAction(FloatingService.ACTION_HIDE));
            startActivity(new Intent(HomeActivity.this, CodingActivity.class));
            if (Nav.animations(HomeActivity.this)) overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }});
        workspaceTabs.addView(solveTab, new LinearLayout.LayoutParams(0, -2, 1));
        workspaceTabs.addView(codeTab, new LinearLayout.LayoutParams(0, -2, 1));
        add(root, workspaceTabs, 16);

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        add(root, bold(hour < 11 ? "Chào buổi sáng!" : hour < 18 ? "Chào buổi chiều!" : "Chào buổi tối!", 26), 24);
        add(root, label("Bạn muốn học gì hôm nay?\n" + new SimpleDateFormat("EEEE, d/M/yyyy",
                new Locale("vi")).format(new Date()), 14, color(R.color.text_sub)), 4);

        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(gradient(24, 0xFF383D57, 0xFF29464E));
        if (Build.VERSION.SDK_INT >= 21) hero.setClipToOutline(true);
        orb(hero, 140, Gravity.TOP | Gravity.RIGHT);
        orb(hero, 90, Gravity.BOTTOM | Gravity.RIGHT);
        LinearLayout text = column();
        text.setPadding(dp(20), dp(20), dp(20), dp(20));
        text.addView(label("NEBULA AI ASSISTANT", 12, 0xFFDDE4FF));
        TextView slogan = label("Trợ lý học tập thông minh của bạn.", 22, 0xFFFFFFFF);
        slogan.setTypeface(null, Typeface.BOLD);
        slogan.setPadding(0, dp(8), dp(64), dp(16));
        text.addView(slogan);
        TextView start = label("Bắt đầu trò chuyện  →", 15, 0xFF3B2A9E);
        start.setBackground(gradient(16, 0xFFFFFFFF, 0xFFFFFFFF));
        start.setPadding(dp(18), dp(12), dp(18), dp(12));
        click(start, chat());
        text.addView(start, new LinearLayout.LayoutParams(-2, -2));
        hero.addView(text);
        add(root, hero, 20);

        add(root, bold("Truy cập nhanh", 17), 24);
        String[][] cards = {{"AI Chat", "Hỏi đáp cùng AI"}, {"Giải bài tập", "Lời giải từng bước"},
                {"Hỏi bằng ảnh", "Phân tích ảnh đề"}, {"Tạo trắc nghiệm", "Ôn tập theo chủ đề"},
                {"Lịch học", "Kế hoạch, nhắc lịch"}, {"Bài đã giải", "Xem lại lời giải"},
                {"Tệp của tôi", "PDF, DOCX, TXT, ảnh"}};
        int[] cardIcons = {NebulaIconView.CHAT, NebulaIconView.SOLVE, NebulaIconView.IMAGE,
                NebulaIconView.QUIZ, NebulaIconView.CALENDAR, NebulaIconView.HISTORY, NebulaIconView.HISTORY};
        Intent[] targets = {chat(), new Intent(this, StudyActivity.class), chat().putExtra("pick", true),
                chat().putExtra("prefill", "Tạo 10 câu hỏi trắc nghiệm kèm đáp án về: "),
                new Intent(this, CalendarActivity.class), new Intent(this, ResultActivity.class),
                new Intent(this, FileVaultActivity.class)};
        int[] tints = {0x8B82F6, 0x8B82F6, 0x8B82F6, 0x8B82F6, 0x8B82F6, 0x8B82F6, 0x8B82F6};
        LinearLayout line = null;
        for (int i = 0; i < cards.length; i++) {
            if (i % 2 == 0) {
                line = row();
                line.setBaselineAligned(false);
                root.addView(line);
            }
            LinearLayout card = column();
            card.setPadding(dp(14), dp(14), dp(14), dp(14));
            card.setBackground(gradient(18, color(R.color.card), 0x33000000 | tints[i]));
            FrameLayout iconBox = new FrameLayout(this);
            iconBox.setBackground(gradient(14, 0x55000000 | tints[i], 0x22000000 | tints[i]));
            NebulaIconView icon = new NebulaIconView(this, cardIcons[i], 0xFFEAF0FF);
            iconBox.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            card.addView(iconBox, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView name = bold(cards[i][0], 15);
            name.setPadding(0, dp(10), 0, 0);
            card.addView(name);
            card.addView(label(cards[i][1], 12, color(R.color.text_sub)));
            click(card, targets[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            lp.setMargins(i % 2 == 0 ? 0 : dp(6), dp(6), i % 2 == 0 ? dp(6) : 0, dp(6));
            line.addView(card, lp);
        }

        add(root, bold("Nút nổi giải bài tập", 17), 22);
        LinearLayout floatingCard = row();
        floatingCard.setGravity(Gravity.CENTER_VERTICAL);
        floatingCard.setPadding(dp(14), dp(13), dp(14), dp(13));
        floatingCard.setBackground(gradient(18, color(R.color.card), 0x2238A89D));
        LinearLayout floatingText = column();
        floatingText.addView(bold("NEBULA TOUCH", 14));
        floatingText.addView(label("Chỉ dùng trong không gian Giải bài tập", 11, color(R.color.text_sub)));
        floatingCard.addView(floatingText, new LinearLayout.LayoutParams(0, -2, 1));
        TextView floatingButton = bold(FloatingService.buttonShown ? "ĐANG BẬT" : "BẬT NÚT NỔI", 11);
        floatingButton.setTextColor(0xFFFFFFFF);
        floatingButton.setGravity(Gravity.CENTER);
        floatingButton.setPadding(dp(12), dp(11), dp(12), dp(11));
        floatingButton.setBackground(gradient(13, 0xFF735DFF, 0xFF25BFCB));
        floatingCard.addView(floatingButton, new LinearLayout.LayoutParams(-2, -2));
        floatingButton.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            if (FloatingService.buttonShown) {
                startService(new Intent(HomeActivity.this, FloatingService.class).setAction(FloatingService.ACTION_HIDE));
                floatingButton.setText("BẬT NÚT NỔI");
            } else if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(HomeActivity.this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                Toast.makeText(HomeActivity.this, "Hãy cấp quyền hiển thị trên ứng dụng khác, rồi quay lại.", Toast.LENGTH_LONG).show();
            } else {
                FloatingService.start(HomeActivity.this, FloatingService.ACTION_SHOW);
                floatingButton.setText("ĐANG BẬT");
            }
        }});
        add(root, floatingCard, 8);

        live = column();
        root.addView(live);
        setContentView(scroll);
        Nav.attach(this, 0);
        if (Nav.animations(this)) {
            for (int i = 1; i < root.getChildCount(); i++) {
                View v = root.getChildAt(i);
                v.setAlpha(0f);
                v.setTranslationY(dp(24));
                v.animate().alpha(1f).translationY(0f).setStartDelay(i * 55L).setDuration(260);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refresh(this);
        fill();
        if (Nav.animations(this)) for (ObjectAnimator a : orbs) a.start();
    }

    @Override
    protected void onPause() {
        for (ObjectAnimator a : orbs) a.cancel();
        super.onPause();
    }

    private void fill() {
        live.removeAllViews();
        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.YEAR) * 10000 + (now.get(Calendar.MONTH) + 1) * 100 + now.get(Calendar.DATE);
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        JSONArray study = ReminderReceiver.all(this);
        int total = 0, done = 0;
        JSONObject next = null;
        for (int i = 0; i < study.length(); i++) {
            JSONObject o = study.optJSONObject(i);
            if (!CalendarActivity.occurs(o, today)) continue;
            total++;
            if (CalendarActivity.isDone(o, today)) done++;
            else if (o.optInt("end") > minute && (next == null || o.optInt("start") < next.optInt("start"))) next = o;
        }
        add(live, bold("Tổng quan hôm nay", 17), 24);
        String summary = total == 0 ? "Chưa có lịch học hôm nay. Chạm để thêm."
                : "Đã xong " + done + "/" + total + " nhiệm vụ";
        if (next != null) {
            summary += "\nSắp tới: " + String.format(Locale.US, "%02d:%02d", next.optInt("start") / 60,
                    next.optInt("start") % 60) + " " + next.optString("title");
        }
        entry(summary, new Intent(this, CalendarActivity.class));
        if (total > 0) {
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(total);
            bar.setProgress(done);
            add(live, bar, 4);
        }

        JSONArray chats = ChatStore.all(this);
        List<HistoryManager.Entry> solved = HistoryManager.list(this);
        add(live, bold("Hoạt động gần đây", 17), 24);
        add(live, label(solved.size() + " bài đã giải  •  " + chats.length() + " cuộc trò chuyện",
                12, color(R.color.text_sub)), 2);
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
        for (int i = 0; i < Math.min(3, chats.length()); i++) {
            JSONObject o = chats.optJSONObject(i);
            entry(o.optString("title") + "\n" + f.format(new Date(o.optLong("updated"))),
                    chat().putExtra("id", o.optLong("id")));
        }
        if (!solved.isEmpty()) {
            entry("Bài giải: " + solved.get(0).status + "\n" + f.format(new Date(solved.get(0).time)),
                    new Intent(this, ResultActivity.class));
        }
        if (chats.length() == 0 && solved.isEmpty()) entry("Chưa có hoạt động. Bắt đầu trò chuyện →", chat());
    }

    private Intent chat() { return new Intent(this, ChatActivity.class); }

    private void entry(String s, Intent to) {
        TextView t = label(s, 14, color(R.color.text));
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(16), dp(14), dp(16), dp(14));
        t.setBackground(gradient(18, color(R.color.card), color(R.color.card)));
        click(t, to);
        add(live, t, 8);
    }

    private void orb(FrameLayout hero, int size, int gravity) {
        View v = new View(this);
        v.setBackground(gradient(size / 2, 0x55FFFFFF, 0x0527D9E8));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(size), dp(size), gravity);
        lp.setMargins(0, dp(-24), dp(-24), dp(-24));
        hero.addView(v, lp);
        ObjectAnimator a = ObjectAnimator.ofFloat(v, "translationY", 0f, dp(14));
        a.setDuration(2000 + size * 8);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setRepeatMode(ValueAnimator.REVERSE);
        orbs.add(a);
    }

    private void click(View v, final Intent to) {
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { startActivity(to); }
        });
        if (!Nav.animations(this)) return;
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View x, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) x.animate().scaleX(0.96f).scaleY(0.96f).setStartDelay(0).setDuration(90);
                if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    x.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(130);
                }
                return false;
            }
        });
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top);
        parent.addView(child, lp);
    }

    private GradientDrawable gradient(int radius, int from, int to) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{from, to});
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView label(String s, int size, int argb) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(argb);
        return t;
    }

    private TextView bold(String s, int size) {
        TextView t = label(s, size, color(R.color.text));
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private int color(int id) { return getResources().getColor(id); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() { return new LinearLayout(this); }
}
