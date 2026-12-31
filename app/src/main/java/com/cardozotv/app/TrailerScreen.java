package com.cardozotv.app;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import java.util.Locale;

/** El tráiler a pantalla completa. No guarda historial. */
final class TrailerScreen extends Screen {
    private final DetailScreen detail;
    private final Models.Title title;
    private final PlayerScreen.VideoBox video;
    private final SurfaceView surface;
    private final FrameLayout controls;
    private final Ui.Button center;
    private final View bar, knob;
    private final TextView leftTime, rightTime, loading, error;
    private ExoPlayer player;
    private long position;
    private boolean failed, ended;

    static ExoPlayer newPlayer(MainActivity act) {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true);
        return new ExoPlayer.Builder(act)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .build();
    }

    private final Runnable hide = new Runnable() {
        public void run() {
            if (player != null && player.getPlayWhenReady()) controls.setVisibility(View.GONE);
        }
    };

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!alive || player == null) return;
            paint();
            Bg.main.postDelayed(this, 500);
        }
    };

    TrailerScreen(MainActivity act, DetailScreen detail, Models.Title t) {
        super(act);
        this.detail = detail;
        title = t;
        position = detail.trailerPosition;

        video = new PlayerScreen.VideoBox(act);
        surface = new SurfaceView(act);
        video.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        root.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        loading = Ui.text(act, "Cargando…", 26, Ui.WHITE, Ui.MEDIUM);
        loading.setGravity(Gravity.CENTER);
        loading.setShadowLayer(8, 0, 0, Ui.BLACK);
        Ui.place(root, loading, 0, 640, 1920, -2);

        controls = new FrameLayout(act);
        root.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        center = new Ui.Button(act, "", R.drawable.ic_pause, 20, 48, Ui.BLUE);
        center.alwaysOn = true;
        center.setActive(true);
        center.setFocusable(false);
        Ui.place(controls, center, 910, 490, 100, 100);
        TextView name = Ui.text(act, t.title + " · Tráiler", 32, Ui.WHITE, Ui.BOLD);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setShadowLayer(8, 0, 0, Ui.BLACK);
        Ui.place(controls, name, 260, 808, 1400, -2);
        View back = new View(act);
        back.setBackground(Ui.box(Ui.GRAY, 20, 0, 0));
        Ui.place(controls, back, 260, 885, 1400, 20);
        bar = new View(act);
        bar.setBackground(Ui.box(Ui.BLUE, 20, 0, 0));
        Ui.place(controls, bar, 260, 885, 20, 20);
        knob = new View(act);
        knob.setBackground(Ui.box(Ui.BLUE, 30, 0, 0));
        Ui.place(controls, knob, 245, 880, 30, 30);
        leftTime = Ui.text(act, "", 20, Ui.WHITE, Ui.REGULAR);
        leftTime.setGravity(Gravity.RIGHT);
        Ui.place(controls, leftTime, 98, 882, 150, -2);
        rightTime = Ui.text(act, "", 20, Ui.WHITE, Ui.REGULAR);
        Ui.place(controls, rightTime, 1672, 882, 150, -2);

        error = Ui.text(act, "No se pudo reproducir el tráiler. Pulsá Atrás.", 28, Ui.WHITE, Ui.MEDIUM);
        error.setGravity(Gravity.CENTER);
        error.setVisibility(View.GONE);
        Ui.place(root, error, 260, 500, 1400, -2);
        root.setFocusable(true);
    }

    @Override void show(boolean returning) {
        root.requestFocus();
        open();
        showControls();
    }

    @Override boolean video() { return true; }

    @Override boolean playing() {
        return player != null && !failed && player.getPlayWhenReady();
    }

    @Override void stop() { release(); }

    @Override void start() {
        if (player == null && alive && !failed) {
            open();
            showControls();
        }
    }

    @Override void destroy() {
        release();
        // La ficha sigue el tráiler desde acá, salvo que haya terminado.
        detail.trailerPosition = ended ? 0 : position;
        detail.trailerDone = ended || failed;
        super.destroy();
    }

    private void open() {
        final ExoPlayer p = newPlayer(act);
        player = p;
        p.setVideoSurfaceView(surface);
        p.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (player != p) return;
                loading.setVisibility(state == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
                if (state == Player.STATE_ENDED) {
                    ended = true;
                    if (act.top() == TrailerScreen.this) act.pop();
                }
            }

            @Override public void onPlayerError(PlaybackException e) {
                if (player != p) return;
                failed = true;
                loading.setVisibility(View.GONE);
                controls.setVisibility(View.GONE);
                error.setVisibility(View.VISIBLE);
            }

            @Override public void onVideoSizeChanged(VideoSize size) {
                if (player == p && size.height > 0) {
                    video.ratio(size.width * size.pixelWidthHeightRatio / size.height);
                }
            }
        });
        p.setMediaItem(MediaItem.fromUri(title.trailer));
        p.seekTo(position);
        p.setPlayWhenReady(true);
        p.prepare();
        act.restartIdle();
        Bg.main.removeCallbacks(tick);
        tick.run();
    }

    private void release() {
        Bg.main.removeCallbacks(tick);
        Bg.main.removeCallbacks(hide);
        if (player == null) return;
        if (!failed) position = Math.max(0, player.getCurrentPosition());
        ExoPlayer old = player;
        player = null;
        old.release();
    }

    private void showControls() {
        if (failed) return;
        controls.setVisibility(View.VISIBLE);
        center.setIcon(player != null && player.getPlayWhenReady() ? R.drawable.ic_pause : R.drawable.ic_play);
        paint();
        Bg.main.removeCallbacks(hide);
        Bg.main.postDelayed(hide, 4000);
    }

    private static String time(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    private void paint() {
        if (player == null || controls.getVisibility() != View.VISIBLE) return;
        long duration = player.getDuration();
        if (duration == C.TIME_UNSET || duration <= 0) return;
        long now = player.getCurrentPosition();
        float f = Math.min(1f, now / (float) duration);
        leftTime.setText("-" + time(duration - now));
        rightTime.setText(time(duration));
        bar.getLayoutParams().width = Ui.u(20 + 1380 * f);
        bar.requestLayout();
        knob.setTranslationX(Ui.u(1400 * f));
    }

    @Override boolean key(KeyEvent e) {
        if (failed) return false;
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean toggle = Rails.isOk(code) || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || code == KeyEvent.KEYCODE_MEDIA_PLAY || code == KeyEvent.KEYCODE_MEDIA_PAUSE;
        boolean forward = code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        boolean rewind = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MEDIA_REWIND;
        boolean other = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN;
        if (!toggle && !forward && !rewind && !other) return false;
        // El OK que abrió esta pantalla no tiene que pausarla: solo cuenta la pulsación nueva.
        if (down && player != null) {
            if (toggle && e.getRepeatCount() == 0) {
                player.setPlayWhenReady(!player.getPlayWhenReady());
                act.restartIdle();
            } else if (forward || rewind) {
                long target = Math.max(0, player.getCurrentPosition() + (forward ? 10000 : -10000));
                long duration = player.getDuration();
                if (duration != C.TIME_UNSET) target = Math.min(target, Math.max(0, duration - 1000));
                player.seekTo(target);
            }
            showControls();
        }
        return true;
    }
}
