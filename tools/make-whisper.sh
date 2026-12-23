#!/bin/sh
# The whisper HORIZON-01 hears at the lock: a designed cue, not a voice. Pink noise through three band filters, shaped
# into three breaths with the last one rising, over a faint band hiss. Needs ffmpeg. Run from the repo root.
out=mod/src/main/resources/assets/allclear_horizon/sounds/horizon_whisper.ogg
mkdir -p "$(dirname "$out")"
ffmpeg -y -loglevel error -f lavfi -i "anoisesrc=color=pink:duration=1.7:sample_rate=44100:seed=11" -filter_complex "[0]asplit=4[a][b][c][d];[a]bandpass=f=700:width_type=q:w=2.5,volume='2.2*exp(-pow((t-0.40)/0.055,2))+1.8*exp(-pow((t-0.66)/0.085,2))+1.2*exp(-pow((t-0.98)/0.09,2))':eval=frame[low];[b]bandpass=f=2300:width_type=q:w=3,volume='1.6*exp(-pow((t-0.38)/0.05,2))+0.9*exp(-pow((t-0.70)/0.07,2))+2.2*exp(-pow((t-1.04)/0.10,2))':eval=frame[mid];[c]highpass=f=4500,volume='0.9*exp(-pow((t-0.55)/0.03,2))':eval=frame[s];[d]bandpass=f=1400:width_type=q:w=0.8,volume=0.05[bed];[low][mid][s][bed]amix=inputs=4:normalize=0,afade=t=in:d=0.2,afade=t=out:st=1.35:d=0.35,volume=-4dB" -ac 1 -c:a libvorbis -q:a 4 "$out"
