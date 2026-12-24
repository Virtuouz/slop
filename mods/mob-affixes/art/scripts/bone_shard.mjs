// The splinter the Diamond skeleton throws (#87), seen from the side: snapped off at the left, sharp at the right,
// with a split along it and a thread of dried marrow. Run: node bone_shard.mjs
import fs from'node:fs';import{png}from'./lib.mjs';

// o outline, l lit, b bone, s shade, c crack, m marrow
const colors={o:[56,46,38],l:[238,232,212],b:[212,201,172],s:[160,146,118],c:[104,88,70],m:[124,34,44]};
const rows=[
 '................',
 '..oo............',
 '.ollo..ooooo....',
 '..ombllllllbooo.',
 '.ombbbccbbbbllbo',
 '..osssssccbsooo.',
 '.oso.oooooo.....',
 '..o.............',
];
const W=16,H=rows.length,px=new Uint8ClampedArray(W*H*4);
rows.forEach((row,y)=>[...row].forEach((c,x)=>{if(colors[c])px.set([...colors[c],255],(y*W+x)*4)}));
fs.writeFileSync('../../src/main/resources/assets/slop_mob_affixes/textures/entity/bone_shard.png',png(W,H,px));
