package com.pingpong.score;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Une annonce découpée en morceaux : enregistrements (res/raw/v_*.ogg, n_*.ogg),
 * texte lu par la voix du téléphone quand il n'y a pas d'enregistrement, et pauses.
 */
public class Phrase {

    public static class Item {
        public final String clip;   // nom de la ressource raw, ou null
        public final String text;   // texte de secours (voix du téléphone)
        public final int pauseMs;   // > 0 : simple pause
        Item(String clip, String text, int pauseMs) {
            this.clip = clip;
            this.text = text;
            this.pauseMs = pauseMs;
        }
    }

    public final List<Item> items = new ArrayList<>();

    /** Mot ou expression enregistré(e) : v_<key>.ogg, sinon le texte donné. */
    public Phrase word(String key, String text) {
        items.add(new Item("v_" + key, text, 0));
        return this;
    }

    /** Nombre : v_0 à v_30 enregistrés, au-delà la voix du téléphone. */
    public Phrase num(int n) {
        items.add(new Item(n >= 0 && n <= 30 ? "v_" + n : null, String.valueOf(n), 0));
        return this;
    }

    /** "une" devant "manche" (féminin), sinon le nombre. */
    public Phrase count(int n) {
        return n == 1 ? word("une", "une") : num(n);
    }

    /** Nom d'un joueur : n_<nom simplifié>.ogg s'il existe, sinon lu par le téléphone. */
    public Phrase name(String name) {
        items.add(new Item("n_" + nameKey(name), name, 0));
        return this;
    }

    /** Petite pause entre deux parties de l'annonce. */
    public Phrase pause() {
        items.add(new Item(null, null, 180));
        return this;
    }

    /** "Mr Hariony" → "mrhariony", "Féhizoro" → "fehizoro". */
    public static String nameKey(String name) {
        String n = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return n.replaceAll("[^a-z0-9]", "");
    }

    /** La même annonce en texte (pour l'afficher ou la tester). */
    public String toText() {
        StringBuilder sb = new StringBuilder();
        for (Item it : items) {
            if (it.pauseMs > 0) {
                sb.append(".");
            } else {
                if (sb.length() > 0 && !sb.toString().endsWith(" ")) sb.append(' ');
                sb.append(it.text);
            }
        }
        return sb.toString().replace(" .", ".").trim();
    }
}
