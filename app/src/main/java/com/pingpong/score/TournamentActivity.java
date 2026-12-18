package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Random;

/** Suivi du tournoi : matchs à jouer, poules, classements et tableau final. */
public class TournamentActivity extends Activity {

    private static final int REQ_PLAY = 1;

    private TournamentStore store;
    private Tournament tournament;
    private LinearLayout content;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new TournamentStore(this);
        scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        content.setPadding(pad, pad, pad, pad);
        scroll.addView(content);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        tournament = store.load();
        if (tournament == null) {
            finish();
            return;
        }
        render();
    }

    // ---------- Jouer un match ----------

    private void play(Tournament.TMatch m) {
        Match match = new Match(tournament.name(m.p1), tournament.name(m.p2),
                tournament.bestOfFor(m), tournament.pointsToWin, tournament.winByTwo,
                tournament.sideSwitchAt, new Random().nextInt(2));
        // Participants qui sont des équipes enregistrées : match en relais
        TeamStore teams = new TeamStore(this);
        Team ta = teams.find(tournament.name(m.p1)), tb = teams.find(tournament.name(m.p2));
        if (ta != null && tb != null) match.withRosters(ta.members, tb.members);
        Intent i = new Intent(this, MatchActivity.class);
        i.putExtra(MatchActivity.EXTRA_MATCH, match);
        i.putExtra(MatchActivity.EXTRA_TOURNAMENT_MATCH, m.id);
        i.putExtra(MatchActivity.EXTRA_LABEL, label(m));
        startActivityForResult(i, REQ_PLAY);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PLAY || resultCode != RESULT_OK || data == null) return;
        Tournament t = store.load();
        if (t == null) return;
        int id = data.getIntExtra(MatchActivity.EXTRA_TOURNAMENT_MATCH, -1);
        Match m;
        if (Build.VERSION.SDK_INT >= 33) {
            m = data.getSerializableExtra(MatchActivity.EXTRA_MATCH, Match.class);
        } else {
            m = (Match) data.getSerializableExtra(MatchActivity.EXTRA_MATCH);
        }
        Tournament.TMatch tm = t.match(id);
        if (m == null || tm == null || !m.isMatchOver()) return;

        // Dans le Match, le joueur A est p1 et le joueur B est p2
        List<int[]> games = m.finishedGames();
        int[][] scores = new int[games.size()][];
        for (int i = 0; i < games.size(); i++) scores[i] = games.get(i).clone();
        int winner = m.matchWinner() == Match.A ? tm.p1 : tm.p2;
        t.recordResult(id, winner, m.games(Match.A), m.games(Match.B), scores);
        store.save(t);
    }

    // ---------- Affichage ----------

    /** Onglet affiché : numéro de poule, ou TAB_BRACKET pour le tableau final. */
    private static final int TAB_BRACKET = -1;
    private Integer tab = null;
    private boolean hadBracket = false;

    private void render() {
        Tournament t = tournament;
        content.removeAllViews();
        content.addView(Ui.header(this, t.name));

        int pools = t.pools.size();
        String phase = t.qualifiersPerPool() * pools == 2 ? "finale"
                : t.qualifiersPerPool() * pools == 4 ? "demi-finales" : "quarts de finale";
        TextView sub = Ui.text(this, t.players.size() + " joueurs  ·  "
                + (pools == 1 ? "1 poule" : pools + " poules") + "  ·  " + phase
                + "  ·  manches en " + t.pointsToWin, 13, R.color.muted, false);
        sub.setPadding(Ui.dp(this, 58), 0, 0, 0);
        content.addView(sub);

        // Progression
        LinearLayout progRow = new LinearLayout(this);
        progRow.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 6));
        TextView phaseLabel = Ui.text(this, t.isFinished() ? "Terminé"
                : t.rounds() == null ? "Poules" : "Tableau final", 12, R.color.muted, false);
        progRow.addView(phaseLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        progRow.addView(Ui.text(this, t.playedMatches() + " / " + t.totalMatches() + " matchs",
                12, R.color.muted, false));
        content.addView(progRow);
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setProgressDrawable(getDrawable(R.drawable.progress_track));
        bar.setMax(Math.max(1, t.totalMatches()));
        bar.setProgress(t.playedMatches());
        content.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 6)));

        // Champion, ou prochain match
        List<Tournament.TMatch> ready = t.readyMatches();
        if (t.isFinished()) {
            content.addView(championCard(t));
        } else if (!ready.isEmpty()) {
            content.addView(nextMatchCard(ready.get(0)));
            if (ready.size() > 1) {
                StringBuilder next = new StringBuilder("Ensuite : ");
                for (int i = 1; i < Math.min(ready.size(), 4); i++) {
                    Tournament.TMatch m = ready.get(i);
                    if (i > 1) next.append(",  ");
                    next.append(t.name(m.p1)).append(" – ").append(t.name(m.p2));
                }
                if (ready.size() > 4) next.append("…");
                TextView nx = Ui.text(this, next.toString(), 13, R.color.muted, false);
                nx.setPadding(0, Ui.dp(this, 8), 0, 0);
                content.addView(nx);
            }
        }

        // Onglets : poules + tableau (on bascule sur le tableau dès qu'il est créé)
        if (tab == null) tab = t.rounds() != null ? TAB_BRACKET : 0;
        else if (t.rounds() != null && !hadBracket) tab = TAB_BRACKET;
        hadBracket = t.rounds() != null;
        if (tab != TAB_BRACKET && tab >= pools) tab = 0;
        String[] labels = new String[pools + 1];
        for (int p = 0; p < pools; p++) {
            labels[p] = pools == 1 ? "Poule" : (pools <= 3 ? "Poule " : "") + Tournament.poolLetter(p);
        }
        labels[pools] = "Tableau";
        LinearLayout tabs = new LinearLayout(this);
        tabs.setBackgroundResource(R.drawable.seg_bg);
        tabs.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = Ui.dp(this, 20);
        tlp.bottomMargin = Ui.dp(this, 12);
        content.addView(tabs, tlp);
        TextView[] segs = Ui.segments(this, tabs, labels, true, i -> {
            tab = i == pools ? TAB_BRACKET : i;
            render();
        });
        for (TextView sg : segs) {
            sg.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
            sg.setTag(getColor(R.color.muted));
        }
        Ui.select(this, segs, tab == TAB_BRACKET ? pools : tab, true);

        if (tab == TAB_BRACKET) {
            renderBracket(t);
        } else {
            content.addView(standingsCard(tab));
            TextView res = Ui.section(this, "Matchs de la poule");
            res.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            content.addView(res);
            LinearLayout mc = Ui.card(this);
            for (Tournament.TMatch m : t.poolMatches(tab)) mc.addView(matchRow(m));
            content.addView(mc);
        }

        TextView hint = Ui.text(this, "Touche un match joué pour voir ou effacer son résultat.",
                13, R.color.muted, false);
        hint.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        content.addView(hint);

        Button end = Ui.button(this, t.isFinished() ? "Fermer le tournoi"
                : "Abandonner le tournoi");
        end.setTextColor(getColor(t.isFinished() ? R.color.text : R.color.bad));
        end.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(t.isFinished()
                        ? "Fermer ce tournoi ? Les matchs restent dans l'historique."
                        : "Abandonner le tournoi en cours ? Le tableau et les poules seront perdus "
                        + "(les matchs joués restent dans l'historique).")
                .setPositiveButton(t.isFinished() ? "Fermer" : "Abandonner", (d, i) -> {
                    store.clear();
                    finish();
                })
                .setNegativeButton("Annuler", null)
                .show());
        content.addView(end);
    }

    private void renderBracket(Tournament t) {
        List<List<Tournament.TMatch>> rounds = t.rounds();
        if (rounds == null) {
            TextView wait = Ui.text(this, "Le tableau sera créé automatiquement à la fin des poules : "
                    + (t.pools.size() == 1 ? "les " + t.qualifiersPerPool() + " premiers"
                    : "les " + t.qualifiersPerPool() + " premiers de chaque poule")
                    + " se qualifient.", 15, R.color.muted, false);
            content.addView(wait);
            return;
        }
        for (List<Tournament.TMatch> round : rounds) {
            TextView rt = Ui.section(this, Tournament.roundName(round.size()));
            rt.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
            content.addView(rt);
            LinearLayout card = Ui.card(this);
            for (Tournament.TMatch m : round) card.addView(matchRow(m));
            content.addView(card);
        }
    }

    private View championCard(Tournament t) {
        LinearLayout champ = Ui.card(this);
        champ.setBackgroundResource(R.drawable.btn_primary);
        champ.setGravity(Gravity.CENTER);
        champ.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20));
        ((LinearLayout.LayoutParams) champ.getLayoutParams()).topMargin = Ui.dp(this, 18);
        android.widget.ImageView cup = new android.widget.ImageView(this);
        cup.setImageResource(R.drawable.ic_trophy);
        cup.setColorFilter(getColor(R.color.on_accent));
        champ.addView(cup, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        TextView w = Ui.text(this, t.name(t.champion()), 34, R.color.on_accent, false);
        w.setTypeface(Ui.condensed(this));
        w.setGravity(Gravity.CENTER);
        champ.addView(w);
        champ.addView(Ui.text(this, "remporte le tournoi !", 16, R.color.on_accent, true));
        return champ;
    }

    private View nextMatchCard(Tournament.TMatch m) {
        LinearLayout c = Ui.card(this);
        c.setBackgroundResource(R.drawable.btn_primary);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        ((LinearLayout.LayoutParams) c.getLayoutParams()).topMargin = Ui.dp(this, 18);

        int bo = tournament.bestOfFor(m);
        TextView top = Ui.text(this, ("Prochain match  ·  " + label(m) + "  ·  " + bo
                + (bo == 1 ? " manche" : " manches")).toUpperCase(java.util.Locale.FRANCE),
                12, R.color.on_accent, true);
        top.setLetterSpacing(0.06f);
        c.addView(top);

        LinearLayout names = new LinearLayout(this);
        names.setGravity(Gravity.CENTER_VERTICAL);
        names.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 12));
        TextView a = Ui.text(this, tournament.name(m.p1), 30, R.color.on_accent, false);
        a.setTypeface(Ui.condensed(this));
        a.setSingleLine(true);
        TextView vs = Ui.text(this, "contre", 16, R.color.on_accent, false);
        vs.setAlpha(0.6f);
        vs.setGravity(Gravity.CENTER);
        TextView b = Ui.text(this, tournament.name(m.p2), 30, R.color.on_accent, false);
        b.setTypeface(Ui.condensed(this));
        b.setSingleLine(true);
        b.setGravity(Gravity.END);
        names.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        names.addView(vs, new LinearLayout.LayoutParams(Ui.dp(this, 64), -2));
        names.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        c.addView(names);

        TextView go = Ui.text(this, "▶  Lancer le match", 16, R.color.accent, true);
        go.setGravity(Gravity.CENTER);
        go.setBackgroundResource(R.drawable.pill_dark);
        go.setClickable(true);
        go.setFocusable(true);
        go.setOnClickListener(v -> play(m));
        c.addView(go, new LinearLayout.LayoutParams(-1, Ui.dp(this, 48)));
        return c;
    }

    private String label(Tournament.TMatch m) {
        if (m.isPool()) {
            return tournament.pools.size() == 1 ? "Poule"
                    : "Poule " + Tournament.poolLetter(m.pool);
        }
        String r = Tournament.roundName(tournament.rounds().get(m.round).size());
        if (r.equals("Demi-finales")) return "Demi-finale";
        if (r.equals("Quarts de finale")) return "Quart de finale";
        return r;
    }

    private View readyCard(Tournament.TMatch m) {
        LinearLayout c = Ui.card(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, label(m) + "  ·  " + tournament.bestOfFor(m)
                + (tournament.bestOfFor(m) == 1 ? " manche" : " manches"), 13, R.color.muted, false));
        texts.addView(Ui.text(this, tournament.name(m.p1) + "  vs  " + tournament.name(m.p2),
                18, R.color.text, true));
        c.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        Button go = Ui.button(this, "▶ Jouer");
        go.setBackgroundResource(R.drawable.btn_primary);
        go.setTextColor(0xFF101418);
        go.setOnClickListener(v -> play(m));
        c.addView(go);
        c.setOnClickListener(v -> play(m));
        return c;
    }

    /** Ligne "Ali  2 – 1  Ben", ou "Ali  –  Ben" si pas encore joué. */
    private View matchRow(Tournament.TMatch m) {
        Tournament t = tournament;
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));

        boolean w1 = m.isDone() && m.winner == m.p1;
        boolean w2 = m.isDone() && m.winner == m.p2;
        TextView a = Ui.text(this, t.name(m.p1), 16, m.p1 < 0 ? R.color.muted : R.color.text, w1);
        a.setGravity(Gravity.END);
        a.setSingleLine(true);
        String mid = m.isDone() ? m.g1 + " – " + m.g2 : "–";
        TextView s = Ui.text(this, mid, 16, m.isDone() ? R.color.accent : R.color.muted, true);
        s.setGravity(Gravity.CENTER);
        TextView b = Ui.text(this, t.name(m.p2), 16, m.p2 < 0 ? R.color.muted : R.color.text, w2);
        b.setSingleLine(true);
        line.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        line.addView(s, new LinearLayout.LayoutParams(Ui.dp(this, 70), -2));
        line.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));

        if (m.isReady()) {
            line.setOnClickListener(v -> play(m));
        } else if (m.isDone()) {
            line.setOnClickListener(v -> resultDialog(m));
        }
        return line;
    }

    private void resultDialog(Tournament.TMatch m) {
        StringBuilder sb = new StringBuilder();
        for (int[] g : m.scores) {
            if (sb.length() > 0) sb.append("   ");
            sb.append(g[0]).append("-").append(g[1]);
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(tournament.name(m.p1) + " – " + tournament.name(m.p2))
                .setMessage("Vainqueur : " + tournament.name(m.winner) + "\n" + sb
                        + (tournament.canClear(m.id) ? ""
                        : "\n\nCe résultat ne peut plus être effacé : la suite du tournoi a déjà été jouée."))
                .setNegativeButton("Fermer", null);
        if (tournament.canClear(m.id)) {
            b.setPositiveButton("Effacer le résultat", (d, i) -> {
                tournament.clearResult(m.id);
                store.save(tournament);
                render();
            });
        }
        b.show();
    }

    private View standingsCard(int pool) {
        Tournament t = tournament;
        LinearLayout c = Ui.card(this);
        c.addView(standingsRow(true, -1, "Joueur", "J", "V", "±M", false, 0));
        List<Tournament.Row> rows = t.standings(pool);
        boolean started = false;
        for (Tournament.Row r : rows) if (r.played > 0) started = true;
        for (int i = 0; i < rows.size(); i++) {
            Tournament.Row r = rows.get(i);
            boolean qualified = started && i < t.qualifiersPerPool();
            if (i > 0) {
                View sep = new View(this);
                boolean cut = i == t.qualifiersPerPool();
                if (cut) sep.setBackgroundResource(R.drawable.qualif_line);
                else sep.setBackgroundColor(getColor(R.color.line));
                sep.setLayerType(View.LAYER_TYPE_SOFTWARE, null);   // pointillés
                c.addView(sep, new LinearLayout.LayoutParams(-1, Ui.dp(this, cut ? 3 : 1)));
            }
            String diff = (r.gameDiff() > 0 ? "+" : "") + r.gameDiff();
            c.addView(standingsRow(false, i + 1, t.name(r.player), String.valueOf(r.played),
                    String.valueOf(r.wins), diff, qualified, r.gameDiff()));
        }
        return c;
    }

    private View standingsRow(boolean header, int rank, String name, String j, String v,
                              String diff, boolean qualified, int diffValue) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(Ui.dp(this, header ? 28 : 46));
        int size = header ? 11 : 16;
        int color = header ? R.color.muted : R.color.text;

        TextView rk = Ui.text(this, rank > 0 ? String.valueOf(rank) : "", header ? 11 : 12,
                qualified ? R.color.on_accent : R.color.muted, true);
        rk.setGravity(Gravity.CENTER);
        if (qualified) rk.setBackgroundResource(R.drawable.pill_accent);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22));
        rlp.setMarginEnd(Ui.dp(this, 10));
        line.addView(rk, rlp);

        TextView n = Ui.text(this, header ? name.toUpperCase(java.util.Locale.FRANCE) : name,
                size, color, !header && qualified);
        n.setSingleLine(true);
        if (header) n.setLetterSpacing(0.06f);
        line.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));

        String[] cols = {j, v, diff};
        for (int k = 0; k < cols.length; k++) {
            int col = color;
            if (!header && k == 0) col = R.color.muted;
            if (!header && k == 2) col = diffValue > 0 ? R.color.good
                    : diffValue < 0 ? R.color.bad : R.color.muted;
            TextView tv = Ui.text(this, cols[k], size, col, !header && k == 1);
            tv.setGravity(Gravity.END);
            line.addView(tv, new LinearLayout.LayoutParams(Ui.dp(this, k == 2 ? 46 : 36), -2));
        }
        return line;
    }
}
