title: Attacks of bosses
state: done
issues: 319

What an attack does is code. Which attacks a boss has, when each comes and how hard it hits is a data file, which a data pack or the owner of a server can change in parts.

Bosses move onto this one by one. A made-up one shows the form:

{{example mods/bosses/src/test/resources/boss_fight/example.json}}

### Changing a boss
- **In a data pack:** `data/slop_bosses/boss_fight/<boss>.json`.
- **On one server:** `config/slop_bosses/fights/<boss>.json`. It has the last word over all packs.

Write only what you change. The rest stays as it is, also after an update. With `"replace": true` the file starts from nothing.

This gives everyone more air in the second phase, and makes the fire rarer and weaker:

{{example mods/bosses/src/test/resources/boss_fight/example_change.json}}

`/slop reload` reads the owner's files again, `/reload` those of packs. A file with a mistake is left out whole. Operators are told in the game which one and what is wrong, also when they join. `/slop_bosses attacks show <attack>` lists every number with the file it comes from.

### When an attack comes
After each attack there is a pause. Then one is drawn by weight from all that are possible, and never the same twice in a row unless nothing else is left.

| Setting | What it says |
|---|---|
| `weight` | Its chance against the others. With 0 it only comes by command, in a pair, when it is due or at a share of health |
| `from_phase`, `to_phase` | In which phases, from 1, or `"last"` |
| `range` | How near and how far the target may be, as `[2, 30]` |
| `players` | How few and how many players there may be |
| `aim` | Who it goes for: `main`, `farthest`, `other` or `all` |
| `others_between` | How many others come before it does again |
| `at_latest_after` | After so many others it is due, and nothing else begins before it |
| `considers` | What speaks for it in a situation, see below |
| `grows_to` | How many times its weight counts by the time it is due |
| `cooldown_seconds` | Cooldown after the attack ends |
| `cooldown_from` | `start` to start the cooldown when the attack begins |
| `cooldown_with` | The attack that shares this cooldown. Either attack puts both on cooldown |
| `retry_seconds` | How long it isn't tried again after it found no way to begin, 5 if left out |
| `first_after_seconds` | How long after the start of a phase it comes at the earliest |
| `first` | It goes before all others and doesn't wait for the pause |
| `never_after` | Attacks it never follows directly, whatever else is left |
| `sorts` | What it is, in words of your own such as `wide`, for the rules below |
| `alone`, `never_with` | What it is never used beside |
| `pause_seconds` | The pause after it |
| `during` | The attack it belongs to: it comes only while that one goes on and lets it, and ends with it. It needs `first`, and `at_once` of 2 or more |
| `off` | With `true` it never comes by itself, only by command |
| `settings` | Its own numbers, such as damage |

The whole boss has these:

| Setting | What it says |
|---|---|
| `first_pause_seconds` | How long it waits whenever a fight begins, so that nobody is hit on arrival |
| `steady_pauses` | With `true`, pauses and cooldowns continue while the boss is staggered or no one is nearby. The first pause then begins with its arrival, and attacks with `first` don't wait for it |
| `first_pause_from` | With `ready` the first pause begins when the boss has arrived, and again after each stagger, instead of when it notices someone |
| `phases` | From which phase on what changes: `pause_seconds`, `at_once` for how many attacks may go on together, and `attacks` |
| `choice` | For all attacks: `must_come_after`, `grows_to`, `best_share`, `never_twice`, `nobody_alone_seconds` and `rules`, see below |
| `kneels` | With `after_attack`, a full stagger bar brings it down only when its attack is over. Otherwise `at_once` |
| `landmarks` | What comes at a share of the boss's health, see below |
| `pairs` | Two attacks used together: `first`, `then`, `gap_seconds`, `weight` |
| `boss` | Numbers of the boss itself, if it has any |
| `difficulty` | Changes for `easy` and `hard`, in the same form |

A file after which a boss could have nothing to do in some phase, or for some number of players, is refused.

### The move that fits
A boss can look around before it chooses, as Aveline does. The file says what makes an attack likelier or rarer:

{{example mods/bosses/src/test/resources/boss_fight/example_situation.json}}

Here the claw counts double when three players are near, and hardly at all when nobody is. The fire likes players who stand close together or heal. The number changes evenly from `from` to `to`.

What it can measure:
- **The target:** `distance`, `angle`, `health`.
- **The players who stand:** `players`, `near`, `together`, `weakest`, `hiding`, `healing`, `shooting`. `crowded` is the share of them within `radius`, and `spread` how many degrees they take up around the boss.
- **Players on the ground:** `down`. They are counted apart.
- **Itself:** `own_health`, `followers_lost`, `space` for how open it is around it, and `after`, which is 1 if the last attack is one of `attacks`. `held_back` is 1 while a hit keeps attacks of this `sort` away (see `frees` below).

The best move is likely, but never certain: at most 75 %, or what `best_share` says. With `must_come_after`, every attack comes at the latest after so many others, and gets heavier while it waits. Twice the number of attacks is a good value.

`/slop_bosses attacks why` shows how likely the last one was, and what spoke for each.

### Sorts of attacks
`rules` say how often attacks of one sort come. Here at least one of three in a row is wide, and with three or more players two of three:
```json
"choice": {
  "never_twice": true,
  "nobody_alone_seconds": 8,
  "rules": {
    "wide": {"sort": "wide", "at_least": 1, "of": 3, "players": [1, 2]},
    "wide_in_groups": {"sort": "wide", "at_least": 2, "of": 3, "players": [3, 100]}
  }
}
```
If no attack of the sort is possible at the moment, another one comes. `never_twice` is stricter than the usual rule: the same attack never comes twice in a row, even if nothing else is left. A file is refused if that or `never_after` could leave the boss with nothing to do.

With `nobody_alone_seconds`, the next attack is for whoever no attack was meant for in that time.

### Moments of the fight
`landmarks` tie an attack or a scene to a share of the boss's health. It waits until the running attack is over. A blow that jumps over several skips none, and none comes twice, unless `every_seconds` says so.

With `starts_at`, each phase begins where the file says, and there can be as many as twenty.

### Moves with a weapon
An attack of the kind `slop_bosses:move` is one or more moves of the [combat engine](https://github.com/Virtuouz/slop/blob/main/docs/combat-engine.md), one after the other without a gap. Whoever the blade meets is hit. No code is needed. Aveline fights with it.
```json
"two_cuts": {
  "kind": "slop_bosses:move",
  "weight": 10,
  "settings": {
    "damage": 12,
    "strokes": [
      {"move": "my_pack:cut", "way": {"ticks": 6, "turn_most": 120, "distance": 3, "forward": 1.5}},
      {"move": "my_pack:back_cut", "aim": "neglected"}
    ]
  }
}
```
- **`aim`:** who a stroke is for: `target`, `farthest`, `neglected` for whoever was left alone the longest, or `opposite` for whoever stands most on the other side of the boss.
- **`way`:** how the boss gets into it: how long that takes, how far it turns and steps.
- **`stands`:** how many degrees it stands turned at the end against the way its blows went.
- **`stuck_from`, `stuck_to`:** when its weapon is stuck. Attacks `during` this one can come then.
- **`threatens`:** whoever is so near when a blow falls doesn't count as left alone.
- **`once`:** lists of blows that count as one. Whoever was hit by one of them is safe from the others.
- **`pulls`:** a `blow` that hauls people along, to `ahead` blocks before the boss and `aside` to its left, `until` a tick and at most `speed` blocks a tick. It lets go at walls, at edges and of players who are down.
- **`frees`:** whoever hits this `part` of the boss while its weapon is stuck keeps attacks of a `sort` away, for so many `seconds` from when the weapon is free.
- **`plain`:** what it does without Slop Combat: `clip`, `ticks`, `hits`, `reach` and `degrees`.

With `pause_seconds` 0 the next attack begins at the very moment the last one ends.

### Creatures that a boss calls
An attack of the kind `slop_bosses:call` brings creatures in waves. They come out of a portal that players can destroy (`"from": "portal"`), out of the ground around the boss (`ground`) or around each player (`around_players`). The portal stays when the attack is over. No code is needed.
```json
"portal": {
  "kind": "slop_bosses:call",
  "weight": 10,
  "settings": {
    "creatures": {"slop_bosses:placeholder_creep": 3},
    "from": "portal",
    "portal": {"health": 60, "health_per_player": 50},
    "waves": {"count": 0, "seconds": 5, "per_player": 50, "per_wave": 25, "at_once": 14}
  }
}
```
`per_player` and `per_wave` are percent. `count` 0 means as long as the portal stands. One boss never has more than 30 creatures alive.

A creature is a file too, `data/<namespace>/boss_creature/<name>.json`:
```json
{
  "health": 6, "width": 0.7, "height": 0.8, "rim": "#ff6a1e", "gives_up_seconds": 40,
  "moves": {"type": "slop_bosses:walk", "speed": 0.28},
  "does": {"type": "slop_bosses:hit", "damage": 4, "warn_seconds": 0.5, "every_seconds": 1.5}
}
```
It walks, hops (`hop`) or flies low (`fly_low`), and hits, bursts (`burst`) or clings to a player (`latch`). All settings are in the README of Slop Bosses. Until they have models, creatures and portals are plain dark shapes with an outline.

### An attack of your own
It is a class in Java. It says when it hits, and everything else is counted back from there: the warning, its sound, and the animation, so that the blow falls when it hurts. The [mod's description](https://github.com/Virtuouz/slop/blob/main/mods/bosses/README.md) explains it.
