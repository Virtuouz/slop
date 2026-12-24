import{Model,png}from'./lib.mjs';import fs from'node:fs';
// Materials: (face, width, height, random, cube) => (x, y) => [r, g, b, glow 0..1]. x and y start at the face's top left.
const HOT=[255,222,130],EMB=[255,134,30],DEEP=[186,54,10];
const cl=v=>Math.max(0,Math.min(255,v)),sh=(c,k)=>c.map(v=>cl(v*k));
const mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
// charred skin; heat = how many glowing cracks
const char=(heat=1,base=[50,46,47])=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),crack=new Map();const n=Math.round(heat*w*h/42+(r()<heat*.4?1:0));
 for(let k=0;k<n;k++){let x=Math.floor(r()*w),y=Math.floor(r()*h),dx=r()<.5?-1:1;const len=3+r()*(h+w)/3;for(let s=0;s<len;s++){if(x<0||y<0||x>=w||y>=h)break;crack.set(y*w+x,s>len*.25&&s<len*.6?1:0);if(r()<.55)y++;else x+=dx;if(r()<.2)dx=-dx}}
 return(x,y)=>{const i=y*w+x;if(crack.has(i))return crack.get(i)?[...EMB,1]:[...DEEP,.85];
  let k=.72+g[i]*.42;if(g[(Math.floor(y/2)*w+Math.floor(x/2))]>.72)k*=1.28;if(y==0)k*=1.25;if(y==h-1)k*=.72;
  if([[1,0],[-1,0],[0,1],[0,-1]].some(([a,b])=>{const X=x+a,Y=y+b;return X>=0&&Y>=0&&X<w&&Y<h&&crack.has(Y*w+X)}))return[...mix(sh(base,.6),DEEP,.28),0];return[...sh(base,k),0]}};
const bone=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=mix([150,136,112],[92,78,62],g[y*w+x]*.9);if(g[y*w+x]>.95)c=[70,60,50];if(y==h-1&&h>1)c=sh(c,.68);if(f=='down')c=sh(c,.6);return[...c,0]}};
const tooth=(f,w,h,r)=>(x,y)=>[...mix([196,182,150],[110,88,66],h>1?1-y/(h-1):r()*.4),0];
const root=(f,w,h,r)=>{const col=[...Array(w)].map(()=>.65+r()*.6),g=[...Array(w*h)].map(()=>r());return(x,y)=>{if(g[y*w+x]>.985)return[...EMB,1];let c=sh([66,52,44],col[x]*(.85+g[y*w+x]*.3));if(f=='down')c=sh(c,.6);return[...c,0]}};
const core=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2);let c=d<.45?HOT:d<.95?EMB:DEEP;if(g[y*w+x]>.8)c=mix(c,DEEP,.6);return[...c,1]}};
const throat=(f,w,h,r)=>(x,y)=>[...mix(DEEP,EMB,r()*.8),1];
/** Speckled material between two colors. spots: chance of a glowing pixel. streak: vertical streaks 0..1. */
const stone=(from,to,{glow,spots=0,edge=.72,streak=0}={})=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),col=[...Array(w)].map(()=>1-streak*r());return(x,y)=>{const i=y*w+x;if(glow&&g[i]<spots)return[...glow,1];let c=sh(mix(from,to,g[i]),col[x]);if(y==0&&h>2)c=sh(c,1.18);if(y==h-1&&h>1)c=sh(c,edge);if(f=='down')c=sh(c,.65);return[...c,0]}};
/** Paints rows of characters on one face over a base material. colors: {'#':[r,g,b,glow]}. Other characters keep the base. */
const stamp=(base,face,rows,colors)=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);return f!=face?b:(x,y)=>colors[rows[y]?.[x]]||b(x,y)};
// Animation helpers. Angles in degrees in Blockbench's own axes.
const wave=(len,f,n=8)=>[...Array(n+1)].map((_,i)=>[+(len*i/n).toFixed(4),f(Math.sin(i/n*2*Math.PI),Math.cos(i/n*2*Math.PI))]);

const jaws=(ks)=>({jaw_left:{r:ks.map(([t,a])=>[t,[-a*.5,0,a]])},jaw_right:{r:ks.map(([t,a])=>[t,[-a*.5,0,-a]])}});
const R=ks=>({r:ks.map(([t,...v])=>[t,v])}),P=ks=>({p:ks.map(([t,...v])=>[t,v])}),Sc=ks=>({s:ks});
const shake=(a,b,n,f)=>[...Array(n)].map((_,i)=>{const k=i/(n-1);return[+(a+(b-a)*k).toFixed(4),...f(k,i%2?1:-1)]});

/** Checks and writes everything, and renders out/<id>.sheet.png and out/<id>.frames.png. */
function finish(m,{box,strikes,yaw=235,frameScale=4.6,cy=15,scale=9}){
// Facing -Z, +X is the boss's right. The scripts name their parts the other way round, so swap the names here.
const flip=n=>n.replace(/left|right/g,s=>s=='left'?'right':'left');
for(const b of m.bones){b.name=flip(b.name);if(b.parent)b.parent=flip(b.parent);for(const c of b.cubes)c.name=flip(c.name)}
for(const A of Object.values(m.anims))A.keys=Object.fromEntries(Object.entries(A.keys).map(([b,k])=>[flip(b),k]));
for(const n of['idle','walk','hurt','death',...Object.keys(strikes)])if(!m.anims[n])throw Error('missing animation '+n);
console.log('bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
for(const[k,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){if(!m.bones.some(x=>x.name==b)||b=='look')throw Error(k+': '+b);for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${k} ${b} ${x[0]}`)})}
console.log('bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
fs.mkdirSync('out',{recursive:true});
fs.writeFileSync(`out/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));fs.writeFileSync(`out/${m.id}.geo.json`,JSON.stringify(m.geo()));
fs.writeFileSync(`out/${m.id}.animation.json`,JSON.stringify(m.gecko()));fs.writeFileSync(`out/${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`out/${m.id}_glowmask.png`,png(m.tw,m.th,m.glow));
fs.writeFileSync(`out/${m.id}.quads.json`,JSON.stringify({tw:m.tw,th:m.th,quads:m.quads(),box,strikes}));
const pick=(k,A)=>{const S=strikes[k];return S?[S*.35,S*.9,S,(S+A.length)/2]:k=='death'?[.25,.5,.75,1].map(v=>v*A.length):[0,.25,.5,.75].map(v=>v*A.length)};
const frames=Object.entries(m.anims).map(([k,A])=>[k,pick(k,A)]).flatMap(([k,ts])=>ts.map(t=>[k,t]));
{const W=230,H=230,o=new Uint8ClampedArray(W*8*H*4*Math.ceil(frames.length/8));frames.forEach(([k,t],i)=>{m.pose=m.sample(k,t);const im=m.render(yaw,10,W,H,{scale:frameScale,cy,bg:Math.floor(i/4)%2?[58,62,70]:[70,75,84]}),c=i%8,r=Math.floor(i/8);for(let y=0;y<H;y++)o.set(im.subarray(y*W*4,(y+1)*W*4),((r*H+y)*W*8+c*W)*4)});m.pose=null;fs.writeFileSync(`out/${m.id}.frames.png`,png(W*8,H*Math.ceil(frames.length/8),o))}
// front of the model is -Z, so yaw 180 looks at its face
m.sheet(`out/${m.id}.sheet.png`,[[180,8,{scale,cy}],[215,12,{scale,cy}],[270,8,{scale,cy}],[0,10,{scale,cy}],[150,-8,{dark:1,bg:[14,15,20],scale,cy}],[190,4,{scale:scale*1.7,cy:cy*1.45}]],480,480,3);
// data for the preview page
{const n=v=>+v.toFixed(3),R=new Model('x',1,1,1);fs.writeFileSync(`out/${m.id}.view.json`,JSON.stringify({id:m.id,size:[m.tw,m.th],box,strikes,
 bones:m.bones.map(b=>{const T=Object.assign(Object.create(Model.prototype),{bones:[{...b,parent:null,rotation:[0,0,0]}]});return{n:b.name,p:b.parent,o:b.pivot.map(n),r:b.rotation,q:T.quads().map(q=>[...q.p.flatMap(p=>p.map((v,i)=>n(v-b.pivot[i]))),...q.n.map(n),...q.uv])}}),
 anims:Object.fromEntries(Object.entries(m.anims).map(([k,A])=>[k,{length:A.length,loop:A.loop,keys:Object.fromEntries(Object.entries(A.keys).map(([b,c])=>[b,Object.fromEntries(Object.entries(c).map(([x,ks])=>[x,ks.map(([t,v])=>[n(t),Array.isArray(v)?v.map(n):n(v)])]))]))}])),
 tex:'data:image/png;base64,'+png(m.tw,m.th,m.tex).toString('base64'),glow:'data:image/png;base64,'+png(m.tw,m.th,m.glow).toString('base64')}))}
}
export{Model,finish,HOT,EMB,DEEP,cl,sh,mix,char,bone,tooth,root,core,throat,stone,stamp,wave,jaws,R,P,Sc,shake};

// ---- Tier looks. See ../TIERS.md.
// A material may give a fifth number, its opacity: 0 leaves a hole, such as a torn edge.
/** A slightly lighter edge, so that the outline can be told from a night sky. */
const rim=(mat,k=1.35)=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c);return(x,y)=>{const[R,G,B,g,a]=b(x,y);return g||(x&&y&&x<w-1&&y<h-1)?[R,G,B,g,a]:[...sh([R,G,B],k).map((v,i)=>v+[7,7,9][i]),g,a]}};
/** Pitted iron with orange-brown blooms that run down. */
const rust=(base=[72,66,64],bloom=[118,62,34])=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),col=[...Array(w)].map(()=>r());return(x,y)=>{let c=sh(base,.8+g[y*w+x]*.35);if(col[x]>.55&&g[(y>>1)*w+x]>.42)c=mix(c,bloom,.5+g[y*w+x]*.5);if(g[y*w+x]>.96)c=[30,24,22];if(f=='down')c=sh(c,.6);return[...c,0]}};
/** Deep vertical furrows. */
const bark=(base=[74,58,44])=>(f,w,h,r)=>{const col=[...Array(w)].map(()=>r()),g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=sh(base,(col[x]<.3?.55:.85+col[x]*.35)*(.85+g[y*w+x]*.3));if(f=='down')c=sh(c,.6);return[...c,0]}};
/** Lumpy, glassy furnace waste. hot: chance of a glowing pit. */
const slag=(base=[46,42,44],hot=0)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),lump=[...Array(w*h)].map(()=>r());return(x,y)=>{const i=y*w+x;if(g[i]<hot)return[...(g[i]<hot/3?HOT:EMB),1];let c=sh(base,.6+lump[(y>>1)*w+(x>>1)]*.7);if(g[i]>.93)c=sh(c,1.6);if(f=='down')c=sh(c,.6);return[...c,0]}};
/** Woven cloth with folds. The sides' lower edge is torn open by ragged rows. */
const cloth=(base=[58,50,56],ragged=0)=>(f,w,h,r)=>{const fold=[...Array(w)].map((_,x)=>.85+.25*Math.sin(x*1.7+r())),tear=[...Array(w)].map(()=>Math.floor(r()*(ragged+1))),g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=sh(base,fold[x]*(.9+((x+y)&1)*.08+g[y*w+x]*.12));if(y==0)c=sh(c,1.2);if(f=='down')c=sh(c,.6);return[...c,0,f!='up'&&f!='down'&&y>=h-tear[x]?0:1]}};
/** Old wax: smooth, with drips. */
const wax=(base=[168,150,112])=>(f,w,h,r)=>{const col=[...Array(w)].map(()=>r()),g=[...Array(w*h)].map(()=>r());return(x,y)=>{let c=sh(base,.92+g[y*w+x]*.14);if(y<col[x]*h*.7&&col[x]>.5)c=sh(c,1.18);if(y==h-1&&h>1)c=sh(c,.75);if(f=='down')c=sh(c,.7);return[...c,0]}};
/** Old dark stains that run down a material. amount: share of the columns. */
const dried=(mat,amount=.25,face)=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c),run=[...Array(w)].map(()=>r()<amount?1+Math.floor(r()*h*.8):0),from=Math.floor(r()*h*.4);return(x,y)=>{const p=b(x,y);return(!face||f==face)&&y>=from&&y<from+run[x]?[...mix(p.slice(0,3),[62,16,14],.75),p[3],p[4]]:p}};
/** Eyes on one face: size wide, centers given in pixels. A glow of 0 makes empty pits. */
const eyes=(mat,color,at,{face='north',size=1,glow=1}={})=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c);return f!=face?b:(x,y)=>at.some(([ex,ey])=>x>=ex&&x<ex+size&&y>=ey&&y<ey+size)?[...color,glow]:b(x,y)};
/** A part that hangs from its top and can swing: a bone at the top, with one cube below it. */
function hanging(m,parent,name,[x,y,z],[w,h,d],mat){m.bone(name,parent,[x,y,z]).cube(name,[x-w/2,y-h,z-d/2],[w,h,d],mat,{name});return name}
/** A chain of links, each a bone inside the one above, so that it swings. Returns their names. */
function chain(m,parent,name,[x,y,z],links,mat=rust(),length=3){return[...Array(links)].map((_,i)=>{const n=`${name}_${i}`,top=y-i*(length-1);m.bone(n,i?`${name}_${i-1}`:parent,[x,top,z]).cube(n,i%2?[x-.5,top-length,z-1]:[x-1,top-length,z-.5],i%2?[1,length,2]:[2,length,1],mat,{name:n});return n})}
/** Keys that let hanging parts or a chain swing, each a little after the one before. */
const sway=(names,len,degrees=8)=>Object.fromEntries(names.map((n,i)=>[n,{r:wave(len,(a,c)=>[a*Math.cos(i*.9)*degrees+c*Math.sin(i*.9)*degrees,0,c*degrees*.3])}]));

/**
 * Checks and writes one tier look to out/looks, and renders out/<look>.sheet.png. settings is what
 * goes in its settings file. swapped: the script names left and right as the old boss scripts do.
 */
function finishLook(m,{look,settings={},swapped=false}){
 const mob=look.split('_')[0],size=settings.size??1,anims=m.anims??={};
 if(swapped){const flip=n=>n.replace(/left|right/g,s=>s=='left'?'right':'left');for(const b of m.bones){b.name=flip(b.name);if(b.parent)b.parent=flip(b.parent)}for(const A of Object.values(anims))A.keys=Object.fromEntries(Object.entries(A.keys).map(([b,k])=>[flip(b),k]))}
 const names=new Set(m.bones.map(b=>b.name));
 for(const b of m.bones)if(b.parent&&!names.has(b.parent))throw Error(`${look}: ${b.name} has no parent ${b.parent}`);
 if(!names.has('look'))throw Error(look+': no look bone');
 if(look.endsWith('leather'))for(const n of['idle','walk','attack','hurt','death'])if(!anims[n])throw Error(`${look}: missing animation ${n}`);
 const tracked=settings.tracking?settings.tracking.bone??'look':null;
 for(const[k,A]of Object.entries(anims))for(const[b,ch]of Object.entries(A.keys)){if(b=='look'||b==tracked)throw Error(`${look} ${k}: ${b} is turned by the game`);
  // A lower look's animations play on higher ones, so a bone may be one that only they have.
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${look} ${k} ${b} ${x[0]}`)})}
 for(const[list]of[[Object.values(settings.warnings??{}).flat(2)],[Object.values(settings.parts??{}).flatMap(p=>[...p.show??[],...p.hide??[]])]])for(const b of list)if(!names.has(b))throw Error(`${look}: settings name a bone ${b} that isn't there`);
 console.log(look,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
 const files={[`assets/looks/${mob}/${look}.json`]:JSON.stringify(settings,null,2)+'\n',[`assets/geo/look/${mob}/${look}.geo.json`]:JSON.stringify(m.geo()),
  [`assets/textures/entity/look/${mob}/${look}.png`]:png(m.tw,m.th,m.tex),[`assets/textures/entity/look/${mob}/${look}_glowmask.png`]:png(m.tw,m.th,m.glow),
  ...(Object.keys(anims).length?{[`assets/animations/look/${mob}/${look}.animation.json`]:JSON.stringify(m.gecko())}:{}),[`looks/${mob}/${look}.bbmodel`]:JSON.stringify(m.bbmodel())};
 for(const[f,data]of Object.entries(files)){fs.mkdirSync('out/'+f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync('out/'+f,data)}
 const view={scale:11/size,cy:14*size};
 // The preview leaves out what the game only shows now and then.
 const now=new Set([...Object.values(settings.warnings??{}).flat(2),...Object.values(settings.parts??{}).flatMap(p=>p.show??[])]),all=m.bones;
 m.bones=all.map(b=>now.has(b.name)?{...b,cubes:[]}:b);
 m.sheet(`out/${look}.sheet.png`,[[180,8,view],[215,12,view],[270,8,view],[0,10,view],[150,-8,{dark:1,bg:[14,15,20],...view}]],360,360,5);
 m.bones=all;
}
export{rim,rust,bark,slag,cloth,wax,dried,eyes,hanging,chain,sway,finishLook};
