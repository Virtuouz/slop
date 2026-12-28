// Aveline's story: how she arrives, is hurt, is brought low, changes and dies. Made like the movements in
// aveline_anims.mjs, from held poses; a change of stage also sizes the bones that grow, break or fall away.
import{IDLE,AIM,STILL,hang,stream,at,between,sampled,add,ease,short,phrase,stride,align,making,shell,WORN,REST_CLAW}from'./aveline_anims.mjs';
const S=Math.sin,TAU=Math.PI*2;
const over=(d,o)=>({...d,...o});
/** d with its angles and hips pushed by these amounts. */
const push=(d,o)=>({...d,...Object.fromEntries(Object.entries(o).map(([k,v])=>[k,add(d[k],v)]))});
const free=(x,y,z,open=.5,pole=[-1,0,.6])=>({at:[x,y,z],pole,open});
const holds=(grip,pole=[1,-.3,.6])=>({grip,pole});
const foot=(x,y,z,pole)=>({at:[x,y,z],pole});
// Steps are independent of the passing poses. The other point bears her weight.
function play(m,len,body,{hair,coat,sizes,breathe,steps=[]}={}){
 // The fingers of the claw go from pose to pose too, where only some of them say how they are.
 if(body.some(([,d])=>d.hands.left.claw))body=body.map(([t,d])=>[t,{...d,hands:{...d.hands,left:{claw:REST_CLAW,...d.hands.left}}}]);
 return sampled(m,len,'hold',t=>{
  let d=phrase(body,t);
  d.feet={...body[0][1].feet};
  for(const [side,start,end,to,lift] of steps)if(t>=start)
   d.feet[side]=stride(t,d.feet[side],to.feet[side],start,end,lift);
  if(breathe)d=breathe(d,t);
  if(hair)d.tails=between(...at(hair,t));
  if(coat)d.cloth=between(...at(coat,t));
  return [d,undefined,sizes?.(t)]
 },false,40)}

// ---------------------------------------------------------------- what grows, breaks and falls away
const named=(m,re)=>m.bones.filter(b=>re.test(b.name)).map(b=>b.name);
/** 0 before `from`, a swelling a little past full size, then 1. */
const swell=(t,from,len=.4)=>{const u=(t-from)/len;return u<=0?0:u>=1?1:+(ease(Math.min(1,u*1.35))*(1+.18*S(Math.PI*u))).toFixed(3)};
const PLACES=Object.fromEntries(['shoulder_left','shoulder_right','forearm_left','hip_front_r','hip_side_r','hip_front_l','hip_side_l','shin_right','shin_left'].map(n=>[n,1]));
const share_=0;
const only=(m,has,lacks)=>named(m,/^s\d+_/).filter(n=>{const g=n.match(/^s(\d+)_/)[1];return g.includes(has)&&!g.includes(lacks)});
const bare=n=>n.replace(/^s\d+_/,'');
/** When a change that starts at `heart` reaches a bone: a at the heart, b at what is farthest from it. */
function spread(m,names,heart,a,b){const far=n=>{const p=m.bones.find(x=>x.name==n).pivot;return Math.hypot(...p.map((v,i)=>v-heart[i]))},all=names.map(far),most=Math.max(...all);
 return Object.fromEntries(names.map((n,i)=>[n,a+(b-a)*(all[i]/most)**.8]))}
/** The sizes over a change to `stage`, which goes through her from `heart` between a and b. Where a bone has another
 * shape in the new stage the two change places at once, with a jolt, so that nothing of her is ever missing. What only
 * the new stage has comes out; armor that only the old one has breaks off and falls; the rest burns away. */
function change(m,stage,heart,a,b,own={}){const next=only(m,stage,stage-1),old=only(m,stage-1,stage),when={...spread(m,next,heart,a,b),...own},left=spread(m,old,heart,a,b);
 const now=Object.fromEntries(next.map(n=>[bare(n),n])),plates=old.filter(n=>/_plate$/.test(n)&&!now[bare(n)]),seen=Object.fromEntries(plates.map(n=>[n,{}]));
 return{sizes:t=>{const o={};
  for(const n of next){const u=t-when[n],swap=old.some(q=>bare(q)==bare(n));
   // A point must not swell into the ground.
   o[n]=swap?(u<0?0:/shin|leg|tail|banner|shroud|rag|front|head/.test(n)?1:+(1+.16*Math.max(0,1-u/.25)).toFixed(3)):/shin/.test(n)?Math.min(1,swell(t,when[n],.45)):swell(t,when[n],.45)}
  for(const n of old){const w=now[bare(n)]?when[now[bare(n)]]:left[n];o[n]=plates.includes(n)?+(1-ease(Math.max(0,Math.min(1,(t-w-1)/.35)))).toFixed(3):t<w?1:0}
  return o},
  shed:t=>Object.fromEntries(plates.map(n=>[n,{t:t-left[n],seen:seen[n]}]))}}
const share=(t,from,to)=>Math.max(0,Math.min(1,(t-from)/(to-from)));
/** Death: the ash leaves her claw from the fingertips up, then the rest of her from the ends in to her heart, between a
 * and b. She is there as she was, but for the armor. `cape` is when the sail has come down and is a banner again. */
function release(m,a,b,cape){const heart=[0,32.8,-2.8],growth=only(m,3,0),herself=only(m,0,3),gone=spread(m,growth,heart,b,a),back=spread(m,herself,heart,b,a);
 for(const n of growth){const f=n.match(/claw_(\d)([ab])/);if(f)gone[n]=CLAW.tips+.1*(+f[1]%5)+(f[2]=='a'?.4:0);else if(ARM[bare(n)])gone[n]=ARM[bare(n)]}
 for(const n of herself)back[n]=/_(f1|f2|thumb)_left$/.test(n)?ARM.hand_left:growth.some(g=>bare(g)==bare(n))?gone[growth.find(g=>bare(g)==bare(n))]:back[n];
 const cloth=n=>/sail|shred|banner/.test(n);
 return t=>{const o={};for(const n of growth){const w=cloth(n)?cape:gone[n],swap=herself.some(q=>bare(q)==bare(n)),armor=DROPS[n.replace('s3_ash_','')];
   o[n]=n=='s3_glove'?(t<TAKES?WORN:0):armor?WORN:/ash/.test(n)?+(WORN-WORN*ease(share(t,.5+.3*n.at(-1),1.1+.3*n.at(-1)))).toFixed(3):swap||cloth(n)?(t<w?1:0):+(1-ease(share(t,w-.3,w))).toFixed(3)}
  for(const n of herself)o[n]=/_plate$/.test(n)?0:t<(cloth(n)?cape:back[n])?0:1;
  return o}}

// ---------------------------------------------------------------- arrival
/** On one knee behind her planted scythe, head bowed over it: a knight at her oath. */
const KNEEL={hips:[0,-9.9,3],hipsR:[-3,-4,0],waist:[-7,0,0],chest:[-10,2,0],head:[-30,0,0],
 feet:{right:foot(2.6,0,-7,[.15,.3,-1]),left:foot(-2.4,0,12,[-.1,-.3,-1])},
 scythe:{at:[6.5,21.3,-10],up:[.02,1,.03],blade:[.96,0,.28]},hands:{right:holds(3,[1,-.6,.3]),left:holds(-1,[-1,-.6,.3])}};
/** Her banner when she is down on a knee: over her back and the heel behind her, not through them. */
const trails=c=>({...c,b:[[-.02,-1,.42],[-.02,-1,.62],[0,-.8,.8],[0,-.45,1]],br:[[.1,-.7,.8],[.2,-.6,1],[.25,-.4,1],[.3,-.2,1]],bl:[[-.15,-.7,.8],[-.3,-.6,1],[-.45,-.4,1],[-.5,-.2,1]]});
function arrival(m){const stand=IDLE[0](0),kneel={...stand,...KNEEL};
 const up=over(kneel,{head:[4,-4,0],chest:[2,2,0],waist:[0,0,0]});
 const rise={...stand,hips:[0,-4,1],hipsR:[-4,-6,0],waist:[-4,0,0],chest:[-2,2,0],head:[2,-4,0],
  feet:{right:foot(2,0,-2,[.2,0,-1]),left:foot(-2,0,4,[-.3,0,-1])},scythe:{at:[8.5,21.3,-6],up:[.02,1,0],blade:[.95,0,.35]},hands:{right:holds(5,[1,-.3,.5]),left:free(-9.6,24,0,.3)}};
 const proud=push(stand,{head:[7,0,0],chest:[5,0,0]});proud.hands={right:stand.hands.right,left:free(-9.8,26,3,.6)};
 const breath=push(kneel,{hips:[.45,-.65,.25],chest:[-3,2,0],head:[-3,0,0]});
 const body=[[0,kneel],[.56,breath],[1.02,up],[1.68,rise],[2.04,proud],[2.5,stand]];
 const rest={face:[0,.15,1],right:hang(STILL).tails.right,left:hang(STILL).tails.left};
 const flare={face:[0,.3,1],right:[[.8,-.2,.4],[1,-.3,.3],[1,-.35,.35],[1,-.4,.35],[.95,-.5,.35],[.8,-.6,.4],[.6,-.75,.4]],left:[[-.8,-.2,.4],[-1,-.3,.3],[-1,-.35,.35],[-1,-.4,.35],[-.95,-.5,.35],[-.8,-.6,.4],[-.6,-.75,.4]]};
 return play(m,2.5,body,{steps:[['left',1.05,1.59,stand,4],['right',1.64,2.02,stand,2]],hair:[[0,rest],[.9,rest],[1.35,AIM],[1.95,flare],[2.5,stand.tails]],coat:[[0,trails(stand.cloth)],[1.1,trails(stand.cloth)],[1.9,stream(0,0,.4).cloth],[2.5,stand.cloth]]})}

// ---------------------------------------------------------------- hurt
// Hurt plays on top of her current stride with zero blend. These two bones
// are free in every stance. Catch the blow on the shoulder before the head turns.
function hurt(s){
 const [recoil,answer]=[
  [[9,-6,5],[-3,2,0]],       // chin back to level
  [[5,15,-8],[-4,-5,3]],     // glance past the cut
  [[-10,-9,13],[2,6,-6]],    // dragged down over the pauldron
  [[-6,19,9],[7,-11,-5]],    // snap back to find the attacker
 ][s];
 const rest=[0,0,0],plate=[-5-s*2,4,8+s];
 return {length:.55,loop:'hold',keys:{
  // in the last stage nothing of her armor is on her any more
  ...(s<3&&{[(s<2?'s01':'s2')+'_arm_right_plate']:{r:[[0,rest],[.05,plate],[.14,plate],[.34,rest],[.55,rest]]}}),
  neck:{r:[[0,rest],[.04,recoil.map(x=>x*.16)],[.12,recoil],[.17,recoil],[.31,answer],[.41,answer.map(x=>x*.42)],[.5,rest],[.55,rest]]}}}}

// ---------------------------------------------------------------- the weak state
/** Tails lying slack, on the floor where they reach it. */
const slack=t=>({face:[0,.4,1],right:t.right.map((v,i)=>[.25+i*.04,-1,.15]),left:t.left.map((v,i)=>[-.3-i*.05,-1,.2])});
const WEAK=[
 // down on a knee, holding herself up by the shaft
 stand=>({...stand,...KNEEL,head:[1,9,-9],chest:[-14,2,3],hands:{right:holds(6,[1,-.6,.3]),left:holds(0,[-1,-.6,.3])}}),
 // the same, one hand over the eye that burns
 stand=>({...stand,...KNEEL,head:[2,-12,12],chest:[-16,8,5],waist:[-10,4,4],scythe:{at:[9,21.3,-8],up:[.1,1,.05],blade:[1,0,.2]},hands:{right:holds(3,[1,.2,.3]),left:free(-2.6,27,-8.5,.55,[-1,-.6,0])}}),
 // slumped over the arm of root, the claw flat on the ground, the scythe let lie
 stand=>({...stand,hips:[-2,-10,2.5],hipsR:[-8,-4,10],waist:[-14,0,12],chest:[-14,4,12],head:[28,-6,-24],
  feet:{right:foot(4,0,-6,[.4,.2,-1]),left:foot(-4.5,0,5,[-.7,0,-1])},
  scythe:{at:[10,14,-3],up:[.35,-.12,.93],blade:[1,0,-.35]},hands:{right:holds(-1,[1,.2,.4]),left:free(-11,13.6,-9,.15,[-1,.4,.4])}}),
 // fallen out of the air: on one knee and the claw, the scythe still upright beside her, her armor sunk around her
 stand=>({...stand,shell:shell(0,.4,0,14),hips:[0,-9.5,2],hipsR:[-10,-6,5],waist:[-14,0,6],chest:[-16,6,8],head:[34,4,-14],
  feet:{right:foot(3.6,0,-7,[.3,.3,-1]),left:foot(-3.4,0,11,[-.3,-.3,-1])},
  scythe:{at:[17,26,-4],up:[.12,1,.05],blade:[-.7,0,-.8]},hands:{right:free(8,17,-8,.3,[1,-.3,.6]),left:free(-11.5,14,-9,.1,[-1,.6,.4])}}),
];
function weak(m,s){
 const stand=IDLE[s](0),low={...WEAK[s](stand),tails:slack(stand.tails)},len=2.6;
 // One attempt to get up. The second breath costs her more than the first.
 const strain=(t,lag)=>{const a=TAU*(t-lag)/len;return (.65+.35*Math.cos(a))*S(2*a)};
 const breath=t=>{
  const b=strain(t,0),c=strain(t,.11),h=strain(t,.22),lift=[1.1,1.4,.9,1.65][s];
  const d=push(low,{hips:[b*.45,b*lift,0],hipsR:[b*2,0,-b*2],waist:[c*3,0,c],
   chest:[c*(5+s),0,c*(s+1)],head:[h*4,h*(3+s),-h*3]});
  if(s===1)d.hands={...low.hands,left:{...free(-4+h,27+2*c,-9+h,.45,[-1,-.6,0]),eye:.8-.15*h}};
  if(s>=2)d.scythe={...low.scythe,at:add(low.scythe.at,[0,1.4*h,-c])};
  d.cloth=hang((i,v)=>v*strain(t,.16+i*.08)).cloth;if(s<2)d.cloth=trails(d.cloth);
  for(const side of ['left','right'])d.tails={...d.tails,[side]:low.tails[side].map((v,i)=>add(v,[.07*strain(t,.18+i*.065),0,0]))};
  return d};
 const down=breath(0);
 const bend=(a,b)=>play(m,.8,[[0,a],[.8,b]],{
  breathe:(d,t)=>{
   if(s===0){
    const u=a===stand?t:.8-t,h=d.hands.left;
    h.at=between(...at([[0,stand.hands.left.at],[.15,[-10.5,25,-3]],[.36,[-10,21,-10]]],u));
    h.hold=ease(Math.max(0,Math.min(1,(u-.36)/.4)))}
   return d},
  // out of the air and back into it both feet go with her
  steps:s===3?[['left',.02,.74,b,0],['right',.05,.78,b,0]]:[['left',.03,.4,b,3],['right',.4,.76,b,2]]});
 m.anims['weak_start_'+s]=bend(stand,down);
 m.anims['weak_'+s]=sampled(m,len,'loop',breath,true);
 m.anims['weak_end_'+s]=bend(down,stand)}

// ---------------------------------------------------------------- the changes of stage
/** 0 to 1: her eye takes fire. She claps a hand to it, loses the weight of the scythe and takes it up again lower. */
function first(m){const a=IDLE[0](0),b=IDLE[1](0);
 const snap=push(a,{head:[10,-20,20],chest:[4,10,-6],hips:[1,-1,1]});snap.hands={right:a.hands.right,left:free(-12,31,2,.7)};
 const clutch={...a,hips:[1,-2.5,1],hipsR:[-6,-10,-5],waist:[-10,6,-7],chest:[-16,10,-8],head:[-14,-6,16],
  feet:{right:foot(2.6,0,2,[.2,0,-1]),left:foot(-2.8,0,-3,[-.3,0,-1])},
  scythe:{at:[10.8,21.5,-4],up:[.22,.95,-.2],blade:[.95,0,.35]},hands:{right:holds(8,[1,-.4,.4]),left:{...free(-5,35,-9,.55,[-1,-.6,0]),eye:1}}};
 const sink=push(clutch,{hips:[0,-3,0],chest:[-6,0,0],head:[-6,0,0]});sink.scythe={at:[9,19,-4],up:[.5,.5,-.7],blade:[.8,-.5,.3]};
 const catch_={...b,hips:[-.5,-4,0],chest:[-10,4,4],head:[22,-10,-4],hands:{right:b.hands.right,left:free(-11,29,-9,.95)}};
 const body=[[0,a],[.25,snap],[.55,clutch],[1.05,sink],[1.3,sink],[1.75,catch_],[2.5,b]];
 return play(m,2.5,body,{steps:[['right',.31,.6,b,1.5],['left',1.36,1.72,b,2]],
  breathe:(d,t)=>push(d,{head:[0,3*S(t*23)*S(Math.PI*t/2.5)**2,0]}),
  hair:[[0,a.tails],[.25,AIM],[.55,slack(a.tails)],[1.3,slack(a.tails)],[1.8,AIM],[2.5,b.tails]]})}
/** 1 to 2, 3.5 s: she sees the ash take her fingers, then her elbow, then her shoulder. The plates over it burst, and
 * the arm is too heavy to carry: it drags her to the ground. She tries to stand as before and cannot. */
function second(m){const a=IDLE[1](0),b=IDLE[2](0);
 // the hand before her face
 const sees={...a,hips:[.4,-.8,.3],chest:[-4,8,2],head:[-7,14,5],hands:{right:a.hands.right,left:{...free(-6.5,31.5,-10.5,.15,[-1,-.7,.2]),dir:[.1,1,-.25]}}};
 const spreads=push(sees,{hips:[.5,-.6,.8],chest:[5,-3,-3],head:[4,4,3]});spreads.hands={right:a.hands.right,left:{...free(-9,30,-10.5,0,[-1,-.7,.2]),dir:[-.15,1,-.2]}};
 // it reaches the elbow: she wrenches the arm away from herself
 const wrench=push(a,{hips:[1.2,-2.2,.5],waist:[-4,-6,-5],chest:[-8,-8,-9],head:[-2,22,12]});wrench.hands={right:a.hands.right,left:{...free(-14.5,25,-6,.1,[-1,.1,.6]),dir:[-.6,-.6,-.5]}};
 // and the shoulder
 const cry=push(a,{hips:[0,-.6,1],waist:[5,0,4],chest:[13,4,8],head:[24,-6,-10]});cry.hands={right:a.hands.right,left:{...free(-15,33,2,0,[-.6,-.8,.6]),dir:[-.9,.1,.3]}};
 const down={...b,hips:[-2.5,-11,2],hipsR:[-8,-4,12],waist:[-18,0,14],chest:[-18,4,14],head:[-8,0,-22],
  feet:{right:foot(4.5,0,-5,[.4,.2,-1]),left:foot(-4.5,0,5,[-.7,0,-1])},hands:{right:b.hands.right,left:free(-11,13.6,-8,.1,[-1,.4,.4])},scythe:{at:[9,13,0],up:[.3,-.18,.94],blade:[.95,-.05,-.3]}};
 const falls={...between(cry,down,.55),hands:{right:between(cry.hands.right,down.hands.right,.55),left:free(-16,21,-3,.1,[-1,-.2,.6])}};
 const sunk=push(down,{chest:[-3,0,1],head:[-6,0,-2]});
 const tries={...a,hips:[0,-2,0],hipsR:[-2,-8,3],waist:[2,2,2],chest:[6,4,4],head:[14,0,-6],hands:{right:holds(0,[.7,0,1]),left:free(-11,24,2,.4)},scythe:{at:[8,23,-1],up:[.45,-.25,.86],blade:[.85,.2,-.4]}};
 const gives=push(b,{hips:[0,-2.5,0],chest:[-8,0,6],head:[-14,0,-6]});
 const body=[[0,a],[.36,sees],[.85,spreads],[1.18,wrench],[1.52,cry],[1.68,cry],[1.88,falls],[2.06,down],[2.36,sunk],[2.82,tries],[3.14,gives],[3.5,b]];
 // The rest of her follows from the shoulder: hair, coat and banner.
 const climbs={};for(const n of only(m,2,1)){const f=n.match(/claw_(\d)([ab])/),k=bare(n);if(f)climbs[n]=.36+.08*(+f[1]%5)+(f[2]=='b'?.06:0);else if(k=='hand_left')climbs[n]=.52;else if(k=='forearm_left')climbs[n]=1.02;else if(k=='arm_left')climbs[n]=1.42}
 const grown=change(m,2,[-4,34,0],1.68,2.35,climbs);
 // her own fingers go where the claw comes out
 const sizes=t=>{const o=grown.sizes(t);for(const n of Object.keys(o))if(/^s01_(f1|f2|thumb)_left$/.test(n))o[n]=t<.52?1:0;return o};
 return play(m,3.5,body,{sizes,breathe:(d,t)=>{const k=share(t,.4,.7)*(1-share(t,1.6,1.8)),h=d.hands.left;
   if(k&&h.at)d.hands.left={...h,at:add(h.at,[.22*k*S(t*47),.22*k*S(t*39+1),0])};
   return {...d,shed:grown.shed(t)}},
  steps:[['right',1.7,1.98,down,3],['left',1.84,2.06,down,2],['left',2.4,2.76,b,3],['right',2.8,3.12,b,4]],
  hair:[[0,a.tails],[1.1,a.tails],[1.5,AIM],[2.08,slack(a.tails)],[2.4,slack(a.tails)],[2.85,AIM],[3.5,b.tails]],
  coat:[[0,a.cloth],[1.68,a.cloth],[1.88,trails(a.cloth)],[2.12,b.cloth],[3.5,b.cloth]]})}
/** 2 to 3, 4.5 s: her heart breaks open. She presses the claw on it and forces herself upright, and for a moment it
 * holds. Then it pulls her off the ground by the chest, and head, arms and legs hang after it. Her armor drifts away
 * piece by piece, what had fallen rises, the banner tears loose, and at last her hand leaves its glove on the shaft. */
export const LEAVES={shoulder_right:2.05,hip_front_r:2.3,shoulder_left:2.42,hip_side_l:2.52,forearm_left:2.66,hip_side_r:2.78,shin_left:2.92,hip_front_l:3.04,shin_right:3.2};
const BREAKS=1.72,TEARS=2.1,LETS_GO=3.62;
function third(m){const a=IDLE[2](0),b=IDLE[3](0),toes=(x,y,z,k=1)=>({at:[x,y,z],pole:[Math.sign(x)*.3,0,-k]});
 const claw=(x,y,z)=>({...a.hands.left,at:[x,y,z]});
 const clutch={...a,hips:[-1,-6.5,2],hipsR:[-10,-4,4],waist:[-18,2,6],chest:[-22,6,6],head:[-10,-4,-12],hands:{right:a.hands.right,left:claw(-10,25,-9)}};
 // she will not have it: up against the pull, chin down
 const defies={...a,hips:[.5,-2.4,1.5],hipsR:[-2,-10,2],waist:[-3,-3,3],chest:[-4,-6,4],head:[-6,8,-4],hands:{right:a.hands.right,left:claw(-9.5,29,-9)}};
 const loses=push(clutch,{hips:[1,-1.2,.5],chest:[-4,-6,-2],head:[-6,6,6]});
 const arch={...a,hips:[0,-1,1],hipsR:[8,-4,0],waist:[14,0,0],chest:[24,2,0],head:[26,0,-4],scythe:{at:[13,22,1],up:[.85,.3,.3],blade:[.1,-.5,-.85]},
  hands:{right:{grip:1,at:[12,25,2],pole:[1,-.3,.6]},left:claw(-17,31,4)}};arch.hands.left.pole=[-1,-.4,.4];
 // the heart goes first: chest high, everything else hangs from it, the scythe from her hand
 const hung={...arch,hips:[0,6,3.5],hipsR:[24,-6,-2],waist:[14,0,-2],chest:[22,0,-3],head:[24,4,6],scythe:{at:[15,29,5],up:[.62,.72,.3],blade:[-.2,-.3,-.93]},
  hands:{right:{grip:1,at:[12,24,8],pole:[1,-.3,.8]},left:{...claw(-12,24,8),pole:[-1,-.4,.8],dir:[-.2,-1,.2]}}};
 const higher=push(hung,{hips:[0,9.5,-1],hipsR:[-2,-3,0],head:[-3,-12,-10],chest:[-2,-2,-2]});higher.scythe={at:[17,37,2],up:[.45,.88,.15],blade:[-.45,-.15,-.88]};
 higher.hands={right:{grip:2,at:[13,33,5],pole:[1,-.4,.8]},left:{...claw(-14,33,8),pole:[-1,-.4,.8],dir:[-.3,-1,.2]}};
 const wakes={...b,hips:[0,16.6,0],hipsR:[12,-8,-3],waist:[7,-2,-4],chest:[11,-2,-5],head:[-4,4,4],scythe:{...b.scythe,at:add(b.scythe.at,[-.6,1,0])},
  hands:{right:{...b.hands.right,at:[14.5,42,0],grip:7},left:{...b.hands.left,at:[-18,50,3]}}};
 const high={...b,hips:[0,17,0],hipsR:[10,-8,-3],waist:[7,-2,-4],chest:[12,-2,-5],head:[4,2,5],hands:{right:{...b.hands.right,at:[15.5,46,-1]},left:{...b.hands.left,at:[-18,58,2]}}};
 const body=[[0,a],[.42,clutch],[.95,defies],[1.22,defies],[1.5,loses],[BREAKS,arch],[1.86,arch],[2.45,hung],[3.05,higher],[3.55,wakes],[LETS_GO+.12,wakes],[4.1,high],[4.5,b]];
 const at_=re=>only(m,3,2).filter(n=>re.test(n)),bareHand=/_(hand|f1|f2|thumb)_right$/;
 const grown=change(m,3,[0,32.8,-2.8],BREAKS,2.6,Object.fromEntries([...at_(/sail|shred/).map(n=>[n,TEARS]),...at_(/flake/).map(n=>[n,1.8+.2*n.at(-1)]),...at_(bareHand).map(n=>[n,LETS_GO])]));
 // A piece in the air begins on the limb where its plate was, or on the ground where that fell.
 const lies=/shoulder_left|forearm_left|shin_left/,plate={arm:LEAVES.shoulder_right,hips:LEAVES.hip_front_r,shin:LEAVES.shin_right};
 const sizes=t=>{const o=grown.sizes(t);for(const n of Object.keys(o)){const piece=n.replace('s3_ash_','');
   if(/^s2_banner/.test(n))o[n]=t<TEARS?1:0;else if(/sail|shred/.test(n))o[n]=t<TEARS?0:1;
   else if(/^s(2|012)_.*_plate$/.test(n))o[n]=t<(/forearm/.test(n)?LETS_GO:plate[n.match(/_(arm|hips|shin)_/)?.[1]]??BREAKS)?1:0;
   else if(n=='s3_glove')o[n]=t<LETS_GO?0:1+.22*(1-share(t,LETS_GO,LETS_GO+.16));
   else if(LEAVES[piece])o[n]=lies.test(piece)?ease(share(t,BREAKS,BREAKS+.3)):t<(piece.startsWith('hip')?plate.hips:LEAVES[piece])?0:1;
   if(/ash_|glove/.test(n))o[n]=+(o[n]*WORN).toFixed(3)}return o};
 const swept={...b.tails,right:AIM.right.map(v=>[v[0]+.6,-.1,v[2]*.5+.2]),left:AIM.left.map(v=>[v[0]-.6,-.1,v[2]*.5+.2])};
 return play(m,4.5,body,{sizes,
  breathe:(d,t)=>{d.worn=Object.fromEntries(Object.entries(LEAVES).map(([n,w])=>[n,1-ease(share(t,w,w+1.15))]));d.shell=b.shell;d.sail=ease(share(t,TEARS-.05,3.5));
   d.hands.right.hold=1-ease(share(t,LETS_GO,LETS_GO+.2));
   // the strain of holding it in
   const k=share(t,.45,.9)*(1-share(t,1.35,1.6));return k?push(d,{chest:[.9*k*S(t*41),0,.8*k*S(t*33)],head:[1.1*k*S(t*37+1),0,0]}):d},
  steps:[['right',1.92,2.4,{feet:{right:toes(3,5,7)}},0],['left',1.82,2.36,{feet:{left:toes(-3,7,8)}},0],['right',2.4,3.7,b,0],['left',2.36,3.6,b,0]],
  hair:[[0,a.tails],[.42,slack(a.tails)],[1.5,slack(a.tails)],[BREAKS+.1,swept],[2.05,swept],[3,b.tails],[4.5,b.tails]],
  coat:[[0,a.cloth],[1.65,a.cloth],[2.4,stream(0,0,.6).cloth],[4.5,b.cloth]]})}

// ---------------------------------------------------------------- death
/** Death: when each piece of her armor lets go, in seconds, and where and how it lies in the end: clear of where she and
 * the scythe come down. AvelineMoments has when it strikes the ground. */
export const DROPS={shoulder_right:{t:.95,at:[24,-4],turn:[-40,-15,70]},forearm_left:{t:1.1,at:[-28,-25],turn:[30,0,90]},hip_side_r:{t:1.26,at:[19,-14],turn:[20,0,-100]},
 shoulder_left:{t:1.4,at:[-39,4],turn:[20,0,-90]},hip_front_l:{t:1.6,at:[-2,-17],turn:[70,0,-20]},shin_left:{t:1.9,at:[-10,-26],turn:[90,30,0]},hip_side_l:{t:1.86,at:[-19,-17],turn:[-30,15,100]},
 hip_front_r:{t:2.02,at:[8,-25],turn:[70,-45,10]},shin_right:{t:2.3,at:[23,12],turn:[90,-60,0]}};
/** The claw crumbles from its tips, and then her arm comes back out of the ash. */
const CLAW={tips:2.7},ARM={hand_left:3.35,forearm_left:3.55,arm_left:3.75};
/** Her hand takes the shaft again from the empty glove, and the sail has come down and is a banner. */
const TAKES=.86,CAPE=3.9;
/** She begins to tip over, and strikes the ground. AvelineMoments says when what is left of her goes to ash. */
export const FALLS=4.78,LIES=6.25;
/** The butt of the scythe stands on this spot from when she plants it. */
const BUTT=[9,.05,-9.5];
/** The scythe leaning on its butt, its head this many degrees over to her left. */
const planted=(lean,twist=.3)=>{const a=lean*Math.PI/180,u=[-S(a),Math.cos(a),0];return{at:add(BUTT,[25.4*u[0],25.4*u[1]+1.03*S(a),0]),up:u,blade:[twist*Math.cos(a),twist*S(a)*(1-S(a)),-.95]}};
/** 7.7 s. The heat goes out from under her and she falls to her knees, onto the scythe. She holds herself up by it while
 * nothing holds her armor any more: piece by piece it falls, tips over and lies still. Only then does the claw, which no
 * longer does what she wants, fall to ash, and her grip slides down the shaft bit by bit. One last try, now with both her own hands, fails. She tips over slowly, the shaft goes down with her, and she
 * lies still. She never gets up from her knees. */
function death(m){const a=IDLE[3](0),knight=IDLE[0](0),claw=(x,y,z,o={})=>({...free(x,y,z,.2,[-1,-.2,.5]),...o});
 const limp=REST_CLAW.map(([u,v],i)=>[[-4-2*i,0,u[2]*.7],[-14,0,v[2]*.5]]),jerks=REST_CLAW.map(([u,v],i)=>[[u[0]-16,0,u[2]*1.2],[v[0]+(i%2?26:4),0,v[2]]]);
 const struck=push(a,{hips:[0,1.2,1],chest:[18,8,-6],waist:[8,4,0],head:[18,-12,12]});
 const falters=push(a,{hips:[0,-5,0],chest:[-14,0,4],waist:[-6,0,2],head:[-16,0,-10]});falters.scythe={at:[15,26.2,-6],up:[.05,1,.02],blade:[-.2,.02,-.95]};
 const knees={right:foot(3,.12,15.5,[.12,-.2,-1]),left:foot(-3,.12,16.5,[-.12,-.2,-1])};
 // both knees strike, and the shaft takes the rest of her weight
 const lands={...knight,feet:knees,hips:[1,-12,3],hipsR:[-7,-4,-2],waist:[-14,0,-2],chest:[-16,-4,-3],head:[-16,0,-8],scythe:planted(-3),hands:{right:holds(5,[.8,-1,.5]),left:claw(-11,19,-7)}};
 const bears={...lands,hips:[1.4,-11.4,1.6],hipsR:[-4,-6,-3],waist:[-6,-2,-3],chest:[-7,-6,-4],head:[4,-4,2],hands:{right:holds(5,[.8,-1,.5]),left:claw(-12,18,-5)}};
 // the claw is to take hold too: it comes up to the shaft, its fingers jerk, and it falls away
 const asks={...bears,hips:[1,-11.6,1.8],chest:[-9,-12,-2],waist:[-7,-4,-1],head:[-6,-18,2],hands:{right:holds(5,[.8,-1,.5]),left:claw(-2.5,26,-14,{dir:[.6,.5,-.5],pole:[-1,-.6,.2],claw:jerks})}};
 const drops={...bears,hips:[.2,-12.2,2.6],hipsR:[-7,-2,1],waist:[-13,0,3],chest:[-16,2,5],head:[-14,12,-6],hands:{right:holds(2.4,[.8,-1,.5]),left:claw(-11,15.5,-8,{claw:limp})}};
 // it lies before her knees and goes to ash while she looks at it
 const sees=push(drops,{hips:[0,-.3,.4],chest:[-2,1,0],head:[-4,4,0]});sees.hands={right:holds(2.4,[.8,-1,.5]),left:claw(-9.5,15,-10,{claw:limp})};
 const less=push(sees,{hips:[0,-.3,.8],chest:[-3,-1,0],waist:[-2,0,-1],head:[-5,-6,2]});less.hands={right:holds(.2,[.8,-1,.5]),left:{...free(-8,20.5,-14.5,.3,[-1,-.4,-.4])}};
 // her own hand, and both on the shaft: up, once more
 const both=push(less,{hips:[.6,.9,-.6],chest:[5,-4,-3],head:[14,-4,2]});both.hands={right:holds(.2,[.8,-1,.5]),left:holds(4.2,[-1,-.6,-.5])};
 const strains=push(both,{hips:[.6,2,-1],hipsR:[4,-2,0],waist:[7,0,-2],chest:[7,0,-2],head:[11,3,0]});strains.hands=both.hands;
 const fails=push(less,{hips:[0,-1.6,1.6],chest:[-4,0,2],waist:[-3,0,2],head:[-8,2,-4]});fails.hands={right:holds(-4.5,[.8,-1,.5]),left:holds(-.4,[-1,-.5,.3])};
 const spent=push(fails,{hips:[-.4,-.4,.3],hipsR:[0,0,3],waist:[-1,0,2],chest:[-2,0,3],head:[-3,0,3]});spent.scythe=planted(2);spent.hands={right:holds(-6,[.8,-1,.5]),left:holds(-2.5,[-1,-.5,.3])};
 const body=[[0,a],[.18,struck],[.44,falters],[.88,lands],[1.4,bears],[1.86,asks],[2.12,asks],[2.42,drops],[2.95,sees],[3.5,less],[3.9,both],[4.2,strains],[4.34,strains],[4.7,fails],[5.15,spent],[7.7,spent]];
 // over onto her left side, the right hand still on the shaft
 const tips={hips:[-4.5,-13.4,5],hipsR:[-6,0,34],waist:[-12,0,10],chest:[-14,2,10],head:[-14,0,10]};
 const lies={hips:[-10,-19.6,4],hipsR:[-4,-6,80],waist:[-9,0,3],chest:[-10,4,4],head:[-10,8,20]};
 const mix=(x,y,z,k)=>between(between(x,y,k),between(y,z,k),k),core=d=>({hips:d.hips,hipsR:d.hipsR,waist:d.waist,chest:d.chest,head:d.head});
 // slowly at first, and then her weight has it; a small give as she strikes
 const gone=t=>{const u=share(t,FALLS,LIES);return u**2},give=t=>t<LIES?0:S(Math.PI*share(t,LIES,LIES+.26))*(1-share(t,LIES,LIES+.26));
 const down={right:foot(5,1.5,15,[-.1,.1,-1]),left:foot(4,.12,17,[-.1,-.1,-1])};
 const settle={sr:[[.6,-.8,.3],[.8,-.6,.3],[1,-.4,.3],[1,-.2,.3]],sl:[[.8,-.6,.4],[1,-.4,.4],[1,-.3,.4],[1,-.2,.4]],rr:[[.8,-.6,0],[1,-.5,0],[1,-.3,0]],rl:[[1,-.4,0],[1,-.3,0],[1,-.2,0]],fr:[[.6,-.8,-.3],[.8,-.6,-.3],[1,-.4,-.2]],fl:[[.8,-.5,-.3],[1,-.4,-.3],[1,-.3,-.2]],
  b:[[.1,-1,.6],[.2,-.7,1],[.35,-.3,1],[.5,-.2,1]],br:[[.3,-1,.7],[.5,-.6,1],[.7,-.3,1],[.8,-.2,1]],bl:[[0,-1,.8],[-.1,-.5,1],[-.2,-.3,1],[-.3,-.2,1]],back:[0,.2,1],flag:[[-.3,-1,-.2]]};
 const strewn={face:[.2,.6,1],right:[[-.2,-.6,.8],[.1,-1,.7],[.4,-.8,.8],[.7,-.4,.8],[1,-.2,.6],[1,-.1,.3],[1,-.1,0]],left:[[-.4,-.5,.8],[-.2,-.8,.8],[0,-.5,1],[.2,-.2,1],[.5,-.1,1],[.8,-.1,.8],[1,-.1,.5]]};
 const clothes=trails(knight.cloth);
 return play(m,7.7,body,{sizes:release(m,3.4,4.2,CAPE),
  breathe:(d,t)=>{
   // what carried her gutters, catches once more while she holds herself up, and goes out
   d.sail=Math.max(0,1-.36*ease(share(t,.08,.85))+.12*ease(share(t,1,1.4))-.76*ease(share(t,1.8,CAPE)));
   d.shell=a.shell;d.falls=Object.fromEntries(Object.entries(DROPS).map(([n,o])=>{const u=Math.min(t,o.t);return[n,{...o,t:t-o.t,sunk:.2*ease(share(u,.2,.95))+.012*S(u*40+o.at[0])*share(u,.3,.5)}]}));
   d.hands.right.hold=ease(share(t,TAKES-.3,TAKES));
   if(t>=.88&&t<FALLS)d.scythe=between(planted(-3),planted(2),ease(share(t,4.34,FALLS)));
   // the arms that hold her shake, the last time most
   const k=.5*share(t,1,1.3)*(1-share(t,2.2,2.4))+share(t,3.9,4.15)*(1-share(t,4.34,4.5));
   if(k)d=push(d,{hips:[0,.22*k*S(t*31),0],chest:[1.1*k*S(t*37),0,k*S(t*29)],head:[1.4*k*S(t*33+1),0,0]});
   if(t>=FALLS){const f=gone(t),late=gone(t-.07),from=core(d),h=d.hands.right,to=(p,q)=>mix(from[p],tips[p],lies[p],q),g=give(t);
    Object.assign(d,{hips:add(to('hips',f),[0,.5*g,0]),hipsR:to('hipsR',f),waist:to('waist',f),chest:add(to('chest',late),[0,0,-3*g]),head:add(to('head',gone(t-.12)),[0,0,-5*give(t-.12)])});
    d.scythe=planted(2+87.6*f);
    d.hands.right=holds(h.grip+(-3-h.grip)*f,between(h.pole,[.2,1,.5],f));
    // the left lets go and does not catch her
    d.hands.left={...between({at:[2,18,-9],pole:[-1,-.5,.3],open:.6},{at:[-20.5,1.85,-7.4],pole:[-.2,1,.3],open:.55},ease(share(t,FALLS+.05,LIES))),grip:-2.5,hold:1-ease(share(t,FALLS,FALLS+.35)),dir:[-.5,-.12,-1],back:[0,1,-.1],aimed:ease(share(t,FALLS+.4,LIES))}}
   d.bare=t>ARM.hand_left;d.kneels=t>.5;d.low=.75*ease(share(t,.5,1.1))+.25*ease(share(t,FALLS,LIES));
   return d},
  steps:[['right',.26,.86,{feet:knees},0],['left',.3,.9,{feet:knees},0],['right',FALLS+.25,LIES,{feet:down},.6],['left',FALLS+.35,LIES,{feet:down},.4]],
  hair:[[0,a.tails],[.75,slack(a.tails)],[FALLS,slack(a.tails)],[LIES+.1,strewn],[7.7,strewn]],
  coat:[[0,a.cloth],[1.2,a.cloth],[2,clothes],[FALLS+.1,clothes],[LIES+.2,settle],[7.7,settle]]})}
export function story(m){const A=m.anims,make=(fn,...stages)=>{making(...stages);return fn(m)};
 A.arrival=make(arrival,0);A.death=make(death,3,0);A.change_0_1=make(first,1,0);A.change_1_2=make(second,2,1);A.change_2_3=make(third,3,2);
 align(A.arrival,-1,A.idle_0,0);
 for(const s of [0,1,2,3]){
  A['hurt_'+s]=hurt(s);making(s);weak(m,s);
  const idle=A['idle_'+s];
  if(s>0){
   const change=A['change_'+(s-1)+'_'+s];
   align(change,0,A['idle_'+(s-1)],0);
   align(idle,0,change,-1)}
  for(const move of ['walk','run','turn','dash','weak_start'])align(A[move+'_'+s],0,idle,0);
  align(A['weak_'+s],0,A['weak_start_'+s],-1);
  align(A['weak_end_'+s],0,A['weak_'+s],-1)}
 align(A.death,0,A.idle_3,0)}
/** What a picture of one of these shows: [stage, stage she comes from]. */
export const stages=name=>{const c=name.match(/^change_(\d)_(\d)/);return c?[+c[2],+c[1]]:name=='death'?[3,0]:name=='arrival'?[0,0]:[+name.at(-1),+name.at(-1)]};
