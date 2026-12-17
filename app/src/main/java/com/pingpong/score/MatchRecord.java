package com.pingpong.score;

import java.util.List;

/** Un match terminé, tel qu'il est enregistré dans l'historique. */
public class MatchRecord {
    public final long id;          // = heure de début, sert d'identifiant
    public final long end;
    public final String nameA, nameB;
    public final int winner;       // Match.A ou Match.B
    public final int gamesA, gamesB;
    public final int[][] scores;   // score de chaque manche {a, b}
    public final int pointsToWin, bestOf;

    public MatchRecord(long id, long end, String nameA, String nameB, int winner,
                  int gamesA, int gamesB, int[][] scores, int pointsToWin, int bestOf) {
        this.id = id;
        this.end = end;
        this.nameA = nameA;
        this.nameB = nameB;
        this.winner = winner;
        this.gamesA = gamesA;
        this.gamesB = gamesB;
        this.scores = scores;
        this.pointsToWin = pointsToWin;
        this.bestOf = bestOf;
    }

    public static MatchRecord fromMatch(Match m, long end) {
        List<int[]> g = m.finishedGames();
        int[][] scores = new int[g.size()][];
        for (int i = 0; i < g.size(); i++) scores[i] = g.get(i).clone();
        return new MatchRecord(m.startTime(), end, m.name(Match.A), m.name(Match.B),
                m.matchWinner(), m.games(Match.A), m.games(Match.B), scores,
                m.pointsToWin(), m.bestOf());
    }

    public String name(int p) { return p == Match.A ? nameA : nameB; }
    public String winnerName() { return name(winner); }
    public long durationMs() { return Math.max(0, end - id); }
}
