// The figures of the small encounters (#226), two variants each: the bearers of the Lantern Line, the digger of the
// Bell Under the Ground and the Borrowed Face without its disguise. Own pixels, one pixel to a unit.
// node figures.mjs <folder for the sheets> writes the game files and a sheet of each figure.
import fs from'node:fs';import{fileURLToPath}from'node:url';
import{Model,png}from'../../../mob-affixes/art/scripts/lib.mjs';
const OUT=fileURLToPath(new URL('../../src/main/resources/assets/slop_events/',import.meta.url));
const cl=v=>Math.max(0,Math.min(255,v)),sh=(c,k)=>c.map(v=>cl(v*k)),mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
const noise=(w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>g[y*w+x]};

// ---- materials: (face, width, height, random) => (x, y) => [r, g, b, glow, alpha]
/** Heavy cloth: folds run down, wander a little and are lit on one side. torn = how far the lower edge is eaten away. */
const cloth=(base,{torn=0,fold=3.4,wet=.62}={})=>(f,w,h,r)=>{const n=noise(w,h,r),o=r()*6,bend=[...Array(h)].map((_,y)=>Math.sin(y*.38+o)*.8),end=[...Array(w)].map(()=>Math.floor(r()*(torn+1)));
 return(x,y)=>{const p=((x+bend[y]+o)%fold)/fold;let k=p<.24?.56:p<.5?.86:p<.8?1.18:.94;k*=.82+n(x,y)*.36;k*=1-(1-wet)*(h>5?Math.max(0,(y/h-.55)/.45):0);if(y==0)k*=1.2;if(f=='down')k*=.45;
  return[...sh(base,k),0,torn&&(f=='down'||y>=h-end[x]&&f!='up')?0:1]}};
/** The dark inside a hood: nearly black, but not flat. */
const hollow=(f,w,h,r)=>{const n=noise(w,h,r);return(x,y)=>[...sh([15,13,18],.55+n(x,y)*.9),0,1]};
/** Dead skin: pale, blotched, with a few thin veins. */
const skin=(base,{dirt=0,vein=[92,84,104]}={})=>(f,w,h,r)=>{const n=noise(w,h,r),b=noise(w,h,r),v=new Set();if(w*h>14)for(let k=0;k<w*h/70;k++){let x=Math.floor(r()*w),y=Math.floor(r()*h);for(let s=0;s<3+r()*4;s++){v.add(y*w+x);y++;if(r()<.4)x+=r()<.5?1:-1}}
 return(x,y)=>{let c=sh(base,.86+n(x,y)*.24);if(b(x>>1,y>>1)>.7)c=sh(c,.83);if(v.has(y*w+x)&&x<w)c=mix(c,vein,.42);if(dirt&&n(x,y)<dirt*(.15+y/h*.8))c=mix(c,[46,36,29],.62);if(y==0)c=sh(c,1.1);if(y==h-1&&h>2)c=sh(c,.74);if(f=='down')c=sh(c,.58);return[...c,0,1]}};
/** A chest that is mostly ribs. */
const ribs=(base,o)=>(f,w,h,r)=>{const s=skin(base,o)(f,w,h,r);return(x,y)=>{const c=s(x,y),side=Math.abs(x-(w-1)/2)/(w/2),k=(y+Math.round(side*2))%3;return f=='up'||f=='down'||y>h*.72?c:[...sh(c.slice(0,3),k==0?1.14:k==1?.96:.5),0,1]}};
const iron=(f,w,h,r)=>{const n=noise(w,h,r);return(x,y)=>{const e=x==0||y==0?1.4:1;return[...(n(x,y)>.8?sh([104,66,42],.9):sh([58,55,60],(.72+n(x,y)*.5)*e)),0,1]}};
/** Old bronze: dark rings, dents, and verdigris that has run down from the rim of each ring. */
const bronze=(f,w,h,r)=>{const n=noise(w,h,r),run=[...Array(w)].map(()=>r()<.34?1+r()*h:0);return(x,y)=>{let c=sh([116,86,50],.76+n(x,y)*.4);if(y==0)c=sh(c,1.36);if(y==h-1)c=sh(c,.62);if(y<run[x])c=mix(c,[70,112,96],.62);if(n(x,y)>.93)c=[42,34,28];if(f=='down')c=sh(c,.4);return[...c,0,1]}};
const earth=(f,w,h,r)=>{const n=noise(w,h,r);return(x,y)=>[...(n(x,y)>.9?[112,102,90]:sh([84,62,44],.62+n(x,y)*.62)),0,1]};
const horn=(f,w,h,r)=>(x,y)=>[...mix([134,118,92],[58,46,38],h>1?y/(h-1):r()),0,1];
const light=(hi,lo)=>(f,w,h,r)=>{const n=noise(w,h,r);return(x,y)=>[...mix(hi,lo,Math.min(1,y/Math.max(1,h-1)*.65+n(x,y)*.4)),1,1]};
const flame=light([255,238,176],[240,140,46]),pane=light([255,214,126],[214,112,34]);
const wax=(f,w,h,r)=>{const n=noise(w,h,r);return(x,y)=>[...sh([176,164,138],(.8+n(x,y)*.24)*(y==0?1.1:1)),0,1]};

// ---- parts
const eachSide=f=>{for(const[s,n]of[[1,'right'],[-1,'left']])f(s,n)};
/** A box named by its middle and its lower edge. */
const box=(m,b,x,y,z,w,h,d,mat,rot,o={})=>m.cube(b,[x-w/2,y,z-d/2],[w,h,d],mat,{rot,...o});
/** A hood open to the front, around the middle x=0, on a bone at the neck. y is its lower edge. */
function hood(m,b,y,mat,{w=8,h=8,d=8,peak=3,z=0}={}){
 const f=z-d/2,k=z+d/2;
 m.cube(b,[-w/2,y,f],[1,h,d],mat).cube(b,[w/2-1,y,f],[1,h,d],mat).cube(b,[-w/2+1,y,k-1],[w-2,h,1],mat).cube(b,[-w/2+1,y+h-1,f],[w-2,1,d-1],mat);
 m.cube(b,[-w/2+1,y,f+3],[w-2,h-1,d-4],hollow);
 // brow and cheeks fall over the opening
 box(m,b,0,y+h-2,f-.4,w+.6,2,2,mat,[-12,0,0]);eachSide(s=>box(m,b,s*(w/2-.4),y-1,f+.3,1,h-1,2,mat,[0,0,s*5]));
 if(peak){box(m,b,0,y+h-2,k-1.4,w-3,3,4,mat,[28,0,0]);box(m,b,0,y+h-2.6,k+1,w-5,2,peak,mat,[46,0,0])}}
/** A skirt of overlapping panels which sway on their own. */
function skirt(m,parent,top,bottom,mat,rx,rz,flare){const h=top-bottom;
 for(const[n,a,r,w]of[['front',180,rz,rx*2],['back',0,rz,rx*2],['side_right',90,rx,rz*2],['side_left',270,rx,rz*2]]){
  const t=a*Math.PI/180,x=Math.sin(t)*r,z=Math.cos(t)*r;
  m.bone('skirt_'+n,parent,[x,top,z]);
  m.cube('skirt_'+n,[x-(a%180?.5:w/2),bottom,z-(a%180?w/2:.5)],a%180?[1,h,w]:[w,h,1],mat,{pivot:[x,top,z],rot:a%180?[0,0,Math.sign(x)*flare]:[-Math.sign(z)*flare,0,0]})}}
function lantern(m,b,x,y,z,lit){ // y is its upper ring
 box(m,b,x,y-2,z,2,2,1,iron);box(m,b,x,y-3,z,4,1,4,iron);box(m,b,x,y-4,z,6,1,6,iron);
 if(lit)box(m,b,x,y-9,z,4,5,4,pane);else box(m,b,x,y-9,z,4,5,4,hollow);
 for(const s of[-1,1])for(const t of[-1,1])box(m,b,x+s*2.2,y-9,z+t*2.2,1,5,1,iron);
 box(m,b,x,y-10,z,6,1,6,iron)}
const hand=(m,b,x,y,z,mat,rot)=>{box(m,b,x,y,z,2,3,3,mat,rot);for(let i=0;i<3;i++)box(m,b,x,y-2.6,z-1.1+i*1.1,1,3,1,mat,rot)};

const DYE={a:[72,62,74],b:[66,70,78]};
/** A: the hood is empty, and the bare feet under the hem point backward. */
function bearerA(){const m=new Model('lantern_bearer',128,128,2261),c=cloth(DYE.a),rag=cloth(sh(DYE.a,.86),{torn:3}),ash=skin([140,130,122],{dirt:.3});
 m.bone('root',null,[0,0,0]).bone('body','root',[0,15,0],[-8,0,0]).bone('head','body',[0,27,-.6],[-3,0,0]);
 eachSide((s,n)=>{m.bone('leg_'+n,'root',[s*2,13,0]);box(m,'leg_'+n,s*2,1,0,2,12,2,ash);box(m,'leg_'+n,s*2,0,1.6,3,2,6,ash);for(const i of[-1,0,1])box(m,'leg_'+n,s*2+i,0,5,1,1,2,ash)});
 box(m,'body',0,13,0,8,13,5,c);box(m,'body',0,22,.4,11,4,7,c);box(m,'body',0,25.6,.2,8,2,6,c);box(m,'body',0,14.6,0,9,2,6,cloth([44,36,34],{fold:2}));
 skirt(m,'body',16,3.4,rag,4.6,3.4,9);
 hood(m,'head',26.6,c,{z:-.6});
 // both sleeves reach forward, the right one higher: it holds the ring
 m.bone('arm_right','body',[5.4,25,0],[70,0,0]).bone('arm_left','body',[-5.4,25,0],[44,0,8]);
 eachSide((s,n)=>{const b='arm_'+n;box(m,b,s*5.4,17,0,4,9,4,c);box(m,b,s*5.4,13,.4,5,5,6,rag);box(m,b,s*5.4,12,0,2,4,2,ash);hand(m,b,s*5.4,10,0,ash)});
 m.bone('lantern','arm_right',[5.4,9,0],[-62,0,0]);lantern(m,'lantern',5.4,8,0,true);
 m.bone('flame','lantern',[5.4,1.6,0]);return m}
/** B: the light sits in the hood, where a face should be. The arms hang to the ground, the lanterns at the belt are dead. */
function bearerB(){const m=new Model('lantern_bearer_b',128,128,2262),c=cloth(DYE.b),rag=cloth(sh(DYE.b,.84),{torn:4}),ash=skin([128,124,126],{dirt:.35});
 m.bone('root',null,[0,0,0]).bone('body','root',[0,16,0],[-4,0,0]).bone('head','body',[0,30,-.4]);
 box(m,'body',0,14,0,7,15,5,c);box(m,'body',0,26,.2,10,4,6,c,[0,0,0]);box(m,'body',0,29,.2,6,2,5,c);box(m,'body',0,17,0,8,1,6,iron);
 skirt(m,'body',17,0,rag,4,3,8);
 hood(m,'head',29.8,c,{w:8,h:9,d:8,peak:4,z:-.4});
 // the point of the hood
 box(m,'head',0,38,.6,5,3,5,c,[8,0,0]);box(m,'head',0,40.4,1.2,3,3,3,c,[16,0,0]);
 m.bone('flame','head',[0,33,-2.6]);box(m,'flame',0,31.6,-2.7,3,3,2,flame);box(m,'flame',0,34.2,-2.7,2,2,1,flame);
 m.bone('arm_right','body',[4.8,28,0],[5,0,3]).bone('arm_left','body',[-4.8,28,0],[-3,0,-3]);
 eachSide((s,n)=>{const b='arm_'+n;box(m,b,s*4.9,17,0,3,12,4,c);box(m,b,s*4.9,13,0,4,6,5,rag);box(m,b,s*4.9,6,0,2,9,2,ash);hand(m,b,s*4.9,4,0,ash)});
 m.bone('lantern','body',[2.8,17,-3.4]);lantern(m,'lantern',2.8,17,-4,false);return m}

const PALE=[136,126,112];
function digger(m,o){const pale=skin(PALE,{dirt:.22}),chest=ribs(PALE);
 m.bone('root',null,[0,0,0]).bone('mound','root',[0,0,0]);
 for(let i=0;i<9;i++){const a=i/9*Math.PI*2+.2,q=8.6+(i%3)*1.1;box(m,'mound',Math.sin(a)*q,-1.6,Math.cos(a)*q,7-(i%3),4+(i*5%3),5,earth,[0,a*180/Math.PI,0].map((v,k)=>k==1?v:[-14,0,(i%2?9:-9)][k]))}
 m.bone('body','root',[0,-2,1],[-20,0,0]);
 box(m,'body',0,-4,1,8,9,6,pale);if(!o.open)box(m,'body',0,4,.6,11,11,8,chest);
 for(let i=0;i<5;i++)box(m,'body',0,2+i*2.8,5,2,2,2,horn,[-18,0,0]);
 box(m,'body',0,14,1,14,3,7,pale);
 eachSide((s,n)=>{const a='arm_'+n,f='fore_'+n;
  m.bone(a,'body',[s*7.4,15,.6],[44,0,s*30]).bone(f,a,[s*8,3,.6],[58,0,s*-34]);
  box(m,a,s*7.8,3,.6,4,13,4,pale);box(m,a,s*7.6,12.6,.6,5,4,5,pale);
  box(m,f,s*8,-8,.6,5,12,5,pale);
  // the hands are spades
  box(m,f,s*8,-12,.2,8,5,3,pale);for(let i=0;i<4;i++)box(m,f,s*8-3+i*2,-17+(i%3?0:1),0,1,6,2,horn)});
 m.bone('neck','body',[0,16,0],[-12,0,0]);box(m,'neck',0,15,1.4,4,o.neck||6,3,pale)}
const bell=(m,b,x,y,z)=>{ // y is the rim
 box(m,b,x,y,z,14,2,14,bronze);box(m,b,x,y+2,z,12,3,12,bronze);box(m,b,x,y+5,z,10,5,10,bronze);box(m,b,x,y+10,z,8,2,8,bronze);box(m,b,x,y+12,z,4,2,4,bronze)};
/** A: its head is grown into a bell, and what hangs in it for a clapper is a small hand. */
function diggerA(){const m=new Model('buried_bell',128,128,2263);digger(m,{neck:12});const small=skin([112,106,116]);
 m.bone('head','neck',[0,26,1],[30,0,8]);bell(m,'head',0,23,-1);
 m.bone('clapper','head',[0,26,-2.4]);box(m,'clapper',0,18.6,-3,2,7,2,small);box(m,'clapper',0,15.6,-3,4,3,2,small);for(let i=0;i<4;i++)box(m,'clapper',-1.5+i,12+(i%3?0:.8),-3,1,4,1,small);box(m,'clapper',2.4,14.6,-3,1,3,1,small,[0,0,-24]);return m}
/** B: no eyes, two great hollows for ears, and the bell hangs in its open chest. */
function diggerB(){const m=new Model('buried_bell_b',128,192,2264);digger(m,{open:true});const pale=skin(PALE,{dirt:.2}),bone=skin([164,150,124]);
 box(m,'body',0,4,4,10,11,2,hollow);
 for(let i=0;i<4;i++)eachSide(s=>{box(m,'body',s*6.6,5.2+i*2.7,1,1,2,8,bone,[0,s*-8,0]);box(m,'body',s*5.1,5+i*2.7,-3.4,4,1,1,bone,[0,s*24,s*-10])});
 m.bone('clapper','body',[0,14,.4]);box(m,'clapper',0,5,.2,8,1,7,bronze);box(m,'clapper',0,6,.2,6,4,6,bronze);box(m,'clapper',0,10,.2,4,2,4,bronze);box(m,'clapper',0,12,.2,1,3,1,iron);box(m,'clapper',0,2.6,.2,2,3,2,iron);
 m.bone('head','neck',[0,20,-.4],[6,0,-9]);
 // long and low, narrowing to a blind snout. The ears are holes with torn edges
 box(m,'head',0,18,-.6,7,7,8,pale);box(m,'head',0,24.4,.2,5,1,6,pale);box(m,'head',0,18.4,-6,5,5,5,pale,[9,0,0]);box(m,'head',0,17.8,-9,3,3,3,pale,[16,0,0]);box(m,'head',0,16.6,-4.6,4,1,8,pale,[13,0,0]);box(m,'head',0,17.4,-5.2,4,1,7,hollow,[10,0,0]);
 eachSide(s=>{box(m,'head',s*3.6,19.6,.4,1,4,4,hollow);box(m,'head',s*4,23.2,.6,1,1,5,pale,[0,0,s*18]);box(m,'head',s*4,18.8,.6,1,1,5,pale,[0,0,s*-14]);box(m,'head',s*4.1,19.4,3,1,4,1,pale,[0,s*16,0])});return m}

const WAX=[170,158,146];
/** A: tall and unfinished. No face of its own; the one it borrowed hangs from its fingers. */
function borrowedA(){const m=new Model('borrowed_face',128,128,2265),w=skin(WAX),r=ribs(WAX),s0=skin(sh(WAX,1.04),{vein:[136,120,124]});
 m.bone('root',null,[0,0,0]).bone('body','root',[0,17,0],[-9,0,0]).bone('head','body',[0,33,-.6],[-8,0,0]);
 eachSide((s,n)=>{m.bone('leg_'+n,'root',[s*2,17,0]);box(m,'leg_'+n,s*2,8,0,3,9,3,w);box(m,'leg_'+n,s*2,1,.4,2,8,2,w);box(m,'leg_'+n,s*2,0,-1.4,3,1,6,w)});
 box(m,'body',0,16,0,6,4,3,w);box(m,'body',0,20,.2,5,3,3,w);box(m,'body',0,22,0,8,8,4,r);box(m,'body',0,29,.2,10,2,3,w);box(m,'body',0,30,-.2,2,4,2,w);
 box(m,'head',0,32.6,-.8,5,11,6,s0);box(m,'head',0,34,-.8,7,7,6,s0);box(m,'head',0,34,-.8,5,8,8,s0);
 eachSide((s,n)=>{const a='arm_'+n;m.bone(a,'body',[s*5.4,30,0],[12,0,s*5]);box(m,a,s*5.6,20,0,2,11,3,w);box(m,a,s*5.6,9,-.2,2,11,2,w);box(m,a,s*5.6,6,-.2,2,3,4,w);for(let i=0;i<4;i++)box(m,a,s*5.6,1+(i%3?0:1),-1.8+i*1.1,1,5,1,w)});
 m.bone('mask','arm_right',[6.8,2,-.4],[0,64,0]);return m}
/** B: a shell. It is open from the crown to the belly, dark inside, and wears the face where its own should be. */
function borrowedB(){const m=new Model('borrowed_face_b',128,128,2266),w=skin([152,136,126],{dirt:.2}),dry=cloth([134,112,100],{fold:4,torn:2,wet:.8});
 m.bone('root',null,[0,0,0]).bone('body','root',[0,14,0],[-12,0,0]).bone('head','body',[0,26,0],[2,0,0]);
 eachSide((s,n)=>{m.bone('leg_'+n,'root',[s*2.2,14,0]);box(m,'leg_'+n,s*2.2,1,0,3,13,3,w);box(m,'leg_'+n,s*2.2,0,-1,3,1,5,w)});
 box(m,'body',0,13,1.6,8,14,2,w);box(m,'body',0,14,0,6,12,2,hollow);
 eachSide(s=>{box(m,'body',s*3.6,13,-.6,2,14,4,w);box(m,'body',s*4.6,15,-3.4,1,11,3,dry,[0,s*-34,0])});
 for(let i=0;i<4;i++)box(m,'body',(i%2?1:-1)*.8,15+i*3,-1.4,5,1,1,skin([92,70,66]),[0,0,i%2?16:-13]);
 box(m,'head',0,26,1.8,8,9,3,w);eachSide(s=>{box(m,'head',s*3.6,26,-1.4,1,8,5,w,[0,s*-9,0]);box(m,'head',s*5,27,-3.8,1,7,3,dry,[0,s*-46,0])});box(m,'head',0,27,-.6,6,6,3,hollow);box(m,'head',0,34,-.4,6,1,5,dry,[-22,0,0]);
 eachSide((s,n)=>{const a='arm_'+n;m.bone(a,'body',[s*5.6,25.4,0],[18,0,s*7]);box(m,a,s*5.8,14,0,3,12,3,w);box(m,a,s*5.8,4,0,2,10,2,w);for(let i=0;i<3;i++)box(m,a,s*5.8,-1,-1.2+i*1.2,1,6,1,w)});
 m.bone('mask','head',[0,30.4,-5]);return m}

// The Host hitches one shoulder to carry the weight, then reaches with the other.
function host(v=2){
 const m=new Model('host',256,192,693), hide=skin([151,118,87],{dirt:.15}), sack=skin([194,158,123],{vein:[105,47,61]}), rag=cloth([62,50,51],{torn:2}),milk=skin([232,210,163]),blood=light([239,58,64],[94,6,27]),steel=skin([95,111,136]);
 const gut=v===1?14:v===2?11:9, tilt=v===2?12:3;
 m.bone('root',null,[0,0,0]).bone('body','root',[0,12,0],[-8,0,tilt]).bone('head','body',[0,23,-2],[6,0,-tilt-6]).bone('belly','body',[0,19,-2]);
 box(m,'body',0,10,0,8,14,6,rag);box(m,'body',0,18,0,11,6,6,ribs([149,120,98]));
 box(m,'belly',0,10,-1,gut,10,9,sack);box(m,'belly',0,11,-5,gut-2,8,5,sack);box(m,'belly',0,9,-2,gut-3,3,7,hide);
 box(m,'head',0,22,-2,7,8,7,hide);box(m,'head',0,26,-5.3,7,2,1,hollow);
 box(m,'head',0,22,-5.6,5,2,1,hollow);box(m,'head',0,21,-5,5,1,2,hide,[18,0,0]);
 box(m,'head',0,28.6,-2,8,2,8,rag,[0,0,-7]);
 function tick(b,x,y,z,fed){
  box(m,b,x,y,z,3,2,2,fed?blood:milk,[0,0,x*4]);
  box(m,b,x+.2,y+.4,z-.4,2,2,2,fed?blood:milk);
  for(const s of [-1,1])for(const j of [0,1])box(m,b,x+s*1.35,y+j*1.4-.3,z-.6,1,1,1,fed?hollow:hide,[0,0,s*(j?32:-32)]);
  box(m,b,x-.3,y+1,z-1,1,1,1,fed?light([255,178,124],[251,112,84]):wax);
 }
 eachSide((s,n)=>{
  const a='arm_'+n,l='leg_'+n,x=s*(gut/2+1);
  m.bone(l,'root',[s*2,12,0]);box(m,l,s*2,1,0,3,11,3,hide);box(m,l,s*2,0,-1,3,2,5,rag);box(m,l,s*2,6,0,4,6,4,rag);
  m.bone(a,'body',[x,22,0],[s>0?10:34,0,s*7]);box(m,a,x,10,0,3,13,3,hide);box(m,a,x,18,0,4,6,5,rag);hand(m,a,x,8,0,hide);
  box(m,'head',s*1.9,26,-5.95,1,1,1,blood);
  for(let i=0;i<2;i++)tick('belly',s*2.1,11.5+i*3.6+s*.4,-7,i===1&&s===1);
  tick(a,x,16,-2,s<0);tick('body',s*3,16,4,true);
 });
 if(v===2){
  box(m,'body',5,19,1,8,9,8,sack);box(m,'body',6,21,1,7,5,10,hide);
  tick('body',6,24,-4,true);tick('body',4,20,-4,false);tick('body',8,21,-4,true);
  tick('body',6,23,6,true);
 }else if(v===3){
  box(m,'body',0,19,4,13,12,7,sack);
  for(const s of [-1,1])for(let i=0;i<3;i++)tick('body',s*5.6,20+i*4,0,i!==1);
  tick('head',-2,25,-6,true);
 }else {tick('belly',5,13,-5,true);tick('belly',-5,16,-5,true);tick('head',3,23,-5,true)}
 m.bone('hilt','body',[-3,21,3],[39,0,27]);
 box(m,'hilt',-3,20,3,2,5,1,steel);box(m,'hilt',-3,24,3,7,1,2,iron);
 box(m,'hilt',-3,25,3,2,6,2,hollow);box(m,'hilt',-3,25,3,3,3,3,steel);box(m,'hilt',-3,25.5,3,2,2,4,blood);box(m,'hilt',-3,31,3,3,1,3,steel);
 return m;
}

// ---- the game's files: bones with boxes, as the game's own models have them but in our coordinates
const n=v=>+v.toFixed(3);
const data=m=>({texture:[m.tw,m.th],bones:m.bones.map(b=>({name:b.name,...(b.parent?{parent:b.parent}:{}),pivot:b.pivot.map(n),...(b.rotation.some(Boolean)?{rotation:b.rotation.map(n)}:{}),
 boxes:b.cubes.map(c=>({from:c.from.map(n),size:c.size,uv:c.uv,...(c.rotation.some(Boolean)?{pivot:c.pivot.map(n),rotation:c.rotation.map(n)}:{})}))}))});
/** The measure of view/detail.py: the difference between neighbouring pixels on the fronts. */
function contrast(m){let s=0,k=0;for(const b of m.bones)for(const c of b.cubes){const[w,h,d]=c.size,X=c.uv[0]+d,Y=c.uv[1]+d;for(let y=Y;y<Y+h;y++)for(let x=X;x<X+w-1;x++){const p=(y*m.tw+x)*4,q=p+4;if(!m.tex[p+3])continue;s+=(Math.abs(m.tex[p]-m.tex[q])+Math.abs(m.tex[p+1]-m.tex[q+1])+Math.abs(m.tex[p+2]-m.tex[q+2]))/3;k++}}return s/k}
// The light around a flame, in coarse steps like everything else. It is added to what is behind it, so black is nothing.
{const N=48,px=new Uint8ClampedArray(N*N*4);for(let y=0;y<N;y++)for(let x=0;x<N;x++){const d=Math.hypot(x-(N-1)/2,y-(N-1)/2)/(N/2),q=Math.floor(Math.max(0,1-d)*14)/14,k=q**2.3*.62;px.set([255*k,168*k,78*k,255],(y*N+x)*4)}
 fs.mkdirSync(OUT+'textures/figure',{recursive:true});fs.writeFileSync(OUT+'textures/figure/halo.png',png(N,N,px))}
const sheets=process.argv[2];
export const FIGURES=[host,bearerA,bearerB,diggerA,diggerB,borrowedA,borrowedB].map(f=>f().pack());
for(const m of FIGURES){
 // The B looks weren't chosen. They stay here, beside the script.
 const kept=m.id.endsWith('_b'),B=new URL('../variant_b/',import.meta.url).pathname,shape=kept?B:OUT+'figure/',skin=kept?B:OUT+'textures/figure/';
 for(const d of [shape,skin])fs.mkdirSync(d,{recursive:true});
 fs.writeFileSync(`${shape}${m.id}.json`,JSON.stringify(data(m)));fs.writeFileSync(`${skin}${m.id}.png`,png(m.tw,m.th,m.tex));fs.writeFileSync(`${skin}${m.id}_glow.png`,png(m.tw,m.th,m.glow));
 console.log(m.id,'boxes',m.bones.flatMap(b=>b.cubes).length,'rows',m.used,'contrast',contrast(m).toFixed(1),'bounds',JSON.stringify(m.bounds()));
 if(sheets)m.sheet(`${sheets}/${m.id}.png`,[[180,6,{scale:9,cy:20}],[218,10,{scale:9,cy:20}],[270,6,{scale:9,cy:20}],[0,8,{scale:9,cy:20}],[205,4,{dark:1,bg:[14,15,20],scale:9,cy:20}]],360,460,5)}
