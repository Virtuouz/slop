// Helpers for the Frater 474 drafts (copied from the cosmos lady drafts): see-through pixels, struts, true-size sheets.
// A painter may return glow < 0 for a pixel that is fully clear. No half transparency anywhere, and none in the
// glowmask either: GeckoLib takes a glowing pixel out of the texture and draws it with the mask's opacity, so a
// faint one would be a hole in the game. A glow from .3 up is written solid, less is none.
import fs from'node:fs';import{Model,FACES,png,rng}from'../../../mob-affixes/art/scripts/lib.mjs';
export{Model,FACES,png,rng};

// lib.mjs lists the corners of down faces the wrong way round, which would hide them
const quads=Model.prototype.quads;Model.prototype.quads=function(){return quads.call(this).map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})};
/** As lib's pack, but a pixel with glow < 0 stays clear, and a cube with px has px texels to the unit on every
 *  face (her face and hands), written out as per-face UV. */
Model.prototype.pack=function(){const cs=this.bones.flatMap(b=>b.cubes),dim=c=>[2*(c.size[0]+c.size[2])*(c.px||1),(c.size[1]+c.size[2])*(c.px||1)].map(Math.ceil);
 let x=0,y=0,row=0;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full');c.uv=[x,y];x+=w;row=Math.max(row,h)}
 this.used=y+row;
 for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...c.size).map(t=>Math.round(t*(c.px||1)));if(!w||!h)continue;const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const[r,g,b,gl]=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
  if(gl<0)continue;this.tex.set([r,g,b,255],k);if(gl>=.3)this.glow.set([r,g,b,255],k)}}return this};
const unit=Model.prototype.quads;Model.prototype.quads=function(){const cs=this.bones.flatMap(b=>b.cubes.flatMap(c=>Object.values(FACES).filter(F=>{const r=F.r(...c.size);return r[2]&&r[3]}).map(()=>c)));
 return unit.call(this).map((q,i)=>{const c=cs[i],k=c.px;return k?{...q,uv:[c.uv[0]+(q.uv[0]-c.uv[0])*k,c.uv[1]+(q.uv[1]-c.uv[1])*k,q.uv[2]*k,q.uv[3]*k].map(Math.round)}:q})};
/** Per-face rectangles [x, y, w, h] of a fine cube. */
const rects=c=>Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=F.r(...c.size).map(t=>Math.round(t*c.px));return[f,c.uv[0]+x,c.uv[1]+y,w,h]});
const fine=m=>m.bones.flatMap(b=>b.cubes).filter(c=>c.px);
const geo=Model.prototype.geo;Model.prototype.geo=function(){const g=geo.call(this),F=fine(this);for(const b of g['minecraft:geometry'][0].bones)for(const q of b.cubes){const c=F.find(c=>c.uv===q.uv);if(c)q.uv=Object.fromEntries(rects(c).map(([f,x,y,w,h])=>[f,f=='up'?{uv:[x+w,y+h],uv_size:[-w,-h]}:f=='down'?{uv:[x+w,y],uv_size:[-w,h]}:{uv:[x,y],uv_size:[w,h]}]))}return g};
const bb=Model.prototype.bbmodel;Model.prototype.bbmodel=function(){const m=bb.call(this),F=fine(this);for(const e of m.elements){const c=F.find(c=>c.uv===e.uv_offset);if(!c)continue;e.box_uv=false;
 for(const[f,x,y,w,h]of rects(c))e.faces[f].uv=f=='up'?[x+w,y+h,x,y]:f=='down'?[x+w,y,x,y+h]:[x,y,x+w,y+h]}return m};


// Scale may be one number or [x, y, z]: a part that draws into a slit needs the second.
const V=v=>Array.isArray(v)?v:[v,v,v];
const sample=Model.prototype.sample;Model.prototype.sample=function(name,t){const A=this.anims[name];if(A.loop=='loop')t=((t%A.length)+A.length)%A.length;const o={};
 for(const[b,ch]of Object.entries(A.keys)){o[b]={};for(const[c,ks]of Object.entries(ch)){let i=ks.findIndex(k=>k[0]>t);const[a,z]=i<0?[ks.at(-1),ks.at(-1)]:[ks[Math.max(0,i-1)],ks[i]],f=a===z?0:Math.max(0,(t-a[0])/(z[0]-a[0]));
  const from=c=='s'?V(a[1]):a[1],to=c=='s'?V(z[1]):z[1];o[b][c]=from.map((v,k)=>v+(to[k]-v)*f)}}return o};
const matrix=Model.prototype.matrix;Model.prototype.matrix=function(b){const P=this.pose?.[b.name];if(!P||P.s===undefined)return matrix.call(this,b);
 // the lib's matrix for this bone without scale, then the scale about its pivot
 const k=V(P.s),pose=this.pose;this.pose={...pose,[b.name]:{...P,s:undefined}};const m=matrix.call(this,b);this.pose=pose;
 const p=b.pivot,S=[0,1,2].flatMap(i=>[0,1,2].map(j=>m[i*4+j]*k[j]).concat(0));for(let i=0;i<3;i++)S[i*4+3]=m[i*4+3]+[0,1,2].reduce((n,j)=>n+m[i*4+j]*p[j]*(1-k[j]),0);return S};
const gecko=Model.prototype.gecko;Model.prototype.gecko=function(){const anims=this.anims;
 // the lib writes one number for scale: hand it the first, then put all three in
 this.anims=Object.fromEntries(Object.entries(anims).map(([n,A])=>[n,{...A,keys:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>[b,ch.s?{...ch,s:ch.s.map(([t,v])=>[t,V(v)[0]])}:ch]))}]));
 const g=gecko.call(this);this.anims=anims;for(const[name,A]of Object.entries(anims))for(const[b,ch]of Object.entries(A.keys))if(ch.s)
  g.animations[name].bones[b].scale=Object.fromEntries(ch.s.map(([t,v])=>[t.toFixed(4).replace(/0{1,3}$/,''),{vector:V(v).map(x=>+x.toFixed(3))}]));return g};
const bbm=Model.prototype.bbmodel;Model.prototype.bbmodel=function(){const m=bbm.call(this);for(const A of m.animations)for(const a of Object.values(A.animators))for(const k of a.keyframes)if(k.channel=='scale'&&Array.isArray(k.data_points[0].x)){const[x,y,z]=k.data_points[0].x;k.data_points=[{x,y,z}]}return m};

/** Every key names a bone, and times only go up. */
export function check(m){const names=new Set(m.bones.map(b=>b.name));for(const b of m.bones){if(b.parent&&!names.has(b.parent))throw Error(m.id+': no parent '+b.parent);for(const c of b.cubes)if(c.size.some(v=>!Number.isInteger(v)))throw Error(m.id+' '+b.name+': broken size '+c.size)}
 for(const[n,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){if(!names.has(b)||b=='look')throw Error(`${m.id} ${n}: ${b}`);for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${n} ${b} ${x[0]}`)})}}
const ASSETS=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname,ART=new URL('../',import.meta.url).pathname;
export function put(file,data){fs.mkdirSync(file.slice(0,file.lastIndexOf('/')),{recursive:true});fs.writeFileSync(file,data)}
/** The game's files of one model and its Blockbench file. */
export function ship(m,{texture=true,anims=true}={}){check(m);const g=m.geo(),d=g['minecraft:geometry'][0].description;Object.assign(d,{visible_bounds_width:6,visible_bounds_height:6.5,visible_bounds_offset:[0,2.5,0]});
 put(`${ASSETS}geo/entity/${m.id}.geo.json`,JSON.stringify(g)+"\n");if(anims)put(`${ASSETS}animations/entity/${m.id}.animation.json`,JSON.stringify(m.gecko())+"\n");
 if(texture){put(`${ASSETS}textures/entity/${m.id}.png`,png(m.tw,m.th,m.tex));put(`${ASSETS}textures/entity/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow))}
 put(`${ART}${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture',m.tw,m.th,'used rows',m.used)}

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

/** A torn slit with light in it, on a flat patch: along the points (in units of the patch), thinning to its ends,
 *  ragged, brightest in the middle, with a dark torn edge round it and nothing beyond. */
export const slit=(light,pts,half)=>(f,w,h,r,c)=>{const k=w/c.size[0],seg=pts.slice(1).map((b,i)=>[pts[i],b,Math.hypot(b[0]-pts[i][0],b[1]-pts[i][1])]),all=seg.reduce((n,s)=>n+s[2],0);
 return(x,y)=>{const u=(x+.5)/k,v=(y+.5)/k;let d=1e9,t=0,done=0;for(const[a,b,l]of seg){const q=Math.max(0,Math.min(1,((u-a[0])*(b[0]-a[0])+(v-a[1])*(b[1]-a[1]))/(l*l))),e=Math.hypot(u-a[0]-(b[0]-a[0])*q,v-a[1]-(b[1]-a[1])*q);if(e<d){d=e;t=(done+l*q)/all}done+=l}
  const mid=Math.abs(2*t-1),wide=half*(1-.65*mid**1.5)+(h2(x*3+pts[0][0],y)-.5)*(all<5.5?.3:.6);
  if(d<=wide)return[...(mid<.55&&d<wide*.55?mix(light,[255,255,255],.65):mid>.7?sh(light,.72):light),1];
  return d<=wide+.35+h2(x,y*5)*.8?[7,8,15,0]:[0,0,0,-1]}};
