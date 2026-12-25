title: Movesets
state: done
issues: 63, 131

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
| `block` | How far around it blocks, and which part of a hit |

The light combo has to do as much damage over time as single swings, so that a moveset never makes a weapon stronger. The server's log warns if it doesn't.

### Which item uses it
A file `data/<pack>/slop_combat/weapon/<name>.json` names the items, or what their speed and damage have to be.

{{example mods/combat/src/main/resources/data/slop_combat/slop_combat/weapon/guess_dagger.json}}

A weapon that no file names is guessed by such rules, so weapons of other mods work without any help. Files are read when the world starts.
