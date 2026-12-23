package com.pingpong.score;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Équipes : liste des joueurs présents, répartition automatique en équipes de 5 au plus,
 * ou composition à la main (créer, renommer, déplacer, retirer).
 */
public class TeamsActivity extends Activity {

    private TeamStore store;
    private List<String> present;
    private List<Team> teams;
    private LinearLayout content;
    private AutoCompleteTextView newPlayer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new TeamStore(this);
        present = store.loadPresent();
        teams = store.loadTeams();

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(Ui.header(this, "Équipes"));
        TextView intro = Ui.text(this, "Équipes de " + Team.MAX_SIZE + " joueurs au plus. "
                + "Pendant chaque manche, les joueurs d'une équipe se relaient : l'app annonce "
                + "qui entre.", 14, R.color.muted, false);
        intro.setPadding(0, Ui.dp(this, 10), 0, 0);
        root.addView(intro);

        // Ajout d'un joueur présent
        root.addView(Ui.section(this, "Ajouter un joueur présent"));
        LinearLayout addRow = new LinearLayout(this);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        newPlayer = new AutoCompleteTextView(this);
        styleField(newPlayer);
        newPlayer.setHint("Nom du joueur");
        newPlayer.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        newPlayer.setImeOptions(EditorInfo.IME_ACTION_DONE);
        newPlayer.setThreshold(1);
        newPlayer.setOnEditorActionListener((v, id, e) -> {
            addPresent();
            return true;
        });
        newPlayer.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line,
                new Stats(new HistoryStore(this).load()).names()));
        addRow.addView(newPlayer, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f));
        TextView add = Ui.button(this, "+ Ajouter");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 52));
        alp.leftMargin = Ui.dp(this, 8);
        addRow.addView(add, alp);
        add.setOnClickListener(v -> addPresent());
        root.addView(addRow);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content);
        render();
    }

    private void save() {
        store.savePresent(present);
        store.saveTeams(teams);
    }

    // ---------- Joueurs présents ----------

    private void addPresent() {
        String n = newPlayer.getText().toString().trim();
        if (n.isEmpty()) return;
        for (String p : present) {
            if (Stats.key(p).equals(Stats.key(n))) {
                Toast.makeText(this, n + " est déjà dans la liste", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        present.add(n);
        newPlayer.setText("");
        save();
        render();
    }

    private Team teamOf(String player) {
        for (Team t : teams) for (String m : t.members) if (Stats.key(m).equals(Stats.key(player))) return t;
        return null;
    }

    private List<String> unassigned() {
        List<String> l = new ArrayList<>();
        for (String p : present) if (teamOf(p) == null) l.add(p);
        return l;
    }

    // ---------- Affichage ----------

    private void render() {
        content.removeAllViews();

        // Joueurs présents
        content.addView(Ui.section(this, "Joueurs présents (" + present.size() + ")"));
        if (present.isEmpty()) {
            content.addView(Ui.text(this, "Ajoute les joueurs présents, puis répartis-les en équipes.",
                    14, R.color.muted, false));
        } else {
            LinearLayout card = Ui.card(this);
            for (int i = 0; i < present.size(); i++) {
                final String p = present.get(i);
                Team t = teamOf(p);
                card.addView(row(p, t == null ? "sans équipe" : t.name, null, () -> {
                    if (t != null) t.members.remove(p);
                    present.remove(p);
                    save();
                    render();
                }));
            }
            content.addView(card);

            TextView split = Ui.primaryButton(this, "Répartir au hasard en équipes de "
                    + Team.MAX_SIZE + " max");
            split.setOnClickListener(v -> {
                if (present.size() < 2) {
                    Toast.makeText(this, "Il faut au moins 2 joueurs", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (teams.isEmpty()) {
                    doSplit();
                } else {
                    new AlertDialog.Builder(this)
                            .setMessage("Refaire les équipes au hasard ? Les équipes actuelles "
                                    + "seront remplacées.")
                            .setPositiveButton("Répartir", (d, w) -> doSplit())
                            .setNegativeButton("Annuler", null)
                            .show();
                }
            });
            content.addView(split);
        }

        // Équipes
        content.addView(Ui.section(this, "Équipes (" + teams.size() + ")"));
        for (int i = 0; i < teams.size(); i++) content.addView(teamCard(teams.get(i), i));

        TextView newTeam = Ui.button(this, "+ Nouvelle équipe");
        newTeam.setOnClickListener(v -> {
            // Première couleur libre (Bleu, Rouge, Vert), sinon "Équipe N"
            String n = null;
            for (int k = 0; n == null; k++) {
                String cand = Team.defaultName(k);
                boolean taken = false;
                for (Team t : teams) if (Phrase.nameKey(t.name).equals(Phrase.nameKey(cand))) taken = true;
                if (!taken) n = cand;
            }
            teams.add(new Team(n));
            save();
            render();
        });
        content.addView(newTeam);

        if (teams.size() >= 2) {
            TextView hint = Ui.text(this, "Sur l'accueil, choisis « Équipes » pour lancer un match "
                    + "entre deux équipes. Dans un tournoi, utilise les noms des équipes comme "
                    + "participants.", 13, R.color.muted, false);
            hint.setPadding(0, Ui.dp(this, 16), 0, 0);
            content.addView(hint);
        }
    }

    private void doSplit() {
        // Mélange au maximum par rapport aux équipes actuelles
        teams = new ArrayList<>(Team.split(present, teams, new Random()));
        save();
        render();
        Toast.makeText(this, teams.size() + " équipes formées", Toast.LENGTH_SHORT).show();
    }

    private LinearLayout teamCard(Team team, int index) {
        LinearLayout c = Ui.card(this);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, 0, Ui.dp(this, 6));
        android.view.View dot = new android.view.View(this);
        dot.setBackgroundResource(index % 2 == 0 ? R.drawable.dot_a : R.drawable.dot_b);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12));
        dlp.setMarginEnd(Ui.dp(this, 10));
        head.addView(dot, dlp);
        TextView name = Ui.text(this, team.name, 20, R.color.text, false);
        name.setTypeface(Ui.condensed(this));
        name.setOnClickListener(v -> rename(team));
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        int size = team.members.size();
        head.addView(Ui.text(this, size + (size > 1 ? " joueurs" : " joueur"), 13,
                size > Team.MAX_SIZE ? R.color.bad : R.color.muted, false));
        TextView del = smallAction("✕");
        del.setContentDescription("Supprimer l'équipe");
        del.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Supprimer « " + team.name + " » ? Ses joueurs restent dans la liste.")
                .setPositiveButton("Supprimer", (d, w) -> {
                    teams.remove(team);
                    save();
                    render();
                })
                .setNegativeButton("Annuler", null)
                .show());
        head.addView(del);
        c.addView(head);

        for (int i = 0; i < team.members.size(); i++) {
            final String m = team.members.get(i);
            c.addView(row((i + 1) + ".  " + m, null, () -> moveDialog(team, m), () -> {
                team.members.remove(m);
                save();
                render();
            }));
        }

        TextView addMember = Ui.text(this, "+ Ajouter un joueur", 15, R.color.accent, true);
        addMember.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        addMember.setOnClickListener(v -> addMemberDialog(team));
        c.addView(addMember);

        TextView renameHint = Ui.text(this, "Touche le nom de l'équipe pour le changer.",
                12, R.color.muted, false);
        if (index == 0) c.addView(renameHint);
        return c;
    }

    /** Ligne : texte, sous-texte facultatif, bouton déplacer (⇄) facultatif, bouton retirer (✕). */
    private LinearLayout row(String label, String sub, Runnable onMove, Runnable onRemove) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(this, 46));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, label, 16, R.color.text, false));
        if (sub != null) texts.addView(Ui.text(this, sub, 12, R.color.muted, false));
        r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        if (onMove != null) {
            TextView mv = smallAction("⇄");
            mv.setContentDescription("Changer d'équipe");
            mv.setOnClickListener(v -> onMove.run());
            r.addView(mv);
        }
        TextView rm = smallAction("✕");
        rm.setContentDescription("Retirer");
        rm.setOnClickListener(v -> onRemove.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        lp.setMarginStart(Ui.dp(this, 6));
        r.addView(rm, lp);
        return r;
    }

    private TextView smallAction(String label) {
        TextView t = Ui.text(this, label, 16, R.color.text, true);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundResource(R.drawable.small_btn);
        t.setClickable(true);
        t.setFocusable(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        return t;
    }

    // ---------- Dialogues ----------

    private void rename(Team team) {
        EditText input = dialogField(team.name);
        new AlertDialog.Builder(this)
                .setTitle("Nom de l'équipe")
                .setView(wrap(input))
                .setPositiveButton("OK", (d, w) -> {
                    String n = input.getText().toString().trim();
                    if (!n.isEmpty() && !n.equals(team.name)) {
                        team.name = uniqueName(n);
                        save();
                        render();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void moveDialog(Team from, String player) {
        List<Team> others = new ArrayList<>();
        for (Team t : teams) if (t != from) others.add(t);
        if (others.isEmpty()) {
            Toast.makeText(this, "Crée d'abord une autre équipe", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[others.size()];
        for (int i = 0; i < others.size(); i++) {
            labels[i] = others.get(i).name + "  (" + others.get(i).members.size() + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Déplacer " + player + " vers…")
                .setItems(labels, (d, w) -> {
                    Team to = others.get(w);
                    if (to.members.size() >= Team.MAX_SIZE) {
                        Toast.makeText(this, to.name + " a déjà " + Team.MAX_SIZE + " joueurs",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    from.members.remove(player);
                    to.members.add(player);
                    save();
                    render();
                })
                .show();
    }

    private void addMemberDialog(Team team) {
        if (team.members.size() >= Team.MAX_SIZE) {
            Toast.makeText(this, team.name + " a déjà " + Team.MAX_SIZE + " joueurs",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> free = unassigned();
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Ajouter à " + team.name);
        if (!free.isEmpty()) {
            String[] items = new String[free.size() + 1];
            for (int i = 0; i < free.size(); i++) items[i] = free.get(i);
            items[free.size()] = "Autre joueur…";
            b.setItems(items, (d, w) -> {
                if (w < free.size()) {
                    team.members.add(free.get(w));
                    save();
                    render();
                } else {
                    newMemberDialog(team);
                }
            });
            b.show();
        } else {
            newMemberDialog(team);
        }
    }

    private void newMemberDialog(Team team) {
        EditText input = dialogField("");
        input.setHint("Nom du joueur");
        new AlertDialog.Builder(this)
                .setTitle("Ajouter à " + team.name)
                .setView(wrap(input))
                .setPositiveButton("Ajouter", (d, w) -> {
                    String n = input.getText().toString().trim();
                    if (n.isEmpty()) return;
                    if (teamOf(n) != null) {
                        Toast.makeText(this, n + " est déjà dans " + teamOf(n).name,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    boolean known = false;
                    for (String p : present) if (Stats.key(p).equals(Stats.key(n))) known = true;
                    if (!known) present.add(n);
                    team.members.add(n);
                    save();
                    render();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private String uniqueName(String base) {
        String n = base;
        int k = 2;
        while (true) {
            boolean taken = false;
            for (Team t : teams) if (Phrase.nameKey(t.name).equals(Phrase.nameKey(n))) taken = true;
            if (!taken) return n;
            n = base + " " + k++;
        }
    }

    private EditText dialogField(String value) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setText(value);
        e.setSelectAllOnFocus(true);
        return e;
    }

    private LinearLayout wrap(EditText e) {
        LinearLayout box = new LinearLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return box;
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

    @SuppressWarnings("unused")
    private static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
}
