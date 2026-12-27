#!/bin/bash
# grave_film.sh <idea> <out.mp4> <folder for frames>    FFMPEG says where ffmpeg is
cd "$(dirname "$0")"; N=6; for p in $(seq 0 $((N-1))); do nice node grave_film.mjs $1 $3 $p $N & done; wait
${FFMPEG:-ffmpeg} -y -loglevel error -framerate 30 -i $3/%04d.png -c:v libx264 -crf 17 -pix_fmt yuv420p -movflags +faststart $2 && rm $3/[0-9]*.png && rmdir $3
