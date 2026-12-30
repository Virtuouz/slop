# Slop Titles

Title cards, nameplates and boss bars for Minecraft 1.21.1 with Fabric. It needs Fabric API and
nothing else: no Slop core and none of the other Slop mods.

- **Cards** announce big moments in the upper middle: a biome or dimension entered for the first
  time, a great structure, a boss that arrives.
- **Nameplates** are small and quick, for what is known already.
- **Boss bars** that a file knows are drawn in a style: a trail behind lost health, notches where
  phases begin, a look for the weak state and room for a second bar. All others stay as they are.

| Installed | Works |
|---|---|
| Only by the player | Biomes, dimensions, creatures nearby, boss bars and the arrival of their bosses, on any server |
| Only on the server | Places and `/slop_titles`, as the game's own titles |
| By both | Everything |

## Rules

- One card at a time. The more important one shows; the other waits up to 10 seconds. `importance`
  goes from 0 to 100: 20 for nameplates, 40 to 50 for something new, 90 for bosses.
- During a fight only cards from 60 on show. A fight is a styled boss bar, or being hit in the last
  8 seconds.
- The same thing isn't announced again for some minutes, as its trigger says.
- A card lies clear of the crosshair, under the chat and the subtitles, and below the boss bars.
  Where there is no room it takes a smaller size, then two lines, then does without its pictures.
- A name with letters the style's font lacks is written in the game's own letters.
- A boss's bar waits until the boss's card makes room, unless it is being hurt already.

## Settings

`config/slop_titles.json`, read when the game starts and with F3+T.

| Setting | Default | What it does |
|---|---|---|
| `size` | `1` | Size of cards and bars, 0.25 to 3 |
| `position` | `0` | Moves cards down by this many pixels of the interface, or up |
| `duration` | `1` | How long cards stay, as a factor |
| `less_motion` | `false` | Only fading, no other movement |
| `cards` | `true` | Any cards at all |
| `biomes`, `dimensions`, `places`, `bosses`, `mobs`, `others` | `true` | Each kind of card. `others` are those of commands and mods |
| `boss_bars` | `true` | Restyle boss bars |
| `min_repeat_seconds` | `60` | The least time between two cards for the same thing |

What was visited is kept in `config/slop_titles_visited.json`, by world and server.

## Commands

- `/slop_titles card <players> <card>` shows a card of a data pack.
- `/slop_titles show <players> <style> "<name>" [<line>]` shows one made up on the spot.
- `/slop_titles_client show <card>` shows a card of a resource pack in one's own game, `check` lists
  broken files, and `forget` makes every place in this world new again.

## Files

What a player's own game notices is in a resource pack (or mod), under `assets/<namespace>/titles/`;
what only a server knows is in a data pack, under `data/<namespace>/titles/`. F3+T and `/reload` read
them again. A broken file is named in the log with the reason and left out, with what needs it.

| Folder | Decides | Where |
|---|---|---|
| `style` | Frame, colors, letters, movement and duration, and the look of a bar | resource pack |
| `font` | A picture of capitals | resource pack |
| `card` | Name, line below, style, importance, sounds | both |
| `trigger` | When a card shows | both |
| `bar` | Which boss bar has which style | resource pack |

A trigger, with its cards written into it. Without a `name` they take that of the biome. A `line`
below the name is only there if a file gives one:

```json
{
  "on": "slop_titles:biome",
  "of": ["#minecraft:is_nether"],
  "stay_seconds": 3,
  "first": { "style": "slop_titles:iron/ember_card", "importance": 40 },
  "card": { "style": "slop_titles:iron/ember_plate", "importance": 20 },
  "again_after_seconds": 300
}
```

| Kind (`on`) | What `of` names | File |
|---|---|---|
| `slop_titles:biome` | Biomes and their tags | resource pack |
| `slop_titles:dimension` | Dimensions. The one a player joins in is not announced | resource pack |
| `slop_titles:mob` | Kinds of creatures seen within `range` | resource pack |
| `slop_titles:boss_bar` | Bar files, when such a bar appears or changes to it | resource pack |
| `slop_titles:place` | Structures, when a player stands in a piece of one | data pack |

An ID beats a tag, a tag `namespace:*`, and that `*`; then `priority` decides.

A bar. A name counts for more than the entity, so a boss that is renamed in a fight changes its look:

```json
{
  "entities": ["mymod:queen"],
  "names": ["entity.mymod.queen"],
  "style": "mymod:queen",
  "notches": [0.66, 0.33],
  "weak_color": "white"
}
```

### A boss with several lives

A bar that comes back within the trigger's `again_after_seconds`, counted from when it was last seen, gets no
second card, however long the fight took. So a boss that only starts another life with full health has one card,
and one bar that is full again, without a trail. A life that should look different needs no code either:

1. Give it a name of its own, such as `entity.mymod.queen.risen`. For Slop Bosses that is `name` of the life in
   `boss_lives`; other mods rename the server's boss bar, or make a new one.
2. Add a bar file with that key under `names` and the style of that life, and a trigger for
   `slop_titles:boss_bar` with the bar file's ID if it should have a card. The old look goes, the card
   shows, and the new bar appears as the card leaves. Without a bar file of its own, a life of Slop Bosses keeps
   the look of its boss under the new name.
3. If phases begin elsewhere, call `Titles.describe` with the new notches; the bosses of Slop Bosses
   do that by themselves with whatever `phaseHealth()` says. A `BarInfo` can also name the bar file, for
   a life that keeps the old name.

Lives that are a surprise need no mention elsewhere, but their files can be read in the resource pack.

A style takes from its `parent` what it doesn't say itself. Lists and pictures are replaced whole:

```json
{
  "parent": "slop_titles:iron/card",
  "card": {
    "name": { "ink": ["#ffeeda", "#ecbc94", "#b87850", "#74402c"] },
    "seconds": 5,
    "sounds": { "enter": "mymod:queen_card" }
  }
}
```

Sounds are read and kept, but nothing plays yet. The records `CardLook` and `BarLook` document every
field. [`style/iron`](src/main/resources/assets/slop_titles/titles/style/iron) is the look "Iron and
Thorn": `card`, `plate` and `place`, in the colors `forest`, `frost`, `water`, `sand`, `deep`,
`ember`, `end`, `blood` and `ash`; `bar`, `dragon_bar`, `ash_bar`, `ember_bar`, `small_bar` and
`small_star_bar`. `node mods/titles/art/draw.mjs` draws it anew, and `art/lib.mjs` has the tools for
other looks.

## For other mods

A mod that ships files needs no code. To keep Slop Titles optional, put calls in a class of their own
and use it only if `FabricLoader.getInstance().isModLoaded("slop_titles")`, and compile against it
with `compileOnly`, as Slop Bosses and Slop Combat do.

`api.Titles` is for servers. Players without the mod get the game's own titles:

```java
Titles.show(player, new TitleCard(name, TitleCard.ownStyle("iron/card"), Importance.NOTABLE));

// A kind of trigger of one's own, for which data packs write files:
Titles.registerKind(EVENT);
Titles.moment(player, EVENT, eventId, name, tag -> false);

// What a boss bar can't say by itself:
Titles.describe(bar, new BarInfo(Optional.empty(), List.of(0.5F), Optional.of(weak)));
```

`client.api.ClientTitles` does the same in a player's own game, without the server, and
`secondBars` fills the second bar, as Slop Combat does with stagger.
Give `SecondBar` a fill of `SecondBar.LOCKED` to mark a closed bar with stripes.
A positive gain shows at least five pixels of the design while the bar fills.
