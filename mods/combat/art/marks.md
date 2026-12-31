# Draft move marks

Start with a finished drawing. A [supported glTF](README.md#support-for-version-2)
needs no graph, profile, danger or exit times. A kit Python drawing still needs
its usual inputs to draw it. The command compiles the pose and support in a
temporary folder, then measures the packed tracks. Only run trusted Python files.

```sh
art=mods/combat/art
python3 -B "$art/marks.py" "$art/trial/hammer/vault.py" build/vault.json
python3 -B "$art/marks.py" "$art/trial/hammer/slice.py" build/hammer.json
python3 -B "$art/marks.py" "$art/trial/sword/slice.py" build/sword.json \
    --chain "one still" "two still" "three still"
```

Choose a single drawing's version with `--context` (default first). A table defaults
to each light row's still cell in order. Choose one strike section with
`--surface` if there are several. Like sketch.py, this uses the prepareSketch
classpath and accepts `--helper`.

## Reading and editing the draft

Each entry in `moves` pairs the drawing's `hand` values, if available, with
a `draft`. Times start at zero for each clip. Keep the JSON as a worksheet.
Edit and transfer the following fields into the corresponding node before
rebuilding the pack. The command leaves the original drawing and packs alone.

* `graph.blows[].at` gives each danger interval. Copy accepted intervals into
  the blows you want. Keep IDs, track, edge, radius and hit credit under author
  control. `contacts` gives one candidate cue tick per interval in the same order.
  A contact is the midpoint of the quarter tick scoring highest for speed
  divided by one plus the squared distance left or right of aim. Only the
  server can decide a hit.
* `graph.impact` suggests 0 without danger, 1 for a pass below one block per
  clip tick, 2 from one and 3 from two. `peak` gives the measured speed.
  These are review choices. A fast light blade can rate too high.
* `profile.exits[0]` suggests when to open and yield to the next press.
  Copy the two timings to the intended exit. Review its target and late window
  separately. For one interior span the kit equivalents are `Move.live`,
  `Move.impact` and `Move.leave`. Changing those inputs can change the drawing
  itself, so review the rebake.
* `graph.step` gives cumulative [tick, left, up, forward] in blocks. It follows
  room hip displacement, keeping compression and rises on a planted or pivoting
  foot in the pose. `lift` is [tick, maximum rise]. Check for sway that should
  stay in the pose. When transferring travel, update the support root and
  subtract the change from local hips so the room path stays put. A graph
  edit alone can double the motion. The kit's forward-only `Motion.travel`
  handles that subtraction for a forward path with lift.

## What to challenge

Measure the centre of the calibrated strike section every quarter tick,
including root travel. The default target stands ahead of the hips on level
ground within 1.25 blocks either side of aim and 2.25 high. A pass moving
back faster than it crosses or rises/falls is excluded. Change `--width`,
`--height` and `--speed` (default 0.45 blocks per clip tick) for the scene.
Contiguous intervals form one pass. Slower passes below `--fraction` of
the fastest peak (default 0.4) stay in `weaker`. Set it to zero to review
all as blows. The target and thresholds are assumptions for triage.

After the last pass, look for the first local slowdown with combined head
and hip travel at most 0.05 blocks per quarter tick. Up to that point, or
the end if there is no such slowdown, prefer low travel. Within a chain
also minimize the jump in root-relative head, grip and hip positions and
the change in head travel into the next clip's first interval. With no
danger, keep the full clip. This cannot judge intent, a different entry
offset, a blend or an interrupted step.

## Trial comparison

Full clips at the default settings. Each timing column lists danger then
exit. All seven leave impact to the weapon. The last column gives proposed
impact and the change from hand-set maximum step height in blocks.

| Drawing | Hand | Draft | Contact | Impact / lift |
|---|---|---|---|---|
| Hammer scoop | 5–7 / 9 | 5–6.5 / 8.25 | 6.375 | 2 / 0 → 0.25 |
| Hammer drop | 10–11.25 / 12 | 10.25–11.25 / 11.75 | 10.875 | 3 / 0 → 0.35 |
| Hammer finisher | 9.75–11.25 / 17 | 1–2.75 and 10.25–10.75 / 17.75 | 1.375, 10.375 | 3 / 1.09 → 1.06 |
| Sprint vault | 14.5–15.75 / 16.5 | 15–15.75 / 16.25 | 15.375 | 3 / 1.34 → 1.36 |
| Sword one | 5.5–7.5 / 10 | 5.75–7.5 / 8.75 | 6.625 | 2 / 0 → 0 |
| Sword two | 4.5–6.5 / 9 | 0–1.5 and 4.75–6.5 / 6.75 | 0.625, 5.375 | 2 / 0 → 0 |
| Sword three | 8.75–10.5 / 13.5 | 9.25–10.5 / 12 | 10.375 | 2 / 0 → 0 |

The final forward distances match at 0.34, 0.30, 2, 5, 0.20, 0.15 and
0.25 blocks respectively. The curves differ. The vault's hand-set slam is
at 15.5. Its earlier plant stays in the weaker list. Review the extra early
passes in the finisher and sword two as possible setup before awarding hits.
