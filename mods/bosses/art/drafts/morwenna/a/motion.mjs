// She steps as if leading a dance. The waist turns first, the chest counters,
// then the offered hand, veil, lanterns and the light follow.
export function motion(m, refusal) {
  function cycle(walk) {
    const length = walk ? 2 : 6;
    const keys = {};
    function channel(bone, axis, pose) {
      const frames = [];
      for (let i = 0; i <= 24; i++) {
        const phase = i * Math.PI / 12;
        frames.push([length * i / 24, pose((delay = 0, beats = 1) => Math.sin((phase - delay) * beats))]);
      }
      (keys[bone] ??= {})[axis] = frames;
    }
    const turn = (bone, pose) => channel(bone, 'r', pose);
    const shift = (bone, pose) => channel(bone, 'p', pose);
    const weight = walk ? 1 : .24;
    shift('body', w => [1.55 * weight * w(), .65 + .42 * w(.25, 2), 0]);
    if (!refusal) for (const part of ['skirt_top','rose'])
      shift(part, w => [0, -.42 * w(.25, 2), 0]);
    turn('body', w => [0, 7 * weight * w(.1), 0]);
    turn('chest', w => [1.4 * w(.4, 2), -13 * weight * w(.38), 2.5 * weight * w(.42)]);
    turn('neck', w => [-1.6 * w(.8, 2), 4 * weight * w(.72), -1.7 * weight * w(.7)]);
    turn('head', w => [1.3 * w(1, 2), 2 * w(.9), .7 * w(1)]);
    turn('skirt_top', w => [0, -4 * weight * w(.46), 0]);
    turn('skirt_mid', w => [0, -3 * weight * w(.8), 0]);
    turn('rose', w => [0, -6 * weight * w(.65), 0]);
    for (const [side, s] of [['right', 1], ['left', -1]]) {
      turn('arm_' + side, w => [s * 10 * weight * w(.55), 0, 3 * w(.7)]);
      turn('forearm_' + side, w => [s * 4 * weight * w(.88), 0, 2 * w(.94)]);
      turn('hand_' + side, w => [3 * w(1.2), 2 * w(1.3), s * 5 * w(1.15)]);
      turn('sleeve_' + side, w => [-s * 12 * weight * w(.66), 0, -4 * w(.8)]);
      turn('hair_' + side + '_2', w => [1.5 * w(1.35), 0, 3 * weight * w(1.45)]);
    }
    for (let i = 0; i < 6; i++) {
      turn('lantern_' + i, w => [3 * w(i * .48, 2), 0, 5 * w(i * .3 + 1)]);
      if (i && !(refusal && i === 5)) turn('veil_' + (i + 1), w => [-1 * w(i * .35, 2), 0, 1.3 * weight * w(i * .32)]);
    }
    shift('eclipse', w => [1.8 * weight * w(1.3), 1.1 * w(1, 2), 0]);
    turn('eclipse', w => [0, 8 * weight * w(.4), 0]);
    return {
      length,
      loop: 'loop',
      keys
    };
  }
  m.anims = {
    idle: cycle(false),
    walk: cycle(true)
  };
}
