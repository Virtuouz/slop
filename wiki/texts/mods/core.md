title: Slop Core
state: done
label: mod:core

The library that the other mods share. Every mod that needs it contains it, and alone it changes nothing that a player would notice.

### The world remembers
The core keeps a record of what has happened, such as which boss fell and how often, for the whole world and for each player. Gates open once something has happened. That is how one boss can come after another; see [the order of the bosses](/order/).

The core also remembers which blocks players placed. [Slop Bosses](/mods/bosses/) can use that record when clearing an arena, even for blocks placed before Slop Bosses was installed.

### Scenes
Mods can play [scenes](/makers/scenes/) and add their own steps. The server keeps everyone on the same clock, even someone who joins halfway through. The core comes with no scenes of its own.

### Gear
Rarity, effects, gems, rolling and rerolling are here, so that weapons and armor follow the same rules. A gem can listen to its owner's attacks, to the damage of friends nearby, and to a numbered weapon key or the Armor gem skill key. The workbenches share one part too, which is why each of them takes the gear of all our mods.

### Choosing during a fight
When a mod supplies a [row of choices](/makers/choices/), press **G** for the next one or **J** for the previous one. You can also hold **Left Alt** and scroll down or up. Gold marks your choice and blue bars show how long entries still have to rest. Outside a fight, press **K** to move your favorites to the first places. The rest sleep.

### Loot bags
Any mod can hand a player a bag of loot that is opened by hand. The core brings it to them, also after a death, a full inventory or a restart. [Bosses](/loot/) use it.

### Moving players
Whatever throws a player into the air or takes them through a wall asks the core first. So one mod can say no for all of them: during a boss fight, nobody is moved that way. And if two things want the same jump, only one of them gets it.

### Heavy work beside the game
Long calculations run beside the server instead of holding it up: what is needed is copied, worked out elsewhere, and the result is put into the world at once. The search for the nearest structure works like that, so a compass can look for one without stopping the game. `/slop perf report` shows what each mod costs.

### Effects
The dots and lines that warn of an attack are sent as one message and drawn by the player's own game. Warnings are never left out, even for players without the mod.

### More
[For makers](/makers/) shows each part with examples. [Performance](/performance/) shows what the mods cost.
