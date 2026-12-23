#!/bin/sh
# Marian Colony Control's looped message aboard CANOPY: four lines heard under the carrier, as through a radio.
# The takes (tools/marian/*-take.wav) were spoken by Piper 2023.11.14-2 (MIT) with the voice en_US-ljspeech-high, trained from
# scratch on the LJ Speech recordings (public domain): --length_scale 1.1 --noise_scale 0.6 --noise_w 0.8 --sentence_silence 0.45.
# The same voice as the whisper at HORIZON-01 (make-whisper.sh). Needs ffmpeg. Run from the repo root.
out=mod/src/main/resources/assets/allclear_canopy/sounds/voice
mkdir -p "$out"
# line, take, from, to, tail: the carrier opens just before she speaks and drops just after.
line() {
  len=$(awk "BEGIN{print $4-$3}"); all=$(awk "BEGIN{print $4-$3+0.35+$5}")
  ffmpeg -y -loglevel error -i "tools/marian/$2-take.wav" -f lavfi -i "anoisesrc=color=pink:r=44100:d=$all:a=1:seed=7" -filter_complex "
[0:a]aresample=44100,atrim=$3:$4,asetpts=PTS-STARTPTS,highpass=f=320,lowpass=f=3600,acompressor=threshold=0.08:ratio=4:attack=5:release=80:makeup=3,adelay=350,apad=whole_dur=$all[v];
[1:a]highpass=f=600,lowpass=f=3000,volume=0.05,afade=t=in:d=0.05[h];
[v][h]amix=inputs=2:duration=first:normalize=0,alimiter=limit=0.6:level=0,atrim=0:$all[o]" \
    -map "[o]" -map_metadata -1 -ac 1 -ar 44100 -c:a libvorbis -q:a 4 "$out/canopy_$1.ogg"
}
line loop_1 loop_1 0.09 6.95 0.5      # joined part way into "Pilgrim?"
line loop_2 loop_2 0 8.4 0.5
line loop_3 loop_3 0 7.7 0.5
line loop_cut loop_1 1.30 3.89 0      # the same recording, stopped dead at "Con-"

# Her live lines, everywhere she is on the radio: tools/marian/lines.txt (id|words), clearer than the loop. The takes are not
# kept in the repo: speak each line with Piper as above (--length_scale 1.05 --sentence_silence 0.35; seven of them were clearer at 1.18, noise 0.5 and 0.6) to build/marian/live/<id>.wav.
if [ -d build/marian/live ]; then
  while IFS='|' read -r id words; do
    ffmpeg -nostdin -y -loglevel error -i "build/marian/live/$id.wav" -f lavfi -i "anoisesrc=color=pink:r=44100:d=30:a=1:seed=7" -filter_complex "
[0:a]aresample=44100,highpass=f=220,lowpass=f=5200,acompressor=threshold=0.1:ratio=3:attack=5:release=100:makeup=2.5,adelay=250,apad=pad_dur=0.1[v];
[1:a]highpass=f=600,lowpass=f=3000,volume=0.02,afade=t=in:d=0.05[h];
[v][h]amix=inputs=2:duration=first:normalize=0,alimiter=limit=0.6:level=0[o]" \
      -map "[o]" -map_metadata -1 -ac 1 -ar 44100 -c:a libvorbis -q:a 3 "$out/$id.ogg"
  done < tools/marian/lines.txt
fi
