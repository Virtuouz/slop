// Small tools for the paths of her moves. Ticks, model units, she faces -Z and +X is her right.
import {ease} from '../aveline_anims.mjs';

/** The game draws her larger than she is made. So in her own units the player is smaller. */
export {SIZE} from '../aveline_lib.mjs';
import {SIZE} from '../aveline_lib.mjs';
export const man={half:4.8/SIZE,tall:28.8/SIZE,eyes:26/SIZE,block:16/SIZE};

export const rad=Math.PI/180;
export const ramp=(t,a,b)=>ease(Math.max(0,Math.min(1,(t-a)/(b-a))));
export const window=(t,a,b,c,d)=>ramp(t,a,b)*(1-ramp(t,c,d));
export const add=(a,b)=>a.map((x,i)=>x+b[i]),mul=(a,f)=>a.map(v=>v*f);
export const dot=(a,b)=>a.reduce((s,x,i)=>s+x*b[i],0),unit=a=>mul(a,1/Math.hypot(...a));
export const cross=([a,b,c],[x,y,z])=>[b*z-c*y,c*x-a*z,a*y-b*x];
export const mix=(a,b,f)=>add(mul(a,1-f),mul(b,f));

// Keep moving through the intermediate drawings. Zero speed at a reversal.
export function curve(rows){
 const slope=(a,b,j)=>(b[j]-a[j])/(b[0]-a[0]);
 const tangent=(i,j)=>{
  if(i===0||i===rows.length-1)return 0;
  const a=slope(rows[i-1],rows[i],j),b=slope(rows[i],rows[i+1],j);
  return a*b<=0?0:2*a*b/(a+b)};
 const tangents=rows.map((row,i)=>row.map((_,j)=>tangent(i,j)));
 return t=>{
  const i=rows.findIndex(row=>row[0]>t);
  if(i<1)return rows[i===0?0:rows.length-1].slice(1);
  const a=rows[i-1],b=rows[i],dt=b[0]-a[0],u=(t-a[0])/dt;
  return a.map((v,j)=>v+(b[j]-v)*ease(u)+dt*u*(1-u)*((1-u)*tangents[i-1][j]-u*tangents[i][j])).slice(1)}}

/** Of a matrix written row by row, four to a row, of any size. */
export function quaternion(M){
 const k=1/Math.hypot(M[0],M[4],M[8]),[a,b,c,,d,e,f,,g,h,i]=M.map(v=>v*k);
 const tr=a+e+i;
 if(tr>0)return unit([h-f,c-g,d-b,tr+1]);
 if(a>=e&&a>=i)return unit([1+a-e-i,b+d,c+g,h-f]);
 if(e>i)return unit([b+d,1+e-a-i,f+h,c-g]);
 return unit([c+g,f+h,1+i-a-e,d-b])}
export const frame=(up,back)=>{const axis=cross(up,back);return quaternion([0,1,2].flatMap(j=>[axis[j],up[j],back[j],0]))};
export function slerp(a,b,f){
 let c=dot(a,b);
 if(c<0){b=mul(b,-1);c=-c}
 if(c>.9999)return unit(mix(a,b,f));
 const t=Math.acos(c);
 return add(mul(a,Math.sin(t*(1-f))/Math.sin(t)),mul(b,Math.sin(t*f)/Math.sin(t)))}
