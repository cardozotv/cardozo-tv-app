package com.cardozotv.app;

import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

/** Carrusel destacado de Inicio. */
final class Hero extends FrameLayout {
    private final HomeScreen home;
    private final List<Models.Title> items;
    private int index;
    private final ImageView left, center, right;
    private final TextView fallback;
    private final FrameLayout dots;
    final Ui.Button play, add;

    private final Runnable rotate = new Runnable() {
        public void run() {
            if (!play.isFocused() && !add.isFocused() && isShown()) show(index + 1);
            Bg.main.postDelayed(this, 8000);
        }
    };

    Hero(final HomeScreen home) {
        super(home.act);
        this.home = home;
        items = Repo.featured();
        MainActivity act = home.act;
        left = slide(-1023, 18);
        center = slide(317, 18);
        right = slide(1657, 18);
        fallback = Ui.text(act, "", 54, Ui.WHITE, Ui.BOLD);
        Ui.place(this, fallback, 365, 520, 1100, -2);
        play = new Ui.Button(act, "Reproducir", R.drawable.ic_play, 20, 28, Ui.BLUE);
        Ui.place(this, play, 365, 627, 248, 64);
        add = new Ui.Button(act, "", R.drawable.ic_plus, 20, 30, Ui.BLUE);
        Ui.place(this, add, 634, 627, 64, 64);
        dots = Ui.place(this, new FrameLayout(act), 0, 770, 1920, 30);
        play.setNextFocusRightId(add.getId());
        add.setNextFocusLeftId(play.getId());
        play.setNextFocusUpId(home.tabId());
        add.setNextFocusUpId(home.tabId());
        play.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { home.play(items.get(index)); }
        });
        add.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                Repo.toggleMyList(items.get(index).id);
                paintAdd();
                home.refreshRows();
            }
        });
        play.setOnKeyListener(new OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent e) {
                if (code != KeyEvent.KEYCODE_DPAD_LEFT) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN) show(index - 1);
                return true;
            }
        });
        add.setOnKeyListener(new OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent e) {
                if (code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN) show(index + 1);
                return true;
            }
        });
        show(0);
    }

    private ImageView slide(float x, float y) {
        FrameLayout frame = new FrameLayout(home.act);
        frame.setBackground(Ui.box(Ui.WHITE, 52, 0, 0));
        ImageView image = new ImageView(home.act);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(Ui.box(0xff1c1c1c, 47, 0, 0));
        Ui.round(image, 47);
        Ui.place(frame, image, 5, 5, 1276, 718);
        Ui.place(this, frame, x, y, 1286, 728);
        return image;
    }

    private Models.Title at(int i) { return items.get((i % items.size() + items.size()) % items.size()); }

    private void show(int i) {
        // Desliza las tres imágenes en el sentido del cambio.
        int direction = !isShown() || items.size() < 2 ? 0 : i > index ? 1 : -1;
        if (direction != 0) {
            for (ImageView image : new ImageView[]{left, center, right}) {
                View frame = (View) image.getParent();
                frame.setTranslationX(direction * Ui.u(1340));
                Anim.to(frame, 0, 0, 1, 1, 420, null);
            }
        }
        index = (i % items.size() + items.size()) % items.size();
        Images.into(left, at(index - 1).bannerImage(), Ui.u(1280));
        Images.into(center, at(index).bannerImage(), Ui.u(1280));
        Images.into(right, at(index + 1).bannerImage(), Ui.u(1280));
        ((View) left.getParent()).setVisibility(items.size() > 1 ? VISIBLE : GONE);
        ((View) right.getParent()).setVisibility(items.size() > 1 ? VISIBLE : GONE);
        fallback.setText(at(index).bannerImage().length() == 0 ? at(index).title : "");
        dots.removeAllViews();
        float x = 960 - items.size() * 10;
        for (int d = 0; d < items.size(); d++) {
            View dot = new View(home.act);
            dot.setBackground(Ui.box(d == index ? Ui.ORANGE : Ui.BLUE, 20, 0, 0));
            float size = d == index ? 19 : 14;
            Ui.place(dots, dot, x + d * 20 + (20 - size) / 2, (20 - size) / 2, size, size);
        }
        paintAdd();
    }

    void paintAdd() {
        add.setIcon(Repo.myList.contains(items.get(index).id) ? R.drawable.ic_check : R.drawable.ic_plus);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Bg.main.removeCallbacks(rotate);
        Bg.main.postDelayed(rotate, 8000);
    }

    @Override protected void onDetachedFromWindow() {
        Bg.main.removeCallbacks(rotate);
        super.onDetachedFromWindow();
    }
}
