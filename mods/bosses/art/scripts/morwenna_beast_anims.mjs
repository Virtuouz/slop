// The clips of Morwenna's last form (#393), rough for now: names, lengths and the moments in TIMES are meant to stay, the
// movement in between is not finished. Places are in model units, 16 to a block, she faces -z and +x is her right; a
// negative first angle leans forward, a negative second one turns her to her right.
import{clip,held,posed}from'./morwenna_beast_rig.mjs';

/** What the fight has to know of each move, in seconds: how long the warning is, when the blow lands (from, to), from when
 * the next move may begin, and the length. */
export const TIMES={
 swipe_right:{length:1.1,warning:.55,blow:[.55,.7],free:.8},swipe_left:{length:1.1,warning:.55,blow:[.55,.7],free:.8},
 swipe_right_follow:{length:.9,warning:.35,blow:[.35,.5],free:.6},swipe_left_follow:{length:.9,warning:.35,blow:[.35,.5],free:.6},
 swipe_both:{length:1.3,warning:.65,blow:[.65,.8],free:.95},swipe_both_follow:{length:1.1,warning:.45,blow:[.45,.6],free:.75},
 dive:{length:.8,warning:0,blow:null,free:.8},uppercut:{length:1.2,warning:0,blow:[.1,.4],free:.8},pool_swipe:{length:1.3,warning:.3,blow:[.3,.5],free:.85},
 portal_dash:{length:1.1,warning:0,blow:[.15,.55],free:.75},volley:{length:2.2,warning:1.2,blow:[1.2,1.3],free:1.8},
 rise:{length:1.6,warning:0,blow:null,free:1.6},weak_start:{length:.8},weak_end:{length:1},hurt:{length:.35},death:{length:3.2}};
/** How far under the ground nothing of her shows. */
const UNDER=-112;
const FLAT=[0,0,0],w2=(t,L,ph=0,f=1)=>Math.sin((t/L*f+ph)*2*Math.PI);

export function animate(m){const G=m.rig,RA=G.arm_right,LA=G.arm_left,toe=n=>G['leg_'+n].toe,way=(d,e)=>held(d,e);
 const back=(d,e)=>held(d,e);
 /** How she stands: the pose the model is built in. */
 const REST={hips:FLAT,lean:FLAT,waist:FLAT,chest:FLAT,neck:FLAT,head:FLAT,jaw:[0],thorns:[0,0],sink:FLAT,wind:FLAT,grip_right:[0],grip_left:[0],
  hand_right:RA.wrist,hand_left:LA.wrist,blade_right:held(RA.grip.y,RA.grip.z.map(v=>-v)),blade_left:held(LA.grip.y,LA.grip.z.map(v=>-v)),elbow_right:[1,-.35,.5],elbow_left:[-1,-.1,.5],
  foot_right:[...toe('right'),0,0],foot_left:[...toe('left'),0,0],knee_right:[.16,.15,-1],knee_left:[-.16,.15,-1]};
 const other=n=>n.replace(/right|left/,q=>q=='right'?'left':'right'),flip={blade:q=>[q[0],q[1],-q[2],-q[3]],hand:v=>[-v[0],v[1],v[2]],elbow:v=>[-v[0],v[1],v[2]],knee:v=>[-v[0],v[1],v[2]],foot:v=>[-v[0],v[1],v[2],v[3],-v[4]],grip:v=>v};
 /** The same pose on the other side. */
 const mirror=P=>Object.fromEntries(Object.entries(P).map(([c,v])=>{const k=flip[c.split('_')[0]];return k&&c.includes('_')?[other(c),k(v)]:[c,['lean','waist','chest','neck','head'].includes(c)?[v[0],-v[1],-v[2]]:['hips','sink','wind'].includes(c)?[-v[0],v[1],v[2]]:v]}));
 const C=(name,loop,from,to,keys,o)=>clip(G,o?.L??TIMES[name].length,loop,posed(o?.L??TIMES[name].length,from,to,keys),o),a={};

 // ---- standing. One breath runs through her, and between long stillness the head jerks
 {const L=12,jerk=(list,t)=>{let v=FLAT;for(const[at,to]of list)if(t>=at)v=v.map((x,i)=>x+(to[i]-x)*Math.min(1,(t-at)/.08));return v},
   HEAD=[[1.9,[0,0,16]],[2.05,[2,-6,9]],[4.3,FLAT],[6.6,[-4,14,-6]],[6.85,[-4,17,-20]],[7,[-2,12,-12]],[9.4,[3,2,0]],[10.7,FLAT]],THORN=[[2,[3,0,4]],[2.3,FLAT],[7,[-3,0,-4]],[7.4,FLAT]];
  a.idle=clip(G,L,'loop',t=>{const b=w2(t,L,0,3),h=jerk(HEAD,t);return{...REST,hips:[.8*w2(t,L,.1),.5*b,.4*w2(t,L,.3)],lean:[.6*b,1.2*w2(t,L,.2),0],waist:[-.8*b,0,.8*w2(t,L,.4)],chest:[1.2*w2(t,L,-.04,3),1.4*w2(t,L,.15),0],neck:[-1.2*b,0,0],head:h,jaw:[.12*w2(t,L,-.1,3)],thorns:jerk(THORN,t).filter((_,i)=>i!=1),
   hand_right:RA.wrist.map((v,i)=>v+[.6,.7,.5][i]*w2(t,L,-.06*i,3)),hand_left:LA.wrist.map((v,i)=>v+[.5,.6,.6][i]*w2(t,L,-.12*i-.05,3)),grip_right:[5*w2(t,L,.3,2)],grip_left:[1.5*w2(t,L,.1,3)]}})}

 // ---- walking and running on the tips of her toes. A foot on the ground goes back exactly as fast as she goes forward
 const gait=(L,A,stand,lift,o)=>t=>{const step=(n,ph)=>{const s=n=='right'?1:-1,u=((t/L+ph)%1+1)%1,T=toe(n);if(u<stand){const k=u/stand;return[s*o.wide,T[1],o.at-A+2*A*k,-o.roll*Math.max(0,k-.6)/.4,0]}
    const k=(u-stand)/(1-stand),e=k*k*(3-2*k);return[s*o.wide,T[1]+lift*Math.sin(Math.PI*k),o.at+A-2*A*e,-o.roll*(1-k)*(1-k)-o.tuck*Math.sin(Math.PI*k),0]};
  const c=w2(t,L),b=w2(t,L,o.bob,2);return{...REST,...o.pose,hips:[o.pose.hips[0]+o.sway*c,o.pose.hips[1]+o.rise*b,o.pose.hips[2]],lean:[o.pose.lean[0]+b,-o.twist*w2(t,L,.25),o.sway*c],chest:[o.pose.chest[0],o.twist*1.7*w2(t,L,.22),-o.sway*c],neck:o.pose.neck,head:[o.pose.head[0]-b,-o.twist*.7*w2(t,L,.2),2*c],foot_right:step('right',0),foot_left:step('left',.5),wind:[0,0,o.wind],
   hand_right:o.pose.hand_right.map((v,i)=>v+o.swing[i]*w2(t,L,.22)),hand_left:o.pose.hand_left.map((v,i)=>v+o.swing[i]*w2(t,L,i==0?.22:.72))}};
 a.walk=clip(G,1.2,'loop',gait(1.2,14,.62,6,{wide:4.4,at:0,roll:22,tuck:16,bob:.06,sway:1.2,rise:1,twist:6,wind:70,swing:[1.5,1.5,4],pose:{hips:[0,.5,-3],lean:[-7,0,0],chest:[-3,0,0],neck:[4,0,0],head:[5,0,0],hand_right:[25,47,-13],hand_left:[-26,49,-10]}}));
 const trail=s=>held([s*.4,-.3,1],[s*.9,-.2,0]);
 a.run=clip(G,.7,'loop',gait(.7,17,.42,13,{wide:4,at:-2,roll:35,tuck:60,bob:.1,sway:1.4,rise:2.2,twist:9,wind:260,swing:[2,2,5],pose:{hips:[0,-3,-6],lean:[-34,0,0],waist:[-6,0,0],chest:[-8,0,0],neck:[12,0,0],head:[26,0,0],jaw:[.5],hand_right:[27,43,6],hand_left:[-28,45,8],blade_right:trail(1),blade_left:trail(-1),elbow_right:[1,.2,.6],elbow_left:[-1,.2,.6]}}));

 // ---- the swipes. Her blade hangs from the arm as if it were its last joint; hips and shoulders bring it round
 const WR={hips:[4,-3,3],lean:[-4,-16,-4],waist:[0,-14,0],chest:[4,-28,-6],neck:[0,18,0],head:[0,24,8],jaw:[.6],hand_right:[37,64,14],blade_right:held([.75,.55,.45],[.45,.05,-.9]),elbow_right:[.6,-.5,1],hand_left:[-22,42,-22],blade_left:held([-.5,-.75,-.35],[.55,-.6,-.55]),thorns:[-6,0]},
  MR={hips:[0,-6,-6],lean:[-13,4,0],waist:[-5,4,0],chest:[-6,14,0],neck:[4,-6,0],head:[8,-10,0],jaw:[1],hand_right:[17,40,-33],blade_right:held([.35,-.42,-1],[-1,-.1,-.3]),elbow_right:[1,.3,.2],hand_left:[-28,46,-4],blade_left:held([-.8,-.5,.3],[.2,-.4,-.9])},
  ER={hips:[-3,-6,-6],lean:[-11,17,4],waist:[-4,15,0],chest:[-5,32,4],neck:[2,-18,0],head:[4,-26,-6],jaw:[.7],hand_right:[-15,34,-33],blade_right:held([-.95,-.3,-.35],[-.3,-.1,1]),elbow_right:[.8,.3,-.6],hand_left:[-35,56,12],blade_left:held([-.75,.3,.6],[-.5,.05,-.85]),elbow_left:[-.6,-.5,1],thorns:[7,0]};
 const swipe=(W,M,E,u)=>[[u-.17,W],[u-.03,W],[u+.05,M],[u+.13,E],[u+.25,E]];
 a.swipe_right=C('swipe_right','once',REST,REST,swipe(WR,MR,ER,.55));a.swipe_left=C('swipe_left','once',REST,REST,swipe(mirror(WR),mirror(MR),mirror(ER),.55));
 // after another one she is already coiled: the arm that strikes next came up while the first went round
 const full=P=>({...REST,...P});
 a.swipe_right_follow=C('swipe_right_follow','once',full(mirror(ER)),REST,swipe(WR,MR,ER,.35));a.swipe_left_follow=C('swipe_left_follow','once',full(ER),REST,swipe(mirror(WR),mirror(MR),mirror(ER),.35));
 // both: spread wide, then across each other, the right one above
 const lw=mirror(WR),lm=mirror(MR),WB={hips:[0,4,5],lean:[7,0,0],waist:[6,0,0],chest:[12,0,0],neck:[-4,0,0],head:[-12,0,0],jaw:[1.2],hand_right:[34,70,10],blade_right:held([.7,.62,.4],[.3,.15,-.95]),elbow_right:[.7,-.5,1],hand_left:[-34,66,10],blade_left:held([-.8,.42,.4],[-.3,.05,-.95]),elbow_left:[-.7,-.5,1],thorns:[-9,5]},
  MB={hips:[0,-7,-7],lean:[-16,0,0],waist:[-7,0,0],chest:[-10,0,0],neck:[6,0,0],head:[16,0,0],jaw:[1],hand_right:[17,46,-34],blade_right:held([.4,-.25,-1],[-1,-.1,-.4]),elbow_right:[1,.3,.2],hand_left:[-17,33,-33],blade_left:held([-.4,-.3,-1],[1,-.1,-.4]),elbow_left:[-1,.3,.2]},
  EB={hips:[0,-9,-7],lean:[-20,0,0],waist:[-8,0,0],chest:[-11,0,0],neck:[8,0,0],head:[20,0,0],jaw:[.7],hand_right:[-8,45,-36],blade_right:held([-.9,-.12,-.5],[-.45,-.1,.9]),elbow_right:[1,.3,-.5],hand_left:[8,29,-35],blade_left:held([.9,-.2,-.5],[.45,-.1,.9]),elbow_left:[-1,.3,-.5],thorns:[8,0]};
 a.swipe_both=C('swipe_both','once',REST,REST,swipe(WB,MB,EB,.65));a.swipe_both_follow=C('swipe_both_follow','once',full(ER),REST,swipe(WB,MB,EB,.45));

 // ---- the pool: her own place is above it, and the root goes under
 const dangle=(y,z)=>({foot_right:[5,y,z,-55,0],foot_left:[-5,y-3,z+4,-62,0]}),planted={foot_right:REST.foot_right,foot_left:REST.foot_left};
 const CR={hips:[0,-13,2],lean:[-24,0,0],waist:[-10,0,0],chest:[-12,0,0],neck:[8,0,0],head:[14,0,0],jaw:[.3],hand_right:[24,34,-18],hand_left:[-25,36,-15]},
  UP={hips:[0,8,-2],lean:[6,0,0],waist:[4,0,0],chest:[6,0,0],hand_right:[22,82,-12],hand_left:[-22,80,-12],blade_right:held([.45,1,.1],[-.2,.1,-1]),blade_left:held([-.45,1,.1],[.2,.1,-1]),elbow_right:[1,0,.4],elbow_left:[-1,0,.4]};
 a.dive=C('dive','hold',REST,full({...UP,...dangle(4,8),sink:[0,UNDER,0]}),[[.25,{...CR,...planted,sink:FLAT}],[.42,{...UP,...dangle(6,6),sink:[0,6,0]}]]);
 a.rise=C('rise','once',full({...CR,...dangle(4,8),sink:[0,UNDER,0],hand_right:[20,36,-16],hand_left:[-21,38,-14],head:[-26,0,10]}),REST,[[.75,{sink:[0,-14,0],foot_right:[6,3,0,-20,0],foot_left:[-6,3,6,-20,0],hips:[0,-6,2],lean:[-14,0,0],head:[-22,0,10],waist:[-8,0,0],chest:[-10,0,0]}],[1.05,{sink:FLAT,...planted}],[1.2,{head:[-16,0,12]}],[1.28,{head:[4,0,-6]}]]);
 const LOW={hips:[0,-6,2],lean:[-16,14,0],waist:[-8,8,0],chest:[-10,16,0],neck:[6,0,0],head:[14,0,0],jaw:[.8],...dangle(2,10),hand_right:[20,26,-24],blade_right:held([.4,-.5,-1],[-.1,1,-.5]),elbow_right:[1,.2,.4],hand_left:[-22,34,-10],blade_left:held([-.5,-.8,.2],[.4,-.2,-1])},
  HIGH={hips:[0,3,-4],lean:[6,-10,0],waist:[4,-6,0],chest:[8,-14,-4],neck:[-2,0,0],head:[-6,8,4],jaw:[1.2],hand_right:[26,88,-16],blade_right:held([.42,1,-.12],[-.12,.1,-1]),elbow_right:[1,-.2,.2],hand_left:[-30,42,2],blade_left:held([-.6,-.7,.45],[.4,-.3,-1])};
 a.uppercut=C('uppercut','once',full({...LOW,sink:[0,UNDER,0]}),REST,[[.12,{...LOW,sink:[0,-48,0]}],[.26,{hand_right:[27,58,-36],blade_right:held([.45,.25,-1],[-.05,1,.1]),elbow_right:[1,-.1,.3]}],[.38,{...HIGH,sink:[0,7,0],foot_right:[5,2,8,-50,0],foot_left:[-5,-2,12,-58,0]}],[.5,{...HIGH,sink:[0,9,0]}],[.74,{sink:FLAT,...planted,hips:[0,-9,1],lean:[-12,0,0],head:[6,0,0]}]]);
 a.pool_swipe=C('pool_swipe','once',full({...WR,...dangle(2,10),sink:[0,UNDER,0]}),REST,[[.2,{...WR,sink:[0,-22,0]}],[.28,{...WR,sink:[0,-20,0]}],[.36,{...MR,hand_right:[17,50,-33],sink:[0,-20,0]}],[.46,{...ER,hand_right:[-15,46,-33],sink:[0,-20,0]}],[.62,{...ER,hand_right:[-15,46,-33],sink:[0,-17,0],...dangle(2,10)}],[.95,{sink:FLAT,...planted}]]);
 // ---- the dash: flat in the air, legs behind her. The game moves her forward
 const FLY={hips:[0,2,6],lean:[-62,0,0],waist:[-6,0,0],chest:[-4,0,0],neck:[14,0,0],head:[42,0,0],jaw:[1],foot_right:[5,26,54,-100,0],foot_left:[-5,20,48,-110,0],knee_right:[.2,-.6,-1],knee_left:[-.2,-.6,-1],hand_left:[-27,34,-4],blade_left:held([-.4,-.2,1],[-.9,-.2,0]),elbow_left:[-1,.3,.4],wind:[0,0,420]};
 a.portal_dash=C('portal_dash','once',full({...FLY,chest:[-4,-20,0],hand_right:[34,42,2],blade_right:held([.85,.1,.4],[.4,-.1,-.9]),elbow_right:[1,0,.6]}),REST,[[.12,{...FLY,chest:[-4,-24,0],hand_right:[34,42,0],blade_right:held([.85,.1,.35],[.4,-.1,-.9])}],[.32,{...FLY,hand_right:[20,33,-38],blade_right:held([.5,-.05,-1],[-1,-.1,-.4])}],[.5,{...FLY,chest:[-6,24,0],hand_right:[-12,30,-38],blade_right:held([-.9,-.1,-.45],[-.4,-.1,.9]),elbow_right:[.8,.3,-.5]}],[.68,{...planted,hips:[0,-12,-2],lean:[-26,8,0],chest:[-10,20,0],head:[18,0,0],hand_right:[-10,30,-32],wind:[0,0,-160],jaw:[.5]}]]);

 // ---- the volley: she folds in on herself, holds it, and opens
 const IN={hips:[0,-14,3],lean:[-30,0,0],waist:[-16,0,0],chest:[-20,0,0],neck:[-8,0,0],head:[-14,0,0],jaw:[-.3],hand_right:[11,39,-23],hand_left:[-11,41,-22],blade_right:held([.72,-.62,-.35],[-.7,-.6,-.35]),blade_left:held([-.72,-.62,-.35],[.7,-.6,-.35]),elbow_right:[1,.1,.2],elbow_left:[-1,.1,.2],thorns:[10,-6]},
  OUT={hips:[0,4,3],lean:[10,0,0],waist:[8,0,0],chest:[14,0,0],neck:[-4,0,0],head:[-16,0,0],jaw:[1.5],hand_right:[37,62,2],hand_left:[-37,64,2],blade_right:held([1,.35,.2],[.1,-.3,-1]),blade_left:held([-1,.35,.2],[-.1,-.3,-1]),elbow_right:[.6,-.6,.8],elbow_left:[-.6,-.6,.8],thorns:[-10,10]};
 a.volley=C('volley','once',REST,REST,[[.6,IN],[1.14,{...IN,hips:[0,-16,3]}],[1.24,OUT],[1.55,OUT]]);

 // ---- on her knees: praying as the bride did, or weak
 const knees={foot_right:[6,1.6,33,-128,0],foot_left:[-6,1.6,33,-128,0],knee_right:[.2,-.8,-.7],knee_left:[-.2,-.8,-.7]};
 const PRAY=full({...knees,hips:[0,-14.5,3],lean:[-3,0,0],waist:[2,0,0],chest:[-4,0,0],neck:[-4,0,0],head:[-16,-4,4],jaw:[-.2],hand_right:[2.6,40,-19],hand_left:[-2.6,40,-19],blade_right:held([.72,-.66,-.4],[-.7,-.66,-.3]),blade_left:held([-.72,-.66,-.4],[.7,-.66,-.3]),elbow_right:[1,-.8,.3],elbow_left:[-1,-.8,.3]});
 a.prayer=clip(G,6,'loop',t=>{const b=w2(t,6,0,2),q=[...PRAY.chest];q[0]+=1.2*b;return{...PRAY,hips:[0,PRAY.hips[1]+.35*b,3],chest:q,head:[PRAY.head[0]-1.5*w2(t,6,-.1,2),PRAY.head[1],PRAY.head[2]+2*w2(t,6)],hand_right:PRAY.hand_right.map((v,i)=>v+(i==1?.5*b:0)),hand_left:PRAY.hand_left.map((v,i)=>v+(i==1?.5*b:0))}});
 const WEAK=full({hips:[0,-14.5,1],lean:[-26,0,4],waist:[-12,0,0],chest:[-14,-4,4],neck:[8,0,0],head:[26,8,-16],jaw:[.5],foot_right:[8,.4,-8,0,0],knee_right:[.5,.3,-1],foot_left:[-8,1.6,33,-128,0],knee_left:[-.35,-.8,-.7],hand_right:[28,25,-17],hand_left:[-27,24,-13],blade_right:held([.6,-.42,-.75],[-1,-.1,-.2]),blade_left:held([-.6,-.4,-.75],[1,-.1,-.2]),elbow_right:[1,.6,.6],elbow_left:[-1,.6,.6]});
 a.weak=clip(G,4,'loop',t=>{const b=w2(t,4,0,2),l=w2(t,4,-.06,2);return{...WEAK,hips:[.6*w2(t,4),WEAK.hips[1]+.6*b,1],chest:[WEAK.chest[0]+3*b,-4,4],neck:[8-2*l,0,0],head:[26+3*l,8+3*w2(t,4,.2),-16],jaw:[.5+.35*b]}});
 a.weak_start=C('weak_start','once',REST,WEAK,[[.22,{hips:[0,2,6],lean:[10,0,0],chest:[10,0,0],head:[-14,0,10],jaw:[1.2]}],[.3,{foot_right:[8,3,-6,0,0]}]]);
 a.weak_end=C('weak_end','once',WEAK,REST,[[.3,{hips:[0,-13,-1],lean:[-22,0,0],head:[6,0,0]}],[.62,{foot_left:[-7,5,18,-50,0]}]]);

 // ---- a flinch goes on top of whatever she does, on bones that nothing else moves
 const K=(...ks)=>({r:ks});a.hurt={length:TIMES.hurt.length,loop:'once',keys:{flinch_body:K([0,FLAT],[.05,[5,-7,3]],[.15,[2,-3,1]],[.35,FLAT]),flinch:K([0,FLAT],[.05,[12,9,-14]],[.1,[4,-5,8]],[.2,[2,2,-2]],[.35,FLAT])}};
 a.death=C('death','hold',REST,full({...PRAY,hips:[0,-17,3],lean:[-20,0,0],waist:[-16,0,0],chest:[-20,0,0],neck:[-14,0,0],head:[-26,-6,10],jaw:[0],thorns:[-14,-8],hand_right:[8,25,-22],hand_left:[-8,25,-22],blade_right:held([.9,-.22,-.5],[-.5,-.25,-.85]),blade_left:held([-.9,-.22,-.5],[.5,-.25,-.85])}),[[.12,{hips:[0,3,6],lean:[14,0,0],chest:[16,0,0],head:[-24,0,18],jaw:[1.6],hand_right:[33,54,-4],hand_left:[-33,56,-2]}],[.5,{hips:[0,2,6],lean:[10,6,0],chest:[12,8,0],head:[-18,0,-14],jaw:[1.4]}],[1.1,{hips:[0,-14,4],lean:[-6,0,0],chest:[2,0,0],head:[-30,0,6],jaw:[1],...knees}],[1.9,{...PRAY,head:[-20,0,-4]}],[2.4,{...PRAY,jaw:[-.2]}]]);
 // she also arrives out of the pool
 a.spawn=a.rise;m.anims=a}
