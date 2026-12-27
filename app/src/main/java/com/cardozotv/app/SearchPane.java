package com.cardozotv.app;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Sección Buscador del Home. */
final class SearchPane extends FrameLayout {
    private final HomeScreen home;
    private final StringBuilder query = new StringBuilder();
    private long genre;
    private final TextView field, empty;
    private final Grid grid;
    private final List<Models.Title> results = new ArrayList<>();
    private final View firstKey;
    private final List<View> genreViews = new ArrayList<>();
    private View lastLeft;

    SearchPane(final HomeScreen home, long startGenre) {
        super(home.act);
        this.home = home;
        this.genre = startGenre;
        final MainActivity act = home.act;

        final Grid g = new Grid(act, 4, 178, new Grid.Listener() {
            public void click(int index) { home.openDetail(results.get(index)); }
            public void exitUp() { home.focusTab(); }
            public void exitLeft() { if (lastLeft != null) lastLeft.requestFocus(); }
        });
        grid = g;

        Ui.Button space = key("", R.drawable.ic_space, 108, 18, 204, 64);
        Ui.Button erase = key("", R.drawable.ic_delete, 318, 18, 204, 64);
        space.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { type(' '); }
        });
        erase.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (query.length() > 0) query.setLength(query.length() - 1);
                update();
            }
        });
        space.setNextFocusUpId(home.tabId());
        erase.setNextFocusUpId(home.tabId());
        erase.setNextFocusRightId(grid.getId());
        String letters = "abcdefghijklmnopqrstuvwxyz1234567890";
        View first = null;
        for (int i = 0; i < letters.length(); i++) {
            final char c = letters.charAt(i);
            Ui.Button b = key(String.valueOf(c), 0, 108 + (i % 6) * 70, 88 + (i / 6) * 70, 64, 64);
            b.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { type(c); }
            });
            if (i % 6 == 5) b.setNextFocusRightId(grid.getId());
            if (first == null) first = b;
        }
        firstKey = first;

        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        for (final Models.Genre item : Repo.genres) {
            final TextView t = Ui.text(act, item.name, 20, Ui.WHITE, Ui.REGULAR);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.u(25), 0, 0, 0);
            t.setFocusable(true);
            t.setClickable(true);
            t.setId(View.generateViewId());
            t.setNextFocusRightId(grid.getId());
            t.setTag(item.id);
            t.setOnFocusChangeListener(new OnFocusChangeListener() {
                public void onFocusChange(View v, boolean focused) {
                    if (focused) lastLeft = v;
                    paintGenres();
                }
            });
            t.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    genre = genre == item.id ? 0 : item.id;
                    paintGenres();
                    update();
                }
            });
            genreViews.add(t);
            list.addView(t, new LinearLayout.LayoutParams(Ui.u(414), Ui.u(55)));
        }
        scroll.addView(list);
        Ui.place(this, scroll, 108, 525, 414, 370);

        View bar = new View(act);
        bar.setBackground(Ui.box(Ui.BLUE, 100, 0, 0));
        Ui.place(this, bar, 688, 18, 1124, 64);
        Ui.place(this, Ui.iconView(act, R.drawable.ic_search, Ui.WHITE), 706, 35, 30, 30);
        field = Ui.text(act, "", 20, Ui.WHITE, Ui.REGULAR);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setSingleLine(true);
        Ui.place(this, field, 752, 18, 1040, 64);
        Ui.place(this, grid, 668, 105, 1180, 812);
        empty = Ui.text(act, "No encontramos nada con esa búsqueda", 24, Ui.SOFT, Ui.REGULAR);
        empty.setGravity(Gravity.CENTER);
        Ui.place(this, empty, 688, 200, 1124, -2);
        paintGenres();
        update();
    }

    private Ui.Button key(String text, int icon, float x, float y, float w, float h) {
        Ui.Button b = new Ui.Button(home.act, text, icon, 26, 36, Ui.BLUE);
        b.setOnFocusChangeListener(new OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) { if (focused) lastLeft = v; }
        });
        return Ui.place(this, b, x, y, w, h);
    }

    void focusFirst() { firstKey.requestFocus(); }

    /** "Atrás" borra la búsqueda y el filtro. */
    boolean clear() {
        if (query.length() == 0 && genre == 0) return false;
        query.setLength(0);
        genre = 0;
        paintGenres();
        update();
        firstKey.requestFocus();
        return true;
    }

    private void paintGenres() {
        for (View v : genreViews) {
            boolean selected = (Long) v.getTag() == genre;
            boolean focused = v.isFocused();
            v.setBackground(focused ? Ui.box(Ui.ORANGE, 100, 0, 0)
                    : selected ? Ui.box(Ui.BLUE, 100, 0, 0) : null);
            ((TextView) v).setTextColor(focused ? Ui.BLACK : Ui.WHITE);
        }
    }

    private void type(char c) {
        if (query.length() >= 40) return;
        query.append(c);
        update();
    }

    /** Sin mayúsculas ni tildes; la "n" también encuentra la "ñ". */
    private static String simple(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private void update() {
        field.setText(query.length() == 0 ? "Buscar..." : query.toString());
        field.setTextColor(query.length() == 0 ? Ui.GRAY : Ui.WHITE);
        String q = simple(query.toString().trim());
        results.clear();
        List<Card.Item> out = new ArrayList<>();
        for (Models.Title t : Repo.titles) {
            if (genre != 0 && !t.genres.contains(genre)) continue;
            if (q.length() > 0 && !simple(t.title).contains(q)) continue;
            results.add(t);
            out.add(Card.Item.of(t));
        }
        grid.set(out);
        empty.setVisibility(out.isEmpty() ? VISIBLE : GONE);
    }
}
