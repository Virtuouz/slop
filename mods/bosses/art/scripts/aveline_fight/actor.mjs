// Her second look on the stand. Everything is told in the room, not from her: a foot that stands
// and a blade that is stuck stay where they are, and her body gives way. Ticks, model units.
//
// The blows are paths of hips, spine, hands, scythe and feet, and know no costume. A model with the
// same main joints can wear them: see `measures`. Angles and times stay.
import {pose,hang,between,ease,fingers} from '../aveline_anims.mjs';
import {add,mul,dot,unit,cross,ramp,rad} from './math.mjs';

/**
 * The body the paths were written for, in model units. For another model change these, scale the
 * places of root, hands and feet by its hips and arms, and set anew how high the shaft is held.
 */
export const measures={
 hips:24,shoulders:35,apart:8.1,
 // From shoulder to wrist, and from hip to the ground.
 arm:13.5,claws:13.5,leg:24,
 // How far the claw closes beyond its wrist, and the talons reach beyond it.
 fist:7.1,talons:16};

/** Where the points of her claw are, in the model at rest: by bone, the thumb last. */
export function points(m){
 const tips={};
 for(const {p,b} of m.quads())if(/^s23_claw_.b$/.test(b))for(const q of p)if(!tips[b]||q[1]<tips[b][0][1]-.01)tips[b]=[q];else if(q[1]<tips[b][0][1]+.01)tips[b].push(q);
 for(const b in tips)tips[b]=mul(tips[b].reduce(add),1/tips[b].length);
 return tips}

export const sub=(a,b)=>a.map((x,i)=>x-b[i]);
/** From her own directions into the room, for a turn to the left in degrees. */
export const turn=([x,y,z],yaw)=>{const c=Math.cos(yaw*rad),s=Math.sin(yaw*rad);return [c*x+s*z,y,c*z-s*x]};
/** Turned about an axis, in degrees. */
export function spun(v,axis,angle){
 const n=unit(axis),c=Math.cos(angle*rad),s=Math.sin(angle*rad);
 return add(add(mul(v,c),mul(cross(n,v),s)),mul(n,dot(n,v)*(1-c)))}
/** The turn that brings a to b, done to v. */
export function carried(v,a,b){
 const n=cross(a,b),l=Math.hypot(...n);
 return l<1e-5?v:spun(v,n,Math.atan2(l,dot(a,b))/rad)}

/**
 * A foot that steps: [time, x, height, z] are the places where it stands, `up` how high it lifts
 * on the way to each, `for` how long the way takes, ending at the time given.
 */
export function steps(rows){
 return t=>{
  let i=rows.findLastIndex(r=>r.at<=t);
  if(i<0)i=0;
  const a=rows[i],b=rows[i+1];
  if(!b)return a.to;
  const start=b.at-b.for;
  if(t<=start)return a.to;
  const k=(t-start)/b.for,p=between(a.to,b.to,ease(k));
  return [p[0],p[1]+(b.up??4)*Math.sin(Math.PI*Math.min(1,k*1.04))**1.4*(k>.96?0:1),p[2]]}}

/**
 * tell(t): root [x, up, z, turn], hipsR, waist, chest, head, feet.right and .left as places in the
 * room or `own` ones that go with her, scythe {at, up, blade} in the room, hands. Her body moves
 * until her right hand is on the shaft. In her first look both hands are hers, and `fit` (fencer.mjs)
 * holds the scythe where both reach it. `claw` is whether her left one is the big one. `leash` says how far a claw in the floor pulls her along. Both tails and the cloth hang by their weight and lag.
 */
export function actor(m,tell,ticks,{fit,claw=!fit}={}){
 const bone=n=>m.bones.find(b=>b.name===n);
 const spot=(n,p=bone(n).pivot)=>{const M=m.matrix(bone(n));return [0,1,2].map(i=>dot(M.slice(i*4,i*4+3),p)+M[i*4+3])};
 const long=(a,b)=>Math.hypot(...sub(bone(a).pivot,bone(b).pivot));
 // As far as her claw gets from its shoulder; the fist closes a little beyond the wrist.
 const reach=long('arm_left','forearm_left')+long('forearm_left','hand_left')+(claw?measures.fist:2.2);
 const is={hips:bone('leg_right').pivot[1],shoulders:bone('arm_right').pivot[1],apart:Math.abs(bone('arm_right').pivot[0]-bone('arm_left').pivot[0]),
  arm:long('arm_right','forearm_right')+long('forearm_right','hand_right'),claws:reach-(claw?measures.fist:2.2)};
 for(const k in is)if(Math.abs(is[k]-measures[k])>.3)console.warn(`measures.${k} is ${measures[k]}, the model has ${is[k].toFixed(2)}`);
 const still=hang(()=>0),tips=points(m),DEEP=1.1,frozen=new Map();
 const local=(T,root,hair)=>{
  const [x,y,z,yaw]=root,home=p=>turn(sub(p,[x,y,z]),-yaw);
  const feet=Object.fromEntries(['right','left'].map(s=>{
   const f=T.feet[s],k=f.free??0,stands=f.at?home(f.at):null;
   return [s,{at:k===0?stands:k===1||!stands?f.own:between(stands,f.own,k),pole:f.pole}]}));
  const hands={right:{pole:[1,-.2,.5],...T.hands.right},left:{...claw&&{palm:1,sinks:true},...T.hands.left}},shut=T.hands.left.hold??0;
  // The fingers spread first and close late, once the shaft is in the palm.
  if(claw)hands.left.claw=fingers(Math.min(1,(T.hands.left.open??.3)*1.1+.7*Math.sin(Math.PI*shut)*(shut<.98)),ramp(shut,.55,1));
  if(hands.left.room){hands.left.at=between(hands.left.at,home(hands.left.room),hands.left.there??1)}
  return {hips:[0,0,0],hipsR:T.hipsR,waist:T.waist,chest:T.chest,head:T.head,wing:[0,0,0],feet,hands,
   scythe:{at:home(T.scythe.at),up:turn(T.scythe.up,-yaw),blade:turn(T.scythe.blade,-yaw)},
   ...hair??still}};
 function solve(t,hair,slide){
  const T=tell(t),root=[...T.root];
  let d,P;
  if(fit)T.scythe=fit(T,root,h=>{const P=pose(m,local({...T,scythe:{at:[0,30,-12],up:[0,1,0],blade:[1,0,0]}},root,hair));m.pose=P;const s=[spot('arm_right'),spot('arm_left')];m.pose=null;return s},u=>{if(!frozen.has(u))frozen.set(u,solve(u).T.scythe);return frozen.get(u)});
  for(let i=0;i<12;i++){
   d=local(T,root,hair);
   if(T.leash>.001){
    // Her claw is fast in the floor: where her arm ends, she goes along, and the scythe with her.
    P=pose(m,d);m.pose=P;
    const short=mul(turn(sub(d.hands.left.at,spot('hand_left')),root[3]),T.leash);m.pose=null;
    T.scythe={...T.scythe,at:add(T.scythe.at,short)};
    for(let c=0;c<3;c++)root[c]+=short[c];
    d=local(T,root,hair)}
   if(slide!==undefined)d.hands.left.grip=slide;
   P=pose(m,d);
   // Where the shaft would have to be for her hand, against where it is.
   const off=sub(add(P.scythe.p,bone('scythe').pivot),d.scythe.at),l=Math.hypot(...off);
   if(l<.02)break;
   const o=turn(off,root[3]),free=Math.max(T.feet.right.free??0,T.feet.left.free??0);
   // On her feet she can only lean towards it, so she has to go farther for the same reach.
   const flat=o[0]*o[0]+o[2]*o[2],more=Math.min(4,(l*l)/Math.max(flat,.05*l*l)),k=free+(1-free)*more;
   root[0]-=o[0]*k;root[2]-=o[2]*k;root[1]-=o[1]*free}
  if((T.hands.left.hold??0)>.02&&slide===undefined){
   // Her claw takes the shaft where it can reach it, as near as may be to where it should.
   m.pose=P;const from=spot('arm_left');m.pose=null;
   const up=unit(d.scythe.up),foot=dot(sub(from,d.scythe.at),up),far=Math.hypot(...sub(add(d.scythe.at,mul(up,foot)),from));
   const span=Math.sqrt(Math.max(0,reach*reach-far*far)),want=T.hands.left.grip;
   const near=Math.max(foot-span,Math.min(foot+span,want));
   if(Math.abs(near-want)>.01)return solve(t,hair,near)}
  P.root={r:[0,root[3],0],p:root.slice(0,3)};
  // Points that meet the floor bend forwards on it, one by one.
  if(claw&&(T.hands.left.hold??0)<.5){
   m.pose=P;
   for(const [b,tip] of Object.entries(tips)){
    const base=b.slice(0,-1)+'a',r=[...P[base].r],low=turnBy=>{P[base].r=[r[0]+turnBy,r[1],r[2]];return spot(b,tip)[1]+DEEP};
    if(low(0)>=0)continue;
    let a=0,c=70;if(low(c)<0)continue;
    for(let i=0;i<9;i++){const h=(a+c)/2;if(low(h)<0)a=h;else c=h}
    low(c)}
   m.pose=null}
  return {P,root,T}}
 // First without hair, to know how her head and hips go. Then every link of a tail follows its
 // own spring: it hangs, is left behind by the way it goes, and swings on past.
 const hz=12,n=ticks*hz,plain=[];
 for(let i=-1;i<=n;i++){
  const {P,root}=solve(Math.max(0,i/hz));
  m.pose=P;
  plain.push({root,head:spot('head'),hips:spot('hips'),at:{}});
  const M=m.matrix(bone('head'));
  plain.at(-1).tilt=[0,1,2].map(r=>[M[r*4],M[r*4+1],M[r*4+2]]);
  m.pose=null}
 const chains={right:['tails','right',7,'head',.85,.1],left:['tails','left',7,'head',.7,.075]};
 for(const k of ['sr','sl','rr','rl','fr','fl'])chains[k]=['cloth',k,still.cloth[k].length,'hips',1.1,.1];
 // The banner is heavy: it comes late, stays low, and swings on for long.
 Object.assign(chains,{b:['cloth','b',4,'hips',.55,.06],br:['cloth','br',4,'hips',.5,.07],bl:['cloth','bl',4,'hips',.46,.07]});
 const state={},hair=[];
 for(let i=0;i<=n;i++){
  const now=plain[i+1],old=plain[Math.max(0,i)],out={tails:{},cloth:{flag:[[0,-1,.25]],back:still.cloth.back}};
  for(const [name,[kind,key,count,from,quick,air]] of Object.entries(chains)){
   const speed=mul(sub(now[from],old[from]),hz),w=(now.root[3]-old.root[3])*hz*rad;
   const links=state[name]??=[...Array(count)].map((_,j)=>({d:unit(turn(still[kind][key][j],now.root[3])),v:[0,0,0]}));
   links.forEach((l,j)=>{
    const rest=unit(turn(still[kind][key][j],now.root[3]));
    // It is carried along with her, the lower links also round with her turn.
    let drag=mul(add(speed,[w*rest[2]*4*j,0,-w*rest[0]*4*j]),-air);
    const much=Math.hypot(...drag);
    drag=mul(drag,1.5/(1.5+much));
    const want=unit(add(rest,drag)),o=quick*(1-.07*j);
    for(let c=0;c<3;c++){l.v[c]+=(o*o*(want[c]-l.d[c])-1.15*o*l.v[c])/hz;l.d[c]+=l.v[c]/hz}
    l.d=unit(l.d)});
   out[kind][key]=links.map(l=>turn(l.d,-now.root[3]))}
  out.tails.face=[0,.15,1];
  hair.push(out)}
 const act=t=>{
  const i=Math.max(0,Math.min(n,Math.round(t*hz)));
  return solve(t,hair[i]).P};
 /** How far the shaft pulls her from where she was told to be, for tuning. */
 act.pulled=t=>{const {root,T}=solve(t);return sub(root,T.root).slice(0,3)};
 return act}
