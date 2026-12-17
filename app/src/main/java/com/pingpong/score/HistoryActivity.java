package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Historique des matchs, statistiques par joueur et face-à-face. */
public class HistoryActivity extends Activity {

    private HistoryStore store;
    private LinearLayout content;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("EEE d MMM yyyy, HH:mm", Locale.FRANCE);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new HistoryStore(this);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        content.setPadding(pad, pad, pad, pad);
        scroll.addView(content);
        setContentView(scroll);

        render();
    }

    private void render() {
        content.removeAllViews();
        List<MatchRecord> records = store.load();
        Stats stats = new Stats(records);

        // En-tête
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = smallButton("←");
        back.setOnClickListener(v -> finish());
        header.addView(back);
        TextView title = text("Historique", 26, R.color.text, true);
        title.setPadding(dp(14), 0, 0, 0);
        header.addView(title);
        content.addView(header);

        if (records.isEmpty()) {
            TextView empty = text("Aucun match terminé pour l'instant.\n"
                    + "Les matchs s'enregistrent automatiquement à la fin.", 16, R.color.muted, false);
            empty.setPadding(0, dp(32), 0, 0);
            content.addView(empty);
            return;
        }

        // Classement des joueurs
        section("Joueurs");
        LinearLayout table = card();
        table.addView(row(true, "Joueur", "J", "V", "D", "%"));
        for (Stats.Player p : stats.players) {
            table.addView(row(false, p.name, String.valueOf(p.played), String.valueOf(p.wins),
                    String.valueOf(p.losses()), p.percent() + "%"));
        }
        content.addView(table);

        // Face-à-face
        if (!stats.headToHeads.isEmpty()) {
            section("Face-à-face");
            LinearLayout h2h = card();
            for (Stats.HeadToHead h : stats.headToHeads) {
                LinearLayout line = new LinearLayout(this);
                line.setPadding(0, dp(6), 0, dp(6));
                line.setGravity(Gravity.CENTER_VERTICAL);
                TextView n1 = text(h.name1, 16, R.color.text, h.wins1 > h.wins2);
                n1.setGravity(Gravity.END);
                TextView score = text(h.wins1 + "  –  " + h.wins2, 18, R.color.accent, true);
                score.setGravity(Gravity.CENTER);
                TextView n2 = text(h.name2, 16, R.color.text, h.wins2 > h.wins1);
                line.addView(n1, new LinearLayout.LayoutParams(0, -2, 1f));
                line.addView(score, new LinearLayout.LayoutParams(dp(90), -2));
                line.addView(n2, new LinearLayout.LayoutParams(0, -2, 1f));
                h2h.addView(line);
            }
            content.addView(h2h);
        }

        // Liste des matchs
        section("Matchs (" + records.size() + ")");
        for (MatchRecord r : records) content.addView(matchCard(r));

        TextView hint = text("Appui long sur un match pour le supprimer.", 13, R.color.muted, false);
        hint.setPadding(0, dp(4), 0, dp(16));
        content.addView(hint);

        Button clear = smallButton("Tout effacer");
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Effacer tout l'historique et les statistiques ?")
                .setPositiveButton("Effacer", (d, i) -> {
                    store.clear();
                    render();
                })
                .setNegativeButton("Annuler", null)
                .show());
        content.addView(clear);
    }

    private View matchCard(MatchRecord r) {
        LinearLayout c = card();
        c.setLongClickable(true);

        TextView date = text(capitalize(dateFormat.format(new Date(r.id)))
                + "  ·  " + duration(r.durationMs()), 13, R.color.muted, false);
        c.addView(date);

        LinearLayout players = new LinearLayout(this);
        players.setPadding(0, dp(6), 0, dp(4));
        TextView a = text((r.winner == Match.A ? "🏆 " : "") + r.nameA, 18, R.color.text,
                r.winner == Match.A);
        TextView res = text(r.bestOf > 1 ? r.gamesA + " – " + r.gamesB : "", 18,
                R.color.accent, true);
        res.setGravity(Gravity.CENTER);
        TextView b = text((r.winner == Match.B ? "🏆 " : "") + r.nameB, 18, R.color.text,
                r.winner == Match.B);
        b.setGravity(Gravity.END);
        players.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        players.addView(res, new LinearLayout.LayoutParams(dp(70), -2));
        players.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        c.addView(players);

        StringBuilder sets = new StringBuilder();
        for (int[] g : r.scores) {
            if (sets.length() > 0) sets.append("   ");
            sets.append(g[0]).append("-").append(g[1]);
        }
        sets.append("   ·   manches en ").append(r.pointsToWin).append(" pts");
        c.addView(text(sets.toString(), 14, R.color.muted, false));

        c.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setMessage("Supprimer ce match (" + r.nameA + " – " + r.nameB + ") ?")
                    .setPositiveButton("Supprimer", (d, i) -> {
                        store.remove(r.id);
                        render();
                    })
                    .setNegativeButton("Annuler", null)
                    .show();
            return true;
        });
        return c;
    }

    // ---------- Petits outils d'affichage ----------

    private LinearLayout row(boolean header, String name, String j, String v, String d, String pct) {
        LinearLayout line = new LinearLayout(this);
        line.setPadding(0, dp(5), 0, dp(5));
        int color = header ? R.color.muted : R.color.text;
        int size = header ? 13 : 16;
        TextView n = text(name, size, color, !header);
        n.setSingleLine(true);
        line.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        for (String s : new String[]{j, v, d, pct}) {
            TextView t = text(s, size, color, false);
            t.setGravity(Gravity.END);
            line.addView(t, new LinearLayout.LayoutParams(dp(50), -2));
        }
        return line;
    }

    private void section(String title) {
        TextView t = text(title.toUpperCase(Locale.FRANCE), 14, R.color.muted, false);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(24), 0, dp(8));
        content.addView(t);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(R.drawable.btn_bg);
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView text(String s, int sp, int colorRes, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(getColor(colorRes));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button smallButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(getColor(R.color.text));
        b.setBackgroundResource(R.drawable.btn_bg);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(16), 0, dp(16), 0);
        b.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(44)));
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String duration(long ms) {
        long min = Math.round(ms / 60000.0);
        if (min < 1) return "moins d'1 min";
        if (min < 60) return min + " min";
        return (min / 60) + " h " + String.format(Locale.FRANCE, "%02d", min % 60);
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
