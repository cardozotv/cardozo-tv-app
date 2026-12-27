package com.cardozotv.app;

import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Pantalla 5: Buscador, Inicio, Películas, Series y Mi CARDOZO TV. */
final class HomeScreen extends Screen {
    private static final int SEARCH = 0, HOME = 1, MOVIES = 2, SERIES = 3, MINE = 4;
    private final Ui.Button[] tabs = new Ui.Button[5];
    private final FrameLayout content;
    private int tab = HOME;
    private SearchPane search;
    private Hero hero;
    private Rails rails;
    private TextView empty;

    private final Runnable switchTab = new Runnable() {
        public void run() {
            for (int i = 0; i < tabs.length; i++) {
                if (tabs[i].isFocused() && i != tab) select(i, 0);
            }
        }
    };

    HomeScreen(final MainActivity act) {
        super(act);
        content = new FrameLayout(act);
        content.setClipChildren(true);
        Ui.place(root, content, 0, 170, 1920, 910);

        final FrameLayout who = new FrameLayout(act);
        who.setFocusable(true);
        who.setClickable(true);
        who.setId(View.generateViewId());
        ImageView avatar = new ImageView(act);
        Ui.round(avatar, 25);
        Images.into(avatar, Repo.avatarUrl(Repo.current.avatar), Ui.u(50));
        Ui.place(who, avatar, 10, 6, 50, 50);
        TextView hello = Ui.text(act, "¡Hola!\n" + Repo.current.name, 17, Ui.WHITE, Ui.REGULAR);
        Ui.place(who, hello, 70, 9, 190, -2);
        who.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) {
                v.setBackground(focused ? Ui.box(0, 100, Ui.ORANGE, 4) : null);
            }
        });
        who.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { act.pop(); }
        });
        Ui.place(root, who, 103, 76, 270, 62);

        View bar = new View(act);
        bar.setBackground(Ui.box(Ui.BLUE, 100, 0, 0));
        Ui.place(root, bar, 588, 78, 744, 60);
        String[] names = {"Buscador", "Inicio", "Películas", "Series", "Mi CARDOZO TV"};
        int[] icons = {R.drawable.ic_search, R.drawable.ic_house, R.drawable.ic_film,
                R.drawable.ic_clapperboard, R.drawable.ic_star};
        float[][] pos = {{593, 151}, {744, 117}, {861, 145}, {1006, 122}, {1128, 199}};
        for (int i = 0; i < 5; i++) {
            final int index = i;
            tabs[i] = new Ui.Button(act, names[i], icons[i], 17, 20, Ui.BLUE);
            Ui.place(root, tabs[i], pos[i][0], 83, pos[i][1], 50);
            tabs[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (tab != index) select(index, 0);
                    focusContent();
                }
            });
            tabs[i].setOnKeyListener(new View.OnKeyListener() {
                public boolean onKey(View v, int code, KeyEvent e) {
                    if (code != KeyEvent.KEYCODE_DPAD_DOWN) return false;
                    if (e.getAction() == KeyEvent.ACTION_DOWN) {
                        Bg.main.removeCallbacks(switchTab);
                        if (tab != index) select(index, 0);
                        focusContent();
                    }
                    return true;
                }
            });
        }
        for (int i = 0; i < 5; i++) {
            tabs[i].setNextFocusLeftId(i == 0 ? who.getId() : tabs[i - 1].getId());
            tabs[i].setNextFocusRightId(tabs[Math.min(4, i + 1)].getId());
            tabs[i].setNextFocusUpId(tabs[i].getId());
        }
        who.setNextFocusRightId(tabs[0].getId());

        ImageView logo = new ImageView(act);
        logo.setImageResource(R.drawable.logo);
        Ui.place(root, logo, 1576, 90, 236, 34);

        select(HOME, 0);
    }

    int tabId() { return tabs[tab].getId(); }

    void focusTab() { tabs[tab].requestFocus(); }

    /** Cambia de sección al pasar el foco por el menú. */
    @Override boolean key(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_UP) {
            Bg.main.removeCallbacks(switchTab);
            Bg.main.postDelayed(switchTab, 200);
        }
        return false;
    }

    private void select(int which, long genre) {
        if (content.getChildCount() > 0) Anim.in(content, Ui.u(which > tab ? 90 : -90), 0, 1, 300);
        tab = which;
        for (int i = 0; i < 5; i++) tabs[i].setActive(i == tab);
        content.removeAllViews();
        search = null;
        hero = null;
        rails = null;
        empty = null;
        if (tab == SEARCH) {
            search = new SearchPane(this, genre);
            content.addView(search, new FrameLayout.LayoutParams(-1, -1));
            return;
        }
        if (tab == HOME && !Repo.titles.isEmpty()) {
            hero = new Hero(this);
            content.addView(hero, new FrameLayout.LayoutParams(-1, Ui.u(810)));
        }
        rails = new Rails(act, hero != null ? 818 : 18, 18, new Rails.Listener() {
            public void click(Rails.Row row, Card.Item item) {
                if ("Continuar viendo".equals(row.title)) act.push(new PlayerScreen(act, item.title, item.episode));
                else openDetail(item.title);
            }

            public void longClick(Rails.Row row, final Card.Item item) {
                if (!"Continuar viendo".equals(row.title)) {
                    openDetail(item.title);
                    return;
                }
                Dialogs.confirm(act, "¿Quitar " + item.title.title + " de Continuar viendo?", "Cancelar",
                        "Quitar", new Runnable() {
                            public void run() {
                                Repo.hideFromContinue(item.title.id);
                                refreshRows();
                                if (root.findFocus() == null) focusContent();
                            }
                        });
            }

            public void exitUp() {
                if (hero != null) hero.play.requestFocus();
                else focusTab();
            }

            public void focusChanged(boolean focused) {
                if (hero != null) {
                    Anim.to(hero, 0, focused ? -Ui.u(800) : 0, 1, 1, 260, null);
                }
            }
        });
        content.addView(rails, new FrameLayout.LayoutParams(-1, -1));
        empty = Ui.text(act, tab == MINE ? "Todavía no guardaste nada" : "Todavía no hay contenido",
                28, Ui.SOFT, Ui.REGULAR);
        empty.setGravity(android.view.Gravity.CENTER);
        Ui.place(content, empty, 0, 300, 1920, -2);
        refreshRows();
        if (hero != null) {
            hero.play.setNextFocusDownId(rails.getId());
            hero.add.setNextFocusDownId(rails.getId());
        }
    }

    private static List<Card.Item> items(List<Models.Title> titles) {
        List<Card.Item> out = new ArrayList<>();
        for (Models.Title t : titles) out.add(Card.Item.of(t));
        return out;
    }

    private static void add(List<Rails.Row> rows, String name, List<Card.Item> items) {
        if (!items.isEmpty()) rows.add(new Rails.Row(name, items));
    }

    private static List<Card.Item> continueItems() {
        List<Card.Item> out = new ArrayList<>();
        for (Repo.Resume r : Repo.continueWatching()) {
            out.add(new Card.Item(r.title, r.episode, r.title.cardImage(), null, r.fraction));
        }
        return out;
    }

    private static void addGenres(List<Rails.Row> rows, Boolean series) {
        for (Models.Genre g : Repo.genres) {
            List<Models.Title> list = new ArrayList<>();
            for (Models.Title t : Repo.titles) {
                if (t.genres.contains(g.id) && (series == null || t.series == series)) list.add(t);
            }
            add(rows, g.name, items(list));
        }
    }

    void refreshRows() {
        if (rails == null) return;
        List<Rails.Row> rows = new ArrayList<>();
        if (tab == HOME) {
            add(rows, "Continuar viendo", continueItems());
            List<Models.Title> releases = new ArrayList<>();
            for (Models.Title t : Repo.titles) if (t.release) releases.add(t);
            add(rows, "Estrenos", items(releases));
            add(rows, "Mi lista", items(Repo.byIds(Repo.myList)));
            addGenres(rows, null);
        } else if (tab == MOVIES) {
            addGenres(rows, false);
        } else if (tab == SERIES) {
            addGenres(rows, true);
        } else {
            add(rows, "Continuar viendo", continueItems());
            add(rows, "Mi lista", items(Repo.byIds(Repo.myList)));
            add(rows, "Me gusta", items(Repo.byIds(Repo.liked)));
            add(rows, "No me gusta", items(Repo.byIds(Repo.disliked)));
            add(rows, "Ya visto", items(Repo.watched()));
        }
        rails.setRows(rows);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void focusContent() {
        if (search != null) search.focusFirst();
        else if (hero != null) hero.play.requestFocus();
        else if (rails != null && !rails.isEmpty()) rails.requestFocus();
        else focusTab();
    }

    void openDetail(Models.Title t) { act.push(new DetailScreen(act, this, t)); }

    void play(Models.Title t) {
        Repo.Resume r = Repo.resume(t);
        if (r != null) act.push(new PlayerScreen(act, t, r.episode));
    }

    /** Desde la ficha: abre el Buscador filtrado por género. */
    void searchGenre(long genre) {
        select(SEARCH, genre);
        savedFocus = null;
        search.focusFirst();
    }

    @Override void show(boolean returning) {
        if (!returning) {
            focusContent();
            return;
        }
        if (search != null) return;
        if (hero != null) hero.paintAdd();
        refreshRows();
        if (root.findFocus() == null) focusContent();
    }

    @Override boolean back() {
        boolean onTab = false;
        for (Ui.Button b : tabs) onTab |= b.isFocused();
        if (search != null && search.clear()) return true;
        if (rails != null && rails.isFocused() && rails.scrolled()) {
            rails.top();
            return true;
        }
        if (!onTab && tab != HOME && search == null) {
            focusTab();
            return true;
        }
        if (tab != HOME) {
            select(HOME, 0);
            focusContent();
            return true;
        }
        if (hero != null && !hero.play.isFocused()) {
            hero.play.requestFocus();
            return true;
        }
        act.confirmExit();
        return true;
    }
}
