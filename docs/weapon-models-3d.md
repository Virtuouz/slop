# Weapons as real models

## Implementation in #883

Weapons now reads the box format described below. See the [pack instructions](../mods/weapons/README.md#optional-box-models).
No shipped part selects it. Run the [BossShots comparison](../testbed/film/weapon_boxes.shots)
to enable the trial pack in testbed. It gives the hammer its draft size in that world.
The trial uses the existing hammer and Coulter swings and the existing slot art.

The kit writes calibration points as `[-z, -x, y]` after subtracting the grip, in blocks.
Combat's path has +Z along the weapon, +Y toward the cutting edge, +X toward the flat.
These files describe the drafts only. A combat profile also needs matching move sections
and clearance for the sweep radius. The trial installs no calibration. The flat haft's
grip file already has the corrected height of 54.1.

## Every form and family (#889)

`node mods/weapons/art/model3d/build.mjs` writes the Coulter with the long handle and the large
hammer C with the great haft in metal, bone and arcane, forms I to V, and the sheet
`build/review/889.png`. A part is one geometry file and one texture for all five forms. Bones
named `f35_form` hold what forms III to V show. Sockets, sections and so the calibration are the
same in every form. The Coulter's forms are the shipped drawings of each form, converted, so each
form has boxes of its own. The hammer's forms are modelled by hand and share most boxes.
The quad counts the build prints are counted as `BoxMesh` cuts faces, which is more than one quad
a visible face: it cuts a face around every box that touches it and at every edge of light.

## Original proposal and prototype (#873)

The following describes the prototype before its client implementation.

The owner, 2026-12-30: "I'd like to start exploring 3d models now for weapons as well instead of
pixel stacking and layering to achieve depth."

The review sheet is `build/review/weapons-3d.png` (`node mods/weapons/art/weapons3d_sheet.mjs`). It
shows the large hammer (draft C, caged relic drums) and the ultra greatsword (the Coulter, as the
game has it) as they are built today and as models, from the same cameras.

## What is wrong today

A held weapon is a flat picture, drawn corner to corner, and a second picture that says how thick
each pixel is (`WeaponLook`, `PixelMesh`, [the art README](../mods/weapons/art/README.md)). That
gives three limits:

- **No depth.** Thickness stops at 7 pixels. The large hammer, 2.5 blocks long with a head 1.75
  across, is a slab 0.44 blocks thick. From behind, which is where the player stands, it is a board.
  #869 lifts the cap, but a thicker pixel is still a column: a drum can't be round and a cage can't
  be hollow.
- **No straight line.** The picture runs along the diagonal, so every straight edge is a
  staircase, at every size.
- **One quad per run of color.** The picture's shading is the geometry, so each change of color
  starts a new box.

## What a model is

Boxes with a texture, as our bosses and mobs are. No turned boxes, no smooth meshes.

- **Space.** One unit is one texel. y runs along the weapon, from the joint at 0 (where head meets
  handle) to the tip; the handle lies below 0. x is across (a blade's back at +x, its edge at -x; a
  hammer's faces at +x and -x). z is through it. The weapon is turned into the hand as a whole, so
  straight is straight.
- **Texel size.** 32 texels a block at size 1, for every weapon. That is what the sword's pixels are
  today (37 a block) and twice a player's skin. A box is whole texels in size, so a texel is the
  same size everywhere. A weapon's size and `held_size` scale the whole model, as today.
- **Parts.** A head and a handle are models of their own, each around the joint. Any head fits any
  handle of its kind, in any family, as today: a handle ends at y 0 with the kind's joint size, and
  every head begins with a socket or collar around it.
- **Sockets.** Named points: a handle has `grip` and may have `second` (the hammer: `lead_near` and
  `lead_far`, between which the lead hand slides); a head has `tip`, and what else effects need
  (`face_front`, `bar`).
- **Families.** A folder each, as today: metal, bone and arcane have models of their own, because
  they differ in shape. Bone is ribs and vertebrae, arcane is the steel one cut apart with boxes of
  light between.
- **Materials.** Unchanged. Gray in the texture takes the material's color by its brightness, gray
  without green its light, anything else stays. The game colors a model's texture with
  `MaterialColors` as it colors a picture.
- **Forms.** A bone's name says which forms show its boxes: `f35_teeth` is there in forms III to V.
  So a form can add boxes (teeth, a runner), swap them (`f12_` and `f35_`), or only repaint (a
  texture strip per form, as today). The prototype has the plain form only.

### Files

Beside `weapon_looks`, found by the same rules (the weapon's folder before `part/`, the family's
folder first, the part's pack):

`assets/<pack>/weapon_models/<item>/[<family>/]`

- `<part>.geo.json`: the boxes, in the format of the bosses' models. Blockbench opens it, and the
  wiki's model viewer reads it.
- `<part>.png`, and `<part>_glowmask.png` for texels that shine.
- `<part>.json`: `{"texels_per_block": 32, "sockets": {...}, "sections": {...}}`.

The flat pictures stay, also for a part that has a model: `<part>.png` and `<part>_icon.png` in
`weapon_looks` are what a slot shows.

## How one is made

One small file per weapon, one command, a picture in a second:

```
node mods/weapons/art/model3d/build.mjs great_hammer
```

writes the files under `mods/weapons/art/drafts/models3d/` and `build/review/model3d-great_hammer.png`
(side, three quarters, edge on, from the point; metal, bone, arcane). Both weapons take 1.5 s.

`model3d/kit.mjs` is the kit. It uses the model class the bosses are made with
(`mods/mob-affixes/art/scripts/lib.mjs`), so packing, `geo.json` and a Blockbench file come from
there. There are two ways to make a part:

- **By hand**, for what needs depth. `model3d/great_hammer.mjs` is the example: `p.mid(y, w, h, d,
  skin('leather', stripes(3)))` is a box around the weapon's axis, `skin` paints it from the colors
  of the flat kit, by rules (a level, a lit rim, wear) or by a function of the texel's place. The
  hammer's three heads and three hafts are 210 lines.
- **From the flat drawing**, for the weapons that exist. `plate(part, shapes, {scale, deep})` lays
  a drawing of `pix.mjs` along the weapon, joins neighbours of one thickness into a box, and uses
  the drawing's own shading as the texture. `deep` says how thick a place is, so what the drawing
  only shades becomes shape. `model3d/ultra_greatsword.mjs` is the Coulter in 50 lines, in all
  three families, the same outline and length as today.

## How the game draws it

Sketched in `mods/weapons/art/drafts/models3d-java/` (not compiled, not wired in).

- `WeaponGeometry` reads a part, joins handle and head at the joint, keeps the boxes of the form,
  drops faces that another box covers, and moves the grip to the origin. Its texture is painted in
  the material's colors once per part, family, form and material and kept. If either part has no
  model, the weapon is drawn from its flat pictures as today. A model never mixes with a stack.
- `WeaponBoxes` draws it in place of the item model: a hook at the head of `ItemRenderer.render`,
  beside the one `ItemRendererMixin` has. It applies the item's display transform and draws the
  quads as a cut-out entity texture; shining texels at full light; the enchantment glint through
  the game's own buffer.
- **In the hand**, third and first person: the model. `held_weapon.json` and sizes work as before,
  less the 45 degrees of a corner-to-corner picture.
- **On the ground, in a frame, on a head**: the model, through the same hook.
- **In a slot**: the flat picture, as today. The build renders it from the model (side view, corner
  to corner, dark rim). At 32 pixels that is good enough. At 16 it is not: the drawn icons are
  better, and stay.

## What the combat engine gets

Today it reads the grip, the tip and the back of a blade from the picture's pixels
(`BladeModel.Outline`, `Edge`). With a model:

- **Length** is grip to tip, from sockets. **The outline** is the reach of the boxes along y.
- **Sections** are named in the part's file: a line of points and a radius, such as the hammer's
  `face` (through both drums, 12 texels around), `head` (the cage, for walls only) and `haft`.
- The server reads no model. The build writes the same numbers as
  `slop_combat/calibration/<id>.json` (grip at zero, weapon along +Z, blocks), so what hits is what
  is seen, from one source. The drafts have one each (`calibration.json`).
- Poses hold the weapon at `grip` and `second`, which are points now and not measured from pixels.

## What it costs to draw

Counted with the rules of `PixelMesh` for today and after dropping covered faces for the models:

| Weapon | Today | Model |
| --- | --- | --- |
| Sword, in the game | 177 pixels, 407 quads | |
| Hammer, in the game | 210 pixels, 502 quads | |
| Ultra greatsword, in the game | 781 pixels, 1077 quads | 92 boxes, 402 quads |
| Large hammer C | 381 pixels, 1165 quads | 53 boxes, 244 quads |
| Large hammer C, bone / arcane | | 75 boxes, 382 quads / 44 boxes, 208 quads |
| Ultra greatsword, bone / arcane | | 110 boxes, 474 quads / 124 boxes, 526 quads |

A model has a half to a fifth of the quads, because color is in the texture. It costs a texture
instead: the hammer's two parts are 128 by 128 and 256 by 128 texels, about 200 KB in memory, and
half of that is empty because box UV packs loosely. Kept per part and material, not per weapon, a
busy server shows a few dozen of them. Each is a draw batch of its own, as every mob's texture is.

## Against staying on flat pictures with a higher cap

| | Flat picture, cap lifted (#869) | Model |
| --- | --- | --- |
| Depth | Any thickness, but only a column per pixel: no hollow, nothing behind anything | Real: a cage with relics in it, a round drum, a bevelled edge |
| Straight edges | Staircase | Straight. Curves are still steps, one texel high |
| From behind and in first person | A board, thicker | The weapon |
| Slot at 16 pixels | Drawn for it, good | No better: keep the drawn one |
| Making a new weapon | One drawing; fast, and all tools exist | One file of boxes, about as long; or the drawing, converted |
| Forms, growth, named overlays | Exist | Forms by bone name, not built; overlays need a rule (see below) |
| Bows | 64 pictures bend the limbs as it is drawn | Would need bones and a pose: worse |
| Quads | 400 to 1200 | 200 to 550 |
| Work | None beyond #869 | The Java side, then weapon by weapon |

**Where flat pictures stay the better tool:** slot icons; bows (the draw is 64 bent pictures, and a
bow is thin anyway); arrows, gems and everything that is only ever seen in a slot; a resource pack
that wants to redraw a weapon without learning boxes. And as the fallback for every part that has
no model.

**Where the gain is small:** thin blades. The sheet shows it honestly: the Coulter as a model is
cleaner and has a real edge and back, but it is still a slab. The hammer is another weapon.

## Migration

Existing weapons, heaviest first.

1. **The Java side** (one agent, medium): `WeaponGeometry`, `WeaponBoxes`, the hook, the outline
   from sockets, tests like `WeaponLookTest`. No weapon changes until a part has a model.
2. **Ultra greatsword and hammer.** The Coulter, Ploughshare and Tine by conversion (they share
   `coulterLine`), with the long handle. The hammer's heads by hand: today's maul and grave slab,
   and the large hammer C when its size is in. The mid-size greatsword (draft A) is deferred with
   the rest of that kind.
3. **Other heads with mass**: mace, battle axe, hatchet, scythe, by hand or by conversion with a
   `deep` of their own.
4. **Blades**: sword, dagger, sickle, spear, by conversion. Least gain, so last.
5. Bows stay flat.

Old weapons and saved items keep working without any change: an item stores parts, materials,
rarity and size, never a picture. A part without a model draws as today. A weapon with one model
part and one flat part draws flat. Data packs and resource packs with only `weapon_looks` are
untouched.

Cost: the Java side is one task. A converted weapon is an hour including its three families, if its
drawing is in `pix.mjs` shapes (all of ours are). A weapon by hand is a file like the hammer's, half
a day with review. Forms II to V roughly double either.

## Not shown, not known

- Nothing ran in the game. The hook, the render type, the glint, first-person placement and frame
  times are designed, not tested. Quad counts are counts, not measurements.
- Forms II to V, growth on bone and named overlays as models. Named overlays (`named/<name>.png`)
  could stay flat pictures laid on the weapon's front, or become boxes; undecided.
- The calibration file's side axes are my reading of `Calibration` ("grip at zero, blade along +Z");
  the combat agents should confirm x and y.
- The flat draft's grip file (`drafts/great_hammer/great_haft.json`) has its height wrong, 35.36
  for 54.1. The sheet corrects it for its own pictures and leaves the file alone.

## Choices for the owner

1. **Go ahead with models at all?** Recommended: yes for weapons with mass, by the order above. The
   hammer rows of the sheet are the argument.
2. **Texel size.** 32 a block for every weapon (recommended: as fine as today's sword, and the
   large hammer gets twice the detail of its flat draft), or 16 as mobs have (chunkier, cheaper,
   and thin blades lose their edge).
3. **Existing weapons: convert or redraw?** Recommended: convert all, keep their looks, and remodel
   by hand only heads that need depth. The alternative, new designs for all, is a separate art job.
4. **Slots.** Recommended: keep drawn 16-pixel icons, take the 32-pixel picture from the model. The
   alternative is a turning 3D item in the slot, which is mud at this size.
5. **Curves.** Recommended: boxes are never turned, curves are steps of one texel. Turned boxes
   (as Minecraft allows in steps of 22.5 degrees) make smoother sweeps but break the texel grid.
6. **File format.** Recommended: the bosses' `geo.json` plus a small facts file, so one kit, one
   viewer and Blockbench serve both. The alternative is a compact format of our own.
7. **Dropped weapons.** Recommended: the model, lying. The alternative keeps the flat picture there.
