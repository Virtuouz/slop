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

/** Where the middle of the face is in a pose, in model pixels. */
function faceAt(m,pose){const b=bone(m,'head_right'),h=bone(m,'head').pivot,p=[h[0],h[1]+8,h[2]-5];m.pose=pose;const a=m.matrix(b);m.pose=null;
 return[0,1,2].map(i=>a[i*4]*p[0]+a[i*4+1]*p[1]+a[i*4+2]*p[2]+a[i*4+3])}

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
 return{length:len,loop:'loop',steps:limbs.map(([,off])=>Math.max(.02,+(off*len).toFixed(3))).sort((a,b)=>a-b),keys:only(m,keys)}}

/** Puts hands where a move wants them: list is [time, target or null, wrist turn], base(t) the body at that time. */
function hands(m,keys,n,list){const out={['arm_'+n]:[],['forearm_'+n]:[],['hand_'+n]:[]};let guess=[20,0,0];
 for(const[t,target,wrist,base]of list){let o=null;if(wrist?.hang!==undefined)guess=[130,0,0];if(target){o=reach(m,[['arm_'+n,0,guess[0],-160,170],['arm_'+n,2,guess[2],-100,100],['forearm_'+n,0,guess[1],-110,150],...(wrist?.hang===undefined?[]:[['forearm_'+n,2,0,-110,110]])],'hand_'+n,target,base||{});guess=[o['arm_'+n][0],o['forearm_'+n][0],o['arm_'+n][2]]}
  // {hang: x} turns the hand back against the arm, so that the claws keep that angle to the ground
  const turn=wrist?.hang===undefined?wrist||[0,0,0]:[+(wrist.hang-o['arm_'+n][0]-o['forearm_'+n][0]-(base?.torso?.r[0]||0)).toFixed(1),0,-o['arm_'+n][2]];
  out['arm_'+n].push([t,o?o['arm_'+n]:[0,0,0]]);out['forearm_'+n].push([t,o?o['forearm_'+n]:[0,0,0]]);out['hand_'+n].push([t,turn])}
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

/** The face turns, the tears, the scream, the weak state, the carried block and the arrival. */
function rest(m,quad){const item=n=>bone(m,'item_'+n).pivot,both=f=>{const k={};for(const[s,n]of SIDES)f(k,s,n);return k};
 const turn=bone(m,'head').rotation[2];// how far the face is from upright
 const right=-turn;
 // gaze, 1.5 and two seconds after: all else stops while the face comes round, the right way up, and then parts
 const gaze=(()=>{const L=4.2,k=both((k,s,n)=>{hands(m,k,n,quad?[[0],[1,[s*30,8,-20],[0,0,0],{}],[3.5,[s*30,8,-20],[0,0,0],{}],[L]]:[[0],[1.3,[s*34,40,-6],[0,0,s*20],{}],[3.5,[s*34,40,-6],[0,0,s*20],{}],[L]]);
    k['head_'+n]=P([0],[1.4,[s*.3,0,0]],[1.5,[s*4,0,0]],[3.5,[s*4,0,0]],[3.9]);k['claws_'+n]=R([0],[1.4,[15,0,0]],[1.5,[35,0,0]],[3.5,[35,0,0]],[L])});
  k.torso=R([0],[1.4,[quad?8:-12,0,0]],[3.5,[quad?8:-12,0,0]],[L]);
  k.neck=R([0],[1.4,[quad?30:24,0,quad?-6:0]],[3.5,[quad?30:24,0,quad?-6:0]],[L]);
  k.head={r:K([0],[.4,[0,0,right*.1]],[1.4,[0,0,right]],[3.5,[0,0,right]],[L]),s:[[0,1],[1.4,1],[1.5,1.3],[3.5,1.3],[3.9,1],[L,1]]};
  k.chest_eye={s:[[0,1],[1,.6],[1.5,.3],[3.5,.3],[L,1]]};return once(m,L,k)})();
 // orbs, 1: the hands go back over the shoulders, take hold of the dark there and pull it open
 const orbs=(()=>{const L=3,o={root:{p:[0,quad?-4:0,0]},torso:{r:[quad?6:-6,0,0]}},k=both((k,s,n)=>{const y=quad?84:132,x=quad?30:28;
    hands(m,k,n,[[0],[.6,[s*10,y,18],[-20,0,0],o],[.9,[s*8,y,20],[-20,0,0],o],[1,[s*x,y+4,14],[20,0,s*30],o],[2.6,[s*(x+3),y+6,14],[20,0,s*35],o],[L]]);
    k['claws_'+n]=R([0],[.6,[-50,0,0]],[.9,[-70,0,0]],[1,[35,0,0]],[2.6,[35,0,0]],[L]);k['rift_'+n]=P([0],[.9],[1,[s*4,0,0]],[2.6,[s*4,0,0]],[L])});
  k.torso=R([0],[.9,[quad?-8:-14,0,0]],[1,[quad?10:8,0,0]],[2.6,[quad?9:7,0,0]],[L]);
  k.neck=R([0],[.9,[quad?-18:14,0,0]],[1,[quad?10:-10,0,0]],[2.6,[quad?10:-10,0,0]],[L]);
  return once(m,L,{...k,...flare(m,[[0,0],[.9,-6],[1,24],[2.6,16],[L,0]])})})();
 // enrage, 1: it curls up round itself and then there is nothing of it that is not spread wide
 const enrage=(()=>{const L=1.8,curl={root:{p:[0,-10,0]},torso:{r:[-22,0,0]}},wide={root:{p:[0,0,6]},torso:{r:[24,0,0]}},k=both((k,s,n)=>{
    hands(m,k,n,[[0],[.7,[s*4,quad?34:64,-28],[-40,0,0],curl],[.9,[s*3,quad?32:60,-28],[-40,0,0],curl],[1,[s*(quad?44:52),quad?60:108,-6],[10,0,s*40],wide],[1.5,[s*(quad?46:54),quad?62:110,-4],[15,0,s*45],wide],[L]]);
    k['claws_'+n]=R([0],[.9,[-60,0,0]],[1,[40,0,0]],[1.5,[40,0,0]],[L]);
    k['head_'+n]=P([0],[.9],[1,[s*5,0,0]],[1.2,[s*4,0,0]],[1.3,[s*6,0,0]],[1.5,[s*5,0,0]],[L]);k['rift_'+n]=P([0],[.9],[1,[s*7,0,0]],[1.5,[s*7,0,0]],[L])});
  k.root=P([0],[.7,[0,-10,0]],[.9,[0,-11,0]],[1,[0,0,7]],[1.5,[0,0,7]],[L]);
  k.torso=R([0],[.7,[-22,0,0]],[.9,[-24,0,0]],[1,[24,0,0]],[1.15,[23,0,3]],[1.25,[25,0,-3]],[1.35,[24,0,2]],[1.5,[23,0,0]],[L]);
  k.neck=R([0],[.9,[-30,0,0]],[1,[quad?20:-16,0,0]],[1.5,[quad?20:-16,0,0]],[L]);
  k.chest_eye={s:[[0,1],[.9,.3],[1,1.9],[1.5,1.8],[L,1]]};
  return once(m,L,{...k,...flare(m,[[0,0],[.9,-9],[1,34],[1.5,26],[L,0]])})})();
 // Sightless: the hands go up and lie over the face, and the eye in the chest shuts
 const low={root:{p:[0,quad?-9:-18,0]},torso:{r:[quad?-6:-34,0,0]}},neck=quad?[6,0,0]:[30,0,0];
 const bowed={...low,neck:{r:neck}},at=faceAt(m,bowed);
 const cover=both((k,s,n)=>hands(m,k,n,[[0],[0.001,[at[0]+s*(quad?4:3),at[1]+(quad?5:13),at[2]-(quad?10:8)],{hang:quad?-75:0},bowed],[1]]));
 const covered=Object.fromEntries(Object.entries(cover).map(([b,c])=>[b,c.r[1][1]]));
 const held=(extra,L)=>({...Object.fromEntries(Object.entries(covered).map(([b,v])=>[b,R([0,v],[L,v])])),...extra});
 const closed=L=>({s:[[0,.1],[L,.1]]});
 const seals={length:.8,loop:'hold',keys:only(m,{...Object.fromEntries(Object.entries(covered).map(([b,v])=>[b,R([0],[.4,v],[.8,v])])),
  root:P([0],[.4,low.root.p],[.8,low.root.p]),torso:R([0],[.4,low.torso.r],[.8,low.torso.r]),neck:R([0],[.4,neck],[.8,neck]),chest_eye:{s:[[0,1],[.3,1],[.4,.1],[.8,.1]]}})};
 // listening: it stays low behind its hands, and the head goes quickly from one sound to another
 const listen=(()=>{const L=2.4,k=held({root:P([0,low.root.p],[L,low.root.p]),torso:R([0,low.torso.r],[1.2,low.torso.r.map((v,i)=>v+(i?0:3))],[L,low.torso.r]),
   neck:R([0,neck],[.5,neck],[.6,[neck[0]-6,24,0]],[1.4,[neck[0]-6,24,0]],[1.5,[neck[0]+4,-26,8]],[2.1,[neck[0]+4,-26,8]],[L,neck]),chest_eye:closed(L)},L);
  return{length:L,loop:'loop',keys:only(m,k)}})();
 // feeling its way: the walk, with the head sweeping and the eye shut
 const grope=(()=>{const w=walk(m,quad?'colossus':'star'),L=w.length;return{...w,keys:only(m,{...w.keys,neck:R([0,[quad?-4:14,-26,0]],[L/2,[quad?-4:14,26,0]],[L,[quad?-4:14,-26,0]]),chest_eye:closed(L)})}})();
 const opens={length:1,loop:'hold',keys:only(m,{...Object.fromEntries(Object.entries(covered).map(([b,v])=>[b,R([0,v],[.6,v],[.8,[0,0,0]],[1])])),
  root:P([0,low.root.p],[.6,low.root.p],[.8],[1]),torso:R([0,low.torso.r],[.6,low.torso.r],[.8,[8,0,0]],[1]),neck:R([0,neck],[.6,neck],[.8,[-8,0,0]],[1]),chest_eye:{s:[[0,.1],[.7,.1],[.8,1.7],[1,1]]}})};
 // carrying: the Colossus tucks the block under its face with one hand and goes on three; the Star-Eater holds it to its belly
 const carry=(()=>{const k={},sides=quad?[[1,'right']]:SIDES;for(const[s,n]of sides){const target=quad?[5,24,-30]:[s*7,66,-18];
    const o=reach(m,[['arm_'+n,0,20,-160,170],['arm_'+n,2,0,-100,100],['forearm_'+n,0,30,-20,150]],'item_'+n,target);
    k['arm_'+n]=R([0,o['arm_'+n]],[1,o['arm_'+n]]);k['forearm_'+n]=R([0,o['forearm_'+n]],[1,o['forearm_'+n]]);
    const curl=R([0,[quad?35:-30,0,0]],[1,[quad?35:-30,0,0]]);k['claws_'+n]=curl}
  return{length:1,loop:'loop',keys:only(m,k)}})();
 m.pose=carry.keys.arm_right&&Object.fromEntries(Object.entries(carry.keys).map(([b,c])=>[b,{r:c.r[0][1]}]));
 {const at=m.matrix(bone(m,'item_right')),p=item('right'),grip=[0,1,2].map(i=>at[i*4]*p[0]+at[i*4+1]*p[1]+at[i*4+2]*p[2]+at[i*4+3]);
  bone(m,'carried_block').pivot=[quad?+grip[0].toFixed(1):0,+grip[1].toFixed(1),+grip[2].toFixed(1)]}m.pose=null;
 // arriving, 2: it comes up out of the floor folded, head last to lift, and opens
 const spawn=(()=>{const L=2,sunk=quad?-66:-112,k=both((k,s,n)=>{k['arm_'+n]=R([0,[-20,0,s*40]],[1.2,[-30,0,s*50]],[1.7,[6,0,s*6]],[L]);k['forearm_'+n]=R([0,[110,0,0]],[1.2,[90,0,0]],[1.7,[0,0,0]],[L]);
    k['claws_'+n]=R([0,[-60,0,0]],[1.4,[35,0,0]],[L]);k['rift_'+n]=P([0],[1.6],[1.72,[s*6,0,0]],[L])});
  k.root=P([0,[0,sunk,0]],[.4,[0,sunk*.72,0]],[.55,[0,sunk*.7,0]],[1,[0,sunk*.34,0]],[1.15,[0,sunk*.32,0]],[1.6,[0,-6,0]],[L]);
  k.torso=R([0,[-30,0,0]],[1.2,[-24,0,0]],[1.7,[8,0,0]],[L]);k.neck=R([0,[-40,0,0]],[1.5,[-40,0,0]],[1.62,[14,0,0]],[L]);
  k.chest_eye={s:[[0,.1],[1.6,.1],[1.72,1.8],[L,1]]};return{length:L,loop:'once',keys:only(m,k)}})();
 return{void_gaze:gaze,rift_orbs:orbs,enrage,eye_seals:seals,sightless:listen,sightless_walk:grope,eye_opens:opens,carry,spawn}}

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
 // veil, 1.5: the arms open wide, close over the face like a curtain and hang there shaking; then it is torn open
 const veil=(()=>{const L=2.3,wide={root:{p:[0,-4,4]},torso:{r:[14,0,0]}},shut={root:{p:[0,-10,4]},torso:{r:[2,0,0]}},tremble=[...Array(5)].map((_,i)=>[.9+i*.1,[2+(i%2?2:-1),0,i%2?2:-2]]);
  const k={root:P([0],[.35,[0,-4,4]],[.8,[0,-10,4]],[1.36,[0,-11,4]],[1.5,[0,-4,-8]],[1.75,[0,-5,-8]],[L]),torso:R([0],[.35,[14,0,0]],[.8,[2,0,0]],...tremble,[1.5,[10,0,0]],[1.75,[8,0,0]],[L]),
   neck:R([0],[.8,[-14,0,0]],[1.36,[-16,0,0]],[1.5,[22,0,0]],[1.75,[20,0,0]],[L])};
  for(const[s,n]of SIDES){const y=s>0?40:33,z=s>0?-42:-39;
   hands(m,k,n,[[0],[.35,[s*40,52,-22],[-20,0,s*20],wide],[.8,[-s*1,y,z],{hang:-80},shut],[1.36,[-s*3,y-2,z],{hang:-85},shut],[1.5,[s*38,46,-30],[-20,0,s*25],{}],[1.8,[s*34,40,-30],[-10,0,s*20],{}],[L]]);
   k['claws_'+n]=R([0],[.8,[-10,0,0]],[1.36,[-15,0,0]],[1.5,[40,0,0]],[L]);
   k['rift_'+n]=P([0],[1.36],[1.5,[s*5,0,0]],[1.85,[s*4,0,0]],[L])}
  return once(m,L,{...k,...flare(m,[[0,0],[.35,10],[.8,-8],[1.36,-9],[1.5,30],[1.75,24],[L,0]])})})();
 // void pull, 1.5: it leans back off its hands, one arm goes out to the place, and the hand closes on it and hauls
 const pull=(()=>{const L=2.5,back={root:{p:[0,0,10]},torso:{r:[22,-14,0]}},haul={root:{p:[0,-6,12]},torso:{r:[28,8,0]}};
  const k={root:P([0],[.7,[0,0,9]],[1.38,[0,1,11]],[1.5,[0,-6,13]],[2,[0,-6,13]],[L]),torso:R([0],[.7,[20,-14,0]],[1.38,[24,-16,0]],[1.5,[29,8,0]],[2,[28,8,0]],[L]),
   neck:R([0],[.7,[-20,12,0]],[1.38,[-22,12,0]],[1.5,[-10,-10,0]],[2,[-10,-10,0]],[L]),chest_eye:{s:[[0,1],[.7,1],[1.38,1.25],[1.5,1.6],[2,1.6],[L,1]]}};
  hands(m,k,'right',[[0],[.7,[8,52,-58],[0,0,0],back],[1.38,[6,54,-64],[0,0,0],back],[1.5,[24,50,-24],[25,0,0],haul],[2,[24,48,-22],[25,0,0],haul],[L]]);
  hands(m,k,'left',[[0],[.7,[-30,34,34],[30,0,-20],back],[1.38,[-32,38,36],[35,0,-20],back],[1.5,[-36,30,22],[30,0,-20],haul],[2,[-36,30,22],[30,0,-20],haul],[L]]);
  k.claws_right=R([0],[.7,[30,0,0]],[1.2,[38,0,0]],[1.38,[-30,0,0]],[1.5,[-85,0,0]],[2,[-85,0,0]],[L]);k.thumb_right=R([0],[.7,[-20,-20,0]],[1.2,[-25,-25,0]],[1.5,[55,35,0]],[2,[55,35,0]],[L]);
  for(const[s,n]of SIDES)k['rift_'+n]=P([0],[.9,[s*2,0,0]],[1.5,[s*3,0,0]],[2,[s*3,0,0]],[L]);
  return once(m,L,{...k,...flare(m,[[0,0],[.7,-6],[1.38,-8],[1.5,30],[2,24],[L,0]])})})();
 return{idle,walk:walk(m,'colossus'),run:walk(m,'colossus_run'),angry:angry(m),attack:swipe,swipe,veil,void_pull:pull,hurt:hurt(m,true),death:death(m,true),...rest(m,true)}}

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
 // veil, 1.5: it draws up, the long arms open, and close before its face and breast like two curtains
 const veil=(()=>{const L=2.3,open=bow(0,10).pose,shut={...bow(4,-20).pose,neck:{r:[-10,0,0]}},face=faceAt(m,shut),hit=bow(22,-48).pose,tremble=[...Array(5)].map((_,i)=>[.9+i*.1,[-20+(i%2?1.5:-1),0,i%2?2:-2]]);
  const k={root:P([0],[.35,[0,3,0]],[.8,[0,-4,0]],[1.36,[0,-4,0]],[1.5,[0,-22,0]],[1.75,[0,-22,0]],[L]),torso:R([0],[.35,[10,0,0]],[.8,[-20,0,0]],...tremble,[1.5,[-48,0,0]],[1.75,[-46,0,0]],[L]),
   neck:R([0],[.8,[-10,0,0]],[1.36,[-10,0,0]],[1.5,[42,0,0]],[1.75,[40,0,0]],[L])};
  legs(k,[[0,0],[1.36,0],[1.5,22],[1.75,22],[L,0]]);
  for(const[s,n]of SIDES){const y=face[1]+(s>0?13:8),z=face[2]-(s>0?11:7);
   hands(m,k,n,[[0],[.35,[s*48,100,-10],[-20,0,s*30],open],[.8,[face[0]+s*4,y,z],{hang:0},shut],[1.36,[face[0]+s*2,y,z],{hang:0},shut],[1.5,[s*40,60,-44],[10,0,s*30],hit],[1.85,[s*36,48,-46],[20,0,s*20],hit],[L]]);
   k['claws_'+n]=R([0],[1.36],[1.5,[40,0,0]],[1.8,[30,0,0]],[L]);
   k['rift_'+n]=P([0],[.8],[1.36],[1.5,[s*7,0,0]],[1.85,[s*6,0,0]],[L])}
  return once(m,L,{...k,...flare(m,[[0,0],[.35,8],[.8,-5],[1.36,-6],[1.5,30],[1.75,22],[L,0]])})})();
 // void pull, 1.5: it leans far back, one impossibly long arm goes out to the place, and the fingers close on it
 const pull=(()=>{const L=2.5,back={root:{p:[0,-4,0]},torso:{r:[20,-18,0]}},haul={root:{p:[0,-8,0]},torso:{r:[27,12,0]}};
  const k={root:P([0],[.7,[0,-4,3]],[1.38,[0,-5,4]],[1.5,[0,-9,6]],[2,[0,-9,6]],[L]),torso:R([0],[.7,[18,-18,0]],[1.38,[22,-20,0]],[1.5,[28,12,0]],[2,[27,12,0]],[L]),
   neck:R([0],[.7,[-24,16,0]],[1.38,[-28,16,0]],[1.5,[-14,-12,0]],[2,[-14,-12,0]],[L]),chest_eye:{s:[[0,1],[.6,1],[1.38,1.25],[1.5,1.8],[2,1.8],[L,1]]}};
  legs(k,[[0,0],[.7,5],[1.38,6],[1.5,10],[2,10],[L,0]]);
  hands(m,k,'right',[[0],[.7,[10,96,-66],[0,0,0],back],[1.38,[8,100,-72],[0,0,0],back],[1.5,[30,86,-26],[25,0,0],haul],[2,[30,84,-24],[25,0,0],haul],[L]]);
  hands(m,k,'left',[[0],[.7,[-24,54,36],[30,0,-15],back],[1.38,[-26,58,38],[35,0,-15],back],[1.5,[-34,46,20],[30,0,-15],haul],[2,[-34,46,20],[30,0,-15],haul],[L]]);
  k.claws_right=R([0],[.7,[35,0,0]],[1.2,[45,0,0]],[1.38,[-20,0,0]],[1.5,[-80,0,0]],[2,[-80,0,0]],[L]);k.thumb_right=R([0],[.7,[-25,0,20]],[1.2,[-30,0,25]],[1.5,[60,0,-20]],[2,[60,0,-20]],[L]);
  for(const[s,n]of SIDES)k['rift_'+n]=P([0],[.9,[s*2,0,0]],[1.5,[s*4,0,0]],[2,[s*4,0,0]],[L]);
  return once(m,L,{...k,...flare(m,[[0,0],[.7,-5],[1.38,-8],[1.5,30],[2,24],[L,0]])})})();
 return{idle,walk:walk(m,'star'),run:walk(m,'star_run'),angry:angry(m),attack:swipe,swipe,veil,void_pull:pull,hurt:hurt(m,false),death:death(m,false),...rest(m,false)}}
