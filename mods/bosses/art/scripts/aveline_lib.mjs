// Sheet helpers for the scythe woman, copied from the witch drafts (witch_lib.mjs): true-size views without perspective.
import fs from'node:fs';import{png,Model,FACES}from'../../../mob-affixes/art/scripts/lib.mjs';import{stone}from'../../../mob-affixes/art/scripts/kit.mjs';
// lib.mjs lists the corners of down faces the wrong way round, which would hide them
const quads=Model.prototype.quads;Model.prototype.quads=function(){return quads.call(this).map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})};
/** The game draws her this much larger than she is made. */
export const SIZE=1.27;
// ---- sheets. Like Model.render, but several models side by side and without perspective, so sizes are true.
const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, t} entries (model, screen offset in units, animation time) standing on one ground line. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70]}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t,stage=1}of items){m.stage=stage;m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.24:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=d;const G=m.glow[u+3]==255;
     for(let i=0;i<3;i++)im[k*3+i]=G?m.glow[u+i]:m.tex[u+i]*li}}}m.pose=null}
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
 const at=items.map(([m,name,anim,t=0,stage=1])=>{m.stage=stage;m.pose=anim?m.sample(anim,t):null;const s=span(m,yaw);m.pose=null;return{m,name,anim,t,s,stage}});
 let x=(W/scale-at.reduce((k,i)=>k+i.s[1]-i.s[0]+gap,-gap))/2;
 for(const i of at){i.x=x-i.s[0];i.c=(x+(i.s[1]-i.s[0])/2)*scale;x+=i.s[1]-i.s[0]+gap}
 scene(b,W,H,at,{yaw,pitch,scale,base:H-foot,...o});for(const i of at)if(i.name)text(b,W,i.name,i.c,H-22,2);if(label)text(b,W,label,label.length*6+20,10,3);return b}
/** Pictures of one size side by side. */
export function beside(W,parts){const H=parts[0].length/4/W,o=new Uint8ClampedArray(W*parts.length*H*4);parts.forEach((p,i)=>{for(let y=0;y<H;y++)o.set(p.subarray(y*W*4,(y+1)*W*4),(y*W*parts.length+i*W)*4)});return o}
/** A player at 1.8 blocks. */
export function steve(){const p=player(),k=28.8/p.bounds()[1][1];for(const b of p.bones)for(const c of b.cubes){c.from=c.from.map(v=>v*k);c.size=c.size.map(v=>Math.max(1,Math.round(v*k)));c.pivot=c.pivot.map(v=>v*k)}return p.pack()}

// ---- finer texels. Every cube has px texels to the unit (body 2, face 4), so sizes may be halves or quarters, and a
// painter may return null for a see-through texel. Box UV cannot say that, so faces are exported one by one.
const mul=(a,b)=>{const r=[];for(let i=0;i<3;i++)for(let j=0;j<4;j++)r.push(a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0));return r};
const turn=([x,y,z])=>{const R=Math.PI/180,a=Math.cos(x*R),b=Math.sin(x*R),c=Math.cos(y*R),d=Math.sin(y*R),e=Math.cos(z*R),f=Math.sin(z*R);return mul(mul([e,-f,0,0,f,e,0,0,0,0,1,0],[c,0,d,0,0,1,0,0,-d,0,c,0]),[1,0,0,0,0,a,-b,0,0,b,a,0])};
const tr=p=>[1,0,0,p[0],0,1,0,p[1],0,0,1,p[2]],app3=(m,v)=>[0,1,2].map(i=>m[i*4]*v[0]+m[i*4+1]*v[1]+m[i*4+2]*v[2]+m[i*4+3]);
/** Which bones a stage shows: s012_arm_right belongs to stages 0 to 2. While she changes from one stage to the next, `from`
 * is the old one, and what belongs to either is there. */
export const shown=(name,stage,from=stage)=>{const g=/^s(\d+)_/.exec(name);return!g||g[1].includes(stage)||g[1].includes(from)};
export class Fine extends Model{
 cube(bone,from,size,mat,o={}){const px=o.px||2,snap=size.map(v=>v&&Math.max(1,Math.round(v*px+1e-6))/px);   // whole texels, about the same centre
  from=from.map((v,i)=>v+(size[i]-snap[i])/2);size=snap;super.cube(bone,from,size,mat,o);this.bones.find(b=>b.name==bone).cubes.at(-1).px=o.px||2;return this}
 rect(c,F){return F.r(...c.size.map(v=>{const n=v*c.px;if(Math.abs(n-Math.round(n))>1e-6)throw Error('size '+c.name+' '+c.size);return Math.round(n)}))}
 pack(){const cs=this.bones.flatMap(b=>b.cubes),dim=c=>[2*(c.size[0]+c.size[2])*c.px,(c.size[1]+c.size[2])*c.px];
  let x=0,y=0,row=0;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full');c.uv=[x,y];x+=w;row=Math.max(row,h)}
  this.used=y+row;
  for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=this.rect(c,F);if(!w||!h)continue;const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const t=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
   if(!t)continue;const[r,g,b,gl]=t;this.tex.set([r,g,b,255],k);if(gl<0)this.glow.set([r*.76,g*.73,b*.71,254],k);else if(gl)this.glow.set([r,g,b,255*gl],k)}}return this}
 quads(){const out=[];for(const b of this.bones){if(!(this.shown??shown)(b.name,this.stage??3,this.from)||this.hide?.(b.name))continue;const M=this.matrix(b);for(const c of b.cubes){const m=mul(M,mul(mul(tr(c.pivot),turn(c.rotation)),tr(c.pivot.map(v=>-v))));
  for(const F of Object.values(FACES)){const[u,v,w,h]=this.rect(c,F);if(!w||!h)continue;const p=F.c.map(q=>app3(m,q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate))),o=app3(m,[0,0,0]),n=app3(m,F.n).map((t,i)=>t-o[i]);
   out.push({p,n,uv:[c.uv[0]+u,c.uv[1]+v,w,h],b:b.name})}}}
  return out.map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})}
 faceUv(c){return Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=this.rect(c,F),X=c.uv[0]+x,Y=c.uv[1]+y;return[f,f=='up'?[X+w,Y+h,X,Y]:f=='down'?[X+w,Y,X,Y+h]:[X,Y,X+w,Y+h]]}))}
 /** Whether a face has any texel that is not a hole. */
 solid([x0,y0,x1,y1]){for(let y=Math.min(y0,y1);y<Math.max(y0,y1);y++)for(let x=Math.min(x0,x1);x<Math.max(x0,x1);x++)if(this.tex[(y*this.tw+x)*4+3])return true;return false}
 geo(){const g=super.geo(),F=new Map(this.bones.flatMap(b=>b.cubes).map(c=>[c.uv,c]));for(const b of g['minecraft:geometry'][0].bones)for(const q of b.cubes){const c=F.get(q.uv);
  q.uv=Object.fromEntries(Object.entries(this.faceUv(c)).filter(([,u])=>this.solid(u)).map(([f,[a,b,x,y]])=>[f,{uv:[a,b],uv_size:[x-a,y-b]}]))}return g}
 bbmodel(){const m=super.bbmodel(),F=new Map(this.bones.flatMap(b=>b.cubes).map(c=>[c.uv,c]));m.meta.box_uv=false;for(const e of m.elements){const c=F.get(e.uv_offset);e.box_uv=false;const u=this.faceUv(c);for(const[k,f]of Object.entries(e.faces))f.uv=u[k]}return m}}
