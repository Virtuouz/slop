// Helpers of Ondine's model: cut-out (see-through) texels, so that torn wings need few boxes, and
// true-size pictures without perspective.
import fs from'node:fs';
import{Model,png,FACES}from'../../../mob-affixes/art/scripts/lib.mjs';
import{sh,mix,stone}from'../../../mob-affixes/art/scripts/kit.mjs';
export{Model,FACES,png,sh,mix,stone};
/** Like lib's Model, but the glow mask holds solid pixels or none: a painter's glow below a half is left out, above it
 *  darkens the glowing color. Also every cube has px texels to the unit (option px, default 1; her face has 4), so sizes may be
 *  fractions, and a painter may return null for a see-through texel. Box UV cannot say that: faces are written one by one. */
export class Cut extends Model{
 cube(bone,from,size,mat,o={}){super.cube(bone,from,size,mat,o);this.bones.find(b=>b.name==bone).cubes.at(-1).px=o.px||1;return this}
 cubes(){return this.bones.flatMap(b=>b.cubes)}
 rect(c,F){return F.r(...c.size.map(v=>{const n=v*c.px;if(Math.abs(n-Math.round(n))>1e-6)throw Error('size '+c.name+' '+c.size);return Math.round(n)}))}
 pack(){const cs=this.cubes(),dim=c=>[2*(c.size[0]+c.size[2])*c.px,(c.size[1]+c.size[2])*c.px];
  let x=0,y=0,row=0;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full '+y);c.uv=[x,y];x+=w;row=Math.max(row,h)}
  this.used=y+row;
  for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=this.rect(c,F);if(!w||!h)continue;const p=c.mat(f,w,h,this.r,c);let last=[40,30,48];for(let j=0;j<h;j++)for(let i=0;i<w;i++){const t=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
   if(!t){this.tex.set([...last,0],k);continue}last=t.slice(0,3);const[r,g,b,gl]=t;this.tex.set([r,g,b,255],k);if(gl>=.5)this.glow.set([...[r,g,b].map(v=>v*(.55+.45*gl)),255],k)}}return this}
 // lib.mjs's quads lays faces out one texel to the unit and drops every face under one unit wide, such as her
 // fingers and nose; this one keeps them and reads each cube's own rectangles
 quads(){const out=[],fs=Object.values(FACES);for(const b of this.bones)for(const c of b.cubes){
   // a bone of the cube's own turns it about its pivot, under the bone it belongs to
   const M=this.matrix({name:' ',parent:b.name,pivot:c.pivot,rotation:c.rotation}),at=v=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]),o=at([0,0,0]);
   for(const F of fs){const[u,v,w,h]=this.rect(c,F);if(!w||!h)continue;const p=F.c.map(q=>at(q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate)));
    out.push({p,n:at(F.n).map((t,i)=>t-o[i]),uv:[c.uv[0]+u,c.uv[1]+v,w,h],b:b.name})}}
  // lib.mjs lists the corners of down faces the wrong way round, which would hide them
  return out.map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
   return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})}
 faceUv(c){return Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=this.rect(c,F),X=c.uv[0]+x,Y=c.uv[1]+y;return[f,f=='up'?[X+w,Y+h,X,Y]:f=='down'?[X+w,Y,X,Y+h]:[X,Y,X+w,Y+h]]}))}
 geo(){const g=super.geo(),F=new Map(this.cubes().map(c=>[c.uv,c]));
  // she is far larger than the bounds lib.mjs writes for a boss
  Object.assign(g['minecraft:geometry'][0].description,{visible_bounds_width:12,visible_bounds_height:10,visible_bounds_offset:[0,4,0]});for(const b of g['minecraft:geometry'][0].bones)for(const q of b.cubes){const c=F.get(q.uv);
  q.uv=Object.fromEntries(Object.entries(this.faceUv(c)).filter(([,[a,b,x,y]])=>a!=x&&b!=y).map(([f,[a,b,x,y]])=>[f,f=='up'||f=='down'?{uv:[x,y],uv_size:[a-x,b-y]}:{uv:[a,b],uv_size:[x-a,y-b]}]))}return g}
 bbmodel(){const m=super.bbmodel(),F=new Map(this.cubes().map(c=>[c.uv,c]));m.meta.box_uv=false;for(const e of m.elements){const c=F.get(e.uv_offset);e.box_uv=false;const u=this.faceUv(c);for(const[k,f]of Object.entries(e.faces))f.uv=u[k]}return m}}

const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Screen position (units) of a model point. */
export const view=(yaw,pitch,p)=>app([pitch,yaw],p);
/** Draws {m, x, anim, t} entries standing on one ground line. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70],flat}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.3:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=d;const lit=m.glow[u+3];
     for(let i=0;i<3;i++)im[k*3+i]=lit?m.glow[u+i]*1.05:m.tex[u+i]*(flat?1:li)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 J:1,1,1,5,2 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 Y:5,5,2,2,2 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 ,:0,0,0,2,4 -:0,0,7,0,0 ::0,2,0,2,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
export function stack(file,W,panels){const H=panels.reduce((n,p)=>n+p.length/4/W,0),o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of panels){o.set(p,at);at+=p.length}fs.writeFileSync(file,png(W,H,o))}
/** Panels of equal height side by side. */
export function row(parts){const W=parts.reduce((n,p)=>n+p.W,0),H=parts[0].o.length/4/parts[0].W,o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of parts){for(let y=0;y<H;y++)o.set(p.o.subarray(y*p.W*4,(y+1)*p.W*4),(y*W+at)*4);at+=p.W}return o}
/** A plain player-sized figure, 1.8 blocks. */
export function player(){const m=new Cut('player',64,64,1),skin=stone([186,148,120],[170,132,108]),shirt=stone([74,128,140],[60,110,124]),legs=stone([64,70,120],[52,56,100]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-7,11,-2],[3,11,4],shirt);c([4,11,-2],[3,11,4],shirt);c([-4,22,-4],[7,7,7],skin);return m.pack()}
