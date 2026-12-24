// Shared by the evoker drafts: materials, building parts, export and a true-size contact sheet.
import fs from'node:fs';import{png}from'./lib.mjs';import{Model,sh,mix,stone}from'./kit.mjs';
export const RED=[190,24,22],HOTR=[255,96,76],DRY=[70,14,16];

/** A faint cold light along the upper edge only, so that shapes read at night without outlining every box. */
export const rim=(mat,k=.3,glow=.46)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
 if(v[3]||f=='down'||f=='up'||y||h<3||w<2)return v;return[...mix(v.slice(0,3),[134,146,180],k),glow]}};
/** A faint cold light on the upper edge of a few chosen parts: shoulders, hood and halo. */
export const cold=(mat,glow=.42)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
 return f=='up'&&(y==0||y==h-1)||f!='up'&&f!='down'&&y==0?[...mix(v.slice(0,3),[128,146,196],.6),glow]:v}};
/** A quiet surface: one color, a slight shade toward the bottom and next to no grain. */
export const calm=(c,g=0)=>(f,w,h,r)=>(x,y)=>{const k=(f=='down'?.66:1)*(1.04-.12*(h>1?y/(h-1):0))*(.98+r()*.04);return[...sh(c,k),f=='down'?0:g]};
/** Cloth with a few soft folds and a hem eaten away unevenly. */
export const cloth=(base,{rag=1,trim}={})=>(f,w,h,r)=>{const col=[...Array(w)].map((_,x)=>x%5==2?.88:x%5==4?1.08:1);
 let d=1;const torn=[...Array(w)].map((_,x)=>{if(x%2==0)d=Math.max(0,Math.min(3,d+Math.floor(r()*3)-1));return rag&&h>5?d:0});
 return(x,y)=>{let k=col[x]*(.97+r()*.06),c=base;if(f=='down')k*=.55;const s=f!='up'&&f!='down';
  if(trim&&s&&y==h-5)c=trim;if(s&&y>=h-torn[x])k*=.45;return[...sh(c,k),0]}};
export const vest=rim(cloth([48,38,48]),.34,.6);
export const vest2=rim(cloth([64,52,58]),.32,.52);
export const alb=rim(cloth([92,84,80]),.32,.52);
export const shade=cloth([24,19,24],{rag:0});
export const collar=rim(cloth([56,40,46],{rag:0,trim:[108,86,60]}));
export const skin=rim(calm([150,142,134]),.3,.5);
export const sunk=calm([84,76,76]);
export const iron=rim(calm([72,62,60]),.34,.6);
export const ironD=rim(calm([56,50,52]),.34,.6);
export const leather=rim(calm([66,32,28]),.3,.5);
/** A trace of light of its own, so that a pale face is the last thing to vanish at night. */
export const pale=(mat,glow=.16)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);return v[3]||f!='north'||v[0]<90?v:[...v.slice(0,3),glow]}};
export const paper=calm([172,156,124]);
export const wax=rim(calm([184,170,138]),.16,.14);
export const tooth=calm([186,174,148]);
export const flesh=rim(calm([128,88,84]),.3,.5);
export const flame=(f,w,h,r)=>(x,y)=>[...mix(HOTR,RED,h>1?1-y/(h-1):r()*.5),1];
/** What a warning is made of: blood that burns. */
export const ember=(f,w,h,r)=>{const tall=h>=w,n=tall?w:h;return(x,y)=>{const a=tall?x:y,edge=n>1&&(a==0||n>2&&a==n-1);
 return[...(edge?mix([92,6,10],[120,10,14],r()):mix(RED,HOTR,r()*.35)),1]}};
/** The bright heart of a warning, which travels as the warning builds. */
export const core=(f,w,h,r)=>(x,y)=>[...mix([255,98,70],[255,160,122],r()),1];
/** A lit thread: thin as any, two tones along it. */
export const litThread=(f,w,h,r)=>(x,y)=>[...(y%5<3?[176,18,20]:[122,10,14]),1];
/** Cuts a ring into n arcs on bones of their own, so that it can burst outward without growing thick. The warning's
 * cubes go along, on bones `warn_<i>`. Arc 0 starts at the right, in the ring's own plane. */
export function arcs(m,ring,warn,n,from){const C=find(m,ring).pivot;
 for(let i=0;i<n;i++){m.bone(ring+'_arc_'+i,ring,C);m.bone(warn+'_'+i,ring+'_arc_'+i,C)}
 for(const[src,dst]of[[ring,ring+'_arc_'],[warn,warn+'_']]){const b=find(m,src);b.cubes=b.cubes.filter(c=>{const x=c.from[0]+c.size[0]/2-C[0],y=c.from[1]+c.size[1]/2-C[1];
   if(Math.hypot(x,y)<from)return true;find(m,dst+Math.floor((Math.atan2(y,x)/(2*Math.PI)+1)%1*n)).cubes.push(c);return false})}
 if(!find(m,warn).cubes.length)m.bones.splice(m.bones.indexOf(find(m,warn)),1)}
/** The outline at night: a cold light on the upper edge of what stands at the top and the sides of a body, and along
 * one side of the bars of a ring. A glowing pixel is as bright by day, so the colour is kept close to what is round it:
 * it all but vanishes in sunlight and still stands off a night sky. Every third cube of what is seen from behind goes
 * without, or the back is all lines. */
export function moonlit(m,bones,names,{k=.6,a=.7,tone=[150,164,205],ring=tone,robe=tone}={}){const lit=(mat,bar,low)=>(f,w,h,r,c)=>{const p=mat(f,w,h,r,c);return(x,y)=>{const v=p(x,y);
   const on=bar?(f=='north'||f=='south'||f=='east'||f=='west')&&x==0:f=='up'?y==0||y==h-1||x==0||x==w-1:f!='down'&&y==0;
   return on?[...mix(v.slice(0,3),bar?ring:low?robe:tone,k),a]:v}};
 let behind=0;
 for(const b of m.bones){const bar=bones.test(b.name);for(const c of b.cubes){if(/^(train|back|back_slab|hump|collar_back|robe)$/.test(c.name)&&behind++%3==2)continue;
   if(bar||names.test(c.name))c.mat=lit(c.mat,bar,c.name=='robe')}}}
/** The red thread that holds the family up. */
export const red=(f,w,h,r)=>(x,y)=>[...[104+r()*16,12,16],.55];
/** Invented script on a strip: short broken strokes, one of them lit. */
export const script=(base=paper,{lit=0}={})=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north'&&f!='south')return b;const ink=[...Array(w*h)].map(()=>r());
 const lx=Math.floor(w/2);return(x,y)=>{if(lit&&f=='north'&&x==lx&&y>=Math.floor(h/2)-1&&y<=Math.floor(h/2))return[...HOTR,.9];
  const on=w>h?(y>0&&y<h-1||h<3&&y==h>>1)&&x%2==1&&ink[y*w+x]<.75:x>0&&x<w-1&&y%3!=2&&ink[y*w+x]<(y%3?.35:.8);return on?[58,38,34,0]:b(x,y)}};

// ---- drawn materials, after the painters of archsummoner: structure makes the detail, not noise.
export const GOLD=[132,104,62];
/** Cloth in folds that break and shift, a light upper edge, a stitched band above a torn hem, a darn here and there. */
export const habit=(base,{trim,rag=1}={})=>(f,w,h,r)=>{const pat=[1.25,1.03,.76,1.08,.87],off=Math.floor(r()*5),brk=2+Math.floor(r()*Math.max(1,h-3));
 const torn=[...Array(w)].map(()=>rag&&h>4&&r()<.6?1+Math.floor(r()*3):0),darn=h>9&&w>3&&r()<.6?[Math.floor(r()*(w-2)),3+Math.floor(r()*(h-9))]:null;
 return(x,y)=>{const s=f!='up'&&f!='down';let k=pat[(x+off+(y>brk?1:0))%5],c=base;if(y==0)k*=1.25;if(f=='down')k*=.55;
  if(trim&&s&&h>5){if(y==h-5||y==h-2){c=trim;k=(x+y)%3?1:.62}else if(y==h-4||y==h-3){if((x+off)%4==(y==h-4?1:2)){c=trim;k=1.22}else k*=.8}}
  if(darn&&s&&x>=darn[0]&&x<darn[0]+2&&y>=darn[1]&&y<darn[1]+3)k=(x+y)%2?1.5:.66;
  if(s&&y>=h-torn[x])k*=.38;return[...sh(c,k),0]}};
/** A band of worn embroidery: two borders and invented signs between. done: how far down it has been worked. */
export const orphrey=(base,thread=GOLD,{done=1,lit=0}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());
 return(x,y)=>{if(f!='north'&&f!='south')return[...sh(base,y%3?1.1:.75),0];
  if(y>h*done)return[...sh(base,(x+y)%3==0?1.35:x%2?.8:1),0];
  if(w>1&&(x==0||x==w-1))return[...sh(thread,y%4==3?.55:1.05),0];
  if(lit&&y%9==5&&x==w>>1)return[...HOTR,.95];
  return y%4!=3&&g[y*w+x]<.55?[...sh(thread,g[y*w+x]<.2?1.2:.9),0]:[...sh(base,.66),0]}};
/** Wax that has run and set in ridges. */
export const waxen=(base=[182,166,132])=>(f,w,h,r)=>{const col=[...Array(w)].map((_,x)=>[1.08,.9,1,.82][(x+(f=='north'?0:2))%4]),run=[...Array(w)].map(()=>Math.floor(r()*h));
 return(x,y)=>{let k=col[x];if(y==run[x])k*=1.18;else if(y==run[x]+1)k*=.66;if(y==0)k*=1.1;if(f=='down')k*=.6;return[...sh(base,k),f=='down'?0:.05]}};
/** Black iron with rust that has run from its edges, and pits. */
export const rusted=(base=[58,52,56])=>(f,w,h,r)=>{const run=[...Array(w)].map(()=>r()<.45?1+Math.floor(r()*h):0),g=[...Array(w*h)].map(()=>r());
 return(x,y)=>{let c=y<run[x]?[104,66,48]:base,k=(x+y)%4==0?1.3:g[y*w+x]<.12?.55:x%2?.9:1.08;if(y==0)k*=1.3;if(y==h-1&&h>1)k*=.7;if(f=='down')k*=.6;return[...sh(c,k),0]}};
/** Old skin: creases across, tendons down, darker toward the bottom. */
export const hide=(base=[134,128,124],glow=0)=>(f,w,h,r)=>{const cr=[...Array(h)].map(()=>r()<.22),col=[...Array(w)].map((_,x)=>[1.1,.9,1.02][x%3]),g=[...Array(w*h)].map(()=>r());
 return(x,y)=>{let k=col[x];if(cr[y]&&g[y*w+x]<.75)k*=.7;else if(cr[y-1]&&g[y*w+x]<.5)k*=1.16;if(y==0)k*=1.15;if(y==h-1&&h>2)k*=.78;if(f=='down')k*=.6;return[...sh(base,k),f=='north'?glow:0]}};
/** Cracked leather with stitches along its edges. */
export const hidebound=(base=[68,32,28])=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let k=g[y*w+x]<.14?.6:(x*2+y)%7==0?1.3:1;
 if(w>3&&h>3&&(x==1||x==w-2||y==1||y==h-2))k=(x+y)%2?1.55:.75;if(y==0)k*=1.15;if(f=='down')k*=.6;return[...sh(base,k),0]}};
/** A leaf of the grimoire: two inks, ruled unevenly. */
export const leaf=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{if(y%2==1&&x>0&&x<w-1&&g[y*w+x]<.68)return g[y*w+x]<.1?[...sh(RED,.9),.55]:[62,40,34,0];
 return[...sh([180,164,128],y==0||x==0?.8:(x+y)%5==0?.9:1.05),0]}};
/** A limb that narrows from a to b in two pieces, so that nothing looks like a rod. */
export function limb(m,bone,a,b,[s0,s1],mat,name,o){const mid=a.map((v,i)=>(v+b[i])/2);strut(m,bone,a,mid.map((v,i)=>v+(b[i]-a[i])*.06),[s0,s0],mat,name,o);strut(m,bone,mid,b,[s1,s1],mat,name,o)}

export const sides=[['left',-1],['right',1]];
/** A ring of short bars facing front, in the XY plane around C. skip: missing segment numbers. */
export function ring(m,bone,C,R,n,{t=1,d=1,mat=iron,skip=[],bent=-1,name='ring',edge=false}={}){const len=Math.round(2*Math.PI*R/n)+1;
 for(let i=0;i<n;i++){if(skip.includes(i))continue;const a=(i+.5)*360/n,q=a*Math.PI/180,r=R+(i==bent?1.6:0),x=C[0]+r*Math.cos(q),y=C[1]+r*Math.sin(q),z=C[2]+(i%2)*.14;
  m.cube(bone,[x-len/2,y-t/2,z-d/2],[len,t,d],edge&&Math.sin(q)>.1?cold(mat):mat,{name,rot:[0,0,a-90+(i==bent?20:0)]});}}
/** A bar pointing out from C at angle a, from radius r, l long. */
export function ray(m,bone,C,a,r,l,w,d,mat,name='ray'){const q=a*Math.PI/180,x=C[0]+(r+l/2)*Math.cos(q),y=C[1]+(r+l/2)*Math.sin(q);
 m.cube(bone,[x-w/2,y-l/2,C[2]-d/2],[w,l,d],mat,{name,rot:[0,0,a-90]})}
/** A bar of section s from point a to point b, turned to lie between them. */
export function strut(m,bone,a,b,s,mat,name='strut',o={}){const v=b.map((x,i)=>x-a[i]),l=Math.hypot(...v),[x,y,z]=v.map(n=>n/l),len=Math.max(1,Math.round(l)),c=a.map((q,i)=>(q+b[i])/2);
 // the bar is built upright: tip it toward z first, then lean it in the XY plane
 m.cube(bone,[c[0]-s[0]/2,c[1]-len/2,c[2]-s[1]/2],[s[0],len,s[1]],mat,{name,rot:[Math.asin(z)*180/Math.PI,0,Math.atan2(-x,y)*180/Math.PI],...o})}
export const thread=(m,bone,a,b)=>strut(m,bone,a,b,[1,1],red,'thread',{inflate:-.24});
/** A sagging chain of links from a to b. */
export function chain(m,bone,a,b,{sag=1,size=1,mat=iron,step=1.7}={}){const d=Math.hypot(...b.map((v,i)=>v-a[i])),n=Math.max(2,Math.round(d/(step*size)));
 const at=f=>a.map((v,i)=>v+(b[i]-v)*f-(i==1?4*sag*f*(1-f):0));
 for(let i=0;i<n;i++)strut(m,bone,at(i/n),at((i+1.15)/n),i%2?[size,size*2]:[size*2,size],mat,'link',{inflate:-.12*size})}

/** Builds with the smallest texture that holds every cube. */
export function packed(build){for(const[w,h]of[[128,128],[128,256],[256,256],[256,512],[512,512]]){const m=build(w,h);try{return ground(m.pack())}catch(e){if(e.message!='texture full')throw e}}throw Error('texture full')}
/** In the game a glow pixel has no strength: GeckoLib cuts it out of the skin and draws it, lit, as see-through as
 * it is here, even when it is wholly clear. So each pixel glows fully or, if it was meant to glow only faintly, not
 * at all. */
export function glowing(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]<128)g.fill(0,i,i+4);else g[i+3]=255;return m}
/** Where a raid captain's banner is drawn: the foot of its cloth, behind the back and leaning away. The places were
 * found so that pole and cloth pass through nothing, whatever the body does. */
export function banner(m,y,z,lean){const t=m.bones.find(b=>b.name=='torso').pivot;m.bone('banner','torso',[0,t[1]+y,t[2]+z],[lean,0,0])}
/** Moves everything so that the lowest point stands on the ground. */
export function ground(m){const dy=-m.bounds()[1][0];for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}return m}
/** Writes the .bbmodel to art/looks/evoker/ (see TIERS.md) and the game files to out/. */
export function write(m){for(const[k,A]of Object.entries(m.anims||{}))for(const[b,ch]of Object.entries(A.keys)){
  if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 fs.mkdirSync('out',{recursive:true});fs.mkdirSync('../looks/evoker',{recursive:true});
 fs.writeFileSync(`../looks/evoker/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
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
 for(const{m,x:ox,anim,t}of items){m.pose=anim?m.sample(anim,t):null;
  for(const{p,n,uv}of m.quads()){const s=p.map(v=>{const r=app([pitch,yaw],v);return[(ox+r[0])*scale*q,gy-r[1]*scale*q,r[2]]});const nv=app([pitch,yaw],n);if(nv[2]<1e-6)continue;
   const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.24:1.15);
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,c]=tri.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=tri.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(D)<1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=i=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),u=(ty*m.tw+tx)*4;z[k]=d;const G=m.glow[u+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=m.tex[u+i]*(li*(1-G)+G*1.05)}}}m.pose=null}
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];o[k+i]=s/(q*q)}o[k+3]=255}return o}
const FONT=Object.fromEntries('A:2,5,7,5,5 Q:2,5,5,6,3 B:6,5,6,5,6 C:3,4,4,4,3 D:6,5,5,5,6 E:7,4,6,4,7 F:7,4,6,4,4 G:3,4,5,5,3 H:5,5,7,5,5 I:7,2,2,2,7 K:5,5,6,5,5 L:4,4,4,4,7 M:5,7,7,5,5 N:6,5,5,5,5 O:2,5,5,5,2 P:6,5,6,4,4 R:6,5,6,5,5 S:3,4,2,1,6 T:7,2,2,2,2 U:5,5,5,5,7 V:5,5,5,5,2 W:5,5,7,7,5 Y:5,5,2,2,2 x:0,5,2,5,0 0:7,5,5,5,7 1:2,6,2,2,7 2:6,1,2,4,7 3:6,1,2,1,6 4:5,5,7,1,1 5:7,4,6,1,6 6:3,4,7,5,7 7:7,1,2,2,2 J:1,1,1,5,2 8:7,5,7,5,7 9:7,5,7,1,6 .:0,0,0,0,2 -:0,0,7,0,0'.split(' ').map(s=>[s[0],s.slice(2).split(',').map(Number)]));
export function text(o,W,s,cx,y,size=2,col=[235,230,220]){let x=Math.round(cx-s.length*4*size/2);for(const ch of s){(FONT[ch]||FONT[ch.toUpperCase()]||[]).forEach((row,j)=>{for(let i=0;i<3;i++)if(row>>(2-i)&1)for(let a=0;a<size;a++)for(let b=0;b<size;b++){const k=((y+j*size+a)*W+x+i*size+b)*4;o.set([...col,255],k)}});x+=4*size}}
/** Stacks panels of one width into one picture. */
export function stack(file,W,panels){const H=panels.reduce((n,p)=>n+p.length/4/W,0),o=new Uint8ClampedArray(W*H*4);let at=0;for(const p of panels){o.set(p,at);at+=p.length}fs.writeFileSync(file,png(W,H,o))}
export function player(){const m=new Model('player',64,64,1),skin=stone([186,148,120],[170,132,108]),shirt=stone([74,128,140],[60,110,124]),legs=stone([64,70,120],[52,56,100]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat)=>m.cube('root',f,s,mat);
 c([-4,0,-2],[4,11,4],legs);c([0,0,-2],[4,11,4],legs);c([-4,11,-2],[8,11,4],shirt);c([-8,11,-2],[4,11,4],shirt);c([4,11,-2],[4,11,4],shirt);c([-4,22,-4],[8,8,8],skin);return m.pack()}
/** The vanilla evoker's shape in flat colors of our own: a size guide only, no Mojang pixels. */
export function vanilla(){const m=new Model('vanilla',64,128,2),g=stone([140,150,148],[122,132,132]),robe=stone([60,62,70],[48,50,58]),arm=stone([74,76,86],[62,64,74]);
 m.bone('root',null,[0,0,0]);const c=(f,s,mat,o)=>m.cube('root',f,s,mat,o);
 for(const x of[-4,0])c([x,0,-2],[4,12,4],robe);c([-4,12,-3],[8,12,6],robe);c([-4,24,-4],[8,10,8],g);c([-1,23,-6],[2,4,2],g);
 c([-8,18,-5],[4,7,4],arm,{rot:[25,0,0]});c([4,18,-5],[4,7,4],arm,{rot:[25,0,0]});c([-4,16,-7],[8,4,4],arm);
 for(const x of[-2.5,.5])c([x,29,-4.2],[2,1,1],stone([60,90,70],[40,60,50]));return m.pack()}

// ---- threads that stay tied: a thread is a bone of its own, turned and stretched in every frame to reach its end
export const point=(M,p)=>[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]);
const local=(M,p)=>{const d=p.map((v,i)=>v-M[i*4+3]),k=M[0]*M[0]+M[4]*M[4]+M[8]*M[8];return[0,1,2].map(i=>(M[i]*d[0]+M[4+i]*d[1]+M[8+i]*d[2])/k)};
const aim=v=>{const l=Math.hypot(...v)||1;return[[Math.asin(Math.max(-1,Math.min(1,v[2]/l)))*180/Math.PI,0,Math.atan2(-v[0],v[1])*180/Math.PI],l]};
export const find=(m,n)=>m.bones.find(b=>b.name==n);
/** A red thread from a point of bone `parent` to a point of bone `target`, both in the space their cubes are built in. */
export function tie(m,name,parent,from,target,to){const P=m.matrix(find(m,parent)),T=m.matrix(find(m,target)),[r,l]=aim(local(P,point(T,to)).map((v,i)=>v-from[i])),len=Math.max(1,Math.round(l));
 m.bone(name,parent,from,r).cube(name,[from[0]-.5,from[1],from[2]-.5],[1,len,1],red,{name:'thread',inflate:-.22});
 (m.ties||=[]).push({name,parent,target,at:to.map((v,i)=>v-find(m,target).pivot[i])})}
/** Keys that keep every thread on its end in every animation. */
export function follow(m,n=24){for(const[k,A]of Object.entries(m.anims))for(const t of m.ties||[]){const b=find(m,t.name),to=t.at.map((v,i)=>v+find(m,t.target).pivot[i]),len=b.cubes[0].size[1],r=[],s=[];let prev=[0,0,0];
 for(let i=0;i<=n;i++){const time=+(A.length*i/n).toFixed(4);delete A.keys[t.name];m.pose=m.sample(k,time);
  const[a,l]=aim(local(m.matrix(find(m,t.parent)),point(m.matrix(find(m,t.target)),to)).map((v,j)=>v-b.pivot[j]));
  prev=a.map((v,j)=>{const d=v-b.rotation[j];return d-360*Math.round((d-prev[j])/360)});r.push([time,prev]);s.push([time,l/len])}
 A.keys[t.name]={r,s};m.pose=null}return m}
/** Lowest point of the bones that pass the test, in the current pose. */
export const lowest=(m,test=()=>true)=>Math.min(...m.quads().filter(q=>test(q.b)).flatMap(q=>q.p.map(p=>p[1])));
