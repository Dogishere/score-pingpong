package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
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
    private LinearLayout halfA_, halfB_, dotsA, dotsB;
    private View net;
    private TextView nameA, nameB, pointsA, pointsB, teamA, teamB, nextA, nextB;
    private TextView serveA, serveB, flagA, flagB, status, history;
    private View undo;
    private AlertDialog endDialog;

    // Annonce vocale
    private Announcer announcer;

    // Sons d'animation (bouton ✨) : emoji affiché → fichier res/raw
    private static final String[] EFFECT_EMOJIS = {"🔥", "👏", "🎉", "💥", "😂", "😱", "🚀"};
    private static final int[] EFFECT_SOUNDS = {R.raw.a_1, R.raw.a_2, R.raw.a_3, R.raw.a_4,
            R.raw.a_5, R.raw.a_6, R.raw.a_7};
    private android.media.SoundPool effectsPool;
    private final int[] effectIds = new int[EFFECT_SOUNDS.length];
    private int effectStream = 0;
    private View effectsPanel;
    private boolean voiceOn = true;
    private ImageButton voiceButton;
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
        teamA = findViewById(R.id.teamA);
        teamB = findViewById(R.id.teamB);
        nextA = findViewById(R.id.nextA);
        nextB = findViewById(R.id.nextB);
        nameA = findViewById(R.id.nameA);
        nameB = findViewById(R.id.nameB);
        halfA_ = findViewById(R.id.halfA);
        halfB_ = findViewById(R.id.halfB);
        dotsA = findViewById(R.id.dotsA);
        dotsB = findViewById(R.id.dotsB);
        net = findViewById(R.id.net);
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
        undo.setOnClickListener(v -> undoPoint());

        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        voiceOn = prefs.getBoolean("voice", true);
        voiceButton = findViewById(R.id.voice);
        voiceButton.setOnClickListener(v -> toggleVoice());
        updateVoiceButton();
        initVoice(savedInstanceState == null);
        initEffects();
        findViewById(R.id.quit).setOnClickListener(v -> confirmQuit());

        applyOrientation();
        render();
        if (match.isMatchOver()) showEnd();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyOrientation();
        render();
    }

    /** Paysage : moitiés côte à côte. Portrait : l'une au-dessus de l'autre. */
    private void applyOrientation() {
        boolean land = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        halves.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        int netSize = Ui.dp(this, 3);
        net.setLayoutParams(land ? new LinearLayout.LayoutParams(netSize, -1)
                : new LinearLayout.LayoutParams(-1, netSize));
        for (LinearLayout h : new LinearLayout[]{halfA_, halfB_}) {
            h.setLayoutParams(land ? new LinearLayout.LayoutParams(0, -1, 1f)
                    : new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        // En portrait, le bandeau passe sous les boutons du haut
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) status.getLayoutParams();
        lp.topMargin = Ui.dp(this, land ? 18 : 64);
        status.setLayoutParams(lp);
        isLand = land;
        float size = land ? 150 : 150;
        pointsA.setTextSize(size);
        pointsB.setTextSize(size);
        lastOrder = null;   // forcer le replacement des moitiés
    }

    private Boolean lastOrder = null;
    private boolean isLand = true;

    /** Place les moitiés dans l'ordre (A puis B, ou B puis A après changement de côté). */
    private void placeHalves(boolean swapped) {
        if (lastOrder != null && lastOrder == swapped) return;
        lastOrder = swapped;
        halves.removeAllViews();
        halves.addView(swapped ? halfB_ : halfA_);
        halves.addView(net);
        halves.addView(swapped ? halfA_ : halfB_);
        // Marges selon la position à l'écran (la moitié du haut laisse la place au bandeau)
        LinearLayout first = swapped ? halfB_ : halfA_;
        LinearLayout second = swapped ? halfA_ : halfB_;
        int side = Ui.dp(this, 16);
        if (isLand) {
            first.setPadding(side, Ui.dp(this, 64), side, Ui.dp(this, 48));
            second.setPadding(side, Ui.dp(this, 64), side, Ui.dp(this, 48));
        } else {
            first.setPadding(side, Ui.dp(this, 110), side, Ui.dp(this, 16));
            second.setPadding(side, Ui.dp(this, 16), side, Ui.dp(this, 52));
        }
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
        if (announcer != null) announcer.release();
        if (effectsPool != null) effectsPool.release();
        super.onDestroy();
    }

    // ---------- Voix ----------

    private void initEffects() {
        effectsPool = new android.media.SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_GAME)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        for (int i = 0; i < EFFECT_SOUNDS.length; i++) {
            effectIds[i] = effectsPool.load(this, EFFECT_SOUNDS[i], 1);
        }

        effectsPanel = findViewById(R.id.effectsPanel);
        LinearLayout row = findViewById(R.id.effectsRow);
        int size = Ui.dp(this, 56);
        for (int i = 0; i < EFFECT_EMOJIS.length; i++) {
            final int idx = i;
            TextView b = new TextView(this);
            b.setText(EFFECT_EMOJIS[i]);
            b.setTextSize(28);
            b.setGravity(android.view.Gravity.CENTER);
            b.setBackgroundResource(R.drawable.emoji_btn);
            b.setClickable(true);
            b.setFocusable(true);
            b.setContentDescription("Son " + (i + 1));
            b.setOnClickListener(v -> playEffect(idx, v));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            if (i > 0) lp.setMarginStart(Ui.dp(this, 8));
            row.addView(b, lp);
        }
        findViewById(R.id.effects).setOnClickListener(v -> effectsPanel.setVisibility(
                effectsPanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
    }

    /** Joue un son d'animation (coupe le précédent et l'annonce en cours). */
    private void playEffect(int idx, View v) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (announcer != null) announcer.stop();
        if (effectStream != 0) effectsPool.stop(effectStream);
        effectStream = effectsPool.play(effectIds[idx], 1f, 1f, 1, 0, 1f);
    }

    private void initVoice(boolean announceStart) {
        announcer = new Announcer(this);
        if (announceStart) {
            announcer.whenReady(() -> {
                if (!match.isMatchOver() && !match.canUndo()) {
                    Phrase ph = new Phrase().word("debut_match", "Début du match").pause();
                    if (match.isTeamMatch()) {
                        ph.name(match.activePlayer(Match.A)).word("entre", "entre").pause()
                                .name(match.activePlayer(Match.B)).word("entre", "entre").pause();
                    }
                    say(ph.word("service", "Service").name(match.serverPlayer()));
                }
            });
        }
    }

    private void say(Phrase p) {
        if (!voiceOn || announcer == null) return;
        announcer.play(p);
    }

    private void toggleVoice() {
        voiceOn = !voiceOn;
        prefs.edit().putBoolean("voice", voiceOn).apply();
        updateVoiceButton();
        if (!voiceOn && announcer != null) announcer.stop();
        if (voiceOn) say(scorePhrase());
    }

    private void updateVoiceButton() {
        voiceButton.setImageResource(voiceOn ? R.drawable.ic_sound : R.drawable.ic_mute);
    }

    /** "7 à 5" (score du serveur d'abord, comme l'arbitre), ou "5 partout". */
    private Phrase pair(Phrase p, int first, int second) {
        if (first == second) return p.num(first).word("partout", "partout");
        // "un à", "deux à"… enregistrés d'une traite quand ils existent (plus naturel)
        if (announcer != null && announcer.hasRecording("v_" + first + "a")) {
            return p.word(first + "a", first + " à").num(second);
        }
        return p.num(first).word("a", "à").num(second);
    }

    /** Annonce du score en cours : score, serveur, balle de manche/match. */
    private Phrase scorePhrase() {
        if (match.isMatchOver()) return matchEndPhrase();
        return addScore(new Phrase());
    }

    private Phrase addScore(Phrase p) {
        int srv = match.server();
        pair(p, match.points(srv), match.points(Match.other(srv)));
        p.pause().word("service", "Service").name(match.activePlayer(srv));
        for (int pl = Match.A; pl <= Match.B; pl++) {
            if (match.hasMatchPoint(pl)) {
                p.pause().word("balle_match", "Balle de match pour").name(match.name(pl));
            } else if (match.hasGamePoint(pl)) {
                p.pause().word("balle_manche", "Balle de manche pour").name(match.name(pl));
            }
        }
        return p;
    }

    /** Ajoute "Baba entre" pour chaque équipe dont le joueur en jeu a changé. */
    private boolean addEntrants(Phrase p, String inA, String inB) {
        if (!match.isTeamMatch() || match.isMatchOver()) return false;
        boolean any = false;
        String a = match.activePlayer(Match.A), b = match.activePlayer(Match.B);
        if (!a.equals(inA)) {
            p.name(a).word("entre", "entre").pause();
            any = true;
        }
        if (!b.equals(inB)) {
            p.name(b).word("entre", "entre").pause();
            any = true;
        }
        return any;
    }

    private String relayToast(String inA, String inB) {
        StringBuilder t = new StringBuilder("Relais : ");
        String a = match.activePlayer(Match.A), b = match.activePlayer(Match.B);
        if (!a.equals(inA)) t.append(a).append(" entre");
        if (!b.equals(inB)) {
            if (!a.equals(inA)) t.append(", ");
            t.append(b).append(" entre");
        }
        return t.toString();
    }

    /** "Ali mène 2 manches à 1" ou "1 manche partout". */
    private Phrase addGames(Phrase p) {
        int a = match.games(Match.A), b = match.games(Match.B);
        if (a == b) {
            return p.count(a).word(a > 1 ? "manches" : "manche", a > 1 ? "manches" : "manche")
                    .word("partout", "partout");
        }
        int lead = a > b ? Match.A : Match.B;
        int hi = Math.max(a, b), lo = Math.min(a, b);
        return p.name(match.name(lead)).word("mene", "mène").count(hi)
                .word(hi > 1 ? "manches" : "manche", hi > 1 ? "manches" : "manche")
                .word("a", "à").num(lo);
    }

    /** "Ali gagne le match, 2 manches à 1". */
    private Phrase matchEndPhrase() {
        int w = match.matchWinner();
        int l = Match.other(w);
        Phrase p = new Phrase().name(match.name(w)).word("gagne_match", "gagne le match").pause();
        if (match.bestOf() > 1) {
            p.count(match.games(w)).word("manches", "manches").word("a", "à").num(match.games(l));
        } else {
            List<int[]> g = match.finishedGames();
            int[] last = g.get(g.size() - 1);
            p.num(last[w]).word("a", "à").num(last[l]);
        }
        return p;
    }

    @Override
    public void onBackPressed() {
        confirmQuit();
    }

    private void point(int player, View v) {
        if (match.isMatchOver()) return;
        int gamesBefore = match.currentGameIndex();
        boolean swappedBefore = match.sidesSwapped();
        String inA = match.activePlayer(Match.A), inB = match.activePlayer(Match.B);
        match.addPoint(player);
        boolean sideChange = !match.isMatchOver() && match.sidesSwapped() != swappedBefore;
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        render();

        if (match.isMatchOver()) {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            saveToHistory();
            say(matchEndPhrase());
            showEnd();
        } else if (match.currentGameIndex() > gamesBefore) {
            List<int[]> g = match.finishedGames();
            int[] last = g.get(g.size() - 1);
            Toast.makeText(this, "Manche pour " + match.name(player) + " ("
                    + last[player] + "-" + last[Match.other(player)] + ")",
                    Toast.LENGTH_SHORT).show();
            Phrase ph = new Phrase().word("manche_pour", "Manche pour").name(match.name(player))
                    .pause().num(last[player]).word("a", "à").num(last[Match.other(player)])
                    .pause();
            addGames(ph).pause();
            if (sideChange) ph.word("changement_cote", "Changement de côté").pause();
            addEntrants(ph, inA, inB);
            ph.word("service", "Service").name(match.serverPlayer());
            say(ph);
        } else {
            Phrase ph = new Phrase();
            if (sideChange) {
                Toast.makeText(this, "↔ Changement de côté", Toast.LENGTH_LONG).show();
                ph.word("changement_cote", "Changement de côté").pause();
            }
            if (addEntrants(ph, inA, inB)) {
                Toast.makeText(this, relayToast(inA, inB), Toast.LENGTH_LONG).show();
            }
            say(addScore(ph));
        }
    }

    /**
     * Annule le dernier point. Si ce point avait déclenché un relais, les joueurs
     * précédents reviennent : on l'annonce et on l'affiche, pour que personne ne
     * croie à un changement imprévu.
     */
    private void undoPoint() {
        String inA = match.isTeamMatch() && !match.isMatchOver() ? match.activePlayer(Match.A) : null;
        String inB = match.isTeamMatch() && !match.isMatchOver() ? match.activePlayer(Match.B) : null;
        if (!match.undo()) return;
        unsaveIfReopened();
        render();
        if (match.isMatchOver()) {
            say(matchEndPhrase());
            return;
        }
        Phrase ph = new Phrase().word("point_annule", "Point annulé").pause();
        if (inA != null && addEntrants(ph, inA, inB)) {
            Toast.makeText(this, "Point annulé : " + relayToast(inA, inB).replace("Relais : ", "")
                    .replace(" entre", " revient"), Toast.LENGTH_LONG).show();
        }
        say(addScore(ph));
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
        placeHalves(match.sidesSwapped());

        // En équipes : nom de l'équipe en petit, joueur en jeu en grand, puis le suivant
        nameA.setText(match.activePlayer(Match.A));
        nameB.setText(match.activePlayer(Match.B));
        boolean teams = match.isTeamMatch() && !match.isMatchOver();
        teamA.setVisibility(match.isTeamMatch() ? View.VISIBLE : View.GONE);
        teamB.setVisibility(match.isTeamMatch() ? View.VISIBLE : View.GONE);
        if (match.isTeamMatch()) {
            teamA.setText(match.name(Match.A));
            teamB.setText(match.name(Match.B));
        }
        setNext(nextA, teams ? match.nextPlayer(Match.A) : null, teams);
        setNext(nextB, teams ? match.nextPlayer(Match.B) : null, teams);
        pointsA.setText(String.valueOf(match.points(Match.A)));
        pointsB.setText(String.valueOf(match.points(Match.B)));

        boolean over = match.isMatchOver();
        int server = match.server();
        boolean aServes = !over && server == Match.A;
        boolean bServes = !over && server == Match.B;

        // La moitié du serveur s'allume, l'autre s'assombrit
        halfA.setBackgroundColor(getColor(aServes ? R.color.player_a : R.color.player_a_dim));
        halfB.setBackgroundColor(getColor(bServes ? R.color.player_b : R.color.player_b_dim));
        int textA = getColor(aServes ? R.color.text : R.color.player_a_soft);
        int textB = getColor(bServes ? R.color.text : R.color.player_b_soft);
        nameA.setTextColor(aServes ? getColor(R.color.text) : getColor(R.color.player_a_soft));
        nameB.setTextColor(bServes ? getColor(R.color.text) : getColor(R.color.player_b_soft));
        pointsA.setTextColor(textA);
        pointsB.setTextColor(textB);

        serveA.setVisibility(aServes ? View.VISIBLE : View.GONE);
        serveB.setVisibility(bServes ? View.VISIBLE : View.GONE);
        setFlag(flagA, Match.A, aServes);
        setFlag(flagB, Match.B, bServes);

        // Manches gagnées : points pleins / vides
        renderDots(dotsA, match.games(Match.A), aServes ? getColor(R.color.text)
                : getColor(R.color.player_a_soft));
        renderDots(dotsB, match.games(Match.B), bServes ? getColor(R.color.text)
                : getColor(R.color.player_b_soft));

        // Bandeau d'état
        StringBuilder s = new StringBuilder();
        if (label != null) s.append(label).append("  ·  ");
        if (over) {
            s.append("Match terminé");
        } else {
            if (match.bestOf() > 1) {
                s.append("Manche ").append(match.currentGameIndex() + 1)
                        .append(" / ").append(match.bestOf()).append("  ·  ");
            }
            s.append(match.pointsToWin()).append(" pts");
            if (match.isDeuce()) s.append("  ·  Égalité");
            else if (match.bestOf() > 1 && match.isDecidingGame()) s.append("  ·  Manche décisive");
        }
        status.setText(s);

        // Scores des manches terminées (vainqueur de la manche en couleur)
        android.text.SpannableStringBuilder h = new android.text.SpannableStringBuilder();
        for (int[] g : match.finishedGames()) {
            if (h.length() > 0) h.append("    ");
            int startA = h.length();
            h.append(String.valueOf(g[Match.A]));
            if (g[Match.A] > g[Match.B]) {
                h.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.player_a_soft)),
                        startA, h.length(), 0);
            }
            h.append("–");
            int startB = h.length();
            h.append(String.valueOf(g[Match.B]));
            if (g[Match.B] > g[Match.A]) {
                h.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.player_b_soft)),
                        startB, h.length(), 0);
            }
        }
        history.setText(h);
        history.setVisibility(h.length() > 0 ? View.VISIBLE : View.GONE);

        undo.setEnabled(match.canUndo());
        undo.setAlpha(match.canUndo() ? 1f : 0.4f);
    }

    private void setNext(TextView v, String next, boolean teams) {
        if (!teams) {
            v.setVisibility(View.GONE);
            return;
        }
        if (next == null) {
            v.setVisibility(View.GONE);
            return;
        }
        v.setVisibility(View.VISIBLE);
        int left = match.ballsUntilRelay();
        v.setText("Ensuite : " + next + " (dans " + left + (left > 1 ? " balles)" : " balle)"));
    }

    private void setFlag(TextView flag, int p, boolean serving) {
        String f = flag(p);
        flag.setText(f);
        flag.setVisibility(f.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) flag.getLayoutParams();
        lp.setMarginStart(serving ? Ui.dp(this, 8) : 0);
        flag.setLayoutParams(lp);
    }

    private void renderDots(LinearLayout dots, int won, int color) {
        dots.removeAllViews();
        if (match.bestOf() <= 1) {
            dots.setVisibility(View.GONE);
            return;
        }
        dots.setVisibility(View.VISIBLE);
        int need = match.gamesToWin();
        int size = Ui.dp(this, 10);
        for (int i = 0; i < need; i++) {
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            if (i < won) {
                g.setColor(color);
            } else {
                g.setColor(0);
                g.setStroke(Ui.dp(this, 2), (color & 0x00FFFFFF) | 0x99000000);
            }
            d.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            if (i > 0) lp.setMarginStart(Ui.dp(this, 6));
            dots.addView(d, lp);
        }
        dots.setContentDescription(won + " manche" + (won > 1 ? "s" : "") + " gagnée"
                + (won > 1 ? "s" : "") + " sur " + need);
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
                .setNeutralButton("Annuler le point", (d, i) -> undoPoint())
                .show();
    }

    /** Même réglages, on rejoue (le service de départ est tiré au sort). */
    private void rematch() {
        savedRecordId = -1;
        match = new Match(match.name(Match.A), match.name(Match.B), match.bestOf(),
                match.pointsToWin(), match.winByTwo(), match.sideSwitchAt(),
                new Random().nextInt(2))
                .withRosters(match.roster(Match.A), match.roster(Match.B));
        Toast.makeText(this, match.serverPlayer() + " commence au service",
                Toast.LENGTH_LONG).show();
        render();
        say(new Phrase().word("revanche", "Revanche").pause()
                .word("service", "Service").name(match.serverPlayer()));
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
