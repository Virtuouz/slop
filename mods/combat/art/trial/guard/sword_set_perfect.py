"""A chain for the film stand, the sword's perfect block, its counter and the broken guard: each attack tap plays the next clip.

python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/guard/sword_set_perfect.py --stage

A rehearsal only: the clips play as attack nodes on the iron sword, whatever the feet do.
The guard key does not play them, and nothing has to hit the fighter."""
ORDER = ('walk', 'perfect', 'counter', 'counter_held', 'broken')
COLUMNS = "roll rising falling landed crouch sprint back left right forward still".split()
steps = {name: dict.fromkeys(COLUMNS, f"sword_{name}.py") for name in ORDER}
