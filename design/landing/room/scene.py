"""The room of the landing page, modelled inside Blender for Cycles. render.py builds and lights it.

In metres: x to the right, y away from the camera (the TV's wall is y = 0, so what stands in the room has y < 0),
z up from the floor. The room is seen only by the light of the TV, and in a second version also by a window in the
left wall. site/assets/js/room/space.js repeats the measures the page needs.

Usage: imported by render.py; it needs Blender's bpy.
"""
import math
import random

import bmesh
import bpy
from mathutils import Matrix, Vector, noise

CAMERA_DISTANCE = 7.0
CAMERA = (0.0, -CAMERA_DISTANCE, 1.44)
# The part of the TV's wall that the pictures show.
VIEW = dict(x0=-2.45, x1=2.65, z0=-0.65, z1=3.45)
# The screen: its centre, its size, and how far it stands from the wall.
TV = dict(cx=0.75, cz=0.992, w=2.0, h=2.0 * 9 / 16, y=-0.30)
CEILING = 2.40
RIGHT = 2.1
LEFT = -2.9
BACK = -8.2


def use_gpu(scene):
    """Renders on the first GPU Cycles offers, or on the processor when it offers none."""
    preferences = bpy.context.preferences.addons['cycles'].preferences
    chosen = None
    for kind in ('HIP', 'OPTIX', 'CUDA', 'ONEAPI', 'METAL'):
        try:
            preferences.compute_device_type = kind
        except TypeError:  # this build of Blender has no such kind
            continue
        preferences.get_devices()
        chosen = next((device for device in preferences.devices if device.type == kind), None)
        if chosen:
            break
    # One card only: a processor's own graphics, listed beside the card, would slow it down.
    for device in preferences.devices:
        device.use = device == chosen
    scene.cycles.device = 'GPU' if chosen else 'CPU'
    scene.cycles.denoising_use_gpu = chosen is not None
    print('bake: rendering on', chosen.name if chosen else 'the processor', flush=True)


def reset():
    """An empty scene with a black world, set up for Cycles."""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    use_gpu(scene)
    cycles = scene.cycles
    cycles.use_denoising = True
    cycles.denoiser = 'OPENIMAGEDENOISE'
    cycles.denoising_input_passes = 'RGB_ALBEDO_NORMAL'
    cycles.max_bounces = 10
    cycles.diffuse_bounces = 7
    cycles.glossy_bounces = 4
    cycles.transmission_bounces = 2
    cycles.caustics_reflective = False
    cycles.caustics_refractive = False
    cycles.sample_clamp_indirect = 0
    cycles.use_adaptive_sampling = False
    # The pictures hold light as it is: the page does the toning.
    scene.view_settings.view_transform = 'Raw'
    scene.render.use_persistent_data = True
    world = bpy.data.worlds.new('w')
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes['Background'].inputs[1].default_value = 0
    return scene


# Materials.

def material(name, color, roughness=0.6, specular=0.5, sheen=0, sheen_roughness=0.4, coat=0):
    """A Principled material. Returns it with its node tree and its shader node, for the ones that add texture."""
    made = bpy.data.materials.new(name)
    made.use_nodes = True
    tree = made.node_tree
    shader = tree.nodes['Principled BSDF']
    shader.inputs['Base Color'].default_value = (*color, 1)
    shader.inputs['Roughness'].default_value = roughness
    shader.inputs['Specular IOR Level'].default_value = specular
    shader.inputs['Sheen Weight'].default_value = sheen
    shader.inputs['Sheen Roughness'].default_value = sheen_roughness
    shader.inputs['Coat Weight'].default_value = coat
    return made, tree, shader


def bump(tree, shader, height, strength, distance):
    node = tree.nodes.new('ShaderNodeBump')
    node.inputs['Strength'].default_value = strength
    node.inputs['Distance'].default_value = distance
    tree.links.new(height, node.inputs['Height'])
    tree.links.new(node.outputs['Normal'], shader.inputs['Normal'])


def texture(tree, kind, scale=(1, 1, 1), rotation=(0, 0, 0), **inputs):
    """A procedural texture laid on the object's own coordinates, stretched by `scale` and turned by `rotation`."""
    coordinates = tree.nodes.new('ShaderNodeTexCoord')
    mapping = tree.nodes.new('ShaderNodeMapping')
    mapping.inputs['Scale'].default_value = scale
    mapping.inputs['Rotation'].default_value = rotation
    tree.links.new(coordinates.outputs['Object'], mapping.inputs['Vector'])
    node = tree.nodes.new(kind)
    tree.links.new(mapping.outputs['Vector'], node.inputs['Vector'])
    for name, value in inputs.items():
        node.inputs[name].default_value = value
    return node


def math_node(tree, operation, first, second):
    """A Math node of two values, each a number or another node's output. Returns its output."""
    node = tree.nodes.new('ShaderNodeMath')
    node.operation = operation
    for index, value in enumerate((first, second)):
        if isinstance(value, (int, float)):
            node.inputs[index].default_value = value
        else:
            tree.links.new(value, node.inputs[index])
    return node.outputs[0]


def plaster(name, color, relief=1.0):
    """Hand-finished lime plaster: wide trowel waves, short ridges, a little grain."""
    made, tree, shader = material(name, color, 0.85, 0.25)
    waves = texture(tree, 'ShaderNodeTexNoise', Scale=2.4, Detail=2, Roughness=0.45, Distortion=0.3).outputs[0]
    ridges = texture(tree, 'ShaderNodeTexNoise', scale=(1, 1, 1.35),
                     Scale=6.5, Detail=3.5, Roughness=0.5, Distortion=0.12).outputs[0]
    flattened = tree.nodes.new('ShaderNodeMapRange')
    flattened.interpolation_type = 'SMOOTHERSTEP'
    flattened.inputs['From Min'].default_value = 0.40
    flattened.inputs['From Max'].default_value = 0.56
    tree.links.new(ridges, flattened.inputs['Value'])
    grain = texture(tree, 'ShaderNodeTexNoise', Scale=120, Detail=2, Roughness=0.5).outputs[0]
    broad = math_node(tree, 'MULTIPLY', waves, 0.42)
    fine = math_node(tree, 'ADD',
                     math_node(tree, 'MULTIPLY', flattened.outputs[0], 0.085),
                     math_node(tree, 'MULTIPLY', grain, 0.018))
    height = math_node(tree, 'ADD', broad, fine)
    bump(tree, shader, height, 0.62 * relief, 0.05)
    # The pigment is a little uneven, as lime is.
    mix = tree.nodes.new('ShaderNodeMix')
    mix.data_type = 'RGBA'
    mix.inputs[6].default_value = (*[channel * 0.82 for channel in color], 1)
    mix.inputs[7].default_value = (*[min(1, channel * 1.14) for channel in color], 1)
    tree.links.new(ridges, mix.inputs[0])
    tree.links.new(mix.outputs[2], shader.inputs['Base Color'])
    return made


def oak():
    """Boards running away from the camera, with grain that changes both their colour and their shine."""
    made, tree, shader = material('oak', (0.2, 0.11, 0.06), 0.34, 0.5)
    boards = texture(tree, 'ShaderNodeTexBrick', rotation=(0, 0, math.pi / 2), Scale=1)
    boards.offset = 0.37
    boards.inputs['Brick Width'].default_value = 2.3
    boards.inputs['Row Height'].default_value = 0.15
    boards.inputs['Mortar Size'].default_value = 0.0018
    boards.inputs['Mortar Smooth'].default_value = 0.3
    boards.inputs['Bias'].default_value = 0
    boards.inputs['Color1'].default_value = (0.26, 0.145, 0.078, 1)
    boards.inputs['Color2'].default_value = (0.15, 0.078, 0.04, 1)
    boards.inputs['Mortar'].default_value = (0.02, 0.01, 0.006, 1)
    grain = texture(tree, 'ShaderNodeTexNoise', scale=(60, 2.4, 1),
                    Scale=1, Detail=6, Roughness=0.65, Distortion=0.4).outputs[0]
    mix = tree.nodes.new('ShaderNodeMix')
    mix.data_type = 'RGBA'
    mix.blend_type = 'MULTIPLY'
    mix.inputs[0].default_value = 0.75
    ramp = tree.nodes.new('ShaderNodeValToRGB')
    dark, light = ramp.color_ramp.elements
    dark.position = 0.3
    dark.color = (0.42, 0.36, 0.32, 1)
    light.position = 0.7
    light.color = (1.1, 1.08, 1.05, 1)
    tree.links.new(grain, ramp.inputs[0])
    tree.links.new(boards.outputs['Color'], mix.inputs[6])
    tree.links.new(ramp.outputs[0], mix.inputs[7])
    tree.links.new(mix.outputs[2], shader.inputs['Base Color'])
    wide = texture(tree, 'ShaderNodeTexNoise', scale=(3, 0.5, 1), Scale=2, Detail=2).outputs[0]
    joints = math_node(tree, 'MULTIPLY', boards.outputs['Fac'], -0.6)
    uneven = math_node(tree, 'ADD',
                       math_node(tree, 'MULTIPLY', grain, 0.16),
                       math_node(tree, 'MULTIPLY', wide, 0.5))
    height = math_node(tree, 'ADD', joints, uneven)
    bump(tree, shader, height, 0.35, 0.006)
    roughness = math_node(tree, 'ADD', math_node(tree, 'MULTIPLY', grain, 0.16), 0.22)
    tree.links.new(roughness, shader.inputs['Roughness'])
    return made


def wool(name, color, scale=130, relief=0.7, sheen=0.5):
    made, tree, shader = material(name, color, 0.95, 0.12, sheen, 0.35)
    knots = texture(tree, 'ShaderNodeTexVoronoi', Scale=scale).outputs[0]
    fibres = texture(tree, 'ShaderNodeTexNoise', Scale=scale * 0.35, Detail=5, Roughness=0.7).outputs[0]
    bump(tree, shader, math_node(tree, 'ADD', math_node(tree, 'MULTIPLY', knots, 0.5), fibres), relief, 0.006)
    return made


# Shapes.

def add(thing, surface=None, collection=None):
    (collection or bpy.context.scene.collection).objects.link(thing)
    if surface:
        thing.data.materials.append(surface)
    return thing


def move_to(thing, collection):
    """Takes an object made by bpy.ops out of where Blender put it."""
    for other in thing.users_collection:
        other.objects.unlink(thing)
    collection.objects.link(thing)


def smooth(mesh):
    for polygon in mesh.polygons:
        polygon.use_smooth = True


def box(name, low, high, surface, radius=0, segments=6, collection=None):
    """A box between two corners, its edges rounded when `radius` is given."""
    size = [upper - lower for lower, upper in zip(low, high)]
    centre = [(upper + lower) / 2 for lower, upper in zip(low, high)]
    shape = bmesh.new()
    bmesh.ops.create_cube(shape, size=1)
    for vertex in shape.verts:
        vertex.co = Vector((vertex.co[axis] * size[axis] for axis in range(3)))
    if radius:
        bmesh.ops.bevel(shape, geom=shape.edges[:] + shape.verts[:], offset=radius, segments=segments,
                        profile=0.5, affect='EDGES')
    mesh = bpy.data.meshes.new(name)
    shape.to_mesh(mesh)
    shape.free()
    thing = bpy.data.objects.new(name, mesh)
    thing.location = centre
    if radius:
        smooth(mesh)
    return add(thing, surface, collection)


def plane(name, corners, surface, collection=None):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(corners, [], [(0, 1, 2, 3)])
    return add(bpy.data.objects.new(name, mesh), surface, collection)


def grid_faces(across, down, first=0):
    """The faces of a grid of vertices stored row by row: `across` by `down` faces, from vertex `first`."""
    row = across + 1
    for j in range(down):
        for i in range(across):
            corner = first + j * row + i
            yield (corner, corner + 1, corner + row + 1, corner + row)


def pillow(name, centre, size, surface, seed, rotation, collection):
    """A stuffed cushion: a superellipse in front view, fat in the middle, with soft folds near its seams."""
    width, depth, height = size
    steps = 48
    puff = 2.6  # the higher, the squarer
    wrinkle = 0.012
    vertices = []
    for side in (1, -1):
        for j in range(steps + 1):
            for i in range(steps + 1):
                u = i / steps * 2 - 1
                v = j / steps * 2 - 1
                inner = (1 - abs(u) ** puff) * (1 - abs(v) ** puff)  # 0 on the seam
                thickness = max(0, inner) ** 0.42
                x = u * width / 2 * (1 - 0.035 * (v * v))
                z = v * height / 2 * (1 - 0.045 * (u * u)) - (0.02 * (1 - u * u) if v > 0 else 0)
                y = side * depth / 2 * thickness
                at = Vector((x * 5 + seed * 7.3, side * 3.1 + seed, z * 5))
                y += side * wrinkle * noise.fractal(at, 1, 2, 4) * min(1, inner * 4)
                z += 0.012 * noise.noise(Vector((x * 4 + seed * 3, 0, seed))) * abs(v)
                vertices.append((x, y, z))
    # The two halves are wound in opposite ways, so both face out.
    faces = [face[::-1] for face in grid_faces(steps, steps)]
    faces += list(grid_faces(steps, steps, (steps + 1) ** 2))
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    welded = bmesh.new()
    welded.from_mesh(mesh)
    bmesh.ops.remove_doubles(welded, verts=welded.verts, dist=0.0006)
    welded.to_mesh(mesh)
    welded.free()
    smooth(mesh)
    thing = bpy.data.objects.new(name, mesh)
    thing.location = centre
    thing.rotation_euler = rotation
    return add(thing, surface, collection)


def tube(name, points, start_radius, end_radius, surface, collection):
    curve = bpy.data.curves.new(name, 'CURVE')
    curve.dimensions = '3D'
    curve.bevel_depth = 1
    curve.bevel_resolution = 3
    line = curve.splines.new('POLY')
    line.points.add(len(points) - 1)
    for index, point in enumerate(points):
        line.points[index].co = (*point, 1)
        line.points[index].radius = start_radius + (end_radius - start_radius) * index / (len(points) - 1)
    return add(bpy.data.objects.new(name, curve), surface, collection)


def strelitzia(base, leaf_surface, stalk_surface, collection, seed=4, stalks=11, height=1.55):
    """Long stalks from the pot, each ending in a paddle that arches and folds along its midrib."""
    chance = random.Random(seed)
    for number in range(stalks):
        turn = number * 2.399 + chance.uniform(-0.3, 0.3)
        lean = chance.uniform(0.10, 0.42)
        stalk_height = height * chance.uniform(0.55, 1)
        length = chance.uniform(0.42, 0.66)
        width = length * chance.uniform(0.30, 0.38)
        outward = Vector((math.cos(turn), math.sin(turn), 0))

        points = []
        for i in range(13):
            t = i / 12
            rise = Vector((0, 0, stalk_height * (t - 0.08 * t * t)))
            points.append(Vector(base) + outward * (0.03 + lean * t ** 1.8 * stalk_height) + rise)
        tube(f'stalk{number}', points, 0.011, 0.0055, stalk_surface, collection)

        tip = points[-1]
        heading = (points[-1] - points[-2]).normalized()
        side = heading.cross(Vector((0, 0, 1)))
        side = side.normalized() if side.length > 0.01 else Vector((1, 0, 0))
        side = Matrix.Rotation(chance.uniform(-0.7, 0.7), 3, heading) @ side
        along, across = 26, 8  # steps down the leaf, and from the midrib to either edge
        droop = chance.uniform(0.25, 0.75)
        chance.uniform(0.35, 0.8)  # unused, but without this draw every later leaf would change
        spine = tip.copy()
        direction = heading.copy()
        vertices = []
        for i in range(along + 1):
            t = i / along
            half = width / 2 * (math.sin(math.pi * min(1, t ** 0.72)) ** 0.8) * (1 if i < along else 0) + 0.001
            normal = side.cross(direction).normalized()
            for j in range(-across, across + 1):
                q = j / across
                fold = -0.32 * abs(q) * half + 0.03 * math.sin(t * 9 + number) * q * q * half * 4 * 0.4
                ripple = normal * 0.006 * math.sin(q * 26 + t * 5)
                vertices.append(spine + side * q * half * 0.97 - normal * fold + ripple)
            spine = spine + direction * (length / along)
            direction = (direction + Vector((0, 0, -droop / along * 1.6)) + outward * 0.01).normalized()
        mesh = bpy.data.meshes.new(f'leaf{number}')
        mesh.from_pydata(vertices, [], list(grid_faces(2 * across, along)))
        smooth(mesh)
        add(bpy.data.objects.new(f'leaf{number}', mesh), leaf_surface, collection)


def throw_blanket(collection, surface, x0, x1, back_y, top, seed=3):
    """A wool throw held flat above the sofa's back, set up to fall as cloth. `freeze` lets it land."""
    steps = 70
    columns = int(steps * 0.7)
    width = x1 - x0
    length = 1.25
    chance = random.Random(seed)
    vertices = []
    for j in range(steps + 1):
        for i in range(columns + 1):
            u = i / (steps * 0.7)
            v = j / steps
            turn = 0.16
            x = (u - 0.5) * width
            y = (v - 0.5) * length
            creases = 0.035 * math.sin(u * 21 + v * 4) * (1 + 0.5 * math.sin(v * 5))
            vertices.append((x0 + width / 2 + x * math.cos(turn) - y * math.sin(turn),
                             back_y + 0.10 + x * math.sin(turn) + y * math.cos(turn),
                             top + 0.12 + creases + 0.006 * chance.random()))
    mesh = bpy.data.meshes.new('throw')
    mesh.from_pydata(vertices, [], list(grid_faces(columns, steps)))
    thing = add(bpy.data.objects.new('throw', mesh), surface, collection)
    smooth(mesh)
    cloth = thing.modifiers.new('cloth', 'CLOTH')
    settings = cloth.settings
    settings.quality = 8
    settings.mass = 0.35
    settings.tension_stiffness = 12
    settings.compression_stiffness = 12
    settings.shear_stiffness = 4
    settings.bending_stiffness = 0.06
    settings.air_damping = 1.5
    cloth.collision_settings.use_self_collision = True
    cloth.collision_settings.distance_min = 0.006
    cloth.collision_settings.self_distance_min = 0.006
    cloth.point_cache.frame_end = 70
    return thing


def freeze(thing, frame):
    """Runs the simulation up to `frame` and keeps the shape it has there, with some thickness."""
    scene = bpy.context.scene
    scene.frame_start = 1
    scene.frame_end = frame
    for current in range(1, frame + 1):
        scene.frame_set(current)
    mesh = bpy.data.meshes.new_from_object(thing.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    thing.modifiers.clear()
    thing.data = mesh
    thing.modifiers.new('t', 'SOLIDIFY').thickness = 0.007
    thing.modifiers.new('s', 'SUBSURF').render_levels = 1
    smooth(mesh)


def remote_control(collection, centre, yaw, surface):
    """The TV's remote: a rounded bar with one large button and four small ones."""
    body = box('remote', (-0.021, -0.078, -0.0085), (0.021, 0.078, 0.0085), surface, 0.008, 5, collection)
    body.location = centre
    body.rotation_euler = (0, 0, yaw)
    buttons = [(0, 0.036, 0.0145), (-0.009, 0.008, 0.0038), (0.009, 0.008, 0.0038),
               (-0.009, -0.008, 0.0038), (0.009, -0.008, 0.0038)]
    for x, y, radius in buttons:
        bpy.ops.mesh.primitive_cylinder_add(radius=radius, depth=0.0035, vertices=40, location=(0, 0, 0))
        button = bpy.context.object
        button.parent = body
        button.location = (x, y, 0.0088)
        button.data.materials.append(surface)
        edge = button.modifiers.new('b', 'BEVEL')
        edge.width = 0.0012
        edge.segments = 3
        move_to(button, collection)


# The room.

def build_walls(room, window):
    wall = plaster('wall', (0.50, 0.455, 0.41))
    white = plaster('ceiling', (0.50, 0.47, 0.43), 0.5)
    floor = oak()
    lacquer = material('lacquer', (0.03, 0.024, 0.021), 0.13, 0.7)[0]
    black = material('black', (0.004, 0.004, 0.004), 0.35, 0.3)[0]
    plane('front wall', [(LEFT, 0, 0), (RIGHT, 0, 0), (RIGHT, 0, CEILING), (LEFT, 0, CEILING)], wall, room)
    plane('right wall', [(RIGHT, 0, 0), (RIGHT, BACK, 0), (RIGHT, BACK, CEILING), (RIGHT, 0, CEILING)], wall, room)
    plane('back wall', [(RIGHT, BACK, 0), (LEFT, BACK, 0), (LEFT, BACK, CEILING), (RIGHT, BACK, CEILING)],
          wall, room)
    plane('floor', [(LEFT, BACK, 0), (RIGHT, BACK, 0), (RIGHT, 0, 0), (LEFT, 0, 0)], floor, room)
    plane('ceiling', [(LEFT, 0, CEILING), (RIGHT, 0, CEILING), (RIGHT, BACK, CEILING), (LEFT, BACK, CEILING)],
          white, room)
    frame = material('frame', (0.5, 0.47, 0.43), 0.5)[0]
    if window:  # the left wall has a tall window; the evening comes through it
        y0, y1, z0, z1 = -3.1, -1.2, 0.35, 2.15
        # The wall in four blocks round the opening: before it, after it, under it and over it.
        for start, end, bottom, top in ((BACK, y0, 0, CEILING), (y1, 0, 0, CEILING),
                                        (y0, y1, 0, z0), (y0, y1, z1, CEILING)):
            box('left', (LEFT - 0.22, start, bottom), (LEFT, end, top), wall, collection=room)
        # One upright and one crossbar.
        for start, end, bottom, top in ((-2.17, -2.13, z0, z1), (y0, y1, 1.52, 1.56)):
            box('bar', (LEFT - 0.14, start, bottom), (LEFT - 0.09, end, top), frame, collection=room)
    else:
        plane('left wall', [(LEFT, BACK, 0), (LEFT, 0, 0), (LEFT, 0, CEILING), (LEFT, BACK, CEILING)], wall, room)
    skirting = material('skirting', (0.30, 0.25, 0.21), 0.5)[0]
    box('skirt', (LEFT, -0.016, 0), (RIGHT, 0, 0.075), skirting, 0.003, 2, room)
    box('skirt r', (RIGHT - 0.016, BACK, 0), (RIGHT, 0, 0.075), skirting, 0.003, 2, room)
    return lacquer, black


def build_tv(room, lacquer, black):
    """The cabinet, which hangs off the floor, and the TV on it. The screen itself comes from `screen`."""
    box('cabinet', (-1.02, -0.62, 0.13), (1.88, 0.0, 0.40), lacquer, 0.006, 4, room)
    box('gap', (-0.055, -0.6215, 0.135), (-0.052, -0.46, 0.395), black, collection=room)
    box('gap', (0.912, -0.6215, 0.135), (0.915, -0.46, 0.395), black, collection=room)
    x0, x1 = TV['cx'] - TV['w'] / 2, TV['cx'] + TV['w'] / 2
    z0, z1 = TV['cz'] - TV['h'] / 2, TV['cz'] + TV['h'] / 2
    y = TV['y']
    box('tv', (x0 - 0.007, y + 0.002, z0 - 0.012), (x1 + 0.007, y + 0.045, z1 + 0.007), black, 0.003, 3, room)
    for x in (TV['cx'] - 0.62, TV['cx'] + 0.62):
        box('foot', (x - 0.012, y + 0.01, 0.40), (x + 0.012, y + 0.16, 0.409), black, 0.003, 2, room)
        box('leg', (x - 0.012, y + 0.005, 0.40), (x + 0.012, y + 0.035, z0), black, collection=room)


def build_sofa(front):
    """The sofa, seen from behind, with its cushions, the throw over its back and the remote on its arm."""
    cloth = wool('sofa', (0.085, 0.070, 0.062), 150, 0.8, 0.8)
    cushion = wool('cushion', (0.15, 0.12, 0.10), 170, 0.7, 0.8)
    knit = wool('throw', (0.30, 0.23, 0.18), 240, 0.8, 0.5)
    middle = 0.425
    width = 2.24
    rear = -3.20
    box('back', (middle - width / 2, rear, 0.14), (middle + width / 2, rear + 0.20, 0.665), cloth, 0.075, 8, front)
    for side in (-1, 1):
        x = middle + side * (width / 2 - 0.115)
        box('arm', (x - 0.115, rear + 0.02, 0.14), (x + 0.115, rear + 0.95, 0.52), cloth, 0.07, 8, front)
    box('base', (middle - width / 2 + 0.1, rear + 0.05, 0.14), (middle + width / 2 - 0.1, rear + 0.93, 0.30),
        cloth, 0.03, 4, front)
    box('seat', (middle - width / 2 + 0.23, rear + 0.18, 0.28), (middle + width / 2 - 0.23, rear + 0.96, 0.46),
        cloth, 0.06, 6, front)

    # Three cushions, each a little out of line with the others.
    cushion_width = (width - 0.46) / 3
    for i in range(3):
        centre = (middle - cushion_width + i * cushion_width,
                  rear + 0.285 + (0.012, -0.006, 0.01)[i],
                  0.555 + (0.0, 0.014, -0.008)[i])
        rotation = (-0.13 + (0.02, -0.03, 0.01)[i], (0.02, -0.015, 0.03)[i], (0.03, -0.02, 0.015)[i])
        pillow(f'cushion{i}', centre, (cushion_width * 1.02, 0.26, 0.46), cushion, i + 1, rotation, front)

    drop_throw(front, knit, middle, rear)
    black_plastic = material('remote', (0.012, 0.012, 0.013), 0.34, 0.5)[0]
    remote_control(front, (middle - width / 2 + 0.11, rear + 0.50, 0.532), 0.28, black_plastic)


def drop_throw(front, surface, middle, rear):
    """Lets the throw fall on the sofa, which collides with it only while it falls."""
    blanket = throw_blanket(front, surface, middle - 0.86, middle - 0.26, rear + 0.1, 0.82)
    for thing in front.objects:
        if thing.name.split('.')[0] in ('back', 'arm', 'base', 'seat') or thing.name.startswith('cushion'):
            thing.modifiers.new('c', 'COLLISION')
    for thing in list(front.objects):
        if thing.collision:
            thing.collision.thickness_outer = 0.006
    freeze(blanket, 70)
    for thing in list(front.objects):
        for modifier in list(thing.modifiers):
            if modifier.type == 'COLLISION':
                thing.modifiers.remove(modifier)


def build_plant(front):
    """The plant in its pot, between the sofa and the right wall."""
    clay = material('clay', (0.16, 0.09, 0.065), 0.55, 0.4)[0]
    leaf = material('leaf', (0.05, 0.09, 0.035), 0.38, 0.5)[0]
    stalk = material('stem', (0.06, 0.08, 0.035), 0.5)[0]
    base = (1.86, -2.05, 0.34)
    bpy.ops.mesh.primitive_cone_add(vertices=64, radius1=0.125, radius2=0.165, depth=0.34,
                                    location=(base[0], base[1], 0.17))
    pot = bpy.context.object
    move_to(pot, front)
    pot.data.materials.append(clay)
    strelitzia(base, leaf, stalk, front)


def build(window=False):
    """
    The whole room, in two collections: `room`, and `front` for what stands before it (sofa and plant), which the
    page draws as a layer of its own.
    """
    scene = reset()
    room = bpy.data.collections.new('room')
    front = bpy.data.collections.new('front')
    scene.collection.children.link(room)
    scene.collection.children.link(front)
    lacquer, black = build_walls(room, window)
    build_tv(room, lacquer, black)
    build_sofa(front)
    build_plant(front)


# The camera and the lights.

def camera(scene, width):
    """The visitor's eye at the door, showing VIEW in a picture `width` pixels wide."""
    lens = bpy.data.cameras.new('cam')
    thing = bpy.data.objects.new('cam', lens)
    scene.collection.objects.link(thing)
    scene.camera = thing
    thing.location = CAMERA
    thing.rotation_euler = (math.pi / 2, 0, 0)
    across = VIEW['x1'] - VIEW['x0']
    up = VIEW['z1'] - VIEW['z0']
    lens.sensor_fit = 'HORIZONTAL'
    lens.sensor_width = 36
    lens.lens = 36 * CAMERA_DISTANCE / across
    # The camera looks straight ahead and its picture is shifted, so upright lines stay upright.
    lens.shift_x = ((VIEW['x0'] + VIEW['x1']) / 2 - CAMERA[0]) / across
    lens.shift_y = ((VIEW['z0'] + VIEW['z1']) / 2 - CAMERA[2]) / across
    scene.render.resolution_x = width
    scene.render.resolution_y = round(width * up / across)
    scene.render.resolution_percentage = 100
    lens.dof.use_dof = True
    lens.dof.focus_distance = CAMERA_DISTANCE + TV['y']
    lens.dof.aperture_fstop = 2.2
    lens.dof.aperture_blades = 0


def screen(cell=None, grid=(16, 9), color=(1, 1, 1)):
    """
    The lit part of the TV: all of it, or one `cell` (column, row from the top) of a `grid`. The camera never sees
    it, since the page draws the picture itself.
    """
    width, height = TV['w'], TV['h']
    left, top = TV['cx'] - width / 2, TV['cz'] + height / 2
    if cell:
        column, row = cell
        width /= grid[0]
        height /= grid[1]
        left += column * width
        top -= row * height
    mesh = bpy.data.meshes.new('screen')
    mesh.from_pydata([(0, 0, -height), (width, 0, -height), (width, 0, 0), (0, 0, 0)], [], [(0, 1, 2, 3)])

    # Light leaves the front only: seen from behind, the screen is not there.
    surface = bpy.data.materials.new('screen')
    surface.use_nodes = True
    tree = surface.node_tree
    tree.nodes.clear()
    emission = tree.nodes.new('ShaderNodeEmission')
    output = tree.nodes.new('ShaderNodeOutputMaterial')
    emission.inputs[0].default_value = (*color, 1)
    geometry = tree.nodes.new('ShaderNodeNewGeometry')
    mix = tree.nodes.new('ShaderNodeMixShader')
    clear = tree.nodes.new('ShaderNodeBsdfTransparent')
    tree.links.new(geometry.outputs['Backfacing'], mix.inputs[0])
    tree.links.new(emission.outputs[0], mix.inputs[1])
    tree.links.new(clear.outputs[0], mix.inputs[2])
    tree.links.new(mix.outputs[0], output.inputs[0])
    surface.cycles.emission_sampling = 'FRONT'

    thing = bpy.data.objects.new('screen', mesh)
    thing.location = (left, TV['y'], top)
    add(thing, surface)
    thing.visible_camera = False
    return thing


def sky(scene):
    """The soft light of the evening, a bright field outside the window."""
    surface = bpy.data.materials.new('sky')
    surface.use_nodes = True
    tree = surface.node_tree
    tree.nodes.clear()
    emission = tree.nodes.new('ShaderNodeEmission')
    output = tree.nodes.new('ShaderNodeOutputMaterial')
    tree.links.new(emission.outputs[0], output.inputs[0])
    x = LEFT - 0.30
    plane('sky', [(x, -1.0, 2.4), (x, -3.3, 2.4), (x, -3.3, 0.1), (x, -1.0, 0.1)], surface)


def sun(scene):
    """A low light that draws the window on the wall; the page tints it as the moon."""
    light = bpy.data.lights.new('sun', 'SUN')
    light.energy = 10
    light.angle = math.radians(0.9)
    thing = bpy.data.objects.new('sun', light)
    scene.collection.objects.link(thing)
    thing.rotation_euler = Vector((2.0, 2.0, -0.30)).to_track_quat('-Z', 'Y').to_euler()
