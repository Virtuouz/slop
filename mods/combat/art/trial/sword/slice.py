"""The sword's first slice: the owner's chain and a direction on every step.

Rows are the combo steps, columns what the feet are doing at the press."""
dash = .8
balance = True
# The empty arm: "balance" (unarmed, relaxed, working), "tucked" (pinned to the hip),
# "armed" (cocked and held up, with the stock stance), "loose" (armed's movement at the
# shoulder with an open, hanging elbow) or "firm" (loose, with a runner's arm at a sprint, the
# arm thrown back at the end of the heavy draw and kept low in the third cut). SLOP_OFF in
# the environment wins.
off = "balance"
# The standing opener picks up two ticks into the load on release.
tap = 2
one = dict(still="one.py still", forward="one.py forward", back="back.py", left="side.py",
           right="mirror one left", sprint="fallback one forward", rising="hop.py",
           falling="drop.py", landed="landing.py", crouch="low.py",
           roll="fallback one landed")
steps = {
    "one": one,
    "two": {c: "fallback one "+c for c in one} | dict(
        still="two.py", forward="carry", back="carry", left="carry", right="mirror two left",
        sprint="fallback two forward", rising="mirror one rising"),
    "three": {c: "fallback one "+c for c in one} | dict(
        still="three.py still", forward="carry", back="carry", left="fallback one left",
        right="fallback one right", sprint="fallback three forward", rising="drop.py",
        crouch="circle.py"),
}
# The held press. In the air the tucked flip, on the ground the skyward draw, which stands in
# for the heavies not drawn yet.
heavy = {c: "fallback heavy crouch" for c in one} | dict(
    crouch="draw.py", still="fallback heavy crouch", rising="flip.py",
    falling="fallback heavy rising")
