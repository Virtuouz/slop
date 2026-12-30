"""A chain for the film stand, the ordinary guard behind a shield: each attack tap plays the next clip.

python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/guard/shield_set.py --stage

A rehearsal only: the clips play as attack nodes on the iron sword, whatever the feet do.
The guard key does not play them, and nothing has to hit the fighter. Put a shield in the other hand."""
ORDER = ('raise', 'hold', 'recoil_light', 'recoil_heavy', 'release')
COLUMNS = "roll rising falling landed crouch sprint back left right forward still".split()
steps = {name: dict.fromkeys(COLUMNS, f"shield_{name}.py") for name in ORDER}
