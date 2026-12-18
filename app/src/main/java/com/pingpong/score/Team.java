package com.pingpong.score;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Une équipe (nom + joueurs) et la répartition automatique. Java pur, testable. */
public class Team {

    public static final int MAX_SIZE = 5;

    public String name;
    public final ArrayList<String> members = new ArrayList<>();

    /** Noms par défaut : les couleurs enregistrées (annoncées avec la vraie voix). */
    public static final String[] COLORS = {"Bleu", "Rouge", "Vert"};

    public static String defaultName(int index) {
        return index < COLORS.length ? COLORS[index] : "Équipe " + (index + 1);
    }

    public Team(String name) {
        this.name = name;
    }

    /**
     * Répartit les joueurs au hasard en équipes de MAX_SIZE au plus, avec le moins
     * d'équipes possible (2 au minimum) et des tailles qui diffèrent d'au plus 1 (ex. 11 → 4, 4, 3).
     */
    public static List<Team> split(List<String> players, Random rnd) {
        List<String> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled, rnd);
        int n = shuffled.size();
        // Au moins 2 équipes pour pouvoir jouer un match
        int count = Math.max(n >= 2 ? 2 : 1, (n + MAX_SIZE - 1) / MAX_SIZE);
        List<Team> teams = new ArrayList<>();
        for (int i = 0; i < count; i++) teams.add(new Team(defaultName(i)));
        for (int i = 0; i < n; i++) teams.get(i % count).members.add(shuffled.get(i));
        return teams;
    }
}
