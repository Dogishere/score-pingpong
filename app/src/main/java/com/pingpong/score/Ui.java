package com.pingpong.score;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Petits outils pour construire les écrans en code, dans le style de l'app. */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Context c, String s, int sp, int colorRes, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(c.getColor(colorRes));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView section(Context c, String title) {
        TextView t = text(c, title.toUpperCase(Locale.FRANCE), 14, R.color.muted, false);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(c, 22), 0, dp(c, 8));
        return t;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundResource(R.drawable.btn_bg);
        l.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(c, 8);
        l.setLayoutParams(lp);
        return l;
    }

    public static Button button(Context c, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(c.getColor(R.color.text));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setBackgroundResource(R.drawable.btn_bg);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(c, 44)));
        return b;
    }

    public static Button primaryButton(Context c, String label) {
        Button b = button(c, label);
        b.setBackgroundResource(R.drawable.btn_primary);
        b.setTextColor(0xFF101418);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(c, 56));
        lp.topMargin = dp(c, 20);
        b.setLayoutParams(lp);
        return b;
    }

    /** En-tête avec bouton retour et titre. */
    public static LinearLayout header(android.app.Activity a, String title) {
        LinearLayout h = new LinearLayout(a);
        h.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageButton back = new android.widget.ImageButton(a);
        back.setImageResource(R.drawable.ic_back);
        back.setBackgroundResource(R.drawable.btn_bg);
        back.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        back.setContentDescription("Retour");
        back.setOnClickListener(v -> a.onBackPressed());
        h.addView(back, new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));
        TextView t = text(a, title, 28, R.color.text, false);
        t.setTypeface(condensed(a));
        t.setPadding(dp(a, 14), 0, 0, 0);
        t.setSingleLine(true);
        h.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        return h;
    }

    /** Police des chiffres façon tableau d'affichage. */
    public static android.graphics.Typeface condensed(Context c) {
        return c.getResources().getFont(R.font.barlow_condensed_bold);
    }

    /**
     * Remplit un groupe de segments (boutons côte à côte, un seul choisi).
     * @param fill vrai : les segments se partagent toute la largeur.
     */
    public static TextView[] segments(Context c, LinearLayout group, String[] labels, boolean fill,
                                      java.util.function.IntConsumer onPick) {
        group.removeAllViews();
        TextView[] segs = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = new TextView(c);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, fill ? 17 : 13);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setSingleLine(true);
            t.setClickable(true);
            t.setFocusable(true);
            int h = dp(c, fill ? 44 : 36);
            LinearLayout.LayoutParams lp = fill
                    ? new LinearLayout.LayoutParams(0, h, 1f)
                    : new LinearLayout.LayoutParams(-2, h);
            if (i > 0) lp.setMarginStart(dp(c, fill ? 6 : 4));
            if (!fill) t.setPadding(dp(c, 10), 0, dp(c, 10), 0);
            t.setOnClickListener(v -> onPick.accept(idx));
            group.addView(t, lp);
            segs[i] = t;
        }
        return segs;
    }

    /** Met en avant le segment choisi (jaune, ou gris si neutral). */
    public static void select(Context c, TextView[] segs, int idx, boolean neutral) {
        for (int i = 0; i < segs.length; i++) {
            boolean on = i == idx;
            segs[i].setBackgroundResource(on
                    ? (neutral ? R.drawable.seg_on_neutral : R.drawable.seg_on) : 0);
            segs[i].setSelected(on);
            if (on) {
                segs[i].setTextColor(c.getColor(neutral ? R.color.text : R.color.on_accent));
            } else if (segs[i].getTag() instanceof Integer) {
                segs[i].setTextColor((Integer) segs[i].getTag());
            } else {
                segs[i].setTextColor(c.getColor(R.color.text));
            }
        }
    }
}
