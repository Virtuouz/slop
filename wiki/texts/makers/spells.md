title: Spells
state: work
issues: 365, 369

A spell of [Slop Magic](/mods/magic/) is a file made of actions that can be put inside each other. This one blows enemies in front of the caster back and makes them bleed:

{{example mods/magic/src/gametest/resources/data/mypack/slop_magic/spell/grave_wind.json}}

Its sigil is one line from the first point to the last. Points go from -1 to 1, to the right and down. Repeat the first point at the end to make a loop that players can start anywhere. The order still sets the direction.

{{example mods/magic/src/gametest/resources/data/mypack/slop_magic/sigil/wind.json}}

The files are in `data/<namespace>/slop_magic/spell/` and `data/<namespace>/slop_magic/sigil/`. Try a spell with `/slopmagic cast`.

- `kind`: `damage`, `control`, `utility` or `buff`.
- `cooldown`: Seconds until it can be cast again.
- `charge`: Seconds a staff takes to charge it.
- `grows`: What a stronger cast has more of: `damage`, `time`, `range`, `size` or `toughness`.
- `aim`: How far away a place on the ground can be aimed at. Without it the spell acts where the caster stands.

### Shapes
A spell can set `painters` beside `color`. For example, `"painters": {"bolt":"slop_magic:spike","wall":"slop_magic:embedded"}` makes a bolt look like a nail that sticks into a wall. An action still works if its painter is missing. The [list of painters](https://github.com/Virtuouz/slop/tree/main/mods/magic#choosing-shapes) gives the keys and defaults.

Use `"texture":"mypack:rust"` to paint the nail with `assets/mypack/textures/spell/rust.png` in the player's resource pack. Follow the layout of `slop_magic:iron`, 32 by 64 pixels, with a white pixel at the top left. Omitting `texture` keeps each painter's usual sheet.

### Actions
- `slop_magic:bolt`, `slop_magic:bite` and `slop_magic:area` find targets for their actions.
- An area can warn for `delay` seconds and repeat `every` few seconds. Use `open_sky` to keep it out of buildings. Such a spell stays in the hand where there is a roof.
- A killing `hurt` can shorten the rest to `rest_after_kill` seconds.
- `slop_magic:candle` charges until something strikes it. `slop_magic:beam` follows the caster's aim.
- `slop_magic:hurt`, `slop_magic:throw` and `slop_magic:hold` need such a target. Damage is given in `blows`.
- `slop_magic:effect` runs any action of a [weapon effect](/gear/).
- `slop_magic:slide`, `slop_magic:grant`, `slop_magic:fence` and `slop_magic:skin` are for the caster.

A file with a mistake is left out, and the server's log says what is wrong. Actions can be four deep, a spell can have 24, and one can reach 64 creatures at once.

### Mods
Mods can add client painters with `SpellPainters.register` and `SpellPainters.registerWand`. Mods in Java can add actions with `SpellActions.register` and cast any spell with `Spells.cast`. The [README](https://github.com/Virtuouz/slop/tree/main/mods/magic#for-mods) has an example.
