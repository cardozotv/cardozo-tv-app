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
        /** Distancia entre tarjetas y alto total de la fila. */
        float step = STEP;
        int height = ROW;
        boolean still; // las tarjetas no se desplazan (plataformas)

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
    private static final int TIME = 240;
    private float lastTop;
    private int lastFirst;
    private final Map<Integer, Integer> lastCols = new HashMap<>();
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
        setClipChildren(false);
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
        for (View v : views.values()) Anim.cancel(v);
        removeAllViews();
        views.clear();
        lastCols.clear();
        setFocusable(!rows.isEmpty());
        render(false);
    }

    void top() {
        selected = 0;
        render(false);
    }

    /** Separación vertical entre el comienzo de la fila "from" y el de la fila "to". */
    private float offset(int from, int to) {
        float y = 0;
        for (int i = from; i < to && i < rows.size(); i++) y += rows.get(i).height;
        for (int i = to; i < from && i < rows.size(); i++) y -= rows.get(i).height;
        return y;
    }

    private static int cardTop(Row row) { return row.title.length() > 0 ? 34 : 0; }

    private void render(boolean animate) {
        boolean focused = isFocused();
        Map<String, View> keep = new HashMap<>();
        float top = focused ? focusTop : restTop;
        int first = focused ? selected : 0;
        // La fila sin título queda un poco más abajo al enfocarla, como en el diseño.
        if (focused && first < rows.size() && rows.get(first).title.length() == 0) top += 21;
        for (int i = first; i < rows.size(); i++) {
            float y = top + offset(first, i);
            if (y > 1080) break;
            Row row = rows.get(i);
            // Dónde estaba la fila antes, para que lo nuevo entre deslizándose.
            float oldY = lastTop + offset(lastFirst, i);
            int base = row.still ? 0 : row.col;
            int oldCol = lastCols.containsKey(i) ? lastCols.get(i) : base;
            if (row.title.length() > 0) {
                String key = "t" + i;
                View t = views.get(key);
                if (t == null) {
                    TextView text = Ui.text(getContext(), row.title, 21, Ui.WHITE, Ui.SEMIBOLD);
                    t = Ui.place(this, text, 0, 0, 900, 34);
                    start(t, LEFT, animate ? oldY : y, animate);
                }
                move(t, LEFT, y, 1, animate);
                keep.put(key, t);
            }
            int from = Math.max(0, base - 1);
            int to = Math.min(row.items.size(), base + 8);
            int cardHeight = row.items.isEmpty() ? Card.H : row.items.get(0).height;
            for (int j = from; j < to; j++) {
                String key = i + ":" + j;
                View v = views.get(key);
                if (v == null) {
                    v = Ui.place(this, new Card(getContext(), row.items.get(j)), 0, 0, Card.W, 200);
                    v.setPivotX(Ui.u(Card.W / 2f));
                    v.setPivotY(Ui.u(cardHeight / 2f));
                    start(v, LEFT + (j - (animate ? oldCol : base)) * row.step, (animate ? oldY : y) + cardTop(row), animate);
                }
                boolean on = focused && i == selected && j == row.col;
                move(v, LEFT + (j - base) * row.step, y + cardTop(row), on ? 1.07f : 1, animate);
                ((Card) v).focus(on);
                if (on) v.bringToFront();
                keep.put(key, v);
            }
            lastCols.put(i, base);
        }
        for (Map.Entry<String, View> e : views.entrySet()) {
            if (!keep.containsKey(e.getKey())) leave(e.getKey(), e.getValue(), top, first, animate);
        }
        views.clear();
        views.putAll(keep);
        lastTop = top;
        lastFirst = first;
    }

    private void start(View v, float x, float y, boolean animate) {
        v.setTranslationX(Ui.u(x));
        v.setTranslationY(Ui.u(y));
        v.setAlpha(animate ? 0 : 1);
    }

    private void move(View v, float x, float y, float scale, boolean animate) {
        if (animate) {
            Anim.to(v, Ui.u(x), Ui.u(y), scale, 1, TIME, null);
        } else {
            Anim.cancel(v);
            v.setTranslationX(Ui.u(x));
            v.setTranslationY(Ui.u(y));
            v.setScaleX(scale);
            v.setScaleY(scale);
            v.setAlpha(1);
        }
    }

    /** Lo que sale de la pantalla se desliza y se desvanece. */
    private void leave(String key, final View v, float top, int first, boolean animate) {
        if (!animate) {
            removeView(v);
            return;
        }
        boolean title = key.startsWith("t");
        int colon = key.indexOf(':');
        int i = Integer.parseInt(title ? key.substring(1) : key.substring(0, colon));
        Row row = rows.get(i);
        float y = top + offset(first, i) + (title ? 0 : cardTop(row));
        float x = title ? LEFT : LEFT + (Integer.parseInt(key.substring(colon + 1))
                - (row.still ? 0 : row.col)) * row.step;
        Anim.to(v, Ui.u(x), Ui.u(y), 1, 0, TIME, new Runnable() {
            public void run() { removeView(v); }
        });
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
