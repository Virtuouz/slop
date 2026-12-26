title: Movesets
state: done
issues: 63, 131, 359

What a weapon does when you swing it is a data file. A pack can change it, or give one to the weapons of another mod.

{{diagram swings}}

This is the sword's, from `data/slop_combat/slop_combat/moveset/sword.json`:

{{example mods/combat/src/main/resources/data/slop_combat/slop_combat/moveset/sword.json}}

| Field | What it says |
|---|---|
| `light` | The attacks of the combo, one after another |
| `heavy` | The heavy attack |
| `shape` | Where it hits: an `arc`, a `line` or a `circle`, in blocks and degrees |
| `hit_at` | When it hits, as a part of its duration |
| `duration` | How long it takes, where 1 is one swing at the weapon's speed |
| `damage` | A factor on the weapon's damage |
| `stagger` | What it adds to a boss's stagger bar |
| `step` | How it carries the player, see below |
| `choices` | What the movement keys make of it, see below |
| `block` | How far around it blocks, and which part of a hit |

The light combo has to do as much damage over time as single swings, so that a moveset never makes a weapon stronger. The server's log warns if it doesn't.

### An attack that moves you
An attack can carry the player over the ground, in one movement with the swing. This light combo has two flat cuts, a whirl, and a smash from overhead, each with a small step forward. The last attack is a dash of two blocks to where the player holds the keys: ahead, back or to either side.

{{example mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat/moveset/colossus.json#light}}

| In `step` | What it says |
|---|---|
| `distance` | How far, in blocks |
| `from`, `to` | When it begins and is over: 0 is the swing's beginning, 1 its hit and 2 its end |
| `jump` | How high it leaves the ground, in blocks |
| `way` | Where to, if the player shouldn't choose: `forward`, `back`, `left` or `right` |
| `dash` | `true` for one push of the whole body, in which the legs don't walk |

Each way in `choices` changes only what it names. `usual` is the way for whoever holds no key. A step stops at walls, at enemies and at a ledge, and no effect of speed makes it longer.

### A reward for a full combo
If every attack of the light combo hits an enemy, the weapon can hit a little harder for a while. It adds up with each full combo.

{{example mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat/moveset/colossus.json#full_combo}}

Here that is 4% for each, at most five times, and all of it ends 7 seconds after the last one. The time must be longer than the whole combo takes with the weapon, or it never adds up: that is all `duration`s together, divided by the attack speed.

### Which item uses it
A file `data/<pack>/slop_combat/weapon/<name>.json` names the items, or what their speed and damage have to be.

{{example mods/combat/src/main/resources/data/slop_combat/slop_combat/weapon/guess_dagger.json}}

A weapon that no file names is guessed by such rules, so weapons of other mods work without any help. Files are read when the world starts.
