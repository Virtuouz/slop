# Unreleased

- Creepers, zombies, skeletons, spiders, endermen, witches and evokers with a tier are drawn with a
  model for that tier, for players with GeckoLib. Until a mob's own models are made it borrows its
  boss model. Turn it off with `tier_looks` in `config/slop_mob_affixes_client.json`.
- All seven titled minibosses have their own model, animations and attacks, and each is a different
  fight. The models need GeckoLib and are optional for players.
- `/affix move` makes a titled miniboss use one of its moves.
- The settings of the titled minibosses have new names, so old values for them in the config are
  replaced by the new defaults.

# 0.1.0

First version.

- Six tiers of hostile mobs with 60 keywords, two of them miniboss tiers
- Tier unlocks, miniboss warnings, boss bars, rewards and trophies
- `/affix` commands and a config for every number
