package com.pingpong.score;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

/** Sauvegarde du tournoi en cours sur le téléphone (un seul à la fois). */
public class TournamentStore {

    private final File file;

    public TournamentStore(Context ctx) {
        file = new File(ctx.getFilesDir(), "tournament.ser");
    }

    public synchronized Tournament load() {
        if (!file.exists()) return null;
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))) {
            return (Tournament) in.readObject();
        } catch (Exception e) {
            return null;
        }
    }

    public synchronized void save(Tournament t) {
        File tmp = new File(file.getPath() + ".tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(tmp))) {
            out.writeObject(t);
        } catch (Exception e) {
            return;
        }
        if (!tmp.renameTo(file)) {
            try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file))) {
                out.writeObject(t);
            } catch (Exception ignored) {
            }
            tmp.delete();
        }
    }

    public synchronized void clear() {
        file.delete();
    }

    public boolean exists() {
        return file.exists();
    }
}
