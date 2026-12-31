package com.cardozotv.app;

import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

/** Base de cada pantalla. */
abstract class Screen {
    final MainActivity act;
    final FrameLayout root;
    boolean alive = true;
    View savedFocus;

    Screen(MainActivity activity) {
        act = activity;
        root = new FrameLayout(activity);
        root.setBackgroundColor(Ui.BLACK);
    }

    /** Se llama al mostrarse, también al volver desde otra pantalla. */
    void show(boolean returning) { }

    boolean back() { return false; }

    boolean key(KeyEvent e) { return false; }

    /** true si la pantalla muestra video (no admite fundidos). */
    boolean video() { return false; }

    /** true mientras se reproduce un video (no aparece el reposo). */
    boolean playing() { return false; }

    /** Se llama cuando otra pantalla se abre encima. */
    void covered() { }

    void stop() { }

    void start() { }

    void destroy() { alive = false; }
}
