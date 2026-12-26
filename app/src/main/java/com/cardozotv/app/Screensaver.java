package com.cardozotv.app;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/** Pantalla 8: en reposo. */
final class Screensaver extends FrameLayout {
    private final LinearLayout box;
    private final TextView clock, date;
    private final Random random = new Random();
    private int lastMinute = -1;

    private final Runnable tick = new Runnable() {
        public void run() {
            update();
            Bg.main.postDelayed(this, 1000);
        }
    };

    Screensaver(Context c) {
        super(c);
        setBackgroundColor(Ui.BLACK);
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        clock = Ui.text(c, "", 220, Ui.WHITE, Ui.BOLD);
        clock.setGravity(Gravity.CENTER);
        date = Ui.text(c, "", 48, Ui.WHITE, Ui.REGULAR);
        date.setGravity(Gravity.CENTER);
        box.addView(clock);
        box.addView(date);
        addView(box, new LayoutParams(-2, -2, Gravity.CENTER));
        tick.run();
    }

    private void update() {
        Date now = new Date();
        Locale es = new Locale("es", "AR");
        clock.setText(new SimpleDateFormat("HH:mm", es).format(now));
        String d = new SimpleDateFormat("EEEE, d 'de' MMMM", es).format(now);
        date.setText(d.substring(0, 1).toUpperCase(es) + d.substring(1));
        int minute = (int) (now.getTime() / 60000);
        if (minute != lastMinute) {
            // Se mueve un poco cada minuto para cuidar la pantalla.
            if (lastMinute >= 0) {
                box.setTranslationX(Ui.u(random.nextInt(240) - 120));
                box.setTranslationY(Ui.u(random.nextInt(160) - 80));
            }
            lastMinute = minute;
        }
    }

    void stop() { Bg.main.removeCallbacks(tick); }
}
