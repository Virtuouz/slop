# Slop Magic

Spells from a book, cast by tracing their sigils with the mouse in the middle of a fight. There are nine
spells. The default book still has its original five. Wands and staffs are made from parts. New spells are
[data files](#a-spell-of-your-own).

For Fabric on Minecraft 1.21.1. The server and every player need it, with Slop Weapons and Fabric API. A
player without it is told what to install when joining. Slop Core 0.92.0 is required and included. It works without Slop
Combat; with it, rolls call a sigil off.

## Trying it

Choose [Force Staff](../../docs/combat-moves/staff.md) in the Combat tab for three blasts per attack and a shield on Use.
It has a fixed set of powers. The original Staff below still casts a copied spell.

```
/give @s slop_magic:wand
/give @s slop_magic:part_wand
/give @s slop_magic:staff
/give @s slop_magic:spell_book
/give @s slop_magic:spell_book[slop_magic:pages=["slop_magic:second_mouth","slop_magic:corpse_candle","slop_magic:rain_of_teeth","slop_magic:long_look"]]
```

Take the wand in the main hand and a book in the other (F). The last command gives a practice book
with all four found spells. In the world, dungeon and stronghold library chests each have a 20% chance
of a book with one of the four, equally likely. The loot table is `slop_magic:found`. None has a recipe.
With [Slop Tooltips](../tooltips/README.md), a bolt marks each wand control.
The prototype wand still comes from the creative tab or a command.
Its bolt damage comes from `bolt.damage` in `config/slop_magic.json`. On an existing server, set it to `2.5` and run `/slop reload` to adopt the new default.

| Key | What it does |
|---|---|
| Attack | Fires the ornament. The prototype shoots a bolt for 2.5 damage every 0.6 seconds |
| Use, held | Traces the sigil of the chosen spell |
| Attack, with a spell in the hand | Releases it where you look |
| G ("Next option") | Chooses the next of the book's spells. J goes back, and so does Left Alt with the mouse wheel, either way |
| K ("Reorder options") | Puts the book's spells in order. Not during a fight |

## Ornaments and handles

Craft an ornament with one amethyst shard (A) and a single material (M) throughout.
Use copper or iron ingots, diamonds, bones or lapis lazuli. Read each pattern from top to bottom.

| Ornament | Rows | Attack |
|---|---|---|
| Pronged Crystal | `MAM` / ` M ` | Fast, light bolt in a straight line |
| Taloned Orb | ` A ` / `M M` / ` M ` | Spirits sweep a short cone up to 5 blocks ahead |
| Brazier | `MAM` / `MMM` | Slow, heavy fireball that bursts within 2.5 blocks of impact |
| Halo | ` M ` / `MAM` / ` M ` | Quicker ring in every direction, only 3 blocks out |

At the [weapon workbench](../weapons/README.md#weapon-workbench), put the ornament at
the top and join it to a Wand Grip or a Gnarled Branch. The latter makes a two-handed staff.
A wand deals less damage than a staff but leaves your off hand free for a book. Each attack uses one durability point.
The first damaging hit of the whole shot counts for weapon effects and lesser spells.
The usual rules for materials, base rolls, changing handles and rerolling at an anvil apply.

To replace the head, put the finished weapon at the top and a plain ornament in the bottom
slot. Choose Ornament and Swap. The old ornament breaks. The handle keeps its own material.

A staff starts with Long Nail. Put a spell book in the bottom slot instead, choose Ornament,
pick a page and press Copy. The staff forgets its old spell and the book stays whole.
Hold Use for the time in the tooltip, aim and release. Letting go early costs nothing.
A staff needs no trace. Its spell has the same cooldown as the book's and starts at 75% strength.

## Gems

The prototype wand and spell books, including found books, start at Epic with one gem socket.
Wands made from parts and staffs have one gem socket at Epic and two at Legendary, subject to the weapon limit.
At the weapon workbench, put the wand, staff or book at the top, choose Gems and put Left-Behind Shade
at the bottom. Choose a gem socket and press Socket. The pages stay in order. The gem appears on the
cover, prototype tip or handle. Swapping parts and upgrading the material keep the gems.
Stand on solid ground with the item in your main hand. Press the Weapon ability key shown for Left-Behind Shade. Press it again to return.
Shade alone uses **2**. With one keyed effect, that effect uses **2** and Shade uses **3**.
Hold Use to charge the staff’s spell. It doesn’t take a numbered key.

The two hands share the [weapon limits](../weapons/README.md#gems). A second copy of Left-Behind Shade is inactive.
Gems must name `magic` in `slots`. Giant's Grip is for melee weapons, and bolts and spells
don't pay Blood Debt.

## Casting

1. **Hold the use key.** The view stops and the sigil appears. The pen is already at its start, and the
   bright part shows the way. You walk at 40% speed and can't sprint or jump. If the click opens a door or
   a trade, it does that instead.
2. **Trace it with the mouse.** Follow the bright line to the ring, or draw the same shape at a
   comfortable size and let go of Use when you finish. Your ink stays the spell’s color
   even away from the guide. Start the triangle (Corpse Candle) or hourglass (The Long Look) anywhere. Keep the direction
   shown and finish the loop. Letting go before you finish or rolling cancels for free. Damage doesn't.
3. **Aim and release it.** The spell waits in the hand for 4 seconds, as a small sigil below the crosshair
   in a ring that runs out. You can walk, run and roll with it. The attack key releases it.

| Result | Strength | Looks |
|---|---|---|
| Failed | nothing, 1.5 seconds of cooldown | The line turns to ash and falls apart, a hiss |
| Rough | 70% | The sigil glows dully, a low chime |
| Clean | 100% | It shines in its color with a ring, a chime |
| Flawless | 125% | It turns to gold with two rings, a chime and a bell |

A spell that nobody releases is lost, with the short cooldown. So is one whose wand or book is put away, or whose
owner dies, goes down (Slop Downed), leaves the game or changes the dimension. Being hit changes nothing.

The cooldown belongs to player and spell: other books and staffs don't change it, nor do death, leaving the game
and a restart. It goes on while the player is away, but not while the server is. The sigils in the corner show it:
one that is drawn whole is ready.

A spell that is aimed at the ground shows its place as a line there while it waits. Only the caster sees that.

## The spells

Damage counts in **blows**: one light hit of a crafted sword of the same material, 6 damage for iron. A modular weapon counts its ornament twice and its handle once. The prototype
and book count as iron (`blow` in the settings). Strength changes one thing for each spell.

| Spell | What it does | Strength changes | Cooldown |
|---|---|---|---|
| Long Nail | 3 blows, and throws an enemy up to 4 blocks back. At a wall it is 4 blows, and it hangs there for 1.5 s | Damage | 8 s |
| Shed Skin | You slide 6 blocks the way you walk. Your skin stays for 3 s, and the enemies after you go for it | How long the skin stands | 14 s |
| Forked Tongue | For 8 s your basic shots split in three, each half as strong | How long | 20 s |
| Bone Fence | A row of ribs, 5 wide and 3 high, for 6 s or 8 blows. Enemies and their shots stop there, you and your friends don't | How long, and what it takes | 22 s |
| Many Hands | After 0.6 s hands hold all enemies within 3 blocks of a place up to 16 away, for 2.5 s. They can still shoot | How long | 20 s |
| Second Mouth | Bite one target up to 3.5 blocks away for 3.5 blows. Finish a wounded foe to bite again sooner | Damage | 14 s, 3 s on a kill |
| Corpse Candle | Aim up to 10 blocks away. A blow or shot from anyone bursts it within 3 blocks for 1.5 blows, rising to 5.5 after 6 s. It goes out after 12 s | Burst damage | 18 s |
| Rain of Teeth | Aim up to 16 blocks away under open sky. After half a second of warning, teeth fall within 4 blocks for 6 s. All twelve hits add up to 7 blows | Each hit | 28 s |
| The Long Look | Aim at one enemy within 20 blocks for 4 s to burn it for 11 blows. Over half comes in the last 1.5 s | Damage | 30 s |

Second Mouth has a short sigil, Corpse Candle a middle one, Rain of Teeth and The Long Look long ones.
A friend can shoot your candle while you keep fighting. The flame burns blue at first, white at full
strength. Try Many Hands before the rain. A roof shelters those under it, even a glass one. Under a
roof the circle turns gray and the spell stays in your hand, so the Nether has no place for it.
Covering the center ends the rain.

The Long Look follows your aim. Switching targets or looking away for even a tick cools the eye.
You walk at 40% speed and can't fire the wand or trace another spell until the eye closes. Rolling,
changing either item or going down closes it early. The cooldown starts on release.

### Reading a fight

Damage is red, utility green, buffs gold and control violet. Look for the binding on a wrist or
rib, the stitches in a hide, the center of a nail head or the root of a tongue. Ivory is yours,
turquoise a friend's and scarlet an enemy's. The ring of rising hands warns before the grip closes.
Each blow opens or widens cracks in the fence. The jaws, wax and eye have bindings too.
A ring marks the candle's reach as soon as you set it down and shows where the teeth will fall.

Turning down particles removes fine details and some of the hands. **Hide Lightning Flashes** also
steadies the hands and hide, slows the tongue and candle flame, reduces flying teeth and removes the glints in the nail's cuts. Close ribs
and hides give way to the camera. Sounds are the game's.

**In groups and against bosses:**
- Spells never harm villagers, your own pets, or players where PvP is off. The four found damage spells also spare
  friends by the same rule as gems. Placed spells keep working if you put the wand away.
- Bosses, and whatever belongs to a boss's fight, take the damage. They are never thrown, held, stopped or fooled;
  what would hold them slows them for half as long.
- Damage is the caster's, and armor counts. It is no hit with a weapon and sets off nothing that waits for one, but
  a kill is a kill, also for armor. It leaves the short protection after a hit alone, so nobody's spell gets in the
  way of another's blow.
- Whatever a spell leaves in the world ends when its caster dies, leaves or changes the dimension, but not while the
  caster is only down. A player has one fence, one skin and one candle at a time. They are no blocks and are never saved.

## How a trace is judged

The judge tries the guide first. If the trace misses, it moves and scales the whole stroke to fit.
It keeps the proportions and direction. On a closed loop it also lines up the starting point.
If both checks fail on a long, shaky stroke, the judge averages nearby points and checks the
guide once more. This can rescue a rough cast only.

The trace and the sigil are laid against each other from start to end, never backwards, so that they fit as
closely as possible (dynamic time warping), and the distance left between them on average makes the grade.
The distance where they fit worst has a limit too, so a shaking hand is forgiven, but not a part left out,
a wrong order or a scribble that merely comes near everything.

Speed counts less than accuracy: a flawless trace that takes too long is a clean one, and nothing else
changes. The player's game judges at once by the same rules, to show the result without a delay. It sends the
server only the points and their times, and the server's own verdict counts.

**What the server checks.** The player's game never says how good a trace is, only which points it drew and when.
The server judges them itself, looks up spell, items and cooldown itself, and aims where it knows the player looks.
It also keeps the time: a trace that arrives sooner after its beginning than it says it took, or that no hand could
draw so fast (12 times half the sigil's width in a second), is held back until then. A cooldown starts on the
server when the spell leaves the hand.

**What it can't check:** whether a hand drew the line. A program that moves the pen well and at a human pace gets
125% every time. That is all it gains: a quarter more than a clean trace, at the same pace and with the same
cooldowns.

What a game sends is limited to 384 points and refused without a word if it makes no sense: too many points,
places far outside, time that runs backwards, a sigil that wasn't begun. Each trace that is judged costs a
cooldown or puts a spell into the hand.

## Settings

`config/slop_magic.json` on the server. `/slop reload` reads it again, and players get it within two seconds.

| Setting | Meaning | Default |
|---|---|---|
| `judging.tolerance` | **The one to try first.** Multiplies all distances: 2 forgives twice as much (0.1 to 5) | `1` |
| `judging.rough_distance`, `clean_distance`, `flawless_distance` | How far off a trace may be on average for each result, where 1 is half the sigil's width | `0.16`, `0.07`, `0.032` |
| `judging.worst_factor` | How many times as far it may be off where it fits worst | `1.8` |
| `judging.flawless_seconds_per_length` | The most time a flawless trace takes. The sigils are 3.2 to 7.8 long | `0.7` |
| `trace_seconds` | How long a sigil may take before it is judged as it is | `8` |
| `wait_seconds` | How long the spell waits in the hand | `4` |
| `fizzle_seconds` | The cooldown of a failed or lost spell | `1.5` |
| `cooldown_factor` | Multiplies all cooldowns. 0 is good for practice | `1` |
| `walk_speed` | Speed while tracing, where 1 is normal | `0.4` |
| `rough_strength`, `clean_strength`, `flawless_strength` | What the results are worth | `0.7`, `1`, `1.25` |
| `staff_strength` | Staff spell strength as a fraction of a clean trace’s strength | `0.75` |
| `blow` | The damage of one blow for the prototype and book. 6 is iron, 8 netherite | `6` |
| `bolt` | Prototype bolt (the Crystal and Brazier also use its speed and range) `damage`, `seconds` between two, `speed` and `range` in blocks | `2.5`, `0.6`, `40`, `24` |
| `staff_force` | Force Staff recoil in blocks for `first`, `second`, `third` and `beam` | `0.25`, `0.4`, `0.9`, `2.5` |
| `staff_force` | Force Staff throw distances for `push1`, `push2`, `push3` and boss nudge `boss` | `2.25`, `3.5`, `5`, `0.15` |
| `staff_force` | Force Staff boss damage multiplier `boss_damage` | `0.6` |

The server clips recoil to supported ground. After walking, the caster's client checks
the remaining path one step at a time over five ticks for a blast or ten for the beam.
Riding and airborne casters skip the slide.

`config/slop_magic_client.json` is each player's own:

| Setting | Meaning | Default |
|---|---|---|
| `sigil_size` | The sigil's width, as a part of the window's height (or width, if that is less) | `0.4` |
| `pen_speed` | Multiplies how far the mouse moves the pen | `1` |
| `settle_seconds` | How long the pen stays put after the key, while the hand comes to rest from aiming | `0.05` |
| `camera_return_seconds` | How long the view takes to follow the mouse fully again, so that the end of a stroke doesn't tear it away | `0.2` |
| `darkening` | Screen dimming during a Force Staff cast, 0–100 percent | `70` |
| `flash_and_jolt` | Flash and camera movement at release, 0–100 percent. Hide Lightning Flashes disables both | `60` |
| `camera_jolt` | Allow camera kick independently of the flash | `true` |
| `reduced_effects` | Simplify Force Staff effects and disable screen effects | `false` |

The pen follows the game's mouse sensitivity, but less than the view does, so that sigils can be traced at
both ends of that setting. Size and window change nothing about how the mouse has to move.

## A spell of your own

A spell is a file in a data pack. All are read when the world starts. A file with a mistake is skipped, and the
log says which and why. A page whose spell is gone stays in the book, but isn't shown.

This one blows enemies in front of you back and makes them bleed. `data/mypack/slop_magic/spell/grave_wind.json`:

```json
{
  "sigil": "mypack:wind",
  "kind": "control",
  "color": "#9FE3D6",
  "cooldown": 12,
  "charge": 1,
  "grows": ["damage", "range"],
  "sound": "minecraft:entity.breeze.wind_burst",
  "actions": [
    {
      "type": "slop_magic:area",
      "radius": 6,
      "angle": 100,
      "actions": [
        { "type": "slop_magic:hurt", "blows": 1 },
        { "type": "slop_magic:throw", "blocks": 3 },
        {
          "type": "slop_magic:effect",
          "effect": { "type": "slop_weapons:damage_over_time", "amount": 4, "seconds": 3 }
        }
      ]
    }
  ]
}
```

Its sigil is a line from its first point to its last, `data/mypack/slop_magic/sigil/wind.json`. Points go from -1
to 1, to the right and down. `smooth` makes a curve through them. It is also the spell's icon. Repeat the first point at the end to allow any start along the loop.

```json
{ "smooth": true, "points": [[-0.85, 0.35], [-0.5, -0.45], [0, -0.5], [0.2, 0.05], [-0.1, 0.4], [0.4, 0.55], [0.85, 0.1]] }
```

Its texts are in a resource pack: `spell.mypack.grave_wind` and `spell.mypack.grave_wind.description`.

Try it with `/slopmagic cast mypack:grave_wind 1.25 8` (strength and blow, both may be left out), or put it into a
book: `/give @s slop_magic:spell_book[slop_magic:pages=["mypack:grave_wind"]]`. `/slopmagic rest` makes all your
spells ready.

| Field | Meaning | Default |
|---|---|---|
| `sigil` | Which one is traced | |
| `kind` | `damage`, `control`, `utility` or `buff` | |
| `color` | The sigil and accents on the spell | |
| `painters` | Which shapes show it, by part of the spell | Built-in shapes |
| `texture` | Pixel sheet for the spell's painters | Each painter's own |
| `cooldown` | In seconds | |
| `charge` | Seconds a staff takes to charge it | `1` |
| `grows` | What a stronger cast has more of: `damage`, `time`, `range`, `size`, `toughness`. All numbers of that sort in the spell are multiplied, the others stay | |
| `aim` | How far away a place on the ground can be aimed at. Without it the spell acts where the caster stands | |
| `sound` | When it is released | |
| `actions` | What it does, one after the other | |

### Choosing shapes

For a bolt that looks like a nail even on a bare wall, put this beside `color` in a spell file.

```json
"painters": { "bolt": "slop_magic:spike", "wall": "slop_magic:embedded" }
```

Each key applies to the whole spell, including actions inside others. The value is a client
painter ID. Use the matching kind of painter so it receives the dimensions it expects.

| Key | When it draws | Built-in painters in `slop_magic` |
|---|---|---|
| `bolt` | Each step of a flight, also shots under a split buff | `bolt` (default), `spike`, `fang` |
| `wall` | A bolt hits a block | `embedded`, only if chosen |
| `thrown` | A target is being thrown. If it can't be, `wall` is drawn in it for a moment | `nail`, only if chosen |
| `nail`, `hands` | A hold with that `by` | `nail` or `hands`, matching the key by default |
| `warning` | An area warns and acts | `warning` (default), `summon` for a ring of hands, `rain` for falling teeth |
| `hide`, `ribs` | A skin or fence stands | `hide` or `ribs`, matching the key by default |
| `tongue` | Split shots are active | `tongue` on the wand |
| `bite` | A single close strike | `bite` |
| `candle`, `burst` | Burning and breaking | `candle`, `burst` |
| `beam` | While aiming | `beam` |

A missing painter on the client leaves that drawing out. It never changes who gets hit.

Set `"texture": "mypack:rust"` beside `painters` to use
`assets/mypack/textures/spell/rust.png` from the player's resource pack. Use the layout of the
matching sheet in `slop_magic`. The nail uses `iron`, the ribs `old_bone`, the hands `hands`, the
hide `hide` and the tongue `tongue`. The bite and rain share `maw`, the candle takes `wax` and the beam `eye`.
These sheets are 32 by 64 pixels, painted at 16 pixels per
block at rest. Transparent pixels are holes. Keep the top left pixel white for solid marks.
Run `node mods/magic/art/spells.mjs` from the repository root to draw them again.

### Actions

Some find whom or where and run the `actions` inside them. In the table, *(damage)* and the like is what the number
grows with.

| `type` | Fields |
|---|---|
| `slop_magic:bolt` | Flies ahead and strikes the first thing in its way: `speed` in blocks a second, `range` *(range)*, `thickness` of what one sees, `actions` |
| `slop_magic:area` | Everybody in a circle around the place, the nearest first: `radius` *(size)*, `angle` for a cone, `who` (`foes` for hostile mobs, `enemies` to include hostile players or `friends` including the caster), `most` at once (16), `delay` as a warning, `seconds` *(time)* and `every` to go on, `open_sky` to require an uncovered center and targets (it can't be released elsewhere), `sound`, `actions` |
| `slop_magic:bite` | First target along the line of sight within `reach` *(range)*, `actions` |
| `slop_magic:candle` | Stands for `seconds` *(time)*. At the first hit, `radius` *(size)*, `initial` and `full` blows *(damage)*, `charge` seconds to full strength |
| `slop_magic:beam` | Follows the caster for `seconds` *(time)* at a fraction `walk` of walking speed. `range` *(range)*, `blows` *(damage)* in all on one target |
| `slop_magic:hurt` | `blows` *(damage)*, `rest_after_kill`: seconds the spell rests if this kills |
| `slop_magic:throw` | `blocks` *(range)*, `at_wall`: actions if a wall stops it |
| `slop_magic:hold` | `seconds` *(time)*, `by`: `hands` or `nail`, only for looks |
| `slop_magic:effect` | `effect`: any action of [weapon effects](../weapons/README.md), such as slowing or bleeding. `$strength` is the spell's |
| `slop_magic:slide` | The caster slides over the ground: `blocks` *(range)* |
| `slop_magic:grant` | A state for `seconds` *(time)*: `state`, `amount` *(damage)*. For the caster, or for whom an `area` found. `slop_magic:split_shots` is the one there is |
| `slop_magic:fence` | `width` *(size)*, `height`, `seconds` *(time)*, `toughness` in blows *(toughness)* |
| `slop_magic:skin` | `seconds` *(time)*, `radius` in which enemies are fooled (16) *(size)* |

`hurt`, `throw` and `hold` need somebody to act on, so they go into a `bolt`, `bite` or `area`. Actions may be inside each
other four deep, a spell may have 24 of them, and one may reach at most 64 creatures at once. If a file goes beyond
that, the log says so.

## For mods

Everything is in `io.github.virtuouz.slop.magic.api`, on the server's thread. Register while the mod starts, on
both sides, since players' games read the spells too.

```java
/** Lifts the target off its feet. In a file: { "type": "mymod:lift", "speed": 0.5 } */
record Lift(double speed) implements SpellAction {
    static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("mymod", "lift");

    @Override public ResourceLocation type() { return TYPE; }
    @Override public boolean needsTarget() { return true; }
    @Override public Set<Grows> grows() { return Set.of(Grows.RANGE); }

    @Override public void run(Cast cast) {
        cast.target()
                .filter(target -> !Immovable.is(target))
                .ifPresent(target -> target.push(0, cast.grown().of(Grows.RANGE, speed), 0));
    }
}

SpellActions.register(Lift.TYPE,
        DataCodecs.number("speed", 0, 2).fieldOf("speed").xmap(Lift::new, Lift::speed));
```

- **Casting:** `Spells.cast(player, spell, source)` for everything. A `Source` says how strong it is, how much
  damage a blow is, and whether the spell has to be ready: `Source.book`, `Source.staff` or your own.
  `Spells.BEFORE` can refuse a spell, `Spells.AFTER` hears of it, `Spells.rest` says how long it still rests.
- **What goes on for a while** is a `Running`, begun with `Spells.start`. If it stands in the world, extend
  `Standing`: that brings an owner, an end, health, and the limit of one of each spell and three in all.
- **States** such as "the next hit does more": `SpellStates.register`, then ask `SpellStates.get` where it matters.
- **Who may be moved** is up to the core's `Immovable`, for players `MayMove`. Ask them before you throw anybody.
- **Damage** of all spells and shots is the kind `slop_magic:spell`. Use the action `hurt`, or the core's
  `Effects.damage` with a kind of your own. Put that kind into the tag `slop_core:without_swing` of damage types, as
  ours is: a boss that is tougher against the swings of Slop Combat then leaves spells alone. Leave it out if the
  damage rides on a swing.
- Say in `blows` what an action does to one enemy at best. The balance test adds it up.

### Drawing a spell

On the server, take a number with `SpellShape.next()` for each drawing. Send a `SpellShape` with
`show(cast)` on changes and every ten ticks for newcomers. Use the same number with zero ticks
left to end it early. Positions are in blocks, times in ticks, health a fraction. Set the target
to an entity ID to follow it, or zero for a place. The server sends to viewers within 64 blocks.

During client startup register the ID with `client.SpellPainters.register`. For example, a bolt
gets the beginning of this tick's flight as its place and the step to the end as its way.

```java
SpellPainters.register(ResourceLocation.parse("mypack:thorn"), (brush, frame) -> {
    Vec3 tip = frame.at().add(frame.shape().way().scale(frame.age()));
    brush.shaft(frame.at(), tip, 0.06, 0, frame.color());
});
```

The brush is the core's `Facets`. Use `frame.binding()` for the owner's mark, `simple()` for less
detail and `quiet()` for reduced motion. `registerWand` gives a painter the moving wand tip and
whether it is in first person. Use `frame.paint(brush, "iron")` to select a spell's sheet with
`slop_magic:iron` as the fallback. Pass a `Facets.Patch` to the brush in pixel coordinates. Put
client code in the client entrypoint only.

## What it costs

With twenty scripted casters in view, the testbed client measured whole frames at 960 × 540 on a
shared machine. No screenshots were taken during these samples. Times are in milliseconds per
frame. The last column is CPU time on the render thread alone.

| Scene | Frames | Median | Mean | Render thread |
|---|---:|---:|---:|---:|
| Idle | 182 | 22.06 | 23.15 | 9.57 |
| Bone Fence | 224 | 18.87 | 20.05 | 11.34 |
| Shed Skin | 127 | 14.43 | 17.53 | 9.90 |
| Forked Tongue, held | 381 | 13.26 | 14.37 | 9.08 |
| Idle with twenty husks | 303 | 12.33 | 13.94 | 8.24 |
| Many Hands with twenty husks | 139 | 13.72 | 14.88 | 10.29 |
| Idle, single row | 403 | 9.74 | 10.51 | 6.84 |
| Long Nail, single row | 342 | 11.14 | 12.41 | 7.53 |
| Forked Tongue, firing in a single row | 295 | 12.87 | 14.37 | 9.32 |

The first six scenes used four rows of five players. The husks stayed in place for the idle
sample and the cast of Many Hands. For the last three scenes, all twenty players stood side by
side so they could fire unobstructed. Each shooting sample covered four volleys in 85 ticks.
Compare each scene with its own idle sample. Load on the machine varied between runs.

These server and traffic measurements predate the shaped spells and describe the earlier particle version.

Twenty players side by side, all casting the same spell at the same moment and again as soon as it was over, next to
40 husks, in a game test on a busy computer. Averages over 20 seconds of the game; a tick may take 50 ms. The
server's time includes drawing:

| | Server, ms a tick | Sent to each player, KB/s |
|---|---|---|
| Nothing cast | 0.00 | 0.9 |
| Only the wand's shots | 0.07 | 3.6 |
| Long Nail | 0.03 | 2.1 |
| Shed Skin, all 20 standing all the time | 0.44 | 14.8 |
| Forked Tongue, with its shots | 0.16 | 12.0 |
| Bone Fence, all 20 standing all the time | 0.33 | 24.5 |
| Many Hands | 0.10 | 4.9 |
| All five by their cooldowns, and shots | 0.27 | 18.4 |

### Checking freehand ink

Run [freehand.shots](art/freehand.shots) with BossShots in a disposable testbed world with default
settings. It sets half pen speed and resets the client settings afterward. In `freehand_end_bone_fence`,
the whole small gate should be violet, including the side away from the guide. In
`freehand_result_bone_fence`, check for a grade and a spell waiting below the crosshair.
