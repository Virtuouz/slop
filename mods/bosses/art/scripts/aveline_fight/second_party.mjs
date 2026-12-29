// Two wills against several. In the first move she fights the one before her and her claw another
// behind her back; in the second the hook gathers whoever it catches on one spot, and the claw
// brings the blade down there. Ticks, model units, she faces -Z.
import {ease} from '../aveline_anims.mjs';
import {curve,ramp,window,add,mix,unit,rad} from './math.mjs';
import {steps,turn} from './actor.mjs';
import {slit,chips} from './floor.mjs';
import {moved,passing,flat} from './second_ways.mjs';
import {talons,lit,crack} from './second_moves.mjs';
import * as phrase from './second_phrase.mjs';
import * as split from './second_split.mjs';

const foot=(at,pole)=>({at,pole}),claws=phrase.claws;
// ------------------------------------------------------------------ two minds
// She has the one before her, with one hand and a trained cut. The claw has let go of the shaft
// and stretches out behind her back, open, at somebody else. While her blade still runs out it goes
// for them, and she has to come along.
const CUT=[12,18],REACHED=29.6,FREED=54;
/** `other` is where the one behind her stands. */
function minds(other=[6,46]){
 let yaw=Math.atan2(-other[0],-other[1])/rad;if(yaw<30)yaw+=360;
 const out=Math.max(26,Math.hypot(...other)),at=[-Math.sin(yaw*rad)*out,-Math.cos(yaw*rad)*out];
 const own=turn([claws[0],0,claws[1]],yaw),F=[at[0]-own[0],at[1]-own[2],yaw],A=[0,9,0];
 const first=curve([[0,38],[5,41.6],[11,46.4],[12,46.9],[14,48.8],[15.6,50.2],[18,52.4],[22,56],[30,58]]);
 const second=curve([[16,66],[24,70],[26.6,71.1],[28,71.9],[REACHED,73.4],[32,75.6],[35,78],[38,76.2],[42,78.4],[45,76],[49,78.2],[51.5,76.6],[54,79.6],[60,86],[66,90]]);
 const end=(x,z)=>{const p=flat(F,[x,z]);return [p[0],0,p[1]]},half=(p,q,k)=>mix(p,q,k);
 const R=[[4.4,0,3],[6,0,-18],end(6,-27),end(5.4,-14)],L=[[-3.8,0,-3.5],[-5,0,-11],end(-6,-41),end(-3.8,-18.5)];
 const right=steps([{at:0,to:R[0]},{at:14.6,for:2.6,to:R[1],up:4},{at:24.4,for:2.8,to:half(R[1],R[2],.62),up:5},{at:28.8,for:2.2,to:R[2],up:3},{at:59,for:3,to:R[3],up:3}]);
 const left=steps([{at:0,to:L[0]},{at:5.6,for:2.4,to:L[1],up:3},{at:21.8,for:2.8,to:half(L[1],L[2],.4),up:4},{at:27,for:2.6,to:L[2],up:5},{at:63,for:3,to:L[3],up:3}]);
 // The open claw, from her: behind her and away, its fingers towards whom it wants.
 const behind=curve([[0,-9,17,-4],[3.4,-14,26,0],[7,-17,31,9],[12,-16,33,12],[16,-17,36,12],[19,-15,43,8],[22,-13,48,3]]);
 const tell=t=>{
  const a=moved(A,phrase.tell(first(t)[0])),b=moved(F,phrase.tell(second(t)[0])),k=ease(ramp(t,18.4,28.2)),T=passing(a,b,k,ease(ramp(t,19,28.6)));
  const arch=window(t,17,20.6,24.4,27.6),want=window(t,2,6,19,24),shiver=window(t,6,9,17,19),pull=window(t,35,37,38.6,40)+window(t,42.6,44,45.4,47)+window(t,49.4,51,52,53.6);
  T.hipsR=add(T.hipsR,[15*arch,0,0]);T.waist=add(T.waist,[13*arch,8*arch,0]);T.chest=add(T.chest,[11*arch+.9*pull*Math.sin(t*8.3),10*arch+9*want*(1-k),0]);T.root[1]+=3*arch+2.4*pull;
  const p=behind(t),yawNow=T.root[3],dir=turn(unit([at[0]-T.root[0],14,at[1]-T.root[2]]),-yawNow);
  const l=T.hands.left;
  if(want>0){
   const w=want;
   l.at=mix(l.at,[p[0]+.8*shiver*Math.sin(t*8.1),p[1]+.8*shiver*Math.cos(t*6.7),p[2]],w);l.dir=unit(mix(l.dir,dir,w*.9));l.open=l.open+(.95-l.open)*w;l.hold*=1-w;l.pole=mix(l.pole,[-1,.1,-.2],w);
   l.there*=1-w}
  // What the claw holds pulls her along.
  T.leash=window(t,REACHED,REACHED+1.4,53,55);
  if(t>REACHED&&t<54){const S=moved(F,phrase.tell(74.6)).hands.left;l.room=mix(l.room,S.room,ramp(t,REACHED,REACHED+1.2)*(1-ramp(t,52.6,54)));l.there=1;l.hold=0}
  T.feet={right:foot(right(t),[.4,0,-1]),left:foot(left(t),[-.4,0,-1])};
  return T};
 const ticks=66;
 return {ticks,tell,girth:62,starts:[12.2],
  light:lit([[12.2,0],[13.2,.2],[14.8,.46],[16.6,.44],[18.4,.2],[21,0]],[[2,0],[6,.6],[11,1],[18,1],[22,.4],[28,.2],[44,.12],[ticks,0]],t=>Math.max(.5*window(t,16.8,17.4,18.4,19),window(t,29.3,29.7,30.6,32))),
  limbs:talons([[3,0],[7,.8],[12,1],[32,1],[36,.4],[50,.3],[56,0]],[[25.6,0],[27,.12],[28.4,.32],[29.6,.24],[32,0]],[25.6]),
  breaks:[crack(REACHED,37,.5,at)],foot:t=>t>29&&t<54?at:null,
  scratches:[[REACHED,yaw]],stones:[...chips(10,at,REACHED,2.2,2.2,77),...chips(6,at,53,1.7,1.8,19)],
  hits:[{name:'cut',blow:[CUT[0]+.2,18]},{name:'claw',blow:[26.6,REACHED+.3],by:'claw'}]}}
/** The same as two blows, each for somebody of its own: first she, then, turned about, her claw. */
const both=minds([0,46]),AFTER=18.4,about=[0,0,180];
const cut={...both,hits:both.hits.slice(0,1),breaks:[],scratches:[],stones:[]};
const round=([x,z])=>flat(about,[x,z]);
const claw={...both,tell:t=>moved(about,both.tell(t)),hits:both.hits.slice(1),
 breaks:both.breaks.map(b=>({...b,foot:round(b.foot)})),foot:t=>{const f=both.foot(t);return f&&round(f)},scratches:[[REACHED,360]],
 stones:both.stones.map(([x,z,when,r,up,b,size])=>[...round([x,z]),when,-r,up,-b,size])};

// ------------------------------------------------------------------ harvest
// Both hands take the shaft to its end. She turns away from them, far, and the hook comes round
// behind her and along her whole side to the front, a hand over the floor. Whoever hangs in it
// lies before her at the end. Then the claw has it over her head, and it falls on that spot.
const SWEEP=[15,24.6],FALLS=39,BLOW=FALLS+3.9;
const q=curve([[0,1],[5,6],[11,10],[15,11.6],[17.4,13.2],[20,15],[22.4,16.6],[24.6,18.3],[27,18.9],[30,19]]);
const away=curve([[0,0],[5,-22],[11,-62],[14.4,-70],[17,-52],[20,-24],[22.6,-6],[25,0],[60,0]]);
const s=t=>t-FALLS+24.5;
// Out of the floor, over her right side and back behind her, where the next move takes it up.
const OUT=FALLS+33,bitten=split.scythe(s(OUT)),home=curve([[OUT,...bitten.at,...bitten.up,...bitten.blade],[OUT+2.6,5,27,-22, .2,.3,-.93, .1,-.94,-.3],[OUT+5.4,10,25,-14, .97,.1,-.2, -.05,-.8,-.6],[OUT+8,9.4,20,-6-10, .8,-.24,.55, .5,-.5,-.7],[OUT+11,8,19,-15.5, .3,-.34,.89, .95,-.05,-.3],[OUT+14,8,19,-15.5, .3,-.34,.89, .95,-.05,-.3]]);
const up=curve([[24.6,7,17.5,-28.6, 0,-.41,-.91, -1,0,0],[26.4,5,20,-26, .06,.02,-1, -.85,.5,0],[28.6,3,29,-22, .05,.62,-.78, -.45,.7,.5],[31,2.6,39,-13, 0,.99,-.12, -.1,.2,-.98],[33.6,2.4,44.6,-4, 0,.8,.6, 0,.6,-.8],[36.6,2.2,45.4,1, 0,.5,.86, 0,.86,-.5],[FALLS,2.2,45.4,2, 0,.45,.89, 0,.89,-.45]]);
const harvest=(()=>{
 const right=steps([{at:0,to:[4.4,0,3]},{at:7,for:2.8,to:[1,0,9],up:3},{at:14,for:2.6,to:[-4,0,8],up:2},{at:21.4,for:3.4,to:[7,0,-20],up:5},{at:32,for:3,to:[4.4,0,6],up:3},{at:FALLS+21.5,for:2.4,to:[5,0,2],up:2},{at:OUT+6,for:3,to:[4.4,0,-10],up:3}]);
 const left=steps([{at:0,to:[-3.8,0,-3.5]},{at:10.6,for:2.6,to:[4.6,0,-6],up:3},{at:19.4,for:2.6,to:[-4.4,0,-5],up:3},{at:FALLS+3.5,for:3,to:[-4,0,-23],up:7},{at:OUT+9.4,for:3,to:[-3.8,0,-16.5],up:2}]);
 const tell=t=>{
  const a=moved([0,0,away(t)[0]],phrase.tell(q(t)[0])),b=split.tell(Math.max(18,s(t)));
  const k=ramp(t,25.4,33.4),T=t>OUT?passing(split.tell(s(OUT)),moved([0,-13,0],phrase.tell(0)),ramp(t,OUT,OUT+9)):k<=0?a:k>=1?b:passing(a,b,k);
  if(t>OUT){const v=home(t);T.scythe={at:v.slice(0,3),up:unit(v.slice(3,6)),blade:unit(v.slice(6,9))};T.hands.left.hold=1-ramp(t,OUT+2,OUT+4.4)}
  if(t<25.4){T.hands.left.hold=Math.max(window(t,2.6,4.6,40,41),0);T.hands.left.grip=-10;T.hands.left.there=0;T.root[1]-=2*window(t,8,12,22,25)}
  if(t>24.6&&t<FALLS){const v=up(t);T.scythe={at:v.slice(0,3),up:unit(v.slice(3,6)),blade:unit(v.slice(6,9))};T.hands.left.hold=1;T.hands.left.grip=-10+16*ramp(t,27,33)}
  T.feet={right:foot(right(t),[.4,0,-1]),left:foot(left(t),[-.4,0,-1])};
  return T};
 const ticks=FALLS+47,at=[split.point[0],split.point[2]];
 return {ticks,tell,girth:62,starts:[14.6,FALLS+.5],
  light:lit([[14.6,0],[16.6,.24],[20,.46],[23,.44],[25,.16],[27,0],[FALLS+.5,0],[FALLS+1.7,.25],[FALLS+2.9,.42],[FALLS+4.1,.34],[FALLS+5.5,.14],[FALLS+7.5,0]],
   [[2,0],[7,.6],[12,1],[24,1],[28,.6],[33,.8],[37,1],[FALLS+6,1],[FALLS+10,.45],[FALLS+20,.2],[ticks,.1]],
   t=>Math.max(.45*window(t,16,17,23,25),window(t,FALLS+3.7,FALLS+4,FALLS+5,FALLS+6),.25*window(t,FALLS+11.5,FALLS+12.1,FALLS+12.7,FALLS+13.5),.25*window(t,FALLS+21.5,FALLS+22.1,FALLS+22.7,FALLS+23.5)),
   t=>.02+.98*ramp(t,FALLS+3,FALLS+4.2)*(1-ramp(t,FALLS+32,FALLS+35))),
  breaks:[crack(BLOW,BLOW+11,.6,at)],foot:t=>t>FALLS+1&&t<FALLS+34?at:null,
  sprays:[[17,24.4]],furrows:[slit(add(at,[0,9]),add(at,[0,-44]),BLOW,1.5,2.1,14)],stones:[...chips(12,at,BLOW,2.3,2.2,31),...chips(6,at,FALLS+34,1.6,1.8,7)],
  hits:[{name:'hook',blow:[...SWEEP]},{name:'blow',blow:[FALLS+.5,BLOW+.3]}]}})();
export const strokes={minds_cut:cut,minds_claw:claw,harvest};
export const TURNS=AFTER;
