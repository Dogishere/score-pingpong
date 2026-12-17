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

    private void render() {
        Tournament t = tournament;
        content.removeAllViews();
        content.addView(Ui.header(this, t.name));

        TextView progress = Ui.text(this, t.playedMatches() + " / " + t.totalMatches()
                + " matchs joués  ·  manches en " + t.pointsToWin + " pts", 14, R.color.muted, false);
        progress.setPadding(0, Ui.dp(this, 8), 0, 0);
        content.addView(progress);

        // Champion
        if (t.isFinished()) {
            LinearLayout champ = Ui.card(this);
            champ.setGravity(Gravity.CENTER);
            champ.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20));
            ((LinearLayout.LayoutParams) champ.getLayoutParams()).topMargin = Ui.dp(this, 16);
            champ.addView(Ui.text(this, "🏆", 48, R.color.text, false));
            TextView w = Ui.text(this, t.name(t.champion()), 28, R.color.accent, true);
            w.setGravity(Gravity.CENTER);
            champ.addView(w);
            champ.addView(Ui.text(this, "remporte le tournoi !", 16, R.color.text, false));
            content.addView(champ);
        }

        // Matchs à jouer
        List<Tournament.TMatch> ready = t.readyMatches();
        if (!ready.isEmpty()) {
            content.addView(Ui.section(this, "À jouer maintenant"));
            for (Tournament.TMatch m : ready) content.addView(readyCard(m));
        }

        // Tableau final
        List<List<Tournament.TMatch>> rounds = t.rounds();
        content.addView(Ui.section(this, "Tableau final"));
        if (rounds == null) {
            TextView wait = Ui.text(this, "Il sera créé automatiquement à la fin des poules : "
                    + (t.pools.size() == 1 ? "les " + t.qualifiersPerPool() + " premiers"
                    : "les " + t.qualifiersPerPool() + " premiers de chaque poule")
                    + " se qualifient.", 15, R.color.muted, false);
            content.addView(wait);
        } else {
            for (List<Tournament.TMatch> round : rounds) {
                TextView rt = Ui.text(this, Tournament.roundName(round.size()), 16, R.color.text, true);
                rt.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
                content.addView(rt);
                LinearLayout card = Ui.card(this);
                for (Tournament.TMatch m : round) card.addView(matchRow(m));
                content.addView(card);
            }
        }

        // Poules
        for (int p = 0; p < t.pools.size(); p++) {
            content.addView(Ui.section(this, t.pools.size() == 1 ? "Poule"
                    : "Poule " + Tournament.poolLetter(p)));
            content.addView(standingsCard(p));
            LinearLayout matches = Ui.card(this);
            for (Tournament.TMatch m : t.poolMatches(p)) matches.addView(matchRow(m));
            content.addView(matches);
        }

        TextView hint = Ui.text(this, "Touche un match joué pour effacer son résultat.",
                13, R.color.muted, false);
        hint.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 16));
        content.addView(hint);

        Button end = Ui.button(this, t.isFinished() ? "Terminer et créer un nouveau tournoi"
                : "Abandonner le tournoi");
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
        c.addView(standingsRow(true, "", "Joueur", "J", "V", "D", "±M", false));
        List<Tournament.Row> rows = t.standings(pool);
        boolean started = false;
        for (Tournament.Row r : rows) if (r.played > 0) started = true;
        for (int i = 0; i < rows.size(); i++) {
            Tournament.Row r = rows.get(i);
            boolean qualified = started && i < t.qualifiersPerPool();
            String diff = (r.gameDiff() > 0 ? "+" : "") + r.gameDiff();
            c.addView(standingsRow(false, String.valueOf(i + 1), t.name(r.player),
                    String.valueOf(r.played), String.valueOf(r.wins), String.valueOf(r.losses),
                    diff, qualified));
        }
        return c;
    }

    private View standingsRow(boolean header, String rank, String name, String j, String v,
                              String d, String diff, boolean qualified) {
        LinearLayout line = new LinearLayout(this);
        line.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        int color = header ? R.color.muted : (qualified ? R.color.accent : R.color.text);
        int size = header ? 13 : 16;
        TextView rk = Ui.text(this, rank, size, color, true);
        line.addView(rk, new LinearLayout.LayoutParams(Ui.dp(this, 26), -2));
        TextView n = Ui.text(this, name, size, color, !header);
        n.setSingleLine(true);
        line.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        for (String s : new String[]{j, v, d, diff}) {
            TextView t = Ui.text(this, s, size, color, false);
            t.setGravity(Gravity.END);
            line.addView(t, new LinearLayout.LayoutParams(Ui.dp(this, 42), -2));
        }
        return line;
    }
}
