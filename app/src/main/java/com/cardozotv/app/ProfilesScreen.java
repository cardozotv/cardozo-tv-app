package com.cardozotv.app;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.concurrent.Callable;

/** Pantalla 3. */
final class ProfilesScreen extends Screen {
    private boolean editing, loading;
    private View first;

    ProfilesScreen(MainActivity act) { super(act); }

    @Override void show(boolean returning) {
        editing = false;
        build();
        // Actualiza la lista por si cambió desde otro televisor.
        Bg.run(new Callable<Void>() {
            public Void call() throws Exception {
                Repo.loadProfiles();
                return null;
            }
        }, new Bg.Done<Void>() {
            private final String before = signature();

            public void ok(Void v) {
                if (alive && act.top() == ProfilesScreen.this && !act.hasOverlay() && !before.equals(signature())) {
                    build();
                }
            }

            public void fail(Exception e) { }
        });
    }

    private static String signature() {
        StringBuilder s = new StringBuilder();
        for (Models.Profile p : Repo.profiles) s.append(p.id + p.name + p.avatar + p.hasPin + ";");
        return s.toString();
    }

    @Override boolean back() {
        if (!editing) return false;
        editing = false;
        build();
        return true;
    }

    private void build() {
        root.removeAllViews();
        TextView title = Ui.text(act, editing ? "¿Qué perfil querés editar?" : "¿Quién está viendo?",
                52, Ui.WHITE, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        Ui.place(root, title, 0, 190, 1920, -2);

        int n = Repo.profiles.size();
        float x = 960 - (n * 200 - 40) / 2f;
        first = null;
        for (Models.Profile p : Repo.profiles) {
            View v = profile(p);
            if (first == null) first = v;
            Ui.place(root, v, x - 10, 450, 180, 240);
            x += 200;
        }

        boolean canAdd = !editing && n < 8;
        Ui.Button add = new Ui.Button(act, "Agregar perfil", R.drawable.ic_plus, 16, 22, Ui.BLUE);
        Ui.Button edit = new Ui.Button(act, editing ? "Cancelar" : "Editar perfil",
                editing ? 0 : R.drawable.ic_pencil, 16, 22, Ui.BLUE);
        if (canAdd && n > 0) {
            Ui.place(root, add, 735, 947, 200, 50);
            Ui.place(root, edit, 985, 947, 200, 50);
        } else if (canAdd) {
            Ui.place(root, add, 860, 947, 200, 50);
        } else if (n > 0) {
            Ui.place(root, edit, 860, 947, 200, 50);
        }
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { act.push(new ProfileFormScreen(act, null, null)); }
        });
        edit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                editing = !editing;
                build();
            }
        });
        if (first != null) first.requestFocus();
        else add.requestFocus();
    }

    private View profile(final Models.Profile p) {
        FrameLayout box = new FrameLayout(act);
        box.setFocusable(true);
        box.setClickable(true);
        final View ring = Ui.place(box, new View(act), 3, 3, 174, 174);
        FrameLayout circle = new FrameLayout(act);
        Ui.round(circle, 80);
        circle.setBackground(Ui.box(0xff222222, 80, 0, 0));
        ImageView image = new ImageView(act);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Images.into(image, Repo.avatarUrl(p.avatar), Ui.u(160));
        Ui.place(circle, image, 0, 0, 160, 160);
        if (editing) {
            Ui.place(circle, shade(0x99000000), 0, 0, 160, 160);
            Ui.place(circle, Ui.iconView(act, R.drawable.ic_pencil, Ui.WHITE), 58, 58, 44, 44);
        } else if (p.hasPin) {
            Ui.place(circle, shade(0x99000000), 0, 110, 160, 50);
            Ui.place(circle, Ui.iconView(act, R.drawable.ic_lock_keyhole, Ui.WHITE), 66, 121, 28, 28);
        }
        Ui.place(box, circle, 10, 10, 160, 160);
        TextView name = Ui.text(act, p.name, 21, Ui.WHITE, Ui.SEMIBOLD);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        Ui.place(box, name, -5, 190, 190, -2);
        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) {
                ring.setBackground(focused ? Ui.box(0, 87, Ui.ORANGE, 7) : null);
            }
        });
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { select(p); }
        });
        return box;
    }

    private View shade(int color) {
        View v = new View(act);
        v.setBackgroundColor(color);
        return v;
    }

    private void select(final Models.Profile p) {
        if (loading) return;
        if (!p.hasPin) {
            open(p, null);
            return;
        }
        PinDialog dialog = new PinDialog(act, p.name, Repo.avatarUrl(p.avatar), new PinDialog.Listener() {
            public void onPin(final PinDialog d, final String pin) {
                Bg.run(new Callable<String>() {
                    public String call() throws Exception {
                        return Api.rpc("verify_pin", new JSONObject().put("p_profile", p.id).put("p_pin", pin));
                    }
                }, new Bg.Done<String>() {
                    public void ok(String result) {
                        if (!alive) return;
                        if ("ok".equals(result)) {
                            act.hideOverlay();
                            open(p, pin);
                        } else {
                            d.error("locked".equals(result) ? "Demasiados intentos. Esperá 5 minutos."
                                    : "PIN incorrecto");
                        }
                    }

                    public void fail(Exception e) { d.error("No hay conexión"); }
                });
            }
        });
        dialog.addForgot(new Runnable() {
            public void run() { PinReset.start(ProfilesScreen.this, p); }
        });
        act.showOverlay(dialog, new Runnable() {
            public void run() { act.hideOverlay(); }
        });
    }

    /** Vuelve a dibujar después de cambiar un PIN. */
    void refresh() { show(true); }

    private void open(final Models.Profile p, String pin) {
        if (editing) {
            act.push(new ProfileFormScreen(act, p, pin));
            return;
        }
        loading = true;
        Bg.run(new Callable<Void>() {
            public Void call() throws Exception {
                Repo.loadCatalog();
                Repo.loadProfileData(p);
                return null;
            }
        }, new Bg.Done<Void>() {
            public void ok(Void v) {
                loading = false;
                if (alive && act.top() == ProfilesScreen.this) act.push(new HomeScreen(act));
            }

            public void fail(Exception e) {
                loading = false;
                if (!alive) return;
                if (!Api.hasSession()) act.reset(new LoginScreen(act));
                else Dialogs.confirm(act, "No pudimos abrir el perfil. Revisá la conexión.", "Cerrar",
                        "Reintentar", new Runnable() {
                            public void run() { open(p, null); }
                        });
            }
        });
    }
}
