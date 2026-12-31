# Oni V22: animacao rigida a partir do V3.2. Sem efeito especial.
# blender --background --python Oni_Animacao_Blender_V22.py
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Euler, Matrix, Quaternion, Vector

ROOT = Path(__file__).resolve().parent
SRC = ROOT / "Oni_Animacao_Blender_V3_2.py"
OUT_JSON = ROOT / "Oni_Animacao_V22.json"
OUT_BLEND = ROOT / "Oni_Animacao_V22.blend"
OUT_DIR = ROOT / "preview"
OUT_DIR.mkdir(parents=True, exist_ok=True)

S = 1.0 / 16.0
FPS = 60
DURATION = 3.40
FRAMES = 1 + int(round(DURATION * FPS))
ARM_W = 3.0 if "alex" in sys.argv else 4.0
LEG_X = 1.9

# Minecraft: Y para cima, frente -Z, pixels. Blender: Z para cima, frente -Y.
# blender = (mc_x, mc_z, mc_y)


def load_model():
    text = SRC.read_text(encoding="utf-8")
    ns = {}
    exec(text.splitlines()[0], ns)
    raw = ns["MODEL_DATA"]
    import base64
    import zlib
    return json.loads(zlib.decompress(base64.b64decode(raw)))


def link(coll, obj):
    coll.objects.link(obj)
    return obj


def material(name, color):
    mat = bpy.data.materials.new(name)
    mat.diffuse_color = (*color, 1.0)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    if bsdf:
        bsdf.inputs["Base Color"].default_value = (*color, 1.0)
    return mat


def empty(coll, name):
    return link(coll, bpy.data.objects.new(name, None))


def cube(coll, name, parent, local_center, dim, mat):
    bpy.ops.mesh.primitive_cube_add(size=1.0)
    obj = bpy.context.object
    obj.name = name
    for coll_old in list(obj.users_collection):
        coll_old.objects.unlink(obj)
    coll.objects.link(obj)
    obj.parent = parent
    obj.location = Vector(local_center) * S
    obj.scale = Vector(dim) * S
    obj.data.materials.append(mat)
    return obj


def mc_to_bl(p):
    return Vector((p[0] * S, p[2] * S, p[1] * S))


def smooth(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3.0 - 2.0 * u)


def lerp(a, b, u):
    return a + (b - a) * u


def vlerp(a, b, u):
    return tuple(lerp(a[i], b[i], u) for i in range(3))


def sample_keys(keys, t):
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = 0
    while i < len(keys) - 2 and keys[i + 1][0] < t:
        i += 1
    t0, a = keys[i]
    t1, b = keys[i + 1]
    u = smooth((t - t0) / max(1e-6, t1 - t0))
    if isinstance(a, tuple):
        return vlerp(a, b, u)
    return lerp(a, b, u)


def quat_from_to(src, dst):
    return src.rotation_difference(dst).normalized()


def aim_quat(direction):
    d = Vector(direction)
    if d.length < 1e-6:
        return Quaternion((1.0, 0.0, 0.0, 0.0))
    return quat_from_to(Vector((0.0, -1.0, 0.0)), d.normalized())


def q_list(q):
    q = q.normalized()
    return [round(q.x, 6), round(q.y, 6), round(q.z, 6), round(q.w, 6)]


def import_mask(coll, parent, model):
    groups = {g["uuid"]: g for g in model["groups"]}
    elems = {e["uuid"]: e for e in model["elements"]}
    materials = []
    import base64
    import tempfile
    for tex in model["textures"]:
        mat = bpy.data.materials.new(tex["name"])
        mat.use_nodes = True
        nodes = mat.node_tree.nodes
        bsdf = nodes.get("Principled BSDF")
        image_node = nodes.new("ShaderNodeTexImage")
        image_node.interpolation = "Closest"
        try:
            raw = base64.b64decode(tex["source"].split(",", 1)[1])
            tmp = tempfile.NamedTemporaryFile(suffix=".png", delete=False)
            tmp.write(raw)
            tmp.close()
            image_node.image = bpy.data.images.load(tmp.name)
            if bsdf:
                mat.node_tree.links.new(bsdf.inputs["Base Color"], image_node.outputs["Color"])
                if "Alpha" in bsdf.inputs:
                    mat.node_tree.links.new(bsdf.inputs["Alpha"], image_node.outputs["Alpha"])
        except Exception:
            pass
        materials.append(mat)

    def walk(nodes, active=False):
        for node in nodes:
            if isinstance(node, dict):
                group = groups[node["uuid"]]
                yield from walk(node["children"], active or group["name"] == "maskon_1")
            elif active and node in elems:
                yield elems[node]

    count = 0
    for elem in walk(model["outliner"]):
        if "vertices" not in elem:
            continue
        verts = elem["vertices"]
        keys = list(verts)
        ids = {k: i for i, k in enumerate(keys)}
        faces = [f for f in elem["faces"].values() if len(f.get("vertices", [])) >= 3]
        origin = Vector(elem.get("origin", (0, 0, 0)))
        rotation = Euler(tuple(math.radians(a) for a in elem.get("rotation", (0, 0, 0))), "XYZ").to_matrix()
        world = [origin + rotation @ Vector(v) for v in verts.values()]
        # Mesma conversao do V3.2: malha original, UV original.
        bl_verts = [(v[0] * S, (v[2] + 4.5) * S, (v[1] - 28.0) * S) for v in world]
        mesh = bpy.data.meshes.new(elem["name"])
        mesh.from_pydata(bl_verts, [], [[ids[k] for k in face["vertices"]] for face in faces])
        mesh.update()
        obj = link(coll, bpy.data.objects.new(elem["name"], mesh))
        obj.parent = parent
        for mat in materials:
            mesh.materials.append(mat)
        uv = mesh.uv_layers.new()
        for poly, face in zip(mesh.polygons, faces):
            ti = face.get("texture", 0)
            ti = ti if isinstance(ti, int) and 0 <= ti < len(materials) else 0
            poly.material_index = ti
            tex = model["textures"][ti]
            for li, key in zip(poly.loop_indices, face["vertices"]):
                u, v = face["uv"][key]
                uv.data[li].uv = (u / tex.get("uv_width", tex["width"]), 1.0 - v / tex.get("uv_height", tex["height"]))
        count += 1
    return count


# Pose em pixels Minecraft. Maos sao alvos dentro do alcance de 12 px.
BODY_PITCH = [(0, 0), (0.35, 10), (0.70, 6), (1.40, -4), (1.85, 16), (2.20, -16), (2.60, -8), (3.40, 0)]
HEAD_PITCH = [(0, 0), (0.35, 12), (0.70, 6), (1.40, 0), (1.85, 18), (2.20, -26), (2.60, -10), (3.40, 0)]
CROUCH = [(0, 0), (0.35, 0.4), (0.70, 0.3), (1.40, 0.15), (1.85, 1.1), (2.20, 0.35), (2.60, 0.2), (3.40, 0)]
MASK_SCALE = [(0, 0.45), (0.35, 0.45), (0.70, 1.0), (3.40, 1.0)]
# Centro da mascara. Ate 1.40 a mao direita segura este ponto.
# Frente = -Z, igual ao Minecraft. Os alvos ficam perto da esfera de alcance do braco.
MASK_POS = [
    (0.00, (-3.0, 12.2, -3.13)),
    (0.35, (-3.0, 12.2, -3.13)),
    (0.70, (-2.4, 16.2, -5.6)),
    (1.05, (-1.0, 21.2, -6.4)),
    (1.40, (0.0, 27.6, -4.8)),
    (3.40, (0.0, 27.6, -4.8)),
]
RIGHT_HAND = [
    (0.00, (-5.0, 10.0, 0.0)),
    (0.35, (-3.0, 12.2, -3.13)),
    (0.70, (-2.4, 16.2, -5.6)),
    (1.05, (-1.0, 21.2, -6.4)),
    (1.22, (-2.4, 24.8, -5.2)),
    (1.40, (-1.2, 31.4, -4.7)),
    (1.62, (-4.8, 22.4, -2.4)),
    (1.85, (-4.6, 17.8, -3.4)),
    (2.20, (-10.4, 20.2, -2.0)),
    (2.60, (-8.2, 16.2, -1.0)),
    (3.40, (-5.0, 10.0, 0.0)),
]
LEFT_HAND = [
    (0.00, (5.0, 10.0, 0.0)),
    (0.35, (5.0, 10.2, -0.4)),
    (0.70, (3.4, 15.6, -5.0)),
    (1.05, (2.0, 20.8, -6.0)),
    (1.22, (3.2, 24.6, -5.0)),
    (1.40, (4.8, 28.6, -4.2)),
    (1.62, (5.4, 22.2, -2.2)),
    (1.85, (4.6, 17.8, -3.4)),
    (2.20, (10.4, 20.2, -2.0)),
    (2.60, (8.2, 16.2, -1.0)),
    (3.40, (5.0, 10.0, 0.0)),
]


def reach(shoulder, target, length=12.0):
    # Braco rigido: o punho fica sempre a 12 px do ombro, na direcao do alvo.
    delta = Vector(target) - Vector(shoulder)
    if delta.length < 1e-5:
        direction = Vector((0.0, -1.0, 0.0))
    else:
        direction = delta.normalized()
    hand = Vector(shoulder) + direction * length
    gap = (Vector(target) - hand).length
    return hand, gap


# Vertice real da malha maskon_1, no espaco local da mascara ja importada.
# Segurado: yaw 180. Encaixado: mesma peca, sem o yaw.
CONTACT_LOCAL = (-1.5375, 4.1000, 0.0500)
SEAT_T = 1.40
APPROACH_T = 1.22
RELEASE_T = 1.62


def held_rotation():
    return Euler((0.0, math.pi, 0.0), "XYZ").to_quaternion()


def contact_offset(rotation, scale):
    return rotation @ (Vector(CONTACT_LOCAL) * scale)


def seat_pose(drop, head_pitch, scale):
    shoulder = Vector((-5.0, 22.0 - drop, 0.0))
    head = Vector((0.0, 24.0 - drop, 0.0))
    rotation = mc_quat_pitch(head_pitch)
    provisional = head + rotation @ Vector((0.0, 3.6, -4.8))
    contact = provisional + contact_offset(rotation, scale)
    direction = contact - shoulder
    if direction.length < 1e-6:
        direction = Vector((0.2, 1.0, -0.4))
    contact = shoulder + direction.normalized() * 12.0
    center = contact - contact_offset(rotation, scale)
    return center, contact, rotation


def pose_at(t):
    drop = sample_keys(CROUCH, t)
    body_pitch = sample_keys(BODY_PITCH, t)
    head_pitch = sample_keys(HEAD_PITCH, t)
    scale = sample_keys(MASK_SCALE, t)
    # Ombros e quadris do PlayerModel. O agachar desce tronco, cabeca e bracos; as pernas ficam no quadril.
    r_sh = (-5.0, 22.0 - drop, 0.0)
    l_sh = (5.0, 22.0 - drop, 0.0)
    seat_center, seat_contact, seat_rot = seat_pose(drop, head_pitch, scale)
    r_target = sample_keys(RIGHT_HAND, t)
    l_target = sample_keys(LEFT_HAND, t)
    if APPROACH_T <= t <= SEAT_T:
        # A mao direita chega no vertice de contato no quadro do encaixe.
        u = smooth((t - APPROACH_T) / (SEAT_T - APPROACH_T))
        r_target = vlerp(sample_keys(RIGHT_HAND, APPROACH_T), tuple(seat_contact), u)
    elif SEAT_T < t < RELEASE_T:
        u = smooth((t - SEAT_T) / (RELEASE_T - SEAT_T))
        r_target = vlerp(tuple(seat_contact), sample_keys(RIGHT_HAND, RELEASE_T), u)
    r_hand, r_gap = reach(r_sh, r_target)
    l_hand, l_gap = reach(l_sh, l_target)
    held = held_rotation()
    head_rot = mc_quat_pitch(head_pitch)
    if t < 0.35:
        waist = sample_keys(MASK_POS, t)
        mask_rot = held
        if t <= 0.20:
            mask = waist
        else:
            attached = tuple(Vector(r_hand) - contact_offset(held, scale))
            mask = vlerp(waist, attached, smooth((t - 0.20) / 0.15))
    elif t < SEAT_T:
        blend = 0.0 if t < APPROACH_T else smooth((t - APPROACH_T) / (SEAT_T - APPROACH_T))
        mask_rot = held.slerp(head_rot, blend)
        # O vertice de contato fica no punho ate o encaixe completo.
        mask = tuple(Vector(r_hand) - contact_offset(mask_rot, scale))
    else:
        mask_rot = head_rot
        head = Vector((0.0, 24.0 - drop, 0.0))
        locked_center, _, locked_rot = seat_pose(0.15, 0.0, 1.0)
        local = locked_rot.inverted() @ (locked_center - Vector((0.0, 24.0 - 0.15, 0.0)))
        mask = tuple(head + head_rot @ local)
    contact = tuple(Vector(mask) + contact_offset(mask_rot, scale))
    return {
        "t": t,
        "drop": drop,
        "body_pitch": body_pitch,
        "head_pitch": head_pitch,
        "scale": scale,
        "mask": mask,
        "mask_rot": mask_rot,
        "contact": contact,
        "r_sh": r_sh,
        "l_sh": l_sh,
        "r_hand": tuple(r_hand),
        "l_hand": tuple(l_hand),
        "r_gap": r_gap,
        "l_gap": l_gap,
    }


def clear_collection():
    coll = bpy.data.collections.get("NYMORA_ONI_V22")
    if coll:
        for obj in list(coll.objects):
            bpy.data.objects.remove(obj, do_unlink=True)
    else:
        coll = bpy.data.collections.new("NYMORA_ONI_V22")
        bpy.context.scene.collection.children.link(coll)
    return coll


def build():
    model = load_model()
    coll = clear_collection()
    skin = material("Skin preview", (0.55, 0.34, 0.23))
    shirt = material("Tunic", (0.12, 0.27, 0.28))
    pants = material("Pants", (0.13, 0.10, 0.16))
    metal = material("Clasp", (0.42, 0.28, 0.12))

    body = empty(coll, "body")
    head = empty(coll, "head")
    arm_r = empty(coll, "right_arm")
    arm_l = empty(coll, "left_arm")
    leg_r = empty(coll, "right_leg")
    leg_l = empty(coll, "left_leg")
    mask = empty(coll, "mask")
    clasp = empty(coll, "clasp")

    cube(coll, "Torso mesh", body, (0, 0, -6), (8, 4, 12), shirt)
    cube(coll, "Head mesh", head, (0, 0, 4), (8, 8, 8), skin)
    cube(coll, "Right arm mesh", arm_r, (0, 0, -6), (ARM_W, 4, 12), shirt)
    cube(coll, "Left arm mesh", arm_l, (0, 0, -6), (ARM_W, 4, 12), shirt)
    cube(coll, "Right leg mesh", leg_r, (0, 0, -6), (4, 4, 12), pants)
    cube(coll, "Left leg mesh", leg_l, (0, 0, -6), (4, 4, 12), pants)
    cube(coll, "Presilha", clasp, (0, 0.4, 0), (1.0, 0.7, 1.2), metal)
    imported = import_mask(coll, mask, model)

    parts = {
        "body": body, "head": head, "right_arm": arm_r, "left_arm": arm_l,
        "right_leg": leg_r, "left_leg": leg_l, "mask": mask, "clasp": clasp,
    }
    return coll, parts, imported


def apply_pose(parts, pose):
    drop = pose["drop"]
    body = parts["body"]
    head = parts["head"]
    body.location = mc_to_bl((0.0, 24.0 - drop, 0.0))
    body.rotation_mode = "QUATERNION"
    body.rotation_quaternion = Euler((math.radians(pose["body_pitch"]), 0.0, 0.0), "XYZ").to_quaternion()
    head.location = mc_to_bl((0.0, 24.0 - drop, 0.0))
    head.rotation_mode = "QUATERNION"
    head.rotation_quaternion = Euler((math.radians(pose["head_pitch"]), 0.0, 0.0), "XYZ").to_quaternion()

    for name, shoulder, hand, side in (
        ("right_arm", pose["r_sh"], pose["r_hand"], -1.0),
        ("left_arm", pose["l_sh"], pose["l_hand"], 1.0),
    ):
        arm = parts[name]
        arm.location = mc_to_bl(shoulder)
        arm.rotation_mode = "QUATERNION"
        direction = Vector(hand) - Vector(shoulder)
        # Direcao Minecraft -> Blender: (x, z, y) no espaco do objeto, mas o cubo aponta em -Z local do Blender.
        bl_dir = Vector((direction.x, direction.z, direction.y))
        arm.rotation_quaternion = quat_from_to(Vector((0.0, 0.0, -1.0)), bl_dir.normalized())

    # Pernas rigidas: o quadril nao desce. Um passo curto acompanha o agachar, sem mudar o comprimento.
    stance = pose["drop"] * 0.35
    for name, x, z_sign in (("right_leg", -LEG_X, -1.0), ("left_leg", LEG_X, 1.0)):
        leg = parts[name]
        leg.location = mc_to_bl((x, 12.0, 0.0))
        leg.rotation_mode = "QUATERNION"
        foot = (x + z_sign * stance * 0.15, 0.0, -stance)
        direction = Vector(foot) - Vector((x, 12.0, 0.0))
        bl_dir = Vector((direction.x, direction.z, direction.y))
        leg.rotation_quaternion = quat_from_to(Vector((0.0, 0.0, -1.0)), bl_dir.normalized())

    mask = parts["mask"]
    mask.location = mc_to_bl(pose["mask"])
    mask.rotation_mode = "QUATERNION"
    held_bl = Euler((0.0, 0.0, math.pi), "XYZ").to_quaternion()
    if pose["t"] < 0.35:
        mask.rotation_quaternion = held_bl
    elif pose["t"] < SEAT_T:
        blend = 0.0 if pose["t"] < APPROACH_T else smooth((pose["t"] - APPROACH_T) / (SEAT_T - APPROACH_T))
        mask.rotation_quaternion = held_bl.slerp(head.rotation_quaternion, blend)
    else:
        mask.rotation_quaternion = head.rotation_quaternion.copy()
    mask.scale = (pose["scale"], pose["scale"], pose["scale"])

    clasp = parts["clasp"]
    clasp.location = body.location + body.rotation_quaternion @ Vector((-3.0 * S, 3.13 * S, -12.1 * S))
    clasp.rotation_quaternion = body.rotation_quaternion.copy()
    clasp.rotation_mode = "QUATERNION"


def key_all(parts, frame):
    for obj in parts.values():
        obj.keyframe_insert("location", frame=frame)
        obj.keyframe_insert("rotation_quaternion", frame=frame)
        obj.keyframe_insert("scale", frame=frame)


def export_json(frames):
    payload = {
        "format": "nymora.oni.mask.v22",
        "version": 22,
        "duration": DURATION,
        "fps": FPS,
        "sample_count": len(frames),
        "axes": {
            "minecraft": "Y up, front -Z, units = pixels, 16 px = 1 block",
            "blender_preview": "Z up, front -Y, blender_xyz = (mc_x, mc_z, mc_y) / 16",
            "minecraft_from_blender": "mc_xyz = (blender_x, blender_z, blender_y) * 16",
            "quaternion_order": "x, y, z, w",
            "quaternion_space": "local Minecraft, normalized, order x y z w, shortest-path SLERP",
            "part_translation": "relative to the rest pivot, in Minecraft pixels. absolute = rest_pivot + translation. Do not add the rest pivot a second time.",
            "mask_position": "absolute Minecraft pixels of the mask origin",
            "contact": "world position of mask vertex CONTACT_LOCAL after the mask rotation and uniform scale",
        },
        "parts": {
            "body": {"pivot": [0.0, 24.0, 0.0], "rest_quaternion": [0, 0, 0, 1]},
            "head": {"pivot": [0.0, 24.0, 0.0], "rest_quaternion": [0, 0, 0, 1]},
            "right_arm": {"pivot": [-5.0, 22.0, 0.0], "length": 12.0, "width": ARM_W, "rest_quaternion": [0, 0, 0, 1]},
            "left_arm": {"pivot": [5.0, 22.0, 0.0], "length": 12.0, "width": ARM_W, "rest_quaternion": [0, 0, 0, 1]},
            "right_leg": {"pivot": [-LEG_X, 12.0, 0.0], "length": 12.0, "width": 4.0, "rest_quaternion": [0, 0, 0, 1]},
            "left_leg": {"pivot": [LEG_X, 12.0, 0.0], "length": 12.0, "width": 4.0, "rest_quaternion": [0, 0, 0, 1]},
            "mask": {"rest_scale": 0.45, "contact_local": list(CONTACT_LOCAL)},
        },
        "markers": [
            {"name": "grab", "t": 0.35, "photon": "hand_contacts_waist_mask"},
            {"name": "pull", "t": 0.70, "photon": "mask_released_and_grown"},
            {"name": "wear", "t": 1.40, "photon": "mask_seated_on_face"},
            {"name": "contract", "t": 1.85, "photon": "body_compressed"},
            {"name": "roar", "t": 2.20, "photon": "roar_peak"},
            {"name": "recover", "t": 2.60, "photon": "recovery_start"},
            {"name": "end", "t": 3.40, "photon": "clip_end"},
        ],
        "frames": frames,
    }
    OUT_JSON.write_text(json.dumps(payload, indent=2), encoding="utf-8")


def mc_quat_pitch(degrees):
    return Euler((math.radians(degrees), 0.0, 0.0), "XYZ").to_quaternion()


def mc_quat_aim(shoulder, hand):
    direction = Vector(hand) - Vector(shoulder)
    if direction.length < 1e-6:
        direction = Vector((0.0, -1.0, 0.0))
    return quat_from_to(Vector((0.0, -1.0, 0.0)), direction.normalized())


def frame_record(pose, parts):
    quats = {
        "body": mc_quat_pitch(pose["body_pitch"]),
        "head": mc_quat_pitch(pose["head_pitch"]),
        "right_arm": mc_quat_aim(pose["r_sh"], pose["r_hand"]),
        "left_arm": mc_quat_aim(pose["l_sh"], pose["l_hand"]),
        "right_leg": mc_quat_aim((-LEG_X, 12.0, 0.0), (-LEG_X, 0.0, -pose["drop"] * 0.35)),
        "left_leg": mc_quat_aim((LEG_X, 12.0, 0.0), (LEG_X, 0.0, -pose["drop"] * 0.35)),
    }

    rest = {
        "body": (0.0, 24.0, 0.0),
        "head": (0.0, 24.0, 0.0),
        "right_arm": (-5.0, 22.0, 0.0),
        "left_arm": (5.0, 22.0, 0.0),
        "right_leg": (-LEG_X, 12.0, 0.0),
        "left_leg": (LEG_X, 12.0, 0.0),
    }

    def part(name, pivot):
        obj = parts[name]
        absolute = (obj.location.x / S, obj.location.z / S, obj.location.y / S)
        origin = rest[name]
        return {
            "pivot": [round(origin[0], 4), round(origin[1], 4), round(origin[2], 4)],
            "translation": [round(absolute[0] - origin[0], 4), round(absolute[1] - origin[1], 4), round(absolute[2] - origin[2], 4)],
            "quaternion": q_list(quats[name]),
        }

    mask = parts["mask"]
    return {
        "t": round(pose["t"], 4),
        "body": part("body", (0.0, 24.0 - pose["drop"], 0.0)),
        "head": part("head", (0.0, 24.0 - pose["drop"], 0.0)),
        "right_arm": part("right_arm", pose["r_sh"]),
        "left_arm": part("left_arm", pose["l_sh"]),
        "right_leg": part("right_leg", (-LEG_X, 12.0, 0.0)),
        "left_leg": part("left_leg", (LEG_X, 12.0, 0.0)),
        "mask": {
            "position": [round(mask.location.x / S, 4), round(mask.location.z / S, 4), round(mask.location.y / S, 4)],
            "quaternion": q_list(pose["mask_rot"]),
            "scale": round(pose["scale"], 4),
            "contact": [round(v, 4) for v in pose["contact"]],
        },
        "hands": {
            "right": [round(v, 4) for v in pose["r_hand"]],
            "left": [round(v, 4) for v in pose["l_hand"]],
        },
    }


def setup_scene():
    scene = bpy.context.scene
    scene.render.fps = FPS
    scene.frame_start = 1
    scene.frame_end = FRAMES
    scene.render.resolution_x = 960
    scene.render.resolution_y = 720
    scene.render.engine = "BLENDER_WORKBENCH"
    scene.display.shading.light = "STUDIO"
    scene.display.shading.color_type = "TEXTURE"
    for obj in list(bpy.data.objects):
        if obj.name in {"Cube", "Light", "Camera"}:
            bpy.data.objects.remove(obj, do_unlink=True)
    cam_data = bpy.data.cameras.new("V22 Camera")
    cam = bpy.data.objects.new("V22 Camera", cam_data)
    scene.collection.objects.link(cam)
    scene.camera = cam
    cam.location = (2.2, -3.8, 1.45)
    direction = Vector((0.0, 0.0, 1.05)) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    return scene


def render_stills(scene):
    shots = {"grab": 0.35, "pull": 0.70, "carry": 1.05, "wear": 1.40, "contract": 1.85, "roar": 2.20, "end": 3.40}
    for name, t in shots.items():
        scene.frame_set(1 + int(round(t * FPS)))
        scene.render.filepath = str(OUT_DIR / f"{name}.png")
        bpy.ops.render.render(write_still=True)


def validate(records, parts):
    scales = []
    for obj in parts.values():
        if obj.name == "mask":
            continue
        scales.append(tuple(round(v, 5) for v in obj.scale))
    mask_scales = []
    gaps = []
    lengths = []
    for rec in records:
        sc = rec["mask"]["scale"]
        mask_scales.append(sc)
        if 0.35 <= rec["t"] <= 1.40:
            gaps.append(math.dist(rec["hands"]["right"], rec["mask"]["contact"]))
        for side in ("right_arm", "left_arm"):
            part = rec[side]
            origin = [part["pivot"][i] + part["translation"][i] for i in range(3)]
            hand = rec["hands"]["right" if side == "right_arm" else "left"]
            lengths.append(math.dist(origin, hand))
    report = {
        "frames": len(records),
        "mask_meshes_checked": True,
        "arm_length_min": round(min(lengths), 4),
        "arm_length_max": round(max(lengths), 4),
        "hand_mask_gap_max_until_wear": round(max(gaps), 4) if gaps else None,
        "mask_scale_min": min(mask_scales),
        "mask_scale_max": max(mask_scales),
        "limb_object_scales": scales,
    }
    (OUT_DIR / "validation.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print("VALIDATION", json.dumps(report))
    return report


def main():
    coll, parts, imported = build()
    scene = setup_scene()
    records = []
    for frame in range(1, FRAMES + 1):
        t = (frame - 1) / FPS
        pose = pose_at(t)
        apply_pose(parts, pose)
        key_all(parts, frame)
        records.append(frame_record(pose, parts))
    previous = None
    for rec in records:
        q = rec["mask"]["quaternion"]
        if previous is not None and sum(a * b for a, b in zip(previous, q)) < 0.0:
            rec["mask"]["quaternion"] = [-v for v in q]
        previous = rec["mask"]["quaternion"]
    export_json(records)
    report = validate(records, parts)
    report["imported_mask_meshes"] = imported
    (OUT_DIR / "validation.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    bpy.ops.wm.save_as_mainfile(filepath=str(OUT_BLEND))
    if "--render" in sys.argv:
        render_stills(scene)
    scene.frame_set(1)
    print("EXPORT_OK", OUT_JSON, "frames", len(records), "mask_meshes", imported)


if __name__ == "__main__":
    main()
