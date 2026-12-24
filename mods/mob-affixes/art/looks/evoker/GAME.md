# The evoker looks in the game

`art/scripts/evoker_tiers.mjs` writes Leather to Diamond (`./install.sh evoker_tiers`). The
Netherite and Nether Star `.bbmodel` files are the accepted boss forms, not yet in the game: titled
evokers keep the boss model.

- The server sets the `blood_ward` mark while a vex that the evoker called lives.
- Vanilla spells play `cast` for as long as the vanilla arms-up pose lasts. Vexes stay vanilla.
- A raid captain's banner is drawn at the empty `banner` bone on its back, as the game draws the item.
  Other head items are not.
- `death` is a second long, because the game takes a dead mob away after that.

A glow pixel has no strength in the game: GeckoLib cuts it out of the skin and draws it, lit, as
see-through as it is in the glow picture. The script makes each one solid or leaves it out.
