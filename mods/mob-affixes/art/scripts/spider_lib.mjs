// Shared by the spider drafts: materials, limbs, export, and a true-size contact sheet. Helpers live here, not in kit.mjs.
// Faces -Z, +X is the mob's right.
import fs from'node:fs';import{png}from'./lib.mjs';import{Model,sh,mix,stone}from'./kit.mjs';

export const GLOW=[232,255,226],PALE=[176,214,170];
/** A lighter, colder rim. glow: a trace of it in the glowmask, so the upper edges stay readable against a night sky. */
export const rim=(mat,k=.24,glow=.16)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
 if(v[3]||w<2||h<2||f=='down'||!(x==0||y==0||x==w-1))return v;
 return[...mix(v.slice(0,3),[138,152,182],y==0?k:k*.6),y==0?glow:glow*.4]}};
const grain=(w,h,r)=>[...Array(w*h)].map(()=>r());
// pale sagging hide with veins. veins: how many. eggs: how many glowing spots, few on purpose
export const hide=(base=[132,129,126],{veins=1,eggs=0,vein=[88,76,86]}={})=>rim((f,w,h,r)=>{const g=grain(w,h,r),V=new Set(),E=new Map();
 for(let k=0;k<Math.round(w*h/46*veins);k++){let x=r()*w|0,y=r()*h|0;for(let s=0;s<8;s++){V.add(x+','+y);if(r()<.45)x+=r()<.5?-1:1;else y++}}
 if(f!='up'&&f!='down'&&w>4&&h>4)for(let k=0;k<eggs;k++){const x=1+(r()*(w-3)|0),y=(h*.55+r()*(h*.45-2))|0;for(const[a,b]of[[-1,0],[1,0],[0,-1],[0,1]])E.set((x+a)+','+(y+b),[118,140,116,.12]);E.set(x+','+y,[...GLOW,.9])}
 return(x,y)=>{const e=E.get(x+','+y);if(e)return e;let k=.82+g[y*w+x]*.26;if(y==h-1&&h>1)k*=.76;if(f=='down')k*=.62;return[...sh(V.has(x+','+y)?vein:base,k),0]}},.24,.26);
export const chitin=rim(stone([62,58,62],[94,88,90],{streak:.2}),.46,.36);
export const joint=rim(stone([40,36,42],[62,56,62]),.4,.34);
export const knuckle=rim(stone([128,116,108],[94,84,80]),.2,.1);
export const flesh=rim(stone([44,38,44],[68,58,64]),.2,.1);
// wet and dark, with a few cold highlights. Nothing glows
export const wet=(f,w,h,r)=>{const g=grain(w,h,r);return(x,y)=>{const v=g[y*w+x];return[...(v>.93?[150,150,166]:mix([34,14,22],[12,8,14],v)),0]}};
export const void_=(f,w,h,r)=>(x,y)=>[9,6,10,0];
export const silk=(tone=[170,170,166])=>(f,w,h,r)=>{const g=grain(w,h,r),o=r()*7|0;return(x,y)=>{let k=.86+g[y*w+x]*.2;if((x+(y>>1)+o)%4==0)k*=1.14;if(g[y*w+x]<.12)k*=.66;if(f=='down')k*=.66;return[...sh(tone,k),y==0&&f!='down'?.14:0]}};
/** Silk wound round and round: slanting threads, with a gap here and there that shows what is inside. */
export const wrap=(tone=[214,214,206])=>(f,w,h,r)=>{const o=r()*9|0;return(x,y)=>{const band=(y*3+x+o)%9,k=[1.12,1.04,.98,1,.9,.74,1.08,.96,.84][band]*(f=='down'?.7:1);
 return band==5&&(x+o)%5<2?HOLE:[...sh(tone,k*(.97+r()*.06)),y==0&&f!='down'?.14:0]}};
export const strand=silk([188,190,184]),shroud=silk([150,148,146]),oldSilk=silk([120,116,114]);
export const bone=stone([120,108,88],[170,158,132]);
export const skull=(f,w,h,r)=>{const b=bone(f,w,h,r);return f!='north'?b:(x,y)=>(y==1&&(x==0||x==w-1))?[20,16,16,0]:b(x,y)};
export const fang=stone([92,66,54],[140,112,88]);
export const blade=(f,w,h,r)=>{const g=grain(w,h,r);return(x,y)=>{const side=f=='north'||f=='south';let c=[104,100,98];if(side&&y==h-1)c=[180,178,168];else if(side&&y==0)c=[62,56,58];if(g[y*w+x]>.9)c=[96,70,58];return[...sh(c,.88+g[y*w+x]*.2),0]}};
/** Hanging silk as strands in a thin plate, so that it can wave. ph: where the wave starts; end: the strands run out. */
export const lock=(ph,{end=false,tone=[190,192,186],n=3}={})=>(f,w,h,r)=>{if(f!='north'&&f!='south')return()=>HOLE;
 const S=[...Array(n)].map((_,i)=>({x:(i+.5)*w/n,p:ph+i*2.1,l:end?h*(.35+r()*.65):h,k:.8+r()*.35}));
 return(x,y)=>{const u=f=='south'?w-1-x:x;for(const s of S)if(y<s.l&&u-Math.max(0,Math.min(w-1,Math.round(s.x-.5+Math.sin((ph*9+y)*.33+s.p)*1.3)))>>>0<(s.k>.98?2:1))return[...sh(tone,s.k*(1-y/h*.2)),.07];return HOLE}};
/** A calm face of its own, painted over several plates. ox,oy: where this plate sits in the W x H face.
 * o: tone, eyes 'shut'|'open'|'low', ey (eye height 0..1), mouth (width 0..1), my, part (lips apart), lines (age), crack, smile. */
export function visage(W,H,ox,oy,o={}){const{tone=[194,186,170],eyes='shut',ey=.42,mouth=.36,my=.77,part=false,lines=false,crack=0,smile=false}=o;
 const EY=Math.round(H*ey),MY=Math.round(H*my),ew=Math.max(3,Math.round(W*.27)),gap=Math.max(1,Math.round(W*.11)),cx=(W-1)/2,mw=Math.max(2,Math.round(W*mouth)+((W-Math.round(W*mouth))&1));
 return(f,w,h,r)=>{const g=grain(w,h,r);return(x,y)=>{let k=.95+g[y*w+x]*.08;const X=x+ox,Y=y+oy;
  if(f!='north')return[...sh(tone,k*.55),0];
  const side=Math.abs(X-cx)/(W/2);k*=1.04-side*side*.34;if(Y>MY+1)k*=.93;if(Y<2)k*=.9;
  let c=null,gl=.3*(1-side*.5);
  if(((X-cx)/(W/2))**4+((Y-(H-1)/2)/(H/2))**4>.86){k*=.68;gl*=.5}
  const i=X<cx?X-Math.floor(cx-gap/2-ew+.5):Math.ceil(cx+gap/2+ew-.5)-X; // from the outer corner inward
  const j=Y-EY;
  if(i>=0&&i<ew){if(j==-2)k*=.82;if(j==-1)k*=.7;
   if(eyes=='open'){if(j==0||j==1){const pup=i>=1&&i<ew-1&&(ew<4||i==ew-2||i==ew-3);c=pup?[14,10,16]:[226,232,214];gl=pup?0:.75}if(j==2)k*=.8}
   else{if(j==0){k*=i==0?1:.86}if(j==1&&i>0){c=[58,44,50];gl=0}if(j==1&&i==0)k*=.8;if(j==2&&i<=0){c=[70,56,60];gl=0}if(j==2&&i>0)k*=1.06}}
  const nose=Math.abs(X-cx);if(Y>=EY&&Y<MY-2){if(nose<=1.5&&X>cx+.4)k*=.84;else if(nose<=.6)k*=1.08}if(Y==MY-3&&nose<=1.6)k*=.66;
  const m=X-Math.round(cx-(mw-1)/2);if(m>=0&&m<mw){const corner=m==0||m==mw-1;if(Y==MY-(smile&&corner?1:0)){c=corner?[132,104,100]:[96,62,66];gl=0}
   else if(part&&Y==MY+1&&!corner){c=[24,10,16];gl=0}else if(Y==MY+(part?2:1)&&!corner){c=[164,126,120];gl=.06}}
  if(lines&&((Y==EY+4&&i>=0&&i<ew-1)||(Y==2&&Math.abs(X-cx)<W*.3)||(Y==MY-1&&Math.abs(Math.abs(X-cx)-mw/2-1)<.6)))k*=.74;
  if(crack&&Y<EY+crack&&X==Math.round(W*.68)+((Y>>1)&1)){c=[60,48,52];gl=0}
  return c?[...sh(c,c[0]<100?1:k),gl]:[...sh(tone,k),gl]}}}
export const porcelain=(f,w,h,r)=>{const g=grain(w,h,r);return(x,y)=>{let k=.93+g[y*w+x]*.1;if(y==h-1)k*=.84;if(f!='north')k*=.74;return[...sh([190,183,168],k),f=='north'?.24:.04]}};
/** A pixel of this color is cut out: the game draws these textures with cutout, so the body shows through. */
export const HOLE=[1,2,3,0];
/** Torn gauze. Both broad faces of a thin cube get the same holes, so that one can see through. thin: how much is gone. */
export const gauze=(tone=[196,196,190],thin=.5)=>(f,w,h,r,c)=>{const b=silk(tone)(f,w,h,r,c);const seed=Math.round(c.from[0]*7+c.from[1]*13+c.from[2]*29+w*3);
 const hash=(x,y)=>{const n=Math.sin(x*127.1+y*311.7+seed*74.7)*43758.5453;return n-Math.floor(n)};
 const torn=(u,y)=>w>=3&&h>=3&&u>=0&&u<w&&y>=0&&y<h&&(hash(u>>2,y>>2)<thin*.3||hash(u+40,(y+(hash(u,3)*7|0))>>3)<thin*.36);
 const near=(u,y)=>torn(u-1,y)+torn(u+1,y)+torn(u,y-1)+torn(u,y+1);
 return(x,y)=>{const u=f=='south'||f=='west'?w-1-x:x;return(torn(u,y)?near(u,y)>0:near(u,y)>2)?HOLE:b(x,y)}};
/** A broad thin panel from a to to, its width kept level (yaw, then pitch: the renderer turns Z*Y*X). */
export function panel(m,b,a,to,w,mat,name=b){const v=to.map((t,i)=>t-a[i]),n=Math.hypot(...v),len=Math.max(1,Math.round(n)),u=v.map(t=>t/n);
 m.cube(b,[a[0]-w/2,a[1]-.5,a[2]],[w,1,len],mat,{name,rot:[Math.asin(-u[1])*D,Math.atan2(u[0],u[2])*D,0],pivot:a});
 return a.map((t,i)=>+(t+u[i]*len).toFixed(2))}

/** One calm face painted across several plates. W,H: the whole face. ox,oy: where this plate sits in it.
 * Small sunken eyes, a long nose, a closed mouth a little too wide. eyes: 0 dead, 1 lit far inside. */
export function mask(W,H,ox=0,oy=0,{eyes=1,crack=0,extra=0,base=porcelain}={}){
 const ey=Math.round(H*.4),ew=W>=14?3:2,eh=1,l=Math.max(1,Math.round(W*.16)),rx=W-l-ew,mx=W>>1,my=Math.round(H*.76),mw=Math.max(2,Math.round(W*.4)/2|0);
 return(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;return(x,y)=>{const X=x+ox,Y=y+oy,v=b(x,y),dim=k=>[...sh(v.slice(0,3),k),v[3]];
  for(const[e,right]of[[l,0],[rx,1]]){const i=X-e,j=Y-ey;if(i>=0&&i<ew&&j>=0&&j<eh)return eyes&&i==ew>>1&&j==eh-1?[...mix([60,70,58],GLOW,eyes),eyes*.9]:[14,10,14,0];
   if(i>=-1&&i<=ew&&j==-1)return dim(.72);if(i>=0&&i<ew&&j==eh)return dim(.86)}
  if(W>5&&(X==mx||(W%2==0&&X==mx-1))&&Y>=ey&&Y<my-1)return X==mx?dim(.8):dim(1.1);
  if(Y==my&&X>=mx-mw-(W%2?0:0)&&X<mx+mw+(W%2))return X==mx-mw||X==mx+mw-1+(W%2)?dim(.7):[74,52,56,0];
  if(extra&&Y==ey-2&&(X==l+ew-1||X==rx))return[24,18,22,0];
  if(crack&&Y<ey-1&&X==Math.round(W*.62)+((Y>>1)&1))return[66,54,56,0];
  if(crack&&Y>ey+eh&&X==Math.round(W*.2)+((Y-ey)>>1))return[80,68,66,0];
  return v}}}
/** A face built from three plates, so that it has a brow and a chin instead of being a box. cx: middle, y: chin, z: front. */
export function face(m,bone_,cx,y,z,W,H,o={}){const top=Math.round(H*.24),low=Math.round(H*.26),mid=H-top-low,d=o.depth??2;
 const P=(x,py,w,h,oy,dz,n)=>m.cube(bone_,[cx-W/2+x,py,z+dz],[w,h,d],mask(W,H,x,oy,o),{name:n,rot:o.rot,pivot:o.rot?[cx,y+H/2,z+1]:undefined});
 P(1,y+low+mid,W-2,top,0,.3,'mask_brow');P(0,y+low,W,mid,top,0,'mask_face');P(W>=8?2:1,y,W-(W>=8?4:2),low,top+mid,.3,'mask_chin');}

// ---- limbs: a bar aimed from one joint to the next
const D=180/Math.PI;
export function seg(m,b,a,to,h,d,mat,o={}){const v=to.map((t,i)=>t-a[i]),n=Math.hypot(...v),len=Math.max(1,Math.round(n)),u=v.map(t=>t/n),s=u[0]<-1e-6?-1:1;
 const yaw=Math.asin(-s*u[2])*D,roll=Math.atan2(s*u[1],s*u[0])*D,ex=o.extra??1;
 m.cube(b,[s>0?a[0]-ex:a[0]-len,a[1]-h/2,a[2]-d/2],[len+ex,h,d],mat,{name:o.name||b,rot:[0,yaw,roll],pivot:a});
 return a.map((t,i)=>+(t+u[i]*len).toFixed(2))}
export const knob=(m,b,p,s,mat,name='knee')=>m.cube(b,p.map(v=>v-s/2),[s,s,s],mat,{name,inflate:-.15});

/** Packs into the smallest texture that holds it. */
export function fit(m){for(const[w,h]of[[128,128],[256,128],[256,256],[512,256],[512,512],[1024,512]]){m.tw=w;m.th=h;m.tex=new Uint8ClampedArray(w*h*4);m.glow=new Uint8ClampedArray(w*h*4);try{m.pack();for(let i=0;i<m.tex.length;i+=4)if(m.tex[i]==1&&m.tex[i+1]==2&&m.tex[i+2]==3){m.tex.set([0,0,0,0],i);m.glow.set([0,0,0,0],i)}return m}catch(e){if(e.message!='texture full'&&w==1024)throw e}}throw Error(m.id+': texture full')}
/** In the game a glow pixel has no strength: GeckoLib cuts it out of the skin and draws it, lit, as see-through as it is
 * here, and each face with one is drawn twice. So a pixel glows fully (eyes, the gleam on a dome, eggs) or, if it was
 * only a trace, not at all. */
export function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<128)g.fill(0,i,i+4);else g[i+3]=255}
/** Moves everything so that the lowest point stands on the ground. */
export function ground(m){const dy=-m.bounds()[1][0];for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}return m}
/** Writes the .bbmodel to art/looks/spider/ (see TIERS.md) and the game files to out/. */
export function write(m){for(const[k,A]of Object.entries(m.anims||{}))for(const[b,ch]of Object.entries(A.keys)){
  if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 fs.mkdirSync('out',{recursive:true});fs.mkdirSync('../looks/spider',{recursive:true});
 fs.writeFileSync(`../looks/spider/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 fs.writeFileSync(`out/${m.id}.geo.json`,JSON.stringify(m.geo()));if(m.anims)fs.writeFileSync(`out/${m.id}.animation.json`,JSON.stringify(m.gecko()));
 fs.writeFileSync(`out/${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`out/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'tex',m.tw,m.th)}

// ---- sheets. Like Model.render, but several models side by side and without perspective, so sizes are true.
const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, t} entries (model, screen offset in units, animation time) standing on one ground line. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70]}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t,show=[]}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv,}of m.quads()){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.24:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(D)<=1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 Y:5,5,2,2,2 x:0,5,2,5,0 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 8:7,5,7,5,7 9:7,5,7,1,6 J:1,1,1,5,2 .:0,0,0,0,2 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
/** Stacks panels of one width into one picture. */
export function stack(file,W,panels){const H=panels.reduce((n,p)=>n+p.length/4/W,0),o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of panels){o.set(p,at);at+=p.length}fs.writeFileSync(file,png(W,H,o))}
/** A plain player-sized figure, 32 units like the vanilla player model at its 0.9375 scale. */
export function player(){const m=new Model('player',64,64,1),skin=stone([186,148,120],[170,132,108]),shirt=stone([74,128,140],[60,110,124]),legs=stone([64,70,120],[52,56,100]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-8,11,-2],[4,11,4],shirt);c([4,11,-2],[4,11,4],shirt);c([-4,22,-4],[8,8,8],skin);return m.pack()}
/** The vanilla spider's shape in flat colors of our own: a size guide only, no Mojang pixels. */
export function vanilla(){const m=new Model('vanilla',128,64,2),g=stone([92,150,80],[62,112,58]),dk=stone([66,104,62],[48,82,48]);m.bone('root',null,[0,0,0]);
 m.cube('root',[-3,6,-3],[6,6,6],g).cube('root',[-5,5,3],[10,8,12],g).cube('root',[-4,5,-11],[8,8,8],g);
 for(const s of[1,-1])[[-1.5,-10],[0,-3],[1,4],[2.5,11]].forEach(([z,fz])=>{const k=seg(m,'root',[s*3,9,z],[s*11,13,fz*.6+z*.4],2,2,dk);seg(m,'root',k,[s*17,.5,fz],2,2,dk)});
 for(const x of[-3,1])m.cube('root',[x,9,-11.3],[2,2,1],void_);return m.pack()}

// ---- what a player sees: a camera with perspective at `eye`, looking straight up. Image top is the mob's front (-Z).
export function look(o,W,H,m,{eye=[0,26,0],target=[0,100,0],up=[0,0,-1],fov=70,dark=0,bg=[92,98,108],floor,anim,t=0}={}){
 const norm=v=>v.map(t=>t/Math.hypot(...v)),cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
 const Fw=norm(target.map((v,i)=>v-eye[i])),Rt=norm(cross(Fw,up)),Up=cross(Rt,Fw);
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h),im=new Float32Array(w*h*3),F=h/2/Math.tan(fov*Math.PI/360),L=[.35,-.6,.72],ln=Math.hypot(...L);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){const d=[0,1,2].map(i=>Fw[i]+Rt[i]*(x-w/2)/F-Up[i]*(y-h/2)/F);im.set(floor&&d[1]<0?floor:bg,(y*w+x)*3)}m.pose=anim?m.sample(anim,t):null;
 for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const d=v.map((t,i)=>t-eye[i]),z=dot(d,Fw);return[w/2+dot(d,Rt)*F/z,h/2-dot(d,Up)*F/z,1/z,z]});if(s.some(v=>v[3]<4))continue;
  const li=(.55+.45*Math.max(0,(n[0]*L[0]+n[1]*L[1]+n[2]*L[2])/ln))*(dark?.24:1.1);
  for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]),D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(D)<=1e-6)continue;
   for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
    const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
    const inv=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(inv<=z[k])continue;const g=i=>(e0*a[2]*ua[i]+e1*b[2]*ub[i]+e2*c[2]*uc[i])/inv;
    const tx=uv[0]+Math.max(0,Math.min(uv[2]-1,Math.floor(g(0)*uv[2]))),ty=uv[1]+Math.max(0,Math.min(uv[3]-1,Math.floor(g(1)*uv[3]))),u=(ty*m.tw+tx)*4;if(!m.tex[u+3])continue;z[k]=inv;const G=m.glow[u+3]/255;
    for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null;
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}

// ---- living things. Everything below is drawn structure: folds, rings, bristles, veins, threads.
const hash=(x,y,s)=>{const n=Math.sin(x*127.1+y*311.7+s*74.7)*43758.5453;return n-Math.floor(n)};
const seedOf=c=>Math.round(c.from[0]*7+c.from[1]*13+c.from[2]*29);
/** A limb painted by its build: dark chitin on top, pale soft skin inside the bend, creases where it joins, a vein or a scar here and there. */
export const limb=(base,{glow=.2}={})=>(f,w,h,r,c)=>{const s=seedOf(c),shell=mix(sh(base,.6),[52,40,52],.3),skin=mix(sh(base,1.12),[196,140,138],.22);
 const mark=hash(w,h,s),vy=1+(hash(s,1,3)*Math.max(1,h-2)|0),sx=2+(hash(s,2,3)*Math.max(1,w-6)|0);
 return(x,y)=>{let col,k=1;const end=w>5?Math.min(x,w-1-x):9;
  if(f=='up'){col=shell;k=y==(h>>1)&&hash(x>>2,0,s)<.7?1.22:1}
  else if(f=='down'){col=skin;k=.72}
  else if(f=='north'||f=='south'){const v=h>1?y/(h-1):0,line=.55+(hash(x>>2,4,s)-.5)*.3;
   col=v<line?shell:skin;if(y==0)k=1.3;else if(y==h-1&&h>2)k=.82;
   if(mark<.3&&y==Math.min(h-1,vy+((x>>2)&1))&&x>=sx&&x<sx+5){col=mix([104,62,92],skin,.3);k=1}
   else if(mark>.82&&x>=sx&&x<sx+4&&y==Math.min(h-1,(x-sx)>>1)){col=[206,166,160];k=1}}
  else{col=shell;k=.9}
  if(end<=1&&(f=='north'||f=='south'||f=='up')){col=end?sh(skin,.66):skin;k=y==0?1.1:1}
  if(hash(x>>2,y>>1,s+9)<.18)k*=.9;
  return[...sh(col,k),y==0&&f!='down'?glow:0]}};
/** Skin drawn tight over something too big for it: a shine on top, dark underneath, veins that fork as they run down. */
export const stretched=(base,{vein=[110,62,100],veins=1,glow=.16}={})=>(f,w,h,r,c)=>{const s=seedOf(c),V=new Map();
 const walk=(x,y,d,n,k)=>{for(let i=0;i<n&&y<h;i++){V.set(x+','+y,k);if(r()<.34){x+=d;V.set(x+','+y,k)}y++;if(k<2&&r()<.22)walk(x,y,-d,n>>1,k+1)}};
 if(f!='down'&&f!='up'&&w>5&&h>3)for(let i=0;i<Math.max(1,Math.round(w/9*veins));i++)walk(2+(r()*(w-4)|0),0,r()<.5?-1:1,Math.round(h*(.7+r()*.5)),0);
 return(x,y)=>{const v=h>1?y/(h-1):0;let k=1.02-.16*v,col=base;
  if(f=='up')k=.76;if(f=='down')k=.62;
  if((x==0||x==w-1)&&f!='up')k*=.9;
  const at=V.get(x+','+y);if(at!==undefined){col=mix(vein,base,.2+at*.25);k=Math.min(k,1)}else if(hash(x>>2,y>>2,s)<.2)k*=.94;
  return[...sh(col,k),f=='north'||f=='south'||f=='east'||f=='west'?glow*.25:0]}};
/** Skin that hangs and breathes: folds that wander, each with a lit edge over it, and veins that branch. */
export const skinfold=(base,{vein=[104,66,92],folds=1,veins=1,glow=.16}={})=>(f,w,h,r,c)=>{const s=seedOf(c),V=new Set(),o=r()*7,p=4.2+r()*2;
 for(let k=0;k<Math.round(w*h/120*veins);k++){let x=r()*w|0,y=r()*h*.4|0,d=r()<.5?-1:1;for(let i=0;i<h+3;i++){V.add(x+','+y);if(r()<.55)y++;else x+=d;if(r()<.12){let a=x,b=y;for(let j=0;j<4;j++){a-=d;b+=r()<.6;V.add(a+','+b)}}}}
 return(x,y)=>{const t=(y+Math.sin(x*.55+o)*1.6+Math.sin(x*.21+s)*1.2+o)/p*folds,m=t-Math.floor(t),brk=hash(x>>2,Math.floor(t),s)<.3;
  let k=1.02,col=base;if(!brk){if(m<.18)k=.8;else if(m<.4)k=1.1;else if(m>.82)k=.94}
  if(V.has(x+','+y)){col=vein;k=Math.min(k,1)}else{const q=hash(x,y,s);if(q<.06)k*=.88;else if(q>.95)k*=1.08}
  if(y==0&&h>2&&f!='down')k*=1.08;if(y==h-1&&h>2)k*=.76;if(f=='down')k*=.66;
  return[...sh(col,k),y==0&&f!='down'?glow:0]}};
/** Silk: strands side by side along the thread, gaps of shadow between them, lit knots where it sticks. */
export const thread=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const m=(x+Math.floor(y*1.7)+s)%4;let k=m==0?1.08:m==2?.8:.96;if(hash(x,y,s)>.92)k=1.18;return[...sh([180,180,170],k),.1]}};

/** A tapering, bent limb from a to b in three uneven pieces. Returns the far end. */
export function living(m,b,a,to,w0,w1,mat,{bow=1.6,r,name='limb',hair}={}){const v=to.map((t,i)=>t-a[i]),n=Math.hypot(...v),u=v.map(t=>t/n);
 // outward bend: up, made square to the limb
 let p=[0,1,0].map((t,i)=>t-u[1]*u[i]);const l=Math.hypot(...p)||1;p=p.map(t=>t/l);
 const R=(x,y)=>x+r()*(y-x),t1=R(.28,.42),t2=R(.62,.76),pt=(t,off)=>a.map((q,i)=>q+v[i]*t+p[i]*off+(i!=1?R(-.6,.6):0));
 const mid=Math.round((w0+w1)/2);let q=seg(m,b,a,pt(t1,bow*R(.6,1.2)),w0,w0,mat,{name,extra:1});if(hair)hairs(m,b,q,a.map((t,i)=>t+v[i]*.92+p[i]*bow*.2),mid,r,hair===true?{}:hair);q=seg(m,b,q,pt(t2,bow*R(.3,.9)),mid,mid,mat,{name,extra:1});return seg(m,b,q,to,w1,w1,mat,{name,extra:1})}
/** A joint: a swelling of creased skin and chitin, two lumps at odds with each other. */
export function knuckled(m,b,p,s,mat,r,name='knuckle'){const R=(x,y)=>x+r()*(y-x);
 m.cube(b,p.map(v=>v-(s-1)/2),[s-1,s-1,s-1],mat,{name,inflate:-.1,rot:[R(20,50),R(20,50),R(20,50)]});
 const d=Math.max(1,s-2);m.cube(b,[p[0]-d/2+R(-.8,.8),p[1]-d/2+R(0,1),p[2]-d/2+R(-.8,.8)],[d,d,d],mat,{name,rot:[R(-40,40),R(0,90),R(-40,40)]});}
/** Short stiff bristles lying close along a limb from a to b (w thick), every one leaning toward the foot. */
export function hairs(m,b,a,to,w,r,{tone=[78,58,62],name='hair'}={}){const v=to.map((t,i)=>t-a[i]),n=Math.hypot(...v),u=v.map(t=>t/n),s=u[0]<-1e-6?-1:1,roll=Math.atan2(s*u[1],s*u[0]);
 const long=r()<.3,H=long?3:2,off=w/2+H/2-1.1,yl=[-Math.sin(roll),Math.cos(roll),0],p=t=>a.map((q,i)=>q+v[i]*t+yl[i]*off);
 const mat=(f,W,h)=>{if(f!='north'&&f!='south')return()=>HOLE;const distal=(f=='south'?s:-s)>0,at=new Map();
  for(let i=r()*3|0;i<W-1;i+=3+(r()*3|0)){const len=long&&r()<.25?h:Math.min(h,2);for(let t=0;t<len;t++)at.set((i+t)+','+(h-1-t),t==len-1?1.5:1)}
  return(x,y)=>{const k=at.get((distal?x:W-1-x)+','+y);return k?[...sh(tone,k),.05]:HOLE}};
 seg(m,b,p(0),p(1),H,1,mat,{name,extra:0});}
/** Silk that sticks and sags: a thread from a to b that droops, with an end or two hanging from it. */
export function sag(m,b,a,to,droop,r,{name='silk',hang=1,t=1}={}){const R=(x,y)=>x+r()*(y-x);let q=a;const N=4;let low;
 for(let i=1;i<=N;i++){const s=i/N,p=a.map((v,k)=>v+(to[k]-v)*s);p[1]-=droop*4*s*(1-s)*(i==1?1.15:1);q=seg(m,b,q,p,t,t,thread,{name,extra:i<N?1:0});if(i==2)low=q}
 for(let i=0;i<hang;i++){const len=Math.round(R(3,4+droop*2));m.cube(b,[low[0]-1.5+i,low[1]-len,low[2]-.5],[3,len,1],lock(R(0,6),{end:true,n:1,tone:[196,196,186]}),{name:'drip',rot:[0,R(-60,60),R(-8,8)],pivot:low});}}
/** A soft, uneven mass in place of a box: a core, shoulders, and a belly that droops. */
export function blob(m,b,[x,y,z],[w,h,d],mat,r,name){const R=(p,q)=>p+r()*(q-p),n=Math.round,B=(cx,cy,cz,sx,sy,sz,rot)=>m.cube(b,[cx-n(sx)/2,cy-n(sy)/2,cz-n(sz)/2],[n(sx),n(sy),n(sz)],mat,{name,rot});
 B(x,y-h*.04,z,w*.82,h*.7,d*.82);
 B(x,y+h*.04,z,w*.96,h*.44,d*.58,[R(-4,4),R(-6,6),R(-5,5)]);
 B(x+R(-.6,.6),y+h*.36,z-d*.08,w*.72,h*.42,d*.62,[R(2,9),R(-9,9),R(-7,7)]);
 B(x+w*.3,y-h*.04,z+d*.1,w*.5,h*.72,d*.72,[R(-6,6),R(8,18),R(-14,-6)]);
 B(x-w*.32,y-h*.12,z-d*.04,w*.46,h*.66,d*.68,[R(-6,6),R(-18,-8),R(8,16)]);
 B(x+R(-1,1),y-h*.28,z+d*.24,w*.7,h*.56,d*.56,[R(8,16),R(-6,6),R(-8,8)]);}
/** A face that was taken: its rim sewn down with dark thread, a gap of shadow where it does not fit. */
export const stitched=(W,H,ox,oy,paint,seed=1)=>(f,w,h,r,c)=>{const b=paint(f,w,h,r,c);if(f!='north')return b;return(x,y)=>{const X=x+ox,Y=y+oy,v=b(x,y);
 const side=X<W/2?0:1,e=Math.min(X,W-1-X,Y,H-1-Y),along=Math.min(X,W-1-X)<Math.min(Y,H-1-Y)?Y:X+1;
 if(e<=1&&(along+seed)%5==0)return[...sh(v.slice(0,3),.42),0];       // the stitch crossing the rim
 if(e==1&&(along+seed)%5==1)return[...sh(v.slice(0,3),.82),v[3]];  // puckered beside it
 if(e==0&&side==(seed&1))return[...sh(v.slice(0,3),.55),0];                        // lifted: the dark under it
 if(e==0)return[...mix(v.slice(0,3),[214,188,170],.4),v[3]];
 return v}};
/** The edges curling away from whatever wears it. */
const thred=(f,w,h,r)=>(x,y)=>[...sh([46,32,34],(x+y)%2?1:1.7),.06];
export const ragged=mat=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c),s=seedOf(c);return(x,y)=>(x==0||x==w-1)&&(y==0||y==h-1)&&hash(x,y,s)<.6?HOLE:b(x,y)};
export function curl(m,b,[x0,y0,z],W,H,skin,r,o={}){const R=(p,q)=>p+r()*(q-p),h=Math.max(3,Math.round(H*.3)),mat=ragged(skin);
 for(const[x,y,w,l,ry,rx,px]of[[x0-1,y0+H*R(.5,.65),2,h,R(34,52),0,x0+1],[x0+W-1,y0+H*R(.1,.25),2,h,-R(34,52),0,x0+W-1]])
  m.cube(b,[x,y,z-.4],[w,l,1],mat,{name:'curl',rot:[0,ry,R(-9,9)],pivot:[px,y,z],...o});
 m.cube(b,[x0+W*.55,y0+H-1,z-.3],[Math.max(3,Math.round(W*.3)),2,1],mat,{name:'curl',rot:[-R(30,46),0,R(-10,10)],pivot:[x0+W*.55,y0+H,z]});
 // thread through the rim, in no tidy order. Turned with the face when it is turned
 if(!o.rot)for(const[x,y,a]of[[0,.34,12],[0,.68,-24],[1,.46,-14],[1,.76,28]]){const p=[x0+W*x,y0+H*y,z-.6];m.cube(b,[p[0]-1,p[1]-.5,p[2]-.2],[2,1,1],thred,{name:'stitch',rot:[0,0,a+R(-10,10)],pivot:p});}}

/** A sac that sags: rounded off in steps, its weight hanging low and to the back. */
export function sac(m,b,[x,y,z],[w,h,d],mat,name){const n=Math.round,B=(sx,sy,sz,dy=0,dz=0,rx=0)=>{const a=n(w*sx),c=n(h*sy),e=n(d*sz);m.cube(b,[x-a/2,y+n(h*dy)-c/2,z+n(d*dz)-e/2],[a,c,e],mat,{name,rot:[rx,0,0]})};
 B(.82,.78,.82);B(1,.5,.56,-.06,.02);B(.58,1,.54,.02,-.04);B(.6,.54,1,-.06);
 B(.92,.66,.68,-.04);B(.72,.9,.7,0,.02);B(.72,.68,.92,-.02);
 B(.66,.46,.62,-.34,.2,12);B(.42,.3,.4,-.46,.26,20);}
