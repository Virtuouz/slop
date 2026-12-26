// How Celophane leaves the ground for the sky between her forms, and comes back (#404). Rough: the poses and moments are
// set, the polish comes later. Seconds, for the fight:
//  rise          4    she gathers (to .9), lets go of the ground at LIFTS and is out of sight at GONE
//  descend       4    out of the sky, one knee and one hand first; she stands in the air at STANDS and is at rest at the end
//  false_death   6.4  her farewell and her death in one: she is gone at DIES, which is when she should seem beaten
import{lerp,ease,frame}from'./celophane_lib.mjs';
import{path}from'./celophane_lightning.mjs';
const S=(t,a,b)=>ease((t-a)/(b-a));
export const RISE=4,LIFTS=1.2,GONE=3.4,DESCEND=4,STANDS=2.9,FALSE_DEATH=6.4,DIES=5.9;
/** How far up the sky is, in concept units: 48 blocks. */
const SKY=256;
const P={
 // drawn in: both hands to her heart
 heart:{arm:[.2,-.9,-.38],fore:[-.72,.42,-.55],hand:[-.66,.7,-.26],palm:[-.2,-.1,1],curl:.3,first:.24,spread:.25,lift:.4},
 // let go, the arms trail below her as she goes up
 trail:{arm:[.5,-.86,.06],fore:[.4,-.9,.12],hand:[.3,-.95,.05],palm:[-.8,0,-.6],curl:.2,first:.12,spread:.5,lift:-.2},
 // coming down: held up beside her by the air
 borne:{arm:[.86,.42,-.2],fore:[.62,.74,-.24],hand:[.5,.84,-.1],palm:[-.4,.3,-.86],curl:.18,first:.1,spread:.8,lift:1.1},
 open:{arm:[.88,-.3,-.36],fore:[.72,-.1,-.68],hand:[.8,.02,-.6],palm:[-.2,.95,-.2],curl:.2,first:.08,spread:.8,lift:.7}};

export function passageClips({m,ARM,kit:{STAND,arm,put,strands},R,mv_,sc,clip,flare,still,apart}){
 const SIDES=[[-1,'left'],[1,'right']],RINGS=['ring1','ring2','ring3'];
 const add_=(now,w,up,skirt)=>{if(!w)return;const f={};flare(f,Math.abs(w),up,skirt);for(const[b,{r}]of Object.entries(f))R(now,b,r.map(v=>v*Math.sign(w)))};
 const swing=(now,v)=>{for(const{b,i,hair}of strands)R(now,b,[(hair?5:3)*(1+i)*v,0,0])};
 // up. Hands to her heart, a breath down, and then the ground lets go of her
 const height=t=>t<LIFTS?-7*S(t,.2,LIFTS):-7+(SKY+7)*Math.min(1,(t-LIFTS)/(GONE-LIFTS))**2.4;
 const up={};for(const[,n]of SIDES)up[n]=arm(n,[[0,'home'],[n=='left'?.2:.1,'home',0],[1,P.heart],[1.35,P.heart,0],[2.1,P.trail,0],[RISE,P.trail]]);
 const rise=clip(m,RISE,'hold',t=>{const now=structuredClone(STAND),k=S(t,LIFTS,2.3),g=S(t,.1,1)*(1-k);
  mv_(now,'float',[0,height(t),0]);R(now,'torso',[-7*g+7*k,0,0]);R(now,'neck',[-6*g+9*k,0,0]);R(now,'head',[-9*g+16*k,0,0]);
  for(const[s,n]of SIDES)put(now,s,n,up[n](t),up[n](t-.14));
  swing(now,-.8*k);RINGS.forEach((r,i)=>{sc(now,r+'_tilt',1-.3*S(t,.3+i*.1,1.2)*(1-k));R(now,r,[0,0,(i==1?-1:1)*200*S(t,.3,GONE)])});
  return now},30);
 // down. What hangs from her streams up and settles last
 const fall=t=>SKY*(1-Math.min(1,t/STANDS))**2.6-5*S(t,2.2,STANDS)*(1-S(t,STANDS,DESCEND));
 const down={};for(const[,n]of SIDES)down[n]=arm(n,[[0,P.borne],[.1,P.borne,0],[1.3,P.borne],[2.5,P.open],[3.3,'fall'],[DESCEND-.1,'home',0],[DESCEND,'home']]);
 const descend=clip(m,DESCEND,'hold',t=>{const now=structuredClone(STAND),k=1-S(t,1.7,3.2);
  mv_(now,'float',[0,fall(t),0]);R(now,'torso',[-5*k,0,0]);R(now,'neck',[-7*k,0,0]);R(now,'head',[-11*k,0,0]);
  for(const[s,n]of SIDES)put(now,s,n,down[n](t),down[n](t-.14));
  add_(now,.8*(1-S(t,1.9,3.7)),.6,-.5);
  RINGS.forEach((r,i)=>{sc(now,r,S(t,1.6+i*.25,2.8+i*.25));R(now,r,[0,0,(i==1?-1:1)*240*(1-S(t,1.6,DESCEND))])});
  return now},30);
 // the end that isn't one: exactly what a real one would be, so that nobody doubts it
 const false_death=clip(m,FALSE_DEATH,'hold',t=>t<5?still(t):apart(Math.min(.9,t-5)),30);
 return{rise,descend,false_death}}
