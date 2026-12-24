// Helpers for the cosmos lady drafts: see-through (cut out) pixels, struts, and true-size sheets.
// A painter may return glow < 0 for a pixel that is fully clear. No half transparency anywhere.
import fs from'node:fs';import{Model,FACES,png,rng}from'./lib.mjs';
export{Model,FACES,png,rng};

/** As lib's pack, but a pixel with glow < 0 stays clear, and a cube with px has px texels to the unit on every
 *  face (her face and hands), written out as per-face UV. */
Model.prototype.pack=function(){const cs=this.bones.flatMap(b=>b.cubes),dim=c=>[2*(c.size[0]+c.size[2])*(c.px||1),(c.size[1]+c.size[2])*(c.px||1)].map(Math.ceil);
 let x=0,y=0,row=0;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full');c.uv=[x,y];x+=w;row=Math.max(row,h)}
 this.used=y+row;
 for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...c.size).map(t=>Math.round(t*(c.px||1)));if(!w||!h)continue;const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const[r,g,b,gl]=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
  if(gl<0)continue;this.tex.set([r,g,b,255],k);if(gl)this.glow.set([r,g,b,255*gl],k)}}return this};
// lib's quads cuts cube sizes to whole numbers, which drops and scrambles the faces of her head (its sizes are scaled
// to .85). Its own version also lists the corners of down faces the wrong way round, which would hide them.
const apply=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
Model.prototype.quads=function(){const out=[];for(const b of this.bones)for(const c of b.cubes){
 const M=this.matrix({name:'',parent:b.name,pivot:c.pivot,rotation:c.rotation}),o=apply(M,[0,0,0]),k=c.px||1;
 for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...c.size);if(!w||!h)continue;
  let p=F.c.map(q=>apply(M,q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate)));if(f=='down')p=[p[1],p[0],p[3],p[2]];
  out.push({p,n:apply(M,F.n).map((t,i)=>t-o[i]),uv:[c.uv[0]+u*k,c.uv[1]+v*k,w*k,h*k].map(Math.round),b:b.name})}}return out};
/** Per-face rectangles [x, y, w, h] of a fine cube. */
const rects=c=>Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=F.r(...c.size).map(t=>Math.round(t*c.px));return[f,c.uv[0]+x,c.uv[1]+y,w,h]});
const fine=m=>m.bones.flatMap(b=>b.cubes).filter(c=>c.px);
const geo=Model.prototype.geo;Model.prototype.geo=function(){const g=geo.call(this),F=fine(this);for(const b of g['minecraft:geometry'][0].bones)for(const q of b.cubes){const c=F.find(c=>c.uv===q.uv);if(c)q.uv=Object.fromEntries(rects(c).map(([f,x,y,w,h])=>[f,f=='up'?{uv:[x+w,y+h],uv_size:[-w,-h]}:f=='down'?{uv:[x+w,y],uv_size:[-w,h]}:{uv:[x,y],uv_size:[w,h]}]))}return g};
const bb=Model.prototype.bbmodel;Model.prototype.bbmodel=function(){const m=bb.call(this),F=fine(this);for(const e of m.elements){const c=F.find(c=>c.uv===e.uv_offset);if(!c)continue;e.box_uv=false;
 for(const[f,x,y,w,h]of rects(c))e.faces[f].uv=f=='up'?[x+w,y+h,x,y]:f=='down'?[x+w,y,x,y+h]:[x,y,x+w,y+h]}return m};

export const cl=v=>Math.max(0,Math.min(255,v)),sh=(c,k)=>c.map(v=>cl(v*k)),mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*Math.max(0,Math.min(1,t)));
export const h2=(a,b)=>{const s=Math.sin(a*127.1+b*311.7)*43758.5453;return s-Math.floor(s)};

/** A bar from one point to another. */
export function strut(m,bone,a,b,th,mat,name=bone,dz){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1,t=Math.max(1,Math.round(th)),z=dz??t;
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bone,[mid[0]-t/2,mid[1]-h/2,mid[2]-z/2],[t,h,z],mat,{name,rot:[rx,0,rz]})}
/** A box given by its middle. */
export const at=(m,bone,[x,y,z],[w,h,d],mat,o)=>m.cube(bone,[x-w/2,y-h/2,z-d/2],[w,h,d],mat,o);

const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, anim, t} entries standing on one ground line, without perspective. With cam={eye,at,fov}, one
 *  entry seen from a point (pinhole camera). */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70],cam,stars=0}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 for(let i=0,r=rng(5);i<stars;i++){const x=Math.floor(r()*w/2)*2,y=Math.floor(r()*gy*.95/2)*2,k=60+r()*120;for(let a=0;a<2;a++)for(let b=0;b<2;b++)im.set([k,k,k+20],((y+a)*w+x+b)*3)}
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 let see;if(cam){const sub=(a,b)=>a.map((v,i)=>v-b[i]),nz=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)},cr=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],dt=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0),
  fw=nz(sub(cam.at,cam.eye)),rt=nz(cr(fw,[0,1,0])),up=cr(rt,fw),f=h/2/Math.tan(cam.fov*Math.PI/360);
  see={p:v=>{const d=sub(v,cam.eye),k=dt(d,fw);return[w/2+dt(d,rt)/k*f,h/2-dt(d,up)/k*f,1/k,1/k]},n:n=>[dt(n,rt),dt(n,up),-dt(n,fw)]}}
 for(const{m,x:ox=0,anim,t}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{if(see)return see.p(v);const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2],1]});const nv=see?see.n(n):app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.3:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<-1e-4||e1<-1e-4||e2<-1e-4)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const sum=e0*a[3]+e1*b[3]+e2*c[3],g=i=>(e0*a[3]*ua[i]+e1*b[3]*ub[i]+e2*c[3]*uc[i])/sum;
     const tx=uv[0]+Math.max(0,Math.min(uv[2]-1,Math.floor(g(0)*uv[2]))),ty=uv[1]+Math.max(0,Math.min(uv[3]-1,Math.floor(g(1)*uv[3]))),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 J:1,1,1,5,2 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 X:5,5,2,5,5 Y:5,5,2,2,2 Z:7,1,2,4,7 x:0,5,2,5,0 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 ,:0,0,0,2,4 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
export function box(o,W,x0,y0,x1,y1,col=[190,120,220]){const put=(x,y)=>o.set([...col,255],(y*W+x)*4);for(let x=x0;x<x1;x++)if((x-x0)%14<9)for(let k=0;k<2;k++){put(x,y0+k);put(x,y1-k)}for(let y=y0;y<y1;y++)if((y-y0)%14<9)for(let k=0;k<2;k++){put(x0+k,y);put(x1-k,y)}}
export const save=(file,W,H,o)=>fs.writeFileSync(file,png(W,H,o));
/** Copies a panel into a picture. */
export const blit=(o,W,part,pw,x,y)=>{const ph=part.length/4/pw;for(let j=0;j<ph;j++)o.set(part.subarray(j*pw*4,(j+1)*pw*4),((y+j)*W+x)*4)};
/** A plain player-sized figure, 28.8 units (1.8 blocks). */
export function player(){const m=new Model('player',128,128,1),flat=c=>(f,w,h,r)=>(x,y)=>[...sh(c,.9+r()*.2),0];m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],flat([64,70,120]));c([0,0,-2],[4,11,4],flat([64,70,120]));c([-4,11,-2],[8,11,4],flat([74,128,140]));c([-7,11,-2],[3,11,4],flat([74,128,140]));c([4,11,-2],[3,11,4],flat([74,128,140]));c([-4,22,-4],[8,7,8],flat([186,148,120]));return m.pack()}
