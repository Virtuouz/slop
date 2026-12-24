// The evoker family side by side, third round: `node evoker_sheet.mjs <folder>` reads the .bbmodel files and
// writes evoker.png (three quarter), evoker_front.png and evoker_close.png.
import fs from'node:fs';import zlib from'node:zlib';import{Model}from'./kit.mjs';
import{scene,text,stack,player}from'./evoker_lib.mjs';
const out=(process.argv[2]||'../drafts/evoker')+'/';fs.mkdirSync(out,{recursive:true});
const unpng=b=>{let w,h,d=[];for(let i=8;i<b.length;){const n=b.readUInt32BE(i),t=b.toString('latin1',i+4,i+8),c=b.subarray(i+8,i+8+n);if(t=='IHDR'){w=c.readUInt32BE(0);h=c.readUInt32BE(4)}if(t=='IDAT')d.push(c);i+=n+12}
 const r=zlib.inflateSync(Buffer.concat(d)),o=new Uint8ClampedArray(w*h*4);for(let y=0;y<h;y++){if(r[y*(w*4+1)])throw Error('png filter');o.set(r.subarray(y*(w*4+1)+1,(y+1)*(w*4+1)),y*w*4)}return o};
function load(f){const d=JSON.parse(fs.readFileSync(f)),m=new Model(d.name,d.resolution.width,d.resolution.height,1),E=Object.fromEntries(d.elements.map(e=>[e.uuid,e]));
 const go=(b,p)=>{m.bone(b.name,p,b.origin,b.rotation);const me=m.bones.at(-1);for(const c of b.children)if(typeof c=='string'){const e=E[c];me.cubes.push({name:e.name,from:e.from,size:e.to.map((v,i)=>Math.round((v-e.from[i])*1e4)/1e4),pivot:e.origin,rotation:e.rotation||[0,0,0],inflate:e.inflate||0,uv:e.uv_offset})}else go(c,b.name)};
 d.outliner.forEach(b=>go(b,null));m.bones.forEach(b=>{if(/^warn_|^ward_threads$|^shard_/.test(b.name))b.cubes=[]});[m.tex,m.glow]=d.textures.map(t=>unpng(Buffer.from(t.source.split(',')[1],'base64')));return m}
const look=n=>load(`../looks/evoker/evoker_${n}.bbmodel`);
const cells=[[player(),'PLAYER'],[load('../archsummoner.bbmodel'),'BOSS TODAY'],...['leather','gold','iron','diamond','netherite','nether_star'].map(n=>[look(n),(n=='nether_star'?'SLEEPING GOD':n.toUpperCase())+' E'])];
function row(yaw,scale=6){const a=yaw*Math.PI/180,E=cells.map(([m])=>{const P=m.quads().flatMap(q=>q.p);const X=P.map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]);return[Math.min(...X),Math.max(...X),Math.max(...P.map(p=>p[1]))]});
 const w=E.map((e,i)=>Math.max(e[1]-e[0],cells[i][1].length*9/scale)+7),W=Math.ceil(w.reduce((p,q)=>p+q,7)*scale),H=Math.ceil(Math.max(...E.map(e=>e[2]))*scale)+90;
 let x=4;const items=cells.map(([m],i)=>{const c=x+w[i]/2;x+=w[i];return{m,x:c-(E[i][0]+E[i][1])/2,c:c*scale}}),o=new Uint8ClampedArray(W*H*4);
 scene(o,W,H,items,{yaw,pitch:5,scale,base:H-52});items.forEach((it,i)=>text(o,W,cells[i][1],it.c,H-28,3));return[W,[o]]}
for(const[file,yaw]of[['evoker.png',215],['evoker_front.png',180]])stack(out+file,...row(yaw));
// head and upper body of each tier at three times the scale
{const C=560,H=620,S=18,list=cells.slice(1),panel=([m,name],yaw)=>{const head=m.quads().filter(q=>q.b=='head').flatMap(q=>q.p),mid=i=>(Math.min(...head.map(p=>p[i]))+Math.max(...head.map(p=>p[i])))/2,a=yaw*Math.PI/180,o=new Uint8ClampedArray(C*H*4),s=name.startsWith('SLEEP')||name.startsWith('NETHERITE')?13:S;
  scene(o,C,H,[{m,x:C/2/s-Math.cos(a)*mid(0)-Math.sin(a)*mid(2)}],{yaw,pitch:4,scale:s,base:H*.36+mid(1)*s,floor:[92,98,108]});text(o,C,name,C/2,10,3);return o};
 const lines=[215,180].map(yaw=>{const c=list.map(v=>panel(v,yaw)),o=new Uint8ClampedArray(C*list.length*H*4);c.forEach((p,i)=>{for(let y=0;y<H;y++)o.set(p.subarray(y*C*4,(y+1)*C*4),(y*C*list.length+i*C)*4)});return o});
 stack(out+'evoker_close.png',C*list.length,lines);}
