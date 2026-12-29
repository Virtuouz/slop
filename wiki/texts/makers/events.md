title: Events in a data pack
state: done
label: mod:events

An event can be a short encounter on the road or last through the night. The same file describes both.

### Try the example
Remove `slop_events:example` from `disabled` in `config/slop_events.json` and run `/slop reload`. Stand on open ground in the Overworld. Run `/slop_events why slop_events:example`, then `/slop_events start slop_events:example`.

{{example mods/events/src/main/resources/data/slop_events/slop_event/example.json}}

### Make your own
Copy that file to `data/watch/slop_event/path.json` in your pack. Remove `trigger` and `director` to start it only by hand. Change `count` or the phase lengths, run `/reload`, then `/slop_events start watch:path`. You can use the example's other files even with its event switched off.

- `trigger` listens for a [signal](/makers/facts/). The first eligible player it names becomes the center. If it names nobody, any eligible player can start it.
- `conditions` can check [facts and a gate](/makers/facts/), `dimension`, `biome`, `min_y`, `max_y`, the `floor` below the player (`placed` or `natural`), nearby `players`, time of day (`from` and `to`), `moon` and `weather`. `home_blocks` keeps it that far from where players sleep or have built, and from villages.
- `name` is what players read in chat. Without it they see the ID.
- Add `"surface": true` to `conditions` if somebody has to stand within 12 blocks of the surface. Events with creatures never start on peaceful difficulty.
- In `director`, `wait_seconds` holds a due date open for an event with a rare hour, such as one night in eight.
- `quiet` keeps the event out of chat, for encounters that players should find out about by themselves.
- In `conditions`, `lost_items` requires Slop Graves, a confirmed loss from the starting player’s last death and a player well enough to fight.
- `radius` is the distance in blocks from the starting place. Set `grace_seconds` to give players time to return or respawn. The default is 10 seconds. While nobody is in range, the event clock stands still.
- `sky` names a client look by ID for the whole event. Its stage follows the phase number starting at zero. Players without the look still get chat.
- Set `sky_everywhere` to `true` to show that sky to everyone in the dimension, not only within `radius`. Creatures, chat and rewards stay within `radius`.
- Set `prevent_sleep` to `true` to keep beds from skipping time throughout the event dimension. Players can still set their spawn.
- Use `until_time` on a phase to advance at or after a time of day from 0 to 23999. Its tick limit still applies. Use `"end": {"sunrise": true}` to finish at the next day boundary even during a pause.
- Each phase needs a `name` and `ticks`. Add a `title`, a [scene](/makers/scenes/) of titles and sounds, or `actions` by ID. A missing action leaves just that event off.
- A wave tries to place its creatures on clear ground behind cover. Use `minecraft:spider`, `minecraft:cave_spider` or `minecraft:endermite`. After 20 attempts a creature can also appear at least 24 blocks from everyone, or at least 12 blocks away and behind everyone. A small circle can use the farthest edge. A partial wave continues. If none can appear, the event ends without rewards. Check `/slop_events why` for the reason. The limit includes those waiting for a place.
- `until` advances early when a fact condition holds, or with `clear` when no creatures remain. The last phase or the total limit in `end.ticks` finishes the event.
- `end.success` controls rewards and completion signals. The default for events with a swarm is `clear`. Every attacker must be dead and no spawns pending when the event ends. Other events, including ordinary waves, default to `survive`, so holding out until the end wins. Set either value explicitly to change it. Use `"until": "clear"` on the final combat phase to finish early on the last kill.
- `reward` is a [loot bag](/makers/loot-bags/) ID. Players qualify by dealing damage, or by spending enough time nearby and being there during the finishing phase. The signal in `end.signal` carries the event ID, the outcome `survived` and everyone who took part.

### Send a swarm
Remove `slop_events:swarm` from `disabled`, run `/slop reload` and try `/slop_events start slop_events:swarm` inside a surface house. Use a test world. Attackers can break real blocks. The example starts only by command.

{{example mods/events/src/main/resources/data/slop_events/slop_event/swarm.json}}

- Copy the action into any phase. Use `minecraft:vindicator` or `minecraft:endermite`. Each additional nearby player adds `per_player` to `count` before director pressure and the mob cap.
- `leader` names an optional provider for the first attacker, such as `slop_mob_affixes:netherite`. If unavailable, that attacker gets double health and a diamond helmet. It counts toward the cap.
- `blocks` limits the whole swarm. Set it to zero for no damage. One attacker at a time spends `break_ticks` on each breach. Both door halves cost one block. Restarts keep the remaining budget.
- Replace the block tag in `data/slop_events/tags/block/swarm_breakable.json` to narrow the list or add simple weak blocks. The tag cannot override storage and fluid checks or `mobGriefing`.
- The swarm surveys nearby players’ homes and hunts the nearest defender it can reach by a shared route. Leave room for dry ground outside the walls. A path can lead up or down as much as 12 blocks. A swarm that cannot appear cancels the event without a reward.

### Let the director choose
Set `director.enabled` in `config/slop_events.json` to `true` to start or `false` to pause. Run `/slop reload` in game. Use `/slop_events director` to see the schedule and check eligibility. Only events with a `director` entry enter the draw.

A blocked date gets another check every five played seconds. By default a big date can wait {slop_events.director.pace.big_wait_seconds} seconds and a small one {slop_events.director.pace.small_wait_seconds}. Both waits survive a restart. Turning off the director or leaving the server empty pauses them. The next gap begins when the event starts or the wait runs out.

- `kind` is `big` for a world event or `small` for an encounter.
- `weight` gives the relative chance among eligible events of that kind. The previous winner usually sits out if another event fits.
- `pause_seconds` keeps this event out for that many played seconds after a start anywhere.
- Use `conditions.facts` to require progress. To change what adds pressure, pick a different world fact in the settings or replace this rule.

{{example mods/events/src/main/resources/data/slop_events/slop_fact/bosses_defeated.json}}

### Remember the result
This file records the example's completion for the world and each participant. Change the event ID in `where` and the fact name for your own event.

{{example mods/events/src/main/resources/data/slop_events/slop_fact/example.json}}
