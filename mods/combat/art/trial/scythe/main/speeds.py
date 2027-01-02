"""Weight choices for the seven-hit scythe attack. All times in ticks."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).parent))
import take
from even import Main


class Weight(Main):
    def __init__(self, name):
        super().__init__()
        if name not in ('A', 'B', 'C'):
            raise ValueError('Choose an output folder named A, B or C')
        self.heavy = name != 'A'
        # Drawing, playback. Clear time out of the opening gathers.
        opening = [(0, 0), (2, 1.5), (6, 5.5), (8, 7.4), (11, 9.5),
                   (16, 14.5), (18, 16.45)]
        if name == 'C':
            opening = [(0, 0), (16, 16), (18, 18)]
        # Gather into the jump, strike on a steeper part of the curve,
        # spend the run-out on the staggered landing and recoil.
        if self.heavy:
            rest = [(19.05, 17.5), (19.75, 18.11), (21.75, 21.35), (23, 23), (24.5, 24.75),
                    (25.5, 26.6), (26.25, 27.5), (28.5, 30.55), (29, 31.38), (29.6, 32.5), (30.2, 33.5),
                    (30.5, 34), (32, 36), (33.5, 38), (33.75, 38.5), (34.4, 39.5), (34.86, 40.5),
                    (35.71, 41.5), (36.75, 42.78),
                    (38, 44.5), (38.5, 45), (41.5, 49), (44, 52.5), (48, 58)]
        else:
            rest = [(19.05, 17.5), (19.75, 18.1), (21.75, 20.6), (23, 22), (24.5, 23.75),
                    (25.5, 25.25), (26.25, 26), (28.5, 28.65), (29, 29.35), (29.68, 30.5),
                    (30.5, 31.5), (32, 33.25), (33.5, 35), (34.62, 36.5), (36.75, 39),
                    (38, 40.5), (38.5, 41), (41.5, 44.5), (44, 47.8), (48, 52)]
        offset = 2 if name == 'C' else 0
        # The unchanged opening reaches the crouch later. Blend into
        # the same jump and finish as B on the two-tick offset.
        if name == 'C':
            rest[:2] = [(19.16, 17.5), (19.75, 17.99)]
        times = [(-1,-1)] + opening + [(x,y+offset) for x,y in rest]
        times = self.playback(times)
        self.end = int(times[-1][1])
        times.append((49,self.end+1.25))
        self.warp = [(y,x) for x,y in times]

        def mark(t):
            return round(take.sample(times,t)[0]*4)/4

        self.events = [(n, mark(a), mark(h), mark(b), mark(x), foot)
                       for n,a,h,b,x,foot in self.events]
        self.pins = [[mark(a), mark(b)] for a,b in self.pins]
        self.poses = [mark(t) for t in self.poses]

    def playback(self, times):
        return times

    def drawing(self, tick):
        return super().drawing(take.sample(self.warp, tick)[0])

    def leap(self, t):
        # Begin turning on the floor and delay the tuck until extension.
        delay = 2.15 if self.heavy else 1.05
        return max(15, 28-(28-t)*13/(13-delay)), .92 if self.heavy else .86

    def trail(self, t):
        # Shaft trails the turning shoulders and overtakes on the catch.
        return take.sample([(15,0), (19,-7), (21,-6), (23,1), (25,-4),
                            (27,0), (28,6), (30,0)], t)[0]


if __name__ == '__main__':
    folder = Path(sys.argv[-1]).resolve()
    take.build(folder, Weight(folder.name))
