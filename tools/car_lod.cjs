// npm install meshoptimizer@0.24.0
// Keep vertices on the source surface to avoid collapsing trim into body panels.
const fs = require('node:fs');
const { MeshoptSimplifier } = require('meshoptimizer');

MeshoptSimplifier.ready.then(() => {
    const input = fs.readFileSync(0);
    let offset = 0;
    while (offset < input.length) {
        const count = input.readUInt32LE(offset);
        const length = input.readUInt32LE(offset + 4);
        const target = input.readUInt32LE(offset + 8);
        offset += 12;
        const vertices = new Float32Array(input.buffer, input.byteOffset + offset, count);
        offset += count * 4;
        const indices = new Uint32Array(input.buffer, input.byteOffset + offset, length);
        offset += length * 4;
        const [result] = MeshoptSimplifier.simplify(indices, vertices, 3, target, 0.07, ['Prune']);
        const size = Buffer.alloc(4);
        size.writeUInt32LE(result.length);
        process.stdout.write(size);
        process.stdout.write(Buffer.from(result.buffer, result.byteOffset, result.byteLength));
    }
});
