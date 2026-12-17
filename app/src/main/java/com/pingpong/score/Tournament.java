package com.pingpong.score;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tournoi : poules (chacun contre tous) puis tableau à élimination directe.
 * 3 à 5 joueurs : 1 poule ; 6 à 8 : 2 poules ; 9 à 16 : 4 poules.
 * Java pur, sans dépendance Android : testable.
 */
public class Tournament implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final int MIN_PLAYERS = 3;
    public static final int MAX_PLAYERS = 16;

    /** Un match du tournoi. Les scores sont du point de vue de p1. */
    public static class TMatch implements Serializable {
        private static final long serialVersionUID = 1L;
        public final int id;
        public int p1 = -1, p2 = -1;     // index des joueurs, -1 = pas encore connu
        public int winner = -1;          // index du joueur vainqueur
        public int g1, g2;               // manches gagnées
        public int[][] scores = new int[0][];
        public final int pool;           // numéro de poule, -1 pour le tableau
        public final int round, slot;    // position dans le tableau

        TMatch(int id, int pool, int round, int slot) {
            this.id = id;
            this.pool = pool;
            this.round = round;
            this.slot = slot;
        }

        public boolean isDone() { return winner >= 0; }
        public boolean isReady() { return p1 >= 0 && p2 >= 0 && !isDone(); }
        public boolean isPool() { return pool >= 0; }
    }

    /** Ligne du classement d'une poule. */
    public static class Row {
        public final int player;
        public int played, wins, losses, gamesFor, gamesAgainst, pointsFor, pointsAgainst;
        Row(int player) { this.player = player; }
        public int gameDiff() { return gamesFor - gamesAgainst; }
        public int pointDiff() { return pointsFor - pointsAgainst; }
    }

    public final String name;
    public final List<String> players;
    public final int pointsToWin;
    public final boolean winByTwo;
    public final int sideSwitchAt;
    public final int poolBestOf, finalBestOf;
    public final long created = System.currentTimeMillis();

    public final List<List<Integer>> pools = new ArrayList<>();
    public final List<TMatch> poolMatches = new ArrayList<>();
    /** Tours du tableau, null tant que les poules ne sont pas terminées. */
    private List<List<TMatch>> rounds = null;
    private final int qualifiersPerPool;
    private int nextId = 0;

    /**
     * @param randomDraw vrai : tirage au sort ; faux : l'ordre saisi sert de
     *                   classement (le premier est tête de série n°1).
     */
    public Tournament(String name, List<String> players, boolean randomDraw,
                      int pointsToWin, boolean winByTwo, int sideSwitchAt,
                      int poolBestOf, int finalBestOf, Random rnd) {
        int n = players.size();
        if (n < MIN_PLAYERS || n > MAX_PLAYERS) {
            throw new IllegalArgumentException("Entre " + MIN_PLAYERS + " et "
                    + MAX_PLAYERS + " joueurs");
        }
        this.name = name;
        this.players = new ArrayList<>(players);
        this.pointsToWin = pointsToWin;
        this.winByTwo = winByTwo;
        this.sideSwitchAt = sideSwitchAt;
        this.poolBestOf = poolBestOf;
        this.finalBestOf = finalBestOf;

        int numPools = poolCountFor(n);
        qualifiersPerPool = qualifiersFor(n);

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(i);
        if (randomDraw) Collections.shuffle(order, rnd);

        // Répartition en serpentin : les têtes de série sont dans des poules différentes
        for (int p = 0; p < numPools; p++) pools.add(new ArrayList<>());
        for (int k = 0; k < n; k++) {
            int row = k / numPools;
            int col = (row % 2 == 0) ? k % numPools : numPools - 1 - k % numPools;
            pools.get(col).add(order.get(k));
        }

        for (int p = 0; p < numPools; p++) addRoundRobin(p, pools.get(p));
        buildBracketIfReady();
    }

    public static int poolCountFor(int n) {
        if (n <= 5) return 1;
        if (n <= 8) return 2;
        return 4;
    }

    public static int qualifiersFor(int n) {
        if (poolCountFor(n) == 1) return n <= 4 ? 2 : 4;
        return 2;
    }

    /** Résumé de la formule, affiché à la création. */
    public static String formatSummary(int n) {
        if (n < MIN_PLAYERS) return "Ajoute au moins " + MIN_PLAYERS + " joueurs.";
        if (n > MAX_PLAYERS) return "Maximum " + MAX_PLAYERS + " joueurs.";
        int pools = poolCountFor(n);
        int q = qualifiersFor(n);
        int total = pools * q;
        String phase = total == 2 ? "finale" : total == 4 ? "demi-finales" : "quarts de finale";
        String poolsText = pools == 1 ? "1 poule de " + n
                : pools + " poules de " + (n / pools) + (n % pools != 0 ? "-" + (n / pools + 1) : "");
        return poolsText + " (chacun contre tous), puis les " + q + " premiers "
                + (pools == 1 ? "" : "de chaque poule ") + "en " + phase + ".";
    }

    /** Méthode du cercle : chaque joueur rencontre tous les autres une fois. */
    private void addRoundRobin(int pool, List<Integer> members) {
        List<Integer> list = new ArrayList<>(members);
        if (list.size() % 2 == 1) list.add(-1);   // exempt
        int m = list.size();
        for (int r = 0; r < m - 1; r++) {
            for (int i = 0; i < m / 2; i++) {
                int a = list.get(i), b = list.get(m - 1 - i);
                if (a >= 0 && b >= 0) {
                    TMatch t = new TMatch(nextId++, pool, -1, -1);
                    t.p1 = a;
                    t.p2 = b;
                    poolMatches.add(t);
                }
            }
            list.add(1, list.remove(m - 1));
        }
    }

    // ---------- Poules ----------

    public boolean poolsDone() {
        for (TMatch t : poolMatches) if (!t.isDone()) return false;
        return true;
    }

    public List<TMatch> poolMatches(int pool) {
        List<TMatch> l = new ArrayList<>();
        for (TMatch t : poolMatches) if (t.pool == pool) l.add(t);
        return l;
    }

    /** Classement : victoires, puis différence de manches, puis de points, puis confrontation directe. */
    public List<Row> standings(int pool) {
        List<Row> rows = new ArrayList<>();
        for (int p : pools.get(pool)) rows.add(new Row(p));
        for (TMatch t : poolMatches(pool)) {
            if (!t.isDone()) continue;
            Row r1 = find(rows, t.p1), r2 = find(rows, t.p2);
            r1.played++;
            r2.played++;
            if (t.winner == t.p1) { r1.wins++; r2.losses++; } else { r2.wins++; r1.losses++; }
            r1.gamesFor += t.g1; r1.gamesAgainst += t.g2;
            r2.gamesFor += t.g2; r2.gamesAgainst += t.g1;
            for (int[] s : t.scores) {
                r1.pointsFor += s[0]; r1.pointsAgainst += s[1];
                r2.pointsFor += s[1]; r2.pointsAgainst += s[0];
            }
        }
        Collections.sort(rows, (a, b) -> {
            if (a.wins != b.wins) return b.wins - a.wins;
            if (a.gameDiff() != b.gameDiff()) return b.gameDiff() - a.gameDiff();
            if (a.pointDiff() != b.pointDiff()) return b.pointDiff() - a.pointDiff();
            int h = headToHead(pool, a.player, b.player);
            if (h != 0) return h;
            return players.get(a.player).compareToIgnoreCase(players.get(b.player));
        });
        return rows;
    }

    /** -1 si a a battu b, 1 si b a battu a, 0 sinon. */
    private int headToHead(int pool, int a, int b) {
        for (TMatch t : poolMatches(pool)) {
            if (!t.isDone()) continue;
            if ((t.p1 == a && t.p2 == b) || (t.p1 == b && t.p2 == a)) {
                return t.winner == a ? -1 : 1;
            }
        }
        return 0;
    }

    private static Row find(List<Row> rows, int player) {
        for (Row r : rows) if (r.player == player) return r;
        throw new IllegalStateException();
    }

    public int qualifiersPerPool() { return qualifiersPerPool; }

    // ---------- Tableau ----------

    public List<List<TMatch>> rounds() { return rounds; }

    private void buildBracketIfReady() {
        if (rounds != null || !poolsDone()) return;
        int np = pools.size();
        List<int[]> firstRound = new ArrayList<>();   // {joueur1, joueur2}
        if (np == 1) {
            List<Row> s = standings(0);
            if (qualifiersPerPool == 2) {
                firstRound.add(new int[]{s.get(0).player, s.get(1).player});
            } else {
                firstRound.add(new int[]{s.get(0).player, s.get(3).player});
                firstRound.add(new int[]{s.get(1).player, s.get(2).player});
            }
        } else if (np == 2) {
            List<Row> a = standings(0), b = standings(1);
            firstRound.add(new int[]{a.get(0).player, b.get(1).player});
            firstRound.add(new int[]{b.get(0).player, a.get(1).player});
        } else {
            List<Row> a = standings(0), b = standings(1), c = standings(2), d = standings(3);
            firstRound.add(new int[]{a.get(0).player, b.get(1).player});
            firstRound.add(new int[]{c.get(0).player, d.get(1).player});
            firstRound.add(new int[]{b.get(0).player, a.get(1).player});
            firstRound.add(new int[]{d.get(0).player, c.get(1).player});
        }

        rounds = new ArrayList<>();
        List<TMatch> r0 = new ArrayList<>();
        for (int i = 0; i < firstRound.size(); i++) {
            TMatch t = new TMatch(nextId++, -1, 0, i);
            t.p1 = firstRound.get(i)[0];
            t.p2 = firstRound.get(i)[1];
            r0.add(t);
        }
        rounds.add(r0);
        int size = firstRound.size() / 2;
        int r = 1;
        while (size >= 1) {
            List<TMatch> round = new ArrayList<>();
            for (int i = 0; i < size; i++) round.add(new TMatch(nextId++, -1, r, i));
            rounds.add(round);
            size /= 2;
            r++;
        }
    }

    public static String roundName(int matchesInRound) {
        switch (matchesInRound) {
            case 1: return "Finale";
            case 2: return "Demi-finales";
            case 4: return "Quarts de finale";
            default: return "Huitièmes de finale";
        }
    }

    // ---------- Résultats ----------

    public TMatch match(int id) {
        for (TMatch t : poolMatches) if (t.id == id) return t;
        if (rounds != null) {
            for (List<TMatch> round : rounds) for (TMatch t : round) if (t.id == id) return t;
        }
        return null;
    }

    public int bestOfFor(TMatch t) { return t.isPool() ? poolBestOf : finalBestOf; }

    /** Enregistre le résultat (scores du point de vue de p1). */
    public void recordResult(int id, int winner, int g1, int g2, int[][] scores) {
        TMatch t = match(id);
        if (t == null || t.isDone() || (winner != t.p1 && winner != t.p2)) return;
        t.winner = winner;
        t.g1 = g1;
        t.g2 = g2;
        t.scores = scores;
        if (t.isPool()) {
            buildBracketIfReady();
        } else if (t.round + 1 < rounds.size()) {
            TMatch next = rounds.get(t.round + 1).get(t.slot / 2);
            if (t.slot % 2 == 0) next.p1 = winner; else next.p2 = winner;
        }
    }

    /** Peut-on effacer ce résultat sans casser la suite du tournoi ? */
    public boolean canClear(int id) {
        TMatch t = match(id);
        if (t == null || !t.isDone()) return false;
        if (t.isPool()) return rounds == null || !anyBracketMatchDone();
        if (t.round + 1 >= rounds.size()) return true;
        return !rounds.get(t.round + 1).get(t.slot / 2).isDone();
    }

    private boolean anyBracketMatchDone() {
        for (List<TMatch> round : rounds) for (TMatch t : round) if (t.isDone()) return true;
        return false;
    }

    public void clearResult(int id) {
        if (!canClear(id)) return;
        TMatch t = match(id);
        t.winner = -1;
        t.g1 = t.g2 = 0;
        t.scores = new int[0][];
        if (t.isPool()) {
            rounds = null;   // le tableau sera refait quand les poules seront finies
        } else if (t.round + 1 < rounds.size()) {
            TMatch next = rounds.get(t.round + 1).get(t.slot / 2);
            if (t.slot % 2 == 0) next.p1 = -1; else next.p2 = -1;
        }
    }

    /** Vainqueur du tournoi, ou -1. */
    public int champion() {
        if (rounds == null) return -1;
        TMatch fin = rounds.get(rounds.size() - 1).get(0);
        return fin.winner;
    }

    public boolean isFinished() { return champion() >= 0; }

    /** Matchs prêts à être joués (les deux joueurs connus, pas encore joués). */
    public List<TMatch> readyMatches() {
        List<TMatch> l = new ArrayList<>();
        for (TMatch t : poolMatches) if (t.isReady()) l.add(t);
        if (rounds != null) {
            for (List<TMatch> round : rounds) for (TMatch t : round) if (t.isReady()) l.add(t);
        }
        return l;
    }

    public int totalMatches() {
        int n = poolMatches.size();
        if (rounds != null) for (List<TMatch> r : rounds) n += r.size();
        else n += pools.size() * qualifiersPerPool - 1;
        return n;
    }

    public int playedMatches() {
        int n = 0;
        for (TMatch t : poolMatches) if (t.isDone()) n++;
        if (rounds != null) for (List<TMatch> r : rounds) for (TMatch t : r) if (t.isDone()) n++;
        return n;
    }

    public String name(int player) { return player >= 0 ? players.get(player) : "?"; }

    public static String poolLetter(int pool) { return String.valueOf((char) ('A' + pool)); }
}
