"""Space the throw and release by distance along the solved drum path."""
from bisect import bisect_right
from math import cos, dist, pi

from turn import curve

# Elapsed ticks and positions on the previous drawing clock.
BEATS = [(9, 16), (46, 64), (63, 85), (77, 102), (89, 116), (100, 129), (111, 147), (115, 155)]
# Speed guides in blocks/s. Keep the trough at the high catch and two
# pushes per lap. The last push eases into the elbow fold before the exit.
SPEED = [
    (9, 2), (10, 7), (12, 14), (15, 17.5), (22, 17.65), (26, 17), (29, 12),
    (31, 10), (34, 13), (40, 16), (46, 16), (50, 17), (54, 15), (59, 17),
    (63, 18), (66, 20), (70, 18), (74, 21), (77, 21), (80, 23), (83, 22),
    (86, 24), (89, 24), (92, 25), (94, 24), (97, 25.25), (98, 24.8),
    (100, 20), (101, 17.5), (103, 13), (105, 10.4), (107, 12.5), (109, 13.5),
    (110, 18), (111, 29.2), (112, 32.0), (113, 34.3), (114, 35.2), (115, 37.6), (116, 34),
]
RETURN = [
    (121, 153.87), (122, 155), (125, 158.4), (130, 165), (138, 176.6),
    (141, 180), (142.5, 181.5), (143, 182.7), (146, 196), (148, 198.8),
    (155, 207), (166, 218),
]


# Source drawing at the end of the fast strike, two ticks after contact.
RISE = round(curve(RETURN, 124)[0], 6)


def timing(centre):
    # Sample twice as finely as the Action. Use blocks times ticks/s so
    # the area under each speed curve can be integrated in tick units.
    path = [centre(i/8) for i in range(155*8+1)]
    length = [0]
    for p, q in zip(path, path[1:]):
        length.append(length[-1]+20*dist(p, q))
    frames = [i*16/36 for i in range(36)]
    for (a, x), (b, y) in zip(BEATS, BEATS[1:]):
        speed = [curve(SPEED, i/4)[0] for i in range(a*4, b*4+1)]
        count = len(speed)-1
        area = sum(speed)-(speed[0]+speed[-1])/2
        # Spread the distance correction inside each beat. Preserve the
        # join speeds and their slopes at both ends.
        correction = (4*(length[y*8]-length[x*8])-area)/count
        speed = [v+correction*(1-cos(2*pi*j/count)) for j, v in enumerate(speed)]
        along = length[x*8]
        for left, right in zip(speed, speed[1:]):
            k = bisect_right(length, along)-1
            u = (along-length[k])/(length[k+1]-length[k])
            frames.append((k+u)/8)
            along += (left+right)/8
    frames.extend(curve(RETURN, i/4)[0] for i in range(122*4, 124*4))
    # Space the rise and fall by distance. The ground takes the remaining speed.
    start = RISE
    samples = [start]+[i/8 for i in range(int(start*8)+1, 180*8+1)]
    arc = [centre(t) for t in samples]
    distance = [0]
    for p, q in zip(arc, arc[1:]):
        distance.append(distance[-1]+20*dist(p, q))
    guide = [(0, 27), (1, 24.8), (2, 21.95), (2.35, 21.95), (3, 19.55), (4, 17.55),
             (5, 16), (6, 16.5), (7, 18)]
    weights = [curve(guide, (i+.5)/4)[0] for i in range(28)]
    scale = distance[-1]/sum(weights)
    along = 0
    for weight in weights:
        k = bisect_right(distance, along)-1
        u = (along-distance[k])/(distance[k+1]-distance[k])
        frames.append(samples[k]+u*(samples[k+1]-samples[k]))
        along += weight*scale
    load = [(124, 180), (125, 182.7), (126, 195), (127, 198.8), (134, 207)]
    frames.extend(curve(load, i/4)[0] for i in range(496, 508))
    frames.extend(curve(RETURN, i/4)[0] for i in range(148*4, 166*4+1))
    return [round(t, 6) for t in frames]
