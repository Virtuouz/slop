# Loose costume parts on the film stand

Play `testbed/film/cloth.shots` with BossShots. The reserved film name
`cloth_study` draws a temporary remote player wearing both sets. The turn
runs from ticks 6 to 19, the dash from 26 to 33. It uses the film frame
index so waiting for a screenshot doesn't move the figure.

On a player, put `minecraft:custom_data={film_prop:"empty",costume:"runner"}`
on the main hand item for the cape, or use `costume:"knight"` for the hair,
shoulders and split tails. Other film props work with the same costume key.
Keep the tag across item switches. The cloth takes over the cape layer.

Each entry in `testbed/src/client/resources/assets/slop_testbed/cloth/*.json`
cuts one strip. Start a new actor after changing the resource.

- `joint` selects chest or head. The anchor x, y and z use model pixels
  from that part's pivot, with y down and z back. The plane is minimum
  local z. Leave room for armour. Each strip collides with its own plane.
- `length` is divided among equal links. Width shrinks by the taper
  fraction at the hem. Flare and sweep are the sideways and backward
  components of the resting direction per pixel down.
- Stiffness pulls each link toward rest. Drag removes a fraction of
  velocity each sixth of a game tick. Both are fractions from 0 to 1,
  with positive stiffness. Face and trim are six-digit RGB.
- The solver uses no randomness. Replay from the same first visible pose
  with the same sample times. It interpolates joint motion between draws.
  A rewind, a gap over four ticks or a pivot jump over 160 pixels starts
  a fresh drape. Camera cuts that skip the actor can therefore lose motion.

The runner uses the stand-in mantle texture when present. The combined
fitting and the standalone fallback use the two colours in the data.
To film on an exported tree, prepend `1 revision <sha>;` to a local copy
of the script before submitting it to the film helper.
