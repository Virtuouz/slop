"""V2. Run with Python 3 and a headless JDK. Writes only the two review sheets.

Model coordinates throughout: left, down, back, with zero at floor height.
The pass is sampled before guard. Each column after it is a proposed key,
not a sample of a blend. Keep the stopped root fixed in the pass frame.
"""
from math import atan2, cos, degrees, dist, radians, sin
from pathlib import Path
from struct import pack
from tempfile import TemporaryDirectory
import json
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"clips"))
import passing_cut as cut
from study_notes import Notes
from bake import X, Y, Z, apply, arm, body, curve, rot, sleeve

notes = Notes()

ROOT = Path(__file__).resolve().parents[4]
OUT = ROOT/"build/review"
DATA = ROOT/"mods/combat/src/main/resources/data/slop_combat/slop_combat"
TRACK = json.loads((DATA/"path/passing_cut.json").read_text())["tracks"]["main"]
EDGE = json.loads((DATA/"graph/passing_cut.json").read_text())["edges"]["blade"]
SIZE = .9375/16
GOLD, ICE, HOT = "ffbf62", "80e6df", "ff5946"
WHITE, SOFT, BG = "f3f4ec", "b3c3cf", "101b29"

# Left foot brakes where it was reaching. The trailing foot closes before
# the weight comes back. Hips x, height, advance, yaw, chest yaw, lean, bank.
BRAKE = {
    6: ((-.2, 8.2, .3, -20, -23, 15, -5), (-44, 19, 18, 62, -102, 23)),
    8: ((.9, 8.1, 2.5, 12, 18, 17, 3), (-6, 16, 22, 50, -35, 31)),
    10: ((.7, 8.7, 1, 25, 29, 12, 5), (15, 19, 26, 58, 68, 54)),
}
# The blade stays outside the board. A bare hand can instead fold to the ribs.
SET = {
    6: ((.1, 9.4, .9, -10, -14, 8, -2), (-30, 22, 17, 85, -78, 44)),
    8: ((.3, 9.1, 1.5, 9, 15, 10, 2), (-18, 23, 20, 82, -56, 56)),
    10: ((.2, 9.6, .1, 18, 21, 7, 3), (-23, 22, 25, 80, -54, 55)),
}
# Reply age, torso, left sleeve, shield yaw. From the age-eight brace.
PUSH = [
    (0, BRAKE[8][0], (15, 15, -20, 74), -6),
    (.5, (-1, 8.3, -.6, -5, -12, 7, -4), (-8, 17, -15, 119), -32),
    (1, (1, 8.9, 3.5, 20, 34, 20, 4), (18, 10, -12, 32), 0),
    (1.5, (1.5, 9.4, 4.65, 24, 42, 26, 5), (18, 5, -8, 7), 0),
    (2, (.6, 8.3, 2, 13, 17, 11, 2), (14, 17, -12, 85), 0),
    (5, SET[8][0], (12, 17, -20, 75), -6),
]


def pose(age, phase, shield):
    if phase == "pass":
        p = cut.pose(age)
        if shield and age != 6:
            p["arm_l"], p["elbow_l"] = sleeve(-34, 31, -20, 54)
        if shield and age == 6:
            p["arm_l"], p["elbow_l"] = sleeve(-86, 40, -20, 65)
        return p, -32 if age != 6 else -25
    torso, sword = (BRAKE if phase == "catch" or phase == 0 else SET)[age]
    support, yaw = ((15, 15, -20, 74), -6) if phase == "catch" else ((12, 17, -20, 75), -6)
    if isinstance(phase, int):
        _, torso, support, yaw = PUSH[phase]
    if shield:
        if age == 6:
            support, yaw = (7, 7, -22, 42), -12
            sword = (-13, 24, 18, 70, -20, 75)
            if phase == "set":
                support, yaw = (9, 11, -20, 52), -14
                sword = (-12, 24, 18, 78, -10, 79)
        elif phase == "catch" or phase == 0:
            sword = (15, 24, 23, 68, 55, 64)
        else:
            sword = (34, 30, 24, 77, 80, 52)
    else:
        support = (-42, 53, -28, 86)
    x, height, ahead, hips, chest, lean, bank = torso
    feet = [(-3.8, 0, 4.6), (3.1, 0, -{6: 5.8, 8: 7, 10: 2.6}[age])]
    main = arm(0, [(0, *sword, 0), (1, *sword, 0)])
    return body((x, height, -ahead), Y(hips), rot(Y(chest), X(lean), Z(bank)),
                Y(0), main, (*sleeve(*support), Y(0)), feet), yaw


def add(a, b):
    return tuple(x+y for x, y in zip(a, b))


def bend(origin, q, angle=0, joint=4, twist=0):
    """Rig.fist and Stance.neck use the same four-pixel arc as the mesh."""
    def point(x, y, z):
        s = max(0, min(4, y-joint+2))
        x, y, z = apply(Y(twist*s/4), (x, y, z))
        if angle and s:
            a, r, tail = angle*s/4, 4/angle, max(0, y-joint-2)
            y = joint-2+(r-z)*sin(a)+tail*cos(a)
            z = r+(z-r)*cos(a)+tail*sin(a)
        return add(origin, apply(q, (x, y, z)))
    return point


def fold(q):
    return 2*atan2(q[0], q[3])


def rig(p):
    pelvis, (x, h, z) = p["hips"]
    hip = (16*x, -16*h, -16*z)
    chest = p["chest"]
    lower = rot((*[-v for v in chest[:3]], chest[3]), pelvis)
    _, y, z = apply(lower, (0, 1, 0))
    a = atan2(z, y)
    x, _, z = apply(rot(X(-degrees(a)), lower), (1, 0, 0))
    waist = bend((0, 0, 0), chest, a, 8, degrees(atan2(-z, x)))
    neck = tuple(v-d for v, d in zip(hip, waist(0, 12, 0)))
    yield lambda *xyz: add(neck, waist(*xyz))
    yield bend(neck, p["head"])
    for side, tag in ((-1, "_r"), (1, "_l")):
        shoulder = add(neck, apply(chest, (5*side, 2, 0)))
        thigh = add(hip, apply(pelvis, (1.9*side, 0, 0)))
        yield bend(shoulder, p["arm"+tag], fold(p["elbow"+tag]))
        yield bend(thigh, p["leg"+tag], fold(p["knee"+tag]), 6)


def check(age, phase, p, right, legs):
    fist = right(-1, 9, 0)
    if phase == "pass":
        _, x, y, z, *q = next(k for k in TRACK if k[0] == age)
        assert dist(fist, (x/SIZE, -y/SIZE, -z/SIZE)) < .02
        x, y, z = apply(q, (0, 0, 1))
        assert dist(apply(p["blade_r"], (0, 0, 1)), (x, -y, -z)) < .002
    for i, foot in enumerate(legs):
        low = max(foot(x, 12, z)[1] for x in (-2, 2) for z in (-2, 2))
        lift = cut.feet(age)[i][1] if phase == "pass" else 0
        notes.check(abs(low+lift) < .02, "sole height", age, phase, low, lift)


def tint(color, factor):
    return "".join(f"{min(255, round(int(color[i:i+2], 16)*factor)):02x}" for i in (0, 2, 4))


def block(point, x, y, z, w, h, d, color, cuts=1):
    """Subdivide along the bend. Light from above, slightly camera left."""
    def ring(v):
        return [point(x+i*w/2, v, z+j*d/2) for i, j in ((-1,-1), (1,-1), (1,1), (-1,1))]
    a = ring(y-h/2)
    quad(color, *a)
    for n in range(cuts):
        b = ring(y-h/2+h*(n+1)/cuts)
        for i in range(4):
            quad(color, a[i-1], a[i], b[i], b[i-1])
        a = b
    quad(color, *a)


def plate(grip, yaw, phase):
    # 1.21.1 ShieldModel has a 12 x 22 x 1 plate and 2 x 6 x 6 handle.
    # shield and shield_blocking thirdperson_lefthand both scale by one.
    # Art direct the pitch around the handle, tucking the upper rim in.
    pitch = 0 if phase == "pass" and yaw == -25 else -20 if phase == 1 else -24 if phase in (2, 3) else -26
    return bend(grip, rot(Y(yaw), X(pitch)))


def face(i):
    p, yaw = pose(8, i, True)
    left = list(rig(p))[4]
    return -plate(left(1, 9, 0), yaw, i)(0, 0, -4)[2]


def tip(age, phase):
    p, _ = pose(age, phase, False)
    right = list(rig(p))[2]
    return bend(right(-1, 9, 0), p["blade_r"])(0, 0, EDGE[-1][2]/SIZE)


def tip_path(age, phase):
    # Proposed arc between actual tip positions. Keep the steel rigid.
    points = [tip(age, k) for k in ("pass", "catch", "set")]
    for i in range(1 if phase == "catch" else 2):
        a, b = points[i:i+2]
        x, y = project(apply(view, a))
        rect(round(x)-3, round(y)-3, 6, 6, GOLD)
        for n in range(1, 81):
            t = n/80
            point = add(tuple(u+(v-u)*t for u, v in zip(a, b)), (0, 3*t*(1-t), -6*t*(1-t)))
            u, v = project(apply(view, point))
            stream.write(pack(">BI4i", 4, int(GOLD, 16), round(x), round(y), round(u), round(v)))
            x, y = u, v


def fighter(age, phase, shield):
    p, yaw = pose(age, phase, shield)
    torso, head, right, back, left, front = rig(p)
    check(age, phase, p, right, (back, front))
    for leg, side in ((back, -1), (front, 1)):
        block(leg, 0, 3, 0, 4, 6, 4, "687996", 6)
        block(leg, 0, 9, 0, 4, 6, 4, "415271", 6)
        block(leg, 0, 10.9, 0, 4.06, .52, 4.06, GOLD if side == 1 else "a5b1c0")
        if phase != "pass":
            x, _, z = max((leg(i, 12, j) for i in (-2, 2) for j in (-2, 2)), key=lambda v: v[1])
            pad = bend((x, 0, z), Y(0))
            block(pad, 0, 0, 0, 3.2, .1, 3.2, GOLD if side == 1 else "61768b")
    block(torso, 0, 6, 0, 8, 12, 4, "598baa", 12)
    block(torso, 0, 10.8, 0, 8.1, 1.3, 4.1, "db9958", 3)
    block(torso, 0, 2.6, 0, 8.1, .65, 4.1, "b3dded")
    block(head, 0, -4, 0, 8, 8, 8, "d3d7cd")
    block(head, 0, -3.6, -4, 7, 1.2, .2, "1f3646")
    block(head, 0, -4, 4, 1, 8, .1, "9aaeb9")
    for side, hand in ((-1, right), (1, left)):
        block(hand, side, 1, 0, 4, 6, 4, "d69b61" if side < 0 else "41bdb6", 6)
        block(hand, side, 5.5, 0, 4, 3, 4, "34566a", 4)
        block(hand, side, 8.5, 0, 4, 3, 4, "e8d6be")
    fist = right(-1, 9, 0)
    blade = bend(fist, p["blade_r"])
    start, mid, end = [v[2]/SIZE for v in EDGE]
    block(blade, 0, 0, 0, .8, .8, 6.5, "98644c")
    block(blade, 0, 0, -3.4, 1.4, 1.4, 1, GOLD)
    block(blade, 0, 0, start-.4, 1, 5, .7, GOLD)
    block(blade, 0, 0, (start+end)/2, .63, 1.4, end-start, "d5ebff")
    block(blade, 0, 0, (start+end)/2, .72, .7, end-start, GOLD)
    for mark in (start, mid, end-.25):
        block(blade, 0, 0, mark, .84, 1.52, .45, GOLD)
    if trace:
        # A sight line through the back, including the hidden part of the edge.
        for n in range(12):
            z = start+(end-start)*n/12
            quad(GOLD, *(blade(x, 0, z+d) for x, d in
                         [(-.25, 0), (.25, 0), (.25, .52), (-.25, .52)]), overlay=True)
            quad(GOLD, *(blade(0, x, z+d) for x, d in
                         [(-.25, 0), (.25, 0), (.25, .52), (-.25, .52)]), overlay=True)
    if shield:
        grip = left(1, 9, 0)
        board = plate(grip, yaw, phase)
        notes.check(max(board(x, 11, -4)[1] for x in (-6, 6)) < 0, "shield below floor", age, phase, grip)
        live = phase in (2, 3)
        rim = HOT if live else ICE
        block(board, 0, 0, 0, 2, 6, 6, "ca8854")
        block(board, 0, 0, -3.5, 12, 22, 1, rim)
        block(board, 0, 0, -3.5, 10.6, 20.6, 1.1, "ba392d" if live else "287880")
        block(board, 0, 0, -4.2, 1, 20.5, .25, rim)
        block(board, 0, 0, -4.4, 3, 3, .45, rim)
        axes = [tuple(a-b for a, b in zip(board(*v), grip))
                for v in ((1,0,0), (0,1,0), (0,0,1))]
        # Head corners must be behind the plate or outside its inner rim.
        for x in (-4, 4):
            for y in (-8, 0):
                for z in (-4, 4):
                    delta = tuple(a-b for a, b in zip(head(x, y, z), grip))
                    notes.check((sum(a*b for a, b in zip(axes[2], delta)) > -3 or
                            sum(a*b for a, b in zip(axes[0], delta)) < -6), "head overlaps shield", age, phase)
        for step in range(-14, 62):
            delta = tuple(a-b for a, b in zip(blade(0, 0, step/4), grip))
            x, y, z = (sum(a*b for a,b in zip(axis, delta)) for axis in axes)
            notes.check(abs(x)>6.8 or abs(y)>11.8 or abs(z+3.5)>1.3, "blade overlaps shield", age, phase, step)


def scene():
    floor = bend((0, 0, 0), Y(0))
    for n in range(-16, 17, 4):
        block(floor, n, .17, -2, .065, .04, 36, "455b71")
        block(floor, 0, .17, n-2, 32, .04, .065, "455b71")
    # Thin target reticle at the incoming chest, open so the front stays legible.
    post = bend((0, 0, -20), Y(0))
    block(post, 0, 0, 0, 6, .1, 2, "9a678e")
    block(post, 0, -6.5, 0, .14, 13, .14, "966b91")
    for sign in (-1, 1):
        block(post, 0, -16+sign*3, 0, 6, .16, .16, "e794c8")
        block(post, sign*3, -16, 0, .16, 6, .16, "e794c8")
    block(post, 0, -16, 0, .68, .68, .68, "ffc2e2")


# The JDK supplies fonts, antialiasing and PNG output without extra Python
# packages. Depth-test triangles so the shield can hide just part of a limb.
RENDER = """
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

class Sheet {
    static int w, h;
    static BufferedImage image;
    static float[] depth;

    static void triangle(int rgb, float[] a, float[] b, float[] c) {
        float u=b[0]-a[0], v=b[1]-a[1], s=c[0]-a[0], t=c[1]-a[1], det=u*t-v*s;
        if (Math.abs(det)<.001) return;
        int x0=Math.max(0,(int)Math.min(a[0],Math.min(b[0],c[0])));
        int y0=Math.max(0,(int)Math.min(a[1],Math.min(b[1],c[1])));
        int x1=Math.min(w-1,(int)Math.max(a[0],Math.max(b[0],c[0])));
        int y1=Math.min(h-1,(int)Math.max(a[1],Math.max(b[1],c[1])));
        for(int y=y0;y<=y1;y++) for(int x=x0;x<=x1;x++){
            float i=((x-a[0])*t-(y-a[1])*s)/det, j=((y-a[1])*u-(x-a[0])*v)/det;
            if(i<-.0001 || j<-.0001 || i+j>1.0001) continue;
            float z=a[2]+i*(b[2]-a[2])+j*(c[2]-a[2]);
            if(z>depth[y*w+x]){
                depth[y*w+x]=z;
                image.setRGB(x,y,rgb);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        var input=new DataInputStream(new BufferedInputStream(System.in));
        w=input.readInt()*2;
        h=input.readInt()*2;
        image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        depth=new float[w*h];
        var g=image.createGraphics();
        g.scale(2,2);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        for(int op;(op=input.read())!=-1;){
            int color=input.readInt();
            if(op==0){
                float[][] p=new float[4][3];
                for(float[] v:p) for(int i=0;i<3;i++) v[i]=2*input.readFloat();
                triangle(color,p[0],p[1],p[2]);
                triangle(color,p[2],p[3],p[0]);
            }else{
                g.setColor(new Color(color));
                int x=input.readInt(), y=input.readInt(), size=input.readInt();
                if(op==4) g.drawLine(x,y,size,input.readInt());
                else if(op==1) g.fillRect(x,y,size,input.readInt());
                else {
                    g.setFont(new Font("SansSerif",op-2,size));
                    g.drawString(input.readUTF(),x,y);
                }
            }
        }
        var png=new BufferedImage(w/2,h/2,BufferedImage.TYPE_INT_RGB);
        png.createGraphics().drawImage(image.getScaledInstance(w/2,h/2,Image.SCALE_AREA_AVERAGING),0,0,null);
        ImageIO.write(png,"png",new File(args[0]));
    }
}
"""


def rect(x, y, w, h, color):
    stream.write(pack(">BI4i", 1, int(color, 16), x, y, w, h))


def label(x, y, size, text, color=WHITE, bold=False):
    data = text.encode()
    stream.write(pack(">BI3iH", 2+bold, int(color, 16), x, y, size, len(data))+data)


def project(point):
    x, y, z = point
    if perspective:
        scale = 6.7*55/(55+z)
        return cx+scale*x, cy-111+scale*(y+14)
    return cx+(-zoom if profile else zoom)*x, cy+zoom*y


def quad(color, *corners, overlay=False):
    points = [apply(view, v) for v in corners]
    a, b, _, d = points
    u, v = ([p-q for p, q in zip(pt, a)] for pt in (b, d))
    x, y, z = (u[i-2]*v[i-1]-u[i-1]*v[i-2] for i in range(3))
    brightness = abs(.32*x+.63*y+.7*z)/max(.00001, dist((x,y,z), (0,0,0)))
    shade = tint(color, .53+.64*brightness)
    coords = [n for x, y, z in points for n in (*project((x,y,z)), 60-z+(40 if overlay else 0))]
    stream.write(pack(">BI12f", 0, int(shade, 16), *coords))


def heading(angle):
    return f"{abs(round(angle))}°" + (" R" if angle > 0 else " L" if angle < 0 else "")


def panel(x, y, age, phase, shield, title, note, load):
    global cx, cy
    color = HOT if phase in (2, 3) else ICE if shield else GOLD
    rect(x, y, 368, 431, "182737" if not shield else "152c37")
    label(x+14, y+26, 18, title, color, True)
    cx, cy = x+184, y+311
    if perspective:
        cy -= 16
    if phase == "pass" and shield and trace:
        cx += 16
    if isinstance(phase, int) and trace:
        cx += 24
    scene()
    fighter(age, phase, shield)
    if not shield and phase != "pass":
        tip_path(age, phase)
    if phase == "pass":
        hips, chest = curve(age, cut.BODY)[3], curve(age+.5, cut.BODY)[4]
    else:
        torso = PUSH[phase][1] if isinstance(phase, int) else (BRAKE if phase == "catch" else SET)[age][0]
        hips, chest = torso[3:5]
    label(x+14, y+383, 16, load+"  /  "+note, WHITE, True)
    label(x+14, y+411, 16, f"Hips {heading(hips)}    Chest {heading(chest)}", SOFT)


def sheet(rear):
    global profile, view, trace, perspective, zoom, cx, cy
    profile = False
    perspective, zoom = False, 8
    trace = rear
    view = rot(X(14), Y(145 if rear else -15))
    stream.write(pack(">ii", 2312, 2370))
    rect(0, 0, 2312, 2370, BG)
    label(28, 48, 34, "PASSING CUT    /    Catch the guard", WHITE, True)
    label(1890, 46, 24, "V2     /     "+("REAR" if rear else "FRONT")+"     /     DRAFT", SOFT, True)
    label(30, 83, 18, "Read across each trio.  P = pass age just before input.  G = ticks since guard.  Turns are the fighter’s own, relative to the stopped pass.", SOFT)
    label(30, 117, 17, "GOLD    sword edge  0.20 – 0.90 blocks", GOLD, True)
    label(495, 117, 17, "MINT    shield rim", ICE, True)
    label(765, 117, 17, "RED    live face only", HOT, True)
    label(1060, 117, 17, "PINK    frontal target", "e794c8", True)
    label(1410, 117, 17, "Guard kills the cut immediately. " +
          ("Dashes show the edge through the body." if rear else "Neither catch deals damage."), WHITE)
    for side in (0, 1):
        x = 26+1140*side
        label(x, 161, 22, "02     SWORD + SHIELD" if side else "01     SWORD ALONE", ICE if side else GOLD, True)
        for i, age in enumerate((6, 8, 10)):
            y = 177+443*i
            panel(x, y, age, "pass", side, f"P{age}   /   "+["Wind up", "Cross", "Follow through"][i],
                  ["edge far left", "point out right", "edge trails right"][i], "Airborne")
            panel(x+376, y, age, "catch", side, f"P{age}   /   G+0    Brake",
                  ["tip up by rim", "blade high right", "blade high right"][i] if side else
                  ["bar from left", "lift across", "check high right"][i], "Left plant")
            panel(x+752, y, age, "set", side, f"P{age}   /   G+2    Settle",
                  ["tip vertical", "edge out right", "edge out right"][i] if side else
                  ["edge left high", "edge across", "point folds in"][i], "Both feet")
    label(28, 1543, 23, "03     PERFECT BLOCK    /    P8", ICE, True)
    label(495, 1543, 18, "Reply ticks from the protected hit.   One outward shove.   Face live [1, 2).   No cover on release.   Hold resumes without rearming.", SOFT)
    label(408, 161, 17, "Thin gold line follows the tip from the cut.", SOFT)
    perspective = not rear
    view = rot(X(6), Y(126 if rear else 0))
    zoom = 6.5
    for i, (tick, *_) in enumerate(PUSH):
        panel(26+376*i+12*(i//3), 1560, 8, i, True,
              f"+{tick}    /    "+["Catch", "Compress", "Drive", "Reach", "Withdraw", "Hold"][i],
              ["edge high right", "edge clears rim", "blade back", "blade back", "tip out right", "edge out right"][i],
              ["Left plant", "Right loads", "Right drives", "Left takes load", "Left brakes", "Both feet"][i])


    profile = True
    perspective, trace, zoom = False, False, 6.6
    view = Y(90)
    reach = [face(i) for i in range(5)]
    label(28, 2030, 22, "04     SIDE    /    Shield face travel", ICE, True)
    label(495, 2030, 18, "Floor marks measure forward travel from the loaded face at +0.5.   "
          f"Full stroke   {(reach[3]-reach[1])*SIZE:.2f} blocks    /    "
          f"From catch   {(reach[3]-reach[0])*SIZE:.2f} blocks", SOFT)
    for i, d in enumerate(reach):
        x = 26+i*454
        rect(x, 2047, 444, 300, "152c37")
        cx, cy = x+167, 2284
        color = HOT if i in (2,3) else ICE
        label(x+14, 2076, 18, f"+{PUSH[i][0]}", color, True)
        scene()
        fighter(8, i, True)
        start, end = [round(cx+v*zoom) for v in (reach[1], d)]
        rect(x+28, cy, 388, 2, "61768b")
        rect(start, cy+10, end-start, 3, color)
        rect(start, cy+5, 2, 14, WHITE)
        rect(end, cy-1, 3, 20, color)
        label(start-15, cy+46, 17, f"{(d-reach[1])*SIZE:.2f} blocks", color, True)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=OUT) as tmp:
        source = Path(tmp)/"Sheet.java"
        source.write_text(RENDER)
        for rear in (False, True):
            dest = OUT/("guard_rear.png" if rear else "guard_front.png")
            with subprocess.Popen(["java", "-Djava.awt.headless=true", str(source), str(dest)],
                                  stdin=subprocess.PIPE) as process:
                stream = process.stdin
                sheet(rear)
            notes.save(dest)
            if process.returncode:
                raise SystemExit(process.returncode)
