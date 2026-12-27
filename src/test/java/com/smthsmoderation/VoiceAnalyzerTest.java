package com.smthsmoderation;

import com.smthsmoderation.voice.VoiceAnalyzer;
import com.smthsmoderation.voice.VoiceAnalyzer.Alert;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class VoiceAnalyzerTest {
    static final int RATE = 48000, FRAME = 960;
    long clock = 1000;

    /** Speech-like: voiced syllables of random length, pitch and loudness, with short pauses. */
    static double[] speech(double seconds, double gain, long seed) {
        Random r = new Random(seed);
        double[] out = new double[(int) (seconds * RATE)];
        int i = 0;
        while (i < out.length) {
            int len = (int) ((0.10 + r.nextDouble() * 0.18) * RATE);
            double f = 110 + r.nextDouble() * 160, formant = 500 + r.nextDouble() * 1800, a = 0.5 + r.nextDouble() * 0.5;
            for (int k = 0; k < len && i < out.length; k++, i++) {
                double t = k / (double) RATE, env = Math.sin(Math.PI * k / len);
                out[i] = gain * a * env * (Math.sin(2 * Math.PI * f * t) * 0.6 + Math.sin(2 * Math.PI * formant * t) * 0.4);
            }
            i += (int) ((0.03 + r.nextDouble() * 0.08) * RATE);
        }
        return out;
    }

    static double[] music(double seconds, double gain) {
        double[] out = new double[(int) (seconds * RATE)], notes = {220, 262, 330, 392};
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE, beat = (t * 2) % 1;
            out[i] = gain * ((0.55 + 0.45 * Math.exp(-4 * beat)) * (Math.sin(2 * Math.PI * notes[(int) (t * 2) % 4] * t) * 0.6 + Math.sin(2 * Math.PI * 110 * t) * 0.4));
        }
        return out;
    }

    static double[] noise(double seconds, double gain, long seed) {
        Random r = new Random(seed);
        double[] out = new double[(int) (seconds * RATE)];
        for (int i = 0; i < out.length; i++) out[i] = gain * r.nextGaussian();
        return out;
    }

    static double[] delayed(double[] in, int samples, double gain) {
        double[] out = new double[in.length + samples];
        for (int i = 0; i < in.length; i++) out[i + samples] = in[i] * gain;
        return out;
    }

    Set<Alert> play(VoiceAnalyzer a, double[] audio) {
        EnumSet<Alert> all = EnumSet.noneOf(Alert.class);
        for (int i = 0; i + FRAME <= audio.length; i += FRAME) {
            short[] f = new short[FRAME];
            for (int k = 0; k < FRAME; k++) f[k] = (short) Math.max(-32768, Math.min(32767, audio[i + k] * 32767));
            all.addAll(a.push(f, clock += 20, -10, 1.5));
        }
        return all;
    }

    Set<Alert> stop(VoiceAnalyzer a) {
        Set<Alert> s = a.push(new short[0], clock += 20, -10, 1.5);
        clock += 1000;
        return s;
    }

    @Test void normalSpeechIsQuiet() {
        for (int seed = 0; seed < 30; seed++) {
            VoiceAnalyzer a = new VoiceAnalyzer();
            assertEquals(Set.of(), play(a, speech(20, 0.25, seed)), "seed " + seed);
            assertEquals(Set.of(), stop(a));
        }
    }

    @Test void shoutingAlerts() {
        for (int seed = 0; seed < 30; seed++)
            assertTrue(play(new VoiceAnalyzer(), speech(8, 4, seed)).contains(Alert.LOUD), "seed " + seed);
    }

    @Test void shortPopDoesNotAlert() {
        VoiceAnalyzer a = new VoiceAnalyzer();
        for (int i = 0; i < 10; i++) {
            assertFalse(play(a, noise(0.3, 0.9, i)).contains(Alert.LOUD));
            play(a, new double[RATE]);
        }
    }

    @Test void musicAlertsButFanNoiseDoesNot() {
        assertTrue(play(new VoiceAnalyzer(), music(10, 0.3)).contains(Alert.MUSIC));
        assertEquals(Set.of(), play(new VoiceAnalyzer(), noise(20, 0.05, 1)));
    }

    @Test void sameClipAgainAlerts() {
        for (int seed = 0; seed < 30; seed++) {
            VoiceAnalyzer a = new VoiceAnalyzer();
            double[] clip = speech(2, 0.3, seed);
            play(a, clip);
            assertEquals(Set.of(), stop(a));
            play(a, speech(3, 0.3, 1000 + seed));
            assertEquals(Set.of(), stop(a));
            // Other frame alignment and other volume, as after re-encoding.
            Set<Alert> again = EnumSet.noneOf(Alert.class);
            again.addAll(play(a, delayed(clip, 480, 0.7)));
            again.addAll(stop(a));
            assertTrue(again.contains(Alert.REPEAT), "seed " + seed);
        }
    }

    @Test void differentSentencesAreNotRepeats() {
        VoiceAnalyzer a = new VoiceAnalyzer();
        for (int seed = 0; seed < 300; seed++) {
            play(a, speech(1.5, 0.3, seed));
            assertFalse(stop(a).contains(Alert.REPEAT), "seed " + seed);
        }
    }

    @Test void indicatorDoesNotFlicker() {
        VoiceAnalyzer a = new VoiceAnalyzer();
        double[] audio = speech(10, 1.4, 3);
        int flips = 0;
        boolean last = false;
        for (int i = 0; i + FRAME <= audio.length; i += FRAME) {
            short[] f = new short[FRAME];
            for (int k = 0; k < FRAME; k++) f[k] = (short) Math.max(-32768, Math.min(32767, audio[i + k] * 32767));
            a.push(f, clock += 20, -10, 1.5);
            if (a.isLoud(clock) != last) { last = !last; flips++; }
        }
        assertTrue(flips <= 10, "flips " + flips);
    }
    @Test void meterIsImmediateAndSilentPacketsDoNotKeepItVisible() {
        var a=new VoiceAnalyzer();
        short[] f=new short[FRAME];
        a.push(f,clock,-10,1.5);
        assertFalse(a.isTalking(clock));
        java.util.Arrays.fill(f,(short)1000);
        assertTrue(a.push(f,clock,-10,1.5).isEmpty());
        assertTrue(a.isTalking(clock));
        for(int i=1;i<=13;i++) a.push(new short[FRAME],clock+20*i,-10,1.5);
        assertFalse(a.isTalking(clock+260));
    }

    @Test void levelColorIsContinuous() {
        assertEquals(0xFFFFFFFF,VoiceAnalyzer.meterColor(-42,-10));
        assertEquals(0xFFFF8080,VoiceAnalyzer.meterColor(-24,-10));
        assertEquals(0xFFFF0000,VoiceAnalyzer.meterColor(-9,-10));
    }

    @Test void alertAt1500msAndNotBefore() {
        var a=new VoiceAnalyzer();
        short[] f=new short[FRAME];
        java.util.Arrays.fill(f,(short)21000);
        for(int i=0;i<74;i++) assertTrue(a.push(f,clock+=20,-10,1.5).isEmpty());
        assertTrue(a.push(f,clock+=20,-10,1.5).contains(Alert.LOUD));
        assertTrue(a.push(f,clock+=20,-10,1.5).isEmpty());
        a.push(null,clock+=20,-10,1.5);
        assertFalse(a.isTalking(clock));
    }
}
