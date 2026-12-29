package com.example.aihomework;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Thông báo foreground. Không bao giờ chứa API Key. */
public final class NotificationHelper {
    public static final String CHANNEL_ID = "ai_homework";

    private NotificationHelper() {
    }

    private static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "NEBULA AI",
                        NotificationManager.IMPORTANCE_LOW));
            }
        }
    }

    private static Notification.Builder builder(Context c, String text) {
        ensureChannel(c);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CHANNEL_ID) : new Notification.Builder(c);
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        b.setSmallIcon(R.drawable.ic_stat_nebula).setContentTitle("NEBULA AI").setContentText(text)
                .setOngoing(true).setContentIntent(open);
        return b;
    }

    private static PendingIntent svc(Context c, Class<?> cls, String action, int req) {
        Intent i = new Intent(c, cls).setAction(action);
        return PendingIntent.getService(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public static Notification floating(Context c) {
        Notification.Builder b = builder(c, "Nút nổi đang chạy");
        b.addAction(0, "Mở bảng", svc(c, FloatingService.class, FloatingService.ACTION_OPEN_PANEL, 1));
        b.addAction(0, "Ẩn/Hiện nút", svc(c, FloatingService.class, FloatingService.ACTION_TOGGLE, 2));
        b.addAction(0, "Thoát", svc(c, FloatingService.class, FloatingService.ACTION_QUIT, 3));
        return b.build();
    }

    public static Notification capture(Context c) {
        Notification.Builder b = builder(c, "Sẵn sàng chụp màn hình để giải bài");
        b.addAction(0, "Dừng chụp", svc(c, CaptureService.class, CaptureService.ACTION_STOP, 4));
        return b.build();
    }

    /** Từ minSdk trở lên truyền kèm foreground service type, thấp hơn thì dùng dạng cũ. */
    public static void startFg(Service s, int id, Notification n, int type, int minSdk) {
        if (Build.VERSION.SDK_INT >= minSdk) {
            s.startForeground(id, n, type);
        } else {
            s.startForeground(id, n);
        }
    }
}
