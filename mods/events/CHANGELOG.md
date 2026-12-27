# Unreleased

- Add three small encounters as drafts: the Lantern Line, the Bell Under the Ground and the
  Borrowed Face. Players with the mod see figures of their own, others see husks in disguise.
- Add `quiet` for events without chat lines, and the condition `home_blocks`. A big event
  sweeps quiet encounters aside.
- Let players keep their skin from the Borrowed Face with `/borrowed_face keep`, and servers
  with `borrow_player_skins`.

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
