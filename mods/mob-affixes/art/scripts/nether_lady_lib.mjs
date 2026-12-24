// Helpers of the Lady of the Nether drafts: down-face fix, struts, true-size sheets. The sheet code is copied from the
// witch drafts.
import fs from'node:fs';import{png,FACES}from'./lib.mjs';import{Model,stone}from'./kit.mjs';
// lib.mjs lists the corners of down faces the wrong way round, which would hide them
const quads=Model.prototype.quads;Model.prototype.quads=function(){return quads.call(this).map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})};
/** A bar from one point to another: branches, roots, limbs. */
export function strut(m,bone,a,b,th,mat,name=bone){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1,t=Math.max(1,Math.round(th));
  // the cube stands along y. It is turned about x first, then about z
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bone,[mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,{name,rot:[rx,0,rz]})}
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
// ---- own texture density. A cube with .hd = k gets k texels per unit on an area of its own, with per-face UVs, so it
// may also have fractional sizes. The face, the skin, the hair and the bodice use it.
const texSize=c=>c.tsize||(c.tsize=c.size.map(v=>c.hd?Math.max(1,Math.round(v*c.hd)):v));
Model.prototype.pack=function(){const cs=this.bones.flatMap(b=>b.cubes),dim=c=>{const[x,y,z]=texSize(c);return[2*(x+z),y+z]};
 let x=0,y=0,row=0;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full');c.uv=[x,y];x+=w;row=Math.max(row,h)}
 this.used=y+row;
 for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...texSize(c));const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const[r,g,b,gl]=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
  this.tex.set([r,g,b,255],k);if(gl)this.glow.set([r,g,b,255*gl],k)}}return this};
const fixed=Model.prototype.quads;Model.prototype.quads=function(){const q=fixed.call(this);let i=0;for(const b of this.bones)for(const c of b.cubes)for(const F of Object.values(FACES)){const[u,v,w,h]=F.r(...texSize(c));q[i++].uv=[c.uv[0]+u,c.uv[1]+v,w,h]}return q};
const faces=(c,fn)=>Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=F.r(...texSize(c));return[f,fn(f,c.uv[0]+x,c.uv[1]+y,w,h)]}));
const bb=Model.prototype.bbmodel;Model.prototype.bbmodel=function(){const o=bb.call(this),by=new Map(this.bones.flatMap(b=>b.cubes).map(c=>[String(c.uv),c]));
 for(const e of o.elements){const c=by.get(String(e.uv_offset));if(!c.hd)continue;e.box_uv=false;e.faces=faces(c,(f,X,Y,w,h)=>({uv:f=='up'?[X+w,Y+h,X,Y]:f=='down'?[X+w,Y,X,Y+h]:[X,Y,X+w,Y+h],texture:0}))}return o};
const geo=Model.prototype.geo;Model.prototype.geo=function(){const o=geo.call(this);o['minecraft:geometry'][0].bones.forEach((g,i)=>this.bones[i].cubes.forEach((c,j)=>{
 if(c.hd)g.cubes[j].uv=faces(c,(f,X,Y,w,h)=>f=='down'?{uv:[X,Y+h],uv_size:[w,-h]}:{uv:[X,Y],uv_size:[w,h]})}));return o};
/** A box given by its middle; hd: texels per unit on its own texture area. */
export function hb(m,bone,c,s,mat,{hd,rot,name}={}){m.cube(bone,c.map((v,i)=>v-s[i]/2),s,mat,{rot,name});if(hd)m.bones.find(b=>b.name==bone).cubes.at(-1).hd=hd}
/** strut() with its own density: thickness may be a fraction, and depth may differ from width. */
export function bar(m,bone,a,b,w,mat,{hd=2,d=w}={}){const v=b.map((t,i)=>t-a[i]),l=Math.hypot(...v),mid=a.map((t,i)=>(t+b[i])/2);
 hb(m,bone,mid,[w,l+.6,d],mat,{hd,rot:[Math.asin(v[2]/l)*180/Math.PI,0,Math.atan2(-v[0],v[1])*180/Math.PI]})}
