package com.cardozotv.app;

import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Pantalla 9: todas las películas y series de una plataforma. */
final class PlatformScreen extends Screen {
    private final Grid grid;

    PlatformScreen(final MainActivity act, final HomeScreen home, Models.Platform platform) {
        super(act);
        final List<Models.Title> titles = Repo.ofPlatform(platform.id);
        TextView heading = Ui.text(act, "Películas y series de " + platform.name, 34, Ui.WHITE, Ui.SEMIBOLD);
        heading.setGravity(Gravity.CENTER);
        heading.setSingleLine(true);
        Ui.place(root, heading, 108, 66, 1704, -2);

        grid = new Grid(act, 6, 178, new Grid.Listener() {
            public void click(int index) { act.push(new DetailScreen(act, home, titles.get(index))); }
            public void exitUp() { }
            public void exitLeft() { }
        });
        Ui.place(root, grid, 88, 149, 1764, 931);
        List<Card.Item> items = new ArrayList<>();
        for (Models.Title t : titles) items.add(Card.Item.of(t));
        grid.set(items);

        TextView empty = Ui.text(act, "Todavía no hay contenido", 28, Ui.SOFT, Ui.REGULAR);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        Ui.place(root, empty, 0, 500, 1920, -2);
        root.setFocusable(items.isEmpty());
    }

    @Override void show(boolean returning) {
        if (!returning) {
            if (grid.isEmpty()) root.requestFocus();
            else grid.requestFocus();
        }
    }

    @Override boolean back() {
        if (grid.scrolled()) {
            grid.top();
            return true;
        }
        return false;
    }
}
