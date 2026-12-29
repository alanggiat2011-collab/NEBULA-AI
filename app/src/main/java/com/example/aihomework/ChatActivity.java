package com.example.aihomework;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ChatActivity extends Activity {
    public static final String EXTRA_SEED = "seed";
    private static final int THEME = android.R.style.Theme_Material_Dialog_Alert;
    private static final String SYSTEM = "Bạn là NEBULA AI, trợ lý học tập. Trả lời rõ ràng, giải thích từng bước, dùng tiếng Việt trừ khi được yêu cầu khác."
            + " Khi được yêu cầu tạo file hoặc ZIP: đặt trước mỗi khối mã một dòng 'FILE: đường/dẫn/tên_file' và viết đầy đủ nội dung."
            + " Ứng dụng sẽ tự nén thành ZIP, đừng nói rằng bạn không tạo được ZIP.";

    private JSONObject chat;
    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private FrameLayout send;
    private int request; // đổi giá trị để bỏ qua phản hồi cũ
    private boolean busy;
    private String error;
    private LinearLayout preview;
    private FrameLayout frame;
    private View drawer;
    private int shown;
    private String zipSource;
    private String image; // ảnh chỉ giữ trong bộ nhớ, không lưu vào lịch sử
    private JSONObject imageMessage;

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
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        final FrameLayout frame = new FrameLayout(this);
        LinearLayout root = column();
        LinearLayout top = row();
        top.setPadding(dp(8), dp(8), dp(8), dp(8));
        top.setBackground(round(R.color.card, 22, R.color.blue));
        top.setElevation(dp(4));
        top.addView(iconButton(NebulaIconView.MENU, false, new View.OnClickListener() {
            public void onClick(View v) { openDrawer(); }
        }), new LinearLayout.LayoutParams(dp(48), dp(44)));
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBaselineAligned(false);
        FrameLayout logo = iconBadge(NebulaIconView.STAR, 40);
        LinearLayout.LayoutParams lg = new LinearLayout.LayoutParams(dp(40), dp(40));
        lg.setMargins(dp(4), 0, dp(10), 0);
        top.addView(logo, lg);
        String model = new AppPreferences(this).getModel();
        LinearLayout titles = column();
        TextView name = label("NEBULA AI", 17, R.color.text);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView sub = label("Mô hình AI do máy chủ quản lý", 12, R.color.text_sub);
        name.setSingleLine(true);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(name);
        titles.addView(sub);
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(iconButton(NebulaIconView.ADD, false, new View.OnClickListener() {
            public void onClick(View v) { startNew(); }
        }), new LinearLayout.LayoutParams(dp(48), dp(44)));
        root.addView(top);

        scroll = new ScrollView(this);
        list = column();
        list.setPadding(dp(4), dp(8), dp(4), dp(8));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        preview = row();
        preview.setPadding(dp(16), dp(4), dp(16), 0);
        preview.setVisibility(View.GONE);
        root.addView(preview);

        final LinearLayout box = row();
        box.setPadding(dp(6), dp(4), dp(6), dp(4));
        box.setGravity(Gravity.BOTTOM);
        box.setBackground(round(R.color.card, 24, R.color.text_sub));
        box.addView(iconButton(NebulaIconView.ATTACH, false, new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT)
                        .setType("image/*"), 1);
            }
        }), new LinearLayout.LayoutParams(dp(48), dp(44)));
        input = new EditText(this);
        input.setHint("Nhập câu hỏi…");
        input.setMaxLines(5);
        input.setMinLines(1);
        input.setSingleLine(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setBackground(null);
        input.setPadding(dp(8), dp(10), dp(8), dp(10));
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focus) {
                box.setBackground(round(R.color.card, 24, focus ? R.color.blue : R.color.text_sub));
                if (focus) {
                    Nav.setImeVisible(ChatActivity.this, true);
                    input.post(new Runnable() {
                        @Override public void run() { Nav.setImeVisible(ChatActivity.this, true); }
                    });
                }
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    if (!busy) submit();
                    return true;
                }
                if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN && !event.isShiftPressed()) {
                    if (!busy) submit();
                    return true;
                }
                return false;
            }
        });
        box.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        send = new FrameLayout(this);
        send.setBackground(gradient(16));
        send.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (busy) { stop(); render(); } else submit();
            }
        });
        box.addView(send, new LinearLayout.LayoutParams(dp(48), dp(48)));
        updateSendButton();
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(android.text.Editable s) { ready(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(8), dp(4), dp(8), dp(8));
        root.addView(box, lp);
        root.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{color(R.color.bg), color(R.color.bg), color(R.color.card)}));
        frame.addView(root);
        this.frame = frame;
        setContentView(frame);
        Nav.attach(this, 1);

        long id = b == null ? getIntent().getLongExtra("id", 0) : b.getLong("id");
        chat = ChatStore.get(this, id);
        if (chat == null) {
            newChat();
            String seed = b == null ? getIntent().getStringExtra(EXTRA_SEED) : null;
            if (seed != null) {
                add("user", "Đây là kết quả giải bài trước đó, mình muốn hỏi thêm:\n" + seed);
                save();
                input.setHint("Bạn muốn hỏi gì thêm?");
            }
        }
        render();
        if (b == null) {
            String prefill = getIntent().getStringExtra("prefill");
            if (prefill != null) {
                input.setText(prefill);
                input.setSelection(input.length());
            }
            if (getIntent().getBooleanExtra("pick", false)) {
                startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT)
                        .setType("image/*"), 1);
            }
        }
    }


    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        long targetId = intent.getLongExtra("id", 0);
        if (targetId > 0) {
            JSONObject target = ChatStore.get(this, targetId);
            if (target != null) {
                stop();
                chat = target;
                image = null;
                imageMessage = null;
                preview.setVisibility(View.GONE);
                render();
            }
        }
        String prefill = intent.getStringExtra("prefill");
        if (prefill != null && input != null) {
            input.setText(prefill);
            input.setSelection(input.length());
        }
        if (intent.getBooleanExtra("pick", false)) {
            intent.removeExtra("pick");
            startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT)
                    .setType("image/*"), 1);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putLong("id", chat == null ? 0L : chat.optLong("id"));
    }

    @Override
    protected void onDestroy() {
        request++;
        super.onDestroy();
    }

    private void newChat() {
        try {
            long now = System.currentTimeMillis();
            chat = new JSONObject().put("id", now).put("created", now).put("title", "").put("messages", new JSONArray());
        } catch (JSONException ignored) { }
    }

    private JSONArray messages() {
        JSONArray a = chat == null ? null : chat.optJSONArray("messages");
        if (a == null) {
            a = new JSONArray();
            try { if (chat != null) chat.put("messages", a); } catch (JSONException ignored) { }
        }
        return a;
    }

    private void add(String role, String text) {
        try {
            messages().put(new JSONObject().put("role", role).put("content", text));
        } catch (JSONException ignored) { }
    }

    private void save() {
        if (chat == null) return;
        try {
            if (chat.optString("title").length() == 0 && messages().length() > 0) {
                JSONObject first = messages().optJSONObject(0);
                String t = first == null ? "Cuộc trò chuyện mới" : first.optString("content", "Cuộc trò chuyện mới");
                t = t.replace('\n', ' ').trim();
                chat.put("title", t.substring(0, Math.min(40, t.length())));
            }
            chat.put("updated", System.currentTimeMillis());
            ChatStore.put(this, chat.optLong("id"), chat);
            WorkerApiClient.syncConversation(this, chat);
        } catch (JSONException ignored) { }
    }

    private void submit() {
        if (busy) return;
        String text = input.getText().toString().trim();
        if (text.length() == 0 && preview.getVisibility() != View.VISIBLE) return;
        if (text.length() == 0) text = "Giải bài tập trong ảnh này.";
        input.setText("");
        input.setHint("Nhập câu hỏi…");
        preview.setVisibility(View.GONE);
        add("user", text);
        if (image != null && imageMessage == null) imageMessage = messages().optJSONObject(messages().length() - 1);
        save();
        ask();
    }

    private void ask() {
        if (busy) return;
        final AppPreferences p = new AppPreferences(this);
        final String model = p.getModel();
        final int mine = ++request;
        final JSONArray send20 = new JSONArray();
        try {
            send20.put(new JSONObject().put("role", "system").put("content", SYSTEM));
            chat.put("model", model);
        } catch (JSONException ignored) { }
        JSONArray allMessages = messages();
        for (int i = Math.max(0, allMessages.length() - 20); i < allMessages.length(); i++) {
            JSONObject m = allMessages.optJSONObject(i);
            if (m == null) continue;
            if (image != null && m == imageMessage) {
                try { m = new JSONObject(m.toString()).put("image", image); }
                catch (JSONException ignored) { }
            }
            send20.put(m);
        }
        busy = true;
        error = null;
        render();
        try {
            GroqApiClient.IO.execute(new Runnable() {
                @Override public void run() {
                    String answer = null;
                    String failure = null;
                    try {
                        answer = GroqApiClient.chatHistory(null, model, send20);
                    } catch (Exception e) {
                        failure = e.getMessage();
                        if (failure == null || failure.trim().length() == 0) {
                            failure = "Không thể kết nối AI. Vui lòng kiểm tra mạng và cấu hình API.";
                        }
                    }
                    final String result = answer;
                    final String err = failure;
                    GroqApiClient.MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (mine != request || isFinishing()) return;
                            busy = false;
                            if (result != null && result.trim().length() > 0) {
                                add("assistant", result);
                                save();
                                error = null;
                            } else {
                                error = err == null ? "AI không trả về nội dung." : err;
                            }
                            render();
                        }
                    });
                }
            });
        } catch (Exception e) {
            busy = false;
            error = "Không thể bắt đầu yêu cầu AI. Vui lòng thử lại.";
            render();
        }
    }

    @Override
    protected void onActivityResult(int code, int result, android.content.Intent data) {
        if (result != RESULT_OK || data == null) return;
        if (code == 2 && zipSource != null) {
            try {
                ZipExport.write(getContentResolver().openOutputStream(data.getData()), zipSource);
                Toast.makeText(this, "Đã lưu file ZIP.", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Không tạo được file ZIP.", Toast.LENGTH_SHORT).show();
            }
        }
        if (code != 1) return;
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            decode(data.getData(), o);
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1600) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            android.graphics.Bitmap bmp = decode(data.getData(), o);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out);
            image = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
            imageMessage = null;
            input.setHint("Hỏi về ảnh này…");
            showPreview(bmp);
        } catch (Exception e) {
            Toast.makeText(this, "Không đọc được ảnh.", Toast.LENGTH_SHORT).show();
        }
    }

    private android.graphics.Bitmap decode(android.net.Uri uri, android.graphics.BitmapFactory.Options o)
            throws java.io.IOException {
        java.io.InputStream in = getContentResolver().openInputStream(uri);
        try {
            return android.graphics.BitmapFactory.decodeStream(in, null, o);
        } finally {
            in.close();
        }
    }

    private void exportZip(String answer) {
        zipSource = answer;
        startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("application/zip")
                .putExtra(android.content.Intent.EXTRA_TITLE, "ai_files.zip"), 2);
    }

    private void stop() {
        error = null;
        request++;
        busy = false;
    }

    private void render() {
        list.removeAllViews();
        for (int i = 0; i < messages().length(); i++) {
            JSONObject m = messages().optJSONObject(i);
            if (m == null) continue;
            bubble(m.optString("content"), "user".equals(m.optString("role")), true);
            if ("assistant".equals(m.optString("role"))) {
                JSONObject previous = i > 0 ? messages().optJSONObject(i - 1) : null;
                String asked = previous == null ? "" : previous.optString("content", "");
                final String answer = m.optString("content");
                if (asked.toLowerCase().contains("zip") || !ZipExport.files(answer).isEmpty()) {
                    list.addView(button("Tải ZIP", new View.OnClickListener() {
                        public void onClick(View v) { exportZip(answer); }
                    }));
                }
            }
        }
        shown = list.getChildCount();
        if (busy) typing();
        if (messages().length() == 0) welcome();
        if (error != null) {
            bubble(error, false, false);
            item(list, "Gửi lại", new View.OnClickListener() {
                public void onClick(View v) { ask(); }
            });
        }
        updateSendButton();
        ready();
    }

    private void bubble(final String text, boolean user, boolean copyable) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setLineSpacing(dp(3), 1.04f);
        t.setTextColor(user ? 0xFFFFFFFF : getResources().getColor(R.color.text));
        t.setBackground(user ? gradient(20) : round(R.color.card, 20, 0));
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setElevation(dp(2));
        if (copyable) {
            t.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    UiUtil.copy(ChatActivity.this, text);
                    Toast.makeText(ChatActivity.this, "Đã sao chép", Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = user ? Gravity.RIGHT : Gravity.LEFT;
        lp.setMargins(dp(user ? 48 : 8), dp(4), dp(user ? 8 : 48), dp(4));
        list.addView(t, lp);
        if (copyable && list.getChildCount() > shown && Nav.animations(this)) {
            t.setAlpha(0f);
            t.setTranslationY(dp(16));
            t.animate().alpha(1f).translationY(0f).setDuration(220);
        }
        scroll.post(new Runnable() {
            public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    private void showChats(final String query) {
        final List<JSONObject> found = new ArrayList<JSONObject>();
        List<String> names = new ArrayList<String>();
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        JSONArray all = ChatStore.all(this);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && o.toString().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) {
                found.add(o);
                names.add(o.optString("title") + "\n" + f.format(new Date(o.optLong("updated"))));
            }
        }
        new AlertDialog.Builder(this, THEME).setTitle("Hội thoại")
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { options(found.get(w)); }
                })
                .setPositiveButton("Tìm", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        prompt("Tìm kiếm", query, new Done() {
                            public void run(String s) { showChats(s); }
                        });
                    }
                })
                .setNeutralButton("Xóa tất cả", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { confirmClear(); }
                })
                .setNegativeButton("Đóng", null).show();
    }

    private void options(final JSONObject o) {
        final long id = o.optLong("id");
        new AlertDialog.Builder(this, THEME).setItems(new String[]{"Mở", "Đổi tên", "Xóa"},
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        if (w == 0) {
                            stop();
                            chat = o;
                            image = null;
                            render();
                        } else if (w == 1) {
                            prompt("Đổi tên", o.optString("title"), new Done() {
                                public void run(String s) {
                                    try {
                                        JSONObject target = id == chat.optLong("id") ? chat : o;
                                        target.put("title", s);
                                        ChatStore.put(ChatActivity.this, id, target);
                                    } catch (JSONException ignored) { }
                                }
                            });
                        } else {
                            ChatStore.put(ChatActivity.this, id, null);
                            if (id == chat.optLong("id")) { stop(); newChat(); render(); }
                        }
                    }
                }).show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this, THEME).setMessage("Xóa toàn bộ lịch sử Chat?")
                .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        getSharedPreferences("ai_chat", Context.MODE_PRIVATE).edit().clear().apply();
                        stop();
                        newChat();
                        render();
                    }
                }).setNegativeButton("Hủy", null).show();
    }

    private interface Done { void run(String s); }

    private void prompt(String title, String value, final Done done) {
        final EditText e = new EditText(new android.view.ContextThemeWrapper(this, THEME));
        e.setText(value);
        new AlertDialog.Builder(this, THEME).setTitle(title).setView(e)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { done.run(e.getText().toString().trim()); }
                }).setNegativeButton("Hủy", null).show();
    }

    private void startNew() {
        stop();
        newChat();
        image = null;
        preview.setVisibility(View.GONE);
        render();
    }

    private void typing() {
        final TextView dots = label("●", 16, R.color.blue);
        dots.setPadding(dp(20), dp(8), 0, dp(8));
        list.addView(dots);
        dots.postDelayed(new Runnable() {
            int n;
            public void run() {
                if (dots.getParent() == null || !Nav.animations(ChatActivity.this)) return;
                n = (n + 1) % 3;
                dots.setText(n == 0 ? "●" : n == 1 ? "● ●" : "● ● ●");
                dots.postDelayed(this, 350);
            }
        }, 350);
    }

    private void welcome() {
        FrameLayout logo = iconBadge(NebulaIconView.STAR, 80);
        LinearLayout.LayoutParams lg = new LinearLayout.LayoutParams(dp(80), dp(80));
        lg.gravity = Gravity.CENTER_HORIZONTAL;
        lg.topMargin = dp(32);
        list.addView(logo, lg);
        TextView t = label("Xin chào! Tôi có thể giúp gì?", 21, R.color.text);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(20), dp(16), dp(20));
        list.addView(t);
        String[] ideas = {"Giải bài tập", "Giải thích kiến thức", "Viết và sửa văn bản", "Tạo câu trắc nghiệm"};
        int[] ideaIcons = {NebulaIconView.SOLVE, NebulaIconView.CHAT, NebulaIconView.NOTE, NebulaIconView.QUIZ};
        LinearLayout line = null;
        for (int i = 0; i < ideas.length; i++) {
            if (i % 2 == 0) {
                line = row();
                line.setBaselineAligned(false);
                list.addView(line);
            }
            final String idea = ideas[i];
            LinearLayout card = column();
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(round(R.color.card, 20, R.color.blue));
            FrameLayout badge = iconBadge(ideaIcons[i], 36);
            card.addView(badge, new LinearLayout.LayoutParams(dp(36), dp(36)));
            TextView cardTitle = label(idea, 14, R.color.text);
            cardTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            cardTitle.setPadding(0, dp(10), 0, 0);
            card.addView(cardTitle);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    input.setText(idea + ": ");
                    input.setSelection(input.length());
                    input.requestFocus();
                }
            });
            press(card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(116), 1);
            lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            line.addView(card, lp);
        }
    }

    private void ready() {
        boolean on = busy || preview.getVisibility() == View.VISIBLE || input.getText().toString().trim().length() > 0;
        send.setAlpha(on ? 1f : 0.58f);
    }

    private void updateSendButton() {
        if (send == null) return;
        send.removeAllViews();
        NebulaIconView icon = new NebulaIconView(this,
                busy ? NebulaIconView.STOP : NebulaIconView.SEND, 0xFFFFFFFF);
        send.addView(icon, new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        send.setContentDescription(busy ? "Dừng trả lời" : "Gửi tin nhắn");
    }

    private FrameLayout iconButton(int iconType, boolean primary, View.OnClickListener listener) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(primary ? gradient(15) : round(R.color.card, 16, R.color.text_sub));
        NebulaIconView icon = new NebulaIconView(this, iconType,
                primary ? 0xFFFFFFFF : color(R.color.text));
        box.addView(icon, new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        box.setOnClickListener(listener);
        box.setFocusable(true);
        return box;
    }

    private FrameLayout iconBadge(int iconType, int size) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(gradient(18));
        NebulaIconView icon = new NebulaIconView(this, iconType, 0xFFFFFFFF);
        box.addView(icon, new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        return box;
    }

    private android.graphics.drawable.GradientDrawable gradient(int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF8065FF, 0xFFA28EFF});
        d.setCornerRadius(dp(radius));
        return d;
    }

    private void showPreview(final android.graphics.Bitmap bmp) {
        preview.removeAllViews();
        ImageView thumb = new ImageView(this);
        thumb.setImageBitmap(bmp);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ImageView big = new ImageView(ChatActivity.this);
                big.setImageBitmap(bmp);
                big.setAdjustViewBounds(true);
                new AlertDialog.Builder(ChatActivity.this, THEME).setView(big).show();
            }
        });
        preview.addView(thumb, new LinearLayout.LayoutParams(dp(64), dp(64)));
        preview.addView(iconButton(NebulaIconView.CLOSE, false, new View.OnClickListener() {
            public void onClick(View v) {
                image = null;
                imageMessage = null;
                preview.setVisibility(View.GONE);
                input.setHint("Nhập câu hỏi…");
                ready();
            }
        }), new LinearLayout.LayoutParams(dp(40), dp(40)));
        preview.setVisibility(View.VISIBLE);
        ready();
    }

    private TextView item(LinearLayout parent, String text, View.OnClickListener l) {
        TextView t = label(text, 15, R.color.text);
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setBackground(round(R.color.card, 16, 0));
        t.setOnClickListener(l);
        press(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(8), dp(4), dp(8), dp(4));
        parent.addView(t, lp);
        return t;
    }

    private void openDrawer() {
        if (drawer != null) return;
        FrameLayout shade = new FrameLayout(this);
        shade.setBackgroundColor(0x99000000);
        shade.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeDrawer(); }
        });
        ScrollView panel = new ScrollView(this);
        panel.setBackgroundColor(color(R.color.bg));
        panel.setClickable(true);
        LinearLayout menu = column();
        menu.setPadding(dp(4), dp(16), dp(4), dp(16));
        panel.addView(menu);
        item(menu, "Cuộc trò chuyện mới", new View.OnClickListener() {
            public void onClick(View v) { closeDrawer(); startNew(); }
        });
        item(menu, "Tìm kiếm hội thoại", new View.OnClickListener() {
            public void onClick(View v) { closeDrawer(); showChats(""); }
        });
        link(menu, "Trang chủ", HomeActivity.class);
        link(menu, "Lịch học", CalendarActivity.class);
        link(menu, "Lịch sử giải bài", ResultActivity.class);
        link(menu, "Cấu hình API", MainActivity.class);
        link(menu, "Cài đặt", SettingsActivity.class);
        TextView recent = label("Gần đây (nhấn giữ để sửa, xóa)", 12, R.color.text_sub);
        recent.setPadding(dp(16), dp(16), dp(16), dp(4));
        menu.addView(recent);
        JSONArray all = ChatStore.all(this);
        for (int i = 0; i < Math.min(15, all.length()); i++) {
            final JSONObject o = all.optJSONObject(i);
            TextView t = item(menu, o.optString("title"), new View.OnClickListener() {
                public void onClick(View v) {
                    closeDrawer();
                    stop();
                    chat = o;
                    image = null;
                    preview.setVisibility(View.GONE);
                    render();
                }
            });
            t.setSingleLine(true);
            t.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) { closeDrawer(); options(o); return true; }
            });
        }
        int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.8f);
        shade.addView(panel, new FrameLayout.LayoutParams(width, -1));
        drawer = shade;
        frame.addView(shade);
        if (Nav.animations(this)) {
            shade.setAlpha(0f);
            shade.animate().alpha(1f).setDuration(200);
            panel.setTranslationX(-width);
            panel.animate().translationX(0f).setDuration(260);
        }
    }

    private void closeDrawer() {
        if (drawer == null) return;
        final View old = drawer;
        drawer = null;
        if (!Nav.animations(this)) { frame.removeView(old); return; }
        old.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
            public void run() { frame.removeView(old); }
        });
    }

    @Override
    public void onBackPressed() {
        if (drawer != null) closeDrawer(); else super.onBackPressed();
    }

    private void link(LinearLayout menu, String text, final Class<?> to) {
        item(menu, text, new View.OnClickListener() {
            public void onClick(View v) {
                closeDrawer();
                startActivity(new android.content.Intent(ChatActivity.this, to)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            }
        });
    }

    private int color(int id) { return getResources().getColor(id); }

    private TextView label(String text, int size, int colorId) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color(colorId));
        return t;
    }

    private android.graphics.drawable.GradientDrawable round(int fill, int radius, int stroke) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color(fill));
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), color(stroke));
        return d;
    }

    private Button pill(String text, boolean primary, View.OnClickListener l) {
        Button b = button(text, l);
        if (primary) b.setBackgroundResource(R.drawable.bg_btn_primary);
        else b.setBackground(round(R.color.card, 16, 0));
        b.setTextColor(primary ? 0xFFFFFFFF : color(R.color.text));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        press(b);
        return b;
    }

    private void press(View v) {
        if (!Nav.animations(this)) return;
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View x, android.view.MotionEvent e) {
                int a = e.getAction();
                if (a == android.view.MotionEvent.ACTION_DOWN) x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80);
                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    x.animate().scaleX(1f).scaleY(1f).setDuration(120);
                }
                return false;
            }
        });
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() { return new LinearLayout(this); }

    private Button button(String s, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(s);
        x.setAllCaps(false);
        x.setOnClickListener(l);
        return x;
    }
}
