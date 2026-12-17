package com.pingpong.score;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Random;

/** Écran de réglage du match. Les derniers réglages sont mémorisés. */
public class SetupActivity extends Activity {

    private AutoCompleteTextView nameA, nameB;
    private EditText points, sideSwitch;
    private CheckBox winByTwo;
    private RadioGroup bestOf, firstServer;
    private TextView bestOfHint;
    private RadioButton serveA, serveB;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);

        nameA = findViewById(R.id.nameA);
        nameB = findViewById(R.id.nameB);
        points = findViewById(R.id.points);
        sideSwitch = findViewById(R.id.sideSwitch);
        sideSwitch.setText(String.valueOf(prefs.getInt("sideSwitchAt", 6)));
        winByTwo = findViewById(R.id.winByTwo);
        bestOf = findViewById(R.id.bestOf);
        bestOfHint = findViewById(R.id.bestOfHint);
        firstServer = findViewById(R.id.firstServer);
        serveA = findViewById(R.id.serveA);
        serveB = findViewById(R.id.serveB);

        // Réglages précédents
        nameA.setText(prefs.getString("nameA", ""));
        nameB.setText(prefs.getString("nameB", ""));
        points.setText(String.valueOf(prefs.getInt("points", 11)));
        winByTwo.setChecked(prefs.getBoolean("winByTwo", true));
        bestOf.check(bestOfId(prefs.getInt("bestOf", 3)));
        firstServer.check(R.id.serveRandom);

        // Boutons rapides de points
        setQuick(R.id.pts5, 5);
        setQuick(R.id.pts11, 11);
        setQuick(R.id.pts21, 21);

        bestOf.setOnCheckedChangeListener((g, id) -> updateHint());
        TextWatcher names = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { updateServeLabels(); }
        };
        nameA.addTextChangedListener(names);
        nameB.addTextChangedListener(names);
        updateServeLabels();
        updateHint();

        findViewById(R.id.start).setOnClickListener(v -> start());
        findViewById(R.id.tournament).setOnClickListener(v -> {
            boolean running = new TournamentStore(this).exists();
            startActivity(new Intent(this,
                    running ? TournamentActivity.class : TournamentSetupActivity.class));
        });
        findViewById(R.id.history).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));

        // Afficher la liste des joueurs connus en touchant le champ
        nameA.setOnClickListener(v -> showNames(nameA));
        nameB.setOnClickListener(v -> showNames(nameB));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Noms des joueurs déjà enregistrés dans l'historique
        List<String> names = new Stats(new HistoryStore(this).load()).names();
        nameA.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, names));
        nameB.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, names));
    }

    private void showNames(AutoCompleteTextView field) {
        if (field.getAdapter() != null && field.getAdapter().getCount() > 0
                && field.getText().length() == 0) {
            field.showDropDown();
        }
    }

    private void setQuick(int buttonId, int value) {
        Button b = findViewById(buttonId);
        b.setOnClickListener(v -> {
            points.setText(String.valueOf(value));
            points.setSelection(points.getText().length());
        });
    }

    private int bestOfId(int n) {
        switch (n) {
            case 1: return R.id.bo1;
            case 5: return R.id.bo5;
            case 7: return R.id.bo7;
            default: return R.id.bo3;
        }
    }

    private int selectedBestOf() {
        int id = bestOf.getCheckedRadioButtonId();
        if (id == R.id.bo1) return 1;
        if (id == R.id.bo5) return 5;
        if (id == R.id.bo7) return 7;
        return 3;
    }

    private void updateHint() {
        int n = selectedBestOf();
        bestOfHint.setText(n == 1 ? "Une seule manche décide du match"
                : "Le premier à " + (n / 2 + 1) + " manches gagne");
    }

    private String nameOr(EditText e, String fallback) {
        String s = e.getText().toString().trim();
        return s.isEmpty() ? fallback : s;
    }

    private void updateServeLabels() {
        serveA.setText(nameOr(nameA, "Joueur 1"));
        serveB.setText(nameOr(nameB, "Joueur 2"));
    }

    private void start() {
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

        String a = nameOr(nameA, "Joueur 1");
        String b = nameOr(nameB, "Joueur 2");
        int n = selectedBestOf();

        int server;
        int sid = firstServer.getCheckedRadioButtonId();
        if (sid == R.id.serveA) server = Match.A;
        else if (sid == R.id.serveB) server = Match.B;
        else {
            server = new Random().nextInt(2);
            Toast.makeText(this, (server == Match.A ? a : b) + " commence au service",
                    Toast.LENGTH_LONG).show();
        }

        prefs.edit()
                .putString("nameA", nameA.getText().toString().trim())
                .putString("nameB", nameB.getText().toString().trim())
                .putInt("points", pts)
                .putInt("sideSwitchAt", side)
                .putBoolean("winByTwo", winByTwo.isChecked())
                .putInt("bestOf", n)
                .apply();

        Intent i = new Intent(this, MatchActivity.class);
        i.putExtra(MatchActivity.EXTRA_MATCH,
                new Match(a, b, n, pts, winByTwo.isChecked(), side, server));
        startActivity(i);
    }
}
