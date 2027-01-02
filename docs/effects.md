# Effects

An effect is a file. It is built from layers, hangs on something, lives for a while and can be told
how strong it is. The engine is in the core (since 0.81.0), so every mod and pack can use it.

Not to be confused with `api.effect.Effects`, the particle shapes the server draws, and with
`api.gear.effect`, what gear does. This engine is `api.fx` on the server and `client.fx` in the game
of a player.

**State.** Built: the file format, the layers `ring`, `disc`, `mark`, `flame_sheet`, `fire`, `burst` and `sparks`, attachment to bones, to
a holder and to a spot, the message, the command, budget and levels of detail. Written down here but
not built yet is marked *(later)*: the format has its place already, so files don't change when it
comes.

## 1. The file

`assets/<namespace>/slop_core/effect/<name>.json`, in a mod or a resource pack. Its id is
`<namespace>:<name>`. A pack that holds a file of the same path replaces the effect; a file of a new
name adds one, which a command, a data pack function or a mod can play. Files are read again with
the resource packs (F3+T).

```json
{
  "life": { "start": 20, "hold": -1, "end": 30 },
  "range": 96,
  "detail": [32, 64],
  "warning": false,
  "values": { "open": { "from": 0, "rise": 3, "fall": 24 } },
  "at": { "bone": "halo", "else": { "bone": "chest", "offset": [0, 1.3, -0.6] } },
  "layers": [
    { "kind": "slop_core:ring", "until": 2, "inner": 1.2, "outer": 1.5 }
  ]
}
```

| Key | Meaning | Default |
|---|---|---|
| `life` | Ticks to come (`start`), to stay (`hold`, -1 until it is ended) and to go (`end`) | 0, -1, 10 |
| `range` | Blocks from the eye beyond which it is not drawn. Doubled for a warning | 64 |
| `detail` | Two distances: beyond the first it is drawn at level 1, beyond the second at level 2 | `[32, 64]` |
| `warning` | It tells of danger: see [the rules](#4-the-rules) | false |
| `values` | Numbers the server sets by name. `from` is the value before anything is set; a new value is reached in `rise` ticks going up and `fall` ticks going down | none |
| `at` | Where the layers are, unless a layer has an `at` of its own | the first target |
| `layers` | Drawn in this order. `kind`, `until`, `at` and `far` are the same for every kind | |

### Where it hangs

An effect is played on one target or two: each is a mob (or any entity) or a place. An attachment
picks a point of one of them.

| Key | Meaning |
|---|---|
| `on` | `first` (default) or `second` target |
| `bone` | A bone of the holder's model, by name. Its pivot is the place, its turning is followed |
| `part` | Without a bone: `feet` (default), `middle` or `eyes` of the holder. A place has only itself |
| `offset` | `[left, up, forward]` in blocks, in the directions of the bone or holder |
| `turn` | `[pitch, yaw, roll]` in degrees, after the offset |
| `late` | Ticks by which its turning is followed late and softly. Its place is followed at once |
| `else` | Another attachment, used when the bone is not there (or not drawn) |
| `ground` | Drop the point onto the surface below it. A ring follows each step |
| `reach` | *(later)* Blocks: the point lies this far ahead of where the attachment looks, or at the first block in the way. For where a beam strikes |

A mob's model tells the engine where its bones are through `FxBones` (Slop Bosses does it for every
GeckoLib boss). If no bone and no `else` fits, the feet of the holder are used. A layer between two
points, such as a beam *(later)*, has `at` and `far`. Hands, held weapons and projectiles *(later)*
are parts: `"part": "main_hand"`.

### Numbers that change

Wherever this page says *number*, a file may give a plain number or a curve:

```json
{ "by": "open", "points": [[0, 40], [1, 210]], "ease": "smooth", "wander": [6, 50], "times": 1.0 }
```

`points` are pairs of input and result, sorted by input; outside them the first and last result
hold. `ease` is `linear` (default), `smooth` or `step`. `every` (ticks) lets the input run round
from 0 to 1 again and again. `wander: [amount, ticks]` adds a slow, never repeating drift of up to
that amount. `times` and `plus` are numbers too, so curves can be put together.

A color is `"#rrggbb"`, a registered name such as `"slop_magic:blood"`, or a curve whose results are colors.
Use `Curve.registerColor(id, rgb)` during mod initialization to share a palette with code.

| Input | Is |
|---|---|
| `age` | Ticks since it began |
| `start`, `end` | 0 to 1 while it comes, 0 to 1 while it goes |
| `life` | 0 to 1 to 0: how much of it is there. Every layer is multiplied by it and by `strength` |
| `left` | 1 to 0 over `hold`, for what counts down |
| `strength` | What the server set, 1 unless told |
| `time` | Ticks that never stop, for what moves |
| `distance` | Blocks from the eye |
| `day` | 0 in the dark to 1 in full light at its place |
| `health`, `speed`, `hurt` | Of the holder: share of health, blocks a tick, 1 just after a hit falling to 0 |
| a name from `values` | What the server set |

### Levels of detail

Level 0 is everything, 1 is less, 2 is the plain form. A layer is drawn while the level is at most
its `until` (default 2). The kinds also use fewer pieces at a higher level. The level of an effect
is the highest of: its distance (`detail`), the budget, and the player's settings.

### Layers

| Kind | State | Is |
|---|---|---|
| `slop_core:ring` | built | A halo with a gap that can open, or a wave travelling across the floor |
| `slop_core:flame_sheet` | built | Fire as a sheet: a fan around a point or a wall along a line. The flame is worked out anew all the time, never a film that repeats |
| `slop_core:fire` | built | Heat left in the world along a moving path, with optional sparks and smoke |
| `slop_core:ribbon` | *(later)* | The path a point or an edge has taken |
| `slop_core:beam` | *(later)* | From `at` to `far`: core, outer light, width as a number |
| `slop_core:rubble` | built | Temporary tilting pieces of the exposed floor |
| `slop_core:disc` | built | A filled circle clipped to the floor |
| `slop_core:mark` | built | A drawing of cracks or furrows in the material under them |
| `slop_core:burst` | built | One throw of fragments or puffs |
| `slop_core:sparks` | built | A shower of glowing sparks shed along a line, which stays where it was shed |
| `slop_core:stream` | *(later)* | Particles as long as it lives |
| `slop_core:mesh` | *(later)* | A small model |
| `slop_core:flicker` | *(later)* | Light on what is around |

**`burst`** throws pieces once. Try `/slop effect play slop_core:burst at ~ ~ ~` standing on
a solid floor. Step back or use third person. The [example](../core/src/main/resources/assets/slop_core/slop_core/effect/burst.json)
combines tumbling chips with expanding dust. For splinters try a small `aspect` and `depth`.
A new picture, a different throw or a mix of layers needs only a resource pack.

| Key | Meaning | Default |
|---|---|---|
| `texture` | `surface` takes a quarter-width patch of the hit block's particle sprite. Without a supplied solid block, sample just below the origin once. Air gives no chips. Otherwise use a picture such as `slop_core:effect/dust` | `surface` |
| `count` | Pieces, 1 to 48 | 12 |
| `direction` | Nonzero vector in the attachment's axes. Played yaw turns the throw. Use `[0,1,1]` for up and forward | `[0,1,0]` |
| `cone` | Degrees from the axis to the edge, 0 to 180. A hemisphere is 90 | 60 |
| `speed` | Maximum blocks per tick, 0 to 4. Pieces start at 55–100% of this times initial strength (capped at 4) | 0.3 |
| `gravity` | Downward acceleration in blocks per tick squared, −1 to 1 | 0.04 |
| `size` | Maximum width in blocks, a number clamped to 0–4. Each piece keeps its share of that width | 0.14 |
| `aspect`, `depth` | Height and thickness divided by width (0.05–8 and 0–4). Zero thickness faces the camera | 1, 0.6 for surface or 0 for pictures |
| `spin` | Degrees per tick, −360 to 360. Each piece turns at half to full speed | 18 |
| `lifetime` | Ticks from the effect's start, 1 to 200. Fades over the last four | 16 |
| `color`, `alpha` | Tint and opacity, both can follow curves. Pieces use the light at launch | white, 1 |

With `"at": {"ground": true}`, the burst samples the floor once at launch. A gap gives no
throw. An airborne piece follows its own path even if the holder moves. Later strength changes
affect opacity and curves but leave the launch velocity alone.

Give the effect a finite `life` too. The throw stays at its first visible origin. A late viewer
sees the path at the current age. There is no collision or change to blocks. Burst layers share
48 pieces per effect at level 0 and 24 at level 1 (half each count rounded up, in draw order).
Level 2 and distances over 32 blocks draw none, so a burst cannot carry a warning.

Use `"texture": "splash"` for water. The layer sends its launch velocities to Minecraft's
local splash particles once. Minecraft handles the sprite, colour and remaining motion.
A solid piece draws three faces (12 vertices), a flat one draws four vertices.
The example costs 344 / 180 / 0 vertices per frame at the three levels.

**`sparks`** (since Core 0.100.0) sheds glowing sparks along the attachment's left axis and
leaves them in the world: the holder may move on. Try `/slop effect play slop_core:sparks at ~ ~1 ~`.
The [example](../core/src/main/resources/assets/slop_core/slop_core/effect/sparks.json) is a
small shower for a blade that meets something hard. It is the first kind taken over from the
film stand, see the [plan](effects/promotion.md).

| Key | Meaning | Default |
|---|---|---|
| `length` | Blocks of the line they are shed along, 0 to 128. 0 is one point | 0 |
| `count` | Sparks, 1 to 4096 | 64 |
| `seed` | 0 to 65535. The same seed gives the same shower in every game | 71 |
| `emit` | Ticks over which they are shed, 0 to 400 | 2 |
| `lifetime` | Ticks a spark lasts, 1 to 400. Each lasts 60 to 115 % of it and fades over its last ten | 20 |
| `speed` | Blocks per tick at which they leave sideways, 0 to 4, each at 35 to 115 % | 0.38 |
| `drag` | Share of its speed a spark loses in a tick, 0.001 to 1 | 0.14 |
| `gravity` | Downward acceleration in blocks per tick squared, 0 to 1 | 0.009 |
| `size` | Multiplies the width of each spark, 0 to 8. A spark is 0.36 to 1.4 blocks wide times this | 1 |
| `color`, `ember` | Color while a spark is fresh, and over the last six ticks of its life | `#fff7ed`, `#ffbc80` |
| `alpha` | How much of all of it is there, a number | 1 |

Give the file a finite `life` that covers `emit` and `lifetime`. Sparks only add light, so they
can't carry a warning. They pass through blocks. The flight is worked out from the age alone:
a late viewer and a slow machine see the same shower. A layer draws every spark at level 0,
every second at level 1 and every fourth at level 2, four vertices each. The example costs at
most 192 / 96 / 0 vertices per frame, as its layer ends at level 1.

### Ground effects

Use `"at": {"ground": true}` on a file or layer to drop its point up to three blocks.
If the point has no support it draws nothing. Discs, marks and travelling rings always follow
the floor. A textured ring with `ground` follows it too, ignoring depth and tilt. Each piece
finds its own support up to one block above or three below the origin, even across a hole.
It stops at exposed edges, leaves vertical faces bare and sits 0.006 blocks above the top.
The sampler uses collision boxes, the visible thickness of snow and the local fluid height
for water. Marks skip water. A stationary layer remembers columns on first use, so it will
not track a floor rebuilt during the effect.

```json
{
  "life": {"hold": 160, "end": 0},
  "at": {"ground": true},
  "layers": [
    {"kind": "slop_core:disc", "radius": 1, "color": "#3b2121",
     "fill": {"by": "age", "points": [[0, 0.5], [8, 0]]}},
    {"kind": "slop_core:mark", "arms": 7, "scatter": 0.55, "size": 0.12,
     "length": {"by": "strength", "points": [[1, 0.5], [2, 0.85], [3, 1.6]]},
     "duration": {"by": "strength", "points": [[1, 60], [2, 120], [3, 160]]},
     "fade": 24, "strokes": [{"points": [
       {}, {"left": 0.1, "forward": 0.4}, {"forward": 1, "width": 0}
     ]}]},
    {"kind": "slop_core:ring", "radius": 3, "speed": 0.25,
     "width": 0.35, "fade": 4, "color": "#ffce93"}
  ]
}
```

Each layer works alone. Give the file a finite life long enough for the longest layer.
The surface is a picture only. No changes to blocks, collision or saves.

* **Disc** takes a `radius` and a `fill` opacity (default 1), both numbers.
  A constant `rim` from 0 to 1 multiplies opacity at the edge (default 1).
* **Travelling ring** uses `radius` in place of the textured ring's `texture`, `inner` and
  `outer`. The leading edge runs from zero to that radius at `speed` blocks a tick
  (0.001 to 8, default 0.25). The band trails it by `width` blocks (a number, default 0.3)
  and fades over the last `fade` ticks (default 4). `alpha` defaults to 1.
  Set `ragged` from 0 to 1 to break the leading edge into uneven runs of light.
  Both round layers accept a `color` (white by default), cap radius at 8 blocks and use
  `pieces` (12 to 96, defaults 48 disc, 64 wave) sectors, halved at each lower detail
  down to eight.
* **Mark** repeats the drawing in `strokes` around the impact `arms` times (1 to 16,
  default 1). `direction` adds degrees to the played yaw. `scatter` from 0 to 1
  varies arm length and spacing deterministically. Both default to zero.
  Each stroke joins two or more `points`. Each point gives `left` and `forward` from
  −1 to 1 (default 0) in multiples of `length` and `width` from 0 to 2 (default 1)
  in multiples of `size`. Both `length` and `size` take numbers in blocks (defaults 1
  and 0.12, capped at 8 and 1). Give a branch its own stroke starting on the main
  stroke. A stroke's `until` works like a layer's. At most 96 segments across all arms.
  Each segment has a split and four sloping faces through detail level
  `bank_until` (0 to 2, default 0), limited by the stroke’s own `until`.
  A positive value keeps the banks of consecutive short cuts visible under load
  and uses the top face sprite and tint where available. `lift` sets the highest ridge in blocks (0 to 0.25, default 0.08).
  `duration` is a number in ticks (default 120) including `fade` (default 24).
  Keep size, length and position steady to reuse the clipped drawing every frame.
  The client uses each block's particle sprite with local lighting.
  Animate `glow` from 1 to 0 to cool the split from `glow_color` back to its dark fill.
* **Rubble** samples exposed block tops between `hollow` and `radius` blocks.
  The inner edge tilts up by `tilt` (0 to 1). Set `lift` in blocks (up to 0.75),
  `duration` in ticks (2 to 40) and `delay` in ticks per block (0 to 4). To match a
  wave moving half a block per tick, use a delay of 2. A positive `throw_side` (up to 1)
  limits the pieces to banks along the played direction and pushes them apart as they rise.
  A layer requests up to 32 `pieces`, halved at each lower detail. The client reserves
  up to 96 across all impacts, newest first, or 48 and 24 with fewer particles.

The [weapon cues](../mods/combat/src/main/resources/assets/sketch/slop_combat/head_cues/)
map a weapon binding or an overriding clip to effect files. Hammer slams send out a torn wave with cooling cracks.
In `slop_combat_client.json`,
set `other_effects` to false to hide other players' hammer effects or `sparks` to 0 to
disable hammer and scythe contact effects and trails.

For directional hammer clips, `air` displaces air to either side of the moving
drum and skips floor contact. A `furrow` without `wake` follows the low pass
until the head lifts. A `stake` draws a narrow two-arm split. The `quake`
and `heave` cues share the slam file. Quake travels four blocks, while wheel
and vault lift the pieces 30 percent higher. Their floor check allows a tenth
of a block for the wheel rim. The default clearance is 0.055 blocks.

The [scythe file](../mods/combat/src/main/resources/assets/sketch/slop_combat/head_cues/scythe.json)
uses `blade_texture` for the metal tint. Its `cut` follows the nearest qualifying point
from tip to heel, within 0.15 blocks of the surface measured from the blade capsule.
The line lasts 80 ticks including the fade. The `grass`, `chip` and `drag` cues depend
on the surface. A `pull_<blow id>` entry replaces the hit slash with returning threads.
The client samples the real blade path every eighth of a tick. The crescent stops
at four ticks or 200 degrees of accumulated turn, whichever comes first.

See the [test files](../testbed/src/main/resources/assets/slop_testbed/slop_core/effect/)
and [ground shots](../testbed/film/ground.shots) for a branching star, a scored line,
a shaded disc and a double wave. A single furrow has one arm.

### Textured rings

**`ring`** lies in the plane left/up of its attachment by default and is seen from both sides.

Since Core 0.83.0, a ring with positive `depth` and zero `inner` draws the visible surface of a
flattened ball. For example, a radius of 2 and depth of 0.3 give a width of 4
blocks and thickness of 1.2 along the forward axis. The texture runs from the
nearest pole to the apparent edge. A ring with a positive `inner` or a fire fan
with the same `depth` wraps around that edge. Match its `inner` to the body's
`outer` and use the same attachment. Leave `face` at zero for a fixed tilt.

| Key | Meaning | Default |
|---|---|---|
| `texture` | Own picture: around the ring from left to right, from the inner edge at the top to the outer at the bottom | needed |
| `inner`, `outer` | Radius of both edges, numbers | needed |
| `blend` | `cover` paints over what is behind, `light` adds light | `light` |
| `color`, `alpha` | A color and a number | white, 1 |
| `repeat` | How often the picture goes round | 1 |
| `spin` | Degrees a tick the picture turns round, a number | 0 |
| `gap` | `{ "at": degrees from the top, clockwise seen from the front, "width": number of degrees, "soft": degrees over which the ends fade }` | none |
| `wobble` | `[blocks, ticks]`: the outer edge breathes, each part by itself | none |
| `face` | 0 to 1: how far it turns towards the eye | 0 |
| `depth` | Thickness divided by width, 0 (flat) to 1 (sphere). Rings and fans only | 0 |
| `lag` | Ticks the ring's turning is behind what holds it; its middle stays where it hangs | 0 |
| `sway` | 0 to 1: how far it swings on past where the holder stopped turning | 0 |
| `pieces` | Around the whole ring at level 0 | 48 |

**`flame_sheet`** makes its own picture: for every pixel it asks how much fire is there. Fire is
fed at the root, travels outward and is torn by a turbulence that itself drifts and changes, so
tongues grow, lean, split and let go of pieces. Where the fire ends there is a rim of one pixel.
The sheet is pixel art on purpose, like everything else in the game.

For plumes, each row follows a point on the trail of the attachment. The width runs across the
path as seen from the eye, so a tongue still has breadth seen from the side. Its belly bends out
and its tip turns back as the curl tightens. The fire leaves space above and beside it for puffs
and sparks. A spark starts inside the tip and shrinks as it climbs past it. Morwenna uses five
plumes on each side. Her files name `flame_left`, `flame_right` and `halo`, each with an offset
from the chest as a fallback.

| Key | Meaning | Default |
|---|---|---|
| `shape` | `fan`: around the attachment, in the plane left/up, flames blow outward. `wall`: along left, flames blow up. `plumes`: single flames that fan out from the attachment, each a strip that bends, trails and sways by itself | `fan` |
| `from`, `to` | Fan and plumes: degrees from the top, clockwise seen from the front; numbers. Wall: blocks to the left and right | needed |
| `plumes`, `broad` | Plumes: how many (1 to 16), and how broad the strip of each is in blocks. The tongue fills up to four fifths of it | 7, 1 |
| `lengths`, `curls` | Plumes: a list with a number for each. How long it is as a share of the longest (0.05 to 1), and what its `curl` is multiplied by (-4 to 4); its `bow` turns with it | the engine varies them |
| `bow` | Plumes: blocks by which the belly bows aside, clockwise seen from the front. With `curl` the other way a tongue is an S | 0 |
| `inner`, `outer` | Where the fire starts and how far the longest tongue reaches, in blocks; numbers | needed |
| `pixels` | `[along, outward]`, the size of the picture; of each plume | `[96, 40]`, plumes `[32, 72]` |
| `grain` | `[along, outward]`: how many tongues stand side by side, and how many swirls fit between root and tip. Plumes use only the second | `[9, 2.2]` |
| `speed` | Share of the sheet the fire travels outward in a tick, a number | 0.02 |
| `churn` | How fast the turbulence itself changes | 0.02 |
| `ragged` | 0 a smooth edge, 1 torn to pieces | 0.6 |
| `tongues` | 0 all the same length, 1 very different | 0.5 |
| `curl` | How far the tips bend along the sheet, clockwise seen from the front: in widths of a tongue, for plumes in blocks, most of it near the tip | 0 |
| `seams` | 0 to 1: how much a dull line of embers shows where one tongue lies over the next | 0 |
| `inside`, `inside_tip` | Color at the root and at the tips of the body. Plumes: of the body, and of the slow folds in it | black |
| `inside_alpha` | How much the body covers, a number | 0.95 |
| `edge`, `edge_hot` | Color of the rim, and where the fire is youngest. Plumes: the rim is heat, broad at the root and the leading side, thin or gone behind and at the tip, with `edge` as a soft red around it; it never shows where one plume lies over another | orange, white-gold |
| `glow` | Light added around the rim, 0 for none; a number | 0.5 |
| `alpha` | How much of all of it is there, a number | 1 |
| `sheets` | Fan and wall: so many behind each other, each with a fire of its own | 1 |
| `apart` | Blocks between the sheets; plumes stand at three depths this far apart | 0.25 |
| `lag` | Ticks the tips are behind the root when it moves or turns. The root stays where it hangs, every part further out follows later, the tips last | 0 |
| `sway` | 0 to 1: how far the late parts swing on past where the holder stopped, before they settle back into the shape. 0 follows without swinging | 0 |
| `rise` | Blocks the tips are bent upwards | 0 |
| `sweep` | Blocks the tips are bent backward, more for the sheets behind | 0 |
| `fold` | true: where blocks are in the way, the sheet is drawn in to fit | false |
| `face` | 0 to 1: how far it turns towards the eye | 0 |
| `depth` | Thickness divided by width, 0 (flat) to 1 (sphere). Rings and fans only | 0 |
| `round` | *(later)* Wall: blocks of the circle it is bent around, a number. For a ring of fire | straight |
| `pieces` | Fan and wall: along the sheet at level 0 | 24 |

A mod adds a kind in two steps while the game starts: `FxKinds.register(id, reader)` reads the
layer's keys into a plan and says what is wrong with them (unknown keys are mistakes), and in its
client code `FxLayers.register(Plan.class, begin)` gives what draws that plan.

### Fire that follows a holder

Plumes behave like a tail. The root follows the holder and the rest bends along its recent path.
When the holder stops, the whole plume settles back into its shape. Even the sparks move on that
path. Use this for a tail that should stay attached.

### Fire left in the world

Since 0.90.0, use `slop_core:fire` to leave heat behind. Try this in
`assets/example/slop_core/effect/torch.json` with `/slop effect play example:torch on @s`.
Run, turn on the spot and stop. In third person you can watch the old fire break up behind you
while the new fire rises. Use `/slop effect end` to stop feeding it and let it die away.

```json
{
  "life": { "end": 24 },
  "at": { "offset": [0.6, 1, 0.35] },
  "layers": [
    { "kind": "slop_core:fire", "radius": 0.4, "pixel": 0.05,
      "hot": "#fffef2", "gold": "#ffce55", "flame": "#ff540b", "coal": "#781411" }
  ]
}
```

One layer releases heat at `at`. Add `"far": { "on": "second", "part": "middle" }` to feed
the whole line between two targets, or give `far` another bone on the same holder. For several
separate bones use a layer per bone. The denser the path, the more heat overlaps. Samples
between tick positions fill in fast motion. A jump of more than six blocks leaves the old heat
to cool without lighting the space between. A soft end stops new births and fades the whole
layer over the file's `end` ticks. A hard stop clears it at once.

| Key | Meaning | Default |
|---|---|---|
| `pixel` | Side of a square pixel in blocks (0.01 to 1), shared by fire, embers and smoke | 0.05 |
| `radius` | Size in blocks before the heat spreads (0.05 to 4) | 0.4 |
| `burn` | Typical ticks of heat (2 to 40). Sparks and smoke last about twice as long | 12 |
| `carry` | Share of the source velocity kept at birth | 0.08 |
| `drag` | Share of velocity retained each tick | 0.78 |
| `rise` | Upward speed in blocks a tick, greatest for fresh heat from a still source | 0.16 |
| `swirl` | How hard the shared eddies push, 0 to 1 | 0.045 |
| `sparks`, `smoke` | Whether to shed embers, and how dense the cloud can get (0 to 1) | true, 0.14 |
| `hot`, `gold`, `flame`, `coal` | Colors from hottest to coldest | as above |
| `cover`, `glow`, `alpha` | Numbers for how much it paints over the world, how much light it adds and how much of both shows | 1, 0.65, 1 |

For eclipse fire try `#030105`, `#18050e`, `#ff530d`, `#a51220` in that order. For pale
essence try `#f8ffff`, `#b7fff9`, `#74c9ee`, `#565198`. See the
[three comparisons](../testbed/src/main/resources/assets/slop_testbed/slop_core/effect/)
and [film script](../testbed/film/fire.shots).

The client advances parcels once a tick even when they are out of sight. It projects visible
heat into one grid for each layer, adds it up before applying the colors and draws it in
8 by 8 pixel tiles. Corners take their depth from nearby parcels and are shared by neighboring
tiles. This approximates depth where one stretch of a trail crosses another. At levels 0, 1
and 2 the limits per layer are 192, 96 and 48 parcels including sparks and smoke, in pictures
of 96, 48 and 24 pixels on a side. Only the tiles along the trail take up space in that
picture. A long trail can fill it. Fresh heat gets space first, then sparks, then the fading
cloud. The pixel size stays fixed even at lower detail. Set a larger `pixel` to fit more of a
long trail. Smoke spreads along each tick’s path and breaks into wisps as it fades.
There is no collision with blocks. All levels sample the fields at the current frame fraction.
The shared limit of four picture uploads per frame still applies. A busy scene can reuse
an earlier picture.

### Checking motion at 60 frames per second

Count changes to the drawing separately from simulation steps. A tick lasts three frames here.

| Part | Updates per second at 60 fps | What controls the rate |
|---|---|---|
| Core effect clock | 20 steps, 60 samples | Playing adds the partial tick at draw time. |
| Marks | 60 samples | The surface mesh stays cached while its shape and placement stay fixed. Fade and lift can change each frame. |
| Floor light and rings | 60 samples per live effect | The staff lays down beam lights 10 times a second. Each spot has its own age curve. A constant radius used to leave the ring stationary. |
| Bursts, sparks and trails | 20 simulation steps, 60 samples | Emission and history advance by tick. Draws evaluate positions and angles between steps. Vanilla particles interpolate positions too. |
| Fire | 20 field steps, up to 60 projections | Detail levels previously limited samples to 60, 20 and 10 with fixed phases. All now use the frame fraction, subject to the upload limit. |
| Magic pictures | Beam 20 messages/s, prison and field 2.5/s, 60 draws/s | Successive updates used to restart the local clock on the first frame. Matching ages now retain the time origin. Beam endpoints interpolate over one tick. |
| Lightning | 60 samples | Staff paths used to jump 20 or 40 times a second. Motion.lightning blends successive paths at 4.8 changes per second while points keep moving. |

For procedural layers, pass age including the fraction to `Motion`. Use `ease` for a soft
start and stop, `spring` for overshoot and `fragment` for a piece under drag and gravity.
Draw a moving trail by sampling the path again at an earlier age. Keep the seed fixed for
the life of a stroke.

### Following late

`lag` and `sway` are one thing for every layer that has them. The layer remembers where it hung at
the end of each of its last ticks; a part asks where that was some ticks ago, between ticks by the
share of the tick that has passed, so it is the same at every frame rate. With `sway` it goes on
past that place by a share of the way it came just before: after a turn, a lunge or a twitch the
part swings over and settles. After a teleport (more than 6 blocks in a tick) and after a time out
of view nothing trails: it begins anew. A new layer gets it with `Frame.trail()` in `client.fx`:
`trail.tick(d.at, tick)` once a tick and `trail.late(d.at, d.partialTick, ticks, sway)` for each
part, with more ticks the further out the part is.

### Mistakes

A file with a mistake is left out whole. The log names the file, the place in it and what was
expected, such as `slop_bosses:morwenna_halo: layers[1].inner: a number or a curve, not "wide"`.
Playing an effect that is not there does nothing and is logged once. Nothing in a file can stop the
game: a kind that fails while drawing is switched off for that effect and named in the log.

## 2. For mods

On the server, in `io.github.virtuouz.slop.core.api.fx`:

```java
Fx.Handle halo = Fx.attach(boss, ResourceLocation.parse("slop_bosses:morwenna_halo"));
halo.set("open", 1);       // a value the file knows
halo.strength(0.5F);       // of the whole effect
halo.end();                // softly: the file's `end`
halo.stop();               // at once

Fx.play(level, effect, place, yaw, 200);      // at a spot, remembered 200 ticks for who comes late
Fx.play(level, effect, place, yaw, 160, 3F, state); // initial strength and contact BlockState
Fx.once(holder, effect, 40);                  // on a holder; the server forgets it after 40 ticks
Fx.between(first, second, effect);            // on two targets (later: for beams)
```

For a ground hit, pass the horizontal direction as mob yaw, strength 1 to 3 and the
surface block state. All arrive together, including for late viewers. Layers can read
`FxDraw.surface` and the usual `strength` input. The mark uses the supplied material at
the contact and samples neighbouring blocks independently.

Each call is an effect of its own, also with a file that plays on the holder already.

- **Message.** `slop_core:fx`, server to client only: begin (number, effect, targets, age, strength,
  values), change (strength, values), end (softly or at once). Only players whose game has the core
  get it. There is no message from the client.
- **The holder dies:** the effect ends softly where it last was. **It unloads or is removed:** it
  ends at once. The server forgets the effect in both cases: a mob that comes back attaches its
  effects again (Slop Bosses does so in its tick). Effects are not saved.
- **A player who comes late** or comes near gets the effects of every mob they start to see, and of
  every remembered spot within 128 blocks, with their age: a halo that has stood for a minute
  stands at once, an effect whose life is over is not shown.
- An effect that names a bone but arrives before its holder waits up to 2 seconds for it.

On the client a model's renderer gives its bones: `FxBones.put(entity, name, matrix)` while it
draws, for the names `FxBones.wanted(entity)` asks for.

**Command**, for operators: `/slop effect play <id> [on <entity>] [at <x y z>] [strength]`,
`/slop effect set <value> <number>`, `/slop effect end`, `/slop effect stop`. `set`, `end` and
`stop` act on effects begun with `play`.

### Measuring fire on your machine

In Core 0.86.0 an operator can run `/slop effect stress`. Stand still in safety with an open
view at least 50 blocks deep. Keep the window in focus. The test switches off VSync and the
frame limit on the window only. It never writes to the options. Use `/slop effect stress stop`
to quit early. Finishing, stopping, pausing, leaving the world, disconnecting, reloading packs
or a test error clears the test and reapplies both options. No mob is spawned and no result is
sent to the server.

Allow about six minutes. For each of All, Decreased and Minimal, only the effects
engine uses that Particles setting. Each scene warms up for two seconds and measures for eight.
The empty scene keeps the ordinary world and any existing effects. Then come 1 and 8 plumes,
3 groups of 8, 6 and 12 groups of 10, a moving holder with 10 and 32 distant holders with 5 each.
Since Core 0.90.0, three more scenes measure free fire on moving holders. Free fire has one
source, Fire boss has eight and Fire cap has 64, the limit for ordinary effects in view.
Together plays all the plume and free fire groups at once, so the nearest 64 effects get drawn.
Holders start in front of the camera.
Normal budgets and shader detail rules apply. Add a group to `StressScenes.LOADS` to include it
on its own and in the combined scene.

Chat shows FPS in that order, colored by verdict. In the game folder, `effects-<time>.csv` gives
the raw figures and their changes from the empty scene at the same setting. Negative FPS change
means slower. Frame times include display waits. The 95th and 99th percentiles are the times
within which 95 and 99 percent of frames finished. CPU is client thread CPU time in effect ticks
and drawing per frame, including painting. Uploads count fire texture uploads during the
measured interval. The header gives the renderer, window pixels, effective render distance in chunks,
shader pack if available, window limits and screen refresh rate.

A driver can still hold frames at the screen’s refresh rate. Chat and the file flag a possible cap
if at least 80% of frame times in any sample are within 5% of one refresh interval. This allows
for jitter and occasional stalls. Check the `near_refresh` column for affected scenes. If the
screen reports no rate, this check is unavailable.

An increase in mean or 95th percentile of at least 1.7 ms is noticeable, 5.5 ms is too much.
Below that the label is “no difference”. These are guides of about a tenth and a third of a
60 FPS frame. Check the 99th percentile for rare stalls and repeat if the world was busy.
A driver cap can hide a cost. These labels change no engine limits.

## 3. How it is drawn

The game's own render types for entities with pictures of our own: `entityTranslucentEmissive` for
what covers, `eyes` for what adds light. No shader of our own. Reasons: every resource pack, Sodium
and every shader pack already knows how to draw these; a core shader of our own is replaced or
ignored by a shader pack. The flame sheet's picture is
worked out on the processor, 20 times a second, into a small texture; the same would cost nothing on
a graphics card as a shader, but would not be seen with a shader pack. If a later layer needs what
only a shader gives (bending what is behind it, for one), it gets a plain form for level 2 first.

## 4. The rules

- **Client only.** An effect never hurts, pushes or decides anything. The server says which, where
  and how strong; what hits is the server's own shapes.
- **Warnings are seen on every setting.** An effect with `"warning": true` is never left out by the
  budget or a setting, is drawn to twice its range, and must have a layer with `until` 2 that
  `cover`s: added light alone vanishes against a bright sky. A file that breaks this is a mistake. A
  player without the core sees no effect at all: a mod that such players can join warns with
  `Effects.warn` as before.
- **Budget.** The nearest 8 effects may be at level 0, the nearest 24 at level 1 or better, the rest
  at level 2; beyond 64 the farthest are left out (warnings never). At most 4 fire pictures are
  worked out for one picture of the game; more take turns, and far ones are worked out less often.
- **Ground marks** share this budget. At most 48 ordinary mark layers draw on All, 24 on
  Decreased and 12 on Minimal. A shader pack lowers this one more step, down to 12.
  At capacity the oldest starts a six-tick fade. Overflow drops the oldest immediately.
  Warnings bypass this limit and are submitted after ordinary effects. Clipping can split a
  sector or a stroke into several quads. A fixed disc or mark keeps the clipped geometry.
  An expanding ring clips each frame against cached columns. For textured ground rings
  keep the footprint within 16 blocks of the centre on each axis.
- **Settings**, the game's own: *Particles: Decreased* raises every level by one, *Minimal* draws
  all at level 2. *Hide Lightning Flashes* halves added light and lets nothing become brighter in
  less than 6 ticks.
- **Shader packs.** Iris draws the two render types as it does a mob's translucent parts and a
  spider's eyes, so the effects are there with any pack; how bright added light is, and whether it
  blooms, is the pack's choice. That is from Iris's public documents and not tried here. With a pack
  in use every effect is drawn one level plainer than otherwise, so that less depends on added
  light.
- **House rules.** Fire always moves. Light comes from where a blade really was. Only our own art.

## 5. What exists today, and what moving it over would take

Surveyed 2026-12-28. Nothing of this has been touched. "Needs" lists what the engine lacks today.

| Code | What it is | Needs from the engine | Hard part |
|---|---|---|---|
| bosses `beam/` (Celophane) | Warning on the ground, gathering light, line, column, fire; sky beams; own shaders set by hand, drawn after the world without fog | `beam` layer between two moving points; `disc` on the ground; a warning; width as a number | Ground cut to the blocks it lies on (`GroundPiece`); seen without fog from very far; beams out of the sky have no near end |
| bosses `morwenna/RingsPainter` | Rings of fire running outward over the land, black fill as time runs out, three walls of black flame | `ring` and `flame_sheet` (wall bent round) that follow the ground; `left` | The server's timing of every ring (`FireRings.Course`) must reach the file as values; ground heights per piece, with holes |
| bosses `bula/RingPainter` | Light running inward, a low wall of flame to jump | The same as above, one ring | Height of the wall is a rule of the fight: the picture must show exactly it |
| bosses `hole/` | A black hole: light followed round it for a grid of coarse pixels | Nothing fits: a painter of its own. Could become a kind of layer as it is | All of it. Stay |
| bosses `move/MoveLight`, `ScytheLight` | Light from where Aveline's blade really was; furrows, stones and cracks in the floor | `ribbon` from a path sampled finer than ticks; marks on the floor in the floor's own texture | The path comes from the move files, twelve moments a tick; strands that each end by themselves. It is the bar: move last, if ever |
| bosses `render/BoltRenderer` | Ring, closing ring, a jagged bolt with burst and splinters | `disc`, a `bolt` layer, `burst` | Small. The bolt's shape must stay the same for its whole life |
| bosses `render/PillarRenderer` | Eclipse on the ground, then a pillar of black fire that faces the eye | `disc`, `flame_sheet` as a wall with `face` 1 or as plumes, `left` | Little: this is the nearest to what exists now |
| bosses `attack/AttackEffectRenderer` | Gives each attack effect its painter by name | Could play a file by the attack's name | Painters read the attack's own shape; each needs its values named |
| bosses `sky/` | A break in the sky: pane, cracks, what falls out | Nothing fits: it draws into the sky before the world | Stay |
| combat `pose/Trail`, `TrailFiles` | A weapon's trail from where its edge was, styles from files | `ribbon`, hung on a hand or weapon | First person, and paths asked between pictures. It has files already: gain is small |
| graves `FlameRenderer` | A flame of two flat pictures and soot on the ground | `flame_sheet` wall or one plume, `disc` | Soot cut to the ground; frames chosen by the grave's time left |
| weapons `SpellLight`, `SpellVisuals` | Light of drawn runes; fire and light of a released spell | `ribbon`, `burst`, `flame_sheet` | Runes must stay sharp: no trail |
| magic `SpellPainters` | Fifteen painters by name: bites, candles, a beam, ribs, hands, bolts | Most: `mesh`, `burst`, `beam`, `disc` | Many small ones; each alone is easy, together a week |
| core `look/GlowingQuad` | Part of an item's model that is bright at night | Nothing: it is a model, not an effect | Stay |
| core `sky/` | Backgrounds of scenes, clouds fading | Nothing: the sky | Stay |

## 6. How the next ones would be written

Not built. They show that the format carries them: only kinds of layers and the keys marked
*(later)* are added, no file of today changes.

**Celophane's beam.** One file, played with `Fx.between(celophane, target)` or, where it strikes
whatever is in the way, with `far` found by `reach`. The server sets `width` and `fire`; the
warning is the same file before `fire` rises, so it can never be left out or come late.

```json
{
  "warning": true, "range": 160,
  "life": { "start": 0, "end": 12 },
  "values": { "width": { "from": 0.2, "rise": 4 }, "fire": { "from": 0, "rise": 3 } },
  "layers": [
    { "kind": "slop_core:disc", "until": 2, "at": { "bone": "eye", "reach": 96, "ground": true },
      "radius": { "by": "width", "points": [[0, 0.6], [3, 3.4]] }, "fill": { "by": "fire", "points": [[0, 0.5], [1, 1]] } },
    { "kind": "slop_core:beam", "until": 2, "at": { "bone": "eye" }, "far": { "bone": "eye", "reach": 96 },
      "width": { "by": "width", "times": { "by": "fire" } }, "core": "#fff6e0", "texture": "…/beam_core" },
    { "kind": "slop_core:beam", "until": 1, "at": { "bone": "eye" }, "far": { "bone": "eye", "reach": 96 },
      "width": { "by": "width", "times": 2.6 }, "scroll": 0.8, "twist": 0.3, "light": true, "texture": "…/beam_outer" },
    { "kind": "slop_core:flame_sheet", "until": 1, "shape": "plumes", "plumes": 9, "from": -80, "to": 80,
      "at": { "bone": "eye", "reach": 96 }, "outer": { "by": "fire", "points": [[0, 0], [1, 3]] } },
    { "kind": "slop_core:burst", "until": 0, "at": { "bone": "eye", "reach": 96 }, "every": 2 }
  ]
}
```

The thin line of the first layer at `fire` 0 with the disc is the warning; a core, a moving outer
light, the place where it strikes and a growing width are each a layer or a number.

**Morwenna's rings over the land.** Played at a spot; the server sets `radius` as its fight says.

```json
{
  "warning": true,
  "values": { "radius": { "from": 0 } },
  "layers": [
    { "kind": "slop_core:ring", "until": 2, "at": { "ground": true, "turn": [90, 0, 0] },
      "inner": { "by": "radius", "plus": -0.6 }, "outer": { "by": "radius" }, "texture": "…/fire_ring" },
    { "kind": "slop_core:flame_sheet", "until": 1, "shape": "wall", "round": { "by": "radius" },
      "at": { "ground": true }, "from": 0, "to": 360, "outer": 1.4 }
  ]
}
```

**Her pillars of black flame.** Played at a spot; they rise with `start` and fall with `end`.

```json
{
  "warning": true,
  "life": { "start": 24, "hold": 30, "end": 16 },
  "layers": [
    { "kind": "slop_core:disc", "until": 2, "at": { "ground": true }, "radius": 1.6,
      "fill": { "by": "age", "points": [[0, 0], [24, 1]] } },
    { "kind": "slop_core:flame_sheet", "until": 2, "shape": "plumes", "plumes": 5, "from": -14, "to": 14,
      "at": { "ground": true }, "face": 1, "broad": 2.2,
      "outer": { "by": "age", "points": [[20, 0], [28, 7]], "ease": "smooth", "times": { "by": "end", "points": [[0, 1], [1, 0.2]] } } }
  ]
}
```

**States of weapon abilities** (Slop Combat's `States.show(Look)`). `begin` is `Fx.attach(holder,
effect)` and keeps the handle, `tell` sets the values `count` and `ticks` on it, `end` is
`Handle.end()`, `once` is `Fx.once(holder, effect, ticks)`. A file reads the values as any other:
`{ "by": "count", "points": [[1, 0.4], [5, 1]] }`. Two states that name the same effect on one
holder are two effects.
