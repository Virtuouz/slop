// Turns the moves of her fight into what the game reads: for the combat engine a move and the path of
// her blade, for her model a clip, and for her light, the floor and the sounds a list of what happens
// when. All of a move is cut out of its own path from `begins` on, and that is tick 0 in every file.
//
// The combat engine counts in blocks, x to her left and z forward, from where she stands. She steps,
// so the clip and the path leave out where her feet have got to: `step` says that, and both add up.
import assert from 'node:assert/strict';
import {making,turning} from '../aveline_anims.mjs';
import {actor} from './actor.mjs';
import {fit} from './fencer.mjs';
import {placed,ploughed,sprayed} from './floor.mjs';
import {add,dot,mix,mul,man,quaternion,slerp} from './math.mjs';
import {first} from './first_plan.mjs';

const U=man.block,FINE=12;
const sub=(a,b)=>a.map((x,i)=>x-b[i]),round=(v,n)=>+v.toFixed(n)+0;
/** From her units and directions to the engine's. */
const there=([x,y,z])=>[-x/U,y/U,-z/U];
const turnedThere=([x,y,z,w])=>[-x,y,-z,w];

// What cuts, seen from the middle of her scythe's turning: up along the shaft and back from the blade.
const HUB=[0,11,-9];
const line=points=>points.map(([up,back])=>there([0,up+HUB[1],back+HUB[2]]).map(v=>round(v,3)));
export const EDGES={
 // Between the cutting edge and the back of the blade, from its point over its heel down the shaft.
 blade:{points:[[9,-15.5],[15.5,-15],[21.5,-12],[26.5,-7.5],[29,-1.5],[29.5,5],[27,11],[27,16],[14,9]],radius:.35},
 butt:{points:[[-36,9],[-27,9]],radius:.12},
 whole:{points:[[-36,9],[24,9],[27,16],[29.5,4],[29,-1.5],[26.5,-7.5],[21.5,-12],[15.5,-15],[9,-15.5]],radius:.35}};

/** The same turn, told in the angles nearest to those before. */
function nearest([x,y,z],last){
 let best=null,least=Infinity;
 for(const r of [[x,y,z],[x+180,180-y,z+180]]){
  const v=r.map((a,i)=>a+360*Math.round((last[i]-a)/360)),far=Math.hypot(...sub(v,last));
  if(far<least){least=far;best=v}}
 return best}

/**
 * The game goes straight from angle to angle, and near some turns that is another way than the short
 * one. There it gets places in between.
 */
function straight(keys){
 return keys.flatMap(([t,v],i)=>{
  if(!i)return [[t,v]];
  const [t0,v0]=keys[i-1],{off,way}=turning(v0,v);if(off<.3)return [[t,v]];
  let last=v0;return [1,2,3,4].map(j=>{last=j===4?v:nearest(way(j/4),last);return [t0+(t-t0)*j/4,last]})})}

/** Leaves out every key that the way between its neighbours says as well. */
export function thinned(keys,off){
 const keep=new Set([0,keys.length-1]),open=[[0,keys.length-1]];
 while(open.length){
  const [a,b]=open.pop();let worst=off,at=-1;
  for(let i=a+1;i<b;i++){
   const k=(keys[i][0]-keys[a][0])/(keys[b][0]-keys[a][0]);
   const d=Math.max(...keys[i][1].map((v,c)=>Math.abs(v-keys[a][1][c]-(keys[b][1][c]-keys[a][1][c])*k)));
   if(d>worst){worst=d;at=i}}
  if(at>0){keep.add(at);open.push([a,at],[at,b])}}
 return keys.filter((_,i)=>keep.has(i))}

/** So many ticks of a move go on under the next one, or into her stand. */
const FADES=8;
/** One move, from its `begins` to where nothing of it is seen any more. */
export function baked(m,name,{move,begins,out,edge={},damage,sounds=[]}){
 const act=actor(m,move.tell,move.ticks,{fit}),scythe=m.bones.find(b=>b.name==='scythe');
 const point=(M,p)=>[0,1,2].map(i=>dot(M.slice(i*4,i*4+3),p)+M[i*4+3]);
 // Her hips as they are drawn, which her legs may hold back from where they were meant to be.
 const start=[...act(begins).root.p],n=Math.ceil((Math.min(move.ticks,out+FADES)-begins)*4),keys={},path=[],step=[],stand=[],grips=[];
 const last={},corners=m.quads().filter(q=>q.b.includes('scythe')).flatMap(q=>q.p).map(p=>sub(p,add(scythe.pivot,HUB)));
 const rate=t=>[t,t/20];
 let turned;
 for(let i=0;i<=n;i++){
  const at=begins+i/4,[t,seconds]=rate(i/4),P=act(at),T=move.tell(at);
  m.pose=P;const M=m.matrix(scythe);m.pose=null;
  const root=P.root.p,by=[root[0],0,root[2]];
  turned=quaternion(M);if(path.length&&dot(turned,path.at(-1).q)<0)turned=mul(turned,-1);
  path.push({t,p:sub(point(M,scythe.pivot),by),q:turned,hub:point(M,add(scythe.pivot,HUB))});
  step.push([t,there([root[0]-start[0],0,root[2]-start[2]])]);
  grips.push([t,[T.hands.right.grip,T.hands.left.grip]]);
  P.root={r:P.root.r,p:[0,root[1],0]};
  for(const [bone,ch] of Object.entries(P))for(const [c,v] of Object.entries(ch)){
   const all=(keys[bone]??={})[c]??=[],row=Array.isArray(v)?v:[v];
   const value=c==='r'&&bone!=='root'?nearest(row,last[bone]??[0,0,0]):row;if(c==='r')last[bone]=value;
   all.push([seconds,value])}}
 // A bone that some of the poses leave alone is at rest in them.
 const clip={length:round(n/80,4),loop:'hold',keys:Object.fromEntries(Object.entries(keys).map(([bone,ch])=>[bone,Object.fromEntries(Object.entries(ch).map(([c,all])=>{
  assert.equal(all.length,n+1,`${name}: ${bone} ${c} is not told all the time`);
  const few=thinned(c==='r'&&bone!=='root'?straight(all):all,c==='r'?.25:c==='p'?.03:.005);return [c,c==='s'?few.map(([t,v])=>[t,v[0]]):few]}))]))};
 const ticks=round(out-begins,4);
 const graph={ways:[{to:'stroke'}],
  edges:Object.fromEntries([...new Set(move.hits.map(h=>edge[h.name]??'blade'))].map(e=>[e,line(EDGES[e].points)])),
  nodes:{stroke:{ticks,clip:'slop_bosses:aveline/'+name,tilt:0,
   step:thinned(step.filter(([t])=>t<=ticks).concat(step.some(([t])=>t===ticks)?[]:[[ticks,at(step,ticks)]]),.004).map(([t,v])=>[round(t,4),...v.map(x=>round(x,4))]),
   blows:move.hits.map(h=>({id:h.name,at:h.blow.map(t=>round(t-begins,3)),track:'main',edge:edge[h.name]??'blade',radius:EDGES[edge[h.name]??'blade'].radius,damage:damage[h.name]}))}}};
 // `stand` is where all this began, however far she has stepped since: what is on the floor stays there.
 const blade={tracks:{main:path.map(({t,p,q})=>[t,...there(p).map(v=>round(v,4)),...turnedThere(q).map(v=>round(v,5))]),
  stand:thinned(step.map(([t,v])=>[t,mul(v,-1)]),.002).map(([t,v])=>[t,...v.map(x=>round(x,4)),0,0,0,1])}};
 return {clip,graph,path:blade,scene:{...scene({move,begins,start,path,corners,sounds,steps:step.map(([,[x,,z]])=>[-x*U,-z*U])}),grips:thinned(grips,.05).map(([t,v])=>[t,...v.map(x=>round(x,2))])},corners}}

/** Between the rows [t, [..]] of a list. */
export function at(rows,t){
 const i=rows.findIndex(r=>r[0]>t);if(i<0)return rows.at(-1)[1];if(!i)return rows[0][1];
 const [a,b]=[rows[i-1],rows[i]],k=(t-a[0])/(b[0]-a[0]);return a[1].map((v,c)=>v+(b[1][c]-v)*k)}

// A place on the back of the blade. The way it goes is the length of her light.
const horn=[0,29.5,-8.5];
/** Her light, what breaks and what is heard. In her units and directions, from where she began. */
function scene({move,begins,start,path,corners,sounds,steps}){
 const here=([x,z])=>[round(x-start[0],2),round(z-start[2],2)],later=t=>round(t-begins,2);
 // Before it begins nothing breaks, so there the blade may wait where it is.
 const seen=t=>{const u=Math.max(0,Math.min(path.length-1,(t-begins)*4)),i=Math.min(path.length-2,Math.floor(u)),a=path[i],b=path[i+1],k=u-i;
  return [...mix(a.hub,b.hub,k),...slerp(a.q,b.q,k)]};
 const take={blade:[]},rows=[];let gone=0,last;
 for(let i=0;i<=move.ticks*FINE;i++){
  const t=i/FINE,pose=seen(t);
  take.blade.push({pose});
  const spot=placed(pose,horn);if(last)gone+=Math.hypot(...sub(spot,last))/(2*Math.PI*move.girth);last=spot;
  if(i%3||t<begins)continue;
  const {tail,heat,bite}=move.light(t),low=corners.map(p=>placed(pose,p)).reduce((a,q)=>q[1]<a[1]?q:a),foot=move.foot(t)??[low[0],low[2]];
  rows.push([later(t),round(tail,3),round(heat,3),round(bite,3),round(gone,4),...here(foot)])}
 const stones=[...move.stones??[],...(move.sprays??[]).flatMap(s=>sprayed(take,corners,s))];
 const blows=move.hits.map(h=>later(h.blow[0]));
 return {rows,step:thinned(path.map(({t},i)=>[t,steps[i]]),.03).map(([t,v])=>[t,...v.map(x=>round(x,2))]),starts:move.starts.map(later),
  ...move.breaks&&{breaks:[{at:later(move.breaks.at),until:later(move.breaks.until),force:move.breaks.force,foot:here(move.breaks.foot)}]},
  furrows:(move.furrows??[]).map(f=>f.map(([x,z,when,wide])=>[...here([x,z]),later(when),round(wide,2)])),
  stones:stones.map(([x,z,when,...rest])=>[...here([x,z]),later(when),...rest.map(v=>round(v,2))]),
  sounds:[...blows.map(t=>({at:round(Math.max(0,t-.6),2),sound:'swing'})),...sounds.map(([t,sound])=>({at:later(t),sound}))].sort((a,b)=>a.at-b.at)}}

/** All her moves by name. */
export function fight(m){
 const all={};m.stage=1;making(1);
 for(const [name,told] of Object.entries(first))all[name]=baked(m,name,told);
 m.stage=3;making(3);
 return all}
