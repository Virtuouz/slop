// Writes what the game needs into the mod: a model and a picture for each pack, its icon, and the window's picture.
//   OUT=<folder with work/trace, built from mods/vigils/art/scripts/trace.cpp> node export.mjs
import fs from'node:fs';import{Tracer,png,mul,rot,tr,about,app,hex,noise}from'../../../vigils/art/scripts/kit.mjs';import{ORDER,build,PACKS}from'./packs.mjs';
const ASSETS=new URL('../../src/main/resources/assets/slop_packs/',import.meta.url),write=(f,d)=>{const u=new URL(f,ASSETS);fs.mkdirSync(new URL('.',u),{recursive:true});fs.writeFileSync(u,d)};
const FACES=['north','east','west','south','up','down'];
// What the straps have to reach around: nothing, armor, or folded wings. The pack itself only moves back.
const FITS={plain:{},armor:{g:1},wings:{d:1.6}};
// What hangs, and how far it swings: forward and back, sideways.
const SWAY={bag:[.5,.25],roll:[.12,.1],cup:[1,.7],bell1:[1,1],bell2:[1,1],hair:[.6,.35]};
// Where a small one is fastened.
const HOLD={leather:[4,16],copper:[0,22],iron:[0,22],steel:[0,22],diamond:[0,20],netherite:[0,23]};
const r4=v=>Math.round(v*1e4)/1e4;
function one(n){
 const m=PACKS[n](),back=m.back,own=m.bones.get('body').cubes.length,fits={};
 for(const[f,o]of Object.entries(FITS)){const q=PACKS[n](o);fits[f]=r4(q.back);if(f!='plain'){m.bone('body_'+f,'body',[0,24,0]);m.bones.get('body_'+f).cubes=q.bones.get('body').cubes}
  // The pack must be the same in all three but for where it hangs.
  for(const[b,B]of m.bones)if(!b.startsWith('body')&&q.bones.has(b))B.cubes.forEach((c,i)=>{const d=q.bones.get(b).cubes[i];if(c.size.some((v,k)=>v!=d.size[k])||Math.abs(d.from[2]-c.from[2]-(q.back-back))>1e-6||c.from[0]!=d.from[0]||c.from[1]!=d.from[1])throw Error(n+' '+b+' differs')})}
 m.pack();
 const all=[];for(const b of m.bones.values())b.cubes.forEach(c=>{const M=mul(m.matrix(b.name),about(c.pivot,c.rotation)),opaque=new Set(FACES),drawn=new Set;for(const t of m.texels)if(t.c==c){if(m.tex[t.k*4+3]<255)opaque.delete(t.f);if(m.tex[t.k*4+3]>0)drawn.add(t.f)}all.push({b,c,M,solid:opaque.size==6,drawn})});
 const group=b=>b.name.startsWith('body')?b.name:SWAY[b.name]?b.name:'pack';
 // The corners of a cube, and whether a point is well inside of it.
 const inv=M=>{const R=[M[0],M[4],M[8],M[1],M[5],M[9],M[2],M[6],M[10]],t=[M[3],M[7],M[11]];return p=>{const q=p.map((v,i)=>v-t[i]);return[0,1,2].map(i=>R[i*3]*q[0]+R[i*3+1]*q[1]+R[i*3+2]*q[2])}};
 for(const a of all){a.inv=inv(a.M);a.lo=a.c.from.map(v=>v-a.c.inflate);a.hi=a.c.from.map((v,i)=>v+a.c.size[i]+a.c.inflate)}
 const inside=(p,a)=>{const q=a.inv(p);return q.every((v,i)=>v>a.lo[i]+.02&&v<a.hi[i]-.02)};
 const at={north:(u,v)=>[u,v,0],south:(u,v)=>[u,v,1],east:(u,v)=>[1,v,u],west:(u,v)=>[0,v,u],up:(u,v)=>[u,1,v],down:(u,v)=>[u,0,v]};
 let faces=0,left=0;const groups={};
 for(const a of all){const g=group(a.b),{lo,hi}=a,hide=all.filter(o=>o!=a&&o.solid&&(group(o.b)==g||(group(o.b)=='pack'&&!g.startsWith('body')&&false)));let mask=0,big=0;
  FACES.forEach((f,i)=>{if(!a.drawn.has(f))return;faces++;const N=9;let seen=false;for(let x=0;x<N&&!seen;x++)for(let y=0;y<N&&!seen;y++){const q=at[f]((x+.5)/N,(y+.5)/N),p=app(a.M,q.map((v,k)=>lo[k]+v*(hi[k]-lo[k])));seen=!hide.some(o=>inside(p,o))}if(seen){mask|=1<<i;left++}});
  if(!mask)continue;const s=[...a.c.size].sort((x,y)=>y-x);if(s[0]*s[1]>=14)big=1;
  (groups[g]??=[]).push([...a.M.map(r4),...lo.map(r4),...hi.map(r4),...a.c.size,...a.c.uv,mask,big])}
 const out={comment:'Written by mods/packs/art/scripts/export.mjs',texture:[m.tw,m.th],back:fits,hold:HOLD[n],groups:Object.entries(groups).map(([name,boxes])=>{const o={name};if(SWAY[name]){const b=m.bones.get(name);o.pivot=name=='bag'?[4,16,back+2]:name=='hair'?[0,20,back+3]:b.pivot.map(r4);o.sway=SWAY[name]}o.boxes=boxes;return o})};
 // How large it is, and how near it comes to the back of a head that looks up.
 const pts=all.filter(a=>!a.b.name.startsWith('body')).flatMap(a=>[0,1,2,3,4,5,6,7].map(k=>app(a.M,[0,1,2].map(i=>k>>i&1?a.hi[i]:a.lo[i]))));out.box=[Math.min,Math.max].flatMap(f=>[0,1,2].map(i=>r4(f(...pts.map(p=>p[i])))));
 let near=99;for(const a of all)if(!a.b.name.startsWith('body'))for(let x=0;x<=8;x++)for(let y=0;y<=8;y++)for(let z=0;z<=8;z++){const p=app(a.M,[x,y,z].map((v,i)=>a.lo[i]+v/8*(a.hi[i]-a.lo[i])));if(p[1]>24.5&&p[1]<33&&Math.abs(p[0])<4.5)near=Math.min(near,p[2])}
 out.near=near==99?0:r4(near);
 let s=JSON.stringify(out,null,1).replace(/\[\s+([^\[\]]*?)\s+\]/g,(_,q)=>'['+q.replace(/\s+/g,' ')+']');
 write(`pack_models/${n}.json`,s+'\n');write(`textures/entity/pack/${n}.png`,png(m.tw,m.th,m.tex));console.log(n,m.tw+'x'+m.th,all.length+' cubes',faces+' faces, drawn '+left,'far',Object.values(groups).flat().filter(b=>b.at(-1)).length,'box',...out.box,'near',out.near)}
// The icons, drawn as on the sheet the owner approved.
const T=new Tracer();async function icon(n){const m=build(n),W=32,L=n=='leather',cam=L?{eye:[4.2,12.6,300],to:[4.2,12.6,0],ortho:8}:{eye:[0,18.4,300],to:[0,18.4,0],ortho:16},q=m.quads().filter(q=>q.o[2]>1.9),r=await T.draw(W,W,cam,{quads:q,tex:[m.texture()],env:{zen:[255,0,255],sun:[-.5,.8,.9],aoR:5}},1),k=[0,1,2].map(i=>r.d[i]),px=new Uint8ClampedArray(W*W*4);
 const a=i=>[0,1,2].some(c=>Math.abs(r.d[i*3+c]-k[c])>6);for(let y=0;y<W;y++)for(let x=0;x<W;x++){const i=y*W+x;if(a(i))px.set([r.d[i*3],r.d[i*3+1],r.d[i*3+2],255],i*4);else if([[1,0],[-1,0],[0,1],[0,-1]].some(([u,v])=>x+u>=0&&x+u<W&&y+v>=0&&y+v<W&&a((y+v)*W+x+u)))px.set([22,18,20,255],i*4)}
 write(`textures/item/${n}_pack.png`,png(W,W,px))}
// The window: dark leather, seams and iron, in the colors of our workbenches. 256 pixels, cut up by PackScreen.
function windowPicture(){const S=256,px=new Uint8ClampedArray(S*S*4),set=(x,y,c)=>px.set([...c,255],(y*S+x)*4),rect=(x,y,w,h,f)=>{for(let j=0;j<h;j++)for(let i=0;i<w;i++)set(x+i,y+j,typeof f=='function'?f(i,j,x+i,y+j):f)};
 const HIDE=hex('#1d1815 #221c18 #27201b #2d251f'),WOOD=hex('#1a110c #2a1b12 #3a2618 #4a3220'),FE=hex('#17191d #2b2f36 #454b55 #68707c #8f98a5'),THREAD=hex('#57483a')[0];
 const hide=(i,j,x,y)=>HIDE[Math.max(0,Math.min(3,Math.floor(noise(x*.35,y*.35,1)*3.2+noise(x*1.7,y*1.7,2)*1.4-.3)))];
 const frame=(x,y,w,h,top=true,bottom=true)=>{rect(x,y,w,h,hide);const e=(i,j)=>Math.min(i,w-1-i,top?j:99,bottom?h-1-j:99);rect(x,y,w,h,(i,j,X,Y)=>{const d=e(i,j);if(d==0)return[9,7,6];if(d==1)return WOOD[3];if(d==2)return WOOD[1+((X*3+Y)%5==0?1:0)];if(d==3)return WOOD[0];if(d==5&&(i+j)%4<2&&(Math.min(i,w-1-i)==5||(top&&j==5)||(bottom&&h-1-j==5)))return THREAD;return hide(i,j,X,Y)});
  const stud=(X,Y)=>rect(X,Y,5,5,(i,j)=>(i==0||j==0||i==4||j==4)?FE[0]:i+j<4?FE[4]:i+j<6?FE[3]:FE[2]);for(const X of[x,x+w-5]){if(top)stud(X,y);if(bottom)stud(X,y+h-5)}};
 const slot=(x,y)=>rect(x,y,18,18,(i,j,X,Y)=>i==0||j==0?[10,8,8]:i==17||j==17?FE[2]:[44+(noise(X*.9,Y*.9,5)*7|0),40+(noise(X*.9,Y*.9,5)*6|0),38+(noise(X*.9,Y*.9,5)*6|0)]);
 // The top, one row to repeat, the part with the inventory, all 176 wide.
 frame(0,0,176,17,true,false);frame(0,17,176,18,false,false);for(let i=0;i<9;i++)slot(7+i*18,17);frame(0,35,176,97,false,true);for(let r=0;r<3;r++)for(let i=0;i<9;i++)slot(7+i*18,48+r*18);for(let i=0;i<9;i++)slot(7+i*18,106);
 rect(7,40,162,1,FE[1]);rect(7,41,162,1,[12,10,9]);
 // Beside it the panel: top, a row to repeat, bottom.
 frame(176,0,80,24,true,false);frame(176,24,80,8,false,false);frame(176,32,80,24,false,true);
 // A nailed board over a slot that takes nothing, and a stitched one with what can't be read.
 const at=(x,y)=>rect(x,y,18,18,(i,j)=>i==0||j==0||i==17||j==17?[14,10,8]:(j%6==5?WOOD[0]:WOOD[1+((i*5+j*3)%7==0?1:0)]));at(0,140);for(const[i,j]of[[2,2],[15,2],[2,15],[15,15]])set(i,140+j,FE[4]);
 slot(18,140);['.###.','#...#','...#.','..#..','.....','..#..'].forEach((l,j)=>[...l].forEach((c,i)=>{if(c=='#')rect(18+4+i*2,140+3+j*2,2,2,THREAD)}));
 // A button of 64 by 13: a leather tab in an iron rim, brighter under the mouse, and pressed in with brass once chosen.
 const BRASS=hex('#4a3312 #8a6426 #c9993f #f0cf7e');[[0,FE[2],FE[1],[0,1,2]],[14,FE[4],FE[3],[1,2,3]],[28,BRASS[1],BRASS[2],[-1,0,0]]].forEach(([dy,hi,lo,tone],state)=>{const Y=160+dy;rect(0,Y,64,13,(i,j,X,YY)=>{
   const corner=(i<2||i>61)&&(j<1||j>11)&&(i==0||i==63);if(corner||i==0||i==63||j==0||j==12)return[9,7,6];if(j==1||i==1)return hi;if(j==11||i==62)return lo;
   if(state==2&&(j==2||i==2))return[8,6,5];const n=Math.max(0,Math.min(2,Math.floor(noise(X*.5,YY*.5,7)*3.4-.2)));const c=[[20,15,12],WOOD[1],WOOD[2],WOOD[3],[92,66,42]][Math.min(4,tone[n]+1+(j<4&&state<2?1:0))];return c});
  // Stitches along the ends, or two brass studs beside what is chosen.
  if(state<2)for(let j=3;j<10;j+=3)for(const X of[4,59])rect(X,Y+j,1,2,state?FE[4]:THREAD);else for(const X of[5,56])rect(X,Y+5,3,3,(i,j)=>i+j==0?BRASS[3]:i+j<3?BRASS[2]:BRASS[1])});
 write('textures/gui/pack.png',png(S,S,px))}
windowPicture();
for(const n of ORDER){one(n);await icon(n)}T.end();
