// Concept model: the pale woman with the scythe, a fast duelist. Draft only, nothing in the game.
// 16 units are one block. She faces -Z, +X is her right. The scythe hangs on its own bone under the root, so that it
// can change hands, be thrown or be left standing; grip_right and grip_left mark where it sits in a fist.
import fs from'node:fs';import{png}from'./lib.mjs';import{Model,sh,mix}from'./kit.mjs';

// ---------------------------------------------------------------- materials
const TEAL=[92,226,204],EMBER=[255,128,32],HOT=[255,226,150];
const grid=(w,h,r)=>[...Array(w*h)].map(()=>r());
const dim=(c,f)=>f=='down'?sh(c,.6):c;
/** Burnt thorn plate: a lit upper edge, slanting ribs, and cold light in a few of the splits. */
const plate=(split=.5)=>(f,w,h,r)=>{const g=grid(w,h,r),crack=new Set(),seam=w>2?1+Math.floor(r()*(w-2)):-9,lean=r()<.5?1:-1;
 if(f!='down'&&f!='up'&&h>2&&w>1&&r()<split){let x=Math.floor(r()*w),y=1+Math.floor(r()*(h-2));for(let n=2+r()*3;n>0&&y<h;n--,y++){crack.add(y*w+x);if(r()<.35)x=Math.max(0,Math.min(w-1,x+(r()<.5?-1:1)))}}
 return(x,y)=>{const i=y*w+x;if(crack.has(i))return[...sh(TEAL,.55+g[i]*.12),.85];
  const at=seam+Math.floor(y/3)*lean;let c=[54,44,45];if(x==at)c=[38,31,33];else if(x==at+1)c=[66,53,50];c=sh(c,.96+g[i]*.08);
  if(y==0&&h>1)c=mix(c,[112,92,82],.55);if(y==h-1&&h>2)c=sh(c,.7);return[...dim(c,f),0]}};
/** Thorns: black at the root of the box, a paler, scorched tip at the top. */
const thorn=(f,w,h,r)=>(x,y)=>{const k=h>1?y/(h-1):0;return[...dim(mix([112,96,90],[40,32,35],Math.min(1,k*1.6)),f),0]};
/** Grey linen wound aslant, with dark gaps in which something cold shows. */
const wrap=(glow=.22)=>(f,w,h,r)=>{const g=grid(w,h,r),o=Math.floor(r()*4);return(x,y)=>{const i=y*w+x,b=(y+Math.floor((x+o)/2))%4;
 if(b==0)return g[i]<glow?[...sh(TEAL,.6),.7]:[...sh([68,66,70],.96+g[i]*.08),0];
 const c=b==1?[114,110,108]:b==3?[90,86,88]:[103,98,98];return[...dim(sh(c,.95+g[i]*.1),f),0]}};
/** The funeral shroud: long folds, soot toward the hem, old dark stains. */
const shroud=(base,{soot=1,hem=0}={})=>(f,w,h,r)=>{const g=grid(w,h,r),col=[...Array(w)].map((_,i)=>[1.12,1,.82,.97][(i+1)%4]),
 torn=[...Array(w)].map(()=>1+Math.floor(r()*3)),sx=r()*w,sy=r()*h;return(x,y)=>{const i=y*w+x;let c=sh(base,col[x]*(.96+g[i]*.08));
 if(y==0)c=sh(c,1.1);if(soot&&y>h*.62)c=mix(c,[34,28,30],(y/h-.62)*1.8*soot);if(Math.hypot(x-sx,(y-sy)*.7)<1.6)c=mix(c,[82,36,34],.55);
 let lit=0;if(hem&&f!='up'&&f!='down'&&y>=h-torn[x]){lit=y==h-1&&g[i]>.8;c=lit?EMBER:sh([34,26,26],.95+g[i]*.1)}return[...dim(c,f),lit?.7:0]}};
/** Pale hair in long strands, a few of them deep shadow; it shines a little by itself. */
const hair=(glow=.1,tip=0)=>(f,w,h,r)=>{const g=grid(w,h,r),o=Math.floor(r()*4);
 return(x,y)=>{const i=y*w+x,k=[1.02,.97,1,.88][(x+o+(y>h/2?1:0))%4];let c=sh([202,220,228],k*(.97+g[i]*.06));if(k<.9)c=mix(c,[120,152,170],.25);if(tip)c=mix(c,[96,184,184],tip*(.5+y/h*.5));
  return[...dim(c,f),glow*(k>1?1.5:1)]}};
/** The grain of an old, crude shaft, with brown-red stains. */
const wood=(f,w,h,r)=>{const g=grid(w,h,r),col=[...Array(w)].map((_,i)=>i%2?.9:1.05),sy=r()*h;return(x,y)=>{const i=y*w+x;let c=sh([128,108,90],col[x]*(.94+g[i]*.12));
 if((y+x*3)%9==0)c=sh(c,.72);if(Math.abs(y-sy)<2.2)c=mix(c,[96,32,28],.65);return[...dim(c,f),0]}};
const cord=(f,w,h,r)=>(x,y)=>[...sh(y%2?[62,44,38]:[46,34,30],.96+r()*.08),0];
/** Black iron: mottled and rusty, with a ragged pale edge along one side of its flat faces. */
const iron=(edge=1)=>(f,w,h,r)=>{const g=grid(w,h,r);return(x,y)=>{const i=y*w+x;let c=sh([62,62,70],(x==0?1.3:.95)+g[i]*.12);if(g[i]>.93)c=[82,58,50];
 if((f=='east'||f=='west')&&edge){const at=f=='east'?w-1:0,u=Math.abs(x-at);const e=edge>0?u:w-1-u;if(e==0)c=g[i]>.2?[140,140,146]:[96,58,48];return[...dim(c,f),.16]}
 return[...dim(c,f),0]}};
const skin=(f,w,h,r)=>(x,y)=>[...dim(sh([208,206,200],.95+r()*.1),f),.06];
/** Rows of characters on the front face. */
const paint=(base,rows,key)=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);return f!='north'?b:(x,y)=>key[rows[y]?.[x]]||b(x,y)};
// The front face is read from her right (left of the picture) to her left.
const face=paint(skin,['hhhhhhh','hhsksss','ssssksk','dLLskkk','sdsskkk','ssmmskk','sssskss'],
 {h:[186,206,214,.1],k:[20,15,17,0],d:[128,116,122,0],L:[30,22,28,0],m:[92,78,90,0]});
const mask=paint(plate(.15),['kkkk','nkkn','oOek','keTk','kktk','kkkk'],
 {k:[24,18,20,0],n:[96,74,66,0],o:[...EMBER,.9],O:[...HOT,1],e:[...EMBER,1],T:[150,50,20,.6],t:[110,38,18,.5]});

// ---------------------------------------------------------------- rig
export function build(){
const m=new Model('scythe_woman',256,256,84);
const B=(n,p,v)=>m.bone(n,p,v),C=(b,f,s,mat,o)=>m.cube(b,f,s,mat,o);
/** A box centred on x and z. */
const box=(b,x,y,z,s,mat,o)=>C(b,[x-s[0]/2,y,z-s[2]/2],s,mat,o);
/** A thorn from a point, turned about that point. */
const spike=(b,x,y,z,len,rot,t=1,mat=thorn)=>C(b,[x-t/2,y,z-t/2],[t,len,t],mat,{rot,pivot:[x,y,z]});

/** A hooked thorn: a length, then a finer one that bends on from its tip. */
const hook=(b,x,y,z,len,[rx,,rz],bend,t=1)=>{spike(b,x,y,z,len,[rx,0,rz],t);const a=rx*Math.PI/180,c=rz*Math.PI/180,k=len-.4;
 spike(b,x-Math.sin(c)*Math.cos(a)*k,y+Math.cos(c)*Math.cos(a)*k,z+Math.sin(a)*k,Math.max(2,Math.round(len*.6)),[rx+bend[0],0,rz+bend[1]])};
B('root',null,[0,0,0]);B('hips','root',[0,21,0]);
box('hips',0,19,0,[7,4,5],plate(.3));box('hips',0,22,0,[8,2,6],cord);                                   // hips and a knotted belt
spike('hips',3.6,22,-1,4,[0,0,-62]);
B('waist','hips',[0,23,0]);
box('waist',0,23,0,[5,4,4],wrap(.45));box('waist',0,23,-2.1,[1,4,1],plate(.2));                             // wound tight, a thorn stem up the middle
B('chest','waist',[0,26.5,0]);
box('chest',0,26,0,[7,3,5],plate(.7));box('chest',0,28.5,0,[9,4,6],plate(.6));                              // the closed breast of briar plate
box('chest',0,28,-3,[3,4,1],plate(.9),{rot:[-6,0,0]});box('chest',0,27,3,[2,6,1],plate(.3));                   // keel and spine
box('chest',0,32,0,[7,2,5],shroud([128,122,122],{soot:0}));                                                    // shroud over the shoulders
box('chest',0,32.5,0,[4,3,4],wrap(.1));                                                                       // high wound collar
const cowl=shroud([146,138,134],{soot:0});
C('chest',[-5,30.6,-3.8],[6,2,1],cowl,{rot:[0,0,-16]});C('chest',[-.6,30.9,-3.9],[6,2,1],cowl,{rot:[0,0,20]});           // two folds of the cowl, crossing
C('chest',[1.6,26,-3.9],[2,6,1],cowl,{rot:[-3,0,6]});C('chest',[1,23.5,-3.7],[1,3,1],cowl,{rot:[0,0,-8]});              // its torn end down the breast
C('chest',[-4.6,28,-3.3],[3,1,1],thorn,{rot:[0,0,24]});C('chest',[-4.4,26.4,-2.9],[3,1,1],thorn,{rot:[0,0,30]});C('chest',[2.8,27,-2.9],[2,1,1],thorn,{rot:[0,0,-28]});  // ribs of briar
B('thorns_fine','chest',[0,31,3]);
for(const[x,y,l,rx,rz]of[[0,31,6,58,0],[0,28.5,5,74,0],[-2,32,5,42,30],[2.5,31,4,52,-34],[0,26,3,96,0]])spike('thorns_fine',x,y,2.8,l,[rx,0,rz]);
// left pauldron: a nest of thorns. right: only a low, smooth shell, for the arm that swings
B('pauldron_left','chest',[-5.5,32,0]);
C('pauldron_left',[-8,30.5,-3],[4,3,6],plate(.5),{rot:[0,0,18]});C('pauldron_left',[-9,29,-2.5],[3,2,5],plate(.3),{rot:[0,0,34]});
for(const[x,y,z,l,rx,rz]of[[-6,33,-1,6,-10,30],[-7.5,32,1,7,18,52],[-8,31,-1.5,4,-30,78]])hook('pauldron_left',x,y,z,l-1,[rx,0,rz],[8,-38]);
B('pauldron_right','chest',[5.5,32,0]);
C('pauldron_right',[4,30.5,-2.5],[3,3,5],plate(.3),{rot:[0,0,-20]});spike('pauldron_right',6.5,32,1,4,[20,0,-48]);

B('head','chest',[0,34,0]);
box('head',0,34.5,0,[7,7,6],face);
C('head',[-4,35.5,-3.6],[4,6,1],mask,{rot:[0,0,-4]});                                                       // the growth over her left half
C('head',[-4.2,36,-3],[1,6,5],plate(.2),{inflate:.1});C('head',[-4,41,-3],[4,1,5],plate(.3),{inflate:.15});
box('head',0,41,.5,[8,2,7],hair(.1));box('head',0,35,3.2,[7,7,2],hair(.08));                                   // cap and back
C('head',[3,36,-2],[1,6,5],hair(.08),{inflate:.2});C('head',[2.6,33,-3.4],[1,8,1],hair(.14),{rot:[0,0,4]});        // one loose lock by the whole cheek
C('head',[.2,40,-3.7],[4,2,1],hair(.12),{rot:[0,0,-12]});
B('growth_fine','head',[-3,41,0]);
for(const[x,y,z,l,rx,rz,t]of[[-3,40.5,-1,5,8,66,2],[-4,39,1,7,46,76,1],[-2,40.5,1.5,4,66,20,1],[-4,37.5,0,4,30,86,1],[-3.6,35.5,-2,3,-8,128,1]])t>1||l>4?hook('growth_fine',x,y,z,l-1,[rx,0,rz],[14,-30],t):spike('growth_fine',x,y,z,l,[rx,0,rz],t);

B('jaw','head',[0,35.5,1]);
box('jaw',0,33.6,-1,[5,2,4],skin);C('jaw',[-3,33.4,-3.3],[3,2,3],plate(.6));

// arms: hanging straight; every pose comes from the animations
for(const[side,s]of[['right',1],['left',-1]]){
 const x=5.5*s;
 B('arm_'+side,'chest',[x,31,0]);
 box('arm_'+side,x,25,0,[2,7,3],wrap(s<0?.3:.15));box('arm_'+side,x,28,0,[3,3,4],plate(.4));
 B('forearm_'+side,'arm_'+side,[x,24.5,0]);
 box('forearm_'+side,x,17,0,[2,8,2],wrap(.35));box('forearm_'+side,x+.2*s,18,.2,[3,5,3],plate(.55));
 spike('forearm_'+side,x+s,21,1,4,[58,0,-22*s]);
 B('hand_'+side,'forearm_'+side,[x,16.5,0]);
 box('hand_'+side,x,13.5,0,[2,3,3],plate(.3));
 B('fingers_'+side+'_fine','hand_'+side,[x,14,0]);
 for(const[z,l,rz]of[[-1.2,4,-8],[0,5,2],[1.2,4,12]])C('fingers_'+side+'_fine',[x-.5,14-l,z-.5],[1,l,1],thorn,{rot:[z*-9,0,rz*s],pivot:[x,14,z]});
 C('fingers_'+side+'_fine',[x-1.6*s-.5,13,-1.7],[1,3,1],thorn,{rot:[24,0,-20*s]});
 B('grip_'+side,'hand_'+side,[x,14.5,0]);
}
// legs
for(const[side,s]of[['right',1],['left',-1]]){
 const x=2.3*s;
 B('leg_'+side,'hips',[x,21,0]);
 box('leg_'+side,x,11,0,[3,10,3],wrap(.2));box('leg_'+side,x+.3*s,14,-.3,[4,6,4],plate(.45));
 B('shin_'+side,'leg_'+side,[x,11.5,0]);
 box('shin_'+side,x,2,0,[2,10,3],wrap(.3));box('shin_'+side,x,3,-.6,[3,7,3],plate(.55));box('shin_'+side,x,10,-1.6,[3,3,1],plate(.2),{rot:[-8,0,0]});
 spike('shin_'+side,x,11.5,-1.8,4,[-42,0,-10*s]);
 B('foot_'+side,'shin_'+side,[x,2,0]);
 box('foot_'+side,x,0,-1,[3,2,5],plate(.25));C('foot_'+side,[x-.5,0,-6],[1,1,3],thorn,{rot:[0,0,0]});spike('foot_'+side,x,1,1.6,3,[124,0,0]);
}
// the shroud: a long back fall in two halves of unequal length, a narrow front strip and two side rags
const chain=(name,parent,x,y,z,parts,mat)=>{let p=parent,top=y;parts.forEach(([w,h,d=1],i)=>{const n=name+'_'+(i+1);B(n,p,[x,top,z]);C(n,[x-w/2,top-h,z-d/2],[w,h,d],mat(i,parts.length));p=n;top-=h})};
const cloth=base=>(i,n)=>shroud(base,{hem:i==n-1,soot:i/(n-1)});
chain('shroud_right','chest',2.2,31,3.8,[[4,8],[5,8],[5,7],[4,6]],cloth([134,128,128]));
chain('shroud_left','chest',-2.2,31,3.9,[[4,8],[4,7],[3,6]],cloth([112,106,110]));
chain('tabard','hips',.3,22,-3.2,[[4,6],[4,6],[3,5]],cloth([138,130,126]));
chain('rag_right','hips',4.4,22,.5,[[3,7,1],[2,6,1]],cloth([100,94,98]));
chain('rag_left','hips',-4.4,22,.8,[[3,8,1],[3,7,1],[2,5,1]],cloth([90,84,90]));
// two tails of hair, six bones each, tied high at the back of the head, ending in torn blades of pale cloth and mist
for(const[side,s]of[['right',1],['left',-1]]){
 const x=3.6*s,y=40,z=2.5;let p='head',top=y;
 box('head',x,y-1.5,z,[2,3,3],cord);spike('head',x+.6*s,y,z,4,[30,0,-50*s]);
 [[3,7,2],[4,7,1],[5,7,1],[4,7,1],[3,7,1],[2,6,1]].forEach(([w,h,d],i)=>{const n=`tail_${side}_${i+1}`;B(n,p,[x,top,z]);
  C(n,[x-w/2,top-h-1,z-d/2],[w,h+2,d],hair(.1+i*.035,Math.max(0,i-3)*.3));
  if(i>0&&i<5)C(n,[x+(w/2)*s*(i%2?1:-1)-.5,top-h-4,z-.4+(i%2?.5:-.5)],[1,h,1],hair(.16,Math.max(0,i-2)*.2),{rot:[0,0,(i%2?6:-6)*s],pivot:[x,top,z]});
  p=n;top-=h});
 const n=`tail_${side}_blade`;B(n,p,[x,top,z]);
 C(n,[x-1.5,top-6,z-.5],[3,6,1],hair(.4,.75));C(n,[x-.5,top-11,z-.5],[1,6,1],hair(.6,1));C(n,[x+1*s-.5,top-9,z-.5],[1,6,1],hair(.5,.9),{rot:[0,0,26*s],pivot:[x,top-3,z]});
}
// the scythe, built upright around its lower grip
const gx=11,gy=17,gz=-1;
B('scythe','root',[gx,gy,gz]);
const sc=(f,s,mat,o={})=>C('scythe',[gx+f[0],gy+f[1],gz+f[2]],s,mat,{...o,pivot:o.pivot&&[gx+o.pivot[0],gy+o.pivot[1],gz+o.pivot[2]]});
// a crooked bough: each length leans its own way
sc([-1,-15,-1],[2,13,2],wood,{rot:[-3,0,2]});sc([-1,-3,-1],[2,12,2],wood);sc([-1,8,-.7],[2,12,2],wood,{rot:[3,0,-2]});
sc([-1,19,-.4],[2,12,2],wood,{rot:[-2,0,1]});sc([-1,30,-.8],[2,8,2],wood,{rot:[2,0,0]});
sc([-1.5,-2,-1.5],[3,5,3],cord);sc([-1.5,13,-1.2],[3,4,3],cord);sc([-.5,5,.6],[1,1,3],wood,{rot:[18,0,0]});            // two grips and a peg
sc([-1.5,34,-1.5],[3,4,3],iron(0));sc([-1.5,31,-1.3],[3,2,3],cord);
sc([-.5,-21,-.5],[1,6,1],iron(0));sc([-1,-16,-1],[2,2,2],iron(0));                                              // butt spike
// the head: a long jaw of black iron that bends down to a hook, toothed on the inside
const blade=[[36.5,-1,7],[38,-7,7],[37.5,-13,6],[35,-18,5],[30.5,-22,4],[24,-23.5,2]];
for(let i=1;i<blade.length;i++){const[y0,z0,wd]=blade[i-1],[y1,z1]=blade[i],dy=y1-y0,dz=z1-z0,len=Math.round(Math.hypot(dy,dz))+1,a=Math.atan2(dz,dy)*180/Math.PI,my=(y0+y1)/2,mz=(z0+z1)/2;
 // turned so that its height runs along the curve; its depth then lies across it, the edge on the inner side
 sc([-.5,my-len/2,mz-wd/2],[1,len,wd],iron(i%2?1:1),{rot:[a,0,0],pivot:[0,my,mz]});}
for(const[i,f,l]of[[1,.45,4],[2,.25,3],[2,.8,4],[3,.5,3],[4,.4,3]]){const[y0,z0,w0]=blade[i-1],[y1,z1]=blade[i],d=Math.hypot(y1-y0,z1-z0),uy=(y1-y0)/d,uz=(z1-z0)/d;
 let ny=-uz,nz=uy;if(ny*(24-y0)+nz*(-8-z0)<0){ny=-ny;nz=-nz}const y=y0+(y1-y0)*f+ny*(w0/2-1),z=z0+(z1-z0)*f+nz*(w0/2-1),a=Math.atan2(nz+uz*.6,ny+uy*.6)*180/Math.PI;
 sc([-.5,y,z-.5],[1,l,1],iron(0),{rot:[a,0,0],pivot:[0,y,z]});}
sc([-.5,37,.5],[1,3,6],iron(1),{rot:[-24,0,0],pivot:[0,38,1]});sc([-.5,35,5],[1,2,4],iron(0),{rot:[34,0,0],pivot:[0,37,5]});   // back hook
sc([-.5,39,-6],[1,3,2],iron(0),{rot:[24,0,0],pivot:[0,39,-5]});sc([-.5,38.5,-12],[1,3,1],iron(0),{rot:[-6,0,0],pivot:[0,39,-12]});
B('scythe_rag_fine','scythe',[gx,gy+32,gz]);
sc([.6,24,-.5],[1,8,2],shroud([96,52,46],{soot:1,hem:1}));m.bones.at(-1);
{const c=m.bones.find(b=>b.name=='scythe'),r=c.cubes.pop(),b=m.bones.find(b=>b.name=='scythe_rag_fine');r.name=b.name;b.cubes.push(r)}
m.pack();anims(m);return m}

// ---------------------------------------------------------------- posing
const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0),
 len=a=>Math.hypot(...a),unit=a=>mul(a,1/(len(a)||1)),cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],perp=(v,axis)=>unit(sub(v,mul(axis,dot(v,axis))));
/** Rotation from two of its columns: where the bone's own up and back should point. */
const basis=(y,back)=>{const Y=unit(y),Z=perp(back,Y),X=cross(Y,Z);return[X,Y,Z]};          // columns
function poser(m){
 const bone=n=>m.bones.find(b=>b.name==n),P={};m.pose=P;
 const rotOf=n=>{const M=m.matrix(bone(n));return[0,1,2].map(j=>[M[j],M[4+j],M[8+j]])};
 const at=(n,p)=>{const M=m.matrix(bone(n));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 const set=(n,k,v)=>{(P[n]??={})[k]=v};
 /** Turns a bone so that its world rotation becomes the given columns. */
 const orient=(n,cols)=>{const R=rotOf(bone(n).parent),L=cols.map(c=>R.map(a=>dot(a,c)));   // L[j][i]
  const y=Math.asin(Math.max(-1,Math.min(1,-L[0][2]))),x=Math.atan2(L[1][2],L[2][2]),z=Math.atan2(L[0][1],L[0][0]),D=180/Math.PI;set(n,'r',[x*D,y*D,z*D])};
 const aim=(n,dir,back=[0,0,1])=>orient(n,basis(mul(dir,-1),back));                 // the bone hangs along dir
 /** Two bones reaching for a point; knee or elbow goes toward pole. */
 const reach=(up,low,end,target,pole,flip)=>{const s=at(bone(up).parent,bone(up).pivot),a=len(sub(bone(low).pivot,bone(up).pivot)),b=len(sub(bone(end).pivot,bone(low).pivot));
  let d=sub(target,s),l=Math.min(a+b-.05,Math.max(Math.abs(a-b)+.05,len(d)));d=unit(d);const k=(a*a-b*b+l*l)/(2*l),h=Math.sqrt(Math.max(0,a*a-k*k)),q=perp(pole,d),
   e=add(s,add(mul(d,k),mul(q,h))),t=add(s,mul(d,l)),back=mul(q,flip);aim(up,unit(sub(e,s)),back);aim(low,unit(sub(t,e)),back);return unit(sub(t,e))};
 /** A chain: every segment gets a wished direction; it slides along the ground instead of going through it. */
 const drape=(names,dirs,back=[0,0,1],floor=.6)=>{names.forEach((n,i)=>{const b=bone(n),kid=bone(names[i+1]),l=kid?len(sub(kid.pivot,b.pivot)):Math.max(...b.cubes.map(c=>b.pivot[1]-c.from[1]));
  let d=unit(typeof dirs=='function'?dirs(i):dirs[i]??dirs.at(-1));const p=at(b.parent,b.pivot);
  if(p[1]+d[1]*l<floor){const dy=Math.max(-1,Math.min(.9,(floor-p[1])/l)),flat=unit([d[0],0,d[2]||.01]);d=add(mul(flat,Math.sqrt(1-dy*dy)),[0,dy,0])}
  aim(n,d,back)})};
 return{P,set,aim,orient,reach,drape,at,bone,rotOf}}

const seq=(p,n)=>[...Array(n)].map((_,i)=>p+'_'+(i+1));
const tail=s=>[...seq('tail_'+s,6),'tail_'+s+'_blade'];
/** Poses the whole body from a description. Angles of spine and head are plain bone rotations. */
function pose(m,d){const R=poser(m),{set,reach,drape,at,bone,aim,orient}=R;
 set('hips','p',d.hips);set('hips','r',d.hipsR);set('waist','r',d.waist);set('chest','r',d.chest);set('head','r',d.head);set('jaw','r',d.jaw||[0,0,0]);
 for(const s of['right','left']){const f=d.feet[s];reach('leg_'+s,'shin_'+s,'foot_'+s,f.at,f.pole||[s=='right'?.15:-.15,0,-1],-1);
  const a=(f.pitch||0)*Math.PI/180,yw=(f.yaw||0)*Math.PI/180,fw=[-Math.sin(yw),0,-Math.cos(yw)];
  orient('foot_'+s,basis([fw[0]*Math.sin(a),Math.cos(a),fw[2]*Math.sin(a)],[-fw[0]*Math.cos(a),Math.sin(a),-fw[2]*Math.cos(a)]))}
 // the scythe: where the lower grip is, where the shaft runs, where the blade points
 const u=unit(d.scythe.up),fwd=perp(d.scythe.blade,u),Z=mul(fwd,-1),g=d.scythe.at;
 set('scythe','p',sub(g,bone('scythe').pivot));orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){const h=d.hands[s],sx=s=='right'?1:-1,pole=h.pole||[sx*.7,-.2,1];
  if(h.grip!==undefined){const G=add(g,mul(u,h.grip));let fore=unit(sub(G,at('chest',bone('arm_'+s).pivot))),cols;
   for(let i=0;i<3;i++){cols=basis(perp(mul(fore,-1),u),u);const wrist=add(G,mul(cols[1],2.2));fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,wrist,pole,1)}
   orient('hand_'+s,cols);set('fingers_'+s+'_fine','r',[0,0,-sx*62])}
  else{const fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,h.at,pole,1);aim('hand_'+s,h.dir||fore,pole);set('fingers_'+s+'_fine','r',h.curl||[0,0,-sx*10])}}
 for(const s of['right','left'])drape(tail(s),d.tails[s],d.tails.face||[0,.2,1]);
 for(const[n,c,k]of[['shroud_right',4,'sr'],['shroud_left',3,'sl']])drape(seq(n,c),d.cloth[k]);
 drape(seq('tabard',3),d.cloth.tab,[0,0,1]);drape(seq('rag_right',2),d.cloth.rr);drape(seq('rag_left',3),d.cloth.rl);
 drape(['scythe_rag_fine'],d.cloth.flag||[[0,-1,0]],[0,0,1]);
 const out=m.pose;m.pose=null;return out}

const S=Math.sin,TAU=Math.PI*2;
/** Waiting, the shaft over her right shoulder. p runs 0..1 through one breath. */
const idle=p=>{const a=p*TAU,b=S(a),w=(i,k=1,o=0)=>S(a-i*.8+o)*k;
 return{hips:[-.6,-.5+b*.25,0],hipsR:[0,-14,3],waist:[3+b*.6,4,-3],chest:[-3-b*1.6,12,-2],head:[9+b,-12+S(a+1)*3,-10+S(a)*2],jaw:[2+S(a*2)*1,0,0],
  feet:{right:{at:[3.6,2,1.6],yaw:-20},left:{at:[-2.6,2,-4],yaw:14,pole:[-.3,0,-1]}},
  scythe:{at:[7.4,25.5+b*.3,-7.6],up:[.14,.72,.68],blade:[.72,.5,-.5]},
  hands:{right:{grip:0,pole:[1,-.7,.3]},left:{at:[-8.6,18+b*.4,-2+S(a+.6)*.5],pole:[-.8,0,1],curl:[0,0,14+S(a+1)*7]}},
  tails:{face:[0,.1,1],
   right:i=>[[.8,.15,.5],[.55,-.7,.6],[.25,-1,.45],[.18+w(i,.12),-1,.35+w(i,.1,1.4)],[.3+w(i,.2),-.9,.55+w(i,.16,1.4)],[.55+w(i,.3),-.5,.7+w(i,.2,1.4)],[.8+w(i,.4),.15+w(i,.3,2),.6]][i],
   left:i=>[[-.8,.25,.55],[-.75,-.55,.6],[-.45,-.9,.55],[-.3+w(i,.12,2),-1,.55+w(i,.12)],[-.35+w(i,.2,2),-.85,.75+w(i,.16)],[-.6+w(i,.3,2),-.45,.85],[-.9+w(i,.35,2),.25+w(i,.3),.6]][i]},
  cloth:{sr:i=>[[.06,-1,.18],[.1,-1,.3+w(i,.07)],[.16+w(i,.05),-1,.45+w(i,.12)],[.24+w(i,.08),-.8,.8+w(i,.18)]][i],
   sl:i=>[[-.1,-1,.2],[-.18,-1,.34+w(i,.08,1)],[-.36+w(i,.1,1),-.85,.6+w(i,.16,1)]][i],
   tab:i=>[[0,-1,-.22],[0,-1,-.1+w(i,.06)],[w(i,.05),-1,.02+w(i,.1)]][i],
   rr:i=>[[.34,-1,.05],[.3+w(i,.08),-1,.12]][i],rl:i=>[[-.36,-1,.05],[-.4+w(i,.07),-1,.14],[-.5+w(i,.14),-1,.3]][i],flag:[[w(0,.12),-1,.25]]}}};
/** The wide swing: a long step, both hands on the shaft, the blade coming round low in front. Her tails are thrown the other way. */
const swing={hips:[0,-4.5,-2],hipsR:[0,26,-4],waist:[-8,14,3],chest:[-12,22,6],head:[9,-44,-6],jaw:[10,0,0],
 feet:{right:{at:[6.5,2,7],yaw:-60,pitch:14},left:{at:[-6,2,-8.5],yaw:32,pole:[-.45,0,-1]}},
 scythe:{at:[-3.5,23,-9.5],up:[-.93,.02,-.36],blade:[.3,-.16,-.94]},
 hands:{left:{grip:13,pole:[-1,-.6,.5]},right:{grip:-2,pole:[.6,-1,-.1]}},
 tails:{face:[0,.6,1],
  right:i=>[[1,.45,.25],[1,.2,.15],[.95,-.05,.1],[.9,-.25,-.15],[.75,-.3,-.45],[.5,-.2,-.8],[.2,.1,-1]][i],
  left:i=>[[.2,.7,.75],[.55,.35,.8],[.8,.05,.6],[.9,-.2,.4],[.95,-.35,.15],[.9,-.45,-.2],[.7,-.4,-.55]][i]},
 cloth:{sr:[[.3,-1,.3],[.6,-.7,.4],[.85,-.4,.3],[.95,-.15,.05]],sl:[[.1,-1,.5],[.45,-.6,.65],[.8,-.3,.5]],tab:[[.2,-1,-.1],[.45,-.9,.05],[.7,-.6,.15]],
  rr:[[.7,-.75,.1],[.9,-.45,.1]],rl:[[.1,-1,.35],[.4,-.85,.4],[.7,-.6,.35]],flag:[[.6,-.3,.7]]}};
/** Low on the ground after a strike: sunk into a long side step, the free hand down, the scythe in the other hand, laid out behind. */
const low={hips:[0,-12.5,0],hipsR:[3,-12,-3],waist:[-12,-4,3],chest:[-16,-6,4],head:[26,16,-8],jaw:[4,0,0],
 feet:{right:{at:[13,2,4],yaw:-75,pole:[.6,.8,-.4]},left:{at:[-4.5,2,-6],yaw:22,pole:[-.5,.4,-1]}},
 scythe:{at:[-9.5,8.5,1],up:[-.82,-.1,.56],blade:[-.45,-.12,-.89]},
 hands:{left:{grip:0,pole:[-.5,.8,.6]},right:{at:[10,4,-9],dir:[.25,-.75,-.6],pole:[1,.6,.2],curl:[-20,0,8]}},
 tails:{face:[0,1,.3],
  right:i=>[[.75,.6,.4],[.9,.15,.4],[.8,-.45,.4],[.7,-.7,.2],[.75,-.5,-.25],[.55,-.3,-.75],[.2,-.2,-1]][i],
  left:i=>[[-.45,.85,.35],[-.5,.45,.75],[-.45,-.15,.9],[-.3,-.6,.75],[-.1,-.5,.85],[.25,-.25,.95],[.55,.1,.8]][i]},
 cloth:{sr:[[.2,-.8,.6],[.35,-.6,.75],[.45,-.4,.8],[.4,-.2,.9]],sl:[[-.2,-.8,.6],[-.3,-.5,.8],[-.3,-.2,.9]],tab:[[0,-1,-.45],[-.1,-.7,-.7],[-.2,-.3,-.9]],
  rr:[[.6,-.8,.2],[.8,-.4,.3]],rl:[[-.5,-.8,.3],[-.7,-.4,.5],[-.8,-.2,.5]],flag:[[0,-1,.3]]}};

function keys(m,frames,length,loop){const k={};let prev={};
 for(const[t,d]of frames){const P=pose(m,d);for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){const last=prev[b+c];
   const w=c=='r'&&last?v.map((a,i)=>a-360*Math.round((a-last[i])/360)):v;prev[b+c]=w;((k[b]??={})[c]??=[]).push([+t.toFixed(4),w.map(x=>+x.toFixed(2))])}}
 return{length,loop,keys:k}}
function anims(m){m.anims={idle:keys(m,[...Array(13)].map((_,i)=>[4*i/12,idle(i/12)]),4,'loop'),
 pose_swing:keys(m,[[0,swing]],1,'hold'),pose_low:keys(m,[[0,low]],1,'hold')}}

export function write(m){const dir=new URL('../drafts/new_bosses/scythe_woman/',import.meta.url);fs.mkdirSync(dir,{recursive:true});
 const f=(n,d)=>fs.writeFileSync(new URL(n,dir),d);f('scythe_woman.bbmodel',JSON.stringify(m.bbmodel()));f('scythe_woman.geo.json',JSON.stringify(m.geo()));
 f('scythe_woman.animation.json',JSON.stringify(m.gecko()));f('scythe_woman.png',png(m.tw,m.th,m.tex));f('scythe_woman_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used)}
