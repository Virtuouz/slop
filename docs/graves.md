# Graves

How [Slop Graves](../mods/graves/README.md) works inside: what is saved where, how a grave lives and
ends, and what other mods can ask it. The rules themselves were settled in #507.

**The one promise: no item is lost or doubled.** The saved grave is the truth. What stands in the
world only shows it.

## What is saved where

| What | Where | Written |
|---|---|---|
| A grave: owner, place, cause, items with their slots, experience, state | `data/slop_graves/<id>.dat` in the world, a file each | At once with every change, as a new file that then replaces the old |
| The time graves have left, and what nobody picked up of the last that popped | `data/slop_graves.dat` | With the world. After a crash a grave has a few minutes more |
| How many moves between them and graves a player has made | The player's own file | At once with every move |
| Where a player last stood on solid ground | The player's own file | With the player |

A grave that can't be read is left alone and logged. An item that can't be read, as its mod is
missing, stays in the grave's file as it is until the mod is back.

## The life of a grave

```
death ──> STANDING ──time is up──> DUE ──somebody is near──> POPPING ──> gone
             │          │           │
             │          └──(good enough, or a mod says so)──> SAVED
             └──emptied──> gone     (DUE and SAVED can be emptied too)
```

- **STANDING.** Its time runs while the owner is online. Only the owner opens it, unless
  `open_to_all` is on.
- When the time is up, the grave is judged once, wherever it is. If it is worth enough, or a
  `TIME_UP` listener wants to save it, it is **SAVED**: out of the world, but kept. The owner is told
  then or on joining; the grave remembers until they were.
- **DUE.** Otherwise it pops once a player who isn't a spectator is within 48 blocks and the area is
  loaded.
- **POPPING** lasts less than a tick. Only a crash leaves a grave in it.

## What a grave is worth

Judges come from data packs, `data/<namespace>/slop_graves/judge/<name>.json`. Each looks at all
that is in the grave, also inside containers, bundles and backpacks, and says how far it comes toward
its own mark. The highest counts, and from `save_mark` (1) on the grave is saved.

- `{"type": "slop_graves:gear"}`, the one that comes with the mod: the best set of weapon and four
  pieces of armor against a set of crafted diamond, without enchantments (`GearWorth` in the core).
- `{"type": "slop_graves:items", "mark": 64, "values": {"#c:gems/diamond": 1}}`: adds up the values
  of items and tags, for ores and materials later. None ships.

The number is kept with a saved grave (`Grave.worth`), for the price.

## Moves, and a crash between two files

Players and graves are in different files, so a crash can fall between two writes. Each time items go
from a player into a grave or back, that move gets the player's next number:

1. The grave's file is written with the number. If that fails, nothing has happened: at a death the
   items drop as usual.
2. The player's items and their own number change, and the player is saved.
3. The grave's file forgets the number.

On joining, the numbers are compared. A move that the player's file doesn't know never happened:

- A **death** it doesn't know: the player still has everything, so the grave is put aside in
  `data/slop_graves/undone`, for operators to look at.
- **Taking** it doesn't know: the items go back into the grave.

The host of a singleplayer world is loaded from `level.dat`, which is only written with the world. For
them step 3 waits for that, and no grave pops before its death is saved there too.

A player's file without a number was saved while the mod was missing. Then its time counts: deaths
after it are unknown to it. A player without a file has nothing that could be doubled, and keeps
their graves.

**Popping** begins with the flame, which goes gray and falls. For these 8 ticks the grave can't be used any more
but still has everything, and nothing of it is written: after a crash it simply stands there and pops again.
Then the items go from the grave into the world, within one tick, so that nobody can pick anything up in
between:

1. The grave's file says POPPING.
2. The items appear, each with a hidden mark that names the grave.
3. The entities of that one chunk are saved at once.
4. The grave's file is deleted.

If a grave is still POPPING after a start, its marks decide once the area is loaded: found, the items
are in the world and the grave goes. Not found, they never were, and it pops again.

## What could go wrong

| Case | What happens |
|---|---|
| Crash or restart at any point | As above. Each point has a test |
| The entity is removed by a command or another mod | It holds nothing, and a new one stands there within a second |
| Its area is unloaded | Nothing depends on the area. It isn't loaded for a grave either |
| Two players or two clicks in one tick | Everything happens on the server's thread, one after the other. The second finds what the first left |
| Full inventory | Worked out before anything moves. The rest stays in the grave, creative mode included |
| The void | The last solid ground the player stood on in that dimension. Without one, the nearest ground around, else in the air at the bottom of the world |
| The ground breaks later | It moves to firm ground within 16 blocks. Without any it hangs where it was |
| Death right after changing dimension | The grave is where the items would have dropped |
| Death while leaving the game | The player is saved once more, without the items |
| Second death at the same spot | The graves stand a block apart, each with its death message above it |

## The compass

The game's own compass with a `lodestone_tracker` that isn't tracked, so it points at any place and glints,
also for players without the mod. Custom data names the grave, its owner and a serial.

**One for each grave.** The owner's player file holds, for each grave, the serial of the newest compass and
whether they were handed it. It is saved together with their inventory, so a crash can't leave one without
the other. A compass stays while its grave stands in the world and, if its owner is online, its serial is the
newest. Any other goes where somebody comes upon it:

| Where | When it is looked at |
|---|---|
| Inventory and cursor | Twice a second |
| Chests, shulker boxes, other containers, also inside shulker boxes and bundles | As they are opened, and while open |
| Item frames, armor stands, mobs | When a player begins to see them, and when a grave ends |

**It never lies on the ground and never goes into a grave.** An item about to appear in the world that is a
compass, or holds one, loses it, and a death takes it out before anything drops. The grave's id then waits in
`data/slop_graves.dat` until its owner is online, and they get a new compass with the next serial. That covers
dropping it, a broken chest or frame, another player dying with it and leaving with it on the cursor. A second
compass with the same serial, as after a crash or from creative mode, goes while the owner has one on them.

A compass counts as handed out wherever its owner puts it. If it is lost in a way the server doesn't see,
such as `/clear` or the creative inventory's bin, `Graves.compass` gives a new one (the menu of deaths).

No recipe and no villager takes it, and a lodestone doesn't change it.

## Other mods at a death

The game and all other mods drop as they always do, but what they drop is caught on its way into the
world: every item entity that is added while `ServerPlayer.die` runs `dropAllDeathLoot`, and the
experience. This is after `ALLOW_DEATH`, where Slop Downed keeps players alive, so only the real
death counts. It follows that:

- Slots of other mods that drop there go in. They come back into the ordinary inventory, unless the mod has
  named its place, see below.
- What a mod keeps with the player, such as a soulbound item, never drops and so doesn't go in.
- What a mod drops later, for example in `AFTER_DEATH`, drops as usual.
- `keepInventory` and Curse of Vanishing are the game's own, and stay.
- Items on the cursor and in the crafting grid go in: the screen is closed first.
- **With another graves mod** the one that comes first has the items, never both. Most take the
  inventory before it drops. Then nothing is left for ours but perhaps the experience. Use only one:
  `enabled` switches ours off.
- An item that another mod makes so that it can't be saved drops as usual.

## In the world

The game's own kinds of entities, an `interaction` to click and a `text_display` with the death
message. So players without the mod can use a grave too, and texts come to them in English. Neither entity has physics, is saved or can be moved by pistons, water or
explosions.

**It never catches a blow, an arrow or a block.** For the server and for games with the mod, the
`interaction` is nothing that can be aimed at, so the crosshair, projectiles and Slop Combat's swings go
through it. The use button asks `Aim` first: is the player aiming at a grave they can open, and is no
creature and no block before it or in it? Then the game sends the same click as always. Sneaking skips that, as with a
chest, and each press opens only once, so that holding the button still raises a shield if the grave stays.
A game without the mod knows only the box of the `interaction`. It is half a block wide and 0.6 high: a blow at
the middle of a mob goes over it, but one aimed right at it hits nothing.

In deep water a grave stands on the bottom.

## The flame

Games with the mod draw it themselves (`FlameRenderer`), from the pictures of [the art](../mods/graves/art/README.md).
The server tells them two things (`Messages`), and `SeenGraves` keeps them:

- **How much time is left,** when they begin to see a grave, when its clock stops or runs on, and else
  every 30 seconds. In between their game counts by itself. `Picture` chooses the row for it.
- **That it popped or was saved,** with its place, to everybody within 64 blocks. The entity goes at once,
  and the picture plays there without it. For a grave that is emptied nothing is sent, and the flame is gone.

It is two flat pictures, the flame and the soot, drawn with the game's own render type for text in the
world: bright, in fog, hidden by walls. The flame is a little darker than its picture, because the films it was
chosen from showed it so. They had no halo either, so the art's `halo.png` isn't used. The soot lies on
the ground that is there, in pieces on stairs and slopes.

Players without the mod get particles instead (`Look`), and only they do.

## The menu of deaths

A screen for players with the mod (`DeathsScreen`), and `/graves` for everybody (`GravesCommand`). Both only
ask; the server (`Menu`) answers from `Graves.of` with the asker's own graves and nothing of their worth.

| Message | What it says |
|---|---|
| `menu_ask`, to the server | Send me my graves |
| `menu_compass`, to the server | The compass of this grave again: `Graves.compass` |
| `menu_list`, to the player | Up to 100 graves, the newest first, and what became of the last wish |

A foreign, unknown, emptied or saved grave is refused with the same answer, so that nothing is learned from
it. Each kind of wish is heard once in ten ticks; what comes sooner is dropped before anything is looked up.
The command's compass counts with the menu's. Operators have `/graves list <player>` and
`/graves give <player> <grave>`, which hands over a saved grave without a payment.

## The merchant

`Sorrow` is a war horse that looks for its dead rider. It is built like the graves: on the server one of the game's own
horses, never saved, so that players without the mod can join and see a black horse. What it sells is up to whoever
calls it:

| | |
|---|---|
| `Sorrow.come(level, pos, yaw, dealing)` | It steps out of the air more than 2 blocks behind `pos` and stops there after 11.3 seconds. `dealing` is asked whenever a player uses it. If it has nothing for them, it smells their hand |
| `isOpen()` | From 4 seconds after its first moment until `leave()`. The rest of it still arrives meanwhile |
| `begin(player)`, `end(player)` | It kneels while it has customers, any number at a time. One who dies, leaves or walks 10 blocks away is no longer one |
| `traded()` | It bows, once it kneels |
| `leave()` | It rises, walks out of the world in 12 seconds, and is removed |

Nothing harms or moves it, nobody rides, feeds or leads it. A blow makes it look round for its rider. After
a restart, or when its area was unloaded, it is gone, and has to be called again. So nothing that matters may be
kept in it.

The server names the clip (`Clip`, `Messages.Merchant`), before the horse itself is sent, or the whole horse would show
for a moment before it arrives. `SeenSorrows` keeps that, and `SorrowRenderer` draws it in place of the horse. This needs
GeckoLib in the player's game. Without it they see the black horse as well.

`/slop_graves sorrow <come|deal|trade|done|leave>` shows all of it, for operators. One that is called so sells too.

### When it comes

`Visits` expects a player after a death, on joining and when a grave of theirs is saved while they play, as long as they
have saved graves. Once a second it looks whether

- they are within 48 blocks of where they wake (their bed or campfire, else the world's spawn), alive and not `Held`,
- **nobody fights:** within 32 blocks no player struck or was struck in the last 10 seconds (`InCombat`), no mob is after a
  player, and there is no fight of a boss (`BossFights`), blood moon (`WorldEvents`) or raid,
- there is **room** (`Stand`): level, solid ground from 3 blocks behind it to 1 before it, without water or fire. First within sight
  of the place they wake, up to 12 blocks away, else under the open sky up to 24 away. If nothing is found three times,
  the player is told.

Players who wake within 24 blocks of each other share one. It waits 10 minutes of their time for each, not counting the time
they deal with it, and goes when nobody is left. A boss, a blood moon or a raid that begins drives it away, and it comes again
afterwards. None of this is saved: whoever joins again is expected again, for the whole time.

### Buying

`Deals` keeps only who is dealing with which Sorrow. A purchase is **one call on the server's thread**, `Graves.redeem`, so there
is no moment in which payment has left the player and the items haven't come. A crash inside it is a move like any other,
see above. So it needs nothing for leaving, dying or a restart, and customers can't get into each other's way.

The game asks with the grave and the price it showed. The server checks that the grave is saved and theirs, that a Sorrow that is open
is within 10 blocks, that they are alive and not held, that the price is still the same, and works out the payment (`Purse`:
single emeralds, then blocks, with change; none that has a name) before it takes anything. What doesn't fit stays in the grave, paid for.

Games with the mod get the screen (`DealMessages`, `DealScreen`). The others get a line in the chat for each grave with
`/slop_graves buy <grave> <price>` behind it, which is the same call. The chat needs no menu whose slots could be emptied, and shows any number of graves.

### Prices

`price × worth ^ price_growth`, at most `highest_price`: 24 × worth². A player sees the price, never the worth.

| What was in it | Worth | Emeralds |
|---|---|---|
| Crafted diamond | 1.00 | 24 |
| Crafted netherite | 1.14 | 31 |
| The best a chest holds (score 165) | 1.41 | 48 |
| The best a boss drops (score 265) | 2.27 | 124 |

It is worked out, not measured in play, from what the game's 1.21.1 trades and our loot give:

- **What it saves.** The same five pieces of diamond from villagers cost 79 to 149 emeralds, and need an armorer and a weaponsmith at
  their highest levels. New ones take 26 diamonds and lose the enchantments. So 24 is clearly the better deal, but not nothing.
- **Villagers.** One pays an emerald for 15 coal, 4 iron, 32 sticks or 20 wheat, up to 12 or 16 times before it restocks,
  twice a day. So one villager of the lowest level gives 16 emeralds at once, two give more than 24. That is nothing
  rare: 360 coal, or 96 iron, which somebody in diamond has mined on the way.
- **Loot.** A roll in our chests is emeralds in one of 5 to 16, 1 to 6 of them. `valuables` gives 1.4 a chest on average, `hoard`
  3.0. The bag of a blood moon can hold 4 to 9. So loot alone pays for diamond after 8 to 18 chests: a help, not the way.
- **Mining** emeralds only works in mountains, and isn't counted on.
- **Later gear** costs more than its worth, as whoever wears a boss's gear trades with many villagers: 124 is one round with eight of them.
- It is never lost for want of emeralds: the grave is kept until it is bought.

## For other mods

In `io.github.virtuouz.slop.graves.api`, on the server's thread:

| | For |
|---|---|
| `Graves.of(server, owner)`, `Graves.get(server, id)` | The menu and the compass. A `Grave` is a copy of how it is now |
| `Graves.compass(player, id)` | A new compass for a grave, in place of the old one: the menu |
| `Graves.give(player, id)` | Handing over a grave from anywhere, such as by operators. It doesn't ask whose it is |
| `Graves.addPlace(id, place)` | A place of the mod's own that players wear one item in, such as the back (Slop Packs) or a ring (#212) |
| `GraveEvents.BEGUN`, `GraveEvents.ENDED` | A grave stands. It was emptied, has popped or is saved |
| `GraveEvents.TIME_UP` | Saving a grave that wasn't worth enough |
| `Graves.saved(server, owner)` | The saved graves of a player, with `worth` and `paid`: the merchant (#515) |
| `Graves.redeem(player, id, pay)` | Selling one back to its owner. `pay` takes the price from the inventory, and is saved together with the items. What doesn't fit stays in the grave, paid for |
| `Graves.lost(server, owner)`, `Graves.takeLost(...)` | What came out of the last grave that popped and was gone before anybody picked it up. An encounter (#226) can give back a part of it without doubling anything |

**A place of its own** (`WornPlace`) says what is in it, whether it accepts a stack, and takes it. The mod still
drops the item itself at a death. The grave saves the place's ID with the item. On taking, the place is asked
before anything moves. If it is taken, says no or doesn't exist any more, the item goes into the inventory like
any other. Moves and crashes work as for the inventory, but only because what is worn is **saved in the
player's own file**. A mod that saves it elsewhere must not name a place.

A grave can move, so whoever shows the way asks for its position again. After a crash a grave can be
put aside or refilled when its owner joins, without an event: ask again on joining too.

## The Second Campfire

Graves answers `LastCamp.lost` for new deaths. A player attachment names the last death's
grave and is cleared on a death without one. It must match the last grave that popped, and
that grave must be gone. A saved grave never pops, even after a sale. The clocks also remember
the entity UUID of a marked drop that timed out, fell into the void or was destroyed.
A discard alone, older records and burnt boxes that can spill their contents do not qualify.

A chest shows one whole remaining stack. Gear score comes first, then rarity.
Random drop UUIDs settle ties the same way on every opening. Drops merge only with other
drops of the same grave. A merged stack keeps the origin of each unit. Partial pickups
leave only the remaining count eligible.

On a click the server checks owner, grave, drop, contents and room for the entire stack.
It creates `data/slop_graves/claimed/<grave UUID>` exclusively with one source UUID per
unit before removing the loss and giving the stack to the player. A stale save cannot
reopen that claim. If an older chunk brings the merged or separate drops back, the
receipt subtracts the claimed counts and clears the mark. Without a claim, a returning drop
invalidates its loss. A crash after writing the receipt but before saving the player may
forfeit this extra chance. The original grave and its ordinary transfers are unchanged.

## What tests can't show

- A crash of the whole computer: the files are written through to the disk, and whether a disk keeps
  that promise isn't in our hands. The entities are only written through with the server's
  `sync-chunk-writes`, which is on by default.
- A singleplayer world in which the game crashes in the first minutes after this mod was added, before
  the world was saved once, and after a death: `level.dat` says nothing then, and the grave stays
  although the player has their items back.
- A full disk while the player is saved. The game logs that and goes on.
- With `open_to_all`, a looter who is saved and an owner who is not, in one crash. On a server both
  are saved at once with each move, so the gap is a moment.
- Experience, which may come twice if the crash falls between the last two steps of popping. Items don't.
- A mod that takes a popped item off the ground without emptying it: it then counts as lost for `Graves.lost`.
- Other mods' slots and graves, which were not installed here. A stand-in in the tests drops from a slot of its own and
  keeps an item back.
