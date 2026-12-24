// Concept model: the pale woman with the scythe, a fast duelist. Draft only, nothing in the game.
// 16 units are one block. She faces -Z, +X is her right. The scythe hangs on its own bone under the root, so that it
// can change hands, be thrown or be left standing; grip_right and grip_left mark where it sits in a fist.
import fs from'node:fs';import{png}from'./lib.mjs';import{Model,sh,mix}from'./kit.mjs';

// ---------------------------------------------------------------- materials
const TEAL=[92,226,204],EMBER=[255,128,32],HOT=[255,226,150];
const grid=(w,h,r)=>[...Array(w*h)].map(()=>r());
const dim=(c,f)=>f=='down'?sh(c,.6):c;
/** Burnt thorn plate: a lit upper edge, slanting ribs, and cold light in a few of the splits. */
const plate=()=>(f,w,h,r)=>{const seam=w>3?1+Math.floor(r()*(w-2)):-9;
 return(x,y)=>{let c=[50,41,43];if(x==seam)c=[37,30,33];if(y==0&&h>1)c=[92,76,70];else if(y==h-1&&h>2)c=[33,27,30];return[...dim(sh(c,.97+r()*.06),f),0]}};
/** Thorns: black at the root of the box, a paler, scorched tip at the top. */
const tip=(f,w,h,r)=>(x,y)=>[...dim(mix([118,102,94],[48,38,41],h>1?y/(h-1):0),f),0];
const thorn=(f,w,h,r)=>(x,y)=>{const k=h>1?y/(h-1):0;return[...dim(mix([112,96,90],[40,32,35],Math.min(1,k*1.6)),f),0]};
/** Grey linen wound aslant, with dark gaps in which something cold shows. */
const wrap=()=>(f,w,h,r)=>{const o=Math.floor(r()*4);return(x,y)=>{const b=(y+Math.floor((x+o)/2))%4,c=b==0?[46,43,47]:b==1?[88,82,82]:[70,66,69];return[...dim(sh(c,.96+r()*.08),f),0]}};
/** The cold light from inside: only at the throat, the ribs and one knee. */
const cold=()=>(x,y)=>[...sh(TEAL,y?.7:.95),.9];
/** The funeral shroud: long folds, soot toward the hem, old dark stains. */
const shroud=(base,{soot=1,hem=0}={})=>(f,w,h,r)=>{const g=grid(w,h,r),col=[...Array(w)].map((_,i)=>[1.1,1,.82,.95][(i+1)%4]),
 torn=[...Array(w)].map(()=>1+Math.floor(r()*3)),sx=r()*w,sy=r()*h;return(x,y)=>{const i=y*w+x;let c=sh(base,col[x]*(.96+g[i]*.08));
 if(y==0)c=sh(c,1.1);if(soot&&y>h*.62)c=mix(c,[34,28,30],(y/h-.62)*1.8*soot);if(Math.hypot(x-sx,(y-sy)*.7)<1.6)c=mix(c,[82,36,34],.55);
 let lit=0;if(hem&&f!='up'&&f!='down'&&y>=h-torn[x]){lit=y==h-1&&g[i]>.93;c=lit?EMBER:sh([34,26,26],.95+g[i]*.1)}return[...dim(c,f),lit?.7:0]}};
/** Pale hair in long strands, a few of them deep shadow; it shines a little by itself. */
const hair=(glow=.1,tip=0)=>(f,w,h,r)=>{const g=grid(w,h,r),o=Math.floor(r()*4);
 return(x,y)=>{const i=y*w+x,k=[1.02,.97,1,.88][(x+o+(y>h/2?1:0))%4];let c=sh([202,220,228],k*(.97+g[i]*.06));if(k<.9)c=mix(c,[120,152,170],.25);if(tip)c=mix(c,[96,184,184],tip*(.5+y/h*.5));
  return[...dim(c,f),glow*(k>1?1.5:1)]}};
/** The grain of an old, crude shaft, with brown-red stains. */
const wood=(f,w,h,r)=>{const g=grid(w,h,r),col=[...Array(w)].map((_,i)=>i%2?.9:1.05),sy=r()*h;return(x,y)=>{const i=y*w+x;let c=sh([148,122,98],col[x]*(.94+g[i]*.12));
 if((y+x*3)%9==0)c=sh(c,.72);if(Math.abs(y-sy)<2.2)c=mix(c,[96,32,28],.65);return[...dim(c,f),0]}};
const cord=(f,w,h,r)=>(x,y)=>[...sh(y%2?[62,44,38]:[46,34,30],.96+r()*.08),0];
/** Black iron: mottled and rusty, with a ragged pale edge along one side of its flat faces. */
const iron=(edge=1)=>(f,w,h,r)=>{const g=grid(w,h,r);return(x,y)=>{const i=y*w+x;let c=sh([62,62,70],(x==0?1.3:.95)+g[i]*.12);if(g[i]>.93)c=[82,58,50];
 if((f=='east'||f=='west')&&edge){const at=f=='east'?w-1:0,u=Math.abs(x-at);const e=edge>0?u:w-1-u;if(e==0)c=g[i]>.15?[158,186,200]:[110,76,66];return[...dim(c,f),g[i]>.15?.42:0]}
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
box('hips',0,19.5,0,[5,3,4],plate());box('hips',0,22,0,[6,1,5],cord);
B('waist','hips',[0,23,0]);
box('waist',0,22.5,0,[3,5,3],wrap());                                                                      // wound narrow
B('chest','waist',[0,26.5,0]);
box('chest',0,26.5,0,[5,3,4],plate());box('chest',0,29,0,[7,3,5],plate());                                 // the closed breast of burnt plate
box('chest',0,27,2.4,[1,6,1],plate());
box('chest',0,31.5,0,[8,2,4],shroud([104,94,96],{soot:0}));                                                 // the shroud over the shoulders
box('chest',0,32.5,0,[3,3,3],wrap());                                                                      // high wound collar
C('chest',[-4,30.4,-3.2],[5,2,1],shroud([112,102,102],{soot:0}),{rot:[0,0,-18]});C('chest',[-1,30.6,-3.3],[5,2,1],shroud([96,88,92],{soot:0}),{rot:[0,0,22]});
C('chest',[-.5,32.6,-2.4],[1,2,1],cold);C('chest',[.8,28.3,-2.9],[2,1,1],cold,{inflate:-.2});C('chest',[1.1,26.9,-2.5],[2,1,1],cold,{inflate:-.2});   // throat, ribs
/** A long thorn in two pieces: it leaves thick, bends, and runs out thin. */
const curl=(b,x,y,z,[l1,l2],[rx,,rz],[bx,,bz])=>{C(b,[x-1,y,z-1],[2,l1,2],thorn,{rot:[rx,0,rz],pivot:[x,y,z],inflate:.1});
 const a=rx*Math.PI/180,c=rz*Math.PI/180,k=l1-.7,q=[x-Math.sin(c)*Math.cos(a)*k,y+Math.cos(c)*Math.cos(a)*k,z+Math.sin(a)*k];
 C(b,[q[0]-.5,q[1],q[2]-.5],[1,l2,1],tip,{rot:[rx+bx,0,rz+bz],pivot:q,inflate:-.15})};
// the growth: from the black half of her face, over the left shoulder and down that arm. The right side stays smooth
C('chest',[-3.6,31.5,-1.5],[2,4,2],plate(),{rot:[0,0,28]});
B('pauldron_left','chest',[-4.5,32,0]);
C('pauldron_left',[-7,30.5,-2.5],[4,3,5],plate(),{rot:[0,0,20]});
curl('pauldron_left',-5.5,32.5,.5,[9,7],[14,0,42],[14,0,-40]);curl('pauldron_left',-6.8,31.5,1,[8,7],[30,0,72],[10,0,-44]);curl('pauldron_left',-4.5,32.5,2,[6,5],[52,0,16],[30,0,-18]);
B('pauldron_right','chest',[4.5,32,0]);
C('pauldron_right',[3,30.5,-2],[3,3,4],plate(),{rot:[0,0,-22]});

B('head','chest',[0,34,0]);
box('head',0,34.5,0,[7,7,6],face);
C('head',[-4,35.5,-3.6],[4,6,1],mask,{rot:[0,0,-4]});
C('head',[-4.2,36,-3],[1,6,5],plate(),{inflate:.1});C('head',[-4,41,-3],[4,1,5],plate(),{inflate:.15});
box('head',0,41,.5,[8,2,7],hair(.1));box('head',0,35,3.2,[7,7,2],hair(.08));
C('head',[3,36,-2],[1,6,5],hair(.08),{inflate:.2});C('head',[2.6,31,-3.4],[1,10,1],hair(.16),{rot:[0,0,3]});
C('head',[.2,40,-3.7],[4,2,1],hair(.12),{rot:[0,0,-12]});
B('growth_fine','head',[-3,41,0]);
curl('growth_fine',-3,40.5,0,[5,4],[6,0,58],[10,0,-46]);curl('growth_fine',-3.5,38.5,1,[5,4],[40,0,78],[14,0,-36]);
B('jaw','head',[0,35.5,1]);
box('jaw',0,33.6,-1,[5,2,4],skin);C('jaw',[-3,33.4,-3.3],[3,2,3],plate());

for(const[side,s]of[['right',1],['left',-1]]){
 const x=4.8*s;
 B('arm_'+side,'chest',[x,31,0]);
 box('arm_'+side,x,24.5,0,[2,7,2],wrap());box('arm_'+side,x,28.5,0,[3,3,3],plate());
 B('forearm_'+side,'arm_'+side,[x,24.5,0]);
 box('forearm_'+side,x,16.5,0,[2,8,2],wrap());box('forearm_'+side,x+.2*s,18,.2,[3,5,3],plate());
 if(s<0){curl('arm_left',x-.8,27,.5,[6,5],[24,0,64],[14,0,-40]);curl('forearm_left',x-.8,22.5,.5,[7,5],[34,0,72],[10,0,-44]);curl('forearm_left',x-.6,19.5,.8,[4,3],[52,0,84],[8,0,-40])}
 B('hand_'+side,'forearm_'+side,[x,16.5,0]);
 box('hand_'+side,x,13.5,0,[2,3,3],plate());
 B('fingers_'+side+'_fine','hand_'+side,[x,14,0]);
 for(const[z,l,rz]of[[-1.2,4,-8],[0,5,2],[1.2,4,12]])C('fingers_'+side+'_fine',[x-.5,14-l,z-.5],[1,l,1],thorn,{rot:[z*-9,0,rz*s],pivot:[x,14,z]});
 C('fingers_'+side+'_fine',[x-1.6*s-.5,13,-1.7],[1,3,1],thorn,{rot:[24,0,-20*s]});
 B('grip_'+side,'hand_'+side,[x,14.5,0]);
}
// everything above the hips stands two higher, on longer legs
for(const b of m.bones)if(b.name!='root'){b.pivot=[b.pivot[0],b.pivot[1]+2,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+2,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+2,c.pivot[2]]}}
for(const[side,s]of[['right',1],['left',-1]]){
 const x=2*s;
 B('leg_'+side,'hips',[x,23,0]);
 box('leg_'+side,x,12,0,[2,11,2],wrap());box('leg_'+side,x+.2*s,15,-.2,[3,7,3],plate());
 B('shin_'+side,'leg_'+side,[x,12.5,0]);
 box('shin_'+side,x,2,0,[2,11,2],wrap());box('shin_'+side,x,3,-.5,[3,8,3],plate());box('shin_'+side,x,11,-1.2,[3,3,1],plate(),{rot:[-8,0,0]});
 if(s>0)C('shin_right',[x-.5,11.5,-2.3],[1,2,1],cold);
 B('foot_'+side,'shin_'+side,[x,2,0]);
 box('foot_'+side,x,0,-1,[3,2,5],plate());C('foot_'+side,[x-.5,0,-5.5],[1,1,3],thorn);
}
// long torn coat tails from the hips, a short narrow strip in front: her legs show between them
const chain=(name,parent,x,y,z,parts,base)=>{let p=parent,top=y;parts.forEach(([w,h],i)=>{const n=name+'_'+(i+1),end=i==parts.length-1;B(n,p,[x,top,z]);
 C(n,[x-w/2,top-h-.7,z-.5],[w,h+1,1],shroud(base,{hem:end,soot:i/(parts.length-1)}),{inflate:i%2?-.08:0});
 if(i>1)C(n,[x+(x<0?-w/2:w/2-1),top-h-(end?5:3),z-.6],[1,end?6:4,1],shroud(base,{soot:1}),{inflate:-.15});
 p=n;top-=h})};
chain('shroud_right','hips',2,24,2.6,[[5,7],[5,7],[4,7],[2,5]],[92,82,86]);
chain('shroud_left','hips',-2,24,2.8,[[5,7],[4,6],[4,6],[2,5]],[80,72,78]);
chain('tabard','hips',0,23,-2.7,[[3,6],[2,5]],[112,100,100]);
chain('rag_right','hips',3.4,24,.6,[[3,7],[3,6],[2,6]],[100,88,90]);
chain('rag_left','hips',-3.4,24,.8,[[3,7],[2,7],[1,6]],[72,66,72]);
// two tails of hair: full at the head, one piece lapping over the next, running out in thin strands of unequal length
for(const[side,s]of[['right',1],['left',-1]]){
 const x=3.6*s,y=42,z=2.5;let p='head',top=y;
 box('head',x,y-1.5,z,[2,3,3],cord);
 const bone=(i,h)=>{const n=`tail_${side}_${i}`;B(n,p,[x,top,z]);p=n;top-=h;return[n,top+h]};
 [[5,6,3],[5,7,2],[4,7,2],[4,7,2]].forEach(([w,h,d],i)=>{const[n,t]=bone(i+1,h);
  C(n,[x-w/2,t-h-2,z-d/2],[w,h+(i?4:3),d],hair(.1+i*.02),{inflate:i%2?-.12:.05});
  if(i==1||i==2)C(n,[x+(i==1?1:-2)*s-.5,t-h-4,z-d/2-.4],[1,h+3,1],hair(.18),{rot:[0,0,(i==1?3:-3)*s],pivot:[x,t,z]})});
 // [across, deep, spread, length on each of the last three bones]
 const strands=[[-2,0,-5,[5]],[-1,.4,-2,[7,4]],[0,-.3,0,[7,7,6]],[1,.3,2,[7,7,3]],[2,-.1,5,[7,5]],[0,.8,1,[4]]];
 [7,7,6].forEach((h,j)=>{const[n,t]=j<2?bone(5+j,h):(()=>{const n=`tail_${side}_tip`;B(n,p,[x,top,z]);return[n,top]})();
  for(const[dx,dz,spread,l]of strands)if(l[j])C(n,[x+dx*s-.5,t-l[j]-1,z+dz-.5],[1,l[j]+2,1],hair(.2+j*.17,j*.45),{rot:[0,0,spread*s*(1+j*.4)],pivot:[x+dx*s,t,z],inflate:-.06-j*.11})});
}
// the scythe, built upright around its lower grip
const gx=11,gy=19,gz=-1;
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
const tail=s=>[...seq('tail_'+s,6),'tail_'+s+'_tip'];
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
 for(const[n,k]of[['shroud_right','sr'],['shroud_left','sl']])drape(seq(n,4),d.cloth[k]);
 drape(seq('tabard',2),d.cloth.tab,[0,0,1]);drape(seq('rag_right',3),d.cloth.rr);drape(seq('rag_left',3),d.cloth.rl);
 drape(['scythe_rag_fine'],d.cloth.flag||[[0,-1,0]],[0,0,1]);
 const out=m.pose;m.pose=null;return out}

const S=Math.sin,TAU=Math.PI*2;
/** Waiting, the shaft over her right shoulder. p runs 0..1 through one slow breath; the hair drifts as if under water. */
const idle=p=>{const a=p*TAU,b=S(a),w=(i,k=1,o=0)=>S(a-i*.85+o)*k;
 return{hips:[-.6,-.5+b*.25,0],hipsR:[0,-14,3],waist:[3+b*.6,4,-3],chest:[-3-b*1.6,12,-2],head:[9+b,-12+S(a+1)*3,-10+S(a)*2],jaw:[2+S(a*2),0,0],
  feet:{right:{at:[3.6,2,1.6],yaw:-20},left:{at:[-2.4,2,-4],yaw:14,pole:[-.3,0,-1]}},
  scythe:{at:[7,27.5+b*.3,-7.4],up:[.14,.72,.68],blade:[.72,.5,-.5]},
  hands:{right:{grip:0,pole:[1,-.7,.3]},left:{at:[-7.8,20+b*.4,-2+S(a+.6)*.5],pole:[-.8,0,1],curl:[0,0,14+S(a+1)*7]}},
  tails:{face:[0,.1,1],
   right:i=>[[.6,.2,.75],[.4,-.75,.6],[.3+w(i,.08),-1,.35+w(i,.1,1.6)],[.08+w(i,.14),-1,.22+w(i,.14,1.6)],[.04+w(i,.22),-1,.25+w(i,.2,1.6)],[.18+w(i,.3),-.95,.35+w(i,.25,1.6)],[.4+w(i,.45),-.75,.45+w(i,.3,1.6)]][i],
   left:i=>[[-.6,.25,.75],[-.4,-.75,.6],[-.35+w(i,.08,2.4),-1,.4+w(i,.1,4)],[-.1+w(i,.14,2.4),-1,.3+w(i,.14,4)],[-.08+w(i,.22,2.4),-1,.3+w(i,.2,4)],[-.25+w(i,.3,2.4),-.95,.4+w(i,.25,4)],[-.45+w(i,.45,2.4),-.7,.5+w(i,.3,4)]][i]},
  cloth:{sr:i=>[[.06,-1,.2],[.1,-1,.3+w(i,.07)],[.15+w(i,.06),-1,.45+w(i,.12)],[.25+w(i,.1),-.8,.6+w(i,.18)]][i],
   sl:i=>[[-.14,-1,.22],[-.24,-1,.36+w(i,.08,1)],[-.36+w(i,.1,1),-1,.5+w(i,.14,1)],[-.55+w(i,.14,1),-.75,.65+w(i,.2,1)]][i],
   tab:i=>[[0,-1,-.2],[w(i,.05),-1,-.05+w(i,.09)]][i],
   rr:i=>[[.28,-1,0],[.24+w(i,.08),-1,.08],[.34+w(i,.14),-1,.2]][i],rl:i=>[[-.3,-1,0],[-.3+w(i,.07),-1,.1],[-.42+w(i,.14),-1,.25]][i],flag:[[w(0,.12),-1,.25]]}}};
/** The wide swing: a long step, both hands on the shaft, the blade coming round low in front. Her tails are thrown the other way. */
const swing={hips:[0,-4.5,-2],hipsR:[0,26,-4],waist:[-8,14,3],chest:[-12,22,6],head:[9,-44,-6],jaw:[10,0,0],
 feet:{right:{at:[6.5,2,7],yaw:-60,pitch:14},left:{at:[-6,2,-8.5],yaw:32,pole:[-.45,0,-1]}},
 scythe:{at:[-3.5,25,-9.5],up:[-.93,.02,-.36],blade:[.3,-.16,-.94]},
 hands:{left:{grip:13,pole:[-1,-.6,.5]},right:{grip:-2,pole:[.6,-1,-.1]}},
 tails:{face:[0,.6,1],
  right:i=>[[1,.45,.25],[1,.2,.15],[.95,-.05,.1],[.9,-.25,-.15],[.75,-.3,-.45],[.5,-.2,-.8],[.2,.1,-1]][i],
  left:i=>[[.2,.7,.75],[.55,.35,.8],[.8,.05,.6],[.9,-.2,.4],[.95,-.35,.15],[.9,-.45,-.2],[.7,-.4,-.55]][i]},
 cloth:{sr:[[.3,-1,.3],[.6,-.7,.4],[.85,-.4,.3],[.95,-.15,.05]],sl:[[.1,-1,.5],[.45,-.6,.65],[.8,-.3,.5]],tab:[[.2,-1,-.1],[.45,-.9,.05],[.7,-.6,.15]],
  rr:[[.7,-.75,.1],[.9,-.45,.1]],rl:[[.1,-1,.35],[.4,-.85,.4],[.7,-.6,.35]],flag:[[.6,-.3,.7]]}};
/** Low after a strike: sunk onto the left heel, the right leg stretched far out, the scythe trailing behind in the left hand, face raised. */
const low={hips:[1,-13.5,0],hipsR:[3,-6,-4],waist:[-14,-2,4],chest:[-10,-2,5],head:[40,8,-6],jaw:[6,0,0],
 feet:{right:{at:[22,2,1],yaw:-70,pole:[.1,1,-.4]},left:{at:[-4,2,-5],yaw:24,pole:[-.8,.3,-.8]}},
 scythe:{at:[-11,10,10],up:[-.93,-.05,.36],blade:[-.3,-.2,-.93]},
 hands:{left:{grip:0,pole:[-.6,.8,-.1]},right:{at:[10,5,-10],dir:[.25,-.75,-.6],pole:[1,.6,.2],curl:[-20,0,8]}},
 tails:{face:[0,1,.3],
  right:i=>[[1,.45,.3],[1,-.1,.35],[.8,-.6,.35],[.7,-.7,.25],[.85,-.5,.05],[1,-.25,-.2],[.9,0,-.45]][i],
  left:i=>[[-.6,.7,.4],[-.7,.25,.65],[-.6,-.35,.7],[-.45,-.7,.55],[-.5,-.6,.6],[-.75,-.3,.55],[-.9,0,.4]][i]},
 cloth:{sr:[[.3,-.8,.5],[.5,-.6,.65],[.7,-.35,.65],[.85,-.2,.5]],sl:[[-.2,-.8,.6],[-.3,-.5,.8],[-.3,-.25,.9],[-.2,-.1,1]],tab:[[0,-1,-.45],[-.1,-.6,-.8]],
  rr:[[.7,-.7,.1],[.9,-.4,.2],[1,-.15,.3]],rl:[[-.5,-.8,.3],[-.6,-.5,.65],[-.6,-.25,.75]],flag:[[0,-1,.3]]}};

function keys(m,frames,length,loop){const k={};let prev={};
 for(const[t,d]of frames){const P=pose(m,d);for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){const last=prev[b+c];
   const w=c=='r'&&last?v.map((a,i)=>a-360*Math.round((a-last[i])/360)):v;prev[b+c]=w;((k[b]??={})[c]??=[]).push([+t.toFixed(4),w.map(x=>+x.toFixed(2))])}}
 return{length,loop,keys:k}}
function anims(m){m.anims={idle:keys(m,[...Array(17)].map((_,i)=>[6*i/16,idle(i/16)]),6,'loop'),
 pose_swing:keys(m,[[0,swing]],1,'hold'),pose_low:keys(m,[[0,low]],1,'hold')}}

export function write(m){const dir=new URL('../drafts/new_bosses/scythe_woman/',import.meta.url);fs.mkdirSync(dir,{recursive:true});
 const f=(n,d)=>fs.writeFileSync(new URL(n,dir),d);f('scythe_woman.bbmodel',JSON.stringify(m.bbmodel()));f('scythe_woman.geo.json',JSON.stringify(m.geo()));
 f('scythe_woman.animation.json',JSON.stringify(m.gecko()));f('scythe_woman.png',png(m.tw,m.th,m.tex));f('scythe_woman_glowmask.png',png(m.tw,m.th,m.glow));
 console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used)}
