package com.pingpong.score;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Joue une annonce morceau par morceau : d'abord les enregistrements de la vraie voix
 * (chargés en mémoire pour s'enchaîner sans délai), sinon la voix du téléphone.
 */
public class Announcer {

    /** Chevauchement entre deux mots d'une même partie (parole liée, moins robotique). */
    private static final int OVERLAP_MS = 60;

    private final Context ctx;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SoundPool pool;
    private final Map<String, Integer> soundIds = new HashMap<>();   // nom → id SoundPool
    private final Map<String, Integer> durations = new HashMap<>();  // nom → durée (ms)
    private final Map<Integer, Boolean> loaded = new HashMap<>();
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private List<Phrase.Item> queue = new ArrayList<>();
    private final List<Integer> streams = new ArrayList<>();   // sons en cours
    private int generation = 0;
    private Runnable onTtsReady;

    public Announcer(Context context) {
        ctx = context.getApplicationContext();
        pool = new SoundPool.Builder()
                .setMaxStreams(3)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .build();
        pool.setOnLoadCompleteListener((p, id, status) -> loaded.put(id, status == 0));
        loadClips();

        tts = new TextToSpeech(ctx, status -> {
            if (status != TextToSpeech.SUCCESS) return;
            int res = tts.setLanguage(Locale.FRANCE);
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.FRENCH);
            }
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { resume(id); }
                @Override public void onError(String id) { resume(id); }
            });
            ttsReady = true;
            if (onTtsReady != null) handler.post(onTtsReady);
        });
    }

    /** À appeler une fois la voix du téléphone prête (sert pour l'annonce de début). */
    public void whenReady(Runnable r) {
        onTtsReady = r;
        if (ttsReady) handler.post(r);
    }

    /** Charge tous les fichiers res/raw/v_* et n_* (voix enregistrée). */
    private void loadClips() {
        for (Field f : R.raw.class.getFields()) {
            String name = f.getName();
            if (!name.startsWith("v_") && !name.startsWith("n_")) continue;
            try {
                int resId = f.getInt(null);
                soundIds.put(name, pool.load(ctx, resId, 1));
                Integer d = VoiceDurations.D.get(name);
                durations.put(name, d != null ? d : 700);
            } catch (Exception ignored) {
            }
        }
    }

    /** Joue l'annonce (coupe celle en cours). */
    public void play(Phrase phrase) {
        stop();
        queue = new ArrayList<>(phrase.items);
        next(generation);
    }

    public void stop() {
        generation++;
        handler.removeCallbacksAndMessages(null);
        queue.clear();
        for (int stream : streams) pool.stop(stream);
        streams.clear();
        if (tts != null) tts.stop();
    }

    private void resume(String utteranceId) {
        try {
            int g = Integer.parseInt(utteranceId.substring(1));
            handler.post(() -> next(g));
        } catch (Exception ignored) {
        }
    }

    private void next(int g) {
        if (g != generation || queue.isEmpty()) return;
        Phrase.Item it = queue.remove(0);

        if (it.pauseMs > 0) {
            handler.postDelayed(() -> next(g), it.pauseMs);
            return;
        }
        Integer sid = it.clip == null ? null : soundIds.get(it.clip);
        if (sid != null && Boolean.TRUE.equals(loaded.get(sid))) {
            int stream = pool.play(sid, 1f, 1f, 1, 0, 1f);
            if (stream != 0) {
                streams.add(stream);
                if (streams.size() > 6) streams.remove(0);
            }
            int d = durations.containsKey(it.clip) ? durations.get(it.clip) : 600;
            // Le mot suivant démarre juste avant la fin de celui-ci, sauf avant une pause
            boolean linked = !queue.isEmpty() && queue.get(0).pauseMs == 0
                    && queue.get(0).clip != null && soundIds.containsKey(queue.get(0).clip);
            handler.postDelayed(() -> next(g), linked ? Math.max(0, d - OVERLAP_MS) : d);
            return;
        }
        // Pas d'enregistrement : la voix du téléphone lit le texte
        if (ttsReady && it.text != null) {
            tts.speak(it.text, TextToSpeech.QUEUE_FLUSH, null, "g" + g);
        } else {
            handler.post(() -> next(g));
        }
    }

    public void release() {
        stop();
        pool.release();
        if (tts != null) tts.shutdown();
    }

    /** Vrai si un enregistrement porte ce nom (ex. "n_baba"). */
    public boolean hasRecording(String clip) {
        return soundIds.containsKey(clip);
    }
}
