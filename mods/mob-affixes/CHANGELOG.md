# Unreleased

- All seven titled minibosses have their own model, animations and attacks, and each is a different
  fight. The models need GeckoLib and are optional for players.
- Iron and Diamond mobs are much more common, and Leather a little less. A kill gives less iron and
  fewer diamonds. About 72% of mobs are ordinary.
- Mobs with a titled miniboss are called by their form from Leather to Diamond, and the titles
  players read are new, one for Netherite and one for Nether Star. IDs and commands stay the same.
- An older config is kept as `slop_mob_affixes.json.old`, and its tiers and rewards are reset to
  the new defaults.
- Mobs grow with their tier, and the Netherite and Nether Star bosses are giants. Their areas and
  warnings grow with them. The sizes and hitbox widths are in the config under `sizes`.
- Giant bosses step higher, break leaves and plants in their way (`giants` in the config), and move
  to a target that they can't reach.
- `/affix move` makes a titled miniboss use one of its moves.
- The settings of the titled minibosses have new names, so old values for them in the config are
  replaced by the new defaults.

# 0.1.0

First version.

- Six tiers of hostile mobs with 60 keywords, two of them miniboss tiers
- Tier unlocks, miniboss warnings, boss bars, rewards and trophies
- `/affix` commands and a config for every number
