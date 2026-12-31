# Crossing step

This disposable dagger trial uses a shallow hop to test a sideways change of
direction in flight. In [crossing.py](crossing.py), change the left blade at
tick 23, or move just that key in time. The right hand is already dropping
to the belt. Both arms use headings relative to the facing. Change `face`
on the trunk to turn the whole figure without bending the route.

`kit.twin.phrase` samples the union of the two hand tracks, trunk, optional
legs and quarter ticks. Each destination key gives its incoming ease. Every
track starts at zero and ends at the clip duration. The leg track owns
`feet` and can take over `height` and `shift` throughout. Missing fields at
a key take the guard value. Use `body` for both legs and trunk.

`Motion.route` takes rows of tick, left, up, forward and incoming ease.
Distances are blocks relative to the initial facing. Begin at the origin,
use quarter ticks and end at the last tick. Height stays above or on the
floor. The drawing rides with the actor. Name plants explicitly where
needed. The exporter samples the same path for support and the server's
planar step and lift. The server still resolves collisions. For a ballistic
launch use a separate motion.

From the repository root with the kit classpath prepared, run

```sh
art=mods/combat/art
demo=$art/trial/tracks
python3 -B "$art/sketch.py" set "$demo/tracks.py" --stage
python3 -B "$demo/film_tracks.py" > build/tracks.shots
SKETCH_SPEED=2 python3 -B "$art/sketch.py" chain "$demo/tracks.py"
```

Play the shots in the disposable film world or enable both sketch packs,
equip two daggers and tap twice, the second time as the left blade rises.
The chain uses the same visit clock and two pose histories as the client.
Set `SKETCH_SPEED` to swings per second for the equipped pair (default 1.6).
The rehearsal starts in a relaxed two-item stance and assumes level ground, no
steering or hit stop and a buffered second tap. It has no live walking
pose, network corrections or camera input.

After filming, compare at recorded clip ticks with

```sh
python3 -B "$demo/compare.py" build/sketch/tracks/set/chain.tsv testbed/run/shots/film/tracks/trace.jsonl
```

Errors are 3D distances in player model pixels, relative to the feet at
yaw zero. The tool interpolates adjacent rehearsal samples within each
visit and skips frames beyond the final sample. Check initial stance
entry separately from the buffered link. The landmarks measure joint
placement only. They cannot judge blade orientation or screen coverage.

For a link at the actual render cadence, replay the trace clock first.
The preview writes replay.mp4 and replay.tsv next to chain.mp4.
Only the clock, node and picture count come from the take. The trace has
no joint input to the solver. Set FFMPEG if ffmpeg is outside PATH. It assumes
the zero entry and unmodified attack speed of this trial. The first frame
can precede the move and report a clamped zero. Skip that frame.

```sh
trace=testbed/run/shots/film/tracks/trace.jsonl
folder=build/sketch/tracks/set
SKETCH_SPEED=2 java -Djava.awt.headless=true -cp "$(cat mods/combat/build/sketch.classpath)" \
  io.github.virtuouz.slop.combat.impl.clip.Preview "$folder" false --replay .55 "$trace"
python3 -B "$demo/compare.py" "$folder/replay.tsv" "$trace"
```
