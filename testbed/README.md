# Film props in the testbed

Put a marker on a command stack. Use the carrier already chosen for the
move. For instance, in a fresh development world with cheats on, run

```
/item replace entity @s weapon.mainhand with iron_sword[custom_data={film_prop:"gold",costume:"hunter",stowed:1b}]
/item replace entity @s weapon.offhand with iron_sword[custom_data={film_prop:"sea",stowed:1b}]
```

Switch to third person. Repeat without `stowed:1b` to draw each sword.
Use `minecraft:custom_data` alongside the carrier's other components.
This swaps the held drawing on a particular actor. The carrier still
decides moves, contacts, traces and the inventory picture. A shot must
time its own draw and animate the reach. Replace both stacks with air
to clear. Nothing is registered, crafted or dropped as a new item.

The main hand selects the costume. Use `knight` with `scythe` for the
horned armour and floating jaws, `hunter` with `great`, `gold` + `sea`
or `reed` for the quiver, or `runner` with two `arc` blades for the cape
and trailing light. The hunter carries a decorative pair with great or
reed. Use `film_prop:"empty"` for a costume without a visible main weapon.
Omit costume to keep the existing skin. Enable cape visibility for runner.

## Film tools

Use a disposable flat world. From the root run
`python3 "$HELPER" film testbed/film/ribbons.shots`, substituting a script
below. Stage scripts live in `testbed/src/main/resources/stage/`.
For a film host without Git, prepend `0 revision <commit>;` to a copy of
the script under `build/`. The [film guide](film/README.md) covers individual
commands. Keep comparisons private. Some effects flash rapidly.

| Tool | Script or command |
| --- | --- |
| [Stage and camera](src/main/resources/stage/README.md) | `exchange.shots` (stage) |
| [Pickup audit](#check-a-stage-pickup) | `seek.shots` (stage), then `python3 testbed/film/seek.py` |
| Two clients and delayed links | `duel.shots` |
| Empty sets | `sets.shots` |
| Costumes and stand-in props | `fracture.shots` (clean take) |
| [Joint rig](../mods/combat/art/trial/figure/README.md) | `python3 -B mods/combat/art/trial/figure/stills.py > build/rig.shots`, then film that script |
| Weapon trails and free slashes | `ribbons.shots` |
| Frozen poses | `echo.shots` |
| Beams, rings and flashes | `blast.shots` |
| Screen cues | `screen.shots` |
| Flight and returning prop | `flight.shots` |
| [Shared mob cast](#shared-weapons-cast) | `cast.shots` |
| [Foot planting](#plant-a-staged-figures-feet) | `./gradlew :testbed:plantReport --args="build/film/figure.shots 0 32 80"` |
| Directed mobs | `fighters.shots` |
| Victim reactions | `react.shots` |
| Costume cloth | `cloth.shots` |
| Draw and sheathe | `carry.shots` |
| Loadouts and mounts | `fittings.shots` |
| Contact and expiry | `contact.shots` |
| Aimed barrage | `barrage.shots` |
| Moving paving | `paving.shots` |
| World distortion | `fracture.shots` |
| Slash volumes and floor light | Replace the last stage command in a copy of `exchange.shots` with `65 stage lights;` |
| [Edit](#editing-stage-takes) | `python3 testbed/film/edit_cues.py build/edit` |
| [Compare](../mods/combat/art/compare.md) | `python3 -B mods/combat/art/compare.py "$reference" 0 1 "$take" pass-01` |
| [Match poses](../mods/combat/art/roto.md) | `python3 -B mods/combat/art/roto.py mods/combat/art/trial/sword/slice.py "$MOVIE" build/shot.json s1_still` |
| [Directional evades](../mods/combat/README.md) | Enable `slop_testbed:rolls`, hold a diamond sword and press Back + Roll |
| [Independent tracks](../mods/combat/art/trial/tracks/README.md) | `python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/tracks/tracks.py --stage` |

## Drawing sockets

All distances are player pixels (16 per model block before player scale).
The main fist is the origin. PropMesh Y points to the tip, Z through the
flat. Combat kit paths put the same forward distance on local Z. Use
zero slide and the support distance below as spread for a two-hand bake.
The second hand comes from the clip. A single iron sword still idles in
one hand. Leave the off hand free for support.

| Marker | Butt to tip along Y | Width | Second fist Y |
| --- | --- | --- | --- |
| scythe | −25 to 25 | 25 across head, 1.65 shaft | +9 or −9 on the pole |
| great | −5.7 to 33.5 | 5.3 | −3.5 |
| gold, sea | −5.7 to 19.5 | 3.1 | one per hand |
| reed | −5.3 to 29 | 1.1 | −3.5 |
| arc | −5.7 to 24.5 | 3 plus curve | one per hand |

The stowed grip is relative to the body's pivot, +X toward the
wearer's left, +Y down, +Z back. Rotations in degrees about Z then X.
Use these for the fist at pickup. The scabbard stays at the same transform.

| Marker | X, Y, Z | Roll, pitch |
| --- | --- | --- |
| gold, sea or arc in main | −6, −1, 4 | −40, 0 |
| gold, sea or arc in off | 6, −1, 5.5 | 40, 0 |
| great | −8, −5, 11 | −36, 0 |
| scythe | 0, 7, 6 | −55, 0 |
| reed | 4, 11, −5 | 0, 78 |

For a separate left-hand scabbard while reed is drawn, use

```
/item replace entity @s weapon.mainhand with iron_sword[custom_data={film_prop:"reed",costume:"hunter"}]
/item replace entity @s weapon.offhand with iron_sword[custom_data={film_prop:"case"}]
```

The fist holds the case eight pixels from its mouth. Clear the off-hand
stack for the automatic hip mount before stowing reed. Keep the main
and off stacks in sync at the cut. A loose weapon rendered outside
the hand layer needs its own attachment in the shot.

## World fracture

Run [fracture.shots](film/fracture.shots) with BossShots in a disposable
world. It builds a pillar grid and records a clean view, the scythe
reference colour cues, then a clean view again. The shot includes rapid
high-contrast flashes. For a clean take omit both trailing arguments.

```
61 film f6 78 fracture 2748
```

The last number is the first absolute frame at 30 fps. Each pair of
60 fps captures shares one exposure. Keep even captures for 30 fps and
check the film log for missed pictures. The world bends at 2749, splits
at 2756 and goes flat blue only at 2758. A second burst at 2841 separates
the channels from 2843 through 2847. The last wedge clears by 2863.

A scene clock can call `FracturePass.draw(frame)` on the render thread
with the main framebuffer bound after world effects and before overlays.
Call `FracturePass.close()` at the end of the take. Every pane samples
the current draw. No earlier exposure contributes at a cut or resize.
Keep overlays off for the solid exposure. This pass supplies no actors,
slash lines or floor effects.

## Light the court

Run `stage lights` on the exchange set for a floor pulse, crossing chords
and the same cages from two angles. Add an optional `lights` array to a [stage scene](src/main/resources/stage/README.md).
Each entry has a `kind`, a world point `at` in blocks, start `t` and positive
`duration` in ticks. A negative start picks up a cue in progress.

* `cage` centres the smoke at `at`. Set `radius` and vary `seed` to change
  the cuts. Lower the centre below the paving to expose just the crown.
* `chord` joins `at` to a second world point `to`. Set `width` at the middle.
* `field` puts a disc on a flat floor at `at`. Set `radius` to the distance
  to the desired rim. Optional `spokes` counts rays, `yaw` turns the first
  from +X toward +Z in degrees and `seed` varies their bright marks.
  A positive `period` pulses the reflected light once per that many ticks.
  The reflection is a painted wash. Raised blocks hide it.

Only the stand draws these cues. They follow the stage clock and do not
place blocks, cast light on entities or affect combat.

## Check a stage pickup

Run the following from the repository root on a fresh stand. Use an empty
film output directory or move previous probe folders aside. The checker
rejects stale numbered images.

```sh
python3 "$HELPER" film testbed/src/main/resources/stage/seek.shots
python3 testbed/film/seek.py
python3 -B -m unittest discover -s testbed/film -p test_seek.py
```

The three short probes enable trial mirroring while a pair of players
changes moves in the air, four actors share a lateral camera move and
a dual wielder crosses two skeletons. Their costumes and prop sockets
are real. The moves, cloth mounts, sets and mob reactions are stand-ins.
Each pair runs 24 frames at 30 fps. The second take starts saving at
tick 8 (frame 12) after replaying the same scene from zero.

Append `audit` to a full stage command such as
`stage seek_s1809 s1809-late 8 16 audit`. This replaces `audit.jsonl`
in the take folder. Each actor has one row per render. A saved index
of −1 means warm-up. The mirror flag records whether the trial loop
skipped that actor. The requested and shown entries identify the latest
dispatched action and the current Combat run. The ownership flag checks
object identity too. A tick dispatches through its ending mark, even
when the frame interpolates an earlier time. Starts count move and hold
visits. Ages are elapsed scene ticks for each reached action in script
order. They do not count individual particles or sound playback.

Projected positions use fractions of image width and height from the
top left. Left and right sample drawn props on the corresponding hands.
The hook uses its long tooth and the butt uses the opposite pole end.
Panel mount tracks the lower back on the posed torso. It cannot detect
cloth lag. Head is the top of the upright bounding box. The checker
divides screen distances by that actor's projected bounding height.
Mark to feet compares the requested fractional route with interpolated
feet, which can differ around a corner even with identical playback.

The checker prints one JSON object per probe. It compares actor state
through warm-up and all saved PNG bytes on the overlap. A missing
image, actor, required socket, exclusion or visit, a changed run or
a different pickup fails the check. Duplicate images within each
take are reported separately since a hold can be intentional.

## Editing stage takes

Use [Edit](film/Edit.java) offline after the camera, combat and world effects
have rendered. Work in a private directory under `build/`. Each line of the
edit list has seven tab-separated fields. Image paths are relative to the
list. Use `-` for absent layers and start comment lines with `#`.

| Field | Meaning |
| --- | --- |
| frame | First output index, then consecutive integers |
| A | Opaque take PNG, with its source index in the filename |
| B | Optional second take, including motion through the overlap |
| b1000 | Incoming share from 0 to 1000, zero without B |
| matte | RGBA cover, e.g. black with a transparent aperture |
| glow | Selected foreground RGBA pass allowed across the matte |
| type | Screen graphics RGBA pass, above all other layers |

Keep every input the same size. The editor blends display RGB, then paints
the last three layers in order using straight alpha. Reuse one type path to
keep it level through rolls and cuts. To hold rain and particles too, repeat
the same row with only the output index changed. Jump to the intended source
on release. Use the already rendered glow with transparency outside the
selected effect. An opaque black background will cover the action.

From the repository root with a JDK and Python 3, generate the example lists
once. Supply the named local takes and original plates before exporting.
The two moving handles start together at frame 859. The rain take starts at
640. The court and its isolated rim start at 2546. Each directory starts at
`00000.png`. The lists use only the samples needed.

```sh
mkdir -p build/edit
python3 testbed/film/edit_cues.py build/edit
java testbed/film/Edit.java build/edit/blend.tsv build/dissolve
"$FFMPEG" -framerate 30 -start_number 859 -i build/dissolve/%05d.png \
  -c:v libx264 -pix_fmt yuv420p -crf 14 build/dissolve.mp4
```

Export to a fresh directory each time. Compare two exports with `diff -qr`.
The index repeats the edit decisions. Each source repeat column shows
`reuse` for the first path used again or names the first matching path for
a possible capture stall. The last column names the first matching output
frame. Matches use RGB CRC32 as a diagnostic. Check exact holds on PNGs
before lossy encoding.

```sh
javac -d build testbed/film/Edit.java testbed/film/EditTest.java
java -ea -cp build EditTest
```

## Plant a staged figure's feet

Use a fixed figure origin and put travel and facing in the joint tracks.
Add a top-level `plants` array to the figure JSON. Times are scene ticks.
For example, this pins the right boot at a floor mark through tick 7.5.
The left boot takes its own sole centre from the raw pose at tick 8.

```json
{
  "plants": [
    {"foot":"r", "from":2, "to":7.5, "at":[4,80,-7], "roll":1},
    {"foot":"l", "from":8, "to":12, "roll":0.75}
  ]
}
```

Order each side separately. Both ends count. Leave room on each side
of the span for `roll` ticks (default zero) to turn over the heel on
arrival and toe on departure. Rolls on the same side must stay apart.
The stand levels the boot with its initial heading and uses the drawn
thigh to aim the knee. It samples the start pose even on a late pickup.
The foot joint and its children follow the solved leg. There is no
collision query. Check the world floor and keep intentional skids free.

To find candidates on a flat set, run the following from the repository
root with a script containing a bare `figure stage <clip JSON>` line. Use the zero-based figure index, last
tick and floor Y. The first output array proposes runs of three or more
samples at most 0.08 blocks from the floor and moving at most 0.13 blocks
per tick. Review them before pasting. A sunk or floating foot needs an
explicit `at`. For existing spans the report compares maximum 3D sole
displacement from first contact every sixth of a tick, including both
ends. Shorten the span, move the mark or adjust the seat if the ankle
cannot reach. Check landing error too. A stationary miss has zero slide.

```sh
./gradlew :testbed:plantReport --args="build/film/figure.shots 0 32 80"
```

## Shared weapons cast

[Cast](src/main/resources/stand/cast.json) selects private mob doubles by
stage scene name. Use a disposable stand. Run [cast.shots](film/cast.shots)
to see the moves from a fixed view. Three columns change every 36 frames.
Read across the screen from the left.

| First frame | Left | Centre | Right |
| --- | --- | --- | --- |
| 0 | K approach | Z reach | P background march |
| 36 | K alternating high cuts | D low cross and reversal | U overhead club |
| 72 | K turning leap | K recoil | U side fall |
| 108 | A jab | A seated fall | L shield advance |
| 144 | R thrust | B draw and release | Q chop |
| 180 | Q2 recoil | Q fall | N watch |

Each role selects a body and optional SocketKit. Each take gives the edit
frame of the first exposure and one track per appearance. Path rows give
absolute frame, world X Y Z at the floor and unwrapped Minecraft yaw.
The last mark is exclusive. Cue frame and span use the same clock.
A loop repeats every span until the next cue. A single move holds its
last pose. Start the cue before the first path mark to pick up mid-stride.
Use an out mark for Gone. Render the puff separately. The stand makes
no AI decisions and spawns no mobs or projectiles in the level.
