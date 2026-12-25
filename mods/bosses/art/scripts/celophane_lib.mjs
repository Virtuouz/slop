// What Celophane's model needs beyond the shared Model: she is authored in concept units and written at true size
// (SIZE pixels to the unit), every face has its own texture rectangle at its own texel density, painters work in
// units so that stars and plates keep their size, and pictures are drawn with the ground hiding what is under it.
import fs from'node:fs';
import{Model,FACES,png,rng}from'../../../mob-affixes/art/scripts/lib.mjs';
export{FACES,png,rng};
/** Pixels of the finished model to one concept unit: 40 blocks to the crown. */
export const SIZE=3;
export const cl=v=>Math.max(0,Math.min(255,v)),sh=(c,k)=>c.map(v=>cl(v*k)),mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*Math.max(0,Math.min(1,t)));
export const h2=(a,b)=>{const s=Math.sin(a*127.1+b*311.7)*43758.5453;return s-Math.floor(s)};
export const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0),
 unit=a=>mul(a,1/(Math.hypot(...a)||1)),cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
export const ease=u=>{u=Math.max(0,Math.min(1,u));return u*u*(3-2*u)};

// ---- rotations: 3x3, rows, Euler ZYX as lib.mjs and Blockbench use them
const RAD=Math.PI/180;
export const I3=[[1,0,0],[0,1,0],[0,0,1]];
export const euler=([x,y,z])=>{const a=Math.cos(x*RAD),b=Math.sin(x*RAD),c=Math.cos(y*RAD),d=Math.sin(y*RAD),e=Math.cos(z*RAD),f=Math.sin(z*RAD);
 return[[e*c,e*d*b-f*a,e*d*a+f*b],[f*c,f*d*b+e*a,f*d*a-e*b],[-d,c*b,c*a]]};
export const angles=R=>Math.abs(R[2][0])>.9999?[Math.atan2(-R[1][2],R[1][1])/RAD,-Math.sign(R[2][0])*90,0]
 :[Math.atan2(R[2][1],R[2][2])/RAD,Math.asin(-R[2][0])/RAD,Math.atan2(R[1][0],R[0][0])/RAD];
export const mm=(A,B)=>A.map(r=>[0,1,2].map(j=>r[0]*B[0][j]+r[1]*B[1][j]+r[2]*B[2][j])),T=A=>[0,1,2].map(i=>A.map(r=>r[i])),mv=(A,v)=>A.map(r=>dot(r,v));
/** The rotation that takes a limb hanging along -Y, its front at -Z, to run along f with its front (or palm) toward p. */
export const frame=(f,p)=>{f=unit(f);p=unit(sub(p,mul(f,dot(p,f))));const x=cross(f,p);return[0,1,2].map(i=>[x[i],-f[i],-p[i]])};
/** The shortest turn from direction a to direction b. */
export const turn=(a,b)=>{a=unit(a);b=unit(b);const v=cross(a,b),c=dot(a,b);if(c<-.999)return euler([180,0,0]);
 const K=[[0,-v[2],v[1]],[v[2],0,-v[0]],[-v[1],v[0],0]],K2=mm(K,K);return I3.map((r,i)=>r.map((x,j)=>x+K[i][j]+K2[i][j]/(1+c)))};

export class Cel extends Model{
 /** d: texels to the concept unit. src: the box as authored, which world painters read. */
 box(bone,from,size,mat,o={}){this.cube(bone,from,size,mat,o);const c=this.bones.find(b=>b.name==bone).cubes.at(-1);
  c.src={from:[...from],size:[...size]};c.d=o.d??2;return c}
 /** To true size: whole cube sizes, each box kept on its middle. Run once, after the animations are made. */
 finish(){for(const b of this.bones){b.pivot=mul(b.pivot,SIZE);for(const c of b.cubes){const mid=c.from.map((v,i)=>(v+c.size[i]/2)*SIZE);
    // the face's boxes are stacked: their edges are rounded, not their sizes, or one reaches into the next and they flicker
    if(c.name=='face'&&c.rotation.every(v=>!v)){const lo=c.from.map(v=>Math.round(v*SIZE)),hi=c.from.map((v,i)=>Math.round((v+c.size[i])*SIZE));
     c.size=hi.map((v,i)=>Math.max(1,v-lo[i]));c.from=lo;c.pivot=mul(c.pivot,SIZE);continue}
    c.size=c.size.map(v=>v?Math.max(1,Math.round(v*SIZE)):0);c.from=mid.map((v,i)=>+(v-c.size[i]/2).toFixed(3));c.pivot=mul(c.pivot,SIZE).map(v=>+v.toFixed(3))}}
  // a clip that goes by two names is scaled once
  const done=new Set();for(const A of Object.values(this.anims))for(const ch of Object.values(A.keys))if(ch.p&&!done.has(ch)){done.add(ch);ch.p=ch.p.map(([t,v])=>[t,mul(v,SIZE)])}return this}
 pack(){const R=[];for(const b of this.bones)for(const c of b.cubes){c.uv={};for(const[f,F]of Object.entries(FACES)){const[, ,w,h]=F.r(...c.size);if(!w||!h)continue;
     R.push({c,f,W:w/SIZE,H:h/SIZE,w:Math.max(1,Math.round(w/SIZE*c.d)),h:Math.max(1,Math.round(h/SIZE*c.d))})}}
  R.sort((a,b)=>b.h-a.h||b.w-a.w);let x=0,y=0,row=0;this.texels=0;
  for(const q of R){if(x+q.w>this.tw){x=0;y+=row;row=0}if(y+q.h>this.th)throw Error('texture full at '+y);q.c.uv[q.f]=[x,y,q.w,q.h];x+=q.w;row=Math.max(row,q.h);this.texels+=q.w*q.h}
  this.used=y+row;
  for(const{c,f,W,H,w,h}of R){const[u,v]=c.uv[f],p=c.mat(f,W,H,this.r,c.src);
   for(let j=0;j<h;j++)for(let i=0;i<w;i++){const[r,g,b,gl]=p((i+.5)/w*W,(j+.5)/h*H);if(gl<0)continue;const k=((v+j)*this.tw+u+i)*4;
    this.tex.set([r,g,b,255],k);
    // GeckoLib cuts half clear pixels out of a glow mask, so a pixel glows in full or not at all
    // a fainter glow is a darker glowing color
    if(gl>=.3){const e=Math.min(1,.5+gl*.75);this.glow.set([r*e,g*e,b*e,255],k)}}}
  return this}
 quads(){const out=[];for(const b of this.bones){if(!b.cubes.length)continue;for(const c of b.cubes){
   const M=this.matrix({name:'',parent:b.name,pivot:c.pivot,rotation:c.rotation}),ap=v=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]),o=ap([0,0,0]);
   for(const[f,F]of Object.entries(FACES)){const uv=c.uv[f];if(!uv)continue;
    let p=F.c.map(q=>ap(q.map((t,i)=>c.from[i]+t*c.size[i])));
    // lib lists the corners of down faces the wrong way round
    if(f=='down')p=[p[1],p[0],p[3],p[2]];
    out.push({p,n:ap(F.n).map((t,i)=>t-o[i]),uv,b:b.name})}}}return out}
 geo(){const keep=[];for(const b of this.bones)for(const c of b.cubes){keep.push([c,c.uv]);c.uv=Object.fromEntries(Object.entries(c.uv).map(([f,[x,y,w,h]])=>[f,f=='up'?{uv:[x+w,y+h],uv_size:[-w,-h]}:f=='down'?{uv:[x+w,y],uv_size:[-w,h]}:{uv:[x,y],uv_size:[w,h]}]))}
  const g=super.geo(),d=g['minecraft:geometry'][0].description;Object.assign(d,{visible_bounds_width:48,visible_bounds_height:46,visible_bounds_offset:[0,22,0]});
  for(const[c,uv]of keep)c.uv=uv;return g}}

// ---- pictures. Coordinates are pixels of the finished model, y = 0 is the ground.
/** Draws {m, x, z, yaw, anim, t} entries. Without cam: from the front at yaw and pitch, scale picture pixels to a model
 * pixel, the ground on the line `base`. With cam={eye, at, fov}: as a player sees it. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=1,base=H-20,cx=W/2,dark=0,bg=[92,98,108],floor=[70,72,70],cam,stars=0,hide,show=[],off=[],q=2}={}){
 const w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=Math.round(base*q);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 for(let i=0,r=rng(5);i<stars;i++){const x=Math.floor(r()*w/2)*2,y=Math.floor(r()*gy*.95/2)*2,k=60+r()*120;for(let a=0;a<2;a++)for(let b=0;b<2;b++)if(x+b<w&&y+a<h)im.set([k,k,k+20],((y+a)*w+x+b)*3)}
 const rotate=(v,ya,pi)=>{const[x,y,z]=v,c=Math.cos(ya*RAD),s=Math.sin(ya*RAD),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(pi*RAD),S=Math.sin(pi*RAD);return[X,C*y-S*Z,S*y+C*Z]};
 let see,nsee;
 if(cam){const fw=unit(sub(cam.at,cam.eye)),rt=unit(cross(fw,[0,1,0])),up=cross(rt,fw),f=h/2/Math.tan(cam.fov*RAD/2);
  see=v=>{const d=sub(v,cam.eye),k=dot(d,fw);return[w/2+dot(d,rt)/k*f,h/2-dot(d,up)/k*f,1/k,1/k]};nsee=n=>[dot(n,rt),dot(n,up),-dot(n,fw)];
  for(let y=0;y<h;y++){const ry=fw[1]-(y+.5-h/2)/f*up[1];for(let x=0;x<w;x++)im.set(ry<0?floor:bg,(y*w+x)*3)}}
 else{see=v=>{const r=rotate(v,yaw,pitch);return[cx*q+r[0]*scale*q,gy-r[1]*scale*q,r[2],1]};nsee=n=>rotate(n,yaw,pitch)}
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox=0,z:oz=0,yaw:own=0,anim,t,quads}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv,b}of quads||m.quads()){if(hide&&hide(b))continue;
   // as the game draws it: `off` bones and `extra_` bones not in `show` are left out, with all on them
   let left=false;for(let q=b;q&&!left;q=m.bones.find(x=>x.name==q)?.parent)left=off.includes(q)||/^extra_/.test(q)&&!show.includes(q);if(left)continue;
   const P=p.map(v=>add(rotate(v,own,0),[ox,0,oz])),s=P.map(see),nv=nsee(rotate(n,own,0));
   const li=(.5+.5*Math.max(0,dot(nv,L)/ln))*(dark?.3:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]),ys=tri.map(i=>P[i][1]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.ceil(Math.max(a[1],b[1],c[1])));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.ceil(Math.max(a[0],b[0],c[0])));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<-1e-4||e1<-1e-4||e2<-1e-4)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const sum=e0*a[3]+e1*b[3]+e2*c[3],g=i=>(e0*a[3]*ua[i]+e1*b[3]*ub[i]+e2*c[3]*uc[i])/sum;
     if((e0*a[3]*ys[0]+e1*b[3]*ys[1]+e2*c[3]*ys[2])/sum<-.5)continue;
     const tx=uv[0]+Math.max(0,Math.min(uv[2]-1,Math.floor(g(0)*uv[2]))),ty=uv[1]+Math.max(0,Math.min(uv[3]-1,Math.floor(g(1)*uv[3]))),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=d;const G=m.glow[u+3]?1:0;
     for(let i=0;i<3;i++)im[k*3+i]=G?m.glow[u+i]:m.tex[u+i]*li}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 J:1,1,1,5,2 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 X:5,5,2,5,5 Y:5,5,2,2,2 Z:7,1,2,4,7 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 ,:0,0,0,2,4 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){y=Math.round(y);let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
export const save=(file,W,H,o)=>fs.writeFileSync(file,png(W,H,o));
export const blit=(o,W,part,pw,x,y)=>{const ph=part.length/4/pw;for(let j=0;j<ph;j++)o.set(part.subarray(j*pw*4,(j+1)*pw*4),((y+j)*W+x)*4)};
/** A plain player, 28.8 pixels (1.8 blocks). */
export function player(){const m=new Cel('player',128,128,1),flat=c=>(f,w,h,r)=>()=>[...sh(c,.9+r()*.2),0];m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.box('root',f,s,mat,{d:3});
 c([-4,0,-2],[4,11,4],flat([64,70,120]));c([0,0,-2],[4,11,4],flat([64,70,120]));c([-4,11,-2],[8,11,4],flat([74,128,140]));c([-7,11,-2],[3,11,4],flat([74,128,140]));c([4,11,-2],[3,11,4],flat([74,128,140]));c([-4,22,-4],[8,7,8],flat([186,148,120]));
 m.pack();return m}
