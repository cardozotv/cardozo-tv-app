package com.cardozotv.app;

import android.content.Context;
import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Filas horizontales. Solo crea las tarjetas visibles, para que vaya fluido con catálogos grandes. */
final class Rails extends FrameLayout {
    static final class Row {
        final String title;
        final List<Card.Item> items;
        int col;

        Row(String title, List<Card.Item> items) {
            this.title = title;
            this.items = items;
        }
    }

    interface Listener {
        void click(Row row, Card.Item item);
        void longClick(Row row, Card.Item item);
        void exitUp();
        void focusChanged(boolean focused);
    }

    private static final int STEP = 290, ROW = 228, LEFT = 108;
    private final Listener listener;
    private final float restTop, focusTop;
    private List<Row> rows = new ArrayList<>();
    private int selected;
    private boolean pressed, longDone;
    private final Map<String, View> views = new HashMap<>();

    /** restTop: altura de la primera fila sin foco. focusTop: altura de la fila elegida con foco. */
    Rails(Context c, float restTop, float focusTop, Listener listener) {
        super(c);
        this.restTop = restTop;
        this.focusTop = focusTop;
        this.listener = listener;
        setId(View.generateViewId());
        setDefaultFocusHighlight();
    }

    private void setDefaultFocusHighlight() {
        setFocusable(true);
        setWillNotDraw(true);
    }

    boolean isEmpty() { return rows.isEmpty(); }

    /** Actualiza las filas conservando dónde estaba cada una. */
    void setRows(List<Row> newRows) {
        String current = rows.isEmpty() ? null : rows.get(selected).title;
        Map<String, Integer> cols = new HashMap<>();
        for (Row r : rows) cols.put(r.title, r.col);
        rows = newRows;
        selected = Math.min(selected, Math.max(0, rows.size() - 1));
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            Integer col = cols.get(r.title);
            if (col != null) r.col = Math.min(col, r.items.size() - 1);
            if (r.title.equals(current)) selected = i;
        }
        removeAllViews();
        views.clear();
        setFocusable(!rows.isEmpty());
        render(false);
    }

    void top() {
        selected = 0;
        render(false);
    }

    private void render(boolean animate) {
        boolean focused = isFocused();
        Map<String, View> keep = new HashMap<>();
        float top = focused ? focusTop : restTop;
        int first = focused ? selected : 0;
        for (int i = first; i < rows.size(); i++) {
            float y = top + (i - first) * ROW;
            if (y > 1080) break;
            Row row = rows.get(i);
            if (row.title.length() > 0) {
                String key = "t" + i;
                View t = views.get(key);
                if (t == null) {
                    TextView text = Ui.text(getContext(), row.title, 21, Ui.WHITE, Ui.SEMIBOLD);
                    t = Ui.place(this, text, 0, 0, 900, 34);
                }
                move(t, LEFT, y, views.containsKey(key) && animate);
                keep.put(key, t);
            }
            int from = Math.max(0, row.col - 1);
            int to = Math.min(row.items.size(), row.col + 7);
            for (int j = from; j < to; j++) {
                String key = i + ":" + j;
                View v = views.get(key);
                if (v == null) v = Ui.place(this, new Card(getContext(), row.items.get(j)), 0, 0, Card.W, 200);
                move(v, LEFT + (j - row.col) * STEP, y + 34, views.containsKey(key) && animate);
                ((Card) v).focus(focused && i == selected && j == row.col);
                keep.put(key, v);
            }
        }
        for (Map.Entry<String, View> e : views.entrySet()) {
            if (!keep.containsKey(e.getKey())) removeView(e.getValue());
        }
        views.clear();
        views.putAll(keep);
    }

    private void move(View v, float x, float y, boolean animate) {
        v.animate().cancel();
        float tx = Ui.u(x), ty = Ui.u(y);
        if (animate) {
            v.animate().translationX(tx).translationY(ty).setDuration(150).start();
        } else {
            v.setTranslationX(tx);
            v.setTranslationY(ty);
        }
    }

    @Override protected void onFocusChanged(boolean focused, int direction, Rect rect) {
        super.onFocusChanged(focused, direction, rect);
        pressed = false;
        listener.focusChanged(focused);
        render(true);
    }

    static boolean isOk(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A;
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (rows.isEmpty()) return super.onKeyDown(code, e);
        Row row = rows.get(selected);
        if (isOk(code)) {
            if (e.getRepeatCount() == 0) {
                pressed = true;
                longDone = false;
            } else if (pressed && !longDone && e.getEventTime() - e.getDownTime() > 600) {
                longDone = true;
                listener.longClick(row, row.items.get(row.col));
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (row.col > 0) row.col--;
        } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (row.col < row.items.size() - 1) row.col++;
        } else if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (selected < rows.size() - 1) selected++;
        } else if (code == KeyEvent.KEYCODE_DPAD_UP) {
            if (selected == 0) {
                listener.exitUp();
                return true;
            }
            selected--;
        } else {
            return super.onKeyDown(code, e);
        }
        render(true);
        return true;
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (!isOk(code)) return super.onKeyUp(code, e);
        if (pressed && !longDone && !rows.isEmpty()) {
            Row row = rows.get(selected);
            listener.click(row, row.items.get(row.col));
        }
        pressed = false;
        return true;
    }

    /** true si no está en la primera fila. */
    boolean scrolled() { return selected > 0; }
}
