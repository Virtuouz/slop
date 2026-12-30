"""V5. Run with Python 3 and the repo JDK. Drawings only, in player pixels."""
from math import atan2, cos, degrees, dist, radians, sin
from pathlib import Path
import subprocess
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, apply, leg, rot

OUT = Path(__file__).resolve().parents[4]/"build/review"
# Outside hammer stand length (heavy trace audit). The face is a study outline.
TIP, DEPTH, HALF = 20, 6, 5
ROOF = 2*16/.9375
# Tick, hips forward/up, lean, turn, rear grip forward/up from shoulder centre,
# pitch, left sole forward/up, support, action, note.
GATHER = [
    (0, -6, 11, 23, 24, 2, -3, -32, -8, 2, "R", "Carry", "Hips pass right heel. Chest low, head skims."),
    (4, -3, 9, 34, 28, 2, -3, -24, 5, 0, "R", "Gather", "Hips sit back. Chest folds over the haft."),
    (6, -1, 10, 24, 25, 3, -2, -30, 5, 0, "R", "Drive", "Hips rise. Chest opens, head still down."),
    (8, 1, 11, 14, 22, 3, -2, -19, 5, 0, "L", "Scoop", "Hips cross. Chest lifts the upper face."),
]
OPEN = [
    (14, -1, 11.2, -10, 4, 6, 0, 96, 5, 0, "R", "Crown", "Hips rock back. Chest arches, head behind."),
    (17, 1, 10.8, 17, 10, 6, -2, 76, 5, 0, "L", "Pull", "Hips lead. Chest tips, hands beat the head."),
    (19, 2, 9.5, 27, 24, 3, -.5, 26, 5, 0, "L", "Hit  /  catch", "Hips brake. Chest low, lower face checks."),
    (23, 0, 9, 31, 28, 2, -3, -23, 5, 0, "R", "Miss  /  rebound", "Hips retreat. Chest turns, head skips left."),
]
LOW = [
    (10, 1, 11, 9, 20, 3, 0, 16, 5, 0, "L", "Float", "Hips hold. Chest rises after the head."),
    (12, 0, 11.5, 4, 18, 3, 1, 0, 5, 0, "L", "Roof stop", "Hips centre. Chest checks the upper face."),
    (15, -2, 10, 12, 18, 3, 0, 14, 5, 0, "R", "Give", "Hips yield. Chest sinks, head falls clear."),
    (20, -1, 10, 24, 24, 2, -3, -19, 5, 0, "R", "Reload", "Hips settle. Chest forward, head low again."),
]


def add(a, b, scale=1):
    return tuple(x+scale*y for x, y in zip(a, b))


def unit(a):
    return tuple(x/dist(a, (0,0,0)) for x in a)


def cross(a, b):
    x,y,z = a
    i,j,k = b
    return y*k-z*j, z*i-x*k, x*j-y*i


def bend(length, joint, angle):
    """Bend.HALF is two pixels on each side of the joint."""
    radius = 4/(angle or 1e-10)
    tail = length-joint-2
    return joint-2+radius*sin(angle)+tail*cos(angle), radius*(1-cos(angle))+tail*sin(angle)


def arm(root, grip, side, axis):
    # Solve the curved elbow in the plane through the grip and the outward pole.
    delta = add(grip, root, -1)
    start = unit(cross(delta, (side, -.55, -.5)))
    tangent = cross(unit(delta), start)
    shoulder = add(root, start, side)
    reach = dist(shoulder, grip)
    lo, hi = .00001, 2.6
    for _ in range(30):
        fold = (lo+hi)/2
        if dist(bend(9, 4, fold), (0,0)) > reach:
            lo = fold
        else:
            hi = fold
    a, b = bend(9, 4, fold)
    assert abs(dist((a,b), (0,0))-reach) < .001, (side, reach)
    tilt = atan2(b,a)
    # Turn the elbow about the reach line until the wrist is within 28 degrees.
    for angle in range(81):
        for sign in (-1,1):
            t = radians(angle*sign)
            normal = add(tuple(x*cos(t) for x in start), tangent, sin(t))
            shoulder = add(root, normal, side)
            along = unit(add(grip, shoulder, -1))
            outward = cross(normal, along)
            def direction(u):
                return add(tuple(x*cos(u) for x in along), outward, sin(u))
            elbow = add(shoulder, direction(tilt), 4)
            wrist = sum(x*y for x,y in zip(axis,direction(tilt-fold)))
            if abs(wrist) <= sin(radians(28)) and side*elbow[0] > 0:
                return shoulder, elbow
    raise ValueError((grip, side))


def pose(key):
    tick, f, h, lean, yaw, df, dh, pitch, step, lift, *_ = key
    hips = (0,h,f)
    chest = rot(Y(-yaw), X(lean))
    up, forward = bend(12, 8, radians(-lean))
    neck = add(hips, apply(chest, (0,up,forward)))
    centre = add(neck, apply(chest, (0,-2,0)))
    rear = add(centre, (0,dh,df))
    if tick == 12:
        lo, hi = 0, 50
        for _ in range(25):
            pitch = (lo+hi)/2
            p = radians(pitch)
            if rear[1]+TIP*sin(p)+HALF*cos(p) < ROOF:
                lo = pitch
            else:
                hi = pitch
    p = radians(pitch)
    # On the miss the head falls outside the target, to the player's left.
    turn = Y(22 if tick == 23 else 0)
    axis = apply(turn, (0,sin(p),cos(p)))
    face = apply(turn, (0,cos(p),-sin(p)))
    lead = add(rear, axis, 4.5)
    arms, legs = [], []
    for side, grip, foot in [(-1,rear,(-3,0,5)), (1,lead,(3,lift,-step))]:
        root = add(centre, apply(chest,(5*side,0,0)))
        arms.append((*arm(root, grip, side, axis), grip))
        base = (1.9*side,h,f)
        thigh, knee = leg((0,h,-f), 0, foot, side)
        shin = rot(thigh, knee)
        edge = 2*sum(abs(apply(shin,v)[1]) for v in [(1,0,0),(0,0,1)])
        def point(v):
            x,y,z = apply(thigh,v)
            return add(base,(x,-y,-z))
        angle = 2*atan2(knee[0],knee[3])
        down, back = bend(12,6,angle)
        sole = point((0,down,back))
        assert abs(sole[1]-edge-foot[1]) < .01, (tick,sole,edge)

        # Rings around the leg at the bend and boot. Keep all four corners.
        rings = []
        for depth in (0,4,5,6,7,8,10,12):
            t = angle*min(1,max(0,(depth-4)/4))
            d = min(4,depth)+4*sin(t)/angle+max(0,depth-8)*cos(t)
            b = 4*(1-cos(t))/angle+max(0,depth-8)*sin(t)
            rings.append([point((x,d-z*sin(t),b+z*cos(t)))
                          for x,z in ((2,2),(2,-2),(-2,-2),(-2,2))])
        legs.append(rings)
    return hips,neck,arms,legs,axis,face


# Java2D keeps the sheet runnable on the same machine as the clip compiler.
PAINTER = """
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
class Sheet {
    public static void main(String[] args) throws Exception {
        var image = new BufferedImage(1840, 1250, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        var in = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = in.readLine()) != null;) {
            var a = line.split(" ", 6);
            g.setColor(new Color(Integer.parseInt(a[0], 16)));
            if (a[1].equals("p")) {
                Polygon p = new Polygon();
                for (String point : line.substring(9).split(" ")) {
                    String[] xy = point.split(",");
                    p.addPoint(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
                }
                g.fillPolygon(p);
            } else {
                g.setFont(new Font("SansSerif", Integer.parseInt(a[1]), Integer.parseInt(a[2])));
                g.drawString(a[5], Integer.parseInt(a[3]), Integer.parseInt(a[4]));
            }
        }
        g.dispose();
        ImageIO.write(image, "png", new File(args[0]));
    }
}
"""

INK, PAPER, GUIDE = "152335", "F7F3E9", "DADAD2"
STEEL, LIGHT, DARK = "496987", "83A4B7", "32465F"
HOT, FACE, WOOD, LOAD = "D4492B", "FFB842", "936338", "008579"


def sheet(path, roof, painter):
    commands = []

    def label(x, y, words, size=16, color=INK, bold=0):
        commands.append(f"{color} {bold} {size} {x} {y} {words}")

    def poly(color, *points):
        commands.append(color+" p "+" ".join(f"{round(x)},{round(y)}" for x,y in points))

    def box(color, x, y, w, h):
        poly(color, (x,y), (x+w,y), (x+w,y+h), (x,y+h))

    box(PAPER, 0, 0, 1840, 1250)
    box(INK, 0, 0, 1840, 108)
    label(28, 48, "LARGE HAMMER    /    "+("02   LOW ROOF" if roof else "01   OPEN FLOOR"), 32, PAPER, 1)
    label(30, 84, "Two blocks overhead   •   Check the lift, abandon the drop" if roof else
          "Side elevation   •   Moving gather to planted drop   /   Two exits at right", 19, LIGHT)
    for i,(color, name) in enumerate([(HOT,"Head only"),(WOOD,"Inert haft"),(LOAD,"Loaded foot"),(LIGHT,"Target pad")]):
        x = 988+i*212
        box(color,x,37,23,23)
        label(x+33,56,name,19,PAPER,1)
    label(988,86,"Study ticks at 20/s     •     20 px grip to tip     •     Face outline estimated",16,LIGHT)

    for i,key in enumerate(GATHER+(LOW if roof else OPEN)):
        tick, _, _, _, _, _, _, _, _, _, support, title, note = key
        hips,neck,arms,legs,axis,face = pose(key)
        x, y = i%4*460, 108+i//4*561
        floor = y+465
        def project(v):
            return x+134+10*v[2], floor-10*v[1]

        def bar(color, a, b, width, extend=0):
            u = unit(add(b,a,-1))
            n = (0,u[2],-u[1])
            a, b = add(a,u,-extend), add(b,u,extend)
            poly(color, *(project(add(v,n,w)) for v,w in
                          [(a,width/2),(b,width/2),(b,-width/2),(a,-width/2)]))

        def joint(v, color, size):
            a,b = project(v)
            box(color,a-size/2,b-size/2,size,size)

        box(GUIDE,x,y,2,561)
        box(GUIDE,x,y,460,2)
        label(x+20,y+38,f"T{tick:02}",21,HOT,1)
        label(x+82,y+38,title,23,INK,1)
        for h in (10,20,30):
            box(GUIDE,x+14,floor-10*h,432,1)
        if roof:
            line = floor-ROOF*10
            box(DARK,x+14,line-12,432,12)
            for j in range(18):
                box(PAPER,x+16+j*24,line-12,2,6)
        box(INK,x+14,floor,432,3)
        # A pad on a stem behind the plane of the swing.
        box(GUIDE,x+381,floor-170,8,170)
        pad = GUIDE if tick == 23 else LIGHT
        box(pad,x+364,floor-210,42,40)
        box(PAPER,x+371,floor-203,28,26)
        box(pad,x+378,floor-196,14,12)

        for j in (1,0):
            rings = legs[j]
            for n,(top,bottom) in enumerate(zip(rings,rings[1:])):
                color = INK if n == len(rings)-2 else (STEEL if j == 0 else DARK)
                for k in range(4):
                    poly(color, project(top[k-1]), project(top[k]),
                         project(bottom[k]), project(bottom[k-1]))
            poly(INK,*map(project,rings[-1]))
            a,b = project(min(rings[-1],key=lambda v:v[1]))
            if support == "RL"[j]:
                box(LOAD,a-26,floor-5,52,9)
        bar(INK,hips,neck,4.5)
        bar(STEEL,add(hips,add(neck,hips,-1),.32),neck,4.5)
        joint(hips,INK,35)
        joint(hips,FACE,11)
        a,b = project(neck)
        box(INK,a-40,b-80,80,80)
        box(STEEL,a-36,b-76,72,72)
        box(INK,a-5,b-54,45,15)
        box(PAPER,a+19,b-50,17,6)
        for j in (1,0):
            root,elbow,grip = arms[j]
            color = DARK if j else LIGHT
            bar(color,root,elbow,4,.8)
            joint(elbow,color,30)
            bar(color,elbow,grip,4)
            joint(elbow,INK,10)
            joint(root,color,34)
            joint(root,INK,12)
        rear = arms[0][2]
        def at(d):
            return add(rear,axis,d)
        heights = [add(at(t),face,w)[1] for t in (TIP-DEPTH,TIP) for w in (-HALF,HALF)]
        assert min(heights) > 0
        if roof:
            assert max(heights) <= ROOF+.001
            if tick == 12:
                assert abs(max(heights)-ROOF) < .001

        def metal(color, inset, width):
            poly(color, *(project(add(at(t),face,w)) for t,w in
                          [(TIP-DEPTH+inset,width),(TIP-inset,width),
                           (TIP-inset,-width),(TIP-DEPTH+inset,-width)]))

        bar(INK,at(-3),at(TIP-DEPTH),1.8)
        bar(WOOD,at(-3),at(TIP-DEPTH),1.2)
        for arm in arms:
            joint(arm[2],INK,37)
            joint(arm[2],PAPER,25)
            joint(arm[2],WOOD,9)
        metal(INK,0,HALF)
        metal(FACE,.3,HALF-.3)
        metal(HOT,.3,HALF-1.25)
        joint(at(TIP-DEPTH/2),INK,14)
        joint(at(TIP-DEPTH/2),FACE,6)
        if tick == 23:
            label(x+216,y+84,"PLAN   /   left exit",15,DARK,1)
            box(GUIDE,x+219,y+151,200,2)
            box(LIGHT,x+375,y+142,20,20)
            def above(d):
                v = at(d)
                return x+230+6*v[2], y+152-6*v[0]
            poly(WOOD,above(0),above(16),(above(16)[0],above(16)[1]+6),
                 (above(0)[0],above(0)[1]+6))
            a,b = above(17)
            box(HOT,a-10,b-10,20,20)
        label(x+20,floor+37,("RIGHT" if support=="R" else "LEFT")+"  /  "+("step" if tick==0 else "feet set"),17,LOAD,1)
        label(x+20,floor+70,note,16)
    subprocess.run(["java", "-Djava.awt.headless=true", str(painter), str(path)],
                   input="\n".join(commands), text=True, check=True)


if __name__ == "__main__":
    OUT.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        source = Path(folder)/"Sheet.java"
        source.write_text(PAINTER)
        sheet(OUT/"hammer-side.png",False,source)
        sheet(OUT/"hammer-roof.png",True,source)
