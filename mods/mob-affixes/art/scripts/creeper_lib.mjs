// Shared by the creeper drafts: materials, export, and a true-size contact sheet. Helpers live here, not in kit.mjs.
import fs from'node:fs';import{png}from'./lib.mjs';import{Model,HOT,EMB,DEEP,sh,mix,char,stone}from'./kit.mjs';

/** A lighter, colder rim. glow: a trace of it in the glowmask, so the upper edges stay readable against a night sky. */
export const rim=(mat,k=.24,glow=.16)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
 if(v[3]||w<2||h<2||f=='down'||!(x==0||y==0||x==w-1))return v;
 return[...mix(v.slice(0,3),[138,152,182],y==0?k:k*.6),y==0?glow:glow*.4]}};
/** Turns a material's fire down. glow 1 keeps it, 0 puts it out. */
export const bank=(mat,glow,tone=glow)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);return v[3]?[...mix([44,24,20],v.slice(0,3),.35+.65*tone),v[3]*glow]:v}};
export const rawSlag=stone([66,60,60],[32,28,30]),rawIron=stone([66,62,64],[40,36,38],{streak:.3});
export const slag=rim(stone([70,64,62],[34,30,31],{glow:DEEP,spots:.012}));
export const iron=rim(stone([66,62,64],[40,36,38],{streak:.3}));
export const coldSlag=rim(stone([66,60,60],[32,28,30]));
export const soot=stone([30,26,27],[17,14,15]);
export const ash=stone([128,120,112],[84,78,74]);
export const fire=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const k=y/Math.max(1,h-1),n=g[y*w+x];let c=mix(DEEP,EMB,k*n*1.5);if(k>.7&&n>.6)c=HOT;if(k<.35&&n<.5)c=sh(DEEP,.55);return[...c,.9]}};
/** Burnt bone: pale enough to read against slag and fire. */
export const relic=rim(stone([128,116,100],[72,62,54]),.2,.1);
/** Old bone gone to charcoal: the bosses' ribs, dark enough not to clutter them. */
export const charred=stone([86,76,68],[46,40,38]);
/** A face with two small pits, a single spark far inside each. No mouth: the jaws are the mouth. */
export const face=(base,{spark=1,glow=1,pit=2}={})=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;
 const ey=Math.floor(h*.3),lx=Math.max(1,Math.floor(w*.14)),rx=w-lx-pit;
 return(x,y)=>{for(const[ex,right]of[[lx,0],[rx,1]]){const i=x-ex,j=y-ey-right*(pit>1&&w>8?0:right);
   if(i>=0&&i<pit&&j>=0&&j<pit){const at=right?0:pit-1;if(spark&&i==at&&j==pit-1)return[...mix(DEEP,HOT,glow*.75),glow];return[7,5,6,0]}}
  return b(x,y)}};

/** Moves everything so that the lowest point stands on the ground. */
export function ground(m){const dy=-m.bounds()[1][0];for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}return m}
/** Bones that the settings hide unless something is true. */
export const special=b=>/^(warn_|charge_|core_cracked)/.test(b);
function check(m){for(const[k,A]of Object.entries(m.anims||{}))for(const[b,ch]of Object.entries(A.keys)){
  // the game turns 'look', and the jaws hang still whatever the body does
  if(!m.bones.some(x=>x.name==b)||b=='look'||b.startsWith('jaw'))throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'rows',m.used)}
const put=(f,data)=>{fs.mkdirSync(f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync(f,data)};
/** In the game a glow pixel has no strength: GeckoLib cuts it out of the texture and draws it as see-through as it is in
 * the mask, so anything in between is a hole in the model. Banked fire glows fully. The faint traces on edges and bone,
 * which can't be seen at night, don't glow. */
function solidGlow(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<.3*255)g.fill(0,i,i+4);else g[i+3]=255}
/** The files TIERS.md names, under out/ as install.sh expects them. */
export function writeLook(m,settings){check(m);solidGlow(m);
 const names=new Set(m.bones.map(b=>b.name));
 for(const b of[...Object.values(settings.warnings).flat(2),...Object.values(settings.parts).flatMap(p=>[...p.show??[],...p.hide??[]])])if(!names.has(b))throw Error(`${m.id}: no bone ${b}`);
 for(const k of Object.keys(settings.strikes))if(!m.anims[k])throw Error(`${m.id}: no animation ${k}`);
 const a='out/assets',bb=JSON.stringify(m.bbmodel());
 put(`${a}/looks/creeper/${m.id}.json`,JSON.stringify(settings,null,2)+'\n');put(`${a}/geo/look/creeper/${m.id}.geo.json`,JSON.stringify(m.geo()));
 put(`${a}/animations/look/creeper/${m.id}.animation.json`,JSON.stringify(m.gecko()));
 put(`${a}/textures/entity/look/creeper/${m.id}.png`,png(m.tw,m.th,m.tex));put(`${a}/textures/entity/look/creeper/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
 put(`out/looks/creeper/${m.id}.bbmodel`,bb)}
/** The rough bosses of #30: only the .bbmodel. */
export function write(m){check(m);put(`../looks/creeper/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()))}

// ---- sheets. Like Model.render, but several models side by side and without perspective, so sizes are true.
const app=(a,p)=>{const[x,y,z]=p,R=Math.PI/180,c=Math.cos(a[1]*R),s=Math.sin(a[1]*R),X=c*x+s*z,Z=-s*x+c*z,C=Math.cos(a[0]*R),S=Math.sin(a[0]*R);return[X,C*y-S*Z,S*y+C*Z]};
/** Draws {m, x, t} entries (model, screen offset in units, animation time) standing on one ground line. */
export function scene(o,W,H,items,{yaw=180,pitch=6,scale=4,base=H-20,dark=0,bg=[92,98,108],floor=[70,72,70]}={}){
 const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3),gy=base*q;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++)im.set(y<gy?bg:floor,(y*w+x)*3);
 const L=[.35,.8,.5],ln=Math.hypot(...L);
 for(const{m,x:ox,anim,t,show=[]}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv,b:bn}of m.quads()){if(special(bn)&&!show.includes(bn))continue;if(show.includes('core_cracked')&&bn=='core_shell')continue;const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);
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
/** The vanilla creeper's shape in flat green of our own: a size guide only, no Mojang pixels. */
export function vanilla(){const m=new Model('vanilla',64,64,2),g=stone([92,150,80],[62,112,58]);m.bone('root',null,[0,0,0]);const c=(f,s,mat=g)=>m.cube('root',f,s,mat);
 for(const x of[-4,0])for(const z of[-6,2])c([x,0,z],[4,6,4]);c([-4,6,-2],[8,12,4]);c([-4,18,-4],[8,8,8],face(g,{spark:0}));return m.pack()}
