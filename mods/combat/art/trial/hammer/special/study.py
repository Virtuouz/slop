"""Build an editable Action or render the active one in Blender 4.3."""
import sys
from math import atan2, cos, degrees, radians, sin
from pathlib import Path

import bpy
from mathutils import Quaternion, Vector

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[2])]
import hammer_rig as rig
from tempo import RISE, timing
from pickup import draw, step
from turn import curve, drawings, foot

ROWS = drawings()
TARGET = 8.90
UP = Vector((0, 0, 1))
RIGHT = Vector((-1, 0, 0))
CORNERS = [Vector((u*d/2, offset+v*w/2, length))*rig.BASE
           for a, b, w, d, _, offset in rig.HAMMER.parts
           for length in (a, b) for u in (-1, 1) for v in (-1, 1)]


def vec(x, y, z):
    return Vector((x, -y, z))


def yaw(angle):
    return Quaternion(UP, radians(angle))


def turn(x, y=0):
    return Quaternion(-RIGHT, radians(x)) @ Quaternion((0, 1, 0), radians(y))


LEVEL = 46
LAPS = (17, 14, 12, 11)
CAP_SPEED = 24.3702  # Mean world speed on the fourth lap, blocks/s.
EXIT = LEVEL+sum(LAPS)


def release(speed):
    """Ticks to plant, ticks from plant to hit, and mean swing speed."""
    scale = CAP_SPEED/speed
    return 11*scale, 4*scale, (31.8013/CAP_SPEED)*speed


sweep_time, drive_time, _ = release(CAP_SPEED)
PLANT = EXIT+round(sweep_time)
CONTACT = PLANT+round(drive_time)
ARREST = CONTACT+9
END = ARREST+21


def release_clock(elapsed, speed):
    """Advance the cap-speed drawings at the fraction of speed earned."""
    sweep, drive, _ = release(speed)
    if elapsed <= sweep:
        return EXIT+elapsed*sweep_time/sweep
    return PLANT+(elapsed-sweep)*drive_time/drive


def drawing_phase(frame):
    """Map elapsed ticks to the original drawing clock."""
    if frame <= 64:
        return frame
    if frame <= 129:
        return curve([(43, 46), (64, 64), (85, 82), (102, 100), (116, 118),
                      (129, 136), (142, 154)], frame)[0]
    if frame >= 155:
        if frame >= 158:
            return frame+23
        return curve([(154, 176.6), (155, 178), (156, 179.32), (158, 181), (159, 182)], frame)[0]
    return curve([(116, 118), (129, 136), (133, 142), (137, 150), (141, 156.4),
                  (145, 164.8), (147, 168), (151, 173), (155, 178), (159, 183)], frame)[0]


def drawing_time(t):
    # Give the first circle time to climb, then converge to the held cadence.
    if t <= 23:
        return t
    if t >= 148:
        if t <= 173:
            return curve([(147, 135), (148, 136), (151, 139), (156, 142), (161, 145),
                          (167, 149), (173, 153), (180, 157), (186, 160), (187, 161)], t)[0]
        if t >= 190:
            return t-20
        return curve([(147, 135), (148, 136), (151, 139), (156, 142), (161, 145),
                      (167, 149), (173, 153), (176, 154.71), (178, 155.82), (180, 157),
                      (182, 159.5), (185, 164), (188, 167.6), (190, 170), (191, 171)], t)[0]
    if t >= 76:
        return t-12
    return curve([(22, 22), (23, 23), (33, 30), (43, 36), (51, 42),
                  (58, 48), (64, 54), (70, 59), (76, 64), (77, 65)], t)[0]


def solve(t, tick, elapsed):
    travel, x, y, height, belt, ribs, fold, bank, heading, pitch, side, push, lift, slide = curve(ROWS, t)
    c = rig.controls()
    root = vec(0, travel, 0)
    hip = vec(x, y, height)
    if 134 < t < 161:
        hip += vec(*curve([(134, 0, 0), (136, .04, .07), (138, .063, .069),
                           (140, 0, -.07), (143, -.05, -.055), (146, -.065, -.04),
                           (150, -.062, 0), (154, -.03, .04), (157, -.02, -.03), (161, 0, 0)], t), 0)
    if 128 < tick < 138:
        hip.z = curve([(127, .45), (128, .47), (130, .50), (132, .449), (134, .49), (136, .461),
                       (138, .41), (139, .408)], tick)[0]
    if 158 < tick < 178:
        # Keep the weight moving into the brace as the rear boot releases.
        across, lane = curve([(157, -.185, 5.337), (158, -.175, 5.357),
                              (161, -.14, 5.45), (165, -.105, 5.604), (168, -.074, 5.738),
                              (171, -.088, 5.885), (174, -.07, 6.04), (176, -.025, 6.15),
                              (178, .05, 6.29), (179, .079, 6.363)], tick)
        hip.x, hip.y = across, travel-lane
    if 38 <= t <= 58:
        # Flex before each exchange so a reaching boot never snaps the belt down.
        hip.z -= curve([(38, 0), (39, 0), (46, .046), (49, .04), (53, .073),
                        (57, 0), (58, 0)], t)[0]
    # Turn underneath the haft. Give the butt a lane outside the helmet.
    under = curve([(0, 0), (32, 0), (37, 40), (44, 57), (53, 54), (59, 39),
                   (63, 0), (64, 0), (136, 0), (145, 0), (150, 30), (156, 50), (161, 54), (165, 26), (169, 7), (174, 51),
                   (181, 71), (189, 75), (196, 55), (210, 48), (219, 0), (233, 0)], t)[0]
    under = max(0, under)
    ribs += under
    belt += under*.68 if t > 64 else 0
    slide -= under*.0045
    push += under*.0048
    side += under*.0004
    lift -= under*.0012
    pelvis = yaw(belt)
    waist = yaw((belt+ribs)/2) @ turn(.63*fold, .55*bank)
    chest = yaw(ribs) @ turn(fold, bank)
    # Counterbalance follows the drum, independent of the yaw of the ribs.
    load = curve([(0, 0), (32, 0), (36, 0), (42, .16), (49, .27), (55, .54),
                  (61, .9), (64, 1), (65, 1), (136, 1), (137, 1), (141, 0),
                  (142, 0), (233, 0)], t)[0]
    if load > 0:
        def lean(deg):
            return yaw(heading) @ turn(-deg*load) @ yaw(-heading)
        pelvis = lean(18) @ pelvis
        waist = lean(43) @ waist
        chest = lean(22) @ chest
    # Let the upper body follow the passing drum before countering its fall.
    ride = max(0, curve([(0, 0), (28, 0), (33, 0), (41, 1), (49, 1),
                         (58, 0), (61, 0), (233, 0)], t)[0])
    waist = yaw(heading) @ turn(46*ride) @ yaw(-heading) @ waist
    chest = yaw(heading) @ turn(21*ride) @ yaw(-heading) @ chest
    high = curve([(0, 0), (33, 0), (36, 0), (43, 1), (52, 1), (60, 0),
                  (62, 0), (233, 0)], t)[0]
    if high > 0:
        lift += .35*high
        push += .09*high
    stride = max(0, curve([(0, 0), (136, 0), (139, 0), (142, 1), (145, 1),
                           (149, 0), (152, 0), (233, 0)], t)[0])
    # Tip the belt toward the free leg and counter the drum through the ribs.
    pelvis = pelvis @ turn(0, -19*stride)
    waist = yaw(heading) @ turn(-19*stride) @ yaw(-heading) @ waist
    spin = max(0, curve([(0, 0), (57, 0), (60, 0), (64, 1), (65, 1),
                         (136, 1), (137, 1), (140, 0), (142, 0), (233, 0)], t)[0])
    lift += .06*spin
    slide -= .185*spin
    chest = chest @ turn(35*spin) @ yaw(23*spin)
    ribs += 23*spin
    clear = max(0, curve([(0, 0), (24, 0), (25, 0), (28, 1), (40, 1), (43, 0),
                          (54, 0), (59, 1), (63, 1), (137, 1), (140, 1), (142, 0),
                          (145, 0), (148, 1), (151, 1), (154, 1), (165, 1), (170, 1),
                          (176, 1), (181, 0), (183, 0), (233, 0)], t)[0])
    slide = min(slide, slide+(-.46-slide)*clear)
    slide = max(-.475, slide)
    strength = curve([(55, .63), (64, .63), (82, .71), (100, .83), (118, .96),
                      (130, 1), (136, 1), (142, 1)], t)[0]
    # Flight, overhead catch, shared orbit. Direct the torso from the shaft.
    gap = .14
    if 64 <= t < 142:
        mix, lead, lag = curve([(24, 0, 0, 0), (27, .5, 10, 19), (30, 1, 34, 49),
                               (36, 1, 34, 49), (42, 1, 26, 38), (48, 1, 18, 28),
                               (54, 1, 10, 18), (61, 1, 2, 3), (63, 1, 1.86, 1.86), (64, 1, 1.86, 1.86),
                               (135, 1, 1.86, 1.86), (136, 1, 1.86, 1.86), (138, .62, 0, 0), (142, 0, 0, 0)], t)
        mix = min(1, mix)
        ribs += (heading-lead-ribs)*mix
        belt += (heading-lag-belt)*mix
        gap -= .06*mix
        slide += (-.535-slide)*mix
        clear *= 1-mix
        side *= 1-mix
        push += (.435-push)*mix
        lift += (-.12+.39*high-lift)*mix
        pelvis = pelvis.slerp(yaw(belt) @ turn(-17*spin), mix)
        waist = waist.slerp(yaw(belt) @ turn(-43*spin*strength-13+22*ride), mix)
        chest = chest.slerp(yaw(ribs) @ turn(-19*spin*strength-6-16*high), mix)
    if elapsed < 64:
        (travel, x, y, height, belt, ribs, fold, bank, heading, level, side,
         push, lift, slide, gap, bow, seat, gaze_start) = draw(elapsed)
        root = vec(0, travel, 0)
        hip = vec(x, y, height)
        pelvis = yaw(belt) @ turn(seat)
        waist = yaw((belt+ribs)/2) @ turn(bow, bank*.55)
        chest = yaw(ribs) @ turn(fold, bank)
        pitch = -4
        ride = clear = 0
    if 157 < t < 177:
        belt = 2160+curve([(156, 292), (157, 299), (160, 307), (164, 314),
                           (168, 323), (170, 336), (173, 385), (177, 447.19), (178, 459)], t)[0]
        pelvis = yaw(belt)
        waist = yaw((belt+ribs)/2) @ turn(.63*fold, .55*bank)
    if 164 < t < 177:
        # The striking end passes the torso again on contact.
        blend = min(1, max(0, curve([(164, 0), (166, 0), (169.75, 1),
                                     (171, 1), (176, 0), (177, 0)], t)[0]))
        ribs += (heading-3-ribs)*blend

        chest = chest.slerp(yaw(ribs) @ turn(fold, bank), blend)
        pelvis = yaw(belt)
        waist = yaw((belt+ribs)/2) @ turn(.63*fold, .55*bank)
        gap -= .06*blend
        slide += (-.535-slide)*blend
        push += (.44-push)*blend
        clear *= 1-blend
    if 137 <= t <= 161:
        back = max(0, curve([(137, 0), (139, 0), (142, 40), (145, 45), (149, 44),
                             (153, 30), (157, 32), (160, 0), (161, 0)], t)[0])
        waist = yaw(heading) @ turn(-back) @ yaw(-heading) @ waist
    if 162 < tick < 173:
        # Allow the standing knee time to unwind as the boot comes off its pivot.
        delay = curve([(162, 0), (164, 0), (166, 4), (168, 10), (169, 11),
                       (171, 3), (172, 0), (173, 0)], tick)[0]
        belt -= delay
        pelvis = yaw(-delay) @ pelvis
    if 139 < tick < 178:
        extra = curve([(139, 0), (142, 7), (145, 4), (149, 3), (154, 12), (158, 10),
                       (162, 3), (166, 0), (168, 0), (178, 0)], tick)[0]
        if tick >= 168:
            desired = curve([(167, 267), (168, 273.24), (170, 282), (173, 302),
                             (176, 322), (178, 337), (179, 351)], tick)[0]
            axis = chest @ vec(0, 1, 0)
            extra = (desired-degrees(atan2(axis.x, -axis.y))+180)%360-180
        chest = yaw(extra) @ chest
        ribs += extra
    # Open the hips through the brace. Keep the shoulders turning as the head climbs.
    if 143 < elapsed < 167:
        drive, open_ribs = curve([
            (143, 0, 0), (145, -4, 0), (147, -10, 0), (148, -8, 0), (150, -5, -1), (152, 16, 3),
            (153, 27, 9), (154, 39, 17), (155, 47, 25), (156, 51, 17),
            (157, 54, 11), (159, 38, 9), (162, 12, 5), (165, 1, 2),
            (167, 0, 0)], elapsed)
        if elapsed > RISE:
            open_ribs += curve([(RISE, 0), (158.5, 7), (161, 2), (164, 0), (167, 0)], elapsed)[0]
        belt += drive
        ribs += open_ribs
        pelvis = yaw(drive) @ pelvis
        chest = yaw(open_ribs) @ chest
        waist = yaw((drive+open_ribs)/2) @ waist
    # Keep the hip inside the bent toe branch. Swing toes may tuck in.
    wrap = max(0, curve([(0, 0), (148, 0), (150, 0), (154, 1), (158, 1),
                         (161, .34), (164, 0), (165, 0), (233, 0)], t)[0])
    side -= .21*wrap
    lift -= .02*wrap
    push -= .04*wrap
    gap -= .04*wrap
    slide -= .01*wrap
    # Lead with the knee plane, then extend the toe toward its landing.
    opening, reach, rise, flight = curve([
        (130, 0, .22, -.4, 0), (136, 8, .2, -.4, 0), (137.5, 29, .25, -.32, 0),
        (139, 47, .36, -.24, 1), (142, 60, .59, .14, 1), (145, 64.91, .63, .33, 1),
        (149, 57, .59, .27, 1), (153, 43, .56, .06, 1), (155, 36, .61, -.16, .82),
        (157, 14, .6, -.37, 0), (161, 13, .5, -.4, 0)], t)
    # Hold closer to the butt and keep the fists high over the belt.
    orbit = max(0, min(1, (elapsed-57)/6, (133-elapsed)/4))
    lift += .105*orbit
    if elapsed < 64:
        level += .091*orbit
    fold_in = max(0, curve([(131, 0), (132, 0), (134, .72), (136, 1), (138, .62), (139, 0), (140, 0)], elapsed)[0])
    slide -= .16*fold_in
    lift += .055*fold_in
    push += .11*fold_in
    pitch -= 2*fold_in
    gather = max(0, curve([(125, 0), (126, 0), (129, 1), (131, .72), (134, 0), (135, 0)], elapsed)[0])
    lift += .18*gather
    push -= .105*gather
    pitch += 6*gather
    slide -= .038*orbit
    gap -= .035*orbit
    heave = max(0, curve([(197, 0), (198, 0), (203, .55), (209, 1), (213, .65), (218, 0)], elapsed)[0])
    heading += 18*heave
    lift += .13*heave
    push += .09*heave
    slide -= .13*heave
    follow_grip = max(0, curve([(155, 0), (155.3, 0), (157, 1), (164, 1), (171, 1), (175, 0), (176, 0)], elapsed)[0])
    slide -= .094*follow_grip
    gap -= .032*follow_grip
    # Draw the rear fist toward the butt to clear the cuff on the rise.
    close = max(0, min(1, (elapsed-158)/2, (164-elapsed)/2))
    gap -= .027*close
    slide -= .08*close
    # Keep the anchor hand on the grip even at full extension.
    slide = max(slide, gap-.625)
    lift += .06*follow_grip
    toes = {}
    minimum = 0
    for hand, sign in rig.SIDES.items():
        toe = vec(*step(sign, elapsed)) if elapsed < 64 else vec(*foot(sign, t))
        if elapsed < 64 and toe.z > 0:
            # Sweep the free boot about the turning hip.
            arc = root+hip+yaw(belt) @ vec(sign*.35, .21, 0)
            arc.z = toe.z
            toe = toe.lerp(arc, min(.88, toe.z*7))
        elif 56 <= t <= 132 and toe.z > 0:
            phase = min(1, toe.z/.21) * (.5 if t > 128 else 1)
            toe += yaw(belt) @ vec(sign*.52, .13 if sign > 0 else -.23, 0)*phase
            toe.z += (.22 if sign > 0 else .11)*phase
        if sign > 0 and 132 < t < 136:
            # Take the gathering step outside the hip, away from the knee pole.
            arc = root+hip+yaw(belt) @ vec(.35, .19, 0)
            arc.z = toe.z+.08
            toe = toe.lerp(arc, sin(radians(45*(t-132)))**2)
        if sign > 0 and 137.5 < t < 157:
            socket = root+hip+pelvis @ vec(.11133, 0, 0)
            toe = toe.lerp(socket+yaw(belt+opening) @ vec(0, reach, rise), min(1, max(0, flight)))
        if sign > 0 and 142 < t < 150:
            # Extend along the hip-to-boot line at the top of the lift.
            line = toe-socket
            toe += line.normalized()*curve([(142, 0), (144, .024), (145, .006), (146, 0), (150, 0)], t)[0]
        if toe.z > 0:
            toe.z += .16*ride*min(1, toe.z/.15)
        toes[hand] = toe
        offset = toe-root-hip-pelvis @ vec(sign*.11133, 0, 0)
        if (sign > 0 and 137.5 < t < 156) or (sign < 0 and 128 < t < 132):
            continue
        minimum = max(minimum, hip.z+offset.z-toe.z+max(0, .418**2-offset.x**2-offset.y**2)**.5)
        hip.z = min(hip.z, hip.z+offset.z+max(.07, .719**2-offset.x**2-offset.y**2)**.5)
    if 155 < t < 170:
        # Ease into the toe reach limit during the weight transfer.
        ease = min(1, (t-155)/3, (170-t)/2)
        hip.z = max(hip.z, minimum)+ease*max(0, .06-abs(hip.z-minimum))**2/.24
    else:
        hip.z = max(hip.z, minimum)
    for hand, sign in rig.SIDES.items():
        toe = toes[hand]
        socket = root+hip+pelvis @ vec(sign*.11133, 0, 0)
        line = toe-socket
        if toe.z > 0:
            toe = socket+line.normalized()*min(.72, max(.418, line.length))
        rig.transform(c['toe.'+hand], toe)
        c['Leg.'+hand]['pivot'] = 2
    rig.transform(c['Travel'], root)
    rig.transform(c['Pelvis'], hip, pelvis)
    gaze = curve([(12, 62), (24, 46), (31, 6), (40, 6), (50, 7), (56, 2), (62, 20),
                  (64, 20), (136, 20), (138, 20), (157, 57), (169, 4), (179, 1),
                  (190, 2), (202, 7), (214, 13), (233, 62)], t)[0]
    follow = max(0, curve([(0, 0), (168, 0), (171, 0), (174, 1), (176, 1), (180, 0), (182, 0), (233, 0)], t)[0])
    tilt = fold*.36-13*load-12*spin-35*max(0, high)-25*follow
    tilt -= curve([(0, 0), (142, 0), (145, 9), (149, 18), (153, 43), (159, 59), (162, 32), (166, 0), (168, 0), (233, 0)], t)[0]
    look = yaw(ribs+gaze-15*spin) @ turn(tilt, bank*.4)
    if elapsed < 64:
        look = yaw(ribs+gaze_start) @ turn(fold*.36-25*spin, bank*.4)
    for name, q in [('Waist', waist), ('Chest', chest), ('Look', look)]:
        rig.transform(c[name], c[name].bone.head_local, q)
    neck = root+hip-rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
    shoulders = neck+chest @ rig.pixels(0, 2, 0)
    for hand, sign in rig.SIDES.items():
        knee = curve([(0, 0), (145, 0), (148, 0), (152, -48), (156, 0),
                      (158, 0), (233, 0)], t)[0] if sign < 0 else 0
        leg_pole = yaw(belt+knee) @ vec(sign*.51, 1, 0)
        if 8 < elapsed < 26:
            spread = curve([(8, 0), (13, 9), (17, 19), (20, 27), (23, 7), (26, 0)], elapsed)[0]
            leg_pole = yaw(sign*spread) @ leg_pole
        socket = root+hip+pelvis @ vec(sign*.11133, 0, 0)
        if sign > 0 and 133 <= t <= 165:
            direction = yaw(belt+opening) @ vec(0, 1, 1.3)
            weight = min(1, (165-t)/5)
            leg_pole = leg_pole.lerp(socket-root-hip+direction, weight*weight*(3-2*weight))
        if sign < 0 and 132 < t < 176:
            # Turn about the loaded toe, keeping the knee in the plane of the boot.
            angle = curve([(132, -27), (135, 10), (139, -14), (144, -20), (149, -20),
                           (153, -21), (157, -51), (159, -54), (161, -40), (165, -33), (170, -34),
                           (173, -25), (176, -27)], t)[0]
            leg_pole = socket-root-hip+yaw(belt+angle) @ vec(0, 1, 0)
        if 163 < tick < 178:
            adjust = curve([(163, 0, 0), (165, 0, -6), (168, 0, -9), (168.75, 0, -6), (169, 0, -6),
                            (170, 0, 8), (172, 3, 0), (174, 10, -8), (176, 5, -5), (178, 0, 0)], tick)
            leg_pole = yaw(adjust[0 if sign > 0 else 1]) @ leg_pole
        if sign > 0 and 145 < elapsed < 150:
            leg_pole = yaw(curve([(145, 0), (147, -22), (150, 0)], elapsed)[0]) @ leg_pole
        if sign < 0 and 150 < elapsed < 159:
            leg_pole = yaw(curve([(150, 0), (152, -12), (155, -27), (157, -22), (159, 0)], elapsed)[0]) @ leg_pole
        rig.transform(c["PoleLeg."+hand], root+hip+leg_pole)
        gather = max(0, curve([(0, 0), (136, 0), (138, 0), (143, 1), (157, 1),
                               (165, 0), (168, 0), (233, 0)], t)[0])
        pole = shoulders+yaw(ribs) @ vec(sign*.82, -.36, -.56+.86*gather)
        if elapsed < 64 and sign < 0:
            # Open the elbow over the handle as the head passes the ribs.
            angle = radians(curve([(0, 40), (8, 92), (27, 108), (32, 14), (39, 82),
                                   (45, 57), (51, 30), (60, 5), (64, 0)], elapsed)[0])
            raised = shoulders+chest @ vec(-5/16-cos(angle), 0, sin(angle))
            pole = pole.lerp(raised, min(1, (64-elapsed)/8))
        if elapsed > 124:
            # Guide the elbows clear as the haft runs back between the hands.
            right, left = curve([
                (124, -30, -30), (130, 55, 5), (134, 96, 72), (141, 92, 74),
                (146, 113, 25), (150, 97, -20), (153.7, 10, -35), (161, 10, -45),
                (170, 10, -38), (177, 36, -115), (182, 65, -66), (191, 65, -40),
                (199, 70, 100), (207, 106, 85), (212, 110, 82), (216, 75, 72), (218, 40, 40)
            ], elapsed)
            angle = radians(right if sign < 0 else left)
            guide = shoulders+chest @ vec(sign*(5/16+cos(angle)), 0, sin(angle))
            pole = pole.lerp(guide, min(1, (elapsed-124)/5, (218-elapsed)/1.2 if sign > 0 else 1))
        rig.transform(c['PoleArm.'+hand], pole)
        c['Hand.'+hand]['slide'] = slide-sign*gap

    # Carry the transverse drum with the plane of the swing.
    cant = curve([(12, 6), (30, 0), (60, 0), (140, 0), (150, 0), (164, -21), (171, -36), (182, -21),
                  (196, 6), (233, 6)], t)[0]
    if elapsed < 64:
        cant = max(0, 6-elapsed)
    # As the fighter settles, lever the drum about one corner of its cage.
    contact = min(1, max(0, min((t-195)/3, (216-t)/5)))
    contact = contact*contact*(3-2*contact)

    def fit(mid, shaft):
        for sign in (-1, 1):
            start = shoulders+chest @ vec(sign*5/16, 0, 0)+shaft*(sign*gap)
            line = mid-start
            mid = start+line.normalized()*min(.515, max(.299, line.length))
        forward = chest @ vec(0, 1, 0)
        butt = mid-shaft*(.625+slide)
        mid += forward*max(0, .245-(butt-neck).dot(forward))*min(1, clear)
        return mid

    if 158 < tick < 174:
        # Let the drum drop faster as the arc comes across the lane.
        pitch += curve([(158, 0), (159, 0), (162, 2.6), (164, 3.1), (166, 2.6),
                        (168, 1.25), (169, -.03), (170, -1.8), (171, -2.4), (173, 0), (174, 0)], tick)[0]
    if 160 < tick <= 163:
        heading = 2160+curve([(159, 108), (160, 117.24), (162, 131.6), (164, 143.2)], tick)[0]
    if 163 < tick <= 168:
        # Shaft yaw at quarter ticks. Space the drum by distance along its falling arc.
        sweep = (
            137.5725, 138.9832, 140.4047, 141.8271, 143.2504, 144.6802, 146.1213, 147.5731,
            149.0349, 150.5145, 152.0173, 153.5388, 155.0750, 156.6405, 158.2415, 159.8655,
            161.5030, 163.1563, 164.8275, 166.5074, 168.1877,
        )
        u = (tick-163)*4
        i = min(int(u), len(sweep)-2)
        heading = 2160+sweep[i]+(u-i)*(sweep[i+1]-sweep[i])
    if 147 < elapsed < 155:
        # Accelerate across the brace. The drawing spans eight source ticks and plays in four.
        whip = (
            168.1879, 170.5760, 172.9889, 175.4152, 177.9144, 180.3529, 182.6317, 184.9614,
            187.9123, 190.8955, 194.0447, 197.2813, 200.5970, 204.1274, 208.0292, 212.3064,
            216.8879, 221.7618, 227.0090, 232.6603, 238.7396, 245.3216, 252.6897, 260.8154,
            269.5091, 278.2590, 286.6625, 294.9490, 303.2148, 311.7362, 320.7771, 330.0078,
            339.9999,
        )
        u = (elapsed-147)*4
        i = int(u)
        heading = 2160+whip[i]+(u-i)*(whip[i+1]-whip[i])
    if 153.75 < elapsed < 159:
        pitch += curve([(153.75, 0), (154, 0), (155, 9.5), (156, 10), (157, 8), (159, 0)], elapsed)[0]
    # Carry the low arc past contact before spending it on the climb.
    if 155 < elapsed <= RISE:
        advance, lower = curve([
            (155, 0, 0), (155.5, 2.75, 0), (156, 10, 1), (157, 37, 2),
            (157.5, 50, 3), (158, 59, 4), (159, 65, 4), (161, 55, 3),
            (164, 22, 1), (166, 4, 0), (167, 0, 0)], elapsed)
        heading += advance
        pitch -= lower
    # Keep the shaft sweeping over the shoulder as the hands rise.
    if RISE < elapsed < 171:
        direction, pitch = curve([
            (RISE, 66, 19.8), (158, 87, 25), (159, 98, 34),
            (161, 103, 46), (164, 109, 58),
            (166, 115, 63), (167, 120, 63.5), (169, 133, 58.5), (171, 150.5, 48.1)], elapsed)
        heading = 2160+direction
    for iteration in range(10):
        q = yaw(heading) @ turn(90-pitch) @ yaw(90+cant)
        shaft = q @ UP
        mid = shoulders+yaw(ribs) @ vec(side, push, lift)
        # Project the shared midpoint onto both reach shells.
        for _ in range(16):
            mid = fit(mid, shaft)
        origin = mid-shaft*slide
        if elapsed < 64 and iteration < 7:
            error = level-(origin+shaft*rig.CENTER).z
            if abs(error) > .000003:
                pitch += degrees(error/(rig.CENTER-slide))
                continue
        low = origin.z+min((q @ v).z for v in CORNERS)
        if iteration == 0 and 160 < t < 168:
            # Round the transition to the floor skim.
            pad = min(1, (t-160)/2, (168-t)/2)*.105
            if abs(low) < pad:
                pitch += degrees((pad-low)**2/(4*pad*1.85))
                continue
        if low >= .00001:
            break
        pitch += degrees((.0001-low)/1.85)
    if contact:
        corner = min(CORNERS, key=lambda v: (v-Vector((-.319, .744, 1.659))).length)
        spot = (origin+q @ corner).lerp(Vector((-.96, -4.96, 0)), contact)
        for _ in range(12):
            ray = (spot-mid).normalized()
            arm = corner-UP*slide
            q = (q @ arm.normalized()).rotation_difference(ray) @ q
            shaft = q @ UP
            mid = spot-ray*arm.length
            mid = fit(mid, shaft)
        origin = spot-q @ corner
    rig.transform(c['Hammer'], origin, q)


def build(folder):
    folder.mkdir(parents=True)
    if abs(rig.CENTER-1.39375) > 1e-5:
        raise ValueError("Use the 85% trial calibration")
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.world = bpy.data.worlds.new("Stage")
    scene.world.color = (.31, .4, .48)
    scene['slop_rig'] = rig.SCHEMA
    scene.render.fps = 80
    scene.frame_start, scene.frame_end = 0, END*4
    obj = rig.armature(scene)

    c = rig.controls()
    # transform unwraps Euler angles against the previous pose. Preserve
    # the strike as the seed for frame zero when sampling the extra arc.
    strike = {}

    def centre(at):
        tick = drawing_phase(at)
        solve(drawing_time(tick+12), tick, at)
        if at == 155:
            for name in ('Pelvis', 'Waist', 'Chest', 'Look', 'Hammer'):
                strike[name] = c[name].rotation_euler.copy()
        return tuple(rig.pose()['centre'][0])

    frames = timing(centre)
    (folder/'timing.txt').write_text(''.join(f'{at}\n' for at in frames))

    for name, rotation in strike.items():
        c[name].rotation_euler = rotation
    for f in range(END*4+1):
        scene.frame_set(f)
        at = frames[f]
        tick = drawing_phase(at)
        solve(drawing_time(tick+12), tick, at)
        if not f:
            rig.initial_keys(c)
            continue
        for name in ('Travel', 'Pelvis', 'Hammer', 'toe.r', 'toe.l', 'PoleLeg.r', 'PoleLeg.l',
                     'PoleArm.r', 'PoleArm.l'):
            rig.key(c[name], 'location')
        for name in ('Pelvis', 'Waist', 'Chest', 'Look', 'Hammer'):
            rig.key(c[name], 'rotation_euler')
        for hand in ('Hand.r', 'Hand.l'):
            rig.key(c[hand], 'slide')
    obj.animation_data.action.name = 'Special attack • Turn and rise'
    for t, label in [(9, "Pull"), (16, "Throw"), (28, "Lead"), (31, "High catch"),
                     (46, "Level"), (63, "Second"), (77, "Third"),
                     (89, 'Fourth'), (EXIT, 'Out'), (105, 'Balance'), (PLANT, 'Plant'),
                     (CONTACT, 'Hit'), (ARREST, 'Catch')]:
        scene.timeline_markers.new(label, frame=t*4)
    scene.frame_set(0)
    rig.geometry(scene)
    target = scene.objects['Target']
    for f in range(END*4+1):
        elapsed = min(1.385, max(0, f/80-CONTACT/20))
        target.location = (3*elapsed, -TARGET-5*elapsed, max(0, 7*elapsed-4.905*elapsed**2))
        target.rotation_quaternion = turn(min(85, 115*elapsed))
        target.keyframe_insert('location', frame=f)
        target.keyframe_insert('rotation_quaternion', frame=f)
    for item in scene.objects:
        if item.name.startswith('Plate') and not item.parent and item.location.z < 0:
            item.color = (.6, .68, .74, 1)
    scene.display.shading.show_shadows = True
    scene.display.shading.shadow_intensity = .38
    scene.render.engine = 'BLENDER_WORKBENCH'
    scene.display.shading.color_type = 'OBJECT'
    scene.display.render_aa = 'FXAA'
    scene.render.resolution_x, scene.render.resolution_y = 448, 336
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 12
    for name, eye, aim, lens in [('Rear', (1.61, 5.45, 2.53), (0, -.25, 1.47), 33),
                                 ('Side', (-6.6, 0, 1.83), (0, -.59, 1.63), 33),
                                 ('Free', (-5.4, 1.65, 1.25), (0, -.83, 1.74), 33)]:
        cam = scene.objects[name]
        cam.parent = scene.objects['root']
        cam.location = eye
        cam.rotation_quaternion = (Vector(aim)-Vector(eye)).to_track_quat('-Z', 'Y')
        cam.data.lens = lens
    top = bpy.data.objects.new('Top', scene.objects['Side'].data.copy())
    scene.collection.objects.link(top)
    top.parent = scene.objects['root']
    top.location = (0, 0, 9)
    top.rotation_euler = (0, 0, 3.14159265)
    # Low right three-quarter view. Pan toward the back as the tool falls.
    cam = scene.objects['Free']
    for camera_time, eye, aim in [
        (0, (-5.4, 1.65, 1.25), (0, -.83, 1.74)),
        (100, (-5.4, 1.65, 1.25), (0, -.83, 1.74)),
        (109, (-5.4, 1.72, 1.18), (0, -.88, 1.68)),
        (121, (-5.07, 2.41, 1.04), (0, -.86, 1.65)),
        (ARREST, (-1.76, 5.27, 1.18), (-.63, -.15, 1.53)),
        (END, (-.85, 5.51, 1.27), (-.6, 0, 1.5)),
    ]:
        cam.location = eye
        cam.rotation_quaternion = (Vector(aim)-Vector(eye)).to_track_quat('-Z', 'Y')
        cam.keyframe_insert('location', frame=camera_time*4)
        cam.keyframe_insert('rotation_quaternion', frame=camera_time*4)
    scene.camera = scene.objects['Rear']
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/'master.blend'))


def render(name, ticks):
    scene = bpy.context.scene
    scene.camera = scene.objects[name]
    if name == 'Free':
        scene.render.resolution_x, scene.render.resolution_y = 360, 400
        scene.camera.data.sensor_fit = 'VERTICAL'
    for f in ticks:
        scene.frame_set(f)
        rig.display(rig.pose())
        scene.render.filepath = str(Path(bpy.data.filepath).parent/name/f'{f:04}.png')
        bpy.ops.render.render(write_still=True)


if __name__ == '__main__':
    task, *args = sys.argv[sys.argv.index('--')+1:]
    if task == 'build':
        build(Path(args[0]).resolve())
    elif task == 'game':
        from trial.hammer.special.take import SPEED
        bpy.context.scene.render.fps = round(80*SPEED)
        bpy.ops.wm.save_as_mainfile(filepath=str(Path(args[0]).resolve()))
    elif task in ('bake', 'sample'):
        rig.bake(Path(bpy.data.filepath).parent/'samples', 0, END*4, task == "bake")
        if task == "bake":
            bpy.ops.wm.save_as_mainfile(filepath=str(Path(bpy.data.filepath).with_name('play.blend')))
    else:
        render(task, range(*map(int, args)))
