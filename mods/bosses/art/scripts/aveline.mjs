// Aveline, Champion of the Ashen Throne (#162, look #505): a knight in ceremonial armor that turns to ash, a burned
// banner on her back, a scythe. One skeleton for all her stages. She faces -Z, +X is her right, 16 units are a block
// before she is drawn larger (SIZE). A bone named s01_, s012_, s2_, s23_ or s3_ shows in those stages only, every other
// one always. Run aveline_sheet.mjs.
import fs from'node:fs';import{png}from'../../../mob-affixes/art/scripts/lib.mjs';import{Fine,SIZE}from'./aveline_lib.mjs';import{anims}from'./aveline_anims.mjs';import{story}from'./aveline_story.mjs';
import{fight}from'./aveline_fight/bake.mjs';import{streaks,glow}from'./aveline_fight/light.mjs';import*as P from'./aveline_paint.mjs';import*as A from'./aveline_head.mjs';
const{steel,quilt,leather,pale,growth,horn,hollow,cloth,outline,fitted,fingers,cl,mix,sh,wob,TEAL,SOOT}=P;
export{SIZE};
const HEAD=.82;
// ---- her outline: [height, half breadth, front, back]
const TORSO=outline([[21.6,4.2,1.95,2.5],[23.2,4.7,2,3.05],[24.6,4.5,2,2.75],[26,3.75,1.9,2],[27.4,2.95,1.7,1.45],[28.4,2.8,1.65,1.4],[29.6,3,1.85,1.6],[30.8,3.3,2.25,1.9],[31.8,3.5,2.7,2.05],[32.8,3.65,2.85,2.15],[33.8,3.7,2.45,2.15],[34.8,3.6,1.85,2],[35.6,3,1.4,1.75],[36.4,1.9,1.3,1.5],[37,1.3,1.2,1.3]]);
const THIGH=outline([[12.4,1.25,1.5,1.2],[13.6,1.3,1.6,1.2],[15.5,1.6,1.65,1.5],[18,1.95,1.9,1.9],[21,2.25,2.1,2.4],[23.6,2.3,2,2.75]]);
const SHIN=outline([[0,.25,.25,.25],[1.5,.45,.5,.5],[3.5,.6,.7,.7],[5.5,.8,.85,1],[7.5,1.1,1.05,1.5],[9.5,1.32,1.15,1.8],[11,1.3,1.25,1.6],[12.4,1.2,1.45,1.2],[13.4,1.25,1.55,1.15]]);
const ARM=outline([[21.2,.62,.7,.6],[23,.72,.8,.7],[25.5,.95,1,.95],[27.4,1.05,1.05,1.05],[29,.92,.95,.95],[31,1,1.05,1.05],[33.2,1.15,1.2,1.25],[34.4,1.1,1.1,1.15],[35.4,.8,.85,.9],[36,.5,.6,.6]]);
const LEGX=2.3,ARMX=4.05;

/** A scrap of ash, thin as paper. */
const scrap=seed=>(f,w,h)=>(x,y)=>{const u=(x+.5)/w-.5,v=(y+.5)/h-.5;return Math.hypot(u,v)>.34+.2*wob(Math.atan2(v,u)*1.6+4,1,seed)?null:[...sh([164,156,152],.8+.4*wob(x*.4,y*.4,seed)),0]};

export function build(){
const m=new Fine('aveline',1024,512,505);
const B=(n,p,v,r)=>{m.bone(n,p,v,r);return n},bone=n=>m.bones.find(b=>b.name==n),C=(b,f,s,mat,o)=>m.cube(b,f,s,mat,o);
/** A part of a bone that only some stages have. */
const SHOWN={1:'s01',12:'s012',2:'s2',3:'s3',23:'s23'},S=(st,b,tag='')=>{const n=`${SHOWN[st]}_${b}${tag}`;return bone(n)?n:B(n,b,[...bone(b).pivot])};
const box=(b,x,y,z,s,mat,o)=>C(b,[x-s[0]/2,y,z-s[2]/2],s,mat,o);
const plate=(b,mid,s,rot,o={})=>C(b,mid.map((v,i)=>v-s[i]/2),s,o.mat||steel(o),{px:4,rot,pivot:o.pivot||mid});
const bar=(b,a,e,t,mat,o={})=>{const d=e.map((v,i)=>v-a[i]),l=Math.hypot(...d),q=a.map((v,i)=>(v+e[i])/2),H=Math.max(.5,Math.round((l+t*.35)*2)/2);C(b,[q[0]-t/2,q[1]-H/2,q[2]-t/2],[t,H,t],mat,{rot:[Math.asin(cl(d[2]/l,-1,1))*180/Math.PI,0,Math.atan2(-d[0],d[1])*180/Math.PI],...o})};
const root=(b,pts,t0,t1,seed=1,tip=true)=>pts.slice(1).forEach((p,i)=>{const n=pts.length-1,t=Math.max(.5,Math.round((t0+(t1-t0)*i/Math.max(1,n-1))*2)/2);bar(b,pts[i],p,t,tip&&i==n-1?horn(.2,1,{flip:true}):growth({seed:seed+i,light:.3,n:i%2?1:2}))});
/** A round body from an outline: crossed boxes, so that its corners are cut. A new ring starts where the outline has moved
 * by more than tol; arms and legs need two boxes to a ring, her body three. */
const round=(b,O,y0,y1,tol,mat,{cx=0,k=1,deep=2}={})=>{for(let y=y0;y<y1-.01;){let e=y+.5;const from=O(y);while(e<y1-.01&&O(e+.5).every((v,i)=>Math.abs(v-from[i])<=tol))e+=.5;
 const step=e-y,[hw,f,bk]=O((y+e)/2),w=hw*2*k,d=(f+bk)*k,z=(bk-f)/2*k;if(deep==1||w<1.9)box(b,cx,y,z,[w*.94,step,d*.92],mat);else{box(b,cx,y,z,[w,step,d*.62],mat);box(b,cx,y,z,[w*.68,step,d],mat);if(deep==3&&w>6.3)box(b,cx,y,z,[w*.86,step,d*.84],mat)}y=e}};

B('root',null,[0,0,0]);B('hips','root',[0,24.5,0]);B('waist','hips',[0,27.5,0]);B('chest','waist',[0,31,0]);B('neck','chest',[0,36.6,0]);B('head_look','neck',[0,40,0]);B('head','head_look',[0,40,0]);
// ---------------------------------------------------------------- body
const coat=fitted(TORSO,'coat'),dark=fitted(TORSO,'growth');
const TOL=[.62,.5];for(const[st,mat,k,tol,deep]of[['12',coat,1,TOL[0],3],['3',dark,.93,TOL[1],2]]){round(S(st,'hips'),TORSO,21.5,27,tol,mat,{k,deep});round(S(st,'waist'),TORSO,26.5,31,tol,mat,{k,deep});round(S(st,'chest'),TORSO,30.5,36.5,tol,mat,{k,deep})}
// belt: a narrow one at the waist, a broader one that rides on her left hip
const waist=S('12','waist'),hip=S('12','hips'),chest=S('12','chest');
box(waist,0,27.5,0,[5.75,1,2.6],leather());box(waist,0,27.5,.05,[4.1,1,3.75],leather());box(waist,0,27.5,.02,[5.25,1,3.25],leather());plate(waist,[.3,28,-1.95],[1.25,1.25,.25],[0,0,0],{mat:pale(1.05)});
for(const[w,d]of[[9.25,3.4],[8,4.6],[6.5,5.1]])C(hip,[-w/2,24.5,.25-d/2],[w,1,d],leather([94,66,56]),{rot:[0,0,6],pivot:[0,25,0]});C(hip,[1.2,20.4,-2.4],[1,4.5,.25],leather([112,78,62]),{rot:[-3,0,5],pivot:[1.6,25,-2]});
// closed high collar
for(const[st,q]of[['12',quilt([70,66,88],{step:3})],['3',quilt([58,53,70],{step:3,hem:.14})]]){const n=S(st,'neck');C(n,[-1.4,36,-1.65],[2.75,2.25,.5],q,{rot:[7,0,0],pivot:[0,36,-1.4]});if(st=='12'){C(n,[-1.5,36,1.1],[3,3,.5],q,{rot:[-6,0,0],pivot:[0,36,1.2]});for(const s of[-1,1])C(n,[s*1.5-.25,36,-1.4],[.5,2.75,2.75],q,{rot:[0,0,-s*7],pivot:[s*1.4,36,0]});C(n,[-1.4,38.05,-1.9],[2.75,.25,.5],leather([92,60,54]),{rot:[7,0,0],pivot:[0,38,-1.6]})}}
box('neck',0,35.8,.05,[1.75,4.6,1.75],(f,w,h)=>(x,y)=>[...sh([232,206,196],.74+.14*y/h),0]);
root(S('3','neck'),[[-1.4,36,.6],[-2.4,38.2,1.2],[-3.4,39.6,1.8]],1,.5,40);
// a light where her heart was, behind strands of growth
{const c=S('3','chest');C(c,[-1.25,31.4,-3],[2.5,3,1],hollow,{px:4,rot:[0,0,6]});for(const s of[-1,1]){bar(c,[s*2.6,34.6,-2],[s*1.6,31.6,-2.9],1,growth({seed:21+s}));bar(c,[s*1.7,31.8,-2.8],[s*.5,29.9,-1.9],1,growth({seed:24+s}));bar(c,[s*2.4,34.4,-2.2],[s*.9,33.9,-2.8],1,growth({seed:31+s}))}
 bar(S('3','waist'),[1.9,30.2,-1.4],[2.6,26.4,-1.7],1,growth({seed:6}));bar(S('3','waist'),[-1.4,30.4,-1.7],[-2.6,26.2,-1.8],1,growth({seed:7}))}

// ---------------------------------------------------------------- head of concept A, made a little smaller for her height
const mark=m.bones.length;
// her brow is cracked in stage 2; the rest of her face changes only in the last one
const SLABS=[[4,45.75,.5,2.3],[4.75,43.75,2,2.5],[5,41.75,2,2.5],[4.5,41,.75,2.5],[4,40.25,.75,2.45],[3,39.75,.5,2.35],[1.75,39.5,.25,2.2]];
SLABS.forEach(([w,y,h,d],i)=>{for(const[st,f]of i==1?[['1',1],['2',2],['3',3]]:[['12',1],['3',3]])C(S(st,'head'),[-w/2,y,-d],[w,h,d+.5],A.face(f),{px:4})});
C('head',[-.25,41.75,-2.75],[.5,.75,.25],A.skin(1.02),{px:4,rot:[-12,0,0],pivot:[0,42.5,-2.5]});
box('head',0,41.5,1.3,[5.25,4,3.5],A.scalp);box('head',0,45.25,.2,[4.75,.75,5],A.scalp);box('head',0,45.9,.2,[4,.75,4.25],A.scalp);box('head',0,46.5,.4,[2.75,.5,3],A.scalp);C('head',[-2,42,2.9],[4,3.5,1],A.scalp);box('head',0,39.75,1.5,[4.25,2,2.75],A.scalp);
C('head',[-3,38.75,-2.8],[6,8,0],A.curtain,{px:4,name:'fringe'});
for(const s of[-1,1]){C('head',[s*2.75-.25,39.5,-2.2],[.5,5.75,3.5],A.scalp);C('head',[s*2.45-.75,33,-2.75],[1.5,8.5,.25],A.lock(s+3),{rot:[-3,0,s*4],pivot:[s*2.5,41.5,-2.6],name:'lock'});C('head',[s*3,34,-1.8],[0,8,2],A.lock(s+9),{rot:[0,0,s*4],pivot:[s*3,42,0],name:'lock'})}
C('head',[-2.5,33.5,2.6],[5,8.5,.5],A.lock(4),{name:'nape'});
{const L=[4,5.5,6,6,6,5.5,5],W=[2,3,3.5,3.5,3,2.5,2],all=38;for(const[side,s]of[['right',1],['left',-1]]){let p='head',top=42.5,at=0;const x=s*3.4,z=1.6;
 L.forEach((h,i)=>{const n=i<6?`tail_${side}_${i+1}`:`tail_${side}_tip`;B(n,p,[x,top,z]);const w=W[i];
  // the ends stay as they were until the dark reaches them
  for(const[st,dk]of s<0?(i<4?[['1',0],['2',.25],['3',.62]]:[['12',0],['3',.62]]):i<4?[['12',0],['3',.2]]:[['',0]]){const t=st?S(st,n):n,q=k=>A.tail(at-(i?.7:0),at+h+.6,all,s*3+k,dk);C(t,[x-w/2,top-h-.6,z-.75],[w,h+.6+(i?.7:0),1.5],q(0),{name:'hair'});if(i&&i<5)C(t,[x-w/2-.4,top-h-.6,z-.2],[w+.8,h+.6+(i?.7:0),0],q(7),{name:'hair',rot:[0,s*24,0],pivot:[x,top,z]})}
  if(i==0)box(n,x,top-3.2,z,[2.5,2,2],A.wrap);if(i==3)box(n,x,top-1.4,z,[2.5,1.5,1.75],A.wrap);p=n;top-=h;at+=h})}}
// ---- the circlet: a narrow band under her parting; its ash leaves rise at the temples, on her left they are broken off
B('circlet','head',[0,45,0]);{const st=o=>steel({n:0,ash:0,k:1.1,...o}),leaf=(x,z,a,h,w,roll,o={})=>C('circlet',[x-w/2,45.4,z-.125],[w,h,.25],st({shape:'spire',seed:Math.round(h*9+a),...o}),{px:4,rot:[4,a,roll],pivot:[x,45,z]});
 C('circlet',[-2.75,45.4,-3.05],[5.5,.25,.25],st({seed:2}),{px:4});C('circlet',[2.95,45.4,-2.9],[.25,.25,4.25],st({seed:3}),{px:4});C('circlet',[-3.2,45.4,-2.9],[.25,.25,1.75],st({seed:4}),{px:4});
 leaf(1.5,-3.1,-8,1.25,.75,-14);leaf(2.5,-3,-24,2.25,1,-17);leaf(3.15,-1.9,-72,3,1.25,-16);leaf(3.2,-.3,-88,2.5,1,-14);leaf(-1.5,-3.1,8,1.25,.75,14);leaf(-2.5,-3,24,1.25,1,17,{ash:.4,from:'up'});leaf(-3.15,-1.9,72,1,1,14,{ash:.5,from:'up'});
 box('circlet',0,45.2,-3.2,[.5,.5,.25],pale(1.1),{px:4,rot:[0,0,45],pivot:[0,45.45,-3.2]})}
// everything on her head shrinks about her chin; its painters still see the old places
{const o=[0,39.7,0],f=v=>v.map((q,i)=>o[i]+(q-o[i])*HEAD);for(const b of m.bones){if(m.bones.indexOf(b)<mark)continue;b.pivot=f(b.pivot);for(const c of b.cubes){const at={...c,from:[...c.from],size:[...c.size]},mat=c.mat;c.mat=(a,w,h,r)=>mat(a,w,h,r,at);c.from=f(c.from);c.pivot=f(c.pivot);c.size=c.size.map(v=>v*HEAD);c.px/=HEAD}}for(const c of bone('head').cubes){const at={...c,from:[...c.from],size:[...c.size]},mat=c.mat;c.mat=(a,w,h,r)=>mat(a,w,h,r,at);c.from=f(c.from);c.pivot=f(c.pivot);c.size=c.size.map(v=>v*HEAD);c.px/=HEAD}}

// ---------------------------------------------------------------- arms
for(const[side,s]of[['right',1],['left',-1]]){const x=ARMX*s,y=21.5,own=s>0?'12':'1',gone=s>0?'3':'23';
 B('arm_'+side,'chest',[x,35,0]);B('forearm_'+side,'arm_'+side,[x,28.4,0]);B('hand_'+side,'forearm_'+side,[x,y,0]);B('grip_'+side,'hand_'+side,[x,y-2.2,0]);
 const sl=fitted(ARM,'sleeve',x);round(S(own,'arm_'+side),ARM,28,36,.3,sl,{cx:x});round(S(own,'forearm_'+side),ARM,21,29,.3,sl,{cx:x,deep:1});
 B('f1_'+side,'hand_'+side,[x+s*.75,y-2.7,0]);B('f2_'+side,'f1_'+side,[x-s*.85,y-2.7,0]);B('thumb_'+side,'hand_'+side,[x+s*.75,y-.8,-.65]);
 // palm with a plate over its back, four fingers that close round the shaft as one, a thumb
 const hand=(st,g,e,more,back)=>{const h=S(st,'hand_'+side);C(h,[x+(s>0?.35:-.85),y-2.75,-.95],[.5,2.75,2],g,{px:4});C(h,[x+(s>0?.75:-1),y-2.4,-.8],[.25,2.25,1.5],back,{px:4,rot:[0,0,-s*5]});
  C(S(st,'f1_'+side),[x-.85,y-2.95,-1],[1.75,.5,2],fingers(g),{px:4});C(S(st,'f2_'+side),[x-s*.95-.25,y-2.95,-1],[.5,2.25+more,2],fingers(e,[.8,1,.92,.68]),{px:4});C(S(st,'thumb_'+side),[x-.85,y-1.15,-1.3],[1.75,.5,.5],g,{px:4})};
 hand(own,pale(.94),pale(1.02),0,pale(1.1));
 if(s>0){const g=fitted(ARM,'growth',x);round(S('3','arm_right'),ARM,28,36,.35,g,{cx:x,k:.9});round(S('3','forearm_right'),ARM,21,29,.3,g,{cx:x,k:.9});hand('3',horn(.1,.5),horn(.4,1,{flip:true}),1.25,horn(.1,.3));root(S('3','forearm_right'),[[x+.6,27.6,.8],[x+1.5,30,2],[x+1.3,32,2.8]],1,.5,45);continue}
 // the claw arm: growth wound in strands, swelling toward the wrist; as long to the wrist as her own arm
 const a=S('23','arm_left'),fo=S('23','forearm_left'),h=S('23','hand_left');
 box(a,x,32.6,0,[3,3.5,3.25],growth({seed:61,n:3}),{rot:[0,20,-8]});box(a,x-.1,28,0,[2.75,5.5,2.75],growth({seed:62,n:2,light:.4}),{rot:[0,-15,4]});
 box(fo,x,24.8,0,[3.5,4,3.5],growth({seed:63,n:3,light:.4}),{rot:[0,25,6]});box(fo,x-.3,20.8,0,[4.5,5,4],growth({seed:64,n:4,light:.4}),{rot:[0,-12,-4]});
 root(fo,[[x-1.4,27.4,.9],[x-3,25,1.8],[x-2.7,21,2.2]],1.5,1.5,66,false);root(fo,[[x-1.4,25,.8],[x-4,27,1.8],[x-5.2,30.6,3]],1.5,.5,67);root(fo,[[x-1.8,22,.8],[x-4.6,23,1.8],[x-6.6,26,2.8]],1.5,.5,68);
 root(a,[[x-.6,34.6,.6],[x-2.8,37.2,1.6],[x-3.2,40.4,2.4],[x-5,43.4,3]],2,.5,69);root(a,[[x-1.2,32,.9],[x-4,33.4,1.8],[x-6,36.2,2.8]],1.5,.5,75);
 plate(fo,[x-2.1,22.6,-1],[.75,4.5,3.25],[8,24,-10],{seed:71,ash:.35,shape:'shard',n:0});plate(a,[x-1.7,31.6,-.9],[.75,3.75,3],[-8,16,-14],{seed:73,ash:.35,shape:'shard',n:0});
 box(h,x,16.4,0,[5,5.5,3],growth({seed:80,n:3,light:.4}));const y0=16.8;
 [[2,-1,5,5.5,.1],[.6,-1.3,6.5,6.5,0],[-1,-1.2,6,6.5,-.12],[-2.4,-.8,5,5.5,-.3]].forEach(([dx,z,p,q,o],i)=>{const n=B(`s23_claw_${i+1}a`,'hand_left',[x+dx,y0,z]),e=B(`s23_claw_${i+1}b`,n,[x+dx+o*p,y0-p,z]),X=x+dx+o*p,Y=y0-p;bar(n,[x+dx,y0+.4,z],[X,Y,z],2,growth({seed:81+i,light:.4}));
  C(e,[X-1,Y-.8,z-1.1],[2,1.75,2.25],growth({seed:91+i}));bar(e,[X+o*q*.4,Y-q*.6,z],[X,Y+.4,z],1.75,horn(.7,.05));bar(e,[X+o*q*.1,Y-q*1.05,z+.8],[X+o*q*.4,Y+.3-q*.6,z],1,horn(1,.6));bar(e,[X-o*q*.2,Y-q*1.35,z+1.6],[X+o*q*.1,Y+.2-q*1.05,z+.8],.5,horn(1,.9))});
 const n=B('s23_claw_5a','hand_left',[x+2.2,18.6,-1]),e=B('s23_claw_5b',n,[x+4.4,15.6,-2]);bar(n,[x+2,19,-1],[x+4.4,15.6,-2],1.5,growth({seed:99}));bar(e,[x+4,11.6,-3],[x+4.4,15.8,-2],1,horn(1,.05))}

// ---------------------------------------------------------------- legs: thigh, knee, calf, and a point to stand on
for(const[side,s]of[['right',1],['left',-1]]){const x=LEGX*s,own=s>0?'12':'1',gone=s>0?'3':'23';B('leg_'+side,'hips',[x,24,0]);B('shin_'+side,'leg_'+side,[x,13,0]);B('tip_'+side,'shin_'+side,[x,0,0]);
 round(S('12','leg_'+side),THIGH,12.4,23.4,.4,fitted(THIGH,'trousers',x),{cx:x});round(S('3','leg_'+side),THIGH,12.4,23.4,.36,fitted(THIGH,'growth',x),{cx:x,k:.92});
 round(S(own,'shin_'+side),SHIN,2,12.5,.38,fitted(SHIN,'boot',x),{cx:x});box(S(own,'shin_'+side),x,0,0,[.5,2.25,.5],pale(1.1),{px:4});
 const g=S(gone,'shin_'+side);round(g,SHIN,5,13,.34,fitted(SHIN,'growth',x),{cx:x});box(g,x,3,0,[1.5,2.5,1.5],horn(0,.5));box(g,x,1.2,0,[1,2.25,1],horn(.5,.8));box(g,x,0,0,[.5,1.5,.5],horn(.8,1));root(g,[[x+s*.8,11.6,-.4],[x+s*1.8,13.4,-1.4],[x+s*1.8,15.4,-2]],1,.5,58)}
root(S('2','leg_left'),[[-3.4,22,-1.6],[-3.6,18,-2.2],[-2.6,14,-2]],1.5,1,208,false);

// ---------------------------------------------------------------- armor on her figure
/** Lames round a shoulder: [angle from the top, breadth front to back, length, shape]. */
const shell=(b,x,y,s,R,L,fire,seed,o={})=>L.forEach(([a,d,l,shape='scale'],i)=>{const t=a*Math.PI/180,r=R-i*.1;plate(b,[x+s*r*Math.sin(t),y+r*Math.cos(t),0],[.5,l,d],[0,0,s*(90-a)],{seed:seed+i,ash:fire*(.5+.35*i),shape:i==0?'full':shape,n:0,...(o[i]||{})})});
const small=(b,x,s,y,fire)=>{shell(b,x-s*.3,y-1.3,s,2.75,[[16,3.75,2.5],[58,4.25,3.25],[98,4,3.25]],fire,101,{1:{band:true}});for(const z of[-1,1])plate(b,[x+s*.3,y-.5,z*2],[3.5,3.75,.5],[-z*9,z*s*12,-s*8],{seed:105+z,ash:fire,shape:'cap',n:0})};
const great=(b,x,s,y,fire,few)=>{shell(b,x-s*.3,y-1.5,s,3.4,[[10,4.75,2.75],[60,5.75,5],[102,5.25,4.25],[108,3.75,5,'point']].slice(0,few?3:4),fire,111,{1:{sign:true,ash:fire*.3},2:{band:true}});for(const z of[-1,1])plate(b,[x+s*.6,y-.8,z*2.55],[4.5,5,.5],[-z*9,z*s*13,-s*10],{seed:117+z,ash:fire*.9,shape:'cap',n:1});
 plate(b,[x-s*1.5,y+2.8,.3],[.5,4,4.5],[-2,s*7,-s*17],{seed:121,ash:fire*.7,shape:'wall',from:'up',n:0})};
const vam=(b,x,s,y0,y1,fire,seed)=>{const h=y0-y1,my=(y0+y1)/2;plate(b,[x+s*1.2,my,0],[.5,h,2.5],[0,0,s*4],{seed,ash:fire,n:0,band:true,shape:'taper'});plate(b,[x,my+.1,-1.25],[2.25,h-.4,.5],[-4,0,0],{seed:seed+1,ash:fire,n:0,shape:'taper'});plate(b,[x,my-.1,1.2],[2.25,h-.6,.5],[4,0,0],{seed:seed+2,ash:fire,n:0,shape:'taper'});
 plate(b,[x+s*1.45,y0+.7,.5],[.5,3.5,3],[-14,0,-s*12],{seed:seed+4,ash:fire*.6,shape:'horn',n:0})};
const cuff=(b,x,s,y,fire,seed)=>{plate(b,[x+s*1,y,0],[.5,2,2.25],[0,0,s*12],{seed,ash:fire,shape:'scale',n:0});plate(b,[x,y,-1.1],[2,1.75,.5],[-10,0,0],{seed:seed+1,ash:fire,n:0})};
// hip plates, no two alike: a long leaf in front, a broad pair at the side, a small point behind
const TAS=[['front_r',2.6,-2.15,-20,'leaf'],['side_r',4.6,.1,-86,'pair'],['back_r',2.9,2.6,-154,'point'],['front_l',-2.7,-2.15,22,'short'],['side_l',-4.6,.1,86,'scale']];
const tasset=(b,[,x,z,a,kind],fire,seed)=>{const at=(w,l,y,out,o)=>C(b,[x-w/2,25-y-l,z-.25+(o.dz||0)],[w,l,.5],steel({seed,ash:fire,n:0,...o}),{px:4,rot:[out,a+(o.turn||0),o.roll||0],pivot:[x,25,z]});
 if(kind=='leaf'){at(3,4.5,0,12,{shape:'scale',ash:fire*.4,band:true});at(2.5,7,2.6,14,{shape:'leaf',dz:.35,seed:seed+1})}
 if(kind=='pair'){at(4.25,4,0,14,{shape:'scale',ash:fire*.3,band:true});at(4,4.5,2.6,17,{shape:'scale',dz:.35,seed:seed+1});at(3,4,5.4,19,{shape:'scale',dz:.7,seed:seed+2,ash:fire*1.3})}
 if(kind=='point')at(2.75,7.5,0,12,{shape:'point',ash:fire});
 if(kind=='short'){at(3.25,4.75,0,13,{shape:'scale',ash:fire});at(1.75,3.5,3.2,16,{shape:'point',dz:.35,seed:seed+1,roll:-6})}
 if(kind=='scale')at(4.25,6.5,0,16,{shape:'scale',ash:fire*1.2})};
const greave=(b,x,s,fire,seed)=>{plate(b,[x,7.4,-1.3],[3,9,.5],[-3.5,0,0],{seed,ash:fire,n:1,shape:'taper'});for(const q of[-1,1])plate(b,[x+q*1.25,7.8,.15],[.5,8,3.25],[0,0,-q*4.5],{shape:'taper',seed:seed+2+q,ash:fire,n:0});plate(b,[x,13,-1.85],[2.5,4,.5],[-6,0,0],{seed:seed+4,ash:fire*.5,shape:'horn',n:0});};
{const N=(st,on)=>S(st,on,'_plate');great(N('1','arm_left'),-ARMX,-1,35,.06);small(N('1','arm_right'),ARMX,1,35,.02);small(N('2','arm_right'),ARMX,1,35,.22);
 vam(N('1','forearm_right'),ARMX,1,27.6,23,.02,125);vam(N('2','forearm_right'),ARMX,1,27.6,23,.22,125);vam(N('1','forearm_left'),-ARMX,-1,27.6,23,.1,115);cuff(N('12','forearm_right'),ARMX,1,22,.02,161);cuff(N('1','forearm_left'),-ARMX,-1,22,.06,159);
 TAS.forEach((t,i)=>{tasset(N('1','hips'),t,[.02,.03,.1,.22,.16][i],170+i*4);if(i<3)tasset(N('2','hips'),t,[.32,.16,.3][i],170+i*4)});
 greave(N('1','shin_right'),LEGX,1,.02,137);greave(N('2','shin_right'),LEGX,1,.24,137);greave(N('1','shin_left'),-LEGX,-1,.08,123);
 const c=S('2','chest'),h=S('2','hips');root(c,[[-2.8,34.4,-1.9],[-1.4,33,-2.8],[-2,31,-2.4],[-.9,29.4,-1.9]],1,.5,201,false);root(c,[[-3.2,33.4,-1.9],[-2.2,29,-2]],1.5,1,205,false);root(h,[[-1.8,29,-1.8],[-4,23.8,-2]],1.5,1,209,false);root(h,[[-3.8,25.6,-.6],[-5,22.4,-.4],[-4.6,18,-.8]],1.5,.5,212);
 root(c,[[-2.4,35.2,1.4],[-3.6,38,3],[-3.4,41.6,3.8],[-4.8,44.4,4.2]],1.5,.5,214)}
// ---- dagged skirts of the coat, same strips as today
const skirt=(name,x,z,parts,turn,st)=>{let p='hips',y=25;parts.forEach(([w,h],i)=>{const n=name+'_'+(i+1),e=i==parts.length-1;if(!bone(n))B(n,p,[x,y,z]);for(const[t,mat]of st)C(S(t,n),[x-w/2,y-h-.5,z-.25],[w,h+1,.5],mat(i,e),{rot:[0,turn,0],pivot:[x,y,z],inflate:i%2*-.05});p=n;y-=h})};
const own=(i,e)=>quilt([68,64,86],{hem:e?1.1:0,seed:i,step:4}),burnt=(i,e)=>growth({seed:140+i,ragged:e?.5:0});
skirt('shroud_right',2.3,2.3,[[4,4],[4.5,4],[4.5,4],[4.5,3]],-12,[['12',own],['3',burnt]]);skirt('shroud_left',-2.3,2.3,[[4,4],[4.5,4],[4.5,4],[4.5,2.5]],12,[['1',own],['23',burnt]]);
skirt('rag_right',4.4,.3,[[3.5,4],[3.5,4],[3.5,4]],-84,[['12',own]]);skirt('rag_left',-4.4,.3,[[3.5,4],[3.5,4],[3.5,3.5]],84,[['1',own],['23',burnt]]);skirt('front_right',2.9,-1.9,[[2.5,4],[2.5,4],[2.5,3.5]],-16,[['12',own]]);skirt('front_left',-2.9,-1.9,[[2.5,4],[2.5,3.5],[2.5,3.5]],16,[['1',own],['2',burnt]]);

// ---------------------------------------------------------------- the banner. Stages 1 and 2: cape with two forks.
const TOP=36,Z0=2.5;
{const half=Y=>Math.min(11,6.4+Y*.2),D=burn=>({half,burn,k:1.3,top:8}),one=D((X,Y)=>Math.max(Y-(37+X*.25)+(wob(X*.5,Y*.4,3)-.5)*7,2.8-Math.hypot((X+5)*1.1,(Y-30)*.7)-wob(X,Y,5)*1.4)),
 two=D((X,Y)=>Math.max(Y-(38+X*.4)+(wob(X*.5,Y*.4,3)-.5)*9,-(X+9.4-Math.max(0,Y-20)*.22)+(wob(X*.6,Y*.5,8)-.5)*3,2.2-Math.hypot((X-5)*1.1,(Y-32)*.6)-wob(X,Y,5)*1.4));
 const put=(st,d,n,X0,Y0,w,h,z,o)=>C(S(st,n),[X0,o.top-h,z],[w,h+o.over,0],cloth((u,v)=>[X0+w*u,Y0+(h+o.over)*v-o.over],d),{name:'banner',...o});
 let y=TOP,d=0;[6,6,6,6].forEach((l,i)=>{const n=B('banner_'+(i+1),i?'banner_'+i:'chest',[0,y,Z0]),W=2*half(d+l),c=7,o=(W-c)/2;for(const[st,q]of[['1',one],['2',two]])for(const[x0,w,turn,pv]of[[-c/2,c,0,0],[-c/2-o,o,-22,-c/2],[c/2,o,22,c/2]])put(st,q,n,x0,d,w,l,Z0,{top:y,over:i?2:0,rot:[0,turn,0],pivot:[pv,y,Z0]});y-=l;d+=l});
 for(const[side,s]of[['right',1],['left',-1]]){let yy=y,dd=d;[4,4,4,4].forEach((l,i)=>{const n=B(`banner_${side}_${i+1}`,i?`banner_${side}_${i}`:'banner_4',[s*5.5,yy,Z0]),inn=Y=>Math.max(-.3,(Y-25)*.2);for(const[st,q]of[['1',one],['2',two]])put(st,{...q,mid:Y=>s*(11+inn(Y))/2,half:Y=>(11-inn(Y))/2},n,s>0?.1:-11.1,dd,11,l,Z0+.03*i,{top:yy,over:1,rot:[0,s*8,0],pivot:[s*5.5,yy,Z0]});yy-=l;dd+=l})}
 for(const s of[-1,1]){const n=s<0?S('1','chest'):'chest';plate(n,[s*2.5,35.5,-1.75],[1.5,1.5,.5],[-18,0,-s*20],{seed:220+s,shape:'dome',ash:.02,n:0,k:1.1});C(n,[s*2.5-.75,35.6,-1.7],[1.5,.5,4.25],leather([142,50,56]),{rot:[3,0,-s*22]})}}
// Stage 3: the same cloth stands over her in the rising heat. Its breadths are turned against each other, so that it
// bellies like a sail and has depth from the side.
{const strip=(name,on,pv,L,parts,def)=>{let y=pv[1],d=0;L.forEach((l,i)=>{const n=B(`s3_${name}_${i+1}`,i?`s3_${name}_${i}`:on,[pv[0],y,pv[2]]),at=d,ov=i?(parts.length>1?3:1.2):0;for(const[x0,w,turn,hinge]of parts)C(n,[pv[0]+x0,y-l,pv[2]],[w,l+ov,0],cloth((u,v)=>[x0+w*u,at+(l+ov)*v-ov],def),{name:'banner',inflate:i%2*.05,rot:[0,turn,0],pivot:[pv[0]+hinge,y,pv[2]]});y-=l;d+=l})};
 const edge=(sd,l,w)=>(X,Y)=>Math.max(Math.abs(X)-(w/2-.2-wob(Y*.35,1,sd)*w*.16-Math.max(0,Y-l*.55)/(l*.45)*w*.42),Y-l+wob(X,2,sd)*3),plain={half:()=>99,k:0,top:999},w=Y=>10.5-Math.max(0,11-Y)*.42;
 strip('sail','chest',[1.8,35.6,Z0-.4],[7,8,8,8,8,8,7],[[-4,8,0,0],[-10.5,6.5,38,-4],[4,6.5,-38,4]],{half:w,k:1.2,rise:31,sx:-.4,burn:(X,Y)=>Math.max(Y-(48-Math.abs(X-3)*1.1)+(wob(X*.5,Y*.3,3)-.5)*9,-(X+9.6-Math.max(0,Y-30)*.32)+(wob(1,Y*.28,8)-.5)*4,2.4-Math.hypot((X-5.5)*1.1,(Y-35)*.45)-wob(X,Y,5))});
 for(const[n,on,pv,L,wd,sd]of[['shred_1','chest',[3.4,35,Z0],[7,8,8,8,7,6],7,5],['shred_2','chest',[-1.8,35,Z0],[6,7,7,7,6,6],6.5,8],['shred_3','chest',[-2.6,34.6,Z0+.4],[6,6,6,5],4.5,13]])strip(n,on,pv,L,[[-wd/2,wd,0,0]],{...plain,burn:edge(sd,L.reduce((a,b)=>a+b),wd)})}
// ---- the knight she was: her armor stays in the air in the old outline, each piece on a bone of its own
{const F=(n,p)=>B('s3_ash_'+n,'root',p);great(F('shoulder_left',[-ARMX,35,0]),-ARMX,-1,35,.14,true);small(F('shoulder_right',[ARMX,35,0]),ARMX,1,35,.12);vam(F('forearm_left',[-ARMX,26,0]),-ARMX,-1,27.6,23,.2,115);
 TAS.forEach((t,i)=>{if(i!=2)tasset(F('hip_'+t[0],[t[1],22,t[2]]),t,[.2,.14,0,.22,.18][i],170+i*4)});greave(F('shin_right',[LEGX,8,0]),LEGX,1,.16,137);greave(F('shin_left',[-LEGX,8,0]),-LEGX,-1,.24,123);
 const b=B('s3_glove','root',[0,0,0]);vam(b,0,1,9.6,5,.1,125);cuff(b,0,1,4,.05,161);C(b,[.4,-.2,-1],[.5,3.5,2],pale(1),{px:4});C(b,[-1.1,-.5,-1],[2,.5,2],fingers(pale(.97)),{px:4});C(b,[-1.4,-.4,-1],[.5,1.75,2],fingers(pale(1.03),[.85,1,.95,.75]),{px:4});C(b,[-1.1,1.4,-1.4],[2,.5,.5],pale(1),{px:4});box(b,0,7.4,0,[1.5,1.5,1.5],hollow,{px:4});
 for(let i=0;i<6;i++){const a=i*2.4,r=7+(i*5%9),p=[Math.cos(a)*r,4+i*5.2,Math.sin(a)*r*.7],w=1.25+(i%3)*.75,h=1.5+(i*3%4)*.5;C(F('flake_'+(i+1),p),[p[0]-w/2,p[1]-h/2,p[2]],[w,h,0],scrap(300+i),{px:4,rot:[i*37%90-45,i*71%180,i*53%120],pivot:p})}}

// ---------------------------------------------------------------- the scythe, as in concept B
const gx=11,gy=20,gz=-1;B('scythe','root',[gx,gy,gz]);const G=p=>[gx+p[0],gy+p[1],gz+p[2]];
const wood=(f,w,h,r)=>{const o=r()*9;return(x,y)=>{let k=[1.15,.92,.7][x%3];const n=(y+x*5+o)%17;let c=sh([112,88,76],k*(n<1?.6:1));if(((y*.5+Math.sin(x+y*.3)*3+o)%31)<9)c=sh([50,42,46],k*1.1);return[...sh(c,f=='down'?.6:1),0]}};
const cord=(f,w,h)=>(x,y)=>[...sh((y+(x>>1))%3?[146,54,58]:[100,36,42],(y+(x>>1))%3==1?1.2:.95),0];
const SH=[[0,-19,0],[.35,-9,-.5],[-.1,1,.1],[.1,12,.3],[-.4,22,-.35],[.25,31,.1],[0,38.5,0]];SH.slice(1).forEach((p,i)=>bar('scythe',G(SH[i]),G(p),i==5?2:1.5,wood));
// knots where branches were hacked off
bar('scythe',G([.2,6.5,.2]),G([1.8,8.2,.8]),1,wood);
C('scythe',G([-1.05,-2,-1]),[2,5,2],cord);C('scythe',G([-1.05,12.5,-.75]),[2,4.5,2],cord);C('scythe',G([-1.25,31,-1.25]),[2.5,3.5,2.5],cord);
bar('scythe',G([0,-25,0]),G([0,-18,0]),1,pale(.9));C('scythe',G([-1,-19,-1]),[2,1.5,2],pale(.8));
/** Blade: old iron, broken teeth, a bright whetted inner edge. inner says on which side of the box the edge lies. */
const iron=(seed,edge)=>(f,w,h,r,c)=>{const crk=w>4?cracksOf(w,h,seed):null;return(x,y)=>{if(f!='east'&&f!='west')return[...sh([92,92,104],f=='up'?1.2:.8),0];const u=f=='east'?w-1-x:x,d=edge>0?w-1-u:u,b=w-1-d;          // d: texels from the whetted edge
  const bite=Math.max(0,Math.floor((wob(y*.42,1,seed)-.45)*9));if(d<bite)return null;const e=d-bite;if(e==0)return[214,244,240,.75];if(e==1)return[196,206,206,0];if(e==2)return[110,122,136,0];
  let t=.95+.35*wob(x*.5,y*.16,seed+4)-.25*(e/w);if(b==0)t=1.7;else if(b==1)t=.6;let col=sh([88,86,100],t);if((y+u*2+seed*3)%19<2&&e>3)col=sh(col,1.5);const k=crk?.[y*w+x];if(k==2)return wob(y*.12,2,seed)>.42?[...TEAL,1]:[20,20,26,0];if(k==1)col=sh(col,.6);if(wob(x*.25,y*.2,seed+8)>.8)col=mix(col,[126,78,58],.6);return[...col,0]}};
const cracksOf=(w,h,seed)=>{const g=new Uint8Array(w*h);let x=w*.5;for(let y=0;y<h;y++){x+=(wob(y*.5,2,seed)-.5)*1.6;const X=cl(Math.round(x),3,w-4);g[y*w+X]=2;if(y%9==4)for(let k=1;k<4;k++){const Q=X+(y%2?k:-k),Y=y+k;if(Q>2&&Q<w-2&&Y<h)g[Y*w+Q]=1}}return g};
const BL=[[36.5,2.5,6],[39,-4,8],[39.2,-10.5,7.5],[36.6,-16.5,6.5],[32,-21,5],[26.5,-23.6,3.5],[21,-24.2,2]];
for(let i=1;i<BL.length;i++){const[y0,z0,w0]=BL[i-1],[y1,z1,w1]=BL[i],dy=y1-y0,dz=z1-z0,l=Math.hypot(dy,dz),w=Math.round((w0+w1))/2,h=Math.round((l+1.4)*2)/2,a=Math.atan2(dz,dy)*180/Math.PI,p=G([0,(y0+y1)/2,(z0+z1)/2]);C('scythe',[p[0]-.5,p[1]-h/2,p[2]-w/2],[1,h,w],iron(i+3,-1),{px:2,rot:[a,0,0],name:'blade'})}
// the spine: splinters of other blades set along the back
for(const[y,z,l,a]of[[42,-3,5,-28],[42.6,-9,4,-52],[40.4,-15.4,4.5,-74],[35.6,-20.8,3.5,-104]]){const p=G([0,y,z]);C('scythe',[p[0]-.25,p[1]-l/2,p[2]-1],[.5,l,2],horn(.5,1,{flip:true}),{rot:[a,0,0]})}
C('scythe',G([-.5,34,1.5]),[1,3,6.5],iron(12,1),{rot:[-28,0,0],pivot:G([0,36,1])});C('scythe',G([-1.5,34.5,-1.75]),[3,3.5,3.5],iron(13,1));
B('scythe_rag_fine','scythe',G([0,31.5,0]));C('scythe_rag_fine',G([.9,20.5,-1.75]),[0,11,3.5],(f,w,h)=>(x,y)=>{const l=h*(.55+.45*wob(x*.7,1,33));return y>=l?null:y>l-2?[...SOOT,0]:[...sh(P.MADDER[2+(x%3==1?1:0)],1-.25*(y/h)),0]});
B('scythe_heel','scythe',G([0,35,-1.5]));B('scythe_edge','scythe',G([0,33.6,-13]));B('scythe_point','scythe',G([0,22,-24]));B('scythe_butt','scythe',G([0,-25,0]));
root(S('3','scythe'),[G([.8,2,.8]),G([1.4,6,-1]),G([-1.2,10,-1.2]),G([-1.4,14,1.2]),G([1.2,18,1.4])],1,.5,240);
let k=0;for(const b of m.bones)for(const c of b.cubes)if(c.name!='banner'&&c.px<4)c.inflate=+(c.inflate+(k++%9)*.004).toFixed(3);
// where light and dust hang: the heel of the blade, its middle, its point and the butt are on the scythe
B('cast','chest',[0,32,-3.2]);B('heart','chest',[0,32.8,-2.8]);B('claw_palm','hand_left',[-ARMX,14.4,-1.5]);
m.pack();solid(m);anims(m);story(m);return m}

/** GeckoLib cuts a glowing pixel out of the base texture and draws it from the mask alone: every one is solid or none. */
function solid(m){const g=m.glow;for(let i=0;i<g.length;i+=4)if(g[i+3]>=112){g.set(m.tex.subarray(i,i+3),i);g[i+3]=255}else g.fill(0,i,i+4)}
/** The texels of the banner that may glimmer. */
export function embers(m){const e=new Uint8ClampedArray(m.tex.length);for(const b of m.bones)if(/banner|sail|shred/.test(b.name))for(const c of b.cubes){const w=2*(c.size[0]+c.size[2])*c.px,h=(c.size[1]+c.size[2])*c.px;
  for(let y=c.uv[1];y<c.uv[1]+h;y++)for(let x=c.uv[0];x<c.uv[0]+w;x++){const i=(y*m.tw+x)*4;if(m.tex[i+3]&&P.RIM.every((v,k)=>m.tex[i+k]==v)){const k=.35+.65*wob(x*1.3,y*1.3,77);e.set([255*k,84*k,36*k,255],i)}}}return e}

/** The game gets her at four times the size, as the other files of this mod; her renderer draws at SIZE/K. Her head has
 * finer steps than whole units there: faces are laid out one by one, so GeckoLib doesn't need them whole. */
export const K=4;const THIN=.4;
function scaled(m){const n=v=>+(v*K).toFixed(3),k=v=>v.map(n),g=m.geo(),d=g['minecraft:geometry'][0].description;
 Object.assign(d,{visible_bounds_width:9,visible_bounds_height:9,visible_bounds_offset:[0,3,0]});
 for(const b of g['minecraft:geometry'][0].bones){b.pivot=k(b.pivot);for(const c of b.cubes){c.origin=k(c.origin);c.size=k(c.size);
  // Both sides of a cloth without depth would be drawn in one plane, and flicker through each other.
  c.size.forEach((v,i)=>{if(!v){c.size[i]=THIN;c.origin[i]=+(c.origin[i]-THIN/2).toFixed(3)}});if(c.pivot)c.pivot=k(c.pivot);if(c.inflate)c.inflate=n(c.inflate)}}
 const a=m.gecko();for(const A of Object.values(a.animations))for(const ch of Object.values(A.bones))for(const q of Object.values(ch.position||{}))q.vector=k(q.vector);
 return{g,a}}
export function write(m){const art=new URL('../',import.meta.url),assets=new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url),data=new URL('../../src/main/resources/data/slop_bosses/slop_combat/',import.meta.url),drawn=m.bbmodel();
 // the moves of her fight are paths in scripts, too close together to be worked on by hand
 const moves=fight(m);for(const[n,x]of Object.entries(moves))m.anims['fight_'+n]=x.clip;
 const{g,a}=scaled(m);
 const f=(base,n,d)=>{const u=new URL(n,base);fs.mkdirSync(new URL('.',u),{recursive:true});fs.writeFileSync(u,n.endsWith('.json')?String(d).trimEnd()+'\n':d)};
 f(art,'aveline.bbmodel',JSON.stringify(drawn));f(assets,'geo/entity/aveline.geo.json',JSON.stringify(g));f(assets,'animations/entity/aveline.animation.json',JSON.stringify(a));
 f(assets,'textures/entity/aveline.png',png(m.tw,m.th,m.tex));f(assets,'textures/entity/aveline_glowmask.png',png(m.tw,m.th,m.glow));f(assets,'textures/entity/aveline_embers.png',png(m.tw,m.th,embers(m)));
 for(const[n,x]of Object.entries(moves)){f(data,`graph/aveline/${n}.json`,JSON.stringify(x.graph,null,1));f(data,`path/aveline/${n}.json`,JSON.stringify(x.path));f(assets,`move/aveline/${n}.json`,JSON.stringify(x.scene))}
 f(assets,'textures/effect/aveline_streaks.png',png(2048,64,streaks()));f(assets,'textures/effect/aveline_glow.png',png(64,64,glow()));
 console.log('boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture',m.tw+'x'+m.th,'rows used',m.used)}
