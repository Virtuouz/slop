# Stock ultra greatsword before U1

Recorded at `67b46321bcae9f9f8f9912e42ceb2ab7abf8821c`. Keep this set separate from
the [earlier baseline](../baseline/index.md) at fa0d14a5. The media links below work
in the local copy at `build/review/ultra-control/index.md`.

Start with the side films of forward and back. Then compare the left finish
from behind with the player's own view. Each cell links to an independent
full-speed silent film, a sheet in frame order and the take's record.

| Initial spacing | Attack | Rear three-quarter | Side | Own |
|---|---|---|---|---|
| Three blocks | Fifth forward | [film](three/forward/behind/film.mp4) · [sheet](three/forward/behind/sheet.png) · [record](three/forward/behind/record.json) | [film](three/forward/side/film.mp4) · [sheet](three/forward/side/sheet.png) · [record](three/forward/side/record.json) | [film](three/forward/own/film.mp4) · [sheet](three/forward/own/sheet.png) · [record](three/forward/own/record.json) |
| Three blocks | Fifth left | [film](three/left/behind/film.mp4) · [sheet](three/left/behind/sheet.png) · [record](three/left/behind/record.json) | [film](three/left/side/film.mp4) · [sheet](three/left/side/sheet.png) · [record](three/left/side/record.json) | [film](three/left/own/film.mp4) · [sheet](three/left/own/sheet.png) · [record](three/left/own/record.json) |
| Three blocks | Fifth right | [film](three/right/behind/film.mp4) · [sheet](three/right/behind/sheet.png) · [record](three/right/behind/record.json) | [film](three/right/side/film.mp4) · [sheet](three/right/side/sheet.png) · [record](three/right/side/record.json) | [film](three/right/own/film.mp4) · [sheet](three/right/own/sheet.png) · [record](three/right/own/record.json) |
| Three blocks | Fifth back | [film](three/back/behind/film.mp4) · [sheet](three/back/behind/sheet.png) · [record](three/back/behind/record.json) | [film](three/back/side/film.mp4) · [sheet](three/back/side/sheet.png) · [record](three/back/side/record.json) | [film](three/back/own/film.mp4) · [sheet](three/back/own/sheet.png) · [record](three/back/own/record.json) |
| Three blocks | Thrust | [film](three/point/behind/film.mp4) · [sheet](three/point/behind/sheet.png) · [record](three/point/behind/record.json) | [film](three/point/side/film.mp4) · [sheet](three/point/side/sheet.png) · [record](three/point/side/record.json) | [film](three/point/own/film.mp4) · [sheet](three/point/own/sheet.png) · [record](three/point/own/record.json) |
| Three blocks | Sustained hold pickup | [film](three/hold/behind/film.mp4) · [sheet](three/hold/behind/sheet.png) · [record](three/hold/behind/record.json) | [film](three/hold/side/film.mp4) · [sheet](three/hold/side/sheet.png) · [record](three/hold/side/record.json) | [film](three/hold/own/film.mp4) · [sheet](three/hold/own/sheet.png) · [record](three/hold/own/record.json) |
| Touching | Fifth forward | [film](touch/forward/behind/film.mp4) · [sheet](touch/forward/behind/sheet.png) · [record](touch/forward/behind/record.json) | [film](touch/forward/side/film.mp4) · [sheet](touch/forward/side/sheet.png) · [record](touch/forward/side/record.json) | [film](touch/forward/own/film.mp4) · [sheet](touch/forward/own/sheet.png) · [record](touch/forward/own/record.json) |
| Touching | Fifth left | [film](touch/left/behind/film.mp4) · [sheet](touch/left/behind/sheet.png) · [record](touch/left/behind/record.json) | [film](touch/left/side/film.mp4) · [sheet](touch/left/side/sheet.png) · [record](touch/left/side/record.json) | [film](touch/left/own/film.mp4) · [sheet](touch/left/own/sheet.png) · [record](touch/left/own/record.json) |
| Touching | Fifth right | [film](touch/right/behind/film.mp4) · [sheet](touch/right/behind/sheet.png) · [record](touch/right/behind/record.json) | [film](touch/right/side/film.mp4) · [sheet](touch/right/side/sheet.png) · [record](touch/right/side/record.json) | [film](touch/right/own/film.mp4) · [sheet](touch/right/own/sheet.png) · [record](touch/right/own/record.json) |
| Touching | Fifth back | [film](touch/back/behind/film.mp4) · [sheet](touch/back/behind/sheet.png) · [record](touch/back/behind/record.json) | [film](touch/back/side/film.mp4) · [sheet](touch/back/side/sheet.png) · [record](touch/back/side/record.json) | [film](touch/back/own/film.mp4) · [sheet](touch/back/own/sheet.png) · [record](touch/back/own/record.json) |
| Touching | Thrust | [film](touch/point/behind/film.mp4) · [sheet](touch/point/behind/sheet.png) · [record](touch/point/behind/record.json) | [film](touch/point/side/film.mp4) · [sheet](touch/point/side/sheet.png) · [record](touch/point/side/record.json) | [film](touch/point/own/film.mp4) · [sheet](touch/point/own/sheet.png) · [record](touch/point/own/record.json) |
| Touching | Sustained hold pickup | [film](touch/hold/behind/film.mp4) · [sheet](touch/hold/behind/sheet.png) · [record](touch/hold/behind/record.json) | [film](touch/hold/side/film.mp4) · [sheet](touch/hold/side/sheet.png) · [record](touch/hold/side/record.json) | [film](touch/hold/own/film.mp4) · [sheet](touch/hold/own/sheet.png) · [record](touch/hold/own/record.json) |

## Read a take

All runs use the #788 rare iron coulter with long handle, empty offhand, survival,
a stationary husk with knockback resistance and the five Combat effects set to zero.
Vanilla damage tint, particles and HUD can still appear. The recorder identified
`slop_weapons:ultra_greatsword`, legacy route, speed 0.8. Each starts facing +Z.
Three blocks and 0.6001 blocks are measured center distances at film start.
The extra 0.0001 keeps touching actors from pushing apart during setup.
These are starting distances. The first four strokes move the player before the fifth.

- `record.json` includes the #788 measurements, equipped stack command with components,
  actual attributes, selected resource packs, camera, effects settings, raw scheduled
  keys, initial spacing and repeated-picture times. `recording.json` is the stand's
  metadata. `input.shots` is the entire command schedule.
- `trace.jsonl` has poses and damage events. `ticks.jsonl` has both clocks.
  Use serverTick for server damage and t for render time. Recorded key commands
  are relative to film start. They do not measure input latency. Keep the raw
  damage events even where #788's measurement groups nearby hits.
- `frames.json` gives zero-based frame numbers in the sheet, across then down.
  The last three cells are empty. The first five samples show lead-in or pickup.
  The denser sequence surrounds the final damage event. Compare through the catch.
- Captured at three simulation ticks per second with three pictures per tick.
  Films play at 60 fps. The side camera crosses to the other side for left so the
  husk does not screen the attacker. The own view is the game's actual framing,
  including the tip leaving the screen and the target filling the view at contact.

## What to carry forward

- The low trailing blade, bent legs and delayed tip make the forward finish read
  heavy even with very little room to advance. In both side runs the hip speed
  peak leads the tip by 2.2 ticks. The tip stays above half peak speed for 4.7 ticks.
  These are pose measurements from combat_measure.py, not damage windows.
- Back opens a visible gap as the player rises. Left and right separate the bodies
  clearly from behind. In the eye views the husk moves off screen before the
  damage event. Compare physical steel against those wide legacy hits independently.
- The thrust starts with a conspicuous lift, then straightens very quickly. At three
  blocks the side take has only 1.2 ticks above half peak tip speed. The hold
  starts on tick 8 in both cases. Hold arguments 9 and 22 both give one thrust.
  Near the husk, the blade points into the screen and the feet tell more of the
  weight story than the eye view does.

## Capture quality

No stand-reported repeat within three ticks of a damage event. Adjacent decoded pictures also differed within two ticks of each hit. The following takes had repeats elsewhere.

- three/back/side — 1 extra picture at render tick 53.674
- three/left/own — 8 extra pictures at render ticks 1.44, 2.502, 3.864, 9.678
- touch/point/own — 1 extra picture at render tick 7.032

## Reproduce one take

Use the recorded stock revision and these film tools. Work in a disposable BossShots
world with no trial pack. Run from the root, with FFMPEG set to an ffmpeg executable.
For a build outside Git pass the exact source hash as the filmCommit Gradle property
to the game task. Check the recorder's commit before archiving. The remote capture
for this set supplied that hash to the BossShots JVM as slop.filmCommit.

```sh
python3 testbed/film/ultra_control.py three/forward/side 3
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/ultra-three-forward-side.shots"
python3 testbed/film/ultra_control.py archive three/forward/side
```

Use the relative directory in any media link as the take name. Run one game at a time.
Archive before the next run. Repeating a name replaces its local output. Inspect the
sheet and strike frames, then remove the numbered source frames after checking the film.
