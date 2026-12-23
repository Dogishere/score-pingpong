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

    /**
     * Refait les équipes en mélangeant au maximum : parmi de nombreux tirages au sort,
     * garde celui qui laisse ensemble le moins de coéquipiers de la répartition
     * précédente (le hasard départage les tirages équivalents).
     */
    public static List<Team> split(List<String> players, List<Team> previous, Random rnd) {
        if (previous == null || previous.isEmpty()) return split(players, rnd);
        java.util.Map<String, Integer> oldTeam = new java.util.HashMap<>();
        for (int i = 0; i < previous.size(); i++) {
            for (String m : previous.get(i).members) oldTeam.put(m.trim().toLowerCase(), i);
        }
        List<Team> best = null;
        int bestKept = Integer.MAX_VALUE;
        for (int attempt = 0; attempt < 400; attempt++) {
            List<Team> cand = split(players, rnd);
            int kept = 0;
            for (Team t : cand) {
                for (int i = 0; i < t.members.size(); i++) {
                    for (int j = i + 1; j < t.members.size(); j++) {
                        Integer a = oldTeam.get(t.members.get(i).trim().toLowerCase());
                        Integer b = oldTeam.get(t.members.get(j).trim().toLowerCase());
                        if (a != null && a.equals(b)) kept++;
                    }
                }
            }
            if (kept < bestKept) {
                bestKept = kept;
                best = cand;
            }
        }
        return best;
    }
}
