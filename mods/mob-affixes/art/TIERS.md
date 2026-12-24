# Tier looks

Every tier from Leather up has its own model. This guide says what the files are called, how bones
are named, how to add a look, and what each of the seven families must look like.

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

Below boss tier that fallback is drawn without its glow.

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

| Field | Meaning |
| --- | --- |
| `size` | The size the model is drawn at, compared to the vanilla mob: the number in the table of #33. The game scales the model by the mob's real size divided by this, so the body always fits the hitbox. 16 pixels are one block on every tier |
| `shadow` | Shadow radius in blocks at this size. Default 0.5 times `size` |
| `strikes` | The second at which each move strikes in the animation. Needed for every ability animation. The boss moves are known already, so only list one if a look times it differently |
| `warnings` | For each move, groups of bones that come on one after another over its wind-up. The key `default` is for moves not listed, and `fuse` for a swelling creeper. Bones listed here are hidden at all other times |
| `parts` | Bones to `show` or `hide` while something is true, see below. A bone that is shown by a condition is hidden without it |
| `tracking` | The bone turns smoothly towards the nearest player while the mob is idle, and not while it attacks. Leave it out for the plain vanilla head turn |

Conditions for `parts`: `charged`, `angry`, `drawing` (a bow), `drinking`, `casting`, `climbing`,
`carrying` (an enderman's block), `baby`, `burning`, and any mark the server sets with
`MobLooks.mark(mob, "name", true)`, such as a plate that broke off.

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
- `carried_block`: empty bone at the middle of the enderman's carried block.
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
| `attack` | Once, with every vanilla arm swing or bite |
| `hurt` | Once, when damaged |
| `death` | Once, holding the last frame |
| the ability or move name | Once, with its strike at the second in `strikes` |
| `draw_bow` | Held on the last frame while the bow is drawn. About 1 s |
| `drink` | A witch drinking |
| `cast` | An evoker casting |
| `climb` | A spider on a wall |
| `angry` | An enderman that was provoked, or a mob that is after someone. Plays on top |
| `carry` | An enderman holding a block. Plays on top |
| `swell` | A creeper's fuse, stretched to last exactly the real fuse. Plays on top |
| a mark's name | While the server's mark is set. Plays on top |

The game itself does the creeper's swelling and white flashing (timed to the real fuse, also for
Unstable), the blue shell of a charged creeper, the red flash when hurt, flames, shaking while
freezing or drowning, and half size for babies.
