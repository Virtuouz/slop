// Celophane's other moves (#279), made of the same gestures as her lightning: the hand comes from below, palm up, one hand
// leads and the other has its own way, the wrist goes first and the fingers unroll last, and whatever rose floats down.
//  phase                     she gathers something between her hands, not to be seen, and gives it back to the sky
//  beam_charge, _fire, _end  she opens her arms for the light, breathes while it swells, and lets it go
//  hurt, weak_hurt           she turns her face away from a hit, without haste; nothing below her shoulders cares
//  arm_in_*, _held_, _out_*  she reaches into a crack beside her as into a sleeve (celophane_arm comes out above)
//  arms_join_*, _held, _out  the other arm goes into its crack too, and both are stuck there
// Every clip that begins or ends standing does so in the first pose of idle. What a move meets half way, the game bends
// into it (Glide).
import{add,sub,mul,unit,lerp,ease,dot,cross,T,mm,frame,turn}from'./celophane_lib.mjs';
import{path}from'./celophane_lightning.mjs';

const TAU=2*Math.PI,S=(t,a,b)=>ease((t-a)/(b-a));
/** Seconds. DoomAttack, CelophaneFight and BeamClearStep know PHASE and LET_GO. */
export const PHASE=4.5,LET_GO=2.8,FLINCH=.9;
/** The way of a flinch, 0 to 1 and back: quick to give, slow to return. */
export const flinch=(t,len=FLINCH)=>t<.18?Math.sin(t/.18*Math.PI/2)**1.5:1-ease((t-.18)/(len-.18));

const POSES={
 // before her waist the one hand bears what the other covers
 bear:{arm:[.36,-.88,-.3],fore:[-.6,-.3,-.74],hand:[-.8,-.06,-.6],palm:[-.12,.94,-.3],curl:.3,first:.24,spread:.35,lift:.2},
 bearing:{arm:[.42,-.85,-.32],fore:[-.62,-.18,-.76],hand:[-.82,.06,-.56],palm:[-.1,.97,-.2],curl:.36,first:.3,spread:.3,lift:.35},
 cover:{arm:[.5,-.78,-.38],fore:[-.6,.24,-.76],hand:[-.84,.02,-.54],palm:[-.2,-.94,-.26],curl:.3,first:.2,spread:.4,lift:.5},
 covering:{arm:[.55,-.74,-.38],fore:[-.62,.16,-.76],hand:[-.84,-.1,-.52],palm:[-.2,-.94,-.2],curl:.36,first:.28,spread:.3,lift:.6},
 // parting: the elbows go first, the hands hang back
 part:{arm:[.8,-.42,-.42],fore:[.2,-.02,-.97],hand:[-.02,.1,-1],palm:[-.1,.95,.12],curl:.42,first:.36,spread:.4,lift:.8},
 partHigh:{arm:[.84,-.24,-.48],fore:[.22,.3,-.92],hand:[0,.28,-.96],palm:[-.3,.86,.3],curl:.42,first:.34,spread:.4,lift:1},
 // open to the sky, the leading hand higher
 wide:{arm:[.97,-.08,-.2],fore:[.88,.4,-.28],hand:[.84,.5,-.2],palm:[-.44,.74,-.5],curl:.12,first:.04,spread:1,lift:1.2},
 high:{arm:[.94,.16,-.14],fore:[.72,.68,-.22],hand:[.64,.76,-.1],palm:[-.62,.5,-.6],curl:.1,first:.02,spread:1,lift:1.5},
 wider:{arm:[.97,-.02,-.16],fore:[.93,.34,-.2],hand:[.92,.4,-.06],palm:[-.36,.86,-.3],curl:.16,first:.08,spread:.9,lift:1.2},
 higher:{arm:[.95,.2,-.1],fore:[.82,.6,-.12],hand:[.8,.6,.04],palm:[-.52,.68,-.44],curl:.14,first:.06,spread:.9,lift:1.45},
 turned:{arm:[.92,-.24,-.28],fore:[.92,.02,-.38],hand:[.95,-.1,-.3],palm:[-.4,-.5,-.76],curl:.22,first:.14,spread:.6,lift:.9},
 sinking:{arm:[.66,-.7,-.26],fore:[.5,-.68,-.53],hand:[.56,-.4,-.72],palm:[-.3,-.86,.1],curl:.24,first:.16,spread:.4,lift:.35},
 // the beam: her arms bear the sky while the light swells
 sky:{arm:[.95,-.06,.1],fore:[.88,.42,-.14],hand:[.82,.6,-.2],palm:[-.46,.56,-.7],curl:.2,first:.1,spread:.7,lift:1},
 skyHigh:{arm:[.93,.08,.14],fore:[.8,.6,-.12],hand:[.7,.76,-.16],palm:[-.5,.4,-.78],curl:.16,first:.06,spread:.8,lift:1.2},
 // reaching: the hand gathers low and is carried out beside her
 aside:{arm:[.62,-.74,-.26],fore:[.4,-.62,-.68],hand:[.5,-.62,-.6],palm:[-.2,.7,-.7],curl:.4,first:.4,spread:.2,lift:.3},
 // and the other hand opens low meanwhile, for balance
 balance:{arm:[.46,-.84,-.28],fore:[.2,-.66,-.72],hand:[.26,-.5,-.82],palm:[-.3,.86,-.4],curl:.32,first:.24,spread:.4,lift:.25}};


/** The turn from one orientation to another, a share w of it, by the shortest way. */
function between(A,B,w){const D=mm(B,T(A)),c=Math.max(-1,Math.min(1,(D[0][0]+D[1][1]+D[2][2]-1)/2)),a=Math.acos(c);if(a<1e-4)return B;
 const[x,y,z]=unit([D[2][1]-D[1][2],D[0][2]-D[2][0],D[1][0]-D[0][1]]),C=Math.cos(a*w),s=Math.sin(a*w),k=1-C;
 return mm([[C+x*x*k,x*y*k-z*s,x*z*k+y*s],[y*x*k+z*s,C+y*y*k,y*z*k-x*s],[z*x*k-y*s,z*y*k+x*s,C+z*z*k]],A)}

export function moveClips({m,ARM,CHAINS,kit:{STAND,arm,put,strands},at,G,set,R,mv_,sc,clip,open,flare,bowPose,style,RINGS}){
 const P={...POSES,...style?.moves};
 const SIDES=[[-1,'left'],[1,'right']];
 /**
  * Her body: how far she leans to a side (-1 left, 1 right), has breathed in, looks down, and arches (1) or folds (-1). Chest
  * first, then neck and head; hair, gown and rings answer last.
  */
 function body(now,at_,t,lag){const b=d=>at_(t-d),[w,up,,arch]=b(0);
  mv_(now,'float',[0,3.4*up+5*arch,0]);R(now,'hips',[1.5*b(.05)[3],-2*w,0]);R(now,'torso',[1.6*up+8*arch,-4.5*b(.05)[0],-1.8*b(.1)[0]]);
  R(now,'neck',[-4.5*b(.12)[2]+5*b(.1)[3],-5*b(.16)[0],-2.2*b(.16)[0]]);R(now,'head',[-4*b(.2)[2]+9*b(.18)[3],-3*b(.24)[0],0]);
  style?.body(now,d=>b(d*lag),{R,mv_,sc});
  for(const{b:bone,i,hair,k}of strands){const[l0,u0,,a0]=b(hair?.16+i*.08+(k%3)*.03:.1+i*.06+(k%3)*.02),l=w-l0,bob=up-u0+.7*(arch-a0);
   // a bowed head doesn't carry its hair along like a plate: it goes on hanging
   R(now,bone,hair?[-(3.5+3.5*i)*bob-(i?0:16*Math.min(0,a0)),0,(5+5*i)*l]:[0,0,(1.6+1.6*i)*l])}
  RINGS.forEach((r,i)=>R(now,r+'_tilt',[1.4*b(.14+i*.05)[1]+3*b(.2+i*.08)[3],0,1.8*b(.18+i*.05)[0]]))}
 /** One clip: an arm for each side, her body, and what comes on top. */
 const move=(len,hands,bodyAt,more=()=>{},rate=20,loop='hold')=>clip(m,len,loop,t=>{const now=structuredClone(STAND);body(now,bodyAt,t,loop=='loop'?0:2.4*Math.min(1,(len-t)/1.2));
  for(const[s,n]of SIDES)if(hands[n])put(now,s,n,hands[n](t),hands[n](t-.14));more(now,t);return now},rate);
 const spin=(now,deg)=>RINGS.forEach((r,i)=>R(now,r,[0,0,(i==1?-1:1)*deg]));
 const rest=len=>[[len-.12,'home',0],[len,'home']],begin=at_=>[[0,'home'],[at_,'home',0]];
 const out={};

 // ---- the change of phase
 {const L=arm('left',[...begin(.12),[.8,'sink'],[1.45,P.bear],[1.85,P.bearing],[2.25,P.part],[2.75,P.wide],[3.2,P.wider],[3.6,P.turned],[4.02,P.sinking],...rest(PHASE)]);
 const Rt=arm('right',[...begin(.22),[.95,'swing'],[1.5,P.cover],[1.85,P.covering],[2.2,P.partHigh],[2.65,P.high],[3.1,P.higher],[3.52,P.turned],[3.95,P.sinking],...rest(PHASE)]);
 const way=path([[0,[0,0,0,0]],[.5,[.05,.45,.1,.05]],[1.6,[-.25,-.1,.3,-.5]],[1.95,[-.1,.1,.2,-.45]],[2.65,[.25,1.3,-.7,1]],[3.2,[.2,1.1,-.5,.8]],[3.95,[.05,.25,.1,.1]],[PHASE,[0,0,0,0]]]);
 // her bow stays small: she looks down at whom she fights as it is
 out.phase=move(PHASE,{left:L,right:Rt},way,(now,t)=>{const wideOpen=S(t,1.95,2.7)*(1-S(t,3,4.2));
  if(wideOpen>0)flareOver(now,.42*S(t,2.05,2.95)*(1-S(t,3.05,4.4)),.45);
  RINGS.forEach((r,i)=>sc(now,r+'_tilt',1-.14*S(t,.4+i*.1,1.6)*(1-S(t,1.95+i*.1,2.6))+.26*S(t,2.05+i*.12,2.85+i*.12)*(1-S(t,3.1+i*.1,4.3))));
  spin(now,360*S(t,1.3,PHASE));open(now,.45*wideOpen);style?.phase(now,t,{R,S})},30)}
 /** Hair and gown spread, added to how they hang: flare() alone would forget how they swing. */
 function flareOver(now,w,up){const f={};flare(f,w,up);for(const[b,{r}]of Object.entries(f)){const own=m.bones.find(q=>q.name==b);if(own)now[b]={...now[b],r:add(now[b]?.r??[0,0,0],r)}}}

 // ---- the beam. The light takes 6 to 11 seconds to come, so she goes on breathing for as long
 const LONG=12,breathing=(f,ph)=>t=>{const A=[...f(t)],k=S(t,1.8,3.2),w=(d,a)=>a*k*Math.sin((t-d)/4.6*TAU+ph);A[1]+=w(0,.035);A[7]+=w(.25,.055);A[13]+=w(.5,.08);A[12]+=w(.7,.04);A[19]+=w(.6,.04);A[20]+=w(.6,.05);A[21]+=w(.6,.05);return A};
 const raise={right:breathing(arm('right',[...begin(.1),[.62,'sink'],[1.05,'swing'],[1.6,P.partHigh],[2.4,P.skyHigh,0],[LONG,P.skyHigh]]),0),
  left:breathing(arm('left',[...begin(.35),[1,'sink'],[1.5,P.aside],[2.05,P.part],[2.95,P.sky,0],[LONG,P.sky]]),1.9)};
 const drawn=path([[0,[0,0,0,0]],[.6,[.05,.3,.3,-.12]],[1.5,[.4,.9,0,.2]],[2.6,[.05,1.3,0,.45]],[LONG,[.05,1.3,0,.45]]]);
 const lit=(now,k,face,shake)=>{R(now,'neck',[-5*k,0,shake*.6]);R(now,'head',[-9*k+shake,0,0]);mv_(now,'float',[0,2*k,3*k]);flareOver(now,.3*k,.35);
  for(const r of RINGS)sc(now,r+'_tilt',1+.12*k);for(const[,n]of SIDES)mv_(now,'eye_'+n,[0,-.35*k,0]);open(now,face)};
 /** The rings gather speed with the light, for so long. */
 const swell=t=>t<3?10*t*t:90+60*(t-3);
 out.beam_charge=move(LONG,raise,t=>{const b=drawn(t),k=S(t,2.4,3.6);return[b[0],b[1]+.22*k*Math.sin(t/4.6*TAU),b[2],b[3]]},(now,t)=>{lit(now,S(t,.2,2.2),S(t,.9,2.8),0);spin(now,swell(t))});
 const held=n=>{const A=arm(n,[[0,P[n=='left'?'sky':'skyHigh']],[1,P[n=='left'?'sky':'skyHigh']]]);return()=>A(.5)},still=()=>[.05,1.3,0,.45];
 out.beam_fire=move(1,{left:held('left'),right:held('right')},still,(now,t)=>{lit(now,1,1,Math.sin(t*9*TAU)*1.1+Math.sin(t*13*TAU)*.6);R(now,'head',[4,0,0]);mv_(now,'float',[0,0,4]);spin(now,360*t)},40,'loop');
 {const L=arm('left',[[0,P.sky],[.12,P.sky,0],[.55,P.wider],[1.05,P.turned],[1.65,P.sinking],...rest(LET_GO-.2),[LET_GO,'home']]),Rt=arm('right',[[0,P.skyHigh],[.3,P.skyHigh,0],[.85,P.higher],[1.4,P.turned],[2,P.sinking],...rest(LET_GO)]);
 const way=path([[0,still()],[.6,[.15,1.5,-.1,.5]],[1.5,[.15,.6,.3,-.1]],[2.2,[.03,.05,.12,-.05]],[LET_GO,[0,0,0,0]]]);
 out.beam_end=move(LET_GO,{left:L,right:Rt},way,(now,t)=>{lit(now,1-S(t,.2,2.3),1-S(t,.15,1.7),0);spin(now,-60*(1-S(t,0,2.4)))},30)}

 // ---- hit: her face turns aside, a shoulder comes up after it. The rest of her goes on
 const struck=(now,k,late,down=1)=>{R(now,'head',[(-4+9*(down-1))*k,8*k,-5*k]);R(now,'neck',[2*k,3*k,-2*k]);for(const[s,n]of SIDES){mv_(now,'shoulder_'+n,[0,(s<0?1.3:.7)*late,0])}};
 out.hurt=clip(m,FLINCH,'once',t=>{const now={};struck(now,flinch(t),flinch(Math.max(0,t-.07),FLINCH-.07));return now},40);
 {const low=bowPose(1,0),keep=['neck','head','shoulder_left','shoulder_right'];m.pose=null;
 out.weak_hurt=clip(m,FLINCH,'once',t=>{const now={};for(const b of keep)if(low[b])now[b]=structuredClone(low[b]);const k=flinch(t);R(now,'head',[4*k,5*k,-3*k]);R(now,'neck',[1.5*k,2*k,-1.5*k]);
  for(const[,n]of SIDES)mv_(now,'shoulder_'+n,[0,1.4*flinch(Math.max(0,t-.07),FLINCH-.07),0]);return now},40)}

 // ---- an arm into the crack beside her
 m.pose=null;const IN=2.6,OUT=2.6,ARMS={};
 for(const[s,n]of SIDES){const A=ARM[n],o=n=='left'?'right':'left',Sh=at('shoulder_'+n,m.bones.find(b=>b.name=='arm_'+n).pivot);
  // what is left on this side when she has reached in, the angle her elbow keeps, and so where the crack is
  const LEFT=.36*A.Lf,REACH=Math.sqrt(A.Lu**2+LEFT**2-2*A.Lu*LEFT*Math.cos(152*Math.PI/180)),dir=unit([s*.92,-.16,-.42]),C=add(Sh,mul(dir,REACH));
  m.bones.find(b=>b.name=='crack_'+n).pivot=C;
  const TIPS=A.Lf+18,depth=path([[0,[TIPS]],[1.25,[TIPS]],[1.75,[A.Lf+5]],[IN,[LEFT],0]]),back=path([[0,[LEFT],0],[.95,[A.Lf+5]],[1.5,[TIPS]],[OUT,[TIPS]]]);
  /** Each part beyond the crack is gone, and what is half through is drawn back into what comes before it. */
  const pass=(now,len)=>{for(const[i,k]of[1,2,3].entries()){const a=A.Lf*i/3,z=A.Lf*(i+1)/3;if(len<=a+.5)sc(now,`fore${k}_${n}`,0);else if(len<z)mv_(now,`fore${k}_${n}`,[0,z-len,0])}
   if(len<A.Lf+3.5)sc(now,'hand_'+n,0);A.fingers.forEach(F=>F.names.forEach((b,j)=>{if(A.Lf+(F.names.length==2?3+j*4:7+j*3.4)+1.7>len)sc(now,b,0)}))};
  /** The arm goes over from the way it was told to pointing through the crack, len being from elbow to crack. */
  function through(now,len,w){if(w<=0)return;m.pose=now;const S0=at('shoulder_'+n,m.bones.find(b=>b.name=='arm_'+n).pivot),free=['arm_','forearm_','hand_'].map(b=>G(b+n)),hung=G('drape_'+n),d_=sub(C,S0),d=Math.hypot(...d_),e=unit(d_),
    l=Math.max(Math.abs(d-A.Lu)+.1,Math.min(d+A.Lu-.1,len)),a=(A.Lu**2-l*l+d*d)/(2*d),h=Math.sqrt(Math.max(0,A.Lu**2-a*a)),pole=[s*.35,-.85,.5],q=unit(sub(pole,mul(e,dot(pole,e)))),E=add(add(S0,mul(e,a)),mul(q,h)),f=sub(C,E);
   const want=[frame(sub(E,S0),[0,0,-1]),frame(f,[0,.35,-1]),frame(f,[0,.6,-1])];['arm_','forearm_','hand_'].forEach((b,i)=>set(now,b+n,between(free[i],want[i],w)));
   // the sleeve hangs straight down all the while, clear of her gown
   const sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);set(now,'drape_'+n,between(hung,turn(sleeve.v[0],[s*.3,-1,.27]),w))}
  const open_={arm:[.8,-.4,-.4],fore:[.8,-.3,-.5],hand:[.85,-.3,-.45],palm:[-.1,.5,-.86],curl:.06,first:0,spread:.15,lift:.8};
  const there=arm(n,[...begin(.12),[.65,'sink'],[1.05,P.aside],[1.6,open_],[IN,open_,0]]),here=arm(n,[[0,open_],[1.35,open_,0],[1.8,P.aside],[2.2,P.sinking],...rest(OUT)]);
  const poise=arm(o,[...begin(.3),[1.1,'sink'],[1.9,P.balance],[IN,P.balance,0]]),settle=arm(o,[[0,P.balance],[.5,P.balance,0],[1.4,'sink'],...rest(OUT)]);
  const lean=path([[0,[0,0,0,0]],[.55,[-.25*s,.5,.4,0]],[1.35,[-.2*s,.8,.2,0]],[IN,[1*s,.25,.35,-.05]]]),LEANT=[1*s,.25,.35,-.05];
  const upright=path([[0,LEANT],[1,[.45*s,.8,.2,0]],[1.8,[-.1*s,.4,.15,0]],[OUT,[0,0,0,0]]]);
  const side=(now,k)=>{R(now,'head',[-2*k,-s*6*k,0]);R(now,'neck',[0,-s*3*k,0])};
  out['arm_in_'+n]=move(IN,{[n]:there,[o]:poise},lean,(now,t)=>{side(now,S(t,.4,1.5));through(now,depth(t)[0],S(t,.75,1.4));if(t>1.3)pass(now,depth(t)[0])},40);
  const inside=there(IN),beside=poise(IN);
  out['arm_held_'+n]=move(4,{[n]:()=>inside,[o]:()=>beside},t=>add(LEANT,[.06*Math.sin(t/4*TAU)*s,.22*Math.sin(t/4*TAU),0,0]),(now,t)=>{side(now,1);R(now,'head',[0,1.6*Math.sin(t/4*TAU),0]);through(now,LEFT,1);pass(now,LEFT)},10,'loop');
  out['arm_out_'+n]=move(OUT,{[n]:here,[o]:settle},upright,(now,t)=>{side(now,1-S(t,.5,1.9));through(now,back(t)[0],1-S(t,1.35,1.9));if(t<1.4)pass(now,back(t)[0])},40)
  ARMS[n]={s,o,LEFT,TIPS,Lf:A.Lf,through,pass,side,open_,here,back,inside,LEANT}}
 // ---- the other arm goes in after it, and both are stuck: she hangs between them, folded over, and pulls
 const JOIN=1.8,HUNG=[0,.05,1,-.62],both=(now,k)=>{for(const[,n]of SIDES){const q=ARMS[n];q.through(now,q.LEFT*(1+.3*k),1);q.pass(now,q.LEFT*(1+.3*k))}};
 for(const[,n]of SIDES){const q=ARMS[n],o=q.o,p=ARMS[o],len=path([[0,[p.TIPS]],[.8,[p.TIPS]],[1.2,[p.Lf+5]],[JOIN,[p.LEFT],0]]);
  const follows=arm(o,[[0,P.balance],[.15,P.balance,0],[.55,P.aside],[1,p.open_],[JOIN,p.open_,0]]),down=path([[0,q.LEANT],[.45,[.8*q.s,.6,.2,.1]],[1.15,[-.2*q.s,.1,.8,-.3]],[JOIN,HUNG,0]]);
  out['arms_join_'+n]=move(JOIN,{[n]:()=>q.inside,[o]:follows},down,(now,t)=>{q.side(now,1-S(t,.2,1.5));q.through(now,q.LEFT,1);q.pass(now,q.LEFT);p.through(now,len(t)[0],S(t,.4,.95));if(t>.85)p.pass(now,len(t)[0])},40)}
 const IN_BOTH=Object.fromEntries(SIDES.map(([,n])=>[n,()=>ARMS[n].inside]));
 // two pulls in each round, the second one harder; between them she sinks back
 const pull=t=>{const w=(a,b,c)=>S(t,a,b)*(1-S(t,b+.12,c));return .7*w(.3,.95,1.9)+w(2.1,2.75,3.85)},tug=t=>{const k=pull(t),y=Math.sin(t/4*TAU);return[.22*y,.05+.75*k,1-.7*k,-.62+.75*k]};
 out.arms_held=move(4,IN_BOTH,tug,(now,t)=>{const k=pull(t);both(now,k);R(now,'head',[0,2*Math.sin(t/4*TAU),0]);for(const[,n]of SIDES)mv_(now,'shoulder_'+n,[0,2.2*k,0])},20,'loop');
 // they come free one just after the other, and she rises with them
 {const free=path([[0,HUNG],[.5,[0,.6,.3,.25]],[1.1,[.15,.95,-.1,.3]],[1.9,[-.05,.35,.1,0]],[OUT,[0,0,0,0]]]),late={right:0,left:.12},T_=(t,n)=>Math.max(0,t-late[n]*(1-S(t,1.6,2.5)));
 out.arms_out=move(OUT,Object.fromEntries(SIDES.map(([,n])=>[n,t=>ARMS[n].here(T_(t,n))])),free,(now,t)=>{for(const[,n]of SIDES){const q=ARMS[n],u=T_(t,n),l=q.back(u)[0];q.through(now,l,1-S(u,1.35,1.9));if(u<1.4)q.pass(now,l)}},40)}
 return out}
