// Sheet helpers for the scythe woman, copied from the witch drafts (witch_lib.mjs): true-size views without perspective.
import fs from'node:fs';import{png,Model}from'./lib.mjs';import{stone}from'./kit.mjs';
// lib.mjs lists the corners of down faces the wrong way round, which would hide them
const quads=Model.prototype.quads;Model.prototype.quads=function(){return quads.call(this).map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})};
// ---- sheets. Like Model.render, but several models side by side and without perspective, so sizes are true.
const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, t} entries (model, screen offset in units, animation time) standing on one ground line. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70]}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t,show=[]}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.24:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 Y:5,5,2,2,2 x:0,5,2,5,0 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
/** Stacks panels of one width into one picture. */
export function stack(file,W,panels){const H=panels.reduce((n,p)=>n+p.length/4/W,0),o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of panels){o.set(p,at);at+=p.length}fs.writeFileSync(file,png(W,H,o))}
/** A plain player-sized figure, 32 units like the vanilla player model at its 0.9375 scale. */
export function player(){const m=new Model('player',64,64,1),skin=stone([186,148,120],[170,132,108]),shirt=stone([74,128,140],[60,110,124]),legs=stone([64,70,120],[52,56,100]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-8,11,-2],[4,11,4],shirt);c([4,11,-2],[4,11,4],shirt);c([-4,22,-4],[8,8,8],skin);return m.pack()}
export const DAY={floor:[70,72,70]},NIGHT={dark:1,bg:[16,18,28],floor:[10,11,14]};
/** Horizontal extent of a posed model seen from a yaw. */
const span=(m,yaw)=>{const a=yaw*Math.PI/180,xs=m.quads().flatMap(q=>q.p.map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]));return[Math.min(...xs),Math.max(...xs)]};
/** Models side by side on one floor at one scale. items: [model, name, anim, time]. */
export function line(items,{yaw=215,pitch=7,scale=7,H=460,W=1600,gap=5,label,foot=44,...o}={}){const b=new Uint8ClampedArray(W*H*4);
 const at=items.map(([m,name,anim,t=0])=>{m.pose=anim?m.sample(anim,t):null;const s=span(m,yaw);m.pose=null;return{m,name,anim,t,s}});
 let x=(W/scale-at.reduce((k,i)=>k+i.s[1]-i.s[0]+gap,-gap))/2;
 for(const i of at){i.x=x-i.s[0];i.c=(x+(i.s[1]-i.s[0])/2)*scale;x+=i.s[1]-i.s[0]+gap}
 scene(b,W,H,at,{yaw,pitch,scale,base:H-foot,...o});for(const i of at)if(i.name)text(b,W,i.name,i.c,H-22,2);if(label)text(b,W,label,label.length*6+20,10,3);return b}
/** Pictures of one size side by side. */
export function beside(W,parts){const H=parts[0].length/4/W,o=new Uint8ClampedArray(W*parts.length*H*4);parts.forEach((p,i)=>{for(let y=0;y<H;y++)o.set(p.subarray(y*W*4,(y+1)*W*4),(y*W*parts.length+i*W)*4)});return o}
/** A player at 1.8 blocks. */
export function steve(){const p=player(),k=28.8/p.bounds()[1][1];for(const b of p.bones)for(const c of b.cubes){c.from=c.from.map(v=>v*k);c.size=c.size.map(v=>Math.max(1,Math.round(v*k)));c.pivot=c.pivot.map(v=>v*k)}return p.pack()}
