"""Draw a hammer performance by the centre of its head, in model pixels right, up, forward."""
from bisect import bisect_right
from math import dist, isfinite, radians, sin

from bake import X, Y, apply, rot
from kit import Motion, blend
from kit.hammer import HAMMER, PX, REACH, _conj, _fit, _unit, feet, hold, onto, shoulders


class Path:
    """Catmull-Rom through points. Integrate relative speeds over ticks, then walk by distance."""

    def __init__(self, points, speed, subdivisions=48):
        if len(points) < 2 or any(len(p) != 3 or not all(map(isfinite, p)) for p in points):
            raise ValueError("give at least two finite head positions")
        if (len(speed) < 2 or speed[0][0] != 0
                or any(not isfinite(t) or not isfinite(v) or v < 0 for t, v in speed)
                or any(a >= b for (a, _), (b, _) in zip(speed, speed[1:]))):
            raise ValueError("give increasing ticks from zero and nonnegative speeds")
        self.speed = tuple(speed)
        self.end = speed[-1][0]
        self.area = self.integral(self.end)
        self.points = [tuple(points[0])]
        self.distance = [0.]
        for i, (b, c) in enumerate(zip(points, points[1:])):
            a, d = points[max(0, i-1)], points[min(len(points)-1, i+2)]
            for j in range(1, subdivisions+1):
                u = j/subdivisions
                p = tuple(y+(z-y)*u*u*(3-2*u)+.5*u*(1-u)*((z-x)*(1-u)-(w-y)*u)
                          for x, y, z, w in zip(a, b, c, d))
                length = dist(p, self.points[-1])
                if length:
                    self.points.append(p)
                    self.distance.append(self.distance[-1]+length)
        if not self.area or not self.distance[-1]:
            raise ValueError("both path and speed must cover some distance")

    def integral(self, tick):
        area = 0.
        for (a, v), (b, w) in zip(self.speed, self.speed[1:]):
            dt = min(tick, b)-a
            area += dt*(v+.5*(w-v)*dt/(b-a))
            if tick <= b:
                break
        return area

    def __call__(self, tick):
        if tick <= 0:
            return self.points[0]
        if tick >= self.end:
            return self.points[-1]
        s = self.integral(tick)/self.area*self.distance[-1]
        i = min(bisect_right(self.distance, s), len(self.points)-1)
        u = (s-self.distance[i-1])/(self.distance[i]-self.distance[i-1])
        return blend(self.points[i-1], self.points[i], u)


def _fit_body(head, preferred, previous):
    """Search near the last solution. Project the fist onto the sphere about the head
    each time, so that changing the body never shortens the haft."""
    def project(values):
        x, h, z, _, _, gx, gy, gz = values
        target = head[0]-x, head[1]-h, head[2]-z
        way = _unit(tuple(a-b for a, b in zip(target, (gx, gy, gz))))
        grip = tuple(a-b*REACH for a, b in zip(target, way))
        return grip, way

    def score(values):
        _, h, _, twist, lean, *_ = values
        grip, way = project(values)
        depth, short = _fit(h, twist, lean, 0, grip, way, -5)
        # Give the butt room below the chin or to either side of the head.
        chest = rot(Y(twist), X(lean))
        neck, _ = shoulders((0, h, 0), Y(.5*twist), chest)
        centre = -neck[0], 28-h-neck[1], -neck[2]
        butt = HAMMER.calibration["sections"][HAMMER.solid][0][2]*PX
        at = max(butt, sum((a-b)*d for a, b, d in zip(centre, grip, way)))
        gap = dist(centre, tuple(a+at*d for a, d in zip(grip, way)))
        # Leave a margin at the butt for the later arm and leg corrections.
        x, y, z = (a+butt*d for a, d in zip(grip, way))
        # Keep the butt above the knees as the weight goes forward.
        depth = max(depth, min(4-y, 8-abs(x), 10-abs(z)))
        x, y, z = apply(_conj(chest), (-x-neck[0], 24-h-y-neck[1], -z-neck[2]))
        depth = max(depth, min(6.2-abs(x), 4.2-abs(z), y+2.2, 14.2-y))
        cost = 9*(depth**2+short**2+max(0, 8.15-gap)**2)
        for v, p, old, scale in zip(values, preferred, previous, scales):
            cost += ((v-p)**2+.45*(v-old)**2)/scale**2
        return cost

    scales = (1.2, .55, 1.2, 10, 8, 3, 3, 3)
    best = list(previous)
    for step in (1, .5, .25, .125, .0625):
        for i, scale in enumerate(scales):
            options = [best[:i]+[best[i]+d*step*scale]+best[i+1:] for d in (0, -1, 1)]
            best = min(options, key=score)
    return best


def solve(path, hip_lead=3, shoulder_lead=1.5):
    """A planted lunge. The pelvis anticipates load transfer, the chest reads a closer
    point on the arc. Weapon.hands solves elbows and the sliding fist during draw."""
    if path.end*4 != int(path.end*4):
        raise ValueError("end the drawing on a quarter tick")
    bodies = []
    keys = []
    previous = None
    near = (0, 0)
    roll = 0
    for frame in range(int(path.end*4)+1):
        t = frame/4
        head = path(t)
        x, y, z = path(t+hip_lead)
        side, up, ahead = path(t+shoulder_lead)
        high = (up-20)/35
        preferred = (.09*x, 8+.065*(y-15), .13*z-1, 1.5*side, .9*ahead-12*high,
                     2+.12*side, 7+7*high, 6+.12*ahead)
        previous = _fit_body(head, preferred, previous or preferred)
        bodies.append(previous)

    # Smooth the search steps before re-aiming at the exact sample.
    for frame in range(len(bodies)):
        t = frame/4
        up = path(t+shoulder_lead)[1]
        window = bodies[max(0, frame-3):frame+4]
        body = [sum(v)/len(v) for v in zip(*window)]
        right, height, forward, twist, lean = body[:5]
        target = tuple(a-b for a, b in zip(path(t), body))
        grip = body[5:]
        line = onto(grip, target, near=near)
        # Parallel transport around the haft. Heading changes at the zenith
        # should leave the striking axis still, even through a pole crossing.
        heading, elevation = line["blade"]
        roll -= (heading-near[0])*sin(radians((elevation+near[1])/2))
        near = line["blade"]
        keys.append(hold(t, "pass", exact=True, height=height, twist=twist, lean=lean,
                         shift=(-right, forward), head=(-.1*twist, -.3*(up-24)),
                         off=-5, turn=roll, **line))
    # Brace across the whole excursion. The leading sole steps out during the gather.
    shifts = [k.changes["shift"] for k in keys]
    back = min(z for _, z in shifts)+1
    front = max(z for _, z in shifts)-1.5
    width = 3+.16*(max(x for x, _ in shifts)-min(x for x, _ in shifts))
    plant = max(keys, key=lambda k: path(k.tick)[1]).tick
    # Set the axis once for the fastest pass, without choosing a favourite face.
    fastest = max(path.speed, key=lambda pair: pair[1])[0]
    offset = keys[round(4*fastest)].changes["hold"][1]
    for k in keys:
        off, turn = k.changes["hold"]
        k.changes["hold"] = off, turn-offset
        u = min(1, k.tick/plant) if plant else 1
        step = blend(back+3, front, u*u*(3-2*u))
        k.changes["feet"] = feet((width, 0, back), (-width, 0, step))
    plants = (("right_toe", 0, path.end),)
    if plant < path.end:
        plants += (("left_toe", plant, path.end),)
    return tuple(keys), Motion(plants=plants)
