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
        Screen old = top();
        if (old != null) old.savedFocus = old.root.findFocus();
        stack.add(s);
        root.addView(s.root, new FrameLayout.LayoutParams(-1, -1));
        if (old != null) old.root.setVisibility(View.GONE);
        if (saver != null) saver.bringToFront();
        s.show(false);
    }

    void pop() {
        if (stack.size() < 2) return;
        remove(stack.remove(stack.size() - 1));
        Screen s = top();
        s.root.setVisibility(View.VISIBLE);
        if (s.savedFocus != null) s.savedFocus.requestFocus();
        s.show(true);
    }

    /** Reemplaza todo por una pantalla nueva. */
    void reset(Screen s) {
        hideOverlay();
        List<Screen> old = new ArrayList<>(stack);
        stack.clear();
        stack.add(s);
        root.addView(s.root, new FrameLayout.LayoutParams(-1, -1));
        for (Screen o : old) remove(o);
        s.show(false);
    }

    private void remove(Screen s) {
        s.destroy();
        root.removeView(s.root);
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
