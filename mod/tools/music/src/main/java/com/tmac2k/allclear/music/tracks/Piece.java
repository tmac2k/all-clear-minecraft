package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Reverb;
import com.tmac2k.allclear.music.synth.Score;
import com.tmac2k.allclear.music.synth.Synth;
import java.util.List;

/**
 * One piece of the score: a file name, a seed and a composition. Rendering is deterministic: the same
 * seed gives the same samples. Subclasses write {@link #compose()} with the helpers below, which place
 * notes on the beat grid of {@link #score}.
 */
public abstract class Piece {
    protected Mix mix;
    protected Score score;
    /** Semitones added to every note (Too Late is All Clear a semitone down). */
    protected double transpose;

    /** The file name, without extension: {@code assets/allclear_music/sounds/music/<id>.ogg}. */
    public abstract String id();

    public abstract double seconds();

    protected abstract double bpm();

    protected abstract long seed();

    protected abstract void compose();

    protected Reverb reverb() {
        return Reverb.hall();
    }

    protected double wet() {
        return 0.3;
    }

    /**
     * K-weighted gated loudness target, dB (close to LUFS). Low enough that the limiter leaves bell strikes alone;
     * the game's level is set in sounds.json. The fights are 3 dB hotter.
     */
    public double targetDb() {
        return -22;
    }

    /** Stems of one score share a name here, are mastered together with one gain, and sum to the full mix. Null = a piece on its own. */
    public String stemGroup() {
        return null;
    }

    /** This piece's place among its stems (0 first). */
    public int stemIndex() {
        return 0;
    }

    /** Loop length in seconds for score loops (whole bars), or 0 for a piece that plays once. */
    public double loopSeconds() {
        return 0;
    }

    /** Tape wobble depth (0 = none). */
    public double wobble() {
        return 0;
    }

    public double fadeOutSeconds() {
        return 6;
    }

    /** Ship as a mono file (halves the size; for the loud, centred fight loops). */
    public boolean mono() {
        return false;
    }

    /**
     * dB of low shelf below about 180 Hz, with a 35 Hz rumble cut (0 = none). The calm pieces take {@link #WARM}:
     * Minecraft's piano tracks keep 8-17% of their energy below 200 Hz, ours kept 40-50%, and that weight was
     * much of why they didn't sound like Minecraft. The fights and the horror drones keep their weight.
     */
    protected double lowShelfDb() {
        return 0;
    }

    /** The calm pieces' low shelf, dB. */
    protected static final double WARM = -6;

    public float[][] render() {
        mix = new Mix(seconds());
        score = new Score(bpm(), seed());
        compose();
        float[][] out = mix.render(reverb(), wet());
        double db = lowShelfDb();
        if (db != 0) {
            double g = Math.pow(10, db / 20) - 1;
            for (float[] ch : out) {
                Synth.Biquad hp = Synth.Biquad.highpass(35, 0.707), lp = Synth.Biquad.lowpass(180, 0.707);
                for (int i = 0; i < ch.length; i++) {
                    double x = hp.process(ch[i]);
                    ch[i] = (float) (x + g * lp.process(x));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    protected double hz(double midi) {
        return Synth.hz(midi + transpose);
    }

    protected void piano(double midi, double beat, double beats, double vel, double pan) {
        pianoAt(midi, score.at(beat), beats, score.vel(vel), pan);
    }

    /** Keys are held two seconds past the written length (half-pedal), then the felt damps them. */
    private void pianoAt(double midi, double at, double beats, double vel, double pan) {
        mix.add(Instruments.piano(hz(midi), vel, score.sec(beats) + 2.0, score.nextSeed()), at, 1, pan, 0.35);
    }

    /**
     * A sequence on the piano, played rather than typed: a melody's phrases (split at rests of a beat or more)
     * swell to +15% at their highest note and fall to -25% on the last, which also lands 40 ms late; chords are
     * rolled bottom-up over 15-25 ms.
     */
    protected void piano(List<Score.Note> notes, double vel, double pan) {
        boolean melody = notes.size() > 2 && notes.stream().allMatch(n -> n.midi().length == 1);
        double[] contour = new double[notes.size()];
        java.util.Arrays.fill(contour, 1);
        boolean[] last = new boolean[notes.size()];
        if (melody) {
            int start = 0;
            for (int i = 1; i <= notes.size(); i++) {
                boolean end = i == notes.size()
                        || notes.get(i).beat() - (notes.get(i - 1).beat() + notes.get(i - 1).beats()) >= 1 - 1e-9;
                if (!end) continue;
                arch(notes, start, i - 1, contour, last);
                start = i;
            }
        }
        for (int i = 0; i < notes.size(); i++) {
            Score.Note n = notes.get(i);
            double at = score.at(n.beat()) + (last[i] ? 0.040 : 0);
            int[] chord = n.midi().clone();
            java.util.Arrays.sort(chord);
            double roll = chord.length > 1 ? 0.015 + score.random() * 0.010 : 0;
            for (int k = 0; k < chord.length; k++) {
                double offset = chord.length > 1 ? roll * k / (chord.length - 1) : 0;
                pianoAt(chord[k], at + offset, n.beats(), score.vel(vel * contour[i]), pan);
            }
        }
    }

    private static void arch(List<Score.Note> notes, int from, int to, double[] contour, boolean[] last) {
        if (to - from < 1) return;
        int peak = from;
        for (int i = from; i <= to; i++) if (notes.get(i).midi()[0] > notes.get(peak).midi()[0]) peak = i;
        for (int i = from; i <= to; i++) {
            if (i <= peak) contour[i] = 1 + 0.15 * (peak == from ? 1 : (i - from) / (double) (peak - from));
            else contour[i] = 1.15 - 0.4 * (i - peak) / (double) (to - peak);
        }
        contour[to] = 0.75;
        last[to] = true;
    }

    protected void bell(double midi, double beat, double vel, double pan) {
        bell(midi, beat, vel, pan, 3.0, 0.4);
    }

    protected void bell(double midi, double beat, double vel, double pan, double t60, double send) {
        mix.add(Instruments.bell(hz(midi), score.vel(vel), t60), score.at(beat), 1, pan, send);
    }

    protected void pad(int[] midis, double beat, double beats, double vel, double cutoff, boolean spooky) {
        for (int m : midis) {
            mix.add(Instruments.pad(hz(m), vel / Math.sqrt(midis.length), score.sec(beats), cutoff, spooky, score.nextSeed()),
                    score.sec(beat), 1, 0.35);
        }
    }

    protected void pad(String chord, double beat, double beats, double vel, double cutoff, boolean spooky) {
        pad(chord(chord), beat, beats, vel, cutoff, spooky);
    }

    protected void glass(double midi, double beat, double beats, double vel, double pan, double send) {
        mix.add(Instruments.glass(hz(midi), vel, score.sec(beats)), score.sec(beat), 1, pan, send);
    }

    protected void bass(double midi, double beat, double beats, double vel) {
        mix.add(Instruments.bass(hz(midi), score.vel(vel), score.sec(beats)), score.at(beat), 1, 0, 0.1);
    }

    protected static int[] chord(String names) {
        String[] parts = names.split("\\+");
        int[] m = new int[parts.length];
        for (int i = 0; i < parts.length; i++) m[i] = Score.midi(parts[i]);
        return m;
    }

    protected static int m(String name) {
        return Score.midi(name);
    }
}
