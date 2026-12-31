"""Player keys for the BossShots figure stand. All offsets are in model pixels."""
from dataclasses import dataclass, field
import json

from bake import X, Y, Z, apply, leg, rot, sleeve
from kit import IDENTITY, ZERO
from kit.hammer import reach
from kit.spine import down, orientation


@dataclass
class Figure:
    origin: tuple = (0, -60, 0)
    tracks: dict = field(default_factory=dict)
    parents: dict = field(default_factory=dict)
    boxes: list = field(default_factory=list)
    colors: dict = field(default_factory=dict)

    def key(self, name, tick, turn=IDENTITY, at=ZERO):
        track = self.tracks.setdefault(name, [])
        if tick < 0 or (track and track[-1][0] >= tick):
            raise ValueError(f"{name} out of order at {tick}")
        track.append([tick, *(round(x, 6) for x in (*at, *turn))])

    def mount(self, name, parent):
        self.parents[name] = parent

    def box(self, joint, center, size, color):
        self.boxes.append(dict(joint=joint, center=center, size=size, color=color))

    def player(self, tick, p, *, pelvis=ZERO, neck=ZERO, bank=0, shoulders=(ZERO, ZERO),
               ankles=(ZERO, ZERO), legs=None, overall=IDENTITY,
               targets=(None, None), off_turn=0):
        """An existing kit Pose with optional extra joints. Direct legs take thigh YXZ and fold."""

        def absolute(q):
            return rot(overall, Y(p.face), q)

        x, z = p.shift
        belt = absolute(orientation(pelvis, 0))
        waist = absolute(orientation(p.waist or (p.twist/2, p.lean/2, p.bank/2), 0))
        chest = absolute(orientation((p.twist, p.lean, p.bank), 0))
        self.key("hips", tick, belt, (x, -p.height, -z))
        self.key("waist", tick, waist)
        self.key("chest", tick, chest)
        self.key("head", tick, absolute(rot(Y(p.head[0]+.14*p.twist),
                 X(p.head[1]+.22*p.lean), Z(bank))), neck)
        for i, s in enumerate(("_r", "_l")):
            self.key("shoulder"+s, tick, at=shoulders[i])
            upper, elbow = sleeve(*(p.arm, p.free)[i])
            upper = absolute(upper)
            if targets[i]:
                target, pole = targets[i]
                dx, dy, dz = shoulders[i]
                offset = apply(chest, (10*i-5+dx, 2+dy, dz))
                shoulder = tuple(a-b for a, b in zip(offset, down(chest, waist, belt)))
                upper, elbow, miss = reach(shoulder, target, 2*i-1, pole)
                if miss > .02:
                    raise ValueError(f"hand{s} short by {miss:.2f} pixels at {tick}")
            self.key("arm"+s, tick, upper)
            self.key("elbow"+s, tick, elbow)
            bend, twist, roll = (p.wrist, p.off_wrist)[i] or ZERO
            self.key("wrist"+s, tick, rot(Y(twist), X(bend), Z(roll)))
            if legs:
                yaw, pitch, roll, fold = legs[i]
                upper, knee = rot(Y(yaw), X(pitch), Z(roll)), X(fold)
            else:
                dx, y, dz = p.feet[i]
                side = 2*i-1
                upper, knee = leg((x, p.height, -z), pelvis[0], (dx+side*1.9, y, -dz), side)
            self.key("leg"+s, tick, absolute(upper))
            self.key("knee"+s, tick, knee)
            self.key("ankle"+s, tick, orientation(ankles[i], 0))
            angles = (p.blade, p.twin)[i]
            if angles:
                yaw, elevation = angles
                blade = rot(Y(yaw), X(-elevation), Z(off_turn if i else p.turn), Y(180))
                self.key("blade"+s, tick, absolute(blade), (0, 0, 0 if i else -p.slide))

    def command(self):
        return "figure " + json.dumps(vars(self), allow_nan=False, separators=(",", ":"))
