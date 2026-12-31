# Compare a shot with a take

Use Python 3 and set `FFMPEG` to an absolute ffmpeg path with libass,
x264 and the setts bitstream filter. Run once per shot from the repository
root. Keep the reference outside the checkout. Keep all comparisons private
and local under the ignored `build/review` directory. Never upload them.

```sh
python3 -B mods/combat/art/compare.py "$reference" 2.0 3.5 "$take" pass-01 \
    --at 1.2 --search 0.4 --ref-crop 360:420:0:145 --take-crop 420:470:217:4
```

Give the reference start and exclusive end in seconds, then the recorded
movie and a fresh directory name. Omit either crop to use that whole frame.
Boxes use `width:height:x:y` in pixels from the top left. Crop captions out,
keep the fighter near the centre and leave ground visible at the lower sides.
Each box scales to fit its half of the 1280 × 720 movie without stretching.

* `comparison.mp4` plays at reference speed with the reference on the left,
  the aligned take on the right, source seconds below each and elapsed game
  ticks between them. `quarter.mp4` holds the same frames four times as long.
* `sheet-001.jpg` onwards show every second comparison frame, starting at
  zero, in reading order. Each pair alternates reference then take.
* `score.json` gives the fit, measurements and scoring rules. Missing evidence
  appears as null. Check coverage and each part before comparing totals.

## Check the fit

The comparison samples at 30 fps by default. Set `--fps` to the reference
rate for a sheet of alternate source frames. The tool searches around
`--at` (default zero) by up to `--search` seconds (default two) at this
resolution. It tries 0.80 to 1.20 take seconds per reference second in
0.01 steps. The fit maximizes correlation of mean absolute RGB change,
integrating the take's changes over each aligned frame interval.
A static shot can have no correlation. Ties prefer normal speed, then
the expected start. Check the contact by eye. Repeated blows and camera
cuts can pick the wrong beat. Use `--at 1.2 --search 0 --speed 1` for a
known start and original timing. Retiming can hide pacing errors.

## Read the parts

The analysis fits each crop inside 80 × 80 pixels. The percentage averages
the available parts equally. Use the same crops, rate and available parts
when comparing revisions. A score of 95 alone cannot establish a visual match.

* Timing pairs cuts and peaks separately in order. A mean channel change
  of 38 out of 255 suggests a cut. Other local maxima within two frames
  must reach 1.4 times the median change and at least one level. Each
  missing event costs four ticks, the maximum penalty for a late event.
* Silhouette compares the main moving region on each side after removing
  the temporal median and fitting its bounding box to a common origin and
  long side. It can pick a target or a weapon. Inspect the sheet for grip,
  facing and weight.
* Camera tracks textured ground patches up to four analysis pixels per
  frame. Ground vectors are fractions of width and height. Drift accumulates
  until tracking breaks. Mean drift of 0.10 or more earns zero. Both views
  need tracking on at least three steps and a quarter of all steps.
* Effects sum positive RGB changes where at least one channel rises more
  than 40 above its median. Each frame's RGB totals are divided by crop
  area. Shared intensity divided by union intensity across channels and
  frames rewards matching brightness, colour and timing. It cannot locate
  a spark or distinguish light from a moving bright blade.
