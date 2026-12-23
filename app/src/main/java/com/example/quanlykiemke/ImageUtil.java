package com.example.quanlykiemke;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Lưu ảnh sản phẩm vào bộ nhớ app và tải ảnh thu nhỏ. */
public final class ImageUtil {

    private static final int MAX_SIZE = 800;

    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(30) {
            };

    private ImageUtil() {
    }

    /** Sao chép ảnh người dùng chọn vào thư mục riêng của app (thu nhỏ). */
    public static String saveFromUri(Context context, Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                BitmapFactory.decodeStream(in, null, bounds);
            }

            int sample = 1;
            while (bounds.outWidth / sample > MAX_SIZE * 2
                    || bounds.outHeight / sample > MAX_SIZE * 2) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bitmap;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                bitmap = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bitmap == null) return null;

            int w = bitmap.getWidth();
            int h = bitmap.getHeight();
            int max = Math.max(w, h);
            if (max > MAX_SIZE) {
                float ratio = (float) MAX_SIZE / max;
                bitmap = Bitmap.createScaledBitmap(
                        bitmap,
                        Math.max(1, Math.round(w * ratio)),
                        Math.max(1, Math.round(h * ratio)),
                        true
                );
            }

            File dir = new File(context.getFilesDir(), "product_images");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File out = new File(dir, "p_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            }
            return out.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    /** Tải ảnh thu nhỏ (có cache). Trả về null nếu không có ảnh. */
    public static Bitmap loadThumb(String path, int sizePx) {
        if (path == null || path.isEmpty()) return null;

        String key = path + "@" + sizePx;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;

        File file = new File(path);
        if (!file.exists()) return null;

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);

        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= sizePx
                && bounds.outHeight / (sample * 2) >= sizePx) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeFile(path, opts);
        if (bitmap != null) CACHE.put(key, bitmap);
        return bitmap;
    }
}
