#!/bin/sh
# The whisper HORIZON-01 hears at the lock: "Pilgrim?", once, down a very long radio path.
# The take (tools/whisper/pilgrim-take.wav) was spoken by Piper 2023.11.14-2 (MIT) with the voice en_US-ljspeech-high,
# trained from scratch on the LJ Speech recordings (public domain): "Pilgrim?" --length_scale 1.5 --noise_scale 0.8 --noise_w 0.8.
# The P is a puff of air between 0.02 and 0.108 s: it is lifted and kept wide, or the narrow band loses it.
# Needs ffmpeg. Run from the repo root.
take=tools/whisper/pilgrim-take.wav
out=${1:-mod/src/main/resources/assets/allclear_horizon/sounds/horizon_whisper.ogg}
ffmpeg -y -loglevel error -i "$take" -f lavfi -i "anoisesrc=color=pink:r=44100:d=2.1:a=1:seed=7" -filter_complex "
[0:a]aresample=44100,volume=${GAIN:-0}dB,asplit=2[p0][w0];
[p0]afade=t=out:st=0.095:d=0.02,highpass=f=250,lowpass=f=6500,volume=${P:-12}dB[p];
[w0]afade=t=in:st=0.09:d=0.02,highpass=f=300,lowpass=f=3400[w];
[p][w]amix=inputs=2:duration=longest:normalize=0,adelay=250,apad=whole_dur=2.1,aecho=0.8:0.5:90|170:0.20|0.10[v];
[1:a]highpass=f=500,lowpass=f=2600,volume=0.022,afade=t=in:d=0.25,afade=t=out:st=1.6:d=0.5[h];
[v][h]amix=inputs=2:duration=first:normalize=0,afade=t=out:st=1.75:d=0.35,alimiter=limit=0.25:level=0,atrim=0:2.1[o]" \
  -map "[o]" -map_metadata -1 -ac 1 -ar 44100 -c:a libvorbis -q:a 5 "$out"
