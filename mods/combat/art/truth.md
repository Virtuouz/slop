# Check a standing chain against the game

Film the performance first. The tools describe what passed through one target
and what the server counted. Keep or redraw a pass on its merits.

## Repeat the study

Use a disposable BossShots world for each family, after `:mods:combat:prepareSketch`.
From the repository root, set `helper` to the queue script. Run once each with
`hammer`, `sword` and `daggers`. Keep the two sketch packs together for the run.

```sh
art=mods/combat/art
family=hammer
table=$art/trial/$family/slice.py
if [ "$family" = daggers ]; then table=$art/trial/daggers/daggers.py; fi
mkdir -p build/film build/review
python3 -B "$art/sketch.py" set "$table" --stage
python3 -B "$art/trial/truth.py" "$family" > "build/film/$family.shots"
python3 "$helper" film "build/film/$family.shots"
takes=testbed/run/shots/film/truth/$family
out=build/review/$family
python3 -B "$art/motion.py" "$table" "$out-main.png" \
    --chain "one still" "two still" "three still" --take "$takes"/*_*/
if [ "$family" = daggers ]; then
    python3 -B "$art/motion.py" "$table" "$out-off.png" --hand off --take "$takes"/*_*/
    for surface in edge off_edge; do
        python3 -B "$art/marks.py" "$table" "$out-$surface.json" \
            --surface "$surface" --take "$takes"/*_*/
    done
else
    python3 -B "$art/marks.py" "$table" "$out.json" --take "$takes"/*_*/
fi
```

Three standing taps, right hand dominant, one husk starting 1.1, 1.8 or
2.6 blocks ahead, feet level or 1.25 blocks up. No gravity, AI or voluntary
walking. The player can still step. Each take is named `distance_rise`.
For a raised target alone use `--bottom 1.25 --height 3.2 --take "$takes"/*_1.25/`.
The upper number is the top above the player's initial floor.

## Read the two clocks

* `marks.py` reads server entries, contacts and results from `events.jsonl`.
  Use the same light table route and pickup ticks. Each selected surface has
  its own worksheet. Under `takes`, `clip` is the server contact in clip ticks,
  `cue_delta` is contact minus nearest draft cue and `health_loss` is health
  before minus health after the matching blow. Missing result stays null.
  Under each move, `observed` counts contacts outside the draft and gives
  the range of first touches. It cannot recover crossings outside the live
  windows. The draft uses no measured hits.
* `motion.py` keeps its packed PNG and CSV. Numbered CSVs follow the client
  item axis after posing. From the rendered grip towards the rendered tip,
  measure the same base distance as the chart, in world blocks. The three
  offset columns locate the strike centre relative to the target's feet.
  `crossing` is the film tick when that centre entered the moving box, linear
  between renders. The point can miss a hit with the end of the head or blade.
  A crossing during a pickup can be harmless.
* `.takes.json` gives peak speed by client node over chords of at least a
  quarter game tick, travel across the two renders bracketing a node change,
  crossing times and positive damage callbacks for the whole take. Use the
  marks worksheet to distinguish hands. A callback amount can differ from
  health lost. The client tick labels come from `ticks.jsonl`. A node change
  need not be the first visible frame of the new clip. Compare with the
  chart's eighth **clip** tick intervals and instantaneous gaps cautiously.
  Playback rate, travel, targeting, sampling and blending can all differ.
  Render gaps above 0.75 tick are omitted from crossings and peak speeds.

## What the stand showed

All figures below come from the three standing trial chains with the client
link blend enabled. Distances are initial gaps. Each cell counts client
centre entries / server contacts that reduced health. A count can agree
even when the passes differ.

| Family | 1.1 | 1.8 | 2.6 | 1.1 raised | 1.8 raised | 2.6 raised |
|---|---|---|---|---|---|---|
| Hammer | 1/1 | 3/3 | 2/3 | 3/2 | 5/3 | 3/3 |
| Sword | 4/3 | 1/2 | 0/1 | 2/2 | 1/2 | 0/0 |
| Dagger main | 0/2 | 0/1 | 0/0 | 0/1 | 0/0 | 0/0 |
| Dagger off | 3/1 | 0/0 | 0/0 | 1/0 | 0/0 | 0/0 |

### Hammer

At 1.8 level the scoop hit at clip tick 5.39, before the proposed 6.375.
The centre missed the box. It entered at film tick 22.51 on the drop,
25.09 during the next pickup and 32.92 on the slam. Only the drop and
slam scored there. The old finisher cue at 1.375 even precedes the linked
entry at 1.5. The pass stays in the worksheet for inspection.

Across six takes, 9 of 15 contacts preceded the old centre-only windows.
Counting vertical extent reduced that to 2, both at 9.76 on raised
finishers. With the measured raised bounds all eight raised contacts fit.
That setting also suggests a scoop pass at 11.25 after the chain has left
at 9. A wider envelope can admit recovery motion.

Packed head speeds peaked at 2.14, 3.98 and 3.58 blocks per clip tick.
At 1.8 level the client peaks were 2.14, 3.29 and 3.14 blocks per game
tick. The packed first join has a 0.304 block gap. The head moved 0.034
blocks over the 0.26 game tick straddling the client node change. A raw
half-turn at that link also says little about visible roll on equivalent
faces. Two points on the haft cannot measure axial roll.

### Sword

All ten server contacts fell inside the revised draft, but only one of
six second cuts hit. At 1.1 level the centre entered at 16.69 on the
transition, then at 21.43 on the cut. The only second-cut contact was
at clip tick 5.21. Keep the early return out of the proposed blows.
At 2.6 level the last cut hit at 10.44 without a centre crossing.

The first packed join separates the tips by 2.38 blocks. At 1.1 level
the client tip moved 0.08 blocks in the 0.165 tick around the node change.
The three packed peaks were 2.31, 2.10 and 2.28, the client's 2.32, 1.74
and 2.18. The opening tip even outran the hammer scoop. The old heuristic
rated both as impact 2. It measured neither weight nor reaction, so the
worksheet keeps a speed tier and leaves impact unset.

### Daggers

At 1.1 level the off-hand hook hit at clip tick 3.50, then the main hand
at 3.44 in the cross and 5.59 in the finish. Neither main-hand centre
crossed. The off hand entered three times, including once at film tick
33.78 in recovery. The draft still suggests passes on the idle blade
and four late passes after tick 13 on the returning off hand. The selected
hand's authored windows and measured hits now sit beside those proposals.

At that gap the packed main tip peaks were 1.53, 2.65 and 3.17, the client
peaks 1.48, 2.70 and 2.83. The second link still travelled 1.52 blocks
between renders. The close side view hides the far hand behind the fighter
and the target hides much of the sword. It is a weak view for judging
which edge touched first. The hammer pickup still reads as a second lift.

## Limits and choices

* Owner requirement — “The tools stay information, never gates.” Review
  continuity and weight on film. No changes to timings, weapons or traces.
* Technical limits — the stand's item trace stores the grip and tip. Its
  target trace stores position, width and height. The server reports contacts
  during live windows. These fields cannot establish head roll, a full client
  sweep or what would have hit outside a window. The same strike centre and
  base reach are assumed throughout one take.
* Review preferences — compare one grounded three-tap chain per family,
  use a fixed side view and show both misses and damaging contacts. The
  three distances, two elevations and sampling choices are study settings.
* Assumptions — straight travel between renders, static table pickups,
  and an early pass caught by a link being setup. A turn can cross twice
  between samples. A deliberate double cut can deserve both passes.
  Inspect the pickup list and play the cells separately before deciding.

Next, capture the posed section endpoints and clip time on each render.
Compare those with swept server edges in a second view, including a moving
target. That would separate missing reach from a timing or roll mismatch.
