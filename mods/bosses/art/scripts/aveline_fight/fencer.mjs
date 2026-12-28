// How the trained fencer moves: small tools for the strokes of first_moves.mjs. The scythe stays
// in her own two hands. Ticks, model units, she faces -Z, +X is her right.
import {curve} from './math.mjs';
import {add,mul,dot,unit,cross,mix,frame,slerp,ramp,rad} from './math.mjs';
import {turn,sub} from './actor.mjs';

/** A direction: degrees to her right of straight ahead, and up. */
export const dir=(aside,up)=>[Math.sin(aside*rad)*Math.cos(up*rad),Math.sin(up*rad),-Math.cos(aside*rad)*Math.cos(up*rad)];
/** The scythe's own turn from the way to its head and the way its blade points. */
const upright=({up,blade})=>{const u=unit(up),b=unit(add(blade,mul(u,-dot(blade,u))));return frame(u,mul(b,-1))};
const axis=([a,b,c,d],[x,y,z])=>{const v=[a,b,c],t=mul(cross(v,[x,y,z]),2);return add([x,y,z],add(mul(t,d),cross(v,t)))};
const held=(at,q)=>({at,up:axis(q,[0,1,0]),blade:axis(q,[0,0,-1])});
/** From one hold to another, the short way round. */
export const passed=(a,b,k)=>held(mix(a.at,b.at,k),slerp(upright(a),upright(b),k));

/**
 * A stroke in one plane, from where its head points at the start through a second direction. The
 * blade leads. Gives [up, blade] for an angle.
 */
export function plane(from,through){
 const a=unit(from),b=unit(add(through,mul(a,-dot(through,a))));
 return w=>[add(mul(a,Math.cos(w*rad)),mul(b,Math.sin(w*rad))),add(mul(a,-Math.sin(w*rad)),mul(b,Math.cos(w*rad)))]}
/** A stroke round her over the floor: the head hangs, the blade lies flat. `side` 1 cuts to her right. */
export const low=side=>(aside,up)=>[dir(aside,up),[side*Math.cos(aside*rad),0,side*Math.sin(aside*rad)]];

/**
 * The way of the scythe: rows of [tick, place from between her shoulders, up, blade], where strokes
 * bring rows of their own, close together. Between them the turn runs on without a stop.
 */
export function track(rows){
 const places=curve(rows.map(([t,at])=>[t,...at]));
 // Neighbours as the same half of the sphere, so that the numbers run smoothly from one to the next.
 let last;const turns=curve(rows.map(([t,,up,blade])=>{let q=upright({up,blade});if(last&&dot(q,last)<0)q=mul(q,-1);last=q;return [t,...q]}));
 return t=>held(places(t),unit(turns(t)))}
/** Rows of a stroke: [tick, angle] and [tick, place], sampled close together. */
export function stroke(turns,when,where,every=.4){
 const a=curve(when),p=curve(where),from=when[0][0],to=when.at(-1)[0],n=Math.ceil((to-from)/every);
 return Array.from({length:n+1},(_,i)=>{const t=from+(to-from)*i/n;return [t,p(t),...turns(...a(t))]})}

/** Bend forward, twist to the left and lean, as a whole. Hips go first, then waist, then chest. */
export const spine=(rows,ahead=1.3)=>{
 const all=curve(rows);
 return t=>{
  const h=all(t+ahead),w=all(t+ahead*.45),c=all(t);
  const parts={hipsR:[-h[0]*.3,h[1]*.38,h[2]*.35],waist:[-w[0]*.34,w[1]*.27,w[2]*.33],chest:[-c[0]*.36,c[1]*.35,c[2]*.32]};
  // Her eyes stay on him.
  const sum=[0,1,2].map(i=>parts.hipsR[i]+parts.waist[i]+parts.chest[i]);
  return {...parts,head:[-sum[0]*.85,Math.max(-72,Math.min(72,-sum[1])),-sum[2]*.8]}}};

// Butt, heel, point and back of the blade, from the middle of the shaft.
const ends=[[-25.3,0],[36.5,0],[22,24],[36,14],[30,22],[16,24.5]];
export const lowest=({at,up,blade})=>Math.min(...ends.map(([u,b])=>at[1]+up[1]*u+blade[1]*b));
const FAR=14.9,NEAR=6;
/**
 * Puts the scythe where both her hands get to it, wherever her shoulders are, and over the floor.
 * While it is stuck it stays where the blow has left it, and she hangs on it.
 */
export function fit(T,root,shoulders,then){
 const yaw=root[3],s=T.scythe,grips=[T.hands.right.grip,T.hands.left.grip];
 const [r,l]=shoulders().map(p=>add(turn(p,yaw),root.slice(0,3)));
 let at=add(mul(add(r,l),.5),s.at);
 for(let i=0;i<14;i++)[r,l].forEach((from,j)=>{
  const v=sub(add(at,mul(s.up,grips[j])),from),far=Math.hypot(...v),want=Math.max(NEAR,Math.min(FAR,far));
  at=add(at,mul(v,(want-far)/far*.8))});
 const under=(s.floor??.5)-lowest({...s,at});
 if(under>0)at=add(at,[0,under,0]);
 let out={at,up:s.up,blade:s.blade};
 const k=T.stuck?.k??0;
 if(k>0){
  const b=then(T.stuck.at),{tilt=0,side=0}=T.stuck;
  // Turned about its point, which the floor holds.
  const point=add(add(b.at,mul(b.up,24)),mul(b.blade,23.5)),across=unit(cross(b.up,b.blade));
  const rock=v=>{let w=add(add(mul(v,Math.cos(tilt)),mul(cross(across,v),Math.sin(tilt))),mul(across,dot(across,v)*(1-Math.cos(tilt))));const c=Math.cos(side),q=Math.sin(side);return add(add(mul(w,c),mul(cross(b.blade,w),q)),mul(b.blade,dot(b.blade,w)*(1-c)))};
  const stuck={at:add(point,rock(sub(b.at,point))),up:rock(b.up),blade:rock(b.blade)};
  out=k>=1?stuck:passed(out,stuck,k)}
 return out}
