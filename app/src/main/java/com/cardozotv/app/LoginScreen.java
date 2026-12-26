package com.cardozotv.app;

import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.Callable;

/** Pantalla 2. */
final class LoginScreen extends Screen {
    private final EditText email, password;
    private final Ui.Button enter;
    private final TextView message;
    private final ImageView eye;
    private final FrameLayout eyeButton;
    private boolean visible, busy;

    LoginScreen(final MainActivity act) {
        super(act);
        ImageView logo = new ImageView(act);
        logo.setImageResource(R.drawable.logo);
        Ui.place(root, logo, 787, 256, 346, 50);

        Ui.place(root, Ui.text(act, "Correo electrónico", 21, Ui.WHITE, Ui.MEDIUM), 750, 406, -2, -2);
        email = TvInput.create(act, "ejemplo@cardozotv.com",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, EditorInfo.IME_ACTION_NEXT);
        field(email, R.drawable.ic_mail, 440);

        Ui.place(root, Ui.text(act, "Contraseña", 21, Ui.WHITE, Ui.MEDIUM), 750, 560, -2, -2);
        password = TvInput.create(act, "Ingresá tu contraseña",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, EditorInfo.IME_ACTION_DONE);
        password.setTypeface(Ui.font(Ui.REGULAR));
        field(password, R.drawable.ic_lock, 594);

        eyeButton = new FrameLayout(act);
        eyeButton.setFocusable(true);
        eyeButton.setClickable(true);
        eyeButton.setId(View.generateViewId());
        eye = Ui.iconView(act, R.drawable.ic_eye_off, Ui.WHITE);
        eyeButton.addView(eye, new FrameLayout.LayoutParams(Ui.u(34), Ui.u(34), Gravity.CENTER));
        ring(eyeButton, eyeButton);
        Ui.place(root, eyeButton, 1230, 594, 80, 80);
        eyeButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                visible = !visible;
                password.setInputType(InputType.TYPE_CLASS_TEXT | (visible
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                password.setTypeface(Ui.font(Ui.REGULAR));
                eye.setImageResource(visible ? R.drawable.ic_eye : R.drawable.ic_eye_off);
            }
        });

        TextView tag = Ui.text(act, "Plataforma de entretenimiento", 14, Ui.WHITE, Ui.MEDIUM);
        tag.setGravity(Gravity.CENTER);
        Ui.place(root, tag, 710, 704, 500, -2);

        enter = new Ui.Button(act, "Iniciar sesión", 0, 21, 0, Ui.BLUE);
        Ui.place(root, enter, 710, 754, 500, 80);
        enter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { login(); }
        });

        message = Ui.text(act, "", 20, Ui.ORANGE, Ui.REGULAR);
        message.setGravity(Gravity.CENTER);
        Ui.place(root, message, 460, 860, 1000, -2);

        email.setNextFocusDownId(password.getId());
        password.setNextFocusUpId(email.getId());
        password.setNextFocusRightId(eyeButton.getId());
        password.setNextFocusDownId(enter.getId());
        eyeButton.setNextFocusLeftId(password.getId());
        eyeButton.setNextFocusDownId(enter.getId());
        enter.setNextFocusUpId(password.getId());
        email.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, KeyEvent event) {
                if (action != EditorInfo.IME_ACTION_NEXT) return false;
                password.requestFocus();
                TvInput.keyboard(password);
                return true;
            }
        });
        password.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, KeyEvent event) {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                TvInput.hide(password);
                enter.requestFocus();
                return true;
            }
        });
    }

    private void field(final EditText input, int icon, float y) {
        final FrameLayout box = new FrameLayout(act);
        Ui.place(box, Ui.iconView(act, icon, Ui.WHITE), 34, 23, 34, 34);
        input.setGravity(Gravity.CENTER_VERTICAL);
        Ui.place(box, input, 95, 0, 380, 80);
        ring(box, input);
        Ui.place(root, box, 710, y, 500, 80);
    }

    private void ring(final View box, View focusOwner) {
        box.setBackground(Ui.box(Ui.BLACK, 100, Ui.BLUE, 5));
        focusOwner.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) {
                box.setBackground(Ui.box(Ui.BLACK, 100, focused ? Ui.ORANGE : Ui.BLUE, 5));
            }
        });
    }

    @Override void show(boolean returning) { email.requestFocus(); }

    private void login() {
        if (busy) return;
        final String mail = email.getText().toString().trim();
        final String pass = password.getText().toString();
        if (mail.length() == 0 || pass.length() == 0) {
            message.setText("Completá los dos campos");
            return;
        }
        busy = true;
        message.setText("");
        enter.label.setText("Ingresando…");
        Bg.run(new Callable<Boolean>() {
            public Boolean call() throws Exception {
                Api.login(mail, pass);
                // Solo la cuenta familiar puede usar la app.
                if (!"true".equals(Api.rpc("is_family", new JSONObject()))) {
                    Api.logout();
                    return false;
                }
                return true;
            }
        }, new Bg.Done<Boolean>() {
            public void ok(Boolean family) {
                if (!alive) return;
                if (family) {
                    TvInput.hide(root);
                    act.reset(new SplashScreen(act));
                } else {
                    failed("Esa cuenta no es la cuenta familiar");
                }
            }

            public void fail(Exception e) {
                if (!alive) return;
                Api.logout();
                if (e instanceof Api.ApiException && ((Api.ApiException) e).code == 400) {
                    failed("Correo o contraseña incorrectos");
                } else if (e instanceof Api.ApiException) {
                    failed("No se pudo iniciar sesión (error " + ((Api.ApiException) e).code + ")");
                } else if (e instanceof IOException) {
                    failed("No hay conexión a internet");
                } else {
                    failed("No se pudo iniciar sesión");
                }
            }
        });
    }

    private void failed(String text) {
        busy = false;
        enter.label.setText("Iniciar sesión");
        message.setText(text);
    }
}
