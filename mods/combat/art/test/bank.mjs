// Standalone glTF edit for the forward dash. Lift the sword shoulder into
// the draw, cut down through level and let the torso settle after the blade.
import {readFileSync, writeFileSync} from 'node:fs'

const [, , input, output] = process.argv
const scene = JSON.parse(readFileSync(input, 'utf8'))
const [prefix, encoded] = scene.buffers[0].uri.split(',')
const bytes = Buffer.from(encoded, 'base64')
const animation = scene.animations[0]
const chest = animation.channels.find(({target}) =>
    scene.nodes[target.node].name === 'chest' && target.path === 'rotation')
const sampler = animation.samplers[chest.sampler]
function floats(index, width) {
    const a = scene.accessors[index]
    const view = scene.bufferViews[a.bufferView]
    return new Float32Array(bytes.buffer, bytes.byteOffset + view.byteOffset, width * a.count)
}

const clock = floats(sampler.input, 1)
const keys = floats(sampler.output, 4)
const curve = [[0, 0], [.20, -32], [.36, 18], [.48, 11], [.70, 0]]
clock.forEach((time, i) => {
    const j = curve.findIndex(([end], j) => j > 0 && end >= time)
    const [start, a] = curve[j - 1]
    const [end, b] = curve[j]
    const u = (time - start) / (end - start)
    const half = (a + (b - a) * u * u * (3 - 2 * u)) * Math.PI / 360
    const c = Math.cos(half), s = Math.sin(half)
    const [x, y, z, w] = keys.subarray(i * 4, i * 4 + 4)
    keys.set([c*x - s*y, c*y + s*x, c*z + s*w, c*w - s*z], i * 4)
})
scene.buffers[0].uri = prefix + ',' + bytes.toString('base64')
writeFileSync(output, JSON.stringify(scene))
