package com.cardozotv.app;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

/** Reproductor de canales en vivo: nombre del canal y barra completa (solo decorativa). */
final class LiveScreen extends Screen {
    private static final int RETRIES = 3;
    private final Models.Channel channel;
    private final PlayerScreen.VideoBox video;
    private final SurfaceView surface;
    private final FrameLayout controls, errorBox;
    private final TextView loading, errorText;
    private final Ui.Button retry;
    private ExoPlayer player;
    private boolean failed;
    private boolean direct; // señal que no es HLS (video continuo)
    private int attempts;

    private final Runnable hide = new Runnable() {
        public void run() { controls.setVisibility(View.GONE); }
    };

    private final Runnable reconnect = new Runnable() {
        public void run() {
            if (!alive || player == null) return;
            release();
            open();
        }
    };

    LiveScreen(MainActivity act, Models.Channel c) {
        super(act);
        channel = c;

        video = new PlayerScreen.VideoBox(act);
        surface = new SurfaceView(act);
        video.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        root.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        loading = Ui.text(act, "Cargando…", 26, Ui.WHITE, Ui.MEDIUM);
        loading.setGravity(Gravity.CENTER);
        loading.setShadowLayer(8, 0, 0, Ui.BLACK);
        Ui.place(root, loading, 0, 520, 1920, -2);

        controls = new FrameLayout(act);
        root.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        TextView name = Ui.text(act, c.name, 32, Ui.WHITE, Ui.BOLD);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setShadowLayer(8, 0, 0, Ui.BLACK);
        Ui.place(controls, name, 260, 808, 1400, -2);
        View bar = new View(act);
        bar.setBackground(Ui.box(Ui.BLUE, 20, 0, 0));
        Ui.place(controls, bar, 260, 885, 1400, 20);
        View knob = new View(act);
        knob.setBackground(Ui.box(Ui.BLUE, 30, 0, 0));
        Ui.place(controls, knob, 1645, 880, 30, 30);

        errorBox = new FrameLayout(act);
        errorBox.setBackgroundColor(0xe6000000);
        errorBox.setVisibility(View.GONE);
        root.addView(errorBox, new FrameLayout.LayoutParams(-1, -1));
        errorText = Ui.text(act, "No se pudo ver el canal. Revisá la conexión o el enlace.",
                28, Ui.WHITE, Ui.MEDIUM);
        errorText.setGravity(Gravity.CENTER);
        Ui.place(errorBox, errorText, 260, 420, 1400, -2);
        retry = new Ui.Button(act, "Reintentar", 0, 24, 0, Ui.BLUE);
        Ui.place(errorBox, retry, 820, 540, 280, 68);
        retry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                failed = false;
                attempts = 0;
                errorBox.setVisibility(View.GONE);
                root.requestFocus();
                release();
                open();
                showControls();
            }
        });
        root.setFocusable(true);
    }

    @Override void show(boolean returning) {
        root.requestFocus();
        open();
        showControls();
    }

    @Override boolean video() { return true; }

    @Override boolean playing() { return player != null && !failed; }

    @Override void stop() { release(); }

    @Override void start() {
        if (player == null && alive && !failed) {
            open();
            showControls();
        }
    }

    @Override void destroy() {
        super.destroy();
        release();
    }

    private void open() {
        // Permite enlaces http y https, también si uno redirige al otro.
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true);

if ("telefe.argtelemax.workers.dev".equals(
        android.net.Uri.parse(channel.video).getHost())) {

    java.util.Map<String, String> headers =
            new java.util.HashMap<>();

    headers.put("Referer", "https://mitelefe.com/");

    http.setDefaultRequestProperties(headers);
}
        final ExoPlayer p = new ExoPlayer.Builder(act)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .build();
        player = p;
        p.setVideoSurfaceView(surface);
        p.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (player != p) return;
                loading.setVisibility(state == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
                if (state == Player.STATE_READY) attempts = 0;
                if (state == Player.STATE_ENDED) lost();
            }

            @Override public void onPlayerError(PlaybackException error) {
                if (player != p) return;
                // La app quedó atrasada respecto de la señal: vuelve al vivo.
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    p.seekToDefaultPosition();
                    p.prepare();
                    return;
                }
                // El enlace no era una lista HLS: se prueba como video continuo.
                if (!direct && error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED) {
                    direct = true;
                    release();
                    open();
                    return;
                }
                errorText.setText("No se pudo ver el canal. Revisá la conexión o el enlace.\n("
                        + error.getErrorCodeName() + ")");
                lost();
            }

            @Override public void onVideoSizeChanged(VideoSize size) {
                if (player == p && size.height > 0) {
                    video.ratio(size.width * size.pixelWidthHeightRatio / size.height);
                }
            }
        });
        p.setMediaItem(direct ? MediaItem.fromUri(channel.video) : item(channel.video));
        p.setPlayWhenReady(true);
        p.prepare();
        act.restartIdle();
    }

    /** Los canales son HLS aunque el enlace no termine en .m3u8. */
    private static MediaItem item(String url) {
        MediaItem.Builder b = new MediaItem.Builder().setUri(url);
        String path = android.net.Uri.parse(url).getPath();
        if (path == null || !(path.endsWith(".mpd") || path.endsWith(".mp4") || path.endsWith(".ts"))) {
            b.setMimeType(MimeTypes.APPLICATION_M3U8);
        }
        return b.build();
    }

    /** Se cortó la señal: reintenta solo unas veces antes de mostrar el aviso. */
    private void lost() {
        Bg.main.removeCallbacks(reconnect);
        if (attempts++ < RETRIES) {
            loading.setVisibility(View.VISIBLE);
            Bg.main.postDelayed(reconnect, 3000);
            return;
        }
        failed = true;
        loading.setVisibility(View.GONE);
        controls.setVisibility(View.GONE);
        errorBox.setVisibility(View.VISIBLE);
        retry.requestFocus();
    }

    private void release() {
        Bg.main.removeCallbacks(reconnect);
        Bg.main.removeCallbacks(hide);
        if (player == null) return;
        ExoPlayer old = player;
        player = null;
        old.release();
    }

    private void showControls() {
        controls.setVisibility(View.VISIBLE);
        Bg.main.removeCallbacks(hide);
        Bg.main.postDelayed(hide, 4000);
    }

    /** OK o las flechas muestran el nombre del canal. */
    @Override boolean key(KeyEvent e) {
        if (failed) return false;
        int code = e.getKeyCode();
        boolean ours = Rails.isOk(code) || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (ours && e.getAction() == KeyEvent.ACTION_DOWN) showControls();
        return ours;
    }
}
