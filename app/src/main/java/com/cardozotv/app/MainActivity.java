package com.cardozotv.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private FrameLayout root;
    private final List<Screen> stack = new ArrayList<>();
    private View overlay;
    private Runnable overlayBack;
    private View focusBeforeOverlay;
    private Screensaver saver;
    private int swallowKey = -1;
    private int focusabilityBeforeOverlay;
    private Runnable finishTransition;

    private final Runnable idle = new Runnable() {
        public void run() {
            Screen s = top();
            if (s != null && s.playing()) {
                restartIdle();
                return;
            }
            if (saver != null) return;
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
            saver = new Screensaver(MainActivity.this);
            root.addView(saver, new FrameLayout.LayoutParams(-1, -1));
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // La app no deja que el televisor apague la pantalla mientras está abierta.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Ui.init(this);
        Api.init(this);
        Images.init(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BLACK);
        setContentView(root);
        reset(new SplashScreen(this));
    }

    Screen top() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }

    void push(Screen s) {
        endTransition();
        final Screen old = top();
        final int focusability = old == null ? 0 : old.root.getDescendantFocusability();
        if (old != null) old.savedFocus = old.root.findFocus();
        stack.add(s);
        root.addView(s.root, new FrameLayout.LayoutParams(-1, -1));
        if (old != null) {
            old.covered();
            block(old);
        }
        s.show(false);
        final Runnable hideOld = new Runnable() {
            public void run() {
                if (old == null) return;
                old.root.setVisibility(View.GONE);
                old.root.setDescendantFocusability(focusability);
            }
        };
        if (s.video()) {
            // El video no admite fundidos: se desvanece una cortina negra por encima.
            final View cover = new View(this);
            cover.setBackgroundColor(Ui.BLACK);
            root.addView(cover, new FrameLayout.LayoutParams(-1, -1));
            hideOld.run();
            transition(cover, false, new Runnable() {
                public void run() { root.removeView(cover); }
            });
        } else {
            transition(s.root, true, hideOld);
        }
        if (saver != null) saver.bringToFront();
    }

    void pop() {
        if (stack.size() < 2) return;
        endTransition();
        final Screen old = stack.remove(stack.size() - 1);
        Screen s = top();
        s.root.setVisibility(View.VISIBLE);
        block(old);
        if (s.savedFocus != null) s.savedFocus.requestFocus();
        boolean video = old.video();
        // Primero se cierra la anterior (guarda el avance) y después se repinta la que vuelve.
        old.destroy();
        s.show(true);
        Runnable remove = new Runnable() {
            public void run() { root.removeView(old.root); }
        };
        if (video) {
            // El video no se puede desvanecer: se quita y aparece la pantalla anterior.
            remove.run();
            transition(s.root, true, null);
        } else {
            transition(old.root, false, remove);
        }
    }

    /** Reemplaza todo por una pantalla nueva. */
    void reset(Screen s) {
        hideOverlay();
        endTransition();
        final List<Screen> old = new ArrayList<>(stack);
        stack.clear();
        stack.add(s);
        for (Screen o : old) block(o);
        root.addView(s.root, new FrameLayout.LayoutParams(-1, -1));
        s.show(false);
        for (Screen o : old) o.destroy();
        transition(s.root, true, new Runnable() {
            public void run() {
                for (Screen o : old) root.removeView(o.root);
            }
        });
        if (saver != null) saver.bringToFront();
    }

    /** La pantalla que se va ya no puede recibir el foco. */
    private void block(Screen s) {
        s.root.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        s.root.clearFocus();
    }

    private void transition(final View v, final boolean entering, final Runnable after) {
        final Runnable finish = new Runnable() {
            public void run() {
                finishTransition = null;
                Anim.cancel(v);
                v.setLayerType(View.LAYER_TYPE_NONE, null);
                v.setAlpha(1);
                v.setScaleX(1);
                v.setScaleY(1);
                if (after != null) after.run();
            }
        };
        finishTransition = finish;
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (entering) {
            v.setAlpha(0);
            v.setScaleX(1.04f);
            v.setScaleY(1.04f);
            Anim.to(v, 0, 0, 1, 1, 350, finish);
        } else {
            Anim.to(v, 0, 0, 1.04f, 0, 300, finish);
        }
    }

    /** Termina en el acto la transición anterior si todavía no había terminado. */
    private void endTransition() {
        if (finishTransition != null) finishTransition.run();
    }

    void showOverlay(View v, Runnable onBack) {
        if (overlay == null) {
            focusBeforeOverlay = getCurrentFocus();
        } else {
            root.removeView(overlay);
        }
        boolean replacing = overlay != null;
        overlay = v;
        overlayBack = onBack;
        Screen s = top();
        if (s != null) {
            if (!replacing) focusabilityBeforeOverlay = s.root.getDescendantFocusability();
            s.root.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        }
        root.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (!replacing) Anim.in(v, 0, 0, 1, 180);
        if (saver != null) saver.bringToFront();
    }

    void hideOverlay() {
        if (overlay == null) return;
        root.removeView(overlay);
        overlay = null;
        overlayBack = null;
        Screen s = top();
        if (s != null) s.root.setDescendantFocusability(focusabilityBeforeOverlay);
        if (focusBeforeOverlay != null) focusBeforeOverlay.requestFocus();
    }

    boolean hasOverlay() { return overlay != null; }

    void restartIdle() {
        Bg.main.removeCallbacks(idle);
        Bg.main.postDelayed(idle, Config.IDLE_MS);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        restartIdle();
        // La tecla que quita el reposo no hace nada más.
        if (saver != null) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                root.removeView(saver);
                saver.stop();
                saver = null;
                swallowKey = e.getKeyCode();
            }
            return true;
        }
        if (swallowKey == e.getKeyCode()) {
            if (e.getAction() == KeyEvent.ACTION_UP) swallowKey = -1;
            return true;
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) handleBack();
            return true;
        }
        if (overlay != null) {
            if (overlay instanceof PinDialog && ((PinDialog) overlay).key(e)) return true;
            return super.dispatchKeyEvent(e);
        }
        Screen s = top();
        if (s != null && s.key(e)) return true;
        return super.dispatchKeyEvent(e);
    }

    private void handleBack() {
        if (overlay != null) {
            if (overlayBack != null) overlayBack.run();
            return;
        }
        Screen s = top();
        if (s != null && s.back()) return;
        if (stack.size() > 1) {
            pop();
        } else {
            confirmExit();
        }
    }

    void confirmExit() {
        Dialogs.confirm(this, "¿Salir de CARDOZO TV?", "Cancelar", "Salir", new Runnable() {
            public void run() { finish(); }
        });
    }

    @Override public void onBackPressed() { handleBack(); }

    @Override protected void onStart() {
        super.onStart();
        restartIdle();
        Screen s = top();
        if (s != null) s.start();
    }

    @Override protected void onStop() {
        Bg.main.removeCallbacks(idle);
        Screen s = top();
        if (s != null) s.stop();
        super.onStop();
    }
}
