// Shared by the zombie drafts: materials, shapes, export and true-size sheets. Helpers live here, not in kit.mjs.
import fs from'node:fs';import{png,rng}from'./lib.mjs';import{Model,sh,mix,stamp}from'./kit.mjs';

export{sh,mix};
export const GREEN=[130,255,110],GREEND=[44,150,62];
const noise=(w,h,r)=>[...Array(w*h)].map(()=>r());
/** A faint cold edge along the top only, for materials not painted below. */
export const rim=(mat,k=.24,glow=.17)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);return v[3]||y||h<2||f=='down'?v:[...mix(v.slice(0,3),COLD,k),glow]}};
const mottle=cols=>(f,w,h,r)=>{const g=noise(w,h,r);return(x,y)=>[...sh(cols[g[Math.floor(y/2)*w+Math.floor(x/2)]>.8?1:0],(y==h-1&&h>1?.8:1)*(.97+g[y*w+x]*.06)),0]};
// ---- drawn painters. Each face is painted as a small picture: ground, then what has happened to it, then its edges.
const COLD=[146,172,196];
/** draw(c) paints into c; afterwards the face gets light top and side edges and the faint cold rim along the top. */
export const paint=(draw,{edge=true,rimK=.24,rimG=.17,amp=.56}={})=>(f,w,h,r)=>{const P=[...Array(w*h)].map(()=>[0,0,0,0]),inside=(x,y)=>x>=0&&y>=0&&x<w&&y<h;
 const c={f,w,h,r,
  set(x,y,col,g=0){x=Math.round(x);y=Math.round(y);if(inside(x,y))P[y*w+x]=[...col,g]},
  mul(x,y,k){x=Math.round(x);y=Math.round(y);if(inside(x,y)){const p=P[y*w+x];P[y*w+x]=[...sh(p.slice(0,3),k),p[3]]}},
  tint(x,y,col,t){x=Math.round(x);y=Math.round(y);if(inside(x,y)){const p=P[y*w+x];P[y*w+x]=[...mix(p.slice(0,3),col,t),p[3]]}},
  fill(fn){for(let y=0;y<h;y++)for(let x=0;x<w;x++)P[y*w+x]=[...fn(x,y),0]},
  /** A rounded patch of another colour, ragged at its border. */
  blob(col,t,cx,cy,rx,ry){for(let y=Math.floor(cy-ry);y<=cy+ry;y++)for(let x=Math.floor(cx-rx);x<=cx+rx;x++){const d=((x-cx)/rx)**2+((y-cy)/ry)**2;if(d<=1&&(d<.55||r()<.6))c.tint(x,y,col,t)}},
  /** A line that wanders and may branch: cracks, veins, fissures, runs. lip: brightness of the pixel beside it. */
  walk(x,y,dx,dy,len,col,t,lip=0,branch=0){for(let i=0;i<len;i++){c.tint(x,y,col,t);if(lip)c.mul(x+(dy?1:0),y-(dy?0:1),lip);
    if(dy){y+=dy;if(r()<.35)x+=r()<.5?-1:1}else{x+=dx;if(r()<.35)y+=r()<.5?-1:1}if(branch&&r()<branch)c.walk(x,y,dy?(r()<.5?-1:1):0,dy?0:1,Math.round(len/3),col,t)}}};
 draw(c);
 const mean=[0,1,2].map(i=>P.reduce((n,p)=>n+p[i],0)/P.length);for(const p of P)if(!p[3])for(let i=0;i<3;i++)p[i]=mean[i]+(p[i]-mean[i])*amp;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){let k=1;if(edge){if(w>2&&x==0)k*=.76;if(w>2&&x==w-1)k*=.86;if(h>2&&y==0)k*=1.14;if(h>2&&y==h-1)k*=.72}if(f=='down')k*=.6;
  const p=P[y*w+x];let col=sh(p.slice(0,3),k),g=p[3];if(!g&&!y&&h>1&&f!='down'){col=mix(col,COLD,rimK);g=rimG}P[y*w+x]=[...col,g]}
 return(x,y)=>P[y*w+x]};
const count=(c,per)=>Math.floor(c.w*c.h/per+c.r());
const at=c=>[Math.floor(c.r()*c.w),Math.floor(c.r()*c.h)];
/** Dead skin: blood settled in patches and low down, creases, dark veins, the form of a thin limb. */
export const skin=(base,{livid=[118,90,118],vein=[86,90,98],low=.25}={})=>paint(c=>{const{w,h,r}=c;
 c.fill((x,y)=>sh(base,.96+r()*.08));
 for(let i=count(c,36);i>0;i--){const[x,y]=at(c);c.blob(livid,.34,x,y,1.5+r()*2,1.5+r()*2)}
 for(let i=count(c,40);i>0;i--){const[x,y]=at(c);c.blob(sh(base,.7),.6,x,y,1+r()*1.5,1+r()*2)}
 if(low)for(let x=0;x<w;x++)for(let y=Math.round(h*.7);y<h;y++)c.tint(x,y,livid,low*(.4+r()*.6));
 for(let i=count(c,13);i>0;i--){const[x,y]=at(c),l=2+Math.floor(r()*2);for(let k=0;k<l;k++){c.mul(x+k,y+(k>1?1:0),.68);c.mul(x+k,y-1+(k>1?1:0),1.16)}}
 for(let i=count(c,44);i>0;i--)c.walk(Math.floor(r()*w),Math.floor(r()*h*.4),0,1,3+r()*h*.5,vein,.5,0,.15);
 if(w>1&&w<=4)for(let y=0;y<h;y++){c.mul(Math.floor(w/2),y,1.14);c.mul(0,y,.9)}});
/** A starved chest and back: ribs under the skin, breastbone, spine. */
export const chest=(base,o)=>{const b=skin(base,o);return(f,w,h,r)=>{const p=b(f,w,h,r);return(x,y)=>{let v=p(x,y);const m=(w-1)/2,d=Math.abs(x-m);let k=1;
 if(f=='north'||f=='south'){const q=y-Math.floor(d/3);if(y>0&&y<h-1){if(d<1)k=f=='north'?(y%3==2?.8:1.14):(y%3==0?1.3:y%3==1?.9:.55);else if(f=='south'&&d<2.2)k=.66;else k=q%3==1?1.2:q%3==2?.6:.94}}
 else if(f!='up'&&f!='down'){const q=y+Math.floor((f=='east'?x:w-1-x)/3);k=q%3==1?1.18:q%3==2?.62:.95}
 return[...sh(v.slice(0,3),k),v[3]]}}};
/** Old cloth: hanging folds, stains, rents with frayed lips, a hem in tatters. */
export const cloth=(base,{band=7,stain=[72,58,40],rent=1,hem=true,folds=1}={})=>paint(c=>{const{w,h,r}=c,off=Math.floor(r()*6),F=[1.16,1,.72,.92,1.1,.82];
 c.fill((x,y)=>sh(base,(1+(F[(x+off+(y>h*.55&&x%2?1:0))%6]-1)*folds)*(.97+r()*.06)));
 for(let i=count(c,30);i>0;i--){const[x,y]=at(c);c.blob(stain,.55,x,y,1+r()*2.5,1+r()*2)}
 if(band)for(let y=band-2+Math.floor(r()*3);y<h-2;y+=band)for(let x=0;x<w;x++){const j=y+(x>w/2?1:0);c.mul(x,j,.62);c.mul(x,j-1,1.18)}
 for(let i=Math.floor(count(c,45)*rent);i>0;i--){const x=Math.floor(r()*w),y=Math.floor(r()*Math.max(1,h-3)),l=2+Math.floor(r()*3);for(let k=0;k<l;k++){c.mul(x,y+k,.34);c.mul(x+1,y+k,1.25)}}
 if(hem&&h>4)for(let x=0;x<w;x++){const d=1+Math.floor(r()*3);for(let k=0;k<d;k++)c.mul(x,h-1-k,k==d-1?1.2:.48)}});
/** Bark and old root: ridges, fissures between them, a knot here and there. */
export const bark=base=>paint(c=>{const{w,h,r}=c,long=h>=w,F=[1.24,.96,.6,1.08,.74],off=Math.floor(r()*5);
 c.fill((x,y)=>sh(base,F[((long?x:y)+off+(r()<.08?1:0))%5]*(.94+r()*.12)));
 for(let i=count(c,14);i>0;i--){const[x,y]=at(c);c.walk(x,y,long?0:1,long?1:0,2+r()*5,sh(base,.3),.8,1.2)}
 for(let i=count(c,48);i>0;i--){const[x,y]=at(c);c.blob(sh(base,.45),.8,x,y,1.4,1.4);c.set(x,y,sh(base,1.35))}
 for(let i=count(c,60);i>0;i--){const[x,y]=at(c);c.blob([72,92,48],.7,x,y,1.5,1)}},{amp:.46});
/** Bone worn through: cracks, pits, stained ends. */
export const old_bone=(base=[186,176,146])=>paint(c=>{const{w,h,r}=c;c.fill((x,y)=>sh(base,.95+r()*.08));
 for(let i=count(c,30);i>0;i--){const[x,y]=at(c);c.blob([128,104,72],.55,x,y,1.5,1.5)}
 for(let i=count(c,18);i>0;i--){const[x,y]=at(c);c.walk(x,y,r()<.5?1:0,0,2+r()*4,[72,58,40],.75,1.14)}
 for(let i=count(c,12);i>0;i--){const[x,y]=at(c);c.mul(x,y,.6)}
 if(h>3)for(let x=0;x<w;x++){c.tint(x,0,[210,200,172],.5);c.tint(x,h-1,[104,86,60],.6)}});
export const hair=base=>paint(c=>{const{w,h,r}=c,F=[.66,1.3,.95,.56,1.12],off=Math.floor(r()*5);c.fill((x,y)=>sh(base,F[(x+off+(y>h/2&&r()<.5?1:0))%5]*(y==1?1.28:1)*(.95+r()*.1)))},{rimG:.1});
/** Earth: clumps with dark between them and small stones. */
export const loam=base=>paint(c=>{const{w,h,r}=c,g=noise(w,h,r);c.fill((x,y)=>sh(base,[.66,1,1.3][Math.floor(g[Math.floor(y/2)*w+Math.floor((x+Math.floor(y/2))/2)]*3)]*(.92+r()*.16)));
 for(let i=count(c,11);i>0;i--){const[x,y]=at(c);c.set(x,y,sh([142,128,100],.8+r()*.4));c.mul(x,y+1,.55)}});
export const rope=base=>paint(c=>{c.fill((x,y)=>sh(base,[1.28,.95,.6][(x+y)%3]))});
export const weed=paint(c=>{const{w,h,r}=c;c.fill((x,y)=>sh([58,86,52],[1.3,.8,1,.6][(x*2+Math.floor(y/2))%4]*(.9+r()*.2)))},{rimG:.08});
export const flesh=skin([136,146,122]);
export const bruised=skin([118,112,100],{livid:[104,76,108],low:.7});
/** Dull iron: rust running down from the top, pits, a bright worn edge. */
export const rust=paint(c=>{const{w,h,r}=c;c.fill((x,y)=>sh([92,86,80],.94+r()*.1));for(let i=count(c,26);i>0;i--){const[x,y]=at(c);c.blob([124,76,44],.75,x,y,1+r()*2,1+r()*1.5)}
 for(let i=count(c,16);i>0;i--)c.walk(Math.floor(r()*w),Math.floor(r()*h*.3),0,1,2+r()*h*.6,[128,68,36],.8,1.12);for(let i=count(c,14);i>0;i--){const[x,y]=at(c);c.mul(x,y,.5);c.mul(x,y-1,1.35)}});
export const iron=paint(c=>{const{w,h,r}=c;c.fill((x,y)=>sh([98,98,94],[1.2,.88,1,.76][(x+y*2)%4]*(.95+r()*.1)));for(let i=count(c,18);i>0;i--){const[x,y]=at(c);c.blob([124,80,48],.65,x,y,1.2,1.2)}});
/** The gravestone's rock: cracks that branch, lichen, moss at the foot. */
export const rock=paint(c=>{const{w,h,r}=c,g=noise(w,h,r);c.fill((x,y)=>sh([126,130,126],[.86,1,1.14][Math.floor(g[Math.floor(y/2)*w+Math.floor(x/2)]*3)]*(.95+r()*.1)));
 for(let i=count(c,50);i>0;i--)c.walk(Math.floor(r()*w),Math.floor(r()*h*.6),0,1,3+r()*h*.4,[52,54,52],.8,1.18,.2);
 for(let i=count(c,40);i>0;i--){const[x,y]=at(c);c.blob([168,170,146],.5,x,y,1.2,1.2)}
 for(let x=0;x<w;x++)for(let y=h-1;y>h*.7;y--)if(g[y*w+x]>.42)c.set(x,y,sh([66,88,48],.7+g[y*w+x]*.6))},{rimK:.3,rimG:.2});
export const soil=loam([70,56,40]);
export const root=bark([112,94,66]);
export const wood=paint(c=>{const{w,h,r}=c,long=h>=w,n=long?w:h,l=long?h:w,off=Math.floor(r()*4);
 c.fill((x,y)=>{const a=long?x:y,b=long?y:x;return sh([90,70,48],[1.2,.9,1.05,.7][(a+off+Math.floor(Math.sin(b/3+a)*.8+.5)+4)%4]*(.94+r()*.12))});
 for(let a=3;a<n-1;a+=4)for(let b=0;b<l;b++)c.mul(long?a:b,long?b:a,.55);
 for(let i=count(c,44);i>0;i--){const[x,y]=at(c);c.blob([46,32,20],.8,x,y,1.3,1.3);c.set(x,y,[128,100,68])}
 for(let i=count(c,30);i>0;i--){const[x,y]=at(c);c.walk(x,y,long?0:1,long?1:0,3+r()*4,[40,28,18],.8,1.2)}});
export const bone=old_bone();
/** Dead skin, palest: on faces and hands, smoother than the body so that it stands out. */
export const pale=paint(c=>{const{r}=c;c.fill(()=>sh([158,160,138],.96+r()*.08));for(let i=count(c,30);i>0;i--){const[x,y]=at(c);c.blob([124,108,116],.4,x,y,1.5,1.5)}
 for(let i=count(c,22);i>0;i--){const[x,y]=at(c);c.mul(x,y,.76);c.mul(x+1,y,.82);c.mul(x,y-1,1.1)}});
export const rag=cloth([104,94,70]);
export const dark=(f,w,h,r)=>(x,y)=>[...sh([22,17,16],.8+r()*.4),0];
export const tooth=(f,w,h,r)=>(x,y)=>[...sh([184,172,134],.8+r()*.3),.08];
export const green=(f,w,h,r)=>(x,y)=>[...mix(GREEND,GREEN,.35+r()*.65),1];

/** A calm dead face: two small sunken pits with one spark each, a flat closed line for a mouth. */
export const face=({spark=1,glow=.7,mouth=true}={})=>(f,w,h,r,c)=>{const b=pale(f,w,h,r,c);if(f!='north')return b;
 const pit=w>=12?3:2,lx=Math.max(1,Math.round(w*.14)),rx=w-lx-pit,ey=Math.round(h*.36);
 return(x,y)=>{for(const[ex,right]of[[lx,0],[rx,1]]){const i=x-ex,j=y-ey;
   if(i>=0&&i<pit&&j>=0&&j<pit){if(spark&&i==(right?0:pit-1)&&j==pit-1)return[...mix(GREEND,GREEN,glow),glow];return[12,12,10,0]}
   if(j==-1&&i>=-1&&i<=pit)return[88,92,72,0];if(j==pit&&i>=0&&i<pit)return[108,112,90,0]}
  if(mouth&&y==h-2&&x>=lx+(pit>2?1:0)&&x<w-lx)return[48,36,32,0];return b(x,y)}};
/** The gravestone's face: a cut cross and lines of worn writing, with a few letters still alight. */
export const engraved=(lit=0)=>(f,w,h,r,c)=>{const b=rock(f,w,h,r,c);if(f!='south'&&f!='north')return b;const g=noise(w,h,r),cx=Math.floor(w/2),top=Math.round(h*.12),arm=Math.max(2,Math.floor(w/5));
 return(x,y)=>{const post=(x==cx-1||x==cx)&&y>=top&&y<top+h*.45,bar=y>=top+2&&y<top+4&&x>=cx-arm&&x<cx+arm;
  if(post||bar)return f=='south'&&g[y*w+x]<lit?[...GREEND,.8]:[44,46,44,0];
  if(y>h*.62&&y<h-3&&y%3==0&&x>1&&x<w-2&&g[y*w+x]>.35)return[62,64,62,0];return b(x,y)}};

// ---- shapes
/** The front of a face painted as one piece of W by H, cut out for a part of it that starts at dx, dy. */
export const crop=(mat,W,H,dx,dy)=>(f,w,h,r,c)=>{if(f!='north')return mat(f,w,h,r,c);const p=mat(f,W,H,r,c);return(x,y)=>p(x+dx,y+dy)};
export const add=(m,bone,name,from,size,mat,rot,pivot)=>m.cube(bone,from,size,mat,{name,rot,pivot});
/** A bar from one point to another. */
export function strut(m,bone,a,b,th,mat,name='strut'){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1;
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/(l||1))*180/Math.PI; // the renderer turns about x first, then z
 m.cube(bone,[mid[0]-th/2,mid[1]-h/2,mid[2]-th/2],[th,h,th],mat,{name,rot:[rx,0,rz]})}
export const path=(m,bone,pts,th,mat,name)=>{for(let i=1;i<pts.length;i++)strut(m,bone,pts[i-1],pts[i],Array.isArray(th)?th[i-1]:th,mat,name)};
/** A chain along a list of points: links that turn a quarter each time. s: the link's size. */
export function chain(m,bone,pts,s=1){let k=0;for(let i=1;i<pts.length;i++){const a=pts[i-1],b=pts[i],d=b.map((v,j)=>v-a[j]),l=Math.hypot(...d),n=Math.max(1,Math.round(l/(1.8*s)));
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/(l||1))*180/Math.PI; // the renderer turns about x first, then z
 for(let j=0;j<n;j++,k++){const c=a.map((v,q)=>v+d[q]*(j+.5)/n),size=k%2?[s,2*s,2*s]:[2*s,2*s,s];
  m.cube(bone,c.map((v,q)=>v-size[q]/2),size,iron,{name:'link',rot:[rx,0,rz]})}}}
/** Clots over a block's surface, so that no side stays flat. */
export function lumps(m,bone,from,size,n,s,seed,mat=soil,name='clod'){const r=rng(seed);for(let i=0;i<n;i++){const d=Math.max(1,s-1+Math.floor(r()*3)),axis=Math.floor(r()*3),end=r()<.5&&axis!=1?0:1;
 const p=from.map((v,k)=>v+(k==axis?end*size[k]:r()*size[k])-d/2);
 m.cube(bone,p.map(v=>Math.round(v*2)/2),[d,Math.max(1,d-1),d],mat,{name,rot:[r()*60-30,r()*60-30,r()*60-30]})}}
/** A gravestone with a stepped, rounded top. y is its foot. */
export function stone(m,bone,x,y,z,w,h,d,{lit=0,rot,pivot=[x,y,z+d/2]}={}){const cap=Math.max(1,Math.round(w*.14)),P=(n,f,s,mat)=>m.cube(bone,f,s,mat,{name:n,rot,pivot});
 P('slab',[x-w/2,y,z],[w,h-cap*2,d],engraved(lit));P('slab_shoulder',[x-w/2+cap,y+h-cap*2,z],[w-cap*2,cap,d],rock);P('slab_crown',[x-w/2+cap*2,y+h-cap,z],[w-cap*4,cap,d],rock)}
/** A leaning wooden cross. */
export function cross(m,bone,[x,y,z],h,th,rot){const o={rot,pivot:[x,y,z]};m.cube(bone,[x-th/2,y,z-th/2],[th,h,th],wood,{name:'cross',...o});
 m.cube(bone,[x-h*.28,y+h*.62,z-th/2-.2],[Math.round(h*.56),th,th],wood,{name:'cross_arm',...o})}
/** A hand: a palm and four fingers hanging or gripping. dir: which way the fingers curl over an edge. */
export function hand(m,bone,[x,y,z],tilt=0,s=1){const o={rot:[0,0,tilt],pivot:[x,y,z]};m.cube(bone,[x-1.5*s,y,z],[3*s,2*s,s],pale,{name:'palm',...o});
 for(const[i,l]of[[0,3],[1,4],[2,3]])m.cube(bone,[x-1.5*s+i*1.1*s,y-l*s+.3,z-.6*s],[s*.8,l*s,s*.8],pale,{name:'finger',...o})}

/** Gives every cube its own id again. lib lists the elements in the outliner's order. */
function unique(d){let n=0;const go=b=>{b.children=b.children.map(c=>{if(typeof c!='string'){go(c);return c}const e=d.elements[n],id=`${e.uuid.slice(0,24)}${(n++).toString(16).padStart(12,'0')}`;e.uuid=id;return id})};
 d.outliner.forEach(go);return d}
/** A glow pixel has no strength in the game: GeckoLib cuts it out of the skin and draws it as see-through as it is
 * here. The faint edges and gleams of these looks can't be seen at night anyway, so they are left out. */
export function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<128)g.fill(0,i,i+4);else g[i+3]=255;return m}
/** Writes the .bbmodel to art/looks/zombie/ (see TIERS.md) and the game files to out/. */
export function write(m){for(const[k,A]of Object.entries(m.anims||{}))for(const[b,ch]of Object.entries(A.keys)){
  if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 fs.mkdirSync('out',{recursive:true});fs.mkdirSync('../looks/zombie',{recursive:true});
 fs.writeFileSync(`../looks/zombie/${m.id}.bbmodel`,JSON.stringify(unique(m.bbmodel())));
 fs.writeFileSync(`out/${m.id}.geo.json`,JSON.stringify(m.geo()));if(m.anims)fs.writeFileSync(`out/${m.id}.animation.json`,JSON.stringify(m.gecko()));
 fs.writeFileSync(`out/${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`out/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}

// ---- sheets. Like Model.render, but several models side by side and without perspective, so sizes are true.
const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, t} entries (model, screen offset in units, animation time) standing on one ground line. */
export const faces=m=>m.quads().map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];
 return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]],uv:f.uv,flip:1}:f});
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70]}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t,show=[]}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv,flip}of faces(m)){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.24:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=flip?[[1,0],[0,0],[0,1],[1,1]]:[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(D<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 Y:5,5,2,2,2 x:0,5,2,5,0 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 .:0,0,0,0,2 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
/** Stacks panels of one width into one picture. */
export function stack(file,W,panels){const H=panels.reduce((n,p)=>n+p.length/4/W,0),o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of panels){o.set(p,at);at+=p.length}fs.writeFileSync(file,png(W,H,o))}
/** A plain player-sized figure, 32 units like the vanilla player model at its 0.9375 scale. */
/** A plain player-sized figure, 32 units like the vanilla player model at its 0.9375 scale. */
export function player(){const m=new Model('player',64,64,1),skin=flat([186,148,120]),shirt=flat([74,128,140]),legs=flat([64,70,120]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-8,11,-2],[4,11,4],shirt);c([4,11,-2],[4,11,4],shirt);c([-4,22,-4],[8,8,8],skin);return m.pack()}
function flat(c){return mottle([c,sh(c,.9)])}
/** The vanilla zombie's shape in flat colors of our own: a size guide only, no Mojang pixels. */
export function vanilla(){const m=new Model('vanilla',64,64,2),skin=flat([104,146,94]),shirt=flat([70,140,140]),legs=flat([80,72,130]);m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,12,4],legs);c([0,0,-2],[4,12,4],legs);c([-4,12,-2],[8,12,4],shirt);for(const x of[-8,4]){c([x,20,-10],[4,4,8],skin);c([x,20,-2],[4,4,4],shirt)}
 c([-4,24,-4],[8,8,8],face({spark:0,mouth:false}));return m.pack()}
/** Whole pixel sizes around the same middle, then the texture. */
export function pack(m){for(const b of m.bones)for(const c of b.cubes){const s=c.size.map(v=>Math.max(1,Math.round(v)));c.from=c.from.map((v,i)=>+(v+(c.size[i]-s[i])/2).toFixed(3));c.size=s}return m.pack()}
/** Armor long in the ground: the drawn iron with moss settled along its upper edges. */
export const buried=(f,w,h,r,c)=>{const p=rust(f,w,h,r,c),g=noise(w,h,r);return(x,y)=>f!='down'&&y<3&&y>0&&g[y*w+x]>.3+y*.22?[...sh([74,90,48],.7+g[y*w+x]*.6),0]:p(x,y)};
/** Lifts the whole figure, frame by frame, by as much as a foot or a hand would sink into the ground. */
export function ground(m){for(const A of Object.values(m.anims)){const n=48,p=[];delete A.keys.root;m.anims._={length:A.length,keys:A.keys};
  for(let k=0;k<=n;k++){const t=+(A.length*k/n).toFixed(4);m.pose=m.sample('_',t);const lo=Math.min(...m.quads().flatMap(q=>q.p.map(v=>v[1])));p.push([t,[0,+Math.max(0,-.5-lo).toFixed(2),0]])}
  m.pose=null;delete m.anims._;A.keys.root={p}}return m}
