// Run with node after her files are written. What the player sees must be what hits him: the clip, thinned
// out as the game gets it, against the path of the blade, and the edges that cut against her scythe.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {build} from '../aveline.mjs';
import {dot,man,mul,add} from './math.mjs';
import {placed} from './floor.mjs';
import {at} from './bake.mjs';
import {first} from './first_plan.mjs';

const home=new URL('../../../src/main/resources/',import.meta.url),read=n=>JSON.parse(fs.readFileSync(new URL(n,home)));
const clips=read('assets/slop_bosses/animations/entity/aveline.animation.json').animations;
const m=build(false);m.stage=1;
const scythe=m.bones.find(b=>b.name==='scythe'),far=(a,b)=>Math.hypot(...a.map((v,i)=>v-b[i]));
const spot=(b,p)=>{const M=m.matrix(b);return [0,1,2].map(i=>dot(M.slice(i*4,i*4+3),p)+M[i*4+3])};
const corners=m.quads().filter(q=>q.b.includes('scythe')).flatMap(q=>q.p).map(p=>add(p,mul(scythe.pivot,-1)));
/** Between two points of the edge as well. */
const apart=(p,line)=>Math.min(...line.slice(1).map((b,i)=>{const a=line[i],d=add(b,mul(a,-1)),k=Math.max(0,Math.min(1,dot(add(p,mul(a,-1)),d)/dot(d,d)));return far(p,add(a,mul(d,k)))}));
const HAND=.1;
for(const [name,{edge={}}] of Object.entries(first)){
 const clip=clips['fight_'+name].bones,graph=read(`data/slop_bosses/slop_combat/graph/aveline/${name}.json`),{main}=read(`data/slop_bosses/slop_combat/path/aveline/${name}.json`).tracks,{grips}=read(`assets/slop_bosses/move/aveline/${name}.json`);
 const rows=ch=>Object.entries(ch??{}).map(([t,{vector}])=>[+t*20,vector]),keys=Object.fromEntries(Object.entries(clip).map(([b,c])=>[b,{r:rows(c.rotation),p:rows(c.position),s:rows(c.scale)}]));
 let off=[0],held=[0];
 for(let t=0;t<=main.at(-1)[0];t+=.125){
  m.pose=Object.fromEntries(Object.entries(keys).map(([b,c])=>[b,{...c.r.length&&{r:at(c.r,t).map((v,i)=>i<2?-v:v)},...c.p.length&&{p:at(c.p,t).map((v,i)=>(i<1?-v:v)/4)},...c.s.length&&{s:at(c.s,t)[0]}}]));
  const i=Math.min(main.length-2,Math.floor(t*4)),k=t*4-i,[a,b]=[main[i],main[i+1]],q=a.slice(4).map((v,c)=>v+(b[c+4]-v)*k),l=Math.hypot(...q);
  const pose=[...a.slice(1,4).map((v,c)=>v+(b[c+1]-v)*k),...q.map(v=>v/l)];
  for(const p of [[0,36,0],[0,22,-24],[0,-25,0]]){
   const w=placed(pose,[-p[0]/man.block,p[1]/man.block,-p[2]/man.block]),seen=spot(scythe,add(scythe.pivot,p)),d=far([-seen[0]/man.block,seen[1]/man.block,-seen[2]/man.block],w);
   if(d>off[0])off=[d,t]}
  // Her hands have to stay on the shaft: a fist is 2.2 units from its middle to the wrist.
  at(grips.map(([t,...v])=>[t,v]),t).forEach((g,j)=>{const hand=m.bones.find(b=>b.name===(j?'hand_left':'hand_right')),d=Math.abs(far(spot(hand,hand.pivot),spot(scythe,add(scythe.pivot,[0,g,0])))-2.2);if(d>held[0])held=[d,t]})}
 console.log(name,'the picture is off by',off.map(v=>v.toFixed(3)).join(' blocks at '),'a hand by',held.map(v=>v.toFixed(2)).join(' units at '));
 assert(off[0]<HAND,name);
 for(const blow of graph.nodes.stroke.blows){
  const line=graph.edges[blow.edge].map(([x,y,z])=>[-x*man.block,y*man.block,-z*man.block]);
  // Those corners the drafts were judged by.
  const cuts=corners.filter(([,y,z])=>blow.edge==='butt'?y-11<-28:blow.edge==='whole'?true:y-11>14||z+9<-6),worst=Math.max(...cuts.map(p=>apart(p,line)/man.block-blow.radius));
  console.log('  ',blow.id,blow.at.join(' to '),'metal beyond the edge',worst.toFixed(2));
  assert(worst<HAND+.05,name+' '+blow.id)}}
