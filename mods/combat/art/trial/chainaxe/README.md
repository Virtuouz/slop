# Chain Axe

- Guard starts between the boots with the left foot ahead and the axe behind the right hip.
- Feet step left into the cast, meet the target together and push off its surface.
- Cause starts in the legs. Rising hips turn the chest before the shoulders draw the axe clear.
- Lead and trail pass outside the elbow. The head overtakes the wrist at release and the line tightens on contact.
- Off hand and grips keep the end upright in the left palm. The right feeds the line and closes against the left on the pull.
- Run-out ends in a two-foot brace on a hit or a rolling recovery on a miss.

Take the iron axe from Combat with an empty off hand. Aim and tap attack twice to pull.
Hold attack for eleven ticks and release to commit immediately. Jump off a target,
aim at another surface and tap again in flight. Attack while braced on a giant to chop.

Run `python3 install_chain.py` to rebuild from the quarter-tick poses in `game/drawings.tar.xz`
and the windows in its `moves.json`. Positions use
blocks with Z up and rotations are scalar-first quaternions. Ride clips remove root
height because the server moves the rider. Hit positions follow the live sweep.
Run `node icon.mjs` to redraw both slot sizes.
