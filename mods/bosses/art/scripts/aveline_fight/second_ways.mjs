// One of her moves put somewhere else in the room, and one pose passing into another. Her second
// stage needs both: her claw takes over in the middle of what she does.
import {ease} from '../aveline_anims.mjs';
import {add,mul,mix,dot,cross,unit,frame,slerp} from './math.mjs';
import {turn} from './actor.mjs';

// A place and a turn on the floor: [x, z, yaw].
const put=([x,z,yaw],p)=>add(turn(p,yaw),[x,0,z]);
/** A place in that room. */
export const flat=(F,[x,z])=>{const p=put(F,[x,0,z]);return [p[0],p[2]]};
/** The same pose standing there. */
export function moved(F,T){
 const foot=f=>f.at?{...f,at:put(F,f.at)}:f,{root,scythe:s,hands,feet}=T;
 const p=put(F,root.slice(0,3)),left={...hands.left};
 if(left.room)left.room=put(F,left.room);
 return {...T,root:[...p,root[3]+F[2]],scythe:{...s,at:s.near?turn(s.at,F[2]):put(F,s.at),up:turn(s.up,F[2]),blade:turn(s.blade,F[2])},hands:{...hands,left},feet:{right:foot(feet.right),left:foot(feet.left)}}}

const eased=(a,b,k)=>typeof a==='number'?a+((b??a)-a)*k:Array.isArray(a)?a.map((v,i)=>eased(v,b?.[i],k)):a&&typeof a==='object'?Object.fromEntries(Object.keys(a).map(n=>[n,eased(a[n],b?.[n],k)])):a;
/** What one of two poses doesn't say, so that both say the same things. */
const whole=(T,other)=>{
 const l=T.hands.left,o=other.hands.left,root=T.root,own=l.at??o.at;
 const left={...l,at:own,hold:l.hold??0,grip:l.grip??o.grip??-8,room:l.room??add(turn(own,root[3]),root.slice(0,3)),there:l.room?l.there??1:0,
  dir:l.dir??o.dir??[0,-1,0],aimed:l.dir?1:0};
 return {...T,leash:T.leash??0,hands:{...T.hands,left}}};

const upright=({at,up,blade})=>{const u=unit(up),b=unit(add(blade,mul(u,-dot(blade,u))));return {at,q:frame(u,mul(b,-1))}};
const axis=([a,b,c,d],[x,y,z])=>{const v=[a,b,c],t=mul(cross(v,[x,y,z]),2);return add([x,y,z],add(mul(t,d),cross(v,t)))};
// Butt, heel, point and back of the blade, from her grip.
const ends=[[-25.3,0],[44.7,0],[22,24],[40,17],[34,24]];
const lowest=({at,up,blade})=>Math.min(...ends.map(([u,b])=>at[1]+up[1]*u+blade[1]*b));
/** The scythe goes the short way round from one hold into the next, and over the floor. */
function carriedOver(a,b,k){
 const A=upright(a),B=upright(b),q=slerp(A.q,B.q,k),s={at:mix(a.at,b.at,k),up:axis(q,[0,1,0]),blade:axis(q,[0,0,-1])};
 const floor=Math.min(.6,lowest(a)*(1-k)+lowest(b)*k),low=lowest(s);
 if(low<floor)s.at=add(s.at,[0,floor-low,0]);
 return s}
/** Two poses in the room, one passing into the other. */
export const passing=(a,b,k,late=k)=>{const A=whole(a,b),B=whole(b,a),T=eased(A,B,k);T.scythe=carriedOver(A.scythe,B.scythe,late);return T};
