package com.cardozotv.app;

import android.view.Choreographer;
import android.view.View;

import java.util.WeakHashMap;

/** Animaciones cuadro a cuadro: se ven igual aunque el televisor tenga las animaciones apagadas. */
final class Anim {
    private static final WeakHashMap<View, Object> running = new WeakHashMap<>();

    /** Lleva la vista desde donde está hasta la posición, tamaño y transparencia indicados. */
    static void to(final View v, final float x, final float y, final float scale, final float alpha,
                   final long ms, final Runnable end) {
        final Object token = new Object();
        running.put(v, token);
        final float x0 = v.getTranslationX(), y0 = v.getTranslationY();
        final float s0 = v.getScaleX(), a0 = v.getAlpha();
        Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {
            private long start;

            public void doFrame(long now) {
                if (running.get(v) != token) return;
                if (start == 0) start = now;
                float t = Math.min(1f, (now - start) / (ms * 1000000f));
                float f = 1 - (1 - t) * (1 - t) * (1 - t); // frena suavemente al final
                v.setTranslationX(x0 + (x - x0) * f);
                v.setTranslationY(y0 + (y - y0) * f);
                v.setScaleX(s0 + (scale - s0) * f);
                v.setScaleY(s0 + (scale - s0) * f);
                v.setAlpha(a0 + (alpha - a0) * f);
                if (t < 1) {
                    Choreographer.getInstance().postFrameCallback(this);
                } else {
                    running.remove(v);
                    if (end != null) end.run();
                }
            }
        });
    }

    /** Aparece desde un desplazamiento o tamaño inicial hasta su lugar normal. */
    static void in(View v, float fromX, float fromY, float fromScale, long ms) {
        v.setTranslationX(fromX);
        v.setTranslationY(fromY);
        v.setScaleX(fromScale);
        v.setScaleY(fromScale);
        v.setAlpha(0);
        to(v, 0, 0, 1, 1, ms, null);
    }

    static void cancel(View v) { running.remove(v); }

    private Anim() { }
}
