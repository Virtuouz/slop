"""Bake V6 as test-only companions for the stock middle, on the sword clip clock."""
from pathlib import Path

import eye_study as study
from bake import bake, curve, look, write
from clips import sword


def drawing(name):
    brace = name == "shield"
    middle = study.track(study.MIDDLE, 1)
    carry = study.track(study.CARRY, -1)
    if brace:
        middle = study.track(study.FOLD, 1, middle)
        carry = study.track(study.BRACE, -1, carry)

    def own(tick):
        t = max(0, tick-8)
        result = {}
        for side, sample, keys in (
            ("r", middle, study.FOLD if brace and t > 4 else study.MIDDLE),
            ("l", carry, study.BRACE if brace and t > 4 else study.CARRY),
        ):
            (x, y, z), _, _, _, (a, b, c), _ = sample(t)
            result["hand_"+side] = look(*curve(t, keys)[3:]), (-x, y, z)
            result["elbow_"+side] = (0, 0, 0, 1), (-a, b, c)
        # During the gap between taps wrath would otherwise return through aim.
        # Meet the study at its first key and hold that catch through the gap.
        if name == "wrath" and tick < 8:
            old = sword.own(tick)
            u, = curve(tick, [(5, 0), (8, 1)])
            for joint, (turn, place) in result.items():
                q, p = old[joint]
                if study.dot(q, turn) < 0:
                    turn = tuple(-v for v in turn)
                result[joint] = (study.unit(tuple(a+(b-a)*u for a, b in zip(q, turn))),
                                 tuple(a+(b-a)*u for a, b in zip(p, place)))
        return result

    # The compiler needs a body. Only the own animation will be sampled.
    return bake(8 if name == "wrath" else 21, lambda t: sword.pose(8), own, per_tick=8)


if __name__ == "__main__":
    folder = Path(__file__).resolve().parents[2]/"src/test/resources/eye"
    folder.mkdir(parents=True, exist_ok=True)
    for name in ("wrath", "middle", "shield"):
        write(folder/(name+".gltf"), drawing(name))
