package com.cardozotv.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.Callable;

/** Actualización desde la propia app. */
final class Updater {
    static final class Info {
        String version, url;
        boolean mandatory;
    }

    static TextView status;
    private static View button;

    /** Devuelve la versión más nueva, o null si la app está al día. */
    static Info check() throws Exception {
        JSONArray a = Api.select("app_versions",
                "select=*&order=version_code.desc&version_code=gt." + BuildConfig.VERSION_CODE);
        if (a.length() == 0) return null;
        Info info = new Info();
        JSONObject newest = a.getJSONObject(0);
        info.version = newest.getString("version_name");
        info.url = newest.getString("apk_url");
        for (int i = 0; i < a.length(); i++) info.mandatory |= a.getJSONObject(i).getBoolean("mandatory");
        return info;
    }

    static void ask(final MainActivity act, final Info info, final Runnable later) {
        FrameLayout shade = new FrameLayout(act);
        LinearLayout p = Dialogs.panel(act, shade, 760);
        Dialogs.gap(p, Ui.text(act, "Actualizar", 40, Ui.WHITE, Ui.BOLD), -2, -2, 0);
        TextView text = Ui.text(act, "Hay una versión nueva de CARDOZO TV (" + info.version + ").",
                22, Ui.WHITE, Ui.REGULAR);
        text.setGravity(Gravity.CENTER);
        Dialogs.gap(p, text, -1, -2, 20);
        final ProgressBar bar = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ORANGE));
        bar.setVisibility(View.INVISIBLE);
        Dialogs.gap(p, bar, -1, 24, 20);
        status = Ui.text(act, "", 20, Ui.ORANGE, Ui.REGULAR);
        status.setGravity(Gravity.CENTER);
        Dialogs.gap(p, status, -1, -2, 10);
        final Ui.Button update = new Ui.Button(act, "Actualizar", 0, 24, 0, Ui.BLUE);
        Dialogs.gap(p, update, 320, 68, 24);
        button = update;
        update.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!update.isEnabled()) return;
                update.setEnabled(false);
                bar.setVisibility(View.VISIBLE);
                download(act, info.url, bar);
            }
        });
        final Runnable close = new Runnable() {
            public void run() {
                act.hideOverlay();
                later.run();
            }
        };
        if (!info.mandatory) {
            Ui.Button skip = new Ui.Button(act, "Más tarde", 0, 22, 0, Ui.BLUE);
            Dialogs.gap(p, skip, 320, 60, 16);
            skip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { close.run(); }
            });
        }
        act.showOverlay(shade, info.mandatory ? new Runnable() {
            public void run() { act.finish(); }
        } : close);
        update.requestFocus();
    }

    static void failed(String message) {
        if (status != null) status.setText(message);
        if (button != null) {
            button.setEnabled(true);
            button.requestFocus();
        }
    }

    private static void download(final MainActivity act, final String url, final ProgressBar bar) {
        status.setText("Descargando…");
        Bg.run(new Callable<Void>() {
            public Void call() throws Exception {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                PackageInstaller installer = act.getPackageManager().getPackageInstaller();
                PackageInstaller.Session session = null;
                try {
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
                    int total = c.getContentLength();
                    int id = installer.createSession(new PackageInstaller.SessionParams(
                            PackageInstaller.SessionParams.MODE_FULL_INSTALL));
                    session = installer.openSession(id);
                    OutputStream out = session.openWrite("cardozotv.apk", 0, -1);
                    InputStream in = c.getInputStream();
                    byte[] buf = new byte[65536];
                    long done = 0;
                    int n, last = -1;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        final int percent = total > 0 ? (int) (done * 100 / total) : 0;
                        if (percent != last) {
                            last = percent;
                            Bg.main.post(new Runnable() { public void run() { bar.setProgress(percent); } });
                        }
                    }
                    session.fsync(out);
                    out.close();
                    in.close();
                    Intent intent = new Intent(act, InstallReceiver.class);
                    // 0x02000000 = FLAG_MUTABLE: el instalador necesita agregar el resultado.
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT
                            | (android.os.Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0);
                    session.commit(PendingIntent.getBroadcast(act, id, intent, flags).getIntentSender());
                } catch (Exception e) {
                    if (session != null) session.abandon();
                    throw e;
                } finally {
                    if (session != null) session.close();
                    c.disconnect();
                }
                return null;
            }
        }, new Bg.Done<Void>() {
            public void ok(Void v) {
                status.setText("Confirmá la instalación en el televisor");
                button.setEnabled(true);
            }

            public void fail(Exception e) { failed("No se pudo descargar. Probá de nuevo."); }
        });
    }

    private Updater() { }
}
