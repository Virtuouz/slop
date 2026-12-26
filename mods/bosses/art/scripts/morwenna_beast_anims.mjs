// The clips of Morwenna's last form (#393). Something wears the body of a dancer and doesn't know how: she stands dead still,
// then a part of her jerks, the head by itself, and in between a few steps of the bride's dance come up and break off. A jerk
// never lifts a blade, so it can't be taken for an attack: those are drawn back at once, held, and then fall.
// The moments in TIMES are also those of the fight. Places are in model units, 16 to a block, she faces -z and +x is her right; a
// negative first angle leans forward, a negative second one turns her to her right.
import{clip,clock,held,jerks,posed}from'./morwenna_beast_rig.mjs';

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
/** She never moves evenly: she holds a pose and then has the next, as at a very low frame rate. So the clips here are only where
 * her poses come from, and this is what is shown of them (Steps.java): [ticks a pose is held, the second of the clip it is
 * from]. The length of a list is the one the fight counts with; `ticks` is for how long the last pose stays. A clip without a
 * list shows its own time in the uneven HOLDS, which go by the clock of the world. A blow's pose comes on the tick that hits. */
export const HOLDS=[3,2,4,2,3,1,1,6,2,3,1,4],PLACE=true;
export const FRAMES={
 idle:[[14,0],[3,.6],[9,1.4],[2,2.2],[3,2.35],[16,2.45],[2,3.6],[3,3.75],[11,4.3],
  [4,5.5],[3,6],[2,6.4],[5,6.9],[3,7.25],[9,7.5],[2,7.7],[4,7.8],[2,8.25],[12,8.45],[4,9.2],[2,9.7],[4,10.1],[3,10.6],[18,11.4],
  [3,12.45],[8,12.7],[2,13.3],[1,13.4],[2,13.5],[3,13.6],[20,13.7],[2,15.95],[7,16.3],[4,17.3],[3,17.8],[2,18.1],[5,18.5],[13,19.2],
  [3,19.9],[4,20.3],[2,20.7],[4,21.1],[1,21.7],[2,21.8],[4,22.1],[17,22.3],[2,22.95],[6,23.3]],
 swipe_right:[[2,.1],[2,.25],[13,.5],[3,.65],[2,.8],[4,1]],swipe_left:[[2,.1],[2,.25],[13,.5],[3,.65],[2,.8],[4,1]],
 swipe_right_follow:[[2,.08],[1,.18],[10,.32],[3,.45],[2,.6],[4,.8]],swipe_left_follow:[[2,.08],[1,.18],[10,.32],[3,.45],[2,.6],[4,.8]],
 swipe_both:[[2,.1],[3,.3],[14,.6],[3,.75],[2,.95],[6,1.15]],
 swipe_both_follow:[[2,.08],[2,.2],[11,.42],[3,.55],[2,.75],[6,.95]],swipe_both_follow_left:[[2,.08],[2,.2],[11,.42],[3,.55],[2,.75],[6,.95]],
 dive:[[2,.08],[3,.2],[2,.3],[2,.42],[2,.52],[2,.62],[15,.8]],
 rise:[[2,.05],[2,.2],[3,.4],[2,.55],[5,.75],[2,.9],[3,1.1],[6,1.25],[3,1.4],[4,1.6]],
 uppercut:[[1,.03],[2,.1],[3,.3],[4,.42],[2,.6],[4,.8],[3,.95],[5,1.15]],
 pool_swipe:[[2,.08],[4,.25],[3,.42],[2,.52],[5,.7],[3,.9],[7,1.2]],
 portal_dash:[[1,.05],[2,.15],[4,.3],[5,.45],[3,.65],[2,.8],[5,1.05]],
 volley:[[3,.12],[2,.3],[3,.45],[4,.6],[2,.75],[3,.85],[2,.9],[2,.95],[1,1],[2,1.05],[6,1.1],[8,1.3],[3,1.7],[2,1.9],[5,2.15]],
 weak_start:[[2,.1],[4,.25],[2,.4],[3,.55],[5,.78]],weak_end:[[5,.1],[2,.3],[4,.5],[2,.65],[3,.8],[4,1]],
 hurt:[[2,.05],[1,.1],[3,.18],[1,.3]]};
/** The file of it for the game. */
export function steps(m){const loops=Object.entries(m.anims).filter(([,c])=>c.loop=='loop').map(([n])=>n),clips={};for(const[n,c]of Object.entries(m.anims)){const l=FRAMES[n=='spawn'?'rise':n],o=clips[n]={ticks:l?l.reduce((t,[h])=>t+h,0):Math.round(c.length*20)};if(loops.includes(n))o.loop=true;let t=0;if(l)o.frames=l.map(([h,s])=>{const f=[t,s];t+=h;return f})}
 return{place:PLACE,holds:HOLDS,clips}}
/** How far under the ground nothing of her shows. */
const UNDER=-112;
const FLAT=[0,0,0],w2=(t,L,ph=0,f=1)=>Math.sin((t/L*f+ph)*2*Math.PI);

export function animate(m){const G=m.rig,RA=G.arm_right,LA=G.arm_left,toe=n=>G['leg_'+n].toe,way=(d,e)=>held(d,e);
 const back=(d,e)=>held(d,e);
 /** How she stands: the pose the model is built in. */
 const REST={hips:FLAT,lean:FLAT,waist:FLAT,chest:FLAT,neck:FLAT,head:FLAT,jaw:[0],thorns:[0,0],sink:FLAT,wind:FLAT,
  hand_right:RA.wrist,hand_left:LA.wrist,blade_right:held(RA.grip.y,RA.grip.z.map(v=>-v)),blade_left:held(LA.grip.y,LA.grip.z.map(v=>-v)),elbow_right:[1,-.35,.5],elbow_left:[-1,-.1,.5],
  foot_right:[...toe('right'),0,0],foot_left:[...toe('left'),0,0],knee_right:[.16,.15,-1],knee_left:[-.16,.15,-1]};
 const other=n=>n.replace(/right|left/,q=>q=='right'?'left':'right'),flip={blade:q=>[q[0],q[1],-q[2],-q[3]],hand:v=>[-v[0],v[1],v[2]],elbow:v=>[-v[0],v[1],v[2]],knee:v=>[-v[0],v[1],v[2]],foot:v=>[-v[0],v[1],v[2],v[3],-v[4]],};
 /** The same pose on the other side. */
 const mirror=P=>Object.fromEntries(Object.entries(P).map(([c,v])=>{const k=flip[c.split('_')[0]];return k&&c.includes('_')?[other(c),k(v)]:[c,['lean','waist','chest','neck','head'].includes(c)?[v[0],-v[1],-v[2]]:['hips','sink','wind'].includes(c)?[-v[0],v[1],v[2]]:v]}));
 const C=(name,loop,from,to,keys,o={})=>{const f=posed(TIMES[name].length,from,to,keys,o.late);return clip(G,TIMES[name].length,loop,o.over?t=>o.over(f(t),t):f,o)},a={},plus=(v,d,k=1)=>v.map((x,i)=>x+d[i]*k);

 /** A phrase of the bride's dance, u from 0 to 1: hips against the arms, and everything above the hips later. way: to which side. */
 const dance=(u,way)=>{const e=Math.sin(Math.PI*Math.max(0,Math.min(1,u)))**2*way,s=d=>e*Math.sin((u*2-d)*2*Math.PI),l=Math.abs(e);return{hips:[3*s(0),-1.1*l,1*s(.2)],lean:[-1.5*l,4*s(.05),2.6*s(0)],waist:[0,2*s(.08),-4*s(.06)],chest:[2*l,6*s(.12),-5*s(.12)],neck:[0,-3*s(.18),4*s(.18)],head:[-3*l,-6*s(.24),7*s(.26)],
  hand_right:[2*s(.1),3.4*l+2.4*s(.1),-2*l],hand_left:[2*s(.16),3*l-2.4*s(.16),-2*l]}};
 // ---- standing, 24 s: nothing in it comes twice. Even her breath stops while she is still
 {const L=24,step=clock([[0,0],[4.6,0],[7.45,.46],[8.6,.46],[11,1],[12,1]]),step2=clock([[0,0],[16.8,0],[18.95,.4],[19,.49],[19.5,.49],[21.6,1]]),air=clock([[0,0],[1.9,.4],[4.1,.4],[7.45,1.2],[8.6,1.2],[12.2,2.1],[16.1,2.1],[19,2.8],[19.5,2.8],[22.05,3.4],[23,3.4],[24,4]]),
   head=jerks([[2.2,[0,-4,18]],[2.35,[2,-6,12]],[2.4,[2,-6,15]],[3.6,[-5,14,-12]],[3.75,[-4,11,-9]],[4,[0,0,0]],[7.45,[-3,-9,14]],[7.7,[-3,-9,-9]],[7.75,[-2,-7,-6]],[8.25,[-7,10,20]],[8.6,[0,0,0],.15],[12.4,[0,17,0]],[12.55,[0,0,0]],[13.3,[7,0,-7]],[13.4,[-6,5,10]],[13.5,[6,-4,-10]],[13.6,[-3,6,23]],[13.65,[-3,6,19]],[15.9,[-3,8,25]],[16.05,[0,0,0],.1],[19,[0,-13,-8]],[19.5,[0,0,0],.1],[22.1,[3,0,-15]],[22.2,[2,0,-10]],[22.9,[2,15,-10]],[23,[0,0,0]]]),
   neck=jerks([[2.2,[0,0,-4]],[4,[0,0,0]],[8.25,[3,0,-5]],[8.6,[0,0,0],.15],[13.6,[2,0,-6]],[16.05,[0,0,0],.1],[22.1,[0,0,4]],[23,[0,0,0]]]),
   body=jerks([[3.6,[0,-3,2]],[3.8,[0,0,0]],[13.4,[2,4,-3]],[13.6,[0,0,0]],[21.7,[-2,-5,4]],[21.8,[0,-2,1]],[22.1,[0,0,0]]]),
   right=jerks([[13.4,[1,1.6,0]],[13.6,[0,0,0]],[21.7,[1.4,1.8,1]],[21.8,[.4,.5,0]],[22.1,[0,0,0]]]),left=jerks([[3.6,[-1,1.6,0]],[3.8,[0,0,0]],[7.7,[0,1.2,-.6]],[7.75,[0,0,0]]]),
   
   jaw=jerks([[2.2,.2],[2.4,0],[7.7,.5],[7.8,.1],[8.6,0],[13.3,.5],[13.35,0],[13.4,.45],[13.45,-.1],[13.55,.35],[13.65,0],[15.9,.3],[16.05,0]]),thorns=jerks([[2.2,[4,3]],[2.35,[0,0]],[8.25,[-4,-3]],[8.6,[0,0],.2],[13.3,[3,-3]],[13.4,[-3,3]],[13.6,[0,0]],[22.9,[0,4]],[23,[0,0]]]);
  a.idle=clip(G,L,'loop',t=>{const d=dance(step(t),1.6),e=dance(step2(t),-1.6),b=Math.sin(air(t)*2*Math.PI),P={...REST};for(const c in d)P[c]=plus(plus(REST[c],d[c]),e[c]);
   return{...P,hips:plus(P.hips,[0,.5*b,0]),chest:plus(plus(P.chest,body(t)),[1.3*b,0,0]),neck:plus(plus(P.neck,neck(t)),[-1.1*b,0,0]),head:plus(P.head,head(t)),hand_right:plus(plus(P.hand_right,right(t)),[0,.4*b,0]),hand_left:plus(plus(P.hand_left,left(t)),[0,.4*b,0]),jaw:jaw(t),thorns:thorns(t)}})}

 // ---- walking and running on the tips of her toes. A foot on the ground goes back exactly as fast as she goes forward; in
 // the air it hangs, then darts. Four rounds each, so that the jerks don't come with every step
 const snap=(x,k)=>Math.tanh(k*x)/Math.tanh(k);
 const gait=(L,A,stand,lift,o)=>t=>{const step=(n,ph)=>{const s=n=='right'?1:-1,u=((t/L+ph)%1+1)%1,T=toe(n);if(u<stand){const k=u/stand;return[s*o.wide,T[1],o.at-A+2*A*k,-o.roll*Math.max(0,k-.6)/.4,0]}
    const k=(u-stand)/(1-stand),q=Math.max(0,Math.min(1,(k-o.hang)/(.92-o.hang))),e=q*q*(3-2*q);return[s*o.wide,T[1]+lift*Math.sin(Math.PI*k),o.at+A-2*A*e,-o.roll*(1-k)*(1-k)-o.tuck*Math.sin(Math.PI*k),0]};
  const w=(ph,f=1)=>snap(w2(t,L,ph,f),o.snap),c=w(0),b=w2(t,L,o.bob,2),p=o.pose,h=o.head(t),y=o.body(t);return{...REST,...p,hips:[p.hips[0]+o.sway*c,p.hips[1]+o.rise*b,p.hips[2]],lean:[p.lean[0]+b,-o.twist*w(.25),o.sway*c],chest:plus([p.chest[0],o.twist*1.7*w(.21),-o.sway*c],y),neck:p.neck,head:plus([p.head[0]-b,-o.twist*.7*w(.18),2*w(-.05)],h),foot_right:step('right',0),foot_left:step('left',.5),wind:[0,0,o.wind],jaw:[p.jaw[0]+o.jaw(t)[0]],
   hand_right:p.hand_right.map((v,i)=>v+o.swing[i]*w(.2)),hand_left:p.hand_left.map((v,i)=>v+o.swing[i]*w(i==0?.2:.7))}};
 a.walk=clip(G,4.8,'loop',gait(1.2,14,.62,6,{wide:4.4,at:0,roll:22,tuck:16,hang:.22,snap:1.8,bob:.06,sway:1.4,rise:1,twist:6,wind:90,swing:[1.5,1.5,4],
  head:jerks([[.85,[0,0,17]],[.95,[2,-4,12]],[1.7,[-4,12,-10]],[1.75,[-3,9,-7]],[2.05,[0,0,0]],[3.4,[4,0,-9]],[3.5,[-4,4,10]],[3.6,[-2,-5,21]],[4.35,[0,0,0]]]),body:jerks([[1.7,[0,-4,3]],[1.85,[0,0,0]],[3.5,[3,3,-3]],[3.6,[0,0,0]]]),jaw:jerks([[.85,.3],[.95,0],[3.4,.4],[3.45,0],[3.5,.4],[3.6,0]]),
  pose:{hips:[0,.5,-3],lean:[-7,0,0],chest:[-3,0,0],neck:[4,0,0],head:[5,0,0],jaw:[0],hand_right:[25,47,-13],hand_left:[-26,49,-10]}}));
 const trail=s=>held([s*.4,-.3,1],[s*.9,-.2,0]);
 a.run=clip(G,2.8,'loop',gait(.7,17,.42,13,{wide:4,at:-2,roll:35,tuck:60,hang:.08,snap:1.2,bob:.1,sway:1.4,rise:2.2,twist:9,wind:900,swing:[2,2,5],
  head:jerks([[.6,[0,0,15]],[.7,[-3,5,-9]],[.8,[0,0,0]],[1.9,[-4,-9,-16]],[2.35,[-4,-9,-20]],[2.45,[0,0,0]]]),body:jerks([[.6,[0,3,-3]],[.75,[0,0,0]]]),jaw:jerks([[1.9,.5],[2.45,0]]),pose:{hips:[0,-3,-6],lean:[-34,0,0],waist:[-6,0,0],chest:[-8,0,0],neck:[12,0,0],head:[26,0,0],jaw:[.5],hand_right:[27,43,6],hand_left:[-28,45,8],blade_right:trail(1),blade_left:trail(-1),elbow_right:[1,.2,.6],elbow_left:[-1,.2,.6]}}));

 // ---- the swipes. The blade goes up at once and stands there with its broad side to whom she hunts, a crescent beside her
 // head. Then hips and shoulders bring it round, and it hangs from the arm as if it were its last joint
 const crescent=(s,x=.5,y=.86)=>held([s*x,y,-.04],[-s*y,x,-.06]);
 const WR={hips:[4,-4,3],lean:[-3,-16,-4],waist:[0,-14,0],chest:[5,-28,-8],neck:[0,20,2],head:[0,30,12],jaw:[.6],hand_right:[34,67,-1],blade_right:crescent(1),elbow_right:[.7,-.5,1],hand_left:[-22,42,-22],blade_left:held([-.5,-.75,-.35],[.55,-.6,-.55]),thorns:[-7,0]},
  FR={hand_right:[32,58,-20],blade_right:held([.85,.3,-.6],[-.55,-.35,-.8]),elbow_right:[1,0,.6]},
  MR={hips:[0,-6,-6],lean:[-13,4,0],waist:[-5,4,0],chest:[-6,14,0],neck:[4,-6,0],head:[8,-10,0],jaw:[1],hand_right:[17,40,-33],blade_right:held([.35,-.42,-1],[-1,-.1,-.3]),elbow_right:[1,.3,.2],hand_left:[-28,46,-4],blade_left:held([-.8,-.5,.3],[.2,-.4,-.9])},
  ER={hips:[-3,-6,-6],lean:[-11,17,4],waist:[-4,15,0],chest:[-5,32,4],neck:[2,-18,0],head:[4,-26,-6],jaw:[.7],hand_right:[-15,34,-33],blade_right:held([-.95,-.3,-.35],[-.3,-.1,1]),elbow_right:[.8,.3,-.6],hand_left:[-35,56,8],blade_left:held([-.8,.45,.3],[-.45,-.75,-.3]),elbow_left:[-.6,-.5,1],thorns:[7,0]};
 // the weight goes first, the head and the thorns come last
 const late={hips:-.03,lean:-.03,waist:-.015,neck:.02,head:.035,thorns:.05,jaw:-.02},fast={fps:40,late};
 const swipe=(W,F,M,E,u)=>[[Math.max(.17,u-.27),W],[u-.01,W],[u+.03,F],[u+.07,M],[u+.14,E],[u+.25,E]];
 const lw=mirror(WR),lf=mirror(FR),lm=mirror(MR),le=mirror(ER),full=P=>({...REST,...P});
 a.swipe_right=C('swipe_right','once',REST,REST,swipe(WR,FR,MR,ER,.55),fast);a.swipe_left=C('swipe_left','once',REST,REST,swipe(lw,lf,lm,le,.55),fast);
 // after another one she is already coiled: the arm that strikes next came up while the first went round
 a.swipe_right_follow=C('swipe_right_follow','once',full(le),REST,swipe(WR,FR,MR,ER,.35),fast);a.swipe_left_follow=C('swipe_left_follow','once',full(ER),REST,swipe(lw,lf,lm,le,.35),fast);
 // both: two crescents beside her head, then across each other, the right one above
 const WB={hips:[0,3,5],lean:[7,0,0],waist:[6,0,0],chest:[12,0,0],neck:[-4,0,0],head:[-14,0,0],jaw:[1.2],hand_right:[33,71,2],blade_right:crescent(1,.42,.9),elbow_right:[.8,-.5,1],hand_left:[-34,66,2],blade_left:crescent(-1,.56,.82),elbow_left:[-.8,-.5,1],thorns:[-9,5]},
  FB={hand_right:[33,64,-18],blade_right:held([.85,.4,-.6],[-.5,-.2,-.85]),hand_left:[-33,52,-19],blade_left:held([-.85,.15,-.6],[.55,-.35,-.8])},
  MB={hips:[0,-7,-7],lean:[-16,0,0],waist:[-7,0,0],chest:[-10,0,0],neck:[6,0,0],head:[16,0,0],jaw:[1],hand_right:[17,46,-34],blade_right:held([.4,-.25,-1],[-1,-.1,-.4]),elbow_right:[1,.3,.2],hand_left:[-17,33,-33],blade_left:held([-.4,-.3,-1],[1,-.1,-.4]),elbow_left:[-1,.3,.2]},
  EB={hips:[0,-9,-7],lean:[-20,0,0],waist:[-8,0,0],chest:[-11,0,0],neck:[8,0,0],head:[20,0,0],jaw:[.7],hand_right:[-8,45,-36],blade_right:held([-.9,-.12,-.5],[-.45,-.1,.9]),elbow_right:[1,.3,-.5],hand_left:[8,29,-35],blade_left:held([.9,-.2,-.5],[.45,-.1,.9]),elbow_left:[-1,.3,-.5],thorns:[8,0]};
 a.swipe_both=C('swipe_both','once',REST,REST,swipe(WB,FB,MB,EB,.65),fast);a.swipe_both_follow=C('swipe_both_follow','once',full(ER),REST,swipe(WB,FB,MB,EB,.45),fast);a.swipe_both_follow_left=C('swipe_both_follow_left','once',full(le),REST,swipe(WB,FB,MB,EB,.45),fast);

 // ---- the pool: her own place is above it, and the root goes under
 const dangle=(y,z)=>({foot_right:[5,y,z,-55,0],foot_left:[-5,y-3,z+4,-62,0]}),planted={foot_right:REST.foot_right,foot_left:REST.foot_left};
 const CR={hips:[0,-13,2],lean:[-24,0,0],waist:[-10,0,0],chest:[-12,0,0],neck:[8,0,0],head:[14,0,0],jaw:[.3],hand_right:[24,34,-18],hand_left:[-25,36,-15]},
  UP={hips:[0,8,-2],lean:[6,0,0],waist:[4,0,0],chest:[6,0,0],hand_right:[22,82,-12],hand_left:[-22,80,-12],blade_right:held([.45,1,.1],[-.2,.1,-1]),blade_left:held([-.45,1,.1],[.2,.1,-1]),elbow_right:[1,0,.4],elbow_left:[-1,0,.4]};
 a.dive=C('dive','hold',REST,full({...UP,...dangle(4,8),sink:[0,UNDER,0]}),[[.25,{...CR,...planted,sink:FLAT}],[.42,{...UP,...dangle(6,6),sink:[0,6,0]}]],{fps:40,rises:1});
 a.rise=C('rise','once',full({...CR,...dangle(4,8),sink:[0,UNDER,0],hand_right:[20,36,-16],hand_left:[-21,38,-14],head:[-26,0,10]}),REST,[[.75,{sink:[0,-14,0],foot_right:[6,3,0,-20,0],foot_left:[-6,3,6,-20,0],hips:[0,-6,2],lean:[-14,0,0],head:[-22,0,10],waist:[-8,0,0],chest:[-10,0,0]}],[1.05,{sink:FLAT,...planted}],[1.2,{head:[-16,0,12]}],[1.25,{head:[6,0,-9]}],[1.4,{head:[3,0,-5]}]],{rises:1});
 const LOW={hips:[0,-6,2],lean:[-16,14,0],waist:[-8,8,0],chest:[-10,16,0],neck:[6,0,0],head:[14,0,0],jaw:[.8],...dangle(2,10),hand_right:[20,26,-24],blade_right:held([.4,-.5,-1],[-.1,1,-.5]),elbow_right:[1,.2,.4],hand_left:[-22,34,-10],blade_left:held([-.5,-.8,.2],[.4,-.2,-1])},
  HIGH={hips:[0,3,-4],lean:[6,-10,0],waist:[4,-6,0],chest:[8,-14,-4],neck:[-2,0,0],head:[-6,8,4],jaw:[1.2],hand_right:[26,88,-16],blade_right:held([.42,1,-.12],[-.12,.1,-1]),elbow_right:[1,-.2,.2],hand_left:[-30,42,2],blade_left:held([-.6,-.7,.45],[.4,-.3,-1])};
 a.uppercut=C('uppercut','once',full({...LOW,sink:[0,UNDER,0]}),REST,[[.12,{...LOW,sink:[0,-48,0]}],[.26,{hand_right:[27,58,-36],blade_right:held([.45,.25,-1],[-.05,1,.1]),elbow_right:[1,-.1,.3]}],[.38,{...HIGH,sink:[0,7,0],foot_right:[5,2,8,-50,0],foot_left:[-5,-2,12,-58,0]}],[.5,{...HIGH,sink:[0,9,0]}],[.74,{sink:FLAT,...planted,hips:[0,-9,1],lean:[-12,0,0],head:[6,0,0]}]],{fps:40,rises:.6});
 a.pool_swipe=C('pool_swipe','once',full({...WR,...dangle(2,10),sink:[0,UNDER,0]}),REST,[[.2,{...WR,sink:[0,-22,0]}],[.28,{...WR,sink:[0,-20,0]}],[.36,{...MR,hand_right:[17,50,-33],sink:[0,-20,0]}],[.46,{...ER,hand_right:[-15,46,-33],sink:[0,-20,0]}],[.62,{...ER,hand_right:[-15,46,-33],sink:[0,-17,0],...dangle(2,10)}],[.95,{sink:FLAT,...planted}]],{...fast,rises:.3});
 // ---- the dash: flat in the air, legs behind her. The game moves her forward
 const FLY={hips:[0,2,6],lean:[-62,0,0],waist:[-6,0,0],chest:[-4,0,0],neck:[14,0,0],head:[42,0,0],jaw:[1],foot_right:[5,26,54,-100,0],foot_left:[-5,20,48,-110,0],knee_right:[.2,-.6,-1],knee_left:[-.2,-.6,-1],hand_left:[-27,34,-4],blade_left:held([-.4,-.2,1],[-.9,-.2,0]),elbow_left:[-1,.3,.4],wind:[0,300,6000]};
 a.portal_dash=C('portal_dash','once',full({...FLY,chest:[-4,-20,0],hand_right:[34,42,2],blade_right:held([.85,.1,.4],[.4,-.1,-.9]),elbow_right:[1,0,.6]}),REST,[[.12,{...FLY,chest:[-4,-24,0],hand_right:[34,42,0],blade_right:held([.85,.1,.35],[.4,-.1,-.9])}],[.32,{...FLY,hand_right:[20,33,-38],blade_right:held([.5,-.05,-1],[-1,-.1,-.4])}],[.5,{...FLY,chest:[-6,24,0],hand_right:[-12,30,-38],blade_right:held([-.9,-.1,-.45],[-.4,-.1,.9]),elbow_right:[.8,.3,-.5]}],[.68,{...planted,hips:[0,-12,-2],lean:[-26,8,0],chest:[-10,20,0],head:[18,0,0],hand_right:[-10,30,-32],wind:FLAT,jaw:[.5]}]],{...fast,rises:.3});

 // ---- the volley: she folds in on herself, holds it, and opens
 const IN={hips:[0,-14,3],lean:[-30,0,0],waist:[-16,0,0],chest:[-20,0,0],neck:[-8,0,0],head:[-14,0,0],jaw:[-.3],hand_right:[11,39,-23],hand_left:[-11,41,-22],blade_right:held([.72,-.62,-.35],[-.7,-.6,-.35]),blade_left:held([-.72,-.62,-.35],[.7,-.6,-.35]),elbow_right:[1,.1,.2],elbow_left:[-1,.1,.2],thorns:[10,-6]},
  OUT={hips:[0,4,3],lean:[10,0,0],waist:[8,0,0],chest:[14,0,0],neck:[-4,0,0],head:[-16,0,0],jaw:[1.5],hand_right:[37,62,2],hand_left:[-37,64,2],blade_right:held([1,.35,.2],[.1,-.3,-1]),blade_left:held([-1,.35,.2],[-.1,-.3,-1]),elbow_right:[.6,-.6,.8],elbow_left:[-.6,-.6,.8],thorns:[-10,10]};
 // she trembles more and more, as long as it is held
 const rattle=(i,k)=>{const v=Math.sin(i*127.1+k*311.7)*43758.5;return(v-Math.floor(v))*2-1};
 a.volley=C('volley','once',REST,REST,[[.6,IN],[1.14,{...IN,hips:[0,-16,3]}],[1.24,OUT],[1.55,OUT]],{over:(P,t)=>{const e=t>.55&&t<1.17?((t-.55)/.6)**1.5:0,i=Math.round(t*20),q=(k,z)=>[0,1,2].map(j=>rattle(i,k+j)*z*e);return e?{...P,chest:plus(P.chest,q(1,3)),head:plus(P.head,q(5,9)),hand_right:plus(P.hand_right,q(9,1)),hand_left:plus(P.hand_left,q(13,1)),thorns:[P.thorns[0]+rattle(i,20)*6*e,P.thorns[1]+rattle(i,21)*6*e]}:P}});

 // ---- on her knees: praying as the bride did, or weak
 const knees={foot_right:[6,1.6,33,-128,0],foot_left:[-6,1.6,33,-128,0],knee_right:[.2,-.8,-.7],knee_left:[-.2,-.8,-.7]};
 const PRAY=full({...knees,hips:[0,-14.5,3],lean:[-3,0,0],waist:[2,0,0],chest:[-4,0,0],neck:[-4,0,0],head:[-16,-4,4],jaw:[-.2],hand_right:[2.6,40,-19],hand_left:[-2.6,40,-19],blade_right:held([.72,-.66,-.4],[-.7,-.66,-.3]),blade_left:held([-.72,-.66,-.4],[.7,-.66,-.3]),elbow_right:[1,-.8,.3],elbow_left:[-1,-.8,.3]});
 {const head=jerks([[3.1,[17,0,12]],[3.2,[14,-3,9]],[4.05,[14,-3,-13]],[4.15,[0,0,0],.1],[7.4,[0,19,-15]],[7.55,[0,16,-12]],[8.9,[19,16,-12]],[9,[16,0,3]],[9.9,[0,0,0],.35]]),body=jerks([[4.05,[0,4,-3]],[4.2,[0,0,0]],[8.9,[4,0,0]],[9,[0,0,0]]]),jaw=jerks([[3.1,.5],[3.2,.1],[4.15,0],[8.9,.6],[9.9,0,.2]]),air=clock([[0,0],[2.9,1],[4.4,1],[7.2,2],[10.1,2],[12,3]]);
  a.prayer=clip(G,12,'loop',t=>{const b=Math.sin(air(t)*2*Math.PI);return{...PRAY,hips:plus(PRAY.hips,[0,.35*b,0]),chest:plus(plus(PRAY.chest,body(t)),[1.2*b,0,0]),head:plus(PRAY.head,head(t)),jaw:[PRAY.jaw[0]+jaw(t)[0]],hand_right:plus(PRAY.hand_right,[0,.4*b,0]),hand_left:plus(PRAY.hand_left,[0,.4*b,0])}})}
 const WEAK=full({hips:[0,-14.5,1],lean:[-26,0,4],waist:[-12,0,0],chest:[-14,-4,4],neck:[8,0,0],head:[26,8,-16],jaw:[.5],foot_right:[8,.4,-8,0,0],knee_right:[.5,.3,-1],foot_left:[-8,1.6,33,-128,0],knee_left:[-.35,-.8,-.7],hand_right:[28,25,-17],hand_left:[-27,24,-13],blade_right:held([.6,-.42,-.75],[-1,-.1,-.2]),blade_left:held([-.6,-.4,-.75],[1,-.1,-.2]),elbow_right:[1,.6,.6],elbow_left:[-1,.6,.6]});
 {const head=jerks([[1.5,[-6,0,14]],[1.6,[-3,0,8]],[2.4,[0,0,0],.2],[4.9,[8,-12,30]],[5.05,[5,-9,24]],[6.2,[0,0,0],.4]]),arm=jerks([[3.2,[1.5,1,0]],[3.25,[0,0,0]],[3.35,[1,.6,0]],[3.4,[0,0,0]]]);
  a.weak=clip(G,8,'loop',t=>{const b=w2(t,8,0,4),l=w2(t,8,-.03,4);return{...WEAK,hips:[.6*w2(t,8,0,2),WEAK.hips[1]+.6*b,1],chest:[WEAK.chest[0]+3*b,-4,4],neck:[8-2*l,0,0],head:plus([26+3*l,8+3*w2(t,8,.2),-16],head(t)),jaw:[.5+.35*b],hand_right:plus(WEAK.hand_right,arm(t))}})}
 a.weak_start=C('weak_start','once',REST,WEAK,[[.22,{hips:[0,2,6],lean:[10,0,0],chest:[10,0,0],head:[-14,0,10],jaw:[1.2]}],[.3,{foot_right:[8,3,-6,0,0]}]]);
 a.weak_end=C('weak_end','once',WEAK,REST,[[.3,{hips:[0,-13,-1],lean:[-22,0,0],head:[6,0,0]}],[.62,{foot_left:[-7,5,18,-50,0]}]]);

 // ---- a flinch goes on top of whatever she does, on bones that nothing else moves
 const K=(...ks)=>({r:ks});a.hurt={length:TIMES.hurt.length,loop:'once',keys:{flinch_body:K([0,FLAT],[.05,[5,-7,3]],[.15,[2,-3,1]],[.35,FLAT]),flinch:K([0,FLAT],[.05,[12,9,-14]],[.1,[4,-5,8]],[.2,[2,2,-2]],[.35,FLAT])}};
 // a last fit runs through her, one more jerk when all seems over, and she is still
 const last=jerks([[.3,[0,14,10]],[.4,[0,-12,-14]],[.5,[6,8,16]],[.65,[0,0,0]],[1.35,[0,0,20]],[1.4,[4,0,-12]],[1.5,[0,0,0]],[2.85,[14,-6,-18]],[2.95,[0,0,0],.1]]);
 a.death=C('death','hold',REST,full({...PRAY,hips:[0,-17,3],lean:[-20,0,0],waist:[-16,0,0],chest:[-20,0,0],neck:[-14,0,0],head:[-26,-6,10],jaw:[0],thorns:[-14,-8],hand_right:[8,25,-22],hand_left:[-8,25,-22],blade_right:held([.9,-.22,-.5],[-.5,-.25,-.85]),blade_left:held([-.9,-.22,-.5],[.5,-.25,-.85])}),[[.12,{hips:[0,3,6],lean:[14,0,0],chest:[16,0,0],head:[-24,0,18],jaw:[1.6],hand_right:[33,54,-4],hand_left:[-33,56,-2]}],[.5,{hips:[0,2,6],lean:[10,6,0],chest:[12,8,0],head:[-18,0,-14],jaw:[1.4]}],[1.1,{hips:[0,-14,4],lean:[-6,0,0],chest:[2,0,0],head:[-30,0,6],jaw:[1],...knees}],[1.9,{...PRAY,head:[-20,0,-4]}],[2.4,{...PRAY,jaw:[-.2]}]],{over:(P,t)=>({...P,head:plus(P.head,last(t)),chest:plus(P.chest,last(t),-.25)})});
 // she also arrives out of the pool
 a.spawn=a.rise;m.anims=a}
