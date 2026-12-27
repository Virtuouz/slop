// Check the interpolated keys that go to the game, including the frames between them.
// Model units (16 per block), facing -z. Run by morwenna_beast.mjs before writing the files.
import assert from 'node:assert/strict';

const range = values => Math.max(...values) - Math.min(...values);
const yaw = (a, b) => Math.atan2(b[2]-a[2], a[0]-b[0])*180/Math.PI;

export function checkMovement(m) {
 const bones = new Map(m.bones.map(b => [b.name, b]));
 function point(name, p = bones.get(name).pivot) {
  const M = m.matrix(bones.get(name));
  return [0,4,8].map(i => M[i]*p[0] + M[i+1]*p[1] + M[i+2]*p[2] + M[i+3]);
 }

 // Speeds at scale one in Bosses. Inspect both feet in all four rounds, including the loop seam.
 for (const [clip, speed, down] of [['walk',2.35,.8], ['run',7.2,.325]]) {
  const length = m.anims[clip].length, step = length/8;
  let drift = 0, drop = Infinity, turn = Infinity, counter = Infinity;
  for (let i=0; i<8; i++) {
   const side = i%2 ? 'left' : 'right', other = i%2 ? 'right' : 'left';
   const where = clip+' step '+(i+1);
   const heights = [], hips = [], chest = [], knee = [], front = [], blade = [];
   let landing, lift = 0;
   for (let j=0; j<Math.round(2*step*120); j++) {
    const t = j/120;
    m.pose = m.sample(clip,(i*step+t)%length);
    const toe = point('toes_'+side,m.rig['leg_'+side].toe);
    if (t<=down) {
     toe[2] -= speed*16*t;
     landing ??= toe;
     drift = Math.max(drift,Math.hypot(...toe.map((x,k)=>x-landing[k])));
     assert(Math.abs(toe[1])<.25 && drift<.2,
            where+' slides at '+t+' s');
    }
    lift = Math.max(lift,toe[1]);
    if (t>step) continue;
    const tip = point('hand_right',m.rig.arm_right.blade.at(-1));
    assert(tip[1]>-.5 && tip[1]<1.5,where+' hook leaves the ground at '+t+' s');
    blade.push(tip[2]);
    heights.push(point('hips')[1]);
    hips.push(yaw(point('thigh_right'),point('thigh_left')));
    chest.push(yaw(point('arm_right'),point('arm_left')));
    knee.push(point('shin_'+side)[2]);
    front.push(point('skirt_'+side+'_a_2')[2]);
    if (!j) {
     assert(front[0]+6<point('skirt_'+other+'_a_2')[2],where+' skirt does not open');
     assert(hips[0]*chest[0]<0,where+' shoulders turn with hips');
    }
   }
   drop = Math.min(drop,range(heights));
   turn = Math.min(turn,range(hips));
   counter = Math.min(counter,range(chest));
   assert(range(blade)>16,where+' blade does not swing');
   assert(lift>12,where+' toe too low');
   assert(drop>4 && turn>28 && counter>24,where+' too stiff');
   assert(range(knee)>7 && range(front)>7 && front.every((z,k)=>Math.abs(z-knee[k])<4),
          where+' skirt misses knee');
  }
  console.log(clip,'max toe drift',drift.toFixed(3),'units, minimum drop',drop.toFixed(2),
              'units, hips',turn.toFixed(1),'degrees, chest',counter.toFixed(1),'degrees');
 }
 // Neither the upraised scythes nor the horns should stick out of a closed pool.
 for (const clip of ['dive','rise','uppercut','pool_swipe']) {
  m.pose = m.sample(clip,clip=='dive' ? m.anims[clip].length : 0);
  assert(m.bounds()[1][1]<0,clip+' visible above the pool');
 }
 // The volley opens at 1.2 s. Check even the corners of the moving cloth against the face plane.
 for (let frame=96; frame<=144; frame++) {
  m.pose = m.sample('volley',frame/80);
  const M = m.matrix(bones.get('head')), face = point('head',m.rig.face);
  for (const {b,p} of m.quads()) {
   if (!/^(veil|hair_front)/.test(b)) continue;
   for (const corner of p) {
    const depth = corner.reduce((sum,x,k)=>sum+(x-face[k])*M[4*k+2],0);
    assert(depth>1,b+' crosses the face at '+frame/80+' s');
   }
  }
 }
 m.pose = null;
}
