// Shared by the witch drafts: materials, export, and true-size sheets. Helpers live here, not in kit.mjs.
import fs from'node:fs';import{png,rng}from'./lib.mjs';import{Model,sh,mix,stone}from'./kit.mjs';
export{rng};
/** A lighter, colder rim. glow: a trace of it in the glowmask, so the upper edges stay readable against a night sky. */
export const rim=(mat,k=.24,glow=.16)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
 if(v[3]||w<2||h<2||f=='down'||!(x==0||y==0||x==w-1))return v;
 return[...mix(v.slice(0,3),[138,152,182],y==0?k:k*.6),Math.min(.75,y==0?glow*2.8+.14:glow*1.5+.08)]}};
export const GRN=[128,255,52],PALE=[222,255,150],DGRN=[48,150,30];
/** Folded, mouldy cloth with a lower edge that is torn to uneven lengths. */
export const cloth=(base,{rag=1,patch=0}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),col=[...Array(w)].map((_,i)=>(i%3==1?1.16:i%3==2?.82:1)*(.92+r()*.16)),
 torn=[...Array(w)].map(()=>rag&&h>4&&r()<.6?1+(r()<.4):0),px=Math.floor(r()*Math.max(1,w-3)),py=Math.floor(r()*Math.max(1,h-4));
 return(x,y)=>{let k=col[x]*(.86+g[y*w+x]*.28);if(y==0)k*=1.2;if(f=='down')k*=.55;let c=base;if(patch&&w>3&&h>5&&x>=px&&x<px+3&&y>=py&&y<py+3){c=[86,70,50];if(x==px||y==py)k*=.7}
  if(f!='up'&&f!='down'&&y>=h-torn[x])k*=.42;if(g[y*w+x]>.975)c=[62,74,42];return[...sh(c,k),0]}};
/** Bark: long uneven furrows that wander, so that it does not read as planks. */
export const bark=(from,to)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),cut=new Set();for(let k=0;k<w*h/22;k++){let x=Math.floor(r()*w),y=Math.floor(r()*h);for(let n=3+r()*8;n>0&&y<h;n--,y++){cut.add(y*w+x);if(r()<.3)x=Math.max(0,Math.min(w-1,x+(r()<.5?-1:1)))}}
 return(x,y)=>{const i=y*w+x;let c=mix(from,to,g[i]);if(cut.has(i))c=sh(c,.55);else if(x&&cut.has(i-1))c=sh(c,1.2);if(f=='down')c=sh(c,.6);return[...c,0]}};
export const hair=base=>(f,w,h,r)=>{const col=[...Array(w)].map(()=>.6+r()*.7);return(x,y)=>[...sh(base,col[x]*(y>h-3?.7:1)),0]};
export const straw=stone([150,124,72],[96,78,46],{streak:.4});
/** A pale face of bark: two shut eyes and a closed mouth. */
export const barkFace=base=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;return(x,y)=>{const v=b(x,y),u=w-1-x;
 if(y==2&&(x==1||x==2||u==1||u==2))return[14,10,8,0];if(y==h-3&&x>1&&u>1)return[14,10,8,0];if(y==h-4&&(x==1||u==1))return[24,18,12,0];return v}};
export const gauze=(base,glow=0)=>(f,w,h,r)=>(x,y)=>{let k=((x+y)%2?1.14:.82)*(.9+r()*.2);if(x%3==0)k*=.82;return[...sh(base,k),glow]};
/** Shelf fungus: a dull, pale cap with a few spots that glow along its edge. */
export const fungus=k=>(f,w,h,r)=>(x,y)=>{const spot=r()<.18&&f!='up';return spot?[...sh(GRN,.6),k]:[...sh(f=='up'?[112,118,78]:[74,84,54],.8+r()*.35),k*.15]};
/** A jar: murky glass, and something small that burns low in the middle of it. */
export const jar=k=>(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)*.6)/w;return d<.3&&f!='up'&&f!='down'?[...sh(GRN,.8),k]:[...sh([54,76,54],(x==1?1.35:.85)+r()*.2),k*.2]};
/** The smile: a thin closed line of pale, uneven teeth. */
export const teeth=glow=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const gap=x%3==2&&w>3,c=gap?[74,64,52]:mix([186,176,146],[138,126,100],g[y*w+x]);return[...c,gap?glow*.4:glow]}};
/** A small light. k: how strongly it burns. */
export const light=k=>(f,w,h,r)=>(x,y)=>[...sh(r()<.3?PALE:GRN,.55+.45*k),k];
export const flame=k=>(f,w,h,r)=>(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)*.65)/w;const c=d<.3?PALE:d<.75?GRN:DGRN;return[...sh(r()>.85?mix(c,DGRN,.5):c,.45+.55*k),k]};

/** A bar from one point to another: branches, roots, limbs. */
export function strut(m,bone,a,b,th,mat,name=bone){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),mid=a.map((v,i)=>(v+b[i])/2),h=Math.round(l)+1,t=Math.max(1,Math.round(th));
  // the cube stands along y. It is turned about x first, then about z
 const rz=Math.atan2(-d[0],d[1])*180/Math.PI,rx=Math.asin(d[2]/l)*180/Math.PI;
 m.cube(bone,[mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,{name,rot:[rx,0,rz]})}
/** A tapering bar through several points. */
export const limb=(m,bone,pts,th,end,mat,name)=>{for(let i=1;i<pts.length;i++){const w=th+(end-th)*(i-1)/Math.max(1,pts.length-2);strut(m,bone,pts[i-1],pts[i],w,mat,name);
  if(i>1&&w>=4){const d=Math.round(w)+1;m.cube(bone,pts[i-1].map(v=>v-d/2),[d,d,d],mat,{name:name+'_knot',rot:[25,35,20]})}}};
/** Shrinks a finished shape about the ground point, keeping whole sizes. Only for the rough boss blocks. */
export function shrink(m,k){const s=v=>v*k;for(const b of m.bones){b.pivot=b.pivot.map(s);for(const c of b.cubes){const size=c.size.map(v=>Math.max(1,Math.round(v*k))),mid=c.from.map((v,i)=>(v+c.size[i]/2)*k);
  c.from=mid.map((v,i)=>v-size[i]/2);c.size=size;c.pivot=c.pivot.map(s);}}return m}

/** Moves everything so that the lowest point stands on the ground. */
export function ground(m){const dy=-m.bounds()[1][0];for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}return m}
/** Writes the .bbmodel to art/looks/witch/ (see TIERS.md) and the game files to out/. */
export function write(m){for(const[k,A]of Object.entries(m.anims||{}))for(const[b,ch]of Object.entries(A.keys)){
  if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 fs.mkdirSync('out',{recursive:true});fs.mkdirSync('../looks/witch',{recursive:true});
 fs.writeFileSync(`../looks/witch/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 fs.writeFileSync(`out/${m.id}.geo.json`,JSON.stringify(m.geo()));if(m.anims)fs.writeFileSync(`out/${m.id}.animation.json`,JSON.stringify(m.gecko()));
 fs.writeFileSync(`out/${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`out/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}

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
/** The vanilla witch's shape in flat colours of our own: a size guide only, no Mojang pixels. */
export function vanilla(){const m=new Model('vanilla',128,128,2),skin=stone([150,126,104],[134,112,92]),robe=stone([104,70,120],[84,56,100]),hat=stone([62,52,66],[48,40,52]),shoe=stone([80,60,44],[66,48,36]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 for(const x of[-4,0])c([x,0,-2],[4,12,4],shoe);c([-4,6,-3],[8,18,6],robe);c([-8,16,-4],[4,8,4],robe);c([4,16,-4],[4,8,4],robe);c([-4,16,-5],[8,4,4],robe);
 c([-4,24,-4],[8,10,8],skin);c([-1,23,-6],[2,4,2],skin);c([-5,32,-5],[10,2,10],hat);c([-3,34,-3],[7,4,7],hat);c([-2,38,-1],[4,4,4],hat);c([-1,42,1],[1,2,1],hat);return m.pack()}
