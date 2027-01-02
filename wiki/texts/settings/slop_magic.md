title: Slop Magic
for: server

How strictly a traced sigil is judged, and what spells are worth. `/slop reload` reads it again.

- `judging.tolerance`: Multiplies all distances below. 2 forgives twice as much.
- `judging.rough_distance`: How far off a trace may be on average to pass at all, where 1 is half the sigil's width.
- `judging.clean_distance`: The same for a clean trace.
- `judging.flawless_distance`: The same for a flawless trace.
- `judging.worst_factor`: How many times as far a trace may be off where it fits worst.
- `judging.flawless_seconds_per_length`: The most time a flawless trace takes. The sigils are 3.2 to 7.8 long.
- `trace_seconds`: How long a sigil may take before it is judged as it is.
- `wait_seconds`: How long a finished spell waits in the hand.
- `fizzle_seconds`: The cooldown of a failed or lost spell.
- `cooldown_factor`: Multiplies all cooldowns.
- `walk_speed`: Speed while tracing, where 1 is normal.
- `rough_strength`: What a rough trace is worth, where 1 is the spell's normal strength.
- `clean_strength`: The same for a clean trace.
- `flawless_strength`: The same for a flawless trace.
- `staff_strength`: Staff spell strength as a fraction of a clean trace’s strength.
- `blow`: Base damage per blow for the prototype wand and spell book. Spells use this unit of damage. Iron deals 6 per blow and netherite deals 8.
- `bolt.damage`: Damage per shot for the prototype wand only. A crafted wand uses its weapon damage. Existing servers keep their saved value. To use the new default, set this field to the value shown here and run `/slop reload`.
- `bolt.seconds`: Cooldown between prototype wand shots in seconds.
- `bolt.speed`: How fast a bolt flies, in blocks per second.
- `bolt.range`: How far a bolt flies, in blocks.
- `staff_force.first`: How far the first blast from a marked trial staff pushes the caster back.
- `staff_force.second`: How far the second blast pushes the caster back.
- `staff_force.third`: How far the third blast pushes the caster back.
- `staff_force.beam`: Recoil distance for the trial staff beam.
- `staff_force.push1`: How far the first blast pushes an ordinary target.
- `staff_force.push2`: How far the second blast pushes an ordinary target.
- `staff_force.push3`: How far the third blast pushes an ordinary target.
- `staff_force.boss`: Push against a boss hit by a trial staff blast.
