# The wiki

The site at <https://virtuouz.github.io/slop/>. It is built from the project's own files and
published again with every push to `main` and whenever an issue changes.

```sh
node wiki/build.mjs --serve
```

builds it and shows it at <http://localhost:4173/>. It needs Node 24 or newer and nothing else. What
is missing or wrong is listed with the file to change, and the same list fails the build on GitHub.

## The last step of every task

Whoever changes what a player sees, meets or reads updates the wiki **in the same pull request**:

1. Run `./gradlew build`. If numbers changed, it writes `wiki/facts/` anew and fails once. Run it
   again and commit the files.
2. Run `node wiki/build.mjs` and do what it says.
3. Read the texts about what you changed. Are they still true? The build can't tell.
4. If a picture or clip shows it, `node wiki/clips.mjs` says whether it is outdated. Then [film it again](#clips).

If there is nothing to change, say so in the description of the pull request, with a reason:

```
Wiki: nothing to change, because only the order of two log lines is different
```

A check asks for one or the other when game code or data changes. Tests, documents, models,
animations, textures and sounds don't need it.

## Texts

They are in `wiki/texts`, short and in plain English, for players: what happens, and what to do about
it. One to three sentences for an ability.

| File | About |
|---|---|
| `mobs/<mob>.md` | A family of mobs: its forms, abilities and boss moves |
| `bosses/<boss>.md` | A boss with its own story: its abilities, followers and further models |
| `keywords.md` | Every prefix and suffix |
| `items.md` | Trophies and named weapons |
| `weapons/<type>.md` | One kind of weapon: when to take it, its combo and its heavy attack |
| `gear/parts.md`, `gear/gems.md` | Every blade, head and handle, and every gem |
| `gear/spells.md` | Each lesser spell on a weapon |
| `gear/weapon_effects.md`, `gear/armor_effects.md` | Every effect |
| `gear/sets.md` | The named armor sets: each shell, its bonuses for two and four pieces, each lining |
| `gear/planned.md` | Gear that isn't in the game yet, each with its issue |
| `gear/<page>.md` | The other pages about gear, a text for each heading |
| `mods/<folder>.md` | One mod, or the core |
| `biomes/<name>.md` | A biome of Slop Biomes |
| `pages/<address>.md` | Any other page |
| `makers/<address>.md` | A page for those who make data packs and mods |
| `settings/<file>.md` | Every setting of `config/<file>.json` |
| `commands/<command>.md` | Every command that begins with this word |

```
name: Creepers
color: #5c2412
label: mob:creeper

Living furnaces. This is the text about the whole family.

## headbutt
Its normal attack.

## weak: Burnt Out
animation: burnout
It goes cold for {vulnerable_seconds} s and lets {some_share%} of the damage through.
```

- Lines with `field: value` come first, then an empty line, then the text.
- `## <id>` begins the text for one thing. The ID is the one from the project. Write a name behind it
  where the ID isn't a good one.
- **Numbers aren't typed.** Write the name of the setting in braces, without the ability's name in
  front: under `cleave`, `{damage}` is `cleave_damage`. `{name%}` shows a share as percent. On bosses'
  pages the names are those under the ability in `config/slop_bosses.json`, or a whole path such as
  `{bosses.morwenna.health}`. A number of the boss itself, under `boss` in its file for the attack
  engine, works on its page too, such as `{close_seconds}` or `{nuns.veil_share%}`, and so does one of a phase, such as `{phases.1.pause_seconds}`. On other pages it is a path in Mob Affixes' config, in that of the
  bosses with `bosses.` in front, or in any with its name in front, such as `{slop_combat.roll_cost}`.
- Under a part, a gem, a spell or an effect, `{seconds}` is the number of that name in its data file. If there
  are several, write the path, such as `{actions.0.seconds}`. `{weapons.active_gems}` and
  `{armor.effects.fall_blocks}` are settings. An armor effect's strength is `{low}` to `{high}`. A
  weapon effect's on crafted netherite is the same over all kinds, or `{sword.low}` on one.
- `**bold**`, `` `code` ``, `[a link](/mobs/creeper/)`, `### headings`, lists with `- ` and tables with
  `|` work. Nothing else does.

Names, tiers, health, damage, loot and sizes come from the project and need no text.

| Field | Where | Meaning |
|---|---|---|
| `state` | pages, mods | `done`, `work` or `planned` |
| `issues` | pages, mods, bosses | Numbers of issues that tell the state instead, such as `12, 34` |
| `label` | pages, mods, mobs | Open issues with this label are listed under "Still coming" |
| `color` | mobs, bosses, weapons, pages | The color behind it |
| `met` | bosses | `world` if players meet it in a normal world, else `command` |
| `material` | `gear/weapons.md` | The material that the pictures of weapons show |
| `issues`, `page` | `gear/sets.md` | The named armor sets: each shell, its bonuses for two and four pieces, each lining |
| `gear/planned.md` | Its issue, and the page about gear that shows it. Remove the text once the issue is closed: it is hidden then, and the build reminds you |
| `forms` | bosses, `look_` texts | Names of the model's stages |
| `under` | bosses | Another look that is drawn together with it |
| `animation` | abilities | The animation that shows it, if it isn't called like the ability |
| `spoiler` | everywhere | See below |

## Adding things

**A mob or a tier look.** Its files in `mods/mob-affixes` are found by themselves. Copy a file in
`texts/mobs`, change it, and run the build until it is content.

**An ability or a move.** Build it in the mod. The build then says in which file `## <id>` is
missing. Its numbers appear if they are called `<id>_windup_seconds`, `<id>_cooldown_seconds`,
`<id>_damage`, `<id>_range` and so on. For a small damage the build asks whether it is a share of the
melee hit or points.

**A boss.** Its line in `Bosses` brings it into `wiki/facts/bosses.json`. Then add
`texts/bosses/<id>.md`. Its abilities are the groups in its part of the config. If it is on the attack
engine, they are the attacks in `data/slop_bosses/boss_fight/<id>.json` that it uses by itself, and
`{warn_seconds}` is a number from their `settings`.
A model with a file in `wear/` is offered in three forms, to be named with `forms:`: as it is met, with
all it can wake awake, and broken.

**A weapon part, gem, spell, effect, material or rarity.** Its data file is found by itself. All but materials
and rarities need a text in `texts/gear`. The pictures and the 3D view are put together from
the layers in `assets/<mod>/weapon_looks`, by the same rules as in the game.

**A kind of weapon.** Also found by itself. Add `texts/weapons/<type>.md`. Describe what a weapon does
and when to take it, not how it looks: looks come from parts and materials, and there may be many.

**An item.** Trophies and named weapons are found by themselves and only need a text in `items.md`.
For a new kind of item, add where its files are to `lib/facts.mjs`, next to the other two.

**A shell or a lining of our armor.** Its files in `mods/armor` are found by themselves. The build says
which texts are missing in `gear/sets.md`. The models come from `shell_models`, on a plain figure.

**A page.** Add `texts/pages/<address>.md` with a `title:` and a `state:`. Link it from another page.

**A setting or a command.** `./gradlew build` writes it into `wiki/facts`, and the wiki's build then
says in which file its line is missing:

```
- `roll_cost`: What a roll costs.
- `bosses.*.health`: One text for several. `*` is any one name, `**` at the end everything below.
- `slop_bosses lives` (surprise): Only shown after a click.
```

The first line that fits a setting counts. A line for something that is gone fails the build too.
Settings and commands with the ID of a hidden boss are hidden by themselves. Defaults, arguments and
who may use a command come from the project.

**An example, a diagram or a plan.** On a line of its own, in a text for a page, a mod or makers:

| | |
|---|---|
| `{{example <file>}}` | A whole file that the project's tests load |
| `{{example <file>#<key>}}` | One part of a JSON file |
| `{{example <file> from <words>}}` | The statement in a Java test that begins on the line with these words |
| `{{diagram <name>}}` | A drawing from `lib/reference.mjs`, many with the numbers of the project. Boxes with sentences are HTML, not SVG, so that they fit in any font |
| `{{scene <file>}}` | A scene's file as a timeline |
| `{{place <name>}}` | The floor plans of a test recipe, from `wiki/facts/places.json` |
| `{{bars KB \| Name: 192 98}}` | Measured numbers, before and after. `bars ms, one, other` gives the two other names |
| `{{clip combat/roll A roll}}` | A clip, or the place where it will be |

**A biome.** Its files in `mods/*/src/main/resources/data/*/slop_biomes` are found by themselves, so
not the examples or the tests' biomes. It needs a name in a language file (`biome.<namespace>.<name>`)
and a text in `texts/biomes/<name>.md`, without numbers, which come from the files. One with `every`
is a rare find: its page is behind the veil, and its name may be read nowhere without a click. For
its pictures, take them in the game and cut them:

```sh
./gradlew :testbed:runBossShots -Pbiome=<id>    # map and four pictures, in testbed/run/shots
node wiki/biome-pictures.mjs <name>             # into wiki/clips/biome/<name>, needs ffmpeg
```

**A mod.** Its folder is found by itself. Add `texts/mods/<folder>.md`.

## Surprises

What players should find out by themselves is only shown after a click. Until then it is in no title,
no link preview, no list and no search result.

- `spoiler:` as a field hides a whole page, a boss, an ability, a trim or an item. A teaser may
  follow, such as `spoiler: After the last boss`.
- `spoilers.json` lists issues that are hidden, and words that may nowhere be read without a click. An
  issue with such a word in its title is hidden too, also a new one.
- `KEPT` in `lib/site.mjs` leaves out looks that players never meet, such as Bula's pristine model.
  His worn model and its stages appear on his page like any other boss's.

The build searches the whole site for those words and for the names of hidden pages, bosses and items,
and fails if it finds one. It doesn't search for the names of hidden abilities, as they are often
everyday words: add a telling one to `words`. The site's source is public, so this hides things from
readers, not from those who dig.

## Clips

An ability shows a clip filmed in the real game. Until there is one it shows a picture, taken there too,
and says that the clip follows. All are filmed with one command, which also writes the files below:

```sh
testbed/film/wiki.py film morwenna/dance     # films it, and leaves a sheet to look at
testbed/film/wiki.py still morwenna/dance    # cuts the picture
testbed/film/wiki.py clip morwenna/dance     # cuts the clip and the picture
```

[testbed/film/README.md](../testbed/film/README.md) explains it. In `wiki/clips` are the picture, of 60 KB
or less, and a description, named like the ability's place: `morwenna/dance.json`, `creeper/cinder_spit.json`,
or `creeper/netherite/fissure.json` where the two bosses of a family need one each. Weapons have
`sword/combo.json` and `sword/heavy.json`, keywords `keywords/storm.json`, trims,
linings and bonuses of sets `armor/vex.json`, gems `gem/left_behind_shade.json`. A keyword that shows nothing
needs none.

```json
{
  "video": "dance.mp4",
  "still": "dance.webp",
  "width": 960,
  "height": 540,
  "filmed": "2026-12-25",
  "from": [
    "mods/bosses/src/main/java/io/github/virtuouz/slop/bosses/morwenna/Dance.java",
    "mods/bosses/src/main/resources/assets/slop_bosses/animations/entity/morwenna.animation.json#animations/dance"
  ],
  "fingerprint": "0123456789abcdef",
  "asset": "morwenna-dance-1a2b3c4d.mp4",
  "sha256": "…"
}
```

- Without `video`, `asset` and `sha256` it is a picture alone.
- `from` lists what it was filmed from: files, a part of a JSON file after `#`, or a class of a Java file
  after `#`. When one of them changes, the fingerprint no longer fits and the page marks it as outdated.
- `node wiki/clips.mjs stamp morwenna/dance` writes the date and the fingerprint after filming.
- `node wiki/clips.mjs` lists what is missing or outdated, and what has only a picture.
- **Videos aren't in the project**, as each new version would stay in its history. They are attached to
  the release `wiki-clips` on GitHub, as `asset`, with a part of their checksum in the name. Upload them
  before the change is merged; `wiki.py` puts them into `testbed/build/film/wiki/release`:
  `gh release upload wiki-clips testbed/build/film/wiki/release/*.mp4 --clobber`. Don't delete old
  ones as long as an older version of the site may be built.
- `node wiki/clips.mjs fetch` gets the videos into `build/wiki-clips`, and checks each against `sha256`.
  GitHub does it before every build. If one is missing, the page shows its picture, and the build only
  warns. `--media <folder>` builds with videos and pictures from elsewhere.
- What is behind a veil gets an address on the site that says nothing. The names in the project and in
  the release are public.

Clips play without sound while they can be seen, and only on demand for those who prefer less motion.
Sounds of the game don't belong on the site; neither do its textures or models.

## How it works

| | |
|---|---|
| `build.mjs` | The command. `--out`, `--port`, `--media`, `--refresh-issues` |
| `clips.mjs` | Lists, stamps and fetches clips |
| `lib/` | Reads facts, texts, models, issues and clips, and writes the pages |
| `site/` | What the browser gets: styles, search and the 3D view |
| `facts/` | What only exists in code, written by the four `WikiFactsTest`, by `WikiFactsGameTest` (settings and commands) and by `WikiPlacesTest` |
| `sample/` | The issues as they were once, for building without GitHub |
| `test/` | `node --test wiki/test/*.test.mjs` |

- The site is built with GitHub's issues if `GITHUB_TOKEN` is set, else with the sample. Only issues
  with one of our own labels are shown, and of those only number, title, labels and state.
  `--refresh-issues` saves a new sample.
- `WIKI_URL` is where the site will be. Moving to a domain of its own takes only that:
  `WIKI_URL=https://wiki.example.org/`.
- The site uses no packages and asks no other server for anything. Its two fonts, Grenze Gotisch and
  Alegreya Sans, are in `wiki/site/fonts` with their free license (SIL Open Font License 1.1).
- `.github/workflows/wiki.yml` builds and publishes it. A pull request is only built and checked.
