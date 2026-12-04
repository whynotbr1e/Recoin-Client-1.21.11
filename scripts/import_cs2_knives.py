import argparse
import hashlib
import json
import struct
from pathlib import Path

import numpy as np


MODELS = {
    'karambit': ('karambit', -1.7, 'karambit-vanilla'),
    'butterfly': ('up', -1.4, 'butterfly-knife-vanilla'),
    'm9': ('weapon', -1.8, 'm9-bayonet-vanilla'),
    'talon': ('talon', -1.5, 'talon-knife-vanilla'),
}
AXES = np.array([[0., -1., 0.], [-1., 0., 0.], [0., 0., -1.]])


def translation(value):
    matrix = np.eye(4)
    matrix[:3, 3] = value
    return matrix


def rotation(value):
    sx, sy, sz = np.sin(value)
    cx, cy, cz = np.cos(value)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    matrix = np.eye(4)
    matrix[:3, :3] = rz @ ry @ rx
    return matrix


def first_value(channel, fallback):
    if isinstance(channel, dict):
        channel = channel[min(channel, key=float)]
        if isinstance(channel, dict):
            channel = channel.get('post', channel.get('vector', channel.get('pre')))
    return np.array(channel if channel is not None else [fallback] * 3, dtype=float)


def idle_matrices(geometry, animation, pivots):
    result = {}
    bones = {bone['name']: bone for bone in geometry['bones']}

    def matrix(name):
        if name in result:
            return result[name]
        bone = bones[name]
        pose = animation.get(name, {})
        position = first_value(pose.get('position'), 0) * [-1, 1, 1]
        angles = (np.array(bone.get('rotation', [0, 0, 0]))
                  + first_value(pose.get('rotation'), 0)) * [-1, -1, 1]
        scale = np.eye(4)
        scale[0, 0], scale[1, 1], scale[2, 2] = first_value(pose.get('scale'), 1)
        pivot = pivots.get(name, np.array(bone.get('pivot', [0, 0, 0])) * [-1, 1, 1])
        local = translation(position) @ translation(pivot) @ rotation(np.radians(angles)) @ scale @ translation(-pivot)
        result[name] = (matrix(bone['parent']) if 'parent' in bone else np.eye(4)) @ local
        return result[name]

    for name in bones:
        matrix(name)
    return result


class Glb:
    def __init__(self, path):
        self.raw = path.read_bytes()
        length = struct.unpack_from('<I', self.raw, 12)[0]
        self.json = json.loads(self.raw[20:20 + length])
        self.binary = self.raw[28 + length:]

    def accessor(self, index):
        item = self.json['accessors'][index]
        view = self.json['bufferViews'][item['bufferView']]
        dtype = {5121: 'u1', 5123: '<u2', 5125: '<u4', 5126: '<f4'}[item['componentType']]
        columns = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}[item['type']]
        offset = view.get('byteOffset', 0) + item.get('byteOffset', 0)
        return np.ndarray((item['count'], columns), dtype=dtype, buffer=self.binary, offset=offset,
                          strides=(view.get('byteStride', np.dtype(dtype).itemsize * columns), np.dtype(dtype).itemsize)).copy()

    def image(self, index):
        image = self.json['images'][index]
        view = self.json['bufferViews'][image['bufferView']]
        offset = view.get('byteOffset', 0)
        return self.binary[offset:offset + view['byteLength']]


def import_model(name, source, resources):
    attachment, grip_z, slug = MODELS[name]
    glb = Glb(source / (name + '.glb'))
    primitive = glb.json['meshes'][0]['primitives'][0]
    attributes = primitive['attributes']
    positions = glb.accessor(attributes['POSITION'])
    normals = glb.accessor(attributes['NORMAL'])
    uv = glb.accessor(attributes['TEXCOORD_0'])
    indices = glb.accessor(primitive['indices']).ravel().reshape(-1, 3)
    weights = glb.accessor(attributes['WEIGHTS_0'])
    joints = glb.accessor(attributes['JOINTS_0'])[:, 0]
    assert np.allclose(weights[:, 0], 1), 'Expected rigid knife parts'
    geometry = json.loads((resources / 'cosmetics/knives' / (name + '.geo.json')).read_text())['minecraft:geometry'][0]
    animation = json.loads((resources / 'cosmetics/knives' / (name + '.anim.json')).read_text())['animations']['static_idle']['bones']
    offset = np.array([0., 9.5, -0.7 if name == 'butterfly' else 0.5])
    axes = AXES.copy()
    if name in ('karambit', 'talon'):
        axes[:, :2] *= -1
    part_bones = {int(joint): attachment for joint in np.unique(joints)}
    pivots = {}
    if name == 'butterfly':
        part_bones = {1: 'up', 3: 'blade2', 4: 'down', 5: 'down'}
        nodes = glb.json['nodes']
        node_world = {}

        def visit(index, parent):
            node = nodes[index]
            if 'matrix' in node:
                local = np.array(node['matrix']).reshape(4, 4).T
            else:
                local = translation(node.get('translation', [0, 0, 0]))
            node_world[node['name']] = parent @ local
            for child in node.get('children', []):
                visit(child, node_world[node['name']])

        visit(1, np.eye(4))
        for bone, joint in {'up': 'front', 'blade2': 'blade', 'down': 'rear'}.items():
            pivots[bone] = axes @ node_world[joint][:3, 3] + offset
    matrices = idle_matrices(geometry, animation, pivots)
    palm = (matrices['righthand_pos'] @ [-6., 19., 0., 1.])[:3]
    grip = axes @ [0., 0., grip_z] + offset
    actual = (matrices[attachment] @ [*grip, 1.])[:3]
    shared = 'butterfly' if name == 'butterfly' else attachment
    correction = np.linalg.solve(matrices[shared][:3, :3], palm - actual)
    offset += correction
    for bone in pivots:
        pivots[bone] += correction
    matrices = idle_matrices(geometry, animation, pivots)
    grip = axes @ [0., 0., grip_z] + offset
    error = np.linalg.norm((matrices[attachment] @ [*grip, 1.])[:3] - palm)
    assert error < 0.001, (name, 'grip mismatch', error)
    vertices = np.column_stack(((positions @ axes.T + offset) / 16., normals @ axes.T, uv)).astype('>f4')
    grouped = {}
    for triangle in indices:
        bone_names = {part_bones[int(joints[index])] for index in triangle}
        assert len(bone_names) == 1, 'Triangle crosses rigid knife joints'
        grouped.setdefault(bone_names.pop(), []).extend(triangle)
    mesh_path = resources / 'cosmetics/knives' / (name + '.mesh')
    with mesh_path.open('wb') as output:
        output.write(b'CS2K' + struct.pack('>II', 1, len(grouped)))
        for bone, selected in grouped.items():
            label = bone.encode('utf-8')
            output.write(struct.pack('>H', len(label)) + label)
            output.write(struct.pack('>?', bone in pivots))
            if bone in pivots:
                output.write(struct.pack('>fff', *(pivots[bone] / 16.)))
            output.write(struct.pack('>I', len(selected)))
            output.write(vertices[selected].tobytes())
    material = glb.json['materials'][primitive.get('material', 0)]
    texture = glb.json['textures'][material['pbrMetallicRoughness']['baseColorTexture']['index']]['source']
    texture_path = resources / 'textures/cosmetics/knives' / (name + '_cs2.png')
    color_path = source / (name + '_color.png')
    color = color_path.read_bytes() if color_path.exists() else glb.image(texture)
    assert min(struct.unpack_from('>II', color, 16)) > 1, 'Source GLB contains a placeholder texture; provide ' + str(color_path)
    texture_path.write_bytes(color)
    metadata = {'source': 'https://csgoskins.gg/items/' + slug,
                'mesh_source': 'https://cdn.csgoskins.gg/public/images/objects/v6/static/assets/weapons/models/'
                               + {'m9': 'knife_m9', 'talon': 'knife_talon'}.get(name, 'knife_' + name) + '/mesh.glb',
                'sha256': hashlib.sha256(glb.raw).hexdigest(), 'vertices': len(positions),
                'texture_source': 'https://cdn.csgoskins.gg/public/images/objects/v6/static/assets/vanilla/' + glb.json['images'][texture]['name'],
                'texture_sha256': hashlib.sha256(color).hexdigest(),
                'triangles': len(indices), 'parts': list(grouped), 'offset_pixels': offset.tolist(), 'axes': axes.tolist(),
                'grip': {'bone': attachment, 'position_pixels': grip.tolist(), 'idle_error_pixels': float(error)}}
    (resources / 'cosmetics/knives' / (name + '.mesh.json')).write_text(json.dumps(metadata, indent=2) + '\n')
    print(name, 'triangles', len(indices), 'parts', list(grouped), 'grip error', round(error, 7), 'offset', offset.round(3))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source', type=Path, required=True)
    parser.add_argument('--resources', type=Path, default=Path(__file__).resolve().parents[1] / 'src/main/resources/assets/minecraft')
    args = parser.parse_args()
    for name in MODELS:
        import_model(name, args.source, args.resources)


if __name__ == '__main__':
    main()
