"""Camera space throughout. One unit is a block, up is Y, the camera looks down -Z."""
import bpy
from math import radians, tan
from mathutils import Matrix, Vector
from kit.hammer import HAMMER, CENTER

scene = bpy.context.scene
materials = {}


def collection(name):
    c = bpy.data.collections.new(name)
    scene.collection.children.link(c)
    return c


def object_in(c, name, data=None, parent=None):
    o = bpy.data.objects.new(name, data)
    c.objects.link(o)
    o.parent = parent
    o.empty_display_size = .055
    return o


def boxes(c, name, parts, parent=None):
    vertices, faces, paints = [], [], []
    for centre, size, colour in parts:
        start = len(vertices)
        for i in range(8):
            vertices.append(tuple(x + (.5 if i & (1 << j) else -.5)*w
                                  for j, (x, w) in enumerate(zip(centre, size))))
        for q in ((0,2,3,1), (4,5,7,6), (0,1,5,4), (2,6,7,3), (0,4,6,2), (1,3,7,5)):
            faces.append([start+i for i in q])
            paints.append(colour)
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    palette = list(dict.fromkeys(paints))
    for colour in palette:
        if colour not in materials:
            m = materials[colour] = bpy.data.materials.new(colour)
            m.diffuse_color = (*(pow(v/255, 2.2) for v in bytes.fromhex(colour)), 1)
        mesh.materials.append(materials[colour])
    for face, colour in zip(mesh.polygons, paints):
        face.material_index = palette.index(colour)
    return object_in(c, name, mesh, parent)


def stage():
    bpy.ops.object.select_all(action='SELECT')
    bpy.ops.object.delete()
    c = collection('Range')
    cam = bpy.data.cameras.new('70 vertical')
    cam.sensor_fit = 'VERTICAL'
    cam.lens = cam.sensor_height / (2*tan(radians(35)))
    cam.clip_start = .05
    scene.camera = object_in(c, 'Eye', cam)
    r = scene.render
    r.engine = 'BLENDER_WORKBENCH'
    r.resolution_x, r.resolution_y, r.resolution_percentage = 960, 540, 100
    r.fps = 80
    scene.frame_start, scene.frame_end = 0, 336
    scene.view_settings.view_transform = 'Standard'
    scene.world.color = (.40, .58, .90)
    scene.display.render_aa = 'FXAA'
    for area in bpy.context.screen.areas:
        if area.type == 'VIEW_3D':
            view = area.spaces.active
            view.region_3d.view_perspective = 'CAMERA'
            view.overlay.show_overlays = False
            view.shading.color_type = 'MATERIAL'
            view.shading.background_type = 'WORLD'
    for sh in (scene.display.shading, view.shading):
        sh.light = 'STUDIO'
        sh.studio_light = 'paint.sl'
        sh.show_specular_highlight = False
    floor = [((0,-1.68,-16),(80,.1,40),'667069')]
    for i in range(-10,11):
        for j in range(22):
            floor.append(((i,-1.645,-j),(.99,.05,.99),('909599','9ba0a3')[(i+j)%2]))
    boxes(c, 'Metres', floor)
    # Stationary scale target at the trial capture distance.
    husk = [((0,28,0),(8,8,8),'80694b'), ((0,18,0),(8,12,4),'a98c60'),
            ((0,26,4.04),(4,1,.1),'483626'), ((0,29,4.04),(8,1,.1),'695236')]
    for side in (-1,1):
        husk.extend([((side*2,28,4.1),(2,1,.2),'211d19'),
                     ((side*2,6,0),(4,12,4),'493920'),
                     ((side*6,22,4),(4,4,12),'725f46'),
                     ((side*6,22,0),(4.04,4.04,4.05),'ab916c'),
                     ((side*2.5,17,2.1),(1,10,.2),'93744e'),
                     ((side*2,12.5,2.1),(2,1,.2),'5d482e')])
    target = boxes(c, 'Husk 2.99 m', husk)
    target.location = (0,-1.62,-2.99)
    target.scale = (.066,)*3


REACH = .425


def rig(name, reach=REACH, rear_grip=None):
    c = collection(name)
    drum = object_in(c, name+' drum')
    drum['reach'] = reach
    head, shaft = [], []
    for a,b,w,d,paint,y in HAMMER.parts:
        if rear_grip is not None:
            # On the eye model the rear glove encloses the butt. Leave plain
            # wood between the gloves so the wide gold wrap cannot poke out.
            end = CENTER/HAMMER.length - rear_grip/.70
            if b <= end or (paint == 1 and a < 0 < b):
                continue
            a = max(a,end)
        z = (a+b)/2-CENTER/HAMMER.length
        (head if a >= HAMMER.head[0]/HAMMER.length else shaft).append(
            ((0,.70*y,.70*z),(.70*d,.70*w,.70*(b-a)),('82503f','eeac55','a5e9ff')[paint]))
    boxes(c, name+' cage', head, drum)
    boxes(c, name+' haft', shaft, drum)
    arms = []
    for side in ('R','L'):
        arm = object_in(c, name+' '+side, parent=drum)
        # OwnArm.of: local +Z points to the fist. 4x4 skin pixels, 2 past the grip.
        # Continue the sleeve to the off-camera root on the authored takes.
        sleeve = [(-6.6,-.16,'bd740e')]
        if name in ('Flow','Round three'):
            sleeve = [(-6.6,-.42,'381d23'),(-.42,-.16,'bd740e')]
        parts = [((0,0,(a+b)/2),(.2,.2,b-a),colour) for a,b,colour in
                 sleeve + [(-.16,-.1,'ed9c20'),(-.1,.1,'503425')]]
        boxes(c, arm.name+' skin', parts, arm)
        arms.append(arm)
    return drum, *arms


def basis(z, x):
    y = z.cross(x).normalized()
    return Matrix((y.cross(z), y, z)).transposed().to_quaternion()


def pose(row, reach=REACH):
    fist, blade, flat, right, other, left = map(Vector, row)
    q = basis(blade, flat)
    return (fist+reach*blade, q, q.inverted() @ (other-fist),
            right, left)


def key(objects, frame, p):
    drum, right, left = objects
    drum.location = p[0]
    right.location = (0,0,-drum['reach'])
    left.location = right.location+p[2]
    blade = p[1] @ Vector((0,0,1))
    arms = [p[1].inverted() @ basis(v.normalized(), v.cross(blade)) for v in p[3:]]
    for obj, q in zip(objects, (p[1], *arms)):
        obj.rotation_mode = 'QUATERNION'
        obj.rotation_quaternion = -q if obj.rotation_quaternion.dot(q)<0 else q
        for path in ('location','rotation_quaternion'):
            obj.keyframe_insert(path, frame=frame)


def linear(objects):
    for obj in objects:
        action = obj.animation_data.action
        action.name = obj.name
        for curve in action.fcurves:
            for k in curve.keyframe_points:
                k.interpolation = 'LINEAR'
