// Celophane's lightning (#184, #278). She doesn't hit anything: she lifts a hand, the sky answers, and she conducts the
// strikes, one hand handing over to the other. The bolts are fast, she isn't.
//  lightning_raise_*  out of standing: her weight goes over, elbow, wrist and fingers follow, light in the open hand
//  lightning_first_*  the hand waits, the light leaves it upward, and it turns over: the bolt falls at the clip's end
//  lightning_pass_*   the same out of the strike before: this hand comes up as the other one sinks. As often as needed
//  lightning_down_*   after the last: both hands sink home, and she stands as idle begins
//  lightning_hurt     a hit meanwhile: only her head
// All are windows of one movement, told by the time to the strike, so they join with their speed. In a row every seam is
// the moment of a strike.
import{add,sub,mul,unit,lerp,ease,dot,mv,frame,turn,T}from'./celophane_lib.mjs';

/** Seconds: from the first sign to the strike, the raise before it, and the way home. LightningStrikes knows them. */
export const BEAT=.8,RAISE=1.5,DOWN=2.1;
const START=-BEAT-RAISE;
/** From one time to another, eased. */
const S=(t,a,b)=>ease((t-a)/(b-a));
/** Up to 1 between a and b, back to 0 between c and d. */
const bell=(t,a,b,c,d)=>S(t,a,b)*(1-S(t,c,d));
const slerp=(a,b,u)=>{const w=Math.acos(Math.max(-1,Math.min(1,dot(a,b))));return w<1e-3?b:add(mul(a,Math.sin((1-u)*w)/Math.sin(w)),mul(b,Math.sin(u*w)/Math.sin(w)))};
/** Goes on from f at time 0 with the speed f has there, through the points [time, value], resting at each. */
const onward=(f,points)=>{const e=1e-3,v=(f(e)-f(-e))/(2*e);let a=[0,f(0),v];const parts=points.map(([t,p])=>{const q=[a,[t,p,0]];a=q[1];return q});
 return t=>{if(t<=0)return f(t);const s=parts.find(q=>t<=q[1][0]);if(!s)return points.at(-1)[1];
  const[[t0,p0,v0],[t1,p1]]=s,L=t1-t0,u=(t-t0)/L;return p0*(1+2*u)*(1-u)**2+v0*L*u*(1-u)**2+p1*u*u*(3-2*u)}};

export function lightningClips({m,ARM,CHAINS,idle,G,set,R,mv_,sc,fingers,clip}){
 const SIDES=[[-1,'left'],[1,'right']],JOINTS=['arm','forearm','hand'];
 const strands=CHAINS.filter(c=>!/^drape/.test(c.bones[0])).flatMap(c=>c.bones.map((b,i)=>({b,i,hair:!c.gown,k:+b.match(/\d+/)[0]})));
 // standing is the pose idle begins with, so that the way there and back shows no seam
 const STAND={};for(const[b,ch]of Object.entries(idle))STAND[b]=Object.fromEntries(Object.entries(ch).map(([c,ks])=>[c,ks[0][1]]));
 m.pose=structuredClone(STAND);
 // where each part of an arm points, and where its palm looks: standing, low and open, high, and as it gives
 const HOW={};for(const[s,n]of SIDES)HOW[n]=JOINTS.map((j,i)=>{const g=T(G(j+'_'+n));return{rest:[mul(g[1],-1),mul(g[2],-1)],
  low:[[[s*.72,-.62,-.28],[0,0,-1]],[[s*.76,-.24,-.6],[0,.3,-1]],[[s*.7,.2,-.68],[-s*.1,.95,.3]]][i].map(unit),
  high:[[[s*.76,.62,-.2],[0,0,-1]],[[s*.33,.92,-.2],[0,0,-1]],[[s*.12,.93,-.34],[-s*.25,.4,-.88]]][i].map(unit),
  give:[null,null,[[s*.3,-.1,-.95],[-s*.05,-.98,-.1]].map(unit)][i]}});
 m.pose=null;

 // ---- when each part moves, by the time to this strike. The elbow goes first, the fingers last.
 const LIFT=[[-2.15,-1.05],[-1.98,-.88],[-1.82,-.7]],FALL=[[-.34,.34],[-.27,.4],[-.2,.48]],RISE=[[-.36,.36],[-.27,.44],[-.17,.54]],HOME=[[.3,1.75],[.42,1.92],[.56,2.06]];
 const both=f=>JOINTS.map((_,i)=>f(i));
 /** kind: first, pass or down. How far each joint is out of standing, how high each hand is, and where her weight is. */
 function tracks(kind){const first=kind=='first',down=kind=='down';
  const out=both(i=>t=>down&&t>0?1-S(t,...HOME[i]):first?S(t,...LIFT[i]):1);
  const mine=both(i=>t=>(first?1:S(t+BEAT,...RISE[i]))*(1-S(t,...FALL[i])));
  let other=both(i=>t=>(first?0:1-S(t+BEAT,...FALL[i]))+S(t,...RISE[i]));
  // -1: over her other foot, away from the raised hand. 1: over this one
  let weight=t=>first?-S(t,START,-1.35)+2*S(t,-.4,.42):1-2*S(t+BEAT,-.4,.42)+2*S(t,-.4,.42);
  // 1 as she reaches up, 0 as she gives
  const breath=t=>.5+.5*Math.cos((t+.36)/BEAT*2*Math.PI);
  let tall=t=>first&&t<-.36?1.0*S(t,-1.95,-.85)-.45*bell(t,START,-1.95,-1.95,-1.5):breath(t);
  let look=t=>first&&t<-.3?S(t,-1.75,-.75):.5+.5*Math.cos((t+.3)/BEAT*2*Math.PI);
  if(down){other=other.map((f,i)=>onward(f,[[.34+i*.07,Math.min(1,f(0)+.2)],[1.5+i*.1,0]]));weight=onward(weight,[[.5,.75],[1.68,0]]);
   tall=onward(tall,[[.55,-.75],[1.68,0]]);look=onward(look,[[.42,-.6],[1.1,-.5],[DOWN,0]])}
  return{out,mine,other,weight,tall,look}}
 const TRACKS={first:tracks('first'),pass:tracks('pass'),down:tracks('down')};

 /** Her pose t seconds after the strike of side s_. */
 function pose(kind,s_,t){const K=TRACKS[kind],now=structuredClone(STAND),w=K.weight(t),up=K.tall(t),lk=K.look(t-.05);
  // hips and chest: an S from the foot she stands on to the hand that is up
  const lateW=K.weight(t-.09),lateU=K.weight(t-.16);
  mv_(now,'float',[s_*6.5*w,6*up,-1.5*up]);
  R(now,'hips',[0,s_*2.5*w,-s_*2.2*w]);R(now,'torso',[2.5*up,s_*6*lateW,-s_*4.5*lateW]);
  R(now,'neck',[11*lk-4*K.out[0](t),s_*4*lateU,s_*4.5*lateU]);
  for(const[s,n]of SIDES){const me=s==s_,high=me?K.mine:K.other,A=ARM[n];
   const h=high.map(f=>f(t)),o=K.out.map(f=>f(t));
   mv_(now,'shoulder_'+n,[0,2.6*h[0]*o[0],0]);R(now,'shoulder_'+n,[0,0,s*5*h[0]*o[0]]);
   // a hand turns over as it gives, and hangs back while it is on its way up
   const give=me?bell(t,-.24,.02,.1,.62):kind=='first'?0:bell(t+BEAT,-.24,.02,.1,.62);
   const hang=kind=='down'&&t>0?0:.55*bell(me?t+BEAT:t,-.2,.1,.12,.5)*(me&&kind=='first'?0:1);
   JOINTS.forEach((j,i)=>{const q=HOW[n][i],go=k=>{let v=slerp(q.low[k],q.high[k],Math.max(0,Math.min(1,h[i])));
     if(q.give)v=slerp(v,q.give[k],Math.max(give,hang*.6));return unit(slerp(q.rest[k],v,o[i]))};
    set(now,j+'_'+n,frame(go(0),go(1)))});
   // fingers open one after the other, the smallest first, and fold in a wave as the hand gives
   fingers(now,n,(F,i,j)=>{const thumb=F.names.length==2,late=thumb?0:(3-i)*.055,open=kind=='down'&&t>0?1-S(t-late,.5,1.8):kind=='first'?S(t-late,-1.62,-.72):1;
    const at=me?t:kind=='first'?-9:t+BEAT,wave=bell(at-late-j*.05,-.16,.08,.1,.52),tall_=Math.max(0,h[2]);
    const spread=thumb?[0,0,s*10]:j?[0,0,0]:[0,0,s*[8,3,-3,-9][i]*tall_],relax=thumb?0:[7,9,6][j]*(1-.5*tall_);
    return add(mul(add(sub(F.flat[j],F.rest[j]),add(spread,[relax,0,0])),open),[(thumb?8:[15,20,12][j])*wave,0,0])});
   // the sleeve hangs from the elbow and swings after it
   const swing=(high[0](t-.05)-high[0](t-.3))*o[0],sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);
   m.pose=structuredClone(STAND);const hangs=mv(G('drape_'+n),sleeve.v[0]);m.pose=now;
   set(now,'drape_'+n,turn(sleeve.v[0],slerp(unit(hangs),unit([s*(.38-.75*swing),-1,.22+.3*Math.abs(swing)]),S(o[0],0,1))));
   // from the way it hangs when she stands
   now['drape_'+n].r=lerp(STAND['drape_'+n]?.r??[0,0,0],now['drape_'+n].r,S(o[0],0,.15));
   // the light: a glimmer as the fingers open, it swells while the ring shows, and leaves upward just before the bolt
   const to=me?t:kind=='down'?-9:t-BEAT,glimmer=me&&kind=='first'?.22*S(t,-1.25,-.85):0,swell=S(to,-.7,-.32),gone=Math.max(0,Math.min(1,(to+.3)/.24));
   const size=to>=-.05||to<-BEAT&&!glimmer?0:Math.max(glimmer,swell)*(1-.75*gone**2);
   m.pose=now;const g=T(G('hand_'+n)),rise=mv(g,[0,95*gone**2.2,0]);
   sc(now,'glow_'+n,+(size*19*(1+.1*Math.sin(t*31))).toFixed(2));if(size)mv_(now,'glow_'+n,add([0,-8,-5.5],rise))}
  // hair and gown lag behind her weight, the ends most. No later than .4: a clip knows only one strike before its own
  for(const{b,i,hair,k}of strands){const d=hair?Math.min(.4,.2+i*.12+(k%3)*.02):.1+i*.085+(k%3)*.02,lag=s_*(K.weight(t)-K.weight(t-d)),bob=K.tall(t)-K.tall(t-d);
   R(now,b,hair?[-(3+3*i)*bob,0,-(5+5*i)*lag]:[0,0,-(2+2.2*i)*lag])}
  // and the rings lean after her, last of all
  ['ring1','ring2','ring3'].forEach((r,i)=>{const l=K.weight(t-.12-i*.05)*s_;R(now,r+'_tilt',[1.5*K.tall(t-.15)*(kind=='down'&&t>0?1-S(t,.8,2):1),0,-2.6*l])});
  return now}

 const out={};
 for(const[s,n]of SIDES){
  out['lightning_raise_'+n]=clip(m,RAISE,'hold',t=>pose('first',s,t+START));
  out['lightning_first_'+n]=clip(m,BEAT,'hold',t=>pose('first',s,t-BEAT),40);
  out['lightning_pass_'+n]=clip(m,BEAT,'hold',t=>pose('pass',s,t-BEAT),40);
  out['lightning_down_'+n]=clip(m,DOWN,'hold',t=>pose('down',s,t))}
 // the other clips leave her head alone, so that this one can go on top
 out.lightning_hurt=clip(m,.4,'once',t=>{const k=t<.08?t/.08:1-ease((t-.08)/.32);return{head:{r:[-4*k,7*k,-5*k]}}},40);
 return out}
