# Slop Magic

Spells from a book, cast by tracing their sigils with the mouse in the middle of a fight. **A prototype:**
one wand, one book with three spells, plain looks. It is there to find out whether tracing is fun.

For Fabric on Minecraft 1.21.1. The server and every player need it, with Slop Weapons and Fabric API. A
player without it is told what to install when joining. The Slop core is included. It works without Slop
Combat; with it, rolls call a sigil off.

## Trying it

```
/give @s slop_magic:wand
/give @s slop_magic:spell_book
```

Take the wand in the main hand and the book in the other (F).

| Key | What it does |
|---|---|
| Attack | Shoots a bolt, 4 damage every 0.6 seconds |
| Use, held | Traces the sigil of the chosen spell |
| Attack, with a spell in the hand | Releases it where you look |
| G ("Next spell") | Chooses the next of the book's spells |

## Casting

1. **Hold the use key.** The view stops and the sigil appears. The pen is already at its start, and the
   bright part shows the way. You walk at 40% speed and can't sprint or jump. If the click opens a door or
   a trade, it does that instead.
2. **Trace it with the mouse.** It is done when the pen reaches the ring at the end. The line turns red
   where it is too far off. Letting go of the key or a roll calls it off, at no cost. Damage doesn't.
3. **Aim and release it.** The spell waits in the hand for 4 seconds, as a small sigil below the crosshair
   in a ring that runs out. You can walk, run and roll with it. The attack key releases it.

| Result | Strength | Looks |
|---|---|---|
| Failed | nothing, 1.5 seconds of cooldown | The line turns to ash and falls apart, a hiss |
| Rough | 70% | The sigil glows dully, a low chime |
| Clean | 100% | It shines in its color with a ring, a chime |
| Flawless | 125% | It turns to gold with two rings, a chime and a bell |

A spell that nobody releases is lost, with the short cooldown. So is one whose wand or book is put away.
The cooldown belongs to player and spell: other books and wands don't change it, nor do death and leaving
the game. It ends when the server stops, for now. The sigils in the corner show it: one that is drawn whole
is ready.

| Spell | Sigil | What it does | Strength changes | Cooldown |
|---|---|---|---|---|
| Gust | Crest, short | Throws the foes in front back, but no bosses | How far | 8 s |
| Ember Lance | Coil, middle | 14 damage to the first thing in its way, half around it | Damage | 6 s |
| Ward | Tide, long | Absorption II for 20 s, Resistance I for 12 s | How long | 30 s |

## How a trace is judged

The trace and the sigil are laid against each other from start to end, never backwards, so that they fit as
closely as possible (dynamic time warping), and the distance left between them on average makes the grade.
The distance where they fit worst has a limit too, so a shaking hand is forgiven, but not a part left out,
a wrong order or a scribble that merely comes near everything.

Speed counts less than accuracy: a flawless trace that takes too long is a clean one, and nothing else
changes. The player's game judges at once by the same rules, to show the result without a delay. It sends the
server only the points and their times, and the server's own verdict counts.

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
| `judging.flawless_seconds_per_length` | The most time a flawless trace takes. The sigils are 3.7, 5.3 and 7.3 long | `0.7` |
| `trace_seconds` | How long a sigil may take before it is judged as it is | `8` |
| `wait_seconds` | How long the spell waits in the hand | `4` |
| `fizzle_seconds` | The cooldown of a failed or lost spell | `1.5` |
| `cooldown_factor` | Multiplies all cooldowns. 0 is good for practice | `1` |
| `walk_speed` | Speed while tracing, where 1 is normal | `0.4` |
| `rough_strength`, `clean_strength`, `flawless_strength` | What the results are worth | `0.7`, `1`, `1.25` |
| `bolt` | The wand's own bolt: `damage`, `seconds` between two, `speed` and `range` in blocks | `4`, `0.6`, `40`, `24` |

`config/slop_magic_client.json` is each player's own:

| Setting | Meaning | Default |
|---|---|---|
| `sigil_size` | The sigil's width, as a part of the window's height (or width, if that is less) | `0.4` |
| `pen_speed` | Multiplies how far the mouse moves the pen | `1` |
| `settle_seconds` | How long the pen stays put after the key, while the hand comes to rest from aiming | `0.05` |
| `camera_return_seconds` | How long the view takes to follow the mouse fully again, so that the end of a stroke doesn't tear it away | `0.2` |

The pen follows the game's mouse sensitivity, but less than the view does, so that sigils can be traced at
both ends of that setting. Size and window change nothing about how the mouse has to move.

## Spells and sigils in data packs

Both are read when the world starts. A file with a mistake is skipped, and the log says which and why.

`data/<pack>/slop_magic/sigil/<name>.json` is a line from its first point to its last. Points go from -1 to
1, to the right and down. `smooth` makes a curve through them.

```json
{ "smooth": true, "points": [[-0.85, 0.35], [-0.5, -0.45], [0, -0.5], [0.2, 0.05]] }
```

`data/<pack>/slop_magic/spell/<name>.json`:

```json
{
  "sigil": "slop_magic:coil",
  "kind": "damage",
  "color": "#FF8A3C",
  "cooldown": 6,
  "action": { "type": "missile", "damage": 14, "speed": 50, "range": 40, "burst": 2.5 }
}
```

- `kind`: `damage`, `utility` or `buff`.
- `action`: `missile` as above; `shove` with `range`, `angle`, `push` and `lift`; `boost` with `effects`, a
  list of `effect`, `level` and `seconds`.
- Its name is the text `spell.<pack>.<name>`.

The pages of a book are its component `slop_magic:pages`, such as
`/give @s slop_magic:spell_book[slop_magic:pages=["slop_magic:gust","mypack:frost"]]`.
