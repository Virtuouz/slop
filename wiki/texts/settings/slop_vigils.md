title: Slop Vigils
for: server

`/slop reload` reads it again.

- `travel_seconds`: How long you turn to ash.
- `combat_travel_seconds`: The same in a fight.
- `combat_seconds`: How long after a blow you still count as in a fight. 0 for never.
- `hit_setback_seconds`: How much of it a hit takes back.
- `rest_minutes`: Travel cooldown in minutes. Time counts only while the server is running.
- `resting_seconds`: Seconds you must rest at a fire to unlock it as a destination.
- `needs_resting`: Off, everybody can travel to every public fire without having been there.
- `stay_within`: How many blocks you may be pushed until the journey breaks off.
- `arrive_within`: How many blocks from the fire, or the other player, safe ground is looked for.
- `land_seconds`: How long you wait at most for land that is still loading, or for a safe landing beside the other player to open up.
- `only_owner_breaks`: Off, anybody can take a fire down.
- `coin.free`: Whether the first fire that knows you gives you a coin if you carry none.
- `coin.ingots`: How much silver a coin costs at an anvil, next to an ender pearl. 0 for no recipe.
- `coin.ask_seconds`: How long somebody has to answer.
- `coin.ask_again_seconds`: How long you can't ask the same player again without a yes.
- `out_during` (surprise): The events during which the fires of their dimension are out.
- `embers.minutes`: How long an ember glows, while the server runs. 0 for ever.
- `embers.invite`: Whether an ember from its owner lets a friend use a private fire. Off, a private fire is for its owner alone, and the ember only shows where it is.
- `embers.chests`: The loot tables that may hold an ember of a distant fire. None is found until a place of the world has a fire.
- `from_bosses`: How many campfires lie in each bag of a boss with its own story. 0 for none. `/reload` applies a change.
