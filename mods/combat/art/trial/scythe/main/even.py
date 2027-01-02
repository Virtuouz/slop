"""Finished ONE. Keep the rough drawing numbers distinct from playback ticks."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).parent))
import take
from build_up import Lead


class Main(Lead):
    def __init__(self):
        super().__init__('ONE')
        self.end = 48
        self.events = [
            ('Reap', 0, 6, 8, 7, 'left'),
            ('Ground', 8, 16, 19.75, 17.5, 'left'),
            ('Wheel I', 19.75, 23, 24.5, 24.5, 'airborne'),
            ('Wheel II', 24.5, 26.25, 29, 28.5, 'right then both'),
            ('Butt', 30.5, 32, 33.5, 32.75, 'left'),
            ('Plant', 33.5, 38, 38, 38.5, 'right'),
            ('Haul', 38.5, 41.5, 44, 43, 'right')]
        self.pins = [[38, 38.5], [39.5, 42]]
        self.poses = [0, 3, 6, 7, 9, 11, 13, 15, 16, 17.5, 19, 20,
                      23, 26.25, 28.5, 32, 34, 37, 38, 41.5]
        self.timing = [(-1, -1.5), (0, 0), (3, 5.5), (6, 9), (8, 11.83),
                       (16, 21), (19, 24.7), (19.75, 25.75), (20, 26),
                       (27, 33.08), (28.5, 34.5), (29, 35), (29.5, 36.1), (30.5, 37.65), (31.5, 39.08), (32, 39.5),
                       (33.5, 41.5), (34.5, 42.5), (48, 56), (49, 57)]
        # Let the wrists lift the blade as the butt comes back.
        self.shaft = [(t, a, {39: 2, 41: 18, 45: 24}.get(t, e), x, y, z)
                     for t, a, e, x, y, z in take.TOOL]
        # Catch the turn with the right boot before the left steps around.
        self.right = [(9,-.21,.23,.2), (10.35,-.16,.82,.23), (11.5,.13,1.11,0), (14.25,.13,1.11,0),
                      (15.6,-.08,1.19,.21), (17,-.34,1.08,0), (20,-.34,1.08,0),
                      (22,-.04,1.32,.13), (23.75,.30,1.14,0), (26,.30,1.14,0)]
        self.left = [(9,.17,.79,0), (11.5,.17,.79,0), (12.75,-.05,.44,.18),
                     (14,-.34,.56,0), (17,-.34,.56,0), (18,.02,.48,.22),
                     (19.5,.17,.79,0), (26,.17,.79,0)]
        self.body[2] = (16,-.10,.81,.51,246,239,-12,25,285)
        self.tool[2] = (16,147,-4,0,.46,-.12,0,.36,.78)
        self.tool[3] = (19,259,-14,0,.49,-.09,-8,.53,.89)
        self.tool[4] = (21,337,-20,0,.47,-.19,1,.56,.92)

        # Lift the exiting arc above the helmet in the combat view.
        self.tool.insert(1, (10.6, 17, 15, 0, .47, -.06, 9, .10, .42))
        self.tool.insert(-2, (22.45, 379, 13, 0, .49, -.06, 23, .47, .83))

    def drawing(self, tick):
        return take.sample(self.timing, tick)[0]

    def clock(self, tick):
        return super().clock(self.drawing(tick))

    def grips(self, tick):
        frame = self.drawing(tick)
        if 9 <= frame <= 26:
            return take.sample(self.tool, frame)[-2:]
        return [take.sample(curve, self.clock(tick))[0] for curve in (take.LEFT, take.RIGHT)]


if __name__ == '__main__':
    take.build(Path(sys.argv[-1]).resolve(), Main())
