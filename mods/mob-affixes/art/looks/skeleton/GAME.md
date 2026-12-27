# The skeleton looks in the game

`art/scripts/skeleton_tiers.mjs` writes Leather to Diamond (`./install.sh skeleton_tiers`).
For the Marrow King and Ossuary Leviathan run `./install.sh skeleton_bosses` in
`art/scripts`, then apply Spotless. The rig and animation scripts write the Blockbench files
and game clips together. The generator samples the exported curves at 120 Hz to check
planted feet, limb clearance and the joins, including the change to skull size.

- Diamond has no bow (#87): the server plays `bone_throw`, whose shard leaves the hand at 1.0 s, and the
  `shard` bone in the hand shows only while it plays.
- Unsteady Magic's backfire plays `unsteady_magic`.
- Each Flesh Price stack sets a mark, `flesh_price_1` to `flesh_price_4`, and takes a piece away.
- On a spider or another mount the legs play `ride`.
- Armor that a skeleton wears is not drawn on these looks.
- Leather to Diamond keep the short death. The two bosses fall for up to 2.42 s and lie still
  through the end of the 3.6 s clip. The game removes them at 78 ticks.

A glow pixel has no strength in the game: GeckoLib cuts it out of the texture and draws it, lit, as
see-through as it is in the glow picture. The script makes each one solid or leaves it out.
