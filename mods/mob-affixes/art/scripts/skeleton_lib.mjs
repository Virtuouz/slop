// Shared by the skeleton drafts: materials, torn cloth, export and a true-size sheet. Helpers live here, not in kit.mjs.
import fs from'node:fs';import{png,rng}from'./lib.mjs';import{Model,sh,mix,stone}from'./kit.mjs';
export const BLUE=[92,190,255],PALE=[215,244,255],DEEP=[36,92,190];

/** A faint, cold upper edge, so that a shape stays readable against a night sky. No outline round the box. */
export const rim=(mat,k=.2,glow=.4)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
 if(v[3]||w<2||h<2||y||f=='down'||f=='up')return v;return[...mix(v.slice(0,3),[140,160,196],k),glow]}};
// quiet surfaces: broad soft patches, no speckles
const boneOf=(light,dark)=>(f,w,h,r)=>{const n=Math.ceil(w/3+1),g=[...Array(n*Math.ceil(h/3+1))].map(()=>r());return(x,y)=>{let c=mix(light,dark,g[(y/3|0)*n+(x/3|0)]*.6+((x+y)&1)*.05);if(y==h-1&&h>2)c=sh(c,.8);if(f=='down')c=sh(c,.62);return[...c,0]}};
export const bone=rim(boneOf([168,161,142],[118,110,96]));
export const yellow=rim(boneOf([172,154,108],[118,100,66]));
export const old=rim(boneOf([142,132,111],[94,86,72]));
export const pale=rim(boneOf([188,182,164],[140,132,116]),.16,.36);
export const horn=rim(boneOf([122,104,82],[84,68,54]),.26,.42);
export const rust=rim(boneOf([88,68,56],[52,38,32]),.1,.06);
export const dark=stone([30,27,28],[16,14,16]);
export const wrap=rim(stone([66,48,38],[34,24,20]),.14,.05);
export const frost=(f,w,h,r)=>(x,y)=>[...mix([206,226,236],[128,168,196],r()),.2];
export const string=(f,w,h,r)=>(x,y)=>[...mix(PALE,BLUE,.6+r()*.3),.45];
export const spark=(f,w,h,r)=>(x,y)=>[...mix(PALE,BLUE,.35+r()*.4),1];
export const mist=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const v=g[y*w+x],k=y/Math.max(1,h-1);return[...mix([150,190,220],[60,104,160],k),.45,v<.35+k*.45?0:1]}};

/**
 * Torn cloth: the lower edge is ragged in uneven tongues and a few holes are worn through. A fifth number of 0 leaves
 * a hole. tear: the most that may be missing at the bottom, as a share of the height.
 */
export const torn=(base,{tear=.4,holes=.025,trim}={})=>(f,w,h,r,c)=>{
 const seed=c.from[0]*31+c.from[1]*7+c.from[2]*13+w,R=rng(Math.round(seed*10)+5);
 // uneven tongues: a few points along the edge, joined, so that no two ends are level or square
 const cut=[];{let x=0,a=R()*tear*h;while(x<w){const span=1+Math.floor(R()*3),b=R()*tear*h*(R()<.3?.2:1);for(let i=0;i<span;i++)cut.push(a+(b-a)*(i+1)/span+(R()-.5));x+=span;a=b}}
 const phase=R()*6,fold=[...Array(w+1)].map((_,x)=>.93+.12*Math.sin(x*.9+phase)),g=[...Array(w*h)].map(()=>r()),worn=[...Array(w*h)].map(()=>R()<holes);
 return(x,y)=>{const u=f=='south'?w-1-x:x;let col=sh(base,fold[u]*(.86+((x+y)&1)*.08+g[y*w+x]*.2)*(1-.22*y/h));
  if(y==0)col=mix(col,[130,146,178],.3);
  if(trim&&y<2)col=mix(col,trim,.7);
  const flat=f=='up'||f=='down';if(f=='down')col=sh(col,.6);
  const gone=!flat&&(y>=h-cut[u]||y>1&&y<h-2&&worn[y*w+u]);
  const hem=!flat&&!gone&&y>=h-cut[u]-1.2;if(hem)col=mix(col,[130,146,178],.2);
  return[...col,gone?0:y==0?.25:hem?.12:0,gone?0:1]}};
export const crimson=torn([92,30,40]),crimsonTrim=torn([92,30,40],{trim:[134,108,62]});
export const black=torn([34,30,38],{tear:.45}),veil=torn([30,27,36],{tear:.6,holes:.07}),rot=torn([52,30,42],{tear:.45,holes:.06});

export const marrow=rim(boneOf([102,95,82],[66,60,52]));
/** Model whose materials may leave holes: a fifth number of 0 makes that texel see-through. */
export function make(id,size,seed,k=1){const m=new Model(id,size,size,seed);
 const bone=m.bone.bind(m);m.bone=(n,p,pivot,rot)=>bone(n,p,pivot.map(v=>v*k),rot);
 const cube=m.cube.bind(m);
 m.cube=(b,f,s,mat,o={})=>{
  // m.zoom draws a few bones larger about one point, such as a head
  const Z=m.zoom;if(Z?.bones.includes(b)){const g=(v,i)=>Z.about[i]+(v-Z.about[i])*Z.k;
   f=f.map((v,i)=>g(v+s[i]/2,i)-s[i]*Z.k/2);s=s.map(v=>v*Z.k);if(o.pivot)o={...o,pivot:o.pivot.map(g)}}
  const n=s.map(v=>Math.max(1,Math.round(v))),grow=(o.inflate||0)*k;
  // k other than 1 draws the cube smaller or larger without changing its texture
  const at=f.map((v,i)=>(v+s[i]/2)*k-n[i]/2),odd=k==1?0:s.reduce((a,v,i)=>a+v*k-n[i],0)/6;
  if(o.pivot)o={...o,pivot:o.pivot.map(v=>v*k)};o={...o,inflate:grow+odd};
  return cube(b,at,n,(face,w,h,r,c)=>{const p=mat(face,w,h,r,c);return(x,y)=>{const v=p(x,y);if(v[4]===0)c.holes.push([face,x,y]);return v}},o)};
 const pack=m.pack.bind(m);m.pack=()=>{for(const b of m.bones)for(const c of b.cubes)c.holes=[];pack();
  for(const b of m.bones)for(const c of b.cubes){const[W,H,D]=c.size,at={north:[D,D],east:[0,D],west:[D+W,D],south:[2*D+W,D],up:[D,0],down:[D+W,0]};
   for(const[f,x,y]of c.holes){const k=((c.uv[1]+at[f][1]+y)*m.tw+c.uv[0]+at[f][0]+x)*4;m.tex[k+3]=0;m.glow[k+3]=0}}return m};
 return m}

/** A faint cold light along the upper edge of antlers and shoulders, to find a shape by at night. Call after pack(). */
export function rime(m,names=['antler','tine','pauldron','shoulder_cloth','clavicle']){
 const boxes=m.bones.flatMap(b=>b.cubes).filter(c=>names.includes(c.name)).map(c=>[c.uv[0],c.uv[1],2*(c.size[0]+c.size[2]),c.size[1]+c.size[2]]);
 for(const{n,uv:[u,v,w,h]}of m.quads())if(n[1]>.3&&boxes.some(([x,y,W,H])=>u>=x&&u<x+W&&v>=y&&v<y+H))for(let j=0;j<(h>=w?h:w);j++){
  const at=(h>=w?(v+j)*m.tw+u:v*m.tw+u+j)*4;if(!m.tex[at+3]||m.glow[at+3]>150)continue;const c=mix([...m.tex.slice(at,at+3)],[128,166,224],.11);m.tex.set(c,at);m.glow.set([...c,168],at)}
 return m}

/** A bar from one point to another: bones, antlers, struts. */
export function bar(m,bn,a,b,th,mat,name=bn,o={}){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.max(1,Math.round(l+.4));
 // cube sizes are whole pixels; a thinner bar is a whole one drawn in a little
 const t=Array.isArray(th)?th:[th,th],n=t.map(v=>Math.max(1,Math.round(v))),grow=(t[0]-n[0]+t[1]-n[1])/4;
 // the cube is turned about x first and then about z
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bn,[mid[0]-n[0]/2,mid[1]-h/2,mid[2]-n[1]/2],[n[0],h,n[1]],mat,{name,rot:[rx,0,rz],inflate:grow,...o})}
/** A chain of bars through a list of points. ths: thickness of each, or one for all. */
export function path(m,bn,pts,ths,mat,name){for(let i=1;i<pts.length;i++)bar(m,bn,pts[i-1],pts[i],Array.isArray(ths)?ths[i-1]:ths,mat,name)}

/** Moves everything so that the lowest point stands on the ground. */
export function ground(m){const dy=-m.bounds()[1][0];for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}return m}

/** Writes the .bbmodel to art/looks/skeleton/ and the game files to out/. The script calls +X left, as today's model does; the names are swapped here. */
export function write(m){const flip=n=>n.replace(/left|right/g,s=>s=='left'?'right':'left');
 for(const b of m.bones){b.name=flip(b.name);if(b.parent)b.parent=flip(b.parent)}
 for(const A of Object.values(m.anims||{})){A.keys=Object.fromEntries(Object.entries(A.keys).map(([b,k])=>[flip(b),k]));
  for(const[b,ch]of Object.entries(A.keys)){if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(`${m.id}: ${b}`);for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${b} ${x[0]}`)})}}
 fs.mkdirSync('out',{recursive:true});fs.mkdirSync('../looks/skeleton',{recursive:true});
 fs.writeFileSync(`../looks/skeleton/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 fs.writeFileSync(`out/${m.id}.geo.json`,JSON.stringify(m.geo()));if(m.anims)fs.writeFileSync(`out/${m.id}.animation.json`,JSON.stringify(m.gecko()));
 fs.writeFileSync(`out/${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`out/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}

// ---- sheets. Like Model.render, but several models side by side and without perspective, so sizes are true.
export const turn=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, anim, t, pose} entries (model, screen offset in units) standing on one ground line. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70],clip=0}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t=0,pose}of items){m.pose=pose||(anim?m.sample(anim,t):null);
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const r=turn([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=turn([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.24:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(D)<1e-6||nv[2]<=0)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;
     // clip: the ground hides what is under it
     if(clip&&e0*p[tri[0]][1]+e1*p[tri[1]][1]+e2*p[tri[2]][1]<0)continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 Q:2,5,5,6,3 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 X:5,5,2,5,5 Y:5,5,2,2,2 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
export function stack(file,W,panels){const H=panels.reduce((n,p)=>n+p.length/4/W,0),o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of panels){o.set(p,at);at+=p.length}fs.writeFileSync(file,png(W,H,o))}
/** A plain player-sized figure, 32 units like the vanilla player model at its 0.9375 scale. */
export function player(){const m=new Model('player',64,64,1),skin=stone([186,148,120],[170,132,108]),shirt=stone([74,128,140],[60,110,124]),legs=stone([64,70,120],[52,56,100]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-8,11,-2],[4,11,4],shirt);c([4,11,-2],[4,11,4],shirt);c([-4,22,-4],[8,8,8],skin);return m.pack()}
/** The vanilla skeleton's shape in flat bone of our own: a size guide only, no Mojang pixels. */
export function vanilla(){const m=new Model('vanilla',64,64,2),g=stone([184,184,178],[160,160,156]),h=(f,w,hh,r)=>{const b=g(f,w,hh,r);return f!='north'?b:(x,y)=>y==4&&(x==1||x==2||x==5||x==6)?[40,40,44,0]:b(x,y)};
 m.bone('root',null,[0,0,0]);const c=(f,s,mat=g)=>m.cube('root',f,s,mat);
 for(const x of[-3,1])c([x,0,-1],[2,12,2]);c([-4,12,-2],[8,12,4]);for(const x of[-6,4])c([x,12,-1],[2,12,2]);c([-4,24,-4],[8,8,8],h);return m.pack()}
