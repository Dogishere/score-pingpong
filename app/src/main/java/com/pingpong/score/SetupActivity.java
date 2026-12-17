package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Random;

/** Accueil : réglage d'un nouveau match. Les derniers réglages sont mémorisés. */
public class SetupActivity extends Activity {

    private static final int[] POINT_CHOICES = {5, 11, 21};
    private static final int[] BEST_OF_CHOICES = {1, 3, 5, 7};

    private AutoCompleteTextView nameA, nameB;
    private Switch winByTwo, voice;
    private TextView bestOfHint, winByTwoHint, sideValue;
    private TextView[] segPoints, segBestOf, segServe;
    private SharedPreferences prefs;

    private int points;          // points par manche
    private int bestOf;          // nombre de manches
    private int sideSwitchAt;    // changement de côté (0 = jamais)
    private int serveChoice = 2; // 0 = joueur 1, 1 = joueur 2, 2 = hasard

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);

        nameA = findViewById(R.id.nameA);
        nameB = findViewById(R.id.nameB);
        winByTwo = findViewById(R.id.winByTwo);
        voice = findViewById(R.id.voice);
        bestOfHint = findViewById(R.id.bestOfHint);
        winByTwoHint = findViewById(R.id.winByTwoHint);
        sideValue = findViewById(R.id.sideValue);

        // Réglages précédents
        nameA.setText(prefs.getString("nameA", ""));
        nameB.setText(prefs.getString("nameB", ""));
        points = prefs.getInt("points", 11);
        bestOf = prefs.getInt("bestOf", 3);
        sideSwitchAt = prefs.getInt("sideSwitchAt", 6);
        winByTwo.setChecked(prefs.getBoolean("winByTwo", true));
        voice.setChecked(prefs.getBoolean("voice", true));

        // Points par manche : 5 / 11 / 21 / Autre
        segPoints = Ui.segments(this, findViewById(R.id.segPoints),
                new String[]{"5", "11", "21", "Autre"}, true, i -> {
                    if (i < POINT_CHOICES.length) {
                        points = POINT_CHOICES[i];
                        refresh();
                    } else {
                        askCustomPoints();
                    }
                });
        segPoints[3].setTag(getColor(R.color.muted));

        // Nombre de manches
        String[] boLabels = new String[BEST_OF_CHOICES.length];
        for (int i = 0; i < boLabels.length; i++) boLabels[i] = String.valueOf(BEST_OF_CHOICES[i]);
        segBestOf = Ui.segments(this, findViewById(R.id.segBestOf), boLabels, true, i -> {
            bestOf = BEST_OF_CHOICES[i];
            refresh();
        });

        // Premier service
        segServe = Ui.segments(this, findViewById(R.id.segServe),
                new String[]{"Joueur 1", "Joueur 2", "Hasard"}, false, i -> {
                    serveChoice = i;
                    refresh();
                });
        segServe[0].setTag(getColor(R.color.player_a_soft));
        segServe[1].setTag(getColor(R.color.player_b_soft));

        // Changement de côté : − / +
        findViewById(R.id.sideMinus).setOnClickListener(v -> {
            sideSwitchAt = Math.max(0, sideSwitchAt - 1);
            refresh();
        });
        findViewById(R.id.sidePlus).setOnClickListener(v -> {
            sideSwitchAt = Math.min(99, sideSwitchAt + 1);
            refresh();
        });

        winByTwo.setOnCheckedChangeListener((b, c) -> refresh());

        // Inverser les joueurs
        findViewById(R.id.swap).setOnClickListener(v -> {
            String a = nameA.getText().toString();
            nameA.setText(nameB.getText().toString());
            nameB.setText(a);
            if (serveChoice < 2) serveChoice = 1 - serveChoice;
            refresh();
        });

        TextWatcher names = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { updateServeLabels(); }
        };
        nameA.addTextChangedListener(names);
        nameB.addTextChangedListener(names);
        nameA.setOnClickListener(v -> showNames(nameA));
        nameB.setOnClickListener(v -> showNames(nameB));

        findViewById(R.id.start).setOnClickListener(v -> start());
        findViewById(R.id.tournament).setOnClickListener(v -> {
            boolean running = new TournamentStore(this).exists();
            startActivity(new Intent(this,
                    running ? TournamentActivity.class : TournamentSetupActivity.class));
        });
        findViewById(R.id.history).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));

        updateServeLabels();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Noms des joueurs déjà enregistrés dans l'historique
        List<String> known = new Stats(new HistoryStore(this).load()).names();
        nameA.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, known));
        nameB.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, known));
    }

    /** Met à jour tous les segments et textes d'après les réglages. */
    private void refresh() {
        int pIdx = 3;
        for (int i = 0; i < POINT_CHOICES.length; i++) if (POINT_CHOICES[i] == points) pIdx = i;
        segPoints[3].setText(pIdx == 3 ? String.valueOf(points) : "Autre");
        Ui.select(this, segPoints, pIdx, false);

        int bIdx = 1;
        for (int i = 0; i < BEST_OF_CHOICES.length; i++) if (BEST_OF_CHOICES[i] == bestOf) bIdx = i;
        Ui.select(this, segBestOf, bIdx, false);
        bestOfHint.setText(bestOf == 1 ? "Une seule manche décide du match"
                : "Le premier à " + (bestOf / 2 + 1) + " manches gagne");

        Ui.select(this, segServe, serveChoice, true);

        int d = points - 1;
        winByTwoHint.setText(winByTwo.isChecked()
                ? "À " + d + "-" + d + ", on continue jusqu'à 2 points d'avance"
                : "Le premier à " + points + " gagne la manche");

        sideValue.setText(String.valueOf(sideSwitchAt));
        sideValue.setContentDescription(sideSwitchAt == 0 ? "Jamais"
                : sideSwitchAt + " points");
    }

    private void askCustomPoints() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(points));
        input.setSelectAllOnFocus(true);
        int pad = Ui.dp(this, 20);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this)
                .setTitle("Points par manche")
                .setView(box)
                .setPositiveButton("OK", (dlg, w) -> {
                    try {
                        int v = Integer.parseInt(input.getText().toString().trim());
                        if (v >= 1 && v <= 99) points = v;
                        else Toast.makeText(this, "Entre 1 et 99", Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException ignored) {
                    }
                    refresh();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showNames(AutoCompleteTextView field) {
        if (field.getAdapter() != null && field.getAdapter().getCount() > 0
                && field.getText().length() == 0) {
            field.showDropDown();
        }
    }

    private String nameOr(EditText e, String fallback) {
        String s = e.getText().toString().trim();
        return s.isEmpty() ? fallback : s;
    }

    private void updateServeLabels() {
        if (segServe == null) return;
        segServe[0].setText(shorten(nameOr(nameA, "Joueur 1")));
        segServe[1].setText(shorten(nameOr(nameB, "Joueur 2")));
    }

    private static String shorten(String s) {
        return s.length() > 9 ? s.substring(0, 8) + "…" : s;
    }

    private void start() {
        String a = nameOr(nameA, "Joueur 1");
        String b = nameOr(nameB, "Joueur 2");

        int server;
        if (serveChoice == 0) server = Match.A;
        else if (serveChoice == 1) server = Match.B;
        else {
            server = new Random().nextInt(2);
            Toast.makeText(this, (server == Match.A ? a : b) + " commence au service",
                    Toast.LENGTH_LONG).show();
        }

        prefs.edit()
                .putString("nameA", nameA.getText().toString().trim())
                .putString("nameB", nameB.getText().toString().trim())
                .putInt("points", points)
                .putInt("sideSwitchAt", sideSwitchAt)
                .putBoolean("winByTwo", winByTwo.isChecked())
                .putBoolean("voice", voice.isChecked())
                .putInt("bestOf", bestOf)
                .apply();

        Intent i = new Intent(this, MatchActivity.class);
        i.putExtra(MatchActivity.EXTRA_MATCH,
                new Match(a, b, bestOf, points, winByTwo.isChecked(), sideSwitchAt, server));
        startActivity(i);
    }
}
