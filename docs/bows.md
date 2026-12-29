# Bows, shape by shape

Every bow is limbs on a grip. The limbs are the core: their shape says how the bow plays, their
material how strong it is. Smithing changes the metal within its upgrade line and keeps the shape. The two plain shapes can be crafted, all others
are only found. The looks are those of `mods/weapons/art/bow_sheets.mjs` (#448).

## The budget

A bow does about 70 % of the damage of a sword of the same material, because it does it from afar.
Measured in iron over ten seconds on one target, from a ready bow, as `BowGameTest` does it:

| | Budget |
|---|---:|
| Iron sword, every hit | 96 |
| Bow, held four ticks past full draw every time | 54 to 70 |
| Bow, every release perfect | at most 96 |

Beyond 20 blocks an arrow has lost speed, and held shots of the slower shapes fall to 45. A shape may move damage around inside the budget, to one distance, one kind of target or one moment.
What it gives besides, such as a slow, it pays for with damage. Other materials scale all of this alike.

## The shapes

"Draw" is ticks to a full draw in iron. "Hit" is the damage of a full draw before the game rounds it
up. The last two columns are ten seconds in iron, held and perfect.

| Shape | What it does | Pro | Con | Draw | Hit | Held | Perfect |
|---|---|---|---|---:|---:|---:|---:|
| **Short Bow** (crafted) | Quick, plain shots | Ready first, weak shots still count | Drops early, nothing special | 16 | 6.5 | 63 | 88 |
| **Longbow** (crafted) | Hits harder the further it flies: from 10 blocks on, up to 20 % at 30 | Flat, fast arrow, the hardest plain hit | Let go early it is worth nothing. Slow when something stands before you | 25 | 9 to 10.8 | 54 near, 64 at 28 | 77 near, 91 at 28 |
| **Lockjaw** | Every second hit on the same enemy closes a jaw on it: 60 % slower for 2 s, half as long on bosses | Holds one enemy at a distance | 12 % less damage, and another target starts the count again | 16 | 5.7 | 54 | 77 |
| Black Horn | The first draw after a roll takes 12 ticks | Shoot out of every dodge | Slower than the short bow without a roll. Needs Slop Combat | 18 | 6.6 | 56 | 80 |
| Sickle | A perfect release cuts a wound: 2 damage over 3 s, one at a time | Pays for good timing | Weak without it. Does little to what has no blood | 16 | 5.3 | 54 | about 83 |
| Wishbone | The arrow splits in two just before it arrives | Hits what steps aside, or two that stand together | A slim target takes only one half | 16 | 2 × 3 | 54, one half 27 | 88, one half 44 |
| Ribcage | Three arrows in a fan, from one arrow | Close and wide, all three hit | Only one hits from about 8 blocks on | 26 | 3 × 3 | 54, one arrow 18 | 84, one arrow 28 |
| Harp | Four strings, four arrows one after another, three ticks apart | Follow the target and lay them all on it | Weak each, and you have to keep aiming | 32 | 4 × 2.9 | 60 | 88 |
| Spine | A full draw goes through three enemies in a line | Best against a crowd in a corridor | Weak against one | 28 | 8.6 | 54 each | 66 each |
| Gallows | The heaviest draw. A full one throws even large foes back | One shot decides | Slowest, and it says so to everybody | 38 | 14.5 | 56 | 80 to 85 |

All ten are in the game and their numbers are measured. Effects, gems, Punch and the bonus of Power
count once per release however many arrows it has. Several arrows of one release each do their damage to
the same target, which the game's protection after a hit would otherwise swallow.

The limbs of a shape are named `<shape>_limbs`: `short`, `jaw`, `horn`, `sickle` and `wishbone` of the
class `slop_weapons:short_bow`, `long`, `ribcage`, `harp`, `spine` and `gallows` of the class
`slop_weapons:long_bow`. Only `short_limbs` and `long_limbs` are ever crafted.

The Longbow stands and draws differently from the short bows: feet wide, the string by the ear, and
the bow pushed out. The other longbows (Ribcage, Harp, Spine, Gallows) share that stance.

## Adding a shape

Limbs are a file in `data/<pack>/slop_weapons/part/`, with these fields besides those of any part:

| Field | Meaning | Without it |
|---|---|---|
| `class` | `slop_weapons:short_bow` or `slop_weapons:long_bow` | |
| `share` | The part of the damage that it pays for what it gives | 0 |
| `speed_factor` | How fast it draws, at the same damage over time | 1 |
| `effect` | A free effect that every bow with these limbs has, such as `slop_weapons:lockjaw`. Its conditions can be `slop_weapons:full_draw` and `slop_weapons:perfect_release` | none |
| `bow.arrow_speed` | Of a full draw, in blocks a tick, up to 3.9 | 3 |
| `bow.snap` | How little an early release is worth. The drawn part to this power is the shot's strength and speed | 1 |
| `bow.far` | `from` and `to` in blocks and the `bonus` that is reached there | none |
| `bow.after_roll` | How much of the usual draw the first one after a roll takes. Rolls need Slop Combat | 1 |
| `bow.arrows` | `count` arrows from one, which share its damage. `spread` is degrees between two of them, `apart` the ticks from one to the next, and `note` a sound that rises with each | one |
| `bow.split` | The arrow becomes two halves `before` blocks from whoever is ahead, `width` blocks apart where they stand | never |
| `bow.pierces` | How many a full draw goes through before the last one it hits | 0 |
| `bow.creak` | A sound that everybody near hears twice during a draw | none |
| `bow.stance` | `short` or `long` | `short` |
| `bow.grip_x`, `bow.brace`, `bow.travel` | Where the picture has the grip, the string at rest and how many pixels it comes back | 22, 10, 16 |

The picture is `assets/<pack>/weapon_looks/<short_bow or long_bow>/<limbs>.png`: five forms side by
side, the first row unstrung, then one row for each pixel of the draw. `built` in
`mods/weapons/art/bows.mjs` draws ours, and `bow.<pack>.<limbs>` in a language file names the bow.
