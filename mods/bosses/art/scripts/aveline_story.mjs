// Aveline's story: how she arrives, is hurt, is brought low, changes and dies. Made like the movements in
// aveline_anims.mjs, from held poses; a change of stage also sizes the bones that grow, break or fall away.
import{IDLE,AIM,STILL,hang,stream,at,between,sampled,add,ease,short,phrase,stride,align}from'./aveline_anims.mjs';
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
/** The sizes over a change to `stage`: its growth comes out bone after bone between a and b, the armor breaks at
 * `crack`, and the clean tail of hair is taken from the root down. */
function change(m,stage,a,b,crack){const face=named(m,new RegExp(`^growth_${stage}_face$`)),hair=named(m,new RegExp(`^growth_${stage}_hair_`)),
  body=named(m,new RegExp(`^growth_${stage}_`)).filter(n=>!face.includes(n)&&!hair.includes(n)),
  old=named(m,new RegExp(`^armor_${stage-1}_`)),next=named(m,new RegExp(`^armor_${stage}_`));
 return t=>{const o={};body.forEach((n,i)=>o[n]=swell(t,a+(b-a-.4)*i/Math.max(1,body.length-1)));
  // The shin grows from its knee. Overshooting there would put its point underground.
  for(const n of body)if(n.includes('_shin_'))o[n]=Math.min(1,o[n]);
  for(const n of face)o[n]=t<crack?0:1;
  for(const n of old)o[n]=t<crack?1:0;for(const n of next)o[n]=t<crack?0:1;
  hair.forEach(n=>{const i=+n.match(/\d+$/)[0],when=a+i*(b-a)/9;o[n]=swell(t,when,.25);o[n.replace(`growth_${stage}`,'clean')]=+Math.max(0,1-swell(t,when,.25)).toFixed(3)});
  return o}}
/** Death: the growth draws back into her between a and b and her own hair and eyes come back. */
function release(m,a,b){const growth=named(m,/^growth_\d_/),clean=named(m,/^clean_/),whole=named(m,/^armor_0_/);
 return t=>{const o={};growth.forEach((n,i)=>{const from=a+(b-a-.2)*((i*7)%growth.length)/growth.length,u=Math.max(0,Math.min(1,(t-from)/.2));o[n]=+(1-ease(u)).toFixed(3)});
  for(const n of clean)o[n]=swell(t,a+.08,.25);for(const n of whole)o[n]=0;return o}}

// ---------------------------------------------------------------- arrival
/** On one knee behind her planted scythe, head bowed over it: a knight at her oath. */
const KNEEL={wing:[0,0,0],hips:[0,-10,3],hipsR:[-3,-4,0],waist:[-7,0,0],chest:[-10,2,0],head:[-30,0,0],
 feet:{right:foot(2.6,0,-7,[.15,.3,-1]),left:foot(-2.4,0,12,[-.1,-.3,-1])},
 scythe:{at:[6.5,21.3,-10],up:[.02,1,.03],blade:[.96,0,.28]},hands:{right:holds(3,[1,-.6,.3]),left:holds(-1,[-1,-.6,.3])}};
function arrival(m){const stand=IDLE[0](0),kneel={...stand,...KNEEL};
 const up=over(kneel,{head:[4,-4,0],chest:[2,2,0],waist:[0,0,0]});
 const rise={...stand,hips:[0,-4,1],hipsR:[-4,-6,0],waist:[-4,0,0],chest:[-2,2,0],head:[2,-4,0],
  feet:{right:foot(2,0,-2,[.2,0,-1]),left:foot(-2,0,4,[-.3,0,-1])},scythe:{at:[8.5,21.3,-6],up:[.02,1,0],blade:[.95,0,.35]},hands:{right:holds(5,[1,-.3,.5]),left:free(-8,24,0,.3)}};
 const proud=push(stand,{head:[7,0,0],chest:[5,0,0]});proud.hands={right:stand.hands.right,left:free(-8,26,5,.6)};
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
  ['armor_'+s+'_pauldron']:{r:[[0,rest],[.05,plate],[.14,plate],[.34,rest],[.55,rest]]},
  neck:{r:[[0,rest],[.04,recoil.map(x=>x*.16)],[.12,recoil],[.17,recoil],[.31,answer],[.41,answer.map(x=>x*.42)],[.5,rest],[.55,rest]]}}}}

// ---------------------------------------------------------------- the weak state
/** Tails lying slack, on the floor where they reach it. */
const slack=t=>({face:[0,.4,1],right:t.right.map((v,i)=>[.25+i*.04,-1,.15]),left:t.left.map((v,i)=>[-.3-i*.05,-1,.2])});
const WEAK=[
 // down on a knee, holding herself up by the shaft
 stand=>({...stand,...KNEEL,head:[1,9,-9],chest:[-14,2,3],hands:{right:holds(6,[1,-.6,.3]),left:holds(1,[-1,-.6,.3])}}),
 // the same, one hand over the eye that burns
 stand=>({...stand,...KNEEL,head:[2,-12,12],chest:[-16,8,5],waist:[-10,4,4],scythe:{at:[9,21.3,-8],up:[.1,1,.05],blade:[1,0,.2]},hands:{right:holds(3,[1,.2,.3]),left:free(-2.6,27,-8.5,.55,[-1,-.6,0])}}),
 // slumped over the arm of root, the claw flat on the ground, the scythe let lie
 stand=>({...stand,hips:[-2,-10,2.5],hipsR:[-8,-4,10],waist:[-14,0,12],chest:[-14,4,12],head:[28,-6,-24],
  feet:{right:foot(4,0,-6,[.4,.2,-1]),left:foot(-4.5,0,5,[-.7,0,-1])},
  scythe:{at:[10,14,-3],up:[.35,-.12,.93],blade:[1,0,-.35]},hands:{right:holds(-1,[1,.2,.4]),left:free(-11,13.6,-9,.15,[-1,.4,.4])}}),
 // on everything she has, the wing dragging down
 stand=>({...stand,wing:[-8,-6,-16],hips:[0,-13,3],hipsR:[-16,-4,6],waist:[-18,2,5],chest:[-14,4,5],head:[46,8,-18],
  feet:{right:foot(7,0,6,[.8,.2,-.6]),left:foot(-7,0,5,[-.8,.2,-.6])},
  scythe:short([11,11,-8],[.41,-.04,-.91],[.8,-.22,.54],17),hands:{right:holds(17,[1,.6,.4]),left:free(-10,11.5,-12,.1,[-1,.6,.4])}}),
];
function weak(m,s){
 const stand=IDLE[s](0),low={...WEAK[s](stand),tails:slack(stand.tails)},len=2.6;
 // One attempt to get up. The second breath costs her more than the first.
 const strain=(t,lag)=>{const a=TAU*(t-lag)/len;return (.65+.35*Math.cos(a))*S(2*a)};
 const breath=t=>{
  const b=strain(t,0),c=strain(t,.11),h=strain(t,.22),lift=[1.1,1.4,.9,1.65][s];
  const d=push(low,{hips:[b*.45,b*lift,0],hipsR:[b*2,0,-b*2],waist:[c*3,0,c],
   chest:[c*(5+s),0,c*(s+1)],head:[h*4,h*(3+s),-h*3],wing:[h*7,h*4,-h*6]});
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
    h.at=between(...at([[0,stand.hands.left.at],[.15,[-9,25,4]],[.36,[-10,21,-10]]],u));
    h.hold=ease(Math.max(0,Math.min(1,(u-.36)/.4)))}
   return d},
  steps:[['left',.03,.4,b,3],['right',.4,.76,b,2]]});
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
 const sizes=change(m,1,.5,1.7,.5);
 return play(m,2.5,body,{sizes,steps:[['right',.31,.6,b,1.5],['left',1.36,1.72,b,2]],
  breathe:(d,t)=>push(d,{head:[0,3*S(t*23)*S(Math.PI*t/2.5)**2,0]}),
  hair:[[0,a.tails],[.25,AIM],[.55,slack(a.tails)],[1.3,slack(a.tails)],[1.8,AIM],[2.5,b.tails]]})}
/** 1 to 2: the arm grows too heavy to carry. It drags her to the ground; she tries to stand as before and cannot. */
function second(m){const a=IDLE[1](0),b=IDLE[2](0);
 const yank=push(a,{hips:[-1.5,-2,0],chest:[-4,0,14],waist:[-2,0,10],head:[6,0,-22]});yank.hands={right:a.hands.right,left:free(-9,19,-1,.7)};
 const down={...b,hips:[-2.5,-11,2],hipsR:[-8,-4,12],waist:[-18,0,14],chest:[-18,4,14],head:[-8,0,-22],
  feet:{right:foot(4.5,0,-5,[.4,.2,-1]),left:foot(-4.5,0,5,[-.7,0,-1])},hands:{right:b.hands.right,left:free(-11,13.6,-8,.1,[-1,.4,.4])},scythe:{at:[9,13,0],up:[.3,-.18,.94],blade:[.95,-.05,-.3]}};
 const tries={...a,hips:[0,-2,0],hipsR:[-2,-8,3],waist:[2,2,2],chest:[6,4,4],head:[14,0,-6],hands:{right:holds(0,[.7,0,1]),left:free(-11,24,2,.4)},scythe:{at:[8,23,-1],up:[.45,-.25,.86],blade:[.85,.2,-.4]}};
 const gives=push(b,{hips:[0,-2.5,0],chest:[-8,0,6],head:[-14,0,-6]});
 const body=[[0,a],[.35,yank],[.85,down],[1.25,down],[1.7,tries],[2.1,gives],[2.5,b]];
 return play(m,2.5,body,{sizes:change(m,2,.25,1.5,.4),
  steps:[['right',.12,.47,down,3],['left',.48,.85,down,3],['left',1.22,1.59,b,3],['right',1.6,2.06,b,4]],
  hair:[[0,a.tails],[.4,AIM],[.9,slack(a.tails)],[1.3,slack(a.tails)],[1.75,AIM],[2.5,b.tails]]})}
/** 2 to 3: she is bent the wrong way, the wing tears out of her back, and she comes down on the claw as an animal. */
function third(m){const a=IDLE[2](0),b=IDLE[3](0);
 const brace=push(a,{hips:[0,-4,0],chest:[-14,0,0],head:[-20,0,0]});
 const arch={...a,wing:[-28,0,0],hips:[0,-2,0],hipsR:[10,0,0],waist:[18,0,0],chest:[22,0,0],head:[30,0,-6],
  feet:{right:foot(5,0,4,[.6,0,-1]),left:foot(-5,0,-3,[-.6,0,-1])},
  scythe:{at:[13,24,3],up:[.7,-.2,.68],blade:[.7,0,-.7]},hands:{right:holds(0,[1,-.3,.3]),left:free(-15,33,4,0,[-1,-.4,.4])}};
 const slam={...b,hips:[0,-13,2],hipsR:[-20,-4,5],waist:[-24,2,5],chest:[-18,4,5],head:[26,0,-8],
  feet:{right:foot(7.5,0,5,[.8,0,-1]),left:foot(-7,0,-5,[-.8,0,-1])},hands:{right:b.hands.right,left:free(-11,14,-13,.1,[-1,.6,.4])},scythe:short([12,15.5,-4],[.41,-.04,-.91],[.8,-.22,.54],17)};
 const roar=push(b,{chest:[8,0,0],waist:[4,0,0],head:[14,0,10],wing:[18,0,0]});
 // on the way down the scythe comes over, not through the floor
 const swing={...between(arch,slam,.5),wing:[0,0,0],scythe:short([13,27,-4],[.08,.9,-.25],[.7,-.7,-.1],3),
  hands:{right:holds(3,[1,.3,.4]),left:free(-14,24,-5,.1,[-1,.3,.4])}};
 const tear=push(arch,{hips:[0,-1,2],chest:[4,0,-5],head:[-8,-12,4],wing:[-12,-5,-6]});
 const body=[[0,a],[.32,brace],[.72,arch],[1.08,tear],[1.29,swing],[1.5,slam],[1.64,slam],[2,roar],[2.5,b]];
 const up=stream(0,0,1).tails,raised={face:[0,1,.2],right:AIM.right.map(v=>[v[0]+.6,-.1,v[2]*.5+.2]),left:AIM.left.map(v=>[v[0]-.6,-.1,v[2]*.5+.2])};
 return play(m,2.5,body,{sizes:change(m,3,.55,1.45,.75),
  breathe:(d,t)=>{
   if(t>1.41&&t<1.62){
    const k=ease((t-1.41)/.21);
    d.scythe=short(between([13,27,-4],[12,15.5,-4],k),d.scythe.up,d.scythe.blade,d.hands.right.grip)}
   return d},
  steps:[['right',1.13,1.56,b,4],['left',.04,.35,b,3]],
  hair:[[0,a.tails],[.35,slack(a.tails)],[.75,raised],[1.25,raised],[1.55,up],[2.1,AIM],[2.5,b.tails]]})}

// ---------------------------------------------------------------- death
/** 3 s. Struck, she reels; the growth lets go of her; she draws herself up as herself, sets the scythe upright as she
 * did when she arrived, goes down on one knee behind it and bows her head. She stays so. */
function death(m){const a=IDLE[3](0),knight=IDLE[0](0),oath={...knight,...KNEEL,wing:[0,0,0],scythe:{at:[10,21.3,-7],up:[.02,1,.03],blade:[.96,0,.28]},hands:{right:holds(3,[1,-.6,.3]),left:free(-.5,19,-6,.5,[-1,-.5,.2])}};
 const struck=push(a,{hips:[0,-1,-.5],chest:[16,8,-6],waist:[8,4,0],head:[18,-12,12]});
 const reel={...between(a,knight,.45),wing:[-6,0,-10],hips:[0,-6,1],chest:[-14,0,4],head:[-16,0,-8],scythe:{at:[11,22,-3],up:[.1,1,0],blade:[.95,0,.35]},
  feet:{right:foot(3.5,0,4,[.4,0,-1]),left:foot(-3,0,-3,[-.4,0,-1])},hands:{right:holds(6,[1,-.4,.4]),left:free(-9,21,-6,.5,[-1,-.3,.4])}};
 // herself again: she lifts her face
 const self={...knight,wing:[0,0,0],hips:[0,-1,0],hipsR:[0,-4,0],waist:[2,0,0],chest:[5,2,0],head:[12,0,0],
  scythe:{at:[10,21.3,-5],up:[.02,1,0],blade:[.95,0,.35]},hands:{right:holds(7,[1,-.4,.5]),left:free(-2,31,-5,.3,[-1,-.6,.1])}};
 const going={...between(self,oath,.55),head:[-8,0,0]};
 const rest={...oath,head:[-27,-3,3],chest:[-13,2,0],waist:[-9,0,0],hips:[0,-10.6,3]};
 const salute=push(self,{hips:[.3,.4,0],chest:[2,0,0],head:[3,-4,0]});
 const body=[[0,a],[.18,struck],[.56,reel],[.72,reel],[1.13,self],[1.4,salute],[1.77,going],[2.06,oath],[2.5,rest],[3,rest]];
 const hung=hang(STILL).tails;
 return play(m,3,body,{sizes:release(m,.3,1.1),
  steps:[['right',.32,.68,self,3],['left',.7,1.13,self,3],['right',1.4,1.72,oath,2],['left',1.73,2.12,oath,4]],
  hair:[[0,a.tails],[.45,slack(a.tails)],[1.25,knight.tails],[1.6,knight.tails],[2.3,hung],[3,hung]],
  coat:[[0,a.cloth],[1.2,knight.cloth],[3,knight.cloth]]})}

export function story(m){const A=m.anims;A.arrival=arrival(m);A.death=death(m);A.change_0_1=first(m);A.change_1_2=second(m);A.change_2_3=third(m);
 align(A.arrival,-1,A.idle_0,0);
 for(const s of [0,1,2,3]){
  A['hurt_'+s]=hurt(s);weak(m,s);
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
