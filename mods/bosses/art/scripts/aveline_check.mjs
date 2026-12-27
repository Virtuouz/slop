// Run with node. Check the thinned keys, including frames between samples.
import assert from 'node:assert/strict';
import {build} from './aveline.mjs';
import {shown} from './aveline_lib.mjs';
import {stages} from './aveline_story.mjs';

const m=build(),bones=new Map(m.bones.map(b=>[b.name,b]));
const distance=(a,b)=>Math.hypot(...a.map((x,i)=>x-b[i]));
const point=(M,p)=>[0,1,2].map(i=>M[4*i]*p[0]+M[4*i+1]*p[1]+M[4*i+2]*p[2]+M[4*i+3]);

// A wrapped angle looks right in a still and can spin all the way round in a blend.
function join(a,b){
 const end=m.sample(a,m.anims[a].length),start=m.sample(b,0);
 for(const bone of new Set([...Object.keys(end),...Object.keys(start)])){
  for(const channel of ['r','p']){
   const x=end[bone]?.[channel],y=start[bone]?.[channel];
   if(!x&&!y)continue;
   if(bone==='root'&&channel==='r'){
    assert.deepEqual(x??[0,360,0],[0,360,0]);
    assert.deepEqual(y??[0,0,0],[0,0,0]);continue}
   assert(x&&y&&distance(x,y)<.05,`${a} -> ${b} ${bone} ${channel} ${x} -> ${y}`)}}}

join('arrival','idle_0');
join('idle_3','death');
for(let s=0;s<4;s++){
 const idle='idle_'+s;
 for(const kind of ['dash','turn']){
  join(idle,kind+'_'+s);join(kind+'_'+s,idle)}
 join(idle,'weak_start_'+s);join('weak_start_'+s,'weak_'+s);
 join('weak_'+s,'weak_end_'+s);join('weak_end_'+s,idle);
 if(s>0){
  const change='change_'+(s-1)+'_'+s;
  join('idle_'+(s-1),change);join(change,idle)}
 const flinch='hurt_'+s;
 join(flinch,flinch);
 for(const [bone,ch] of Object.entries(m.anims[flinch].keys)){
  assert(!m.anims[idle].keys[bone]&&ch.r.every(([t,v])=>t>0&&t<.5||!v.some(Boolean)),flinch+' takes over '+bone)}}

// Cache bind-pose corners once, including the roots growing past the knees and fingertips.
const corners=new Map();
for(let stage=0;stage<4;stage++){
 m.stage=stage;
 for(const {b,p} of m.quads()){
  if(!/(leg_|shin_|arm_|hand_|thumb_|f[12]_|wing$|scythe$)/.test(b))continue;
  if(!corners.has(b))corners.set(b,new Map());
  for(const v of p)corners.get(b).set(v.join(),v)}}

// Test corners against the solid middle of the trunk and head. Shoulder seams
// and the overlapping plates at the joints still need a look on film.
const body=['hips','waist','chest','head'].map(name=>{
 const bone=bones.get(name);
 return {bone,boxes:bone.cubes.filter(c=>!c.rotation.some(Boolean)&&c.size[0]>2.8&&c.size[1]>1)}});
function inside({M,boxes},[x,y,z]){
 x-=M[3];y-=M[7];z-=M[11];
 const p=[0,1,2].map(i=>M[i]*x+M[i+4]*y+M[i+8]*z);
 return boxes.some(c=>p.every((v,i)=>v>c.from[i]+.1&&v<c.from[i]+c.size[i]-.1))}

const peaks={};
function limit(label,value,max,where){
 if(!peaks[label]||peaks[label].value<value)peaks[label]={value,where};
 assert(value<=max,`${where} ${label} ${value} > ${max}`)}

function clearance(limbs,where){
  const trunk=body.map(({bone,boxes})=>({M:m.matrix(bone),boxes}));
  for(const [b,vertices] of limbs){
   const M=m.matrix(bones.get(b));
   for(const [x,y,z] of vertices.values()){
    const height=M[4]*x+M[5]*y+M[6]*z+M[7];
    if(height<0)throw Error(where+' below ground '+b+' '+height);
    if(height>10&&/^(forearm|hand|thumb|f[12]|growth_2_hand)_/.test(b)){
     const p=point(M,[x,y,z]);
     if(trunk.some(box=>inside(box,p)))throw Error(where+' inside body '+b)}}}
}

// Check the straight blend into the first pose of each gait.
function blend(from,to,limbs){
 const start=m.sample(from,0),end=m.sample(to,0);
 for(let i=1;i<24;i++){
  m.pose={};
  for(const [b,channels] of Object.entries(end)){
   m.pose[b]={};
   for(const [c,v] of Object.entries(channels)){
    const a=start[b][c];
    m.pose[b][c]=v.map((x,j)=>a[j]+(x-a[j])*i/24)}}
  clearance(limbs,from+' -> '+to+' '+i+'/24')}}

for(const [name,clip] of Object.entries(m.anims)){
 if(clip.loop==='loop')join(name,name);
 const [stage,from]=stages(name),plants={},last={};
 const limbs=[...corners].filter(([b])=>shown(b,stage,from));
 if(clip.speed){
  assert.deepEqual(clip.steps,[clip.length/4,3*clip.length/4]);
  blend('idle_'+stage,name,limbs);
  if(name.startsWith('run'))blend('walk_'+stage,name,limbs)}
 const frames=2*Math.ceil(clip.length*60);
 for(let i=0;i<=frames;i++){
  const t=clip.length*i/frames,where=name+' '+t.toFixed(4);
  m.pose=m.sample(name,clip.speed?(t+clip.steps[0])%clip.length:t);
  if(name.startsWith('hurt_'))m.pose={...m.sample('idle_'+stage,t),...m.pose};
  clearance(limbs,where);
  const shaft=bones.get('scythe'),M=m.matrix(shaft),g=point(M,shaft.pivot);
  const hand=bones.get('grip_right'),grip=point(m.matrix(hand),hand.pivot);
  const u=[M[1],M[5],M[9]],along=u.reduce((v,x,j)=>v+x*(grip[j]-g[j]),0);
  limit('grip',distance(grip,g.map((x,j)=>x+along*u[j])),.55,where);
  for(const b of ['hips','chest','head','hand_left','hand_right','tip_left','tip_right']){
   const bone=bones.get(b),p=point(m.matrix(bone),bone.pivot);
   if(last[b])limit('step',distance(p,last[b]),4,where+' '+b);
   last[b]=p;
   if(!b.startsWith('tip_'))continue;
   // In a gait each point must follow the floor for its entire stance half.
   const stance=b==='tip_left'?i<=frames/2:i>=frames/2;
   if(clip.speed?stance:p[1]<=.57){
    const floor=[p[0],p[2]-16*(clip.speed??0)*t];
    if(clip.speed)limit('lift',Math.abs(p[1]-.5),.12,where+' '+b);
    plants[b]??=floor;
    limit('slip',distance(floor,plants[b]),.2,where+' '+b)}
   else delete plants[b]}}}
for(const [label,{value,where}] of Object.entries(peaks))console.log(label,value.toFixed(3),where);
