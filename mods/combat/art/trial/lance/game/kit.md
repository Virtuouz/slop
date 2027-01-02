# Iron Lance

Tap attack at 0, 14 and 36 ticks for the thrust, drive and throw. The first drive sweeps from tick 18. Two early repeats commit to a short thrust. Hold attack to brace, then release before the fifteenth tick of the lowered stance. The charge ends at 68 with recovery to 76. With a shield the lead hand sets the rim against the guard.

The drawings lie in `drawings.tar.xz`, one file each, named as in `moves.json`. Each is the complete list of quarter-tick samples, in blocks with Z up and WXYZ rotations.

From the repository root run `python3 mods/combat/art/import_weapon.py mods/combat/art/trial/lance/game build/lance-import` to regenerate the clips, server paths and move definitions. The runtime graphs also split the main chain, lower the charge, set the retreat distance and select shield clips.

The input for `testbed/film/fights.py` is `{"item":"slop_weapons:lance","reach":2.75,"direction":6,"ability":0,"every":4}`.
