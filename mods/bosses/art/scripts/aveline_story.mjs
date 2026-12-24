// Aveline's story: how she arrives, is hurt, is brought low, changes and dies. Made like the movements in
// aveline_anims.mjs, from held poses; a change of stage also sizes the bones that grow, break or fall away.
import{IDLE,AIM,STILL,hang,stream,wave,at,between,sampled,add,sub,mul,unit,ease,short}from'./aveline_anims.mjs';
const S=Math.sin,TAU=Math.PI*2;
const over=(d,o)=>({...d,...o});
/** d with its angles and hips pushed by these amounts. */
const push=(d,o)=>({...d,...Object.fromEntries(Object.entries(o).map(([k,v])=>[k,add(d[k],v)]))});
const free=(x,y,z,open=.5,pole=[-1,0,.6])=>({at:[x,y,z],pole,open});
const holds=(grip,pole=[1,-.3,.6])=>({grip,pole});
const foot=(x,y,z,pole)=>({at:[x,y,z],pole});
/** Between two poses. A hand that leaves the shaft, or takes it, travels there instead of jumping. */
function tween(a,b,k){const loose=d=>({...d,hands:Object.fromEntries(['right','left'].map(s=>{const h=d.hands[s],sx=s=='right'?1:-1;
   return[s,h.grip===undefined?h:{at:add(add(d.scythe.at,mul(unit(d.scythe.up),h.grip)),[sx*.3,2,.5]),pole:h.pole,open:0}]}))});
 const same=['right','left'].every(s=>(a.hands[s].grip===undefined)==(b.hands[s].grip===undefined));
 if(same||k<=0)return k<=0?a:between(a,b,k);if(k>=1)return b;
 const d=between(loose(a),loose(b),k);for(const s of['right','left'])if(a.hands[s].grip!==undefined&&b.hands[s].grip!==undefined)d.hands[s]=between(a.hands[s],b.hands[s],k);return d}
/** A move through held poses. body: [time, pose]; hair and coat: [time, chains]; sizes(t): {bone: size}. */
function play(m,len,body,{hair,coat,sizes,loop='hold',breathe,snap}={}){
 return sampled(m,len,loop,t=>{let d=tween(...at(body,t));if(breathe)d=breathe(d,t);
  return[{...d,tails:hair?between(...at(hair,t)):d.tails,cloth:coat?between(...at(coat,t)):d.cloth},undefined,sizes?.(t)]},false,snap)}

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
 const body=[[0,kneel],[.8,kneel],[1.15,up],[1.75,rise],[2.15,proud],[2.5,stand]];
 const rest={face:[0,.15,1],right:hang(STILL).tails.right,left:hang(STILL).tails.left};
 const flare={face:[0,.3,1],right:[[.8,-.2,.4],[1,-.3,.3],[1,-.35,.35],[1,-.4,.35],[.95,-.5,.35],[.8,-.6,.4],[.6,-.75,.4]],left:[[-.8,-.2,.4],[-1,-.3,.3],[-1,-.35,.35],[-1,-.4,.35],[-.95,-.5,.35],[-.8,-.6,.4],[-.6,-.75,.4]]};
 return play(m,2.5,body,{hair:[[0,rest],[.9,rest],[1.35,AIM],[1.95,flare],[2.5,stand.tails]],coat:[[0,stand.cloth],[1.2,stand.cloth],[1.9,stream(0,0,.4).cloth],[2.5,stand.cloth]]})}

// ---------------------------------------------------------------- hurt
/** A hard flinch out of each stage's own stance: struck backward and down, her head thrown aside, a step caught
 * behind her. No bone is sized, so nothing on her goes on or off. */
function hurt(m,s){const stand=IDLE[s](0),k=s==3?.75:1;
 const hit=push(stand,{hips:[.8,-2.8,3.4*k],hipsR:[4*k,9,-4],chest:[22*k,13,-9],waist:[12*k,8,-5],head:[20*k,-20,17]});
 const hands={...hit.hands};if(hands.left.grip===undefined)hands.left={...hands.left,at:add(hands.left.at,[-6,5,4]),open:1};
 hit.feet={right:stand.feet.right,left:{...stand.feet.left,at:add(stand.feet.left.at,[-1,0,4])}};
 hit.scythe={...stand.scythe,at:add(stand.scythe.at,s==3?[1,1,2]:[1.2,.8,2.5])};
 const still={...hit,hands};const back={...stand,hips:add(stand.hips,[0,-.8,.8]),head:add(stand.head,[-7,4,-3])};
 const flung={face:stand.tails.face,right:stand.tails.right.map((v,i)=>add(v,[.3*i/6,.1,-.9])),left:stand.tails.left.map((v,i)=>add(v,[-.3*i/6,.1,-.9]))};
 return play(m,.55,[[0,stand],[.05,still],[.2,still],[.38,back],[.55,stand]],{snap:true,hair:[[0,stand.tails],[.15,flung],[.55,stand.tails]]})}

// ---------------------------------------------------------------- the weak state
/** Tails lying slack, on the floor where they reach it. */
const slack=t=>({face:[0,.4,1],right:t.right.map((v,i)=>[.25+i*.04,-1,.15]),left:t.left.map((v,i)=>[-.3-i*.05,-1,.2])});
const WEAK=[
 // down on a knee, holding herself up by the shaft
 stand=>({...stand,...KNEEL,head:[1,9,-9],chest:[-14,2,3],hands:{right:holds(6,[1,-.6,.3]),left:holds(1,[-1,-.6,.3])}}),
 // the same, one hand over the eye that burns
 stand=>({...stand,...KNEEL,head:[2,-12,12],chest:[-16,8,5],waist:[-10,4,4],scythe:{at:[9,21.3,-8],up:[.1,1,.05],blade:[1,0,.2]},hands:{right:holds(3,[1,-.5,.3]),left:free(-2.6,27,-8.5,.55,[-1,-.6,0])}}),
 // slumped over the arm of root, the claw flat on the ground, the scythe let lie
 stand=>({...stand,hips:[-2,-10,2.5],hipsR:[-8,-4,10],waist:[-14,0,12],chest:[-14,4,12],head:[28,-6,-24],
  feet:{right:foot(4,0,-6,[.4,.2,-1]),left:foot(-3.5,0,11,[-.3,-.3,-1])},
  scythe:{at:[10,8,-3],up:[.35,-.12,.93],blade:[1,0,-.35]},hands:{right:holds(-1,[1,.2,.4]),left:free(-10,11,-9,.15,[-1,.4,.4])}}),
 // on everything she has, the wing dragging down
 stand=>({...stand,wing:[-8,-6,-16],hips:[0,-13,3],hipsR:[-16,-4,6],waist:[-18,2,5],chest:[-14,4,5],head:[46,8,-18],
  feet:{right:foot(7,0,6,[.8,.2,-.6]),left:foot(-7,0,5,[-.8,.2,-.6])},
  scythe:short([11,8,-8],[.6,-.04,-.8],[.8,-.22,.54],17),hands:{right:holds(17,[1,.6,.4]),left:free(-10,11.5,-12,.1,[-1,.6,.4])}}),
];
function weak(m,s){const stand=IDLE[s](0),low={...WEAK[s](stand)},len=2.6,tails=slack(stand.tails);
 return sampled(m,len,'loop',t=>{const p=t/len,b=S(p*TAU*2),c=S(p*TAU);
  return{...push(low,{hips:[c*.3,b*.9,0],chest:[b*5,0,c*1.5],waist:[b*2,0,0],head:[-b*4+c*3,c*5,0]}),tails:{face:tails.face,right:tails.right,left:tails.left},cloth:stand.cloth}})}

// ---------------------------------------------------------------- the changes of stage
/** 0 to 1: her eye takes fire. She claps a hand to it, loses the weight of the scythe and takes it up again lower. */
function first(m){const a=IDLE[0](0),b=IDLE[1](0);
 const snap=push(a,{head:[10,-20,20],chest:[4,10,-6],hips:[1,-1,1]});snap.hands={right:a.hands.right,left:free(-12,31,2,.7)};
 const clutch={...a,hips:[1,-2.5,1],hipsR:[-6,-10,-5],waist:[-10,6,-7],chest:[-16,10,-8],head:[-14,-6,16],
  feet:{right:foot(2.6,0,2,[.2,0,-1]),left:foot(-2.8,0,-3,[-.3,0,-1])},
  scythe:{at:[10.8,21.5,-4],up:[.22,.95,-.2],blade:[.95,0,.35]},hands:{right:holds(8,[1,-.4,.4]),left:free(-2,37.5,-6,.5,[-1,-.6,0])}};
 const sink=push(clutch,{hips:[0,-3,0],chest:[-6,0,0],head:[-6,0,0]});sink.scythe={at:[9,19,-4],up:[.5,.5,-.7],blade:[.8,-.5,.3]};
 const catch_={...b,hips:[-.5,-4,0],chest:[-10,4,4],head:[22,-10,-4],hands:{right:b.hands.right,left:free(-9,30,-3,.95)}};
 const body=[[0,a],[.25,snap],[.55,clutch],[1.05,sink],[1.3,sink],[1.75,catch_],[2.5,b]];
 const sizes=change(m,1,.5,1.7,.5);
 const out=play(m,2.5,body,{sizes,breathe:(d,t)=>t>.55&&t<1.4?push(d,{head:[S(t*38)*2.5,S(t*31)*4,0]}):d,
  hair:[[0,a.tails],[.25,AIM],[.55,slack(a.tails)],[1.3,slack(a.tails)],[1.8,AIM],[2.5,b.tails]]});
 return out}
/** 1 to 2: the arm grows too heavy to carry. It drags her to the ground; she tries to stand as before and cannot. */
function second(m){const a=IDLE[1](0),b=IDLE[2](0);
 const yank=push(a,{hips:[-1.5,-2,0],chest:[-4,0,14],waist:[-2,0,10],head:[6,0,-22]});yank.hands={right:a.hands.right,left:free(-9,19,-1,.7)};
 const down={...b,hips:[-2.5,-11,2],hipsR:[-8,-4,12],waist:[-18,0,14],chest:[-18,4,14],head:[-8,0,-22],
  feet:{right:foot(4.5,0,-5,[.4,.2,-1]),left:foot(-3.5,0,10,[-.3,-.6,-1])},hands:{right:b.hands.right,left:free(-9.5,11,-8,.1,[-1,.4,.4])},scythe:{at:[9,13,0],up:[.3,-.18,.94],blade:[.95,-.05,-.3]}};
 const tries={...a,hips:[0,-2,0],hipsR:[-2,-8,3],waist:[2,2,2],chest:[6,4,4],head:[14,0,-6],hands:{right:holds(0,[.7,0,1]),left:free(-11,24,2,.4)},scythe:{at:[8,23,-1],up:[.45,-.25,.86],blade:[.85,.2,-.4]}};
 const gives=push(b,{hips:[0,-2.5,0],chest:[-8,0,6],head:[-14,0,-6]});
 const body=[[0,a],[.35,yank],[.85,down],[1.25,down],[1.7,tries],[2.1,gives],[2.5,b]];
 return play(m,2.5,body,{sizes:change(m,2,.25,1.5,.4),breathe:(d,t)=>t>.9&&t<1.3?push(d,{chest:[S(t*30)*2,0,0]}):d,
  hair:[[0,a.tails],[.4,AIM],[.9,slack(a.tails)],[1.3,slack(a.tails)],[1.75,AIM],[2.5,b.tails]]})}
/** 2 to 3: she is bent the wrong way, the wing tears out of her back, and she comes down on the claw as an animal. */
function third(m){const a=IDLE[2](0),b=IDLE[3](0);
 const brace={...a,...push(a,{hips:[0,-4,0],chest:[-14,0,0],head:[-20,0,0]})};
 const arch={...a,wing:[-24,0,0],hips:[0,-1,-2.5],hipsR:[10,0,0],waist:[18,0,0],chest:[22,0,0],head:[30,0,-6],
  feet:{right:foot(5,0,4,[.6,0,-1]),left:foot(-5,0,-3,[-.6,0,-1])},
  scythe:{at:[13,24,3],up:[.7,-.2,.68],blade:[.7,0,-.7]},hands:{right:holds(0,[1,-.3,.3]),left:free(-15,33,4,0,[-1,-.4,.4])}};
 const slam={...b,hips:[0,-13,2],hipsR:[-20,-4,5],waist:[-24,2,5],chest:[-18,4,5],head:[26,0,-8],
  feet:{right:foot(7.5,0,5,[.8,0,-1]),left:foot(-7,0,-5,[-.8,0,-1])},hands:{right:b.hands.right,left:free(-10,11,-13,.1,[-1,.6,.4])},scythe:short([12,15.5,-4],[.56,-.04,-.83],[.8,-.22,.54],17)};
 const roar=push(b,{chest:[8,0,0],waist:[4,0,0],head:[14,0,10],wing:[18,0,0]});
 // on the way down the scythe comes over, not through the floor
 const swing={...between(arch,slam,.5),scythe:{at:[11,23,2],up:[.65,.55,-.5],blade:[.7,-.7,-.1]},hands:{right:holds(6,[1,.3,.4]),left:arch.hands.left}};
 const body=[[0,a],[.35,brace],[.75,arch],[1.25,arch],[1.38,swing],[1.5,slam],[1.75,slam],[2.1,roar],[2.5,b]];
 const up=stream(0,0,1).tails,raised={face:[0,1,.2],right:AIM.right.map(v=>[v[0]+.6,-.1,v[2]*.5+.2]),left:AIM.left.map(v=>[v[0]-.6,-.1,v[2]*.5+.2])};
 return play(m,2.5,body,{sizes:change(m,3,.55,1.45,.75),breathe:(d,t)=>t>.8&&t<1.25?push(d,{head:[S(t*40)*3,S(t*33)*5,0],chest:[S(t*36)*2,0,0]}):d,
  hair:[[0,a.tails],[.35,slack(a.tails)],[.75,raised],[1.25,raised],[1.55,up],[2.1,AIM],[2.5,b.tails]]})}

// ---------------------------------------------------------------- death
/** 3 s. Struck, she reels; the growth lets go of her; she draws herself up as herself, sets the scythe upright as she
 * did when she arrived, goes down on one knee behind it and bows her head. She stays so. */
function death(m){const a=IDLE[3](0),knight=IDLE[0](0),oath={...knight,...KNEEL,wing:[0,0,0],scythe:{at:[10,21.3,-7],up:[.02,1,.03],blade:[.96,0,.28]},hands:{right:holds(3,[1,-.6,.3]),left:free(-.5,19,-6,.5,[-1,-.5,.2])}};
 const struck=push(a,{hips:[0,-1,2.5],chest:[16,8,-6],waist:[8,4,0],head:[18,-12,12]});
 const reel={...between(a,knight,.45),wing:[-6,0,-10],hips:[0,-6,1],chest:[-14,0,4],head:[-16,0,-8],scythe:{at:[11,21,-3],up:[.1,1,0],blade:[.95,0,.35]},
  feet:{right:foot(3.5,0,4,[.4,0,-1]),left:foot(-3,0,-3,[-.4,0,-1])},hands:{right:holds(6,[1,-.4,.4]),left:free(-9,21,-6,.5,[-1,-.3,.4])}};
 // herself again: she lifts her face
 const self={...knight,wing:[0,0,0],hips:[0,-.3,0],hipsR:[0,-4,0],waist:[2,0,0],chest:[5,2,0],head:[12,0,0],
  scythe:{at:[10,21.3,-5],up:[.02,1,0],blade:[.95,0,.35]},hands:{right:holds(7,[1,-.4,.5]),left:free(-2,31,-5,.3,[-1,-.6,.1])}};
 const going={...between(self,oath,.55),head:[-8,0,0]};
 const rest={...oath,head:[-27,-3,3],chest:[-13,2,0],waist:[-9,0,0],hips:[0,-10.6,3]};
 const body=[[0,a],[.2,struck],[.55,reel],[.7,reel],[1.2,self],[1.5,self],[1.85,going],[2.15,oath],[2.45,rest],[3,rest]];
 const hung=hang(STILL).tails;
 return play(m,3,body,{sizes:release(m,.3,1.1),hair:[[0,a.tails],[.45,slack(a.tails)],[1.25,knight.tails],[1.6,knight.tails],[2.3,hung],[3,hung]],
  coat:[[0,a.cloth],[1.2,knight.cloth],[3,knight.cloth]]})}

export function story(m){const A=m.anims;A.arrival=arrival(m);A.death=death(m);A.change_0_1=first(m);A.change_1_2=second(m);A.change_2_3=third(m);
 for(const s of[0,1,2,3]){A['hurt_'+s]=hurt(m,s);A['weak_'+s]=weak(m,s)}}
/** What a picture of one of these shows: [stage, stage she comes from]. */
export const stages=name=>{const c=name.match(/^change_(\d)_(\d)/);return c?[+c[2],+c[1]]:name=='death'?[3,3]:name=='arrival'?[0,0]:[+name.at(-1),+name.at(-1)]};
