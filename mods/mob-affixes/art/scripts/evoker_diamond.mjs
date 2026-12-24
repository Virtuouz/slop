// Diamond is today's boss: its model, texture and animations, plus the few parts and animations that the
// Diamond abilities need. evoker_tiers.mjs writes its files.
import fs from'node:fs';import zlib from'node:zlib';import{Model}from'./kit.mjs';import{strut,find,point,glowing,banner}from'./evoker_lib.mjs';
import{png}from'./lib.mjs';
import{animate,warnings,burst,fine,FINE}from'./evoker_anims.mjs';
const unpng=b=>{let w,h,d=[];for(let i=8;i<b.length;){const n=b.readUInt32BE(i),t=b.toString('latin1',i+4,i+8),c=b.subarray(i+8,i+8+n);if(t=='IHDR'){w=c.readUInt32BE(0);h=c.readUInt32BE(4)}if(t=='IDAT')d.push(c);i+=n+12}
 const r=zlib.inflateSync(Buffer.concat(d)),o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++){if(r[y*(w*4+1)])throw Error('png filter');o.set(r.subarray(y*(w*4+1)+1,(y+1)*(w*4+1)),y*w*4)}return o};
const BOSS=new URL('../archsummoner.bbmodel',import.meta.url),PAD=16;
export function diamond(){const d=JSON.parse(fs.readFileSync(BOSS)),{width:w,height:h}=d.resolution,m=new Model('evoker_diamond',w,h+PAD,129),E=Object.fromEntries(d.elements.map(e=>[e.uuid,e])),ids={};
 const go=(b,p)=>{m.bone(b.name,p,b.origin,b.rotation||[0,0,0]);ids[b.name]=b.uuid;const me=m.bones.at(-1);for(const c of b.children)if(typeof c=='string'){const e=E[c];me.cubes.push({name:e.name,from:e.from,size:e.to.map((v,i)=>Math.round((v-e.from[i])*1e4)/1e4),pivot:e.origin,rotation:e.rotation||[0,0,0],inflate:e.inflate||0,uv:e.uv_offset})}else go(c,b.name)};
 d.outliner.forEach(b=>go(b,null));
 const old=d.textures.map(t=>unpng(Buffer.from(t.source.split(',')[1],'base64')));[m.tex,m.glow]=old.map(px=>{const o=new Uint8ClampedArray(w*(h+PAD)*4);o.set(px);return o});
 // a strip of glowing red under the boss's texture, for the parts that only the abilities show
 for(let y=h;y<h+PAD;y++)for(let x=0;x<32;x++){const k=(y*w+x)*4,c=[130+(x*7+y*3)%40,14,18];m.tex.set([...c,255],k);m.glow.set([...c,190],k)}
 const originals=d.animations.map(a=>[a.name,{length:a.length,loop:a.loop,keys:Object.fromEntries(Object.values(a.animators).map(an=>[an.name,an.keyframes.reduce((o,k)=>{const c={rotation:'r',position:'p',scale:'s'}[k.channel],{x,y,z}=k.data_points[0],v=[+x,+y,+z];(o[c]||=[]).push([k.time,c=='r'?[-v[0],-v[1],v[2]]:c=='p'?[-v[0],v[1],v[2]]:v[0]]);o[c].sort((a,b)=>a[0]-b[0]);return o},{})]))}]);
 m.anims=Object.fromEntries(originals);
 const before=new Set(m.bones.map(b=>b.name)),red=null;
 const add=(bone,from,size,o={})=>find(m,bone).cubes.push({name:o.name||'warn',from,size,pivot:o.pivot||from.map((v,i)=>v+size[i]/2),rotation:o.rot||[0,0,0],inflate:o.inflate||0,uv:[0,h]});
 const front=(bone,name)=>{const c=find(m,bone).cubes.find(c=>c.name==name);return c.from[2]-c.inflate};
 {const c=find(m,'halo').pivot,z=Math.min(...find(m,'halo').cubes.map(c=>c.from[2]))-.6;m.bone('warn_halo','halo',c);for(const a of[20,60,90,120,160])add('warn_halo',[c[0]+11*Math.cos(a*Math.PI/180)-1,c[1]+11*Math.sin(a*Math.PI/180)-1,z],[2,2,1]);
  const hd=find(m,'head').pivot,f=front('head','face')-.3;m.bone('warn_eyes','head',hd);for(const x of[-2.2,1.2])add('warn_eyes',[x,hd[1]+3.6,f],[1,1,1],{inflate:-.15});}
 // blood_ward: red threads out of the chest, gone when the last vex is
 {const P=[0,27,-4];m.bone('ward_threads','torso',P);for(const[x,y,z]of[[-9,33,-7],[8,35,-6],[-11,22,-6],[10,19,-7],[1,38,-8],[-3,15,-7]]){const v=[x-P[0],y-P[1],z-P[2]],l=Math.round(Math.hypot(...v)),[a,b,c]=v.map(k=>k/Math.hypot(...v));
   add('ward_threads',[P[0]-.5,P[1],P[2]-.5],[1,l,1],{name:'thread',inflate:-.2,pivot:P,rot:[Math.asin(c)*180/Math.PI,0,Math.atan2(-a,b)*180/Math.PI]})}}
 // the rusted halo's pieces, in the ring's own metal
 m.waist=+(1.95*1.45*16*.55).toFixed(2);{const uv=find(m,'halo').cubes.find(c=>c.name=='ring').uv;burst(m,(bone,from,size,pivot,rot,i)=>find(m,bone).cubes.push({name:'shard',from,size,pivot,rotation:rot,inflate:0,uv:i%3?uv:[0,h]}),11.5,2)}
 banner(m,10,10,15);
 const added=animate(m,3),extra=m.bones.filter(b=>!before.has(b.name));
 // ---- the .bbmodel: the boss's file with the new bones, cubes and animations added
 const src=m.bbmodel(),sid={},byName={};const walk=(n,f)=>{f(n);for(const c of n.children)if(typeof c!='string')walk(c,f)};
 for(const o of src.outliner)walk(o,n=>{sid[n.name]=n});for(const o of d.outliner)walk(o,n=>byName[n.name]=n);
 const take=n=>{ids[n.name]=n.uuid;byName[n.name]=n;for(const c of n.children)if(typeof c=='string')d.elements.push(src.elements.find(e=>e.uuid==c));else take(c)};
 for(const b of extra)if(before.has(b.parent)){byName[b.parent].children.push(sid[b.name]);take(sid[b.name])}
 for(const a of src.animations)if(added.includes(a.name)){a.animators=Object.fromEntries(Object.values(a.animators).map(an=>[ids[an.name],an]));d.animations.push(a)}
 // the small boxes move to their _fine bones, in the file and in the model
 {const E2=Object.fromEntries(d.elements.map(e=>[e.uuid,e]));let n=0;const split=g=>{const small=g.children.filter(c=>typeof c=='string'&&FINE.test(E2[c].name));g.children.forEach(c=>{if(typeof c!='string')split(c)});
   if(small.length){g.children=g.children.filter(c=>!small.includes(c));g.children.push({name:g.name+'_fine',origin:g.origin,rotation:[0,0,0],uuid:`fine0000-0000-4000-a000-${String(n++).padStart(12,'0')}`.replace('fine','f19e'),export:true,isOpen:false,visibility:true,children:small})}};
  d.outliner.forEach(split);fine(m)}
 d.name=d.model_identifier=m.id;d.resolution.height=h+PAD;d.textures=src.textures;
 glowing(m);d.textures[1].source='data:image/png;base64,'+png(m.tw,m.th,m.glow).toString('base64');
 return{m,d,added}}
/** Its own file holds the boss's too: else a lower look's walk would come before the boss's. */
export function diamondAnimations({m,added}){
 const boss=JSON.parse(fs.readFileSync(new URL('../../src/main/resources/assets/slop_mob_affixes/animations/entity/archsummoner.animation.json',import.meta.url)));
 const mine=Object.create(Model.prototype);mine.anims=Object.fromEntries(added.map(k=>[k,m.anims[k]]));const g=mine.gecko();g.animations={...boss.animations,...g.animations};return g}
