"""The dual daggers' first slice. Rows are the combo steps, columns what the feet are doing
at the press. Bound to a dagger in each hand.

The roll itself and its cut belong to the engine's roll node and are drawn elsewhere.
The roll column here is what a press in the roll's window plays as the fighter comes out."""
dash = 1
one = dict(still="one.py", forward="forward.py", back="back.py", left="side.py",
           right="mirror one left", rising="hop.py", falling="dive.py",
           landed="landing.py", crouch="low.py", roll="reversal.py",
           # The sprint opener is the level lunge: the dodge's pinwheel stays the dodge's own.
           sprint="lunge.py forward")
steps = {
    "one": one,
    "two": {c: "fallback one "+c for c in one} | dict(
        still="two.py", forward="two.py forward", back="two.py back", rising="mirror one rising"),
    "three": {c: "fallback one "+c for c in one} | dict(
        still="three.py", forward="three.py forward", back="three.py back"),
}
heavy = {c: "fallback heavy still" for c in one} | dict(
    still="heavy.py", roll="dash.py still", forward="heavy.py forward", back="heavy.py back", left="heavy.py left",
    right="heavy.py right", sprint="fallback heavy forward")
# The engine's perfect-dodge reply begins the dash, where the engine grants one.
responses = {"roll": "stock roll/dagger/slop_combat/dagger",
             "perfect_dodge": dict(cell="heavy roll pass roll/dagger/slop_combat/dagger",
                                   side="right", beside=dict(offset=.7, tick=3, lane=.3))}
