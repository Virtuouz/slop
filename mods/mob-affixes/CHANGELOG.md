# Unreleased

- All seven titled minibosses have their own model, animations and attacks, and each is a different
  fight. The models need GeckoLib and are optional for players.
- Iron and Diamond mobs are much more common, and Leather a little less. A kill gives less iron and
  fewer diamonds. About 72% of mobs are ordinary.
- Mobs with a titled miniboss are called by their form from Leather to Diamond, and the titles
  players read are new, one for Netherite and one for Nether Star. IDs and commands stay the same.
- An older config is kept as `slop_mob_affixes.json.old`, and its tiers and rewards are reset to
  the new defaults.
- A mob with a tier now turns to whoever hurt it most in the last 10 seconds. A boss shows it with
  a turn, a sound and a line of particles to its new target. `aggro` in the config tunes this or
  turns it off, and `/affix inspect` shows the list.
- Zombies that a mob calls no longer come as chicken jockeys, which stayed behind on their chicken.
- The Blight Matron and the Mother of Plagues have a weak state, the Reckoning: her lantern dims
  with each move, then every curse she laid flies back to her and she flees, the easier to hurt the
  more curses she got back. A green flame by her shoulder shows how many moves are left, and she
  stops for breath after each step of her flight.
- `/affix move` makes a titled miniboss use one of its moves.
- Iron and Diamond creepers have their own abilities, weaker forms of the Bloodfire Behemoth's: a
  Cinder Husk spits embers or leaps at you, and a Furnace Abomination cracks the ground and survives
  its first blast.
- The settings of the titled minibosses have new names, so old values for them in the config are
  replaced by the new defaults.

# 0.1.0

First version.

- Six tiers of hostile mobs with 60 keywords, two of them miniboss tiers
- Tier unlocks, miniboss warnings, boss bars, rewards and trophies
- `/affix` commands and a config for every number
