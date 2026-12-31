# Oni V22: reconstrucao da animacao corporal. Sem efeitos.
# Blender 5.3: blender --background --python Oni_Animacao_Blender_V22.py
import json
import math
import os
import sys
from pathlib import Path

import bpy
from mathutils import Euler, Matrix, Vector

ROOT = Path(__file__).resolve().parent
PROJ = ROOT.parents[1]
MODEL = PROJ / "modelos_bbmodel" / "oni" / "oni.bbmodel"
TEXDIR = ROOT / "tex"
OUT = ROOT / "preview"
OUT.mkdir(parents=True, exist_ok=True)

ARGS = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else []
SKIN = "alex" if "alex" in ARGS else "steve"
HELMET = "helmet" in ARGS
STILLS = "video" not in ARGS
SLIM = SKIN == "alex"
FPS = 30
DON = 3.40
OFF = 1.20
END = DON + OFF

HEAD_GROUPS = {"head", "ears1", "ears2", "horn1_r", "horn1_l", "horn2"}
WORN_GROUPS = {"maskon_1", "cordon_1", "dangle_laco_e_1", "dangle_laco_d_1"}
HIDDEN_VARIANTS = {"maskon_2", "cordon_2", "dangle_laco_e_2", "dangle_laco_d_2"}
BODY_GROUPS = {"necklace", "chain_juzu"}
WAIST_GROUPS = {"oni_waist_mount", "oni_waist_clasp", "maskoff_waist"}
SKIP_HELD = WORN_GROUPS | {"maskoff_waist"}


def argv_tag():
    return f"{SKIN}_{'helm' if HELMET else 'bare'}"


def bb_to_bl(x, y, z):
    return Vector((x, z, y))


def smooth(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3.0 - 2.0 * u)


def lerp(a, b, u):
    return a + (b - a) * u


def mixv(a, b, u):
    return a.lerp(b, u)


def key_ease(keys, t):
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = 0
    while i < len(keys) - 2 and keys[i + 1][0] < t:
        i += 1
    t0, v0 = keys[i]
    t1, v1 = keys[i + 1]
    return lerp(v0, v1, smooth((t - t0) / (t1 - t0)))


def key_ease_vec(keys, t):
    if t <= keys[0][0]:
        return Vector(keys[0][1])
    if t >= keys[-1][0]:
        return Vector(keys[-1][1])
    i = 0
    while i < len(keys) - 2 and keys[i + 1][0] < t:
        i += 1
    t0, v0 = keys[i]
    t1, v1 = keys[i + 1]
    return mixv(Vector(v0), Vector(v1), smooth((t - t0) / (t1 - t0)))


def clear_scene():
    bpy.ops.object.select_all(action="SELECT")
    bpy.ops.object.delete(use_global=False)
    for block in (bpy.data.meshes, bpy.data.materials, bpy.data.images, bpy.data.armatures, bpy.data.collections):
        for item in list(block):
            if item.users == 0:
                block.remove(item)


def link(obj, coll):
    coll.objects.link(obj)
    return obj


def parent_keep(obj, parent):
    bpy.context.view_layer.update()
    world = obj.matrix_world.copy()
    obj.parent = parent
    obj.matrix_parent_inverse.identity()
    obj.matrix_world = world
    bpy.context.view_layer.update()


def empty(name, coll, parent=None, loc=(0, 0, 0)):
    obj = link(bpy.data.objects.new(name, None), coll)
    obj.empty_display_size = 1.2
    obj.parent = parent
    obj.location = loc
    obj.rotation_mode = "XYZ"
    return obj


def image_mat(name, path, alpha=False):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    links = mat.node_tree.links
    bsdf = nodes.get("Principled BSDF")
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(str(path))
    tex.interpolation = "Closest"
    links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    if alpha:
        links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
        mat.blend_method = "CLIP"
        if hasattr(mat, "shadow_method"):
            mat.shadow_method = "CLIP"
    bsdf.inputs["Roughness"].default_value = 1.0
    if "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.0
    return mat


def solid_mat(name, color):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*color, 1)
    bsdf.inputs["Roughness"].default_value = 0.85
    return mat


# Minecraft 64x64 box UV, origin top-left. Faces: +X east, -X west, -Y front, +Y back, +Z up, -Z down.
def skin_cube(name, coll, parent, center, size, uv, mat, inflate=0.0):
    sx, sy, sz = (size[0] + inflate * 2, size[1] + inflate * 2, size[2] + inflate * 2)
    hx, hy, hz = sx / 2, sy / 2, sz / 2
    verts = [
        (-hx, -hy, -hz),
        (hx, -hy, -hz),
        (hx, hy, -hz),
        (-hx, hy, -hz),
        (-hx, -hy, hz),
        (hx, -hy, hz),
        (hx, hy, hz),
        (-hx, hy, hz),
    ]
    faces = [(0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7), (4, 5, 6, 7), (0, 3, 2, 1)]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    mesh.update()
    obj = link(bpy.data.objects.new(name, mesh), coll)
    obj.parent = parent
    obj.location = center
    mesh.materials.append(mat)
    uvlay = mesh.uv_layers.new()
    u, v, w, h, d = uv
    tw = th = 64.0
    rects = {
        0: (u + d, v + d, u + d + w, v + d + h),  # -Y front
        1: (u + d + w, v + d, u + d + w + d, v + d + h),  # +X
        2: (u + d + w + d, v + d, u + d + w + d + w, v + d + h),  # +Y back
        3: (u, v + d, u + d, v + d + h),  # -X
        4: (u + d, v, u + d + w, v + d),  # +Z top
        5: (u + d + w, v, u + d + w + w, v + d),  # -Z bottom
    }
    for poly, rect in zip(mesh.polygons, [rects[i] for i in range(6)]):
        u1, v1, u2, v2 = rect
        uv_corners = [
            (u1 / tw, 1 - v2 / th),
            (u2 / tw, 1 - v2 / th),
            (u2 / tw, 1 - v1 / th),
            (u1 / tw, 1 - v1 / th),
        ]
        # Match face winding: each face uses 4 loops.
        for li, uvco in zip(poly.loop_indices, uv_corners):
            uvlay.data[li].uv = uvco
    return obj


def extract_textures(data, dest):
    dest.mkdir(parents=True, exist_ok=True)
    paths = []
    import base64

    for i, tex in enumerate(data["textures"]):
        path = dest / f"{i}_{tex['name']}"
        src = tex.get("source", "")
        if src.startswith("data:"):
            path.write_bytes(base64.b64decode(src.split(",", 1)[1]))
        else:
            alt = MODEL.parent / tex["name"]
            path.write_bytes(alt.read_bytes() if alt.exists() else b"")
        paths.append(path)
    return paths


def import_bbmodel(data, coll, parents, tex_paths):
    groups = {g["uuid"]: g for g in data["groups"]}
    elements = {e["uuid"]: e for e in data["elements"]}
    mats = []
    for i, tex in enumerate(data["textures"]):
        mats.append(image_mat(f"bb_{tex['name']}", tex_paths[i], alpha=True))
    created = []

    def walk(nodes, active_groups):
        for node in nodes:
            if isinstance(node, dict):
                g = groups[node["uuid"]]
                walk(node.get("children", []), active_groups + [g["name"]])
            elif node in elements:
                created.append((elements[node], active_groups[-1] if active_groups else "root", active_groups))

    walk(data["outliner"], [])
    objects = {name: [] for name in ("head", "worn", "body", "waist", "stored")}
    for elem, group, chain in created:
        parent_key = "body"
        bucket = "body"
        names = set(chain)
        if names & HEAD_GROUPS:
            parent_key, bucket = "head", "head"
        if names & WORN_GROUPS:
            parent_key, bucket = "head", "worn"
        if names & HIDDEN_VARIANTS:
            obj = make_element(elem, coll, mats, data)
            obj.hide_render = True
            obj.hide_viewport = True
            objects.setdefault("hidden", []).append(obj)
            continue
        if names & WAIST_GROUPS:
            parent_key, bucket = "body", "waist"
        if "maskoff_waist" in names:
            bucket = "stored"
        if names & BODY_GROUPS:
            parent_key, bucket = "body", "body"
        obj = make_element(elem, coll, mats, data)
        parent_keep(obj, parents[parent_key])
        objects[bucket].append(obj)
        if bucket == "worn":
            held = obj.copy()
            held.data = obj.data.copy()
            held.name = obj.name + "_held"
            link(held, coll)
            held.parent = None
            held.matrix_world = obj.matrix_world.copy()
            parent_keep(held, parents["held"])
            objects.setdefault("held", []).append(held)
    return objects


def make_element(elem, coll, mats, data):
    if elem.get("type") == "mesh" or "vertices" in elem:
        return make_mesh(elem, coll, mats, data)
    return make_cube(elem, coll, mats, data)


def apply_elem_transform(obj, elem):
    origin = elem.get("origin", (0, 0, 0))
    rot = elem.get("rotation", (0, 0, 0))
    obj.location = bb_to_bl(*origin)
    obj.rotation_mode = "XYZ"
    # BB XYZ degrees -> Blender after axis swap (X, Z, Y) with Y sign from Z.
    obj.rotation_euler = Euler((math.radians(rot[0]), math.radians(rot[2]), math.radians(rot[1])), "XYZ")
    obj.location = bb_to_bl(*origin)


def make_mesh(elem, coll, mats, data):
    vs = elem["vertices"]
    keys = list(vs)
    ids = {k: i for i, k in enumerate(keys)}
    faces = [f for f in elem["faces"].values() if len(f.get("vertices", [])) >= 3]
    origin = Vector(elem.get("origin", (0, 0, 0)))
    rotation = Euler(tuple(math.radians(a) for a in elem.get("rotation", (0, 0, 0))), "XYZ").to_matrix()
    verts = []
    for v in vs.values():
        w = origin + rotation @ Vector(v)
        verts.append(tuple(bb_to_bl(*w) - bb_to_bl(*origin)))
    mesh = bpy.data.meshes.new(elem["name"])
    mesh.from_pydata(verts, [], [[ids[k] for k in f["vertices"]] for f in faces])
    mesh.update()
    obj = link(bpy.data.objects.new(elem["name"], mesh), coll)
    apply_elem_transform(obj, elem)
    uv = mesh.uv_layers.new()
    for poly, face in zip(mesh.polygons, faces):
        ti = face.get("texture", 0)
        ti = ti if isinstance(ti, int) and 0 <= ti < len(mats) else 0
        if ti >= len(mesh.materials):
            for m in mats:
                mesh.materials.append(m)
        poly.material_index = ti
        td = data["textures"][ti]
        uw = td.get("uv_width", td["width"])
        uh = td.get("uv_height", td["height"])
        for li, key in zip(poly.loop_indices, face["vertices"]):
            u, v = face["uv"][key]
            uv.data[li].uv = (u / uw, 1 - v / uh)
    return obj


def make_cube(elem, coll, mats, data):
    x0, y0, z0 = elem["from"]
    x1, y1, z1 = elem["to"]
    origin = Vector(elem.get("origin", ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)))
    corners = [
        (x0, y0, z0),
        (x1, y0, z0),
        (x1, y1, z0),
        (x0, y1, z0),
        (x0, y0, z1),
        (x1, y0, z1),
        (x1, y1, z1),
        (x0, y1, z1),
    ]
    rot = Euler(tuple(math.radians(a) for a in elem.get("rotation", (0, 0, 0))), "XYZ").to_matrix()
    verts = []
    for c in corners:
        w = origin + rot @ (Vector(c) - origin)
        verts.append(tuple(bb_to_bl(*w) - bb_to_bl(*origin)))
    # faces: -Y front uses BB north (-Z)
    faces = [(0, 1, 5, 4), (1, 2, 6, 5), (3, 0, 4, 7), (2, 3, 7, 6), (3, 2, 1, 0), (4, 5, 6, 7)]
    # remap to BB face names after axis: our verts are still in BB index order before conversion.
    # Rebuild verts already converted; keep same index order as BB cube corners with Y/Z swapped in bb_to_bl.
    mesh = bpy.data.meshes.new(elem["name"])
    # Face order matching UV assignment below: east, south, west, north, up, down in BB, converted.
    bb_faces = [
        ("east", [1, 5, 6, 2]),
        ("south", [5, 4, 7, 6]),
        ("west", [4, 0, 3, 7]),
        ("north", [0, 1, 2, 3]),
        ("up", [3, 2, 6, 7]),
        ("down", [0, 4, 5, 1]),
    ]
    mesh.from_pydata(verts, [], [f[1] for f in bb_faces])
    mesh.update()
    obj = link(bpy.data.objects.new(elem["name"], mesh), coll)
    apply_elem_transform(obj, elem)
    uv = mesh.uv_layers.new()
    used = []
    for poly, (fname, _) in zip(mesh.polygons, bb_faces):
        face = elem.get("faces", {}).get(fname, {})
        ti = face.get("texture")
        if ti is None:
            poly.material_index = 0
            continue
        ti = ti if isinstance(ti, int) and 0 <= ti < len(mats) else 0
        if not mesh.materials:
            for m in mats:
                mesh.materials.append(m)
        poly.material_index = ti
        td = data["textures"][ti]
        uw = td.get("uv_width", td["width"])
        uh = td.get("uv_height", td["height"])
        u1, v1, u2, v2 = face.get("uv", [0, 0, uw, uh])
        corners_uv = [(u1, v2), (u2, v2), (u2, v1), (u1, v1)]
        for li, (u, v) in zip(poly.loop_indices, corners_uv):
            uv.data[li].uv = (u / uw, 1 - v / uh)
        used.append(fname)
    if not mesh.materials:
        for m in mats:
            mesh.materials.append(m)
    return obj


def build_player(coll):
    skin_path = TEXDIR / f"{SKIN}.png"
    overlay_path = PROJ / "modelos_bbmodel" / "oni" / "oni.png"
    helm_path = TEXDIR / "helmet.png"
    skin = image_mat("skin", skin_path, alpha=True)
    overlay = image_mat("oni_overlay", overlay_path, alpha=True)
    helm = image_mat("helmet", helm_path, alpha=True)
    arm_w = 3.0 if SLIM else 4.0
    arm_x = 5.0 if not SLIM else 5.0
    root = empty("Root", coll)
    body = empty("Body", coll, root, (0, 0, 24))
    head = empty("Head", coll, body, (0, 0, 0))
    rarm = empty("RightArm", coll, body, (-arm_x, 0, -2))
    larm = empty("LeftArm", coll, body, (arm_x, 0, -2))
    rleg = empty("RightLeg", coll, root, (-1.9, 0, 12))
    lleg = empty("LeftLeg", coll, root, (1.9, 0, 12))
    held = empty("HeldMask", coll, root, (-0.26, -4.70, 26.98))
    # Body mesh hangs from neck pivot.
    skin_cube("Torso", coll, body, (0, 0, -6), (8, 4, 12), (16, 16, 8, 12, 4), skin)
    skin_cube("HeadMesh", coll, head, (0, 0, 4), (8, 8, 8), (0, 0, 8, 8, 8), skin)
    skin_cube("HeadOverlay", coll, head, (0, 0, 4), (8, 8, 8), (0, 0, 8, 8, 8), overlay, inflate=0.25)
    if HELMET:
        skin_cube("Helmet", coll, head, (0, 0, 4), (8, 8, 8), (32, 0, 8, 8, 8), helm, inflate=0.6)
    else:
        skin_cube("Hat", coll, head, (0, 0, 4), (8, 8, 8), (32, 0, 8, 8, 8), skin, inflate=0.5)
    skin_cube("RightArmMesh", coll, rarm, (0, 0, -6), (arm_w, 4, 12), (40, 16, arm_w, 12, 4), skin)
    skin_cube("LeftArmMesh", coll, larm, (0, 0, -6), (arm_w, 4, 12), (32, 48, arm_w, 12, 4), skin)
    skin_cube("RightLegMesh", coll, rleg, (0, 0, -6), (4, 4, 12), (0, 16, 4, 12, 4), skin)
    skin_cube("LeftLegMesh", coll, lleg, (0, 0, -6), (4, 4, 12), (16, 48, 4, 12, 4), skin)
    return {
        "root": root,
        "body": body,
        "head": head,
        "rarm": rarm,
        "larm": larm,
        "rleg": rleg,
        "lleg": lleg,
        "held": held,
    }


def set_visible(objs, on):
    for obj in objs:
        obj.hide_render = not on
        obj.hide_viewport = not on


def aim_arm(arm, target_world):
    shoulder = arm.matrix_world.translation
    direction = target_world - shoulder
    if direction.length < 0.001:
        return
    arm.rotation_mode = "QUATERNION"
    arm.rotation_quaternion = direction.to_track_quat("-Z", "Y")


def hand_of(arm, length=12.0):
    return arm.matrix_world @ Vector((0, 0, -length))


def don_targets(t):
    # Continuous acting curves. Times follow the V22 brief.
    clasp = Vector((-3.1, -2.6, 12.6))
    rest_r = Vector((-6.0, 0.2, 12.0))
    rest_l = Vector((6.0, 0.2, 12.0))
    grab = Vector((-3.4, -3.0, 12.2))
    chest = Vector((0.0, -9.4, 19.6))
    rise = Vector((0.0, -8.2, 25.0))
    face = Vector((0.0, -5.0, 28.0))
    lock_r = Vector((-6.6, -2.4, 27.0))
    lock_l = Vector((6.6, -2.4, 27.0))
    contract_r = Vector((-4.6, -4.8, 20.4))
    contract_l = Vector((4.6, -4.8, 20.4))
    roar_r = Vector((-11.4, -1.6, 20.2))
    roar_l = Vector((11.4, -1.6, 20.2))

    if t <= 0.35:
        u = smooth(t / 0.35)
        rh = mixv(rest_r, grab, u)
        lh = mixv(rest_l, rest_l + Vector((0.2, -0.6, 0.4)), u)
        mask = clasp
        scale = 0.45
        held = t > 0.30
    elif t <= 0.65:
        u = smooth((t - 0.35) / 0.30)
        rh = mixv(grab, chest + Vector((-3.4, -0.4, -0.2)), u)
        lh = mixv(rest_l, chest + Vector((3.4, -0.4, -0.2)), u)
        mask = mixv(clasp, chest, u)
        scale = 0.45
        held = True
    elif t <= 1.10:
        u = smooth((t - 0.65) / 0.45)
        rh = mixv(chest + Vector((-3.4, -0.4, -0.2)), rise + Vector((-3.8, -0.3, -0.2)), u)
        lh = mixv(chest + Vector((3.4, -0.4, -0.2)), rise + Vector((3.8, -0.3, -0.2)), u)
        mask = mixv(chest, rise, u)
        scale = lerp(0.45, 1.0, u)
        held = True
    elif t <= 1.50:
        u = smooth((t - 1.10) / 0.40)
        rh = mixv(rise + Vector((-3.8, -0.3, -0.2)), lock_r, u)
        lh = mixv(rise + Vector((3.8, -0.3, -0.2)), lock_l, u)
        mask = mixv(rise, face, u)
        scale = 1.0
        held = True
    elif t <= 1.85:
        u = smooth((t - 1.50) / 0.35)
        rh = mixv(lock_r, contract_r, u)
        lh = mixv(lock_l, contract_l, u)
        mask = face
        scale = 1.0
        held = False
    elif t <= 2.65:
        u = smooth((t - 1.85) / 0.18) if t < 2.03 else 1.0
        if t > 2.40:
            u = 1.0 - 0.25 * smooth((t - 2.40) / 0.25)
        rh = mixv(contract_r, roar_r, min(1.0, u))
        lh = mixv(contract_l, roar_l, min(1.0, u))
        mask = face
        scale = 1.0
        held = False
    else:
        u = smooth((t - 2.65) / 0.75)
        rh = mixv(roar_r, rest_r, u)
        lh = mixv(roar_l, rest_l, u)
        mask = face
        scale = 1.0
        held = False

    body_pitch = key_ease(
        [(0, 0), (0.18, 6), (0.35, 12), (0.65, 4), (1.10, -6), (1.50, 0), (1.68, 16), (1.85, -18), (2.20, -26), (2.65, -10), (3.40, 0)],
        t,
    )
    head_pitch = key_ease(
        [(0, 0), (0.18, 14), (0.35, 18), (0.65, 6), (1.10, -8), (1.50, 2), (1.68, 12), (1.85, -28), (2.20, -40), (2.65, -16), (3.40, 0)],
        t,
    )
    body_yaw = key_ease([(0, 0), (0.18, -10), (0.35, -14), (0.65, -4), (1.10, 0), (1.50, 0), (3.40, 0)], t)
    crouch = key_ease([(0, 0), (0.18, 0.4), (0.35, 1.3), (0.65, 0.7), (1.10, 0.2), (1.50, 0), (1.68, 2.1), (1.85, 0.4), (2.20, 0.2), (2.65, 0.5), (3.40, 0)], t)
    lean = key_ease([(0, 0), (0.18, -4), (0.35, -6), (0.65, -2), (1.50, 0), (1.85, 0), (3.40, 0)], t)
    stored = t < 0.32
    worn = t >= 1.50
    cord = t >= 1.42
    return {
        "rh": rh,
        "lh": lh,
        "mask": mask,
        "scale": scale,
        "held": held,
        "stored": stored,
        "worn": worn,
        "cord": cord,
        "body_pitch": body_pitch,
        "head_pitch": head_pitch,
        "body_yaw": body_yaw,
        "crouch": crouch,
        "lean": lean,
    }


def off_targets(t):
    rest_r = Vector((-6.0, 0.2, 12.0))
    rest_l = Vector((6.0, 0.2, 12.0))
    face = Vector((0.0, -5.0, 28.0))
    lift = Vector((0.0, -6.6, 25.2))
    chest = Vector((0.0, -9.4, 19.6))
    clasp = Vector((-3.1, -2.6, 12.6))
    if t <= 0.20:
        u = smooth(t / 0.20)
        rh = mixv(rest_r, Vector((-6.6, -2.4, 27.0)), u)
        lh = mixv(rest_l, Vector((6.6, -2.4, 27.0)), u)
        mask = face
        scale = 1.0
        held = t > 0.16
        worn = t < 0.18
        stored = False
    elif t <= 0.70:
        u = smooth((t - 0.20) / 0.50)
        rh = mixv(Vector((-6.6, -2.4, 27.0)), chest + Vector((-2.6, 0.2, -0.4)), u)
        lh = mixv(Vector((6.6, -2.4, 27.0)), chest + Vector((2.6, 0.2, -0.4)), u)
        mask = mixv(lift, chest, u)
        scale = lerp(1.0, 0.45, u)
        held = True
        worn = False
        stored = False
    elif t <= 1.12:
        u = smooth((t - 0.70) / 0.42)
        rh = mixv(chest + Vector((-2.6, 0.2, -0.4)), clasp, u)
        lh = mixv(chest + Vector((2.6, 0.2, -0.4)), rest_l, u)
        mask = mixv(chest, clasp, u)
        scale = 0.45
        held = True
        worn = False
        stored = t > 1.08
    else:
        u = smooth((t - 1.12) / 0.08)
        rh = mixv(clasp, rest_r, u)
        lh = rest_l
        mask = clasp
        scale = 0.45
        held = False
        worn = False
        stored = True
    body_pitch = key_ease([(0, 0), (0.20, 8), (0.70, 6), (1.12, 4), (1.20, 0)], t)
    head_pitch = key_ease([(0, 0), (0.20, 6), (0.70, 10), (1.12, 8), (1.20, 0)], t)
    return {
        "rh": rh,
        "lh": lh,
        "mask": mask,
        "scale": scale,
        "held": held,
        "stored": stored,
        "worn": worn,
        "cord": t < 0.22,
        "body_pitch": body_pitch,
        "head_pitch": head_pitch,
        "body_yaw": key_ease([(0, 0), (0.70, -8), (1.12, -6), (1.20, 0)], t),
        "crouch": key_ease([(0, 0), (0.20, 0.3), (0.70, 0.8), (1.12, 0.5), (1.20, 0)], t),
        "lean": key_ease([(0, 0), (0.70, -3), (1.20, 0)], t),
    }


def pose_at(rig, parts, t):
    p = don_targets(t) if t <= DON else off_targets(t - DON)
    body = rig["body"]
    head = rig["head"]
    body.location = Vector((0, 0, 24 - p["crouch"]))
    body.rotation_mode = "XYZ"
    # Negative pitch looks up / leans back on this -Y facing rig.
    body.rotation_euler = Euler((math.radians(p["body_pitch"]), math.radians(p["lean"]), math.radians(p["body_yaw"])), "XYZ")
    head.rotation_mode = "XYZ"
    head.rotation_euler = Euler((math.radians(p["head_pitch"] - p["body_pitch"] * 0.25), 0, math.radians(-p["body_yaw"] * 0.35)), "XYZ")
    # Legs stay planted: small opposing stance, no travel.
    stance = 4.0 + p["crouch"] * 1.4
    rig["rleg"].rotation_mode = "XYZ"
    rig["lleg"].rotation_mode = "XYZ"
    rig["rleg"].location = Vector((-1.9, 0, 12))
    rig["lleg"].location = Vector((1.9, 0, 12))
    rig["rleg"].rotation_euler = Euler((math.radians(p["crouch"] * 0.6), 0, math.radians(-stance * 0.04)), "XYZ")
    rig["lleg"].rotation_euler = Euler((math.radians(-p["crouch"] * 0.3), 0, math.radians(stance * 0.04)), "XYZ")
    bpy.context.view_layer.update()
    for leg in (rig["rleg"], rig["lleg"]):
        foot = leg.matrix_world @ Vector((0, 0, -12))
        leg.location.z += -foot.z
    aim_arm(rig["rarm"], p["rh"])
    aim_arm(rig["larm"], p["lh"])
    bpy.context.view_layer.update()
    held = rig["held"]
    held.location = p["mask"]
    held.rotation_mode = "XYZ"
    # Face rest of the original mask; keep that orientation while held.
    held.rotation_euler = Euler((0, 0, 0), "XYZ")
    held.scale = (p["scale"], p["scale"], p["scale"])
    set_visible(parts.get("held", []), p["held"])
    set_visible(parts.get("stored", []), p["stored"])
    set_visible(parts.get("worn", []), p["worn"] or p["cord"])
    # Cord groups live in worn bucket; hide mask faces until worn by toggling maskon only.
    for obj in parts.get("worn", []):
        name = obj.name.lower()
        is_cord = "cord" in name or "laco" in name
        is_mask = "mask" in name or "oni_mask" in name or name.startswith("held")
        if is_cord:
            obj.hide_render = obj.hide_viewport = not p["cord"]
        elif is_mask or True:
            if not is_cord:
                obj.hide_render = obj.hide_viewport = not p["worn"]
    return p


def setup_scene():
    scene = bpy.context.scene
    scene.render.fps = FPS
    scene.frame_start = 1
    scene.frame_end = int(round(END * FPS)) + 1
    scene.render.resolution_x = 960
    scene.render.resolution_y = 720
    scene.render.resolution_percentage = 100
    scene.render.film_transparent = False
    engines = {e.identifier for e in bpy.types.RenderSettings.bl_rna.properties["engine"].enum_items}
    if "BLENDER_EEVEE_NEXT" in engines:
        scene.render.engine = "BLENDER_EEVEE_NEXT"
    elif "BLENDER_EEVEE" in engines:
        scene.render.engine = "BLENDER_EEVEE"
    else:
        scene.render.engine = "CYCLES"
        scene.cycles.samples = 16
    world = bpy.data.worlds.new("World")
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.08, 0.08, 0.09, 1)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.6
    cam_data = bpy.data.cameras.new("Cam")
    cam = bpy.data.objects.new("Cam", cam_data)
    scene.collection.objects.link(cam)
    scene.camera = cam
    cam.location = (36, -74, 16)
    cam_data.lens = 40
    target = bpy.data.objects.new("CamTarget", None)
    scene.collection.objects.link(target)
    target.location = (0, 0, 16)
    track = cam.constraints.new("TRACK_TO")
    track.target = target
    track.track_axis = "TRACK_NEGATIVE_Z"
    track.up_axis = "UP_Y"
    sun = bpy.data.lights.new("Sun", "SUN")
    sun.energy = 3.2
    sun_o = bpy.data.objects.new("Sun", sun)
    scene.collection.objects.link(sun_o)
    sun_o.rotation_euler = Euler((math.radians(40), math.radians(15), math.radians(30)), "XYZ")
    fill = bpy.data.lights.new("Fill", "AREA")
    fill.energy = 250
    fill_o = bpy.data.objects.new("Fill", fill)
    scene.collection.objects.link(fill_o)
    fill_o.location = (-18, -20, 28)
    floor_m = solid_mat("floor", (0.12, 0.12, 0.13))
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, 0, 0))
    floor = bpy.context.object
    floor.name = "Floor"
    floor.data.materials.append(floor_m)
    return scene


def insert_keys(rig):
    for obj in rig.values():
        obj.keyframe_insert("location")
        if obj.rotation_mode == "QUATERNION":
            obj.keyframe_insert("rotation_quaternion")
        else:
            obj.keyframe_insert("rotation_euler")
        obj.keyframe_insert("scale")


def validate(samples):
    drift_r = max((Vector(s["foot_r"]) - Vector(samples[0]["foot_r"])).length for s in samples)
    drift_l = max((Vector(s["foot_l"]) - Vector(samples[0]["foot_l"])).length for s in samples)
    drift = max(drift_r, drift_l)
    scales = [s["scale"] for s in samples]
    uniform = all(abs(s["sx"] - s["sy"]) < 1e-5 and abs(s["sy"] - s["sz"]) < 1e-5 for s in samples)
    report = {
        "frames": len(samples),
        "duration": END,
        "fps": FPS,
        "foot_drift": drift,
        "uniform_mask_scale": uniform,
        "scale_min": min(scales),
        "scale_max": max(scales),
        "skin": SKIN,
        "helmet": HELMET,
    }
    (OUT / f"validate_{argv_tag()}.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    return report


def render_stills(scene, tag):
    shots = [
        (0.00, "00_inicio"),
        (0.35, "01_pegar"),
        (0.65, "02_retirar"),
        (1.10, "03_crescer"),
        (1.50, "04_encaixe"),
        (1.68, "05_contrair"),
        (2.20, "06_rugido"),
        (3.40, "07_fim_vestir"),
        (3.60, "08_tirar"),
        (4.10, "09_encolher"),
        (4.60, "10_guardar"),
    ]
    paths = []
    for t, name in shots:
        frame = int(round(t * FPS)) + 1
        scene.frame_set(frame)
        path = OUT / f"{tag}_{name}.png"
        scene.render.filepath = str(path)
        bpy.ops.render.render(write_still=True)
        paths.append(path)
    return paths


def render_video(scene, tag):
    seq = OUT / f"{tag}_seq"
    seq.mkdir(parents=True, exist_ok=True)
    scene.render.image_settings.file_format = "PNG"
    scene.render.filepath = str(seq / "frame_")
    bpy.ops.render.render(animation=True)


def main():
    clear_scene()
    coll = bpy.data.collections.new("NYMORA_ONI_V22")
    bpy.context.scene.collection.children.link(coll)
    data = json.loads(MODEL.read_text(encoding="utf-8"))
    tex_paths = extract_textures(data, ROOT / "tex" / "bb")
    rig = build_player(coll)
    parts = import_bbmodel(data, coll, rig, tex_paths)
    scene = setup_scene()
    samples = []
    for frame in range(scene.frame_start, scene.frame_end + 1):
        scene.frame_set(frame)
        t = (frame - 1) / FPS
        p = pose_at(rig, parts, t)
        insert_keys(rig)
        for obj in parts.get("held", []) + parts.get("stored", []) + parts.get("worn", []):
            obj.keyframe_insert("hide_render")
            obj.keyframe_insert("hide_viewport")
        samples.append(
            {
                "t": t,
                "foot_r": list(rig["rleg"].matrix_world @ Vector((0, 0, -12))),
                "foot_l": list(rig["lleg"].matrix_world @ Vector((0, 0, -12))),
                "scale": p["scale"],
                "sx": rig["held"].scale[0],
                "sy": rig["held"].scale[1],
                "sz": rig["held"].scale[2],
            }
        )
    report = validate(samples)
    blend = ROOT / f"Oni_Animacao_V22_{argv_tag()}.blend"
    bpy.ops.wm.save_as_mainfile(filepath=str(blend))
    tag = argv_tag()
    render_stills(scene, tag)
    if not STILLS:
        render_video(scene, tag)
    print("V22_OK", json.dumps(report))


if __name__ == "__main__":
    main()
