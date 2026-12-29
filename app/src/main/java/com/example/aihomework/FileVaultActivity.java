package com.example.aihomework;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/** Private per-account file space backed by the private Supabase Storage bucket. */
public class FileVaultActivity extends Activity {
    private static final int REQUEST_FILE = 410;
    private static final int REQUEST_SAVE = 411;
    private LinearLayout list;
    private TextView status;
    private byte[] pendingDownload;
    private String pendingName;
    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Nav.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!SessionManager.isLoggedIn(this)) { startActivity(new Intent(this, LoginActivity.class)); finish(); return; }
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(18), dp(22), dp(18), dp(28));
        root.setBackgroundColor(getResources().getColor(R.color.bg)); scroll.addView(root);
        TextView title = text("Tệp của tôi", 26, R.color.text, true); root.addView(title);
        root.addView(text("Lưu trữ riêng tư theo tài khoản. Hỗ trợ PDF, DOCX, TXT và hình ảnh.", 13, R.color.text_sub, false));
        Button upload = new Button(this); upload.setText("Tải tệp lên  +"); upload.setAllCaps(false);
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, dp(50)); up.topMargin = dp(18); root.addView(upload, up);
        upload.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { chooseFile(); }});
        status = text("Tệp được giới hạn 5 MB mỗi tệp.", 12, R.color.text_sub, false);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, -2); st.topMargin = dp(12); root.addView(status, st);
        list = new LinearLayout(this); list.setOrientation(1); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(14); root.addView(list, lp);
        setContentView(scroll); Nav.attach(this, -1); loadFiles();
    }

    private void chooseFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/msword", "text/plain", "image/jpeg", "image/png", "image/webp"});
        startActivityForResult(i, REQUEST_FILE);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQUEST_FILE && result == RESULT_OK && data != null && data.getData() != null) upload(data.getData());
        if (req == REQUEST_SAVE && result == RESULT_OK && data != null && data.getData() != null && pendingDownload != null) {
            try {
                java.io.OutputStream out = getContentResolver().openOutputStream(data.getData());
                if (out != null) { out.write(pendingDownload); out.close(); status.setText("Đã lưu " + pendingName); }
            } catch (Exception e) { status.setText("Không thể lưu tệp: " + e.getMessage()); }
            pendingDownload = null;
        }
    }

    private void upload(final Uri uri) {
        final String name = displayName(uri); final String mime = getContentResolver().getType(uri);
        status.setText("Đang tải " + name + " lên…");
        GroqApiClient.IO.execute(new Runnable() { @Override public void run() {
            String message;
            try { JSONObject r = WorkerApiClient.uploadFile(FileVaultActivity.this, uri, name, mime); message = r.optString("message", "Tải tệp thành công."); }
            catch (Exception e) { message = e.getMessage(); }
            final String result = message;
            GroqApiClient.MAIN.post(new Runnable() { @Override public void run() { status.setText(result); loadFiles(); }});
        }});
    }

    private void loadFiles() {
        list.removeAllViews(); list.addView(text("Đang đồng bộ danh sách tệp…", 13, R.color.text_sub, false));
        GroqApiClient.IO.execute(new Runnable() { @Override public void run() {
            JSONObject result = null; String error = null;
            try { result = WorkerApiClient.listFiles(FileVaultActivity.this); } catch (Exception e) { error = e.getMessage(); }
            final JSONObject data = result; final String failure = error;
            GroqApiClient.MAIN.post(new Runnable() { @Override public void run() {
                list.removeAllViews();
                if (failure != null) { list.addView(text(failure, 13, R.color.red, false)); return; }
                JSONArray files = data == null ? null : data.optJSONArray("files");
                if (files == null || files.length() == 0) { list.addView(text("Chưa có tệp nào được lưu.", 14, R.color.text_sub, false)); return; }
                for (int i = 0; i < files.length(); i++) {
                    JSONObject file = files.optJSONObject(i); if (file == null) continue;
                    String n = file.optString("name", "Tệp không tên"); String meta = file.optString("mime", "Tệp") + "  ·  " + file.optString("size_label", "");
                    LinearLayout card = new LinearLayout(FileVaultActivity.this); card.setOrientation(1); card.setPadding(dp(14), dp(13), dp(14), dp(13));
                    card.setBackgroundColor(getResources().getColor(R.color.card));
                    card.addView(text(n, 14, R.color.text, true)); card.addView(text(meta, 11, R.color.text_sub, false));
                    final String fileId = file.optString("id", "");
                    final String fileName = n;
                    final String fileMime = file.optString("mime", "application/octet-stream");
                    card.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { download(fileId, fileName, fileMime); }});
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(8); list.addView(card, lp);
                }
            }});
        }});
    }

    private void download(final String id, final String name, final String mime) {
        if (id.length() == 0) return;
        status.setText("Đang tải " + name + "…");
        GroqApiClient.IO.execute(new Runnable() { @Override public void run() {
            byte[] bytes = null; String error = null;
            try { bytes = WorkerApiClient.downloadFile(FileVaultActivity.this, id); } catch (Exception e) { error = e.getMessage(); }
            final byte[] data = bytes; final String failure = error;
            GroqApiClient.MAIN.post(new Runnable() { @Override public void run() {
                if (failure != null) { status.setText(failure); return; }
                pendingDownload = data; pendingName = name;
                Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT); create.addCategory(Intent.CATEGORY_OPENABLE);
                create.setType(mime); create.putExtra(Intent.EXTRA_TITLE, name);
                startActivityForResult(create, REQUEST_SAVE);
            }});
        }});
    }

    private String displayName(Uri uri) {
        String name = "upload";
        Cursor c = null;
        try { c = getContentResolver().query(uri, null, null, null, null); if (c != null && c.moveToFirst()) {
            int ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (ix >= 0) name = c.getString(ix);
        }} catch (Exception ignored) { } finally { if (c != null) c.close(); }
        return name == null ? "upload" : name.replaceAll("[^A-Za-z0-9._ -]", "_");
    }
    private TextView text(String s, int size, int colorId, boolean bold) {
        TextView v = new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(getResources().getColor(colorId));
        if (bold) v.setTypeface(null, android.graphics.Typeface.BOLD); return v;
    }
    private int dp(int x) { return (int)(x * getResources().getDisplayMetrics().density + .5f); }
}
