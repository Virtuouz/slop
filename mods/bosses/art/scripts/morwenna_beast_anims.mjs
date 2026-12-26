// The clips of Morwenna's last form (#393). Something wears the body of a dancer and doesn't know how: it snaps from one pose
// into the next in a tenth of a second, two or three times in a row and never at an even beat, a little too far each time.
// Between the fits she is almost still, but a fine tremble goes on. Nothing sways softly, and nothing is held stiff either.
// A fit never raises a blade, so it can't be taken for an attack: those are drawn back at once, held, and then fall.
// The moments in TIMES are also those of the fight. Places are in model units, 16 to a block, she faces -z and +x is her right; a
// negative first angle leans forward, a negative second one turns her to her right.
import{clip,held,posed,snaps,tremble}from'./morwenna_beast_rig.mjs';

/** What the fight has to know of each move, in seconds: how long the warning is, when the blow lands (from, to), from when
 * the next move may begin, and the length. */
export const TIMES={
 swipe_right:{length:1.1,warning:.55,blow:[.55,.7],free:.8},swipe_left:{length:1.1,warning:.55,blow:[.55,.7],free:.8},
 swipe_right_follow:{length:.9,warning:.35,blow:[.35,.5],free:.6},swipe_left_follow:{length:.9,warning:.35,blow:[.35,.5],free:.6},
 swipe_both:{length:1.3,warning:.65,blow:[.65,.8],free:.95},swipe_both_follow:{length:1.1,warning:.45,blow:[.45,.6],free:.75},
 swipe_both_follow_left:{length:1.1,warning:.45,blow:[.45,.6],free:.75},
 dive:{length:.8,warning:0,blow:null,free:.8},uppercut:{length:1.2,warning:0,blow:[.1,.4],free:.8},pool_swipe:{length:1.3,warning:.3,blow:[.3,.5],free:.85},
 portal_dash:{length:1.1,warning:0,blow:[.15,.55],free:.75},volley:{length:2.2,warning:1.2,blow:[1.2,1.3],free:1.8},
 rise:{length:1.6,warning:0,blow:null,free:1.6},weak_start:{length:.8},weak_end:{length:1},hurt:{length:.35},death:{length:3.2}};
/** How far under the ground nothing of her shows. */
const UNDER=-132;
const FLAT=[0,0,0];

export function animate(m){const G=m.rig,RA=G.arm_right,LA=G.arm_left,toe=n=>G['leg_'+n].toe;

 /** How she stands: the pose the model is built in. */
 const REST={hips:FLAT,lean:FLAT,waist:FLAT,chest:FLAT,neck:FLAT,head:FLAT,jaw:[0],thorns:[0,0],sink:FLAT,wind:FLAT,
  hand_right:RA.wrist,hand_left:LA.wrist,blade_right:held(RA.grip.y,RA.grip.z.map(v=>-v)),blade_left:held(LA.grip.y,LA.grip.z.map(v=>-v)),elbow_right:[1,-.35,.5],elbow_left:[-1,-.1,.5],
  foot_right:[...toe('right'),0,0],foot_left:[...toe('left'),0,0],knee_right:[.16,.15,-1],knee_left:[-.16,.15,-1]};
 const other=n=>n.replace(/right|left/,q=>q=='right'?'left':'right'),flip={blade:q=>[q[0],q[1],-q[2],-q[3]],hand:v=>[-v[0],v[1],v[2]],elbow:v=>[-v[0],v[1],v[2]],knee:v=>[-v[0],v[1],v[2]],foot:v=>[-v[0],v[1],v[2],v[3],-v[4]],};
 /** The same pose on the other side. */
 const mirror=P=>Object.fromEntries(Object.entries(P).map(([c,v])=>{const k=flip[c.split('_')[0]];return k&&c.includes('_')?[other(c),k(v)]:[c,['lean','waist','chest','neck','head'].includes(c)?[v[0],-v[1],-v[2]]:['hips','sink','wind'].includes(c)?[-v[0],v[1],v[2]]:v]}));
 const C=(name,loop,from,to,keys,o={})=>{const f=posed(TIMES[name].length,from,to,keys,o.late);return clip(G,TIMES[name].length,loop,o.over?t=>o.over(f(t),t):f,o)},a={},plus=(v,d,k=1)=>v.map((x,i)=>x+d[i]*k);

 /** The fine tremble of the whole body, over a pose at a time. k: how strong, 1 while she is calm. */
 const nervous=L=>{const w=[...Array(14)].map((_,i)=>tremble(L,i)),v=(t,i,a)=>[0,1,2].map(j=>w[i+j](t)*a[j]);return(P,t,k=1)=>({...P,chest:plus(P.chest,v(t,0,[.5,.4,.5]),k),head:plus(P.head,v(t,3,[.8,.7,1.1]),k),hand_right:plus(P.hand_right,v(t,6,[.12,.22,.12]),k),hand_left:plus(P.hand_left,v(t,9,[.12,.22,.12]),k),jaw:[P.jaw[0]+w[12](t)*.05*k]})};
 // ---- standing, 16 s: poses of the bride's dance, each thrown into at once and broken off by the next
 {const L=16,N=nervous(L),O={hips:FLAT,lean:FLAT,waist:FLAT,chest:FLAT,neck:FLAT,head:FLAT,hand_right:FLAT,hand_left:FLAT,jaw:[0],thorns:[0,0]},
   // her weight on one hip and her face thrown to the side
   A={...O,hips:[3.2,-1.2,0],lean:[-1.5,4,4],waist:[0,2,-5],chest:[2,6,-7],neck:[0,-3,4],head:[0,-26,14],hand_right:[1,4,-2],hand_left:[1,-1,0]},
   B={...O,hips:[-3.4,-1.6,1],lean:[-2,-5,-4],waist:[0,-3,6],chest:[3,-9,9],neck:[0,4,-5],head:[-4,30,-18],hand_right:[-1,-2,0],hand_left:[-2,5,-2],jaw:[.3]},
   // a shoulder up to her ear
   S={...O,hips:[1,0,0],chest:[4,8,-12],neck:[3,0,-7],head:[-3,8,33],hand_right:[2,5,-2],thorns:[4,2]},
   // thrown back, as if pulled by the hair; and listening, bent forward
   U={...O,hips:[0,1.2,1],lean:[5,0,0],waist:[2,0,0],chest:[8,-4,3],neck:[-4,0,0],head:[-13,-12,-12],hand_right:[1,-1,2],hand_left:[-1,-1,2],jaw:[.6],thorns:[-6,4]},
   F={...O,hips:[0,-2.2,-1],lean:[-6,0,2],waist:[-2,0,0],chest:[-6,5,0],neck:[5,0,0],head:[12,24,-12],hand_right:[0,-1,-2],hand_left:[0,-1,-2]},
   fits=[[1.1,A],[1.27,{...A,head:[2,-37,23]}],[3,B],[3.13,A],[3.31,{...B,head:[-4,38,-8]}],[4.85,{...O,head:[0,0,-13]}],[6.5,S],[6.61,U],[6.8,S],[7.95,O],[8.7,F],[8.86,{...F,head:[9,-27,15]}],[10.7,B],[10.82,O],[10.98,U],[11.12,A],[12.6,{...O,head:[0,34,0]}],[12.74,O],[14.1,{...F,head:[6,-8,-30]}],[14.24,{...S,head:[-3,12,26]}],[15.1,O]],
   ch=Object.fromEntries(Object.keys(O).map(c=>[c,snaps(fits.map(([t,P])=>[t,P[c]]))]));
  a.idle=clip(G,L,'loop',t=>{const P={...REST};for(const c in ch)P[c]=plus(REST[c],ch[c](t));return N(P,t)},{fps:40})}

 // ---- on tiptoe. Distance in the stance comes from Look.gaits, in blocks per second.
 // Match the velocity at both ends of the swing too. The toe sweeps past its landing place and claws back.
 const gait=(run,period,down,speed,lift)=>{
  const L=period*4,N=nervous(L),travel=speed*16,air=period-down;
  const twitch=snaps(run?[[.46,[4,5,16]],[.59,[-3,-6,-10]],[.71,FLAT],[1.68,[4,-8,-18]],[1.83,[0,4,7]],[2.12,FLAT],[2.72,[6,3,10]],[2.84,FLAT]]:
   [[.42,[-3,-6,17]],[.56,[2,4,-9]],[.76,FLAT],[1.81,[5,8,-21]],[1.93,[-2,6,13]],[2.06,FLAT],[3.34,[5,-9,14]],[3.6,FLAT],[4.65,[-6,4,-16]],[4.8,FLAT]]);
  const foot=(s,u)=>{
   const k=Math.max(0,(u-down)/air),swing=Math.sin(Math.PI*k)**2;
   const z=travel*(u-down/2-period*k*k*(3-2*k))-(run?5:6);
   const roll=Math.max(0,Math.min(1,(u/down-.57)/.43));
   return [s*(6+.6*swing),.12+lift*swing,z,-(run?34:25)*roll*roll*(3-2*roll)*(1-k*k*(3-2*k))-(run?14:10)*swing,0]
  };
  return clip(G,L,'loop',t=>{
   const phase=t/period,w=(lag,f=1)=>Math.tanh(1.65*Math.sin((phase-lag)*f*2*Math.PI))/Math.tanh(1.65);
   const load=w(-.015),turn=w(-.23),swing=w(-.15),drop=w(run?-.11:-.01,2);
   const twist=(run?21:17)*turn,roll=(run?8:7)*load,h=twitch(t);
   // Right hip forward, left shoulder forward. The neck unwinds the shoulders to keep her gaze level.
   const P={...REST,hips:[(run?2.8:3.6)*load,(run?-1:2)-(run?3.6:2.6)*drop,run?-6:-3],
    lean:[(run?-29:-7)-2*drop,twist,roll],waist:[run?-5:-2,-twist*.65,-roll*.65],
    chest:[(run?-7:-4)-3*drop,-twist*1.35,-roll*1.35],neck:[run?14:6,twist*.72,roll*.5],
    head:plus([(run?23:6)+4*drop,twist*.28,roll*.5],h),jaw:[(run?.55:.16)+.13*drop+.02*Math.abs(h[2])],
    foot_right:foot(1,t%period),foot_left:foot(-1,(t+period/2)%period),
    elbow_right:[.65,.65,.7],elbow_left:[-.65,-1,.55],wind:[-55*w(.12),0,run?740:140],stride:w(-.17)};
   // The low hook scrapes along behind her. The other swings clear, broadside.
   P.hand_right=[20+1.5*swing,40.5,(run?-8:-4)+12*swing];
   P.blade_right=held([.42,-.32,1],[-.08,-1,-.36]);
   P.hand_left=[-25+2*swing,51-3*swing,-10-15*swing];
   P.blade_left=held([-.74,-.55,-.32-.45*swing],[.52,-.55,-.55]);
   return N(P,t)
  },{fps:40})
 };
 a.walk=gait(false,1.4,.8,2.35,13);
 a.run=gait(true,.8,.325,7.2,15);

 // ---- the swipes. The blade goes up at once and stands there with its broad side to whom she hunts, a crescent beside her
 // head. Then hips and shoulders bring it round, and it hangs from the arm as if it were its last joint
 const crescent=(s,x=.5,y=.86)=>held([s*x,y,-.04],[-s*y,x,-.06]);
 const WR={hips:[4,-4,3],lean:[-3,-16,-4],waist:[0,-14,0],chest:[5,-28,-8],neck:[0,20,2],head:[0,30,12],jaw:[.6],hand_right:[34,67,-1],blade_right:crescent(1),elbow_right:[.7,-.5,1],hand_left:[-22,42,-22],blade_left:held([-.5,-.75,-.35],[.55,-.6,-.55]),thorns:[-7,0]},
  FR={hand_right:[32,58,-20],blade_right:held([.85,.3,-.6],[-.55,-.35,-.8]),elbow_right:[1,0,.6]},
  MR={hips:[0,-6,-6],lean:[-13,4,0],waist:[-5,4,0],chest:[-6,14,0],neck:[4,-6,0],head:[8,-10,0],jaw:[1],hand_right:[17,40,-33],blade_right:held([.35,-.42,-1],[-1,-.1,-.3]),elbow_right:[1,.3,.2],hand_left:[-28,46,-4],blade_left:held([-.8,-.5,.3],[.2,-.4,-.9])},
  ER={hips:[-3,-6,-6],lean:[-11,17,4],waist:[-4,15,0],chest:[-5,32,4],neck:[2,-18,0],head:[4,-26,-6],jaw:[.7],hand_right:[-15,34,-33],blade_right:held([-.95,-.3,-.35],[-.3,-.1,1]),elbow_right:[.8,.3,-.6],hand_left:[-35,56,8],blade_left:held([-.8,.45,.3],[-.45,-.75,-.3]),elbow_left:[-.6,-.5,1],thorns:[7,0]};
 // the weight goes first, the head and the thorns come last
 const late={hips:-.03,lean:-.03,waist:-.015,neck:.02,head:.035,thorns:.05,jaw:-.02},fast={fps:40,late};
 // a pose, k of the way beyond it from another
 const past=(A,B,k)=>Object.fromEntries(Object.entries(B).map(([c,v])=>{let o=A[c]??v;if(c.startsWith('blade')&&o.reduce((s,x,i)=>s+x*v[i],0)<0)o=o.map(x=>-x);return[c,v.map((x,i)=>x+(x-o[i])*k)]}));
 // up in a tenth of a second and too far; held, shaking harder and harder; a last twitch back; the blow; and back up at once
 const swipe=(W,F,M,E,u,from=REST)=>[[.11,past(from,W,.14)],[.18,past(from,W,-.03)],[Math.min(.24,u-.14),W],[u-.11,W],[u-.05,past(from,W,.1)],[u-.01,past(from,W,.08)],[u+.03,F],[u+.07,M],[u+.13,past(M,E,.1)],[u+.18,past(M,E,-.04)],[u+.23,E],[u+.33,E],[u+.42,Object.fromEntries(Object.keys(E).map(c=>[c,past(E,{[c]:REST[c]},.1)[c]]))],[u+.5,Object.fromEntries(Object.keys(E).map(c=>[c,REST[c]]))]];
 const shaken=(name,u)=>{const N=nervous(TIMES[name].length);return(P,t)=>N(P,t,t<u?.6+2*(t/u)**2:t<u+.13?0:t<u+.33?2.2:1)},hit=(name,from,W,F,M,E,u)=>a[name]=C(name,'once',from,REST,swipe(W,F,M,E,u,from),{...fast,over:shaken(name,u)});
 const lw=mirror(WR),lf=mirror(FR),lm=mirror(MR),le=mirror(ER),full=P=>({...REST,...P});
 hit('swipe_right',REST,WR,FR,MR,ER,.55);hit('swipe_left',REST,lw,lf,lm,le,.55);
 // after another one she is already coiled: the arm that strikes next came up while the first went round
 hit('swipe_right_follow',full(le),WR,FR,MR,ER,.35);hit('swipe_left_follow',full(ER),lw,lf,lm,le,.35);
 // both: two crescents beside her head, then across each other, the right one above
 const WB={hips:[0,3,5],lean:[7,0,0],waist:[6,0,0],chest:[12,0,0],neck:[-4,0,0],head:[-14,0,0],jaw:[1.2],hand_right:[33,71,2],blade_right:crescent(1,.42,.9),elbow_right:[.8,-.5,1],hand_left:[-34,66,2],blade_left:crescent(-1,.56,.82),elbow_left:[-.8,-.5,1],thorns:[-9,5]},
  FB={hand_right:[33,64,-18],blade_right:held([.85,.4,-.6],[-.5,-.2,-.85]),hand_left:[-33,52,-19],blade_left:held([-.85,.15,-.6],[.55,-.35,-.8])},
  MB={hips:[0,-7,-7],lean:[-16,0,0],waist:[-7,0,0],chest:[-10,0,0],neck:[6,0,0],head:[16,0,0],jaw:[1],hand_right:[17,46,-34],blade_right:held([.4,-.25,-1],[-1,-.1,-.4]),elbow_right:[1,.3,.2],hand_left:[-17,33,-33],blade_left:held([-.4,-.3,-1],[1,-.1,-.4]),elbow_left:[-1,.3,.2]},
  EB={hips:[0,-9,-7],lean:[-20,0,0],waist:[-8,0,0],chest:[-11,0,0],neck:[8,0,0],head:[20,0,0],jaw:[.7],hand_right:[-8,45,-36],blade_right:held([-.9,-.12,-.5],[-.45,-.1,.9]),elbow_right:[1,.3,-.5],hand_left:[8,29,-35],blade_left:held([.9,-.2,-.5],[.45,-.1,.9]),elbow_left:[-1,.3,-.5],thorns:[8,0]};
 hit('swipe_both',REST,WB,FB,MB,EB,.65);hit('swipe_both_follow',full(ER),WB,FB,MB,EB,.45);hit('swipe_both_follow_left',full(le),WB,FB,MB,EB,.45);

 // ---- the pool: her own place is above it, and the root goes under
 const dangle=(y,z)=>({foot_right:[5,y,z,-55,0],foot_left:[-5,y-3,z+4,-62,0]}),planted={foot_right:REST.foot_right,foot_left:REST.foot_left};
 const CR={hips:[0,-13,2],lean:[-24,0,0],waist:[-10,0,0],chest:[-12,0,0],neck:[8,0,0],head:[14,0,0],jaw:[.3],hand_right:[24,42,-18],hand_left:[-25,41,-15]},
  UP={hips:[0,8,-2],lean:[6,0,0],waist:[4,0,0],chest:[6,0,0],hand_right:[22,82,-12],hand_left:[-22,80,-12],blade_right:held([.45,1,.1],[-.2,.1,-1]),blade_left:held([-.45,1,.1],[.2,.1,-1]),elbow_right:[1,0,.4],elbow_left:[-1,0,.4]};
 // The neck goes first. The shoulders answer, a fraction later, in the other direction.
 const fit=(L,keys,strength=()=>1)=>{
  const head=snaps(keys),N=nervous(L);
  return(P,t)=>N({...P,head:plus(P.head,head(t)),chest:plus(P.chest,head(t-.035),-.3)},t,strength(t))
 };
 const burst=(name,from,keys,shakes,rises=.3,to=REST)=>{
  const dive=name=='dive',weak=name.startsWith('weak_'),over=fit(TIMES[name].length,shakes);
  const home=dive?undefined:name=='weak_start'?a.weak:a.idle;
  a[name]=C(name,dive?'hold':'once',full(from),full(to),keys,{fps:40,rises,home,kneels:weak,over})
 };
 burst('dive',REST,[
  [.12,{...past(REST,CR,.1),...planted,sink:FLAT}],[.22,{...CR,...planted,sink:FLAT}],
  [.38,{...UP,...dangle(6,6),sink:[0,6,0]}],[.46,{...UP,sink:[0,3,0]}],
  [.66,{sink:[0,-86,0]}]],[[.09,[0,9,16]],[.21,[-4,-5,-12]],[.38,FLAT]],1,{...UP,...dangle(4,8),sink:[0,UNDER,0]});
 const surface={...CR,hand_left:[-25,44,-15],hand_right:[24,45,-18],hips:[0,-6,2],lean:[-14,0,0],head:[-22,0,10],waist:[-8,0,0],chest:[-10,0,0]};
 burst('rise',{...CR,...dangle(4,8),sink:[0,UNDER,0],head:[-26,0,10]},[
  [.31,{...CR,sink:[0,-44,0]}],[.45,{sink:[0,-47,0]}],[.63,{...surface,sink:[0,-13,0],...dangle(3,4)}],
  [.83,{...surface,sink:[0,-16,0]}],[1.01,{...planted,sink:FLAT,hips:[0,-8,1],lean:[-17,0,0]}],
  [1.16,{...surface,head:[-16,0,12]}],[1.29,past(surface,REST,.13)],[1.4,REST]],
  [[.29,[10,0,-18]],[.52,FLAT],[.7,[6,-17,8]],[.85,FLAT],[1.13,[0,11,-14]],[1.28,FLAT]],1);
 const LOW={hips:[0,-6,2],lean:[-16,14,0],waist:[-8,8,0],chest:[-10,16,0],neck:[6,0,0],head:[14,0,0],jaw:[.8],...dangle(2,10),hand_right:[20,26,-24],blade_right:held([.4,-.5,-1],[-.1,1,-.5]),elbow_right:[1,.2,.4],hand_left:[-22,34,-10],blade_left:held([-.5,-.8,.2],[.4,-.2,-1])},
  HIGH={hips:[0,3,-4],lean:[6,-10,0],waist:[4,-6,0],chest:[8,-14,-4],neck:[-2,0,0],head:[-6,8,4],jaw:[1.2],hand_right:[26,88,-16],blade_right:held([.42,1,-.12],[-.12,.1,-1]),elbow_right:[1,-.2,.2],hand_left:[-30,45,2],blade_left:held([-.6,-.7,.45],[.4,-.3,-1])};
 const land={sink:FLAT,...planted,hips:[0,-9,1],lean:[-12,0,0],head:[6,0,0]};
 burst('uppercut',{...LOW,sink:[0,UNDER,0]},[
  [.12,{...LOW,sink:[0,-48,0]}],[.26,{hand_right:[27,58,-36],blade_right:held([.45,.25,-1],[-.05,1,.1]),elbow_right:[1,-.1,.3]}],
  [.38,{...HIGH,sink:[0,7,0],...dangle(3,9)}],[.48,{...HIGH,sink:[0,9,0]}],
  [.59,{...HIGH,sink:[0,7,0]}],[.74,{...land,chest:[-9,6,3],hand_right:[30,55,-21]}],
  [.84,{...land,hips:[0,-6,1]}],[1.02,past(land,REST,.08)]],
  [[.32,[6,-8,9]],[.48,[0,4,-8]],[.61,FLAT],[.75,[-12,0,13]],[.89,FLAT]],.6);
 const cut={...ER,hand_right:[-15,46,-33]};
 burst('pool_swipe',{...WR,...dangle(2,10),sink:[0,UNDER,0]},[
  [.18,{...WR,sink:[0,-18,0]}],[.28,{...WR,sink:[0,-20,0]}],
  [.36,{...MR,hand_right:[17,50,-33],sink:[0,-20,0]}],[.46,{...past(MR,cut,.08),sink:[0,-20,0]}],
  [.56,{...cut,sink:[0,-19,0]}],[.69,{...cut,sink:[0,-17,0],...dangle(2,10)}],
  [.9,land],[1.06,past(cut,REST,.07)],[1.16,REST]],
  [[.13,[0,-9,12]],[.25,FLAT],[.45,[5,6,-13]],[.57,FLAT],[.84,[0,14,9]],[1,FLAT]]);
 // ---- the dash: flat in the air, legs behind her. The game moves her forward
 const FLY={hips:[0,2,6],lean:[-62,0,0],waist:[-6,0,0],chest:[-4,0,0],neck:[14,0,0],head:[42,0,0],jaw:[1],foot_right:[5,26,54,-100,0],foot_left:[-5,20,48,-110,0],knee_right:[.2,-.6,-1],knee_left:[-.2,-.6,-1],hand_left:[-27,34,-4],blade_left:held([-.4,-.2,1],[-.9,-.2,0]),elbow_left:[-1,.3,.4],wind:[0,300,6000]};
 const launch={...FLY,chest:[-4,-20,0],hand_right:[34,42,2],blade_right:held([.85,.1,.4],[.4,-.1,-.9]),elbow_right:[1,0,.6]};
 const through={...FLY,chest:[-6,24,0],hand_right:[-12,30,-38],blade_right:held([-.9,-.1,-.45],[-.4,-.1,.9]),elbow_right:[.8,.3,-.5]};
 burst('portal_dash',launch,[
  [.12,{...launch,chest:[-4,-25,0]}],[.31,{...FLY,hand_right:[20,33,-38],blade_right:held([.5,-.05,-1],[-1,-.1,-.4])}],
  [.47,through],[.55,{...through,chest:[-5,18,-7]}],
  [.68,{...planted,hips:[0,-12,-2],lean:[-26,8,0],chest:[-10,20,0],head:[18,0,0],hand_right:[-10,30,-32],wind:FLAT,jaw:[.5]}],
  [.8,{...land,chest:[-7,14,0]}],[.96,past(land,REST,.1)]],
  [[.07,[3,-8,10]],[.2,FLAT],[.43,[0,9,-14]],[.56,FLAT],[.66,[-5,-9,14]],[.82,FLAT]]);

 // ---- the volley: she folds in on herself and opens
 const IN={hips:[0,-14,3],lean:[-30,0,0],waist:[-16,0,0],chest:[-20,0,0],neck:[-8,0,0],head:[-14,0,0],jaw:[-.3],hand_right:[11,42,-23],hand_left:[-11,43,-22],blade_right:held([.72,-.62,-.35],[-.7,-.6,-.35]),blade_left:held([-.72,-.62,-.35],[.7,-.6,-.35]),elbow_right:[1,.1,.2],elbow_left:[-1,.1,.2],thorns:[10,-6]},
  OUT={hips:[0,4,3],lean:[10,0,0],waist:[8,0,0],chest:[14,0,0],neck:[-4,0,0],head:[-16,0,0],jaw:[1.5],hand_right:[37,62,2],hand_left:[-37,64,2],blade_right:held([1,.35,.2],[.1,-.3,-1]),blade_left:held([-1,.35,.2],[-.1,-.3,-1]),elbow_right:[.6,-.6,.8],elbow_left:[-.6,-.6,.8],thorns:[-10,10]};
 // Two contractions, then the burst. The blast carries the veil behind the horns.
 const gather=fit(TIMES.volley.length,[[.14,[6,10,16]],[.28,FLAT],[.58,[-5,-16,-10]],[.71,FLAT],
  [.92,[7,9,13]],[1.05,FLAT],[1.34,[-4,6,12]],[1.48,FLAT],[1.78,[5,-7,-15]],[1.92,FLAT]],
  t=>1+3*Math.max(0,Math.min(t/1.14,(1.24-t)/.1))**2);
 a.volley=C('volley','once',REST,REST,[
  [.14,{...IN,lean:[-14,0,0],hips:[0,-8,2],head:[0,0,-9]}],[.25,{chest:[-10,0,0]}],
  [.42,IN],[.57,{...IN,hips:[0,-12,3]}],[.94,IN],[1.14,{...IN,hips:[0,-16,3]}],
  [1.25,past(IN,OUT,.06)],[1.35,OUT],[1.57,{...OUT,thorns:[-7,12]}],
  [1.71,{...OUT,head:[-21,0,5],hips:[0,2,3]}],[1.89,past(OUT,REST,.09)],[2,REST]],
  {fps:40,home:a.idle,over:(P,t)=>({...gather(P,t),blast:Math.max(0,Math.min(1,(t-1.08)/.12,(2.04-t)/.25))})});

 // ---- on her knees: praying as the bride did, or weak
 const knees={foot_right:[6,1.6,33,-128,0],foot_left:[-6,1.6,33,-128,0],knee_right:[.2,-.8,-.7],knee_left:[-.2,-.8,-.7]};
 const PRAY=full({...knees,hips:[0,-14.5,3],lean:[-3,0,0],waist:[2,0,0],chest:[-4,0,0],neck:[-4,0,0],head:[-16,-4,4],jaw:[-.2],hand_right:[2.6,43,-19],hand_left:[-2.6,43,-19],blade_right:held([.72,-.66,-.4],[-.7,-.66,-.3]),blade_left:held([-.72,-.66,-.4],[.7,-.66,-.3]),elbow_right:[1,-.8,.3],elbow_left:[-1,-.8,.3]});
 {const L=12,pray=fit(L,[[.78,[6,0,-10]],[.9,FLAT],[2.32,[-5,-12,15]],[2.44,FLAT],[3.1,[17,0,12]],[3.25,[14,-3,9]],[4.05,[14,-3,-13]],[4.19,FLAT],
   [5.42,[0,5,19]],[5.55,[4,-9,-8]],[5.72,FLAT],[7.4,[0,19,-15]],[7.55,[0,16,-12]],[8.9,[19,16,-12]],[9.06,[16,0,3]],[9.9,FLAT],[11.1,[0,-9,16]],[11.25,FLAT]]),
   clasp=snaps([[.74,2],[.93,0],[3.06,4],[3.26,2],[4.12,0],[5.4,-1],[5.6,0],[7.35,3],[7.6,0],[8.86,5],[9.1,2],[9.86,0],[11,2],[11.26,0]]);
  a.prayer=clip(G,L,'loop',t=>{const [b]=clasp(t);return pray({...PRAY,hips:plus(PRAY.hips,[0,.22*b,0]),chest:plus(PRAY.chest,[b,0,0]),
   jaw:[-.2+.12*b],hand_right:plus(PRAY.hand_right,[0,b,0]),hand_left:plus(PRAY.hand_left,[0,b,0])},t)},{fps:40,kneels:true})}
 const WEAK=full({hips:[0,-14.5,1],lean:[-26,0,4],waist:[-12,0,0],chest:[-14,-4,4],neck:[8,0,0],head:[26,8,-16],jaw:[.5],foot_right:[8,.4,-8,0,0],knee_right:[.5,.3,-1],foot_left:[-8,1.6,33,-128,0],knee_left:[-.35,-.8,-.7],hand_right:[28,25,-17],hand_left:[-27,24,-13],blade_right:held([.6,-.42,-.75],[-1,-.1,-.2]),blade_left:held([-.6,-.4,-.75],[1,-.1,-.2]),elbow_right:[1,.6,.6],elbow_left:[-1,.6,.6]});
 {const L=8,weak=fit(L,[[.52,[6,-8,12]],[.68,FLAT],[1.5,[-6,0,14]],[1.65,[-3,0,8]],[2.4,FLAT],[3.22,[-10,4,-7]],[3.4,FLAT],
   [4.9,[8,-12,26]],[5.05,[5,-9,19]],[5.34,FLAT],[6.2,[-6,9,-12]],[6.38,FLAT],[7.45,[2,0,16]],[7.56,FLAT]]),
   heave=snaps([[.46,1],[.65,0],[1.46,-.7],[1.68,0],[2.33,1],[2.5,0],[3.16,1.3],[3.3,-.4],[3.41,0],[4.83,1],[5.02,0],[6.14,-1],[6.35,0],[7.42,1],[7.58,0]]);
  a.weak=clip(G,L,'loop',t=>{const [b]=heave(t);return weak({...WEAK,hips:plus(WEAK.hips,[.8,1,0],b),chest:plus(WEAK.chest,[4*b,0,-2*b]),
   jaw:[.5+.32*b],hand_right:plus(WEAK.hand_right,[2*b,2*b,0])},t)},{fps:40,kneels:true})}
 const reel={hips:[0,2,6],lean:[10,0,0],chest:[10,0,0],head:[-14,0,10],jaw:[1.2]};
 burst('weak_start',REST,[[.13,{...reel,...planted}],[.24,{...reel,foot_right:[8,3,-6,0,0]}],
  [.45,{...WEAK,hips:[0,-16,1],chest:[-18,-4,4]}],[.57,{...WEAK,head:[30,8,-16]}],[.69,WEAK]],
  [[.12,[4,-8,-14]],[.26,FLAT],[.43,[-9,4,12]],[.55,FLAT]],.1,WEAK);
 burst('weak_end',WEAK,[[.14,{...WEAK,hips:[0,-13,-1],lean:[-22,0,0],head:[6,0,0]}],[.28,WEAK],
  [.45,{...CR,foot_left:[-7,5,18,-50,0]}],[.59,{...CR,...planted}],[.74,past(CR,REST,.13)],[.86,REST]],
  [[.1,[6,9,-14]],[.25,FLAT],[.56,[-6,-9,12]],[.71,FLAT]],.1);

 // ---- a flinch goes on top of whatever she does, on bones that nothing else moves
 const K=(...ks)=>({r:ks});a.hurt={length:TIMES.hurt.length,loop:'once',keys:{flinch_body:K([0,FLAT],[.05,[5,-7,3]],[.15,[2,-3,1]],[.35,FLAT]),flinch:K([0,FLAT],[.05,[12,9,-14]],[.1,[4,-5,8]],[.2,[2,2,-2]],[.35,FLAT])}};
 // a last fit runs through her, one more jerk when all seems over, and she is still
 const fallen=full({...PRAY,hips:[0,-17,3],lean:[-20,0,0],waist:[-16,0,0],chest:[-20,0,0],neck:[-14,0,0],head:[-26,-6,10],jaw:[0],thorns:[-14,-8],hand_right:[8,25,-22],hand_left:[-8,25,-22],blade_right:held([.9,-.22,-.5],[-.5,-.25,-.85]),blade_left:held([-.9,-.22,-.5],[.5,-.25,-.85])});
 const last=fit(TIMES.death.length,[[.22,[0,14,10]],[.35,[0,-12,-14]],[.49,[6,8,16]],[.65,FLAT],
  [.96,[10,4,-16]],[1.1,FLAT],[1.35,[0,0,20]],[1.48,[4,0,-12]],[1.61,FLAT],[2.14,[8,-10,16]],[2.27,FLAT],
  [2.85,[14,-6,-18]],[2.98,FLAT]],t=>Math.min(1.6,(3.2-t)*5));
 const stagger={...reel,hips:[0,3,6],lean:[14,0,0],chest:[16,0,0],head:[-24,0,18],jaw:[1.6],hand_right:[33,54,-4],hand_left:[-33,56,-2]};
 a.death=C('death','hold',REST,fallen,[
  [.12,{...stagger,...planted}],[.26,reel],[.53,{...stagger,chest:[12,8,0]}],[.7,{...reel,...planted}],
  [.96,{...PRAY,hips:[0,-16,4],lean:[-8,0,0],head:[-30,0,6],jaw:[1],hand_right:[16,42,-18],hand_left:[-16,44,-18]}],
  [1.12,{...PRAY,head:[-25,0,6]}],[1.31,PRAY],[1.66,{...PRAY,chest:[-8,3,0]}],
  [1.83,PRAY],[2.31,{...PRAY,head:[-24,0,6]}],[2.52,fallen],[2.66,{...fallen,lean:[-17,0,0]}],[2.8,fallen]],
  {fps:40,kneels:true,over:last});
 // she also arrives out of the pool
 a.spawn=a.rise;m.anims=a}
