package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Écran de comptage : on touche la moitié d'un joueur pour lui donner le point. */
public class MatchActivity extends Activity {

    public static final String EXTRA_MATCH = "match";
    public static final String EXTRA_TOURNAMENT_MATCH = "tournamentMatch";
    public static final String EXTRA_LABEL = "label";

    private int tournamentMatchId = -1;   // >= 0 : match joué dans un tournoi
    private String label = null;

    private Match match;
    private View halfA, halfB;
    private LinearLayout halves;
    private HistoryStore store;
    private long savedRecordId = -1;   // match déjà enregistré dans l'historique
    private TextView nameA, nameB, gamesA, gamesB, pointsA, pointsB;
    private TextView serveA, serveB, flagA, flagB, status, history;
    private View undo;
    private AlertDialog endDialog;

    // Annonce vocale
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean voiceOn = true;
    private Button voiceButton;
    private SharedPreferences prefs;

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

        store = new HistoryStore(this);
        tournamentMatchId = getIntent().getIntExtra(EXTRA_TOURNAMENT_MATCH, -1);
        label = getIntent().getStringExtra(EXTRA_LABEL);
        if (savedInstanceState != null) {
            savedRecordId = savedInstanceState.getLong("savedRecordId", -1);
        }
        halves = findViewById(R.id.halves);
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
            if (match.undo()) {
                unsaveIfReopened();
                render();
                speak("Point annulé. " + scoreText());
            }
        });

        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        voiceOn = prefs.getBoolean("voice", true);
        voiceButton = findViewById(R.id.voice);
        voiceButton.setOnClickListener(v -> toggleVoice());
        updateVoiceButton();
        initTts(savedInstanceState == null);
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
        out.putLong("savedRecordId", savedRecordId);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    // ---------- Voix ----------

    private void initTts(boolean announceStart) {
        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) {
                Toast.makeText(this, "Synthèse vocale indisponible sur ce téléphone",
                        Toast.LENGTH_LONG).show();
                return;
            }
            int res = tts.setLanguage(Locale.FRANCE);
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                res = tts.setLanguage(Locale.FRENCH);
            }
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                Toast.makeText(this, "Voix française absente : installe-la dans "
                        + "Paramètres > Synthèse vocale", Toast.LENGTH_LONG).show();
            }
            ttsReady = true;
            if (announceStart && !match.isMatchOver() && !match.canUndo()) {
                speak("Début du match. Service " + match.name(match.server()) + ".");
            }
        });
    }

    private void speak(String text) {
        if (!voiceOn || !ttsReady || tts == null) return;
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "score");
    }

    private void toggleVoice() {
        voiceOn = !voiceOn;
        prefs.edit().putBoolean("voice", voiceOn).apply();
        updateVoiceButton();
        if (!voiceOn && tts != null) tts.stop();
        if (voiceOn) speak(scoreText());
    }

    private void updateVoiceButton() {
        voiceButton.setText(voiceOn ? "🔊" : "🔇");
    }

    /** "7 à 5" (score du serveur d'abord, comme l'arbitre), ou "5 partout". */
    private static String pair(int first, int second) {
        return first == second ? first + " partout" : first + " à " + second;
    }

    /** Annonce du score en cours : score, serveur, balle de manche/match. */
    private String scoreText() {
        if (match.isMatchOver()) return matchEndText();
        int srv = match.server();
        int rcv = Match.other(srv);
        StringBuilder t = new StringBuilder();
        t.append(pair(match.points(srv), match.points(rcv)))
                .append(". Service ").append(match.name(srv)).append(".");
        for (int p = Match.A; p <= Match.B; p++) {
            if (match.hasMatchPoint(p)) {
                t.append(" Balle de match pour ").append(match.name(p)).append(".");
            } else if (match.hasGamePoint(p)) {
                t.append(" Balle de manche pour ").append(match.name(p)).append(".");
            }
        }
        return t.toString();
    }

    private String gamesText() {
        int a = match.games(Match.A), b = match.games(Match.B);
        if (a == b) return a + (a > 1 ? " manches" : " manche") + " partout.";
        int lead = a > b ? Match.A : Match.B;
        int hi = Math.max(a, b), lo = Math.min(a, b);
        return match.name(lead) + " mène " + hi + (hi > 1 ? " manches" : " manche")
                + " à " + lo + ".";
    }

    private String matchEndText() {
        int w = match.matchWinner();
        int l = Match.other(w);
        StringBuilder t = new StringBuilder(match.name(w)).append(" gagne le match");
        if (match.bestOf() > 1) {
            t.append(", ").append(match.games(w)).append(" manches à ").append(match.games(l));
        } else {
            List<int[]> g = match.finishedGames();
            int[] last = g.get(g.size() - 1);
            t.append(", ").append(last[w]).append(" à ").append(last[l]);
        }
        return t.append(" !").toString();
    }

    @Override
    public void onBackPressed() {
        confirmQuit();
    }

    private void point(int player, View v) {
        if (match.isMatchOver()) return;
        int gamesBefore = match.currentGameIndex();
        boolean swappedBefore = match.sidesSwapped();
        match.addPoint(player);
        boolean sideChange = !match.isMatchOver() && match.sidesSwapped() != swappedBefore;
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        render();

        if (match.isMatchOver()) {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            saveToHistory();
            speak(matchEndText());
            showEnd();
        } else if (match.currentGameIndex() > gamesBefore) {
            List<int[]> g = match.finishedGames();
            int[] last = g.get(g.size() - 1);
            Toast.makeText(this, "Manche pour " + match.name(player) + " ("
                    + last[player] + "-" + last[Match.other(player)] + ")",
                    Toast.LENGTH_SHORT).show();
            speak("Manche pour " + match.name(player) + ", "
                    + last[player] + " à " + last[Match.other(player)] + ". "
                    + gamesText() + (sideChange ? " Changement de côté." : "")
                    + " Service " + match.name(match.server()) + ".");
        } else if (sideChange) {
            Toast.makeText(this, "↔ Changement de côté", Toast.LENGTH_LONG).show();
            speak("Changement de côté. " + scoreText());
        } else {
            speak(scoreText());
        }
    }

    private void saveToHistory() {
        if (savedRecordId == match.startTime()) return;
        MatchRecord r = MatchRecord.fromMatch(match, System.currentTimeMillis());
        store.add(r);
        savedRecordId = r.id;
    }

    /** Si on annule le point gagnant, le match n'est plus terminé : on le retire. */
    private void unsaveIfReopened() {
        if (savedRecordId != -1 && !match.isMatchOver()) {
            store.remove(savedRecordId);
            savedRecordId = -1;
        }
    }

    private void render() {
        // Les deux moitiés s'échangent quand les joueurs changent de côté
        halves.setLayoutDirection(match.sidesSwapped()
                ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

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
        if (label != null) s.append("🏆 ").append(label).append(" · ");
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

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("🏆 " + match.name(w) + " gagne !")
                .setMessage(detail.toString().trim())
                .setCancelable(false);
        if (tournamentMatchId >= 0) {
            builder.setPositiveButton("Valider le résultat", (d, i) -> {
                android.content.Intent data = new android.content.Intent();
                data.putExtra(EXTRA_MATCH, match);
                data.putExtra(EXTRA_TOURNAMENT_MATCH, tournamentMatchId);
                setResult(RESULT_OK, data);
                finish();
            });
        } else {
            builder.setPositiveButton("Revanche", (d, i) -> rematch())
                    .setNegativeButton("Nouveau match", (d, i) -> finish());
        }
        endDialog = builder
                .setNeutralButton("Annuler le point", (d, i) -> {
                    match.undo();
                    unsaveIfReopened();
                    render();
                    speak("Point annulé. " + scoreText());
                })
                .show();
    }

    /** Même réglages, on rejoue (le service de départ est tiré au sort). */
    private void rematch() {
        savedRecordId = -1;
        match = new Match(match.name(Match.A), match.name(Match.B), match.bestOf(),
                match.pointsToWin(), match.winByTwo(), match.sideSwitchAt(),
                new Random().nextInt(2));
        Toast.makeText(this, match.name(match.server()) + " commence au service",
                Toast.LENGTH_LONG).show();
        render();
        speak("Revanche ! Service " + match.name(match.server()) + ".");
    }

    private void confirmQuit() {
        if (match.isMatchOver() || !match.canUndo()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(tournamentMatchId >= 0
                        ? "Quitter ce match ? Il ne sera pas compté et restera à jouer dans le tournoi."
                        : "Quitter le match en cours ? Le score sera perdu.")
                .setPositiveButton("Quitter", (d, i) -> finish())
                .setNegativeButton("Continuer", null)
                .show();
    }
}
