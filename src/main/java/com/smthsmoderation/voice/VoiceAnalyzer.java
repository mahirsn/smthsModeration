package com.smthsmoderation.voice;

import com.smthsmoderation.config.ModConfig;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Analyses one player's voice stream. Input is 48 kHz mono PCM in 20 ms frames, before distance
 * attenuation. Contains no Minecraft or voice chat classes, so it can be unit tested on its own.
 */
public class VoiceAnalyzer {

    public enum Alert { LOUD, MUSIC, REPEAT }

    public static final double SILENCE_DB = -90;

    private static final int FRAME_MS = 20;
    /** Below this a frame counts as a pause. */
    private static final double PAUSE_DB = -45;
    private static final int PAUSE_FRAMES = 10;
    /** The indicator leaves "loud" only this far under the threshold, so it does not flicker. */
    private static final double HYSTERESIS_DB = 5;
    private static final int LOUD_HOLD_MS = 700;

    private static final int MUSIC_FRAMES = 6000 / FRAME_MS;
    private static final int CLIP_MIN_FRAMES = 800 / FRAME_MS;
    private static final int CLIP_MAX_FRAMES = 8000 / FRAME_MS;
    private static final int CLIP_MEMORY = 12;
    private static final int CLIP_SHIFT = 4;
    private static final double ENVELOPE_MATCH = 0.94;
    private static final double CROSSINGS_MATCH = 0.90;

    private record Clip(double[] envelope, double[] crossings) {}

    private double level = SILENCE_DB;
    private boolean loud;
    private long loudUntil;
    private final double[] accumulated = new double[5];
    private int tier;
    private long holdUntil;
    private double frameDb;
    public synchronized double frameDb() { return frameDb; }
    public synchronized int tier(long now) {
        return isTalking(now) && now <= holdUntil ? tier : 0;
    }
    private long lastFrameAt;
    private long lastAudibleAt = Long.MIN_VALUE;
    private static final int RELEASE_MS = 260;

    public static int meterColor(double db, double threshold) {
        double floor = Math.min(-38,threshold-12);
        double t = Math.clamp((db-floor)/(threshold-floor),0,1);
        int channel = (int)Math.round(255 * (1-t));
        return 0xFFFF0000 | channel << 8 | channel;
    }

    private final double[] musicDb = new double[MUSIC_FRAMES];
    private int musicCount;

    private double[] clipDb = new double[CLIP_MAX_FRAMES];
    private double[] clipZc = new double[CLIP_MAX_FRAMES];
    private int clipLength;
    private boolean clipOverflow;
    private int pauseRun;
    private final ArrayDeque<Clip> clips = new ArrayDeque<>();

    public synchronized Set<Alert> push(short[] pcm, long nowMs, double loudDb, double loudSeconds) {
        return analyze(pcm,nowMs,loudDb,loudSeconds,null);
    }

    public synchronized Set<Alert> push(short[] pcm, long nowMs, ModConfig.Voice cfg) {
        return analyze(pcm,nowMs,cfg.loudDb,cfg.loudSeconds,cfg);
    }

    private Set<Alert> analyze(short[] pcm,long nowMs,double loudDb,double loudSeconds,ModConfig.Voice cfg) {
        EnumSet<Alert> alerts = EnumSet.noneOf(Alert.class);
        if (pcm == null || pcm.length == 0) {
            endTransmission(alerts);
            return alerts;
        }

        long gap = lastFrameAt == 0 ? 0 : nowMs - lastFrameAt;
        if (gap > PAUSE_FRAMES * FRAME_MS) {
            endTransmission(alerts);

        }
        lastFrameAt = nowMs;

        double db = frameDb = decibels(pcm);
        if (db >= Math.min(PAUSE_DB,cfg==null?loudDb:Math.min(loudDb,cfg.level1Db))) lastAudibleAt = nowMs;

        // Rises quickly, falls slowly: short syllable gaps no longer make the colour jump around.
        double target = Math.max(db, -50);
        level = Math.max(level, -50);
        level += (target - level) * (target > level ? 0.45 : 0.04);
        if (level >= loudDb) {
            loud = true;
            loudUntil = nowMs + LOUD_HOLD_MS;
        } else if (nowMs > loudUntil && level < loudDb - HYSTERESIS_DB) {
            loud = false;
        }

        // A single RMS measurement feeds all tiers. Short dips decay the evidence.
        int reached=0;
        double ms=pcm.length/48.0;
        for(int i=cfg==null?2:1; i<=(cfg==null?2:4); i++){
            double threshold=cfg==null?loudDb:cfg.threshold(i);
            double required=1000*(cfg==null?loudSeconds:cfg.duration(i));
            accumulated[i]=db>=threshold ? Math.min(required,accumulated[i]+ms)
                : Math.max(0,accumulated[i]-ms*0.6);
            if(accumulated[i]>=required) reached=i;
        }
        if(nowMs>holdUntil && reached==0) tier=0;
        if(reached>tier) alerts.add(Alert.LOUD);
        if(reached>0 && (reached>=tier || nowMs>holdUntil)){
            tier=reached;
            holdUntil=nowMs+LOUD_HOLD_MS;
        }

        trackMusic(db, alerts);
        trackClip(db, zeroCrossings(pcm), alerts);
        return alerts;
    }

    /** Smoothed level in dBFS, or silence when nothing was received recently. */
    public synchronized double level(long nowMs) {
        return isTalking(nowMs) ? level : SILENCE_DB;
    }

    public synchronized boolean isLoud(long nowMs) {
        return loud && isTalking(nowMs);
    }

    public synchronized boolean isTalking(long nowMs) {
        return lastAudibleAt != Long.MIN_VALUE && nowMs - lastAudibleAt < RELEASE_MS;
    }

    public synchronized long lastFrameAt() {
        return lastFrameAt;
    }

    private void endTransmission(Set<Alert> alerts) {
        lastAudibleAt = Long.MIN_VALUE;
        Arrays.fill(accumulated,0);
        tier=0;
        holdUntil=0;
        finishClip(alerts);
        musicCount = 0;
        level = SILENCE_DB;
        loud = false;
    }

    /** Speech is full of short pauses, music is not. Flat noise (a fan) is excluded by its tiny variation. */
    private void trackMusic(double db, Set<Alert> alerts) {
        musicDb[musicCount++] = db;
        if (musicCount < MUSIC_FRAMES) return;

        double meanDb = Arrays.stream(musicDb).average().orElse(SILENCE_DB);
        double meanAmplitude = Arrays.stream(musicDb).map(VoiceAnalyzer::amplitude).average().orElse(0);
        double variance = Arrays.stream(musicDb).map(d -> (d - meanDb) * (d - meanDb)).average().orElse(0);
        long quiet = Arrays.stream(musicDb).filter(d -> amplitude(d) < meanAmplitude * 0.35).count();

        if (meanDb > -38 && Math.sqrt(variance) > 1.0 && quiet < MUSIC_FRAMES * 0.03) alerts.add(Alert.MUSIC);

        // Slide by half a window.
        System.arraycopy(musicDb, MUSIC_FRAMES / 2, musicDb, 0, MUSIC_FRAMES / 2);
        musicCount = MUSIC_FRAMES / 2;
    }

    private void trackClip(double db, double crossings, Set<Alert> alerts) {
        if (db < PAUSE_DB) {
            if (clipLength == 0) return;
            if (++pauseRun >= PAUSE_FRAMES) {
                clipLength = Math.max(0, clipLength - (pauseRun - 1));
                finishClip(alerts);
                return;
            }
        } else {
            pauseRun = 0;
        }
        if (clipLength == CLIP_MAX_FRAMES) {
            clipOverflow = true;
            return;
        }
        clipDb[clipLength] = Math.max(db, -50);
        clipZc[clipLength++] = crossings;
    }

    private void finishClip(Set<Alert> alerts) {
        if (!clipOverflow && clipLength >= CLIP_MIN_FRAMES) {
            Clip clip = new Clip(smooth(clipDb, clipLength), smooth(clipZc, clipLength));
            for (Clip old : clips) {
                if (sameSound(old, clip)) {
                    alerts.add(Alert.REPEAT);
                    break;
                }
            }
            clips.addLast(clip);
            if (clips.size() > CLIP_MEMORY) clips.removeFirst();
        }
        clipLength = 0;
        pauseRun = 0;
        clipOverflow = false;
    }

    /** A person never says something twice with the same loudness and pitch curve; a sound file does. */
    private static boolean sameSound(Clip a, Clip b) {
        if (Math.abs(a.envelope.length - b.envelope.length) > CLIP_SHIFT) return false;
        for (int shift = -CLIP_SHIFT; shift <= CLIP_SHIFT; shift++) {
            if (correlation(a.envelope, b.envelope, shift) > ENVELOPE_MATCH
                && correlation(a.crossings, b.crossings, shift) > CROSSINGS_MATCH) return true;
        }
        return false;
    }

    private static double correlation(double[] a, double[] b, int shift) {
        int from = Math.max(0, -shift);
        int to = Math.min(a.length, b.length - shift);
        int n = to - from;
        if (n < CLIP_MIN_FRAMES / 2) return 0;
        double meanA = 0, meanB = 0;
        for (int i = from; i < to; i++) {
            meanA += a[i];
            meanB += b[i + shift];
        }
        meanA /= n;
        meanB /= n;
        double ab = 0, aa = 0, bb = 0;
        for (int i = from; i < to; i++) {
            double x = a[i] - meanA, y = b[i + shift] - meanB;
            ab += x * y;
            aa += x * x;
            bb += y * y;
        }
        return aa < 1e-9 || bb < 1e-9 ? 0 : ab / Math.sqrt(aa * bb);
    }

    private static double[] smooth(double[] values, int length) {
        double[] out = new double[length];
        for (int i = 0; i < length; i++) {
            double sum = 0;
            int n = 0;
            for (int j = Math.max(0, i - 1); j <= Math.min(length - 1, i + 1); j++, n++) sum += values[j];
            out[i] = sum / n;
        }
        return out;
    }

    public static double decibels(short[] pcm) {
        double sum = 0;
        for (short s : pcm) sum += (double) s * s;
        double rms = Math.sqrt(sum / pcm.length) / 32768.0;
        return rms <= 0 ? SILENCE_DB : Math.max(SILENCE_DB, 20 * Math.log10(rms));
    }

    private static double zeroCrossings(short[] pcm) {
        int count = 0;
        for (int i = 1; i < pcm.length; i++) if ((pcm[i] >= 0) != (pcm[i - 1] >= 0)) count++;
        return (double) count / pcm.length;
    }

    private static double amplitude(double db) {
        return Math.pow(10, db / 20);
    }
}
