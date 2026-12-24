// Round 3 sheets: the line at one scale beside the player and today's boss, and a close view of each head.
// Run from art/scripts: node skeleton_round3_sheet.mjs <output folder>
import fs from'node:fs';import zlib from'node:zlib';
import{Model}from'./lib.mjs';
import{text,scene,player}from'./skeleton_lib.mjs';
import{fixed,grid,night}from'./skeleton_view.mjs';
import{skeleton,TIERS}from'./skeleton_mage.mjs';
import{look}from'./skeleton_tiers.mjs';
import{leviathan}from'./skeleton_leviathan.mjs';
const dir=process.argv[2];
const unpng=b=>{let w,h,d=[];for(let i=8;i<b.length;){const n=b.readUInt32BE(i),t=b.toString('latin1',i+4,i+8),c=b.subarray(i+8,i+8+n);if(t=='IHDR'){w=c.readUInt32BE(0);h=c.readUInt32BE(4)}if(t=='IDAT')d.push(c);i+=n+12}
 const r=zlib.inflateSync(Buffer.concat(d)),o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++)o.set(r.subarray(y*(w*4+1)+1,(y+1)*(w*4+1)),y*w*4);return o};
/** Today's boss, read from its .bbmodel, untouched. */
function load(f){const d=JSON.parse(fs.readFileSync(f)),m=new Model(d.name,d.resolution.width,d.resolution.height,1),E=Object.fromEntries(d.elements.map(e=>[e.uuid,e]));
 const go=(b,p)=>{m.bone(b.name,p,b.origin,b.rotation);const me=m.bones.at(-1);for(const c of b.children)if(typeof c=='string'){const e=E[c];if(e)me.cubes.push({name:e.name,from:e.from,size:e.to.map((v,i)=>Math.round((v-e.from[i])*1e4)/1e4),pivot:e.origin,rotation:e.rotation||[0,0,0],inflate:e.inflate||0,uv:e.uv_offset})}else go(c,b.name)};
 d.outliner.forEach(b=>go(b,null));m.tex=unpng(Buffer.from(d.textures[0].source.split(',')[1],'base64'));m.glow=unpng(Buffer.from(d.textures[1].source.split(',')[1],'base64'));return m}
const man=fixed(player()),today=fixed(load('../bone_sovereign.bbmodel')),looks=[...TIERS.map((_,t)=>t<4?look(t):skeleton(t)),leviathan()].map(fixed);
for(const m of looks)m.bones=m.bones.filter(b=>!/^warn/.test(b.name));// runes show only while a spell winds up
const names=['LEATHER E','GOLD E','IRON E','DIAMOND E','NETHERITE E','NETHER STAR E'];
const rest=m=>m.anims?{...m.sample('idle',0)}:null;
const extent=(m,yaw,pose)=>{const a=yaw*Math.PI/180;m.pose=pose;const q=m.quads().flatMap(f=>f.p.filter(p=>p[1]>=-.5));m.pose=null;const x=q.map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]),y=q.map(p=>p[1]);return[Math.min(...x),Math.max(...x),Math.max(...y),Math.min(...y)]};
function row(list,yaw,scale,look={}){const spans=list.map(([m,label])=>{const e=extent(m,yaw,rest(m));return{m,label,e,w:Math.max(e[1]-e[0],(label.length*8+10)/scale)}});
 const gap=10,need=spans.reduce((n,s)=>n+s.w+gap,gap),w=Math.ceil(need*scale),H=Math.ceil(Math.max(...spans.map(s=>s.e[2]))*scale)+80;let x=gap;
 const items=spans.map(s=>{const it={m:s.m,pose:rest(s.m),x:x+(s.w-(s.e[1]-s.e[0]))/2-s.e[0],c:(x+s.w/2)*scale,label:s.label};x+=s.w+gap;return it});
 const o=new Uint8ClampedArray(w*H*4);scene(o,w,H,items,{yaw,pitch:6,scale,base:H-56,clip:1,...look});for(const i of items)text(o,w,i.label,i.c,H-28,2);return{o,w,H}}
/** Rows of unequal width, padded on the right. */
function sheet(file,rows){const W=Math.max(...rows.map(r=>r.w)),pad=r=>{const o=new Uint8ClampedArray(W*r.H*4);for(let i=0;i<o.length;i+=4)o.set([92,98,108,255],i);for(let y=0;y<r.H;y++)o.set(r.o.subarray(y*r.w*4,(y+1)*r.w*4),y*W*4);return{o,w:W,H:r.H}};grid(file,rows.map(r=>[pad(r)]))}
// all of them on one ground line at one scale, by day and again at night
for(const[yaw,file]of[[218,'skeleton.png'],[180,'skeleton_front.png']]){const all=[[man,'PLAYER'],[today,'BOSS TODAY'],...looks.map((m,i)=>[m,names[i]])];
 sheet(`${dir}/${file}`,[row(all,yaw,4.6),row(all,yaw,4.6,night)]);}
// ---- head and upper body at three times the scale of the sheets
const close=(i,yaw)=>{const m=looks[i],pose=rest(m),W=640,H=640;m.pose=pose;const all=m.quads(),head=all.filter(f=>f.b=='head'||f.b=='jaw').flatMap(f=>f.p);m.pose=null;
 const a=yaw*Math.PI/180,sx=p=>Math.cos(a)*p[0]+Math.sin(a)*p[2],mid=v=>(Math.max(...v)+Math.min(...v))/2;
 const scale=[23,22,22,17,10,5.5][i],cx=mid(head.map(sx)),top=Math.max(...head.map(p=>p[1])),o=new Uint8ClampedArray(W*H*4);
 scene(o,W,H,[{m,pose,x:W/2/scale-cx}],{yaw,pitch:5,scale,base:80+top*scale});text(o,W,names[i],W/2,10,3);return{o,w:W,H}};
grid(`${dir}/skeleton_close.png`,[[0,1,2].map(i=>close(i,200)),[3,4,5].map(i=>close(i,200))]);
for(const[i,m]of looks.entries()){const q=m.quads().flatMap(f=>f.p.filter(p=>p[1]>=0));console.log(names[i],[0,1,2].map(k=>{const v=q.map(p=>p[k]);return((Math.max(...v)-Math.min(...v))/16).toFixed(2)}).join(' x '),'boxes',m.bones.reduce((n,b)=>n+b.cubes.length,0))}
