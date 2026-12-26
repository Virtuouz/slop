# Slop Downed

For Minecraft 1.21.1 with Fabric. Whoever would die falls instead, and bleeds out unless somebody
helps them up. It needs Slop Core, which its jar brings along, and none of the other Slop mods.

- **Going down.** You have 20 health of your own on the ground and lose it over 30 seconds. Every hit
  takes more. A Totem of Undying comes first and works as always.
- **While down** you crawl, look around and chat. You can't attack, use items or blocks, jump, ride or
  open your inventory, and nothing heals you. Holding
  **Backspace** for a second gives up.
- **Helping.** Another player holds the use key on you for 4 seconds. A hit on either of you breaks it
  off. You get up with 30% of your health. Several helpers aren't faster. The bleeding
  stands still while somebody helps, but hits still hurt and kill.
- **Again.** Each further time within 5 minutes of the last you bleed twice as fast. A death ends that.
- **Alone** you go down too, but nobody gets you up.
- **Dying** on the ground is an ordinary death by what brought you down, with its message, drops,
  statistics and credit. `keepInventory` holds.
- **Leaving** is no way out. The time you are away counts as bleeding, as long as the server runs.
  Whoever comes back too late dies then and there.
- **Mobs** turn from you to somebody who stands, if they see one. Otherwise they go on with you.
- The void and `/kill` kill at once. So does all damage in the tag below.

## Who needs it

The server. Players without the mod can join: they read in the chat and above the hotbar what others see on
the screen, and give up with `/downed give_up`. Their own view stays at standing height, as only a
player's own game can lower it. Everyone else sees them crawl.

## With Slop Combat

Slop Downed needs no other mod, and then uses the game's own poses. With Slop Combat in a player's
game the movements are drawn, also for the hands in their own view:

- **Falling** forward onto knees and hands, or arched over if the blow came from behind.
- **Crawling** on one forearm, the other arm at the wound, the legs trailing. Whoever lies still
  breathes, and sinks further the less time is left.
- **Helping** on one knee with both hands, the weapon laid down beside them. Both look at each other.
- **Getting up** by the helper's hand. Of several helpers the first one pulls. Moving or striking
  breaks it off.
- **Dying**, sinking down.

This is only for looks: times, reach, health and hitboxes stay the same, and the view is never
moved. `drawn_animations` in Slop Combat's `slop_combat_client.json` turns it off.

A resource pack can replace the files in `assets/slop_downed/slop_combat/body`: `fall`,
`fall_from_behind`, `crawl`, `helped`, `help`, `rise`, `pull` (the helper's side of `rise`),
`rise_alone` and `die`. Falling is given 1.1 seconds and getting up 1.3, however long a file is.
Slop Combat's README explains what is in them.

## Settings

`config/slop_downed.json`, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off, everybody dies as in vanilla, and those who are down get up |
| `downed_health` | `20` | The health you have on the ground, in points |
| `bleed_seconds` | `30` | How long that lasts if nothing hits you |
| `help_seconds` | `4` | How long somebody has to help |
| `risen_health_percent` | `30` | The part of your health you get up with |
| `again_minutes` | `5` | How long after going down the next time is worse |
| `again_factor` | `2` | How much faster you bleed then, each time |
| `crawl_speed_percent` | `20` | How fast you crawl, next to walking |
| `give_up_seconds` | `1` | How long the key has to be held to give up, 0 for at once |

Operators can use `/downed down <players>` and `/downed up <players>`.

## For data packs

**Damage that kills at once** goes into the damage type tag `slop_downed:kills_for_good`.

**Items that work as always while down** go into the item tag `slop_downed:usable_while_down`.

**Mobs that never turn away** go into the entity type tag `slop_downed:keeps_its_target`.

**Ways to get up** are files in `data/<namespace>/slop_way_up/<name>.json`. The mod comes with none. This
one is a potion that you drop to get up by yourself:

```json
{
  "how": "drop",
  "item": { "items": "minecraft:potion", "predicates": { "minecraft:potion_contents": "minecraft:strong_healing" } },
  "health_percent": 40
}
```

| Field | Meaning |
|---|---|
| `how` | `help`: somebody else holds the use key on them with the item. `use`: they hold it themselves. `drop`: they drop it |
| `item` | An item predicate, as in advancements |
| `seconds` | How long it takes, 0 without it. Not for `drop` |
| `health_percent` | The part of their health they get up with |
| `uses_up` | Whether one item is used up, `true` without it |

A `use` item has to be named in `items`. Players' games then know which items to ask the server about.

## For mods

Whether somebody is down is in the core: `Downed.is(player)`. Everything else is in
`io.github.virtuouz.slop.downed.api`:

- `GettingUp.now` gets somebody up at once. That one call is enough for an item of your own.
- `GettingUp.register` adds a `Way` that takes time or costs something, and `GettingUp.goOn` keeps it going.
- `ItemsWhileDown.allow` lets items through.
- `DownedEvents` has events for going down and getting up, and can forbid either.

A death at the end is an ordinary one. Fabric's death events come then, and not when somebody goes down.
