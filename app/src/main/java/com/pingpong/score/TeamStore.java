package com.pingpong.score;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Sauvegarde des joueurs présents et des équipes sur le téléphone. */
public class TeamStore {

    private final SharedPreferences prefs;

    public TeamStore(Context ctx) {
        prefs = ctx.getSharedPreferences("teams", Context.MODE_PRIVATE);
    }

    public List<String> loadPresent() {
        List<String> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("present", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(a.getString(i));
        } catch (Exception ignored) {
        }
        return l;
    }

    public void savePresent(List<String> present) {
        prefs.edit().putString("present", new JSONArray(present).toString()).apply();
    }

    public List<Team> loadTeams() {
        List<Team> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("teams", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Team t = new Team(o.getString("name"));
                JSONArray m = o.getJSONArray("members");
                for (int j = 0; j < m.length(); j++) t.members.add(m.getString(j));
                l.add(t);
            }
        } catch (Exception ignored) {
        }
        return l;
    }

    public void saveTeams(List<Team> teams) {
        JSONArray a = new JSONArray();
        try {
            for (Team t : teams) {
                JSONObject o = new JSONObject();
                o.put("name", t.name);
                o.put("members", new JSONArray(t.members));
                a.put(o);
            }
        } catch (Exception ignored) {
        }
        prefs.edit().putString("teams", a.toString()).apply();
    }

    /** Équipe portant ce nom (majuscules et accents ignorés), ou null. */
    public Team find(String name) {
        if (name == null) return null;
        String k = Phrase.nameKey(name);
        for (Team t : loadTeams()) if (Phrase.nameKey(t.name).equals(k)) return t;
        return null;
    }
}
