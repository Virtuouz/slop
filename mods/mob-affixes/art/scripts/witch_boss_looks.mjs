// The witch's two bosses (#38): the Blight Matron (Netherite) and the Mother of Plagues (Nether Star), in the shapes
// the owner approved (witch_bosses.mjs). Adds what shows as a warning, the lighter edges for the night and the
// animations, and writes their looks to out/. ./install.sh witch_boss_looks
import fs from'node:fs';
import{png,rng}from'./lib.mjs';
import{sh}from'./kit.mjs';
import{embers,fire,flicker}from'./boss_kit.mjs';
import{netherite,netherStar}from'./witch_family.mjs';
import{animate,SPEEDS,ARRIVAL}from'./witch_boss_anims.mjs';

/** Her fire, from the dark edge of a tongue to its core. */
const GREEN=[[40,124,22],[68,178,32],[108,232,42],[156,255,66],[204,255,128]];
const glare=(f,w,h,r)=>(x,y)=>[...(r()<.35?[222,255,150]:[128,255,52]),1];
/** The box around a bone's cubes, at rest. */
function box(m,bone,name=/./){m.pose=null;const b=m.bones.find(q=>q.name==bone),P=[];
 for(const c of b.cubes)if(name.test(c.name))for(let i=0;i<3;i++)(P[i]??=[]).push(c.from[i],c.from[i]+c.size[i]);
 return{lo:P.map(v=>Math.min(...v)),hi:P.map(v=>Math.max(...v)),mid:P.map(v=>Math.round((Math.min(...v)+Math.max(...v))/2))}}
function warnings(m,star){const s=+star,burn=(n,parent,at,height,count,spread,width=5)=>{fire(m,parent,n,at.map(Math.round),{height,count,spread,width,ramp:GREEN});return n};
 const lamp=box(m,'lantern',/flame|lantern|brew|glass|light/),L=[lamp.mid[0],lamp.lo[1]-1,lamp.mid[2]];
 for(const[i,h,n,d]of[[1,[14,10][s],3,4],[2,[22,14][s],5,7],[3,[30,18][s],7,10]])burn('warn_lantern_'+i,'lantern',L,h,n,d,6);
 const hand=box(m,'vial'),H=[hand.mid[0],hand.lo[1]-1,hand.mid[2]];
 for(const[i,h,n,d]of[[1,[24,18][s],[4,3][s],[4,3][s]],[2,[40,30][s],[6,5][s],[7,7][s]]])burn('warn_hand_'+i,'hand_right',H,h,n,d,6);
 // what she has called wakes: the beasts' eyes and mouths
 if(star)for(const n of['head_hound','head_boar','head_toad','head_goat']){const b=box(m,n),[x]=b.mid,low=b.lo[1]+Math.round((b.hi[1]-b.lo[1])*.3),z=b.lo[2]-1,w=Math.round((b.hi[0]-b.lo[0])*.55),p='warn_'+n.slice(5);
  burn(p,n,[x,low+1,z+1],n=='head_goat'?14:22,4,w/2,6);m.cube(p,[x-w/2,low-1,z],[w,4,1],glare,{name:p});
  for(const d of[-1,1])m.cube(p,[x+d*w/2-2,b.hi[1]-6,z],[4,4,1],glare,{name:p});}
 else{m.bone('warn_beasts','torso',[0,60,8]);let i=0;for(const[bone,name]of[['hood_tip2',/animal/],['torso',/animal/]]){const b=box(m,bone,name),[x,,z]=b.mid;
   burn('warn_beasts_'+i++,'warn_beasts',[x,b.lo[1]+3,z],24,4,6);for(const d of[-3,2])m.cube('warn_beasts',[x+d,b.mid[1],b.lo[2]-1],[3,3,1],glare,{name:'warn_beasts'});}}
 // and last the fire stands up behind her, higher than anything else on her
 const top=box(m,'torso'),head=box(m,'head'),Z=Math.max(head.hi[2],top.mid[2])+3;m.bone('warn_crown','torso',[0,top.mid[1],Z]);
 [[0,[20,24][s],[40,46][s],7],[-[20,30][s],[4,6][s],[34,40][s],5],[[20,30][s],[2,4][s],[36,42][s],5]].forEach(([x,y,h,n],i)=>burn('warn_crown_'+i,'warn_crown',[x,head.lo[1]-20+y,Z],h,n,[7,9][s],6));
 const eyes=['warn_crown',...star?['warn_toad','warn_hound']:['warn_beasts']];
 const lantern=['warn_lantern_1','warn_lantern_2','warn_lantern_3'],wake=star?['warn_hound','warn_boar','warn_toad','warn_goat']:['warn_beasts'];
 const stages=[['warn_lantern_1','warn_hand_1'],['warn_lantern_2',...wake],['warn_crown','warn_hand_2']];
 return{default:stages,triple_hex:star?[['warn_hand_1','warn_hound'],['warn_boar','warn_goat'],['warn_toad','warn_hand_2']]:stages,potion_bolt:star?[['warn_hand_1','warn_hound'],['warn_hand_2','warn_boar']]:[['warn_hand_1'],['warn_hand_2']],lantern_ray:lantern.map(n=>[n]),
  smoke_step:[['warn_lantern_1'],['warn_lantern_2']],crow_swarm:[['warn_lantern_1'],wake],relight:lantern.map(n=>[n]),enrage:[wake,eyes,['warn_crown','warn_lantern_2']]}}

/** In the game a glow pixel has no strength, so a faint trace is left out and the rest glows fully. */
function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<.3*255)g.fill(0,i,i+4);else g[i+3]=255}

/** Puts the lit glass of her lantern on a bone of its own, with dark glass under it: the weak state scales the light away. */
function lantern(m){const b=m.bones.find(q=>q.name=='lantern'),lit=b.cubes.find(c=>c.name=='flame'),mid=lit.from.map((v,i)=>v+lit.size[i]/2),size=lit.size.map(v=>v-1);
 b.cubes.splice(b.cubes.indexOf(lit),1);m.bone('lantern_light','lantern',mid).bones.at(-1).cubes.push(lit);
 m.cube('lantern',mid.map((v,i)=>v-size[i]/2),size,()=>()=>[30,36,32,0],{name:'glass'})}
export function boss(star){const m=(star?netherStar:netherite)();
 // copies, as the lower looks share today's animations
 m.anims=Object.fromEntries(Object.entries(m.anims).map(([n,A])=>[n,{...A,keys:{...A.keys}}]));const warn=warnings(m,star);lantern(m);
 // packed once before: what is left of that layout would stay between the new places
 m.tex.fill(0);m.glow.fill(0);m.pack();solidGlow(m);
 // the outline at night: fewer and dimmer on the Mother, whose back would else be full of sticks by day
 embers(m,star?[106,130,94]:[158,190,136],star?.45:.75,17,b=>b.startsWith('warn'));
 // the Matron is a thin dark shape: a few more lines along her arms and back
 if(!star)embers(m,[158,190,136],.55,23,b=>!/^(arm|torso|hood)/.test(b));
 animate(m,star);flicker(m);
 return{m,settings:{size:star?3.2:2.1,shadow:star?2.8:1.6,speeds:{walk:SPEEDS[+star]},
  strikes:{...star&&{spawn:ARRIVAL},potion_bolt:1,triple_hex:2,lantern_ray:1.5,smoke_step:.5,crow_swarm:1,relight:1.2,enrage:1},warnings:warn,parts:{}}}}

function write({m,settings}){
 const names=new Set(m.bones.map(b=>b.name));
 for(const[k,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){if(!names.has(b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 for(const b of Object.values(settings.warnings).flat(2))if(!names.has(b))throw Error(`${m.id}: no bone ${b}`);
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'texture rows',m.used);
 const put=(f,data)=>{fs.mkdirSync(f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync(f,data)},a='out/assets';
 put(`${a}/looks/witch/${m.id}.json`,JSON.stringify(settings,null,2)+'\n');put(`${a}/geo/look/witch/${m.id}.geo.json`,JSON.stringify(m.geo())+'\n');
 put(`${a}/animations/look/witch/${m.id}.animation.json`,JSON.stringify(m.gecko())+'\n');
 put(`${a}/textures/entity/look/witch/${m.id}.png`,png(m.tw,m.th,m.tex));put(`${a}/textures/entity/look/witch/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 put(`out/looks/witch/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()))}
if(process.argv[1].endsWith('witch_boss_looks.mjs'))for(const star of[false,true])write(boss(star));
