title: Slop Events
for: server

Read at startup and with `/slop reload`.

- `config_version`: The server uses this to upgrade old files. Leave it in place.
- `disabled` (surprise): IDs to leave off. Upgrading adds the Second Campfire for files older than version 2 and the Host for files older than version 3. It keeps earlier choices.
- `blood_moon_sky` (surprise): The look of the Blood Moon, `wound` for a torn and bleeding moon or `ring` for a black one in a burning rim.
- `max_mobs`: Most creatures in one event, including those looking for a place to spawn.
- `participation_ticks`: Time nearby to count as a participant, added across visits. Players who qualify this way must also attend the finishing phase. Hurting an event creature qualifies by itself.
- `borrow_player_skins`: Whether an encounter may come wearing a player's skin. Each player can also say no with `/borrowed_face keep`.
- `director.enabled`: Schedule events that opt in. Switch off to pause future draws. Running events continue.
- `director.pace.big_seconds`: Mean time between world event draws, in played seconds before pressure.
- `director.pace.small_seconds`: Mean time between encounter draws, shared by all groups.
- `director.pace.big_wait_seconds`: How long a blocked world event can wait. Use multiples of five seconds, or zero to drop it at once.
- `director.pace.small_wait_seconds`: How long to retry an encounter with the same group. Use multiples of five seconds, or zero to drop it at once.
- `director.pace.spread_percent`: How far a random gap can fall above or below the mean, in percent.
- `director.pace.group_rest_seconds`: How long a group waits before it’s eligible for another encounter.
- `director.group_radius`: Players within this many blocks of each other in the same dimension belong to one group.
- `director.boss_radius`: How far to check for a boss in each direction, in blocks. Always covers the event area.
- `director.protection_seconds`: Time to settle after joining, dying, respawning or switching on the director.
- `director.max_running`: At this many events across the server the director starts no more.
- `director.pressure_fact`: World fact to count. By default the core records boss deaths for this.
- `director.step_percent`: How much each count adds to the frequency and wave size, in percent.
- `director.ceiling_percent`: Maximum increase in percent.
