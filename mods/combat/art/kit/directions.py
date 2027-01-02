"""Ordered predicates shared by the two trial weapon graphs."""


def choices(air_sprint=None):
    if air_sprint:
        yield ['sprint', 'air'], air_sprint
    else:
        for variant in ('apex', 'rising', 'falling'):
            yield ['sprint', 'air', variant], variant
    for key in ('air', 'sprint', 'crouch', 'back', 'left', 'right', 'forward'):
        yield [key], 'jump' if key == 'air' else key
