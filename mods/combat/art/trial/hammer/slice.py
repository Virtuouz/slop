"""The large hammer's first slice, out of the carry behind the hip.

Rows are the combo steps, columns what the feet are doing at the press."""
dash = .6
one = dict(still="scoop.py still", forward="scoop.py forward", back="scoop.py back",
           left="scoop.py side", right="scoop.py right", sprint="../flight/vault.py", rising="air_wheel.py",
           falling="fallback one rising", landed="finisher.py", crouch="launcher.py",
           roll="fallback one still")
steps = {
    "one": one,
    "two": {c: "fallback one "+c for c in one} | dict(
        still="drop.py still", forward="drop.py forward", back="drop.py back",
        left="drop.py side", right="drop.py right", sprint="fallback two forward",
        landed="fallback two still", roll="fallback two still"),
    "three": {c: "fallback one "+c for c in one} | dict(
        still="finisher.py bounce", forward="fallback two forward", back="fallback two back",
        left="fallback two left", right="fallback two right", sprint="fallback two forward",
        roll="fallback three still"),
}
# The held press: the orbit to either side, the ram out of a run. Standing still it is the
# orbit too until the tall drop is drawn.
heavy = {c: "fallback one "+c for c in one} | dict(
    left="orbit.py", sprint="ram.py", right="orbit.py right", still="fallback heavy left",
    forward="fallback heavy left", back="fallback heavy left", roll="fallback heavy left",
    landed="fallback heavy left", crouch="fallback heavy left")
chain = ["one sprint", "two still", "three still", "one rising"]

# Match the high scoop to the drop and the rebound to the finisher.
# A vault or wheel leaves low, so its drop keeps the full pickup.
marks = {"two still": {"high": 3}}
directions = ("still", "forward", "back", "left", "right")
entries = {("s1_"+c, "s2_still"): "high" for c in directions}
entries.update({("s1_"+c, "s2_"+c): 3 for c in directions if c != "still"})
entries.update({("s2_"+c, "s3_still"): 1.5 for c in (*directions, "landed")})
# Coming off the finisher, skip the two ticks of hips winding under a quiet head.
entries["s3_still", "s1_still"] = 2
