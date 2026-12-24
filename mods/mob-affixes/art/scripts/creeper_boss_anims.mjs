// Animations of the two creeper bosses (#30). Every move strikes at the second the server says. The jaws are
// never keyed. Each frame the body is posed first, then the legs are solved to stay under it: the hips follow
// the torso, and the soles go exactly where the frame puts them, so no foot slides or leaves its shoulder.
const LEGS=['leg_front_right','leg_back_left','leg_front_left','leg_back_right'];
const FRONT=l=>l.includes('front');
import{ease,track,tremble,rig,bake,flicker}from'./boss_kit.mjs';
/** Blocks per second the walks were made for, Netherite and Nether Star. */
export const SPEEDS=[1.8,1.8];
/** A heavy stalk: one leg at a time, three always down, and the left fore leg dragged. */
function walk(m,legs,star){
 const len=[1.3,1.9][star],duty=.73,v=SPEEDS[star]*16,stride=v*duty*len,lift=[7,14][star],crouch=[4,6][star];
 const offs={leg_back_left:0,leg_front_left:.23,leg_back_right:.5,leg_front_right:.73};
 const walk=bake(m,legs,len,'loop',t=>{const u=t/len,feet={};let roll=0,dip=0,sway=0;
  for(const l of LEGS){const w=((u-offs[l])%1+1)%1,z0=FRONT(l)?[5,5][star]:-2,drag=l=='leg_front_left';
   // swing first, then on the ground, moving back at exactly the walk's speed
   const swing=1-duty;
   if(w<swing){const s=w/swing,along=drag?(s<.55?s*.45/.55:.45+(s-.55)/.45*.55):s;
    const up=Math.sin(Math.PI*s)**(drag?2:1)*lift*(drag?.45:1);feet[l]=[up,z0+stride/2-stride*ease(along)];
    roll+=(l.endsWith('right')?-1:1)*Math.sin(Math.PI*s)*(FRONT(l)?1:.6);
    // and the weight goes over to the other side while a foot is in the air
    sway+=(l.endsWith('right')?-1:1)*Math.sin(Math.PI*s)*(FRONT(l)?1:.7);}
   else feet[l]=[0,z0-stride/2+v*(w-swing)*len];
   // the weight comes down with a jolt as a foot lands
   const since=((w-swing)%1+1)%1*len;const hold=[.22,.4][star];if(since<hold)dip=Math.max(dip,(since<.08?since/.08:1-(since-.08)/(hold-.08))*(FRONT(l)?1:.7));}
  const wave=Math.sin(u*4*Math.PI);
  return{body:{p:[sway*[1.5,5][star],-crouch-dip*[2.5,6][star],0],r:[0,0,roll*[2.2,3][star]]},
   torso:{r:[-dip*[2.5,3][star],wave*[2,4][star],roll*[1.2,2][star]]},
   // the head stays level while everything behind it heaves
   neck:{r:[dip*[2,1.5][star],-wave*2,-roll*[3,2][star]]},head:{r:[0,0,-roll*.6]},
   core:1+Math.max(0,wave)*.05,feet}});
 walk.steps=LEGS.map(l=>+(((offs[l]+1-duty)%1)*len).toFixed(4)).sort((a,b)=>a-b);
 return walk;
}
/** Gone cold: down on its joints, the head hanging, hauling itself along a leg at a time with its sides heaving. */
function crawl(m,legs,s){
 const len=[2.4,3.2][s],offs={leg_back_left:0,leg_front_left:.25,leg_back_right:.5,leg_front_right:.75},stride=[9,15][s],drop=[9,14][s];
 return bake(m,legs,len,'loop',t=>{const u=t/len,feet={};let sway=0;
  for(const l of LEGS){const w=((u-offs[l])%1+1)%1,z0=FRONT(l)?[2,3][s]:0;
   if(w<.25){const k=w/.25;feet[l]=[Math.sin(Math.PI*k)*[2,3.5][s],z0+stride/2-stride*ease(k)];sway+=(l.endsWith('right')?-1:1)*Math.sin(Math.PI*k)}
   else feet[l]=[0,z0-stride/2+stride*(w-.25)/.75]}
  const gasp=Math.sin(u*4*Math.PI);
  return{body:{p:[sway*[1,2.5][s],-drop+gasp,0],r:[0,0,sway*2]},torso:{r:[-[7,3][s]+gasp*1.5,sway*3,sway*2]},neck:{r:[-6,sway*5,-sway*3]},head:{r:[0,0,[9,6][s]]},core:.6+gasp*.04,feet}});
}
/** Long stillness. Only the fire behind the bars moves, until the head swings, all at once. */
function idle(m,legs,star){
 const len=[6,8][star],at=len*.62;
 const swing=track([at,0],[at+.14,1],[at+1.3,1],[len-.2,0]),jerk=track([at,0],[at+.1,1],[at+.3,-.3],[at+.6,0]),slump=track([0,0],[at-1.2,1],[at,1],[at+.2,0]);
 return bake(m,legs,len,'loop',t=>{const beat=Math.max(0,Math.sin(t/len*[4,5][star]*2*Math.PI))**6;
  return{body:{p:[0,-slump(t)*[1,1.5][star],0]},torso:{r:[jerk(t)*-2.5-slump(t),0,jerk(t)*2]},
   neck:{r:[swing(t)*[3,2][star],swing(t)*[26,17][star],0]},head:{r:[0,swing(t)*6,swing(t)*[-12,-8][star]]},core:1+beat*.1+jerk(t)*.06}});
}
export function animate(m,star){
 const legs=rig(m,LEGS),s=+star,far=[1,1.5][s],dip=[1,.35][s];
 const A=m.anims={idle:idle(m,legs,s),walk:walk(m,legs,s)};
 const feet=f=>Object.fromEntries(LEGS.map(l=>[l,f(FRONT(l),l.endsWith('right')?1:-1)]));
 // the great blast: it sinks, fills and shakes, heaves up, and comes down on it at 2.0
 {const y=track([0,0],[.4,-6],[1.6,-8],[1.9,-1],[2,-11],[2.35,-10],[3,0]),x=track([0,0],[.4,-5],[1.6,6],[1.9,14],[2,-10*dip],[2.35,-8*dip],[3,0]),
   n=track([0,0],[.4,-6],[1.5,4],[1.9,18],[2,-3],[2.35,2],[3,0]),c=track([0,1],[1,1.08],[1.9,1.18],[2,1.22],[2.3,.85],[3,1]);
  A.cataclysm=bake(m,legs,3,'once',t=>{const q=tremble(t,.5,1.85);return{body:{p:[q*.8*far,y(t)*far,0]},torso:{r:[x(t)+q*1.5,0,q*3]},
   neck:{r:[n(t),q*4,0]},head:{r:[n(t)*.4,0,-q*4]},core:c(t)}})}
 // the pulses that follow when it is enraged
 {const y=track([0,0],[.4,-6],[1.3,-6],[1.42,-2],[1.5,-10],[1.8,0]),x=track([0,0],[.3,-4],[1.35,10],[1.5,-7*dip],[1.8,0]),c=track([0,.9],[1.3,1.15],[1.5,1.2],[1.8,1]);
  A.pulse=bake(m,legs,1.8,'once',t=>{const q=tremble(t,.3,1.4);return{body:{p:[0,y(t)*far,0]},torso:{r:[x(t),0,q*3]},neck:{r:[x(t)*.6,q*4,0]},core:c(t)}})}
 // draws in air with its head drawn back, then pushes the jaw out low and sweeps it, the fire pouring from 1.5
 {const y=track([0,0],[.5,-3],[1.3,-2],[1.5,-7],[3.5,-7],[4.3,0]),z=track([0,0],[.5,3],[1.3,6],[1.5,-6],[3.5,-6],[4.3,0]),
   x=track([0,0],[.5,7],[1.3,12],[1.5,-7*dip],[3.5,-7*dip],[4.3,0]),n=track([0,0],[.5,10],[1.3,22],[1.5,-4],[3.5,-4],[3.8,6],[4.3,0]),
   out=track([0,0],[1.3,3],[1.5,-6],[3.5,-6],[4.3,0]),sweep=track([1.5,0],[1.8,1],[3.2,1],[3.5,0]),c=track([0,1],[1,1.12],[1.5,1.22],[3.5,1.12],[3.8,.9],[4.3,1]);
  A.magma_breath=bake(m,legs,4.3,'once',t=>{const q=tremble(t,1.5,3.5,8)*(t<3.5?1:0),w=Math.sin((t-1.7)*Math.PI/.9)*sweep(t);
   return{body:{p:[0,y(t)*far,z(t)*far]},torso:{r:[x(t),w*[5,4][s],q*1.2]},neck:{r:[n(t),w*[16,11][s],0],p:[0,0,out(t)*far]},head:{r:[q,w*6,q*1.5]},core:c(t)}})}
 // rears up on its hind legs and stamps the ground open at 1.5
 {const up=track([0,0],[.3,0],[.9,.75],[1.35,1],[1.42,1],[1.5,0]),x=track([0,0],[.2,-4],[.9,14],[1.4,19],[1.5,-7*dip],[1.75,-6*dip],[2.5,0]),
   y=track([0,0],[.2,-5],[.9,0],[1.4,2],[1.5,-10],[1.75,-9],[2.5,0]),n=track([0,0],[.9,8],[1.4,14],[1.5,-5],[1.75,3],[2.5,0]),c=track([0,1],[1.4,1.2],[1.5,1.22],[1.8,1.05],[2.5,1]),
   spread=track([0,0],[1.4,0],[1.5,1],[2,1],[2.5,0]),landed=track([1.5,0],[1.56,1],[1.9,0]);
  A.fissure=bake(m,legs,2.5,'once',t=>{const q=tremble(t,.7,1.4);return{body:{p:[0,y(t)*far,up(t)*4*far]},torso:{r:[x(t)+q,0,q*2.5+landed(t)*tremble(t,1.5,1.9,13)*2]},
   neck:{r:[n(t),q*3,0]},head:{r:[n(t)*.3,0,0]},core:c(t),
   // the fore feet come up unevenly and land wider and further out than they stood
   feet:feet((front,side)=>front?[up(t)*(side>0?22:18)*far,(up(t)*2-spread(t)*5)*far]:[0,0])}})}
 A.hurt=bake(m,legs,.4,'once',t=>{const k=track([0,0],[.1,1],[.4,0])(t);return{torso:{r:[k*[5,3][s],0,k*[5,3][s]]},neck:{r:[k*4,-k*9,0]},head:{r:[0,0,k*7]},core:1-k*.15}});
 // the fire flares once and goes out, and the weight comes down on the legs. Over before the body is gone
 {const y=track([0,0],[.15,2],[.65,-13],[.9,-12]),x=track([0,0],[.15,9],[.65,-9*dip],[.9,-8*dip]),z=track([0,0],[.3,0],[.75,11],[.9,9]),c=track([0,1],[.15,1.25],[.5,.8],[.9,.5]);
  A.death=bake(m,legs,.9,'hold',t=>({body:{p:[0,y(t)*far,0]},torso:{r:[x(t),0,z(t)*[1,.6][s]]},neck:{r:[x(t)*.5,0,-z(t)]},head:{r:[0,0,-z(t)]},core:c(t),
   feet:feet((front,side)=>front&&side<0?[0,-6*far*Math.min(1,t/.6)]:[0,0])}))}
 // gathers low and shaking, and throws itself: fore legs out ahead, hind legs trailing, and it lands with all its weight
 {const y=track([0,0],[.5,-15],[1.4,-19],[1.5,1],[1.85,5],[2.15,-14],[2.5,0]),back=track([0,0],[.6,8],[1.4,11],[1.55,-10],[2.15,-12],[2.5,0]),x=track([0,0],[.5,10],[1.4,13],[1.5,-6*dip],[1.9,4],[2.15,-9*dip],[2.5,0]),
   n=track([0,0],[.5,-8],[1.4,-12],[1.5,4],[2,8],[2.15,-4],[2.5,0]),air=track([1.45,0],[1.6,1],[1.95,.8],[2.12,0]),c=track([0,1],[1.4,1.18],[1.5,1.2],[2.2,.95],[2.5,1]);
  A.lunge=bake(m,legs,2.5,'once',t=>{const q=tremble(t,.5,1.45);return{body:{p:[q*.7*far,y(t)*far,back(t)*far]},torso:{r:[x(t)+q,0,q*3]},neck:{r:[n(t),q*4,0]},core:c(t),
   feet:feet((front,side)=>[air(t)*(front?24:14)*far,air(t)*(front?-20:16)*far])}})}
 // the head goes back and throws three clots, one jerk each
 {const x=track([0,0],[.3,6],[.9,14],[1,-7*dip],[1.1,7],[1.2,-7*dip],[1.3,7],[1.4,-7*dip],[1.8,0]),n=track([0,0],[.3,8],[.9,20],[1,-6],[1.1,10],[1.2,-6],[1.3,10],[1.4,-6],[1.8,0]),
   z=track([0,0],[.9,4],[1,-3],[1.1,1],[1.2,-3],[1.3,1],[1.4,-3],[1.8,0]),side=track([1,0],[1.2,1],[1.4,-1],[1.6,0]),c=track([0,1],[.9,1.18],[1,1.05],[1.1,1.15],[1.2,1.02],[1.3,1.12],[1.4,.95],[1.8,1]);
  A.ember_spit=bake(m,legs,1.8,'once',t=>({body:{p:[0,-2*far,z(t)*far]},torso:{r:[x(t)*.6,0,0]},neck:{r:[n(t),side(t)*[14,10][s],0]},head:{r:[n(t)*.3,0,0]},core:c(t)}))}
 // the head is drawn well back and up, the front of the body rearing under it, and then comes down and forward
 {const z=track([0,0],[.35,13],[.5,-17],[.6,-16],[.95,0]),x=track([0,0],[.35,22],[.42,20],[.5,-13*dip],[.6,-12*dip],[.95,0]),n=track([0,0],[.35,30],[.42,28],[.5,-10],[.6,-9],[.95,0]),y=track([0,0],[.35,4],[.5,-9],[.6,-8],[.95,0]),u=track([0,0],[.35,9],[.42,8],[.5,0]),f=track([0,0],[.35,-30],[.42,-28],[.5,-3],[.6,-2],[.95,0]);
  A.headbutt=bake(m,legs,.95,'once',t=>({body:{p:[0,y(t)*far,z(t)*far]},torso:{r:[x(t),0,0]},neck:{r:[n(t),0,0],p:[0,u(t)*far,Math.min(0,z(t))*.5*far]},head:{r:[f(t),0,0]}}))}
 // the fire takes it: it curls down over it, shaking, then rears with its head up and everything flaring
 {const y=track([0,0],[.85,-9],[1,2],[1.5,1],[1.8,0]),x=track([0,0],[.85,-9*dip],[1,18],[1.5,16],[1.8,0]),n=track([0,0],[.85,0],[1,24],[1.5,22],[1.8,0]),
   up=track([.85,0],[1,1],[1.45,.9],[1.65,0]),c=track([0,1],[.85,.9],[1,1.28],[1.5,1.2],[1.8,1]);
  A.enrage=bake(m,legs,1.8,'once',t=>{const q=tremble(t,.3,.95),roar=tremble(t,1,1.6,9);return{body:{p:[(q+roar)*far,y(t)*far,0]},torso:{r:[x(t)+q*2,0,(q+roar)*3]},
   neck:{r:[n(t),roar*9,0]},head:{r:[0,0,roar*7]},core:c(t)*(1+roar*.04),feet:feet((front,side)=>front&&side>0?[up(t)*14*far,up(t)*-4*far]:[0,0])}})}
 // it catches: from the cold heap, drawing the flame in, then up all at once at 1.25
 {const y=track([0,-9],[1.1,-12],[1.25,3],[1.5,1],[2,0]),x=track([0,-10*dip],[1.1,-10*dip],[1.25,15],[1.5,12],[2,0]),n=track([0,-4],[1.1,-6],[1.25,20],[1.5,16],[2,0]),
   c=track([0,.55],[1.1,.95],[1.25,1.3],[1.5,1.1],[2,1]);
  A.relight=bake(m,legs,2,'once',t=>{const q=tremble(t,.2,1.2),roar=tremble(t,1.25,1.7,9);return{body:{p:[q*far,y(t)*far,0]},torso:{r:[x(t)+q*1.5,0,(q+roar)*3]},neck:{r:[n(t),q*5,0]},core:c(t)}})}
 A.burnout=crawl(m,legs,s);
 // its arrival: a cold heap with its head on the ground, the fire catching, then up one corner at a time and a
 // last heave with everything alight
 {const y=track([0,-20],[.5,-20],[1.2,-12],[1.7,-3],[2,3],[2.5,0]),x=track([0,-12*dip],[.6,-10*dip],[1.3,-4],[1.9,13],[2.15,12],[2.5,0]),n=track([0,-14],[.9,-12],[1.5,-2],[2,20],[2.2,18],[2.5,0]),
   roll=track([0,7],[.9,-8],[1.4,6],[1.9,0],[2.5,0]),c=track([0,.2],[.5,.4],[1.2,.9],[2,1.3],[2.5,1]);
  A.spawn=bake(m,legs,2.5,'once',t=>{const q=tremble(t,.4,1.6),roar=tremble(t,1.9,2.3,9);return{body:{p:[q*.6*far,y(t)*far,0],r:[0,0,roll(t)*.5]},torso:{r:[x(t)+q,0,roll(t)+(q+roar)*2]},
   neck:{r:[n(t),roar*8,0]},head:{r:[0,0,-roll(t)]},core:c(t)}})}
 flicker(m);
 // plays on top, stretched to the real fuse. Only sizes, so that the move under it keeps its own shape
 A.swell={length:1.5,loop:'hold',keys:{torso:{s:[[0,1],[.5,1.015],[.65,1.005],[1,1.035],[1.15,1.025],[1.5,[1.07,1.05][s]]]}}};
}
