package com.example.aihomework;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CalendarActivity extends Activity {
    private static final String[] PRIORITY = {"Thấp", "Vừa", "Cao"};
    private LinearLayout list;
    private Calendar day = Calendar.getInstance();
    private int mode; // 0 ngày, 1 tuần, 2 tất cả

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
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout root = column();
        root.setPadding(dp(16), dp(18), dp(16), dp(20));
        root.setBackgroundColor(getResources().getColor(R.color.bg));
        TextView heading = new TextView(this);
        heading.setText("Lịch học của bạn");
        heading.setTextColor(getResources().getColor(R.color.text));
        heading.setTextSize(25);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(heading);
        TextView subtitle = new TextView(this);
        subtitle.setText("Lên kế hoạch • Theo dõi • Hoàn thành mục tiêu");
        subtitle.setTextColor(getResources().getColor(R.color.text_sub));
        subtitle.setTextSize(12);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.bottomMargin = dp(14);
        root.addView(subtitle, subLp);
        scroll.addView(root);
        CalendarView month = new CalendarView(this);
        month.setBackgroundColor(getResources().getColor(R.color.card));
        month.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams monthLp = new LinearLayout.LayoutParams(-1, dp(320));
        monthLp.bottomMargin = dp(12);
        root.addView(month, monthLp);
        month.setOnDateChangeListener(new CalendarView.OnDateChangeListener() {
            public void onSelectedDayChange(CalendarView v, int y, int m, int d) {
                day.set(y, m, d);
                render();
            }
        });
        LinearLayout tabs = new LinearLayout(this);
        String[] names = {"Ngày", "Tuần", "Tất cả"};
        for (int i = 0; i < 3; i++) {
            final int to = i;
            tabs.addView(button(names[i], new View.OnClickListener() {
                public void onClick(View v) { mode = to; render(); }
            }), new LinearLayout.LayoutParams(0, -2, 1));
        }
        tabs.setPadding(dp(5), dp(5), dp(5), dp(5));
        tabs.setBackgroundColor(getResources().getColor(R.color.card));
        root.addView(tabs);
        Button addEvent = button("Thêm lịch học", new View.OnClickListener() {
            public void onClick(View v) { edit(null); }
        });
        addEvent.setTextColor(0xFFFFFFFF);
        addEvent.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(-1, dp(52));
        addLp.topMargin = dp(12);
        addLp.bottomMargin = dp(10);
        root.addView(addEvent, addLp);
        list = column();
        root.addView(list);
        setContentView(scroll);
        Nav.attach(this, 4);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refresh(this);
    }

    private static int key(Calendar c) {
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DATE);
    }

    private static Calendar date(int k) {
        return new GregorianCalendar(k / 10000, k / 100 % 100 - 1, k % 100);
    }

    private static String dm(int k) { return (k % 100) + "/" + (k / 100 % 100) + "/" + (k / 10000); }

    private static String hm(int m) { return String.format(Locale.US, "%02d:%02d", m / 60, m % 60); }

    static boolean isDone(JSONObject o, int k) {
        JSONArray d = o.optJSONArray("done");
        for (int i = 0; d != null && i < d.length(); i++) if (d.optInt(i) == k) return true;
        return false;
    }

    static boolean occurs(JSONObject o, int k) {
        int first = o.optInt("date");
        return k == first || (o.optBoolean("weekly") && k > first
                && date(k).get(Calendar.DAY_OF_WEEK) == date(first).get(Calendar.DAY_OF_WEEK));
    }

    private void render() {
        list.removeAllViews();
        List<JSONObject> items = new ArrayList<JSONObject>();
        JSONArray a = ReminderReceiver.all(this);
        for (int i = 0; i < a.length(); i++) {
            JSONObject item = a.optJSONObject(i);
            if (item != null) items.add(item);
        }
        Collections.sort(items, new Comparator<JSONObject>() {
            public int compare(JSONObject x, JSONObject y) {
                if (mode == 2 && x.optInt("date") != y.optInt("date")) return x.optInt("date") - y.optInt("date");
                return x.optInt("start") - y.optInt("start");
            }
        });
        int done = 0, minutes = 0, total = 0;
        if (mode == 2) {
            for (JSONObject o : items) {
                int k = o.optInt("date");
                row(o, k);
                total++;
                if (isDone(o, k)) { done++; minutes += o.optInt("end") - o.optInt("start"); }
            }
        } else {
            Calendar c = (Calendar) day.clone();
            if (mode == 1) c.add(Calendar.DATE, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7));
            for (int n = 0; n < (mode == 1 ? 7 : 1); n++, c.add(Calendar.DATE, 1)) {
                int k = key(c);
                for (JSONObject o : items) {
                    if (!occurs(o, k)) continue;
                    row(o, k);
                    total++;
                    if (isDone(o, k)) { done++; minutes += o.optInt("end") - o.optInt("start"); }
                }
            }
        }
        TextView stats = new TextView(this);
        stats.setPadding(24, 16, 24, 16);
        stats.setText(total == 0 ? "Chưa có lịch học."
                : "Hoàn thành " + done + "/" + total + " • Đã học " + minutes + " phút");
        list.addView(stats, 0);
    }

    private void row(final JSONObject o, final int k) {
        CheckBox box = new CheckBox(this);
        box.setTextColor(getResources().getColor(R.color.text));
        if (android.os.Build.VERSION.SDK_INT >= 21) box.setButtonTintList(android.content.res.ColorStateList.valueOf(getResources().getColor(R.color.blue)));
        box.setBackgroundColor(getResources().getColor(R.color.card));
        box.setChecked(isDone(o, k));
        box.setText(dm(k) + "  " + hm(o.optInt("start")) + "–" + hm(o.optInt("end")) + "\n"
                + o.optString("title") + " • " + o.optString("subject") + " • Ưu tiên "
                + PRIORITY[o.optInt("priority", 1)] + (o.optBoolean("weekly") ? " • Hằng tuần" : "")
                + (o.optString("note").length() > 0 ? "\n" + o.optString("note") : ""));
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        box.setMinHeight(dp(76));
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                JSONArray old = o.optJSONArray("done"), out = new JSONArray();
                for (int i = 0; old != null && i < old.length(); i++) {
                    if (old.optInt(i) != k) out.put(old.optInt(i));
                }
                if (((CheckBox) v).isChecked()) out.put(k);
                try {
                    o.put("done", out);
                } catch (JSONException ignored) { }
                ReminderReceiver.put(CalendarActivity.this, o.optLong("id"), o);
                render();
            }
        });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { edit(o); return true; }
        });
        list.addView(box);
    }

    private void edit(final JSONObject old) {
        final JSONObject o = old == null ? new JSONObject() : old;
        final int[] v = {o.optInt("date", key(day)), o.optInt("start", 19 * 60), o.optInt("end", 20 * 60)};
        LinearLayout form = column();
        form.setPadding(32, 16, 32, 0);
        final EditText title = field(form, "Tên công việc", o.optString("title"));
        final EditText subject = field(form, "Môn học", o.optString("subject"));
        final EditText note = field(form, "Ghi chú", o.optString("note"));
        final Button dateButton = button("Ngày " + dm(v[0]), null);
        dateButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                new DatePickerDialog(CalendarActivity.this, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker p, int y, int m, int d) {
                        v[0] = y * 10000 + (m + 1) * 100 + d;
                        dateButton.setText("Ngày " + dm(v[0]));
                    }
                }, v[0] / 10000, v[0] / 100 % 100 - 1, v[0] % 100).show();
            }
        });
        form.addView(dateButton);
        form.addView(timeButton("Bắt đầu ", v, 1));
        form.addView(timeButton("Kết thúc ", v, 2));
        final Spinner priority = new Spinner(this);
        priority.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, PRIORITY));
        priority.setSelection(o.optInt("priority", 1));
        form.addView(priority);
        final CheckBox weekly = new CheckBox(this);
        weekly.setText("Lặp lại hằng tuần");
        weekly.setChecked(o.optBoolean("weekly"));
        form.addView(weekly);
        ScrollView s = new ScrollView(this);
        s.addView(form);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setView(s)
                .setPositiveButton("Lưu", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String name = title.getText().toString().trim();
                        if (name.length() == 0 || v[2] <= v[1]) {
                            Toast.makeText(CalendarActivity.this,
                                    "Chưa lưu: cần tên và giờ kết thúc sau giờ bắt đầu.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        try {
                            o.put("id", o.optLong("id", System.currentTimeMillis())).put("title", name)
                                    .put("subject", subject.getText().toString().trim())
                                    .put("note", note.getText().toString().trim())
                                    .put("date", v[0]).put("start", v[1]).put("end", v[2])
                                    .put("priority", priority.getSelectedItemPosition())
                                    .put("weekly", weekly.isChecked());
                        } catch (JSONException ignored) { }
                        ReminderReceiver.put(CalendarActivity.this, o.optLong("id"), o);
                        render();
                    }
                }).setNegativeButton("Hủy", null);
        if (old != null) {
            dialog.setNeutralButton("Xóa", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    ReminderReceiver.put(CalendarActivity.this, old.optLong("id"), null);
                    render();
                }
            });
        }
        dialog.show();
    }

    private Button timeButton(final String label, final int[] v, final int at) {
        final Button b = button(label + hm(v[at]), null);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                new TimePickerDialog(CalendarActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker p, int h, int m) {
                        v[at] = h * 60 + m;
                        b.setText(label + hm(v[at]));
                    }
                }, v[at] / 60, v[at] % 60, true).show();
            }
        });
        return b;
    }

    private EditText field(LinearLayout form, String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        form.addView(e);
        return e;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

}
