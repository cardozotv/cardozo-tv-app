package com.cardozotv.app;

import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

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

    DetailScreen(final MainActivity act, HomeScreen home, Models.Title t) {
        super(act);
        this.home = home;
        this.title = t;

        ImageView image = new ImageView(act);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(Ui.box(0xff1c1c1c, 48, 0, 0));
        Ui.round(image, 48);
        Images.into(image, t.bannerImage(), Ui.u(640));
        Ui.place(root, image, 116, 116, 640, 360);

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
        buttons.addView(play, new LinearLayout.LayoutParams(Ui.u(250), Ui.u(65)));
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
        play.label.setText(r != null && (r.position > 0 || (title.series && Repo.latest(title.id) != null))
                ? "Continuar" : "Reproducir");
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
    }
}
