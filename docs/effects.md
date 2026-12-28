# Effects

An effect is a file. It is built from layers, hangs on something, lives for a while and can be told
how strong it is. The engine is in the core (since 0.68.0), so every mod and pack can use it.

Not to be confused with `api.effect.Effects`, the particle shapes the server draws, and with
`api.gear.effect`, what gear does. This engine is `api.fx` on the server and `client.fx` in the game
of a player.

**State.** Built: the file format, the two layers `ring` and `flame_sheet`, attachment to bones, to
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
| `ground` | *(later)* true: the point drops onto the ground below it |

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

A color is `"#rrggbb"`, or a curve whose results are colors.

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
| `slop_core:ring` | built | A ring or halo in a plane, with a gap that can open |
| `slop_core:flame_sheet` | built | Fire as a sheet: a fan around a point or a wall along a line. The flame is worked out anew all the time, never a film that repeats |
| `slop_core:ribbon` | *(later)* | The path a point or an edge has taken |
| `slop_core:beam` | *(later)* | From `at` to `far`: core, outer light, width as a number |
| `slop_core:disc` | *(later)* | A mark lying on the ground, following its height |
| `slop_core:burst`, `slop_core:stream` | *(later)* | Particles once, or as long as it lives |
| `slop_core:mesh` | *(later)* | A small model |
| `slop_core:flicker` | *(later)* | Light on what is around |

**`ring`** lies in the plane left/up of its attachment and is seen from both sides.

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
| `pieces` | Around the whole ring at level 0 | 48 |

**`flame_sheet`** makes its own picture: for every pixel it asks how much fire is there. Fire is
fed at the root, travels outward and is torn by a turbulence that itself drifts and changes, so
tongues grow, lean, split and let go of pieces. Where the fire ends there is a rim of one pixel.
The sheet is pixel art on purpose, like everything else in the game.

| Key | Meaning | Default |
|---|---|---|
| `shape` | `fan`: around the attachment, in the plane left/up, flames blow outward. `wall`: along left, flames blow up | `fan` |
| `from`, `to` | Fan: degrees from the top, clockwise seen from the front; numbers. Wall: blocks to the left and right | needed |
| `inner`, `outer` | Where the fire starts and how far the longest tongue reaches, in blocks; numbers | needed |
| `pixels` | `[along, outward]`, the size of the picture | `[96, 40]` |
| `grain` | `[along, outward]`: how many swirls fit; more is finer | `[9, 2.2]` |
| `speed` | Share of the sheet the fire travels outward in a tick, a number | 0.02 |
| `churn` | How fast the turbulence itself changes | 0.02 |
| `ragged` | 0 a smooth edge, 1 torn to pieces | 0.6 |
| `tongues` | 0 all the same length, 1 very different | 0.5 |
| `inside`, `inside_tip` | Color at the root and at the tips of the body | black |
| `inside_alpha` | How much the body covers, a number | 0.95 |
| `edge`, `edge_hot` | Color of the rim, and where the fire is youngest | orange, white-gold |
| `glow` | Light added around the rim, 0 for none; a number | 0.5 |
| `sheets` | So many behind each other, each with a fire of its own | 1 |
| `apart` | Blocks between the sheets | 0.25 |
| `lag` | Ticks the tips are behind the root when it moves: trailing | 0 |
| `rise` | Blocks the tips are bent upwards | 0 |
| `sweep` | Blocks the tips are bent backward, more for the sheets behind | 0 |
| `fold` | true: where blocks are in the way, the sheet is drawn in to fit | false |
| `face` | 0 to 1: how far it turns towards the eye | 0 |

A mod adds a kind with `FxLayers.register(id, reader)` in its client code. The reader gets the
layer's keys and says what is wrong with them; unknown keys are mistakes.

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
Fx.between(first, second, effect);            // on two targets (later: for beams)
```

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
`stop` act on everything the command began.

## 3. How it is drawn

The game's own render types for entities with pictures of our own: `entityTranslucentEmissive` for
what covers, `eyes` for what adds light. No shader of our own. Reasons: every resource pack, Sodium
and every shader pack already knows how to draw these; a core shader of our own is replaced or
ignored by a shader pack, and nothing the two first layers need asks for one. The fire's picture is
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
  at level 2; beyond 64 the farthest are left out (warnings never). At most 16 fire pictures are
  worked out in a tick; more take turns.
- **Settings**, the game's own: *Particles: Decreased* raises every level by one, *Minimal* draws
  all at level 2. *Hide Lightning Flashes* halves added light and lets nothing become brighter in
  less than 6 ticks.
- **Shader packs.** Iris draws the two render types as it does a mob's translucent parts and a
  spider's eyes, so the effects are there with any pack; how bright added light is, and whether it
  blooms, is the pack's choice. That is from Iris's public documents and not tried here. With a pack
  in use every effect is drawn one level plainer than otherwise, so that less depends on added
  light.
- **House rules.** Fire always moves. Light comes from where a blade really was. Only our own art.
