// What the moves of her last stage have in common. A move says how she is (`scene`, what pose() takes
// and where she is: x, height, z, turn) and which way the scythe flies while no hand is on it (`fly`,
// from the way of her hand). Ticks from its start, model units, she faces -Z.
import {pose,euler,fingers,IDLE} from '../aveline_anims.mjs';
import {add,cross,dot,mix,mul,quaternion,rad,ramp,slerp} from './math.mjs';
import {sub,turn} from './actor.mjs';

// What of her scythe's bone counts as its middle, as in bake.mjs.
const HUB=[0,11,-9];
const spun=(q,yaw)=>{const s=Math.sin(yaw*rad/2),c=Math.cos(yaw*rad/2),[x,y,z,w]=q;return [c*x+s*z,c*y+s*w,c*z-s*x,c*w-s*y]};
const rows=([x,y,z,w])=>[[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]];

/** Her sail and the empty armor hang in the rising heat. How they are left behind is up to the game. */
function dressed(d,p,t){
 const idle=IDLE[3](t/56%1),[lift,,bank]=d.wing??[0,0,0],a=Math.max(-.3,lift*.012),b=bank*.02,cloth={...d.cloth};
 for(const k of ['s','s1','s2','s3'])cloth[k]=idle.cloth[k].map(([x,y,z])=>[x+b*y,y*Math.cos(a)-z*Math.sin(a),z*Math.cos(a)+y*Math.sin(a)]);
 cloth.sailBack=idle.cloth.sailBack;
 const lower=d.hips[1]-idle.hips[1],shell=Object.fromEntries(Object.entries(idle.shell).map(([n,{p,r}])=>[n,{p:add(p,[0,lower,0]),r}]));
 const left=d.hands.left,shut=left.hold??(left.grip===undefined?0:1);
 // The claw is never quite still: a slow wave goes through its fingers.
 const claw=fingers(left.open??.3,shut).map(([u,v],i)=>[[u[0]+3*Math.sin(t*.35-i*.6),u[1],u[2]],[v[0]-5*Math.sin(t*.35-i*.6-.5),v[1],v[2]]]);
 // The floor is far below her, wherever her own middle is.
 return {...d,aloft:true,hands:{...d.hands,left:{palm:1,sinks:true,claw,...left}},cloth,shell}}

/**
 * Her poses for bake.mjs. The scythe is a bone of hers, so where it flies alone it is put there.
 * `gone` says from when to when. `turned` turns all of a move, so that whom it is for stands straight before her as it begins.
 */
export function flier(m,{scene,fly,turned=0}){
 const scythe=m.bones.find(b=>b.name==='scythe'),pivot=scythe.pivot;
 const corners=m.quads().filter(q=>q.b.includes('scythe')).flatMap(q=>q.p).map(p=>sub(p,add(pivot,HUB)));
 const body=t=>{const [d,p]=scene(t),P=pose(m,dressed(d,p,t));P.root={r:[0,p[3],0],p:p.slice(0,3)};return P};
 const seen=new Map(),hand=t=>{
  if(!seen.has(t)){m.pose=body(t);const M=m.matrix(scythe),h=add(pivot,HUB);m.pose=null;seen.set(t,[...[0,1,2].map(i=>dot(M.slice(i*4,i*4+3),h)+M[i*4+3]),...quaternion(M)])}
  return seen.get(t)};
 const way=fly?.(hand,corners);
 return t=>{
  const P=body(t),free=way?.(t);
  if(free){
   const R=rows(spun(free.slice(3),-P.root.r[1])),hub=turn(sub(free.slice(0,3),P.root.p),-P.root.r[1]);
   P.scythe={r:euler(R),p:sub(sub(hub,R.map(row=>dot(row,HUB))),pivot)}}
  if(turned)P.root={r:[0,P.root.r[1]+turned,0],p:turn(P.root.p,turned)};
  return P}}

/** From the hand onto the free path and back, `out` and `back` in ticks. */
export const loose=(free,out,back)=>(hand,corners)=>u=>{
 if(u<=out[0]||u>=back[1])return null;
 const w=ramp(u,...out)*(1-ramp(u,...back)),f=free(u,corners);
 if(w>=1)return f;
 const h=hand(u);
 return [...mix(h.slice(0,3),f.slice(0,3),w),...slerp(h.slice(3),f.slice(3),w)]};

/** From the axis it turns about and where its head points to a place and a turn. */
export const wheeling=({at,up,axis})=>{const back=cross(axis,up);return [...at,...quaternion([0,1,2].flatMap(j=>[axis[j],up[j],back[j],0]))]};
/** The other way round. */
export const wheel=q=>{const R=rows(q.slice(3));return {at:q.slice(0,3),axis:R.map(r=>r[0]),up:R.map(r=>r[1])}};
