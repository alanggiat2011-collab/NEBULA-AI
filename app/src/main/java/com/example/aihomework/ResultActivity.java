package com.example.aihomework;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Màn hình lịch sử: xem lại, sao chép, xóa từng mục hoặc xóa tất cả. */
public class ResultActivity extends Activity {
    private final List<HistoryManager.Entry> items = new ArrayList<HistoryManager.Entry>();
    private ListView list;
    private TextView tvEmpty;
    private Adapter adapter;
    private final SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    private class Adapter extends ArrayAdapter<HistoryManager.Entry> {
        Adapter(Context c) {
            super(c, android.R.layout.simple_list_item_2, items);
        }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            View v = convert != null ? convert
                    : LayoutInflater.from(getContext()).inflate(android.R.layout.simple_list_item_2, parent, false);
            HistoryManager.Entry e = getItem(pos);
            TextView t1 = (TextView) v.findViewById(android.R.id.text1);
            TextView t2 = (TextView) v.findViewById(android.R.id.text2);
            t1.setTextColor(getResources().getColor(R.color.text));
            t1.setTextSize(15);
            t1.setTypeface(null, android.graphics.Typeface.BOLD);
            t2.setTextColor(getResources().getColor(R.color.text_sub));
            t2.setTextSize(12);
            v.setPadding(0, dp(10), 0, dp(10));
            v.setBackgroundColor(getResources().getColor(R.color.card));
            t1.setText(fmt.format(new Date(e.time)) + " • " + e.status);
            String preview = e.text.replace('\n', ' ');
            if (preview.length() > 90) {
                preview = preview.substring(0, 90) + "…";
            }
            t2.setText(e.model + (preview.length() > 0 ? "\n" + preview : ""));
            return v;
        }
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
        setContentView(R.layout.activity_history);
        Nav.attach(this, 2);
        UiUtil.applyInsets(findViewById(R.id.root));
        list = (ListView) findViewById(R.id.lvHistory);
        tvEmpty = (TextView) findViewById(R.id.tvEmpty);
        adapter = new Adapter(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                show(items.get(pos));
            }
        });
        findViewById(R.id.btnClearAll).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(ResultActivity.this, android.R.style.Theme_Material_Dialog_Alert)
                        .setMessage("Xóa toàn bộ lịch sử?")
                        .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                HistoryManager.clear(ResultActivity.this);
                                reload();
                            }
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            }
        });
        reload();
    }

    private void reload() {
        items.clear();
        items.addAll(HistoryManager.list(this));
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void show(final HistoryManager.Entry e) {
        final String text = e.text.length() > 0 ? e.text : "(không có nội dung)";
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(fmt.format(new Date(e.time)) + " • " + e.model)
                .setMessage(text)
                .setPositiveButton("Sao chép", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        UiUtil.copy(ResultActivity.this, text);
                    }
                })
                .setNegativeButton("Xóa", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        HistoryManager.delete(ResultActivity.this, e.id);
                        reload();
                    }
                })
                .setNeutralButton("Hỏi thêm", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        startActivity(new android.content.Intent(ResultActivity.this, ChatActivity.class)
                                .putExtra(ChatActivity.EXTRA_SEED, text));
                    }
                })
                .show();
    }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

}
