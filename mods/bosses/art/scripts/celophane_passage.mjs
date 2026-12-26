// How Celophane leaves the ground for the sky between her forms, and comes back (#404). Seconds, for the fight:
//  rise          4    she gathers (to .9), lets go of the ground at LIFTS and is out of sight at GONE. Every form has it
//  descend       4    out of the sky; she stands in the air at STANDS and is at rest at the end
//  false_death   6.4  her farewell and her death in one: she is gone at DIES, which is when she should seem beaten
// The moments are the same for every form, the way is each one's own (rise and descend in celophane_styles.mjs).
import{ease}from'./celophane_lib.mjs';
const S=(t,a,b)=>ease((t-a)/(b-a));
export const RISE=4,LIFTS=1.2,GONE=3.4,DESCEND=4,STANDS=2.9,FALSE_DEATH=6.4,DIES=5.9;
/** How far up the sky is, in concept units: 48 blocks. */
const SKY=256;
/** Her first form: both hands to her heart, and as the ground lets go of her they trail below her. */
const FIRST={poses:{
 heart:{arm:[.2,-.9,-.38],fore:[-.72,.42,-.55],hand:[-.66,.7,-.26],palm:[-.2,-.1,1],curl:.3,first:.24,spread:.25,lift:.4},
 trail:{arm:[.5,-.86,.06],fore:[.4,-.9,.12],hand:[.3,-.95,.05],palm:[-.8,0,-.6],curl:.2,first:.12,spread:.5,lift:-.2},
 trailing:{arm:[.56,-.8,.14],fore:[.46,-.86,.2],hand:[.44,-.88,.16],palm:[-.8,.1,-.58],curl:.16,first:.08,spread:.6,lift:-.1}},
 arms:n=>[[0,'home'],[n=='left'?.2:.1,'home',0],[1,'heart'],[1.35,'heart'],[2.1,'trail'],[RISE,'trailing']],
 more(now,t,{R}){const k=S(t,LIFTS,2.3),g=S(t,.1,1)*(1-k);R(now,'torso',[-7*g+7*k,0,0]);R(now,'neck',[-6*g+9*k,0,0]);R(now,'head',[-9*g+16*k,0,0])}};

export function passageClips({m,kit:{STAND,POSE,arm,put,strands},R,mv_,sc,clip,flare,still,apart,style,RINGS,first}){
 const SIDES=[[-1,'left'],[1,'right']],has=b=>m.bones.some(q=>q.name==b);
 const add_=(now,w,up,skirt)=>{if(!w)return;const f={};flare(f,Math.abs(w),up,skirt);for(const[b,{r}]of Object.entries(f))R(now,b,r.map(v=>v*Math.sign(w)))};
 const swing=(now,v)=>{for(const{b,i,hair}of strands)R(now,b,[(hair?5:3)*(1+i)*v,0,0])};
 const ways=q=>Object.fromEntries(SIDES.map(([,n])=>[n,arm(n,q.arms(n).map(([t,p,r])=>[t,q.poses[p]??(p=='home'?p:POSE[p]),r]))]));
 const hands=(now,w,t)=>{for(const[s,n]of SIDES)put(now,s,n,w[n](t),w[n](t-.14))};
 // up: a breath down, and then the ground lets go of her
 const height=t=>t<LIFTS?-7*S(t,.2,LIFTS):-7+(SKY+7)*Math.min(1,(t-LIFTS)/(GONE-LIFTS))**2.4;
 const go=style?.rise??FIRST,up=ways(go);
 const rise=clip(m,RISE,'hold',t=>{const now=structuredClone(STAND),k=S(t,LIFTS,2.3);
  mv_(now,'float',[0,height(t),0]);hands(now,up,t);go.more(now,t,{R,S});swing(now,-.8*k);
  // the ruin stays behind, and sinks into the ground
  for(const b of['spire','shard1','shard2'])if(has(b))mv_(now,b,[0,-72*S(t,.7,2.2),0]);
  RINGS.forEach((r,i)=>{sc(now,r+'_tilt',1-.3*S(t,.3+i*.1,1.2)*(1-k));R(now,r,[0,0,(i==1?-1:1)*200*S(t,.3,GONE)])});
  return now},30);
 if(first)return{rise};
 // down. What hangs from her streams up and settles last
 const fall=t=>SKY*(1-Math.min(1,t/STANDS))**2.6-5*S(t,2.2,STANDS)*(1-S(t,STANDS,DESCEND));
 const down=ways(style.descend);
 const descend=clip(m,DESCEND,'hold',t=>{const now=structuredClone(STAND),k=1-S(t,1.7,3.2);
  mv_(now,'float',[0,fall(t),0]);R(now,'torso',[-5*k,0,0]);R(now,'neck',[-7*k,0,0]);R(now,'head',[-8*k,0,0]);
  hands(now,down,t);style.descend.more(now,t,{R,S});add_(now,.8*(1-S(t,1.9,3.7)),.6,-.5);
  RINGS.forEach((r,i)=>{sc(now,r,S(t,1.6+i*.2,2.8+i*.2));R(now,r,[0,0,(i==1?-1:1)*240*(1-S(t,1.6,DESCEND))])});
  return now},30);
 // the end that isn't one: exactly what a real one would be, so that nobody doubts it
 const false_death=clip(m,FALSE_DEATH,'hold',t=>t<5?still(t):apart(Math.min(.9,t-5)),30);
 return{rise,descend,false_death}}
