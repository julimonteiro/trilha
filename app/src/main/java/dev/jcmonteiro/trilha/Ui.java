package dev.jcmonteiro.trilha;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.*;

/** The few building blocks both screens share. */
final class Ui {
    static final int BG = 0xFF0A0A0B, SURFACE = 0xFF1C1C1E, LINE = 0xFF2C2C2E, BLUE = 0xFF3D6FF0,
            GOLD = 0xFFE8A317, WHITE = 0xFFFFFFFF, GRAY = 0xFF98989F, NAVY = 0xFF12224F;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static void press(View v, GradientDrawable shape) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), shape, null));
    }

    static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create(Typeface.DEFAULT, 800, false));
        return t;
    }

    static ImageView icon(Context c, int res, int tint) {
        ImageView i = new ImageView(c);
        i.setImageResource(res);
        if (tint != 0) i.setImageTintList(ColorStateList.valueOf(tint));
        return i;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(Context c, float w, float h) {
        return new LinearLayout.LayoutParams(w < 0 ? (int) w : dp(c, w), h < 0 ? (int) h : dp(c, h));
    }
}
