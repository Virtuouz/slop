// Sample the exported linear curves between keys as well as on them.
import assert from 'node:assert/strict';
import {SPAN} from './zombie_centipede.mjs';
import {add,sub,point,rig,sides,straight,supports} from './zombie_rig.mjs';
import {speeds,stance,footPhase,strikes,entry} from './zombie_motion.mjs';

// A stop can be requested on either foot. Exercise the two blend ticks from
// 20 places in each loop. Mirror GravelordFeet in the straight model frame.
function checkStops(r,feet,grave,flesh){
 const {m}=r;
 const limbs=feet.map(f=>grave?[f.up,f.name]:['arm_'+(f.s>0?'right':'left'),
  'forearm_'+(f.s>0?'right':'left'),f.name]);
 for(const [n] of sides)limbs.push(grave?['arm_'+n,'forearm_'+n]:['leg_'+n,'shin_'+n]);
 let lift=0;
 for(const [from,to] of [['idle','walk'],['walk','idle'],['walk','hurt'],
  ['unburdened','unburdened_walk'],['unburdened_walk','unburdened'],
  ['unburdened_walk','death'],['unburdened','hurt']]){
  const end=m.sample(to,0);
  for(let i=0;i<20;i++){
   const start=m.sample(from,m.anims[from].length*i/20);
   for(let j=1;j<12;j++){
    const pose=m.pose={};
    for(const [b,keys] of Object.entries(start)){
     const bone=pose[b]={};
     for(const k of ['p','r'])if(keys[k]){
      const delta=sub(end[b]?.[k]??[0,0,0],keys[k]);
      if(k=='r')assert(delta.every(d=>Math.abs(d)<90),from+' to '+to+' turns '+b+' too far');
      bone[k]=add(keys[k],delta,j/12);
     }
    }
    for(const limb of limbs){
     const y=Math.min(...limb.map(r.bottom));
     if(y<0){
      lift=Math.max(lift,-y);
      assert(-y<3,from+' to '+to+' needs too much lift at '+limb[0]);
      r.shift(limb[0],[0,-y,0]);
     }
    }
    for(const b of flesh)assert(r.bottom(b)>-1e-6,from+' to '+to+' sinks '+b);
   }
  }
 }
 return lift;
}

// Inspect the baked motion along a level trail, halfway down each back.
// A deep crouch must not count towards the height of the lift.
function checkWave(r,clip,L) {
 const {m}=r;
 const peaks=[];
 for(let i=4;i<=11;i++){
  const name='husk_'+i,centre=add(r.pivot(name),[0,0,SPAN/2]);
  const ys=r.corners.get(name).map(p=>p[1]);
  const height=Math.max(...ys)-Math.min(...ys);
  const y=[];
  for(let j=0;j<=Math.round(L*120);j++){
   m.pose=m.sample(clip,j/120);
   y.push(point(r.matrix(name),centre)[1]);
  }
  const high=Math.max(...y),peak=y.indexOf(high);
  assert(high-y[0]>=height/3,clip+' barely lifts '+name);
  if(peaks.length){
   const gap=(peak-peaks.at(-1))*(clip=='enrage'?1:-1);
   assert(gap>=6&&gap<=12,clip+' crest at '+name+' follows by '+gap+'/120 s');
  }
  peaks.push(peak);
 }
}

export function checkMovement(m,grave) {
 straight(m,()=>{
  const r=rig(m),feet=supports(r,grave);
  const flesh=m.bones.map(b=>b.name).filter(n=>!/^chain|^drag|^warn|^grave/.test(n));
  let drift=0,planted=0,lowest=Infinity;
  assert.equal(feet.length,grave?20:2);
  // The shoulder grows out of the chest. Test the free length of the arm
  // against the head and chest cores, away from the fused joint.
  function arms(when){
   const head=point(r.matrix('head'),r.pivot('head'));
   const chest=point(r.matrix('torso'),grave?[0,64,-4]:[0,32,-7]);
   for(const [n] of sides){
    const socket=m.pose['arm_'+n].p??[0,0,0];
    assert(Math.hypot(...socket)<(grave?.01:6),when+' detached '+n+' shoulder');
    const fore='forearm_'+n,M=r.matrix(fore);
    const elbow=point(M,r.pivot(fore)),span=sub(point(M,r.pivot('item_'+n)),elbow);
    for(let k=0;k<=12;k++){
     const p=add(elbow,span,k/12);
     assert(Math.hypot(...sub(p,head))>12,when+' '+n+' arm through head');
     assert(Math.hypot(...sub(p,chest))>11,when+' '+n+' arm through chest');
    }
   }
  }
  const sample=(clip,t)=>m.pose=m.sample(clip,t);
  function join(from,to) {
   const a=sample(from,m.anims[from].length),b=sample(to,0);
   for(const n of new Set([...Object.keys(a),...Object.keys(b)])){
    if(n=='grave'&&a[n].s==0&&b[n].s==0)continue;
    for(const ch of ['r','p','s']){
     const x=a[n]?.[ch],y=b[n]?.[ch];
     if(x===undefined&&y===undefined||ch=='s'&&(from=='hurt'||to=='hurt'))continue;
     assert.deepEqual(x,y,m.id+' '+from+' to '+to+' '+n+' '+ch);
    }
   }
  }
  for(const [clip,A] of Object.entries(m.anims)){
   const L=A.length;
   if(grave&&strikes[clip])checkWave(r,clip,L);
   if(A.loop=='loop')join(clip,clip);
   else{
    if(clip!='spawn')join(['stone_lift','unburdened_cleave'].includes(clip)?'unburdened':'idle',clip);
    if(clip!='death')join(clip,['stone_falls','unburdened_cleave'].includes(clip)?'unburdened':'idle');
   }
   // No held beat in the warning, including where a hand changes direction.
   let last;
   const contacts=new Map();
   for(let j=0;j<=Math.round(L*120);j++){
    sample(clip,j/120);
    const when=m.id+' '+clip+' at '+j+'/120';
    arms(when);
    if(grave&&clip.endsWith('cleave')&&j==Math.round(strikes[clip]*120)){
     for(const [side] of sides)assert(r.bottom('forearm_'+side)<1.1,when+' misses with '+side);
    }
    if(j%6==0){
     const body=JSON.stringify(flesh.map(b=>m.pose[b]));
     assert(body!=last,when+' still for a tick');
     last=body;
    }
    // The dying Titan drags both hands apart as the elbows give way.
    if(!clip.endsWith('walk')&&(grave||clip!='death')){
     for(const {name,tip} of feet){
      if(r.bottom(name)>.52){contacts.delete(name);continue}
      const p=point(r.matrix(name),tip);
      if(!contacts.has(name))contacts.set(name,p);
      const start=contacts.get(name);
      const d=Math.hypot(p[0]-start[0],p[2]-start[2]);
      planted=Math.max(planted,d);
      assert(d<.35,when+' '+name+' slips '+d);
     }
    }
    for(const b of flesh){
     const y=r.bottom(b);
     lowest=Math.min(lowest,y);
     assert(y>=0,m.id+' '+clip+' '+b+' below ground at '+j+'/120: '+y);
    }
   }
   if(!clip.endsWith('walk'))continue;
   const speed=(grave?speeds.grave:speeds.titan)*(clip=='walk'?1:1.25);
   for(const {name,tip,s,i,up} of feet){
    const start=(2-footPhase(i,s,up)-(grave?0:entry))*L;
    let landing;
    for(let j=0;j<=Math.floor(L*stance*120);j++){
     const dt=j/120;
     sample(clip,(start+dt+L)%L);
     const p=point(r.matrix(name),tip);
     p[2]-=16*speed*dt;
     landing??=p;
     const delta=Math.hypot(p[0]-landing[0],p[2]-landing[2]);
     drift=Math.max(drift,delta);
     assert(delta<.2,clip+' '+name+' slides '+delta+' at '+dt);
    }
   }
  }
  const lift=checkStops(r,feet,grave,flesh);
  console.log(m.id,'max blend lift',lift.toFixed(3),'lowest vertex',lowest.toFixed(3),'stride drift',drift.toFixed(3),'other contacts',planted.toFixed(3));
 });
}
