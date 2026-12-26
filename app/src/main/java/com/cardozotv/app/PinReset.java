package com.cardozotv.app;

import org.json.JSONObject;

import java.util.concurrent.Callable;

/** "Olvidé mi PIN": pide permiso al administrador y, si acepta, deja crear un PIN nuevo. */
final class PinReset {
    static void start(final ProfilesScreen screen, final Models.Profile p) {
        final MainActivity act = screen.act;
        final PinDialog waiting = new PinDialog(act, "Olvidé mi PIN", null, null);
        act.showOverlay(waiting, new Runnable() {
            public void run() { act.hideOverlay(); }
        });
        waiting.waiting("Enviando solicitud…");
        final String key = "reset:" + p.id;
        Bg.run(new Callable<String>() {
            public String call() throws Exception {
                String id = Api.prefs().getString(key, null);
                if (id != null) {
                    String status = status(id);
                    if ("pending".equals(status) || "approved".equals(status)) return id;
                }
                id = Api.rpc("request_pin_reset", new JSONObject()
                        .put("p_profile", p.id).put("p_device", Api.deviceId()));
                Api.prefs().edit().putString(key, id).apply();
                return id;
            }
        }, new Bg.Done<String>() {
            public void ok(String id) {
                if (waiting.getParent() == null) return;
                waiting.waiting("Esperando aprobación del administrador…");
                poll(screen, p, id, waiting);
            }

            public void fail(Exception e) {
                if (waiting.getParent() != null) waiting.waiting("No hay conexión. Probá de nuevo.");
            }
        });
    }

    private static String status(String id) throws Exception {
        return Api.rpc("pin_reset_status", new JSONObject().put("p_request", id).put("p_device", Api.deviceId()));
    }

    private static void poll(final ProfilesScreen screen, final Models.Profile p, final String id,
                             final PinDialog dialog) {
        if (dialog.getParent() == null) return;
        Bg.run(new Callable<String>() {
            public String call() throws Exception { return status(id); }
        }, new Bg.Done<String>() {
            public void ok(String status) {
                if (dialog.getParent() == null) return;
                if ("approved".equals(status)) {
                    newPin(screen, p, id);
                } else if ("rejected".equals(status)) {
                    Api.prefs().edit().remove("reset:" + p.id).apply();
                    dialog.waiting("La solicitud fue rechazada. Tu PIN sigue igual.");
                } else {
                    again();
                }
            }

            public void fail(Exception e) { again(); }

            private void again() {
                Bg.main.postDelayed(new Runnable() {
                    public void run() { poll(screen, p, id, dialog); }
                }, 3000);
            }
        });
    }

    private static void newPin(final ProfilesScreen screen, final Models.Profile p, final String id) {
        final MainActivity act = screen.act;
        PinDialog d = new PinDialog(act, "Creá tu nuevo PIN", Repo.avatarUrl(p.avatar), new PinDialog.Listener() {
            public void onPin(final PinDialog dialog, final String pin) {
                Bg.run(new Callable<String>() {
                    public String call() throws Exception {
                        return Api.rpc("reset_pin", new JSONObject().put("p_request", id)
                                .put("p_device", Api.deviceId()).put("p_new_pin", pin));
                    }
                }, new Bg.Done<String>() {
                    public void ok(String done) {
                        Api.prefs().edit().remove("reset:" + p.id).apply();
                        act.hideOverlay();
                        screen.refresh();
                        Dialogs.confirm(act, "true".equals(done) ? "Tu PIN se cambió."
                                : "La aprobación venció. Pedila de nuevo.", "Cerrar", "Aceptar", new Runnable() {
                            public void run() { }
                        });
                    }

                    public void fail(Exception e) { dialog.error("No hay conexión"); }
                });
            }
        });
        act.showOverlay(d, new Runnable() {
            public void run() { act.hideOverlay(); }
        });
    }

    private PinReset() { }
}
