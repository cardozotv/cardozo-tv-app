package com.cardozotv.app;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tareas en segundo plano con respuesta en el hilo de la pantalla. */
final class Bg {
    interface Done<T> {
        void ok(T value);
        void fail(Exception e);
    }

    static final Handler main = new Handler(Looper.getMainLooper());
    private static final ExecutorService pool = Executors.newFixedThreadPool(3);

    static <T> void run(final Callable<T> work, final Done<T> done) {
        pool.execute(new Runnable() {
            public void run() {
                try {
                    final T value = work.call();
                    main.post(new Runnable() { public void run() { done.ok(value); } });
                } catch (final Exception e) {
                    android.util.Log.w("CardozoTV", e);
                    main.post(new Runnable() { public void run() { done.fail(e); } });
                }
            }
        });
    }

    private Bg() { }
}
