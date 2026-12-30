# Weapon looks

A weapon looks like what it is made of, by the family of its material:

- **Bone** ("Still Alive"): never made, it grew. Spine, jaw, fang, talon, ram skull and rib cage,
  and an eye that opens.
- **Metal**: made by a smith, clean and without engravings.
- **Arcane**: an old weapon cut in pieces, held together by light.

Each part has five forms, from plain to grand, and the weapon's rarity names the one it shows (`form`
in the rarity's file). Metal grows in shape and craft, with a little gold only in the last form.
Arcane goes from one cut to a weapon that is all light. Bone has one picture and more growing on it.

To give a rarity another drawing, change the rarity's `form`, or the order of the pictures in the
part's file. No code knows which drawing belongs to which rarity.

Metal and arcane are drawn for ten kinds: dagger, sword, sickle, hatchet, mace, spear, greatsword,
scythe, battle axe and hammer. A kind that isn't in the game yet only needs its data and its item;
its pictures are found by the item's name.

## Redraw everything

```
node mods/weapons/art/draw.mjs              # writes the game's files
node mods/weapons/art/draw.mjs sheet.png    # also a sheet of every bone weapon in every form
node mods/weapons/art/sheets.mjs <folder>   # sheets of all forms, and of metal, arcane and mixed weapons
```

It rewrites `assets/slop_weapons/weapon_looks/` and the pictures in `textures/item/`. Commit what
it writes.

Run `node mods/weapons/art/great_hammer_sheet.mjs` for the drafts of the large hammer (#864): it writes
`art/drafts/great_hammer/` and the sheet `build/review/hammer-models.png`. They are not in the game.

Run `node mods/weapons/art/model3d/build.mjs` for weapons as real models (#873, #889): boxes with
a texture in place of a picture with a thickness. It writes the ultra greatsword (Coulter and long
handle) and the large hammer C with its haft, each in metal, bone and arcane and in all five forms,
to `art/drafts/models3d/`, the hammer's slot icons for the five forms to `art/drafts/great_hammer/`,
and the sheet `build/review/889.png`. A part is one model: `p.form(3, 5)` in its file puts what
follows on a bone named `f35_form`, which the game shows in forms III to V. All forms share the
part's texture, sockets and calibration. With a weapon's name it writes that weapon and a quick
picture. `weapons3d_sheet.mjs` compares the plain form with today's flat picture. The shipped copies are in
`assets/slop_weapons/weapon_models`. Copy each part’s geometry, texture, mask and facts there
after art approval. Keep `"picture_outline":true` on the three shipped Coulter heads.
The Great Hammer uses the metal calibration under `data/slop_weapons/slop_combat/calibration`
and the drawings under `weapon_looks/great_hammer`. See [the proposal](../../../docs/weapon-models-3d.md).

Run `node mods/weapons/art/zergit.mjs` for the Feeder, its biters and its ability icon.
A named drawing with a matching JSON grip file replaces both parts. Without that file it
still goes on top. The two numbered pictures show the glass filling and the brood feeding.

## What to change where

| Change | File |
|---|---|
| The shape or thickness of a blade or handle of bone | `shapes.mjs`, `blades` and `handles` |
| What grows on bone in forms II to V | `shapes.mjs`, `grow` |
| Ultra greatsword | `great_blade.mjs`, `head` and `handle` |
| Metal and arcane weapons | `metal.mjs` and `arcane.mjs`, `head` and `handle` |
| Their colors, and how their edges are shaded | `kit.mjs` |
| Their kinds: where head meets handle, how long, where the hand is | `parts.mjs`, `kinds` |
| The ultra greatsword's heads and handle (#360), 64 pixels wide instead of 32, where they join and where the hands are; including the drafts of the Lid and Stump | `great_blade.mjs` |
| Crystal weapons, kept for named ones; the game has no pictures of them | `crystal.mjs` |
| What a named weapon wears on top | `shapes.mjs`, `named` |
| Colors that aren't the material | `pix.mjs`, `fixed` and `flat` |
| The colors of iron and bone | `draw.mjs`, the `material/` lines |
| Which parts a weapon has, where the hand takes it | `parts.mjs` |
| How it sits in a hand, on the ground, in a frame | `models/item/<weapon>.json`, `display` (no redraw) |

The Coulter, Ploughshare and Tine use the 64 by 64 field of `great_blade.mjs`. `draw.mjs` writes each head with
drawings for all three families, and the common long handle for both long fittings. A new
blade uses the same joint. The five forms lie side by side on a 320 by 64 strip. The handle
sets the field size and its grip marks the upper hand. `slotted` gives the small icon.
The back of the blade is the upper left side of its picture. The game takes the outermost
painted corners along that side to find where it drags. Each form has its own outline.

How a weapon is held in the third person is `models/item/held_weapon.json`, for all that don't say
otherwise in their own model. A kind that is longer than others has a `held_size` in its `weapon_type`. A
weapon's size (see the mod's README) multiplies it.

## The files the game reads

Under `assets/<pack>/weapon_looks/<item>/` for a part on that weapon, such as `hammer`, or
`weapon_looks/part/` for a part that looks the same on every weapon. The weapon's own folder is
looked at first. `<pack>` is the part's, so a resource pack can draw a data pack's part, or redraw
ours. In both, a folder with the name of a material's family is looked at before: a blade of bone on
a sword is `sword/bone/<part>.png`, then `sword/<part>.png`, `part/bone/<part>.png` and
`part/<part>.png`. All files of a part come from the folder where its picture is. Blades in `part/` have to be drawn for the same place where they meet the handle; a handle that
is longer or shorter says so in `blade_offset`. Blade and handle each take their own material's color.

- `<part>.png`: 32 by 32 for all forms, or 160 by 32 with the five forms side by side, the grip at the lower left and the tip at the upper right. A gray pixel
  takes the material's color by its brightness (40, 90, 140, 190, 240 from dark to light; 115 is a
  fleck such as rust). The same grays with their green at 0, such as `#8C008C`, are light: they take
  the material's light from its rim to its white heart, and shine in the dark. Any other color stays. Every pixel is solid or empty.
- `<part>_icon.png`: 16 by 16, or 80 by 16, for the smallest inventory size (GUI scale 1).
- `<part>_depth.png` gives thickness as gray, normally 32 per pixel (1 to 7 pixels).
  With `"deep": true` in the JSON that supplies the grip, use 16 per pixel (1 to 15)
  for **all** layers of that weapon. For example, gray 192 gives 12 pixels. A missing
  map and the small icon both give 2. Keep the diagonal from lower left to upper right
  for the grip, the striking edge and Combat's length measurement.
- `<handle>.json`, optional: `{"grip": [x, y], "blade_offset": [dx, dy]}` in pixels.
- `growth/<part>.png` (and `_icon`, `_depth`), optional, for blades and handles: the forms side by side (before, they were the tiers), what lies under
  the part above and what lies over it below. A 32-pixel blade without one takes the blank's.
- `named/<name>.png` (and `_icon`, `_depth`), optional: on top of a named weapon.

A part without a picture shows as `missing_blade` or `missing_handle`, of the weapon's folder, of
`part/` or else the sword's. A material needs no file: the
`color` in its data is enough, and `light` there for magic that isn't purple.
`weapon_looks/material/<name>.json` with `color`, `fleck` and `light` overrides them.

The first drafts, with the other direction ("Grave Goods", flat pictures), are in commit
`0a7cab4`, under `mods/weapons/art/looks`.
