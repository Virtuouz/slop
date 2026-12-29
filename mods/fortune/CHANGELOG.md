# Unreleased

- Clarify gear scaling and command messages for default odds and missing mob tiers.

- What mobs with an occupation of Slop Occupations carry follows the players as chests do. Needs Slop Core 0.67.0.
- A file of odds with a mistake is left out whole, as the log says. Before, the part that could be read counted.
- Weapons and armor in chests follow how well the players nearby are equipped. Most are a little worse than what
  they have, some about as good and a few clearly better.
- With Mob Affixes, natural mobs do too: with better gear, ordinary ones get rarer and Iron ones common.
- Groups count by their average. In a place of Slop POI everybody inside counts together.
- Enchantments don't count for what the world gives you. A settings file that never changed their points takes
  over 0.
- Changing clothes gains nothing: what counts rises at once and falls over a day of played time.
- All odds are data files. Operators can look at them with `/slopfortune`.
- Needs Slop Core 0.53.0, which now judges gear. Nothing about the numbers changes.
