package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Random;

/** Écran de comptage : on touche la moitié d'un joueur pour lui donner le point. */
public class MatchActivity extends Activity {

    public static final String EXTRA_MATCH = "match";

    private Match match;
    private View halfA, halfB;
    private TextView nameA, nameB, gamesA, gamesB, pointsA, pointsB;
    private TextView serveA, serveB, flagA, flagB, status, history;
    private View undo;
    private AlertDialog endDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_match);
        // L'écran reste allumé pendant le match
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Bundle src = savedInstanceState != null ? savedInstanceState : getIntent().getExtras();
        match = src == null ? null : readMatch(src);
        if (match == null) {
            finish();
            return;
        }

        halfA = findViewById(R.id.halfA);
        halfB = findViewById(R.id.halfB);
        nameA = findViewById(R.id.nameA);
        nameB = findViewById(R.id.nameB);
        gamesA = findViewById(R.id.gamesA);
        gamesB = findViewById(R.id.gamesB);
        pointsA = findViewById(R.id.pointsA);
        pointsB = findViewById(R.id.pointsB);
        serveA = findViewById(R.id.serveA);
        serveB = findViewById(R.id.serveB);
        flagA = findViewById(R.id.flagA);
        flagB = findViewById(R.id.flagB);
        status = findViewById(R.id.status);
        history = findViewById(R.id.history);
        undo = findViewById(R.id.undo);

        halfA.setOnClickListener(v -> point(Match.A, v));
        halfB.setOnClickListener(v -> point(Match.B, v));
        undo.setOnClickListener(v -> {
            if (match.undo()) render();
        });
        findViewById(R.id.quit).setOnClickListener(v -> confirmQuit());

        render();
        if (match.isMatchOver()) showEnd();
    }

    @SuppressWarnings("deprecation")
    private Match readMatch(Bundle b) {
        if (Build.VERSION.SDK_INT >= 33) {
            return b.getSerializable(EXTRA_MATCH, Match.class);
        }
        return (Match) b.getSerializable(EXTRA_MATCH);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putSerializable(EXTRA_MATCH, match);
    }

    @Override
    public void onBackPressed() {
        confirmQuit();
    }

    private void point(int player, View v) {
        if (match.isMatchOver()) return;
        int gamesBefore = match.currentGameIndex();
        match.addPoint(player);
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        render();

        if (match.isMatchOver()) {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            showEnd();
        } else if (match.currentGameIndex() > gamesBefore) {
            List<int[]> g = match.finishedGames();
            int[] last = g.get(g.size() - 1);
            Toast.makeText(this, "Manche pour " + match.name(player) + " ("
                    + last[player] + "-" + last[Match.other(player)] + ")",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void render() {
        nameA.setText(match.name(Match.A));
        nameB.setText(match.name(Match.B));
        pointsA.setText(String.valueOf(match.points(Match.A)));
        pointsB.setText(String.valueOf(match.points(Match.B)));

        if (match.bestOf() > 1) {
            gamesA.setText("Manches : " + match.games(Match.A));
            gamesB.setText("Manches : " + match.games(Match.B));
        } else {
            gamesA.setText("");
            gamesB.setText("");
        }

        boolean over = match.isMatchOver();
        int server = match.server();
        serveA.setVisibility(!over && server == Match.A ? View.VISIBLE : View.INVISIBLE);
        serveB.setVisibility(!over && server == Match.B ? View.VISIBLE : View.INVISIBLE);
        halfA.setBackgroundColor(getColor(!over && server == Match.A ? R.color.player_a : R.color.player_a_dim));
        halfB.setBackgroundColor(getColor(!over && server == Match.B ? R.color.player_b : R.color.player_b_dim));

        flagA.setText(flag(Match.A));
        flagB.setText(flag(Match.B));

        // Ligne d'état
        StringBuilder s = new StringBuilder();
        if (over) {
            s.append("Match terminé");
        } else {
            if (match.bestOf() > 1) {
                s.append("Manche ").append(match.currentGameIndex() + 1)
                        .append("/").append(match.bestOf()).append(" · ");
            }
            s.append(match.pointsToWin()).append(" pts");
            if (match.isDeuce()) s.append(" · Égalité");
        }
        status.setText(s);

        // Scores des manches terminées
        StringBuilder h = new StringBuilder();
        for (int[] g : match.finishedGames()) {
            if (h.length() > 0) h.append("   ");
            h.append(g[Match.A]).append("-").append(g[Match.B]);
        }
        history.setText(h);
        history.setVisibility(h.length() > 0 ? View.VISIBLE : View.GONE);

        undo.setEnabled(match.canUndo());
        undo.setAlpha(match.canUndo() ? 1f : 0.4f);
    }

    private String flag(int p) {
        if (match.hasMatchPoint(p)) return "Balle de match";
        if (match.hasGamePoint(p)) return "Balle de manche";
        return "";
    }

    private void showEnd() {
        if (endDialog != null && endDialog.isShowing()) return;
        int w = match.matchWinner();
        StringBuilder detail = new StringBuilder();
        if (match.bestOf() > 1) {
            detail.append(match.games(w)).append(" manches à ")
                    .append(match.games(Match.other(w))).append("\n\n");
        }
        int n = 1;
        for (int[] g : match.finishedGames()) {
            detail.append("Manche ").append(n++).append(" : ")
                    .append(g[Match.A]).append(" - ").append(g[Match.B]).append("\n");
        }

        endDialog = new AlertDialog.Builder(this)
                .setTitle("🏆 " + match.name(w) + " gagne !")
                .setMessage(detail.toString().trim())
                .setCancelable(false)
                .setPositiveButton("Revanche", (d, i) -> rematch())
                .setNegativeButton("Nouveau match", (d, i) -> finish())
                .setNeutralButton("Annuler le point", (d, i) -> {
                    match.undo();
                    render();
                })
                .show();
    }

    /** Même réglages, on rejoue (le service de départ est tiré au sort). */
    private void rematch() {
        match = new Match(match.name(Match.A), match.name(Match.B), match.bestOf(),
                match.pointsToWin(), match.winByTwo(), new Random().nextInt(2));
        Toast.makeText(this, match.name(match.server()) + " commence au service",
                Toast.LENGTH_LONG).show();
        render();
    }

    private void confirmQuit() {
        if (match.isMatchOver() || !match.canUndo()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage("Quitter le match en cours ? Le score sera perdu.")
                .setPositiveButton("Quitter", (d, i) -> finish())
                .setNegativeButton("Continuer", null)
                .show();
    }
}
