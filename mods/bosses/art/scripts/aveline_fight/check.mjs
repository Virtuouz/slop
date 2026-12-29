// Run with node after her files are written. What the player sees must be what hits him: the clip, thinned
// out as the game gets it, against the path of the blade, and the edges that cut against her scythe.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {build} from '../aveline.mjs';
import {dot,man,mul,add} from './math.mjs';
import {placed} from './floor.mjs';
import {at} from './bake.mjs';
import {first} from './first_plan.mjs';
import {second} from './second_plan.mjs';
import {third} from './third_plan.mjs';
import {points} from './actor.mjs';

const home=new URL('../../../src/main/resources/',import.meta.url),read=n=>JSON.parse(fs.readFileSync(new URL(n,home)));
const clips=read('assets/slop_bosses/animations/entity/aveline.animation.json').animations;
const m=build(false),tips=points(m);
const scythe=m.bones.find(b=>b.name==='scythe'),far=(a,b)=>Math.hypot(...a.map((v,i)=>v-b[i]));
const spot=(b,p)=>{const M=m.matrix(b);return [0,1,2].map(i=>dot(M.slice(i*4,i*4+3),p)+M[i*4+3])};
const corners=m.quads().filter(q=>q.b.includes('scythe')).flatMap(q=>q.p).map(p=>add(p,mul(scythe.pivot,-1)));
/** Between two points of the edge as well. */
const apart=(p,line)=>Math.min(...line.slice(1).map((b,i)=>{const a=line[i],d=add(b,mul(a,-1)),k=Math.max(0,Math.min(1,dot(add(p,mul(a,-1)),d)/dot(d,d)));return far(p,add(a,mul(d,k)))}));
const HAND=.1,LOOSE=.4;
// What of her cuts besides the scythe: its bone, and the joints and points that are on its edge.
const OWN={claw:['hand_left','s23_claw_1b','s23_claw_2b','s23_claw_3b','s23_claw_4b','s23_claw_5b'],leg_right:['shin_right','tip_right'],leg_left:['shin_left','tip_left'],body:['hips','chest','head']};
for(const [name,{edge={},move,begins},look] of [...Object.entries(first).map(e=>[...e,1]),...Object.entries(second).map(e=>[...e,2]),...Object.entries(third).map(e=>[...e,3])]){
 m.stage=look;
 const clip=clips['fight_'+name].bones,graph=read(`data/slop_bosses/slop_combat/graph/aveline/${name}.json`),tracks=read(`data/slop_bosses/slop_combat/path/aveline/${name}.json`).tracks,{main}=tracks,{grips}=read(`assets/slop_bosses/move/aveline/${name}.json`);
 const rows=ch=>Object.entries(ch??{}).map(([t,{vector}])=>[+t*20,vector]),keys=Object.fromEntries(Object.entries(clip).map(([b,c])=>[b,{r:rows(c.rotation),p:rows(c.position),s:rows(c.scale)}]));
 let off=[0],held=[0];const loose={};
 for(let t=0;t<=main.at(-1)[0];t+=.125){
  m.pose=Object.fromEntries(Object.entries(keys).map(([b,c])=>[b,{...c.r.length&&{r:at(c.r,t).map((v,i)=>i<2?-v:v)},...c.p.length&&{p:at(c.p,t).map((v,i)=>(i<1?-v:v)/4)},...c.s.length&&{s:at(c.s,t)[0]}}]));
  const along=track=>{const i=Math.min(track.length-2,Math.floor(t*4)),k=t*4-i,[a,b]=[track[i],track[i+1]],q=a.slice(4).map((v,c)=>v+(b[c+4]-v)*k),l=Math.hypot(...q);
   return [...a.slice(1,4).map((v,c)=>v+(b[c+1]-v)*k),...q.map(v=>v/l)]},pose=along(main);
  for(const p of [[0,36,0],[0,22,-24],[0,-25,0]]){
   const w=placed(pose,[-p[0]/man.block,p[1]/man.block,-p[2]/man.block]),seen=spot(scythe,add(scythe.pivot,p)),d=far([-seen[0]/man.block,seen[1]/man.block,-seen[2]/man.block],w);
   if(d>off[0])off=[d,t]}
  // While they strike, the points of her claw and all else that cuts of her have to be on its edge.
  for(const b of graph.nodes.stroke.blows)if(OWN[b.track]&&t>=b.at[0]&&t<=b.at[1]){
   const at=along(tracks[b.track]),line=graph.edges[b.edge].map(p=>placed(at,p));
   for(const n of OWN[b.track]){const o=m.bones.find(x=>x.name===n),p=spot(o,tips[n]??o.pivot);
    // On the floor her talons bend away.
    if(tips[n]&&p[1]<3)continue;
    const d=apart([-p[0]/man.block,p[1]/man.block,-p[2]/man.block],line);if(d>(loose[b.id]??[0])[0])loose[b.id]=[d,t,n]}}
  // Her hands have to stay on the shaft while she holds it: a fist is 2.2 units from its middle to the wrist.
  if(move.gone&&t+begins>move.gone[0]-.2&&t+begins<move.gone[1])continue;
  at(grips.map(([t,...v])=>[t,v]),t).slice(0,look===1?2:1).forEach((g,j)=>{const hand=m.bones.find(b=>b.name===(j?'hand_left':'hand_right')),d=Math.abs(far(spot(hand,hand.pivot),spot(scythe,add(scythe.pivot,[0,g,0])))-2.2);if(d>held[0])held=[d,t]})}
 console.log(name,'the picture is off by',off.map(v=>v.toFixed(3)).join(' blocks at '),'a hand by',held.map(v=>v.toFixed(2)).join(' units at '));
 assert(off[0]<HAND,name);
 for(const [id,[d,t,n]] of Object.entries(loose)){console.log('  ',id,n,'is off its edge by',d.toFixed(2),'at',t);assert(d<LOOSE,name+' '+id)}
 for(const blow of graph.nodes.stroke.blows){
  if(OWN[blow.track]||blow.edge==='furrow')continue;
  const line=graph.edges[blow.edge].map(([x,y,z])=>[-x*man.block,y*man.block,-z*man.block]);
  // Those corners the drafts were judged by.
  const cuts=corners.filter(([,y,z])=>blow.edge==='butt'?y-11<-28:blow.edge==='whole'?true:y-11>14||z+9<-6),worst=Math.max(...cuts.map(p=>apart(p,line)/man.block-blow.radius));
  console.log('  ',blow.id,blow.at.join(' to '),'metal beyond the edge',worst.toFixed(2));
  assert(worst<HAND+.05,name+' '+blow.id)}}
