# Tier looks

Every tier from Leather up has its own model. This guide says what the files are called, how bones
are named, how to add a look, and what each of the seven families must look like.

Adding a look needs no Java: the game finds it by its files. Players without GeckoLib or without
the mod see the vanilla mob, at the size the server gives it, with the tier particles.

**Tier looks are on for everyone with GeckoLib.** A player can set `tier_looks` to `false` in
`config/slop_mob_affixes_client.json` and restart the game. While it is off,
bosses keep their GeckoLib models and every other mob is vanilla. `glow_distance` in the same file
is how far a tier look's glow is drawn (default 32 blocks, times the mob's size), and
`detail_distance` how far its small detail is (default 16 blocks, also times the size). Beyond
`look_distance` (default 48 blocks, also times the size) mobs from Leather to Diamond are drawn as
vanilla ones, unless they are in the middle of an ability.

A titled boss keeps its boss model even with the setting on, until a finished look is made for
exactly its mob and tier. A finished Netherite or Nether Star look then replaces the boss model
for everyone with GeckoLib, with the setting on or off. A settings file with `"placeholder": true`
is not finished: leave the line out of a real look.

## Look names

A look is `<mob>_<tier>`.

- `<mob>`: `creeper`, `zombie`, `skeleton`, `spider`, `enderman`, `witch` or `evoker`
- `<tier>`: `leather`, `gold`, `iron`, `diamond`, `netherite` or `nether_star`

Such as `creeper_leather` or `zombie_nether_star`. The boss tiers use the same pattern: the files
are named after the look, not the title (`creeper_netherite`, not `walking_cataclysm_netherite`).
Mobs without a tier have no look and stay vanilla. Other mobs, including cave spiders, husks and
strays, have none either.

A look that doesn't exist yet falls back to the next lower one of the same mob, and at the end to
today's boss model:

| Mob | Last fallback |
| --- | --- |
| creeper | `walking_cataclysm` |
| zombie | `gravelord` |
| skeleton | `bone_sovereign` |
| spider | `silk_tyrant` |
| enderman | `void_herald` |
| witch | `hexmother` |
| evoker | `archsummoner` |

Below boss tier that fallback is drawn without its glow. A titled boss never falls back: it has its
boss model until its own look is finished.

## Files

All under `src/main/resources/assets/slop_mob_affixes/`. A look **exists** when its settings file
and its model exist.

| File | What it is |
| --- | --- |
| `looks/<mob>/<look>.json` | Settings, see below |
| `geo/look/<mob>/<look>.geo.json` | Model (GeckoLib, geometry 1.12.0) |
| `textures/entity/look/<mob>/<look>.png` | Texture |
| `textures/entity/look/<mob>/<look>_glowmask.png` | Glowing pixels. Always ship one, empty if nothing glows |
| `animations/look/<mob>/<look>.animation.json` | Animations. Optional if a lower look has them all |

The editable Blockbench file is `art/looks/<mob>/<look>.bbmodel`. A family's script is
`art/scripts/<mob>_tiers.mjs`: one shared body, and each tier built on the one before.

## Adding a look, step by step

1. Read the family's page below, and look at `tier_outlines.png`.
2. Write `art/scripts/<mob>_tiers.mjs`. `creeper_tiers.mjs` shows the shape: a function that
   builds the model for a tier, and one call of `finishLook(model, { look, settings })` for each.
   The `netherite` and `nether_star` creepers are the bosses, made by `creeper_bosses.mjs`.
3. Keep the bone names of the boss model. A script that starts from a boss script, which writes
   left and right the other way round, passes `swapped: true`.
4. Give Leather all of `idle`, `walk`, `attack`, `hurt`, `death`, and an animation for each ability
   with its second in `strikes`. Higher tiers only add what they do differently.
5. From Iron up, give each move a warning in stages. Add the states the family needs (see the table
   of animations), and the bones for held things.
6. Run `cd art/scripts && ./install.sh <mob>_tiers`. It writes the settings, model, textures,
   animations and `.bbmodel` files where they belong, and a preview `out/<look>.sheet.png`, which
   leaves out the parts that only show now and then.
7. Look at it in the real game, day and night, at 20 blocks:
   `./gradlew :testbed:runBossShots -Pshots='...'` with `affix spawn <mob> <tier>`. The server
   gives each tier its size by itself.

Once a model has been edited by hand in Blockbench, don't run its script again.

## Putting in a boss pair

1. Files: `art/scripts/<mob>_bosses.mjs` (the two shapes and their settings, ending in `writeLook`), its
   animations beside it, both on `boss_kit.mjs`; `creeper_bosses.mjs` shows it. `./install.sh <mob>_bosses`.
2. A finished settings file (no `placeholder`) replaces the old boss model whatever `tier_looks` says.
3. Bones: those of the old boss model, under `body`, `torso`, `neck`, `look`, `head`; `warn_*` parts for
   warnings; each leg with a `_lower` and a `_foot` child. Never key `look`, or a jaw that hangs still.
4. Strikes: `strikes` in the settings holds the second the config says (`<move>_windup_seconds`). Put the
   blow's keyframe exactly there, and don't shift it to make up for display delay.
5. A sheet shows day and night from front, side, back and a corner with a player beside it; each move
   building up, striking and after; strips of standing still and walking.
6. For pictures: an invulnerable mob can't be targeted, so a boss only strolls after it. With a player or a
   mob it can target in range it fights from where it is. Film a walk by moving it with `tp` every tick, and
   test that it walks with a game test (`GiantsGameTest`).

## Footsteps, camera shake and arriving

- **Footsteps.** Give a walk the times its feet come down, `walk.steps = [0.1, 0.57]` in seconds, before
  `gecko()` writes it. On each, a client makes a low step and dust, and shakes the view within 12 blocks
  (`camera_shake` in the client settings). Loudness and shake go by the mob's scale, full from 3.5.
- **Arriving.** In the boss's `MoveSet`, override `arrivalTicks(mob)` with how long it takes (0 for a tier
  that doesn't) and `arriving(mob)` with its sounds and particles. Put `"spawn": <seconds>`, the same
  length, in the look's `strikes` and make a `spawn` animation. Meanwhile it stands still, uses no move and
  can't be hurt. This happens when it appears by itself or by `/affix spawn`, not when it is loaded again.

## Materials and helpers

All in `scripts/kit.mjs`. A material paints one face of a cube.

| Helper | For |
| --- | --- |
| `bone`, `char`, `root`, `stone` | What the boss models are made of |
| `rust`, `slag`, `bark`, `cloth`, `wax` | Worn iron, furnace waste, dead wood, fabric with a torn edge, candles and seals |
| `rim(material)` | A slightly lighter edge. **Use it on the outer parts of every look** |
| `dried(material)` | Old stains that run down |
| `eyes(material, color, positions)` | Eyes on a face; a glow of 0 makes empty pits |
| `hanging`, `chain`, `sway` | Parts and chains on their own bones, and the keys that swing them |

## Cost

Leather is common: 16% of all mobs, and GeckoLib draws every box every frame on the processor.
Every face with a glowing pixel is drawn a second time, however faint the pixel, so paint the glow
only where it is meant to be seen. The accepted looks set the limits:

| Looks | Boxes | Of which outside `_fine` bones |
| --- | --- | --- |
| Leather and Gold | 200 | 150 |
| Iron and Diamond | 300 | 200 |

These are ceilings, not goals. Put everything too small to see from 16 blocks into `_fine` bones,
and prefer one larger box with a painted texture over many small ones. Bosses are rare and may have
more.

Measured with 60 mobs, without a graphics card, so only the shares carry over: Leather spiders
(173 boxes, all within 32 blocks, their `_fine` boxes left out) took 2.8 times as long to draw a
frame as vanilla spiders. A natural mix of mobs took 1.4 times as long as vanilla.

## The step from tier to tier

| | Leather | Gold | Iron | Diamond | Netherite | Nether Star |
| --- | --- | --- | --- | --- | --- | --- |
| Feeling | It got up again | Something is off | Its body is wrong | It isn't that mob any more | It was standing there all along | You shouldn't have come here |
| Outline | Today's model | One small change | One oversized or misplaced part | A new shape | A giant with its own posture | The largest, a shape like a place: hill, grove, altar |
| Material | Today's, muted | Older, darker | Grown together with the body | Body and material can't be told apart | Weathered and heavy | Ancient |
| Blood and gore, secondary | Old stains | Dried marks | A torn place | Remains, half hidden | Where it fits the family | Where it fits the family |
| Accent color | Faint | Small | Small | Two places | Rises before attacks | Rises before attacks, strongest |
| Movement | Staggers | Stops for a moment too long | One part moves by itself | Its own way of walking | Still, then sudden | Slow and huge |

Each step must be recognized by its **outline** at 20 blocks and at night. Dark, simple shapes tell
the story and a few pale details catch the eye. Every warning before an attack must be as clear as
on today's bosses. Only our own pixels: never copy a Mojang texture, also not as the base of one.

## The seven families

The world is dark fantasy horror, and each family has its own horror. What they share is how they
unsettle: stillness, an outline that reads before any detail, and one bright, wrong thing in a dark
body, such as eyes that never blink or a mouth wider than it should be. They must stay apart. Each
one **owns a shape**, and nobody else uses it:

| Family | Owns | Never |
| --- | --- | --- |
| Creeper | Low, four legs, a hunched kiln with chimneys on its back | A cloak or a standing figure |
| Zombie | A rectangular slab on a bent back and one heavy side | Symmetry, antlers, thin limbs |
| Skeleton | Tall and narrow with wide antlers and a long neck | A heavy torso |
| Spider | Far wider than tall, many jointed legs around a pale mask | Standing upright |
| Enderman | A tall, narrow, smooth tear with frayed edges and long arms | Hardware: chains, armor, hanging things |
| Witch | A crooked cone with a hooked hood, later a grove of branches | Symmetry, iron |
| Evoker | A perfectly symmetrical upright figure under a ring, later a stepped altar | A lean, a hunch or a sudden pose |

![The outlines of all seven families at all six tiers](tier_outlines.png)

`scripts/outlines.mjs` draws that sheet, with a player for scale. It is a plan of the shapes, not
finished art: change it with a family's design if the design has to change. Heights are the vanilla
height times the size in #33; a boss's hitbox may be taller, and horns and halos may reach over it.

Also keep apart what two families could both reach for. Antlers belong to the skeleton (the witch
has crooked branches that grow from wood, never a symmetrical pair on a bare skull). Hanging things
belong to the witch (offerings) and, sparingly, to skeleton bones in antlers. Chains are the
zombie's, dragging and binding, and the evoker's, holding something up in perfect symmetry. Masks
are the spider's. A face that follows you is used by the zombie, spider and enderman, each in one
way only.

### Creeper: a burnt thing that should have fallen apart, held together by the fire inside

- **Unsettles:** the jaw hangs open and still while everything behind it burns.
- **Materials:** cracked charcoal, slag crusts, iron-dark grate, a little old bone for ribs.
- **Colors:** soot `#322e2f`, ash `#6e6866`, iron `#34323a`. **Accent:** ember orange `#ff861e`,
  small and deliberate, never all over the hide.
- **Outline:** Leather today's model; Gold sunken between the ribs with an ash stub; Iron a slag
  crust on one side that pulls it crooked; Diamond four thick uneven legs, a grate and broken
  chimneys; Netherite a low crawling furnace, head hung between the shoulders; Nether Star a
  burnt-out mountain with a jaw as wide as a gate.
- **Movement:** limps; stops as if it had gone out; the crust side drags; a heavy, uneven crawl;
  stillness, then the head swings.
- **Warnings:** the mouth, then the ribs, then the chimneys one by one.
- **Fuse:** fire climbs from the core to the jaw.
- **Tracking:** none. The head stays where the body put it.

### Zombie: a buried warrior who is still being punished, and carries his own grave

- **Unsettles:** he keeps his face turned to you while the body labors on.
- **Materials:** rusted plate, gravestone, coffin boards, nails, loose chains, grave soil and roots.
- **Colors:** rust `#763e22`, iron `#484240`, stone `#6a6a66`, soil `#3a2e24`. **Accent:** grave
  green `#7ed368`, in the eyes and the grave only.
- **Outline:** Leather a small slab on the back; Gold roots and tightened chains; Iron bent under a
  full gravestone, one swollen arm; Diamond several coffins and armors chained into one; Netherite a
  knight on knees and one fist under a tomb; Nether Star a burial hill with crosses, and a small
  face in it.
- **Movement:** drags one leg; halts under the weight; the chain arm swings by itself; heaves
  forward on the fist.
- **Warnings:** chains pull tight one after another, then the grave light.
- **Tracking:** `head`, far to the sides (`yaw` 90), from Gold up, while the body is still.

### Skeleton: a dead king and his endless hunt

- **Unsettles:** a neck a little too long, and a head that tilts slowly while he aims.
- **Materials:** yellowed bone, antler, black funeral cloth, a rotting mantle, a bow of spine.
- **Colors:** bone `#968870`, old cloth `#1e1a20`, mantle `#4a2228`. **Accent:** cold blue
  `#78bfff`, as frost and a spark in the eyes.
- **Outline:** Leather antlers and torn mantle; Gold cloth hung from the antlers over the face; Iron
  armor of ribs, a longer deer skull, small folded arms; Diamond half stag on long bent legs, the
  head low; Netherite a crowned stag-king; Nether Star a vast skull with antlers like a dead forest.
- **Movement:** light and upright; pauses mid-step like a stalking animal; only the hanging bones
  move; stands perfectly still to draw.
- **Warnings:** the bones in the antlers lift and light up, one side and then the other.
- **Tracking:** none while idle; the slow head tilt belongs in `draw_bow` and the aimed moves.

### Spider: something that wears a face to be let in

- **Unsettles:** the mask never moves, whatever the body does.
- **Materials:** pale chitin, porcelain mask, silk, shroud, small cocoons.
- **Colors:** chitin `#8a8478`, silk `#c8c4b8`, shadow `#2a2428`. **Accent:** sickly white
  `#e8ecd8`: the mask, and eyes behind its holes.
- **Outline:** Leather a mask-like face; Gold the mask clearer, tied on with silk; Iron cracked, with
  finger-like front legs and body-shaped cocoons; Diamond a swollen shrouded body with several
  masks; Netherite a matriarch under a torn bridal veil; Nether Star a walking nest of faces around
  a round mouth.
- **Movement:** the legs scuttle while the mask stays level; a single leg feels ahead; the abdomen
  heaves by itself.
- **Warnings:** the other masks turn or light one by one; the mouth opens last.
- **Tracking:** `tracking.bone` a `mask` bone, so the mask faces you while the body does not.

### Enderman: a hole in the world in the shape of a person

- **Unsettles:** it watches you, too tall and too still, from where it wasn't a moment ago.
- **Materials:** flat darkness, ragged shroud, black glass, a night sky seen through holes.
- **Colors:** void `#121018`, shroud `#221c2c`, glass `#3a3450`. **Accent:** violet `#a45cff`, as a
  crack or far stars; pale eyes `#dcd6f0`.
- **Outline:** Leather split face and claws; Gold a thin dark line and small eyes in the shroud; Iron
  gaps in the body, arms to the ground, a floating shroud; Diamond no face, frayed outline, a second
  shadow behind; Netherite a bent giant with a rift for a chest; Nether Star a tall tear in the night
  with glass splinters as a crown.
- **Movement:** no bobbing at all; glides; the shroud moves slower than the body; a second shadow
  arrives late.
- **Warnings:** splinters appear around it one at a time, then the eye or the rift opens.
- **Tracking:** an `eyes` bone, always at you, from Gold up.

### Witch: the thing people left offerings to, so that it would stay away

- **Unsettles:** a smile under the veil that is a little too wide.
- **Materials:** veil and patched cloth, bark, twigs, teeth and hair charms, straw dolls, a dim
  lantern.
- **Colors:** bark `#4a3a2c`, veil `#2e2a30`, straw `#a08a50`. **Accent:** toxic green `#78e040`, in
  the lantern and the eyes; moths pale.
- **Outline:** Leather crooked hood, charms, lantern; Gold the veil stuck to a bark face; Iron a high
  hunched back full of hooks, horns through the hood; Diamond woman and dead tree with dragging
  roots; Netherite a forest mother on root legs under a crown of branches; Nether Star a grove
  around one veiled figure.
- **Movement:** sways; the dolls turn on their own; roots drag behind; branches creak after she has
  stopped.
- **Warnings:** the hanging charms light one by one, then the lantern.
- **Tracking:** `head` in a short range (8), slowly: she notices you when you are near.

### Evoker: faith that went too far

- **Unsettles:** complete calm, whatever is done to the body.
- **Materials:** ragged vestments, blackened gilding, iron halo, chains, a chained book, scripture
  strips, candles.
- **Colors:** black cloth `#1c1820`, old gilt `#8a6c30`, iron `#3c3840`. **Accent:** blood red
  `#b01c20`, in the marks, the book and the candles.
- **Outline:** Leather thin halo and closed book; Gold the halo low on the skull; Iron arms held up
  by chains, a halo of nails; Diamond vestments grown into pages, extra hands, a heavy halo;
  Netherite a saint's statue with a broken wheel and many arms; Nether Star a walking altar with a
  huge serene face.
- **Movement:** glides without swinging arms; hands turn pages by themselves; the body never
  flinches, so `hurt` barely moves it.
- **Warnings:** candles come alight from the outside in; the eyes open last.
- **Tracking:** none. It doesn't need to look.

**Animations are shared down the ladder.** The game looks for an animation in the look's own file,
then in every lower look of the same mob, then in the boss file of the family. So a higher tier only
needs the animations it changes, and a boss look can play every move before it has its own version.
This only works if the bones keep their names.

## Settings file

Every field is optional, but the file must be there.

```json
{
  "size": 1.25,
  "shadow": 0.6,
  "strikes": { "cinder_spit": 1.0, "cinder_dash": 1.5 },
  "warnings": {
    "cinder_spit": [["vent_left"], ["vent_right"], ["mouth_glow"]],
    "fuse": [["rib_glow_low"], ["rib_glow_high"]]
  },
  "parts": {
    "charged": { "show": ["charge_arcs"] },
    "second_fuse_used": { "hide": ["core_shell"], "show": ["core_cracked"] }
  },
  "tracking": { "bone": "look", "range": 16, "yaw": 70, "pitch": 40 }
}
```

Animations, `speeds` and `strikes` carry over to higher looks. Everything else in a settings file counts for
that look only, since each model has its own bones.

| Field | Meaning |
| --- | --- |
| `size` | The size the model is drawn at, compared to the vanilla mob: the number in the table of #33. The game scales the model by the mob's real size divided by this, so the body always fits the hitbox. 16 pixels are one block on every tier |
| `shadow` | Shadow radius in blocks at this size. Default 0.5 times `size` |
| `speeds` | The blocks per second that `walk`, `run`, `climb` and loops that go somewhere, such as `sightless_walk`, were made for, at this look's size, such as `{ "walk": 1.9, "run": 8.75 }`. The animation then plays at the mob's real speed divided by this, from half to twice as fast. Without it, it plays as made. Carries over to higher looks that name no speed of their own. `PlantedFeetTest` plays the walks of the bosses over ground that passes at this speed, and fails if a foot slides or sinks |
| `strikes` | The second at which each move strikes in the animation. Needed for every ability animation. The boss moves are known already, so only list one if a look times it differently |
| `warnings` | For each move, groups of bones that come on one after another over its wind-up. The key `default` is for moves not listed, and `fuse` for a swelling creeper. Bones listed here are hidden at all other times |
| `parts` | Bones to `show` or `hide` while something is true, see below. A bone that is shown by a condition is hidden without it |
| `hurt` | `{ "to_end": true }` plays the reaction to a hit to its end, not only during the red flash. `loops` names the server's loops it may interrupt. On a walk it is added to the steps, and `steady` and `planted` name the bones it leaves alone then. See [docs/animation.md](../../../docs/animation.md#long-deaths-and-staggers) |
| `death` | `{ "red_ticks": 10 }` ends the red of a dying body after so many ticks. Without it, it stays red |
| `own_recovery` | Moves that go on at the speed they were made for after the strike, such as `["ember_spit"]`. Without it, a longer warning slows down the whole animation |
| `tracking` | The bone turns smoothly towards the nearest player while the mob is idle, and not while it attacks. Leave it out for the plain vanilla head turn |

Conditions for `parts`: `charged`, `angry`, `drawing` (a bow), `drinking`, `casting`, `climbing`,
`carrying` (an enderman's block), `baby`, `burning`, `holding_<item>` (in either hand),
`playing_<start>` (the server plays or loops an animation whose name starts so, such as
`playing_cocoon` for a weak state that shows `shell` and `wrap` bones), and any mark the server sets with
`MobLooks.mark(mob, "name", true)`, such as a plate that broke off. A mark that passes, such as
`burnt_out` while a spent creeper can't relight, is set to `false` again by the server. A mark can
show and hide bones and play an animation of its own name:

```java
MobLooks.mark(creeper, "burnt_out", true); // and false when the burnout ends
```

```json
"parts": { "burnt_out": { "show": ["dead_coals"], "hide": ["core"] } }
```

A model can have its own version of a held item, such as the skeleton's bow of spine:

```json
"parts": { "holding_bow": { "show": ["bow"] } }
```

The `bow` bones then show only while the mob holds a bow, and the game doesn't draw the bow item
itself. With a sword or nothing they are gone, and the sword is drawn at `item_right` or
`item_left` as usual. Items of other mods are written `holding_<mod>:<item>`.

## Bone names

- `snake_case`, and `_left` and `_right` are the **mob's own** sides. Models face -Z, so +X is its
  right. (The old boss scripts write them the other way round and swap them while exporting. The
  names that count are the ones in the `.geo.json`.)
- **Keep the bone names of the family's boss model** in `geo/entity/<title>.geo.json`, with the same
  parents. Add bones freely, but don't rename or remove one that an animation moves.
- `root` is the only bone without a parent.
- `look` turns with the mob's head. Put `head` inside it and **never keyframe `look`**. The bone
  named in `tracking` must not be keyframed either: give it a child for animations.
- `item_right`, `item_left`: empty bones at the grip. The held item is drawn there, as in a hand
  that hangs down. Every family that can hold something needs `item_right` (and `item_left` for the
  off hand).
- `banner`: empty bone on the back, where a raid captain's banner is drawn. It is at the lower part of
  the cloth, the pole standing up from it. Without the bone the banner isn't drawn.
- `carried_block`: empty bone at the middle of the enderman's carried block.
- A bone whose name ends in `_fine` holds small boxes that aren't drawn beyond `detail_distance`.
  Don't animate it, and don't put anything into it that the outline needs.
- A bone that `warnings` or `parts` hides takes its children with it. Glowing warning parts are
  their own thin cubes over the surface, painted in the glowmask.

For the creeper, these are the bones every look has, with their parents:

`root`, `body` < root, `torso` < body, `core` < torso, `neck` < torso, `look` < neck,
`head` < look, `jaw_left` and `jaw_right` < head, `leg_front_left` < root,
`leg_front_left_lower` < leg_front_left, and the same for `leg_front_right`, `leg_back_left` and
`leg_back_right`.

## Animations

Looped unless said otherwise. A missing one is simply not played.

| Name | When |
| --- | --- |
| `idle`, `walk` | Standing and moving |
| `run` | Instead of `walk` while the mob is angry (see `angry`) |
| `attack` | Once, with every vanilla arm swing or bite |
| `hurt` | Once, when damaged |
| `death` | Once, holding the last frame |
| the ability or move name | Once, with its strike at the second in `strikes` |
| `draw_bow` | Held on the last frame while the bow is drawn. About 1 s |
| `ride` | While it sits on a mount. Plays on top, so give it the legs only |
| `drink` | A witch drinking |
| `cast` | An evoker casting |
| `climb` | A spider on a wall. Follows the speed if `speeds` names it |
| `angry` | An enderman that was provoked, or a mob that is after someone. Plays on top |
| `carry` | An enderman holding a block. Plays on top, but not during an ability |
| `swell` | A creeper's fuse: its start is at rest and its end the blast. It shows how far the creeper has swelled, so it runs back when the fuse is called off. Plays on top |
| a mark's name | While the server's mark is set. Plays on top |

The server can play any animation listed in `strikes` with `BossPoses.play(mob, name, ticks)`,
such as a boss's arrival (`spawn`), and `warnings` work for it too.

The game itself does the creeper's swelling and white flashing (timed to the real fuse, also for
Unstable), the blue shell of a charged creeper, the red flash when hurt, flames, shaking while
freezing or drowning, and half size for babies.
