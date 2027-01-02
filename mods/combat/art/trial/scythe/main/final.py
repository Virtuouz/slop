"""Selected B, with a late landing reach and a shorter transition to the plant."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).parent))
import take
from speeds import Weight


class Final(Weight):
    def __init__(self):
        super().__init__('B')
        # Hold each support through the pull before stepping through.
        self.support = {"l": self.left.copy(), "r": self.right.copy()}
        self.support["l"][1] = (11.85, .17, .79, 0)
        self.support["r"][6] = (21.05, -.34, 1.08, 0)

    def playback(self, times):
        # Step through as the wheel clears. Recover the last half tick
        # on the recoiling butt and preserve the entire overhead arc.
        catch = {32.5: 32.18, 33.5: 32.8, 34: 33.1, 36: 34.5,
                 38.5: 36.6, 39.5: 37.3, 40.5: 38.4}
        return [(x, catch.get(y, y-2 if y >= 38 else y)) for x, y in times]

    def drive(self, t):
        # Keep B through flight. Load the first landing knee and
        # turn the hips on the recoil of the thrust.
        return take.sample([(28,0,0), (29.7,-.085,0), (33,0,0),
                            (38,0,0), (41,.045,13), (45,0,0)], t)

    def brace(self, tick, side):
        # Open the trailing knee as the shoulders cross the support.
        left, right = take.sample([(5,0,0), (6.5,-18,-12), (8,0,14),
                                   (10,-14,0), (12,0,-22), (14.5,24,-20),
                                   (16,14,-15), (18,0,0)], tick)
        return left if side == "l" else right

    def stride(self, tick, side, kick):
        # Touchdown is at 28.25. Unfold only the landing leg, in
        # playback time so the wheel's varying rate cannot rush it.
        if side == 'l' or tick <= 26.25:
            return kick
        reach, = take.sample([(26.25,0), (27.6,1)], tick)
        return kick.lerp(take.v(-.16,-.19,-.64), reach)


if __name__ == '__main__':
    take.build(Path(sys.argv[-1]).resolve(), Final())
