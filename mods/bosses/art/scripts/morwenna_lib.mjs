// Helpers of Morwenna's model: whole cube sizes, a texture density of its own for some cubes, struts and bars.
import{FACES}from'../../../mob-affixes/art/scripts/lib.mjs';import{Model}from'../../../mob-affixes/art/scripts/kit.mjs';
// lib.mjs lists the corners of down faces the wrong way round, which would hide them
const quads=Model.prototype.quads;Model.prototype.quads=function(){return quads.call(this).map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})};
/** A bar from one point to another: branches, roots, limbs. */
export function strut(m,bone,a,b,th,mat,name=bone){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1,t=Math.max(1,Math.round(th));
  // the cube stands along y. It is turned about x first, then about z
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bone,[mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,{name,rot:[rx,0,rz]})}
// ---- own texture density. A cube with .hd = k gets k texels per unit on an area of its own, with per-face UVs, so it
// may also have fractional sizes. The face, the skin, the hair and the bodice use it.
// GeckoLib wants whole cube sizes. A cube asked for with a fraction gets the nearest whole size and an inflate that
// makes up the difference, about the same middle, so that nothing of the approved shape moves. c.vis is what is seen:
// the materials that paint by position (face, veil, bodice) are given that.
function whole(c){if(c.vis)return;const s=c.size,mid=c.from.map((v,i)=>v+s[i]/2);let best;
 if(s.every(v=>Number.isInteger(v)))best={n:s,k:c.inflate,e:0};
 else for(let k=-.4;k<=.251;k+=.05){const n=s.map(v=>Math.max(1,Math.round(v-2*k))),e=n.reduce((t,v,i)=>t+((v+2*k-s[i])/s[i])**2,0)+k*k*.02;if(!best||e<best.e)best={n,k:+k.toFixed(2),e}}
 c.size=best.n;const front=c.from[2];c.from=mid.map((v,i)=>+(v-best.n[i]/2).toFixed(3));
 // the boxes of one face must stay flush in front
 if(c.mat.flush)c.from[2]=+(front+best.k).toFixed(3);c.inflate=best.k;c.vis={...c,from:c.from.map(v=>v-best.k),size:c.size.map(v=>v+2*best.k)}}
const texSize=c=>c.tsize||(c.tsize=c.size.map(v=>c.hd?Math.max(1,Math.round(v*c.hd)):v));
Model.prototype.pack=function(){const cs=this.bones.flatMap(b=>b.cubes);cs.forEach(whole);const dim=c=>{const[x,y,z]=texSize(c);return[2*(x+z),y+z]};
 let x=0,y=0,row=0;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full');c.uv=[x,y];x+=w;row=Math.max(row,h)}
 this.used=y+row;
 for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...texSize(c));const p=c.mat(f,w,h,this.r,c.vis);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const[r,g,b,gl,a=1]=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
  this.tex.set([r,g,b,255*a],k);
  // GeckoLib cuts a half-lit pixel out of the texture and draws it see-through: a pixel glows fully or not at all
  if(gl&&gl!=1)throw Error('glow '+gl+' on '+c.name);if(gl&&a)this.glow.set([r,g,b,255],k)}}return this};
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
// ---- scale by axis. The shared kit knows one number; GeckoLib takes three, and a cloak has to fall flat. A scale may be
// [x, y, z] here: in the pictures, in samples and in the animation file.
const then=(a,b)=>[0,1,2].flatMap(i=>[0,1,2,3].map(j=>a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0)));
const own=Model.prototype.matrix;Model.prototype.matrix=function(b){const pose=this.pose,P=pose?.[b.name]||{},s=Array.isArray(P.s)?P.s:[P.s??1,P.s??1,P.s??1];
 this.pose={[b.name]:{r:P.r,p:P.p}};const L=own.call(this,{...b,parent:null});this.pose=pose;
 const p=b.pivot,m=[0,1,2].flatMap(i=>[L[i*4]*s[0],L[i*4+1]*s[1],L[i*4+2]*s[2],L[i*4+3]+L[i*4]*p[0]*(1-s[0])+L[i*4+1]*p[1]*(1-s[1])+L[i*4+2]*p[2]*(1-s[2])]);
 return b.parent?then(this.matrix(this.bones.find(q=>q.name==b.parent)),m):m};
const flat=Model.prototype.sample;Model.prototype.sample=function(name,t){const keys=this.anims[name].keys,split={};
 for(const[b,ch]of Object.entries(keys))for(const[c,ks]of Object.entries(ch))(split[b]??={})[c]=c=='s'&&Array.isArray(ks[0][1])?null:ks;
 const A={...this.anims[name],keys:Object.fromEntries(Object.entries(split).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).filter(([,k])=>k))]))};
 const o=flat.call({anims:{[name]:A}},name,t);
 for(const[b,ch]of Object.entries(split))if(ch.s===null){const ks=keys[b].s,i=ks.findIndex(k=>k[0]>t),[a,z]=i<0?[ks.at(-1),ks.at(-1)]:[ks[Math.max(0,i-1)],ks[i]],f=a===z?0:Math.max(0,(t-a[0])/(z[0]-a[0]));o[b].s=a[1].map((v,k)=>v+(z[1][k]-v)*f)}
 return o};
const gecko=Model.prototype.gecko;Model.prototype.gecko=function(){const wide=[];
 const anims=Object.fromEntries(Object.entries(this.anims).map(([n,A])=>[n,{...A,keys:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,ks])=>{
  if(c!='s'||!Array.isArray(ks[0][1]))return[c,ks];wide.push([n,b,ks]);return[c,ks.map(([t,v])=>[t,v[0]])]}))]))}]));
 const o=gecko.call(Object.assign(Object.create(Model.prototype),this,{anims}));
 for(const[n,b,ks]of wide)Object.values(o.animations[n].bones[b].scale).forEach((k,i)=>k.vector=ks[i][1].map(v=>+v.toFixed(3)));
 return o};
