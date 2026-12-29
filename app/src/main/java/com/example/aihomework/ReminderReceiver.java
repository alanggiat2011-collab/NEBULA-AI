package com.example.aihomework;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lưu lịch học và đặt nhắc trước 10 phút. */
public class ReminderReceiver extends BroadcastReceiver {
    private static final long BEFORE = 10 * 60000L;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("study", Context.MODE_PRIVATE);
    }

    public static JSONArray all(Context c) {
        try {
            return new JSONArray(sp(c).getString("items", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** Thay (hoặc xóa nếu item == null) mục có id, rồi đặt lại nhắc. */
    public static void put(Context c, long id, JSONObject item) {
        JSONArray old = all(c), out = new JSONArray();
        for (int i = 0; i < old.length(); i++) {
            JSONObject o = old.optJSONObject(i);
            if (o.optLong("id") != id) out.put(o);
        }
        if (item != null) out.put(item);
        sp(c).edit().putString("items", out.toString()).commit();
        schedule(c, id, item, System.currentTimeMillis());
    }

    private static void schedule(Context c, long id, JSONObject o, long after) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, ReminderReceiver.class).setAction("study." + id).putExtra("id", id);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) piFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, piFlags);
        am.cancel(pi);
        if (o == null) return;
        int d = o.optInt("date"), m = o.optInt("start");
        Calendar t = Calendar.getInstance();
        t.clear();
        t.set(d / 10000, d / 100 % 100 - 1, d % 100, m / 60, m % 60);
        while (o.optBoolean("weekly") && t.getTimeInMillis() - BEFORE <= after) {
            t.add(Calendar.DATE, 7);
        }
        long at = t.getTimeInMillis() - BEFORE;
        if (at <= after) return;
        if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (intent == null) return;
        boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction());
        JSONArray a = all(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            long id = o.optLong("id");
            if (boot) {
                schedule(c, id, o, System.currentTimeMillis());
            } else if (id == intent.getLongExtra("id", 0)) {
                notify(c, (int) id, o);
                if (o.optBoolean("weekly")) schedule(c, id, o, System.currentTimeMillis() + 60000);
            }
        }
    }

    private void notify(Context c, int id, JSONObject o) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (o == null) return;
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("study", "Nhắc lịch học",
                    NotificationManager.IMPORTANCE_HIGH));
            b = new Notification.Builder(c, "study");
        } else {
            b = new Notification.Builder(c);
        }
        int contentFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) contentFlags |= PendingIntent.FLAG_IMMUTABLE;
        b.setSmallIcon(R.drawable.ic_stat_nebula).setContentTitle("Sắp đến giờ: " + o.optString("title"))
                .setContentText(o.optString("subject")).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, CalendarActivity.class), contentFlags));
        nm.notify(id, b.build());
    }
}
