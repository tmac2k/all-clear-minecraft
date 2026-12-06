package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Score;
import java.util.ArrayList;
import java.util.List;

/**
 * The trailer cue (docs/trailer-music.md): 108 seconds at 120 bpm in A aeolian, so a bar is exactly two seconds and
 * every cut can land on a beat. Not part of the game's score: it is rendered by {@code renderTrailer} and never
 * goes in the mod jar.
 *
 * <pre>
 * bars  0-7   Signal   drone, radio hiss, the Motif alone on a bell, a far metal hit
 * bars  8-19  Survey   kick, bass, sine arpeggio through a delay; the Motif on piano, then bells; toms and a riser
 * bar  20     HIT      braam, boom, crash; a bar of ticking, a tom pickup (the skiff's engines spooling)
 * bars 22-27  Flight   liftoff on a boom and an engine roar; four-on-the-floor, pumping octaves, the Motif soaring
 *                      over F C G
 * bars 28-29  Landing  a falling sweep and a ticking stutter under the fast-motion landing
 * bars 30-43  Drive    full kit, staccato saws, a braam every four bars, the Motif as the lead (twice, the second an
 *                      octave up)
 * bars 44-45  Roll     the kit drops out, an accelerating tom roll, riser and swell
 * bar  46     CLIMAX   the biggest hit; the Motif on bells, resolved upward (the logo)
 * bar  50     Button   one last boom under a bell (the date / store card)
 * </pre>
 *
 * Chords change every two bars: Am F C G (the flight: F C G G). The drive, roll and climax were written for bars 22-45
 * and are placed {@link #FLIGHT} beats later. Drums are on the grid exactly; the melodic parts keep the score's
 * human timing.
 */
public final class Trailer extends Piece {
    @Override public String id() { return "trailer"; }
    @Override public double seconds() { return 108; }
    @Override protected double bpm() { return 120; }
    @Override protected long seed() { return 0x7EA11E4L; }
    @Override protected double wet() { return 0.22; }
    /** Web-video loud, not game-score quiet. */
    @Override public double targetDb() { return -15; }
    @Override public double fadeOutSeconds() { return 2; }

    /** A sync point for the edit: seconds from the start, and what happens there. */
    public record Cue(double seconds, String label) {}

    /** Every sync point, in order, for the cue sheet. */
    public static List<Cue> cues() {
        List<Cue> c = new ArrayList<>();
        c.add(new Cue(0, "Opening boom (cut in from black)"));
        c.add(new Cue(4, "The Motif on a lone bell, A E D A (one note every second)"));
        c.add(new Cue(8, "Low pad enters"));
        c.add(new Cue(12, "Far metal hit"));
        c.add(new Cue(16, "Build starts: kick on beats 1 and 3, bass, arpeggio"));
        c.add(new Cue(24, "The Motif on piano; hats enter"));
        c.add(new Cue(32, "Hats double; the Motif on high bells"));
        c.add(new Cue(36, "Tom build and riser"));
        c.add(new Cue(40, "HIT 1 (ignition): braam, boom, crash, then a bar of ticking"));
        c.add(new Cue(43, "Tom pickup"));
        c.add(new Cue(44, "LIFTOFF: boom, engine roar, four-on-the-floor"));
        c.add(new Cue(44.5, "The Motif soaring on the lead, one note a bar"));
        c.add(new Cue(52, "Second half of the flight: brighter, the answer phrase"));
        c.add(new Cue(56, "Landing: falling sweep, ticking stutter (fast motion)"));
        c.add(new Cue(60, "TOUCHDOWN = DROP into the fight: braam, boom, full kit"));
        c.add(new Cue(64, "The Motif as the lead"));
        c.add(new Cue(68, "Braam"));
        c.add(new Cue(76, "Braam; the Motif an octave up"));
        c.add(new Cue(84, "Braam"));
        c.add(new Cue(88, "Kit stops: accelerating tom roll and riser"));
        c.add(new Cue(91.75, "Swell cuts: half a beat of near-silence before the climax"));
        c.add(new Cue(92, "CLIMAX: the biggest hit; the Motif on bells, resolved upward (logo)"));
        c.add(new Cue(100, "Button: last boom under a bell (date / store card)"));
        c.add(new Cue(108, "End"));
        return c;
    }

    /** Chord roots in octave 2 (A2 = 45), one per two-bar block. */
    private static int rootAt(int bar) {
        if (bar >= 34 && bar < 38) return 43;                 // G under the roll
        if (bar >= 38) return 45;
        int[] cycle = {45, 41, 48, 43};                        // A F C G
        return cycle[((bar >= 22 ? bar - 22 : bar) / 2) % 4];  // the drop restarts the cycle on A
    }

    /** Root, third, fifth, octave, tenth for the chord on {@code root}: minor on A, major on F, C and G. */
    private static int[] tones(int root) {
        int third = root % 12 == 9 ? 3 : 4;
        return new int[] {0, third, 7, 12, 12 + third};
    }

    /** The flight section's length in beats (8 bars): everything from the drive on is placed this much later. */
    private static final double FLIGHT = 32;
    /** Beats added to every placement: 0 up to the flight, {@link #FLIGHT} from the drive on. */
    private double shift;

    // The base helpers, shifted like everything else.
    @Override protected void bell(double midi, double beat, double vel, double pan, double t60, double send) { super.bell(midi, shift + beat, vel, pan, t60, send); }
    @Override protected void pad(int[] midis, double beat, double beats, double vel, double cutoff, boolean spooky) { super.pad(midis, shift + beat, beats, vel, cutoff, spooky); }
    @Override protected void glass(double midi, double beat, double beats, double vel, double pan, double send) { super.glass(midi, shift + beat, beats, vel, pan, send); }
    @Override protected void bass(double midi, double beat, double beats, double vel) { super.bass(midi, shift + beat, beats, vel); }
    @Override protected void piano(double midi, double beat, double beats, double vel, double pan) { super.piano(midi, shift + beat, beats, vel, pan); }
    @Override protected void piano(List<Score.Note> notes, double vel, double pan) {
        super.piano(notes.stream().map(n -> new Score.Note(n.beat() + shift, n.midi(), n.beats())).toList(), vel, pan);
    }

    @Override
    protected void compose() {
        signal();
        survey();
        hit();
        flight();
        shift = FLIGHT;
        drive();
        roll();
        climax();
    }

    // ------------------------------------------------------------------ sections

    /** Bars 0-7. */
    private void signal() {
        boom(0, 0.9);
        mix.add(Instruments.drone(hz(33), 0.2, 44, 3, score.nextSeed()), 0, 1, 0, 0.3);
        mix.add(Instruments.hiss(0.07, 17, 2, score.nextSeed()), 0, 1, 0.2);
        int[] motif = {69, 76, 74, 81};
        for (int i = 0; i < 4; i++) bell(motif[i], 8 + i * 2, 0.45, i % 2 == 0 ? -0.15 : 0.15, 4.5, 0.55);
        pad("A2+E3+C4", 16, 16, 0.2, 600, false);
        mix.add(Instruments.metal(hz(45), 0.7, score.nextSeed()), score.sec(24), 1, 0.4, 0.5);
        piano(m("A1"), 16, 8, 0.35, 0);
        piano(m("A2"), 16, 8, 0.28, 0);
        swell(32, 4, 0.35);
    }

    /** Bars 8-19. */
    private void survey() {
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int bar = 8; bar < 20; bar++) {
            double b = bar * 4;
            double ramp = (bar - 8) / 11.0;
            int root = rootAt(bar);
            int[] t = tones(root);
            if (bar % 2 == 0) pad(new int[] {root, root + t[1], root + 7}, b, 8, 0.18 + 0.1 * ramp, 650 + 400 * ramp, false);
            kick(b, 0.35 + 0.45 * ramp);
            kick(b + 2, 0.3 + 0.45 * ramp);
            for (int i = 0; i < 8; i++) bass(root - 12, b + i * 0.5, 0.42, (i % 4 == 0 ? 0.6 : 0.45) * (0.5 + 0.5 * ramp));
            int[] pattern = {0, 2, 3, 2, 1, 2, 3, 4, 0, 2, 3, 4, 3, 2, 1, 2};
            for (int i = 0; i < 16; i++) {
                float[] note = Instruments.sineArp(hz(root + 24 + t[pattern[i]]), score.vel(i % 4 == 0 ? 0.38 : 0.28), 0.12);
                arp.add(note, score.at(b + i * 0.25), 0.3 + 0.6 * ramp, i % 2 == 0 ? -0.35 : 0.35);
            }
            if (bar >= 12 && bar < 16) for (int i = 0; i < 8; i++) hat(b + i * 0.5, i % 2 == 0 ? 0.28 : 0.18, false);
            if (bar >= 16) for (int i = 0; i < 16; i++) hat(b + i * 0.25, i % 4 == 0 ? 0.3 : 0.17, false);
        }
        arp.delay(score.sec(0.75), 0.3, 0.35);
        mix.add(arp, 0.9, 0.25);
        // The Motif on piano over C (bars 12-13), then on high bells (bars 16-17).
        piano(Score.seq(48, "A4:2 E5:2 D5:2 A5:2"), 0.6, 0.1);
        piano(Score.seq(48, "A3+E4:8"), 0.35, -0.1);
        int[] motif = {81, 88, 86, 93};
        for (int i = 0; i < 4; i++) bell(motif[i], 64 + i * 2, 0.4, i % 2 == 0 ? -0.3 : 0.3, 3.5, 0.5);
        // Toms: eighths through bar 18, sixteenths through bar 19, both swelling.
        for (int i = 0; i < 8; i++) tom(72 + i * 0.5, i % 2 == 0 ? 95 : 130, 0.35 + 0.25 * i / 7.0, 0.35);
        for (int i = 0; i < 16; i++) tom(76 + i * 0.25, i % 2 == 0 ? 95 : 130, 0.55 + 0.4 * i / 15.0, 0.3);
        mix.add(Instruments.wind(400, 6000, 3, 0.22, score.sec(8), score.sec(7), score.nextSeed()), score.sec(72), 1, 0.25);
        swell(80, 4, 0.5);
    }

    /** Bars 20-21: the first hit, a bar of ticking, a pickup into the drop. */
    private void hit() {
        double b = 80;
        braam(b, new int[] {33, 45, 52}, 3, 0.9);
        boom(b, 1.0);
        crash(b, 0.6);
        kick(b, 1.0);
        for (int i = 4; i < 12; i++) hat(b + i * 0.5, 0.14, false);
        for (int i = 0; i < 8; i++) tom(86 + i * 0.25, i % 2 == 0 ? 85 : 110, 0.45 + 0.5 * i / 7.0, 0.3);
        snare(87.5, 0.9);
        swell(88, 1.5, 0.45);
    }

    /**
     * Bars 22-29: the skiff. Liftoff on the drop with an engine roar; a driving four-on-the-floor kit, octave bass
     * and a bright arpeggio under the Motif soaring on the lead over F C G; then the fast-motion landing: the kit
     * thins to a ticking stutter under a falling sweep and a swell into touchdown, which is the drive's first beat.
     */
    private void flight() {
        int[] roots = {41, 41, 48, 48, 43, 43, 43, 43};             // F F C C G G | G G (landing)
        Mix.Bus arp = new Mix.Bus(mix.length);
        boom(88, 1.0);
        crash(88, 0.65);
        braam(88, new int[] {29, 41, 48}, 2.5, 0.8);
        // The engines: a roar rising out of the ignition and a low rumble under the climb.
        mix.add(Instruments.wind(140, 2600, 1.2, 0.4, score.sec(10), score.sec(1.5), score.nextSeed()), score.sec(86), 1, 0.2);
        mix.add(Instruments.wind(50, 260, 0.9, 0.5, score.sec(24), score.sec(2), score.nextSeed()), score.sec(87), 1, 0.1);
        for (int k = 0; k < 8; k++) {
            int bar = 22 + k;
            double b = bar * 4;
            int root = roots[k];
            int[] t = tones(root);
            boolean landing = k >= 6;
            if (k % 2 == 0) pad(new int[] {root, root + t[1], root + 7, root + 12}, b, 8, 0.3, landing ? 900 : 1500, false);
            if (!landing) {
                for (int i = 0; i < 4; i++) kick(b + i, i == 0 ? 1.0 : 0.85);
                snare(b + 1, 0.8);
                snare(b + 3, 0.85);
                if (k % 2 == 1) snare(b + 3.75, 0.5);
                for (int i = 0; i < 16; i++) hat(b + i * 0.25, i % 4 == 2 ? 0.32 : i % 2 == 0 ? 0.2 : 0.12, i % 4 == 2);
                for (int i = 0; i < 8; i++) bass(root - 12 + (i % 2 == 1 ? 12 : 0), b + i * 0.5, 0.4, i % 2 == 0 ? 0.75 : 0.55);
                int[] pattern = {0, 2, 3, 4, 3, 2, 3, 4, 0, 2, 3, 4, 3, 4, 3, 2};
                for (int i = 0; i < 16; i++) {
                    float[] note = Instruments.sineArp(hz(root + 36 + t[pattern[i]]), score.vel(i % 4 == 0 ? 0.4 : 0.3), 0.1);
                    arp.add(note, score.at(b + i * 0.25), 0.7, i % 2 == 0 ? -0.4 : 0.4);
                }
                if (k == 3 || k == 5) for (int i = 0; i < 4; i++) tom(b + 3 + i * 0.25, i < 2 ? 75 : 105, 0.55 + 0.12 * i, 0.35);
            } else {
                // Landing: kick on 1 and 3, a ticking 16th stutter on the hats and toms, a pedal G.
                kick(b, 0.9);
                kick(b + 2, 0.75);
                for (int i = 0; i < 16; i++) {
                    hat(b + i * 0.25, 0.22, false);
                    if (i % 2 == 0) tom(b + i * 0.25, 150 - (k - 6) * 20 - i * 2, 0.25 + 0.02 * i, 0.12);
                }
                bass(31, b, 3.8, 0.6);
            }
        }
        arp.delay(score.sec(0.75), 0.3, 0.3);
        mix.add(arp, 0.85, 0.25);
        // The Motif soaring (A E D A, one note a bar), then an answer (G E) over the G bars.
        lead(new int[] {81, 88, 86, 93, 91, 88}, 88, 0.62);
        int[] bells = {93, 100, 98, 105};
        for (int i = 0; i < 4; i++) bell(bells[i], 88 + i * 4, 0.3, i % 2 == 0 ? -0.35 : 0.35, 3, 0.45);
        // The landing: a falling sweep, then a swell that lands exactly on touchdown.
        mix.add(Instruments.wind(6000, 250, 2.5, 0.28, score.sec(7), score.sec(1), score.nextSeed()), score.sec(112), 1, 0.25);
        swell(120, 3, 0.55);
    }

    /** Bars 22-35 of the original cue, placed after the flight (bars 30-43). */
    private void drive() {
        for (int bar = 22; bar < 36; bar++) {
            double b = bar * 4;
            int root = rootAt(bar);
            int[] t = tones(root);
            boolean cycleStart = (bar - 22) % 4 == 0;
            if (bar % 2 == 0) pad(new int[] {root, root + t[1], root + 7}, b, 8, 0.3, 1000, false);
            if (cycleStart) {
                braam(b, new int[] {root - 12, root, root + 7}, 2.5, 0.75);
                crash(b, 0.45);
                if (bar == 22) boom(b, 1.0);
            }
            // Kick: 1, the and of 2, 3 (and the and of 4 on odd bars). Snare on 2 and 4.
            kick(b, 1.0);
            kick(b + 1.5, 0.75);
            kick(b + 2, 0.9);
            if (bar % 2 == 1) kick(b + 3.5, 0.7);
            snare(b + 1, 0.8);
            snare(b + 3, 0.85);
            for (int i = 0; i < 16; i++) hat(b + i * 0.25, i % 4 == 2 ? 0.3 : i % 2 == 0 ? 0.22 : 0.13, i == 14 && bar % 2 == 1);
            // Taiko fill on the last beat of every cycle.
            if ((bar - 22) % 4 == 3) for (int i = 0; i < 4; i++) tom(b + 3 + i * 0.25, i < 2 ? 70 : 100, 0.6 + 0.12 * i, 0.4);
            int[] line = {0, 0, 12, 0, 0, 0, 12, 7};
            for (int i = 0; i < 8; i++) bass(root - 12 + line[i], b + i * 0.5, 0.42, i % 4 == 0 ? 0.7 : 0.55);
            int[] stab = {0, 2, 3, 2, 0, 2, 3, 4};
            for (int i = 0; i < 8; i++) {
                float[] note = Instruments.lead(hz(root + 12 + t[stab[i]]), score.vel(i % 2 == 0 ? 0.5 : 0.38), score.sec(0.3), 1700);
                mix.add(note, score.sec(shift + b + i * 0.5), 0.55, i % 2 == 0 ? -0.4 : 0.4, 0.15);
            }
        }
        // The Motif as the lead: bars 24-27 (over F and C), then an octave up in bars 30-33 (over A and F).
        lead(new int[] {69, 76, 74, 81}, 96, 0.6);
        lead(new int[] {81, 88, 86, 93}, 120, 0.55);
        int[] bells = {81, 88, 86, 93};
        for (int i = 0; i < 4; i++) bell(bells[i], 96 + i * 4, 0.35, 0.3, 3, 0.4);
    }

    /** Bars 36-37: everything drops out but a G pad and an accelerating tom roll. */
    private void roll() {
        double b = 144;
        // Eighths, then triplets, then sixteenths, then thirty-seconds, swelling, stopping half a beat early.
        double[][] steps = {{0, 2, 0.5}, {2, 4, 1 / 3.0}, {4, 6, 0.25}, {6, 7.5, 0.125}};
        int k = 0;
        for (double[] s : steps) {
            for (double x = s[0]; x < s[1] - 1e-9; x += s[2]) {
                double v = 0.3 + 0.65 * x / 7.5;
                tom(b + x, k++ % 2 == 0 ? 90 : 125, v, 0.25);
            }
        }
        snare(b + 7.25, 0.9);
        mix.add(Instruments.wind(300, 8000, 3, 0.3, score.sec(8), score.sec(7.5), score.nextSeed()), score.sec(shift + b), 1, 0.3);
        swell(151.5, 3.5, 0.6);   // cut half a beat early: a gasp of near-silence before the hit
        bass(31, b, 7.5, 0.5);
    }

    /** Bars 38-45: the climax and the button. */
    private void climax() {
        double b = 152;
        braam(b, new int[] {33, 45, 52, 57}, 4, 1.0);
        boom(b, 1.0);
        crash(b, 0.8);
        kick(b, 1.0);
        piano(m("A1"), b, 8, 0.8, 0);
        piano(m("A2"), b, 8, 0.7, 0);
        pad("A2+E3+A3+C4", b, 16, 0.4, 900, false);
        glass(m("A5"), b, 14, 0.25, -0.3, 0.6);
        glass(m("E6"), b, 14, 0.2, 0.3, 0.6);
        // The Motif resolved upward with its added fifth (Motif.Variant.WARM): the logo.
        int[] warm = {81, 88, 86, 93, 100};
        for (int i = 0; i < warm.length; i++) bell(warm[i], b + 2 + i * 1.5, 0.75, (i - 2) * 0.2, 5, 0.55);
        // Button at bar 42.
        boom(168, 0.85);
        bell(69, 168, 0.7, 0, 6, 0.6);
        piano(Score.seq(168, "A2+E3+A3:8"), 0.55, 0);
    }

    // ------------------------------------------------------------------ helpers (drums sit exactly on the grid)

    private void kick(double beat, double vel) {
        mix.add(Instruments.kick(vel), score.sec(shift + beat), 0.95, 0, 0.04);
    }

    private void snare(double beat, double vel) {
        mix.add(Instruments.snare(vel, score.nextSeed()), score.sec(shift + beat), 0.6, 0.05, 0.3);
    }

    private void hat(double beat, double vel, boolean open) {
        mix.add(Instruments.hat(vel, open, score.nextSeed()), score.sec(shift + beat), 0.8, 0.25, 0.08);
    }

    private void tom(double beat, double freq, double vel, double decay) {
        mix.add(Instruments.tom(freq, vel, decay, score.nextSeed()), score.sec(shift + beat), 0.75, freq > 110 ? -0.2 : 0.2, 0.25);
    }

    private void boom(double beat, double vel) {
        mix.add(Instruments.boom(vel, score.nextSeed()), score.sec(shift + beat), 1.0, 0, 0.15);
    }

    private void crash(double beat, double vel) {
        mix.add(Instruments.crash(vel, score.nextSeed()), score.sec(shift + beat), 0.7, 0.3);
    }

    private void braam(double beat, int[] midis, double holdSeconds, double vel) {
        double[] f = new double[midis.length];
        for (int i = 0; i < midis.length; i++) f[i] = hz(midis[i]);
        mix.add(Instruments.braam(f, vel, holdSeconds, score.nextSeed()), score.sec(shift + beat), 0.6, 0.3);
    }

    /** A swell of {@code beats} beats that ends exactly on {@code endBeat}. */
    private void swell(double endBeat, double beats, double vel) {
        mix.add(Instruments.swell(vel, score.sec(beats), score.nextSeed()), score.sec(shift + endBeat - beats), 1, 0.3);
    }

    /** The Motif on the saw lead, one note a bar, doubled an octave down. */
    private void lead(int[] notes, double beat, double vel) {
        for (int i = 0; i < notes.length; i++) {
            double at = score.at(shift + beat + i * 4);
            mix.add(Instruments.lead(hz(notes[i]), score.vel(vel), score.sec(3.6), 2600), at, 1, 0.08, 0.35);
            mix.add(Instruments.lead(hz(notes[i] - 12), score.vel(vel * 0.6), score.sec(3.6), 1800), at, 1, -0.08, 0.3);
        }
    }
}
