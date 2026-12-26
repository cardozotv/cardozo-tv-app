package com.cardozotv.app;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

/** Campo de texto: el teclado del televisor se abre al pulsar OK. */
final class TvInput {
    static EditText create(Context c, String hint, int inputType, int imeAction) {
        final EditText e = new EditText(c);
        e.setId(View.generateViewId());
        e.setHint(hint);
        e.setHintTextColor(Ui.GRAY);
        e.setTextColor(Ui.WHITE);
        e.setTextSize(0, Ui.u(20));
        e.setSingleLine(true);
        e.setInputType(inputType);
        e.setTypeface(Ui.font(Ui.REGULAR));
        e.setImeOptions(imeAction | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setBackground(null);
        e.setPadding(0, 0, 0, 0);
        e.setShowSoftInputOnFocus(false);
        e.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { keyboard(e); }
        });
        e.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent event) {
                if (code != KeyEvent.KEYCODE_DPAD_CENTER) return false;
                if (event.getAction() == KeyEvent.ACTION_UP) keyboard(e);
                return true;
            }
        });
        return e;
    }

    static void keyboard(EditText e) {
        InputMethodManager imm = (InputMethodManager) e.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(e, 0);
    }

    static void hide(View v) {
        InputMethodManager imm = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    private TvInput() { }
}
