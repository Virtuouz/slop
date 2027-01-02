"""Alternate ground drawings in playback ticks. Join the main take at toe-off."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).parent))
import take


class Lead:
    def __init__(self, name):
        if name not in ('ONE', 'TWO'):
            raise ValueError('Choose an output folder named ONE or TWO')
        self.name = name
        two = name == 'TWO'
        g = self.ground = 33 if two else 21
        self.end = g+35
        # Playback tick, old playback tick. Keep the contact drawings exact.
        self.time = [(-1, -.8), (0, 0), (4, 3.25), (9, 7.25), (10, 8), (g+4, 10), (g+5, 11), (g+8, 15),
                     (g+11.25, 19.25), (g+13.5, 21.5), (g+14, 22), (g+15, 23), (g+16.5, 24.5),
                     (g+18.5, 26.5), (g+20.5, 28.5), (g+25, 33), (g+35, 43), (g+36, 44)]
        # Name, start, contact, finish, earliest exit, support at exit.
        self.events = [('Reap', 0, 9, 12, 10.5, 'left')]
        if two:
            self.events.append(('Return', 12, 21, 24, 22.5, 'right'))
        self.events += [('Ground', g-9, g, g+4.75, g+2, 'left'),
                        ('Wheel I', g+4.75, g+8, g+9.5, g+9.5, 'airborne'),
                        ('Wheel II', g+9.5, g+11.25, g+14, g+13.5, 'right then both'),
                        ('Butt', g+16.5, g+18.5, g+20.5, g+19.75, 'left'),
                        ('Plant', g+20.5, g+25, g+25, g+25.5, 'right'),
                        ('Haul', g+25.5, g+28.5, g+31, g+30, 'right')]
        self.poses = [0, 6, 9, 12] + ([16, 19, 21, 24] if two else [])
        self.poses += [g-5, g-3, g, g+3, g+5, g+8, g+11.25, g+14,
                       g+18.5, g+24, g+25, g+28.5]
        # Hips xyz, pelvis, ribs, bend, bank, look. Headings unwrap through
        # the turn in opposite directions depending on the incoming cut.
        self.body = [(9, .06,.30,.55,38,46,21,-40,-7)]
        self.tool = [(9,-21,0,-.16,.45,-.09,0,.10,.36)]
        if two:
            self.body += [(12,.15,.53,.58,113,140,4,-23,101),
                          (15,.09,.65,.68,134,224,-14,15,153),
                          (18,-.12,.72,.54,107,165,7,32,90),
                          (20,-.18,.79,.49,40,100,16,30,30),
                          (23,-.15,.85,.65,-45,17,-15,12,-46),
                          (26,.03,.87,.58,-138,-66,-10,-24,-124),
                          (29,.17,.86,.49,-233,-180,12,-15,-244),
                          (31,.14,.85,.43,-322,-273,22,29,-374),
                          (32.5,.14,.87,.49,-306,-310,12,22,-345),
                          (34,.14,.90,.44,-257,-252,30,-20,-300),
                          (36,.16,.91,.65,-207,-181,-8,-6,-140)]
            # Azimuth, lift angle, lateral, push, rise, roll, left and right slides.
            self.tool += [(12,55,3,0,.47,-.15,0,.09,.51),
                          (13.6,108,1,0,.47,-.12,45,.10,.55),
                          (15,143,12,0,.47,-.06,85,.1,.56),
                          (18,83,-6,0,.45,-.14,180,.10,.65),
                          (20,6,-7,-.06,.48,-.12,180,.14,.67),
                          (23,-66,2,0,.45,-.10,180,.21,.70),
                          (26,-158,-6,0,.46,-.14,180,.38,.78),
                          (29,-259,-16,0,.46,-.17,180,.41,.8),
                          (31,-348,-18,0,.47,-.18,180,.32,.66),
                          (32.5,-393,1,0,.48,-.16,144,.61,.92),
                          (34,-339,21,0,.48,-.1,63,.82,1.1),
                          (36,-271,3,0,.46,-.1,0,.56,.86)]
        else:
            self.body += [(12,.12,.55,.66,143,133,4,-16,144),
                          (15,-.04,.74,.58,246,239,-12,25,285),
                          (18,.04,.80,.50,348,339,14,7,355),
                          (20,.14,.85,.43,408,419,16,-33,373),
                          (23,.14,.90,.45,482,498,31,-17,510),
                          (25,.16,.91,.65,513,539,-8,-6,580)]
            self.tool += [(12,60,3,0,.46,-.12,0,.09,.46),
                          (15,147,-4,0,.46,-.12,0,.36,.78),
                          (18,259,-15,0,.45,-.17,0,.57,.96),
                          (20,337,-21,0,.47,-.19,0,.56,.92),
                          (23,414,1,0,.48,-.1,0,.59,.94),
                          (25,449,3,0,.46,-.1,0,.56,.86)]
        # Stretch each eleven-tick drawing interval to twelve ticks.
        for track in (self.body, self.tool):
            for i, (key, *values) in enumerate(track):
                offset = 2 if two else 1
                track[i] = (min(9+(key-9)*12/11, key+offset), *values)
        self.left = [(9,.17,.79,0),(g-7,.17,.79,0),(g-5,.34,.72,.32),
                     (g-2,.17,.79,0),(g+5,.17,.79,0)]
        self.right = [(9,-.21,.23,.2),(12,-.28,.51,0)]
        if two:
            self.right += [(15,-.28,.51,0),(17,-.43,.88,.27),(19,-.22,1.03,0)]
        self.right += [(g-4,-.22,1.03,0),(g,.01,.69,.23),(g+2.75,.30,1.14,0),(g+5,.30,1.14,0)]

    def drawing(self, tick):
        return tick

    def clock(self, t):
        return take.clock(take.sample(self.time, t)[0])

    def grips(self, t):
        if 9 <= t <= self.ground+5:
            return take.sample(self.tool, t)[-2:]
        return [take.sample(curve, self.clock(t))[0] for curve in (take.LEFT, take.RIGHT)]

    def target(self, t):
        g = self.ground
        rows = [(9,0,2.60,0,0,0,0),(12,-.12,2.62,0,29,12,-7)]
        if self.name == 'TWO':
            rows += [(21,0,2.61,0,0,0,0),(24,.16,2.72,0,-52,-16,-9)]
        rows += [(g,0,2.61,0,0,0,0),(g+2,-.12,2.65,.12,32,20,-14),
                 (g+5,-.19,2.6,0,20,9,-4)]
        return take.sample(rows, t)


if __name__ == '__main__':
    folder = Path(sys.argv[-1]).resolve()
    take.build(folder, Lead(folder.name))
