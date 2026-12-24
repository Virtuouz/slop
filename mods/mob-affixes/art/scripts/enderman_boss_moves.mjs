// How the two enderman bosses move (#37). Stillness, then one thing too sudden. Every move strikes at the second the
// server says. Feet and hands are placed first and the limbs follow, so nothing slides. +x swings a hanging limb forward.
import{reach}from'./enderman_moves.mjs';
import{wave}from'./kit.mjs';
const SIDES=[[1,'right'],[-1,'left']];
const bone=(m,n)=>m.bones.find(b=>b.name==n);
const K=(...ks)=>ks.map(([t,v])=>[+t.toFixed(4),v||[0,0,0]]);
const R=(...ks)=>({r:K(...ks)}),P=(...ks)=>({p:K(...ks)});
const only=(m,o)=>Object.fromEntries(Object.entries(o).filter(([b])=>bone(m,b)));
const once=(m,length,keys)=>({length,loop:'once',keys:only(m,keys)});
const cloths=m=>m.bones.filter(b=>/^(mantle|waist)_/.test(b.name)&&b.cubes.length);
/** The shroud: a flare at each time, the harder the further from the middle. */
const flare=(m,list)=>Object.fromEntries(cloths(m).map(b=>{const s=Math.sign(b.pivot[0])||1,back=b.pivot[2]>0?-1:1,side=/side/.test(b.name);
 return[b.name,{r:list.map(([t,a])=>[t,side?[0,0,s*a]:[back*a,0,s*a*.3]])}]}));

/** boss: speed in pixels a second, half the stride, how long each foot stands, the crouch, and what walks. */
export const GAITS={colossus:{speed:72,half:26,share:.62,drop:5,limbs:[['foot_left',0],['hand_left',.25],['foot_right',.5],['hand_right',.75]]},
 star:{speed:80,half:28,share:.6,drop:11,limbs:[['foot_left',0],['foot_right',.5]]},
 // provoked, which is how it fights: longer, faster, lower
 colossus_run:{speed:140,half:32,share:.48,drop:8,limbs:[['foot_left',0],['hand_left',.18],['foot_right',.5],['hand_right',.68]]},
 star_run:{speed:140,half:36,share:.45,drop:15,limbs:[['foot_left',0],['foot_right',.5]]}};
function walk(m,kind){const{speed,half,share,drop,limbs}=GAITS[kind],len=+(2*half/(share*speed)).toFixed(3),N=24,keys={},quad=kind.startsWith('colossus'),lean=kind=='star_run'?-20:kind=='star'?-9:0;
 const times=[...Array(N+1)].map((_,i)=>+(len*i/N).toFixed(4));
 // the weight comes down as each one lands: the body drops, rolls over to it and catches itself
 const body=times.map((t,i)=>{let dip=0,roll=0;for(const[end,off]of limbs){const u=((i/N-off)%1+1)%1,s=end.endsWith('right')?-1:1,w=end.startsWith('foot')?1:.7;
   if(u<.16)dip=Math.max(dip,Math.sin(u/.16*Math.PI)*w);if(u>=share)roll+=s*w*Math.sin((u-share)/(1-share)*Math.PI)}
  return{t,p:[roll*(quad?1.6:1),-drop-dip*(quad?3:2.4),0],r:[0,0,roll*(quad?2.6:1.8)],nod:dip}});
 keys.root={p:body.map(b=>[b.t,b.p])};
 keys.torso={r:body.map(b=>[b.t,[lean-b.nod*3,b.r[2]*1.2,b.r[2]]])};
 // the head stays where it was while everything under it heaves
 keys.neck={r:body.map(b=>[b.t,[-lean*.7+b.nod*3,-b.r[2]*1.2,-b.r[2]*1.6]])};
 for(const[end,off]of limbs){const hand=end.startsWith('hand'),n=end.split('_')[1],A=bone(m,end).pivot,upper=(hand?'arm_':'leg_')+n,lower=(hand?'forearm_':'shin_')+n;
  const out=[[],[],[]];let guess=hand?[0,0]:[10,-15];
  times.forEach((t,i)=>{const u=((i/N-off)%1+1)%1,swing=u>=share,w=swing?(u-share)/(1-share):u/share;
   const z=A[2]+(swing?half-2*half*(w*w*(3-2*w)):-half+2*half*w),y=A[1]+(swing?Math.sin(Math.PI*w)*(hand?11:quad?9:14):0);
   const base={root:{p:body[i].p},torso:{r:keys.torso.r[i][1]}};
   const o=reach(m,hand?[[upper,0,guess[0],-80,80],[lower,0,guess[1],-90,90]]:[[upper,0,guess[0],-85,85],[lower,0,guess[1],-120,30]],end,[A[0],y,z],base);
   guess=[o[upper][0],o[lower][0]];out[0].push([t,o[upper]]);out[1].push([t,o[lower]]);
   // the sole or the palm stays level on the ground, and trails as it is lifted
   const turn=-(guess[0]+guess[1])-keys.torso.r[i][1][0]*(hand?1:0);out[2].push([t,[+(turn-(swing?Math.sin(Math.PI*w)*25:0)).toFixed(1),0,0]])});
  keys[upper]={r:out[0]};keys[lower]={r:out[1]};keys[end]={r:out[2]}}
 if(!quad)for(const[s,n]of SIDES){keys['arm_'+n]={r:[0,.25,.5,.75,1].map(u=>[+(len*u).toFixed(4),[Math.sin(u*2*Math.PI)*-s*8+5,0,s*4]])};keys['forearm_'+n]={r:K([0,[8,0,0]],[len,[8,0,0]])}}
 for(const b of cloths(m)){const back=b.pivot[2]>0?-1:1,side=/side/.test(b.name),s=Math.sign(b.pivot[0])||1,ph=b.pivot[0]*.7+b.pivot[2];
  keys[b.name]={r:[0,.25,.5,.75,1].map(u=>{const v=Math.sin(u*2*Math.PI+ph)-Math.sin(ph);return[+(len*u).toFixed(4),side?[0,0,s*(4+v*2)]:[back*(10+v*3),0,0]]})}}
 return{length:len,loop:'loop',keys:only(m,keys)}}

/** Puts hands where a move wants them: list is [time, target or null, wrist turn], base(t) the body at that time. */
function hands(m,keys,n,list){const out={['arm_'+n]:[],['forearm_'+n]:[],['hand_'+n]:[]};let guess=[20,0,0];
 for(const[t,target,wrist,base]of list){let o=null;if(target){o=reach(m,[['arm_'+n,0,guess[0],-160,170],['arm_'+n,2,guess[2],-100,100],['forearm_'+n,0,guess[1],-110,120]],'hand_'+n,target,base||{});guess=[o['arm_'+n][0],o['forearm_'+n][0],o['arm_'+n][2]]}
  out['arm_'+n].push([t,o?o['arm_'+n]:[0,0,0]]);out['forearm_'+n].push([t,o?o['forearm_'+n]:[0,0,0]]);out['hand_'+n].push([t,wrist||[0,0,0]])}
 for(const[b,ks]of Object.entries(out))keys[b]={r:ks}}

function hurt(m,quad){const k={torso:R([0],[.05,[quad?6:11,0,4]],[.18,[quad?5:10,0,3]],[.4]),neck:R([0],[.05,[-8,0,-10]],[.18,[-7,0,-9]],[.4]),head:R([0],[.05,[0,0,16]],[.18,[0,0,14]],[.4])};
 for(const[s,n]of SIDES){k['head_'+n]=P([0],[.05,[s*1.6,0,0]],[.18,[s*1.4,0,0]],[.35]);k['rift_'+n]=P([0],[.05,[s*1.5,0,0]],[.4])}
 return once(m,.4,k)}
/** It goes still, and then is drawn into its own chest. Over before the body is removed. */
function death(m,quad){const y=quad?58:84,k={torso:R([0],[.05,[quad?10:16,0,0]],[.4,[quad?10:16,0,0]],[.9,[quad?-24:-40,0,12]]),neck:R([0],[.05,[0,0,20]],[.4,[0,0,20]],[.9,[-30,0,40]]),
  root:{s:[[0,1],[.45,1],[.62,.75],[.78,.3],[.9,.03]],p:K([0],[.45],[.62,[0,y*.25,0]],[.78,[0,y*.7,0]],[.9,[0,y*.97,0]])}};
 for(const[s,n]of SIDES){k['arm_'+n]=R([0],[.4],[.65,[30,0,-s*18]],[.9,[60,0,-s*30]]);k['forearm_'+n]=R([0],[.4],[.65,[40,0,0]],[.9,[80,0,0]]);
  k['leg_'+n]=R([0],[.4],[.65,[25,0,s*6]],[.9,[50,0,s*10]]);k['shin_'+n]=R([0],[.4],[.65,[-50,0,0]],[.9,[-90,0,0]]);k['rift_'+n]=P([0],[.05,[s*3,0,0]],[.9,[s*4,0,0]])}
 return{length:.9,loop:'hold',keys:only(m,k)}}

/** Provoked: it lies over walking and standing, so it keys nothing those move. The wound of the chest stays open and
 * the face will not hold still. Without this the old model's enrage loop would stand in and pin the arms. */
function angry(m){const L=1.6,k={head:R([0],[1,[0,0,0]],[1.04,[0,0,14]],[1.09],[1.13,[0,0,-12]],[1.18],[L]),chest_eye:{s:[[0,1.3],[.8,1.45],[L,1.3]]}};
 for(const[s,n]of SIDES){k['rift_'+n]=P([0,[s*2,0,0]],[1,[s*2,0,0]],[1.08,[s*3,0,0]],[L,[s*2,0,0]]);
  k['head_'+n]=P([0,[s*1.2,0,0]],[1,[s*1.2,0,0]],[1.06,[s*2,0,0]],[1.2,[s*1.2,0,0]],[L,[s*1.2,0,0]])}
 return{length:L,loop:'loop',keys:only(m,k)}}

/** The Colossus. Its hands are its front feet, so a blow is one of them leaving the floor. */
export function colossusMoves(m){const A=bone(m,'hand_right').pivot,B=bone(m,'hand_left').pivot;
 const idle=(()=>{const L=8,k={torso:{r:wave(L,(a,c)=>[(c-1)*-.7,0,0],8)},
   // nothing, then the hanging head swings round to you all at once, and the lids of the chest part a hair later
   neck:R([0],[4.6],[4.72,[0,0,24]],[6.3,[0,0,24]],[7.6],[L]),head:R([0],[4.6],[4.7,[0,0,-30]],[4.82,[0,0,-22]],[6.3,[0,0,-22]],[7.6],[L]),
   chest_eye:{s:[[0,1],[4.9,1],[5,1.35],[6,1.35],[6.15,1],[L,1]]},hand_right:R([0],[2.3],[2.38,[-24,0,0]],[2.5],[L])};
  for(const[s,n]of SIDES)k['rift_'+n]=P([0],[4.9],[5,[s*2.2,0,0]],[6,[s*2.2,0,0]],[6.2],[L]);
  Object.assign(k,flare(m,[[0,0],[2.7,2],[5.4,0],[L,0]]));return{length:L,loop:'loop',keys:only(m,k)}})();
 // swipe, 0.5: the whole front rises off one hand, which goes high and wide, and comes across at head height
 const swipe=(()=>{const L=1.15,up={torso:{r:[9,-14,-6]}},hit={root:{p:[0,-7,-8]},torso:{r:[-14,18,6]}},k={root:P([0],[.36],[.5,[0,-7,-8]],[.7,[0,-7,-8]],[L]),
   torso:R([0],[.3,[9,-14,-6]],[.4,[10,-15,-6]],[.5,[-14,18,6]],[.7,[-13,17,6]],[L]),neck:R([0],[.4,[-6,14,0]],[.5,[10,-20,0]],[.7,[9,-18,0]],[L])};
  hands(m,k,'right',[[0],[.3,[34,66,-20],[-30,0,0],up],[.4,[36,68,-18],[-35,0,0],up],[.5,[2,26,-58],[25,0,0],hit],[.62,[-22,20,-46],[30,0,0],hit],[.75,[-22,20,-46],[30,0,0],hit],[L]]);
  return once(m,L,{...k,...flare(m,[[0,0],[.4,-6],[.55,20],[.75,12],[L,0]])})})();
 // veil, 1.5: it folds down into itself and shakes, then the arms are wide and it has already struck
 const veil=(()=>{const L=2.3,low={root:{p:[0,-16,6]},torso:{r:[-12,0,0]}},out={root:{p:[0,-4,-6]},torso:{r:[8,0,0]}},shake=[...Array(9)].map((_,i)=>[.7+i*.08,[-12+(i%2?2.5:-1),0,i%2?3:-3]]);
  const k={root:P([0],[.6,[0,-16,6]],[1.36,[0,-18,7]],[1.5,[0,-4,-6]],[1.75,[0,-6,-6]],[L]),torso:R([0],[.6,[-12,0,0]],...shake,[1.5,[8,0,0]],[1.75,[6,0,0]],[L]),
   neck:R([0],[.6,[-26,0,0]],[1.36,[-30,0,0]],[1.5,[24,0,0]],[1.75,[22,0,0]],[L])};
  for(const[s,n]of SIDES){hands(m,k,n,[[0],[.6,[s*8,16,-20],[0,0,0],low],[1.36,[s*6,18,-18],[0,0,0],low],[1.5,[s*34,48,-30],[-20,0,s*18],out],[1.62,[s*6,26,-56],[35,0,0],out],[1.85,[s*5,24,-54],[30,0,0],out],[L]]);
   k['rift_'+n]=P([0],[1.36],[1.5,[s*5,0,0]],[1.85,[s*4,0,0]],[L]);k['leg_'+n]=R([0],[.6,[16,0,s*4]],[1.36,[18,0,s*4]],[1.5],[L]);k['shin_'+n]=R([0],[.6,[-28,0,0]],[1.36,[-30,0,0]],[1.5],[L])}
  return once(m,L,{...k,...flare(m,[[0,0],[.6,-7],[1.36,-9],[1.5,30],[1.75,24],[L,0]])})})();
 // void pull, 1.5: it rears up off its hands, spreads them, and the eye in its chest opens
 const pull=(()=>{const L=2.5,up={root:{p:[0,2,8]},torso:{r:[24,0,0]}},drag={root:{p:[0,-9,4]},torso:{r:[2,0,0]}};
  const k={root:P([0],[.9,[0,2,8]],[1.38,[0,3,9]],[1.5,[0,-9,4]],[2,[0,-9,4]],[L]),torso:R([0],[.9,[22,0,0]],[1.38,[25,0,0]],[1.5,[2,0,0]],[2,[2,0,0]],[L]),
   neck:R([0],[.9,[-22,0,14]],[1.38,[-26,0,16]],[1.5,[14,0,0]],[2,[14,0,0]],[L]),chest_eye:{s:[[0,1],[.5,1],[.9,1.3],[1.38,1.4],[1.5,1.9],[2,1.9],[L,1]]}};
  for(const[s,n]of SIDES){hands(m,k,n,[[0],[.9,[s*38,60,-24],[-15,0,s*25],up],[1.38,[s*40,66,-22],[-20,0,s*28],up],[1.5,[s*24,14,-30],[20,0,0],drag],[2,[s*20,12,-26],[25,0,0],drag],[L]]);
   k['rift_'+n]=P([0],[.6],[.9,[s*3,0,0]],[1.38,[s*4,0,0]],[1.5,[s*6,0,0]],[2,[s*6,0,0]],[L])}
  return once(m,L,{...k,...flare(m,[[0,0],[.9,8],[1.38,12],[1.5,34],[2,28],[L,0]])})})();
 return{idle,walk:walk(m,'colossus'),run:walk(m,'colossus_run'),angry:angry(m),attack:swipe,swipe,veil,void_pull:pull,hurt:hurt(m,true),death:death(m,true)}}

/** The Star-Eater. It stands very straight and very still; to reach you it has to fold the whole way down. */
export function starMoves(m){const wound=(n,i)=>'finger_'+n+'_'+i;
 const idle=(()=>{const L=10,k={head:R([0],[3],[7.2,[2,0,14]],[7.3,[0,0,-16]],[8.4,[0,0,-16]],[9.6],[L]),neck:R([0],[3],[7.2,[0,0,3]],[7.3,[-4,0,-6]],[8.4,[-4,0,-6]],[9.6],[L]),
   chest_eye:{s:[[0,1],[5,1],[5.08,.15],[5.2,1],[7.3,1],[7.4,1.3],[8.4,1.3],[8.6,1],[L,1]]}};
  for(const[s,n]of SIDES){k['arm_'+n]={r:wave(L,(a,c)=>[0,0,s*(1-c)*1.2],8)};for(const i of[0,1])k[wound(n,i)]=R([0],[5.6+i*.3],[5.68+i*.3,[0,s*9,s*(i?-14:14)]],[6.4+i*.3,[0,s*9,s*(i?-14:14)]],[6.6+i*.3],[L])}
  Object.assign(k,flare(m,[[0,0],[4,1.5],[8,0],[L,0]]));return{length:L,loop:'loop',keys:only(m,k)}})();
 // the body at a lean forward over bent legs, so that the hands come down to a player
 const bow=(drop,x,y=0,z=0)=>({pose:{root:{p:[0,-drop,0]},torso:{r:[x,y,z]}},keys:(t)=>t});
 const legs=(k,list)=>{for(const[,n]of SIDES){const o={['leg_'+n]:[],['shin_'+n]:[],['foot_'+n]:[]};const A=bone(m,'foot_'+n).pivot;let guess=[0,0];
   for(const[t,drop]of list){const v=drop?reach(m,[['leg_'+n,0,drop*1.6,-85,85],['shin_'+n,0,-drop*3,-140,0]],'foot_'+n,A,{root:{p:[0,-drop,0]}}):null;guess=v?[v['leg_'+n][0],v['shin_'+n][0]]:[0,0];
    o['leg_'+n].push([t,[guess[0],0,0]]);o['shin_'+n].push([t,[guess[1],0,0]]);o['foot_'+n].push([t,[+(-guess[0]-guess[1]).toFixed(1),0,0]])}
   for(const[b,ks]of Object.entries(o))k[b]={r:ks}}};
 // swipe, 0.5: the knees go, the long arm comes back over and sweeps the floor in front
 const swipe=(()=>{const L=1.15,up=bow(8,-14,-18,-6).pose,hit=bow(20,-48,26,8).pose,k={root:P([0],[.36,[0,-8,0]],[.5,[0,-20,0]],[.72,[0,-20,0]],[L]),
   torso:R([0],[.36,[-14,-18,-6]],[.5,[-48,26,8]],[.72,[-46,24,8]],[L]),neck:R([0],[.36,[8,16,0]],[.5,[38,-24,0]],[.72,[36,-22,0]],[L])};
  legs(k,[[0,0],[.36,8],[.5,20],[.72,20],[L,0]]);
  hands(m,k,'right',[[0],[.3,[40,104,14],[-25,0,0],up],[.4,[42,108,16],[-30,0,0],up],[.5,[4,22,-58],[20,0,0],hit],[.62,[-30,24,-40],[30,0,0],hit],[.78,[-30,24,-40],[30,0,0],hit],[L]]);
  return once(m,L,{...k,...flare(m,[[0,0],[.4,-5],[.55,22],[.75,14],[L,0]])})})();
 // veil, 1.5: it draws itself up taller than it can be, shuddering, and is suddenly folded over you with both hands
 const veil=(()=>{const L=2.3,up=bow(0,9).pose,hit=bow(22,-52).pose,shake=[...Array(9)].map((_,i)=>[.7+i*.08,[9+(i%2?2:-1),i%2?5:-5,i%2?3:-3]]);
  const k={root:P([0],[.6,[0,4,0]],[1.36,[0,5,0]],[1.5,[0,-22,0]],[1.75,[0,-22,0]],[L]),torso:R([0],[.6,[9,0,0]],...shake,[1.5,[-52,0,0]],[1.75,[-50,0,0]],[L]),
   neck:R([0],[.6,[-20,0,18]],[1.36,[-24,0,22]],[1.5,[46,0,0]],[1.75,[44,0,0]],[L])};
  legs(k,[[0,0],[1.36,0],[1.5,22],[1.75,22],[L,0]]);
  for(const[s,n]of SIDES){hands(m,k,n,[[0],[.6,[s*30,100,0],[-20,0,s*15],up],[1.36,[s*36,116,4],[-30,0,s*20],up],[1.5,[s*22,40,-58],[10,0,s*20],hit],[1.62,[s*4,30,-56],[35,0,0],hit],[1.85,[s*4,30,-54],[30,0,0],hit],[L]]);
   k['rift_'+n]=P([0],[1.36],[1.5,[s*7,0,0]],[1.85,[s*6,0,0]],[L])}
  return once(m,L,{...k,...flare(m,[[0,0],[.6,-4],[1.36,-6],[1.5,30],[1.75,22],[L,0]])})})();
 // void pull, 1.5: the two hands that held the wound shut let go of it
 const pull=(()=>{const L=2.5,k={root:P([0],[1.38],[1.5,[0,-7,0]],[2,[0,-7,0]],[L]),torso:R([0],[1.38,[7,0,0]],[1.5,[-13,0,0]],[2,[-13,0,0]],[L]),
   neck:R([0],[.9,[-14,0,-14]],[1.38,[-18,0,-16]],[1.5,[22,0,0]],[2,[22,0,0]],[L]),chest_eye:{s:[[0,1],[.6,1],[1.38,1.25],[1.5,2.1],[2,2.1],[L,1]]}};
  legs(k,[[0,0],[1.38,0],[1.5,7],[2,7],[L,0]]);
  for(const[s,n]of SIDES){k['rift_'+n]={p:K([0],[.6,[s*2,0,0]],[1.38,[s*4,0,-2]],[1.5,[s*15,0,-6]],[2,[s*15,0,-6]],[L]),r:K([0],[1.38],[1.5,[0,-s*30,s*8]],[2,[0,-s*30,s*8]],[L])};
   for(const i of[0,1])k[wound(n,i)]=R([0],[1.38,[0,0,0]],[1.5,[0,s*40,s*(i?-18:18)]],[2,[0,s*40,s*(i?-18:18)]],[L]);
   hands(m,k,n,[[0],[.9,[s*30,56,-14],[0,0,s*20],{}],[1.38,[s*36,66,-14],[0,0,s*25],{}],[1.5,[s*44,86,-20],[-30,0,s*35],{}],[2,[s*44,86,-20],[-30,0,s*35],{}],[L]])}
  return once(m,L,{...k,...flare(m,[[0,0],[1.38,6],[1.5,34],[2,30],[L,0]])})})();
 return{idle,walk:walk(m,'star'),run:walk(m,'star_run'),angry:angry(m),attack:swipe,swipe,veil,void_pull:pull,hurt:hurt(m,false),death:death(m,false)}}
