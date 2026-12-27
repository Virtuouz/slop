// Aveline's story: how she arrives, is hurt, is brought low, changes and dies. Made like the movements in
// aveline_anims.mjs, from held poses; a change of stage also sizes the bones that grow, break or fall away.
import{IDLE,AIM,STILL,hang,stream,at,between,sampled,add,ease,short,phrase,stride,align,making,shell,WORN}from'./aveline_anims.mjs';
const S=Math.sin,TAU=Math.PI*2;
const over=(d,o)=>({...d,...o});
/** d with its angles and hips pushed by these amounts. */
const push=(d,o)=>({...d,...Object.fromEntries(Object.entries(o).map(([k,v])=>[k,add(d[k],v)]))});
const free=(x,y,z,open=.5,pole=[-1,0,.6])=>({at:[x,y,z],pole,open});
const holds=(grip,pole=[1,-.3,.6])=>({grip,pole});
const foot=(x,y,z,pole)=>({at:[x,y,z],pole});
// Steps are independent of the passing poses. The other point bears her weight.
function play(m,len,body,{hair,coat,sizes,breathe,steps=[]}={}){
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
/** Death: what the ash made of her goes back to her heart between a and b, and she is there as she was, but for the
 * armor. `cape` is when the sail has come down and is a banner again. */
function release(m,a,b,cape){const growth=only(m,3,0),herself=only(m,0,3),gone=spread(m,growth,[0,32.8,-2.8],b,a),back=spread(m,herself,[0,32.8,-2.8],b,a),there=Object.fromEntries(growth.map(n=>[bare(n),n]));
 const cloth=n=>/sail|shred|banner/.test(n);
 return t=>{const o={};for(const n of growth){const w=cloth(n)?cape:gone[n],swap=herself.some(q=>bare(q)==bare(n));
   o[n]=n=='s3_glove'?(t<1?WORN:0):/ash/.test(n)?+(WORN-WORN*ease(Math.max(0,Math.min(1,(t-1.15)/.5)))).toFixed(3):swap||cloth(n)?(t<w?1:0):+(1-ease(Math.max(0,Math.min(1,(t-w+.2)/.2)))).toFixed(3)}
  for(const n of herself){const w=cloth(n)?cape:there[bare(n)]?gone[there[bare(n)]]:back[n];o[n]=/_plate$/.test(n)?0:t<w?0:1}
  return o}}

// ---------------------------------------------------------------- arrival
/** On one knee behind her planted scythe, head bowed over it: a knight at her oath. */
const KNEEL={hips:[0,-9.9,3],hipsR:[-3,-4,0],waist:[-7,0,0],chest:[-10,2,0],head:[-30,0,0],
 feet:{right:foot(2.6,0,-7,[.15,.3,-1]),left:foot(-2.4,0,12,[-.1,-.3,-1])},
 scythe:{at:[6.5,21.3,-10],up:[.02,1,.03],blade:[.96,0,.28]},hands:{right:holds(3,[1,-.6,.3]),left:holds(-1,[-1,-.6,.3])}};
function arrival(m){const stand=IDLE[0](0),kneel={...stand,...KNEEL};
 const up=over(kneel,{head:[4,-4,0],chest:[2,2,0],waist:[0,0,0]});
 const rise={...stand,hips:[0,-4,1],hipsR:[-4,-6,0],waist:[-4,0,0],chest:[-2,2,0],head:[2,-4,0],
  feet:{right:foot(2,0,-2,[.2,0,-1]),left:foot(-2,0,4,[-.3,0,-1])},scythe:{at:[8.5,21.3,-6],up:[.02,1,0],blade:[.95,0,.35]},hands:{right:holds(5,[1,-.3,.5]),left:free(-9.6,24,0,.3)}};
 const proud=push(stand,{head:[7,0,0],chest:[5,0,0]});proud.hands={right:stand.hands.right,left:free(-9.8,26,3,.6)};
 const breath=push(kneel,{hips:[.45,-.65,.25],chest:[-3,2,0],head:[-3,0,0]});
 const body=[[0,kneel],[.56,breath],[1.02,up],[1.68,rise],[2.04,proud],[2.5,stand]];
 const rest={face:[0,.15,1],right:hang(STILL).tails.right,left:hang(STILL).tails.left};
 const flare={face:[0,.3,1],right:[[.8,-.2,.4],[1,-.3,.3],[1,-.35,.35],[1,-.4,.35],[.95,-.5,.35],[.8,-.6,.4],[.6,-.75,.4]],left:[[-.8,-.2,.4],[-1,-.3,.3],[-1,-.35,.35],[-1,-.4,.35],[-.95,-.5,.35],[-.8,-.6,.4],[-.6,-.75,.4]]};
 return play(m,2.5,body,{steps:[['left',1.05,1.59,stand,4],['right',1.64,2.02,stand,2]],hair:[[0,rest],[.9,rest],[1.35,AIM],[1.95,flare],[2.5,stand.tails]],coat:[[0,stand.cloth],[1.2,stand.cloth],[1.9,stream(0,0,.4).cloth],[2.5,stand.cloth]]})}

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
  d.cloth=hang((i,v)=>v*strain(t,.16+i*.08)).cloth;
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
/** 1 to 2: the arm grows too heavy to carry. It drags her to the ground; she tries to stand as before and cannot. */
function second(m){const a=IDLE[1](0),b=IDLE[2](0);
 const yank=push(a,{hips:[-1.5,-2,0],chest:[-4,0,14],waist:[-2,0,10],head:[6,0,-22]});yank.hands={right:a.hands.right,left:free(-11.5,20,-2,.7)};
 const down={...b,hips:[-2.5,-11,2],hipsR:[-8,-4,12],waist:[-18,0,14],chest:[-18,4,14],head:[-8,0,-22],
  feet:{right:foot(4.5,0,-5,[.4,.2,-1]),left:foot(-4.5,0,5,[-.7,0,-1])},hands:{right:b.hands.right,left:free(-11,13.6,-8,.1,[-1,.4,.4])},scythe:{at:[9,13,0],up:[.3,-.18,.94],blade:[.95,-.05,-.3]}};
 const tries={...a,hips:[0,-2,0],hipsR:[-2,-8,3],waist:[2,2,2],chest:[6,4,4],head:[14,0,-6],hands:{right:holds(0,[.7,0,1]),left:free(-11,24,2,.4)},scythe:{at:[8,23,-1],up:[.45,-.25,.86],blade:[.85,.2,-.4]}};
 const gives=push(b,{hips:[0,-2.5,0],chest:[-8,0,6],head:[-14,0,-6]});
 const body=[[0,a],[.35,yank],[.85,down],[1.25,down],[1.7,tries],[2.1,gives],[2.5,b]];
 // It begins in her shoulder and goes through her from there: arm and claw first, then hair, coat and banner.
 const grown=change(m,2,[-4,34,0],.2,1.5);
 return play(m,2.5,body,{sizes:grown.sizes,breathe:(d,t)=>({...d,shed:grown.shed(t)}),
  steps:[['right',.12,.47,down,3],['left',.48,.85,down,3],['left',1.22,1.59,b,3],['right',1.6,2.06,b,4]],
  hair:[[0,a.tails],[.4,AIM],[.9,slack(a.tails)],[1.3,slack(a.tails)],[1.75,AIM],[2.5,b.tails]]})}
/** 2 to 3: her heart breaks open. It bends her back and lifts her by the chest out of her last armor; the banner tears
 * loose and stands up in the heat, what had fallen rises, and the scythe goes on standing without her hand. */
function third(m){const a=IDLE[2](0),b=IDLE[3](0),toes=(x,y,z,k=1)=>({at:[x,y,z],pole:[Math.sign(x)*.3,0,-k]});
 const clutch={...a,hips:[-1,-6.5,2],hipsR:[-10,-4,4],waist:[-18,2,6],chest:[-22,6,6],head:[-10,-4,-12],hands:{right:a.hands.right,left:{...a.hands.left,at:[-10,25,-9]}}};
 const arch={...a,hips:[0,-1,1],hipsR:[8,-4,0],waist:[14,0,0],chest:[24,2,0],head:[26,0,-4],scythe:{at:[13,22,1],up:[.85,.3,.3],blade:[.1,-.5,-.85]},
  hands:{right:{grip:1,at:[12,25,2],pole:[1,-.3,.6]},left:{...a.hands.left,at:[-17,31,4],pole:[-1,-.4,.4]}}};
 const lifted={...b,hips:[0,9,1.5],hipsR:[18,-6,-2],waist:[10,0,-2],chest:[17,0,-3],head:[16,0,0],scythe:{at:[20,31,-3],up:[.35,1,.1],blade:[-.6,-.1,-.8]},
  hands:{right:{at:[15,31,7],pole:[.6,-.8,.8],open:.5},left:{...b.hands.left,at:[-17,34,9],dir:[-.5,-.6,.6]}}};
 const high={...b,hips:[0,18,0],hipsR:[14,-10,-4],waist:[9,-2,-5],chest:[15,-2,-6],head:[2,2,6],hands:{right:{...b.hands.right,at:[15.5,46,-1]},left:{...b.hands.left,at:[-18,57,2]}}};
 const body=[[0,a],[.4,clutch],[.78,arch],[.92,arch],[1.4,lifted],[1.95,high],[2.5,b]];
 const grown=change(m,3,[0,32.8,-2.8],.78,1.5,Object.fromEntries([...only(m,3,2).filter(n=>/sail|shred/.test(n)).map(n=>[n,1.12]),...only(m,3,2).filter(n=>/ash_|glove/.test(n)).map(n=>[n,/flake/.test(n)?1.3:.86])]));
 // the cape becomes the sail at one moment, and each plate leaves her where its piece in the air begins
 const sizes=t=>{const o=grown.sizes(t);for(const n of Object.keys(o)){if(/^s2_banner/.test(n))o[n]=t<1.12?1:0;else if(/sail|shred/.test(n))o[n]=t<1.12?0:1;
   else if(/^s(2|012)_.*_plate$/.test(n))o[n]=t<(/forearm/.test(n)?.98:.86)?1:0;else if(n=='s3_glove')o[n]=t<.98?0:1;else if(/ash_(shoulder|hip|shin|forearm)/.test(n))o[n]=t<.86?0:1;
   if(/ash_|glove/.test(n))o[n]=+(o[n]*WORN).toFixed(3)}return o};
 const out=(from,to,t)=>1-ease(Math.max(0,Math.min(1,(t-from)/(to-from))));
 const swept={...b.tails,right:AIM.right.map(v=>[v[0]+.6,-.1,v[2]*.5+.2]),left:AIM.left.map(v=>[v[0]-.6,-.1,v[2]*.5+.2])};
 return play(m,2.5,body,{sizes,
  breathe:(d,t)=>{const w={};Object.keys(PLACES).forEach((n,i)=>w[n]=out(.86+i*.035,1.9+i*.06,t));d.worn=w;d.shell=b.shell;d.sail=1-out(1.05,2.1,t);
   d.scythe=between(...at([[0,a.scythe],[.4,{...a.scythe,at:add(a.scythe.at,[0,-.6,1])}],[.78,arch.scythe],[1.3,lifted.scythe],[2.1,{...b.scythe,at:add(b.scythe.at,[0,1.6,0])}],[2.5,b.scythe]],t));
   d.hands.right.hold=out(.98,1.15,t);return d},
  steps:[['right',.92,1.4,{feet:{right:toes(3,11,5)}},0],['left',.84,1.32,{feet:{left:toes(-3,12.5,6)}},0],['right',1.4,2.2,b,0],['left',1.32,2.2,b,0]],
  hair:[[0,a.tails],[.4,slack(a.tails)],[.85,swept],[1.4,swept],[2.5,b.tails]],
  coat:[[0,a.cloth],[.8,a.cloth],[1.4,stream(0,0,.6).cloth],[2.5,b.cloth]]})}

// ---------------------------------------------------------------- death
/** 3 s. Struck, she reels; the growth lets go of her; she draws herself up as herself, sets the scythe upright as she
 * did when she arrived, goes down on one knee behind it and bows her head. She stays so. */
function death(m){const a=IDLE[3](0),knight=IDLE[0](0),oath={...knight,...KNEEL,scythe:{at:[10,21.3,-7],up:[.02,1,.03],blade:[.96,0,.28]},hands:{right:holds(3,[1,-.6,.3]),left:free(-.5,19,-6,.5,[-1,-.5,.2])}};
 const struck=push(a,{hips:[0,1.5,1],chest:[18,8,-6],waist:[8,4,0],head:[18,-12,12]});
 // the heat that carried her is gone
 const reel={...knight,hips:[0,-8,1],hipsR:[-10,-4,3],waist:[-16,0,3],chest:[-20,4,4],head:[-14,0,-8],scythe:{at:[12.5,25.7,-3],up:[.06,1,0],blade:[.6,0,-.6]},
  feet:{right:foot(3.5,0,4,[.4,0,-1]),left:foot(-3,0,-3,[-.4,0,-1])},hands:{right:{...a.hands.right,at:[9,27,-4],grip:7},left:free(-10,20,-7,.4,[-1,-.3,.4])}};delete reel.hands.right.dir;
 // herself again: she lifts her face
 const self={...knight,hips:[0,-1,0],hipsR:[0,-4,0],waist:[2,0,0],chest:[5,2,0],head:[12,0,0],
  scythe:{at:[10,21.3,-5],up:[.02,1,0],blade:[.95,0,.35]},hands:{right:holds(7,[1,-.4,.5]),left:free(-2,31,-5,.3,[-1,-.6,.1])}};
 const going={...between(self,oath,.55),head:[-8,0,0]};
 const rest={...oath,head:[-27,-3,3],chest:[-13,2,0],waist:[-9,0,0],hips:[0,-10.6,3]};
 const salute=push(self,{hips:[.3,.4,0],chest:[2,0,0],head:[3,-4,0]});
 const body=[[0,a],[.18,struck],[.56,reel],[.72,reel],[1.13,self],[1.4,salute],[1.77,going],[2.06,oath],[2.5,rest],[3,rest]];
 const hung=hang(STILL).tails;
 return play(m,3,body,{sizes:release(m,.35,1.1,.92),
  breathe:(d,t)=>{const k=Math.max(0,Math.min(1,(t-.2)/.45));d.sail=1-ease(Math.max(0,Math.min(1,(t-.2)/.6)));d.shell=a.shell;d.dropping=true;d.worn=Object.fromEntries(Object.keys(PLACES).map((n,i)=>[n,Math.max(0,Math.min(1,(t-.2-i*.02)/.45))**2]));
   d.hands.right.hold=ease(Math.max(0,Math.min(1,(t-.72)/.28)));return d},
  steps:[['right',.18,.58,reel,0],['left',.22,.62,reel,0],['right',.72,.98,self,2],['left',.86,1.13,self,2],['right',1.4,1.72,oath,2],['left',1.73,2.12,oath,4]],
  hair:[[0,a.tails],[.45,slack(a.tails)],[1.25,knight.tails],[1.6,knight.tails],[2.3,hung],[3,hung]],
  coat:[[0,a.cloth],[1.2,knight.cloth],[3,knight.cloth]]})}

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
