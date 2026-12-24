// Frame strips of every animation from the side and three quarter: `node evoker_strips.mjs <folder>`.
import fs from'node:fs';
import{scene,text,stack,lowest}from'./evoker_lib.mjs';
import{evoker,TIERS}from'./evoker_tiers.mjs';
import{diamond}from'./evoker_diamond.mjs';
import{STRIKES}from'./evoker_anims.mjs';
import{Model}from'./kit.mjs';
const out=(process.argv[2]||'../drafts/evoker')+'/';fs.mkdirSync(out,{recursive:true});
const only=process.argv[3];
// as the game shows it: ward threads only under the ward, warnings only over a wind-up, the eyes last
function dressed(m,n,time){const S=STRIKES[n],c=Object.assign(Object.create(Model.prototype),m);
 c.bones=m.bones.map(b=>b.name=='ward_threads'&&n!='blood_ward'||/^shard_/.test(b.name)&&n!='rusted_halo'||b.name=='warn_halo'&&!(S&&time<S)||b.name=='warn_eyes'&&!(S&&time<S&&time>=S/2)?{...b,cubes:[]}:b);return c}
for(const[t,m]of[...TIERS.map((_,t)=>evoker(t)),diamond().m].entries()){
 const names=Object.keys(m.anims).filter(n=>t<3||!['fang_line','dark_congregation','iron_halo','crimson_verdict','grimoire_pages','blood_sigil','enrage'].includes(n));
 const S=t==3?3:4,cw=[46,50,58,66][t],ch=[58,64,74,82][t],W=cw*S*8,H=ch*S,panels=[];
 for(const n of names){const A=m.anims[n],N=8,ts=[...Array(N)].map((_,i)=>A.loop=='loop'?A.length*i/N:A.length*i/(N-1));
  let low=1e9;for(let i=0;i<=40;i++){m.pose=m.sample(n,A.length*i/40);low=Math.min(low,lowest(m,b=>!/^warn/.test(b)))}m.pose=null;console.log(TIERS[t]||'diamond',n,'lowest',low.toFixed(2));
  if(only&&only!=TIERS[t])continue;
  for(const yaw of[270,215]){const o=new Uint8ClampedArray(W*H*4);ts.forEach((time,i)=>{const one=new Uint8ClampedArray(cw*S*H*4);scene(one,cw*S,H,[{m:dressed(m,n,time),anim:n,t:time,x:cw/2}],{yaw,pitch:6,scale:S,base:H-14});for(let y=0;y<H;y++)o.set(one.subarray(y*cw*S*4,(y+1)*cw*S*4),(y*W+i*cw*S)*4)});
   text(o,W,`${n} ${A.length}s ${yaw==270?'side':'3-4'}`.replaceAll('_',' '),cw*S*1.3,4,2);panels.push(o)}}
 if(panels.length){stack(`${out}strips_${TIERS[t]||'diamond'}.png`,W,panels)}}
