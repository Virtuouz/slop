# The creeper looks in the game

Leather to Diamond. `scripts/creeper_tiers.mjs` builds them (`./install.sh creeper_tiers`);
`scripts/creeper_strips.mjs <dir>` draws frame strips of the animations.

- The walks were made for 1.9, 1.75, 1.6 and 1.45 blocks per second (`speeds` in the settings).
- The server marks `second_fuse_used` (the grate or breast bone is gone) and `burnt_out`.
- `swell` and the `fuse` warning stages follow the creeper's own swelling.
- Bones ending in `_fine` hold only small boxes and are not animated.
