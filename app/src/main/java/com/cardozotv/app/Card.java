package com.cardozotv.app;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Tarjeta horizontal con borde de foco, nombre opcional y barra de avance. */
final class Card extends FrameLayout {
    static final class Item {
        final Models.Title title;
        final Models.Episode episode;
        final String image, caption;
        final float progress; // -1 = sin barra
        boolean centered; // nombre centrado (canales)

        Item(Models.Title t, Models.Episode e, String image, String caption, float progress) {
            title = t;
            episode = e;
            this.image = image;
            this.caption = caption;
            this.progress = progress;
        }

        static Item of(Models.Title t) { return new Item(t, null, t.cardImage(), null, -1); }
    }

    static final int W = 256, H = 144;
    private final View border;

    Card(Context c, Item item) {
        super(c);
        FrameLayout picture = new FrameLayout(c);
        picture.setBackground(Ui.box(0xff1c1c1c, 40, 0, 0));
        Ui.round(picture, 40);
        ImageView image = new ImageView(c);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Images.into(image, item.image, Ui.u(W));
        Ui.place(picture, image, 0, 0, W, H);
        if (item.image.length() == 0) {
            TextView t = Ui.text(c, item.title != null ? item.title.title : item.caption, 20, Ui.WHITE, Ui.MEDIUM);
            t.setGravity(android.view.Gravity.CENTER);
            Ui.place(picture, t, 10, 0, W - 20, H);
        }
        Ui.place(this, picture, 0, 0, W, H);
        border = Ui.place(this, new View(c), 0, 0, W, H);
        if (item.caption != null) {
            TextView t = Ui.text(c, item.caption, 20, Ui.WHITE, Ui.REGULAR);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (item.centered) t.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            Ui.place(this, t, 0, H + 20, W, 30);
        }
        if (item.progress >= 0) {
            float y = item.caption == null ? H + 10 : H + 6;
            View back = new View(c);
            back.setBackground(Ui.box(Ui.GRAY, 4, 0, 0));
            Ui.place(this, back, 28, y, 200, 8);
            View front = new View(c);
            front.setBackground(Ui.box(Ui.BLUE, 4, 0, 0));
            Ui.place(this, front, 28, y, Math.max(8, 200 * item.progress), 8);
        }
    }

    void focus(boolean on) { border.setBackground(on ? Ui.box(0, 40, Ui.ORANGE, 5) : null); }
}
