# What a weapon ability adds

Aim for about 15% over repeated light combos. Each cell gives ordinary damage per second →
damage per second with the ability (change), in multiples of a plain swing. The group column sums
damage to all three enemies. A dash means the ability is still pending (#525, #526).

| Kind | Ability | One | Group | Boss |
|---|---|---|---|---|
| Sword | Passing Cut (original ×1.7) | 1.600 → 1.593 (−0.46%) | 4.050 → 4.130 (+1.97%) | 1.600 → 1.593 (−0.46%) |
| Sword | Passing Cut (×3.5) | 1.600 → 1.815 (+13.43%) | 4.050 → 4.796 (+18.43%) | 1.600 → 1.815 (+13.43%) |
| Short sword | Beat | — | — | — |
| Dagger | Slip | — | — | — |
| Greatsword | Unbroken | — | — | — |
| Mace | Cracked Armor | — | — | — |
| Battle axe | Reckless | — | — | — |
| Hatchet | Thrown and Back | — | — | — |
| Sickle | Reap | — | — | — |
| Hammer | Aftershock | — | — | — |
| Scythe | Loosed Ring | — | — | — |
| Spear | Vault | — | — | — |
| Ultra greatsword | Planted Blade | — | — | — |

Only Passing Cut’s damage changed. At ×1.7 it barely paid for the taps it displaced.
At ×3.5 the mean gain across these three cases is 15.10%, with the greatest gain where
the high cut misses one enemy. The cooldown stays at eight seconds.

## Repeating the measurement

Run `./gradlew :mods:combat:test --tests '*AbilityBalanceTest'`, then
`python3 docs/combat-moves/balance.py sword`. The test plays the shipped graphs and blade
paths through [Trace](../combat-engine.md#test-traces). It checks the counts in
[sword-balance.json](../../mods/combat/src/test/resources/sword-balance.json) that the script uses.

- Fixed feet and aim isolate the cut from the glide. One enemy stands 1.2 blocks ahead.
  The group adds one 0.7 blocks to each side. The boss is a box two blocks wide and three high,
  with its front at the same distance. No armor, enchantments, critical hits or boss mechanics.
- At 1.6 swings per second, each cut hits once on one enemy and on the boss. In the group,
  wrath, middle and high hit 3, 3 and 2 respectively. Passing Cut hits 3.
- The script follows the light links, inserting the ability at the first move boundary at or
  after its cooldown, then resuming the same next light. It counts a whole repeating cycle
  (same next light and remaining cooldown), so neither an opening burst nor a partial last
  combo biases the result. Two uses in 324 ticks leave 280 ticks for seven combos.
  Each 22-tick cut displaces 1.76 swings of ordinary single-target damage.

## Shared states, defence and chains

`StateGameTest.crackedHelpsEveryAttackerOnce` uses the test pack's Cracked state. While active,
one point per attacker becomes 1.2 solo and four points become 4.8 as a party, whether one
player applies it or all four do. This checks sharing and renewal only. Measure uptime and the
party's gain over a whole fight when the mace ability ships.

For defence, compare damage taken against the same attacks with and without the ability.
Timing, positioning and damage avoided in actual play remain unchecked. No shipped weapon has
two playable abilities yet. Measure Zergit's Slip and Overrun together once Slip exists.
