// The witch's two bosses (#38): the Blight Matron (Netherite) and the Mother of Plagues (Nether Star), in the shapes
// the owner approved (witch_bosses.mjs). Adds what shows as a warning, the lighter edges for the night and the
// animations, and writes their looks to out/. ./install.sh witch_boss_looks
import fs from'node:fs';
import{png,rng}from'./lib.mjs';
import{sh}from'./kit.mjs';
import{netherite,netherStar}from'./witch_family.mjs';
import{animate,SPEEDS}from'./witch_boss_anims.mjs';

/** Her green fire as a flame: a broad pale root that breaks into thin tongues, highest in the middle. */
const tongue=(f,w,h,r)=>{const tip=[...Array(w)].map((_,x)=>{const off=Math.abs((x+.5)/w*2-1);return Math.floor(h*Math.min(.92,off**1.3*.7+(Math.floor(x/2)%2?.3:0)*r()+r()*.18))}),mid=(w-1)/2;
 return(x,y)=>{if(f=='up'||f=='down'||y<tip[x]||y>h-3&&Math.abs(x-mid)>w*.36)return[0,0,0,0,0];const up=1-y/h,off=Math.abs(x-mid)/(w/2),
  c=up<.34&&off<.45?[222,255,150]:up<.6&&off<.75||y>tip[x]+4&&r()<.55?[128,255,52]:[48,150,30];return[...sh(c,.9+r()*.15),1]}};
const glare=(f,w,h,r)=>(x,y)=>[...(r()<.35?[222,255,150]:[128,255,52]),1];
/** Two sheets crossed, standing on this point. */
const blaze=(m,bone,[x,y,z],w,h,deep=w)=>{m.cube(bone,[x-w/2,y,z-.5],[w,h,1],tongue,{name:bone});const d=Math.round(deep);
 m.cube(bone,[x-.5,y,z-d/2],[1,h,d],tongue,{name:bone})};
/** The box around a bone's cubes, at rest. */
function box(m,bone,name=/./){m.pose=null;const b=m.bones.find(q=>q.name==bone),P=[];
 for(const c of b.cubes)if(name.test(c.name))for(let i=0;i<3;i++)(P[i]??=[]).push(c.from[i],c.from[i]+c.size[i]);
 return{lo:P.map(v=>Math.min(...v)),hi:P.map(v=>Math.max(...v)),mid:P.map(v=>Math.round((Math.min(...v)+Math.max(...v))/2))}}
function warnings(m,star){const s=+star,part=(n,parent,at)=>{m.bone(n,parent,at);return n};
 const lamp=box(m,'lantern',/flame|lantern|brew|glass|light/),L=[lamp.mid[0],lamp.lo[1]-2,lamp.mid[2]];
 for(const[i,w,h]of[[1,[10,14][s],[14,20][s]],[2,[18,24][s],[26,34][s]],[3,[28,36][s],[40,52][s]]])blaze(m,part('warn_lantern_'+i,'lantern',L),[L[0],L[1]-i*2,L[2]],w,h);
 const hand=box(m,'vial'),H=[hand.mid[0],hand.lo[1]-1,hand.mid[2]];
 for(const[i,w,h]of[[1,[9,11][s],[13,16][s]],[2,[18,22][s],[26,30][s]]])blaze(m,part('warn_hand_'+i,'hand_right',H),[H[0],H[1]-i*2,H[2]],w,h);
 // what she has called wakes: the beasts' eyes and throats
 const beasts=star?['head_hound','head_boar','head_toad','head_goat']:[];
 if(star)for(const n of beasts){const b=box(m,n),[x]=b.mid,low=b.lo[1]+Math.round((b.hi[1]-b.lo[1])*.3),z=b.lo[2]-1,w=Math.round((b.hi[0]-b.lo[0])*.45);
  const p=part('warn_'+n.slice(5),n,[x,low,z]);m.cube(p,[x-w/2,low,z],[w,3,1],glare,{name:p});blaze(m,p,[x,low+1,z+2],w,[14,18][s]);
  for(const d of[-1,1])m.cube(p,[x+d*w/2-2,b.hi[1]-6,z],[4,4,1],glare,{name:p});}
 else{const p=part('warn_beasts','torso',[0,60,8]);for(const[bone,name]of[['hood_tip2',/animal/],['torso',/animal/]]){const b=box(m,bone,name),[x,,z]=b.mid;
   blaze(m,p,[x,b.lo[1]+2,z],12,22);for(const d of[-3,2])m.cube(p,[x+d,b.mid[1],b.lo[2]-1],[3,3,1],glare,{name:p});}}
 // and last the fire stands up behind her, higher than anything else on her
 const top=box(m,'torso'),head=box(m,'head'),Z=Math.max(head.hi[2],top.mid[2])+3,c=part('warn_crown','torso',[0,top.mid[1],Z]);
 for(const[x,y,w,h]of[[0,[22,26][s],[26,32][s],[50,56][s]],[-[22,32][s],[6,8][s],[18,26][s],[44,50][s]],[[22,32][s],[4,6][s],[18,26][s],[48,54][s]]])blaze(m,c,[x,head.lo[1]-20+y,Z],w,h,w*.4);
 const eyes=['warn_crown',...star?['warn_toad','warn_hound']:['warn_beasts']];
 const lantern=['warn_lantern_1','warn_lantern_2','warn_lantern_3'],wake=star?['warn_hound','warn_boar','warn_toad','warn_goat']:['warn_beasts'];
 const stages=[['warn_lantern_1','warn_hand_1'],['warn_lantern_2',...wake],['warn_crown','warn_hand_2']];
 return{default:stages,triple_hex:stages,potion_bolt:[['warn_hand_1'],['warn_hand_2']],lantern_ray:lantern.map(n=>[n]),
  smoke_step:[['warn_lantern_1'],['warn_lantern_2']],crow_swarm:[['warn_lantern_1'],wake],relight:lantern.map(n=>[n]),enrage:[wake,eyes,['warn_crown','warn_lantern_2']]}}

/** A dim pale line along the upper edges of whatever nothing else lies over, so that the outline shows at night. */
function edges(m,color,cover,seed,skip){m.pose=null;const r=rng(seed),Q=m.quads().filter(q=>!skip(q.b)),top=new Map();
 const lerp=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),on=(q,u,v)=>lerp(lerp(q.p[0],q.p[1],u),lerp(q.p[3],q.p[2],u),v),cell=p=>Math.floor(p[0]/2)+','+Math.floor(p[2]/2);
 for(const q of Q){if(q.n[1]<.3)continue;const[,,w,h]=q.uv;for(let i=0;i<=w;i++)for(let j=0;j<=h;j++){const p=on(q,i/w,j/h),k=cell(p);if(!(top.get(k)>=p[1]))top.set(k,p[1])}}
 for(const q of Q){const[tx,ty,w,h]=q.uv;if(w<3||h<3||q.n[1]<-.3||q.n[1]>.75)continue;
  const sides=[[w,i=>[i,0],i=>[(i+.5)/w,0]],[h,i=>[w-1,i],i=>[1,(i+.5)/h]],[w,i=>[i,h-1],i=>[(i+.5)/w,1]],[h,i=>[0,i],i=>[0,(i+.5)/h]]];
  const height=([n,,at])=>on(q,...at(0))[1]+on(q,...at(n-1))[1],[n,px,at]=sides.reduce((a,b)=>height(b)>height(a)+.01?b:a);let lit=r()<cover;
  for(let i=0;i<n;i++){if(r()<.3)lit=r()<cover;const p=on(q,...at(i));if(!lit||p[1]<(top.get(cell(p))??-1e9)-2.5)continue;
   const[x,y]=px(i),k=((ty+y)*m.tw+tx+x)*4;if(m.tex[k+3]){const v=r()<.2?sh(color,1.3):color;m.tex.set([...v,255],k);m.glow.set([...v,255],k)}}}}
/** In the game a glow pixel has no strength, so a faint trace is left out and the rest glows fully. */
function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<.3*255)g.fill(0,i,i+4);else g[i+3]=255}

export function boss(star){const m=(star?netherStar:netherite)();
 // copies, as the lower looks share today's animations
 m.anims={...m.anims};const warn=warnings(m,star);m.pack();solidGlow(m);edges(m,[168,198,150],.85,17,b=>b.startsWith('warn'));animate(m,star);
 return{m,settings:{size:star?3.2:2.1,shadow:star?2.8:1.6,speeds:{walk:SPEEDS[+star]},
  strikes:{potion_bolt:1,triple_hex:2,lantern_ray:1.5,smoke_step:.5,crow_swarm:1,relight:1.2,enrage:1},warnings:warn,parts:{}}}}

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
