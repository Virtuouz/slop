"""Add contact tracks to generated BossShots commands. Frames here include the incoming handle."""
import json
import sys

# Zero-based exposure, inclusive, and sole centre on the set. Leave the skid free
# on both sides of the brief right boot pivot and both players free in flight.
MARKS = {
    'w08': (2, [
        ('r', 0, 4, -5.01, 80, -4.18),
        ('r', 7, 16, -5.12, 80, -4.22),
        ('l', 3, 13, -5.13, 80, -4.69),
        ('l', 18, 21, -4.67, 80, -3.71),
        ('r', 22, 26, -4.83, 80, -3.04),
        ('r', 37, 39, -5.22, 80, .16),
        ('l', 51, 56, -5.90, 80, 2.15),
        ('r', 59, 64, -5.94, 80, 2.88),
        ('l', 66, 71, -6.40, 80, 3.35),
    ]),
    's14': (0, [
        ('r', 0, 28, 3.80, 80, -6.98),
        ('l', 0, 29, 4.23, 80, -7.22),
        ('r', 32, 43, 3.77, 80, -6.68),
        ('l', 32, 43, 4.23, 80, -7.25),
        ('r', 49, 74, 3.68, 80, -9.43),
        ('l', 49, 74, 4.14, 80, -10.10),
    ]),
}


def apply(lines, passage):
    index, marks = MARKS[passage]
    for line in lines:
        if ' figure stage ' in line:
            if index == 0:
                prefix, data = line.split(' figure stage ')
                clip = json.loads(data.strip().removesuffix(';'))
                clip['plants'] = [
                    {'foot': side, 'from': a*2/3, 'to': b*2/3, 'at': [x, y, z], 'roll': .9}
                    for side, a, b, x, y, z in marks]
                line = prefix + ' figure stage ' + json.dumps(clip, separators=(',', ':')) + ';\n'
            index -= 1
        yield line
    if index >= 0:
        raise ValueError('missing staged figure')


if __name__ == '__main__':
    sys.stdout.writelines(apply(sys.stdin, sys.argv[1]))
