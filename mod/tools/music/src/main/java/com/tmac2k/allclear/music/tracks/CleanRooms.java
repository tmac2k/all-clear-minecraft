package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;

/**
 * 8. The Facility. D lydian, 96 bpm, exact. A glass pad; a cyan sine arpeggio in perfect eighths; the
 * motif dry (clinical, no reverb on the lead) at 1:10 and 2:30; it never resolves.
 */
public final class CleanRooms extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "clean_rooms"; }
    @Override public double seconds() { return 200; }
    @Override protected double bpm() { return 96; }
    @Override protected long seed() { return 0xC1EA4L; }
    @Override protected double wet() { return 0.28; }
    @Override public double fadeOutSeconds() { return 10; }

    private static final String[][] CHORDS = {
            {"D3", "A3", "E4"}, {"E3", "B3", "G#4"}, {"B2", "F#3", "C#4"}, {"A2", "E3", "B3"}};
    private static final int[][] ARP = {
            {74, 81, 76, 78, 74, 81, 76, 69}, {76, 83, 80, 78, 76, 83, 80, 71},
            {71, 78, 73, 74, 71, 78, 73, 66}, {69, 76, 71, 73, 69, 76, 71, 64}};

    @Override
    protected void compose() {
        score.exact();
        int sections = 9;    // eight bars each
        for (int s = 0; s < sections; s++) {
            String[] c = CHORDS[s % 4];
            for (int i = 0; i < c.length; i++) glass(m(c[i]), s * 32, 30, 0.36, -0.4 + 0.4 * i, 0.5);
        }
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int bar = 4; bar < 70; bar++) {
            // Two bars' rest in every eight; under the motif the arpeggio drops back.
            if (bar % 8 >= 6) continue;
            int[] pattern = ARP[(bar / 8) % 4];
            double under = (bar >= 28 && bar < 31) || (bar >= 60 && bar < 63) ? 0.5 : 1;
            for (int i = 0; i < 8; i++) {
                boolean accent = i % 4 == 0;
                arp.add(Instruments.sineArp(hz(pattern[i]), (accent ? 0.45 : 0.36) * under, 0.16), score.at(bar * 4 + i * 0.5), 1, i % 2 == 0 ? -0.25 : 0.25);
            }
        }
        arp.delay(score.sec(0.75), 0.3, 0.4);
        mix.add(arp, 0.9, 0.25);
        motif(112);
        motif(240);
        // The last chord is the lydian II over D: it hangs.
        glass(m("D3"), 288, 24, 0.3, 0, 0.6);
        glass(m("E4"), 288, 24, 0.3, -0.3, 0.6);
        glass(m("G#4"), 288, 24, 0.28, 0.3, 0.6);
    }

    /** The motif in equal, cold time, dry. */
    private void motif(double beat) {
        int[] notes = {69, 76, 74, 81};
        for (int i = 0; i < 4; i++) mix.add(Instruments.sineArp(hz(notes[i]), 0.5, 0.9), score.at(beat + i * 2), 1, 0, 0);
    }
}
