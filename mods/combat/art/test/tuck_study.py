"""Opponent's view of two short edges. Run with Python 3 and a JDK from the repo."""
from math import atan2, cos, hypot, radians, sin
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from study_notes import Notes
from bake import X, Y, Z, apply, arm, leg, rot

notes = Notes()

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
     -16, 34, 0, 0, 42, 25, (-6,0,2), (3,5,-2),
     (40,42,20,95,72,10), (-35,20,-20,70,-73,0)),
    (3, "Lead cut", "Left shoulder", "Hips tip over. Left hand reaches for the shin.",
     -15, 83, 0, 0, 23, 12, (-8,24), (-111,137),
     (29,42,10,93,68,20), (9,-32,0,25,-11,25)),
    (4, "Tuck", "Upper back", "Knees to chest. Both edges fold up by the ribs.",
     -1, 180, 0, 4, 104, 165, (-69,116), (-26,106),
     (18,72,20,123,15,-70), (-18,72,-20,123,-15,-70)),
    (5, "Knee under", "Right knee + left foot", "Hips turn under. Chest low, right edge cocked.",
     11, 338, 20, 0, 59, 33, (-5,94), (1,0,-6),
     (61,44,10,108,85,27), (-129,14,-20,42,-119,24)),
    (5.5, "Release", "Left sole", "Hips rise. Right shoulder drives the point out.",
     11, 340, 25, 0, 48, 18, (-4,1,3), (3,0,-4),
     (36,30,12,76,65,12), (-55,41,-20,85,-77,13)),
    (6, "Trailing cut", "Left foot", "Hips brake. Chest turns the right edge in.",
     12, 346, 20, 0, 38, 9, (-5,3,-3), (4,0,2),
     (15,5,10,40,21,12), (-55,50,-25,90,-72,5)),
    (7, "Face the flank", "Left sole", "Hips pivot. Chest turns back behind the guard.",
     15, 0, 48, 0, 24, 9, (-4,1,-3), (1,0,2),
     (45,20,12,74,47,22), (-50,34,-15,82,-65,22)),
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
     17, -12, 27, 0, 48, 23, (-5,3,-3), (5,0,2),
     (60,35,15,90,85,15), (-45,55,-10,80,-74,0)),
    (10, "Dash cut", "Airborne", "Hips drive. Chest and right arm spear forward.",
     9, -22, 18, 0, 52, 7, (-8,0,-4), (11,1,4),
     (5,0,0,26,25,0), (-128,18,-20,28,-129,20)),
    (12, "Catch", "Right sole", "Hips brake. Chest checks, blades open.",
     -10, 0, -15, 0, 24, 3, (-3,0,-3), (5,1,3),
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
    hip = (x, 0, 6 if t == 4 else 0)
    down = bend(hip, chest, 8, radians(pitch-lean))(0,12,0)
    neck = tuple(2*a-b for a,b in zip(hip, down))
    parts, blades = [], {}

    def box(name, place, width, start, end, depth, tint, offset=0):
        vertices = [place(offset+i*width/2, y, k*depth/2)
                    for y in (start,end) for i,k in ((-1,-1),(1,-1),(1,1),(-1,1))]
        parts.append((name, vertices, tint))

    trunk = bend(neck, chest, 8, radians(pitch-lean))
    box("chest", trunk, 8,0,6,4,"6f8dac")
    box("waist", trunk, 8,6,10,4,"647f98")
    box("belt", trunk, 8,10,12,4,"d6b674")
    head = bend(neck, rot(base,X(nod)), 0, 0)
    box("head", head, 8,-8,-4.6,8,"fff1ca")
    box("visor", head, 8,-4.6,-3,8,"30465c")
    box("head", head, 8,-3,0,8,"fff1ca")
    bones = [("spine", GOLD, [hip, trunk(0,8,0), neck])]
    for side, foot, hand, color in ((-1,rf,right,R),(1,lf,left,L)):
        root = point(hip, rot(base,X(pitch)), (1.9*side,0,0))
        if len(foot) == 3:
            dx, lift, dz = foot
            height = {0:10.5, 5:8.91, 5.5:8.95, 6:9, 10:6, 12:9}.get(t, 8.5 if support == "Left toe" else 10)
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
        bones.append(("leg",color,[root,lower(0,6,0),lower(0,11,0)]))
        bones.append(("arm",color,[shoulder,sleeve(side,4,0),fist]))
        blades[color] = [point(fist,rot(Z(roll),weapon),(0,0,s)) for s in (-2,0,2.2,TIP)]
    floor = max(v[1] for _,vs,_ in parts for v in vs)
    if t == 10:
        floor += 1
    notes.check(all(v[2] > -17 for _,vs,_ in parts for v in vs), "body crosses target plane", t)
    notes.check(all(v[1] < floor for n,vs,_ in parts if n == "head" for v in vs), "head on floor", t)
    supports = {name for name,vs,_ in parts if max(v[1] for v in vs) > floor-.1}
    if t == 10:
        notes.check(not supports, "unexpected support", t, supports)
    elif t == 3:
        notes.check("arm1" in supports, "arm support", t, supports)
    elif t == 4:
        notes.check("chest" in supports, "chest support", t, supports)
    else:
        notes.check(("foot-1" if support.startswith("Right") else "foot1") in supports, "foot support", t, supports)
    return parts, blades, floor, bones


# Java2D keeps the sheets reproducible with just the repo's JDK and Python.
RASTER = """
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

class Sheet {
    public static void main(String[] args) throws Exception {
        var im = new BufferedImage(Integer.parseInt(args[1]), 1340, BufferedImage.TYPE_INT_RGB);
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
        self.rect(INK, 0,0,2200,1340)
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
        ox, oy = 15+530*(i%self.cols), 103+580*(i//self.cols)
        parts, blades, floor, bones = pose(key)
        live = {3:L,6:R,10:R}.get(t)
        self.rect("1b293b",ox,oy,515,568)
        self.text(live or GOLD,23,ox+18,oy+35,f"T{t:02}    {title}")
        self.text(WHITE,18,ox+18,oy+517,support)
        self.text("c6d4e0",17,ox+18,oy+549,note)

        # Look along the passing lane from the defender's quarter.
        angle = radians({3:-56, 4:-55, 5:64, 5.5:55, 6:40, 7:31, 10:61, 12:-40}.get(t, -42 if x<0 else 38))
        ca,sa = cos(angle),sin(angle)

        def horizontal(p):
            return (p[0]-x)*ca+p[2]*sa

        def depth(p):
            return -(p[0]-x)*sa+p[2]*ca

        def target(a,h):
            return project((a,floor-h,-17))

        span = [horizontal(v) for _,vs,_ in parts for v in vs]
        target_edge = horizontal((5 if x>0 else -5,0,-17))
        notes.check(min(span)>target_edge if x>0 else max(span)<target_edge, "target silhouette overlap", t)
        span.extend(horizontal(v) for vs in blades.values() for v in vs)
        span.extend(horizontal((a,0,-17)) for a in (-5,5))
        mid = (min(span)+max(span))/2
        scale = min(9.3,464/(max(span)-min(span)))

        def project(p):
            return (ox+258+scale*(horizontal(p)-mid),
                    oy+339+scale*((p[1]-floor)*.99-depth(p)*.13))

        for j in range(-2,3):
            self.path("35475c" if j else "72869a",1,(ox+12,oy+339+j*13),(ox+503,oy+339+j*13))
        outline = [target(a,h) for a,h in ((-5,0),(-5,22),(-3,24),(-3,30),
                   (3,30),(3,24),(5,22),(5,0),(1,0),(0,10),(-1,0),(-5,0))]
        self.path("28ffda83",0,*outline)
        self.path("b5ffda83",2,*outline)
        for h in (4,12,20):
            self.path("87ffda83",1,target(-5,h),target(5,h))

        self.figure(parts, project, depth)
        # Trace each chain through the foreshortened blocks.
        for name,color,chain in bones:
            line = list(map(project,chain))
            self.path(INK,7,*line)
            self.path(color,3,*line)
            for a,b in line:
                self.path(INK,12,(a,b),(a+1,b))
                self.path(color,7,(a,b),(a+1,b))
        for name,vs,_ in parts:
            p = max(vs,key=lambda v:v[1])
            if p[1] > floor-.10:
                a,b = project(p)
                self.path(GOLD,4,(a-15,b+3),(a+15,b+3))
        hit = None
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
            notes.check(min(floor-v[1] for v in points) > 0, "blade below floor", t, color)
            # Only the colored segment can cross the defender's plane.
            start,end = points[-2:]
            notes.check(start[2] > -17, "blade base beyond target", t, color)
            notes.check((end[2] < -17) == (live == color), "contact differs from live beat", t, color)
            if live == color and start[2] > -17 >= end[2]:
                u = (-17-start[2])/(end[2]-start[2])
                hit = tuple(g+u*(h-g) for g,h in zip(start,end))
                height = floor-hit[1]
                notes.check(abs(hit[0]) < 5 and 0 < height < 22, "outside target", t, hit)
                a,b = project(hit)
                self.path(GOLD,3,(a-13,b),(a,b-13),(a+13,b),(a,b+13),(a-13,b))
                self.text(GOLD,16,ox+347,oy+34,f"Hit  {height:.1f} px up")
        self.text("8ca5bd",15,ox+345,oy+517,f"Hips  {floor:.1f} px high")

        self.plan(ox,oy,key,blades,hit)

    def plan(self, ox, oy, key, blades, hit):
        t, x = key[0], key[4]
        self.rect("101d2c",ox+12,oy+383,491,107)
        self.text("a3b5cb",15,ox+25,oy+409,"TOP")
        self.text(WHITE,15,ox+25,oy+436,"● hips")
        self.text(GOLD,15,ox+25,oy+464,"□ target")

        def top(a,b,c):
            return ox+288+4.8*a, oy+413-2.8*c

        self.rect("574932",*top(-5,0,-17),48,24)
        self.path(GOLD,2,top(-5,0,-17),top(5,0,-17))
        start, end = (17,-19) if t>=10 or "drive" in key[1] else (-20,20)
        if t < 8:
            self.path("718ba6",2,top(start,0,0),top(-15,0,0),top(-1,0,6),top(11,0,0),top(end,0,0))
        else:
            self.path("718ba6",2,top(start,0,0),top(end,0,0))
        tip = top(end,0,0)
        a,b = top(end*.87,0,0)
        self.path(WHITE,2,(a,b-5),tip,(a,b+5))
        # Keep both cut lanes registered on the overhead view during the pass.
        if t < 8:
            for color,start,end in self.lanes:
                self.path("88"+color,2,top(*start),top(*end))
                self.path(color,6,top(*end),top(*end))
        for color,points in blades.items():
            self.path(color,4,*[top(*v) for v in points[1:]])
            self.path(color,9,top(*points[1]),top(*points[1]))
        self.path(WHITE,14,top(x,0,6 if t==4 else 0),top(x,0,6 if t==4 else 0))
        if hit:
            a,b = top(*hit)
            self.path(GOLD,3,(a-8,b),(a,b-8),(a+8,b),(a,b+8),(a-8,b))

    def figure(self, parts, project, distance):
        faces = []
        for name, vs, color in parts:
            for ids in ((0,1,2,3),(4,5,6,7),(0,4,5,1),(1,5,6,2),(2,6,7,3),(3,7,4,0)):
                pts = [project(vs[j]) for j in ids]
                (a,b),(c,d),(e,f) = pts[:3]
                if (c-a)*(f-b)-(d-b)*(e-a) >= 0:
                    continue
                depth = sum(distance(vs[j])+.13*vs[j][1] for j in ids)/4
                light = .82+.25*(a-c)/max(1,((a-c)**2+(b-d)**2)**.5)
                if name.startswith(("foot","arm")) and depth > -2:
                    light *= .62
                faces.append((depth,shade(color,light),pts))
        for _,color,pts in sorted(faces,reverse=True):
            self.path(color,0,*pts)
            self.path("172234",1,*pts,pts[0])

    def save(self, name, keys):
        self.lanes = []
        for key in keys:
            if key[0] in (3,6):
                color = L if key[0] == 3 else R
                fist,_,tip = pose(key)[1][color][1:]
                if not fist[2] > -17 >= tip[2]:
                    continue
                u = (-17-fist[2])/(tip[2]-fist[2])
                self.lanes.append((color,fist,tuple(a+u*(b-a) for a,b in zip(fist,tip))))
        self.cols = len(keys)//2
        for i,key in enumerate(keys):
            self.panel(i,key)
        self.text("aec2d4",16,32,1305,
                  f"V4     /     DUAL DAGGERS         •         Gold spine and contact diamond         •         Grip to tip {TIP:g} model px (study estimate)         •         Pose draft only")
        OUT.mkdir(exist_ok=True, parents=True)
        notes.save(OUT/name)
        with TemporaryDirectory(dir=OUT) as tmp:
            java = Path(tmp)/"Sheet.java"
            java.write_text(RASTER)
            subprocess.run(["java","-Djava.awt.headless=true",str(java),str(OUT/name),str(530*self.cols+15)],
                           input='\n'.join(self.commands),text=True,check=True)


if __name__ == "__main__":
    Sheet("01    /    Low pass", "Travel →    Push off the right foot. Cut low at T3, then at the waist at T6.").save(
        "tuck-roll.png",ROLL)
    Sheet("02    /    Out of the roll", "Top row    Three exits at T8.        Bottom row    Perfect dodge at T1–2 earns one directed dash.").save(
        "tuck-exits.png",EXITS)
