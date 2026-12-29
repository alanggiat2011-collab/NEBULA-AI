package com.example.aihomework;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class ImageUtil {
    private ImageUtil() {
    }

    /** Thu nhỏ (cạnh dài tối đa maxSide) rồi nén JPEG -> Base64 (không xuống dòng). Không recycle ảnh gốc. */
    public static String toBase64Jpeg(Bitmap src, int maxSide) {
        int w = src.getWidth();
        int h = src.getHeight();
        int m = Math.max(w, h);
        Bitmap b = src;
        if (m > maxSide) {
            float f = maxSide / (float) m;
            b = Bitmap.createScaledBitmap(src, Math.round(w * f), Math.round(h * f), true);
        }
        int quality = 80;
        byte[] data;
        do {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, quality, bos);
            data = bos.toByteArray();
            quality -= 15;
        } while (data.length > 3500000 && quality > 20); // Groq giới hạn ~4MB base64
        if (b != src) {
            b.recycle();
        }
        return Base64.encodeToString(data, Base64.NO_WRAP);
    }

    /** Ảnh gần như đen hoàn toàn = nội dung bị chặn chụp (FLAG_SECURE/DRM). */
    public static boolean looksBlank(Bitmap b) {
        int steps = 24;
        for (int i = 0; i < steps; i++) {
            for (int j = 0; j < steps; j++) {
                int x = Math.min(b.getWidth() - 1, (b.getWidth() * (2 * i + 1)) / (2 * steps));
                int y = Math.min(b.getHeight() - 1, (b.getHeight() * (2 * j + 1)) / (2 * steps));
                int p = b.getPixel(x, y);
                if (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF) > 24) {
                    return false;
                }
            }
        }
        return true;
    }

    public static Bitmap decodeUri(Context c, Uri uri, int maxSide) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException("Không mở được ảnh");
        }
        BitmapFactory.decodeStream(in, null, o);
        in.close();
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / sample > maxSide * 2) {
            sample *= 2;
        }
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        in = c.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException("Không mở được ảnh");
        }
        Bitmap bmp = BitmapFactory.decodeStream(in, null, o2);
        in.close();
        if (bmp == null) {
            throw new IOException("Không đọc được ảnh");
        }
        return bmp;
    }
}
