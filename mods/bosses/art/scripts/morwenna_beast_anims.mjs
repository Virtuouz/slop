// The clips of Morwenna's last form (#393). Something wears the body of a dancer and doesn't know how: it snaps from one pose
// into the next in a tenth of a second, two or three times in a row and never at an even beat, a little too far each time.
// Between the fits she is almost still, but a fine tremble goes on. Nothing sways softly, and nothing is held stiff either.
// A fit never raises a blade, so it can't be taken for an attack: those are drawn back at once, held, and then fall.
// The moments in TIMES are also those of the fight. Places are in model units, 16 to a block, she faces -z and +x is her right; a
// negative first angle leans forward, a negative second one turns her to her right.
import{clip,clock,held,jerks,posed,snaps,sway,tremble}from'./morwenna_beast_rig.mjs';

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

 // ---- walking and running on the tips of her toes. A foot on the ground goes back exactly as fast as she goes forward; in
 // the air it hangs, then darts. Four rounds each, so that the jerks don't come with every step
 const snap=(x,k)=>Math.tanh(k*x)/Math.tanh(k);
 const gait=(L,A,stand,lift,o)=>t=>{const step=(n,ph)=>{const s=n=='right'?1:-1,u=((t/L+ph)%1+1)%1,T=toe(n);if(u<stand){const k=u/stand;return[s*o.wide,T[1],o.at-A+2*A*k,-o.roll*Math.max(0,k-.6)/.4,0]}
    const k=(u-stand)/(1-stand),q=Math.max(0,Math.min(1,(k-o.hang)/(.92-o.hang))),e=q*q*(3-2*q);return[s*o.wide,T[1]+lift*Math.sin(Math.PI*k),o.at+A-2*A*e,-o.roll*(1-k)*(1-k)-o.tuck*Math.sin(Math.PI*k),0]};
  const w=(ph,f=1)=>o.fits?sway(L,ph,f)(t):snap(w2(t,L,ph,f),o.snap),c=w(0),b=o.fits?w(o.bob,2):w2(t,L,o.bob,2),p=o.pose,h=o.head(t),y=o.body(t);return{...REST,...p,hips:[p.hips[0]+o.sway*c,p.hips[1]+o.rise*b,p.hips[2]],lean:[p.lean[0]+b,-o.twist*w(.25),o.sway*c],chest:plus([p.chest[0],o.twist*1.7*w(.21),-o.sway*c],y),neck:p.neck,head:plus([p.head[0]-b,-o.twist*.7*w(.18),2*w(-.05)],h),foot_right:step('right',0),foot_left:step('left',.5),wind:[0,0,o.wind],jaw:[p.jaw[0]+o.jaw(t)[0]],
   hand_right:p.hand_right.map((v,i)=>v+o.swing[i]*w(.2)),hand_left:p.hand_left.map((v,i)=>v+o.swing[i]*w(i==0?.2:.7))}};
 {const L=4.8,N=nervous(L),f=gait(1.2,14,.62,6,{wide:4.4,at:0,roll:22,tuck:16,hang:.45,fits:1,bob:.06,sway:1.7,rise:.8,twist:7,wind:90,swing:[1.6,1.6,4.5],
   head:snaps([[.52,[0,-28,14]],[.66,[2,-34,22]],[1.45,[0,0,0]],[2.31,[-3,8,30]],[2.43,[-5,28,-14]],[2.58,[-3,34,-8]],[3.2,[0,0,0]],[3.86,[8,0,-24]],[4,[0,0,0]]]),body:snaps([[.52,[0,5,-4]],[1.45,[0,0,0]],[2.31,[2,-6,8]],[2.43,[0,-3,2]],[3.2,[0,0,0]],[3.86,[-5,3,5]],[4,[0,0,0]]]),jaw:snaps([[.52,.4],[1.45,0],[2.43,.5],[3.2,0]]),
   pose:{hips:[0,.5,-3],lean:[-7,0,0],chest:[-3,0,0],neck:[4,0,0],head:[5,0,0],jaw:[0],hand_right:[25,47,-13],hand_left:[-26,49,-10]}});
  a.walk=clip(G,L,'loop',t=>N(f(t),t),{fps:40})}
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
