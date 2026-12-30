"""Two daggers: no hand is free, so the wheel never touches the floor. A first pass, drawn
from the solo dagger's hop cartwheel: both arms are spokes and both blades lie back along
the turn, a lead cut and a trailing cut."""
from dataclasses import replace

from rolls.dagger import LEFT as SOLO, READY as ONE

READY = replace(ONE, free=(-28, 48, -12, 62), blade_l=(-8, 52), eye_l=(-.36, -.34, .7, 15, 50))
EYES = {2: (-.62, .2, .6, -30, 80), 3: (-.6, -.5, .58, 30, 20), 4: (-.5, -.6, .76, 60, 0),
        5: (-.45, -.5, .8, 40, -30), 6: (-.5, .3, .72, 20, 60)}

edits = {0: vars(READY), 9: vars(READY) | dict(turn=(360, 0, 0)),
         1: dict(free=(-60, 36, -10, 50), blade_l=(-40, 60), eye_l=(-.5, -.2, .65, -10, 62)),
         7: dict(free=(-34, 44, -12, 70), blade_l=(-8, 50), eye_l=(-.3, -.34, .7, 18, 46)),
         8: dict(free=READY.free, blade_l=READY.blade_l, eye_l=READY.eye_l)}
edits |= {tick: dict(eye_l=eye) for tick, eye in EYES.items()}

LEFT = replace(
    SOLO.edit(edits).paced((0, .75, 1.75, 2.5, 3.5, 4.5, 5.75, 6.5, 7.25, 8)),
    plants=(("foot_r", 0, .75), ("foot_l", .75, 1.75), ("foot_r", 5.75, 7), ("foot_l", 7, 8)),
    hops={1.75: (17, .8)}, brushes=(), twin=True, protect=(1, 5), cost=25, rest=5, leave=6,
    air=True, strokes=(dict(name="lead", at=(2.5, 4.5)),
                       dict(name="trail", at=(2.5, 5), hand="off")),
    exits=("after roll", "rising"), show=(2.5, 3.5, 5.75))

rolls = {"daggers left": LEFT, "daggers right": LEFT.mirror()}
