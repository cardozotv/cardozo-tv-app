package com.cardozotv.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.concurrent.Callable;

/** Pantalla 1. */
final class SplashScreen extends Screen {
    private final Ring ring;
    private final TextView percent, error;
    private final Ui.Button retry;
    private final ImageView logo;
    private long zoomStart;

    /** Zoom del logo cuadro a cuadro: funciona aunque el televisor tenga las animaciones apagadas. */
    private final Runnable zoom = new Runnable() {
        public void run() {
            if (!alive) return;
            double turn = (System.currentTimeMillis() - zoomStart) / 2000.0 * 2 * Math.PI;
            float scale = 1f - 0.10f * (float) Math.cos(turn);
            logo.setScaleX(scale);
            logo.setScaleY(scale);
            Bg.main.postDelayed(this, 16);
        }
    };
    private float shown = 1, target = 5;
    private long startedAt;
    private Runnable next;
    private boolean failed, done;

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!alive || failed || done) return;
            // Avanza según la carga real, en no menos de 4 segundos.
            float byTime = (System.currentTimeMillis() - startedAt) / 40f;
            float limit = Math.min(target, byTime);
            if (shown < limit) shown = Math.min(limit, shown + 2.5f);
            percent.setText((int) shown + "%");
            ring.set(shown / 100f);
            if (shown >= 100 && next != null) {
                done = true;
                next.run();
                return;
            }
            Bg.main.postDelayed(this, 30);
        }
    };

    SplashScreen(MainActivity act) {
        super(act);
        logo = new ImageView(act);
        logo.setImageResource(R.drawable.logo);
        Ui.place(root, logo, 683, 500, 554, 80);
        TextView version = Ui.text(act, "Versión " + BuildConfig.VERSION_NAME, 18, Ui.GRAY, Ui.REGULAR);
        version.setGravity(Gravity.RIGHT);
        Ui.place(root, version, 1492, 1020, 380, -2);
        zoomStart = System.currentTimeMillis();
        zoom.run();
        ring = Ui.place(root, new Ring(act), 920, 830, 80, 80);
        percent = Ui.text(act, "1%", 17, Ui.WHITE, Ui.MEDIUM);
        percent.setGravity(Gravity.CENTER);
        Ui.place(root, percent, 920, 830, 80, 80);
        error = Ui.text(act, "No pudimos conectarnos. Revisá la conexión a internet.", 24, Ui.WHITE, Ui.REGULAR);
        error.setGravity(Gravity.CENTER);
        error.setVisibility(View.GONE);
        Ui.place(root, error, 360, 930, 1200, 40);
        retry = new Ui.Button(act, "Reintentar", 0, 22, 0, Ui.BLUE);
        retry.setVisibility(View.GONE);
        Ui.place(root, retry, 840, 990, 240, 60);
        retry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { load(); }
        });
    }

    @Override void show(boolean returning) { load(); }

    @Override void destroy() {
        super.destroy();
        Bg.main.removeCallbacks(zoom);
        Bg.main.removeCallbacks(tick);
    }

    private void load() {
        failed = false;
        next = null;
        shown = 1;
        target = 15;
        startedAt = System.currentTimeMillis();
        error.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        Bg.main.removeCallbacks(tick);
        tick.run();
        checkUpdate();
    }

    private void checkUpdate() {
        Bg.run(new Callable<Updater.Info>() {
            public Updater.Info call() throws Exception {
                return Api.hasSession() ? Updater.check() : null;
            }
        }, new Bg.Done<Updater.Info>() {
            public void ok(Updater.Info info) {
                if (!alive) return;
                target = 35;
                if (info == null) loadData();
                else Updater.ask(act, info, new Runnable() {
                    public void run() { loadData(); }
                });
            }

            public void fail(Exception e) { onError(); }
        });
    }

    private void loadData() {
        if (!Api.hasSession()) {
            finishWith(new Runnable() {
                public void run() { act.reset(new LoginScreen(act)); }
            });
            return;
        }
        target = 60;
        Bg.run(new Callable<Void>() {
            public Void call() throws Exception {
                Repo.loadProfiles();
                Bg.main.post(new Runnable() { public void run() { target = 75; } });
                Repo.loadCatalog();
                Bg.main.post(new Runnable() { public void run() { target = 90; } });
                for (Models.Profile p : Repo.profiles) Images.load(Repo.avatarUrl(p.avatar), Ui.u(160));
                return null;
            }
        }, new Bg.Done<Void>() {
            public void ok(Void v) {
                if (!alive) return;
                finishWith(new Runnable() {
                    public void run() {
                        act.reset(Repo.profiles.isEmpty() ? new ProfileFormScreen(act, null, null)
                                : new ProfilesScreen(act));
                    }
                });
            }

            public void fail(Exception e) { onError(); }
        });
    }

    private void finishWith(Runnable r) {
        next = r;
        target = 100;
    }

    private void onError() {
        if (!alive) return;
        if (!Api.hasSession()) {
            finishWith(new Runnable() {
                public void run() { act.reset(new LoginScreen(act)); }
            });
            return;
        }
        failed = true;
        error.setVisibility(View.VISIBLE);
        retry.setVisibility(View.VISIBLE);
        retry.requestFocus();
    }

    private static final class Ring extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float value;

        Ring(Context c) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.u(10));
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        void set(float v) {
            value = v;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float pad = paint.getStrokeWidth() / 2;
            android.graphics.RectF r = new android.graphics.RectF(pad, pad, getWidth() - pad, getHeight() - pad);
            paint.setColor(Ui.BLUE);
            canvas.drawArc(r, 0, 360, false, paint);
            paint.setColor(Ui.ORANGE);
            canvas.drawArc(r, -90, 360 * value, false, paint);
        }
    }
}
