package com.cardozotv.app;

import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.concurrent.Callable;

/** Pantalla 4: crear o editar un perfil. */
final class ProfileFormScreen extends Screen {
    private final Models.Profile editing;
    private final String currentPin;
    private int avatar;
    private String newPin;
    private boolean removePin, busy;
    private final ImageView preview;
    private final EditText name;
    private final TextView counter, message;
    private final TextView[] pinBoxes = new TextView[4];

    ProfileFormScreen(final MainActivity act, Models.Profile profile, String pin) {
        super(act);
        editing = profile;
        currentPin = pin;
        avatar = profile != null ? profile.avatar : Repo.avatars.isEmpty() ? 1 : Repo.avatars.get(0).id;

        preview = new ImageView(act);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Ui.round(preview, 100);
        Images.into(preview, Repo.avatarUrl(avatar), Ui.u(200));
        Ui.place(root, preview, 434, 236, 200, 200);

        Ui.place(root, Ui.text(act, "Nombre o apodo", 16, Ui.WHITE, Ui.BOLD), 348, 486, -2, -2);
        final FrameLayout field = new FrameLayout(act);
        name = TvInput.create(act, "Pepito",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, EditorInfo.IME_ACTION_DONE);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        name.setGravity(Gravity.CENTER_VERTICAL);
        Ui.place(field, name, 38, 0, 330, 74);
        counter = Ui.text(act, "0/12", 16, Ui.WHITE, Ui.REGULAR);
        Ui.place(field, counter, 385, 28, -2, -2);
        field.setBackground(Ui.box(Ui.BLACK, 100, Ui.BLUE, 3));
        name.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) {
                field.setBackground(Ui.box(Ui.BLACK, 100, focused ? Ui.ORANGE : Ui.BLUE, 3));
            }
        });
        name.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) { counter.setText(s.length() + "/12"); }
        });
        Ui.place(root, field, 310, 511, 449, 74);
        if (editing != null) name.setText(editing.name);

        TextView pinLabel = Ui.text(act, "PIN de 4 dígitos", 16, Ui.WHITE, Ui.BOLD);
        Ui.place(root, pinLabel, 348, 620, -2, -2);
        Ui.place(root, Ui.text(act, "- opcional", 16, Ui.GRAY, Ui.BOLD), 486, 620, -2, -2);
        for (int i = 0; i < 4; i++) {
            final TextView box = Ui.text(act, "", 26, Ui.GRAY, Ui.REGULAR);
            box.setGravity(Gravity.CENTER);
            box.setFocusable(true);
            box.setClickable(true);
            box.setBackground(Ui.box(Ui.BLACK, 100, Ui.BLUE, 3));
            box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean focused) {
                    box.setBackground(Ui.box(Ui.BLACK, 100, focused ? Ui.ORANGE : Ui.BLUE, 3));
                }
            });
            box.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { askPin(); }
            });
            pinBoxes[i] = Ui.place(root, box, 310 + i * 117, 645, 98, 74);
        }
        paintPin();

        Ui.Button save = new Ui.Button(act, editing == null ? "Crear perfil" : "Guardar cambios", 0, 19, 0, Ui.BLUE);
        Ui.place(root, save, 309, 769, 450, 74);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });

        float y = 865;
        if (editing != null) {
            if (editing.hasPin) {
                final Ui.Button clear = new Ui.Button(act, "Quitar PIN", 0, 17, 0, Ui.BLUE);
                Ui.place(root, clear, 309, y, 217, 60);
                clear.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        removePin = !removePin;
                        newPin = null;
                        clear.label.setText(removePin ? "Conservar PIN" : "Quitar PIN");
                        paintPin();
                    }
                });
            }
            Ui.Button delete = new Ui.Button(act, "Eliminar perfil", R.drawable.ic_trash_2, 17, 24, Ui.BLUE);
            Ui.place(root, delete, editing.hasPin ? 542 : 425, y, 217, 60);
            delete.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { askDelete(); }
            });
            y += 70;
        }
        message = Ui.text(act, "", 19, Ui.ORANGE, Ui.REGULAR);
        message.setGravity(Gravity.CENTER);
        Ui.place(root, message, 210, y + 10, 650, -2);

        TextView choose = Ui.text(act, "Elegir avatar", 32, Ui.WHITE, Ui.BOLD);
        choose.setGravity(Gravity.CENTER);
        Ui.place(root, choose, 1046, 158, 680, -2);
        for (int i = 0; i < Repo.avatars.size() && i < 16; i++) {
            final Models.Avatar a = Repo.avatars.get(i);
            FrameLayout box = new FrameLayout(act);
            box.setFocusable(true);
            box.setClickable(true);
            final View ring = Ui.place(box, new View(act), 0, 0, 154, 154);
            ImageView image = new ImageView(act);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Ui.round(image, 70);
            Images.into(image, a.url, Ui.u(140));
            Ui.place(box, image, 7, 7, 140, 140);
            box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View v, boolean focused) {
                    ring.setBackground(focused ? Ui.box(0, 77, Ui.ORANGE, 6) : null);
                }
            });
            box.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    avatar = a.id;
                    Images.into(preview, a.url, Ui.u(200));
                }
            });
            Ui.place(root, box, 1039 + (i % 4) * 180, 237 + (i / 4) * 180, 154, 154);
        }

        name.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, android.view.KeyEvent event) {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                TvInput.hide(name);
                pinBoxes[0].requestFocus();
                return true;
            }
        });
    }

    @Override void show(boolean returning) {
        name.requestFocus();
        Bg.main.postDelayed(new Runnable() {
            public void run() {
                if (!alive) return;
                if (Repo.avatars.isEmpty()) message.setText("No hay avatares cargados en Supabase");
                else if (preview.getDrawable() == null && Images.lastError != null) {
                    message.setText("No se pudo cargar el avatar: " + Images.lastError);
                }
            }
        }, 6000);
    }

    private void paintPin() {
        for (int i = 0; i < 4; i++) {
            boolean filled = newPin != null || (editing != null && editing.hasPin && !removePin);
            pinBoxes[i].setText(filled ? "•" : String.valueOf(i + 1));
            pinBoxes[i].setTextColor(filled ? Ui.WHITE : Ui.GRAY);
        }
    }

    private void askPin() {
        PinDialog d = new PinDialog(act, "Escribí el PIN", null, new PinDialog.Listener() {
            public void onPin(PinDialog dialog, String pin) {
                newPin = pin;
                removePin = false;
                paintPin();
                act.hideOverlay();
            }
        });
        act.showOverlay(d, new Runnable() {
            public void run() { act.hideOverlay(); }
        });
    }

    private void save() {
        final String text = name.getText().toString().trim();
        if (text.length() == 0) {
            message.setText("Escribí un nombre o apodo");
            name.requestFocus();
            return;
        }
        run(new Callable<String>() {
            public String call() throws Exception {
                Object pin = newPin == null ? JSONObject.NULL : newPin;
                if (editing == null) {
                    Api.rpc("create_profile", new JSONObject().put("p_name", text)
                            .put("p_avatar", avatar).put("p_pin", pin));
                    return "ok";
                }
                return Api.rpc("update_profile", new JSONObject().put("p_profile", editing.id)
                        .put("p_current_pin", currentPin == null ? JSONObject.NULL : currentPin)
                        .put("p_name", text).put("p_avatar", avatar)
                        .put("p_new_pin", pin).put("p_remove_pin", removePin));
            }
        });
    }

    private void askDelete() {
        Dialogs.confirm(act, "¿Eliminar el perfil de " + editing.name
                        + "? Se borrarán su historial, su lista y sus Me gusta.",
                "Cancelar", "Eliminar", new Runnable() {
                    public void run() {
                        ProfileFormScreen.this.run(new Callable<String>() {
                            public String call() throws Exception {
                                return Api.rpc("delete_profile", new JSONObject().put("p_profile", editing.id)
                                        .put("p_current_pin", currentPin == null ? JSONObject.NULL : currentPin));
                            }
                        });
                    }
                });
    }

    private void run(final Callable<String> action) {
        if (busy) return;
        busy = true;
        message.setText("Guardando…");
        Bg.run(new Callable<String>() {
            public String call() throws Exception {
                String result = action.call();
                Repo.loadProfiles();
                return result;
            }
        }, new Bg.Done<String>() {
            public void ok(String result) {
                if (!alive) return;
                busy = false;
                if (!"ok".equals(result)) {
                    message.setText("El PIN cambió. Volvé atrás e intentá de nuevo.");
                    return;
                }
                TvInput.hide(root);
                act.reset(Repo.profiles.isEmpty() ? new ProfileFormScreen(act, null, null) : new ProfilesScreen(act));
            }

            public void fail(Exception e) {
                if (!alive) return;
                busy = false;
                message.setText("No se pudo guardar. Revisá la conexión.");
            }
        });
    }
}
