# Slop Vigils

For Minecraft 1.21.1 with Fabric. Campfires to rest at and to travel between. It needs Slop Core, which its
jar brings along, and none of the other Slop mods. Server and players both need it.

- **The vigil** is a hooded figure of stone that bends over a flame. Open hands: the fire is public. Closed
  hands: only its owner may use it. Head raised and no flame: it is out.
- **Making one** takes a campfire, five stones and two ingots of silver. Without any mod that has silver
  (the tag `c:ingots/silver` is empty) it is gold.
- **Placing.** Whoever places it owns it, names it and says who may use it, then and later. There is no limit, and
  no dimension is closed. Only the owner can take it down, or an operator in creative mode. It drops itself, with
  its name and whether it is private. Explosions, pistons, the wither and the dragon don't move it.
- **Resting.** Use a fire and sit for 3 seconds: now it knows you, and its window opens. After that it
  opens at once.
- **Traveling.** Choose a fire in the window. You turn to stone from the feet up for 8 seconds, or 16 if you
  exchanged a blow within the last 10, then break into ash that flies into the fire. Each hit takes back
  2 seconds. Sneaking, attacking, using something and rolling break it off, and so does anything that takes
  you from where you stand. That costs nothing. After a journey you rest for 5 minutes.
- **Arriving.** Beside the fire, on dry, firm ground with no wall between, within 3 blocks. If there is no
  such place you stay where you are and read why.
- **Bosses.** Nobody travels out of the fight of a boss or to a fire within one. A boss only counts where it
  is loaded.
- **Only you go**, with all you carry and parrots on your shoulders. Get down from what you ride first. Leads
  fall to the ground beside the animal, and your tamed animals within 24 blocks sit down and wait.
- **Moving a fire** makes it a new one. Everybody who knew the old one is told, at once or when they are
  back, and strikes it from their list themselves.
- **Blood moon.** While an event listed in `out_during` runs, the fires of its dimension are out: nobody
  can rest or travel there.

## Settings and commands

`config/slop_vigils.json`; `/slop reload` reads it again. Every setting is explained in the
[wiki](https://virtuouz.github.io/slop/settings/vigils/). `/vigils rested <players>` lets players travel again at
once and is for operators. Not in the settings: the light (15 open, 9 closed, 0 out).

## How it is built

- `fire/`: the block, the list of all fires (`data/slop_vigils_fires.dat`, written within 5 seconds of a
  change), what each player knows (saved with the player). Block and list both know everything about a fire. If a killed server
  leaves them apart, the block puts the list right once it is loaded, and a traveler who finds no fire strikes it.
- `journey/`: a `Trip` is anything a player does with the whole body until it is done or broken off.
  `Journeys` counts the time, sets back and breaks off, for any of them. Another way to travel is one more
  `Trip` with its own destination, and one more `JourneyPicture` under the name it gives.
- The land around the other fire is loaded from the start of the journey, without waiting for it. If it isn't
  there at the end the traveler waits, seeing, for at most 20 seconds.
- The keeper at rest is a part of the land like any block. Only flames, coals, sparks and smoke are drawn
  anew each frame, from one small picture that all fires share.
- The figure comes from `art/scripts/keepers.mjs`. After changing it run `node export.mjs` there.
