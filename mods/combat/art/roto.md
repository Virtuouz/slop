# Match a chain to a shot

Use a trusted table and the same JDK and ffmpeg setup as [six views](films.md).
Run `:mods:combat:prepareSketch` through the helper after editing Java. Set
`FFMPEG` to the full executable path. Put one of the JSON examples below in
`build/shot.json`, set `MOVIE` to the corresponding local file and run from
the repository root. Use the node named in that example.

```sh
art=mods/combat/art
python3 -B "$art/roto.py" "$art/trial/sword/slice.py" "$MOVIE" build/shot.json s1_still
```

Open `build/sketch/slice/set/roto/index.html` locally. Keep its files together
and private. Each run replaces that table's disposable pack and preview.
Delete the roto directory after studying it. Never publish the frames or masks.

* Step with arrows or click the graph. Onion at zero with Points off shows the
  original. Click to read a pixel. Wipe reveals the kit on the right. Beside
  keeps both at native size. Outline includes the weapon. Check Floor against
  the paving and Mask against the actor before trusting the numbers.
* Use zero-based presentation frames inclusive, constant `fps` (default 30,
  maximum 80). Add nodes separated by spaces for a chain or `--left` to
  mirror. Set `offset` in elapsed game ticks from the start of that route.
  The preview takes the nearest 80 Hz chain sample, including root travel
  and pickup. It has no approach, collisions, hit stop or effects.
* Each camera key is [eye XYZ, target XYZ, vertical degrees, roll degrees].
  In blocks from the starting floor origin, X goes to the fighter's left,
  Y up and Z forward. Positive roll tilts camera right toward up. Values
  interpolate linearly by frame and hold outside the keys. Unwrap turns and
  add intermediate views around an orbit. Start another file at a camera cut.
* For a fit, replace a key's value with an object like the synthetic one
  below. Type at least four [X,Z,pixel X,pixel Y] correspondences on Y=0,
  spread across the screen with depth variation. The origin in pixels is
  top left. The solver assumes square pixels and a centered lens. It fits a
  homography and reports RMS reprojection error in pixels. Supply `"fov":68`
  inside the object if the lens is known or the view nearly straight down.
  The example at 768 × 576 recovers an eye near (−0.53, 2.80, −4.01) and
  vertical field near 67.8°. A fitted target is one block from the eye.

```json
{"floor":[[-2,-1,555,499],[2,-1,90,499],[2,3,240,326],[-2,3,468,326]]}
```

Type clicked marks in JSON and rerun. Available names are `head` (center),
`grip` (main fist), `other` (second fist), `tip` (calibrated end),
`other_tip` for a pair, `main_foot` and `other_foot` (sole centers).
Use [u,v] throughout a track or [u,v,optical depth in blocks] throughout.
Gold points interpolate only between keys. Split a study at long occlusions.
Cyan points come from the kit. In `tracks.csv`, keyed marks have keyed=1.
A single view gives a ray. Depth comes from the matching kit landmark unless
you supply it. The exported room XYZ is therefore a drawing guide. Recheck
the grip-to-tip length and use a second view if available.

`errors.csv` gives Euclidean distances and their mean in native pixels for
available marks. IoU divides the intersection of both silhouettes by their
union, blank for an empty union. Use a clean matching PNG `plate` path
(optionally containing `{frame}` for moving views) or a six-digit RGB
`background`. Any channel difference over `threshold` counts inside
`crop` [left,top,right,bottom), while the whole kit counts. Pink includes
any rain, shadows and glow that survive subtraction.

## Scythe reference · s1_still

```json
{"range":[97,102],"camera":{"97":[[-0.53,2.8,-4],[ -0.53,1.6,0],68,0]},
 "background":"594074","threshold":49,"crop":[287,288,374,494],
 "marks":{"head":{"97":[326,315],"102":[325,295]},"grip":{"97":[360,384,4],"102":[361,365,4]},"tip":{"97":[355,466,3.2],"102":[356,445,3.2]}}}
```

For frames 97–102 the overlap curve in percent was 34.0, 35.4, 36.4, 38.7,
38.7, 40.7. Mean error in pixels was 111.4, 105.6, 101.5, 97.1, 93.1, 91.2.
I marked the nearer fighter's bright right blade by eye. Its glow survives
the mask while the purple hair blends into the paving. The trial raises one
sword where two blades should hang back. Head error falls to 5 px while tip
error still exceeds 190 px. Redraw the guard before adjusting the lens.

## Weapons reference · s1_forward

```json
{"range":[0,5],"camera":{"0":[[-0.05,2.85,-3.5],[-0.05,1.5,0],64,0],"5":[[-0.02,2.85,-3.3],[-0.02,1.5,0.2],64,0]},
 "background":"334e56","threshold":42,"crop":[90,260,360,520],
 "marks":{"head":{"0":[174,307],"2":[166,295],"5":[153,305]},"grip":{"0":[213,402,3.7],"5":[211,401,3.8]},"tip":{"0":[358,457,3.4],"1":[359,448,3.4]}}}
```

For frames 0–5 overlap was 42.7, 43.2, 40.3, 37.0, 31.6, 27.2 percent.
Mean pixel error was 86.9, 87.1, 49.0, 55.0, 60.9, 65.8. The tip reaches
the edge so I stopped scoring it after frame 1. This explains the sudden
drop in mean. The grip alone drifts from 46 to 103 px as the trial lifts
into a cut during a running carry. Both examples use estimated manual
cameras and guessed depths. They measure stand-ins and exercise the tool.
Neither curve scores the whole film.
