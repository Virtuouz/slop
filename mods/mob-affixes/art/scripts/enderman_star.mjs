// How the Star-Eater moves (#288). It is much larger than the Colossus and very much older, and nothing it does costs it
// anything. It is slow to begin; then one long curve goes through it from the knees up, and chest, neck and head come
// after, each later than the last. It never jerks and never strains: a hand that kills has only passed by.
import{body,ease,swell,add}from'./enderman_body.mjs';

/** When each move strikes, in seconds. The server has the same times: see VoidHeraldMoves. */
export const strikes={swipe:1.15,sightless_swipe:1.15,veil:1.8,void_pull:1.8,void_gaze:1.8,rift_orbs:1.3,rift_orbs_enraged:1.3,enrage:1.4,eye_seals:.9,eye_opens:1.2,spawn:3.2};
export const GAITS={walk:{speed:80,half:30,share:.62,drop:9,lift:9},run:{speed:140,half:37,share:.5,drop:15,lift:12}};
const STILL=['swipe','veil','void_pull','void_gaze','rift_orbs','rift_orbs_enraged','enrage','hurt'];
/** What enderman_checks.mjs has to know. */
export const CHECKS={speeds:{walk:GAITS.walk.speed,run:GAITS.run.speed,sightless_walk:GAITS.walk.speed},
 joins:[...STILL.flatMap(n=>[['idle',0,n,0],[n,99,'idle',0]]),['idle',12,'idle',0],['idle',0,'eye_seals',0],['eye_seals',99,'sightless',0],['sightless',99,'sightless',0],['sightless',0,'eye_opens',0],['sightless',0,'sightless_swipe',0],['sightless_swipe',99,'sightless',0],['eye_opens',99,'idle',0],['spawn',99,'idle',0],['idle',0,'death',0]]};

export function starMoves(m){
 const b=body(m,{palm:[[0,-1,0],[0,0,1]],toe:9,follow:1,wrist:95,late:.16,cloth:{pace:.95,hang:.6,most:900}});
 const R0=b.arms.right.W,L0=b.arms.left.W,sin=(t,s,a=0)=>Math.sin(2*Math.PI*(t/s+a)),A={};
 // the fingers that hold its wound open take a new hold, one after another
 const grip=(t,L,k=Math.min(1,L/5),at=L*.3)=>{const o={};for(const[s,n]of[[1,'right'],[-1,'left']])for(const i of[0,1]){const a=at+(i*.35+(s<0?.2:0))*k,g=swell(t,a,a+.45*k,a+1.5*k);o['finger_'+n+'_'+i]={r:[0,s*9*g,s*(i?-14:14)*g]}}return o};
 const clip=(L,poses,o)=>b.clip(L,poses,{extra:t=>grip(t,L),...o});

 // Twelve seconds: it sways like something hung up, and the head is always the last to know.
 A.idle=clip(12,[{t:0},{t:6.2,neck:[0,0,0],head:[0,0,0]},{t:7.4,neck:[-5,10,8],head:[0,0,10]},{t:8.6,neck:[-3,-12,-8],head:[2,0,-14]},{t:10,neck:[-2,-9,-6],head:[1,0,-10]},{t:11.6,neck:[0,0,0],head:[0,0,0]},
  {t:7,eye:1},{t:7.9,eye:1.3},{t:9.4,eye:1.25},{t:10.4,eye:1}],{loop:'loop',late:.3,own:(t,c)=>{const w=sin(t,12),e=sin(t,6),z=ease(t/.8)*ease((12-t)/.8);
   c.hip=add(c.hip,[w*2.6*z,(-1.6+Math.cos(2*Math.PI*t/6)*1.4)*z,e*1.4*z]);c.hipR=add(c.hipR,[e*1*z,-w*2.4*z,w*1.4*z]);
   c.chest=add(c.chest,[sin(t,6,-.06)*2*z,sin(t,12,-.05)*4*z,sin(t,12,-.05)*-2.4*z]);c.neck=add(c.neck,[sin(t,6,-.16)*-3*z,sin(t,12,-.12)*4*z,sin(t,12,-.14)*4*z]);
   c.handR=add(c.handR,[sin(t,12,-.06)*3.4*z,1.4*z*(1-Math.cos(2*Math.PI*t/6)),sin(t,6,-.1)*3*z]);c.handL=add(c.handL,[sin(t,12,-.08)*3.4*z,1.4*z*(1-Math.cos(2*Math.PI*t/6)),sin(t,6,-.18)*3*z]);
   const up=swell(t,2.2,3.4,5.2);c.clawsR=[-34*up];c.handR=add(c.handR,[2*up,5*up,-7*up]);const lo=swell(t,8.4,9.3,10.8);c.clawsL=[-26*lo];c.handL=add(c.handL,[-3*lo,4*lo,-5*lo])}});

 // The walk: long steps from the hip. The arms trail behind like two ropes.
 const gait=(kind,more={})=>{const{speed,half,share,drop,lift}=GAITS[kind],L=+(2*half/(share*speed)).toFixed(3),run=kind=='run';
  return clip(L,[{t:0,...more.pose}],{loop:'loop',steps:[.02,+(L/2).toFixed(3)],own:(t,c)=>{let dip=0,roll=0,hips=0;
   for(const[k,o]of[['footL',0],['footR',.5]]){const u=((t/L-o)%1+1)%1,s=k=='footR'?1:-1,w=(u-share)/(1-share),up=u>=share,arc=up?Math.sin(Math.PI*w):0,z=up?half-2*half*ease(w):-half+2*half*u/share;
    if(u<.34)dip+=Math.sin(u/.34*Math.PI);roll+=up?-s*arc:0;hips+=s*z;c[k]=[s*arc*1.5,arc*lift,z,up?46*Math.sin(Math.PI*Math.min(1,w*1.2))*(1-w):28*ease((u/share-.72)/.28)*0]}
   const p=2*Math.PI*t/L,lean=run?-24:-10;c.hip=add(c.hip,[-roll*5.6,-drop-dip*4.8,run?-4:0]);c.hipR=add(c.hipR,[run?-6:-2,hips*.25,roll*4.4]);
   c.chest=add(c.chest,[lean-dip*6,-hips*.42,-roll*7.5]);c.neck=add(c.neck,[(run?24:9)+dip*9,hips*.14,roll*10]);
   if(!more.hands)for(const[k,s,W]of[['handR',1,R0],['handL',-1,L0]]){const v=Math.cos(p-1+(s<0?Math.PI:0));c[k]=[W[0]+s*(3+2*Math.sin(p)),W[1]+(run?-3:0)+(s<0?5:0)+4*(1-Math.sin(p*2-.8))*.5,W[2]+(run?6:0)+v*(run?32:29)-(run?14:6)];c['wrist'+k.at(-1)]=[14*Math.sin(p-1.9+(s<0?Math.PI:0)),0,0]}
   more.own?.(t/L,c)}})};
 A.walk=gait('walk');A.run=gait('run');

 // The arm swings back and up as if by its own weight, over the top, down past the player and up on the other side, in
 // one circle. The body only follows it.
 const rake=[
  {t:.4,hip:[-4,-7,5],hipR:[0,-6,0],chest:[-6,-12,-4],neck:[4,8,0],handR:[22,32,14],handL:[-15,24,-4],wristR:[-10,0,0]},
  {t:.85,hip:[-6,-6,9],hipR:[4,-16,3],chest:[10,-34,-9],neck:[-8,30,6],head:[0,0,12],handR:[56,94,30],handL:[-19,28,-14],elbowR:[.5,-.8,.6,1],wristR:[-35,0,0],clawsR:14,rift:1,footL:[0,0,0,0]},
  {t:.95,footL:[0,6,-10,8]},
  {t:1.02,handR:[62,96,0],wristR:[-20,0,0]},{t:1.09,handR:[52,58,-58]},
  {t:1.15,hip:[2,-21,-8],hipR:[-6,8,-2],chest:[-38,18,6],neck:[26,-6,0],handR:[14,20,-80],elbowR:[1,-.1,.4,1],wristR:[-30,0,0],clawsR:-10,rift:3.5,footL:[0,0,-21,0]},
  {t:1.26,handR:[-30,24,-72],wristR:[-45,0,0]},
  {t:1.5,hip:[8,-22,-11],hipR:[-6,18,-5],chest:[-34,34,12],neck:[34,-30,-8],head:[0,0,-16],handR:[-56,58,-34],handL:[-30,34,4],elbowR:[.2,-1,-.3,1],wristR:[-40,0,0],clawsR:-28,rift:2},
  {t:1.8,hip:[6,-16,-7],chest:[-22,22,7],neck:[22,-18,-4],handR:[-30,50,-58],footL:[0,0,-21,0]},
  {t:2.05,footL:[0,6,-9,14],handR:[6,34,-42],elbowR:[1,-.2,.3,1]},
  {t:2.25,hip:[1,-7,-2],hipR:[0,2,0],chest:[-7,4,1],neck:[7,-2,0],handR:[14,29,-20],handL:[-13,25,-12],wristR:[0,0,0],clawsR:0,elbowR:[1,-.2,.3,0],footL:[0,0,0,0]},
 ];
 A.swipe=clip(2.55,rake);A.attack=A.swipe;

 // It opens its arms to their whole width, slowly, and folds the night over itself like wings. Behind the target the
 // wings open again, down to the ground, and the claws scrape out to both sides.
 A.veil=clip(3.05,[
  {t:.3,hip:[0,-6,4],chest:[-7,0,0],neck:[6,0,0],handR:[22,34,-16],handL:[-21,32,-14],wristR:[10,0,0],wristL:[10,0,0]},
  {t:.8,hip:[0,-1,5],hipR:[4,0,0],chest:[13,-3,2],neck:[-9,0,5],handR:[70,112,-6],handL:[-68,104,0],elbowR:[.2,-1,.5,1],elbowL:[-.2,-1,.5,1],wristR:[0,0,-6],wristL:[0,0,6],clawsR:26,clawsL:26},
  {t:1.12,hip:[1,-3,3],chest:[8,4,-2],handR:[54,120,-40],handL:[-55,112,-34]},
  {t:1.42,hip:[0,-13,6],hipR:[-2,0,0],chest:[-16,0,0],neck:[-12,0,0],handR:[-11,92,-48],handL:[14,82,-42],elbowR:[1,.5,-.2,1],elbowL:[-1,.5,-.2,1],wristR:[-40,0,0],wristL:[-40,0,0],clawsR:-22,clawsL:-22,rift:0,eye:.6},
  {t:1.68,hip:[0,-18,6],chest:[-23,0,0],neck:[-15,0,0],head:[0,0,12],handR:[-20,74,-46],handL:[21,64,-40],rift:-1,eye:.35,footR:[0,0,0,0]},
  {t:1.74,footR:[0,6,-10,8],handR:[16,68,-74],handL:[-14,62,-72]},
  {t:1.8,hip:[0,-19,-8],hipR:[-6,0,0],chest:[-26,-5,0],neck:[30,0,0],head:[0,0,-8],handR:[50,38,-66],handL:[-48,34,-64],elbowR:[1,.2,.5,1],elbowL:[-1,.2,.5,1],wristR:[-20,0,0],wristL:[-20,0,0],clawsR:30,clawsL:30,rift:7,eye:1.7,footR:[0,0,-20,0]},
  {t:1.88,handR:[64,13,-48],handL:[-60,13,-46]},{t:1.98,handR:[70,12,-28],handL:[-65,12,-27]},
  {t:2.14,hip:[3,-24,-11],chest:[-30,-9,-3],neck:[38,8,6],handR:[72,32,-8],handL:[-67,29,-6],wristR:[-30,0,0],wristL:[-30,0,0],rift:5.5},
  {t:2.5,hip:[1,-14,-7],hipR:[-3,0,0],chest:[-17,-3,-1],neck:[20,3,2],handR:[40,38,-16],handL:[-37,33,-14],clawsR:4,clawsL:4,footR:[0,0,-20,0]},
  {t:2.7,footR:[0,6,-8,12],elbowR:[1,.2,.5,.6],elbowL:[-1,.2,.5,.6]},
  {t:2.86,hip:[0,-4,-1],chest:[-4,0,0],neck:[4,0,0],handR:[14,30,-10],handL:[-13,26,-9],rift:1,elbowR:[1,.2,.5,0],elbowL:[-1,.2,.5,0],footR:[0,0,0,0]},
 ]);

 // An arm goes out, farther than an arm should. The hand shuts as if on a thread, and is led back past the hip in one
 // long draw, the way one draws a curtain.
 A.void_pull=clip(3.1,[
  {t:.35,hip:[-3,-7,5],hipR:[0,-6,0],chest:[-4,-14,-4],neck:[2,10,0],handR:[25,38,-4],wristR:[10,0,0]},
  {t:.55,footL:[0,6,-9,8]},
  {t:.75,footL:[0,0,-20,0]},
  {t:.98,hip:[3,-17,-13],hipR:[-5,12,-2],chest:[-24,20,6],neck:[24,-14,0],head:[0,0,-10],handR:[9,122,-74],handL:[-40,48,30],elbowR:[1,-.1,.1,1],wristR:[10,0,0],clawsR:36,thumbR:-25},
  {t:1.22,handR:[9,120,-74],clawsR:-70,thumbR:45},
  {t:1.6,hip:[0,-15,-3],hipR:[-1,2,0],chest:[-12,4,0],neck:[14,-4,4],handR:[18,108,-68],handL:[-40,48,20],clawsR:-76,rift:2,eye:1.3},
  {t:1.8,hip:[-4,-12,6],hipR:[3,-12,3],chest:[4,-16,-6],neck:[2,4,6],handR:[46,82,-46],elbowR:[1,-.4,.6,1],wristR:[-10,0,0],rift:5,eye:1.8},
  {t:2.1,hip:[-7,-9,11],hipR:[5,-22,5],chest:[13,-34,-10],neck:[-6,30,8],head:[0,0,14],handR:[66,50,34],handL:[-34,82,-50],wristR:[-20,0,0],clawsR:-60,thumbR:30,rift:4},
  {t:2.5,hip:[-3,-7,5],hipR:[1,-8,1],chest:[2,-12,-3],neck:[0,10,2],handR:[36,36,8],handL:[-26,50,-34],clawsR:0,thumbR:0,footL:[0,0,-20,0],elbowR:[1,-.4,.6,.5]},
  {t:2.72,footL:[0,6,-8,12]},{t:2.88,footL:[0,0,0,0],hip:[0,-2,1],chest:[-2,-1,0],neck:[1,1,0],handR:[14,30,-6],wristR:[0,0,0],elbowR:[1,-.4,.6,0],rift:1,handL:[-13,26,-10]},
 ]);

 // It comes down from its height, both hands laid open beside the face as if to show it, and the face opens. The neck
 // carries it slowly from one to the next.
 A.void_gaze=clip(4.9,[
  {t:.45,hip:[0,-5,5],chest:[4,0,0],neck:[-12,0,4],handR:[20,34,-14],handL:[-19,31,-12],gaze:[0,-6,0,-30]},
  {t:.9,footL:[0,6,-10,6],hip:[-2,-10,2]},{t:1.1,footL:[0,0,-20,0]},
  {t:1.35,hip:[0,-20,-8],hipR:[-5,0,0],chest:[-26,0,0],neck:[0,0,0],gaze:[.9,-4,0,-10],handR:[46,78,-46],handL:[-45,72,-42],elbowR:[1,-.7,.3,1],elbowL:[-1,-.7,.3,1],wristR:[40,0,0],wristL:[40,0,0],clawsR:-20,clawsL:-20,split:0,rift:0,eye:1},
  {t:1.7,hip:[0,-23,-10],chest:[-32,0,0],neck:[2,0,0],split:0,rift:0,eye:1},
  {t:1.86,hip:[0,-23,-13],chest:[-34,0,0],neck:[-6,0,0],gaze:[1,-8,0,0],split:4.5,rift:6,eye:.35,clawsR:26,clawsL:26,handR:[56,86,-50],handL:[-55,80,-46]},
  {t:2.6,hip:[6,-24,-14],hipR:[-5,-6,-2],chest:[-33,-14,-5],neck:[-8,-10,-10],gaze:[1,-8,8,-14],split:4,handR:[58,80,-46],handL:[-50,88,-52]},
  {t:3.4,hip:[-6,-22,-15],hipR:[-5,6,2],chest:[-36,14,5],neck:[-4,12,10],gaze:[1,-10,-8,14],split:4.8,handR:[51,92,-54],handL:[-57,76,-44]},
  {t:3.8,hip:[0,-23,-13],hipR:[-5,0,0],chest:[-34,0,0],neck:[-6,0,0],gaze:[1,-8,0,0],split:4.5,rift:6,eye:.35,handR:[56,86,-50],handL:[-55,80,-46],clawsR:26,clawsL:26,wristR:[40,0,0],wristL:[40,0,0]},
  {t:4.2,hip:[0,-15,-7],chest:[-18,0,0],neck:[0,0,0],gaze:[.5,-6,0,-14],split:1,handR:[36,56,-34],handL:[-34,51,-31],clawsR:0,clawsL:0,elbowR:[1,-.7,.3,.7],elbowL:[-1,-.7,.3,.7],footL:[0,0,-20,0]},
  {t:4.42,footL:[0,6,-8,12]},{t:4.6,hip:[0,-4,-1],chest:[-4,0,0],gaze:[0,-6,0,-30],handR:[15,32,-14],handL:[-14,28,-13],elbowR:[1,-.7,.3,0],elbowL:[-1,-.7,.3,0],wristR:[4,0,0],wristL:[4,0,0],rift:1,footL:[0,0,0,0]},
 ],{own:(t,c)=>{const on=ease((t-1.7)/.3)*ease((4.1-t)/.3);c.split=[c.split[0]+.6*Math.sin(t*9)*on];c.clawsR=[c.clawsR[0]+7*Math.sin(t*5)*on];c.clawsL=[c.clawsL[0]+7*Math.sin(t*5+1.6)*on]}});

 // One hand after another goes up behind the head, takes an orb out of the dark there and lets it go forward, like
 // someone sowing.
 const orbs=(L,list)=>{const poses=[{t:0,handR:[...R0],handL:[...L0]}];
  list.forEach((at,i)=>{const s=i%2?-1:1,k=s>0?'R':'L',H=s>0?R0:L0,first=!i,last=i==list.length-1,X=v=>s*v,before=at-(first?1.3:.86);
   // a hand that throws again swings through below and never hangs down first
   const again=i>1,more=i+2<list.length;
   poses.push(!again&&{t:before+.04,['hand'+k]:[...H],['elbow'+k]:[X(1),-.3,.4,0],['claws'+k]:0,['wrist'+k]:[0,0,0]},
    {t:at-(first?.75:.5),['hand'+k]:[X(44),70,16],['elbow'+k]:[X(1),-.3,.4,1]},
    {t:at-(first?.3:.2),hip:[X(-5),-7,7],hipR:[3,X(-10),X(3)],chest:[10,X(-20),X(-8)],neck:[-5,X(16),X(6)],['hand'+k]:[X(30),134,20],['wrist'+k]:[-30,0,0],['claws'+k]:14},
    {t:at-.1,['hand'+k]:[X(28),141,2],['claws'+k]:-52,rift:1},
    {t:at+.02,['hand'+k]:[X(28),132,-34],['wrist'+k]:[20,0,0],['claws'+k]:28,rift:4},
    {t:at+.2,hip:[X(4),-15,-8],hipR:[-4,X(10),X(-3)],chest:[-20,X(18),X(6)],neck:[18,X(-12),0],['hand'+k]:[X(20),74,-78],['elbow'+k]:[X(1),.2,.2,1],['wrist'+k]:[10,0,0],rift:2.5},
    {t:at+.42,['hand'+k]:[X(17),36,-44],['elbow'+k]:[X(1),.2,.2,.7]},
    !more&&{t:at+.62,['hand'+k]:[...H],['elbow'+k]:[X(1),-.3,.4,0],['wrist'+k]:[0,0,0],['claws'+k]:0},more&&{t:at+.5,['wrist'+k]:[0,0,0],['claws'+k]:0});
   if(last)poses.push({t:at+.62,hip:[X(1),-9,-3],hipR:[-1,0,0],chest:[-8,X(3),0],neck:[7,0,0],rift:1})});
  return clip(L,poses.filter(Boolean),{late:.1})};
 A.rift_orbs=orbs(3.7,[1.3,1.9,2.5]);A.rift_orbs_enraged=orbs(4.9,[1.3,1.9,2.5,3.1,3.7]);

 // It gathers itself in, down to the ground, hands on its wound; then it opens, and goes on opening until it stands
 // wider and taller than it ever does.
 A.enrage=clip(3,[
  {t:.4,hip:[0,-10,4],chest:[-14,0,0],neck:[8,0,0],handR:[26,40,-30],handL:[-25,37,-28],wristR:[10,0,0],wristL:[10,0,0]},
  {t:1,hip:[0,-31,8],hipR:[-8,0,0],chest:[-42,0,0],neck:[-14,0,0],handR:[9,42,-42],handL:[-9,38,-40],elbowR:[1,-.1,.2,1],elbowL:[-1,-.1,.2,1],wristR:[10,0,0],wristL:[10,0,0],clawsR:-46,clawsL:-46,eye:.3,rift:-1.5},
  {t:1.26,hip:[0,-34,8],hipR:[-9,0,0],chest:[-46,0,0],neck:[-18,0,0],handR:[8,40,-41],handL:[-8,36,-39],elbowR:[1,-.1,.2,1],elbowL:[-1,-.1,.2,1]},
  {t:1.42,hip:[0,-12,4],hipR:[0,0,0],chest:[-4,0,0],neck:[10,0,0],handR:[46,92,-36],handL:[-45,88,-34],elbowR:[.3,-1,.3,1],elbowL:[-.3,-1,.3,1],wristR:[10,0,0],wristL:[10,0,0],clawsR:36,clawsL:36,rift:9,split:5,eye:2,gaze:[0,10,0,-30]},
  {t:1.75,hip:[2,0,2],hipR:[6,-3,1],chest:[19,-6,-3],neck:[17,-6,5],gaze:[1,20,0,-12],handR:[70,140,2],handL:[-67,132,4],wristR:[0,0,0],wristL:[0,0,0],split:4.5},
  {t:2.1,hip:[-2,0,2],hipR:[6,3,-1],chest:[21,6,3],neck:[19,6,-5],gaze:[1,22,0,10],handR:[73,130,10],handL:[-70,140,8],split:5.5,rift:7,clawsR:28,clawsL:28},
  {t:2.5,hip:[0,-7,0],hipR:[0,0,0],chest:[-4,0,0],neck:[4,0,0],gaze:[.3,4,0,-20],handR:[44,70,-22],handL:[-42,64,-20],split:1,rift:3,elbowR:[1,-.4,.3,.8],elbowL:[-1,-.4,.3,.8]},
  {t:2.8,hip:[0,-3,0],chest:[-3,0,0],neck:[2,0,0],gaze:[0,0,0,-30],handR:[14,31,-10],handL:[-13,27,-10],clawsR:0,clawsL:0,elbowR:[1,-.4,.3,0],elbowL:[-1,-.4,.3,0],eye:1.2},
 ],{own:(t,c)=>{const on=swell(t,1.4,1.7,2.4);c.head=add(c.head,[0,0,Math.sin(t*30)*4*on]);c.clawsR=[c.clawsR[0]+6*Math.sin(t*24)*on];c.clawsL=[c.clawsL[0]+6*Math.sin(t*24+1)*on]}});

 // Sightless. The whole height of it comes down, and both hands lie over the face like leaves.
 const LOW={hip:[0,-20,4],hipR:[-4,0,0],chest:[-32,0,0],neck:[-8,0,0],head:[0,0,0],eye:[.1]},HP=m.bones.find(b=>b.name=='head').pivot;
 const over=(c,s)=>{const q={...LOW,hip:c.hip,hipR:c.hipR,chest:c.chest,neck:c.neck,head:c.head};return b.where(q,'head',add(HP,s>0?[6,-7,-11]:[-6,-9,-9]))};
 /** Which way a hand lies there: up the face, its palm on it, whichever way the head is turned. */
 const lies=(c,s)=>{const q={...LOW,hip:c.hip,hipR:c.hipR,chest:c.chest,neck:c.neck,head:c.head},o=b.where(q,'head',HP),way=d=>b.where(q,'head',add(HP,d)).map((v,i)=>v-o[i]);return[...way([-.25*s,1,.05]),...way([0,-.05,1])]};
 const COVER={hangR:0,hangL:0,palmR:lies(LOW,1),palmL:lies(LOW,-1),elbowR:[1,-.4,0,1],elbowL:[-1,-.4,0,1],clawsR:[-8],clawsL:[-8]};
 const blind={...LOW,...COVER,handR:over(LOW,1),handL:over(LOW,-1)};
 /** Hands that go with the face as far as k says. */
 const cover=(c,k,only)=>{if(k>0)for(const[n,s]of[['R',1],['L',-1]])if(!only||only==n){const g=over(c,s),w=lies(c,s);c['hand'+n]=c['hand'+n].map((v,i)=>v+(g[i]-v)*k);c['palm'+n]=c['palm'+n].map((v,i)=>v+(w[i]-v)*k)}};
 A.eye_seals=clip(1.8,[
  // which way they will lie: until then they hang from the arm
  {t:.02,palmR:COVER.palmR,palmL:COVER.palmL},
  {t:.25,hip:[0,-2,5],hipR:[3,0,0],chest:[10,4,2],neck:[-14,-6,-8],head:[0,0,-14],eye:1.4,rift:3,handR:[20,32,-12],handL:[-19,29,-10],hangR:1,hangL:1},
  {t:.6,hip:[0,-8,5],chest:[2,0,0],neck:[-16,0,0],handR:[44,92,-46],handL:[-42,86,-42],hangR:.6,hangL:.6,elbowR:[1,-.4,0,1],elbowL:[-1,-.4,0,1],clawsR:20,clawsL:20},
  {t:.95,hip:[0,-15,5],chest:[-20,0,0],neck:[-12,0,0],eye:.1,rift:0,hangR:0,hangL:0,clawsR:-8,clawsL:-8},
  {t:1.4,hip:[0,-23,4],hipR:[-5,0,0],chest:[-37,0,0],neck:[-6,0,0]},
 ],{to:blind,loop:'hold',own:(t,c)=>cover(c,ease((t-.5)/.45))});
 A.sightless=clip(5,[{t:0,...blind}],{loop:'loop',own:(t,c)=>{const w=sin(t,5),e=Math.cos(2*Math.PI*t/5);
  c.hip=add(c.hip,[w*4,(e-1)*1.6,0]);c.hipR=add(c.hipR,[0,-w*4,w*2]);c.chest=add(c.chest,[(e-1)*2.5,w*9,sin(t,5,-.05)*-4]);c.neck=add(c.neck,[(1-e)*2,w*9,w*8]);c.head=add(c.head,[0,0,w*9]);
  c.clawsR=[-8-9*(1-Math.cos(4*Math.PI*t/5))/2];c.clawsL=[-8-9*(1-Math.cos(4*Math.PI*t/5))/2];cover(c,1)}});
 // One hand never leaves the face.
 A.sightless_swipe=clip(2.55,rake.map(({handL,...p})=>({...p,...(p.t>2&&p.handR&&{handR:undefined}),...(p.chest&&{chest:add(p.chest,[-6,0,0])})})).concat([{t:.25,hangR:1,palmR:[0,-1,0,0,0,1]},{t:2.1,hangR:1,handR:[28,58,-52]},{t:2.4,hangR:0,palmR:COVER.palmR}]),
  {from:blind,to:blind,own:(t,c)=>{cover(c,1,'L');cover(c,Math.max(1-ease(t/.35),ease((t-2.1)/.4)),'R')}});
 A.sightless_walk=gait('walk',{hands:true,pose:{...COVER,eye:.1},own:(u,c)=>{const w=Math.sin(2*Math.PI*u);c.hip[1]-=6;c.chest=add(c.chest,[-20,0,0]);c.neck=add(c.neck,[-12,5*w,7*w]);c.head=add(c.head,[0,0,8*w]);cover(c,1)}});
 A.eye_opens=clip(2,[{t:0,...blind},{t:.6,hip:[0,-26,5],hipR:[-6,0,0],chest:[-41,0,0],neck:[-12,0,0]},{t:.98,hip:[0,-20,4],chest:[-28,0,0],neck:[-8,0,0],eye:.1,hangR:0,hangL:0,clawsR:-14,clawsL:-14},
  {t:1.22,hip:[0,-7,1],chest:[-4,0,0],neck:[4,0,0],eye:1.8,rift:5,handR:[52,104,-42],handL:[-50,97,-38],hangR:1,hangL:1,palmR:COVER.palmR,palmL:COVER.palmL,clawsR:30,clawsL:30,elbowR:[1,-.6,.2,1],elbowL:[-1,-.6,.2,1]},
  {t:1.45,hip:[0,-1,2],hipR:[2,0,0],chest:[9,0,0],neck:[8,3,4],head:[0,0,10],handR:[50,74,-14],handL:[-48,68,-10]},
  {t:1.85,hip:[0,-2,0],handR:[14,31,-8],handL:[-13,27,-8],hangR:1,hangL:1,palmR:COVER.palmR,palmL:COVER.palmL,elbowR:[1,-.6,.2,0],elbowL:[-1,-.6,.2,0],clawsR:0,clawsL:0,rift:1}],
  {from:blind,own:(t,c)=>cover(c,1-ease((t-.95)/.22))});

 // A blow goes up through it like a wave through a rope. It takes a step to stay up.
 A.hurt=clip(1.7,[
  {t:.25,hip:[-4,-5,5],hipR:[5,-8,3],chest:[8,-12,6],neck:[4,4,2],split:1.5,rift:3,footR:[0,0,0,0]},{t:.32,footR:[2,6,6,10],handR:[20,32,4],handL:[-21,30,-20]},
  {t:.45,neck:[-16,-14,-12],head:[0,0,18],footR:[4,0,12,0]},{t:.7,hip:[4,-10,5],hipR:[-3,6,-3],chest:[-12,10,-6],neck:[8,8,4],handR:[8,30,-26],handL:[-7,28,4],rift:1.5,split:.4},
  {t:.95,neck:[14,10,10],head:[0,0,-14],footR:[4,0,12,0]},{t:1.15,footR:[2,5,5,10],hip:[1,-5,2]},{t:1.32,footR:[0,0,0,0],chest:[-3,2,0],neck:[-3,-3,-3],handR:[13,28,-4],handL:[-13,26,-12],hip:[0,-3,0]},
 ]);

 // What it held together lets go: the arms first, then one knee, then the other, then the back, joint by joint, and the
 // long neck lays the head down last of all.
 A.death=clip(4.6,[
  {t:.4,hip:[0,1,4],hipR:[4,0,0],chest:[14,0,0],neck:[14,0,0],head:[0,0,24],handR:[34,74,-26],handL:[-32,68,-24],clawsR:20,clawsL:20,rift:7,split:4,eye:2},
  {t:.85,handR:[17,31,-2],handL:[-24,40,2],clawsR:-16,clawsL:-10,hip:[2,-6,3],chest:[2,-6,-5],neck:[-4,6,8],rift:3,split:1,eye:1,footR:[0,0,0,0],kneeR:[0,0,0,0]},
  {t:1.25,hip:[9,-22,4],hipR:[-2,-10,-8],chest:[-8,-10,-12],neck:[-14,-4,-10],handR:[27,18,-12],handL:[-20,30,-8],footR:[2,2,14,36],footL:[0,0,0,0],kneeR:[.3,0,-1,1],kneeL:[0,0,0,0]},
  {t:1.7,hip:[7,-35,6],hipR:[2,-6,-6],chest:[-12,4,4],neck:[-10,8,14],head:[0,0,-14],handR:[34,8,-14],handL:[-27,18,-10],footR:[3,3,31,66],footL:[-2,2,16,40],kneeL:[-.4,0,-1,1],eye:.8,rift:4},
  {t:2.15,hip:[4,-39,4],hipR:[-6,-4,-4],chest:[-32,6,4],neck:[-16,-6,-8],handR:[36,5,-34],handL:[-32,6,-30],elbowR:[1,.5,0,1],elbowL:[-1,.5,0,1],wristR:[40,0,0],wristL:[40,0,0],footL:[-3,4,32,66]},
  {t:2.65,hip:[4,-47,-2],hipR:[-34,-4,-6],chest:[-38,4,-4],neck:[-6,0,0],handR:[44,4,-58],handL:[-40,4,-52],eye:.5,footR:[5,3,44,80],footL:[-6,3,42,80]},
  {t:2.95,hip:[4,-50.5,-6],hipR:[-46,-4,-8],chest:[-37,3,-5],neck:[14,0,-6],head:[0,0,8],rift:2,eye:.35,split:.5},
  {t:3.4,neck:[2,-10,-16],head:[0,0,-20],clawsR:6,clawsL:6,eye:.15,split:2.5},
  {t:4.6,hip:[4,-51,-6],hipR:[-46,-4,-8],chest:[-37,3,-5],neck:[2,-10,-17],head:[0,0,-22],handR:[46,4,-60],handL:[-42,4,-54],elbowR:[1,.5,0,1],elbowL:[-1,.5,0,1],wristR:[40,0,0],wristL:[40,0,0],kneeR:[.3,0,-1,1],kneeL:[-.4,0,-1,1],footR:[5,3,44,80],footL:[-6,3,42,80],clawsR:3,clawsL:3,rift:1,split:3,eye:.05},
 ],{loop:'hold',to:null,late:.13});

 // It is there already, folded up small on the floor; and then it unfolds, and it does not stop for a long time.
 A.spawn=(()=>{const F={hip:[0,-42,8],hipR:[-14,0,0],chest:[-62,0,0],neck:[-44,0,0],head:[0,0,20],eye:.1,handR:[26,5,-34],handL:[-25,5,-30],elbowR:[1,.6,0,1],elbowL:[-1,.6,0,1],wristR:[40,0,0],wristL:[40,0,0],clawsR:-20,clawsL:-20};
  return clip(3.2,[{t:0,...F},{t:.5,hip:[0,-43,8],chest:[-66,0,0],handR:F.handR,handL:F.handL,clawsR:-6,clawsL:-6},{t:1.3,hip:[2,-24,6],hipR:[-8,4,0],chest:[-50,4,0],neck:[-48,0,0],eye:.1,handR:[27,7,-30],handL:[-26,6,-28]},
   {t:1.9,hip:[-1,-6,2],hipR:[0,-3,0],chest:[-24,-4,0],neck:[-36,0,0],head:[0,0,16],handR:[24,24,-26],handL:[-24,22,-24],elbowR:[1,.6,0,.6],elbowL:[-1,.6,0,.6],wristR:[10,0,0],wristL:[10,0,0]},
   {t:2.4,hip:[0,1,2],chest:[10,0,0],neck:[-8,4,4],eye:1.8,rift:6,split:2,handR:[34,44,-6],handL:[-32,40,-6],clawsR:22,clawsL:22,elbowR:[1,.6,0,0],elbowL:[-1,.6,0,0]},{t:2.75,neck:[10,-4,-6],head:[0,0,-14],chest:[5,0,0]},{t:3,handR:[13,29,-6],handL:[-13,26,-6],clawsR:0,clawsL:0,rift:1,split:0,neck:[2,0,0]}],{from:F})})();

 m.body=b;return A}
