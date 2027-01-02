"""Draw the building charge and one release on hammer-2. See README.md."""
import argparse
import json
from math import asin, atan2, cos, degrees, pi, radians, sin
from pathlib import Path
import sys

import bpy
from mathutils import Matrix, Quaternion, Vector

sys.path.insert(0, str(Path(__file__).resolve().parents[3]))
sys.path.insert(0, str(Path(__file__).resolve().parent))
import hammer_rig as h
import reel
from reel import curve, ease, hermite, path

V = Vector
UP = V((0, 0, 1))
PEAK = {1: 36, 2: 42, 3: 48}     # degrees a tick into face B
PLANE = {1: 28, 2: 33, 3: 38}    # tilt of the last wheel
CHECK = .46                      # share of its speed the drum keeps through what it hits
BACK, HOLD = 11, 4               # ticks after face B: the drum is down again, weight on it
LENGTH = {1: 14, 2: 27, 3: 27}
KNOCK = .6                       # blocks the first blow sends its target back
STEP = .65                       # the fighter goes after it by this much


def yaw(a):
    return Quaternion(UP, radians(a))


def lean(v):
    """Tip the spine by this many degrees along a level direction."""
    if v.length < 1e-6:
        return Quaternion()
    return Quaternion(UP.cross(v.normalized()), radians(v.length))


def table(g, values):
    i = min(int(g), len(values)-2)
    return values[i]+(values[i+1]-values[i])*(g-i)


def mix(a, b, f):
    return a+(b-a)*f


def aim(heading, pitch):
    return yaw(heading) @ V((0, -cos(radians(pitch)), sin(radians(pitch))))


def arc(points):
    """Evenly spaced directions along a smooth curve through these, on the unit sphere."""
    ends = [points[0], *points, points[-1]]
    line = []
    for a, b, c, d in zip(ends, ends[1:], ends[2:], ends[3:]):
        for i in range(60):
            x = i/60
            line.append((.5*((2*b)+(c-a)*x+(2*a-5*b+4*c-d)*x*x+(3*b-a-3*c+d)*x**3)).normalized())
    line.append(points[-1].normalized())
    lengths = [0]
    for a, b in zip(line, line[1:]):
        lengths.append(lengths[-1]+(b-a).length)
    even, j = [], 0
    for i in range(801):
        want = lengths[-1]*i/800
        while j < len(lengths)-2 and lengths[j+1] < want:
            j += 1
        f = (want-lengths[j])/max(1e-9, lengths[j+1]-lengths[j])
        even.append(line[j].lerp(line[j+1], f).normalized())
    return even


def charge(t, theta):
    """The lap as it looks t ticks into the hold, with the shaft at theta."""
    g = reel.build(t)
    w = 1-ease(t/6)
    front = cos(radians(theta))
    return dict(
        theta=theta,
        # The first lap is a flat wheel at chest height. With the build it tips over:
        # it skims the floor in front of the fighter and climbs over head height behind.
        pitch=table(g, (8, 6, 7, 10))-table(g, (0, 4, 18, 25))*front,
        belt=theta+path(t, [(0, 124), (2.5, 150), (8, 96), (10, 90)]),
        chest=theta+path(t, [(0, 96), (3.2, 100), (9, 50)]),
        away=-table(g, (4, 10, 22, 32))*(1-w), fold=16*w,
        height=mix(table(g, (.58, .57, .55, .50))-.035*g/3*front, .523, w),
        shift=table(g, (.02, .05, .12, .17))*(1-w),
        a=mix(.08, .31, w), rho=table(g, (.28, .33, .46, .52))*(1-w),
        dz=mix(table(g, (-.20, -.18, -.12, -.05))-table(g, (0, .08, .2, .32))*front, -.16, w),
        slide=table(g, (-.32, -.33, -.38, -.43)))


class Take:
    """One hold and its release. Without a level it is the charge alone."""

    def __init__(self, tier=None, kind=None):
        self.tier, self.kind, self.wait = tier, kind, 0
        if tier is None:
            self.start = self.end = reel.END
            self.stances = self.walk(reel.END+12)
            return
        self.start = reel.release(tier, kind)
        self.slide = charge(self.start, 0)["slide"]
        first = reel.heading(self.start)
        gap = reel.remaining(first)
        self.hit = first+gap
        swift = reel.speed(self.start)
        self.wait = round(2*gap/(swift+PEAK[tier])*4)/4
        self.turn = [(0, first, swift), (self.wait, self.hit, PEAK[tier])]
        slow = CHECK*PEAK[tier]
        if tier == 1:
            # The blow goes through its target and on round into the carry.
            self.after = [(0, self.hit, slow), (4, self.hit+82, 20), (9, self.hit+172, 13),
                          (LENGTH[1], self.hit+219, 0)]
        else:
            # One arc: through the target, on round the left, up behind and over the top.
            self.arc = arc([aim(-30, 3), aim(8, 1), aim(60, 8), aim(112, 30),
                            aim(152, 58+4*(tier-2)), aim(180, 86), aim(0, 55), aim(0, 2)])
            length = sum((b-a).length for a, b in zip(self.arc, self.arc[1:]))
            # What the hit leaves of the speed is the arc's first speed.
            self.keep = radians(slow)*BACK/length
            rest = BACK+HOLD
            self.last = [(rest, self.hit+30, 0), (rest+2.5, self.hit+24, -6),
                         (rest+7, self.hit-70, -22), (LENGTH[tier]-.5, self.hit-141, 0)]
        self.end = self.start+self.wait+LENGTH[tier]
        self.stances = self.steps()

    # Travel. The player walks the hold. The release owns its own steps.

    def root(self, t):
        s = t-self.start
        if s <= 0:
            return V((0, -reel.WALK*t, 0))
        y = reel.WALK*(self.start+min(s, max(0, self.wait-3)))+.7*ease((s-self.wait+3.4)/3.2)
        # The long hold can release either side of the 396 to 306 boundary.
        # Cover the two missing walking ticks before the shorter pickup strikes.
        if self.tier == 3 and self.kind == 306:
            y += 2*reel.WALK*ease((s-3)/(self.wait-3))
        u = max(0, s-self.wait)
        if self.tier == 1:
            return V((0, -y, 0))
        hop = .34*max(0, 1-((u-8.5)/1.6)**2) if self.tier == 3 else 0
        # After the target while the drum climbs. Back out again to drag it off.
        return V((0, -y-STEP*ease((u-1.5)/6.5)+.30*ease((u-BACK-HOLD-1)/6), hop))

    def walk(self, until):
        """Planted points of the hold: [side, on, off, point]."""
        # A step is as long as a leg can stay under the travelling hips, so the
        # faster laps take more of them: 6, 5 and 4 a lap.
        mids = [1.5+4*i for i in range(6)]+[24.9+3.2*i for i in range(5)]
        mids += [40.6+2.75*i for i in range(4)]
        while mids[-1] < until:
            mids.append(51.25+2.5*(len(mids)-15))
        rows = [[-1, -9, 1.0, V((-.17, .27, 0))], [1, -9, 3.3, V((.17, -.27, 0))]]
        for i, mid in enumerate(mids[1:], 1):
            sign = -1 if i % 2 else 1
            half = min(2, (mids[i+1]-mid if i+1 < len(mids) else 2.5)/2, (mid-mids[i-1])/2)
            side = yaw(reel.heading(mid)+90) @ V((sign*(.10+.05*reel.build(mid)), 0, 0))
            # Under the hips, which ride round the outside of the wheel.
            out = yaw(reel.heading(mid)) @ V((0, 1, 0))*charge(mid, 0)["shift"]*.8
            rows.append([sign, mid-half, mid+half, V((0, -reel.WALK*mid, 0))+side+out])
        return rows

    def steps(self):
        hit = self.start+self.wait
        here = self.root(hit)
        here.z = 0
        rows = [r for r in self.walk(hit) if (r[1]+r[2])/2 < hit-5.6]
        # The back foot pushes the lunge off and lands again behind the blow. The
        # lead foot steps out across the line of travel and is down before the drum.
        push = self.root(hit-3.8)+V((-.16, 0, 0))
        back, lead = here+V((-.40, .18, 0)), here+V((.46, 0, 0))
        done = self.root(self.end)
        rows += [[-1, max(hit-5.2, self.start+.3), hit-2.4, push], [1, max(hit-1.8, self.start+1.2), 0, lead]]
        rest = hit+BACK+HOLD
        if self.tier == 1:
            rows[-1][2] = hit+8
            rows += [[-1, hit-.2, hit+3.5, back], [-1, hit+6.5, 999, done+V((-.17, .27, 0))],
                     [1, hit+11, 999, done+V((.17, -.27, 0))]]
        else:
            # Two steps after the target under the climbing drum. Both feet are
            # down, wide apart, before it lands.
            air = self.tier == 3
            near, far = here+V((-.54, -.62, 0)), here+V((.26, -.38, 0))
            rows[-1][2] = hit+5.5
            rows += [[-1, hit-.2, hit+1.8, back],
                     [-1, hit+4.6, hit+6.7 if air else rest+1.5, near],
                     [1, hit+(10.2 if air else 8.2), rest+6.5, far],
                     [-1, rest+4.5, 999, done+V((-.17, .27, 0))],
                     [1, rest+9, 999, done+V((.17, -.27, 0))]]
            if air:
                rows.append([-1, hit+10.2, rest+1.5, near])
        kept = []
        for sign in (-1, 1):
            mine = sorted((r for r in rows if r[0] == sign), key=lambda r: r[1])
            for i, row in enumerate(mine):
                if i+1 < len(mine):
                    row[2] = min(row[2], mine[i+1][1]-1.4)
                if row[2] > row[1]+.3 or i == 0:
                    kept.append(row)
        return kept

    def foot(self, sign, t, hips, belt):
        mine = sorted((r for r in self.stances if r[0] == sign), key=lambda r: r[1])
        before = mine[0]
        for row in mine:
            if row[1] <= t:
                before = row
        later = [r for r in mine if r[1] > t]
        if t <= before[2] or not later:
            return before[3].copy()
        s = (t-before[2])/(later[0][1]-before[2])
        point = before[3].lerp(later[0][3], ease(s))
        loose = hips+yaw(belt) @ V((sign*.22, .05, 0))
        point = point.lerp(loose, .5*sin(pi*s))
        # As high as the crouch leaves room for under the hips.
        point.z = (.15+.025*reel.build(min(t, self.start)))*sin(pi*s)
        return point

    # The performance.

    def state(self, t):
        s = t-self.start
        if s <= 0:
            return charge(t, reel.heading(t))
        if s <= self.wait:
            return self.drive(t, s)
        u = s-self.wait
        return self.single(u) if self.tier == 1 else self.double(u)

    def drive(self, t, s):
        """Key-up to face B. The wheel tips over and the hips go first."""
        theta = hermite(s, self.turn)
        p = charge(t, theta)
        e = ease(s/min(3, .8*self.wait))
        left = self.hit-theta
        hips = curve(left, [(0, .33), (55, 1), (140, 0)])
        chest = curve(left, [(0, 0), (55, 1), (140, 0)])
        strike = dict(
            # Up out of the wheel behind the left shoulder, down past the right hip and
            # in low: seen from behind, the drum stays clear of the target until it hits.
            pitch=curve(left, [(0, 3), (60, 1), (110, 3), (165, 22), (215, 6+PLANE[self.tier]),
                               (275, 20), (335, 10)]),
            belt=theta+90+30*hips, chest=theta+50-12*chest,
            away=curve(left, [(0, 26), (60, -8), (200, p["away"])]),
            height=curve(left, [(0, .34), (90, .40), (200, .53), (290, p["height"])]),
            dz=curve(left, [(0, -.12), (95, .02), (240, p["dz"])]),
            rho=curve(left, [(0, .50), (240, p["rho"])]), fold=0, a=.08)
        for k, v in strike.items():
            p[k] = mix(p[k], v, e)
        f = e*(1-ease(left/200))
        p["shift"] *= 1-f
        # Load the back foot, then carry the hips across onto the lead foot.
        p["off"] = V((curve(left, [(0, .18), (60, .02), (120, -.10), (200, 0)]), -.04, 0))*f
        return p

    def single(self, u):
        theta = hermite(u, self.after)
        end = LENGTH[1]
        c = ease((u-6)/(end-6))
        return dict(
            theta=theta, pitch=curve(u, [(0, 3), (3, 5), (8, 0), (end, -4)]),
            belt=theta+curve(u, [(0, 100), (4, 95), (end, 189)]),
            chest=theta+curve(u, [(0, 50), (4, 42), (end, 99)]),
            away=curve(u, [(0, 26), (2, -8), (6, -12), (10, 4), (end, 0)]), fold=8*ease((u-8)/6),
            height=curve(u, [(0, .34), (3, .40), (8, .46), (end, .61)]),
            dz=curve(u, [(0, -.12), (7, -.2), (end, -.28)]),
            rho=curve(u, [(0, .5), (3, .32), (8, .25), (end, 0)]),
            a=curve(u, [(0, .08), (5, .16), (end, .31)]),
            slide=mix(self.slide, -.13, c), shift=0,
            off=V((curve(u, [(0, .18), (6, .10), (end, 0)]),
                   curve(u, [(0, -.04), (2, .08), (6, .06), (end, 0)]), 0)))

    def over(self, q):
        """Heading and pitch a share q of the way from face B to the floor in front."""
        z = self.arc[min(len(self.arc)-1, max(0, round(q*(len(self.arc)-1))))]
        return self.hit+30+degrees(atan2(z.x, -z.y)), degrees(asin(z.z))

    def double(self, u):
        base = self.hit-330
        power = self.tier-2
        end = LENGTH[self.tier]
        rest = BACK+HOLD
        c = ease((u-rest)/(end-rest))
        if u <= BACK:
            # Slowed by the hit, hauled round and up, then let fall.
            k = u/BACK
            theta, pitch = self.over(self.keep*k+(1-self.keep)*k**4)
        elif u <= rest:
            # Dead on the floor with the body's weight on it.
            theta, pitch = self.over(1)
        else:
            # Rocked back onto its edge, then dragged off round the right.
            theta = hermite(u, self.last)
            pitch = hermite(u, [(rest, self.over(1)[1], 0), (rest+2.5, 15, 0), (rest+6, -6, -2),
                                (end-.5, -4, 0)])
        return dict(
            theta=theta, pitch=pitch,
            belt=base+curve(u, [(0, 70), (3, 96), (5.5, 100), (8.5, 44), (BACK, 10), (rest, 8),
                                (rest+3, -6), (end, 18)]),
            chest=base+curve(u, [(0, 20), (4, 76), (6.5, 96), (9, 40), (BACK, 0), (rest, 0),
                                 (rest+3, -34), (end, -72)]),
            # Lean back to haul the slowed drum round, upright under it, then onto it.
            away=curve(u, [(0, 26), (2, -12), (4.5, -14), (8.5, 4), (BACK, 34), (BACK+2, 40),
                           (rest, 38), (rest+2.5, -16), (rest+7, -12), (end, 0)]),
            fold=8*ease((u-rest-6)/(end-rest-6)),
            height=curve(u, [(0, .34), (3, .39), (6, .47), (8.6, .57+.03*power), (9.7, .55),
                             (BACK, .40), (BACK+1.5, .33), (rest, .34), (rest+2.5, .45),
                             (rest+7, .50), (end, .61)]),
            dz=curve(u, [(0, -.12), (3, -.10), (5.5, 0), (8.5, .16), (BACK, -.30),
                         (BACK+2, -.34), (rest, -.32), (end, -.28)]),
            rho=curve(u, [(0, .50), (3, .30), (8.5, .26), (BACK, .30), (rest, .28),
                          (rest+2.5, .12), (end, 0)]),
            a=curve(u, [(0, .08), (5, .14), (BACK, .10), (rest+3, .2), (end, .31)]),
            slide=mix(self.slide, -.13, c), shift=0,
            off=V((curve(u, [(0, .18), (4, .02), (7.5, -.06), (BACK, -.23),
                           (rest, -.23), (rest+5, 0), (end, 0)]),
                   curve(u, [(0, -.04), (3, .06), (8.5, .04), (BACK, -.08), (rest, -.10),
                             (rest+3, .10), (end, 0)]), 0)))


LOG = []


def look(chest):
    """Watch the target while the neck allows, then come round."""
    d = (-chest+180) % 360-180
    return chest+(d if abs(d) < 85 else (180-abs(d))*(1 if d > 0 else -1)*85/95)


def charge_clearance(origin, x, y, z):
    """Keep the original wind-up path, including its clearance above the floor."""
    centre = origin+z*1.5
    return centre.z-abs(x.z)*.375-abs(y.z)*.9-abs(z.z)*.375


def low(origin, x, y, z):
    """Lowest corner of the painted boxes, including the staggered drum edges."""
    return origin.z+h.BASE*min(min(a*z.z, b*z.z)+offset*y.z-(abs(y.z)*w+abs(x.z)*d)/2
                               for a, b, w, d, _, offset in h.HAMMER.parts)


def pose(take, t, p, flat):
    c = h.controls()
    root = take.root(t)
    theta = p["theta"]
    d = yaw(theta) @ V((0, -1, 0))*cos(radians(p["pitch"]))
    front = yaw(p["chest"]) @ V((0, -1, 0))
    tip = d*p["away"]+front*p["fold"]
    off = p.get("off", V())-d*p["shift"]
    hips = V((off.x, off.y, p["height"]))
    h.transform(c["Travel"], root)
    for name, heading, part in (("Pelvis", p["belt"], .18), ("Waist", (p["belt"]+p["chest"])/2, .6),
                                ("Chest", p["chest"], 1), ("Look", look(p["chest"]), .35)):
        h.transform(c[name], hips if name == "Pelvis" else c[name].bone.head_local,
                    lean(tip*part) @ yaw(heading))
    spine = (h.file_turn(h.rotation(c[n])) for n in ("Chest", "Waist", "Pelvis"))
    neck = root+hips-h.pixels(*h.down(*spine))
    shoulders = neck+h.rotation(c["Chest"]) @ h.pixels(0, 2, 0)
    for side, sign in h.SIDES.items():
        c["Hand."+side]["slide"] = p["slide"]-sign*.17
        h.transform(c["PoleArm."+side], shoulders+yaw(p["chest"]) @ V((sign*.65, .12, -.64)))
        h.transform(c["PoleLeg."+side], root+hips+yaw(p["belt"]) @ V((sign*.44, -.85, 0)))
        c["Leg."+side]["pivot"] = 2
        h.transform(c["toe."+side], take.foot(sign, t, root+hips, p["belt"]))

    # Put the grip as near the drawn spot as both arms reach. Each hand stays
    # inside its shoulder's sphere, so the answer moves smoothly from frame to frame.
    pitch = p["pitch"]
    chest = h.rotation(c["Chest"])
    pivots = {sign: neck+chest @ h.pixels(sign*5, 2, 0) for sign in (1, -1)}
    middle = shoulders+front*p["a"]+d*p["rho"]+V((0, 0, p["dz"]))
    after = t-take.start-take.wait
    planted = take.tier in (2, 3) and BACK <= after <= BACK+HOLD
    for arm in (.527, .52, .51, .50, .48, .46, .43):
        spot = middle.copy()
        for _ in range(4):
            z = yaw(theta) @ V((0, -cos(radians(pitch)), sin(radians(pitch))))
            for _ in range(40):
                for sign, pivot in pivots.items():
                    line = spot-z*sign*.17-pivot
                    if line.length > arm:
                        spot += line.normalized()*(arm-line.length)
                    elif line.length < .29:
                        spot += line.normalized()*(.29-line.length)
            y = (flat-z*flat.dot(z)).normalized()
            x = y.cross(z)
            origin = spot-z*p["slide"]
            # The drum rests on the floor. It never sinks into it.
            if after <= 0:
                under = .02-charge_clearance(origin, x, y, z)
            else:
                under = .003-low(origin, x, y, z)
            if abs(under) < 1e-4 or (under < 0 and not planted):
                break
            pitch += degrees(asin(min(1, max(-1, under/1.82))))
        h.transform(c["Hammer"], origin, Matrix((x, y, z)).transposed().to_quaternion())
        solved = h.pose()
        if max((solved["wrist."+s][0]-solved["goal."+s][0]).length for s in h.SIDES) < 1e-6:
            if arm < .52:
                LOG.append(t)
            return
    raise ValueError(f"no grip at tick {t}")


def faces(take, ticks):
    """Where local Y, the drum's axis, points. The two faces are alike, so no face is
    steered anywhere: the drum keeps whichever its motion brings. Swinging, the axis
    lies along the drum's own travel. Between two blows it is only carried along by
    the shaft, and what roll is still missing at the far end, less any half turn, is
    spread over the way there."""
    states = [take.state(t) for t in ticks]
    shafts = [aim(p["theta"], p["pitch"]) for p in states]
    n = len(ticks)
    hit = take.start+take.wait

    def across(i, v):
        v = v-shafts[i]*v.dot(shafts[i])
        return v.normalized() if v.length > 1e-6 else None

    def travel(i):
        move = shafts[min(i+1, n-1)]-shafts[max(i-1, 0)]
        return across(i, move) if move.length > .004 else None

    def near(i, line, flat):
        """Signed roll from flat to the nearer end of this line."""
        if line.dot(flat) < 0:
            line = -line
        return atan2(shafts[i].dot(flat.cross(line)), flat.dot(line))

    def level(i):
        return across(i, yaw(states[i]["theta"]) @ V((-1, 0, 0)))

    # (from, to, what the axis lies along at the far end, whether that way round if
    # it is about as near). Standing on a face, level is a quarter turn off either
    # way: take the one that hands the drum back as the carry holds it.
    free = []
    if take.tier and take.tier > 1:
        rest = hit+BACK+HOLD
        # Up and over: it comes down on a face, whichever arrives. Then it is rocked
        # off that face until it lies level again.
        free = [(hit+2, hit+BACK, lambda i: across(i, UP), False),
                (rest, rest+6, level, True)]
    if take.tier:
        # The carry it settles into is level.
        free.append((take.end-4, take.end, level, False))
    flats = [level(0)]
    turn = [0]*n
    for i in range(1, n):
        t = ticks[i]
        flat = across(i, shafts[i-1].rotation_difference(shafts[i]) @ flats[-1])
        zone = next((z for z in free if z[0] < t <= z[1]), None)
        if zone is None:
            line = None if hit+BACK <= t <= hit+BACK+HOLD else travel(i)
            if line is not None:
                flat = Quaternion(shafts[i], near(i, line, flat)) @ flat
        elif ticks[i-1] <= zone[0]:
            # Entering: carry the axis to the far end and see what is missing there.
            j, there = i, flat
            while j+1 < n and ticks[j+1] <= zone[1]:
                j += 1
                there = across(j, shafts[j-1].rotation_difference(shafts[j]) @ there)
            line = zone[2](j)
            missing = near(j, line, there)
            same = atan2(shafts[j].dot(there.cross(line)), there.dot(line))
            if zone[3] and abs(same) < radians(100):
                missing = same
            for k in range(i, j+1):
                turn[k] = missing*(ease((ticks[k]-zone[0])/(zone[1]-zone[0]))
                                   - ease((ticks[k-1]-zone[0])/(zone[1]-zone[0])))
        flat = Quaternion(shafts[i], turn[i]) @ flat
        flats.append(flat.normalized())
    # Wrists do not snap. Spread each change over a few samples.
    smooth = []
    for i in range(len(flats)):
        total = V()
        for j in range(max(0, i-3), min(len(flats), i+4)):
            total += flats[j]
        smooth.append(total.normalized() if total.length > 1e-6 else flats[i])
    return smooth


def draw(folder, take):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = 80
    scene.frame_end = round(4*take.end)+1
    h.armature(scene)
    c = h.controls()
    ticks = [(f-1)/4 for f in range(1, scene.frame_end+1)]
    for f, (t, flat) in enumerate(zip(ticks, faces(take, ticks)), 1):
        scene.frame_set(f)
        pose(take, t, take.state(t), flat)
        if t <= take.start or t > take.end-3:
            # Stand the tilted boot on its low corner outside the named plants.
            solved = h.pose()
            for side in h.SIDES:
                toe, shin = solved["toe."+side]
                heel = solved["heel."+side][0]
                under = min(toe.z, heel.z)-abs((shin @ h.pixels(2, 0, 0)).z)
                if under < 0 and h.at(c["toe."+side]).z < .01:
                    c["toe."+side].location.z -= under
        if f == 1:
            h.initial_keys(c)
            continue
        for b in c:
            if b.name.split(".")[0] in ("Hammer", "Pelvis", "Travel", "toe", "PoleArm", "PoleLeg"):
                h.key(b, "location")
            if b.name in ("Hammer", "Pelvis", "Waist", "Chest", "Look"):
                h.key(b, "rotation_euler")
            if b.name.startswith("Hand."):
                h.key(b, "slide")
    marks = [(1, "Press"), (81, "Level two"), (161, "Level three")]
    name = "Charge"
    if take.tier:
        hit = take.start+take.wait
        marks = [m for m in marks if m[0] < 4*take.start]+[
            (round(4*take.start)+1, "Key up"), (round(4*hit)+1, "Face B")]
        if take.tier > 1:
            marks.append((round(4*(hit+BACK))+1, "Smash"))
        name = f"Release {take.tier} {take.kind}"
    h.finish_demo(scene, name, marks)
    folder.mkdir(parents=True)
    source = folder/"controls.blend"
    bpy.ops.wm.save_as_mainfile(filepath=str(source))
    return source


def stage(folder, take):
    scene = bpy.context.scene
    for name, eye in [("Rear", (-3.5, 5.1, 3.4)), ("Side", (-6, 0, 1.65))]:
        camera = scene.objects[name]
        camera.parent = scene.objects["root"]
        camera.location = eye
        camera.rotation_quaternion = (V((0, -.15, 1.32))-camera.location).to_track_quat("-Z", "Y")
        camera.data.lens = 30
    for obj in scene.objects:
        if obj.type == "MESH" and obj.parent is None and obj.dimensions.y > 29:
            obj.scale.y = 3
            obj.location.y -= 30
    info = dict(start=take.start, end=take.end, level=take.tier or 0, kind=take.kind or 0)
    target = scene.objects["Target"]
    if take.tier:
        # A stand-in to rehearse against. Only the game can establish a hit.
        hit = take.start+take.wait
        info.update(face_b=hit, wind=take.start+take.wait/2)
        first = round(4*hit)+1
        scene.frame_set(first)
        face = scene.objects["B"].matrix_world.translation.copy()
        # The face ends a fifth of a block inside it: a blow has to overlap to count.
        rest = V((face.x+.10, face.y-.05, 0))
        gone = rest+V((0, -KNOCK, 0))
        if take.tier == 1:
            gone = rest+V((0, -2, 0))
        keys = [(first-1, rest, 0), (first+3, rest.lerp(gone, .3), 14), (first+20, gone, 0)]
        if take.tier > 1:
            info["face_a"] = hit+BACK
            second = round(4*(hit+BACK))+1
            # The smash throws it off the spot where the drum stands.
            keys += [(second-1, gone, 0), (second+3, gone+V((0, -.1, 0)), 20),
                     (second+24, gone+V((0, -1.4, 0)), 0)]
        for frame, point, bend in keys:
            target.location = point
            target.rotation_quaternion = Quaternion((0, 1, 0), radians(bend))
            for k in ("location", "rotation_quaternion"):
                target.keyframe_insert(k, frame=frame)
    else:
        target.location = (0, -60, 0)
    info["target"] = list(target.location) if not take.tier else list(rest)
    info["short"] = LOG
    # Where each foot stands, for the split: [side, on, off] in scene ticks.
    info["plants"] = [["left" if r[0] > 0 else "right", r[1], min(r[2], take.end)]
                      for r in sorted(take.stances, key=lambda r: r[1])]
    (folder/"info.json").write_text(json.dumps(info))
    scene["reel"] = json.dumps({k: v for k, v in info.items() if k != "short"})
    # The split owns the marks. Do not use the demo timing from hammer_lift.
    scene["slop_frames"] = "{}"
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/"master.blend"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("level", type=int, choices=[0, 1, 2, 3], help="0 draws the charge alone")
    parser.add_argument("pickup", type=int, nargs="?", choices=reel.CLASSES)
    parser.add_argument("--edit", type=Path, help="rebuild a saved Action instead of drawing")
    args = parser.parse_args(sys.argv[sys.argv.index("--")+1:])
    folder = args.folder.resolve()
    if folder.exists():
        parser.error("choose a fresh directory")
    take = Take(args.level, args.pickup) if args.level else Take()
    source = args.edit or draw(folder, take)
    h.build(folder/"stage", source)
    stage(folder, take)
