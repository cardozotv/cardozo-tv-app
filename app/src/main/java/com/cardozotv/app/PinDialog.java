package com.cardozotv.app;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Teclado numérico para el PIN. */
final class PinDialog extends FrameLayout {
    interface Listener { void onPin(PinDialog dialog, String pin); }

    private final MainActivity act;
    private final TextView[] boxes = new TextView[4];
    private final TextView message, heading;
    private final StringBuilder digits = new StringBuilder();
    private final Listener listener;
    private final GridLayout pad;
    private Ui.Button forgot;
    private final LinearLayout panel;
    private boolean busy;
    private Ui.Button close;

    PinDialog(final MainActivity act, String title, String avatarUrl, Listener listener) {
        super(act);
        this.act = act;
        this.listener = listener;
        panel = Dialogs.panel(act, this, 620);
        if (avatarUrl != null) {
            ImageView a = new ImageView(act);
            Ui.round(a, 60);
            Images.into(a, avatarUrl, Ui.u(120));
            Dialogs.gap(panel, a, 120, 120, 0);
        }
        heading = Ui.text(act, title, 30, Ui.WHITE, Ui.SEMIBOLD);
        heading.setGravity(Gravity.CENTER);
        Dialogs.gap(panel, heading, -1, -2, 16);
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            boxes[i] = Ui.text(act, "", 34, Ui.WHITE, Ui.BOLD);
            boxes[i].setGravity(Gravity.CENTER);
            boxes[i].setBackground(Ui.box(Ui.BLACK, 100, Ui.BLUE, 3));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.u(86), Ui.u(64));
            lp.leftMargin = lp.rightMargin = Ui.u(8);
            row.addView(boxes[i], lp);
        }
        Dialogs.gap(panel, row, -1, -2, 20);
        message = Ui.text(act, "", 20, Ui.ORANGE, Ui.REGULAR);
        message.setGravity(Gravity.CENTER);
        Dialogs.gap(panel, message, -1, 32, 10);
        pad = new GridLayout(act);
        pad.setColumnCount(3);
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "<"};
        View first = null;
        for (final String key : keys) {
            View v;
            if (key.length() == 0) {
                v = new View(act);
            } else {
                Ui.Button b = new Ui.Button(act, key.equals("<") ? "" : key,
                        key.equals("<") ? R.drawable.ic_delete : 0, 28, 32, Ui.BLUE);
                b.setOnClickListener(new OnClickListener() {
                    public void onClick(View view) {
                        if (key.equals("<")) erase();
                        else type(key.charAt(0));
                    }
                });
                v = b;
                if (first == null) first = b;
            }
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = Ui.u(96);
            gp.height = Ui.u(68);
            gp.setMargins(Ui.u(6), Ui.u(6), Ui.u(6), Ui.u(6));
            pad.addView(v, gp);
        }
        Dialogs.gap(panel, pad, -2, -2, 6);
        final View start = first;
        post(new Runnable() { public void run() { start.requestFocus(); } });
    }

    void addForgot(final Runnable action) {
        forgot = new Ui.Button(act, "Olvidé mi PIN", 0, 22, 0, Ui.BLUE);
        forgot.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        Dialogs.gap(panel, forgot, 320, 60, 16);
    }

    /** Pantalla de "Esperando aprobación". */
    void waiting(String text) {
        heading.setText("Olvidé mi PIN");
        message.setText(text);
        message.getLayoutParams().height = -2;
        ((View) boxes[0].getParent()).setVisibility(GONE);
        pad.setVisibility(GONE);
        if (forgot != null) forgot.setVisibility(GONE);
        if (close != null) return;
        close = new Ui.Button(act, "Cerrar", 0, 22, 0, Ui.BLUE);
        close.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { act.hideOverlay(); }
        });
        Dialogs.gap(panel, close, 320, 60, 24);
        close.requestFocus();
    }

    void busy(boolean value) { busy = value; }

    void error(String text) {
        busy = false;
        digits.setLength(0);
        paint();
        message.setText(text);
    }

    private void type(char c) {
        if (busy || digits.length() >= 4) return;
        message.setText("");
        digits.append(c);
        paint();
        if (digits.length() == 4) {
            busy = true;
            listener.onPin(this, digits.toString());
        }
    }

    private void erase() {
        if (busy || digits.length() == 0) return;
        digits.setLength(digits.length() - 1);
        paint();
    }

    private void paint() {
        for (int i = 0; i < 4; i++) boxes[i].setText(i < digits.length() ? "•" : "");
    }

    /** Números del control remoto. */
    boolean key(KeyEvent e) {
        int code = e.getKeyCode();
        boolean number = code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9;
        if (!number && code != KeyEvent.KEYCODE_DEL) return false;
        if (pad.getVisibility() != VISIBLE) return true;
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (number) type((char) ('0' + code - KeyEvent.KEYCODE_0));
            else erase();
        }
        return true;
    }
}
