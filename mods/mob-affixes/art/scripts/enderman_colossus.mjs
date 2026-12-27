// How the Rift Colossus moves (#288). The air is heavy cloth to it. It takes hold, hauls with back and hips, and the air
// gives way late, all at once, so that its own weight throws it. Its hands are its front feet: whatever one of them
// does, the rest of the body pays for it.
import{body,ease,swell,add}from'./enderman_body.mjs';

/** When each move strikes, in seconds. The server has the same times: see VoidHeraldMoves. */
export const strikes={swipe:.85,sightless_swipe:.85,veil:1.5,void_pull:1.5,void_gaze:1.5,rift_orbs:1,rift_orbs_enraged:1,enrage:1,eye_seals:.6,eye_opens:1.1,spawn:2.4};
const FLAT=[0,0,-1,0,-1,0],RAKE=[0,-.25,-1,-1,0,-.1];
/** One gait: speed in pixels a second, half the stride, how long each foot stands, the crouch, and who follows whom. */
export const GAITS={walk:{speed:72,half:26,share:.62,drop:8,lift:11,limbs:[['footL',0],['handL',.25],['footR',.5],['handR',.75]]},
 run:{speed:140,half:32,share:.48,drop:9,lift:13,limbs:[['footL',0],['handL',.18],['footR',.5],['handR',.68]]}};

const STILL=['swipe','veil','void_pull','void_gaze','rift_orbs','rift_orbs_enraged','enrage','hurt'];
/** What enderman_checks.mjs has to know. */
export const CHECKS={hands:true,sunk:['spawn'],speeds:{walk:GAITS.walk.speed,run:GAITS.run.speed,sightless_walk:GAITS.walk.speed},
 joins:[...STILL.flatMap(n=>[['idle',0,n,0],[n,99,'idle',0]]),['idle',8,'idle',0],['idle',0,'eye_seals',0],['eye_seals',99,'sightless',0],['sightless',99,'sightless',0],['sightless',0,'eye_opens',0],['sightless',0,'sightless_swipe',0],['sightless_swipe',99,'sightless',0],['eye_opens',99,'idle',0],['spawn',99,'idle',0],['idle',0,'death',0]]};

export function colossusMoves(m){
 const b=body(m,{palm:[[0,0,-1],[0,-1,0]],toe:7,follow:0,wrist:78,late:.07,cloth:{pace:1.5,hang:.6,most:900}}),{clip}=b;
 const R0=b.arms.right.W,L0=b.arms.left.W,sin=(t,s,a=0)=>Math.sin(2*Math.PI*(t/s+a)),A={};

 // Eight seconds of breath and of weight going from one hand to the other. Once the hanging face swings round, too far.
 A.idle=clip(8,[{t:0},{t:4.3,neck:[0,0,0],head:[0,0,0]},{t:4.75,neck:[4,0,22],head:[0,0,-30]},{t:5.1,head:[0,0,-22]},{t:6.2,neck:[1,0,24],head:[0,0,-24]},{t:7.3,neck:[0,0,0],head:[0,0,0]},
  {t:4.8,eye:1},{t:5.05,eye:1.35},{t:6.1,eye:1.3},{t:6.6,eye:1}].sort((a,b)=>a.t-b.t),{loop:'loop',late:.12,own:(t,c)=>{const w=sin(t,8),e=sin(t,4);
   c.hip=add(c.hip,[w*1.9,-1.1+Math.cos(2*Math.PI*t/4)*1.1,e*.8]);c.hipR=add(c.hipR,[e*.6,-w*1.6,w*1.2]);c.chest=add(c.chest,[sin(t,4,-.06)*1.5,w*2.4,sin(t,8,-.05)*-1.8]);
   c.neck=add(c.neck,[sin(t,4,-.14)*-2.6+1.2*sin(.56,4)*0,sin(t,8,-.1)*3,sin(t,8,-.12)*3]);
   const up=swell(t,2.1,2.5,2.95);c.handR=add(c.handR,[0,up*7,-up*2]);c.clawsR=[-38*up];const dig=swell(t,5.7,6.1,6.9);c.clawsL=[4*dig];
   const z=1-ease(t/.5)*ease((8-t)/.5);if(z)for(const k of['hip','hipR','chest','neck'])c[k]=c[k].map(v=>v*(1-z));}});

 // The walk: the body drops onto each hand and foot as it lands, rolls over to it and catches itself.
 const gait=(kind,more={})=>{const{speed,half,share,drop,lift,limbs}=GAITS[kind],L=+(2*half/(share*speed)).toFixed(3);
  const c=clip(L,[{t:0,...more.pose}],{loop:'loop',steps:limbs.map(([,o])=>Math.max(.02,+(o*L).toFixed(3))).sort((a,b)=>a-b),own:(t,c)=>{let dip=0,roll=0,twist=0,hips=0;
   for(const[k,o]of limbs){const u=((t/L-o)%1+1)%1,s=k.endsWith('R')?1:-1,hand=k.startsWith('hand');
    if(u<.2)dip+=Math.sin(u/.2*Math.PI)*(hand?.8:1);const w=(u-share)/(1-share),up=u>=share,arc=up?Math.sin(Math.PI*w):0;roll+=up?-s*arc*(hand?1:.8):0;
    const z=up?half-2*half*ease(w):-half+2*half*u/share;
    if(hand){twist+=s*z;c[k]=[(s>0?R0[0]:L0[0])+s*arc*5,5+arc*(lift+14),(s>0?R0[2]:L0[2])+z];c['palm'+k.at(-1)]=[0,-.7*arc,-1+.2*arc,0,-1,.6*arc];c['claws'+k.at(-1)]=[-30*arc]}
    else{hips+=s*z;c[k]=[s*arc*1.5,arc*lift*.8,z,up?34*Math.sin(Math.PI*Math.min(1,w*1.25))*(1-w):Math.max(0,(u/share-.8)/.2)*0]}}
   const run=kind=='run'?1.35:1;c.hip=add(c.hip,[-roll*4.4,-drop-dip*5.2*run,-3*dip]);c.hipR=add(c.hipR,[-dip*3,hips*.24,roll*5]);
   c.chest=add(c.chest,[dip*6-(kind=='run'?5:0),-hips*.16+twist*.26,-roll*8]);c.neck=add(c.neck,[-dip*11+(kind=='run'?22:4),-twist*.2,roll*8]);more.own?.(t/L,c)}});return c};
 A.walk=gait('walk');A.run=gait('run');

 // The weight goes onto the left hand, the right one rises far behind the shoulder, and the whole front falls after it.
 const rake=[
  {t:.3,hip:[-3,-9,9],hipR:[-2,-6,0],chest:[4,-14,-7],neck:[-6,10,0],handR:[36,34,-14],elbowR:[1,.6,.6,1],clawsR:-25,hangR:1,wristR:[-45,0,0]},
  {t:.45,footL:[0,0,0,0]},
  {t:.68,hip:[-5,-12,14],hipR:[6,-14,4],chest:[13,-30,-10],neck:[-12,30,8],head:[0,0,14],handR:[56,82,12],elbowR:[.3,-1,.9,1],clawsR:24,wristR:[-15,0,0],rift:1,footL:[0,7,-9,10]},
  {t:.74,handR:[60,82,4]},{t:.76,footL:[0,0,-18,0]},
  // out and round, never past its own shoulder
  {t:.8,handR:[60,44,-52]},
  {t:.85,hip:[4,-11,-14],hipR:[-6,12,-3],chest:[-16,20,6],neck:[74,-52,0],handR:[8,15,-68],elbowR:[.9,.6,0,1],clawsR:-10,wristR:[-50,0,0],rift:3},
  {t:.9,handR:[-24,13,-68]},{t:.95,handR:[-46,15,-57]},
  {t:1.08,hip:[8,-12,-12],hipR:[-6,20,-5],chest:[-14,34,9],neck:[80,-62,-6],head:[0,0,-12],handR:[-60,34,-28],clawsR:-45,wristR:[-95,0,0],rift:2},
  {t:1.3,hip:[6,-9,-10],chest:[-8,20,4],neck:[62,-14,0],handR:[-34,34,-56],elbowR:[.6,1,0,1],clawsR:-20,wristR:[-60,0,0],hangR:1,footL:[0,0,-18,0]},
  {t:1.5,footL:[0,6,-9,14]},
  {t:1.55,hip:[1,-7,-3],hipR:[-2,2,-1],chest:[-4,4,0],neck:[34,-2,0],handR:[10,18,-48],hangR:.25},
  {t:1.72,hangR:0},{t:.6,kneeL:[0,0,0,0]},{t:.9,kneeL:[-1,.1,-.7,.9]},{t:1.3,kneeL:[-1,.1,-.7,.9]},{t:1.7,kneeL:[0,0,0,0],footL:[0,0,0,0]},
 ];
 A.swipe=clip(1.9,rake);A.attack=A.swipe;

 // It takes the air on both sides like two curtains and draws them over itself. They hardly come, and then all at once.
 // Behind the target it tears them open from inside,
 // down to the ground, and the claws scrape out to both sides.
 A.veil=clip(2.6,[
  {t:.22,hip:[0,-9,7],chest:[-6,0,0],neck:[-10,0,0],handR:[22,18,-34],handL:[-19,15,-28],palmR:[.3,-1,-.6,0,-.5,1],palmL:[-.3,-1,-.6,0,-.5,1],clawsR:-20,clawsL:-15},
  {t:.55,hip:[2,-3,3],hipR:[7,0,0],chest:[22,-5,3],neck:[34,0,-6],handR:[62,66,-20],handL:[-60,58,-14],hangR:1,hangL:1,wristR:[0,0,0],wristL:[0,0,0],elbowR:[.4,-1,.6,1],elbowL:[-.4,-1,.6,1],clawsR:34,clawsL:34,thumbR:-20,thumbL:-20},
  {t:.7,handR:[61,65,-24],handL:[-59,57,-18],clawsR:-68,clawsL:-60,thumbR:50,thumbL:50},
  {t:.98,hip:[-2,-13,10],hipR:[4,0,0],chest:[17,7,-4],neck:[8,0,0],handR:[56,60,-30],handL:[-54,54,-26],wristR:[-20,0,0],wristL:[-20,0,0],elbowR:[1,-.2,.6,1],elbowL:[-1,-.2,.6,1]},
  {t:1.18,hip:[0,-18,10],chest:[-2,0,0],neck:[-14,0,0],handR:[-10,40,-47],handL:[12,50,-42],elbowL:[-.6,1,0,1],elbowR:[.6,1,0,1],wristR:[-60,0,0],wristL:[-60,0,0]},
  {t:1.38,hip:[0,-20,9],hipR:[-3,0,0],chest:[-10,0,0],neck:[-18,0,0],head:[0,0,8],handR:[-17,36,-45],handL:[17,45,-42],clawsR:-60,clawsL:-60,thumbR:40,thumbL:40,rift:-1,eye:.5,footR:[0,0,0,0]},
  {t:1.44,footR:[0,5,-8,8],handR:[20,48,-74],handL:[-15,50,-72]},
  {t:1.5,hip:[0,-10,-11],hipR:[-5,-4,0],chest:[4,-6,0],neck:[66,0,0],head:[0,0,-10],handR:[46,38,-58],handL:[-44,33,-54],wristR:[-25,0,0],wristL:[-25,0,0],elbowR:[.6,.8,.6,1],elbowL:[-.6,.8,.6,1],clawsR:36,clawsL:36,thumbR:-20,thumbL:-20,rift:7,eye:1.6,footR:[0,0,-15,0]},
  {t:1.56,handR:[60,13,-44],handL:[-56,13,-42]},{t:1.62,handR:[67,12,-30],handL:[-61,12,-30]},
  {t:1.72,hip:[2,-17,-14],chest:[-16,-9,-3],neck:[80,6,6],handR:[67,18,-14],handL:[-59,17,-20],hangR:1,hangL:1,wristR:[-60,0,0],wristL:[-60,0,0],rift:5},
  {t:1.92,hip:[0,-12,-8],chest:[-9,-3,0],neck:[50,3,3],handR:[38,26,-36],handL:[-32,16,-34],palmR:FLAT,palmL:FLAT,hangR:.6,hangL:.25,elbowR:[1,.5,.6,.8],elbowL:[-1,.5,.6,.8],clawsR:0,clawsL:0},
  {t:2.08,handL:[...L0],palmL:FLAT,hangL:0,elbowL:[-1,.5,.6,0],footR:[0,0,-15,0]},
  {t:2.22,hip:[-2,-9,-3],hipR:[-1,0,0],chest:[-5,2,0],neck:[14,0,0],handR:[...R0],palmR:FLAT,hangR:0,elbowR:[1,.5,.6,0],footR:[0,5,-7,12],rift:1},
  {t:2.4,footR:[0,0,0,0]},
 ]);

 // One long arm goes out to the place and closes on it. Hips and back haul against it, and nothing moves. Then it
 // tears, and the Colossus nearly goes over backwards.
 A.void_pull=clip(2.6,[
  {t:.28,hip:[-3,-9,8],hipR:[-2,-5,0],chest:[-2,-10,-4],neck:[-8,8,0],handR:[26,28,-26],palmR:[.1,-.4,-1,0,-1,-.2],elbowR:[1,.5,.8,1],clawsR:-20},
  {t:1.38,hangR:0,palmR:[0,.1,-1,0,-1,0]},{t:.4,footL:[0,6,-6,6]},
  {t:.55,footL:[-2,0,-14,0]},
  {t:1.36,gaze:[0,0,0,158]},{t:.62,hip:[0,-10,-14],hipR:[-6,8,0],chest:[-7,17,4],neck:[62,-10,0],handR:[9,52,-92],palmR:[0,.1,-1,0,-1,0],elbowR:[1,.2,.2,1],clawsR:36,thumbR:-25},
  {t:.78,handR:[9,51,-91],clawsR:-72,thumbR:55},
  {t:1.02,hip:[-2,-15,2],hipR:[2,2,0],chest:[3,10,-3],neck:[44,-6,0],handR:[10,50,-84]},
  {t:1.36,hip:[-5,-18,13],hipR:[7,-4,2],chest:[12,4,-8],neck:[24,0,8],head:[0,0,16],handR:[12,47,-59],clawsR:-80,rift:2,eye:1.2,handL:[...L0]},
  {t:1.5,hip:[-6,-10,20],hipR:[12,-16,5],chest:[20,-22,-10],neck:[74,10,-8],gaze:[.8,6,-6,168],handR:[42,50,-10],hangR:.8,wristR:[-70,0,0],elbowR:[.8,-.3,1,1],handL:[-16,14,-24],palmL:[-.2,-.7,-1,0,-1,.6],rift:5,eye:1.7},
  {t:1.68,hip:[-5,-7,19],hipR:[12,-20,6],chest:[23,-30,-12],neck:[88,16,-6],gaze:[1,14,-10,176],handR:[55,64,20],hangR:1,wristR:[-60,0,0],handL:[-28,24,-34],clawsL:20,rift:4},
  {t:1.95,hip:[-3,-13,10],hipR:[4,-8,2],chest:[6,-14,-6],neck:[40,8,0],gaze:[.4,4,0,158],handR:[44,44,-14],hangR:.7,wristR:[-50,0,0],clawsR:-30,handL:[...L0],palmL:FLAT,clawsL:0,footL:[-2,0,-14,0]},
  {t:2.12,footL:[-1,5,-6,12]},
  {t:2.3,hip:[1,-9,-1],hipR:[-1,0,0],chest:[-4,1,1],neck:[8,0,0],handR:[...R0],palmR:FLAT,hangR:0,clawsR:0,elbowR:[1,.5,.8,0],footL:[0,0,0,0],rift:0,gaze:[0,0,0,158]},
 ]);

 // The hands walk apart until the chest hangs between them, the neck comes out, and the face turns the right way up.
 // It never rests while it looks: it leans in, from one hand to the other.
 {const WR=[36,5,-37],WL=[-34,5,-31],EVEN=[.45,0,-1,0,-1,0],LEVEL=[-.5,0,-1,0,-1,0];
 A.void_gaze=clip(4.2,[
  {t:.12,handR:[...R0]},{t:.32,hip:[-4,-6,5],chest:[2,-7,-5],handR:[28,19,-34],palmR:[.3,-.7,-1,0,-1,.4],clawsR:-25},
  {t:.55,handR:[...WR],palmR:EVEN,clawsR:0,handL:[...L0]},{t:.62,hip:[4,-9,4],chest:[-3,6,5],neck:[10,0,-6],gaze:[0,-10,0,60]},
  {t:.78,handL:[-26,18,-29],palmL:[-.3,-.7,-1,0,-1,.4],clawsL:-25},{t:1,handL:[...WL],palmL:LEVEL,clawsL:0,hip:[0,-15,4],hipR:[3,0,0],chest:[-2,0,0],neck:[42,0,-3],gaze:[.45,-10,0,40]},
  {t:1.4,hip:[0,-19,2],hipR:[1,0,0],chest:[-4,0,0],neck:[78,0,-6],gaze:[1,-6,0,7],split:0,rift:0,eye:1,clawsR:0,clawsL:0},
  {t:1.52,hip:[0,-16,-9],chest:[1,0,0],neck:[92,0,-6],gaze:[1,-14,0,0],split:4,rift:5,eye:.35,clawsR:-7,clawsL:-7},
  {t:2.1,hip:[5,-19,-10],hipR:[0,-4,-3],chest:[-4,-7,-4],neck:[88,10,-10],gaze:[1,-12,6,-11],split:3.4},
  {t:2.8,hip:[-5,-16,-14],hipR:[0,4,3],chest:[1,8,5],neck:[96,-12,-2],gaze:[1,-17,-6,10],split:4.4},
  {t:3.4,hip:[1,-19,-11],hipR:[0,0,0],chest:[-4,0,0],neck:[88,0,-5],gaze:[1,-12,0,0],split:4,rift:5,eye:.35,clawsR:-7,clawsL:-7,handR:[...WR],handL:[...WL],palmR:EVEN,palmL:LEVEL},
  {t:3.58,hip:[-4,-12,0],handR:[27,16,-33],palmR:[.2,-.6,-1,0,-1,.4],clawsR:-25,split:1},{t:3.78,neck:[44,0,0],gaze:[.4,-10,0,30],handR:[...R0],palmR:FLAT,clawsR:0,handL:[...WL],palmL:LEVEL},
  {t:3.88,hip:[4,-8,2],chest:[-2,3,3],handL:[-24,15,-26],palmL:[-.2,-.6,-1,0,-1,.4],clawsL:-20},{t:4.06,handL:[...L0],palmL:FLAT,clawsL:0,gaze:[0,-10,0,60]},
 ],{own:(t,c)=>{const on=ease((t-1.4)/.2)*ease((3.6-t)/.2);c.gaze=add(c.gaze,[0,Math.sin(t*41)*1.1*on,0,Math.sin(t*33)*on*1.6]);c.split=[c.split[0]+.5*Math.sin(t*29)*on]}})}

 // The hands dig over the shoulders into the tears behind it, hook an orb and hurl it over its head, one after another.
 const orbs=(L,list)=>{const poses=[{t:0,handR:[...R0],handL:[...L0]}];
  list.forEach((at,i)=>{const s=i%2?-1:1,k=s>0?'R':'L',H=s>0?R0:L0,first=!i,a=first?0:at-.46,last=i==list.length-1,X=v=>s*v;
   poses.push({t:a+(first?.05:.02),['hand'+k]:[...H],['palm'+k]:FLAT,['elbow'+k]:[X(1),.4,.6,0],['claws'+k]:0},
    {t:at-(first?.56:.3),hip:[X(-5),-11,8],hipR:[2,X(-8),X(2)],chest:[6,X(-16),X(-7)],['hand'+k]:[X(42),48,-12],['palm'+k]:[X(.5),.3,.4,0,.2,-1],['elbow'+k]:[X(1),.2,0,1],['claws'+k]:10},
    {t:at-(first?.24:.13),['hand'+k]:[X(33),78,14],['palm'+k]:[X(-.2),.3,1,0,1,-.2],['claws'+k]:26},
    {t:at-(first?.08:.05),hip:[X(-6),-9,11],hipR:[8,X(-12),X(4)],chest:[17,X(-24),X(-9)],neck:[X(0)+6,X(18),X(6)],['hand'+k]:[X(32),76,15],['claws'+k]:-66,rift:1},
    {t:at+.02,['hand'+k]:[X(34),88,-22],['palm'+k]:[0,.9,-.5,0,-.4,-1],['claws'+k]:30,rift:4},
    {t:at+.13,hip:[X(4),-13,-9],hipR:[-6,X(9),X(-3)],chest:[-13,X(16),X(6)],neck:[58,X(-14),0],['hand'+k]:[X(23),42,-74],['palm'+k]:[0,-.5,-1,0,-1,.3],['elbow'+k]:[X(1),.6,0,1]},
    {t:at+.33,['hand'+k]:[...H],['palm'+k]:FLAT,['elbow'+k]:[X(1),.4,.6,0],['claws'+k]:0});
   if(last)poses.push({t:at+.42,hip:[X(2),-11,-3],hipR:[-2,0,0],chest:[-5,X(3),0],neck:[20,0,0],rift:1})});
  return clip(L,poses.sort((a,b)=>a.t-b.t),{late:.05})};
 A.rift_orbs=orbs(3,[1,1.6,2.2]);A.rift_orbs_enraged=orbs(4.2,[1,1.6,2.2,2.8,3.4]);

 // It drags all the air there is under its chest, folds up round it, and tears it apart: the one time it stands upright.
 A.enrage=clip(2.5,[
  {t:.25,hip:[0,-9,6],chest:[-4,0,0],neck:[-6,0,0],handR:[38,18,-40],handL:[-33,15,-36],palmR:[.4,-.4,-1,-.5,-1,0],palmL:[-.4,-.4,-1,.5,-1,0],clawsR:25,clawsL:25},{t:.8,gaze:[0,0,0,158]},
  {t:.72,hip:[0,-22,8],hipR:[-6,0,0],chest:[-14,0,0],neck:[14,0,0],handR:[13,17,-32],handL:[-7,21,-27],hangR:1,hangL:1,wristR:[-70,0,0],wristL:[-70,0,0],clawsR:-60,clawsL:-60,elbowR:[1,.6,.3,1],elbowL:[-1,.6,.3,1],eye:.4,rift:-1.5},
  {t:.9,hip:[0,-24,7],hipR:[-8,0,0],chest:[-17,0,0],neck:[16,0,0],handR:[14,18,-33],handL:[-5,23,-25]},
  {t:1,hip:[0,-4,3],hipR:[8,0,0],chest:[22,0,0],neck:[50,0,0],handR:[52,70,-34],handL:[-50,66,-30],wristR:[-20,0,0],wristL:[-20,0,0],clawsR:40,clawsL:40,elbowR:[.3,-1,.4,1],elbowL:[-.3,-1,.4,1],rift:8,split:5,eye:1.9,gaze:[.8,0,0,158]},
  {t:1.14,hip:[2,1,1],hipR:[14,-4,2],chest:[34,-5,-3],neck:[100,-6,6],gaze:[1,8,0,172],handR:[69,92,4],handL:[-65,84,8],wristR:[0,0,0],wristL:[-10,0,0],split:4},
  {t:1.4,hip:[-2,0,2],hipR:[13,4,-2],chest:[31,6,4],neck:[96,8,-6],gaze:[1,4,0,146],handR:[72,84,6],handL:[-68,92,2],hangR:1,hangL:1,wristR:[-10,0,0],wristL:[0,0,0],split:6,rift:7},
  {t:1.68,hip:[0,-3,-2],hipR:[3,0,0],chest:[12,0,0],neck:[70,0,0],handR:[42,52,-44],handL:[-38,50,-40],palmR:FLAT,palmL:FLAT,hangR:.3,hangL:.3,elbowR:[1,.3,.3,1],elbowL:[-1,.3,.3,1],clawsR:20,clawsL:20},
  {t:1.95,hip:[0,-15,-6],hipR:[-6,0,0],chest:[-10,0,0],neck:[34,0,0],gaze:[0,0,0,158],handR:[...R0],handL:[...L0],palmR:FLAT,palmL:FLAT,hangR:0,hangL:0,clawsR:0,clawsL:0,elbowR:[1,.3,.3,0],elbowL:[-1,.3,.3,0],rift:3,split:1},
  {t:2.18,hip:[0,-9,-2],chest:[-4,0,0],neck:[-8,0,0],eye:1.2},
 ],{steps:[1.95],own:(t,c)=>{const on=swell(t,.98,1.12,1.62);c.chest=add(c.chest,[0,0,Math.sin(t*46)*1.6*on]);c.head=add(c.head,[0,0,Math.sin(t*52)*7*on])}});

 // Sightless. One hand goes over the face and stays there, the other feels along the ground before it.
 const LOW={hip:[-2,-17,7],hipR:[-3,4,0],chest:[-4,6,3],neck:[4,-6,-8],head:[0,0,0],eye:[.1]};
 const faceOf=c=>b.where(c,'head',add(m.bones.find(b=>b.name=='head').pivot,[0,9,-8]));
 const over=c=>add(faceOf(c),[-7,7,-7]),COVER={palmL:[1,-.25,-.15,0,0,1],elbowL:[-1,.5,.1,1],clawsL:[-12],hangL:[0]};
 const FEEL=[30,5,-46],feel={palmR:[.2,0,-1,0,-1,0],elbowR:[1,.4,.5,.6]};
 const blind={...LOW,...COVER,...feel,handL:over(LOW),handR:FEEL};
 A.eye_seals=clip(1.2,[
  {t:.12,hip:[2,-4,5],chest:[9,-6,0],neck:[26,8,8],handL:[...L0],eye:1.3,rift:2},
  {t:.34,hip:[5,-8,10],hipR:[4,-6,0],chest:[12,-10,6],neck:[34,14,14],head:[0,0,24],handL:[-24,34,-42],palmL:[.6,.2,-.7,.6,0,.6],elbowL:[-1,.3,.2,1],clawsL:25,handR:[...R0]},
  {t:.6,hip:[-1,-16,8],chest:[-3,2,3],neck:[8,-4,-6],head:[0,0,4],handL:add(over(LOW),[0,1,-1]),palmL:COVER.palmL,elbowL:COVER.elbowL,clawsL:-12,handR:[24,15,-38],palmR:[.1,-.6,-1,0,-1,.3],eye:.1,rift:0},
  {t:.8,hip:[-3,-20,8],chest:[-8,6,4],neck:[-2,-6,-10],handR:FEEL,palmR:feel.palmR,elbowR:feel.elbowR},
 ],{to:blind,loop:'hold',own:(t,c)=>{const k=ease((t-.45)/.2);if(k){const g=add(over({...LOW,hip:c.hip,hipR:c.hipR,chest:c.chest,neck:c.neck,head:c.head}),[0,0,0]);c.handL=c.handL.map((v,i)=>v+(g[i]-v)*k)}}});
 A.sightless=clip(2.8,[{t:0,...blind},{t:.5,neck:[2,-8,-8]},{t:.75,chest:[-6,12,5],neck:[8,20,6],head:[0,0,14]},{t:1.4,neck:[10,24,8],head:[0,0,18],chest:[-3,10,4]},{t:1.7,neck:[0,-24,-14],head:[0,0,-14],chest:[-6,-3,0]},{t:2.3,neck:[-2,-28,-14],head:[0,0,-16],chest:[-3,-2,1]}],
  {loop:'loop',own:(t,c)=>{const w=sin(t,2.8),e=Math.cos(2*Math.PI*t/2.8);c.hip=add(c.hip,[w*2.4,(e-1)*1.2,0]);
   const a=t<1.4?ease(t/1.4):1-ease((t-1.4)/1.4),up=Math.sin(Math.PI*((t/1.4)%1));c.handR=add(FEEL,[-30*a,up*8,-8*Math.sin(Math.PI*a)]);c.palmR=[.2-.5*a,-.35*up,-1,0,-1,.2*up];c.clawsR=[-16*up];
   c.handL=over({...LOW,hip:c.hip,hipR:c.hipR,chest:c.chest,neck:c.neck,head:c.head})}});
 // It needs the left hand to stand on while the right one swings, and then hides its face again.
 A.sightless_swipe=clip(1.9,rake.map(p=>({...p,...(p.hip&&{hip:add(p.hip,[0,-1,2])})})).concat([{t:.32,handL:[...L0],palmL:FLAT,clawsL:0,elbowL:[-1,.5,.1,.3]},{t:1.45,handL:[...L0],palmL:FLAT,clawsL:0,elbowL:[-1,.5,.1,.3]},{t:1.72,handR:FEEL,palmR:feel.palmR,elbowR:feel.elbowR}]),
  {from:blind,to:blind,own:(t,c)=>{const k=Math.max(1-ease((t-.05)/.2),ease((t-1.5)/.35));if(k){const g=over({...LOW,hip:c.hip,hipR:c.hipR,chest:c.chest,neck:c.neck,head:c.head});c.handL=c.handL.map((v,i)=>v+(g[i]-v)*k)}}});
 A.sightless_walk=gait('walk',{pose:{eye:.1},own:(u,c)=>{c.hip[1]-=4;c.chest[0]-=4;c.neck=add(c.neck,[14,26*Math.sin(2*Math.PI*u),0]);c.head=add(c.head,[0,0,14*Math.sin(2*Math.PI*(u-.1))])}});
 // The hand is torn from the face, and the head comes up after it.
 A.eye_opens=clip(1.3,[{t:.0,...blind},{t:.3,hip:[-2,-20,8],chest:[-8,6,3],neck:[-4,-6,-8],clawsL:-40,eye:.1},{t:.78,hip:[-1,-22,9],chest:[-10,3,2],neck:[-8,-3,-4],eye:.1,handR:FEEL,palmR:feel.palmR},
  {t:.92,handR:[24,14,-38],palmR:[.1,-.5,-1,0,-1,.3]},
  {t:1.1,hip:[0,-5,-2],hipR:[4,0,0],chest:[12,-6,0],neck:[58,4,0],head:[0,0,-14],handL:[-40,42,-42],palmL:[-.7,.3,-.6,.2,0,-1],elbowL:[-1,.2,.2,1],clawsL:32,eye:1.8,rift:4,handR:[...R0],palmR:FLAT},
 ],{from:blind,own:(t,c)=>{const k=1-ease((t-.72)/.16);if(k){const g=over({...LOW,hip:c.hip,hipR:c.hipR,chest:c.chest,neck:c.neck,head:c.head});c.handL=c.handL.map((v,i)=>v+(g[i]-v)*k)}}});

 // A blow rocks it onto its left hand. It catches itself, and the head comes round last.
 A.hurt=clip(1.15,[
  {t:.12,handR:[...R0]},{t:.2,hip:[-5,-7,3],hipR:[4,-6,4],chest:[9,-13,9],neck:[-14,-16,-12],head:[0,0,16],split:1.5,rift:2.5},
  {t:.3,handR:[20,14,-26],palmR:[.2,-.5,-1,0,-1,.3],clawsR:-25},{t:.46,handR:[25,5,-22],palmR:FLAT,clawsR:0},
  {t:.55,hip:[3,-10,3],hipR:[-2,5,-3],chest:[-5,8,-5],neck:[16,10,9],head:[0,0,-14],rift:1,split:.4},
  {t:.68,handR:[25,5,-22]},{t:.8,hip:[0,-5,1],chest:[-2,2,0],neck:[-6,-3,-3],handR:[20,12,-25],palmR:[.1,-.5,-1,0,-1,.3],clawsR:-20},{t:.96,handR:[...R0],palmR:FLAT,clawsR:0},
 ]);

 // What it held together lets go. The right arm gives way first, then the hind legs, then the arm that tried to hold;
 // the chest comes down on its side, and the neck lays the face on the ground last.
 A.death=clip(3.7,[
  {t:.25,hip:[-3,-4,6],hipR:[6,-6,0],chest:[14,-8,0],neck:[40,10,0],head:[0,0,20],rift:5,split:3,eye:1.6,handR:[...R0],handL:[...L0]},
  {t:.55,hip:[2,-9,2],chest:[2,-4,-6],neck:[10,4,6],handR:[22,9,-34],palmR:[.4,-.3,-1,0,-1,0],clawsR:-30,rift:2,split:1},
  {t:.95,hip:[7,-16,-2],hipR:[-4,-8,-9],chest:[-8,-10,-14],neck:[14,-8,14],head:[0,0,-10],handR:[52,5,-34],palmR:[1,0,-.4,0,-1,0],elbowR:[.6,.8,0,1],clawsR:0,eye:.7,rift:3,footR:[0,0,0,0]},
  {t:1.25,hip:[5,-19,1],hipR:[-2,-6,-7],chest:[-2,-6,-9],neck:[4,-2,8],kneeR:[0,0,0,0],footR:[8,4,-6,16],clawsL:-10,handL:[...L0]},
  {t:1.6,hip:[6,-30,3],hipR:[4,-8,-12],chest:[-13,-7,-10],neck:[16,-6,10],kneeR:[1,.1,-.7,1],footR:[17,3,-16,18],footL:[0,0,0,0]},
  {t:1.75,footR:[17,3,-14,20]},{t:1.85,hip:[8,-32,3],hipR:[4,-8,-14],chest:[-9,-5,-9],neck:[8,0,4],handL:[-13,5,-22],eye:.9},
  {t:2.3,hip:[10,-36.5,4],hipR:[2,-6,-22],chest:[-22,-3,-20],neck:[52,-10,10],head:[0,0,-14],handL:[-30,8,-40],palmL:[-.4,-.5,-1,0,-1,0],elbowL:[-1,.7,.2,1],kneeL:[-.5,.6,-1,1],footL:[-4,0,-6,0],handR:[60,4,-28],eye:.5},
  {t:2.55,hip:[11,-35,4],hipR:[2,-6,-24],chest:[-27,-2,-23],neck:[70,-12,14],handL:[-44,4,-42],palmL:[-.8,0,-.7,0,-1,0],rift:1.5,eye:.3,split:1},
  {t:2.85,neck:[78,-14,18],head:[0,0,-34],hip:[11,-35,4],chest:[-26,-2,-23],clawsR:8,clawsL:6,eye:.12,rift:1,split:2.5},
  {t:3.7,hip:[11,-35.4,4],hipR:[2,-6,-24],chest:[-27,-2,-23],neck:[79,-14,18],head:[0,0,-36],handR:[60,4,-28],handL:[-44,4,-42],palmR:[1,0,-.4,0,-1,0],palmL:[-.8,0,-.7,0,-1,0],elbowR:[.6,.8,0,1],elbowL:[-1,.7,.2,1],kneeR:[1,.1,-.7,1],kneeL:[-.5,.6,-1,1],footR:[17,3,-16,18],footL:[-4,0,-6,0],clawsR:4,clawsL:3,rift:.5,split:3,eye:.05},
 ],{loop:'hold',to:null,late:.09});

 // It climbs in through the floor: one hand, then the other, and then it hauls the rest of itself after them.
 A.spawn=(()=>{const down=-92,GR=[24,5,-40],GL=[-24,5,-34],sink=t=>down*(1-(.12*ease((t-.35)/.3)+.38*ease((t-.75)/.45)+.5*ease((t-1.35)/.45)));
  return clip(2.4,[{t:0,hip:[0,-14,6],hipR:[-6,0,0],chest:[-24,0,0],neck:[-34,0,0],eye:.1,handR:GR,handL:GL,elbowR:[1,.9,.4,1],elbowL:[-1,.9,.4,1],clawsR:-20,clawsL:-20},
   {t:.45,chest:[-16,-12,0],clawsR:-8},{t:.8,chest:[-22,12,0],clawsL:-8},{t:1.35,hip:[0,-20,6],chest:[-18,0,0],neck:[-20,0,0],eye:.1,elbowR:[1,.9,.4,1],elbowL:[-1,.9,.4,1],handR:GR},
   {t:1.72,hip:[0,-14,-4],hipR:[2,0,0],chest:[4,0,0],neck:[56,0,0],eye:1.8,rift:6,split:2,handL:GL,handR:GR},{t:1.86,handR:[20,13,-34],palmR:[.1,-.5,-1,0,-1,.3]},{t:2,hip:[-1,-8,0],neck:[30,0,0],head:[0,0,-20],handR:[...R0],palmR:FLAT,handL:GL,elbowR:[1,.9,.4,0],elbowL:[-1,.9,.4,1],clawsR:0,clawsL:-8,rift:1,split:0},
   {t:2.12,handL:[-19,12,-28],palmL:[-.1,-.5,-1,0,-1,.3]},{t:2.26,handL:[...L0],palmL:FLAT,elbowL:[-1,.9,.4,0],clawsL:0,neck:[4,0,0]}],
   {from:{},own:(t,c)=>{const s=sink(t);c.sink=[s];const reachR=ease((t-.0)/.32),reachL=ease((t-.4)/.35);
    // up through the floor before it has a hold
    c.handR=add(c.handR,[0,-s-46*(1-reachR),0]);c.handL=add(c.handL,[-20*(1-reachL),-s-50*(1-reachL),0]);if(reachR<1)c.palmR=[0,1-reachR,-reachR-.01,0,-reachR,-1+reachR];if(reachL<1)c.palmL=[0,1-reachL,-reachL-.01,0,-reachL,-1+reachL]}})})();

 m.body=b;return A}
