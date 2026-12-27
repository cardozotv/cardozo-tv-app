package com.cardozotv.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Medidas, colores, tipografía y componentes. Las medidas son las del diseño de 1920 × 1080. */
final class Ui {
    static final int BLUE = 0xff103f79;
    static final int ORANGE = 0xfff3b229;
    static final int WHITE = 0xffffffff;
    static final int BLACK = 0xff000000;
    static final int GRAY = 0xff737373;
    static final int SOFT = 0xffa0a0a0;

    static final int REGULAR = 0, MEDIUM = 1, SEMIBOLD = 2, BOLD = 3;

    private static float k = 1f;
    private static Typeface[] fonts;

    static void init(Context c) {
        int w = c.getResources().getDisplayMetrics().widthPixels;
        int h = c.getResources().getDisplayMetrics().heightPixels;
        k = Math.min(w / 1920f, h / 1080f);
        String[] names = {"Regular", "Medium", "SemiBold", "Bold"};
        fonts = new Typeface[names.length];
        for (int i = 0; i < names.length; i++) {
            fonts[i] = Typeface.createFromAsset(c.getAssets(), "fonts/Poppins-" + names[i] + ".ttf");
        }
    }

    static int u(float design) { return Math.round(design * k); }

    static <T extends View> T place(ViewGroup parent, T v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                w < 0 ? (int) w : u(w), h < 0 ? (int) h : u(h));
        p.leftMargin = u(x);
        p.topMargin = u(y);
        parent.addView(v, p);
        return v;
    }

    static TextView text(Context c, String s, float size, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(0, u(size));
        t.setTextColor(color);
        t.setTypeface(fonts[weight]);
        t.setIncludeFontPadding(false);
        return t;
    }

    static Typeface font(int weight) { return fonts[weight]; }

    static GradientDrawable box(int fill, float radius, int stroke, float strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(u(radius));
        if (strokeWidth > 0) d.setStroke(u(strokeWidth), stroke);
        return d;
    }

    static void round(View v, final float radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), u(radius));
            }
        });
        v.setClipToOutline(true);
    }

    static Drawable icon(Context c, int res, int color, float size) {
        Drawable d = c.getResources().getDrawable(res).mutate();
        d.setTint(color);
        d.setBounds(0, 0, u(size), u(size));
        return d;
    }

    static ImageView iconView(Context c, int res, int color) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        return v;
    }

    /** Botón: azul con texto blanco; con foco, naranja con texto negro. */
    static final class Button extends LinearLayout {
        private final ImageView image;
        final TextView label;
        private final int idle;
        private boolean selectedLook;
        /** Se ve siempre como enfocado (botón central del reproductor). */
        boolean alwaysOn;

        Button(Context c, String text, int iconRes, float textSize, float iconSize, int idleColor) {
            super(c);
            idle = idleColor;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            if (iconRes != 0) {
                image = iconView(c, iconRes, WHITE);
                LayoutParams p = new LayoutParams(u(iconSize), u(iconSize));
                p.rightMargin = text.length() > 0 ? u(8) : 0;
                addView(image, p);
            } else {
                image = null;
            }
            label = text(c, text, textSize, WHITE, MEDIUM);
            label.setSingleLine(true);
            if (text.length() > 0) addView(label);
            paint();
        }

        void setIcon(int res) { if (image != null) image.setImageResource(res); }

        /** Pestaña activa: sin foco queda marcada con un borde naranja. */
        void setActive(boolean active) {
            selectedLook = active;
            paint();
        }

        @Override protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect rect) {
            super.onFocusChanged(focused, direction, rect);
            paint();
        }

        private void paint() {
            boolean on = isFocused() || alwaysOn;
            setBackground(box(on ? ORANGE : idle, 100, ORANGE, !on && selectedLook ? 5 : 0));
            label.setTextColor(on ? BLACK : WHITE);
            if (image != null) image.setImageTintList(ColorStateList.valueOf(on ? BLACK : WHITE));
        }
    }

    private Ui() { }
}
