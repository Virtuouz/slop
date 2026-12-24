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
 {const waist=[-C[0],56-C[1],-C[2]],spin=t=>t<1.3?540*(t/1.3)**2:t<1.8?540+180*ease((t-1.3)/.5):720;
  A.iron_halo=clip(1.8,'once',{halo:{p:[[0,O],[.45,waist],[1.35,waist],[1.8,O]],r:t=>[90*at([[0,0],[.45,1],[1.35,1],[1.8,0]],t),spin(t),0],s:[[0,1],[.45,1.15],[.85,.9],[1,1.1],[1.6,1]]},...burst(44,[[0,0],[.85,-.08],[1,1],[1.2,1],[1.6,0]]),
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
 follow(m,64);
 // the threads are gone once they have parted
 for(let i=0;i<8;i++)A.death.keys['thread_'+i].s=[[0,1],[.15,1],[.25,0],[1,0]];
}
export function animate(m,star){(star?god:pontiff)(m)}
