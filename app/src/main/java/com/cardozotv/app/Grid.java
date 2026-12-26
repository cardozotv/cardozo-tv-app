package com.cardozotv.app;

import android.content.Context;
import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/** Resultados del buscador, en 4 columnas. */
final class Grid extends FrameLayout {
    interface Listener {
        void click(Models.Title t);
        void exitUp();
        void exitLeft();
    }

    private static final int COLS = 4;
    private final Listener listener;
    private List<Models.Title> items = new ArrayList<>();
    private int index;
    private boolean pressed;

    Grid(Context c, Listener listener) {
        super(c);
        this.listener = listener;
        setId(View.generateViewId());
        setFocusable(true);
    }

    void set(List<Models.Title> titles) {
        items = titles;
        index = 0;
        setFocusable(!items.isEmpty());
        render();
    }

    private void render() {
        removeAllViews();
        int firstRow = Math.max(0, index / COLS - 2);
        for (int i = firstRow * COLS; i < items.size() && i < (firstRow + 6) * COLS; i++) {
            Card card = new Card(getContext(), Card.Item.of(items.get(i)));
            card.focus(isFocused() && i == index);
            Ui.place(this, card, (i % COLS) * 289.5f, (i / COLS - firstRow) * 178, Card.W, Card.H);
        }
    }

    @Override protected void onFocusChanged(boolean focused, int direction, Rect rect) {
        super.onFocusChanged(focused, direction, rect);
        pressed = false;
        render();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (items.isEmpty()) return super.onKeyDown(code, e);
        if (Rails.isOk(code)) {
            if (e.getRepeatCount() == 0) pressed = true;
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (index % COLS == 0) {
                listener.exitLeft();
                return true;
            }
            index--;
        } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (index % COLS < COLS - 1 && index < items.size() - 1) index++;
        } else if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (index / COLS < (items.size() - 1) / COLS) index = Math.min(items.size() - 1, index + COLS);
        } else if (code == KeyEvent.KEYCODE_DPAD_UP) {
            if (index < COLS) {
                listener.exitUp();
                return true;
            }
            index -= COLS;
        } else {
            return super.onKeyDown(code, e);
        }
        render();
        return true;
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (!Rails.isOk(code)) return super.onKeyUp(code, e);
        if (pressed && !items.isEmpty()) listener.click(items.get(index));
        pressed = false;
        return true;
    }
}
