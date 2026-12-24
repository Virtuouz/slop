// Animations of the two evoker bosses (#39). The family's trait is calm: nothing flinches, long stillness, and the
// first movement after it is sudden. Every move strikes at the second the server says. Moves that are not here play
// those of the old boss model, which have the same bone names.
// Turns are in degrees: x leans or raises to the back when positive for the trunk, forward for a hanging arm; z
// raises an arm outward when it has the sign of its side.
import{follow,find,sides,point}from'./evoker_lib.mjs';
import{ease,tremble}from'./boss_kit.mjs';
const fix=v=>+v.toFixed(3);
/** A value through [time, value] points, easing in and out of each. Values are numbers or [x, y, z]. */
const at=(ks,t)=>{let i=ks.findIndex(k=>k[0]>t);if(i<0)return ks.at(-1)[1];if(!i)return ks[0][1];
 const[a,x]=ks[i-1],[b,y]=ks[i],u=ease((t-a)/(b-a));return Array.isArray(x)?x.map((v,j)=>v+(y[j]-v)*u):x+(y-x)*u};
/** Leaves out the samples that playing straight from the one before to a later one gives anyway. */
function thin(ks){const near=(a,b)=>ks.slice(a+1,b).every(([t,v])=>{const k=(t-ks[a][0])/(ks[b][0]-ks[a][0]),x=[ks[a][1]].flat(),y=[ks[b][1]].flat();
  return[v].flat().every((q,j)=>Math.abs(x[j]+(y[j]-x[j])*k-q)<=.04)});
 const out=[ks[0]];let a=0;for(let b=2;b<ks.length;b++)if(!near(a,b)){a=b-1;out.push(ks[a])}out.push(ks.at(-1));return out}
/** Bones to channels (r, p, s), each a function of the time or a list of points. */
function clip(len,loop,bones){const N=Math.ceil(len*20-1e-6),times=[...Array(N+1)].map((_,i)=>fix(len*i/N));
 return{length:len,loop,keys:Object.fromEntries(Object.entries(bones).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,f])=>{
  const g=typeof f=='function'?f:t=>at(f,t);return[c,thin(times.map(t=>{const v=g(t);return[t,Array.isArray(v)?v.map(fix):fix(v)]}))]}))]))}}
/** A slow swing: amp at phase (turns), `beats` times in len. */
const swing=(len,amp,phase=0,beats=1,base=[0,0,0])=>t=>base.map((v,i)=>v+amp[i]*Math.sin((t/len*beats+phase)*2*Math.PI));
/** Adds functions of time. */
const sum=(...f)=>t=>f.map(g=>typeof g=='function'?g(t):at(g,t)).reduce((a,b)=>a.map((v,i)=>v+b[i]));
const O=[0,0,0];
/** The arcs of a ring fly this far outward, at `ks` parts of the way. */
const burst=(d,ks)=>Object.fromEntries([...Array(8)].map((_,i)=>{const a=(i+.5)*Math.PI/4;return['halo_arc_'+i,{p:t=>{const k=d*at(ks,t);return[Math.cos(a)*k,Math.sin(a)*k,0]}}]}));
/** Up from Blood Price, where the weak state leaves it: what was owed is paid at .3 and it stands again. */
function rise(m){const P=m.sample('blood_price',0),bones={};
 for(const[b,ch]of Object.entries(P)){bones[b]={};for(const[c,v]of Object.entries(ch)){const rest=c=='s'?1:O;bones[b][c]=[[0,v],[.3,v],[1.3,rest],[1.5,rest]]}}
 bones.head.r=[[0,P.head.r],[.3,[18,0,0]],[1.3,O],[1.5,O]];return clip(1.5,'once',bones)}
/** A rest, then v from `on` to `off`. */
const pulse=(on,full,off,end,v)=>[[0,O],[on,O],[full,v],[off,v],[end,O]];

function pontiff(m){
 const A=m.anims,both=f=>Object.assign({},...sides.map(([n,s])=>f(n,s))),thin_arms=(f)=>both((n,s)=>Object.fromEntries([0,1,2].map(i=>[`extra_${i}_${n}`,{r:f(i,s)}])));
 // ---- idle: it stands like stone while the thin hands turn a page. Then the head is at once on one side
 {const L=10,tilt=[[0,O],[6.3,O],[6.42,[3,-9,17]],[8.6,[3,-9,17]],[9.6,O]];
  A.idle=clip(L,'loop',{torso:{r:swing(L,[.8,0,0],0,2)},head:{r:tilt},halo:{r:sum(swing(L,[0,0,5]),[[0,O],[6.3,O],[6.45,[0,0,-6]],[8.6,[0,0,-6]],[10,O]])},
   stole_left:{r:swing(L,[1.2,0,0],.2,2)},stole_right:{r:swing(L,[1.2,0,0],.45,2)},skirt_back:{r:swing(L,[.8,0,0],.3,2)},
   cover_left:{r:[[0,O],[2,O],[2.25,[0,-9,0]],[3,O]]},
   ...both((n,s)=>({['arm_'+n]:{r:swing(L,[0,0,s*1.2],.1,2)}})),
   ...thin_arms((i,s)=>[[0,O],[1.4+i*.25,O],[1.8+i*.25,[0,s*(6-i*3),s*(i-1)*5]],[3+i*.2,O]]),
   hand_left:{r:[[0,O],[6.6,O],[6.7,[22,0,0]],[7.4,[22,0,0]],[8,O]]}})}
 // ---- walk: it glides, hardly swinging; each hidden step lands with a jolt that the wheel and cloth answer late
 {const L=2.4,drop=ph=>t=>{const u=((t/L-ph)%.5+.5)%.5*L;return u<.08?u/.08:u<.5?1-ease((u-.08)/.42):0},d=drop(0),late=drop(.06);
  A.walk=clip(L,'loop',{body:{p:t=>[0,.9-2.2*d(t),0],r:swing(L,[0,2.5,1.6])},torso:{r:t=>[-5-2.5*d(t),-2.5*Math.sin(t/L*2*Math.PI),-1.4*Math.sin(t/L*2*Math.PI)]},
   head:{r:t=>[5+2*d(t),0,0]},halo:{r:swing(L,[0,0,5],.15),p:t=>[0,-1.6*late(t),0]},skirt_front:{r:t=>[-3+4*late(t),0,0]},skirt_back:{r:t=>[-7+5*late(t),0,0]},
   stole_left:{r:t=>[7+8*late(t),0,2]},stole_right:{r:t=>[7+8*late(t),0,-2]},book:{p:t=>[0,-1.4*late(t),0]},
   ...both((n,s)=>({['leg_'+n]:{r:swing(L,[14,0,0],s>0?0:.5)},['shin_'+n]:{r:swing(L,[6,0,0],s>0?.25:.75,1,[-6,0,0])},['arm_'+n]:{r:t=>[s*3*Math.sin(t/L*2*Math.PI),0,s*(2+3*late(t))]}}))})}
 // ---- it does not flinch
 A.hurt=clip(.4,'once',{halo:{r:[[0,O],[.08,[0,0,4]],[.4,O]]},torso:{r:[[0,O],[.08,[1.2,0,0]],[.4,O]]}});
 // ---- it sinks to its knees without a sound, the wheel falls from it and the book drops
 {const k=[[0,O],[.25,O],[.85,[1,0,0]],[1,[1,0,0]]],by=v=>t=>v.map(x=>x*at(k,t)[0]);
  A.death=clip(1,'hold',{root:{p:by([0,-13,0])},torso:{r:by([-22,0,6])},head:{r:[[0,O],[.12,[14,0,0]],[.7,[-30,0,14]]]},
   halo:{r:[[0,O],[.3,O],[.95,[58,0,-35]]],p:[[0,O],[.3,O],[.95,[6,-30,8]]]},book:{p:[[0,O],[.3,O],[.8,[0,-18,-3]]],r:[[0,O],[.8,[-60,0,0]]]},
   skirt_front:{r:by([30,0,0])},skirt_back:{r:by([-18,0,0])},skirt_left:{r:by([0,0,-20])},skirt_right:{r:by([0,0,20])},
   ...both((n,s)=>({['leg_'+n]:{r:by([32,0,s*5])},['shin_'+n]:{r:by([-100,0,0])},['arm_'+n]:{r:by([10,0,s*14])},['chain_'+(s<0?3:5)]:{p:by([0,-6,0])}})),
   ...thin_arms((i,s)=>by([-20,s*20,s*-(14+i*8)]))})}
 // ---- Iron Halo: the wheel comes down around its waist, whirls, draws tight and bursts outward at 1.0
 {const c=find(m,'halo').pivot,waist=[-c[0],30-c[1],-c[2]];
  const p=[[0,O],[.45,waist],[1.35,waist],[1.8,O]],out=[[0,0],[.85,-.08],[1,1],[1.2,1],[1.6,0]],spin=t=>t<1.3?560*(t/1.3)**2:t<1.8?560+160*ease((t-1.3)/.5):720;
  A.iron_halo=clip(1.8,'once',{halo:{p,r:t=>{const flat=at([[0,0],[.45,1],[1.35,1],[1.8,0]],t);return[90*flat,spin(t),0]},
     s:[[0,1],[.45,1.35],[.85,1.15],[1,1.3],[1.6,1]]},...burst(48,out),
   torso:{r:sum([[0,O],[.6,[7,0,0]],[.85,[9,0,0]],[1,[-9,0,0]],[1.3,[-9,0,0]],[1.8,O]],t=>[0,0,tremble(t,.4,.95)*1.5])},head:{r:[[0,O],[.6,[10,0,0]],[1,[-8,0,0]],[1.8,O]]},
   ...both((n,s)=>({['arm_'+n]:{r:[[0,O],[.5,[0,0,s*40]],[.85,[-8,0,s*55]],[1,[10,0,s*92]],[1.3,[10,0,s*92]],[1.8,O]]},['forearm_'+n]:{r:pulse(.3,.8,1.3,1.8,[0,0,s*14])}})),
   ...thin_arms((i,s)=>pulse(.6,1,1.3,1.8,[0,s*18,s*(14-i*14)]))})}
 // ---- Crimson Verdict: it lifts the book high, bows its head behind it, and at 1.5 the judgement leaves it front
 // and back. It stands rigid while the beams turn, the wheel turning with them
 {const hold=(v,end=O)=>[[0,O],[.5,v.map(x=>x*.3)],[1.2,v],[1.4,v],[5.6,v],[6.3,end]];
  A.crimson_verdict=clip(6.3,'once',{book:{p:[[0,O],[.6,[0,10,-2]],[1.25,[0,23,-1]],[1.5,[0,21,-8]],[5.6,[0,21,-8]],[6.3,O]],r:[[0,O],[1.25,[14,0,0]],[1.5,[-8,0,0]],[5.6,[-8,0,0]],[6.3,O]]},
   cover_left:{r:hold([0,16,0])},cover_right:{r:hold([0,-16,0])},
   torso:{r:sum([[0,O],[1.2,[9,0,0]],[1.4,[11,0,0]],[1.5,[-6,0,0]],[1.75,[-3,0,0]],[5.6,[-3,0,0]],[6.3,O]],t=>[tremble(t,1.6,5.5,7)*.5,0,tremble(t,.6,1.4)*1.6])},
   head:{r:[[0,O],[1.2,[16,0,0]],[1.4,[18,0,0]],[1.5,[-12,0,0]],[5.6,[-12,0,0]],[6.3,O]]},
   halo:{r:t=>[0,0,t<1.5?-40*ease(t/1.5):-40+400*ease(Math.min(1,(t-1.5)/4.8))],s:[[0,1],[1.4,1.35],[1.5,1.55],[2,1.3],[5.6,1.3],[6.3,1]],p:hold([0,9,0])},
   ...both((n,s)=>({['arm_'+n]:{r:hold([22,0,s*62])},['forearm_'+n]:{r:hold([48,0,s*20])},['hand_'+n]:{r:hold([30,0,0])},
     ['chain_'+(s<0?4:6)]:{p:hold([0,7,0])}})),
   chain_7:{p:hold([0,14,0])},chain_8:{p:hold([0,19,0])},
   ...thin_arms((i,s)=>hold([10+i*6,s*8,s*(46-i*12)]))})}
 // ---- Blood Sigil: it rises up to its full height, both arms overhead, hangs there and comes down on its knees at 2.0
 {const up=[[0,O],[.4,[0,-2,0]],[1.4,[0,5,0]],[1.85,[0,6,0]],[2,[0,-11,0]],[2.45,[0,-10,0]],[3,O]],k=v=>[[0,O],[1.8,O],[2,v],[2.45,v],[3,O]],
   raise=(v,w)=>[[0,O],[.5,v.map(x=>x*.35)],[1.3,v],[1.85,v.map(x=>x*1.06)],[2,w],[2.45,w],[3,O]];
  A.blood_sigil=clip(3,'once',{root:{p:up},torso:{r:sum(raise([10,0,0],[-24,0,0]),t=>[0,0,tremble(t,1.2,1.85)*2])},head:{r:raise([20,0,0],[-22,0,0])},
   halo:{p:raise([0,11,0],[0,-8,0]),s:raise([.3,0,0],[.1,0,0]).map(([t,v])=>[t,1+v[0]]),r:raise([0,0,60],[14,0,90])},
   book:{p:raise([0,8,-6],[0,-12,-8])},skirt_front:{r:k([30,0,0])},skirt_back:{r:k([-18,0,0])},skirt_left:{r:k([0,0,-22])},skirt_right:{r:k([0,0,22])},
   ...both((n,s)=>({['leg_'+n]:{r:k([24,0,s*5])},['shin_'+n]:{r:k([-80,0,0])},['arm_'+n]:{r:raise([30,0,s*138],[38,0,s*30])},['forearm_'+n]:{r:raise([8,0,s*24],[20,0,0])},['hand_'+n]:{r:raise([-20,0,0],[40,0,0])}})),
   ...thin_arms((i,s)=>raise([0,s*10,s*(62-i*22)],[0,0,s*-12]))})}

 // ---- Fang Line: the book is shut on the air and driven down and forward, and the fangs run out from under it
 {const k=v=>[[0,O],[.75,v.map(x=>-x*.35)],[1,v],[1.25,v],[1.7,O]];
  A.fang_line=clip(1.7,'once',{book:{p:[[0,O],[.75,[0,7,2]],[1,[0,-6,-7]],[1.25,[0,-6,-7]],[1.7,O]],r:k([-34,0,0])},cover_left:{r:k([0,-14,0])},cover_right:{r:k([0,14,0])},
   torso:{r:k([-17,0,0])},head:{r:k([8,0,0])},halo:{p:k([0,-3,0]),r:[[0,O],[.75,[0,0,-25]],[1,[0,0,20]],[1.7,O]]},
   ...both((n,s)=>({['arm_'+n]:{r:k([46,0,s*22])},['forearm_'+n]:{r:k([20,0,0])},['hand_'+n]:{r:k([24,0,0])}})),...thin_arms((i,s)=>k([-10-i*4,s*6,s*(10-i*9)]))})}
 // ---- Dark Congregation: it calls them in. The arms open slowly and wide, the wheel climbs, and at 2.5 the hands turn down
 {const up=(v,end)=>[[0,O],[.8,v.map(x=>x*.35)],[2.2,v],[2.4,v.map(x=>x*1.06)],[2.5,end],[2.95,end],[3.4,O]];
  A.dark_congregation=clip(3.4,'once',{book:{p:up([0,15,0],[0,8,-8]),r:up([20,0,0],[-24,0,0])},cover_left:{r:up([0,20,0],[0,20,0])},cover_right:{r:up([0,-20,0],[0,-20,0])},
   torso:{r:sum(up([8,0,0],[-9,0,0]),t=>[0,0,tremble(t,1.4,2.45)*1.6])},head:{r:up([22,0,0],[-6,0,0])},
   halo:{p:up([0,13,0],[0,2,0]),r:t=>[0,0,260*ease(Math.min(1,t/3.4))+100*ease(Math.min(1,t/3.4))],s:up([.28,0,0],[.1,0,0]).map(([t,v])=>[t,1+v[0]])},
   ...both((n,s)=>({['arm_'+n]:{r:up([16,0,s*104],[34,0,s*52])},['forearm_'+n]:{r:up([30,0,s*26],[4,0,0])},['hand_'+n]:{r:up([44,0,0],[-40,0,0])}})),
   ...thin_arms((i,s)=>up([0,s*22,s*(52-i*40)],[14,s*6,s*(i-1)*14]))})}
 // ---- Grimoire Pages: the book is held out and gapes, and the thin hands tear it page by page; at 1.0 and on, wave on wave
 {const hold=v=>[[0,O],[.8,v],[2.05,v],[2.5,O]],beat=t=>t<1||t>2.1?0:Math.sin((t-1)*Math.PI/.3)**2;
  A.grimoire_pages=clip(2.5,'once',{book:{p:t=>[0,at(hold([0,8,-9]),t)[1],at(hold([0,8,-9]),t)[2]+3*beat(t)],r:hold([-14,0,0])},
   cover_left:{r:t=>[0,at(hold([0,-26,0]),t)[1]+16*beat(t),0]},cover_right:{r:t=>[0,at(hold([0,26,0]),t)[1]-16*beat(t),0]},
   torso:{r:t=>[at(hold([-5,0,0]),t)[0]+3*beat(t),0,tremble(t,.4,.95)*1.4]},head:{r:hold([-9,0,0])},halo:{r:t=>[0,0,t*150*at(hold([1,0,0]),t)[0]]},
   ...both((n,s)=>({['arm_'+n]:{r:hold([30,0,s*58])},['forearm_'+n]:{r:hold([40,0,s*12])}})),
   ...thin_arms((i,s)=>t=>{const b=t<.9||t>2.2?0:Math.sin((t/.45+i/3+(s>0?.5:0))*2*Math.PI);return[at(hold([8,0,0]),t)[0]+14*b,s*12*b,s*9*b]})})}
 // ---- Enrage: rigid and shaking, then at 1.0 the whole statue opens at once
 {const k=v=>[[0,O],[.85,v.map(x=>-x*.2)],[1,v],[1.45,v],[1.8,O]];
  A.enrage=clip(1.8,'once',{torso:{r:sum(k([13,0,0]),t=>[tremble(t,.2,.9)*1.4,0,tremble(t,.2,.9,8)*2+tremble(t,1,1.5,9)*1.5])},head:{r:k([30,0,0])},
   halo:{s:k([.55,0,0]).map(([t,v])=>[t,1+v[0]]),r:k([0,0,90]),p:k([0,6,0])},book:{p:k([0,13,-4]),r:k([18,0,0])},cover_left:{r:k([0,24,0])},cover_right:{r:k([0,-24,0])},
   skirt_front:{r:k([10,0,0])},skirt_back:{r:k([-12,0,0])},skirt_left:{r:k([0,0,-13])},skirt_right:{r:k([0,0,13])},
   ...both((n,s)=>({['arm_'+n]:{r:k([10,0,s*96])},['forearm_'+n]:{r:k([36,0,s*16])},['hand_'+n]:{r:k([30,0,0])}})),...thin_arms((i,s)=>k([0,s*26,s*(58-i*48)]))})}
 A.price_paid=rise(m);
 // ---- cast, for a vanilla spell
 A.cast=clip(1,'loop',{book:{p:t=>[0,7+Math.sin(t*2*Math.PI),0]},head:{r:t=>[6,0,0]},halo:{r:t=>[0,0,4*Math.sin(t*2*Math.PI)]},
   ...both((n,s)=>({['arm_'+n]:{r:t=>[22,0,s*46]},['forearm_'+n]:{r:t=>[34,0,0]}}))});
 // ---- arrival: a kneeling statue that rises without haste; the wheel comes down into its place, the head lifts last
 {const k=(v,on=.5,full=2)=>[[0,v],[on,v],[full,v.map(x=>-x*.04)],[2.5,O]];
  A.spawn=clip(2.5,'once',{root:{p:k([0,-13,0])},torso:{r:sum(k([-26,0,0]),t=>[0,0,tremble(t,.4,1.6,7)])},head:{r:k([-34,0,0],1.6,2.4)},
   halo:{p:k([0,34,0],.9,2.2),r:k([0,0,-200],.9,2.2)},book:{p:k([0,-12,0]),r:k([-50,0,0])},skirt_front:{r:k([30,0,0])},skirt_back:{r:k([-18,0,0])},skirt_left:{r:k([0,0,-20])},skirt_right:{r:k([0,0,20])},
   ...both((n,s)=>({['leg_'+n]:{r:k([30,0,s*5])},['shin_'+n]:{r:k([-100,0,0])},['arm_'+n]:{r:k([44,0,s*-6],1,2.2)},['forearm_'+n]:{r:k([52,0,0],1,2.2)}})),
   ...thin_arms((i,s)=>k([0,s*-18,s*-(10+i*8)],1.2+i*.15,2.2+i*.1))})}
 // the footfalls of its walk, at the bottom of each drop
 A.walk.steps=[.08,1.28];
}

function god(m){
 const A=m.anims,both=f=>Object.assign({},...sides.map(([n,s])=>f(n,s)));
 const fingers=f=>both((n,s)=>Object.fromEntries([0,1,2,3].map(i=>[`finger_${i}_${n}`,{r:f(i,s)}])));
 /** Lids drawn up: the eyes are open. */
 const open=(on,full,off,end)=>both(n=>({['lid_'+n]:{s:[[0,1],[on,1],[full,.15],[off,.15],[end,1]]}}));
 const C=find(m,'halo').pivot;
 // ---- idle: asleep, adrift. Cloth, hands and halo drift; once one hand closes and the head turns, at once
 {const L=12;
  A.idle=clip(L,'loop',{torso:{r:swing(L,[1.4,0,0],0,2)},head:{r:sum(swing(L,[1.2,0,1.2],.2),[[0,O],[7.4,O],[7.55,[2,-12,9]],[9.6,[2,-12,9]],[11.2,O]])},
   halo:{r:swing(L,[0,0,3],0,1),p:swing(L,[0,-.9,0],.3,2)},skirt_front:{r:swing(L,[2,0,0],.1,2)},skirt_back:{r:swing(L,[-2,0,0],.2,2)},
   hem_front:{r:swing(L,[3,0,0],.3,2)},hem_back:{r:swing(L,[-4,0,0],.35,2)},
   ...both((n,s)=>({['arm_'+n]:{r:swing(L,[0,0,s*2.5],s*.05,2)},['forearm_'+n]:{r:swing(L,[4,0,s*2],.15,2)},['hand_'+n]:{r:swing(L,[6,s*5,0],.25,2)},
     ['cradle_fore_'+n]:{r:swing(L,[0,0,s*.8],.3,2)},['leg_'+n]:{r:swing(L,[2,0,0],s*.08,2)},['shin_'+n]:{r:swing(L,[-3,0,0],.1+s*.08,2)},['sleeve_'+n]:{r:swing(L,[3,0,0],.3,2)}})),
   ...fingers((i,s)=>s<0?sum(swing(L,[10,0,0],i*.11,4,[8,0,0]),[[0,O],[7.4,O],[7.5,[55,0,0]],[8.4,[55,0,0]],[9.4,O]]):swing(L,[14,0,0],i*.11+.4,4,[8,0,0]))})}
 // ---- it is carried: the body trails behind the head, legs together, and it surges and slows
 {const L=3.2,S=(base,amp,ph=0)=>({r:swing(L,amp,ph,1,base)});
  A.walk=clip(L,'loop',{torso:S([-10,0,0],[2.5,0,0]),head:S([9,0,0],[1.5,0,0],-.1),halo:{r:swing(L,[0,0,3],0,1,[5,0,0]),p:swing(L,[0,0,1.6],.25)},
   skirt_front:S([-10,0,0],[2,0,0]),skirt_back:S([-10,0,0],[-4,0,0],.2),skirt_left:S([-7,0,0],[2,0,0],.1),skirt_right:S([-7,0,0],[2,0,0],.6),
   hem_front:S([-14,0,0],[6,0,0],.25),hem_back:S([-6,0,0],[-6,0,0],.4),hem_left:S([-8,0,0],[5,0,0],.3),hem_right:S([-8,0,0],[5,0,0],.8),
   ...both((n,s)=>({['arm_'+n]:S([-15,0,s*3],[3,0,0],s*.1),['forearm_'+n]:S([-9,0,0],[4,0,0],.2),['sleeve_'+n]:S([13,0,0],[5,0,0],.35),
     ['leg_'+n]:S([-20,0,0],[4,0,0],s*.12),['shin_'+n]:S([-20,0,0],[6,0,0],s*.12+.2),['hand_'+n]:S([-6,0,0],[4,0,0],.3)})),
   ...fingers((i,s)=>swing(L,[5,0,0],i*.11,1,[6,0,0]))})}
 A.hurt=clip(.4,'once',{halo:{r:[[0,O],[.08,[0,0,3]],[.4,O]]},head:{r:[[0,O],[.1,[0,0,-2]],[.4,O]]}});
 // ---- the threads part and everything that they held falls slack
 A.death=clip(1,'hold',{torso:{r:[[0,O],[.15,[6,0,0]],[.75,[-34,0,8]]]},head:{r:[[0,O],[.2,[12,0,0]],[.85,[-42,0,22]]]},
  halo:{r:[[0,O],[.2,O],[.95,[62,0,-30]]],p:[[0,O],[.2,O],[.95,[10,-62,12]]]},
  skirt_front:{r:[[0,O],[.8,[14,0,0]]]},hem_front:{r:[[0,O],[.8,[40,0,0]]]},hem_back:{r:[[0,O],[.8,[-50,0,0]]]},
  ...both((n,s)=>({['arm_'+n]:{r:[[0,O],[.6,[18,0,s*-12]]]},['forearm_'+n]:{r:[[0,O],[.7,[24,0,s*-12]]]},['cradle_'+n]:{r:[[0,O],[.25,O],[.8,[14,0,s*-118]]]},['cradle_fore_'+n]:{r:[[0,O],[.25,O],[.9,[10,0,s*150]]]},
    ['leg_'+n]:{r:[[0,O],[.8,[24,0,s*8]]]},['shin_'+n]:{r:[[0,O],[.8,[-55,0,0]]]}}))});
 // ---- Iron Halo: the eyes open, the halo sinks around it, whirls, draws tight and bursts outward at 1.0
 {const waist=[-C[0],66-C[1],-C[2]],spin=t=>t<1.3?540*(t/1.3)**2:t<1.8?540+180*ease((t-1.3)/.5):720;
  A.iron_halo=clip(1.8,'once',{halo:{p:[[0,O],[.45,waist],[1.35,waist],[1.8,O]],r:t=>{const f=at([[0,0],[.45,1],[1.35,1],[1.8,0]],t);return[64*f,spin(t),14*f]},s:[[0,1],[.45,1.15],[.85,.9],[1,1.1],[1.6,1]]},...burst(44,[[0,0],[.85,-.08],[1,1],[1.2,1],[1.6,0]]),
   torso:{r:sum([[0,O],[.8,[10,0,0]],[1,[-8,0,0]],[1.3,[-8,0,0]],[1.8,O]],t=>[0,0,tremble(t,.4,.95)*1.5])},head:{r:[[0,O],[.6,[-12,0,12]],[1,[-18,0,12]],[1.8,O]]},
   ...open(.05,.4,1.4,1.8),
   ...both((n,s)=>({['arm_'+n]:{r:pulse(.2,.85,1,1.8,[-10,0,s*20]).map(([t,v])=>t==1?[t,[12,0,s*80]]:[t,v])},['cradle_'+n]:{r:pulse(.2,.8,1.35,1.8,[0,0,s*16])},
     ['hem_'+n]:{r:pulse(.6,1,1.3,1.8,[0,0,s*38])},['leg_'+n]:{r:pulse(.3,.9,1.3,1.8,[14,0,s*3])}}))})}
 // ---- Crimson Verdict: it wakes. The hands leave the head and open wide, the face lifts and at 1.5 turns on its foe
 {const hold=v=>[[0,O],[.6,v.map(x=>x*.3)],[1.3,v],[5.6,v],[6.3,O]];
  A.crimson_verdict=clip(6.3,'once',{...open(.6,1.5,5.5,6.3),
   head:{r:[[0,O],[.8,[14,0,14]],[1.4,[24,0,18]],[1.5,[-6,0,19]],[1.75,[-2,0,19]],[5.6,[-2,0,19]],[6.3,O]]},
   torso:{r:sum([[0,O],[1.3,[13,0,0]],[1.5,[-7,0,0]],[1.8,[-3,0,0]],[5.6,[-3,0,0]],[6.3,O]],t=>[tremble(t,1.6,5.5,7)*.6,0,tremble(t,.7,1.4)*1.5])},
   halo:{r:t=>[0,0,t<1.5?-45*ease(t/1.5):-45+405*ease(Math.min(1,(t-1.5)/4.8))],s:[[0,1],[1.4,1.25],[1.5,1.5],[2.1,1.25],[5.6,1.25],[6.3,1]]},
   ...both((n,s)=>({['cradle_'+n]:{r:hold([0,0,s*-44])},['cradle_fore_'+n]:{r:hold([0,0,s*-20])},['arm_'+n]:{r:hold([14,0,s*72])},['forearm_'+n]:{r:hold([20,0,s*26])},
     ['hand_'+n]:{r:hold([0,0,s*34])},['sleeve_'+n]:{r:hold([0,0,s*-80])},['leg_'+n]:{r:hold([-9,0,0])},['shin_'+n]:{r:hold([-16,0,0])}})),
   ...fingers((i,s)=>hold([-10,0,(i-1.5)*-9*s])),skirt_back:{r:hold([-10,0,0])},hem_back:{r:hold([-22,0,0])},hem_front:{r:hold([10,0,0])}})}
 // ---- Blood Sigil: it is drawn up by its threads, arms spread high, and dropped to the end of them at 2.0
 {const raise=(v,w)=>[[0,O],[.5,v.map(x=>x*.3)],[1.4,v],[1.85,v.map(x=>x*1.06)],[2,w],[2.45,w],[3,O]];
  A.blood_sigil=clip(3,'once',{...open(.8,1.6,2.45,3),root:{p:raise([0,14,0],[0,-12,0])},
   torso:{r:sum(raise([12,0,0],[-24,0,0]),t=>[0,0,tremble(t,1.2,1.85)*2])},head:{r:raise([26,0,12],[-20,0,0])},
   halo:{p:raise([0,16,0],[0,-10,0]),s:raise([.35,0,0],[.1,0,0]).map(([t,v])=>[t,1+v[0]]),r:raise([0,0,45],[0,0,90])},
   ...both((n,s)=>({['arm_'+n]:{r:raise([12,0,s*140],[30,0,s*24])},['forearm_'+n]:{r:raise([0,0,s*20],[10,0,0])},['sleeve_'+n]:{r:raise([0,0,s*-150],[0,0,s*-20])},['hand_'+n]:{r:raise([0,0,s*20],[36,0,0])},
     ['cradle_'+n]:{r:raise([0,0,s*-18],[0,0,s*8])},['leg_'+n]:{r:raise([-12,0,0],[18,0,s*5])},['shin_'+n]:{r:raise([-24,0,0],[-60,0,0])},['hem_'+n]:{r:raise([0,0,s*8],[0,0,s*46])}})),
   ...fingers((i,s)=>raise([-14,0,(i-1.5)*-10*s],[40,0,0])),hem_front:{r:raise([-10,0,0],[36,0,0])},hem_back:{r:raise([-14,0,0],[-40,0,0])}})}

 // ---- Fang Line: one hand leaves the head and draws a line down and out to the ground before it
 {const k=v=>[[0,O],[.7,v.map(x=>-x*.3)],[1,v],[1.25,v],[1.7,O]];
  A.fang_line=clip(1.7,'once',{...open(.3,.8,1.3,1.7),torso:{r:k([-13,0,0])},head:{r:k([-10,0,-14])},halo:{r:[[0,O],[.7,[0,0,-25]],[1,[0,0,18]],[1.7,O]]},
   cradle_right:{r:k([10,0,-52])},cradle_fore_right:{r:k([52,0,-34])},arm_right:{r:k([64,0,8])},forearm_right:{r:k([18,0,0])},hand_right:{r:k([34,0,0])},
   arm_left:{r:k([-14,0,-34])},forearm_left:{r:k([0,0,-20])},...fingers((i,s)=>k([s>0?-18:30,0,(i-1.5)*-6*s])),skirt_back:{r:k([-12,0,0])},hem_back:{r:k([-24,0,0])}})}
 // ---- Dark Congregation: it is lifted on its threads, hanging open to receive them, and set down as they come
 {const up=(v,w)=>[[0,O],[.9,v.map(x=>x*.4)],[2.3,v],[2.5,w],[2.95,w],[3.4,O]];
  A.dark_congregation=clip(3.4,'once',{...open(1.6,2.3,2.9,3.4),root:{p:up([0,13,0],[0,-3,0])},torso:{r:sum(up([14,0,0],[-9,0,0]),t=>[0,0,tremble(t,1.4,2.45)*1.4])},head:{r:up([30,0,10],[-8,0,0])},
   halo:{p:up([0,15,0],[0,-2,0]),s:up([.3,0,0],[.05,0,0]).map(([t,v])=>[t,1+v[0]]),r:t=>[0,0,360*ease(Math.min(1,t/3.4))]},
   ...both((n,s)=>({['cradle_'+n]:{r:up([0,0,s*-52],[0,0,s*-18])},['cradle_fore_'+n]:{r:up([0,0,s*-38],[0,0,0])},['arm_'+n]:{r:up([8,0,s*66],[40,0,s*40])},['forearm_'+n]:{r:up([12,0,s*40],[10,0,0])},
     ['hand_'+n]:{r:up([28,0,s*20],[-20,0,0])},['sleeve_'+n]:{r:up([0,0,s*-90],[0,0,s*-30])},['leg_'+n]:{r:up([-10,0,s*-2],[6,0,0])},['shin_'+n]:{r:up([-20,0,0],[0,0,0])},['hem_'+n]:{r:up([0,0,s*22],[0,0,s*40])}})),
   ...fingers((i,s)=>up([-12,0,(i-1.5)*-10*s],[24,0,0])),hem_front:{r:up([12,0,0],[34,0,0])},hem_back:{r:up([-30,0,0],[-40,0,0])}})}
 // ---- Grimoire Pages: it plucks its own threads, hand after hand, and each pluck lets fly
 {const hold=v=>[[0,O],[.8,v],[2.05,v],[2.5,O]],flick=(s,t)=>t<.7||t>2.2?0:Math.max(0,Math.sin((t/.6+(s>0?.5:0)+.07)*2*Math.PI))**2;
  A.grimoire_pages=clip(2.5,'once',{...open(.4,.9,2.05,2.5),torso:{r:t=>[at(hold([-4,0,0]),t)[0],4*(flick(1,t)-flick(-1,t)),tremble(t,.4,.95)*1.3]},head:{r:hold([4,0,-19])},halo:{r:t=>[0,0,t*130*at(hold([1,0,0]),t)[0]]},
   ...both((n,s)=>({['arm_'+n]:{r:t=>[at(hold([30,0,0]),t)[0]+34*flick(s,t),0,at(hold([0,0,s*46]),t)[2]]},['forearm_'+n]:{r:t=>[at(hold([24,0,0]),t)[0]+22*flick(s,t),0,0]},['hand_'+n]:{r:t=>[30*flick(s,t),0,0]},
     ['sleeve_'+n]:{r:hold([0,0,s*-40])}})),
   ...fingers((i,s)=>t=>[at(hold([-8,0,0]),t)[0]+40*flick(s,t-i*.03),0,(i-1.5)*-7*s])})}
 // ---- Enrage: for once it is not calm. It shakes on its threads, then the head comes upright, the eyes open and all of it flies wide
 {const k=v=>[[0,O],[.85,v.map(x=>-x*.2)],[1,v],[1.45,v],[1.8,O]];
  A.enrage=clip(1.8,'once',{...open(.8,1,1.5,1.8),root:{p:k([0,8,0])},torso:{r:sum(k([15,0,0]),t=>[tremble(t,.2,.9)*1.6,0,tremble(t,.2,.9,8)*2.4+tremble(t,1,1.5,9)*1.6])},head:{r:k([22,0,21])},
   halo:{s:k([.5,0,0]).map(([t,v])=>[t,1+v[0]]),r:k([0,0,110])},
   ...both((n,s)=>({['cradle_'+n]:{r:k([0,0,s*-58])},['cradle_fore_'+n]:{r:k([0,0,s*-30])},['arm_'+n]:{r:k([0,0,s*104])},['forearm_'+n]:{r:k([0,0,s*30])},['sleeve_'+n]:{r:k([0,0,s*-118])},['leg_'+n]:{r:k([-14,0,s*3])},['hem_'+n]:{r:k([0,0,s*40])}})),
   ...fingers((i,s)=>k([-16,0,(i-1.5)*-14*s])),hem_front:{r:k([30,0,0])},hem_back:{r:k([-40,0,0])}})}
 A.price_paid=rise(m);
 A.cast=clip(1,'loop',{head:{r:t=>[0,0,6]},halo:{r:t=>[0,0,4*Math.sin(t*2*Math.PI)]},...both((n,s)=>({['arm_'+n]:{r:t=>[20,0,s*34]},['forearm_'+n]:{r:t=>[26,0,0]}}))});
 // ---- arrival: it is drawn down out of nothing, folded, on threads; the halo opens over it and the head is put to its side last
 {const k=(v,on=.3,full=2)=>[[0,v],[on,v],[full,v.map(x=>-x*.04)],[2.5,O]];
  A.spawn=clip(2.5,'once',{root:{p:k([0,46,0],.1,2.1)},torso:{r:k([-30,0,0],.6,2.1)},head:{r:k([-40,0,21],1.6,2.4)},
   halo:{s:[[0,.1],[.3,.1],[1.4,1.15],[2.5,1]],r:k([0,0,-270],.3,2.2)},
   ...both((n,s)=>({['cradle_'+n]:{r:k([0,0,s*22],1,2.2)},['arm_'+n]:{r:k([44,0,s*-14],.9,2.2)},['forearm_'+n]:{r:k([70,0,s*-20],.9,2.2)},['leg_'+n]:{r:k([52,0,0],.5,2)},['shin_'+n]:{r:k([-100,0,0],.5,2)}})),
   hem_front:{r:k([24,0,0])},hem_back:{r:k([-24,0,0])}})}
 follow(m,64);
 // Iron Halo draws the threads in: they hang short from the ring round it
 {const K=A.iron_halo.keys;for(let i=0;i<8;i++)K['thread_'+i].s=K['thread_'+i].s.map(([t,v])=>[t,fix(v*at([[0,1],[.15,1],[.4,.12],[1.35,.12],[1.75,1],[1.8,1]],t))])}
 // the threads are gone once they have parted
 for(let i=0;i<8;i++)A.death.keys['thread_'+i].s=[[0,1],[.15,1],[.25,0],[1,0]];
}
/** What runs while a warning builds: the bright heart round the ring, and beads down the threads, ever faster. */
function travel(m,star){const strikes={iron_halo:1,crimson_verdict:1.5,blood_sigil:2,fang_line:1,dark_congregation:2.5,grimoire_pages:1,enrage:1};
 for(const[k,s]of Object.entries(strikes)){const A=m.anims[k],u=t=>Math.min(1,t/s)**2;
  const add=(b,ch)=>Object.assign(A.keys,clip(A.length,A.loop,{[b]:ch}).keys);
  add('warn_ring',{r:t=>[0,0,-540*u(t)],...(k=='iron_halo'?{s:t=>t<.82?1:0}:{})});
  if(star)for(let i=0;i<8;i++){const len=find(m,'warn_thread_'+i).cubes[0].size[1];add('warn_bead_'+i,{p:t=>[0,(len-5)*(t>=s?1:(u(t)*2+i*.13)%1),0]})}}}
export function animate(m,star){(star?god:pontiff)(m);travel(m,star)}
