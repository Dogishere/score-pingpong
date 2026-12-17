package com.pingpong.score;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Enregistre l'historique des matchs dans un fichier JSON sur le téléphone. */
public class HistoryStore {

    private final File file;

    public HistoryStore(Context ctx) {
        file = new File(ctx.getFilesDir(), "history.json");
    }

    /** Matchs du plus récent au plus ancien. */
    public synchronized List<MatchRecord> load() {
        List<MatchRecord> list = new ArrayList<>();
        if (!file.exists()) return list;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int off = 0;
            while (off < data.length) {
                int n = in.read(data, off, data.length - off);
                if (n < 0) break;
                off += n;
            }
            JSONArray arr = new JSONArray(new String(data, 0, off, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                list.add(fromJson(arr.getJSONObject(i)));
            }
        } catch (IOException | JSONException e) {
            // fichier illisible : on repart d'un historique vide
        }
        return list;
    }

    public synchronized void add(MatchRecord r) {
        List<MatchRecord> list = load();
        list.add(0, r);
        save(list);
    }

    public synchronized void remove(long id) {
        List<MatchRecord> list = load();
        Iterator<MatchRecord> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().id == id) it.remove();
        }
        save(list);
    }

    public synchronized void clear() {
        save(new ArrayList<>());
    }

    private void save(List<MatchRecord> list) {
        try {
            JSONArray arr = new JSONArray();
            for (MatchRecord r : list) arr.put(toJson(r));
            File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file)) {
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                }
                tmp.delete();
            }
        } catch (IOException | JSONException e) {
            // on ignore : l'historique n'est pas critique
        }
    }

    private static JSONObject toJson(MatchRecord r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", r.id);
        o.put("end", r.end);
        o.put("nameA", r.nameA);
        o.put("nameB", r.nameB);
        o.put("winner", r.winner);
        o.put("gamesA", r.gamesA);
        o.put("gamesB", r.gamesB);
        o.put("pointsToWin", r.pointsToWin);
        o.put("bestOf", r.bestOf);
        JSONArray s = new JSONArray();
        for (int[] g : r.scores) {
            JSONArray pair = new JSONArray();
            pair.put(g[0]);
            pair.put(g[1]);
            s.put(pair);
        }
        o.put("scores", s);
        return o;
    }

    private static MatchRecord fromJson(JSONObject o) throws JSONException {
        JSONArray s = o.getJSONArray("scores");
        int[][] scores = new int[s.length()][];
        for (int i = 0; i < s.length(); i++) {
            JSONArray p = s.getJSONArray(i);
            scores[i] = new int[]{p.getInt(0), p.getInt(1)};
        }
        return new MatchRecord(o.getLong("id"), o.getLong("end"),
                o.getString("nameA"), o.getString("nameB"), o.getInt("winner"),
                o.getInt("gamesA"), o.getInt("gamesB"), scores,
                o.optInt("pointsToWin", 11), o.optInt("bestOf", 3));
    }
}
