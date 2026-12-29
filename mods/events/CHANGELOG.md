# Unreleased

- Clarify event rewards, sleep restrictions and player skin permissions.

- Add the Host, a disabled wandering husk encounter. Slop Weapons supplies its biters and Hungerseed. Requires Slop Core 0.88.0.
- Add the Second Campfire, a quiet encounter with Slop Graves. It starts disabled,
  including on existing servers. With Slop Vigils the fire can look familiar.
  Take a whole lost stack to wake the wanderer. The client poses the sleeping husk,
  its waking and its sword arm without a separate model.
- Pass the winning event to each participant’s reward bag. Two events can share a bag and still offer different uniques. Requires Slop Core 0.75.0.

- Show the Blood Moon's sky to everyone in the Overworld, not only within 48 blocks of the
  attacked home. The attack itself stays there. Event files can do the same with
  `sky_everywhere`, and `WorldEvents.runningAt` then answers for the whole dimension.
- Add three small encounters: the Lantern Line, the Bell Under the Ground and the
  Borrowed Face. Players with the mod see figures of their own, others see husks in disguise.
- Add `quiet` for events without chat lines, and the condition `home_blocks`. A big event
  sweeps quiet encounters aside, and one with a sky keeps them out of its whole dimension.
- Let players keep their skin from the Borrowed Face with `/borrowed_face keep`, and servers
  with `borrow_player_skins`.

- Preserve running events when the host closes a single-player world. Include the time
  to the next phase or sunrise in the countdown.

- Add the Blood Moon, off even on upgrading an existing server. Three waves come after a
  warning. Sunrise sends any survivors away. Beating the last wave earns everyone who took
  part a bag. `blood_moon_sky` chooses between two looks, `wound` and `ring`.
- Let director entries hold a date open with `wait_seconds`, for events with a rare hour.
  Add the conditions `surface` and an event `name` for the chat, which now counts in minutes.
- Events with creatures no longer start on peaceful difficulty, and end if it is switched on.
- Let event files name a sky, prevent sleep, advance phases by time of day, end at
  dawn and ask for a swarm leader. Use a stronger vanilla mob if nobody supplies one.
- Clients with Slop Events can see the sky. Joining still only needs the server
  to have the mod. Includes Slop Core 0.51.0.

- Add `slop_events:swarm` and a disabled siege example. Attackers seek a nearby
  home or hunt the player in the field. They share routes and circle a sealed house.
- Let makers choose the size, growth and breach limits. Attackers can break tagged
  weak blocks with a visible warning. They respect `mobGriefing` and avoid storage,
  its supports and fluid spills. A restart keeps the remaining block budget.
- Share routes to nearby defenders across slopes, stairs and water. Let stranded
  attackers return out of sight on another side after a minute.
- Require a defeated swarm for rewards by default. Makers can choose `clear` or
  `survive` in `end.success`. Ordinary waves keep their survival rule.
- Tell players when a wave cannot appear and the event ends without a reward.

- Let the server schedule big events and small encounters from data packs. Both the
  director and the spider example start switched off.
- Count played time, share dates across groups, protect players after joining or dying,
  and avoid nearby bosses and running events. Save dates and pauses with the world.
- Retry blocked starts every five played seconds for up to ten minutes for a big event
  or two for a small encounter. Show the hold and time left. Keep the chosen group
  across retries and restarts. Leave downed and held players out as centers.
- Let a world fact raise the pace and wave size up to a configured ceiling.
  Inspect the schedule and each event with `/slop_events director`.

# 0.1.0

- Describe world events and encounters in data packs. Try the optional spider example.
- Start events with a command or a signal. Check facts, gates, time, moon, weather, place
  and nearby players. Play scenes, show titles, send waves and wait between phases.
- Resume at the saved phase after a restart. Remove creatures and effects when the event
  ends. Allow ten seconds by default to step back inside or respawn.
- Find safe sites on open ground, report waves that cannot appear and recall wandering
  or unloaded survivors. Let dying creatures finish their usual fall.
- Give separate loot bags for damage or enough time nearby including the finishing phase.
- Inspect, start, stop, skip and diagnose events with `/slop_events`.
