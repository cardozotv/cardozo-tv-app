package com.cardozotv.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Carga de imágenes con memoria y disco, para que la app sea fluida. */
final class Images {
    private static final long WEEK = 7L * 24 * 3600 * 1000;
    private static final ExecutorService pool = Executors.newFixedThreadPool(4);
    private static File dir;
    private static LruCache<String, Bitmap> memory;
    static volatile String lastError;

    static void init(Context c) {
        dir = new File(c.getCacheDir(), "img");
        dir.mkdirs();
        int size = (int) (Runtime.getRuntime().maxMemory() / 6);
        memory = new LruCache<String, Bitmap>(size) {
            @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
        };
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) if (System.currentTimeMillis() - f.lastModified() > WEEK) f.delete();
        }
    }

    static void into(final ImageView v, final String url, final int width) {
        final String key = url + "@" + width;
        v.setTag(key);
        if (url == null || url.length() == 0) {
            v.setImageDrawable(null);
            return;
        }
        Bitmap cached = memory.get(key);
        if (cached != null) {
            v.setImageBitmap(cached);
            return;
        }
        v.setImageDrawable(null);
        pool.execute(new Runnable() {
            public void run() {
                if (!key.equals(v.getTag())) return;
                final Bitmap b = load(url, width);
                if (b == null) return;
                memory.put(key, b);
                Bg.main.post(new Runnable() {
                    public void run() {
                        if (!key.equals(v.getTag())) return;
                        v.setImageBitmap(b);
                        v.setAlpha(0f);
                        Anim.to(v, 0, 0, 1, 1, 250, null);
                    }
                });
            }
        });
    }

    /** Descarga y decodifica (bloqueante). Devuelve null si no se pudo. */
    static Bitmap load(String url, int width) {
        try {
            File f = new File(dir, hash(url));
            if (!f.exists()) download(url, f);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= width) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
            if (b == null) {
                f.delete();
                lastError = "el archivo no es una imagen compatible";
            }
            return b;
        } catch (Exception e) {
            lastError = e.getMessage();
            return null;
        } catch (OutOfMemoryError e) {
            memory.evictAll();
            return null;
        }
    }

    private static void download(String url, File target) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        File tmp = File.createTempFile("img", null, dir);
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
            if (!tmp.renameTo(target)) throw new IOException("No se pudo guardar");
        } finally {
            tmp.delete();
            c.disconnect();
        }
    }

    private static String hash(String s) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format("%02x", x & 0xff));
        return b.toString();
    }

    private Images() { }
}
