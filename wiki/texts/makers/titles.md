title: Cards, nameplates and boss bars
state: done
issues: 405

[Slop Titles](/mods/titles/) reads four kinds of files. What a player's own game notices is in resource packs under `assets/<pack>/titles/`, what only a server knows in data packs under `data/<pack>/titles/`. A broken file is named in the log and left out.

### When: a trigger
`titles/trigger/<name>.json`:

{{example mods/titles/src/main/resources/assets/slop_titles/titles/trigger/biome/frost.json}}

| Field | Meaning |
|---|---|
| `on` | In a resource pack `slop_titles:biome`, `slop_titles:dimension`, `slop_titles:mob` or `slop_titles:boss_bar` (the boss's bar appears), in a data pack `slop_titles:place` (a structure). Mods add more |
| `of`, `except` | IDs, `#tags`, `namespace:*` or `*`. The most exact file wins, then `priority` |
| `stay_seconds` | How long it has to last first |
| `range` | How near a creature has to be |
| `card` | What shows: a card, or the ID of one |
| `first` | Instead, the first time in this world |
| `again_after_seconds` | How long the same thing then stays silent. For a boss bar it counts from when the bar was last seen |

### What: a card
`titles/card/<name>.json`, or written into the trigger:

{{example mods/titles/src/main/resources/assets/slop_titles/titles/card/example.json}}

Without a `name` it takes that of the biome, place or boss. `importance` goes from 0 to 100: of two cards the higher one shows, and from 60 on also during a fight. `seconds` and `sounds` replace those of the style. Sounds are kept for later: nothing plays yet.

### Which boss bar
`titles/bar/<name>.json` in a resource pack:

{{example mods/titles/src/main/resources/assets/slop_titles/titles/bar/wither.json}}

`entities` are those whose bar it is, `names` translation keys of the bar's name. A name counts for more, so a boss that changes its name in the middle of a fight can change its look. So can one of several lives, with a name for each; a life without a bar file of its own keeps the look of its boss. `notches` are shares of health, and `weak_color` is the color the bar takes while its boss is weak.

### How: a style
`titles/style/<name>.json` in a resource pack has a `card`, a `bar` or both. With a `parent` it only says what is different:

{{example mods/titles/src/main/resources/assets/slop_titles/titles/style/iron/frost_card.json}}

The parent `slop_titles:iron/card` and the scripts in `mods/titles/art` show every part: a frame whose edges repeat, pictures that can move, letters of four colors, and how a card comes and goes. A name with letters that a style's font lacks is written in the game's own.
