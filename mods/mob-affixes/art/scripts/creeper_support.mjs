// The hind knees point outwards. Bending in the sagittal plane alone leaves the shin sticking through the floor.
import {thin} from './boss_kit.mjs';

const sub=(a,b)=>a.map((v,i)=>v-b[i]), add=(a,b)=>a.map((v,i)=>v+b[i]);
const mul=(a,k)=>a.map(v=>v*k), dot=(a,b)=>a.reduce((s,v,i)=>s+v*b[i],0);
const length=a=>Math.hypot(...a), unit=a=>mul(a,1/length(a));
const cross=([a,b,c],[x,y,z])=>[b*z-c*y,c*x-a*z,a*y-b*x];
const transpose=m=>m.map((_,i)=>m.map(r=>r[i]));
const product=(m,n)=>m.map(r=>transpose(n).map(c=>dot(r,c)));
const angles=m=>[Math.atan2(m[2][1],m[2][2]),-Math.asin(m[2][0]),Math.atan2(m[1][0],m[0][0])].map(x=>x*180/Math.PI);
const point=(m,p)=>[0,4,8].map(i=>m[i]*p[0]+m[i+1]*p[1]+m[i+2]*p[2]+m[i+3]);

// Shortest rotation between directions, without twisting a knee about its own axis.
function align(from,to){
 const a=unit(from), b=unit(to), v=cross(a,b);
 return transpose([[1,0,0],[0,1,0],[0,0,1]].map(e=>{
  const u=cross(v,e);
  return add(add(e,u),mul(cross(v,u),1/(1+dot(a,b))));
 }));
}

function plant(pose,name,{H,K,A},torso,lift,step){
 const foot=add(A,[0,lift,step]), socket=point(torso,H);
 const upper=sub(K,H), lower=sub(A,K), a=length(upper), b=length(lower);
 const axis=unit(sub(foot,socket)), d=Math.min(a+b-.3,length(sub(foot,socket)));
 // A shoulder can give inside the heap of slag. The foot cannot move.
 const hip=sub(foot,mul(axis,d)), along=(d*d+a*a-b*b)/(2*d);
 const pole=unit(sub(upper,mul(axis,dot(upper,axis))));
 const knee=add(add(hip,mul(axis,along)),mul(pole,Math.sqrt(a*a-along*along)));
 const thigh=align(upper,sub(knee,hip)), shin=align(lower,sub(foot,knee));
 pose[name]={p:sub(hip,H),r:angles(thigh)};
 pose[name+'_lower']={r:angles(product(transpose(thigh),shin))};
 pose[name+'_foot']={r:angles(transpose(shin))};
}

// Undo the rest turns once, so checks can project the real corners without drawing all six faces every time.
function geometry(m){
 m.pose=null;
 const bones=Object.fromEntries(m.bones.map(b=>[b.name,b])), corners={};
 for(const {b,p} of m.quads()){
  if(b.startsWith('fire_'))continue;
  const M=m.matrix(bones[b]);
  for(const v of p){
   const q=[0,1,2].map(i=>[0,4,8].reduce((s,j)=>s+(v[j/4]-M[j+3])*M[j+i],0));
   (corners[b]??=new Map()).set(q.join(),q);
  }
 }
 function floor(b){
  const M=m.matrix(bones[b]);let low=Infinity;
  for(const [x,y,z] of corners[b].values())low=Math.min(low,M[4]*x+M[5]*y+M[6]*z+M[7]);
  return low;
 }
 // A leg touches the ribs at the shoulder or hip. Below the elbow it must stay
 // outside the solid part of the chest. Test the shin and toes in the torso's frame.
 function outside(name,torso){
  const M=m.matrix(bones[name]);
  const side=name.includes('right')?1:-1;
  const half=m.id.endsWith('star')?13:9;
  for(const v of corners[name].values()){
   const p=point(M,v);
   const x=torso[0]*(p[0]-torso[3])+torso[4]*(p[1]-torso[7])+torso[8]*(p[2]-torso[11]);
   if(x*side<half)throw Error(name+' crosses the chest at '+p);
  }
 }
 const jaws=Object.keys(corners).filter(b=>b.startsWith('jaw'));
 function reach(){
  let front=Infinity;
  for(const b of jaws){
   const M=m.matrix(bones[b]);
   for(const [x,y,z] of corners[b].values())front=Math.min(front,M[8]*x+M[9]*y+M[10]*z+M[11]);
  }
  return -front;
 }
 return {bones,corners,outside,reach,solid:Object.keys(corners),floor,chin:()=>Math.min(...jaws.map(floor))};
}

const fix=x=>+x.toFixed(3);
export function support(m,legs){
 const {bones,corners,outside,reach,solid,floor,chin}=geometry(m);
 function clip(length,pose,hold=false){
  const keys={};
  for(let i=0;i<=Math.round(length*100);i++){
   const t=i/100, P=pose(t);
   m.pose=P;
   // The slack jaw cannot bend. Catch its weight in the neck, easing into the stop.
   for(let j=0;j<5;j++){
    const low=chin();
    if(low>1.2)break;
    const rise=j===0&&low>-.4?(1.2-low)**2/3.2:.5-low;
    P.neck.r[0]+=rise*(m.id.endsWith('star')?1.05:2.6);
    if(low>-.4)break;
   }
   const torso=m.matrix(bones.torso);
   for(const [l,g] of Object.entries(legs))plant(P,l,g,torso,P.lift?.[l]??0,P.step?.[l]??0);
   delete P.lift;delete P.step;
   for(const [b,ch] of Object.entries(P))for(const [c,v] of Object.entries(ch))
    ((keys[b]??={})[c]??=[]).push([t,c=='s'?fix(v):v.map(fix)]);
  }
  m.pose=null;
  for(const ch of Object.values(keys))for(const [c,ks] of Object.entries(ch))
   ch[c]=thin(ks,c=='s'?.001:.008);
  return {length,loop:hold?'hold':'once',keys};
 }
 function check(name,speed=0,impact){
  const planted={};
  const a=m.anims[name];
  let furthest=-Infinity, peak=0, skid=0, low=Infinity, limb='', where=0, joint=0;
  for(let i=0;i<=Math.round(a.length*240);i++){
   const t=i/240;
   m.pose=m.sample(name,t);
   if(impact){
    const jaw=reach();
    if(jaw>furthest){furthest=jaw;peak=t}
   }
   const torso=m.matrix(bones.torso);
   for(const [l,{H}] of Object.entries(legs)){
    outside(l+'_lower',torso);outside(l+'_foot',torso);
    const sole=point(m.matrix(bones[l+'_foot']),legs[l].P);
    if(speed && i===0 && Math.hypot(sole[0]-legs[l].P[0],sole[2]-legs[l].P[2])>.05)
     throw Error(name+' sweeps '+l+' sideways on entry');
    // In world space the sole stays where it landed, even while the hips travel.
    if(sole[1]<=legs[l].P[1]+.025){
     const z=sole[2]-16*speed*t;
     const [x0,z0]=planted[l]??=[sole[0],z];
     skid=Math.max(skid,Math.hypot(sole[0]-x0,z-z0));
    }else delete planted[l];
    joint=Math.max(joint,length(sub(point(m.matrix(bones[l]),H),point(torso,H))));
   }
   for(const b of solid){const y=floor(b);if(y<low){low=y;limb=b;where=t}}
  }
  m.pose=null;
  if(impact&&Math.abs(peak-impact)>.025)throw Error(m.id+' headbutt peaks at '+peak+' instead of '+impact);
  if(impact)console.log(m.id,'headbutt reaches',fix(furthest),'at',fix(peak));
  if(!(skid<.12&&low>=0&&joint<1))throw Error(`${m.id} ${name}: slide ${skid}, floor ${limb} ${low} at ${where}, shoulder gap ${joint}`);
  for(const b of m.flames){
   const sizes=a.keys[b].s.map(([,v])=>v);
   if(Math.max(...sizes)-Math.min(...sizes)<.1)throw Error(name+' still flame '+b);
  }
  console.log(m.id,name,'drift',fix(skid),'low',fix(low),limb,fix(where),'socket',fix(joint));
 }
 // Compare world positions, including the chin and ends of the legs. GeckoLib blends for two ticks.
 function join(from,t,to,u=0){
  const a=m.sample(from,t), b=m.sample(to,u);
  let gap=0, which='';
  for(const bone of m.bones){
   const name=bone.name;
   if(name.includes('fire')||name.startsWith('warn'))continue;
   if(a[name]&&!b[name])throw Error(to+' leaves out '+name);
   m.pose=a;const first=m.matrix(bone);
   m.pose=b;const next=m.matrix(bone);
   for(const p of [bone.pivot,...(corners[name]?.values()??[])]){
    const d=length(sub(point(first,p),point(next,p)));
    if(d>gap){gap=d;which=name}
   }
  }
  m.pose=null;
  console.log(from,'to',to,'gap',fix(gap),which);
  if(!(gap<1))throw Error(from+' to '+to+' jumps at '+which);
 }
 return {clip,check,join};
}
