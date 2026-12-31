# Stage a fight

The BossShots step `stage exchange take-a` plays [exchange.json](exchange.json).
It creates two client-side players and records their exchange. The [stand script](exchange.shots)
builds the court first and runs the same take twice. From the project root, with
HELPER and FFMPEG pointing to the queue script and ffmpeg:

```sh
python3 "$HELPER" film testbed/src/main/resources/stage/exchange.shots
takes=testbed/run/shots/film
diff -qr "$takes/take-a" "$takes/take-b"
mkdir -p build/review
"$FFMPEG" -framerate 30 -i "$takes/take-a/%05d.png" -c:v libx264 -pix_fmt yuv420p -crf 16 -movflags +faststart build/review/exchange.mp4
```

Use fresh take names or remove the old numbered pictures first. Use the scene's fps
for encoding. BossShots waits for the stage before advancing its script. Give the
world time to settle and park the local player near the set but outside the lens.
Use a still set, clear weather, fixed daylight and no spawning. The stage controls
the client clock, actor seeds, camera noise and light flicker. It doesn't rewind
the server, seed arbitrary particle providers, freeze animated textures or reset
other mods. A live world can still differ between takes.

## Time and frame size

Put another lower-case file alongside this one. Run
`stage <file-stem> [take-name [from [until]]]`. The name defaults to the stem.
The saved range includes from and excludes until, in scene ticks, defaulting to
zero and `end`. Playback always warms up from zero so a pickup keeps the pose,
steps and trail history. Output starts at 00000.png on the first sample in range.
At `fps` 30 or 60 one render produces one frame regardless of machine speed.
`aspect` selects 1280×720 (16:9), 960×720 (4:3) or 720×1280 (9:16).
`letterbox` adds black bars over the top and bottom tenth of each saved picture.

Optional `slow` rows give ordered, disjoint spans `t` through `until` at
`rate` world ticks per second (1 to 20). Outside spans the rate is 20.
The integrated server receives rate changes and returns to its previous rate
after the take. It still runs in wall time. The client advances by the exact
number of scene ticks covered by each frame, even across a rate boundary.

## Actors

Give each actor a unique `name`, `type` (player or a mob registry ID), feet
`at` [x,y,z], `yaw` in degrees (0 south, −90 east), and ordered `actions`.
Players accept a skin texture resource ID and optional `slim` flag. Omit the
texture to use the game's default for the seeded UUID. Optional `gear` maps
mainhand, offhand, head, chest, legs and feet to item command strings, including
components. Mobs have no AI. All actors follow marks without collision.
These are visual cues, with no damage, inventory or authority on the server.

Each action starts at `t`. Offsets add together in world space.

* `walk` adds `by` [x,y,z] over `duration`. `turn` adds `degrees`.
  Zero duration places or turns instantly. Positions are sampled at world ticks
  and interpolated by the game.
* `jump` takes a parabolic arc of `height` over `duration`, optionally moving
  `by`. `knock` eases out along `by` with optional arc height.
* `hit` shows the hurt flash for `duration` (default 5). `stagger` adds a
  recoil out to `by` and back during that flash. Use a separate move for a
  drawn reaction. No server contact packet is fabricated.
* `move` names a loaded Combat graph and `node`. Use the node that binds the
  desired clip. Fractional `offset` is relative to the node's first clip tick.
  The next move interrupts this one. The actor travels the node's step in
  the starting direction unless `planted` is true. Player figures use Combat's
  remote run, pose, trail and timed cue paths. A vanilla mob still uses its
  own renderer. Use explicit travel to block its part.
* `speed` is node ticks per scene tick (default 1). Optional `clock` pairs
  [elapsed scene ticks, node tick] give a piecewise pace from [0,offset].
  Repeat a node tick for a pause. After the last pair, speed resumes.
  `hold` instead of move holds the chosen offset for `duration` ticks.
  Example: `{"t":2.5,"op":"hold","move":"slop_combat:sword","node":"high","offset":6.5,"duration":8}`.

## Camera

Start `camera` at tick zero. Keys have `t`, `eye` [x,y,z], either `at` [x,y,z]
or `angles` [yaw,pitch], vertical `fov` and optional `roll`, all in degrees.
Angles interpolate as written so a full turn is possible. By default each
interval eases at both ends. Set `linear` on the departing key for constant
speed or `cut` on the arriving key to hold the previous shot until that key.
Optional `shake` rows displace the eye in world X and Y with a decaying
`amount` in blocks from `t` for `duration` ticks. Change `seed` to vary the phase.

## Figure drawings

Use the [joint rig format](../../../../../mods/combat/art/trial/figure/README.md)
for a drawing without a live actor. All tracks use absolute scene ticks,
including during warm-up. A clip's optional `props` maps joint names to
`arc`, `wand`, `scythe`, `mask`, `mail`, `jaws` or `spark`. Length runs along
prop Y. Turn a blade mount a quarter turn around X to follow blade Z.
For a frozen pose, add a `remnants` array to the clip. Each entry names
the `sample` tick and the `start`, `pale`, `fade` and `end` ticks of the tint.

* In a scene, each entry in `figures` has a `name`, a `clip`, optional
  `from` (default zero) and optional `props` overrides.
* Before a take, `figure stage <clip JSON>` queues a drawing for that take.
  Use `stagefigure <costume> <clip JSON>` for a textured upper body.
* `figure stage <array JSON>` replaces the timed cast. Each entry supplies
  `clip`, optional `props`, inclusive `from` and exclusive `until`.
* For blade guides, use `figure stage <object JSON>` with `clip`, a
  `props` map using uppercase prop names (excluding spark) and a `guides`
  array. Each guide supplies `joint`, `start`, `peak`, `end`, `length` and RGB `color`.
  Enable with `figure guides`. Clear timed and guided drawings with `figure off`.
