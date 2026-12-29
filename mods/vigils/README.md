# Slop Vigils

For Minecraft 1.21.1 with Fabric. Campfires to rest at and to travel between, and a coin that leads to other
players. It needs Slop Core, which its
jar brings along, and none of the other Slop mods. Server and players both need it.

- **The vigil** is a hooded figure of stone that bends over a flame. Open hands: the fire is public. Closed
  hands: the owner and invited guests may use it. Head raised and no flame: it is out.
- **Making one** takes a campfire, five stones and two ingots of silver. Without any mod that has silver
  (the tag `c:ingots/silver` is empty) it is gold.
- **Placing.** Whoever places it owns it, names it and says who may use it, then and later. There is no limit, and
  no dimension is closed. Only the owner can take it down, or an operator in creative mode. It drops itself, with
  its name and whether it is private. Explosions, pistons, the wither and the dragon don't move it.
- **Resting.** Use a fire and sit for 3 seconds: now it knows you, and its window opens. After that it
  opens at once. You must know both fires unless the server turns off `needs_resting`.
- **Traveling.** Choose a fire in the window. You turn to stone from the feet up for 8 seconds, or 16 if you
  exchanged a blow within the last 10, then break into ash that flies into the fire. Each hit takes back
  2 seconds. Sneaking, attacking, using something and rolling break it off, and so does anything that takes
  you from where you stand. That costs nothing. After a journey you rest for 5 minutes.
- **Arriving.** Beside the fire, on dry, firm ground with no wall between, within 3 blocks. If there is no
  such place you stay where you are and read why.
- **Bosses.** Nobody travels out of the fight of a boss or to a fire or landing spot within one. A boss only counts where it
  is loaded.
- **Only you go**, with all you carry and parrots on your shoulders. Get down from what you ride first. Leads
  fall to the ground beside the animal, and your tamed animals within 24 blocks sit down and wait.
- **Embers.** Hold a coal to a fire you know: the coal becomes an ember of it, in broken fingers of stone.
  Breathe on an ember for 2 seconds and you know its fire without having rested there, which uses it up. It
  glows less with time and is cold after 60 minutes; a cold one is lit again at any fire you know. If its fire
  is gone, or you know it already, it says so and stays.
- **Guests.** Only the owner takes embers from a private fire, and whoever uses one of the owner's embers
  first becomes a guest: they may use the fire while it is private, but take no ember from it. The window
  shows the owner how many there are and sends them all away with a click. Then embers from before invite
  nobody either. A fire that was moved has no guests.
- **Distant fires.** Chests may hold an ember of a fire that no player placed, such as one in a place of Slop
  POI, in the same dimension and at least 500 blocks away. Such a fire counts once somebody has been near it.
  **No place has one yet, so for now no chest gives an ember.**
- **From bosses.** Every boss of Slop Bosses surely leaves a campfire: one in the bag of each player who took part,
  or among its drops if it has no bags. `from_bosses` says how many, and `/reload` applies it. A data pack that
  replaces the loot tables keeps the fire. Without either mod nothing changes.
- **Moving a fire** makes it a new one. Everybody who knew the old one is told, at once or when they are
  back, and strikes it from their list themselves.
- **Blood moon.** While an event listed in `out_during` runs, the fires of its dimension are out: nobody
  can rest or travel by fire there, starting at dusk for a blood moon.

## The Ferryman's Obol

- **Getting one.** At the first fire that knows you, you get a coin if you carry none. A replacement costs four ingots of
  silver (gold without silver) and an ender pearl at an anvil, no levels, and only for whoever carries none, not even
  in a worn or carried pack, bundle or box. It is never used up.
- **Asking.** Use it and choose anybody who is online, in any dimension. They get a card at the edge of their screen
  and two keys (Y and N), or `/obol accept` and `/obol refuse`. No answer within 30 seconds means no.
- **No pestering.** One question at a time per player. Without a yes the same one can't be asked again for 2 minutes,
  also not after leaving the game. In the coin's window or with `/obol asks off` nobody may ask at all.
- **Companions** let each other in without asking: both hold their coins and use them on each other within
  10 seconds. Either ends it in the coin's window, also while the other is away.
- **Traveling** is as from fire to fire: 8 or 16 seconds, a hit takes back 2, one rest for both ways. Black water opens
  below the traveler, who sinks into it. Whoever is visited can still send them back until the end.
- **Arriving.** Within 3 blocks of where the other is by then, on the same safe ground as beside a fire, not where
  somebody stands. If no safe, free spot is nearby, the traveler waits for up to 20 seconds, then stays.
- A blood moon puts out fires, not the coin. Bosses hold it back as they do the ash, at both ends.

## Settings and commands

`config/slop_vigils.json`; `/slop reload` reads it again. Every setting is explained in the
[wiki](https://virtuouz.github.io/slop/settings/vigils/). `/vigils rested <players>` lets players travel again at
once and is for operators. `/obol` is for everybody. Not in the settings: the light (15 open, 9 closed, 0 out).

## With Slop Events

The Second Campfire can show a copy of your last known fire. It has no place in the list,
accepts no coal and allows neither travel nor rest. Only the real fire has an owner.

## How it is built

- `fire/`: the block, the list of all fires (`data/slop_vigils_fires.dat`, written within 5 seconds of a
  change), what each player knows (saved with the player). Block and list both know everything about a fire.
  If a killed server leaves them apart, the block puts the list right once it is loaded, and a traveler who
  finds no fire strikes it.
- An `Ember` on the item only holds the ID of its fire, the times and whether the owner took it. All else is
  asked of the list when it is used. Guests are kept in the list alone, as they are invited from afar. Whether
  embers invite is the setting `embers.invite`, read in `Guests` and nowhere else: off, a private fire is its
  owner's alone, and an ember only shows the way there.
- For distant fires put the block into a piece of a place, without an owner. The loot table
  `slop_vigils:distant_ember` has the chance, its function `slop_vigils:distant_fire` the distance (`away`),
  and the setting `embers.chests` names the chests.
- `journey/`: a `Trip` is anything a player does with the whole body until it is done or broken off.
  `Journeys` counts the time, sets back and breaks off, for any of them. Another way to travel is one more
  `Trip` with its own destination, and one more `JourneyPicture` under the name it gives.
- `obol/`: the coin. `Asks` holds the open questions, only while the server runs; `Companions` the pairs
  (`data/slop_vigils_companions.dat`, one entry per pair, so it never holds for only one of them); `VisitTrip` is the
  journey. The coin is only looked for, never taken, so no interruption can cost or double it.
- The pool is one small picture, painted 40 times a second while it is seen. For each of its pixels the look is thrown
  back by the water and followed to the ferryman's boxes, who stands there for nobody else. The body is only drawn
  lower and the ground hides it; on the server the player stands where they stood.
- The land around the other fire is loaded from the start of the journey, without waiting for it. If it isn't
  there at the end the traveler waits, seeing, for at most 20 seconds.
- The keeper at rest is a part of the land like any block. Only flames, coals, sparks and smoke are drawn
  anew each frame, from one small picture that all fires share.
- The coin and the ferryman come from `art/scripts/export_obol.mjs`.
- The figure comes from `art/scripts/keepers.mjs`. After changing it run `node export.mjs` there. The ember comes
  from `items.mjs`, and `node ember_item.mjs` writes its pictures and models.
