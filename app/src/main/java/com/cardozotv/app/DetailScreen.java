package com.cardozotv.app;

import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.ArrayList;
import java.util.List;

/** Pantalla 6: información de una película o serie. */
final class DetailScreen extends Screen {
    private final HomeScreen home;
    private final Models.Title title;
    private Ui.Button play, add, like, dislike;
    private Rails rails;
    private final List<Ui.Button> seasonButtons = new ArrayList<>();
    private int season;
    private Trailer trailer;
    private FrameLayout trailerBox;
    private View trailerBorder;
    /** Dónde va el tráiler, para seguirlo al pasar a pantalla completa y al volver. */
    long trailerPosition;
    boolean trailerDone;
    private boolean resumeTrailer;

    DetailScreen(final MainActivity act, HomeScreen home, Models.Title t) {
        super(act);
        this.home = home;
        this.title = t;

        if (t.background.length() > 0) {
            ImageView background = new ImageView(act);
            background.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Images.into(background, t.background, Ui.u(1920));
            root.addView(background, new FrameLayout.LayoutParams(-1, -1));
            // Oscurece el fondo para que el texto y las tarjetas se lean bien.
            View shade = new View(act);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x99000000, 0xb3000000, 0xf2000000}));
            root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        }

        buildPicture();

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        Ui.place(root, info, 960, 108, 860, -2);

        TextView name = Ui.text(act, t.title, 52, Ui.WHITE, Ui.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(name);

        LinearLayout meta = row(info, 24);
        if (t.year > 0) meta(meta, String.valueOf(t.year));
        if (t.series) {
            int n = t.seasons.size();
            meta(meta, n + (n == 1 ? " Temporada" : " Temporadas"));
        } else if (t.minutes > 0) {
            meta(meta, (t.minutes >= 60 ? t.minutes / 60 + "h " : "") + t.minutes % 60 + "min");
        }
        if (t.age.length() > 0) {
            dot(meta);
            TextView badge = Ui.text(act, t.age, 14, Ui.WHITE, Ui.MEDIUM);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.box(Ui.BLUE, 8, 0, 0));
            meta.addView(badge, new LinearLayout.LayoutParams(Ui.u(42), Ui.u(26)));
        }

        LinearLayout genres = row(info, 30);
        genres.addView(Ui.text(act, "Géneros: ", 20, Ui.WHITE, Ui.BOLD));
        int shown = 0;
        for (final Models.Genre g : Repo.genres) {
            if (!t.genres.contains(g.id) || shown == 5) continue;
            if (shown++ > 0) genres.addView(Ui.text(act, ", ", 20, Ui.SOFT, Ui.REGULAR));
            final TextView link = Ui.text(act, g.name, 20, Ui.SOFT, Ui.REGULAR);
            link.setPaintFlags(link.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            link.setFocusable(true);
            link.setClickable(true);
            link.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean focused) {
                    link.setTextColor(focused ? Ui.ORANGE : Ui.SOFT);
                }
            });
            link.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    HomeScreen target = DetailScreen.this.home;
                    while (act.top() != target) act.pop();
                    target.searchGenre(g.id);
                }
            });
            genres.addView(link);
        }

        android.text.SpannableString s = new android.text.SpannableString("Sinopsis: " + t.synopsis);
        s.setSpan(new android.text.style.ForegroundColorSpan(Ui.WHITE), 0, 9, 0);
        s.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, 9, 0);
        TextView synopsis = Ui.text(act, "", 20, Ui.SOFT, Ui.REGULAR);
        synopsis.setText(s);
        synopsis.setMaxLines(4);
        synopsis.setEllipsize(android.text.TextUtils.TruncateAt.END);
        synopsis.setLineSpacing(0, 1.1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.u(852), -2);
        lp.topMargin = Ui.u(30);
        info.addView(synopsis, lp);

        LinearLayout buttons = row(info, 32);
        play = new Ui.Button(act, "Reproducir", R.drawable.ic_play, 20, 28, Ui.BLUE);
        add = new Ui.Button(act, "", R.drawable.ic_plus, 20, 30, Ui.BLUE);
        like = new Ui.Button(act, "", R.drawable.ic_thumbs_up, 20, 30, Ui.BLUE);
        dislike = new Ui.Button(act, "", R.drawable.ic_thumbs_down, 20, 30, Ui.BLUE);
        buttons.addView(play, new LinearLayout.LayoutParams(Ui.u(310), Ui.u(65)));
        for (Ui.Button b : new Ui.Button[]{add, like, dislike}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.u(65), Ui.u(65));
            p.leftMargin = Ui.u(20);
            buttons.addView(b, p);
        }
        play.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Repo.Resume r = Repo.resume(title);
                if (r != null) act.push(new PlayerScreen(act, title, r.episode));
            }
        });
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Repo.toggleMyList(title.id);
                paint();
            }
        });
        like.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Repo.rate(title.id, 1);
                paint();
            }
        });
        dislike.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Repo.rate(title.id, -1);
                paint();
            }
        });

        if (t.series) buildSeries();
        else buildRelated();

        if (t.trailer.length() > 0) {
            // Izquierda desde "Reproducir" lleva al tráiler; derecha vuelve.
            play.setId(View.generateViewId());
            play.setNextFocusLeftId(trailerBox.getId());
            trailerBox.setNextFocusRightId(play.getId());
            trailerBox.setNextFocusUpId(trailerBox.getId());
            trailerBox.setNextFocusLeftId(trailerBox.getId());
        }
    }

    /** La imagen del contenido y, si tiene, el tráiler reproduciéndose en su lugar. */
    private void buildPicture() {
        trailerBox = new FrameLayout(act);
        trailerBox.setBackground(Ui.box(Ui.BLACK, 48, 0, 0));
        Ui.round(trailerBox, 48);
        Ui.place(root, trailerBox, 116, 116, 640, 360);

        final ImageView image = new ImageView(act);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundColor(0xff1c1c1c);
        Images.into(image, title.bannerImage(), Ui.u(640));

        if (title.trailer.length() == 0) {
            trailerBox.addView(image, new FrameLayout.LayoutParams(-1, -1));
            return;
        }
        PlayerScreen.VideoBox video = new PlayerScreen.VideoBox(act);
        TextureView texture = new TextureView(act);
        video.addView(texture, new FrameLayout.LayoutParams(-1, -1));
        trailerBox.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        trailerBox.addView(image, new FrameLayout.LayoutParams(-1, -1));
        trailer = new Trailer(act, texture, video, image);

        trailerBorder = Ui.place(root, new View(act), 116, 116, 640, 360);
        trailerBox.setId(View.generateViewId());
        trailerBox.setFocusable(true);
        trailerBox.setClickable(true);
        trailerBox.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) {
                trailerBorder.setBackground(focused ? Ui.box(0, 48, Ui.ORANGE, 6) : null);
            }
        });
        trailerBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                trailer.release();
                trailerPosition = trailerDone ? 0 : trailerPosition;
                trailerDone = false;
                resumeTrailer = true;
                act.push(new TrailerScreen(act, DetailScreen.this, title));
            }
        });
    }

    private final Runnable startTrailer = new Runnable() {
        public void run() {
            if (alive && act.top() == DetailScreen.this && !trailerDone) trailer.start();
        }
    };

    /** Guarda dónde iba y apaga el tráiler. */
    private void stopTrailer() {
        if (trailer == null) return;
        Bg.main.removeCallbacks(startTrailer);
        trailer.release();
    }

    /** Reproductor chico del tráiler. Si falla, queda la imagen. */
    private final class Trailer {
        private final TextureView texture;
        private final PlayerScreen.VideoBox video;
        private final View image;
        private ExoPlayer player;

        Trailer(MainActivity act, TextureView texture, PlayerScreen.VideoBox video, View image) {
            this.texture = texture;
            this.video = video;
            this.image = image;
        }

        void start() {
            release();
            final ExoPlayer p = TrailerScreen.newPlayer(act);
            player = p;
            p.setVideoTextureView(texture);
            p.addListener(new Player.Listener() {
                @Override public void onRenderedFirstFrame() {
                    if (player == p) image.setVisibility(View.INVISIBLE);
                }

                @Override public void onVideoSizeChanged(VideoSize size) {
                    if (player == p && size.height > 0) {
                        video.ratio(size.width * size.pixelWidthHeightRatio / size.height);
                    }
                }

                @Override public void onPlaybackStateChanged(int state) {
                    if (player != p || state != Player.STATE_ENDED) return;
                    trailerDone = true;
                    release();
                    act.restartIdle();
                }

                @Override public void onPlayerError(PlaybackException error) {
                    if (player == p) release();
                }
            });
            p.setMediaItem(MediaItem.fromUri(title.trailer));
            p.seekTo(trailerPosition);
            p.setPlayWhenReady(true);
            p.prepare();
        }

        boolean playing() { return player != null; }

        void release() {
            image.setVisibility(View.VISIBLE);
            if (player == null) return;
            ExoPlayer old = player;
            player = null;
            trailerPosition = trailerDone ? 0 : Math.max(0, old.getCurrentPosition());
            old.release();
        }
    }

    @Override boolean playing() { return trailer != null && trailer.playing(); }

    @Override void covered() {
        stopTrailer();
    }

    @Override void stop() {
        // Si salen de la app con el tráiler andando, al volver sigue.
        resumeTrailer = playing();
        stopTrailer();
    }

    @Override void start() {
        if (resumeTrailer && alive) Bg.main.post(startTrailer);
    }

    @Override void destroy() {
        stopTrailer();
        super.destroy();
    }

    private LinearLayout row(LinearLayout parent, float top) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = Ui.u(top);
        parent.addView(r, p);
        return r;
    }

    private void meta(LinearLayout row, String text) {
        if (row.getChildCount() > 0) dot(row);
        row.addView(Ui.text(act, text, 20, Ui.WHITE, Ui.REGULAR));
    }

    private void dot(LinearLayout row) {
        if (row.getChildCount() == 0) return;
        View d = new View(act);
        d.setBackground(Ui.box(Ui.ORANGE, 10, 0, 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.u(10), Ui.u(10));
        p.leftMargin = p.rightMargin = Ui.u(22);
        row.addView(d, p);
    }

    private Rails createRails(float top) {
        Rails r = new Rails(act, top, top, new Rails.Listener() {
            public void click(Rails.Row row, Card.Item item) {
                if (item.episode != null) act.push(new PlayerScreen(act, title, item.episode));
                else act.push(new DetailScreen(act, home, item.title));
            }

            public void longClick(Rails.Row row, Card.Item item) { click(row, item); }

            public void exitUp() {
                if (seasonButtons.isEmpty()) play.requestFocus();
                else seasonButtons.get(season).requestFocus();
            }

            public void focusChanged(boolean focused) { }
        });
        root.addView(r, new FrameLayout.LayoutParams(-1, -1));
        return r;
    }

    private void buildRelated() {
        List<Card.Item> related = new ArrayList<>();
        for (Models.Title other : Repo.titles) {
            if (other == title || other.id.equals(title.id)) continue;
            for (Long g : title.genres) {
                if (other.genres.contains(g)) {
                    related.add(new Card.Item(other, null, other.cardImage(), other.title, -1));
                    break;
                }
            }
            if (related.size() == 30) break;
        }
        rails = createRails(786);
        List<Rails.Row> rows = new ArrayList<>();
        if (!related.isEmpty()) rows.add(new Rails.Row("Películas y series", related));
        rails.setRows(rows);
        if (!related.isEmpty()) down(rails.getId());
    }

    private void down(int id) {
        for (Ui.Button b : new Ui.Button[]{play, add, like, dislike}) b.setNextFocusDownId(id);
        if (trailerBox != null) trailerBox.setNextFocusDownId(id);
    }

    private void buildSeries() {
        if (title.seasons.isEmpty()) return;
        Ui.place(root, Ui.text(act, "Temporadas", 24, Ui.WHITE, Ui.SEMIBOLD), 108, 656, -2, -2);
        HorizontalScrollView scroll = new HorizontalScrollView(act);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFocusable(false);
        LinearLayout list = new LinearLayout(act);
        for (int i = 0; i < title.seasons.size(); i++) {
            final int index = i;
            int n = title.seasons.get(i).number;
            Ui.Button b = new Ui.Button(act, (n < 10 ? "0" : "") + n, 0, 21, 0, Ui.BLUE);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showSeason(index); }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.u(130), Ui.u(55));
            p.rightMargin = Ui.u(28);
            list.addView(b, p);
            seasonButtons.add(b);
        }
        scroll.addView(list);
        Ui.place(root, scroll, 108, 702, 1704, 55);
        rails = createRails(788);
        for (Ui.Button b : seasonButtons) {
            b.setNextFocusDownId(rails.getId());
            b.setNextFocusUpId(play.getId());
        }
        Repo.Resume r = Repo.resume(title);
        int start = 0;
        for (int i = 0; i < title.seasons.size(); i++) {
            if (r != null && r.episode != null && title.seasons.get(i).number == r.episode.seasonNumber) start = i;
        }
        showSeason(start);
        down(seasonButtons.get(start).getId());
    }

    private void showSeason(int index) {
        season = index;
        for (int i = 0; i < seasonButtons.size(); i++) {
            Ui.Button b = seasonButtons.get(i);
            b.setForeground(i == index ? Ui.box(0, 100, Ui.ORANGE, 4) : null);
        }
        down(seasonButtons.get(index).getId());
        episodes();
    }

    private void episodes() {
        List<Card.Item> items = new ArrayList<>();
        for (Models.Episode e : title.seasons.get(season).episodes) {
            Models.Progress p = Repo.progressOf(title.id, e.id);
            float fraction = p == null ? -1 : p.completed ? 1 : p.fraction();
            String image = e.thumb.length() > 0 ? e.thumb : title.cardImage();
            items.add(new Card.Item(title, e, image, e.label(), fraction));
        }
        List<Rails.Row> rows = new ArrayList<>();
        rows.add(new Rails.Row("Episodios", items));
        rails.setRows(rows);
    }

    private void paint() {
        Repo.Resume r = Repo.resume(title);
        play.label.setText(Repo.inProgress(title) ? "Continuar viendo" : "Reproducir");
        play.setVisibility(r == null ? View.GONE : View.VISIBLE);
        add.setIcon(Repo.myList.contains(title.id) ? R.drawable.ic_check : R.drawable.ic_plus);
        like.setIcon(Repo.liked.contains(title.id) ? R.drawable.ic_thumbs_up_fill : R.drawable.ic_thumbs_up);
        dislike.setIcon(Repo.disliked.contains(title.id) ? R.drawable.ic_thumbs_down_fill : R.drawable.ic_thumbs_down);
    }

    @Override void show(boolean returning) {
        paint();
        if (returning && !seasonButtons.isEmpty()) episodes();
        if (!returning || root.findFocus() == null) {
            if (!play.requestFocus()) add.requestFocus();
        }
        // Arranca solo al entrar; al volver, solo si venía de verlo en pantalla completa.
        if (trailer != null && (!returning || resumeTrailer)) {
            resumeTrailer = false;
            Bg.main.postDelayed(startTrailer, 500);
        }
    }
}
