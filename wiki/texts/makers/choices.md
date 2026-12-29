title: Choosing during a fight
state: done

A mod can give players a short row of choices. Players decide the order and the mod decides how many places are active. With three active places in a row of five, moving the fourth entry to the front activates it and makes the previous third entry inactive.

### Giving a player a row
Register a `Choices.Provider` in common startup. The server asks for the player's row each tick. Return an empty optional when the player has nothing to choose from. If several mods answer, the first in ID order wins.

The core's test provider keeps three stones for each player. Only two places are active.

{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/ChoiceGameTest.java from private static final ChoiceRow START}}

Each entry has an ID, an item for the picture and name, an amount (-1 hides the number), the game tick when its cooldown ends and the full cooldown duration in ticks.

{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/ChoiceGameTest.java from private static final ChoiceEntry B}}

### Keeping the choice
Use stable IDs for the entries so a choice can follow a move. In `save`, keep their order and the selected ID on the item or player. Read the row's `selected()` when the player uses it. If the choice is missing or inactive, the row gives the first active one, or none if all are inactive. You can select an entry on cooldown. The mod decides when it can be used again.

### Showing it your own way
Each entry shows its item. If that isn't enough, register a `ChoiceLooks.Look` on the client. It can draw its own icons, show the row in the mod's own HUD, hold the keys back for a moment and play a sound. The spell book of [Slop Magic](/mods/magic/) draws its sigils this way.

### What the server checks
The player's game shows each step immediately. The server asks for the row again and accepts only an active entry. To exchange places, both entries must still be neighbors in the same order. Minecraft combat, a recent hit on a living target and a [boss fight](/mods/bosses/) all lock the order. A mod with a fight of its own can add its check with `Choices.fightingWhen`.
