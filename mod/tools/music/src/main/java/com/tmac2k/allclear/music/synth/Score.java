package com.tmac2k.allclear.music.synth;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Notes on a beat grid: tempo, note names, a tiny sequence notation, humanising, and the motif. */
public final class Score {
    /**
     * The recall motif (A, E, D, A'), in semitones from A. The same intervals as {@code Motif.Variant.RECALL}
     * in the mod, so the bells are in tune with the score whenever a story beat fires over music.
     */
    public static final int[] MOTIF = {0, 7, 5, 12};
    /** {@code Motif.Variant.WRONG}: the last note flat. */
    public static final int[] MOTIF_WRONG = {0, 7, 5, 11};
    /** {@code Motif.Variant.WARM}: resolved upward with an added fifth. */
    public static final int[] MOTIF_WARM = {0, 7, 5, 12, 19};
    /** {@code Motif.Variant.END_DARK}. */
    public static final int[] MOTIF_DARK = {-1, 6, 4, 10};

    public final double bpm;
    private final SplittableRandom rng;
    private boolean humanise = true;

    public Score(double bpm, long seed) {
        this.bpm = bpm;
        this.rng = new SplittableRandom(seed);
    }

    /** Mechanical timing and velocity (the music box, the Facility). */
    public Score exact() {
        humanise = false;
        return this;
    }

    public double sec(double beats) {
        return beats * 60.0 / bpm;
    }

    /** Onset in seconds with ±12 ms of human timing. */
    public double at(double beat) {
        double t = sec(beat);
        if (!humanise) return t;
        double j = rng.nextDouble(-1, 1) * 0.012;
        return Math.max(0, t + j);
    }

    /** Velocity with ±15% of human variation. */
    public double vel(double v) {
        if (!humanise) return v;
        return v * (1 + rng.nextDouble(-0.15, 0.15));
    }

    public double random() {
        return rng.nextDouble();
    }

    public long nextSeed() {
        return rng.nextLong();
    }

    /** A note name (A4, C#5, Bb3) to MIDI; A4 = 69. */
    public static int midi(String name) {
        int pc = switch (Character.toUpperCase(name.charAt(0))) {
            case 'C' -> 0;
            case 'D' -> 2;
            case 'E' -> 4;
            case 'F' -> 5;
            case 'G' -> 7;
            case 'A' -> 9;
            case 'B' -> 11;
            default -> throw new IllegalArgumentException(name);
        };
        int i = 1;
        while (i < name.length() && (name.charAt(i) == '#' || name.charAt(i) == 'b')) {
            pc += name.charAt(i) == '#' ? 1 : -1;
            i++;
        }
        int octave = Integer.parseInt(name.substring(i));
        return 12 * (octave + 1) + pc;
    }

    /** One note or chord of a sequence: start beat, MIDI pitches, length in beats. */
    public record Note(double beat, int[] midi, double beats) {}

    /**
     * Parses a sequence like {@code "A4:1 E5:0.5 r:0.5 A3+E4:2"} starting at {@code start}: each token is a
     * pitch (or chord joined by +, or r for a rest) and a length in beats.
     */
    public static List<Note> seq(double start, String text) {
        List<Note> out = new ArrayList<>();
        double beat = start;
        for (String tok : text.trim().split("\\s+")) {
            if (tok.isEmpty() || tok.equals("|")) continue;
            int colon = tok.lastIndexOf(':');
            double len = Double.parseDouble(tok.substring(colon + 1));
            String p = tok.substring(0, colon);
            if (!p.equals("r")) {
                String[] parts = p.split("\\+");
                int[] m = new int[parts.length];
                for (int i = 0; i < parts.length; i++) m[i] = midi(parts[i]);
                out.add(new Note(beat, m, len));
            }
            beat += len;
        }
        return out;
    }
}
