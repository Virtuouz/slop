# Weapon looks

"Still Alive": the weapons were never made, they grew. Spine, jaw, fang, talon, ram skull and rib
cage, and an eye that opens as the tier rises.

## Redraw everything

```
node mods/weapons/art/draw.mjs              # writes the game's files
node mods/weapons/art/draw.mjs sheet.png    # also a sheet of every weapon at every tier
```

It rewrites `assets/slop_weapons/weapon_looks/` and the pictures in `textures/item/`. Commit what
it writes.

## What to change where

| Change | File |
|---|---|
| The shape or thickness of a blade or handle | `shapes.mjs`, `blades` and `handles` |
| What grows at tiers II to V | `shapes.mjs`, `grow` |
| What a named weapon wears on top | `shapes.mjs`, `named` |
| Colors that aren't the material | `pix.mjs`, `fixed` and `flat` |
| The colors of iron and bone | `draw.mjs`, the `material/` lines |
| Which parts a weapon has, where the hand takes it | `parts.mjs` |
| How it sits in a hand, on the ground, in a frame | `models/item/<weapon>.json`, `display` (no redraw) |

How a weapon is held in the third person is `models/item/held_weapon.json`, for all that don't say
otherwise in their own model. A kind that is longer than others has a `held_size` in its `weapon_type`. The extra
size at tiers IV and V is `TIERS` in `impl/Sizes.java`; a weapon's size (see the mod's README)
takes its place there.

## The files the game reads

Under `assets/<pack>/weapon_looks/<item>/` for a part on that weapon, such as `hammer`, or
`weapon_looks/part/` for a part that looks the same on every weapon. The weapon's own folder is
looked at first. `<pack>` is the part's, so a resource pack can draw a data pack's part, or redraw
ours. In both, a folder with the name of a material's family is looked at before: a blade of bone on
a sword is `sword/bone/<part>.png`, then `sword/<part>.png`, `part/bone/<part>.png` and
`part/<part>.png`. All files of a part come from the folder where its picture is. Blades in `part/` have to be drawn for the same place where they meet the handle; a handle that
is longer or shorter says so in `blade_offset`. Blade and handle each take their own material's color.

- `<part>.png`: 32 by 32, the grip at the lower left and the tip at the upper right. A gray pixel
  takes the material's color by its brightness (40, 90, 140, 190, 240 from dark to light; 115 is a
  fleck such as rust). Any other color stays. Every pixel is solid or empty.
- `<part>_icon.png`: 16 by 16, for the smallest inventory size (GUI scale 1).
- `<part>_depth.png`, optional: the thickness of each pixel in 32nds of the item, times 32.
- `<handle>.json`, optional: `{"grip": [x, y], "blade_offset": [dx, dy]}` in pixels.
- `growth/<part>.png` (and `_icon`, `_depth`), optional, for blades and handles: the tiers side by side, what lies under
  the part above and what lies over it below. A blade without one takes the blank's.
- `named/<name>.png` (and `_icon`, `_depth`), optional: on top of a named weapon.

A part without a picture shows as `missing_blade` or `missing_handle`, of the weapon's folder, of
`part/` or else the sword's. A material needs no file: the
`color` in its data is enough. `weapon_looks/material/<name>.json` with `color` and `fleck`
overrides it.

The first drafts, with the other direction ("Grave Goods", flat pictures), are in commit
`0a7cab4`, under `mods/weapons/art/looks`.

## Samples of other looks

`looks/` holds the first drafts of metal weapons and of two directions for arcane ones (#307). The
game shows none of it.

```
node mods/weapons/art/looks/samples.mjs <folder>          # sheets to look at
node mods/weapons/art/looks/samples.mjs <folder> <pack>   # and a resource pack to try them in a game
```

In the pack a whole weapon is one blade, and its handle only says where the hand goes:
`/give @s slop_weapons:hammer[slop_weapons:weapon={score:0.5d,blade:"looks:arcane_a_scythe_3",handle:"looks:scythe"}]`.
Kinds are `sword`, `greatsword`, `sickle`, `scythe`, `mace` and `hammer`, tiers 1, 3 and 5.
