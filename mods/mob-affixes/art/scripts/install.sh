#!/bin/sh
# Usage: ./install.sh <script> <title>. Builds a model and copies it to where the game reads it.
# For tier looks, leave out the title: ./install.sh <mob>_tiers
set -e
cd "$(dirname "$0")"
assets=../../src/main/resources/assets/slop_mob_affixes
if [ -z "$2" ]; then
    rm -rf out/assets out/looks
    node "$1.mjs"
    mkdir -p $assets ../looks
    cp -r out/assets/. $assets/
    # A script may write its .bbmodel files there itself.
    [ ! -d out/looks ] || cp -r out/looks/. ../looks/
    exit
fi
node "$1.mjs"
mkdir -p $assets/geo/entity $assets/animations/entity $assets/textures/entity
cp "out/$2.geo.json" $assets/geo/entity/
cp "out/$2.animation.json" $assets/animations/entity/
cp "out/$2.png" "out/$2_glowmask.png" $assets/textures/entity/
cp "out/$2.bbmodel" ..
