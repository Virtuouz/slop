"""Headless Blender study for test/bend_cut.py. See exchange.md."""
import json
from math import radians
from pathlib import Path
import sys

import bpy
from mathutils import Vector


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
    constraint.owner_space = constraint.target_space = 'LOCAL'
    constraint.mix_mode = 'AFTER'


def gltf(point):
    return point.x, point.z, -point.y


def preview(scene, folder):
    bpy.ops.object.camera_add(location=(-6, -3, 2.2))
    camera = scene.camera = bpy.context.object
    camera.rotation_euler = (Vector((0, 0, 1))-camera.location).to_track_quat('-Z', 'Y').to_euler()
    camera.data.type = 'ORTHO'
    camera.data.ortho_scale = 7.5
    bpy.ops.object.light_add(type='AREA', location=(-3, -2, 5))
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
    render.resolution_x, render.resolution_y = 1280, 720
    render.resolution_percentage = 100
    render.image_settings.file_format = 'PNG'
    render.filepath = str(folder/"frames"/"cut-")
    scene.frame_step = 2
    bpy.ops.render.render(animation=True)


def main():
    folder = Path(sys.argv[sys.argv.index("--")+1]).resolve()
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps, scene.render.fps_base = 80, 1
    bpy.ops.import_scene.gltf(filepath=str(folder/"fighter.gltf"))
    fighter = list(scene.objects)
    scene.frame_start, scene.frame_end = 0, 68*4
    # The middle folds first. Let the point keep dropping after the chest stops.
    follow(scene, scene.objects["waist"], [(0, 0), (32, -9), (45, 6), (51, 4), (68, 0)])
    follow(scene, scene.objects["wrist_r"], [(0, 0), (38, -12), (46, 0), (49, 11), (58, -4), (68, 0)])
    blade = scene.objects["blade_r"]
    # Imported local -Z becomes +Y. Read the length from the mesh.
    tip = Vector((0, max(v.co.y for v in blade.data.vertices), 0))
    probes = []
    for frame in range(scene.frame_end+1):
        scene.frame_set(frame)
        world = blade.evaluated_get(bpy.context.evaluated_depsgraph_get()).matrix_world
        probes.append((gltf(world.translation), gltf(world @ tip)))
    (folder/"probes.json").write_text(json.dumps(probes))
    scene.frame_set(0)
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
