# Small encounters

The first round (#226): the Lantern Line, the Bell Under the Ground and the Borrowed Face.
The fourth is the Second Campfire, with Slop Graves. This page describes their rules and numbers.
The Host needs Slop Weapons for the biters and gem. Both the Host and the Second Campfire start disabled.

## What an encounter is

An encounter is an ordinary event file of [Slop Events](../mods/events/README.md) with one phase and
one action. The file says when it may begin, how rare it is, how strong it is and which look it uses.
The action, in code, tells the story and decides when it is over.

```json
{
  "quiet": true,
  "director": { "kind": "small", "weight": 3, "pause_seconds": 9600 },
  "conditions": { "dimension": "minecraft:overworld", "floor": "natural", "home_blocks": 48 },
  "radius": 48,
  "phases": [{ "name": "The Bell Under the Ground", "ticks": 6000,
    "actions": [{ "id": "slop_events:buried_bell", "look": "buried_bell", "health": 60, "damage": 9 }] }],
  "reward": "slop_events:encounter"
}
```

The engine got four small additions for this and keeps its shape:

| Addition | What for |
|---|---|
| `quiet` in an event | No lines in chat. Players find out by what they see and hear |
| `home_blocks` in the conditions | Refuses to begin if somebody online sleeps within so many blocks, villagers live there or players have built there |
| An encounter ends itself, and names who has earned the bag | Being near is worth nothing |
| The middle of an encounter can move | The lanterns cross the land, and those who follow stay in the event |

**Begins.** The director draws it like any small event. A command can start it too.

**Is noticed first.** By lights from afar, a bell below, or somebody waving. Nothing is hurt before that.

**Can be left alone.** Each has a way that takes nothing but patience, and each ends when everybody has gone.

**Never** inside or beside a home or a village, and never beside a boss: each encounter looks around every two
seconds and is gone if a boss is within 96 blocks or its figures come within 24 blocks of a home. A big
event that begins sweeps it aside. One that changes the sky, such as the Blood Moon, does so in the whole
dimension, and no encounter begins there until it is over.

**Leaves nothing.** The figures belong to the run. They are never saved, can't change dimension, drop
nothing and are removed with it. After a restart an encounter is over instead of going on. The only
rewards the world keeps are earned bags or one recovered item.

**Figures** have no entity type of their own, because Slop Events may run on a server whose players
don't have it. The server moves a mob of its own that the game knows as a husk, and tells players
with the mod which look and state it has. Others see a husk with a lantern, a bell or a player's head.
Models are files in `assets/slop_events/figure`, drawn by `mods/events/art/scripts/figures.mjs`. The looks
that weren't chosen are in `mods/events/art/variant_b`.

## The encounters

### The Lantern Line

Late at night, seven lights come out of the dark, one after the other, and cross 22 blocks away.
They make no sound. Their place number five is empty. They come where the land lets most of them be
seen, in front of the player if it can. If hills or woods hide more than half, they don't come.

- **Join.** Whoever steps into the empty place gets a small light that shows it. The line now goes at
  the walker's pace, up to almost a normal walk. Three seconds out of place and the light goes out;
  one can step back in.
- **The end of the way.** They go to the nearest place of the POI engine 120 to 600 blocks away. Without
  one it is a ruined portal, a temple, a hut, an igloo, a beached wreck or trail ruins. They bow, and
  the lights go out from the back to the front. If they know no place, they stop at dawn.
  They choose no place beyond the sea or a river, and are gone rather than lead anybody more than
  20 blocks out over water. That counts as an end of the way too, and so does a village on it.
  Everyone who went along within 14 blocks for half a minute while the place was taken gets a bag.
- **Strike one.** All lights go out in the same moment. For four seconds they stand in the dark and look
  at whoever struck. Then nobody is there. They can't be hurt, and they don't hurt.
- **Leave them.** They go on and are gone at 72 blocks.
- **Several players** all see the same line. There is one empty place. The others can walk beside it.

### The Bell Under the Ground

Every four and a half seconds a dull bell sounds from below, and the earth trembles above it. At first
it is quiet and off to one side, and with each step nearer it is louder and closer beneath. It hears
running and jumping, and knocks back from below so that one can find that out.

Each stroke can also be seen. A furrow of trembling earth runs to where it is now, and the ground around
everybody trembles in a ring that closes in. With each quiet stroke the ring gets weaker. When it moves
on, the ring opens and the furrow runs away.

- **Run or jump,** and with each stroke it is a step nearer. At the fourth it comes up where it last
  heard somebody. The ground shakes in a ring there for 1.7 seconds first.
- **Walk,** and it neither comes nor goes. After fourteen strokes it loses interest.
- **Stand still for three strokes** and it moves on.
- **Above the ground** it is as blind as below. It strikes where it last heard somebody run, jump or
  hit it, 0.9 seconds after raising its arms. Then its hands are stuck for 1.7 seconds. Hit, *walk*
  aside, hit again. Ten seconds of silence, or running away, and it digs itself in.
- **Several players** all hear it. It follows whoever was loud last.

### The Borrowed Face

By day somebody stands 18 to 28 blocks away, in plain sight, and waves until they are looked at. No name is over their head.

- **Whose face.** Somebody else who is online. Alone in a world, the player's own.
  `borrow_player_skins: false` turns that off for a server, `/borrowed_face keep` for one player.
  If nobody lends a face, it wears one of the game's own skins. All players see the same one.
- **It copies** steps, jumps, sneaking, looks and blows of the player it waved at, mirrored and 0.8 seconds
  late, and keeps 11 blocks away.
- **Block or roll,** and when its turn comes it can't. It freezes, the skin slides down, and for
  2.3 seconds it can be hit freely. Hitting it or getting hold of it does the same.
- **Bare,** it only knows how to throw itself at them: 0.85 seconds of crouching, the last quarter
  without turning, then a leap. Step aside, or block it, and it staggers for 2.5 seconds. It gives up if
  it can't get at anybody for a quarter of a minute. It gets hold of them at arm's length, and otherwise
  steps back to three blocks, so that one always sees what one fights.
- **Leave it.** Turn away for ten seconds, or go, and it isn't there any more.

### The Second Campfire

Smoke by day and a small fire by night, 22 to 28 blocks away. The chest gives a low chime
as you approach. The bedroll still steams. With Vigils the keeper looks like the last
fire you know that belongs to you. A loaded fire also gives its facing, the position and direction
of a nearby bed and the position of a nearby chest. Otherwise a plain fire or the usual arrangement fills the gaps.

- **When.** Disabled until [enabled](../mods/events/README.md#the-second-campfire).
  Weight 3, three hours between draws at least. Any time on the Overworld surface outside
  peaceful difficulty. The starting player needs at least three quarters health, freedom
  to fight and a [confirmed loss](graves.md#the-second-campfire) from their last death.
- **Leave it.** Only that player can open the chest. Looking costs nothing. A blow breaks
  the chest without dropping anything. The fire and bedding are temporary displays.
  There is nowhere to sleep and no way to travel.
- **Take it.** A whole stack goes straight into inventory. With Events on the client the
  sleeper stops breathing, turns its head, sits up, reaches for the sword and rises.
  The client poses the usual husk and its armor. Other clients see vanilla movements.
  The first 2½ seconds are safe. After that it closes, raises its arms for 13 ticks,
  and hits within three blocks if it can see you. The next swing takes at least 36 ticks.
  Give up the whole stack or move more than 32 blocks from the fire and it stops. No bag.
- **Strength.** The best carried weapon and worn armor count by gear score. At 100 the
  wanderer has 30 health and hits for 8 before armor. Both scale from 70% to 135%.
  Below 85 it wears leather and draws stone. At 85 it gets mail and iron, at 115 an iron
  coat, mail leggings and a diamond blade. It drops none of this.

## Numbers

| | Lantern Line | Bell | Borrowed Face | Second Campfire | Host |
|---|---|---|---|---|---|
| Rests after it was drawn | 3 h played | 2 h 40 | 4 h | 3 h | 4 h |
| Weight | 3 | 3 | 2 | 3 | 1 |
| Time of day | about 23:00 to 2:30 | any | sunrise to sunset | any | any |
| Health | can't be hurt | 60 | 45 | 21 to 41 | 44 |
| A hit | none | 9 | 8 | 5.6 to 10.8 | 2 |

With the Host and the Second Campfire disabled, calculated with the director's defaults (a small date every 1½ days on average) for a player who spends
30 to 60 % of the time at home: one encounter in 1½ to 2¼ hours of play. The Bell every 3 to 4 hours, the
Face every 5 to 6, the Line every 7 to 10, and never for those who sleep through every night. The director
itself is off until a server turns it on.
