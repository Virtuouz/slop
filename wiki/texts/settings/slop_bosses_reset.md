title: Arena reset
for: server

How an arena is cleared of what players built. A mistake in this file refuses a new reset, as it deletes for good.

The record includes blocks that [Slop Core](/mods/core/) saw players place before Slop Bosses was installed.

- `mode`: `everything` clears all that doesn't belong there, `recorded` only what somebody was seen placing, and `off` nothing. `off` also halts one that is running.
- `always_stays`: Blocks that are never removed.
- `millis_per_tick`: The most time a reset takes in each tick, in milliseconds.
- `max_stacks_per_tick`: The most stacks of items that containers drop in each tick.
