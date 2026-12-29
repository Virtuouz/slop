# Slop Graves

For Minecraft 1.21.1 with Fabric. What you lose at death waits for you in a grave. It needs Slop Core,
which its jar brings along, and none of the other Slop mods.

- **The grave** stands where you died, on the first ground below. Over lava it stands above the
  surface, and if you fell into the void, where you last stood. It is no block: nothing can break,
  push or cover it. A pale flame marks it that burns the wrong way up
  and pours down onto the ground.
- **Taking.** Use it, and everything goes back where it was. What doesn't fit stays inside.
- **Only you** can open it. A setting lets everybody.
- **Never in the way.** Blows, arrows and blocks go through it, as if it weren't there. Only your use button
  opens it, unless a mob or something to use comes first. Sneak to use what is behind it.
- **The compass.** You respawn holding a compass that points to the grave. Its name and tooltip say the
  dimension, the place and what killed you; in another dimension it says where to go instead. There is one
  for each grave. It can't be dropped, goes into no grave and no recipe, and vanishes when the grave is emptied,
  pops or is saved, wherever it lies. With a full inventory it waits for room.
- **The menu of deaths.** Press H, or the small flame button in the inventory: every grave of yours, the newest
  first, with what killed you, where it is, how far and how long it has left, and a button that gives its
  compass again. Saved graves are listed apart. `/graves` shows the same in the chat.
- **Experience** that would have dropped is in it too.
- **Time.** It stands for 30 minutes of your played time. While you are offline the clock stands still.
  Then it pops as soon as somebody is near, and the items lie there for anybody, as after an ordinary death.
  The flame shows it without numbers: calm at first, restless in the last quarter, thrown about in the last minutes.
- **No grave** with `keepInventory`, or if there is nothing to lose. Curse of Vanishing still destroys.
- **With Slop Downed** only the real death counts.

## Who needs it

The server. Players who have it too see the real flame. Without it they can join, and see and use graves: small blue flames, the
death message above it, and messages in English. In their games it has a small box at the ground, half a
block wide, which still catches a blow aimed right at it.

## Commands

| Command | Who | What it does |
|---|---|---|
| `/graves`, `/graves page <n>` | Everybody | Lists your graves |
| `/graves compass <grave>` | Everybody | A new compass, by the number in the list |
| `/graves list <player>` | Operators | Lists a player's graves, also while they are away |
| `/graves give <player> <grave>` | Operators | Hands a player what is in a grave of theirs, saved ones too |

## The merchant

A grave with gear as good as crafted diamond is saved when its time is up. Sorrow, a war horse that wears its dead rider's
mask, sells it back.

- **It comes** to where you wake, after a death, on joining or when a grave was just saved, and waits 10 minutes. Never into a fight, the
  fight of a boss, a blood moon or a raid. It needs level, open ground, also behind it.
- **Use it** and you see your own saved graves, what is in them, and the price in emeralds. Blocks of emerald count as nine, with change.
- **What doesn't fit** stays in the grave, paid for. Take it later, for nothing.
- **Several players** can deal with it at once. If you don't buy, the grave is kept, and Sorrow comes again.
- **By keyboard:** up and down choose the grave, left and right go through what is in it, Enter buys.
- **Without the mod in your game** it is a black horse, and you buy in the chat. To see it as it is, you also need GeckoLib.

## Settings

`config/slop_graves.json`, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off, items drop as in vanilla. Graves that stand already stay |
| `minutes` | `30` | How long a new grave stands, in played time of its owner |
| `open_to_all` | `false` | Whether everybody can open every grave |
| `save_mark` | `1` | How good the gear in a grave has to be to be saved. 1 is crafted diamond |
| `merchant.minutes` | `10` | How long Sorrow waits for a player, in their played time. 0: it never comes by itself |
| `merchant.calm_seconds` | `10` | How long nobody near may have fought before it comes |
| `merchant.price` | `24` | Emeralds for a grave with crafted diamond gear |
| `merchant.price_growth` | `2` | How fast better gear gets more expensive: twice as good costs 2 to the power of this as much. 0: all cost the same |
| `merchant.highest_price` | `192` | The most it asks for |

## Other mods

Whatever drops with you at death goes in, from other mods' slots as well. It comes back into the
ordinary inventory, or into its own slot if that mod says how: a pack of Slop Packs is on your back again. Don't use a second graves mod beside it: whichever comes first gets the items.

Mods can list graves, hand them over, hear of them and save one instead of letting it pop. See
[how it works](../../docs/graves.md).

With Slop Events, an encounter can return one stack that disappeared after your last grave
popped. It cannot take anything still lying there or anything saved for sale. Only new deaths
record the information needed for this.

## If a server crashed

Graves are files in `data/slop_graves` of the world. If a player was last saved before a death, they
still have their items, and that grave is put aside in `data/slop_graves/undone`. The log says so.
