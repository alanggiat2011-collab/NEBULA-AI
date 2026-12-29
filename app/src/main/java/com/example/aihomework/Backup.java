package com.example.aihomework;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** Sao lưu / khôi phục dữ liệu bằng file ZIP (không gồm API Key). */
public final class Backup {
    private static final int SAVE = 71, LOAD = 72;
    private static final String[] PREFS = {"ai_chat", "study", "ai_homework_history"};

    public static void start(Activity a, boolean save) {
        Intent i = new Intent(save ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(save ? "application/zip" : "*/*");
        if (save) i.putExtra(Intent.EXTRA_TITLE, "AIHomework_backup.zip");
        a.startActivityForResult(i, save ? SAVE : LOAD);
    }

    public static void handle(Activity a, int code, int result, Intent data) {
        if ((code != SAVE && code != LOAD) || result != Activity.RESULT_OK || data == null) return;
        String message;
        try {
            if (code == SAVE) {
                save(a, data.getData());
                message = "Đã tạo file ZIP sao lưu.";
            } else {
                load(a, data.getData());
                message = "Đã khôi phục dữ liệu.";
            }
        } catch (Exception e) {
            message = code == SAVE ? "Không tạo được file ZIP." : "File sao lưu không hợp lệ.";
        }
        Toast.makeText(a, message, Toast.LENGTH_LONG).show();
    }

    private static void save(Context c, Uri uri) throws Exception {
        ZipOutputStream z = new ZipOutputStream(c.getContentResolver().openOutputStream(uri));
        try {
            for (String name : PREFS) {
                z.putNextEntry(new ZipEntry(name + ".json"));
                z.write(c.getSharedPreferences(name, Context.MODE_PRIVATE)
                        .getString("items", "[]").getBytes("UTF-8"));
                z.closeEntry();
            }
        } finally {
            z.close();
        }
    }

    /** Đọc và kiểm tra cả file trước, rồi mới ghi đè. */
    private static void load(Context c, Uri uri) throws Exception {
        String[] found = new String[PREFS.length];
        int count = 0;
        InputStream in = c.getContentResolver().openInputStream(uri);
        ZipInputStream z = new ZipInputStream(in);
        try {
            ZipEntry e;
            byte[] buf = new byte[8192];
            while ((e = z.getNextEntry()) != null) {
                for (int i = 0; i < PREFS.length; i++) {
                    if (!e.getName().equals(PREFS[i] + ".json")) continue;
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    int n;
                    while ((n = z.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        if (out.size() > 5000000) throw new Exception("too large");
                    }
                    found[i] = out.toString("UTF-8");
                    new JSONArray(found[i]);
                    count++;
                }
            }
        } finally {
            z.close();
        }
        if (count == 0) throw new Exception("empty");
        for (int i = 0; i < PREFS.length; i++) {
            if (found[i] != null) {
                c.getSharedPreferences(PREFS[i], Context.MODE_PRIVATE).edit().putString("items", found[i]).commit();
            }
        }
        JSONArray study = ReminderReceiver.all(c);
        for (int i = 0; i < study.length(); i++) {
            JSONObject o = study.getJSONObject(i);
            ReminderReceiver.put(c, o.getLong("id"), o);
        }
    }
}
