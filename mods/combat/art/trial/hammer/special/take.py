"""The game and Blender play the same samples at 120 Hz."""
from dataclasses import replace

from kit import Span
from kit.hammer_exchange import timeline

SPEED = 1.5
END = 145
LAPS = ((46, 63, 50.25), (63, 77, 66.75), (77, 89, 80.25), (89, 100, 91.75))


def drawing(plants=()):
    spec = dict(supports=plants, entries=dict(catch=0), markers=dict(main_half_turn=0),
                patches={}, danger=[113, 117, 115])
    spec['yield'] = END
    move, motion, marks = timeline(spec, END, float)
    laps = tuple(Span(f'lap{i+1}', a, b, mark, swing=('right', 'left')[i%2])
                 for i, (a, b, mark) in enumerate(LAPS))
    rise = replace(move.spans[0], name='rise', swing='rise_right')
    return replace(move, live=(*laps, rise)), motion, marks
