"""Opponent's view of two short edges. Run with Python 3 and a JDK from the repo."""
from math import atan2, cos, hypot, radians, sin
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, apply, arm, leg, rot

OUT = Path(__file__).resolve().parents[4] / "build/review"
TIP = 11.2  # Frame.BLADE * 16, provisional until measured with ItemGrip
R, L = "58d7ee", "ff995a"
INK, WHITE, GOLD = "101926", "edf4f6", "ffda83"

# Tick, title, support, action, pelvis x, roll, yaw, hip/chest/head pitch,
# feet relative to pelvis (x, lift, z) or folded thigh and knee angles in the roll.
# Right and left arm keys use bake.arm's heading, dip, plane, fold and blade angles.
ROLL = [
    (0, "Load", "Right sole", "Hips sink, chest coils. Points apart.",
     -18, 0, 20, 0, 24, 6, (-4,0,2), (6,0,-3),
     (55,50,15,80,75,10), (-40,25,-10,65,-68,20)),
    (2, "Spring", "Right toe", "Hips drive. Left shoulder and tip dip.",
     -14, 34, 0, 0, 42, 25, (-8,0,2), (3,5,-2),
     (40,42,20,95,72,10), (-35,20,-20,70,-73,0)),
    (3, "Lead cut", "Left shoulder", "Hips follow the chest. Left edge to shin.",
     -9, 88, 0, 12, 40, 20, (-60,98), (-95,132),
     (30,30,10,100,70,20), (4,4,0,45,-5,36)),
    (4, "Tuck", "Shoulders", "Hips over chest. Both edges wide.",
     -1, 180, 0, 0, 97, 154, (-69,122), (-78,130),
     (48,20,15,95,75,10), (-50,18,-15,92,-75,15)),
    (5, "Unwind", "Right shoulder", "Hips rise. Chest rolls, right tip wide.",
     7, 272, 0, 18, 40, 20, (-98,132), (-60,105),
     (-7,36,0,85,-10,60), (-48,32,-25,80,-75,18)),
    (6, "Trailing cut", "Left foot", "Hips brake. Chest turns the right edge in.",
     12, 346, 20, 0, 38, 9, (-5,3,-3), (4,0,2),
     (15,5,10,40,21,12), (-55,50,-25,90,-72,5)),
]
EXITS = [
    (8, "Empty exit", "Both soles", "Hips settle. Chest lifts, points stay out.",
     14, 0, 26, 0, 16, 3, (-5,0,-3), (2,0,2),
     (30,40,10,80,68,14), (-52,56,-10,70,-75,5)),
    (8, "Pursuit", "Right toe", "Hips drive on. Chest follows left tip.",
     18, 13, -30, 0, 45, 20, (-9,0,2), (5,3,-2),
     (50,44,15,75,75,5), (-50,12,-10,60,-72,22)),
    (8, "Reversal", "Left sole", "Hips turn back. Chest follows right tip.",
     12, -8, 42, 0, 35, 10, (-5,2,-2), (4,0,2),
     (45,15,10,65,60,20), (-52,50,-25,80,-75,0)),
    (8, "Perfect  /  drive", "Left toe", "Hips sink. Chest winds, points flare.",
     11, -12, 27, 0, 48, 23, (-5,3,-3), (5,0,2),
     (60,35,15,90,85,15), (-45,55,-10,80,-74,0)),
    (10, "Dash cut", "Airborne", "Chest over hips. Right edge rises.",
     7, -22, 10, 0, 37, 15, (-4,0,-3), (8,3,2),
     (-5,0,0,38,12,30), (-60,46,-20,70,-85,4)),
    (12, "Catch", "Right sole", "Hips brake. Chest checks, blades open.",
     -6, 0, -15, 0, 24, 3, (-3,0,-3), (5,1,3),
     (52,38,20,70,80,10), (-36,25,-10,85,-65,18)),
]


def add(a, b):
    return tuple(x+y for x, y in zip(a, b))


def point(base, q, xyz):
    return add(base, apply(q, xyz))


def bend(base, q, joint, angle):
    # Bend.move, in model pixels with y down. Follow the four-pixel arc to the fist.
    def place(x, y, z):
        s = max(0, y-joint+2)
        if angle and s:
            a = angle*min(1, s/4)
            over = max(0, s-4)
            y, z = (joint-2+(4/angle-z)*sin(a)+over*cos(a),
                    4/angle*(1-cos(a))+z*cos(a)+over*sin(a))
        return point(base, q, (x,y,z))
    return place


def pose(key):
    t, _, support, _, x, roll, yaw, pitch, lean, nod, rf, lf, right, left = key
    base = rot(Z(roll), Y(yaw))
    chest = rot(base, X(lean))
    hip = (x, 0, 0)
    down = bend(hip, chest, 8, radians(pitch-lean))(0,12,0)
    neck = tuple(2*a-b for a,b in zip(hip, down))
    parts, blades = [], {}

    def box(name, place, width, start, end, depth, tint, offset=0):
        vertices = [place(offset+i*width/2, y, k*depth/2)
                    for y in (start,end) for i,k in ((-1,-1),(1,-1),(1,1),(-1,1))]
        parts.append((name, vertices, tint))

    trunk = bend(neck, chest, 8, radians(pitch-lean))
    box("chest", trunk, 8,0,6,4,"91a7bb")
    box("waist", trunk, 8,6,10,4,"647f98")
    box("belt", trunk, 8,10,12,4,"d6b674")
    head = bend(neck, rot(base,X(nod)), 0, 0)
    box("head", head, 8,-8,-4.6,8,"cedae2")
    box("visor", head, 8,-4.6,-3,8,"30465c")
    box("head", head, 8,-3,0,8,"cedae2")
    for side, foot, hand, color in ((-1,rf,right,R),(1,lf,left,L)):
        root = point(hip, rot(base,X(pitch)), (1.9*side,0,0))
        if len(foot) == 3:
            dx, lift, dz = foot
            height = {0:10.5, 6:9, 12:9}.get(t, 8.5 if support == "Left toe" else 10)
            thigh, knee = leg((0,height-root[1],0), yaw, (dx,lift,dz), side)
        else:
            thigh, knee = rot(base,Y(-side*15),X(foot[0])), X(foot[1])
        lower = bend(root, thigh, 6, 2*atan2(knee[0],knee[3]))
        for a,b,c in ((0,4,"59718c"),(4,8,"445b75"),(8,11,"384e65"),(11,12,color)):
            box("foot"+str(side),lower,4,a,b,4,c)
        shoulder = point(neck,chest,(5*side,2,0))
        upper, elbow, weapon = arm(t,[(t,*hand,0)])
        sleeve = bend(shoulder,rot(Z(roll),upper),4,2*atan2(elbow[0],elbow[3]))
        for a,b,c in ((-2,2,"869eb6"),(2,6,"607891"),(6,7,color),(7,10,"abbecd")):
            box("arm"+str(side),sleeve,4,a,b,4,c,side)
        fist = sleeve(side,9,0)
        blades[color] = [point(fist,rot(Z(roll),weapon),(0,0,s)) for s in (-2,0,2.2,TIP)]
    floor = max(v[1] for _,vs,_ in parts for v in vs)
    assert all(v[2] > -17 for _,vs,_ in parts for v in vs)
    assert all(v[1] < floor for n,vs,_ in parts if n == "head" for v in vs)
    if t == 10:
        floor += 2
    contacts = {name for name,vs,_ in parts if max(v[1] for v in vs) >= floor-.05}
    if t in (3,4,5):
        assert contacts == {3:{"arm1"}, 4:{"arm1","arm-1"}, 5:{"arm-1"}}[t]
    elif t == 10:
        assert not contacts
    else:
        assert ("foot-1" if support.startswith("Right") else "foot1") in contacts
    return parts, blades, floor


# Java2D keeps the sheets reproducible with just the repo's JDK and Python.
RASTER = """
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

class Sheet {
    public static void main(String[] args) throws Exception {
        var im = new BufferedImage(1560, 1120, BufferedImage.TYPE_INT_RGB);
        var g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        var input = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line=input.readLine())!=null;) {
            var fields = line.split(" ", 5);
            g.setColor(new Color((int)Long.parseLong(fields[0],16), true));
            int size = Integer.parseInt(fields[1]);
            if (fields[2].equals("p")) {
                var polygon = new Polygon();
                for (String pair : line.split(" ",4)[3].split(" ")) {
                    var xy = pair.split(",");
                    polygon.addPoint(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
                }
                if (size==0) g.fillPolygon(polygon);
                else {
                    g.setStroke(new BasicStroke(size,1,1));
                    g.drawPolyline(polygon.xpoints, polygon.ypoints, polygon.npoints);
                }
            } else {
                g.setFont(new Font("DejaVu Sans", size>17 ? 1 : 0, size));
                g.drawString(fields[4], Integer.parseInt(fields[2]), Integer.parseInt(fields[3]));
            }
        }
        ImageIO.write(im, "png", new File(args[0]));
    }
}
"""


def shade(color, level):
    return ''.join(f'{min(255,round(int(color[i:i+2],16)*level)):02x}' for i in (0,2,4))


class Sheet:
    def __init__(self, title, note):
        self.commands = []
        self.rect(INK, 0,0,1560,1120)
        self.text(WHITE,34,30,49,title)
        self.text("b5c6d7",17,32,82,note)
        self.text(L,19,1000,46,"LEFT   /   lead")
        self.text(R,19,1190,46,"RIGHT   /   trail")
        self.text(GOLD,19,1390,46,"◇  LIVE")
        self.text("b5c6d7",16,1000,80,"Opponent side    •    gold outline = target    •    bar = support")

    def text(self, color, size, x, y, text):
        self.commands.append(f"ff{color} {size} {x} {y} {text}")

    def path(self, color, width, *points):
        coords = ' '.join(f'{round(x)},{round(y)}' for x,y in points)
        self.commands.append(f"{color if len(color)==8 else 'ff'+color} {width} p {coords}")

    def rect(self, color, x, y, w, h):
        self.path(color,0,(x,y),(x+w,y),(x+w,y+h),(x,y+h))

    def panel(self, i, key):
        t, title, support, note, x = key[:5]
        ox, oy = 15+515*(i%3), 103+477*(i//3)
        parts, blades, floor = pose(key)
        live = {3:L,6:R,10:R}.get(t)
        self.rect("1b293b",ox,oy,500,464)
        self.text(live or GOLD,23,ox+18,oy+35,f"T{t:02}    {title}")
        self.text(WHITE,18,ox+18,oy+411,support)
        self.text("c6d4e0",17,ox+18,oy+442,note)

        def project(p):
            a,b,c = p
            return ox+250+10*(a-.84*x), oy+347+10*((b-floor)*.985-c*.17)

        def ground(a,c=0):
            return project((a,floor,c))

        for depth in range(-16,25,8):
            self.path("35475c",1,ground(.84*x-24,depth),ground(.84*x+24,depth))
        self.path("68829a",2,ground(.84*x-24),ground(.84*x+24))
        # Registration outline of the defender's near face. Same world position throughout.
        def target(a,h):
            return project((a,floor-h,-17))

        outline = [target(a,h) for a,h in ((-5,0),(-5,22),(-3,24),(-3,30),
                   (3,30),(3,24),(5,22),(5,0),(1,0),(0,10),(-1,0),(-5,0))]
        self.path("1bffda83",0,*outline)
        self.path("95ffda83",2,*outline)
        for h in (4,12,20):
            self.path("87ffda83",1,target(-5,h),target(5,h))

        self.figure(parts, project)
        if t == 4:
            # In front the chin masks the waist. Show the same tuck in profile.
            self.text("aec2d4",15,ox+20,oy+66,"SIDE   /   chin clear")
            self.path("68829a",2,(ox+15,oy+199),(ox+219,oy+199))
            self.figure(parts, lambda p: (ox+165+p[2]*8, oy+199+(p[1]-floor)*8), True)
        for name,vs,_ in parts:
            p = max(vs,key=lambda v:v[1])
            if p[1] > floor-.05:
                a,b = project(p)
                self.path(GOLD,4,(a-15,b+3),(a+15,b+3))
        for color, points in blades.items():
            pommel, fist, guard, tip = map(project,points)
            a,b = tip
            dx,dy = a-pommel[0], b-pommel[1]
            length = hypot(dx,dy)

            def across(distance):
                return guard[0]-dy*distance/length, guard[1]+dx*distance/length

            self.path(INK,10,pommel,guard)
            self.path("e4e9f0",4,pommel,guard)
            self.path(INK,5,across(-9),across(9))
            # Show the closed grip over the handle even in a foreshortened arm.
            u,v = fist
            self.path(INK,19,(u-dy*4/length,v+dx*4/length),(u+dy*4/length,v-dx*4/length))
            self.path("bacbda",15,(u-dy*4/length,v+dx*4/length),(u+dy*4/length,v-dx*4/length))
            self.path(color,0,across(-7),tip,across(7))
            self.path(WHITE,2,across(6),tip)
            self.path(color,3,across(-9),across(9))
            assert min(floor-v[1] for v in points) > 0
            # Only the colored segment can cross the defender's plane.
            start,end = points[-2:]
            assert start[2] > -17
            assert (end[2] < -17) == (live == color)
            if live == color:
                u = (-17-start[2])/(end[2]-start[2])
                hit = tuple(g+u*(h-g) for g,h in zip(start,end))
                height = floor-hit[1]
                assert abs(hit[0]) < 5 and 0 < height < 22
                a,b = project(hit)
                self.path(GOLD,3,(a-13,b),(a,b-13),(a+13,b),(a,b+13),(a-13,b))
                self.text(GOLD,16,ox+347,oy+34,f"Hit  {height:.1f} px up")
        self.text("8ca5bd",15,ox+345,oy+410,f"Hips  {floor:.1f} px high")

    def figure(self, parts, project, side=False):
        faces = []
        for name, vs, color in parts:
            for ids in ((0,1,2,3),(4,5,6,7),(0,4,5,1),(1,5,6,2),(2,6,7,3),(3,7,4,0)):
                pts = [project(vs[j]) for j in ids]
                (a,b),(c,d),(e,f) = pts[:3]
                if (c-a)*(f-b)-(d-b)*(e-a) >= 0:
                    continue
                depth = sum(-vs[j][0] if side else vs[j][2]+.17*vs[j][1] for j in ids)/4
                light = .82+.25*(a-c)/max(1,((a-c)**2+(b-d)**2)**.5)
                faces.append((depth,shade(color,light),pts))
        for _,color,pts in sorted(faces,reverse=True):
            self.path(color,0,*pts)
            self.path("172234",1,*pts,pts[0])

    def save(self, name, keys):
        for i,key in enumerate(keys):
            self.panel(i,key)
        self.text("aec2d4",16,32,1094,
                  f"V4     /     DUAL DAGGERS         •         Diamond at edge contact         •         Grip to tip {TIP:g} model px (study estimate)         •         Pose draft only")
        OUT.mkdir(exist_ok=True, parents=True)
        with TemporaryDirectory(dir=OUT) as tmp:
            java = Path(tmp)/"Sheet.java"
            java.write_text(RASTER)
            subprocess.run(["java","-Djava.awt.headless=true",str(java),str(OUT/name)],
                           input='\n'.join(self.commands),text=True,check=True)


if __name__ == "__main__":
    Sheet("01    /    Low pass", "Travel →    Push off the right foot. Cut low at T3, then at the waist at T6.").save(
        "tuck-roll.png",ROLL)
    Sheet("02    /    Out of the roll", "Top row    Three exits at T8.        Bottom row    Perfect dodge at T1–2 earns one directed dash.").save(
        "tuck-exits.png",EXITS)
