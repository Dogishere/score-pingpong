package com.pingpong.score;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Statistiques calculées à partir de l'historique (Java pur, testable). */
public class Stats {

    public static class Player {
        public final String name;
        public int played, wins;
        Player(String name) { this.name = name; }
        public int losses() { return played - wins; }
        public int percent() { return played == 0 ? 0 : Math.round(100f * wins / played); }
    }

    public static class HeadToHead {
        public final String name1, name2;
        public int wins1, wins2;
        HeadToHead(String n1, String n2) { name1 = n1; name2 = n2; }
        public int total() { return wins1 + wins2; }
    }

    public final List<Player> players = new ArrayList<>();
    public final List<HeadToHead> headToHeads = new ArrayList<>();

    /** Les noms sont comparés sans tenir compte des majuscules ni des espaces autour. */
    public static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public Stats(List<MatchRecord> records) {
        Map<String, Player> byName = new LinkedHashMap<>();
        Map<String, HeadToHead> pairs = new LinkedHashMap<>();

        for (MatchRecord r : records) {
            for (int p = Match.A; p <= Match.B; p++) {
                String k = key(r.name(p));
                Player pl = byName.get(k);
                if (pl == null) {
                    pl = new Player(r.name(p).trim());
                    byName.put(k, pl);
                }
                pl.played++;
                if (r.winner == p) pl.wins++;
            }

            String ka = key(r.nameA), kb = key(r.nameB);
            if (ka.equals(kb)) continue;
            boolean aFirst = ka.compareTo(kb) < 0;
            String pairKey = aFirst ? ka + "\u0000" + kb : kb + "\u0000" + ka;
            HeadToHead h = pairs.get(pairKey);
            if (h == null) {
                h = aFirst ? new HeadToHead(r.nameA.trim(), r.nameB.trim())
                        : new HeadToHead(r.nameB.trim(), r.nameA.trim());
                pairs.put(pairKey, h);
            }
            boolean firstWon = key(r.winnerName()).equals(key(h.name1));
            if (firstWon) h.wins1++; else h.wins2++;
        }

        players.addAll(byName.values());
        Collections.sort(players, (x, y) -> {
            if (y.wins != x.wins) return y.wins - x.wins;
            if (y.percent() != x.percent()) return y.percent() - x.percent();
            return x.name.compareToIgnoreCase(y.name);
        });
        headToHeads.addAll(pairs.values());
        Collections.sort(headToHeads, (x, y) -> y.total() - x.total());
    }

    /** Liste des noms déjà utilisés, pour l'autocomplétion. */
    public List<String> names() {
        List<String> n = new ArrayList<>();
        for (Player p : players) n.add(p.name);
        return n;
    }
}
