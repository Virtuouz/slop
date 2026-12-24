// The animations of the zombie from Leather to Diamond (#24, #15): dead weight. Leather digs itself along, Gold's roots
// tug at him, Iron sloshes, and on Diamond the girl's head moves when his does not; her hands never let go.
// Rotations are added to the bone's own: +x raises a hanging arm or swings a foot forward, -x bends the back forward.
import{Model}from'./kit.mjs';
import*as Z from'./zombie_lib.mjs';

const sides=[[1,'right'],[-1,'left']];
/** A move's second of the strike; the animation's blow falls on it. Wind-ups are the ability's own (#15). */
export const STRIKES={grave_slam:1,short_chain:1.5};
/** What each look's settings file says (buried and rise are states, not moves), for the looks system (#22). Higher tiers inherit the animations below them. */
export const SETTINGS={leather:{size:1},gold:{size:1.1,tracking:{yaw:90}},iron:{size:1.25,tracking:{yaw:90},strikes:{grave_slam:1},parts:{plate_lost:{hide:['rust_plate']}}},
 diamond:{size:1.5,tracking:{yaw:90},strikes:{grave_slam:1,short_chain:1.5}}};

const ease=f=>f*f*(3-2*f);
/** Value at u from [[time, value], ...]: eased from key to key; a third entry of 'in' speeds up into its key. */
const at=(keys,u)=>{let i=keys.findIndex(k=>k[0]>u);if(i<0)return keys.at(-1)[1];if(!i)return keys[0][1];const a=keys[i-1],b=keys[i],f=(u-a[0])/(b[0]-a[0]),g=b[2]=='in'?f*f:ease(f);
 return typeof a[1]=='number'?a[1]+(b[1]-a[1])*g:a[1].map((v,k)=>v+(b[1][k]-v)*g)};
const vec=v=>typeof v=='number'?[v,0,0]:v;
/** An animation: tracks maps 'bone' (rotation), 'bone.p' or 'bone.s' to a list of keys or to a function of time. */
function make(len,loop,tracks,step=20){const n=Math.max(8,Math.round(len*step)),keys={};
 for(const[id,tr]of Object.entries(tracks)){const[bone,ch='r']=id.split('.');(keys[bone]||={})[ch]=[...Array(n+1)].map((_,k)=>{const t=+(len*k/n).toFixed(4),v=typeof tr=='function'?tr(t):at(tr,t);
   return[t,ch=='s'?v:vec(v).map(x=>+x.toFixed(2))]})}
 return{length:len,loop,keys}}
const sin=(u,ph=0)=>Math.sin((u+ph)*2*Math.PI),cos=(u,ph=0)=>Math.cos((u+ph)*2*Math.PI),frac=u=>((u%1)+1)%1;

/** The face stays with whoever it watches: the head takes back what the bones above it turn. tilt(t): its own. */
function lockHead(m,A,tilt){m.anims={t:A};const ks=A.keys.torso?.r||[[0,[0,0,0]],[A.length,[0,0,0]]];
 A.keys.head={r:ks.map(([t])=>{const p=m.sample('t',t),e=tilt?tilt(t):[0,0,0];return[t,[0,1,2].map(i=>+(e[i]-['body','torso'].reduce((v,b)=>v+(p[b]?.r?.[i]||0),0)).toFixed(2))]})};m.anims=null}
/** Chains hang straight down however arm and back are bent, and swing a little late. */
function hangChains(m,A,swing){m.anims={t:A};const n=16,len=A.length;
 for(const[s,side]of sides){const a=[],b=[];for(let k=0;k<=n;k++){const t=+(len*k/n).toFixed(4),pose=m.sample('t',t);let x=0,z=0;
   for(let bo=m.bones.find(q=>q.name=='forearm_'+side);bo;bo=m.bones.find(q=>q.name==bo.parent)){x+=bo.rotation[0]+(pose[bo.name]?.r?.[0]||0);z+=pose[bo.name]?.r?.[2]||0}
   const w=Math.sin(k/n*2*Math.PI-(s>0?2.4:.9));a.push([t,[+(-x+w*swing*.4).toFixed(2),0,+(-z+w*swing).toFixed(2)]]);b.push([t,[0,0,+(Math.sin(k/n*2*Math.PI-(s>0?3.3:1.8))*swing*.7).toFixed(2)]])}
  m.anims=null;A.keys['chain_'+side]={r:a};A.keys['chain_'+side+'_2']={r:b};m.anims={t:A}}m.anims=null}

/** The walks: speed in blocks a second (a zombie does about 2.3, and the game plays a walk up to twice as fast), the
 * cycle in seconds, and for each leg how much of it the foot is down and how high it lifts. The left leg lands `late`
 * into the cycle. */
export const GAITS=[
 {speed:1.9,len:.9,late:.56,right:[.62,3.6],left:[.46,2]},    // Leather limps: short on the left
 {speed:1.9,len:.95,late:.5,right:[.55,4],left:[.55,.9]},     // Gold drags the left foot, barely off the ground
 {speed:1.95,len:.95,late:.48,right:[.52,3.4],left:[.6,2.2]}, // Iron is slow to get the swollen leg up
 {speed:2.1,len:1.15,late:.5,right:[.55,4.5],left:[.55,3.8]}];// Diamond treads under two
// the game plays each walk at the mob's real speed over this one
['leather','gold','iron','diamond'].forEach((n,t)=>SETTINGS[n].speeds={walk:GAITS[t].speed});

const still=len=>({'gullet.s':[[0,0],[len,0]]});

// ---------------------------------------------------------------- idle
function idle(m,t){const len=[3.2,3.8,4.2,4.8][t],u=x=>x/len,breath=[1.6,1.4,2.6,1.8][t];
 const T={torso:x=>[sin(u(x))*breath,0,sin(u(x))*.6],'body.p':x=>[0,sin(u(x),.1)*.3-.3,0],grave:x=>[cos(u(x))*1.2,0,sin(u(x))*1.5],...still(len)};
 if(t<3)for(const[s,n]of sides){T['arm_'+n]=x=>[sin(u(x),s>0?0:.18)*3,0,s*3];T['forearm_'+n]=x=>[6+sin(u(x),s>0?.1:.34)*3,0,0]}
 // the dead twitch, each in its own place
 const jerk=(from,peak)=>x=>at([[0,0],[len*from,0],[len*(from+.04),peak,'in'],[len*(from+.12),peak*.6],[len*(from+.3),0],[len,0]],x);
 if(t==0){const j=jerk(.55,1);T.forearm_right=x=>[6+sin(u(x),.1)*3+j(x)*46,0,0];T.arm_right=x=>[sin(u(x))*3+j(x)*14,0,3];T.torso=x=>[sin(u(x))*breath-j(x)*4,j(x)*5,sin(u(x))*.6]}
 if(t==1){const j=jerk(.62,1);T.torso=x=>[sin(u(x))*breath+j(x)*11,-j(x)*6,sin(u(x))*.6+j(x)*3];T['body.p']=x=>[0,sin(u(x),.1)*.3-.3,j(x)*1.2];T.arm_left=x=>[sin(u(x),.18)*3-j(x)*24,0,-3-j(x)*8];T['grave.p']=x=>[0,0,-j(x)*1.2]}
 if(t==2){T['gut.s']=x=>1+sin(u(x)*2,.3)*.025;T['gut.p']=x=>[sin(u(x),.25)*.5,sin(u(x)*2)*.35-.2,0];T.arm_left=x=>[sin(u(x),.3)*2,0,-3-sin(u(x))*2]}
 if(t==3){T.rider_head=[[0,[0,0,0]],[len*.3,[0,0,0]],[len*.46,[-6,-14,-13]],[len*.62,[-6,-14,-13]],[len*.68,[2,-4,-3],'in'],[len*.86,[0,0,0]],[len,[0,0,0]]];
  T.rider_leg_right=x=>[sin(u(x))*3,0,0];T.rider_leg_left=x=>[cos(u(x))*2-2,0,0]}
 const A=make(len,'loop',T,10);if(t<3)hangChains(m,A,3);
 // Leather to Iron tilt the head once, fast; on Diamond he holds his perfectly still
 lockHead(m,A,t<3?x=>[0,0,at([[0,0],[len*.55,0],[len*.6,[8,9,11][t]],[len*.86,[8,9,11][t]],[len*.93,0],[len,0]],x)]:null);return A}

// ---------------------------------------------------------------- walk: each tier's own dead weight
function walk(m,t){const G=GAITS[t],len=G.len,u=x=>x/len;let T,swing=8;
 // the weight drops onto each foot as it lands, and the body pitches after it
 const thud=(x,at_)=>{const v=frac(u(x)-at_);return v<.12?ease(v/.12):v<.5?1-ease((v-.12)/.38):0},fall=x=>thud(x,0)+thud(x,G.late)*(t==0?.55:1);
 if(t==0){// he claws the air and hauls himself after it, one arm and then, late, the other
  const claw=(ph,hi)=>x=>{const v=frac(u(x)+ph);return at([[0,[12,0]],[.34,[hi,8]],[.46,[hi-6,30]],[.82,[6,42]],[1,[12,0]]].map(([a,b])=>[a,[b[0],b[1],0]]),v)};
  const r=claw(0,100),l=claw(.45,82);
  T={arm_right:x=>[r(x)[0],0,4],forearm_right:x=>[r(x)[1],0,0],arm_left:x=>[l(x)[0],0,-4],forearm_left:x=>[l(x)[1],0,0],
   torso:x=>[-24-fall(x)*13,sin(u(x))*11,sin(u(x),.1)*7],body:x=>[0,sin(u(x))*7,sin(u(x))*5],grave:x=>[27+fall(x)*6,0,sin(u(x),.2)*4]}}
 else if(t==1){// the roots have him: every other step is held, then torn a little further loose
  const held=x=>at([[0,0],[.5,0],[.62,1,'in'],[.72,1],[.8,-.35,'in'],[.92,0],[1,0]],u(x));
  T={torso:x=>[-12-fall(x)*10+held(x)*14,-sin(u(x))*6-held(x)*9,held(x)*5],body:x=>[0,sin(u(x))*6,sin(u(x))*5],
   'grave.p':x=>[0,0,-held(x)*2.2],grave:x=>[-4-held(x)*6,0,at([[0,0],[.72,0],[.8,5,'in'],[.86,-3],[.93,1],[1,0]],u(x))],
   arm_right:x=>[-sin(u(x))*26+held(x)*22,0,5],arm_left:x=>[sin(u(x))*12-held(x)*30,0,-9-held(x)*10],forearm_right:x=>[18+sin(u(x),.2)*12+held(x)*26,0,0],forearm_left:x=>[24+sin(u(x),.4)*8,0,0]}}
 else if(t==2){// water moves in him after he has moved
  T={body:x=>[0,sin(u(x))*6,sin(u(x))*8+sin(u(x)*2,.1)*1.5],'body.p':x=>[sin(u(x))*1.3,0,0],
   torso:x=>[-9-fall(x)*9,-sin(u(x))*5,sin(u(x),-.1)*4],'gut.p':x=>[sin(u(x),-.22)*1.4,-fall((x-.12*len+len)%len)*1.3+.4,0],'gut.s':x=>1+sin(u(x)*2,-.3)*.045,
   arm_right:x=>[-sin(u(x))*24,0,6],forearm_right:x=>[18-sin(u(x),-.1)*12,0,0],arm_left:x=>[sin(u(x),-.16)*13-4,0,-6-Math.max(0,-sin(u(x),-.16))*8],forearm_left:x=>[6+sin(u(x),-.28)*8,0,0],
   grave:x=>[fall(x)*4-1.5,0,-sin(u(x),-.15)*5]};swing=13}
 else{// long heavy treads under two; his arms do not move from her hands, her head and legs come a beat late
  T={body:x=>[0,sin(u(x))*5,sin(u(x))*4],'body.p':x=>[sin(u(x))*.8,0,0],torso:x=>[-7-fall(x)*7,-sin(u(x))*4,sin(u(x))*2],
   grave:x=>[fall(x)*2-1,0,0],rider_head:x=>[-fall((x+len*.82)%len)*9+2,sin(u(x),-.2)*5,at([[0,-2],[.2,9,'in'],[.3,6],[.55,-8],[.66,-4],[1,-2]],u(x))],
   rider_leg_right:x=>[sin(u(x),-.22)*19,0,sin(u(x),-.3)*3],rider_leg_left:x=>[-sin(u(x),-.3)*17,0,sin(u(x),-.3)*3]}}
 const A=make(len,'loop',{...T,...still(len)},24);if(t<3)hangChains(m,A,swing);lockHead(m,A);return A}

/** Sets the legs, frame by frame, so that the foot that is down goes back at exactly the walk's speed, flat on the
 * ground, and sets the hips as high as the legs allow: low as a step opens, higher as the body passes over it. */
function plant(m,t,A){const G=GAITS[t],v=G.speed*16,len=G.len,n=Math.round(len*48),hip=m.bones.find(b=>b.name=='leg_right').pivot[1];
 const feet=sides.map(([s,side])=>{const shin=m.bones.find(b=>b.name=='shin_'+side),x=shin.cubes.find(c=>c.name=='foot'),[stance,lift]=G[side];
   return{side,stance,lift,late:s>0?0:G.late,S:v*stance*len,x:x.from[0]+x.size[0]/2,z0:x.from[2]+x.size[2]/2,a:0,b:-30}});
 // where a foot is in its cycle: z from under the hip, and how far off the ground
 const where=(F,u)=>{const p=frac(u-F.late);if(p<F.stance)return{z:-F.S/2+F.S*p/F.stance,y:0,down:1};const f=(p-F.stance)/(1-F.stance);
   // it leaves and lands at the ground's own speed, so it neither snags nor slaps
   const k=F.S*(1-F.stance)/F.stance,h=f*f*(3-2*f),z=F.S/2*(1-2*h)+k*(f*(1-f)*(1-2*f));return{z,y:F.lift*Math.sin(Math.PI*f),down:0}};
 const times=[...Array(n+1)].map((_,i)=>+(len*i/n).toFixed(4)),Smax=Math.max(...feet.map(F=>F.S)),base=Math.sqrt(Math.max(1,(hip-.2)**2-(Smax/2)**2))+.9;
 let hips=times.map(x=>Math.min(base,...feet.map(F=>{const w=where(F,x/len);return Math.sqrt(Math.max(1,(hip-.2)**2-w.z*w.z))+w.y*.7})));
 // smoothed, never higher than the legs reach
 for(let r=0;r<6;r++)hips=hips.map((h,i)=>Math.min(h,(hips[(i-1+n)%n]+h*2+hips[(i+1)%n])/4));
 const root=A.keys.root;root.p=times.map((x,i)=>[x,[0,+(hips[i]-hip).toFixed(3),0]]);
 const only=(side,re)=>{const off=m.bones.map(b=>[b,b.cubes]);for(const[b,c]of off)b.cubes=b.name=='shin_'+side||b.name=='shin_'+side+'_fine'?c.filter(q=>re.test(q.name)):[];return()=>{for(const[b,c]of off)b.cubes=c}};
 for(const F of feet){const leg=[],shin=[],restore=only(F.side,/^(foot|toe)$/),S=m.bones.find(b=>b.name=='shin_'+F.side);
  const err=(x,a,b,w)=>{A.keys['leg_'+F.side]={r:[[0,[a,0,0]]]};A.keys['shin_'+F.side]={r:[[0,[b,0,0]]]};const save=root.p;root.p=[[0,save[x][1]]];m.pose=m.sample('walk',0);root.p=save;
    const Q=m.quads(),M=m.matrix(S),p=[F.x,0,F.z0],z=M[8]*p[0]+M[9]*p[1]+M[10]*p[2]+M[11],lo=Math.min(...Q.flatMap(q=>q.p.map(c=>c[1])));m.pose=null;return[z-(F.z0+w.z-.5),lo-(w.y-.3)]};
  // two passes round the cycle, so that the first frame starts where the last one ends
  for(let pass=0;pass<2;pass++)for(let i=0;i<=n;i++){const w=where(F,times[i]/len);let{a,b}=F;
    for(let it=0;it<30;it++){const e=err(i,a,b,w);if(Math.hypot(...e)<.01)break;const ea=err(i,a+.5,b,w),eb=err(i,a,b+.5,w),
       J=[[(ea[0]-e[0])*2,(eb[0]-e[0])*2],[(ea[1]-e[1])*2,(eb[1]-e[1])*2]],l=.002,
       P=J[0][0]**2+J[1][0]**2+l,Q=J[0][0]*J[0][1]+J[1][0]*J[1][1],R=J[0][1]**2+J[1][1]**2+l,g=J[0][0]*e[0]+J[1][0]*e[1],h=J[0][1]*e[0]+J[1][1]*e[1],D=P*R-Q*Q,
       da=-(R*g-Q*h)/D,db=-(P*h-Q*g)/D,k=Math.min(1,12/Math.max(1e-9,Math.abs(da),Math.abs(db)));
     a=Math.max(-100,Math.min(100,a+da*k));b=Math.max(-140,Math.min(-1,b+db*k))}
    F.a=a;F.b=b;leg[i]=[times[i],[+a.toFixed(2),0,0]];shin[i]=[times[i],[+b.toFixed(2),0,0]]}
  restore();A.keys['leg_'+F.side]={r:leg};A.keys['shin_'+F.side]={r:shin}}}

// ---------------------------------------------------------------- the blow of its hand
function attack(m,t){const len=[.7,.8,1,.9][t],K=keys=>keys.map(([f,v,e])=>[f*len,v,e]);let T;
 if(t==0)T={arm_right:K([[0,[0,0,3]],[.34,[118,0,24]],[.55,[28,-22,-8],'in'],[.72,[20,-18,-6]],[1,[0,0,3]]]),forearm_right:K([[0,6],[.34,58],[.55,8],[1,6]]),
  arm_left:K([[0,[0,0,-3]],[.34,[40,0,-10]],[.55,[70,8,-4]],[1,[0,0,-3]]]),forearm_left:K([[0,6],[.55,36],[1,6]]),
  torso:K([[0,[0,0,0]],[.34,[9,-16,0]],[.55,[-17,18,0],'in'],[.72,[-13,13,0]],[1,[0,0,0]]]),leg_right:K([[0,0],[.34,-6],[.55,14],[1,0]])};
 else if(t==1)T={arm_right:K([[0,[0,0,3]],[.4,[-34,0,30]],[.58,[92,-10,-4],'in'],[.75,[80,-8,-2]],[1,[0,0,3]]]),forearm_right:K([[0,6],[.4,70],[.58,4],[1,6]]),arm_left:K([[0,[0,0,-3]],[.4,[22,0,-6]],[.58,[-34,0,-14]],[1,[0,0,-3]]]),
  torso:K([[0,[0,0,0]],[.4,[13,-22,0]],[.58,[-20,20,0],'in'],[.66,[-12,14,0]],[.76,[-19,17,0]],[1,[0,0,0]]]),grave:K([[0,[0,0,0]],[.58,[-8,0,0]],[.66,[7,0,-4]],[.8,[-3,0,2]],[1,[0,0,0]]]),'body.p':K([[0,[0,0,0]],[.4,[0,0,1]],[.58,[0,-1,-2]],[1,[0,0,0]]])};
 else if(t==2)T={arm_left:K([[0,[0,0,-3]],[.45,[138,0,-34]],[.6,[34,14,6],'in'],[.76,[28,14,4]],[1,[0,0,-3]]]),forearm_left:K([[0,6],[.45,46],[.6,4],[1,6]]),
  arm_right:K([[0,[0,0,3]],[.45,[-28,0,12]],[.6,[10,0,18]],[1,[0,0,3]]]),torso:K([[0,[0,0,0]],[.45,[12,14,8]],[.6,[-24,-18,-9],'in'],[.76,[-20,-13,-7]],[1,[0,0,0]]]),
  'gut.p':K([[0,[0,0,0]],[.45,[-.8,0,0]],[.6,[0,0,.8]],[.7,[.8,-1,-1.6]],[.82,[-.4,.3,.6]],[1,[0,0,0]]]),'gut.s':K([[0,1],[.6,.97],[.7,1.09],[.82,.98],[1,1]]),'body.p':K([[0,[0,0,0]],[.6,[-1,-1.4,-1]],[1,[0,0,0]]])};
 // one hand stays where it is, over hers
 else T={arm_right:K([[0,[0,0,0]],[.42,[62,0,34]],[.58,[34,-26,-6],'in'],[.74,[30,-22,-4]],[1,[0,0,0]]]),forearm_right:K([[0,0],[.42,-18],[.58,-52],[.74,-48],[1,0]]),
  torso:K([[0,[0,0,0]],[.42,[7,-17,0]],[.58,[-19,17,0],'in'],[.74,[-15,13,0]],[1,[0,0,0]]]),rider_head:K([[0,[0,0,0]],[.3,[-4,-10,-10]],[.66,[8,4,7]],[.82,[-2,0,-3]],[1,[0,0,0]]]),
  rider_leg_right:K([[0,0],[.6,-14],[.8,9],[1,0]]),rider_leg_left:K([[0,0],[.66,-9],[.86,7],[1,0]])};
 const A=make(len,'once',T);if(t<3)hangChains(m,A,14);lockHead(m,A);return A}

// ---------------------------------------------------------------- struck: it gives like a sack and does not care
function hurt(m,t){const len=.45,K=keys=>keys.map(([f,v,e])=>[f*len,v,e]);
 const T={torso:K([[0,[0,0,0]],[.25,[[11,9,8,3][t],[-7,6,-5,3][t],[5,-4,4,2][t]],'in'],[.6,[-2,1,0]],[1,[0,0,0]]])};
 if(t==2)T['gut.p']=K([[0,[0,0,0]],[.3,[1,-.4,.8]],[.55,[-.7,.3,-.5]],[.78,[.3,0,.2]],[1,[0,0,0]]]);
 if(t==3)T.rider_head=K([[0,[0,0,0]],[.18,[-14,-12,-16],'in'],[.6,[4,3,4]],[1,[0,0,0]]]);
 else for(const[s,n]of sides)T['arm_'+n]=K([[0,[0,0,0]],[s>0?.3:.45,[-18,0,s*16]],[1,[0,0,0]]]);
 return make(len,'once',T)}

// ---------------------------------------------------------------- death: all the weight at once
const ARM=[10,0,-105],FORE=0;
function death(m,t){const len=[1.7,2,1.9,2.4][t];let T,root;
 const buckle={leg_right:[[0,0],[.45,38],[len,8]],shin_right:[[0,0],[.45,-78],[.9,-60],[len,-12]],leg_left:[[0,0],[.6,24],[len,-4]],shin_left:[[0,0],[.6,-50],[len,-6]]};
 if(t==0){root=[[0,0],[.4,4],[1.05,-86,'in'],[1.18,-80],[1.3,-85,'in'],[len,-85]];
  T={...buckle,torso:[[0,[0,0,0]],[.4,[-20,0,6]],[1.05,[6,0,4]],[len,[2,0,4]]],grave:[[0,0],[.4,18],[1.05,58,'in'],[1.3,50],[len,62]],grave_tail:[[0,0],[.5,0],[1.1,86,'in'],[1.25,80],[len,86]],arm_right:[[0,[0,0,3]],[.5,[20,0,14]],[1.1,[158,0,18]],[len,[158,0,18]]],arm_left:[[0,[0,0,-3]],[.6,[-10,0,-14]],[1.15,[16,0,-30]],[len,[16,0,-30]]],
   // one more pull at the earth
   forearm_right:[[0,6],[1.1,4],[1.4,4],[1.55,52],[len,26]],forearm_left:[[0,6],[1.15,22],[len,22]]}}
 else if(t==1){root=[[0,0],[len,0]];
  // the roots keep his back where it is: he goes down on his knees under them and hangs
  T={leg_right:[[0,0],[.6,16],[1.3,8],[len,8]],shin_right:[[0,0],[.5,-60],[.95,-112,'in'],[len,-112]],leg_left:[[0,0],[.5,-4],[1.1,4],[len,4]],shin_left:[[0,0],[.7,-70],[1.2,-106,'in'],[len,-106]],
   'body.p':[[0,[0,0,0]],[.95,[0,-4.6,0],'in'],[1.2,[0,-5.4,0]],[len,[0,-5.6,0]]],body:[[0,[0,0,0]],[.95,[0,0,5]],[len,[0,0,7]]],
   torso:[[0,[0,0,0]],[.35,[15,-8,0]],[1,[-18,0,4],'in'],[1.15,[-9,0,4]],[1.6,[-34,8,9]],[len,[-37,9,10]]],
   arm_right:[[0,[0,0,3]],[.35,[44,0,20]],[1.2,[18,0,6]],[len,[26,0,4]]],arm_left:[[0,[0,0,-3]],[.35,[-40,0,-30]],[1.2,[-22,0,-18]],[len,[-6,0,-8]]],forearm_right:[[0,6],[1.2,26],[len,12]],forearm_left:[[0,6],[1.3,4],[len,10]],
   grave:[[0,[0,0,0]],[.35,[-7,0,0]],[1,[12,0,0]],[len,[16,0,0]]],head:[[0,[0,0,0]],[1.2,[8,0,0]],[1.75,[-22,10,18]],[len,[-22,10,18]]]}}
 else if(t==2){root=[[0,[0,0,0]],[.45,[0,0,-7]],[1.1,[0,0,84],'in'],[1.24,[0,0,77]],[1.38,[0,0,83],'in'],[len,[0,0,83]]];
  // over onto the swollen side, and the water keeps moving
  T={...buckle,torso:[[0,[0,0,0]],[.45,[-8,6,-8]],[1.1,[2,0,6]],[len,[0,0,3]]],arm_left:[[0,[0,0,-3]],[.5,[6,0,-16]],[1.1,[60,0,4]],[len,[62,0,4]]],arm_right:[[0,[0,0,3]],[.6,[-14,0,22]],[1.1,[8,0,24]],[1.25,[16,0,2]],[1.55,ARM,'in'],[1.72,[ARM[0]-5,0,ARM[2]+6]],[len,ARM]],
   forearm_right:[[0,6],[1.1,44],[1.3,36],[1.6,FORE,'in'],[len,FORE]],'gut.p':[[0,[0,0,0]],[1.1,[0,0,0]],[1.2,[-2,0,-1]],[1.36,[.9,0,.5]],[1.55,[-.6,0,-.3]],[len,[0,0,0]]],'gut.s':[[0,1],[1.1,1],[1.2,1.12],[1.36,.95],[1.55,1.04],[len,1]]}}
 else{root=[[0,0],[.55,5],[1.45,-80,'in'],[1.6,-74],[1.75,-79,'in'],[len,-79]];
  // she does not let go; when he is still, she is not
  T={...buckle,torso:[[0,[0,0,0]],[.55,[-14,0,3]],[1.45,[5,0,0]],[len,[4,0,0]]],leg_left:[[0,0],[.7,20],[len,-6]],
   rider_head:[[0,[0,0,0]],[.55,[10,0,6]],[1.45,[-16,0,-6],'in'],[1.65,[6,0,4]],[1.95,[0,0,0]],[2.08,[-9,-18,-15],'in'],[len,[-9,-18,-15]]],
   rider_leg_right:[[0,0],[1.45,-22],[1.65,12],[1.9,-4],[len,0]],rider_leg_left:[[0,0],[1.45,-14],[1.7,9],[len,0]]}}
 const A=make(len,'hold',T,24);if(t<3)hangChains(m,A,10);
 if(t!=1){A.keys.head={r:[[0,[0,0,0]],[len*.6,[[8,0,0],0,[0,0,14],[10,12,0]][t]||[0,0,0]],[len,[[10,0,8],0,[0,0,18],[14,16,0]][t]]]}}
 A.fall=make(len,'hold',{root},24).keys.root.r;return A}

// ---------------------------------------------------------------- the abilities
/** It winds up slowly and as far back as it will go, hangs there, and comes down at once at 1 s: a jolt, a second smaller
 * one, then the 17 ticks of recovery. */
const HOLD=[.68,.88];
const slam=(len,T)=>make(len,'once',{...T,...still(len)},30);
const headBack=t=>[at([[0,0],[HOLD[0],20],[HOLD[1],23],[1,-16,'in'],[1.1,6],[1.22,-7],[1.5,-4],[1.85,0]],t),0,0];
const heave=(back,down)=>[[0,[0,0,0]],[.22,[-7,0,0]],[HOLD[0],[back,0,0]],[HOLD[1],[back+3,0,0]],[1,[-down,0,0],'in'],[1.08,[-down+11,0,0]],[1.18,[-down+2,0,0]],[1.5,[-down+10,0,0]],[1.85,[0,0,0]]];
const drop=(deep)=>[[0,[0,0,0]],[.22,[0,-1.2,0]],[HOLD[0],[0,.8,3.2]],[HOLD[1],[0,1.2,3.6]],[1,[0,-deep,-3],'in'],[1.08,[0,-deep+2,-2.2]],[1.18,[0,-deep+.4,-2.8]],[1.5,[0,-deep+1.6,-2]],[1.85,[0,0,0]]];
function graveSlam(m){const T={torso:heave(30,42),'body.p':drop(4.4),
  leg_right:[[0,0],[HOLD[0],52],[HOLD[1],58],[1,20,'in'],[1.5,20],[1.85,0]],shin_right:[[0,0],[HOLD[0],-70],[HOLD[1],-78],[1,-26,'in'],[1.5,-24],[1.85,0]],
  leg_left:[[0,0],[HOLD[0],-8],[1,-18,'in'],[1.5,-16],[1.85,0]],shin_left:[[0,0],[HOLD[1],-4],[1,-34,'in'],[1.18,-30],[1.85,0]],
  // the good arm goes first; the swollen one has to be dragged up after it
  arm_right:[[0,[0,0,3]],[.5,[150,0,-6]],[HOLD[0],[188,0,-12]],[HOLD[1],[196,0,-14]],[1,[30,0,-12],'in'],[1.08,[46,0,-12]],[1.5,[36,0,-10]],[1.85,[0,0,3]]],forearm_right:[[0,6],[.5,30],[HOLD[1],44],[1,0,'in'],[1.1,16],[1.85,6]],
  arm_left:[[0,[0,0,-3]],[.3,[40,0,-28]],[HOLD[0],[168,0,6]],[HOLD[1],[186,0,14]],[1,[30,0,14],'in'],[1.08,[46,0,12]],[1.5,[36,0,10]],[1.85,[0,0,-3]]],forearm_left:[[0,6],[HOLD[0],22],[HOLD[1],42],[1,0,'in'],[1.1,14],[1.85,6]],
  'gut.p':[[0,[0,0,0]],[HOLD[1],[0,.8,.8]],[1,[0,.4,0]],[1.08,[0,-1.8,-2]],[1.22,[0,1,.8]],[1.38,[0,-.6,-.4]],[1.85,[0,0,0]]],'gut.s':[[0,1],[1,1],[1.08,1.13],[1.22,.94],[1.38,1.03],[1.85,1]],
  grave:[[0,[0,0,0]],[1,[6,0,0]],[1.1,[-16,0,0]],[1.25,[9,0,0]],[1.45,[-3,0,0]],[1.85,[0,0,0]]]};
 const A=slam(1.85,T);hangChains(m,A,14);lockHead(m,A,headBack);return A}
/** Diamond's, should he have it: his hands stay on hers, so he brings the slam down with his foot and both their weight.
 * She lifts her head and clings while he leans back; her hair and legs are thrown by the landing. */
function graveStamp(m){const T={torso:heave(32,44),'body.p':drop(5),
  leg_right:[[0,0],[.25,18],[HOLD[0],98],[HOLD[1],106],[1,18,'in'],[1.5,20],[1.85,0]],shin_right:[[0,0],[.25,-34],[HOLD[0],-110],[HOLD[1],-116],[1,-14,'in'],[1.5,-18],[1.85,0]],
  leg_left:[[0,0],[HOLD[0],-6],[1,-22,'in'],[1.5,-18],[1.85,0]],shin_left:[[0,0],[HOLD[1],-6],[1,-30,'in'],[1.18,-24],[1.85,0]],
  rider_head:[[0,[0,0,0]],[.3,[6,-4,6]],[HOLD[0],[24,-10,20]],[HOLD[1],[28,-10,22]],[1,[20,0,10]],[1.09,[-30,6,-14],'in'],[1.24,[18,-4,10]],[1.42,[-10,0,-5]],[1.85,[0,0,0]]],
  rider_leg_right:[[0,[0,0,0]],[HOLD[0],[26,0,-4]],[HOLD[1],[30,0,-4]],[1,[34,0,-4]],[1.1,[-34,0,10],'in'],[1.26,[34,0,0]],[1.44,[-14,0,2]],[1.62,[7,0,0]],[1.85,[0,0,0]]],
  rider_leg_left:[[0,[0,0,0]],[HOLD[0],[22,0,4]],[HOLD[1],[26,0,4]],[1,[30,0,4]],[1.14,[-28,0,-10],'in'],[1.32,[28,0,0]],[1.5,[-11,0,-2]],[1.68,[5,0,0]],[1.85,[0,0,0]]]};
 const A=slam(1.85,T);lockHead(m,A,headBack);return A}
/** The left arm whirls overhead, faster and faster, and throws; then he hauls. Wind-up 1.5 s, the pull 0.8 s. */
function shortChain(){const len=2.4,whirl=x=>Math.min(x,1.3)**2*2.4,amp=x=>at([[0,0],[.45,1],[1.3,1],[1.45,0],[len,0]],x);
 const reach=[[0,0],[.45,34],[1.3,30],[1.42,20],[1.5,104,'in'],[1.7,100],[2.05,24],[len,0]],out=[[0,0],[.45,-124],[1.3,-132],[1.42,-156],[1.5,-52,'in'],[1.7,-40],[2.05,-16],[len,0]];
 // up beside his head, round and round it, down and out at whoever it is, then drawn back to him
 const up=[[0,[0,0,0]],[.45,[180,0,30]],[1.3,[180,0,30]],[1.42,[196,0,24]],[1.5,[110,0,-30],'in'],[1.7,[108,0,-30]],[2.05,[34,0,-40]],[len,[0,0,0]]];
 const T={arm_left:x=>{const[a,b,c]=at(up,x);return[a+Math.sin(whirl(x)*6.283)*18*amp(x),b,c+Math.cos(whirl(x)*6.283)*24*amp(x)]},forearm_left:[[0,0],[.45,-90],[1.3,-90],[1.5,-30,'in'],[1.7,-34],[2.05,24],[len,0]],
  torso:[[0,[0,0,0]],[.45,[5,-8,0]],[1.3,[11,-18,0]],[1.42,[14,-22,0]],[1.5,[-20,19,0],'in'],[1.7,[-16,14,0]],[2.05,[18,-14,0]],[len,[0,0,0]]],
  'body.p':[[0,[0,0,0]],[1.4,[0,0,1.4]],[1.5,[0,-1.4,-2],'in'],[2.05,[0,-.6,2.4]],[len,[0,0,0]]],
  leg_right:[[0,0],[.45,-10],[1.4,-12],[1.5,18,'in'],[2.05,-14],[len,0]],leg_left:[[0,0],[.45,12],[1.4,12],[1.5,-12,'in'],[2.05,16],[len,0]],shin_right:[[0,0],[1.5,-14],[len,0]],shin_left:[[0,0],[2.05,-18],[len,0]],
  rider_head:[[0,[0,0,0]],[.35,[0,0,0]],[.7,[-10,-22,-15]],[1.35,[-10,-24,-16]],[1.6,[9,6,8],'in'],[2,[-4,0,-4]],[len,[0,0,0]]],
  rider_leg_right:[[0,0],[1.4,8],[1.6,-18],[1.9,10],[len,0]],rider_leg_left:[[0,0],[1.4,5],[1.65,-12],[2,8],[len,0]]};
 const A=make(len,'once',{...T,...still(len)},24);lockHead(prep,A);return A}
let prep;
/** Seconds the getting up takes: the game's warning has to be this long (RISING_TICKS, 20 a second). */
export const RISE=2.2;
// the game plays it like a move, so it needs to know where it ends
SETTINGS.diamond.strikes.rise=RISE;
/** Diamond's hitbox, half of it in model pixels: the game lies the body with its middle where it fell and stands it up
 * there again, so he gets to his feet that far toward where his head lay. */
const HALF=1.95*1.5/2*16,HIP=21;
const M3=(a,b)=>a.map(r=>[0,1,2].map(j=>r[0]*b[0][j]+r[1]*b[1][j]+r[2]*b[2][j])),V3=(a,v)=>a.map(r=>r[0]*v[0]+r[1]*v[1]+r[2]*v[2]);
const Rx=d=>{const c=Math.cos(d*Math.PI/180),s=Math.sin(d*Math.PI/180);return[[1,0,0],[0,c,-s],[0,s,c]]},Ry=d=>{const c=Math.cos(d*Math.PI/180),s=Math.sin(d*Math.PI/180);return[[c,0,s],[0,1,0],[-s,0,c]]};
/** The game lays a sleeping body on its back, head to its right: Ry(90) Rx(90) in model space. This is its inverse. */
const UNLIE=M3(Rx(-90),Ry(-90)),LIE=M3(Ry(90),Rx(90));
/** Root keys that show, under the game's lying turn, a figure turned yaw and leaning back `back` degrees with its hips
 * over (x, z); it rests on the ground, whatever touches it. */
function onGround(m,name,A,path){const n=Math.round(A.length*30),rot=[],pos=[];let last=[0,0,0];
 for(let k=0;k<=n;k++){const t=+(A.length*k/n).toFixed(4),[yaw,back,x,z]=path(t),W=M3(Ry(yaw),Rx(back)),L=M3(UNLIE,W),D=180/Math.PI;
  let e=[Math.atan2(L[2][1],L[2][2])*D,Math.asin(Math.max(-1,Math.min(1,-L[2][0])))*D,Math.atan2(L[1][0],L[0][0])*D];
  e=e.map((v,i)=>+(v-360*Math.round((v-last[i])/360)).toFixed(3));last=e;rot.push([t,e]);
  const h=V3(W,[0,HIP,0]),world=[x-h[0],-h[1],z-h[2]];A.keys.root={r:[[0,e]],p:[[0,V3(UNLIE,world)]]};
  const P=m.sample(name,t);m.pose=P;const Q=m.quads(),low=re=>Math.min(...Q.filter(q=>re.test(q.b)).flatMap(q=>q.p.map(v=>V3(LIE,v)[1])));
  // her skirts and legs do not hold him up: they are moved out of the earth below
  const lo=low(/^(?!chain|grave|rider_head|rider_skirt|rider_leg)/);m.pose=null;
  world[1]+=-.4-lo;pos.push([t,V3(UNLIE,world).map(v=>+v.toFixed(3))])}
 A.keys.root={r:rot,p:pos};
 for(const bone of['rider_skirt','rider_leg_right','rider_leg_left'])clear(m,name,A,bone,n)}
/** Turns a part of hers, frame by frame, as far as it takes to keep it out of the ground, and no further. */
function clear(m,name,A,bone,n){const re=new RegExp('^'+bone+'(_fine)?$'),was=A.keys[bone]?.r;m.anims[name]=A;
 const base=[...Array(n+1)].map((_,k)=>{const t=+(A.length*k/n).toFixed(4);return[t,was?m.sample(name,t)[bone].r:[0,0,0]]});let last=[0,0];const out=[];
 for(const[t,r]of base){A.keys[bone]={r:base};const sink=d=>{A.keys[bone]={r:[[0,[r[0]+d[0],r[1],r[2]+d[1]]]]};const P=m.sample(name,t),rootKeys=A.keys.root;P[bone]={r:[r[0]+d[0],r[1],r[2]+d[1]]};m.pose=P;
     const lo=Math.min(...m.quads().filter(q=>re.test(q.b)).flatMap(q=>q.p.map(v=>V3(LIE,v)[1])));m.pose=null;A.keys[bone]={r:base};return Math.max(0,-.6-lo)};
  let best=[sink([0,0])*40,[0,0]];if(best[0]>0)for(let x=-170;x<=170;x+=5)for(const z of bone=='rider_skirt'?[0]:[0,-25,25,-50,50]){const c=sink([x,z])*40+Math.abs(x)*.05+Math.abs(z)*.08+Math.hypot(x-last[0],z-last[1])*.1;if(c<best[0])best=[c,[x,z]]}
  last=best[1];out.push([t,[r[0]+last[0],r[1],r[2]+last[1]].map(v=>+v.toFixed(2))])}
 A.keys[bone]={r:out}}
/** The joints of the body in the grave at the start: the same for lying still and for getting up. */
const LAID={torso:[13,0,0],head:[-6,0,0],leg_right:[0,0,3],leg_left:[0,0,-4],rider_leg_right:[30,0,0],rider_leg_left:[34,0,0],rider_head:[0,0,0]};
/** On its back in the shallow grave. He does not move. She does. */
function buried(m){const len=4,hold=v=>[[0,v],[len,v]];
 const A=make(len,'loop',{...Object.fromEntries(Object.entries(LAID).map(([b,v])=>[b,hold(v)])),
  rider_head:[[0,[0,0,0]],[1.6,[0,0,0]],[2.1,[-7,-16,-12]],[2.9,[-7,-16,-12]],[3.05,[0,0,0],'in'],[len,[0,0,0]]],...still(len)},10);
 m.anims={buried:A};onGround(m,'buried',A,()=>[90,90,HIP,0]);m.anims=null;return A}
/** It stirs, sits up on one hand, draws its feet under itself and stands. The last frame is the first of idle. */
function rise(m,idle){const len=RISE;m.anims={idle};const end=m.sample('idle',0);m.anims=null;
 const to=(b,c='r')=>end[b]?.[c]||(c=='s'?1:[0,0,0]);
 const T={torso:[[0,LAID.torso],[.3,[10,0,4]],[.5,[-6,0,-3],'in'],[.95,[-6,-10,-20]],[1.4,[-22,0,-6]],[1.8,[-26,4,0]],[len,to('torso')]],
  head:[[0,LAID.head],[.24,LAID.head],[.3,[-14,26,10],'in'],[.95,[-10,4,2]],[1.8,[18,0,0]],[len,to('head')]],
  // the right hand comes off hers, finds the earth, pushes, and goes back
  arm_right:[[0,[0,0,0]],[.3,[0,0,0]],[.75,[-35,1,14]],[.95,[-35,1,12]],[1.4,[33,2,0]],[1.8,[4,0,24]],[len,to('arm_right')]],
  forearm_right:[[0,[0,0,0]],[.16,[-30,0,0]],[.24,[-4,0,0]],[.38,[-26,0,0]],[.75,[-35,8,78]],[.95,[-35,8,80]],[1.4,[-4,-1,112]],[1.8,[-10,0,40]],[len,to('forearm_right')]],
  leg_right:[[0,LAID.leg_right],[.45,[0,0,3]],[.95,[50,0,8]],[1.42,[124,0,6]],[1.8,[56,0,3]],[len,to('leg_right')]],
  shin_right:[[0,[0,0,0]],[.6,[0,0,0]],[.95,[-8,0,0]],[1.42,[-138,0,0]],[1.8,[-92,0,0]],[len,to('shin_right')]],
  leg_left:[[0,LAID.leg_left],[.55,[0,0,-4]],[1.05,[54,0,-10]],[1.6,[104,0,-6]],[1.85,[30,0,-3]],[len,to('leg_left')]],
  shin_left:[[0,[0,0,0]],[.7,[0,0,0]],[1.05,[-6,0,0]],[1.6,[-124,0,0]],[1.85,[-60,0,0]],[len,to('shin_left')]],
  rider_leg_right:[[0,LAID.rider_leg_right],[.5,[30,0,0]],[.95,[60,0,16]],[1.45,[70,0,14]],[1.85,[20,0,4]],[len,to('rider_leg_right')]],
  rider_leg_left:[[0,LAID.rider_leg_left],[.5,[34,0,0]],[1,[62,0,-16]],[1.5,[72,0,-14]],[1.9,[18,0,-4]],[len,to('rider_leg_left')]],
  rider_head:[[0,[0,0,0]],[.15,[14,-20,-14],'in'],[.7,[14,-20,-14]],[1.4,[-10,0,6]],[len,to('rider_head')]],...still(len)};
 // whatever idle keys and the rise does not, it arrives at too
 for(const[b,ch]of Object.entries(end))for(const c of Object.keys(ch)){const id=c=='r'?b:b+'.'+c,z=c=='s'?1:[0,0,0];if(b!='root'&&!T[id])T[id]=[[0,z],[1.4,z],[len,to(b,c)]]}
 const A=make(len,'hold',T,30);m.anims={rise:A};
 // yaw, lean back, and where the hips are over the ground: he sits facing his feet and turns as he stands
 onGround(m,'rise',A,t=>[at([[0,90],[.95,90],[1.42,70],[1.8,30],[len,0]],t),at([[0,90],[.3,90],[.95,36],[1.42,-24],[1.8,-24],[len,0]],t),
  at([[0,HIP],[.95,HIP],[1.42,HIP-1],[1.8,HALF-1],[len,HALF]],t),at([[0,0],[1.8,0],[len,0]],t)]);
 // the last frame is idle's first, stood where the body fell
 const r=A.keys.root,last=r.p.length-1,w=V3(LIE,[0,0,0]);const idleP=end.root?.p||[0,0,0],idleR=end.root?.r||[0,0,0];
 if(idleR.some(v=>Math.abs(v)>.01))throw Error('idle turns the root');r.p[last]=[len,V3(UNLIE,[HALF+idleP[0]+w[0],idleP[1],idleP[2]]).map(v=>+v.toFixed(3))];
 m.anims=null;return A}

// ---------------------------------------------------------------- parts that the animations and abilities need
/** Moves cubes, already painted, to a bone of their own, so that nothing of the accepted look changes. */
function split(m,name,parent,pivot,names,source=parent){m.bone(name,parent,pivot);const from=m.bones.find(b=>b.name==source),to=m.bones.at(-1);
 to.cubes=from.cubes.filter(c=>names.includes(c.name));from.cubes=from.cubes.filter(c=>!names.includes(c.name))}
/** The plate on Iron's back (#15, rust_plate): three rusted straps across the shoulders, painted into the free rows of
 * the texture so that the rest keeps its pixels. */
function rustPlate(m){const add=new Model(m.id,m.tw,m.th,99);add.bone('rust_plate',null,[0,0,0]);
 for(const[n,f,s,rot]of[['strap',[-6,27,4.2],[12,2,1],[18,0,4]],['strap',[-5,23,4.4],[10,3,1],[4,0,-5]],['strap',[-6,20,4],[11,2,1],[-3,0,7]],['strap_end',[-7,25,3],[2,5,1],[10,0,22]]])add.cube('rust_plate',f,s,Z.rust,{name:n,rot});
 add.pack();const top=m.used;if(top+add.used>m.th)throw Error('no room for the plate');
 for(const key of['tex','glow'])m[key].set(add[key].subarray(0,add.used*m.tw*4),top*m.tw*4);
 m.bone('rust_plate','torso',[0,24,4]);m.bones.at(-1).cubes=add.bones[0].cubes;for(const c of add.bones[0].cubes)c.uv=[c.uv[0],c.uv[1]+top];m.used=top+add.used}

/** The lowest point of the bones that match, at time t. */
const lowest=(m,name,t,re)=>{m.pose=m.sample(name,t);const off=m.bones.filter(b=>!re.test(b.name)).map(b=>[b,b.cubes]);for(const[b]of off)b.cubes=[];
 const lo=Math.min(...m.quads().flatMap(q=>q.p.map(v=>v[1])));for(const[b,c]of off)b.cubes=c;m.pose=null;return lo};
/** Stands the figure on the ground, frame by frame, by its feet and body; what hangs from it (chains, Gold's roots)
 * doesn't lift it, and a chain that would go under the floor is dragged behind instead. */
function settle(m,name,A,tier){if(name=='walk'){const n=Math.round(A.length*24);A.keys.root={r:[[0,[0,0,0]]],p:[...Array(n+1)].map((_,k)=>[+(A.length*k/n).toFixed(4),[0,0,0]])};plant(m,tier,A)}const n=Math.round(A.length*24),times=[...Array(n+1)].map((_,k)=>+(A.length*k/n).toFixed(4)),r=A.keys.root?.r;
 const body=name=='death'?/^(?!chain|grave)/:/^(?!chain|grave|arm|forearm|item|rider)/;
 const turn=t=>r?m.sample(name,t).root.r:[0,0,0];
 const root=name=='walk'?A.keys.root:{r:times.map(t=>[t,turn(t)]),p:times.map(t=>[t,[0,0,0]])};A.keys.root=root;
 if(name!='walk')root.p=times.map(t=>[t,[0,+(-.4-lowest(m,name,t,body)).toFixed(2),0]]);
 // the chain's block rests on the ground: it never goes under, and lies on it once he is down
 for(const[s,side]of sides){const ks=A.keys['chain_'+side]?.r;if(!ks||!m.bones.some(b=>b.name.startsWith('chain_'+side)&&b.cubes.length))continue;
  const re=new RegExp('^chain_'+side),block=m.bones.some(b=>b.name=='chain_'+side+'_2'&&b.cubes.length);let last=[0,0];
  ks.forEach(k=>{const was=[...k[1]],low=d=>{k[1]=[was[0]+d[0],was[1],was[2]+d[1]];return lowest(m,name,k[0],re)},down=block&&name=='death'&&k[0]>A.length*.6;
   const cost=d=>{const l=low(d);return(l<-.5?100+(-l)*20:0)+(down?Math.abs(l+.4)*6:0)+(Math.abs(d[0]-last[0])+Math.abs(d[1]-last[1]))*.05+(down?0:(Math.abs(d[0])+Math.abs(d[1]))*.05)};
   let best=[cost([0,0]),[0,0]];if(low([0,0])<-.5||down){for(let x=-120;x<=120;x+=20)for(let z=-120;z<=120;z+=20){const c=cost([x,z]);if(c<best[0])best=[c,[x,z]]}
    for(const step of[8,3,1]){const[bx,bz]=best[1];for(const i of[-2,-1,0,1,2])for(const j of[-2,-1,0,1,2]){const d=[bx+i*step,bz+j*step],c=cost(d);if(c<best[0])best=[c,d]}}}
   last=best[1];low(last)})}
 // roots and cloth that trail behind bend up as far as the ground makes them
 for(const bone of['grave','grave_tail']){const re=new RegExp('^'+bone+'$');if(name!='death'||!m.bones.some(b=>b.name==bone&&b.cubes.length))continue;
  const ks=(A.keys[bone]||={r:times.map(t=>[t,[0,0,0]])}).r;let last=0;
  ks.forEach(k=>{const was=[...k[1]],low=d=>{k[1]=[was[0]+d,was[1],was[2]];return lowest(m,name,k[0],re)};let d=0;
   if(low(0)<-.5)for(let i=1;i<=60;i++){if(low(-i*2)>=-.5){d=-i*2;break}if(low(i*2)>=-.5){d=i*2;break}}
   low(d);last=d})}}
/** Small things nobody misses from afar, on bones ending in _fine that the game leaves out at a distance. */
const SMALL=/^(finger|thumb|his_finger|toe|ear|cheekbone|soil_mouth|soil_lip|soil_brow|clod|clod_small|lapel_rag|shroud_front_rag|rag_breast|stub|cuff|skirt_hem|nose)$/,THIN=/^(strand|hair|hair_old|weed|weed_hair|weed_arm|root|her_hair|thin_hair)$/;
function fine(m){for(const b of[...m.bones]){const names=b.cubes.filter(c=>SMALL.test(c.name)||b.name!='grave'&&THIN.test(c.name)&&Math.min(c.size[0],c.size[2])<=1&&c.size[0]<=1);if(!names.length)continue;
  m.bone(b.name+'_fine',b.name,[...b.pivot]);m.bones.at(-1).cubes=names;b.cubes=b.cubes.filter(c=>!names.includes(c))}}
/** The game removes a dead mob after 20 ticks and takes two to change to the animation. */
function shorten(A,len){for(const ch of Object.values(A.keys))for(const ks of Object.values(ch))for(const k of ks)k[0]=+(k[0]*len/A.length).toFixed(4);A.length=len}
/** Everything that moves, set on a packed model of tier t; returns the model with its animations. */
export function animate(m,t){
 // Leather's trailing shroud stays on the earth he crawled out of, whatever the body does
 if(t==0){split(m,'grave_trail',null,[0,0,9],['shroud_drag'],'body');split(m,'grave_tail',null,[0,1,6],['shroud_tail'],'body')}
 if(t==2){split(m,'gut','torso',[0,19,0],['belly','belly_swell','flank_right','flank_left']);rustPlate(m)}
 // her skirts hang from her hips, so that they can fold up off the ground
 if(t==3){const c=m.bones.find(b=>b.name=='rider').cubes.find(q=>q.name=='skirt');split(m,'rider_skirt','rider',[0,c.from[1]+c.size[1],c.from[2]+c.size[2]/2],['skirt','skirt_fall'])}
 const A={idle:idle(m,t),walk:walk(m,t),attack:attack(m,t),hurt:hurt(m,t),death:death(m,t)};
 if(t==2)A.grave_slam=graveSlam(m);
 if(t==3){prep=m;Object.assign(A,{grave_slam:graveStamp(m),short_chain:shortChain()})}
 m.anims=A;const falls=A.death.fall;delete A.death.fall;A.death.keys.root={r:falls};
 for(const[name,a]of Object.entries(A))settle(m,name,a,t);
 shorten(A.death,.9);
 if(t==3){m.anims=null;const b=buried(m),r=rise(m,A.idle);m.anims=A;Object.assign(A,{buried:b,rise:r})}
 fine(m);
 return m}
