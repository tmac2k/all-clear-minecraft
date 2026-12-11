package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Score;
import java.util.ArrayList;
import java.util.List;

/**
 * The trailer cue (docs/trailer-music.md): 112 seconds at 120 bpm in A aeolian, so a bar is exactly two seconds and
 * every cut can land on a beat. Not part of the game's score: it is rendered by {@code renderTrailer} and never
 * goes in the mod jar. Second cut (Dec 11): an orchestra over the synths (choir, spiccato strings, low brass, a taiko
 * section) and a new order: the fights come before the flight, which builds to the climax.
 *
 * <pre>
 * bars  0-7   Signal   drone, hiss, the Motif alone on a bell, a far metal hit; a low choir hum
 * bars  8-19  People   kick, bass, the arpeggio; strings from bar 12, taiko and choir from bar 16; the Motif on piano
 *                      then bells; toms and a riser
 * bars 20-21  HIT      the perimeter's lasers: braam, boom, crash, a choir and brass stab; a bar of ticking
 * bars 22-35  Fights   taiko section, full kit, a string ostinato, a brass ostinato, the choir; a braam for each boss
 *                      (bars 22, 26, 30, 32); the Motif on brass and choir
 * bars 36-37  Breath   the kit drops out: the choir alone, ticking, the engines spooling up
 * bars 38-45  Flight   liftoff (bar 38), the Pilgrim's liftoff (bar 42); four-on-the-floor, octave bass, the Motif
 *                      soaring on the lead and the choir; F G Am C | F G Am G
 * bars 46-47  Roll     E major: an accelerating tom roll, string tremolo, a riser that cuts half a beat early
 * bar  48     CLIMAX   the biggest hit, back on A: full choir and brass; the Motif on bells, resolved upward (logo)
 * bar  52     Button   one last boom under a bell (the store card); ends at 1:52
 * </pre>
 *
 * Drums sit on the grid exactly; the melodic parts keep the score's human timing.
 */
public final class Trailer extends Piece {
    @Override public String id() { return "trailer"; }
    @Override public double seconds() { return 112; }
    @Override protected double bpm() { return 120; }
    @Override protected long seed() { return 0x7EA11E5L; }
    @Override protected double wet() { return 0.24; }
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
        c.add(new Cue(8, "Low pad and a choir hum"));
        c.add(new Cue(12, "Far metal hit"));
        c.add(new Cue(16, "People: kick, bass, arpeggio"));
        c.add(new Cue(24, "Strings enter; the Motif on piano; hats"));
        c.add(new Cue(32, "Taiko and choir; the Motif on high bells; hats double"));
        c.add(new Cue(36, "Tom build and riser"));
        c.add(new Cue(40, "HIT (the perimeter's lasers): braam, boom, choir and brass stab; a bar of ticking"));
        c.add(new Cue(44, "FIGHTS: taiko, full kit, braam (boss 1)"));
        c.add(new Cue(52, "Braam (boss 2); the Motif on brass"));
        c.add(new Cue(60, "Braam (boss 3)"));
        c.add(new Cue(64, "Braam and choir (STEWARD); the Motif an octave up"));
        c.add(new Cue(72, "Breath: kit out, the choir alone, the engines spooling"));
        c.add(new Cue(76, "LIFTOFF: boom, crash, braam; four-on-the-floor; the Motif soaring"));
        c.add(new Cue(84, "Second LIFTOFF (the Pilgrim): boom, choir up an octave, bells"));
        c.add(new Cue(92, "Roll on E: accelerating toms, string tremolo, riser"));
        c.add(new Cue(95.75, "Riser cuts: half a beat of near-silence before the climax"));
        c.add(new Cue(96, "CLIMAX: the biggest hit, choir and brass; the Motif on bells, resolved upward (logo)"));
        c.add(new Cue(104, "Button: last boom under a bell (store card)"));
        c.add(new Cue(112, "End"));
        return c;
    }

    /** Root, third, fifth, octave, tenth for the chord on {@code root}: minor on A, major on F, C, G and E. */
    private static int[] tones(int root) {
        int third = root % 12 == 9 ? 3 : 4;
        return new int[] {0, third, 7, 12, 12 + third};
    }

    @Override
    protected void compose() {
        signal();
        people();
        hit();
        fights();
        breath();
        flight();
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
        choir(new int[] {45, 52, 57}, 16, 16, 0.18, 3, false);
        mix.add(Instruments.metal(hz(45), 0.7, score.nextSeed()), score.sec(24), 1, 0.4, 0.5);
        taiko(24, 0.55);
        piano(m("A1"), 16, 8, 0.35, 0);
        piano(m("A2"), 16, 8, 0.28, 0);
        swell(32, 4, 0.35);
    }

    /** Bars 8-19: the people, building. */
    private void people() {
        int[] cycle = {45, 41, 48, 43};   // Am F C G
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int bar = 8; bar < 20; bar++) {
            double b = bar * 4;
            double ramp = (bar - 8) / 11.0;
            int root = cycle[(bar / 2) % 4];
            int[] t = tones(root);
            if (bar % 2 == 0) pad(new int[] {root, root + t[1], root + 7}, b, 8, 0.18 + 0.1 * ramp, 650 + 400 * ramp, false);
            kick(b, 0.35 + 0.45 * ramp);
            kick(b + 2, 0.3 + 0.45 * ramp);
            for (int i = 0; i < 8; i++) bass(root - 12, b + i * 0.5, 0.42, (i % 4 == 0 ? 0.6 : 0.45) * (0.5 + 0.5 * ramp));
            int[] pattern = {0, 2, 3, 2, 1, 2, 3, 4, 0, 2, 3, 4, 3, 2, 1, 2};
            for (int i = 0; i < 16; i++) {
                float[] note = Instruments.sineArp(hz(root + 24 + t[pattern[i]]), score.vel(i % 4 == 0 ? 0.38 : 0.28), 0.12);
                arp.add(note, score.at(b + i * 0.25), 0.3 + 0.5 * ramp, i % 2 == 0 ? -0.35 : 0.35);
            }
            // Strings: eighths from bar 12, sixteenths from bar 16.
            if (bar >= 12) {
                double step = bar >= 16 ? 0.25 : 0.5;
                int[] ost = {0, 7, 12, 7};
                int k = 0;
                for (double x = 0; x < 4 - 1e-9; x += step, k++)
                    strings(root + ost[k % 4], b + x, step * 0.7, (k % 4 == 0 ? 0.5 : 0.36) * (0.6 + 0.5 * ramp), k % 2 == 0 ? -0.3 : 0.3);
            }
            if (bar >= 16) {
                taiko(b, 0.7);
                taiko(b + 1.5, 0.5);
                if (bar % 2 == 0) choir(new int[] {root + 12, root + 12 + t[1], root + 19}, b, 8, 0.22, 1.2, false);
            }
            if (bar >= 12 && bar < 16) for (int i = 0; i < 8; i++) hat(b + i * 0.5, i % 2 == 0 ? 0.28 : 0.18, false);
            if (bar >= 16) for (int i = 0; i < 16; i++) hat(b + i * 0.25, i % 4 == 0 ? 0.3 : 0.17, false);
        }
        arp.delay(score.sec(0.75), 0.3, 0.35);
        mix.add(arp, 0.8, 0.25);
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

    /** Bars 20-21: the perimeter's lasers. A stab, a bar of ticking, a pickup into the fights. */
    private void hit() {
        double b = 80;
        braam(b, new int[] {33, 45, 52}, 3, 0.95);
        boom(b, 1.0);
        crash(b, 0.6);
        kick(b, 1.0);
        choir(new int[] {57, 60, 64, 69}, b, 3, 0.5, 0.05, true);
        brassNote(33, b, 3, 0.7, 0.05);
        brassNote(45, b, 3, 0.6, 0.05);
        for (int i = 4; i < 12; i++) hat(b + i * 0.5, 0.14, false);
        for (int i = 0; i < 8; i++) tom(86 + i * 0.25, i % 2 == 0 ? 85 : 110, 0.45 + 0.5 * i / 7.0, 0.3);
        taiko(87, 0.8);
        snare(87.5, 0.9);
        swell(88, 1.5, 0.45);
    }

    /** Bars 22-35: the boss fights, a braam for each (bars 22, 26, 30, 32). */
    private void fights() {
        int[] cycle = {45, 41, 48, 43};   // Am F C G, restarting on A at bar 22
        for (int bar = 22; bar < 36; bar++) {
            double b = bar * 4;
            int root = bar >= 34 ? 43 : cycle[((bar - 22) / 2) % 4];
            int[] t = tones(root);
            boolean boss = bar == 22 || bar == 26 || bar == 30 || bar == 32;
            if (bar % 2 == 0) {
                pad(new int[] {root, root + t[1], root + 7}, b, 8, 0.28, 1000, false);
                choir(new int[] {root + 12, root + 12 + t[1], root + 19, root + 24}, b, 8, bar >= 32 ? 0.3 : 0.2, 0.6, bar >= 32);
            }
            if (boss) {
                braam(b, new int[] {root - 12, root, root + 7}, 2.5, bar == 32 ? 0.95 : 0.8);
                crash(b, 0.5);
                boom(b, bar == 22 || bar == 32 ? 1.0 : 0.75);
            }
            // Kit: kick 1, the and of 2, 3 (and the and of 4 on odd bars); snare 2 and 4.
            kick(b, 1.0);
            kick(b + 1.5, 0.75);
            kick(b + 2, 0.9);
            if (bar % 2 == 1) kick(b + 3.5, 0.7);
            snare(b + 1, 0.8);
            snare(b + 3, 0.85);
            for (int i = 0; i < 16; i++) hat(b + i * 0.25, i % 4 == 2 ? 0.22 : i % 2 == 0 ? 0.15 : 0.09, i == 14 && bar % 2 == 1);
            // The taiko section: the big drum on 1 and 3, the middle ones on the offbeats, a fill closing each pair.
            taiko(b, 0.9);
            taiko(b + 2, 0.75);
            tom(b + 0.75, 78, 0.45, 0.4);
            tom(b + 2.75, 78, 0.45, 0.4);
            if (bar % 2 == 1) for (int i = 0; i < 4; i++) tom(b + 3 + i * 0.25, i < 2 ? 70 : 100, 0.6 + 0.12 * i, 0.4);
            // Bass and the brass ostinato (3 + 3 + 2 eighths), the strings sawing sixteenths under it all.
            int[] line = {0, 0, 12, 0, 0, 0, 12, 7};
            for (int i = 0; i < 8; i++) bass(root - 12 + line[i], b + i * 0.5, 0.42, i % 4 == 0 ? 0.7 : 0.55);
            brassNote(root - 12, b, 1.3, 0.38, 0.02);
            brassNote(root - 12, b + 1.5, 1.3, 0.32, 0.02);
            brassNote(root - 5, b + 3, 0.8, 0.32, 0.02);
            int[] ost = {0, 12, 7, 12, 0, 12, 7, 12, 3, 12, 7, 12, 0, 12, 7, 15};
            for (int i = 0; i < 16; i++) {
                int step = ost[i] == 3 ? t[1] : ost[i] == 15 ? 12 + t[1] : ost[i];
                strings(root + 12 + step, b + i * 0.25, 0.17, i % 4 == 0 ? 0.34 : 0.24, i % 2 == 0 ? -0.35 : 0.35);
            }
        }
        // The Motif: on the horns over bars 26-29, then up an octave on the lead with the choir for STEWARD (bars 32-35).
        int[] motif = {69, 76, 74, 81};
        for (int i = 0; i < 4; i++) brassNote(motif[i] - 12, 104 + i * 4, 3.5, 0.55, 0.25);
        lead(new int[] {81, 88, 86, 93}, 128, 0.5);
        for (int i = 0; i < 4; i++) choir(new int[] {motif[i] + 12}, 128 + i * 4, 3.6, 0.3, 0.15, true);
        for (int i = 0; i < 4; i++) tom(143 + i * 0.25, i < 2 ? 70 : 100, 0.7 + 0.08 * i, 0.4);
    }

    /** Bars 36-37: everything drops but the choir; ticking; the engines spool up. */
    private void breath() {
        double b = 144;
        choir(new int[] {41, 53, 57, 60, 65}, b, 8, 0.4, 0.4, false);
        pad(new int[] {41, 48, 57}, b, 8, 0.25, 700, false);
        for (int i = 0; i < 16; i++) hat(b + 2 + i * 0.25, 0.1 + 0.12 * i / 15.0, false);
        mix.add(Instruments.wind(140, 2600, 1.2, 0.45, score.sec(8), score.sec(1.5), score.nextSeed()), score.sec(b + 1), 1, 0.2);
        bass(29, b, 7.5, 0.5);
        for (int i = 0; i < 8; i++) tom(150 + i * 0.25, i % 2 == 0 ? 85 : 115, 0.45 + 0.5 * i / 7.0, 0.3);
        snare(151.5, 0.9);
        swell(152, 2, 0.5);
    }

    /**
     * Bars 38-45: the flight. Liftoff on the downbeat with an engine roar, the Pilgrim's liftoff at bar 42 with a
     * second boom and the choir up an octave.
     */
    private void flight() {
        int[] chords = {41, 43, 45, 48, 41, 43, 45, 43};                                   // one per bar: F G Am C F G Am G
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int lift : new int[] {152, 168}) {
            boom(lift, 1.0);
            crash(lift, 0.65);
            braam(lift, lift == 152 ? new int[] {29, 41, 48} : new int[] {29, 41, 48, 53}, 2.5, 0.85);
            mix.add(Instruments.wind(50, 260, 0.9, 0.5, score.sec(14), score.sec(2), score.nextSeed()), score.sec(lift), 1, 0.1);
        }
        for (int k = 0; k < 8; k++) {
            double b = (38 + k) * 4;
            int root = chords[k];
            int[] t = tones(root);
            boolean high = k >= 4;
            pad(new int[] {root, root + t[1], root + 7, root + 12}, b, 4, 0.3, 1500, false);
            choir(high ? new int[] {root + 12, root + 12 + t[1], root + 19, root + 24, root + 24 + t[1]}
                       : new int[] {root, root + t[1], root + 7, root + 12}, b, 4, high ? 0.36 : 0.3, 0.3, true);
            brassNote(root - 12, b, 3.6, 0.5, 0.15);
            brassNote(root, b, 3.6, 0.4, 0.15);
            for (int i = 0; i < 4; i++) kick(b + i, i == 0 ? 1.0 : 0.85);
            snare(b + 1, 0.8);
            snare(b + 3, 0.85);
            if (k % 2 == 1) snare(b + 3.75, 0.5);
            taiko(b, 0.8);
            if (k % 2 == 1) taiko(b + 2.5, 0.6);
            for (int i = 0; i < 16; i++) hat(b + i * 0.25, i % 4 == 2 ? 0.3 : i % 2 == 0 ? 0.2 : 0.12, i % 4 == 2);
            for (int i = 0; i < 8; i++) bass(root - 12 + (i % 2 == 1 ? 12 : 0), b + i * 0.5, 0.4, i % 2 == 0 ? 0.75 : 0.55);
            int[] pattern = {0, 2, 3, 4, 3, 2, 3, 4, 0, 2, 3, 4, 3, 4, 3, 2};
            for (int i = 0; i < 16; i++) {
                float[] note = Instruments.sineArp(hz(root + 36 + t[pattern[i]]), score.vel(i % 4 == 0 ? 0.4 : 0.3), 0.1);
                arp.add(note, score.at(b + i * 0.25), 0.6, i % 2 == 0 ? -0.4 : 0.4);
                strings(root + 12 + t[pattern[i] % 3], b + i * 0.25, 0.17, i % 4 == 0 ? 0.32 : 0.22, i % 2 == 0 ? 0.35 : -0.35);
            }
            if (k == 3 || k == 7) for (int i = 0; i < 4; i++) tom(b + 3 + i * 0.25, i < 2 ? 75 : 105, 0.55 + 0.12 * i, 0.35);
        }
        arp.delay(score.sec(0.75), 0.3, 0.3);
        mix.add(arp, 0.75, 0.25);
        // The Motif soaring (A E D A, one note a bar), then again an octave up with bells for the Pilgrim.
        lead(new int[] {69, 76, 74, 81}, 152, 0.6);
        lead(new int[] {81, 88, 86, 93}, 168, 0.6);
        int[] bells = {93, 100, 98, 105};
        for (int i = 0; i < 4; i++) bell(bells[i], 168 + i * 4, 0.35, i % 2 == 0 ? -0.35 : 0.35, 3, 0.45);
    }

    /** Bars 46-47: the roll on E, stopping half a beat early. */
    private void roll() {
        double b = 184;
        double[][] steps = {{0, 2, 0.5}, {2, 4, 1 / 3.0}, {4, 6, 0.25}, {6, 7.5, 0.125}};
        int k = 0;
        for (double[] s : steps) {
            for (double x = s[0]; x < s[1] - 1e-9; x += s[2]) {
                double v = 0.3 + 0.65 * x / 7.5;
                tom(b + x, k++ % 2 == 0 ? 90 : 125, v, 0.25);
                if (x % 1 == 0) taiko(b + x, 0.4 + 0.5 * x / 7.5);
            }
        }
        // String tremolo climbing the E chord.
        int[] climb = {52, 56, 59, 64, 68, 71, 76, 80};
        for (int i = 0; i < 60; i++) strings(climb[Math.min(7, i / 8)], b + i * 0.125, 0.1, 0.25 + 0.3 * i / 59.0, i % 2 == 0 ? -0.3 : 0.3);
        choir(new int[] {52, 56, 59, 64}, b, 7.4, 0.4, 2.5, true);
        brassNote(40, b, 7.4, 0.55, 3);
        snare(b + 7.25, 0.9);
        mix.add(Instruments.wind(300, 8000, 3, 0.3, score.sec(8), score.sec(7.5), score.nextSeed()), score.sec(b), 1, 0.3);
        swell(191.5, 3.5, 0.6);   // cut half a beat early: a gasp of near-silence before the hit
        bass(28, b, 7.5, 0.5);
    }

    /** Bar 48 on: the climax and the button. */
    private void climax() {
        double b = 192;
        braam(b, new int[] {33, 45, 52, 57}, 4, 1.0);
        boom(b, 1.0);
        crash(b, 0.8);
        kick(b, 1.0);
        taiko(b, 1.0);
        choir(new int[] {45, 52, 57, 60, 64, 69}, b, 7, 0.5, 0.05, true);
        brassNote(33, b, 6, 0.7, 0.05);
        brassNote(45, b, 6, 0.6, 0.05);
        piano(m("A1"), b, 8, 0.8, 0);
        piano(m("A2"), b, 8, 0.7, 0);
        pad("A2+E3+A3+C4", b, 16, 0.4, 900, false);
        glass(m("A5"), b, 14, 0.25, -0.3, 0.6);
        glass(m("E6"), b, 14, 0.2, 0.3, 0.6);
        // The Motif resolved upward with its added fifth (Motif.Variant.WARM): the logo.
        int[] warm = {81, 88, 86, 93, 100};
        for (int i = 0; i < warm.length; i++) bell(warm[i], b + 2 + i * 1.5, 0.75, (i - 2) * 0.2, 5, 0.55);
        // Button at bar 52.
        boom(208, 0.85);
        taiko(208, 0.7);
        bell(69, 208, 0.7, 0, 6, 0.6);
        choir(new int[] {57, 64, 69}, 208, 6, 0.25, 1.5, false);
        piano(Score.seq(208, "A2+E3+A3:8"), 0.55, 0);
    }

    // ------------------------------------------------------------------ helpers (drums sit exactly on the grid)

    private void kick(double beat, double vel) {
        mix.add(Instruments.kick(vel), score.sec(beat), 0.95, 0, 0.04);
    }

    private void snare(double beat, double vel) {
        mix.add(Instruments.snare(vel, score.nextSeed()), score.sec(beat), 0.6, 0.05, 0.3);
    }

    private void hat(double beat, double vel, boolean open) {
        mix.add(Instruments.hat(vel, open, score.nextSeed()), score.sec(beat), 0.7, 0.25, 0.08);
    }

    private void tom(double beat, double freq, double vel, double decay) {
        mix.add(Instruments.tom(freq, vel, decay, score.nextSeed()), score.sec(beat), 0.75, freq > 110 ? -0.2 : 0.2, 0.25);
    }

    /** The big drum: a deep, long tom with a second skin a hair behind, the room carrying it. */
    private void taiko(double beat, double vel) {
        mix.add(Instruments.tom(52, vel, 0.7, score.nextSeed()), score.sec(beat), 0.9, -0.1, 0.35);
        mix.add(Instruments.tom(64, vel * 0.7, 0.5, score.nextSeed()), score.sec(beat) + 0.012, 0.7, 0.15, 0.35);
    }

    private void boom(double beat, double vel) {
        mix.add(Instruments.boom(vel, score.nextSeed()), score.sec(beat), 1.0, 0, 0.15);
    }

    private void crash(double beat, double vel) {
        mix.add(Instruments.crash(vel, score.nextSeed()), score.sec(beat), 0.7, 0.3);
    }

    private void braam(double beat, int[] midis, double holdSeconds, double vel) {
        double[] f = new double[midis.length];
        for (int i = 0; i < midis.length; i++) f[i] = hz(midis[i]);
        mix.add(Instruments.braam(f, vel, holdSeconds, score.nextSeed()), score.sec(beat), 0.6, 0.3);
    }

    /** A swell of {@code beats} beats that ends exactly on {@code endBeat}. */
    private void swell(double endBeat, double beats, double vel) {
        mix.add(Instruments.swell(vel, score.sec(beats), score.nextSeed()), score.sec(endBeat - beats), 1, 0.3);
    }

    /** The choir on every pitch of {@code midis}, held {@code beats}, swelling in over {@code attack} seconds. */
    private void choir(int[] midis, double beat, double beats, double vel, double attack, boolean open) {
        double each = vel / Math.sqrt(midis.length);
        for (int midi : midis)
            mix.add(Instruments.choir(hz(midi), score.vel(each), score.sec(beats), attack, open, score.nextSeed()), score.at(beat), 1, 0.5);
    }

    private void brassNote(int midi, double beat, double beats, double vel, double attack) {
        mix.add(Instruments.brass(hz(midi), score.vel(vel), score.sec(beats), attack, score.nextSeed()), score.at(beat), 1, 0.3);
    }

    private void strings(int midi, double beat, double beats, double vel, double pan) {
        mix.add(Instruments.strings(hz(midi), score.vel(vel), score.sec(beats), score.nextSeed()), score.at(beat), 0.55, pan, 0.25);
    }

    /** The Motif on the saw lead, one note a bar, doubled an octave down. */
    private void lead(int[] notes, double beat, double vel) {
        for (int i = 0; i < notes.length; i++) {
            double at = score.at(beat + i * 4);
            mix.add(Instruments.lead(hz(notes[i]), score.vel(vel), score.sec(3.6), 2600), at, 1, 0.08, 0.35);
            mix.add(Instruments.lead(hz(notes[i] - 12), score.vel(vel * 0.6), score.sec(3.6), 1800), at, 1, -0.08, 0.3);
        }
    }
}
