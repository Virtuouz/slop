# Possession

A caster takes over a player's body. For a few seconds it attacks the others as a mob would, while
its owner looks through its eyes and can't act. The group decides: hold out, or kill them. Nothing
in a world does it yet but the command; Bula will be the first.

## Command

For operators.

`/slop_bosses possess <player> [seconds] [alone]`

Without a caster only the time ends it. `alone` does it also to someone who has nobody near, to try
it out by yourself.

## The rules

- **Health is shared.** What hits the body hits the player: armor, enchantments, effects, a totem
  and death are all as usual. Drops fall where the body fell, `keepInventory` holds, and the death
  message says who possessed them.
- **Killed means dead.** Players can kill the body also with PvP off, or in a team without
  friendly fire. It hits back under the same rules as any mob.
- **Only the time ends it,** 8 seconds by default. It also ends when the caster dies or is gone.
- **Nobody is taken who fights alone:** another player, alive, not building or spectating and not
  held, has to be within 32 blocks.
- Afterwards the player is safe from it for 20 seconds.

## What the body does

It goes for the nearest free player within 24 blocks, preferring those it can see, at the player's
own walking speed, so a sprint gets away. Before a blow it **raises the weapon** (0.7 seconds) and
for the last 0.3 it **stops turning**: step aside or behind. The blow hits every free player in an
arc of 100 degrees and 3 blocks. It does the weapon's damage with its enchantments, as a mob does,
so the difficulty scales it. The weapon wears once a blow. With Slop Combat you can roll or block
it as any other attack.

It only ever swings: a bow or a potion in the hand is swung like a stick. It uses nothing up,
places and breaks nothing, picks nothing up, opens no doors and takes no portal. With nobody in
reach it stands.

It wears the player's skin, armor, trims and hands. What marks it: a pallor with dark veins, eyes
and strings in the caster's color up to a wooden cross that nobody holds, a hanging head, and the
name "Possessed ...". Nothing flashes. The possessed player sees a still rim, strings and the time
that is left.

## Meanwhile

The player's own self is set aside at the body's place: not drawn, not to be hit, aimed at, pushed
or splashed, and it triggers nothing. Every input is refused by the server: walking, hitting,
using, dropping, the inventory, other mods' messages, and commands unless they are an operator's.
Talking works. Hunger, effects and regeneration go on; fire, air and falling are the body's, and
come back with it. Open menus close, riding, sleeping, gliding and using an item end.

`/tp` takes the body along. A change of dimension or game mode ends it. `/kill` on the player
kills them; removing the body, as `/kill @e[type=slop_bosses:puppet]` does, only frees them.
Leaving the game or stopping the server frees them first, and the body is never saved. If it
stands in lava, fire, a wall or high in the air when the time is up, the player is left where the
body last stood safely.

Not there while possessed: Thorns on what they wear, and looks that other mods add to players but
not to mobs.

## For developers

```java
PossessionType type = PossessionTypes.get(SlopBosses.id("default")).withColor(0xC03020);
Possessions.Result result = Possessions.possess(player, caster, type);
if (result == Possessions.Result.ALONE) {
    // Use something else, such as a longer binding spell.
}
```

`Possessions.isPossessed(player)`, `release(player)` and `puppetOf(player)` do as named. An attack
that only goes through players misses a possessed one: hit `Possessions.body(player)` instead.
A boss's `fight().picks(...)` and its targeting already leave them out.

A data pack adds `data/<namespace>/possession/<name>.json`. Each setting may be left out; see
[`default.json`](src/main/resources/data/slop_bosses/possession/default.json). A file with
a mistake is left out whole, and the log says why.

| Setting | Meaning |
| --- | --- |
| `seconds` | How long it lasts |
| `protection_seconds` | How long afterwards they can't be possessed |
| `company_radius` | Somebody free has to be this near |
| `hunt_radius` | How far the body looks for someone |
| `speed` | Its speed, where 1 is the player's walk |
| `reach`, `arc` | How far and how wide its blow goes |
| `windup_ticks`, `lock_ticks` | How long the weapon is raised, and for how much of that at the end it no longer turns |
| `rest_ticks` | At least so long between a blow and the next raise; slow weapons take longer |
| `damage` | A factor on the weapon's damage |
| `color` | Eyes and strings, such as `"#6fe0b0"` |

Which damage still reaches the player's own self (what comes from inside: hunger, poison, wither,
`/kill`, the world border, an ender pearl's fall) is the damage type tag
`slop_bosses:reaches_possessed`.
