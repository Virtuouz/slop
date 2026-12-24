# The skeleton looks in the game

`art/scripts/skeleton_tiers.mjs` writes Leather to Diamond (`./install.sh skeleton_tiers`). The
Netherite and Nether Star `.bbmodel` files are the accepted boss forms, not yet in the game: titled
skeletons keep the boss model.

- Unsteady Magic's backfire plays `unsteady_magic`.
- Each Flesh Price stack sets a mark, `flesh_price_1` to `flesh_price_4`, and takes a piece away.
- On a spider or another mount the legs play `ride`.
- Armor that a skeleton wears is not drawn on these looks.
- `death` is under a second long, because the game takes a dead mob away after that.

A glow pixel has no strength in the game: GeckoLib cuts it out of the texture and draws it, lit, as
see-through as it is in the glow picture. The script makes each one solid or leaves it out.
