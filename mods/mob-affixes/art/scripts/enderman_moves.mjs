// Animations and registration of the looks from Leather to Diamond. Stillness is the horror: long nothing, then one
// movement that is too fast or too small. Angles are in Blockbench's axes: +x swings a hanging limb forward.
import fs from'node:fs';import{png,FACES}from'./lib.mjs';import{wave}from'./kit.mjs';
import{solid}from'./enderman_lib.mjs';
const SIDES=[[1,'right'],[-1,'left']];
const bone=(m,n)=>m.bones.find(b=>b.name==n);
const at=(m,n,p)=>{const M=m.matrix(bone(m,n));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};

// ---- parts that only the game brings out, and Gold's eyes in its shroud. Plain colors, so nothing else is repainted.
/** The front-most drape at (x, y): its bone and depth. */
function cloth(quads,x,y){let best=null;for(const q of quads){if(!/^(mantle|waist)_/.test(q.b)||q.n[2]>-.5)continue;const X=q.p.map(p=>p[0]),Y=q.p.map(p=>p[1]);
 if(x<Math.min(...X)||x>Math.max(...X)||y<Math.min(...Y)||y>Math.max(...Y))continue;const z=Math.min(...q.p.map(p=>p[2]));if(!best||z<best.z)best={b:q.b,z}}return best}
export function extras(m,t,{sh:S,sx,hy,hip}){
 const had=new Set(m.bones.flatMap(b=>b.cubes)),quads=t==1?m.quads():[];
 // splinters that gather round it, one at a time, before a move
 if(t>1)[[-(sx+7),S-4,-3,[1,4,1],25,[150,100,240]],[sx+8,S+3,-2,[2,3,1],-35,[176,130,255]],[-(sx+4),hy+9,-1,[1,3,1],40,[200,170,255]],[sx+5,hy+13,-2,[2,2,1],45,[232,196,255]]].forEach(([x,y,z,size,rz,c],i)=>{
  const n='warn_'+(i+1);m.bone(n,'torso',[x,y,z]).cube(n,[x-size[0]/2,y-size[1]/2,z-size[2]/2],size,solid(c,1),{name:n,rot:[0,20,rz],pivot:[x,y,z]})});
 // Gold: small eyes further down in the shroud, that are not its own
 if(t==1)[[3.6,hip+8,1.6],[-3.4,hip+1,1.2]].forEach(([x,y,gap],i)=>{const hit=[x,x-.6,x+.6].map(v=>cloth(quads,v,y)).find(Boolean);if(!hit)throw Error('no cloth at '+x+' '+y);
  const n='peer_'+(i+1),z=hit.z-.15;m.bone(n,hit.b,[x,y,z]);for(const d of[-gap/2,gap/2])m.cube(n,[x+d-.5,y-.5,z-.5],[1,1,1],solid(i?[150,138,184]:[222,214,246],.9),{name:n,inflate:-.22})});
 // packed below what is there, without packing again
 let u=0,v=m.used,row=0;for(const c of m.bones.flatMap(b=>b.cubes).filter(c=>!had.has(c))){const[w,h,d]=c.size,W=2*(w+d),H=h+d;if(u+W>m.tw){u=0;v+=row;row=0}if(v+H>m.th)throw Error('texture full');c.uv=[u,v];u+=W;row=Math.max(row,H);
  for(const[f,F]of Object.entries(FACES)){const[x,y,fw,fh]=F.r(w,h,d),p=c.mat(f,fw,fh,m.r,c);for(let j=0;j<fh;j++)for(let i=0;i<fw;i++){const[r,g,b,gl]=p(i,j),k=((c.uv[1]+y+j)*m.tw+c.uv[0]+x+i)*4;m.tex.set([r,g,b,255],k);if(gl)m.glow.set([r,g,b,255*gl],k)}}}
 m.used=v+row}

/** Gives the claws and the shoulders bones of their own, so anger can move them and nothing else. */
export function joints(m,t,{sh:S}){const move=(from,name,parent,pivot,test)=>{const cubes=from.cubes.filter(test);if(!cubes.length)return;from.cubes=from.cubes.filter(c=>!test(c));m.bone(name,parent,pivot);bone(m,name).cubes=cubes};
 for(const[s,n]of SIDES){const hand=bone(m,'hand_'+n),h=hand.pivot,long=t==2&&s>0;
  move(hand,'claws_'+n,'hand_'+n,long?[12.6,1,-6]:[h[0],h[1]-2.2,h[2]-.5],c=>/^(claw|thumb)_/.test(c.name));
  move(bone(m,'torso'),'hackle_'+n,'torso',[0,S+.5,0],c=>c.name=='shoulder'&&Math.sign(c.from[0]+c.size[0]/2)==s)}}
/** Iron's long hand was sunk in the floor: raises it until the fingers only touch. */
export function unsink(m,t){if(t!=2)return;const parts=['hand_right','claws_right','item_right'].map(n=>bone(m,n));
 const up=-Math.min(...m.quads().filter(q=>q.b=='hand_right'||q.b=='claws_right').flatMap(q=>q.p.map(p=>p[1])));
 for(const b of parts){b.pivot=[b.pivot[0],b.pivot[1]+up,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+up,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+up,c.pivot[2]]}}}

// ---- reaching: turns some joints until a point of a bone is where it should be
export function reach(m,joints,end,target,base={}){const v=joints.map(j=>j[2]??0),pose=()=>{const o=JSON.parse(JSON.stringify(base));joints.forEach(([b,axis],i)=>{((o[b]??={}).r??=[0,0,0])[axis]+=v[i]});return o};
 const err=()=>{m.pose=pose();const p=at(m,end,bone(m,end).pivot);return Math.hypot(...p.map((q,i)=>q-target[i]))+v.reduce((n,a)=>n+Math.abs(a),0)*.002};
 let best=err();for(let step=32;step>.2;step/=2){let moved=true;for(let n=0;moved&&n<40;n++){moved=false;for(let i=0;i<v.length;i++)for(const d of[step,-step]){const[,,,lo=-170,hi=170]=joints[i],was=v[i];v[i]=Math.max(lo,Math.min(hi,was+d));const e=err();if(e<best-1e-3){best=e;moved=true}else v[i]=was}}}
 m.pose=null;return Object.fromEntries(joints.map(([b],i)=>[b,[0,0,0]]).map(([b])=>[b,(()=>{const r=[0,0,0];joints.forEach(([q,a],i)=>{if(q==b)r[a]=+v[i].toFixed(1)});return r})()]))}
/** The pose of one arm that puts the grip at a point: {arm_n: [x,y,z], forearm_n: ..}. */
const arm=(m,n,target)=>reach(m,[['arm_'+n,0,20],['arm_'+n,2],['forearm_'+n,0,30,0,150]],'item_'+n,target);

// ---- keys. A track is [[second, [x, y, z]], ..]; zero is rest.
const K=(...ks)=>ks.map(([t,v])=>[+t.toFixed(4),v||[0,0,0]]);
const only=(m,o)=>Object.fromEntries(Object.entries(o).filter(([b])=>bone(m,b)));
const once=(m,length,keys)=>({length,loop:'once',keys:only(m,keys)});

// ---- walk: the feet are placed first and the legs follow, so nothing slides. It crouches a little and does not bob.
// Ground speed in pixels a second is 16 * 43.17 * attribute^2: 62 at the enderman's 0.3, 140 once provoked (+0.15).
export const SPEED={walk:62,run:140};
export const GAIT={walk:[{half:11,drop:3},{half:11.5,drop:3.2},{half:12,drop:3.5},{half:14,drop:4}],
 // provoked: low, with long reaching strides and both feet off the ground between them
 run:[{half:15,drop:7},{half:15.5,drop:7},{half:16,drop:7.5},{half:18,drop:8}]};
function gait(m,t,kind){const run=kind=='run',{half,drop}=GAIT[kind][t],share=run?.34:.53,len=+(2*half/(share*SPEED[kind])).toFixed(3),N=20,keys={};
 const names=['leg_','shin_','foot_'],legs={};
 for(const[s,n]of SIDES){const A=bone(m,'foot_'+n).pivot,out=names.map(()=>[]);let guess=[10,-20];
  for(let i=0;i<=N;i++){// the left foot comes a little early: an uneven step
   const u=(i/N+(s>0?0:run?.5:.46))%1,swing=u>=share,w=swing?(u-share)/(1-share):u/share;
   const z=A[2]+(swing?half-2*half*(w*w*(3-2*w)):-half+2*half*w),y=A[1]+(swing?Math.sin(Math.PI*w)*(run?(s>0?8:6):s>0?4:2.6):0);
   const base={root:{p:[0,-drop,0]}};const o=reach(m,[['leg_'+n,0,guess[0],-80,80],['shin_'+n,0,guess[1],-140,0]],'foot_'+n,[A[0],y,z],base);
   guess=[o['leg_'+n][0],o['shin_'+n][0]];const time=+(len*i/N).toFixed(4);
   out[0].push([time,o['leg_'+n]]);out[1].push([time,o['shin_'+n]]);out[2].push([time,[+(-guess[0]-guess[1]).toFixed(1),0,0]])}
  names.forEach((b,i)=>legs[b+n]={r:out[i]})}
 Object.assign(keys,legs,{root:{p:K([0,[0,-drop,0]],[len,[0,-drop,0]])}});
 // above the hips almost nothing moves: that is what is wrong with it
 const hold=v=>({r:K([0,v],[len,v])}),lean=run?[-22,-22,-20,-18][t]:[-7,-9,-10,-6][t];
 keys.torso=hold([lean,0,0]);keys.head=hold([-lean,0,run?0:[5,0,-6,0][t]]);
 for(const[s,n]of SIDES){keys['arm_'+n]={r:[0,.25,.5,.75,1].map((u,i)=>[+(len*u).toFixed(4),[run?58+[0,4,0,-4,0][i]*s:-6+(s>0?[0,2,0,-1,0]:[0,0,-1,0,0])[i],0,s*(run?6:3)]])};keys['forearm_'+n]=hold([run?14:t==3?16:4,0,0])}
 if(t==2){const base={root:{p:[0,-drop,0]},torso:{r:[lean,0,0]}};let trail;
  // the lowest point of the hand rests on the floor
  for(let y=1;y<14;y+=.25){trail=reach(m,[['arm_right',0,-20],['arm_right',2,6],['forearm_right',0,-4]],'item_right',[14.5,y,7],base);
   m.pose={...base,...Object.fromEntries(Object.entries(trail).map(([b,r])=>[b,{r}]))};const low=Math.min(...m.quads().filter(q=>q.b=='hand_right'||q.b=='claws_right').flatMap(q=>q.p.map(p=>p[1])));m.pose=null;if(low>-.3)break}
  keys.arm_right=hold(trail.arm_right);keys.forearm_right=hold(trail.forearm_right)}
 for(const b of m.bones)if(/^(mantle|waist)_/.test(b.name)){const back=b.pivot[2]>0?-1:1,side=/side/.test(b.name),s=Math.sign(b.pivot[0])||1,ph=b.pivot[0]*1.3+b.pivot[2];
  keys[b.name]={r:[0,.25,.5,.75,1].map(u=>{const v=Math.sin(u*2*Math.PI+ph)-Math.sin(ph);return[+(len*u).toFixed(4),side?[0,0,s*(3+v*1.5)]:[back*((run?22:[7,5,9,4][t])+v*(run?4:1.5)),0,0]]})}}
 return{length:len,loop:'loop',keys:only(m,keys)}}

// ---- idle: nothing for seconds, then one thing
function idle(m,t){const len=[5,6.5,8,10][t],keys={};
 for(const[i,b]of m.bones.filter(b=>/^(mantle|waist)_/.test(b.name)).entries()){const s=Math.sign(b.pivot[0])||1,a=[1.1,.8,.6,.3][t];keys[b.name]={r:wave(len,(x,c)=>{const v=x*Math.cos(i*2.4)+(c-1)*Math.sin(i*2.4);return[v*a*(b.pivot[2]>0?-.6:.6),0,s*v*a*.5]},8)}}
 const R=(...ks)=>({r:K(...ks)}),p=(...ks)=>({p:K(...ks)});
 if(t==0){keys.head=R([0],[3],[3.07,[0,0,-14]],[4,[0,0,-14]],[5]);keys.hand_right=R([0],[1.5],[1.56,[-22,0,0]],[1.66],[5])}
 if(t==1){keys.head=R([0],[4],[4.08,[0,0,13]],[5.6,[0,0,13]],[6.5]);
  keys.head_left=p([0],[4],[4.05,[0,-.9,0]],[5.5,[0,-.9,0]],[5.56],[6.5]);
  for(const[n,a]of[['peer_1',2],['peer_2',5.1]])keys[n]={s:[[0,1],[a,1],[a+.05,0],[a+.2,0],[a+.25,1],[6.5,1]]}}
 if(t==2){keys.hand_right=R([0],[5],[5.06,[0,0,20]],[5.12,[0,0,-6]],[5.18,[0,0,14]],[5.24],[8]);keys.arm_right=R([0],[5.5],[7,[0,0,4]],[8]);keys.head=R([0],[2.4],[2.46,[0,0,8]],[2.52],[8])}
 if(t==3){keys.inner_hand_left=p([0],[6],[6.05,[-.9,0,0]],[7,[-.9,0,0]],[10]);keys.head=R([0],[6],[6.6],[8.6,[0,0,-7]],[10])}
 return{length:len,loop:'loop',keys:only(m,keys)}}

// ---- what is done to it, and what it does
function hurt(m,t){const k={torso:{r:K([0],[.04,[14,0,0]],[.14,[13,0,0]],[.35])},head:{r:K([0],[.04,[-10,0,[14,-14,10,-9][t]]],[.14,[-9,0,[13,-13,9,-8][t]]],[.35])}};
 for(const[s,n]of SIDES){k['head_'+n]={p:K([0],[.04,[s*1.3,0,0]],[.14,[s*1.2,0,0]],[.3])};k['inner_hand_'+n]={p:K([0],[.04,[s*.9,0,0]],[.35])}}
 return once(m,.35,k)}
/** It goes still, splits, and is drawn into the hole it was. The game removes it after 20 ticks, so it is over
 * before then, blend included. */
function death(m,t,{sh:S,hip}){const rise=(S-hip)*.55,k={torso:{r:K([0],[.045,[20,0,0]],[.41,[20,0,0]],[.525,[-25,0,0]],[.9,[-55,0,8]])},
  head:{r:K([0],[.045,[-6,0,16]],[.41,[-6,0,16]],[.465,[0,0,-20]],[.9,[0,0,-35]])},
  body:{p:K([0],[.45],[.86,[0,rise,0]],[.9,[0,rise,0]]),s:[[0,1],[.465,1],[.64,.7],[.79,.2],[.9,.03]]}};
 for(const[s,n]of SIDES){k['head_'+n]={p:K([0],[.045,[s*2,0,0]],[.41,[s*2.4,0,0]],[.9,[s*3,0,0]]),r:K([0],[.045,[0,0,-s*14]],[.9,[0,0,-s*24]])};
  k['arm_'+n]={r:K([0],[.41],[.56,[35,0,-s*14]],[.9,[70,0,-s*26]])};k['forearm_'+n]={r:K([0],[.41],[.56,[50,0,0]],[.9,[95,0,0]])};
  k['leg_'+n]={r:K([0],[.41],[.6,[35,0,s*5]],[.9,[60,0,s*8]])};k['shin_'+n]={r:K([0],[.41],[.6,[-70,0,0]],[.9,[-120,0,0]])};
  k['inner_hand_'+n]={p:K([0],[.41],[.49,[s*3,0,0]],[.9,[s*5,0,0]])}}
 return{length:.9,loop:'hold',keys:only(m,k)}}
function attack(m,t){const k={},T=(...ks)=>({r:K(...ks)});
 const swipe=(n,s,far)=>{k['arm_'+n]=T([0],[.14,[-30,0,s*22]],[.18,[-32,0,s*23]],[.24,[far,0,-s*6]],[.34,[far-4,0,-s*8]],[.55]);
  k['forearm_'+n]=T([0],[.14,[55,0,0]],[.18,[58,0,0]],[.24,[8,0,0]],[.34,[10,0,0]],[.55]);k['hand_'+n]=T([0],[.18,[-20,0,0]],[.24,[28,0,0]],[.34,[24,0,0]],[.55])};
 const twist=[-16,16,-12,0][t];
 k.torso=T([0],[.18,[6,twist,0]],[.24,[-14,-twist,0]],[.34,[-13,-twist,0]],[.55]);
 // the head does not turn with the body: it stays on whom it strikes
 k.head=T([0],[.18,[-6,-twist,0]],[.24,[14,twist,0]],[.34,[13,twist,0]],[.55]);
 if(t==0)swipe('right',1,95);if(t==1)swipe('left',-1,95);if(t==2){swipe('right',1,105);swipe('left',-1,30)}if(t==3){swipe('right',1,88);swipe('left',-1,88)}
 return once(m,.55,k)}
function angry(m,t){const k={},len=1.6,held=(v,jerk)=>K([0,v],[1,v],[1.04,jerk],[1.09,v],[1.13,jerk],[1.18,v],[len,v]);
 for(const[s,n]of SIDES){const r=[0,-s*7,-s*13],p=[s*1.7,0,0];k['head_'+n]={r:held(r,[0,-s*9,-s*19]),p:held(p,[s*2.4,0,0])}}
 for(const[s,n]of SIDES){const flat=t==2&&s>0,c=flat?[0,16,0]:[35,0,s*12];k['claws_'+n]={r:held(c,flat?[0,30,0]:[55,0,s*22])};const h=[0,0,s*13];k['hackle_'+n]={r:held(h,[0,0,s*18])}}
 return{length:len,loop:'loop',keys:only(m,k)}}
function carry(m,t,{sh:S}){const keys={},target=s=>[s*5.4,S-14,-11.5];
 m.anims={};for(const[s,n]of SIDES){const o=arm(m,n,target(s));o['hand_'+n]=[8,0,0];for(const[b,v]of Object.entries(o))keys[b]={r:K([0,v],[1,v])}}
 return{length:1,loop:'loop',keys}}

// ---- abilities (#18). Strikes: rift_step 1.5, stray_orb 1, glance 1.5, undertow 1.5 seconds, as their wind-ups.
export const STRIKES=[{},{},{rift_step:1.5,stray_orb:1},{rift_step:1.5,stray_orb:1,glance:1.5,undertow:1.5}];
function abilities(m,t,{sh:S,sx}){if(t<2)return{};const out={},T=(...ks)=>({r:K(...ks)}),P=(...ks)=>({p:K(...ks)});
 // the arms reach for points; a track is one of those poses at each time
 const hand=(keys,n,list)=>{const poses=list.map(([time,target,extra])=>[time,target?arm(m,n,target):null,extra]);
  for(const b of['arm_'+n,'forearm_'+n])keys[b]={r:K(...poses.map(([time,o])=>[time,o?.[b]]))};keys['hand_'+n]={r:K(...poses.map(([time,,extra])=>[time,extra]))}};
 // rift_step: it draws back, stops dead when the mark is set, and the blow has already landed as it arrives behind you
 {const k={torso:T([0],[.7,[10,22,0]],[1.4,[10,22,0]],[1.5,[-18,-26,0]],[1.72,[-17,-25,0]],[2.2]),
  head:T([0],[.7,[-4,-22,-16]],[1.4,[-4,-22,-16]],[1.5,[14,26,0]],[1.72,[13,25,0]],[2.2]),
  arm_right:T([0],[.7,[-48,0,26]],[1.4,[-52,0,28]],[1.5,[92,0,-12]],[1.72,[86,0,-14]],[2.2]),
  forearm_right:T([0],[.7,[62,0,0]],[1.4,[66,0,0]],[1.5,[6,0,0]],[1.72,[8,0,0]],[2.2]),
  hand_right:T([0],[1.4,[-30,0,0]],[1.5,[30,0,0]],[1.72,[26,0,0]],[2.2]),
  arm_left:T([0],[.7,[14,0,-14]],[1.4,[14,0,-14]],[1.5,[-30,0,-20]],[2.2])};
  out.rift_step=once(m,2.2,k)}
 // stray_orb: a shoulder hitches toward the tear at its right, the other hand reaches across and flicks what comes out
 {const k={torso:T([0],[.7,[4,-14,-5]],[.93,[4,-14,-5]],[1,[-6,10,3]],[1.25,[-5,9,3]],[1.8]),head:T([0],[.5,[0,-24,8]],[.93,[0,-24,8]],[1,[4,6,0]],[1.8])};
  hand(k,'left',[[0],[.6,[sx*.7,S-2,-9],[0,0,20]],[.93,[sx*.8,S-1,-8],[0,0,24]],[1,[-2,S-3,-19],[30,0,-20]],[1.25,[-3,S-4,-18],[26,0,-18]],[1.8]]);
  for(const[s,n]of SIDES)k['rift_'+n]=P([0],[.8,[s*1.8,0,0]],[1.1,[s*2.2,0,0]],[1.8]);
  if(t==3){delete k.rift_right;delete k.rift_left}
  out.stray_orb=once(m,1.8,k)}
 if(t<3)return out;
 // glance: long stillness, a tremor, and then the hands are gone from the face
 {const k={torso:T([0],[1.38,[5,0,0]],[1.5,[-10,0,0]],[2.5,[-10,0,0]],[2.9]),head:{r:K([0],[1.38,[-8,0,0]],[1.5,[10,0,0]],[2.5,[10,0,0]],[2.9]),p:K([0],[1.38],[1.5,[0,0,-1.5]],[2.5,[0,0,-1.5]],[2.9])}};
  for(const[s,n]of SIDES){const away=[s*5,s>0?-3:3,-.5],tremble=[[1,[0,0,0]],[1.08,[s*.4,0,0]],[1.14,[0,0,0]],[1.24,[s*.5,0,0]],[1.3,[0,0,0]]];
   k['inner_hand_'+n]={p:K([0],...tremble,[1.38],[1.5,away],[2.5,away],[2.9]),r:K([0],[1.38],[1.5,[0,-s*22,s*16]],[2.5,[0,-s*22,s*16]],[2.9])};
   k['rift_'+n]=T([0],[1.38],[1.5,[0,0,s*9]],[2.5,[0,0,s*9]],[2.9]);
   k['arm_'+n]=T([0],[1.38,[-8,0,s*4]],[1.5,[-14,0,s*22]],[2.5,[-14,0,s*22]],[2.9]);k['hand_'+n]=T([0],[1.5,[-26,0,s*16]],[2.5,[-26,0,s*16]],[2.9])}
  out.glance=once(m,2.9,k)}
 // undertow: both of its own hands go out to the place, hold it, and tear it down
 {const k={torso:T([0],[.9,[-12,0,0]],[1.4,[-13,0,0]],[1.5,[9,0,0]],[1.75,[8,0,0]],[2.1]),head:T([0],[.9,[12,0,9]],[1.4,[13,0,9]],[1.5,[-9,0,0]],[2.1])};
  for(const[s,n]of SIDES)hand(k,n,[[0],[.9,[s*3,S-11,-24],[24,0,s*20]],[1.4,[s*2,S-10,-25],[28,0,s*24]],[1.5,[s*13,S-24,-9],[-24,0,-s*10]],[1.75,[s*13,S-25,-8],[-20,0,-s*8]],[2.1]]);
  out.undertow=once(m,2.1,k)}
 return out}

export function animate(m,t,P){const hold=carry(m,t,P),ab=abilities(m,t,P);
 m.anims={idle:idle(m,t),walk:gait(m,t,'walk'),run:gait(m,t,'run'),attack:attack(m,t),hurt:hurt(m,t),death:death(m,t,P),angry:angry(m,t),carry:hold,...ab};
 // the block sits between the two grips of the carrying pose
 m.pose=m.sample('carry',0);const h=SIDES.map(([,n])=>at(m,'item_'+n,bone(m,'item_'+n).pivot));m.pose=null;
 bone(m,'carried_block').pivot=[0,+((h[0][1]+h[1][1])/2).toFixed(1),+((h[0][2]+h[1][2])/2).toFixed(1)];
 return m.anims}

// ---- registration, in the layout that install.sh of #22 copies (out/assets, out/looks)
export function register(m,t,size){const mob='enderman',look=m.id,
 settings={size,strikes:STRIKES[t],speeds:{walk:SPEED.walk/16,run:SPEED.run/16},tracking:{bone:'look',range:24,yaw:130,pitch:35},
  ...(t>1?{warnings:{default:[1,2,3,4].map(i=>['warn_'+i])}}:{})};
 for(const[f,data]of[[`assets/looks/${mob}/${look}.json`,JSON.stringify(settings,null,2)+'\n'],[`assets/geo/look/${mob}/${look}.geo.json`,JSON.stringify(m.geo())],
  [`assets/textures/entity/look/${mob}/${look}.png`,png(m.tw,m.th,m.tex)],[`assets/textures/entity/look/${mob}/${look}_glowmask.png`,png(m.tw,m.th,m.glow)],
  [`assets/animations/look/${mob}/${look}.animation.json`,JSON.stringify(m.gecko())],[`looks/${mob}/${look}.bbmodel`,JSON.stringify(m.bbmodel())]]){
  fs.mkdirSync('out/'+f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync('out/'+f,data)}
 for(const b of Object.values(m.anims))if(b.keys.look)throw Error(look+': look is turned by the game')}
