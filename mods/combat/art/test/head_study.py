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
# Tick, hips forward/up, lean, turn, grip forward/up from shoulder centre,
# shaft pitch and yaw, lead foot forward/up, support, action, note.
GATHER = [
    (0,-6,11,26,-32, 2,-6,-24,159, -10,3,"R","Travel","Right leg drives. Chest low, head behind the heel."),
    (4,-4,8,45,-65, -2,-4,-4,127, 5,0,"R","Coil","Sit back. Turn away and sweep the head out wide."),
    (6,-1,10,16,10, 4,-4,-31,62, 7,0,"L","Drive","Rear heel rises. Hips lead, head clears the floor."),
    (9,1,10,5,27, 5.3,-2,-9,22, 7,0,"L","Scoop","Stand through the lead leg. Sweep up past the pad."),
]
OPEN = [
    (14,0,10.8,-30,-90, 2.5,6.2,4,180, 7,0,"R","Crown","Arch back. Lift both arms and fold the head behind."),
    (17,1,10,22,12, 5,0,74,25, 7,0,"L","Pull","Hips fall first. Chest drives the hands down."),
    (20,2,8.6,48,32, 3.5,-5.5,-6.2,18, 7,0,"L","Land","Brace wide. Fold through the hips onto the pad."),
    (22,2.4,8.3,39,30, 3,-4,-3,25, 7,0,"L","Hit   /   absorb","Knees yield. Chest checks the short bounce."),
    (23,4,7,64,35, 3,-5,-11.75,25, 7,0,"L","Miss   /   bury","Hips chase the head. Chest folds past the knee."),
]
LOW = [
    (11,1,10,2,28, 4,0,5,25, 7,0,"L","Lift","Hips stay forward. Chest opens under the rising head."),
    (12,0,10.5,-7,22, 4,1,0,22, 7,0,"R","Roof stop","Rock back. Chest checks as the face meets stone."),
    (14,-1,9,10,30, 4,0,12,33, 7,0,"R","Yield","Sink back. Let the head fall away from the roof."),
    (17,1,9,30,35, 4,-3,-8,46, 7,0,"L","Brake","Bend both knees. Guide the head out to the side."),
    (21,-1,9,22,18, 2,-5,-18,151, 7,0,"R","Recover","Set hips back. Chest turns to carry the head wide."),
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
    # Prefer a square wrist. The hard 28 degree limit belongs to the eye view.
    choices = []
    for angle in range(100):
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
            if side*(elbow[0]-root[0]) > -4:
                error = max(0, abs(wrist)-sin(radians(28)))
                choices.append((error + angle*.003, shoulder, elbow, direction(tilt-fold)))
    _, shoulder, elbow, forearm = min(choices)
    return shoulder, elbow, forearm


def pose(key):
    tick, f, h, lean, yaw, df, dh, pitch, az, step, lift, *_ = key
    hips = (0,h,f)
    crown = key == OPEN[0]
    # At the crown separate the back arch from the level shoulder line.
    chest = Y(-yaw) if crown else rot(Y(-yaw), X(lean))
    up, forward = bend(12, 8, radians(-lean))
    neck = add(hips, apply(X(lean) if crown else chest, (0,up,forward)))
    centre = add(neck, apply(chest, (0,-2,0)))
    rear = add(centre, (5 if crown else -.8,dh,df))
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
    # Yaw carries the hammer outside the legs on the low pass.
    turn = Y(az)
    axis = apply(turn, (0,sin(p),cos(p)))
    face = apply(turn, (0,cos(p),-sin(p)))
    lead = add(rear, axis, 4.5)
    arms, legs = [], []
    for side, grip, foot in [(-1,rear,(-3,0,6)), (1,lead,(3,lift,-step))]:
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
        assert min(p[1] for ring in rings for p in ring) >= -.01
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
        var image = new BufferedImage(1980, 1830, BufferedImage.TYPE_INT_RGB);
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

    box(PAPER, 0, 0, 1980, 1830)
    box(INK, 0, 0, 1980, 108)
    label(28, 48, "LARGE HAMMER    /    "+("02   LOW ROOF" if roof else "01   OPEN FLOOR"), 32, PAPER, 1)
    label(30, 84, "Two blocks overhead   •   Check the lift, abandon the drop" if roof else
          "Side elevation   •   Moving gather to planted drop   /   Bottom row shows two exits", 19, LIGHT)
    for i,(color, name) in enumerate([(HOT,"Head only"),(WOOD,"Inert haft"),(LOAD,"Loaded foot"),(LIGHT,"Target pad")]):
        x = 988+i*212
        box(color,x,37,23,23)
        label(x+33,56,name,19,PAPER,1)
    label(988,86,"Study ticks at 20/s     •     20 px grip to tip    •    Face estimated    •    Red line = active head path",16,LIGHT)

    keys = GATHER+(LOW if roof else OPEN)
    poses = list(map(pose,keys))
    centres = [add(arms[0][-1],axis,17) for _,_,arms,_,axis,_ in poses]
    for i,key in enumerate(keys):
        tick, _, height, lean, yaw, *_, support, title, note = key
        hips,neck,arms,legs,axis,face = poses[i]
        x, y = i%3*660, 108+i//3*570
        floor = y+465
        def project(v):
            return x+265+10*v[2], floor-10*v[1]

        def bar(color, a, b, width, extend=0):
            delta = add(b,a,-1)
            u = unit((0,delta[1],delta[2]))
            n = (0,u[2],-u[1])
            a, b = add(a,u,-extend), add(b,u,extend)
            poly(color, *(project(add(v,n,w)) for v,w in
                          [(a,width/2),(b,width/2),(b,-width/2),(a,-width/2)]))

        def joint(v, color, size):
            a,b = project(v)
            box(color,a-size/2,b-size/2,size,size)

        box(GUIDE,x,y,2,570)
        box(GUIDE,x,y,660,2)
        label(x+20,y+38,f"T{tick:02}",21,HOT,1)
        label(x+82,y+38,title,23,INK,1)
        for h in (10,20,30):
            box(GUIDE,x+14,floor-10*h,632,1)
        if roof:
            line = floor-ROOF*10
            box(DARK,x+14,line-12,632,12)
            for j in range(26):
                box(PAPER,x+16+j*24,line-12,2,6)
        box(INK,x+14,floor,632,3)
        # Head centre guide. The last two open-floor keys are alternative exits.
        def trace(start, end, control, active=False):
            a,b = centres[start], centres[end]
            c = (0,control[1],control[0])
            prev = a
            for m in range(1,41):
                t = m/40
                pos = tuple((1-t)**2*u+2*(1-t)*t*v+t*t*w for u,v,w in zip(a,c,b))
                live = active and m > 19
                color = HOT if live else ("637A89" if end == i else "B6B8B1")
                bar(color,prev,pos,.34 if live else .18,.05)
                if m == 22:
                    way = add(pos,prev,-1)
                    u = unit((0,way[1],way[2]))
                    normal = (0,u[2],-u[1])
                    poly(color,project(add(pos,u,1)),project(add(prev,normal,.55)),
                         project(add(prev,normal,-.55)))
                prev = pos

        trace(0,1,(-21,12))
        trace(1,2,(-1,2))
        trace(2,3,(20,7),True)
        if roof:
            trace(3,4,(23,18))
            trace(4,5,(20,26))
            trace(5,6,(15,26))
            trace(6,7,(20,18))
            trace(7,8,(6,4))
        else:
            trace(3,4,(26,52))
            trace(4,5,(-11,46))
            trace(5,6,(28,32),True)
            trace(6,7,(24,11))
            trace(6,8,(27,7))
        for pos in centres:
            joint(pos,"87979C",5)

        # Low anvil. The grey outline shows where the missed target stood.
        pad = GUIDE if tick == 23 else LIGHT
        box(pad,x+484,floor-42,78,42)
        box(PAPER,x+492,floor-34,62,26)
        box(pad,x+502,floor-27,42,12)
        label(x+425,y+36,f"Hip {height:g} px   /   Lean {lean:+}°",16,DARK,1)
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
        width = 4*abs(cos(radians(yaw)))+8*abs(sin(radians(yaw)))
        bar(INK,hips,neck,width)
        bar(STEEL,add(hips,add(neck,hips,-1),.18),neck,width-.6)
        joint(hips,INK,26)
        joint(hips,FACE,12)
        a,b = project(neck)
        box(INK,a-40,b-80,80,80)
        box(STEEL,a-36,b-76,72,72)
        box(INK,a-5,b-54,45,15)
        box(PAPER,a+19,b-50,17,6)
        # Shoulder pivot two pixels below the top. Fist centre one above the end.
        for j in (1,0):
            root,elbow,forearm,grip = arms[j]
            top = add(root,unit(add(root,elbow,-1)),2)
            end = add(grip,forearm,1)
            color = "74B7BE" if j else "F4CC8E"
            for shade,w in ((INK,4),(color,3.35)):
                bar(shade,top,elbow,w)
                joint(elbow,shade,w*8)
                bar(shade,elbow,end,w)
            bar(INK,root,elbow,.32)
            bar(INK,elbow,grip,.32)
            joint(root,INK,10)
            joint(elbow,INK,16)
            joint(elbow,PAPER,8)
        rear = arms[0][-1]
        def at(d):
            return add(rear,axis,d)
        heights = [add(at(t),face,w)[1] for t in (TIP-DEPTH,TIP) for w in (-HALF,HALF)]
        assert min(heights) > 0
        if roof:
            assert max(heights) <= ROOF+.001
            if tick == 12:
                assert abs(max(heights)-ROOF) < .001

        # Give the head a visible end even when the shaft points across the body.
        def metal(color, inset, width):
            poly(color, *(project(add(at(t),face,w)) for t,w in
                          [(TIP-DEPTH+inset,width),(TIP-inset,width),
                           (TIP-inset,-width),(TIP-DEPTH+inset,-width)]))

        bar(INK,at(-3),at(TIP-DEPTH),1.8)
        bar(WOOD,at(-3),at(TIP-DEPTH),1.2)
        for arm in arms:
            joint(arm[-1],INK,33)
            joint(arm[-1],PAPER,24)
            joint(arm[-1],WOOD,9)
        depth = 15*abs(sin(radians(key[8])))
        ends = [project(add(at(t),face,w)) for t,w in
                ((14,HALF),(20,HALF),(20,-HALF),(14,-HALF))]
        for j,(a,b) in enumerate(ends):
            c,d = ends[j-1]
            poly(INK if j%2 else "972F21",(a,b),(c,d),(c+depth,d),(a+depth,b))
        metal(INK,0,HALF)
        metal(FACE,.3,HALF-.3)
        metal(HOT,.3,HALF-1.25)
        joint(at(TIP-DEPTH/2),INK,14)
        joint(at(TIP-DEPTH/2),FACE,6)
        # Isolate both chains in front projection where the side view stacks them.
        label(x+535,y+76,"FRONT",13,DARK,1)
        def front(v):
            return x+565+6*(v[0]-neck[0]), y+134-6*(v[1]-neck[1])
        def link(a,b,color,w):
            ax,ay = front(a)
            bx,by = front(b)
            d = max(.001,dist((ax,ay),(bx,by)))
            dx,dy = w*(ay-by)/d,w*(bx-ax)/d
            poly(color,(ax+dx,ay+dy),(bx+dx,by+dy),(bx-dx,by-dy),(ax-dx,ay-dy))
        link(arms[0][0],arms[1][0],GUIDE,2)
        for j,(root,elbow,_,grip) in enumerate(arms):
            for a,b in ((root,elbow),(elbow,grip)):
                link(a,b,INK,6)
                link(a,b,"74B7BE" if j else "F4CC8E",4)
            for v in (root,elbow,grip):
                a,b = front(v)
                box(INK,a-4,b-4,8,8)
        link(at(-1),at(6),WOOD,2)
        if key == OPEN[0]:
            label(x+22,y+70,"Far shoulder",15,DARK,1)
            label(x+22,y+90,"Shaft behind head",15,DARK)
        label(x+20,floor+37,("RIGHT" if support=="R" else "LEFT")+"  /  "+("step" if tick==0 else "rear heel up" if tick==6 else "brace"),17,LOAD,1)
        label(x+20,floor+74,note,19)
    subprocess.run(["java", "-Djava.awt.headless=true", str(painter), str(path)],
                   input="\n".join(commands), text=True, check=True)


if __name__ == "__main__":
    OUT.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        source = Path(folder)/"Sheet.java"
        source.write_text(PAINTER)
        sheet(OUT/"hammer-side.png",False,source)
        sheet(OUT/"hammer-roof.png",True,source)
