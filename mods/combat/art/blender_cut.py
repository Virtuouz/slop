"""Headless Blender study for test/bend_cut.py. See exchange.md."""
import json
from math import cos, radians, sin
from pathlib import Path
import sys

import bpy
from mathutils import Quaternion, Vector


def follow(scene, joint, keys):
    """Add a local turn over the imported action. Leave the keyed drawing editable."""
    control = bpy.data.objects.new(joint.name+" follow", None)
    scene.collection.objects.link(control)
    for tick, angle in keys:
        control.rotation_euler.x = radians(angle)
        control.keyframe_insert(data_path="rotation_euler", index=0, frame=tick*4)
    action = control.animation_data.action
    if hasattr(action, "fcurves"):
        curves = action.fcurves
    else:
        slot = control.animation_data.action_slot
        curves = action.layers[0].strips[0].channelbag(slot).fcurves
    for curve in curves:
        for point in curve.keyframe_points:
            point.interpolation = 'BEZIER'
            point.handle_left_type = point.handle_right_type = 'AUTO_CLAMPED'
        curve.update()
    constraint = joint.constraints.new('COPY_ROTATION')
    constraint.target = control
    # In Blender 4.3.2 LOCAL on an unparented target gives an identity offset.
    constraint.owner_space = 'LOCAL'
    constraint.target_space = 'WORLD'
    constraint.mix_mode = 'AFTER'
    for tick, angle in keys:
        scene.frame_set(tick*4)
        expected = joint.rotation_quaternion @ Quaternion((1, 0, 0), radians(angle))
        actual = joint.matrix_local.to_quaternion()
        if abs(expected.dot(actual)) < .999999:
            raise ValueError(f"{joint.name} follow of {angle} degrees missing at tick {tick}")


def gltf(point):
    return point.x, point.z, -point.y


def measure(scene, folder, name):
    blade = scene.objects["blade_r"]
    length = max(v.co.y for v in blade.data.vertices)
    pixel = .9375/16
    probes = []
    for frame in range(scene.frame_end+1):
        scene.frame_set(frame)
        graph = bpy.context.evaluated_depsgraph_get()

        def point(joint, offset=(0, 0, 0)):
            world = scene.objects[joint].evaluated_get(graph).matrix_world
            return gltf(world @ Vector(offset))

        row = dict(grip=point("blade_r"), tip=point("blade_r", (0, length, 0)),
                   guard=point("blade_r", (0, .2*length, .215*length)), hips=point("hips"))
        for side, tag in (("right", "_r"), ("left", "_l")):
            wrist = "wrist"+tag
            row[side] = (point(wrist) if wrist in scene.objects else
                         point("elbow"+tag, (0, 0, -5*pixel)))
            for part, z in (("_toe", 2), ("_heel", -2)):
                row[side+part] = point("knee"+tag, (0, -z*pixel, -6*pixel))
        probes.append(row)
    (folder/name).write_text(json.dumps(probes))
    scene.frame_set(0)


def preview(scene, folder):
    # Match Preview.Camera after cropping the centre 360:272.
    side = "--side" in sys.argv
    angle, tilt, distance, zoom = (-radians(90), .088, 3.4, 4.3) if side else (.72, .15, 8, 4.95)
    target = Vector((0, 0, 15*.9375/16))
    direction = Vector((sin(angle)*cos(tilt), cos(angle)*cos(tilt), sin(tilt)))
    bpy.ops.object.camera_add(location=target+distance*direction)
    camera = scene.camera = bpy.context.object
    camera.rotation_euler = (-direction).to_track_quat('-Z', 'Y').to_euler()
    camera.data.sensor_fit = 'VERTICAL'
    camera.data.lens = camera.data.sensor_height*distance*zoom/(272*.9375/16)
    camera.data.shift_y = 15/272
    bpy.ops.object.light_add(type='AREA', location=(-3 if side else 3, 2, 5))
    light = bpy.context.object
    light.rotation_euler = (-light.location).to_track_quat('-Z', 'Y').to_euler()
    light.data.energy = 450
    light.data.shape = 'DISK'
    light.data.size = 4
    scene.world = bpy.data.worlds.new("Studio")
    scene.world.color = (.085, .105, .14)
    render = scene.render
    render.engine = 'CYCLES'
    scene.cycles.samples = 4
    scene.cycles.use_denoising = False
    scene.cycles.max_bounces = 1
    render.resolution_x, render.resolution_y = 1280, 720
    render.resolution_percentage = 100
    render.image_settings.file_format = 'PNG'
    render.filepath = str(folder/"frames"/"cut-")
    scene.frame_step = 2
    bpy.ops.render.render(animation=True)


def main():
    folder = Path(sys.argv[sys.argv.index("--")+1]).resolve()
    if (folder/"arch.blend").exists():
        raise FileExistsError(f"keep {folder}/arch.blend, export into a fresh directory")
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps, scene.render.fps_base = 80, 1
    bpy.ops.import_scene.gltf(filepath=str(folder/"fighter.gltf"))
    fighter = list(scene.objects)
    scene.frame_start, scene.frame_end = 0, 68*4
    measure(scene, folder, "import.json")
    # The middle folds first. Let the point keep dropping after the chest stops.
    follow(scene, scene.objects["waist"], [(0, 0), (32, -9), (45, 6), (51, 4), (68, 0)])
    follow(scene, scene.objects["wrist_r"], [(0, 0), (38, -12), (46, 0), (49, 11), (58, -4), (68, 0)])
    measure(scene, folder, "probes.json")
    actions = {o.name: o.animation_data.action.name for o in scene.objects
               if o.animation_data and o.animation_data.action}
    (folder/"actions.json").write_text(json.dumps(actions, indent=2))
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/"arch.blend"))
    bpy.ops.object.select_all(action='DESELECT')
    for obj in fighter:
        obj.select_set(True)
    export = bpy.ops.export_scene.gltf
    options = {}
    if "export_anim_scene_split_object" in export.get_rna_type().properties:
        options["export_anim_scene_split_object"] = False
    result = export(filepath=str(folder/"edited.gltf"), export_format='GLTF_SEPARATE',
                    use_selection=True, export_yup=True, export_animations=True,
                    export_animation_mode='SCENE', export_frame_range=True,
                    export_frame_step=1, export_force_sampling=True,
                    export_optimize_animation_size=False, **options)
    if 'FINISHED' not in result:
        raise RuntimeError("glTF export cancelled")
    preview(scene, folder)


if __name__ == "__main__":
    main()
