package com.ddh.jsbHelper;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 轻量图片加载：内存 LruCache + 后台线程 + 失败时自动走签名地址。 */
public final class ImageLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 8)) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount() / 1024; }
    };

    private ImageLoader() {}

    public static void clear() { CACHE.evictAll(); }

    public static Bitmap cached(String key) { return CACHE.get(key); }

    public static void load(String path, ImageView iv, int reqW, int reqH) {
        if (iv == null) return;
        if (path == null || path.isEmpty()) { iv.setImageDrawable(null); return; }
        String tag = path + "|" + reqW + "x" + reqH;
        iv.setTag(tag);
        Bitmap hit = CACHE.get(tag);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        iv.setImageDrawable(null);
        Api.POOL.execute(() -> {
            Bitmap bm = fetchBitmap(path, reqW, reqH);
            if (bm != null) CACHE.put(tag, bm);
            Api.main(() -> {
                if (tag.equals(iv.getTag()) && bm != null) iv.setImageBitmap(bm);
            });
        });
    }

    public static void loadFull(String path, Api.Cb cb) {
        Api.POOL.execute(() -> {
            Bitmap bm = fetchBitmap(path, 0, 0);
            Api.main(() -> {
                if (bm == null) { cb.done(null, new Exception("图片加载失败")); return; }
                try {
                    org.json.JSONObject o = new org.json.JSONObject();
                    o.put("_bitmap", bm);
                    cb.done(o, null);
                } catch (Exception e) { cb.done(null, e); }
            });
        });
    }

    public static Bitmap fetchBitmap(String path, int reqW, int reqH) {
        java.util.List<String> urls = new java.util.ArrayList<>();
        if (path == null || path.isEmpty()) return null;
        if (path.startsWith("http")) {
            urls.addAll(Util.imageCandidates(path));
        } else {
            urls.add(Util.imageUrl(path));
            urls.add(Util.signedUrl(path));
        }
        for (String u : urls) {
            byte[] data = httpBytes(u, 7000, 14000);
            if (data != null && data.length > 100) {
                Bitmap bm = decode(data, reqW, reqH);
                if (bm != null) return bm;
            }
        }
        return null;
    }

    private static byte[] httpBytes(String u, int connectMs, int readMs) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(u).openConnection();
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setInstanceFollowRedirects(true);
            conn.setUseCaches(true);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return bo.toByteArray();
            }
        } catch (Exception e) { return null; }
        finally { if (conn != null) conn.disconnect(); }
    }

    private static Bitmap decode(byte[] data, int reqW, int reqH) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        int sample = 1;
        if (reqW > 0 && reqH > 0 && opts.outWidth > 0 && opts.outHeight > 0) {
            while (opts.outWidth / (sample * 2) >= reqW && opts.outHeight / (sample * 2) >= reqH) sample *= 2;
        } else if (opts.outWidth > 0 && opts.outWidth > 2160) {
            while (opts.outWidth / (sample * 2) >= 2160) sample *= 2;
        }
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = sample;
        try { return BitmapFactory.decodeByteArray(data, 0, data.length, opts); }
        catch (OutOfMemoryError e) { return null; }
    }
}
