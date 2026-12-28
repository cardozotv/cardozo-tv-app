package com.cardozotv.app;

import android.content.Context;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.text.CueGroup;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.SubtitleView;

import java.util.Locale;

/** Pantalla 7: reproductor. */
final class PlayerScreen extends Screen {
    private final Models.Title title;
    private Models.Episode episode;
    private ExoPlayer player;
    private final VideoBox video;
    private final SurfaceView surface;
    private final SubtitleView subtitles;
    private final FrameLayout controls, errorBox;
    private final Ui.Button center, tracks, retry, next, skip;
    private final TextView titleText, leftTime, rightTime, episodeText, loading;
    private final View bar, knob;
    private long position;
    private boolean wantPlay = true, failed, nextCancelled, skipCancelled;
    private int countdown = -1, ticks;

    private final Runnable hide = new Runnable() {
        public void run() {
            if (player != null && player.getPlayWhenReady() && !tracks.isFocused()) {
                controls.setVisibility(View.GONE);
            }
        }
    };

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!alive || player == null) return;
            paintTime();
            if (++ticks % 20 == 0 && player.isPlaying()) save();
            checkSkip();
            checkNext();
            Bg.main.postDelayed(this, 500);
        }
    };

    PlayerScreen(MainActivity act, Models.Title t, Models.Episode e) {
        super(act);
        title = t;
        episode = e;
        Models.Progress p = Repo.progressOf(t.id, e == null ? null : e.id);
        position = p == null || p.completed ? 0 : p.position * 1000L;

        video = new VideoBox(act);
        surface = new SurfaceView(act);
        video.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        root.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        subtitles = new SubtitleView(act);
        root.addView(subtitles, new FrameLayout.LayoutParams(-1, -1));

        loading = Ui.text(act, "Cargando…", 26, Ui.WHITE, Ui.MEDIUM);
        loading.setGravity(Gravity.CENTER);
        loading.setShadowLayer(8, 0, 0, Ui.BLACK);
        Ui.place(root, loading, 0, 640, 1920, -2);

        controls = new FrameLayout(act);
        root.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(act);
        shade.setBackgroundColor(0x66000000);
        controls.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        center = new Ui.Button(act, "", R.drawable.ic_play, 20, 48, Ui.BLUE);
        center.alwaysOn = true;
        center.setActive(true);
        Ui.place(controls, center, 910, 490, 100, 100);
        titleText = Ui.text(act, t.title, 32, Ui.WHITE, Ui.BOLD);
        titleText.setGravity(Gravity.CENTER);
        titleText.setSingleLine(true);
        Ui.place(controls, titleText, 260, 808, 1400, -2);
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
        episodeText = Ui.text(act, "", 20, Ui.WHITE, Ui.REGULAR);
        episodeText.setGravity(Gravity.CENTER);
        Ui.place(controls, episodeText, 260, 948, 1400, -2);
        tracks = new Ui.Button(act, "Audio y subtítulos", R.drawable.ic_captions, 20, 28, Ui.BLUE);
        Ui.place(controls, tracks, 1500, 80, 320, 60);
        tracks.setVisibility(View.GONE);
        tracks.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTracks(); }
        });

        // Botones que aparecen solos cuando hacen falta, encima de la barra.
        skip = new Ui.Button(act, "Omitir intro", 0, 20, 0, Ui.BLUE);
        Ui.place(root, skip, 260, 724, 280, 64);
        skip.setVisibility(View.GONE);
        skip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { skipIntro(); }
        });
        next = new Ui.Button(act, "Siguiente episodio", R.drawable.ic_play, 20, 26, Ui.BLUE);
        Ui.place(root, next, 1240, 724, 420, 64);
        next.setVisibility(View.GONE);
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { playNext(); }
        });

        errorBox = new FrameLayout(act);
        errorBox.setBackgroundColor(0xe6000000);
        errorBox.setVisibility(View.GONE);
        root.addView(errorBox, new FrameLayout.LayoutParams(-1, -1));
        TextView error = Ui.text(act, "No se pudo reproducir. Revisá la conexión o el enlace del video.",
                28, Ui.WHITE, Ui.MEDIUM);
        error.setGravity(Gravity.CENTER);
        Ui.place(errorBox, error, 260, 440, 1400, -2);
        retry = new Ui.Button(act, "Reintentar", 0, 24, 0, Ui.BLUE);
        Ui.place(errorBox, retry, 820, 540, 280, 68);
        retry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                failed = false;
                errorBox.setVisibility(View.GONE);
                root.requestFocus();
                release();
                open();
            }
        });
        // Las teclas las maneja esta pantalla; los botones solo toman foco cuando hace falta.
        center.setFocusable(false);
        root.setFocusable(true);
    }

    @Override void show(boolean returning) {
        root.requestFocus();
        open();
    }

    @Override boolean video() { return true; }

    @Override boolean playing() {
        return player != null && !failed && player.getPlayWhenReady()
                && player.getPlaybackState() != Player.STATE_ENDED;
    }

    @Override void stop() {
        save();
        release();
        wantPlay = false;
    }

    @Override void start() {
        if (player == null && alive) {
            open();
            showControls();
        }
    }

    @Override void destroy() {
        save();
        super.destroy();
        release();
    }

    private void open() {
        final ExoPlayer p = new ExoPlayer.Builder(act).build();
        player = p;
        p.setVideoSurfaceView(surface);
        p.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (player != p) return;
                loading.setVisibility(state == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
                if (state == Player.STATE_ENDED) ended();
            }

            @Override public void onPlayerError(PlaybackException error) {
                if (player != p) return;
                failed = true;
                position = Math.max(0, p.getCurrentPosition());
                loading.setVisibility(View.GONE);
                hide(skip);
                hide(next);
                errorBox.setVisibility(View.VISIBLE);
                retry.requestFocus();
            }

            @Override public void onTracksChanged(Tracks current) {
                if (player != p) return;
                int audio = 0, text = 0;
                for (Tracks.Group g : current.getGroups()) {
                    if (g.getType() == C.TRACK_TYPE_AUDIO) audio++;
                    if (g.getType() == C.TRACK_TYPE_TEXT) text++;
                }
                tracks.setVisibility(audio > 1 || text > 0 ? View.VISIBLE : View.GONE);
            }

            @Override public void onCues(CueGroup cues) {
                if (player == p) subtitles.setCues(cues.cues);
            }

            @Override public void onVideoSizeChanged(VideoSize size) {
                if (player == p && size.height > 0) {
                    video.ratio(size.width * size.pixelWidthHeightRatio / size.height);
                }
            }

            @Override public void onIsPlayingChanged(boolean isPlaying) {
                if (player != p) return;
                paintButton();
                if (isPlaying) act.restartIdle();
            }
        });
        episodeText.setText(episode == null ? ""
                : "Temporada " + episode.seasonNumber + "  •  Episodio " + episode.number);
        p.setMediaItem(MediaItem.fromUri(episode == null ? title.video : episode.video));
        p.seekTo(position);
        p.setPlayWhenReady(wantPlay);
        p.prepare();
        if (!wantPlay) showControls();
        else controls.setVisibility(View.GONE);
        paintButton();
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

    private int credits() { return episode == null ? title.credits : episode.credits; }

    private void save() {
        if (player == null) return;
        long duration = player.getDuration();
        long now = failed ? position : player.getCurrentPosition();
        if (duration == C.TIME_UNSET || duration <= 0 || now < 5000) return;
        boolean completed = credits() > 0 ? now >= credits() * 1000L : now >= duration * 95 / 100;
        completed |= player.getPlaybackState() == Player.STATE_ENDED;
        Repo.saveProgress(title, episode, (int) (now / 1000), (int) (duration / 1000), completed);
    }

    private void ended() {
        save();
        Models.Episode n = episode == null ? null : title.nextAfter(episode);
        if (n == null) {
            if (act.top() == this && !act.hasOverlay()) act.pop();
            else showControls();
        } else if (!nextCancelled) {
            if (next.getVisibility() != View.VISIBLE) showNext();
        } else {
            showControls();
        }
    }

    private void checkSkip() {
        if (episode == null || episode.introEnd <= 0 || failed) return;
        long now = player.getCurrentPosition();
        boolean due = now >= episode.introStart * 1000L && now < episode.introEnd * 1000L - 1000;
        if (!due) {
            skipCancelled = false;
            hide(skip);
        } else if (!skipCancelled && skip.getVisibility() != View.VISIBLE) {
            appear(skip);
        }
    }

    private void skipIntro() {
        if (player == null) return;
        long target = episode.introEnd * 1000L;
        long duration = player.getDuration();
        if (duration != C.TIME_UNSET) target = Math.min(target, Math.max(0, duration - 1000));
        player.seekTo(target);
        player.setPlayWhenReady(true);
        wantPlay = true;
        hide(skip);
    }

    private void checkNext() {
        if (episode == null || title.nextAfter(episode) == null || failed) return;
        long duration = player.getDuration();
        boolean ended = player.getPlaybackState() == Player.STATE_ENDED;
        boolean due = ended;
        if (credits() > 0) {
            due |= player.getCurrentPosition() >= credits() * 1000L;
        } else if (duration != C.TIME_UNSET && duration >= 60000) {
            // Sin minuto configurado: aparece justo antes del final.
            due |= player.getCurrentPosition() >= duration - 6000;
        }
        if (!due) {
            nextCancelled = false;
            hide(next);
            return;
        }
        if (nextCancelled) return;
        if (next.getVisibility() != View.VISIBLE) {
            showNext();
        } else if (player.getPlayWhenReady()) {
            // La cuenta baja cada medio segundo: 10 pasos = 5 segundos.
            if (--countdown <= 0) playNext();
            else paintCountdown();
        }
    }

    private void showNext() {
        countdown = 10;
        paintCountdown();
        hide(skip);
        appear(next);
    }

    private void paintCountdown() {
        next.label.setText("Siguiente episodio (" + (countdown + 1) / 2 + " s)");
    }

    /** Muestra el botón y le da el foco, para que alcance con pulsar OK. */
    private void appear(View button) {
        button.setVisibility(View.VISIBLE);
        if (!act.hasOverlay() && !tracks.isFocused()) button.requestFocus();
    }

    private void hide(View button) {
        if (button.getVisibility() != View.VISIBLE) return;
        boolean focused = button.isFocused();
        button.setVisibility(View.GONE);
        if (focused) root.requestFocus();
    }

    /** El botón que se está mostrando, o null. */
    private View floating() {
        if (next.getVisibility() == View.VISIBLE) return next;
        return skip.getVisibility() == View.VISIBLE ? skip : null;
    }

    private void playNext() {
        Models.Episode n = episode == null ? null : title.nextAfter(episode);
        if (n == null) return;
        if (player != null) {
            long duration = player.getDuration();
            if (duration > 0) {
                Repo.saveProgress(title, episode, (int) (duration / 1000), (int) (duration / 1000), true);
            }
        }
        hide(skip);
        hide(next);
        release();
        episode = n;
        Models.Progress p = Repo.progressOf(title.id, n.id);
        position = p == null || p.completed ? 0 : p.position * 1000L;
        wantPlay = true;
        nextCancelled = false;
        skipCancelled = false;
        open();
    }

    private void showControls() {
        controls.setVisibility(View.VISIBLE);
        paintTime();
        paintButton();
        Bg.main.removeCallbacks(hide);
        Bg.main.postDelayed(hide, 4000);
    }

    private void paintButton() {
        center.setIcon(player != null && player.getPlayWhenReady() ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private static String time(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }

    private void paintTime() {
        if (player == null || controls.getVisibility() != View.VISIBLE) return;
        long duration = player.getDuration();
        if (duration == C.TIME_UNSET || duration <= 0) {
            leftTime.setText("");
            rightTime.setText("");
            return;
        }
        long now = player.getCurrentPosition();
        float f = Math.min(1f, now / (float) duration);
        leftTime.setText("-" + time(duration - now));
        rightTime.setText(time(duration));
        bar.getLayoutParams().width = Ui.u(20 + 1380 * f);
        bar.requestLayout();
        knob.setTranslationX(Ui.u(1400 * f));
    }

    private void seek(long delta) {
        if (player == null) return;
        long duration = player.getDuration();
        long target = Math.max(0, player.getCurrentPosition() + delta);
        if (duration != C.TIME_UNSET) target = Math.min(target, Math.max(0, duration - 1000));
        player.seekTo(target);
        countdown = 10;
    }

    private void setPlay(boolean play) {
        if (player == null) return;
        if (play && player.getPlaybackState() == Player.STATE_ENDED) player.seekTo(0);
        wantPlay = play;
        player.setPlayWhenReady(play);
        act.restartIdle();
        if (!play) save();
        showControls();
    }

    @Override boolean key(KeyEvent e) {
        if (failed) return false;
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean playKey = code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_MEDIA_PLAY
                || code == KeyEvent.KEYCODE_MEDIA_PAUSE || code == KeyEvent.KEYCODE_SPACE;
        if (playKey) {
            if (down && e.getRepeatCount() == 0 && player != null) {
                setPlay(code == KeyEvent.KEYCODE_MEDIA_PLAY ? true
                        : code == KeyEvent.KEYCODE_MEDIA_PAUSE ? false : !player.getPlayWhenReady());
            }
            return true;
        }
        // Con "Omitir intro" o "Siguiente episodio" enfocado, OK lo pulsa; abajo vuelve al video.
        View button = floating();
        if (button != null && button.isFocused()) {
            if (Rails.isOk(code)) return false;
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (down) {
                    root.requestFocus();
                    showControls();
                }
                return true;
            }
        }
        if (tracks.isFocused()) {
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (down) {
                    root.requestFocus();
                    showControls();
                }
                return true;
            }
            return false;
        }
        boolean forward = code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        boolean rewind = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MEDIA_REWIND;
        if (forward || rewind) {
            if (down) {
                long step = e.getRepeatCount() > 20 ? 60000 : e.getRepeatCount() > 5 ? 30000 : 10000;
                seek(forward ? step : -step);
                showControls();
            }
            return true;
        }
        if (Rails.isOk(code)) {
            if (down && e.getRepeatCount() == 0 && player != null) setPlay(!player.getPlayWhenReady());
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (down) {
                if (code == KeyEvent.KEYCODE_DPAD_UP) {
                    if (button != null && !button.isFocused()) {
                        button.requestFocus();
                    } else if (controls.getVisibility() == View.VISIBLE && tracks.getVisibility() == View.VISIBLE) {
                        tracks.requestFocus();
                    }
                }
                showControls();
            }
            return true;
        }
        return false;
    }

    @Override boolean back() {
        View button = floating();
        if (button != null) {
            if (button == next) nextCancelled = true;
            else skipCancelled = true;
            hide(button);
            return true;
        }
        if (!failed && controls.getVisibility() == View.VISIBLE) {
            root.requestFocus();
            controls.setVisibility(View.GONE);
            return true;
        }
        return false;
    }

    private void showTracks() {
        if (player == null) return;
        FrameLayout shade = new FrameLayout(act);
        LinearLayout panel = Dialogs.panel(act, shade, 700);
        android.widget.ScrollView scroll = new android.widget.ScrollView(act);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        View first = null;
        for (int type : new int[]{C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT}) {
            boolean audio = type == C.TRACK_TYPE_AUDIO;
            Dialogs.gap(list, Ui.text(act, audio ? "Audio" : "Subtítulos", 26, Ui.WHITE, Ui.BOLD), -1, -2, 16);
            int n = 0;
            boolean anySelected = false;
            for (final Tracks.Group group : player.getCurrentTracks().getGroups()) {
                if (group.getType() != type) continue;
                for (int i = 0; i < group.length; i++) {
                    if (!group.isTrackSupported(i)) continue;
                    anySelected |= group.isTrackSelected(i);
                    Format f = group.getTrackFormat(i);
                    String name = f.label != null ? f.label : f.language != null
                            ? new Locale(f.language).getDisplayLanguage(new Locale("es")) : "Pista " + (n + 1);
                    n++;
                    final int index = i;
                    View b = option(list, name, group.isTrackSelected(i), new Runnable() {
                        public void run() {
                            if (player == null) return;
                            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                                    .setTrackTypeDisabled(group.getType(), false)
                                    .setOverrideForType(new TrackSelectionOverride(group.getMediaTrackGroup(), index))
                                    .build());
                        }
                    });
                    if (first == null) first = b;
                }
            }
            if (!audio) {
                View off = option(list, "Desactivados", !anySelected, new Runnable() {
                    public void run() {
                        if (player == null) return;
                        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
                        subtitles.setCues(null);
                    }
                });
                if (first == null) first = off;
            }
        }
        Dialogs.gap(panel, scroll, -1, 640, 0);
        act.showOverlay(shade, new Runnable() {
            public void run() { act.hideOverlay(); }
        });
        if (first != null) first.requestFocus();
    }

    private View option(LinearLayout list, String name, boolean selected, final Runnable action) {
        Ui.Button b = new Ui.Button(act, name, selected ? R.drawable.ic_check : 0, 22, 26, Ui.BLUE);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                action.run();
                act.hideOverlay();
            }
        });
        Dialogs.gap(list, b, -1, 58, 10);
        return b;
    }

    /** Mantiene la proporción del video, con bandas negras si hace falta. */
    static final class VideoBox extends FrameLayout {
        private float ratio = 16f / 9f;

        VideoBox(Context c) { super(c); }

        void ratio(float r) {
            ratio = r;
            requestLayout();
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            int h = MeasureSpec.getSize(heightSpec);
            if (w > h * ratio) w = Math.round(h * ratio);
            else h = Math.round(w / ratio);
            super.onMeasure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }
    }
}
