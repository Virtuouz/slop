# Six views of a move

From the repository root, set `HELPER` to the queue script and `FFMPEG` to
an absolute ffmpeg path with libass and x264. Use the same JDK and trusted
tables as [the sketch kit](README.md#watch-a-chain-offline). Run
`:mods:combat:prepareSketch` through the helper again after changing Java.
The first command prepares a missing classpath. The second also replaces
the stand's disposable sketch packs and orders one BossShots session.

```sh
art=mods/combat/art
table="$art/trial/hammer/slice.py"
python3 -B "$art/films.py" kit "$table" s1_forward@3.3,-0.7 s1_sprint+s2_still@8.9,-0.3 --helper "$HELPER"
python3 -B "$art/films.py" client --rate 5 "$table" s1_forward@3.5,-0.8 s1_sprint+s2_landed@7.5,-0.3 --helper "$HELPER"
```

Each argument selects a clip or a route through the table. Join packed node
names with `+`. Put the dummy at the expected contact point with `@blocks`
forward from the start of the take, including the approach. An optional
comma and world X offset move the target sideways. Negative X is the
fighter's right when facing south as on the stand. The examples use different
distances because the kit plays full travel while the client can stop short.
The example walks into a scoop and sprints
into a vault linked to a drop. The client picks the landing row,
which uses the same drop drawing as the kit's standing row. Try `s1_still+s2_still+s3_still@2`
for the high catch and rebound. Use `--item minecraft:iron_sword` for the
sword table. The default is the study mace.

Look in `build/review/<table stem>/kit` or `client`. Each route has a real-time
MP4, the same frames at quarter speed and a six-frame contact sheet.
Movies are 1280 × 720. Long movies split into matching parts below 28 MB.
The top row shows side, rear three-quarter and front. The bottom row shows
the player's eyes, the legs and a parallel side projection. Use the block
grid and alternating one-block bands to judge travel. The orthographic
floor hides buried geometry. The client looks slightly down to show the
surface.

* **Kit** uses the packed chain clock and pickups at 80 frames per second.
  A forward or sprint opener leads in with the opening pose and Gait steps
  at an assumed 0.21 or 0.28 blocks per tick. The eye panel uses the authored
  eye track. The outline dummy is a measuring aid. There is no collision,
  hit stop, client carry layer or prediction.
* **Client** repeats the input for each camera at 60 pictures per game
  second. The husk can take a real hit. The script buffers taps using the
  table's yield and entry ticks, assuming normal speed. A later light row
  needs earlier presses, so the command includes standing predecessors.
  Roll and special response inputs need their own setup. Whether the link
  happens depends on the game. Read each panel's own client run and clip
  tick, including any entry offset. Check the visits JSON and any warning
  before judging a link. Lower `--rate` from 6 if the stand doubles frames.

Raw takes live under `testbed/run/shots/film/review-<number>`. With the
same table still packed, add `--again review-<number>` to the client command
to encode them again without launching the game. After inspecting the
films remove the numbered PNGs in that session. Keep the traces for diagnosis.
