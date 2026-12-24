// Comparison sheets of the zombie's third round: every tier at one scale beside the player and today's boss, three
// quarter and front, and a close view of each head and upper body. node zombie_sheet.mjs -> ../drafts/zombie/
import fs from'node:fs';import zlib from'node:zlib';
import{Model}from'./lib.mjs';
import{scene,faces,text,stack,player}from'./zombie_lib.mjs';
import{zombie,TIERS}from'./zombie_tiers.mjs';
import{titan}from'./zombie_bosses.mjs';
import{centipede}from'./zombie_centipede.mjs';
const unpng=b=>{let w,h,d=[];for(let i=8;i<b.length;){const n=b.readUInt32BE(i),t=b.toString('latin1',i+4,i+8),c=b.subarray(i+8,i+8+n);if(t=='IHDR'){w=c.readUInt32BE(0);h=c.readUInt32BE(4)}if(t=='IDAT')d.push(c);i+=n+12}
 const r=zlib.inflateSync(Buffer.concat(d)),o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)o.set(r.subarray(y*(w*4+1)+1,(y+1)*(w*4+1)),y*w*4);return o};
/** A model back from its .bbmodel, for today's boss. */
function load(f){const d=JSON.parse(fs.readFileSync(f)),m=new Model(d.name,d.resolution.width,d.resolution.height,1),E={};for(const e of d.elements)(E[e.uuid]??=[]).push(e);
 const go=(b,p)=>{m.bone(b.name,p,b.origin,b.rotation);const me=m.bones.at(-1);for(const c of b.children)if(typeof c=='string'){const q=E[c],e=q.length>1?q.shift():q[0];
   me.cubes.push({name:e.name,from:e.from,size:e.to.map((v,i)=>Math.round(v-e.from[i])),pivot:e.origin,rotation:e.rotation||[0,0,0],inflate:e.inflate||0,uv:e.uv_offset})}else go(c,b.name)};
 d.outliner.forEach(b=>go(b,null));[m.tex,m.glow]=d.textures.map(t=>unpng(Buffer.from(t.source.split(',')[1],'base64')));return m}
const tiers=[...TIERS.map((_,t)=>zombie(t)),titan(),centipede()],today=load('../gravelord.bbmodel'),man=player(),names=[...TIERS,'netherite','nether star'].map(n=>n.toUpperCase()+' E'),D=Math.PI/180,dir='../drafts/zombie/';
const still=m=>({m,anim:m.anims?.idle?'idle':undefined,t:0});
const extent=(m,yaw,pitch)=>{const s=still(m);m.pose=s.anim?m.sample(s.anim,0):null;const a=yaw*D,p=pitch*D,P=faces(m).flatMap(f=>f.p),X=P.map(v=>Math.cos(a)*v[0]+Math.sin(a)*v[2]),Y=P.map(v=>Math.cos(p)*v[1]-Math.sin(p)*(-Math.sin(a)*v[0]+Math.cos(a)*v[2]));m.pose=null;
 return[Math.min(...X),Math.max(...X),Math.min(...Y),Math.max(...Y)]};
function sheet(yaw,file){const scale=6,list=[[man,'PLAYER'],[today,'BOSS TODAY'],...tiers.map((m,i)=>[m,names[i]])],E=list.map(([m])=>extent(m,yaw,5)),need=E.map((e,i)=>Math.max(e[1]-e[0],list[i][1].length*12/scale)),
 gap=5,W=Math.ceil((need.reduce((a,b)=>a+b)+gap*(list.length+1))*scale),H=Math.ceil(Math.max(...E.map(e=>e[3]))*scale)+110;let x=gap;
 const items=list.map(([m,n],i)=>{const it={...still(m),x:x+need[i]/2-(E[i][0]+E[i][1])/2,c:(x+need[i]/2)*scale,n};x+=need[i]+gap;return it});
 stack(dir+file,W,[{},{dark:1,bg:[16,18,28],floor:[10,11,14]}].map(look=>{const o=new Uint8ClampedArray(W*H*4);scene(o,W,H,items,{yaw,pitch:5,scale,base:H-70,...look});for(const i of items)text(o,W,i.n,i.c,H-30,3);return o}))}
sheet(215,'zombie.png');sheet(180,'zombie_front.png');
// ---- head and upper body at three times the scale
{const S=18,w=620,h=700,cell=(m,i,yaw)=>{const s=still(m);m.pose=s.anim?m.sample(s.anim,0):null;const P=faces(m).filter(f=>f.b=='head').flatMap(f=>f.p);
  const mid=[0,1,2].map(k=>(Math.min(...P.map(p=>p[k]))+Math.max(...P.map(p=>p[k])))/2),size=Math.max(...P.map(p=>p[1]))-Math.min(...P.map(p=>p[1])),a=yaw*D,sc=i>=4?Math.min(S,230/size):S;m.pose=null;
  const c=new Uint8ClampedArray(w*h*4);scene(c,w,h,[{...s,x:w/2/sc-(Math.cos(a)*mid[0]+Math.sin(a)*mid[2])}],{yaw,pitch:4,scale:sc,base:h*.36+Math.round(mid[1]*sc),floor:[92,98,108]});text(c,w,names[i],w/2,12,3);return c};
 const W=w*6,o=new Uint8ClampedArray(W*h*2*4);[200,235].forEach((yaw,r)=>tiers.forEach((m,i)=>{const c=cell(m,i,yaw);for(let y=0;y<h;y++)o.set(c.subarray(y*w*4,(y+1)*w*4),((r*h+y)*W+i*w)*4)}));stack(dir+'zombie_close.png',W,[o])}
for(const m of tiers){const b=m.bounds();console.log(m.id,'high',(b[1][1]/16).toFixed(1),'wide',((b[0][1]-b[0][0])/16).toFixed(1),'boxes',m.bones.flatMap(q=>q.cubes).length)}
