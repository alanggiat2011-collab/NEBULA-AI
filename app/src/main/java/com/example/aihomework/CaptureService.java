package com.example.aihomework;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import java.nio.ByteBuffer;

/**
 * Giữ phiên MediaProjection chính thức. Tạo VirtualDisplay đúng MỘT lần cho mỗi lần người dùng cấp quyền.
 */
public class CaptureService extends Service {
    public static final String ACTION_START = "com.example.aihomework.START_CAPTURE";
    public static final String ACTION_STOP = "com.example.aihomework.STOP_CAPTURE";
    public static final String EXTRA_CODE = "code";
    public static final String EXTRA_DATA = "data";
    private static final int NOTIF_ID = 1002;
    private static final int FGS_TYPE_MEDIA_PROJECTION = 0x20;

    private static volatile CaptureService instance;

    private final Object lock = new Object();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private Image latest;
    private HandlerThread thread;
    private Handler bg;
    private int w;
    private int h;
    private int dpi;

    private final MediaProjection.Callback projCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            main.post(new Runnable() {
					@Override
					public void run() {
						stopSelf();
					}
				});
        }
    };

    private final ImageReader.OnImageAvailableListener listener = new ImageReader.OnImageAvailableListener() {
        @Override
        public void onImageAvailable(ImageReader r) {
            Image img = null;
            try {
                img = r.acquireLatestImage();
            } catch (Exception ignored) {
            }
            if (img == null) {
                return;
            }
            synchronized (lock) {
                if (latest != null) {
                    latest.close();
                }
                latest = img;
            }
        }
    };

    public static boolean isReady() {
        CaptureService s = instance;
        return s != null && s.projection != null;
    }

    public static Bitmap grab() {
        CaptureService s = instance;
        return s == null ? null : s.grabInternal();
    }

    public static void stopSession(Context c) {
        c.stopService(new Intent(c, CaptureService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, NotificationHelper.capture(this), FGS_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIF_ID, NotificationHelper.capture(this));
            }
        } catch (Exception e) {
            UiUtil.toast(this, "Lỗi foreground service chụp màn hình: " + e.getMessage());
            stopSelf();
            FloatingService.start(this, FloatingService.ACTION_CAPTURE_DENIED);
            return START_NOT_STICKY;
        }

        int code = intent.getIntExtra(EXTRA_CODE, 0);
        Intent data = (Intent) intent.getParcelableExtra(EXTRA_DATA);
        if (data == null) {
            stopSelf();
            FloatingService.start(this, FloatingService.ACTION_CAPTURE_DENIED);
            return START_NOT_STICKY;
        }
        releaseAll();
        try {
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = m.getMediaProjection(code, data);
            if (projection == null) {
                throw new IllegalStateException("MediaProjection null");
            }
            thread = new HandlerThread("ai-homework-capture");
            thread.start();
            bg = new Handler(thread.getLooper());
            projection.registerCallback(projCallback, bg);
            setupDisplay();
            instance = this;
            FloatingService.start(this, FloatingService.ACTION_CAPTURE_READY);
        } catch (Exception e) {
            UiUtil.toast(this, "Không khởi tạo được phiên chụp: " + e.getMessage());
            releaseAll();
            stopSelf();
            FloatingService.start(this, FloatingService.ACTION_CAPTURE_DENIED);
        }
        return START_NOT_STICKY;
    }

    private void setupDisplay() {
        Point p = UiUtil.realSize(this);
        w = p.x;
        h = p.y;
        dpi = getResources().getDisplayMetrics().densityDpi;
        reader = newReader();
        display = projection.createVirtualDisplay("AIHomework", w, h, dpi,
												  DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);
    }

    private ImageReader newReader() {
        ImageReader r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3);
        r.setOnImageAvailableListener(listener, bg);
        return r;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        synchronized (lock) {
            if (display == null || projection == null) {
                return;
            }
            Point p = UiUtil.realSize(this);
            if (p.x == w && p.y == h) {
                return;
            }
            w = p.x;
            h = p.y;
            closeLatest();
            ImageReader old = reader;
            reader = newReader();
            display.resize(w, h, dpi);
            display.setSurface(reader.getSurface());
            if (old != null) {
                old.close();
            }
        }
    }

    private Bitmap grabInternal() {
        long end = SystemClock.uptimeMillis() + 2500;
        while (true) {
            synchronized (lock) {
                if (latest != null) {
                    try {
                        return toBitmap(latest);
                    } catch (Throwable t) {
                        return null;
                    }
                }
            }
            if (SystemClock.uptimeMillis() > end) {
                return null;
            }
            try {
                Thread.sleep(80);
            } catch (InterruptedException e) {
                return null;
            }
        }
    }

    private static Bitmap toBitmap(Image img) {
        Image.Plane p = img.getPlanes()[0];
        ByteBuffer buf = p.getBuffer();
        int rowStride = p.getRowStride();
        int pixelStride = p.getPixelStride();
        int bw = rowStride / pixelStride;
        Bitmap full = Bitmap.createBitmap(bw, img.getHeight(), Bitmap.Config.ARGB_8888);
        buf.rewind();
        full.copyPixelsFromBuffer(buf);
        if (bw == img.getWidth()) {
            return full;
        }
        Bitmap crop = Bitmap.createBitmap(full, 0, 0, img.getWidth(), img.getHeight());
        full.recycle();
        return crop;
    }

    private void closeLatest() {
        if (latest != null) {
            latest.close();
            latest = null;
        }
    }

    private void releaseAll() {
        synchronized (lock) {
            closeLatest();
            if (display != null) {
                display.release();
                display = null;
            }
            if (reader != null) {
                reader.close();
                reader = null;
            }
            MediaProjection p = projection;
            projection = null;
            if (p != null) {
                try {
                    p.unregisterCallback(projCallback);
                } catch (Exception ignored) {
                }
                try {
                    p.stop();
                } catch (Exception ignored) {
                }
            }
        }
        if (thread != null) {
            thread.quitSafely();
            thread = null;
        }
    }

    @Override
    public void onDestroy() {
        instance = null;
        releaseAll();
        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

