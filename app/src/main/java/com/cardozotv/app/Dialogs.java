package com.cardozotv.app;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Ventanas con el estilo de la app. */
final class Dialogs {
    /** Fondo oscurecido y un panel centrado. */
    static LinearLayout panel(MainActivity act, FrameLayout shade, float width) {
        shade.setBackgroundColor(0xe6000000);
        LinearLayout p = new LinearLayout(act);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER_HORIZONTAL);
        p.setBackground(Ui.box(0xff0b0b0b, 40, Ui.BLUE, 3));
        p.setPadding(Ui.u(48), Ui.u(40), Ui.u(48), Ui.u(40));
        shade.addView(p, new FrameLayout.LayoutParams(Ui.u(width), -2, Gravity.CENTER));
        return p;
    }

    static void gap(LinearLayout p, View v, float width, float height, float top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                width < 0 ? (int) width : Ui.u(width), height < 0 ? (int) height : Ui.u(height));
        lp.topMargin = Ui.u(top);
        p.addView(v, lp);
    }

    /** El foco empieza en el primer botón (el seguro). */
    static void confirm(final MainActivity act, String message, String cancel, String accept,
                        final Runnable onAccept) {
        FrameLayout shade = new FrameLayout(act);
        LinearLayout p = panel(act, shade, 820);
        TextView t = Ui.text(act, message, 30, Ui.WHITE, Ui.MEDIUM);
        t.setGravity(Gravity.CENTER);
        gap(p, t, -1, -2, 0);
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER);
        Ui.Button no = new Ui.Button(act, cancel, 0, 24, 0, Ui.BLUE);
        Ui.Button yes = new Ui.Button(act, accept, 0, 24, 0, Ui.BLUE);
        row.addView(no, new LinearLayout.LayoutParams(Ui.u(280), Ui.u(68)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.u(280), Ui.u(68));
        lp.leftMargin = Ui.u(32);
        row.addView(yes, lp);
        gap(p, row, -1, -2, 36);
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { act.hideOverlay(); }
        });
        yes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                act.hideOverlay();
                onAccept.run();
            }
        });
        act.showOverlay(shade, new Runnable() {
            public void run() { act.hideOverlay(); }
        });
        no.requestFocus();
    }

    private Dialogs() { }
}
