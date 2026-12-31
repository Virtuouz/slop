"""V5. Run with Python 3 and the repo JDK. Drawings only, in player pixels."""
from math import atan2, cos, degrees, dist, radians, sin
from pathlib import Path
import subprocess
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from study_notes import Notes
from bake import X, Y, apply, leg, rot

notes = Notes()

OUT = Path(__file__).resolve().parents[4]/"build/review"
# The owner's scale is 16 model pixels per block, including the fighter.
LENGTH, HALF, ROOF = 40, 14, 32
# Tick, hips forward/up, lean, shaft yaw, pitch (None = solve contact),
# grip midpoint height relative to shoulders, lower socket, spacing, support.
GATHER = [
    (0,-5,11,25,173,None,-3.5,11,13,"R","Haul","Lean into the step. Drag the rear face on stone."),
    (4,-3,9,39,138,None,-4,10,14,"R","Coil","Hips low, chest turned away. Keep the face down."),
    (7,-1,10,15,54,None,-4,10,13,"L","Skim","Push off the rear toe. Drag wide of both knees."),
]
OPEN = [
    (10,0,10.5,-13,47,21,-1,10,11,"R","Scoop","Sit back as the lead hand lifts the head."),
    (15,0,10.8,-28,0,91,0,5,7,"R","Crown","Arch under the eye. Start sliding the lead hand down."),
    (18,1,10,18,9,56,-1,2.5,5,"L","Release","Drive hips first. Close the grip as the head trails."),
    (21,2,8.6,44,12,None,-4,1.5,5,"L","Land","Brace wide. Fold onto the pad with both arms long."),
    (23,2.4,8.3,33,14,None,-3,1.5,5,"L","Hit   /   recoil","Knees buckle. Elbows give as the face kicks back."),
    (25,4,7,61,14,None,-4,1.5,5,"L","Miss   /   bury","Weight pulls the chest past the knee. Face digs in."),
]
LOW = [
    (10,-2,9,29,149,0,-4,10,14,"R","Roll flat","Turn the faces sideways. Hips hang back."),
    (12,-1,10,17,134,0,-5,10,14,"R","Set","Brace the hips. Pull the butt across the belt."),
    (13,-2,9.5,20,112,0,-5,10,14,"R","Wind","Turn the chest across the hips. Hold waist height."),
    (16,0,10,12,67,0,-5,9,13,"L","Sweep","Push from the rear toe. Let the hands turn first."),
    (18,1,9.5,-5,26,0,-4,8,12,"L","Face strike","Sit away from the head. Drive the near face across."),
    (21,2,9,14,-12,0,-5,8,12,"L","Brake","Bend both knees. Let the head pass to the right."),
    (26,0,9,23,-32,0,-4,10,14,"R","Draw in","Set hips back. Choke up and pull the weight in."),
]


FREE = (34,0,10,-14,47,None,-4,6,8,"R","Pry loose","Sink back and heave the face clear.")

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
    notes.check(abs(dist((a,b), (0,0))-reach) < .001, "arm reach", side, reach)
    tilt = atan2(b,a)
    # Prefer a square wrist. The eye study compares with 28 degrees.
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
    tick,f,h,lean,az,pitch,dh,socket,span,*_ = key
    hips = (0,h,f)
    # Turn the shoulders along the haft for leverage, square up on the drop.
    yaw = 90-az if key in GATHER+LOW else (42 if tick in (10,34) else (0 if tick==15 else 14))
    chest = rot(X(lean),Y(-yaw))
    up,forward = bend(12,8,radians(-lean))
    neck = add(hips,apply(X(lean),(0,up,forward)))
    centre = add(neck,apply(chest,(0,-2,0)))
    turn = Y(az)
    sideway = apply(turn,(-1,0,0))
    if key in GATHER+LOW:
        middle = add(add(centre,sideway,5.5),(0,dh,0))
    else:
        middle = add(centre,(0,dh,6.4 if tick==15 else (6 if tick==23 else 5.3)))
        if tick in (10,34):
            middle = add(centre,(-2.8,dh,5.5))
    if pitch is None:
        # Lowest corner of either striking face on the floor, pad or rebound.
        level = {21:5,23:8,34:2}.get(tick,0)
        lo,hi = -40,40
        for _ in range(40):
            pitch = (lo+hi)/2
            p = radians(pitch)
            reach = (LENGTH if p < 0 else 28)-socket-span/2
            if middle[1]+reach*sin(p)-HALF*cos(p) < level:
                lo = pitch
            else:
                hi = pitch
    p = radians(pitch)
    axis = apply(turn,(0,sin(p),cos(p)))
    face = sideway if key in LOW else apply(turn,(0,cos(p),-sin(p)))
    rear = add(middle,axis,-span/2)
    lead = add(rear,axis,span)
    step,lift = (-10,3) if not tick else (6 if tick==4 else 7,0)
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
        notes.check(abs(sole[1]-edge-foot[1]) < .01, "sole misses mark", tick,sole,edge)

        # Rings around the leg at the bend and boot. Keep all four corners.
        rings = []
        for depth in (0,4,5,6,7,8,10,12):
            t = angle*min(1,max(0,(depth-4)/4))
            d = min(4,depth)+4*sin(t)/angle+max(0,depth-8)*cos(t)
            b = 4*(1-cos(t))/angle+max(0,depth-8)*sin(t)
            rings.append([point((x,d-z*sin(t),b+z*cos(t)))
                          for x,z in ((2,2),(2,-2),(-2,-2),(-2,2))])
        notes.check(min(p[1] for ring in rings for p in ring) >= -.01, "boot below floor", tick)
        legs.append(rings)
    # A separating plane normal to the haft keeps the whole head beyond the
    # player. Include all eight skull corners and the extremities of both legs.
    points = [add(neck,(a,b,c)) for a in (-4,4) for b in (0,8) for c in (-4,4)]
    points.extend(pt for rings in legs for ring in rings for pt in ring)
    points.extend(pt for arm_pose in arms for pt in (arm_pose[0],arm_pose[1],arm_pose[-1]))
    def along(pt):
        return socket+sum(a*b for a,b in zip(add(pt,rear,-1),axis))
    notes.check(max(map(along,points)) < 28, "head clearance", tick,max(map(along,points)))
    return hips,neck,arms,legs,axis,face


# Java2D keeps the sheet runnable on the same machine as the clip compiler.
PAINTER = """
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
class Sheet {
    public static void main(String[] args) throws Exception {
        var image = new BufferedImage(2160, 2180, BufferedImage.TYPE_INT_RGB);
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

    def iron(point):
        """Forged double poll. Coordinates run from the butt and across the eye."""
        def plate(color,*vertices):
            poly(color,*(point(d,w) for d,w in vertices))
        def band(color,d,e,v,w):
            plate(color,(d,v),(d,w),(e,w),(e,v))
        for sign in (-1,1):
            def half(color,*vertices):
                plate(color,*((d,sign*w) for d,w in vertices))
            half(INK,(28,0),(40,0),(40,5),(38,7),(39,11),(40,12),(40,14),
                 (28,14),(28,12),(29,11),(30,7),(28,5))
            half("485365",(29,0),(39,0),(39,4.6),(37,6.8),(38,11.7),
                 (30,11.7),(31,6.8),(29,4.6))
            half("293043",(34,0),(39,0),(39,4.6),(37,6.8),(38,11.7),(34,11.7))
            band("B08350",29,39,sign*4,sign*5)
            band("BE8748",29,39,sign*10,sign*11)
            band(HOT,28.35,39.65,sign*12,sign*14)
            band(FACE,28.35,39.65,sign*13.5,sign*14)
            half("88949A",(32,6),(34,8),(36,6),(34,9.6))
        plate(INK,(30,0),(34,3.8),(38,0),(34,-3.8))
        plate("DEAB60",(31,0),(34,3),(37,0),(34,-3))
        plate(INK,(32,0),(34,2),(36,0),(34,-2))

    box(PAPER,0,0,2160,2180)
    box(INK,0,0,2160,108)
    label(28,46,"IRON TOLL    /    "+("02   TWO-BLOCK PASSAGE" if roof else "01   OPEN FLOOR"),32,PAPER,1)
    label(28,83,"Roll the head flat and sweep across the target" if roof else
          "Drag into a rising scoop   /   Slide down the haft for the drop",20,LIGHT)
    for i,(color,name) in enumerate([(HOT,"Striking faces"),(WOOD,"Inert haft"),(LOAD,"Loaded foot"),(LIGHT,"Target")]):
        x = 1020+i*265
        box(color,x,30,23,23)
        label(x+34,50,name,20,PAPER,1)
    label(1020,84,"2.5 × 1.75 blocks    /    40 × 28 px       •       Line follows the eye of the head    /    Red marks the blow",18,LIGHT)

    keys = GATHER[:2]+LOW if roof else GATHER+OPEN
    poses = list(map(pose,keys))
    centres = [add(body[2][0][-1],body[4],34-key[7]) for key,body in zip(keys,poses)]
    for i,key in enumerate(keys):
        tick,_,height,lean,az,_,_,socket,span,support,title,note = key
        hips,neck,arms,legs,axis,face = poses[i]
        yaw = 90-az if key in GATHER+LOW else (42 if tick==10 else 14)
        x,y = i%3*720,108+i//3*595
        floor = y+496
        def project(v):
            return x+264+8*v[2],floor-8*v[1]

        def line(color,a,b,w):
            ax,ay = a
            bx,by = b
            d = max(.001,dist(a,b))
            dx,dy = w*(ay-by)/d,w*(bx-ax)/d
            poly(color,(ax+dx,ay+dy),(bx+dx,by+dy),(bx-dx,by-dy),(ax-dx,ay-dy))

        def bar(color,a,b,width):
            line(color,project(a),project(b),4*width)

        def joint(v,color,size):
            a,b = project(v)
            box(color,a-size*.4,b-size*.4,size*.8,size*.8)

        box(GUIDE,x,y,2,595)
        box(GUIDE,x,y,720,2)
        label(x+20,y+34,f"T{tick:02}",21,HOT,1)
        label(x+82,y+34,title,23,INK,1)
        label(x+439,y+34,f"Hip {height:g} px   /   Lean {lean:+}°",17,DARK,1)
        for h in (16,32,48):
            if not roof or h == 16:
                box(GUIDE,x+14,floor-8*h,692,1)
        box(INK,x+14,floor,692,3)
        rear = arms[0][-1]
        def at(d,w=0):
            return add(add(rear,axis,d-socket),face,w)
        def plan(v):
            return x+343+2.8*v[2],y+136-2.8*v[0]
        def guide(view):
            # Curves through the drawn centres. The catch and miss branch at contact.
            for j in range(1,len(keys)):
                start = 6 if not roof and j==8 else j-1
                a,b = view(centres[start]),view(centres[j])
                control = ((a[0]+b[0])/2,(a[1]+b[1])/2)
                if not roof and j in (3,4,5,6):
                    z,h = {3:(17,15),4:(18,41),5:(13,47),6:(40,34)}[j]
                    control = project((0,h,z))
                prev = a
                for m in range(1,31):
                    t = m/30
                    pos = tuple((1-t)**2*u+2*(1-t)*t*v+t*t*w for u,v,w in zip(a,control,b))
                    active = j in ((5,6) if roof else (3,6)) and m>=14
                    color = HOT if active else ("617885" if j==i else "B4B9B7")
                    line(color,prev,pos,1.8 if active else 1)
                    if m==20:
                        dx,dy = [(b-a)/max(.01,dist(prev,pos)) for a,b in zip(prev,pos)]
                        px,py = pos
                        poly(color,(px+7*dx,py+7*dy),(px-4*dx+5*dy,py-4*dy-5*dx),
                             (px-4*dx-5*dy,py-4*dy+5*dx))
                    prev = pos

        guide(project)
        if roof:
            box(DARK,x+14,floor-268,692,12)
            label(x+20,y+74,"ABOVE",16,DARK,1)
            label(x+20,y+99,"32 px clear",16,DARK)
            guide(plan)
            box(STEEL,x+332,y+125,22,22)
            box(LIGHT,x+396,y+153,21,15)
            line(WOOD,plan(at(0)),plan(at(28)),4)
            if key in LOW:
                iron(lambda d,w:plan(at(d,w)))
            else:
                line(INK,plan(at(28)),plan(at(40)),14)
            for hand in arms:
                a,b = plan(hand[-1])
                box(FACE,a-6,b-6,12,12)
            box(LIGHT,x+416,floor-145,62,145)
            box(PAPER,x+426,floor-134,42,45)
            box(LIGHT,x+436,floor-124,22,25)
        else:
            pad = GUIDE if tick==25 else LIGHT
            box(pad,x+520,floor-40,120,40)
            box(PAPER,x+532,floor-31,96,22)
            box(pad,x+542,floor-25,76,10)
        def figure(hips,neck,arms,legs,axis,face,key,socket,support,yaw):
            rear = arms[0][-1]
            def at(d,w=0):
                return add(add(rear,axis,d-socket),face,w)
            body_start = len(commands)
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
            box(INK,a-32,b-64,64,64)
            box(STEEL,a-29,b-61,58,58)
            box(INK,a-5,b-43,37,12)
            box(PAPER,a+15,b-40,14,5)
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
            corners = [at(d,w) for d in (28,40) for w in (-14,14)]
            low,high = min(v[1] for v in corners),max(v[1] for v in corners)
            notes.check(low >= -.001 and (not roof or high <= ROOF+.001), "outside floor or roof", tick, low, high)
            # Broad side when upright. When rolled flat the banded cheek is eight high.
            bar(INK,at(0),at(29),2.4)
            bar(WOOD,at(0),at(29),1.6)
            for d in (1,2,24,25,26):
                bar(FACE,at(d),at(d+.4),2.1)
            for hand in arms:
                joint(hand[-1],INK,36)
                joint(hand[-1],PAPER,26)
                joint(hand[-1],WOOD,10)
            cheek_start = len(commands)
            if key in LOW:
                left,right = min(project(v)[0] for v in corners),max(project(v)[0] for v in corners)
                mid = project(at(34))[1]
                box(INK,left,mid-32,right-left,64)
                box("465062",left+3,mid-29,right-left-6,58)
                for s in (0,1):
                    edge = left if s==0 else right-12
                    box(HOT,edge,mid-28,12,56)
                    box(FACE,edge+(-8 if s else 16),mid-29,5,58)
                for v in (.24,.76):
                    box("BF8746",left+(right-left)*v-3,mid-30,6,60)
                joint(at(34),INK,30)
                joint(at(34),FACE,14)
                if at(34)[0] > 0:
                    cheek = commands[cheek_start:]
                    del commands[cheek_start:]
                    commands[body_start:body_start] = cheek
            else:
                iron(lambda d,w:project(at(d,w)))

        figure(*poses[i],key,socket,support,yaw)
        if tick == 25:
            # An inset at half scale shows the recovery after the miss.
            start = len(commands)
            figure(*pose(FREE),FREE,6,"R",42)
            inset = commands[start:]
            del commands[start:]
            label(x+24,y+73,"T34   Pry loose",18,INK,1)
            label(x+24,y+98,"Hip 10 px   /   Lean -14°",15,DARK)
            box(INK,x+20,y+245,240,2)
            for item in inset:
                color,_,*points = item.split()
                coords = [map(int,pt.split(",")) for pt in points]
                poly(color,*((x+88+(u-x-264)*.48,y+245+(v-floor)*.48) for u,v in coords))
        label(x+20,floor+33,("RIGHT" if support=="R" else "LEFT")+" LOADED",16,LOAD,1)
        label(x+205,floor+33,f"Hands {socket}  /  {socket+span} px from butt",16,DARK,1)
        label(x+20,floor+69,note,19)

    box(INK,0,1894,2160,286)
    label(30,1936,"SIZE TRIAL   /   16 px per block",22,PAPER,1)
    label(30,1971,"Butt to crown  ×  face to face",18,LIGHT)
    for j,(length,width) in enumerate(((32,24),(40,28),(48,32))):
        x = 505+275*j
        base = 2110
        box(STEEL,x-80,base-128,32,32)
        box(LIGHT,x-80,base-96,32,48)
        for offset in (-96,-48):
            box(STEEL,x+offset,base-96,16,48)
        for offset in (-80,-62):
            box(LIGHT,x+offset,base-48,14,48)
        box(WOOD,x+36,base-length*4,8,length*4)
        iron(lambda d,w:(x+40+w*4*width/28,base-d*4*length/40))
        box(LIGHT,x-100,base,215,2)
        label(x-100,2140,f"{length/16:g} × {width/16:g} blocks",18,PAPER,1)
        label(x-100,2164,f"{length} × {width} px",16,LIGHT)
    label(1360,1944,"OVERHEAD CLEARANCE",22,PAPER,1)
    label(1360,1985,"2 blocks   /   32 px      Roll flat and sweep.",20,LIGHT)
    label(1360,2024,"3 blocks   /   48 px      The turning corner catches.",20,LIGHT)
    label(1360,2063,"4 blocks   /   64 px      Clear for this drop.",20,FACE,1)
    label(1360,2115,"T18 reaches 55.6 px. Allow up to 58 px through the turn.",18,PAPER)
    label(1360,2147,"37.5 px beyond the lower fist, 14 px half-face, pivot at 17 px.",17,LIGHT)
    notes.save(path)
    subprocess.run(["java", "-Djava.awt.headless=true", str(painter), str(path)],
                   input="\n".join(commands), text=True, check=True)


if __name__ == "__main__":
    OUT.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        source = Path(folder)/"Sheet.java"
        source.write_text(PAINTER)
        sheet(OUT/"hammer-side.png",False,source)
        sheet(OUT/"hammer-roof.png",True,source)
