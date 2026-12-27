package com.cardozotv.app;

import android.content.Context;
import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/** Cuadrícula de tarjetas: resultados del buscador y canales en vivo. */
final class Grid extends FrameLayout {
    interface Listener {
        void click(int index);
        void exitUp();
        void exitLeft();
    }

    private final Listener listener;
    private final int cols;
    private final float step;
    private List<Card.Item> items = new ArrayList<>();
    private int index;
    private boolean pressed;
    private int shownRow;

    /** cols: tarjetas por fila. step: distancia entre filas. */
    Grid(Context c, int cols, float step, Listener listener) {
        super(c);
        this.cols = cols;
        this.step = step;
        this.listener = listener;
        setClipChildren(false);
        setId(View.generateViewId());
        setFocusable(true);
    }

    boolean isEmpty() { return items.isEmpty(); }

    /** true si no está en la primera fila. */
    boolean scrolled() { return index >= cols; }

    void top() {
        index = 0;
        render();
    }

    void set(List<Card.Item> list) {
        items = list;
        index = 0;
        shownRow = 0;
        setFocusable(!items.isEmpty());
        render();
    }

    private void render() {
        removeAllViews();
        int firstRow = Math.max(0, index / cols - 2);
        for (int i = firstRow * cols; i < items.size() && i < (firstRow + 6) * cols; i++) {
            Card card = new Card(getContext(), items.get(i));
            boolean on = isFocused() && i == index;
            card.focus(on);
            float x = 20 + (i % cols) * 289.5f, y = 12 + (i / cols - firstRow) * step;
            Ui.place(this, card, x, y, Card.W, Card.H);
            card.setPivotX(Ui.u(Card.W / 2f));
            card.setPivotY(Ui.u(Card.H / 2f));
            // Si se desplazó una fila, las tarjetas llegan desde donde estaban.
            float shift = Ui.u((firstRow - shownRow) * step);
            card.setTranslationY(shift);
            if (on) card.bringToFront();
            if (on || shift != 0) Anim.to(card, 0, 0, on ? 1.07f : 1, 1, 220, null);
        }
        shownRow = firstRow;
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
            if (index % cols == 0) {
                listener.exitLeft();
                return true;
            }
            index--;
        } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (index % cols < cols - 1 && index < items.size() - 1) index++;
        } else if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (index / cols < (items.size() - 1) / cols) index = Math.min(items.size() - 1, index + cols);
        } else if (code == KeyEvent.KEYCODE_DPAD_UP) {
            if (index < cols) {
                listener.exitUp();
                return true;
            }
            index -= cols;
        } else {
            return super.onKeyDown(code, e);
        }
        render();
        return true;
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (!Rails.isOk(code)) return super.onKeyUp(code, e);
        if (pressed && !items.isEmpty()) listener.click(index);
        pressed = false;
        return true;
    }
}
