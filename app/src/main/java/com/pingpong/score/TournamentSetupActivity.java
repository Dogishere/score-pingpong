package com.pingpong.score;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Création d'un tournoi : joueurs, tirage, format des matchs. */
public class TournamentSetupActivity extends Activity {

    private final List<String> players = new ArrayList<>();
    private LinearLayout playerList;
    private TextView playersTitle, summary;
    private AutoCompleteTextView newPlayer;
    private EditText nameField, points, sideSwitch;
    private CheckBox winByTwo;
    private RadioGroup draw, poolBestOf, finalBestOf;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        if (savedInstanceState != null) {
            ArrayList<String> saved = savedInstanceState.getStringArrayList("players");
            if (saved != null) players.addAll(saved);
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        c.setPadding(pad, pad, pad, pad);
        scroll.addView(c);
        setContentView(scroll);

        c.addView(Ui.header(this, "Nouveau tournoi"));

        // Nom
        c.addView(Ui.section(this, "Nom du tournoi"));
        nameField = field("Nom", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        nameField.setText("Tournoi du " + new SimpleDateFormat("d MMMM", Locale.FRANCE).format(new Date()));
        c.addView(nameField);

        // Joueurs
        playersTitle = Ui.section(this, "Joueurs");
        c.addView(playersTitle);
        LinearLayout addRow = new LinearLayout(this);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        newPlayer = new AutoCompleteTextView(this);
        styleField(newPlayer);
        newPlayer.setHint("Nom du joueur ou de l'équipe");
        newPlayer.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        newPlayer.setImeOptions(EditorInfo.IME_ACTION_DONE);
        newPlayer.setThreshold(1);
        newPlayer.setOnEditorActionListener((v, actionId, e) -> {
            addPlayer();
            return true;   // garde le clavier ouvert pour enchaîner les noms
        });
        List<String> known = new Stats(new HistoryStore(this).load()).names();
        newPlayer.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, known));
        addRow.addView(newPlayer, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f));
        Button add = Ui.button(this, "+ Ajouter");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 52));
        alp.leftMargin = Ui.dp(this, 8);
        add.setLayoutParams(alp);
        add.setOnClickListener(v -> addPlayer());
        addRow.addView(add);
        c.addView(addRow);

        // Inscrire d'un coup les équipes enregistrées (matchs joués en relais)
        List<Team> savedTeams = new TeamStore(this).loadTeams();
        if (savedTeams.size() >= 2) {
            TextView addTeams = Ui.text(this, "+ Inscrire les " + savedTeams.size()
                    + " équipes enregistrées (matchs en relais)", 15, R.color.accent, true);
            addTeams.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            addTeams.setOnClickListener(v -> {
                for (Team t : savedTeams) {
                    boolean already = false;
                    for (String p : players) if (Stats.key(p).equals(Stats.key(t.name))) already = true;
                    if (!already && players.size() < Tournament.MAX_PLAYERS) players.add(t.name);
                }
                renderPlayers();
            });
            c.addView(addTeams);
        }

        playerList = new LinearLayout(this);
        playerList.setOrientation(LinearLayout.VERTICAL);
        playerList.setPadding(0, Ui.dp(this, 8), 0, 0);
        c.addView(playerList);

        // Tirage
        c.addView(Ui.section(this, "Composition des poules"));
        draw = new RadioGroup(this);
        draw.addView(radio(101, "Tirage au sort par l'app"));
        draw.addView(radio(102, "Selon l'ordre de la liste (n°1 = meilleure tête de série)"));
        draw.check(101);
        c.addView(draw);

        summary = Ui.text(this, "", 15, R.color.accent, false);
        summary.setPadding(0, Ui.dp(this, 12), 0, 0);
        c.addView(summary);

        // Format des matchs
        c.addView(Ui.section(this, "Points par manche"));
        LinearLayout ptsRow = new LinearLayout(this);
        points = field("Autre", InputType.TYPE_CLASS_NUMBER);
        points.setGravity(Gravity.CENTER);
        points.setText(String.valueOf(prefs.getInt("points", 11)));
        for (int v : new int[]{5, 11, 21}) {
            Button b = Ui.button(this, String.valueOf(v));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
            lp.rightMargin = Ui.dp(this, 6);
            b.setLayoutParams(lp);
            b.setOnClickListener(x -> points.setText(String.valueOf(v)));
            ptsRow.addView(b);
        }
        ptsRow.addView(points, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f));
        c.addView(ptsRow);

        winByTwo = new CheckBox(this);
        winByTwo.setText("2 points d'écart pour gagner la manche");
        winByTwo.setTextColor(getColor(R.color.text));
        winByTwo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        winByTwo.setChecked(prefs.getBoolean("winByTwo", true));
        c.addView(winByTwo);

        LinearLayout sideRow = new LinearLayout(this);
        sideRow.setGravity(Gravity.CENTER_VERTICAL);
        sideRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        sideRow.addView(Ui.text(this, "Changer de côté dans chaque manche quand un joueur atteint "
                + "(0 = jamais)", 16, R.color.text, false), new LinearLayout.LayoutParams(0, -2, 1f));
        sideSwitch = field("", InputType.TYPE_CLASS_NUMBER);
        sideSwitch.setGravity(Gravity.CENTER);
        sideSwitch.setText(String.valueOf(prefs.getInt("sideSwitchAt", 6)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 52));
        slp.leftMargin = Ui.dp(this, 10);
        sideRow.addView(sideSwitch, slp);
        c.addView(sideRow);

        c.addView(Ui.section(this, "Matchs de poule en"));
        poolBestOf = bestOfGroup(200, new int[]{1, 3, 5}, 3);
        c.addView(poolBestOf);

        c.addView(Ui.section(this, "Tableau final en"));
        finalBestOf = bestOfGroup(300, new int[]{1, 3, 5, 7}, 3);
        c.addView(finalBestOf);

        Button create = Ui.primaryButton(this, "Créer le tournoi");
        create.setOnClickListener(v -> create());
        c.addView(create);

        renderPlayers();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putStringArrayList("players", new ArrayList<>(players));
    }

    private void addPlayer() {
        String n = newPlayer.getText().toString().trim();
        if (n.isEmpty()) return;
        for (String p : players) {
            if (Stats.key(p).equals(Stats.key(n))) {
                Toast.makeText(this, n + " est déjà inscrit", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (players.size() >= Tournament.MAX_PLAYERS) {
            Toast.makeText(this, "Maximum " + Tournament.MAX_PLAYERS + " joueurs",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        players.add(n);
        newPlayer.setText("");
        renderPlayers();
    }

    private void renderPlayers() {
        playerList.removeAllViews();
        for (int i = 0; i < players.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
            TextView t = Ui.text(this, (i + 1) + ".  " + players.get(i), 17, R.color.text, false);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            if (i > 0) {
                Button up = Ui.button(this, "↑");
                up.setOnClickListener(v -> {
                    players.add(idx - 1, players.remove(idx));
                    renderPlayers();
                });
                row.addView(up);
            }
            Button del = Ui.button(this, "✕");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 44));
            lp.leftMargin = Ui.dp(this, 6);
            del.setLayoutParams(lp);
            del.setOnClickListener(v -> {
                players.remove(idx);
                renderPlayers();
            });
            row.addView(del);
            playerList.addView(row);
        }
        playersTitle.setText(("Joueurs (" + players.size() + ")").toUpperCase(Locale.FRANCE));
        summary.setText(Tournament.formatSummary(players.size()));
    }

    private void create() {
        int n = players.size();
        if (n < Tournament.MIN_PLAYERS) {
            Toast.makeText(this, "Il faut au moins " + Tournament.MIN_PLAYERS + " joueurs",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        int pts;
        try {
            pts = Integer.parseInt(points.getText().toString().trim());
        } catch (NumberFormatException e) {
            pts = 0;
        }
        if (pts < 1 || pts > 99) {
            Toast.makeText(this, "Choisis un nombre de points entre 1 et 99", Toast.LENGTH_SHORT).show();
            return;
        }
        int side;
        try {
            side = Integer.parseInt(sideSwitch.getText().toString().trim());
        } catch (NumberFormatException e) {
            side = 0;
        }
        prefs.edit().putInt("sideSwitchAt", side).apply();

        String name = nameField.getText().toString().trim();
        if (name.isEmpty()) name = "Tournoi";

        Tournament t = new Tournament(name, players, draw.getCheckedRadioButtonId() == 101,
                pts, winByTwo.isChecked(), side,
                poolBestOf.getCheckedRadioButtonId() - 200, finalBestOf.getCheckedRadioButtonId() - 300,
                new Random());
        new TournamentStore(this).save(t);
        startActivity(new Intent(this, TournamentActivity.class));
        finish();
    }

    // ---------- Outils ----------

    private EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        styleField(e);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setLayoutParams(new LinearLayout.LayoutParams(-1, Ui.dp(this, 52)));
        return e;
    }

    private void styleField(EditText e) {
        e.setBackgroundResource(R.drawable.btn_bg);
        int p = Ui.dp(this, 14);
        e.setPadding(p, 0, p, 0);
        e.setTextColor(getColor(R.color.text));
        e.setHintTextColor(getColor(R.color.muted));
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        e.setSingleLine(true);
    }

    private RadioButton radio(int id, String label) {
        RadioButton r = new RadioButton(this);
        r.setId(id);
        r.setText(label);
        r.setTextColor(getColor(R.color.text));
        r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        return r;
    }

    /** Groupe de choix ; identifiant de chaque bouton = base + nombre de manches. */
    private RadioGroup bestOfGroup(int base, int[] values, int def) {
        RadioGroup g = new RadioGroup(this);
        g.setOrientation(RadioGroup.HORIZONTAL);
        for (int v : values) {
            RadioButton r = radio(base + v, v == 1 ? "1 manche" : v + " manches");
            r.setPadding(0, 0, Ui.dp(this, 12), 0);
            g.addView(r);
        }
        g.check(base + def);
        return g;
    }
}
