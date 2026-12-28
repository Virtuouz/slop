// How each of them stands before it notices anybody, and a few moves. As in suit.mjs: hanging parts swing forward with a
// positive x; elbows bend with a positive x, knees with a negative one. Only elbow and knee bend, as in the player's clips.
import { hang } from './figure.mjs';
const p = (o) => hang(Object.fromEntries(Object.entries(o).map(([k, v]) => [k, Array.isArray(v) ? { r: v } : v])));
export const pose = {
    stand: p({}),
    // Weapon upright before him, the other hand flat on the door behind.
    guard: p({ arm_r: [-32, 0, 12], forearm_r: [116, 0, 0], arm_l: [-26, 0, -10], forearm_l: [10, 0, 0], leg_r: [0, 0, 3], leg_l: [0, 0, -3] }),
    // Already aiming at nothing.
    marksman: p({ head: [-6, 14, -8], body: [0, 8, 0], arm_r: [84, -10, 0], forearm_r: [6, 0, 0], arm_l: [66, 0, 32], forearm_l: [34, 0, 0], leg_r: [-14, 0, 2], shin_r: [-10, 0, 0], leg_l: [16, 0, 0], shin_l: [-14, 0, 0] }),
    miner: p({ body: [-14, 0, 0], head: { r: [4, -10, 0], p: [0, -0.4, -1] }, arm_r: [14, 0, -5], forearm_r: [112, 0, 0], arm_l: [22, 0, -6], forearm_l: [34, 0, 0], leg_r: [16, 0, 0], shin_r: [-22, 0, 0], leg_l: [-8, 0, 0], shin_l: [-10, 0, 0] }),
    flier: p({ head: [-14, 0, 10], arm_r: [30, 0, 24], forearm_r: [96, 0, 0], arm_l: [36, 0, -24], forearm_l: [96, 0, 0], leg_r: [-4, 0, 0], leg_l: [-4, 0, 0] }),
    hanging: p({ root: { r: [0, 0, 180], p: [0, 32, 0] }, head: [-10, 0, 0], arm_r: [34, 0, 24], forearm_r: [100, 0, 0], arm_l: [40, 0, -24], forearm_l: [100, 0, 0], leg_r: [6, 0, 0], shin_r: [-138, 0, 0], leg_l: [-2, 0, 0], shin_l: [-138, 0, 0] }),
    flying: p({ root: { r: [-62, 0, 0], p: [0, 10, 0] }, head: [48, 0, 0], arm_r: [60, 0, 8], forearm_r: [22, 0, 0], arm_l: [-24, 0, -14], leg_r: [-8, 0, 2], shin_r: [-12, 0, 0], leg_l: [-14, 0, -2], shin_l: [-22, 0, 0] }),
    // Holds a bottle up and listens to it.
    brewer: p({ head: [-8, 0, 16], arm_r: [44, 0, 16], forearm_r: [64, 0, 0], arm_l: [22, 0, -4], forearm_l: [30, 0, 0], leg_l: [8, 0, 0], shin_l: [-8, 0, 0] }),
    butcher: p({ head: [-12, 0, 0], arm_r: [8, 0, 12], forearm_r: [24, 0, 0], arm_l: [30, 0, 4], forearm_l: [58, 0, 0], leg_r: [0, 0, 4], leg_l: [0, 0, -4] }),
    royal: p({ arm_r: [-32, 0, 12], forearm_r: [118, 0, 0], arm_l: [4, 0, 0], leg_r: [0, 0, 4], leg_l: [0, 0, -4] }),
    walk: p({ arm_r: [-34, 0, 0], forearm_r: [22, 0, 0], arm_l: [34, 0, 0], forearm_l: [34, 0, 0], leg_r: [36, 0, 0], shin_r: [-14, 0, 0], leg_l: [-30, 0, 0], shin_l: [-38, 0, 0] }),
    strike: p({ body: [0, 14, 0], head: [0, -14, 0], arm_r: [138, 0, -10], forearm_r: [52, 0, 0], arm_l: [40, 0, -10], forearm_l: [70, 0, 0], leg_r: [-20, 0, 0], shin_r: [-10, 0, 0], leg_l: [34, 0, 0], shin_l: [-34, 0, 0] }),
    kneel: p({ arm_r: [20, 0, 8], forearm_r: [80, 0, 0], arm_l: [30, 0, 0], forearm_l: [40, 0, 0], leg_r: [84, 0, 0], shin_r: [-88, 0, 0], leg_l: [6, 0, 0], shin_l: [-94, 0, 0], root: { p: [0, -3.1, 0] } }),
};
