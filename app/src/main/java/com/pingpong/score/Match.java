package com.pingpong.score;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Logique d'un match de tennis de table (simple).
 * Règles : manche en N points (réglable, 11 par défaut), 2 points d'écart
 * (désactivable), service change tous les 2 points puis à chaque point à
 * partir de l'égalité N-1 partout (10-10 pour une manche en 11). Le joueur qui a servi en
 * premier dans une manche reçoit en premier dans la suivante.
 * Aucune dépendance Android : testable en Java pur.
 */
public class Match implements Serializable {

    public static final int A = 0;
    public static final int B = 1;

    private final String[] names;
    private final int bestOf;          // 1, 3, 5, 7...
    private final int pointsToWin;     // ex. 5, 11, 21
    private final boolean winByTwo;
    private final int sideSwitchAt;    // changement de côté en cours de manche (0 = jamais)
    private final int firstServer;     // A ou B, premier serveur du match
    private final long startTime = System.currentTimeMillis();

    private int[] points = new int[2];
    private int[] games = new int[2];
    private final List<int[]> finishedGames = new ArrayList<>();
    private final Deque<Snapshot> history = new ArrayDeque<>();

    // Mode équipes : effectif de chaque équipe (null en 1 contre 1)
    private ArrayList<String> rosterA = null, rosterB = null;
    // Tirage au sort de l'ordre de passage : fixé au début du match (annuler reste cohérent)
    private final long relaySeed = new java.util.Random().nextLong();

    private static class Snapshot implements Serializable {
        final int[] points, games;
        final int finishedCount;
        Snapshot(int[] p, int[] g, int count) {
            points = p.clone();
            games = g.clone();
            finishedCount = count;
        }
    }

    public Match(String nameA, String nameB, int bestOf, int pointsToWin,
                 boolean winByTwo, int sideSwitchAt, int firstServer) {
        this.sideSwitchAt = Math.max(0, sideSwitchAt);
        this.names = new String[]{nameA, nameB};
        this.bestOf = bestOf;
        this.pointsToWin = pointsToWin;
        this.winByTwo = winByTwo;
        this.firstServer = firstServer;
    }

    // ---- Actions ----

    /** Donne un point au joueur. Ne fait rien si le match est terminé. */
    public void addPoint(int player) {
        if (isMatchOver()) return;
        history.push(new Snapshot(points, games, finishedGames.size()));
        points[player]++;
        if (isGameWon()) {
            games[player]++;
            finishedGames.add(points.clone());
            points = new int[2];
        }
    }

    /** Annule le dernier point (y compris celui qui a terminé une manche). */
    public boolean undo() {
        if (history.isEmpty()) return false;
        Snapshot s = history.pop();
        points = s.points.clone();
        games = s.games.clone();
        while (finishedGames.size() > s.finishedCount) {
            finishedGames.remove(finishedGames.size() - 1);
        }
        return true;
    }

    // ---- État ----

    private boolean isGameWon() {
        int hi = Math.max(points[A], points[B]);
        int lo = Math.min(points[A], points[B]);
        return hi >= pointsToWin && (!winByTwo || hi - lo >= 2);
    }

    public int gamesToWin() { return bestOf / 2 + 1; }

    public boolean isMatchOver() {
        return games[A] >= gamesToWin() || games[B] >= gamesToWin();
    }

    /** Vainqueur du match, ou -1 si en cours. */
    public int matchWinner() {
        if (games[A] >= gamesToWin()) return A;
        if (games[B] >= gamesToWin()) return B;
        return -1;
    }

    /** Index (0 = première) de la manche en cours. */
    public int currentGameIndex() { return finishedGames.size(); }

    /** Joueur qui sert le prochain point. */
    public int server() {
        int gameFirst = (currentGameIndex() % 2 == 0) ? firstServer : other(firstServer);
        int total = points[A] + points[B];
        int d = pointsToWin - 1;
        int turn = isDeuce() ? (total - 2 * d) % 2 : (total / 2) % 2;
        return turn == 0 ? gameFirst : other(gameFirst);
    }

    /** Vrai à l'égalité N-1 partout ou au-delà (service à chaque point). */
    public boolean isDeuce() {
        int d = pointsToWin - 1;
        return winByTwo && d > 0 && points[A] >= d && points[B] >= d;
    }

    /** Balle de manche (ou de match) pour ce joueur ? */
    public boolean hasGamePoint(int player) {
        if (isMatchOver()) return false;
        int me = points[player], them = points[other(player)];
        return me + 1 >= pointsToWin && (!winByTwo || me + 1 - them >= 2);
    }

    public boolean hasMatchPoint(int player) {
        return hasGamePoint(player) && games[player] == gamesToWin() - 1;
    }

    // ---- Côtés ----

    /** Manche décisive : les deux joueurs sont à une manche de la victoire. */
    public boolean isDecidingGame() {
        return !isMatchOver()
                && games[A] == gamesToWin() - 1 && games[B] == gamesToWin() - 1;
    }

    /** Score auquel on change de côté en cours de manche (0 = jamais). */
    public int sideSwitchAt() { return sideSwitchAt; }

    /**
     * Vrai si les joueurs ont changé de côté par rapport au début du match :
     * changement à chaque nouvelle manche, plus un changement dans chaque
     * manche dès qu'un joueur atteint sideSwitchAt points.
     */
    public boolean sidesSwapped() {
        boolean swapped = currentGameIndex() % 2 == 1;
        if (!isMatchOver() && sideSwitchAt > 0
                && Math.max(points[A], points[B]) >= sideSwitchAt) {
            swapped = !swapped;
        }
        return swapped;
    }

    public long startTime() { return startTime; }

    // ---- Équipes et relais ----

    /** Passe le match en mode équipes : names(A/B) deviennent les noms d'équipe. */
    public Match withRosters(List<String> a, List<String> b) {
        if (a != null && b != null && !a.isEmpty() && !b.isEmpty()) {
            rosterA = new ArrayList<>(a);
            rosterB = new ArrayList<>(b);
        }
        return this;
    }

    public boolean isTeamMatch() { return rosterA != null; }

    public List<String> roster(int team) { return team == A ? rosterA : rosterB; }

    /** Balles par passage : 2 services pour chaque joueur en jeu. */
    public static final int RELAY_BLOCK = 4;

    /**
     * Numéro du passage en cours depuis le début du match. Chaque manche commence
     * un nouveau passage ; ensuite on change toutes les RELAY_BLOCK balles jouées.
     */
    public int relayBlock() {
        int blocks = 0;
        for (int[] g : finishedGames) {
            blocks += (g[A] + g[B] + RELAY_BLOCK - 1) / RELAY_BLOCK;
        }
        return blocks + (points[A] + points[B]) / RELAY_BLOCK;
    }

    /** Index dans l'effectif du joueur en jeu : la file continue d'une manche à l'autre. */
    public int activeIndex(int team) {
        return queueIndex(team, relayBlock());
    }

    // Séquence des passages (calculée une fois, recalculable : ne dépend que du tirage)
    private transient int[] seqA, seqB;

    /**
     * Joueur (index dans l'effectif) au passage n° block.
     * Équipe A : ordre tiré au sort à chaque tour. Équipe B : chacun passe aussi une
     * fois par tour, mais l'adversaire est choisi pour varier les duels (celui que le
     * joueur de A a le moins affronté, jamais son dernier adversaire si possible).
     * Personne n'enchaîne deux passages. Tout est fixé par le tirage du début de match,
     * donc annuler un point remet exactement les mêmes joueurs.
     */
    private int queueIndex(int team, int block) {
        if (roster(team).size() == 1) return 0;
        ensureSequence(block);
        return team == A ? seqA[block] : seqB[block];
    }

    private void ensureSequence(int block) {
        if (seqA != null && block < seqA.length) return;
        int len = Math.max(64, block * 2 + 1);
        int nA = rosterA.size(), nB = rosterB.size();
        int[] sa = new int[len], sb = new int[len];
        for (int i = 0; i < len; i++) sa[i] = nA == 1 ? 0 : tourOrder(A, i / nA)[i % nA];

        java.util.Random rnd = new java.util.Random(relaySeed ^ 0x5DEECE66DL);
        int[][] met = new int[nA][nB];
        int[] lastOpp = new int[nA];
        java.util.Arrays.fill(lastOpp, -1);
        java.util.List<Integer> remaining = new ArrayList<>();
        int prevB = -1;
        for (int i = 0; i < len; i++) {
            if (remaining.isEmpty()) for (int j = 0; j < nB; j++) remaining.add(j);   // nouveau tour
            int pa = sa[i];
            int best = -1;
            double bestScore = Double.MAX_VALUE;
            for (int c : remaining) {
                if (c == prevB && remaining.size() > 1) continue;   // pas deux passages d'affilée
                double score = met[pa][c] * 10 + (c == lastOpp[pa] && nB > 1 ? 100 : 0)
                        + rnd.nextDouble();                          // le hasard départage
                if (score < bestScore) { bestScore = score; best = c; }
            }
            if (nB == 1) best = 0;
            sb[i] = best;
            remaining.remove(Integer.valueOf(best));
            met[pa][best]++;
            lastOpp[pa] = best;
            prevB = best;
        }
        seqA = sa;
        seqB = sb;
    }

    /** Ordre de passage du tour n° tour pour cette équipe (toujours le même pour un match). */
    private int[] tourOrder(int team, int tour) {
        int n = roster(team).size();
        int[] prev = null, order = null;
        for (int t = 0; t <= tour; t++) {
            java.util.Random rnd = new java.util.Random(relaySeed * 31 + team * 1000003L + t * 7919L);
            order = new int[n];
            for (int i = 0; i < n; i++) order[i] = i;
            for (int i = n - 1; i > 0; i--) {           // mélange de Fisher-Yates
                int j = rnd.nextInt(i + 1);
                int tmp = order[i]; order[i] = order[j]; order[j] = tmp;
            }
            if (prev != null && order[0] == prev[n - 1]) {   // pas deux passages d'affilée
                int j = 1 + rnd.nextInt(n - 1);
                int tmp = order[0]; order[0] = order[j]; order[j] = tmp;
            }
            prev = order;
        }
        return order;
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    /** Joueur en jeu pour cette équipe, ou le nom du joueur en 1 contre 1. */
    public String activePlayer(int team) {
        if (!isTeamMatch()) return names[team];
        return roster(team).get(activeIndex(team));
    }

    /** Joueur suivant dans la file de cette équipe, ou null s'il est seul. */
    public String nextPlayer(int team) {
        if (!isTeamMatch() || roster(team).size() < 2) return null;
        return roster(team).get(queueIndex(team, relayBlock() + 1));
    }

    /** Balles restantes avant le prochain relais (hors fin de manche). */
    public int ballsUntilRelay() {
        return RELAY_BLOCK - (points[A] + points[B]) % RELAY_BLOCK;
    }

    /** Nom à annoncer pour le service : le joueur en jeu de l'équipe qui sert. */
    public String serverPlayer() { return activePlayer(server()); }

    public static int other(int p) { return p == A ? B : A; }

    public int points(int p) { return points[p]; }
    public int games(int p) { return games[p]; }
    public String name(int p) { return names[p]; }
    public int bestOf() { return bestOf; }
    public int pointsToWin() { return pointsToWin; }
    public boolean winByTwo() { return winByTwo; }
    public List<int[]> finishedGames() { return finishedGames; }
    public boolean canUndo() { return !history.isEmpty(); }

    /** Le dernier point a-t-il terminé une manche ? (pour l'afficher) */
    public boolean gameJustEnded() {
        return points[A] == 0 && points[B] == 0 && !finishedGames.isEmpty() && canUndo();
    }
}
