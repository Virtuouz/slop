// Celophane's lightning (#184, #278). She doesn't throw anything and doesn't dance: she commands. A wave of one hand
// runs from the shoulder through elbow, wrist and fingers and ends in a pointing finger, and there the sky strikes.
// Later both hands conduct it like an orchestra: one gives the beat, the other shapes what lies between.
//  one hand, <n> being the one that points
//   lightning_wave_<n>, lightning_reach_<n>   out of standing into the point: over her shoulder, or from across her
//   lightning_hold_<n>                        the finger stays on the place. The bolt falls at the clip's end
//   lightning_again_<n>                       from there the same hand comes round to point anew: for short pauses
//   lightning_down_<n>                        the arm flows home
//  both hands, <n> being the one that gives the beat
//   lightning_upbeat_<n>   both rise: the beat points first, the other waits below with an open palm
//   lightning_open_<n>     the beat strikes, the other draws up out of the low and points: the second cue
//   lightning_cross_<n>    the other strikes, the beat goes across her and over into the third cue, the largest
//   lightning_sweep_<n>    the beat strikes, the other sweeps out to the side and points. In long rows cross and
//                          sweep take turns
//   lightning_last_<n>_beat, _other    nobody else is cued: the last one strikes, both hands are drawn up
//   lightning_cut_<n>_beat, _other     the closing gesture: the hand that struck cuts it off, flat to the side, as the
//                          other shuts. Silence, and they sink home
//  lightning_hurt          a hit meanwhile: only her head
// A clip begins and ends with a cue, the moment a finger arrives, so they join in poses that stand still for an instant.
// How far down to point depends on who stands where: the game turns the arm (aim_<n>) from the point made here to the
// place at the elbow, as far as aim_<n>'s height says, 1 being all of it. The elbow stays high beside her: stretched out,
// the arm would lie before her gown for whoever it points at, and look as if she stood there.
import{SIZE,add,sub,mul,unit,lerp,ease,dot,mv,frame,turn,T}from'./celophane_lib.mjs';

/** Seconds: a beat from cue to strike, the way into the first cue, and the ways home. LightningStrikes knows them. */
export const BEAT=.8,RAISE=1.5,DOWN=2.1,CUT=2.8;
const S=(t,a,b)=>ease((t-a)/(b-a));
const bell=(t,a,b,c,d)=>S(t,a,b)*(1-S(t,c,d));
/** Goes through [time, value] by smooth curves. A third entry 0 has it rest there for an instant; ends always do. */
const path=ks=>{const v=ks.map((k,i)=>!i||i==ks.length-1||k[2]===0?k[1].map(()=>0):k[1].map((_,c)=>(ks[i+1][1][c]-ks[i-1][1][c])/(ks[i+1][0]-ks[i-1][0])));
 return t=>{if(t<=ks[0][0])return ks[0][1];if(t>=ks.at(-1)[0])return ks.at(-1)[1];const i=ks.findIndex(k=>k[0]>t)-1,[a,p]=ks[i],[b,q]=ks[i+1],L=b-a,u=(t-a)/L;
  return p.map((x,c)=>x*(1+2*u)*(1-u)**2+v[i][c]*L*u*(1-u)**2+q[c]*u*u*(3-2*u)+v[i+1][c]*L*u*u*(u-1))}};

// ---- the poses of an arm: where upper arm, forearm and hand point and where the palm looks, for a hand on the side s:
// out, up, back. fingers: how far the four curl, how far the first does, and how far they spread
const POINT_AT=[.36,-.56,-.75];
const POSES={
 // the wrist drops the finger below the line to the place: whoever it means looks along that line, and would see only
 // its tip before the fist
 point:{arm:[.87,.2,-.45],fore:[.42,-.36,-.83],hand:[.34,-.86,-.38],palm:[-.3,-.48,.83],curl:1,first:0,spread:0,lift:1.1},
 // the wrist has given the strike: a little further down, the finger still out
 struck:{arm:[.87,.12,-.48],fore:[.4,-.5,-.77],hand:[.3,-.95,-.04],palm:[-.3,-.1,.95],curl:1,first:.04,spread:0,lift:.9},
 // on the way: the elbow leads, forearm and hand hang after it
 elbow:{arm:[.94,-.1,-.33],fore:[.42,-.86,-.28],hand:[.1,-.98,.14],palm:[-.4,-.1,-.9],curl:.3,first:.3,spread:.3,lift:1},
 // over the shoulder, the hand bent back like the end of a whip
 over:{arm:[.82,.36,-.44],fore:[.36,.9,-.24],hand:[.6,.66,.46],palm:[.1,.6,-.8],curl:.42,first:.3,spread:.5,lift:1.4},
 // before her at the waist, on the other side
 across:{arm:[.42,-.9,-.12],fore:[-.72,-.5,-.48],hand:[-.8,-.55,-.24],palm:[.2,-.5,.85],curl:.35,first:.3,spread:.2,lift:.4},
 // coming round out of it, the back of the hand ahead
 round:{arm:[.88,.06,-.46],fore:[.02,.74,-.67],hand:[-.55,.8,-.2],palm:[-.5,-.2,.84],curl:.5,first:.4,spread:.3,lift:1.1},
 // an open palm held low before her: it waits, and shapes
 low:{arm:[.55,-.76,-.35],fore:[.12,-.1,-.98],hand:[-.1,.22,-.97],palm:[0,.96,.25],curl:.24,first:.16,spread:.5,lift:.2},
 // drawing the sound up and outward
 draw:{arm:[.82,-.06,-.57],fore:[.38,.66,-.65],hand:[.36,.9,-.1],palm:[-.55,.2,-.8],curl:.34,first:.24,spread:.7,lift:1},
 // gathered at her breast. Not farther: from where players stand, an arm before her would hide her face. The beat goes over to the other side
 cross:{arm:[.62,-.76,-.18],fore:[-.7,-.42,-.58],hand:[-.8,-.3,-.5],palm:[.1,-.9,.4],curl:.5,first:.3,spread:.1,lift:.9},
 // wide out to the side, the palm up
 wide:{arm:[.93,-.2,-.3],fore:[.86,.36,-.36],hand:[.88,.42,-.1],palm:[-.3,.9,-.3],curl:.26,first:.16,spread:.7,lift:.8},
 // drawn up before the end
 high:{arm:[.78,.3,-.55],fore:[.32,.93,-.2],hand:[.3,.94,.14],palm:[-.3,.15,-.94],curl:.2,first:.12,spread:.8,lift:1.4},
 // and closed: the fingers shut on the last of it
 shut:{arm:[.62,-.42,-.66],fore:[-.12,.66,-.74],hand:[-.36,.76,-.54],palm:[-.2,-.5,-.84],curl:1,first:1,spread:0,lift:.6},
 // the other hand cuts it off: gathered before her, then flat out to the side
 gather:{arm:[.62,-.76,-.18],fore:[-.72,-.36,-.58],hand:[-.84,-.3,-.44],palm:[0,-.98,.1],curl:.2,first:.12,spread:.1,lift:.7},
 sever:{arm:[.9,-.02,-.43],fore:[.88,-.16,-.44],hand:[.93,-.3,-.2],palm:[-.2,-.97,.1],curl:.12,first:.05,spread:.4,lift:.9},
 // on the way home: the elbow sinks first, the hand floats after it
 fall:{arm:[.5,-.8,-.34],fore:[.34,-.5,-.8],hand:[.3,-.1,-.95],palm:[-.1,-.98,.1],curl:.25,first:.18,spread:.3,lift:.2}};

export function lightningClips({m,ARM,CHAINS,idle,G,set,R,mv_,sc,fingers,clip}){
 const SIDES=[[-1,'left'],[1,'right']],JOINTS=['arm','forearm','hand'];
 const strands=CHAINS.filter(c=>!/^drape/.test(c.bones[0])).flatMap(c=>c.bones.map((b,i)=>({b,i,hair:!c.gown,k:+b.match(/\d+/)[0]})));
 // standing is the pose idle begins with, so that the way there and back shows no seam
 const STAND={};for(const[b,ch]of Object.entries(idle))STAND[b]=Object.fromEntries(Object.entries(ch).map(([c,ks])=>[c,ks[0][1]]));
 // that pose in the same words as the others
 m.pose=structuredClone(STAND);const HOME={};
 for(const[s,n]of SIDES){const g=JOINTS.map(j=>T(G(j+'_'+n))),out=v=>[v[0]*s,v[1],v[2]];
  HOME[n]={arm:out(mul(g[0][1],-1)),fore:out(mul(g[1][1],-1)),hand:out(mul(g[2][1],-1)),palm:out(mul(g[2][2],-1)),up:[mul(g[0][2],-1),mul(g[1][2],-1)].map(out),curl:0,first:0,spread:0,lift:0,home:1}}
 m.pose=null;
 /** A pose as numbers, for a joint. What isn't told is 0. The palms of the upper parts look ahead and up, as she stands. */
 const joint=(p,i,n)=>{const q=p=='home'?HOME[n]:POSES[p];return i<2?[...unit([q.arm,q.fore][i]),...unit(q.up?.[i]??[[0,0,-1],[0,.75,-1]][i])]:[...unit(q.hand),...unit(q.palm)]};
 const digits=(p,n)=>{const q=p=='home'?HOME[n]:POSES[p];return[q.curl,q.first,q.spread,q.lift,q.home??0]};
 /** An arm that goes through poses: [time, pose, 0 to rest there]. Each joint comes later than the one before it. */
 const LAG=[-.15,-.07,0,0];
 const arm=(n,ks)=>{const at=i=>ks.flatMap(([t,p,rest],k)=>{const early=LAG[i]*Math.min(1,((ks[k+1]??ks[k])[0]-(ks[k-1]??ks[k])[0])/.8);
   // the upper parts have arrived before the hand has, and wait
   return!k?[[t,p]]:k==ks.length-1?early?[[t+early,p,0],[t,p]]:[[t,p]]:[[t+early,p,rest]]});
  const js=[0,1,2].map(i=>path(at(i).map(([t,p,r])=>[t,joint(p,i,n),r]))),d=path(at(3).map(([t,p,r])=>[t,digits(p,n),r]));
  return t=>({js:js.map(f=>f(t)),d:d(t)})};

 /**
  * One clip. hands: for each side the arm, by the clip's time. body: how far she leans to a side (-1 left, 1 right), how
  * tall she draws herself up, and her nod, by time. aim, light: by side and time.
  */
 function make(len,hands,{lean,tall,nod,aim,light},rate=40){
  return clip(m,len,'hold',t=>{const now=structuredClone(STAND),w=lean(t),up=tall(t),
    // what comes later has caught up by the end of a clip, where the next one takes over
    late=1-S(t,len-.3,len);
   // hips against chest, and little of either: the arm does the talking
   mv_(now,'float',[0,3*up,0]);R(now,'hips',[0,-1.5*w,0]);R(now,'torso',[1.2*up,-3.5*lean(t-.05*late),-1.5*lean(t-.08*late)]);
   R(now,'neck',[-5*nod(t),-3*lean(t-.12*late),-1.5*lean(t-.12*late)]);
   for(const[s,n]of SIDES){const A=hands[n](t),[curl,first,spread,lift,home]=A.d,side=v=>unit([v[0]*s,v[1],v[2]]);
    mv_(now,'shoulder_'+n,[0,2.4*lift,-.8*lift]);R(now,'shoulder_'+n,[0,0,s*4*lift]);
    JOINTS.forEach((j,i)=>{const v=A.js[i];set(now,j+'_'+n,frame(side(v.slice(0,3)),side(v.slice(3))))});
    fingers(now,n,(F,i,j)=>{const thumb=F.names.length==2,c=thumb?curl*.8:i?curl*[1,1,.96,.92][i]:first,open=1-home;
     // straight, and from there closed: a folded finger lies in the palm, so that the first one stands alone
     const bend=thumb?[c*34,0,-s*c*40]:[[86,80,40][j]*c,0,0],fan=thumb?[0,0,s*8*spread]:j?[0,0,0]:[0,0,s*[7,2.5,-2.5,-8][i]*spread];
     return mul(add(sub(F.flat[j],F.rest[j]),add(bend,fan)),open)});
    // the sleeve hangs from the elbow and swings after it
    const before=hands[n](t-.12*late).js[0],swing=(A.js[0][1]-before[1])*1.6,out=(A.js[0][0]-before[0])*1.2,sleeve=CHAINS.find(c=>c.bones[0]=='drape_'+n);
    m.pose=now;set(now,'drape_'+n,turn(sleeve.v[0],unit([s*(.3-out),-1-Math.min(0,swing),.24+.3*Math.abs(swing)])));
    now['drape_'+n].r=lerp(STAND['drape_'+n]?.r??[0,0,0],now['drape_'+n].r,ease((1-home)*1.4));
    mv_(now,'aim_'+n,[0,(aim[n]?.(t)??0)/SIZE,0]);
    // the light sits at the tip of the first finger
    const size=light[n]?.(t)??0;sc(now,'glow_'+n,+(size*(1+.08*Math.sin(t*41))).toFixed(2));
    if(size){m.pose=now;const tip=ARM[n].fingers[0].names[2],b=m.bones.find(q=>q.name==tip),h=m.bones.find(q=>q.name=='hand_'+n),g=m.bones.find(q=>q.name=='glow_'+n),l=ARM[n].fingers[0].tip,
      M=m.matrix(b),H=m.matrix(h),app=(X,v)=>[0,1,2].map(i=>X[i*4]*v[0]+X[i*4+1]*v[1]+X[i*4+2]*v[2]+X[i*4+3]),
      at=app(M,add(b.pivot,[0,-l-2-size*.2,0])),o=app(H,h.pivot),d=sub(at,o),Q=[0,1,2].map(i=>dot([H[i],H[4+i],H[8+i]],d));
     mv_(now,'glow_'+n,sub(add(h.pivot,Q),g.pivot))}}
   // hair, gown and rings answer last, and hardly
   for(const{b,i,hair,k}of strands){const d=late*(hair?.2+i*.1+(k%3)*.02:.12+i*.08+(k%3)*.02),l=w-lean(t-d),bob=up-tall(t-d);R(now,b,hair?[-(2.5+2.5*i)*bob,0,(3.5+3.5*i)*l]:[0,0,(.8+i)*l])}
   ['ring1','ring2','ring3'].forEach((r,i)=>R(now,r+'_tilt',[1.2*tall(t-(.15+i*.05)*late),0,1.4*lean(t-(.2+i*.05)*late)]));
   return now},rate)}

 // ---- the light: a glint as the finger arrives, then it grows until the bolt, and goes out in a flash
 const LIT=12,FLASH=12,glint=t=>7*S(t,-.12,0)+7*bell(t,-.08,.02,.03,.14),grow=t=>glint(t)+(LIT-7)*S(t,.2,.7)+FLASH*S(t,.72,.8),out=t=>(LIT+FLASH)*(1-S(t,0,.22));
 const zero=()=>0,flat=v=>()=>v;
 // Her weight, by moment: with a cue she leans a little to the hand that points, and draws herself up before it. At a cue
 // it stands still like the hands do, so the clips join.
 const lean=(from,to,len,a=.1,b=.95)=>t=>from+(to-from)*S(t,len*a,len*b);
 const UP={cue:.55,struck:.2};
 const draw=(from,len,peak=1,to=UP.cue)=>t=>t<len*.68?from+(peak-from)*S(t,len*.12,len*.68):peak+(to-peak)*S(t,len*.68,len);
 const nods=(from,len,to=.7)=>t=>from+(to-from)*S(t,len*.72,len)-(t<len?.5*bell(t,len*.3,len*.65,len*.65,len):0);

 const C={};
 for(const[s,n]of SIDES){const o=n=='left'?'right':'left',still=arm(o,[[0,'home'],[9,'home']]);
  const one=(len,ks,f)=>make(len,{[n]:arm(n,ks),[o]:still},f);
  // ---- one hand
  const into=ks=>one(RAISE,ks,{lean:lean(0,s*.6,RAISE,.12),tall:draw(0,RAISE),nod:nods(0,RAISE),aim:{[n]:t=>S(t,RAISE-.55,RAISE)},light:{[n]:t=>glint(t-RAISE)}});
  C['wave_'+n]=into([[0,'home'],[.72,'elbow'],[1.2,'over'],[RAISE,'point']]);
  C['reach_'+n]=into([[0,'home'],[.66,'across'],[1.16,'round'],[RAISE,'point']]);
  C['hold_'+n]=one(BEAT,[[0,'point'],[.62,'point',0],[BEAT,'struck']],{lean:flat(s*.6),tall:t=>UP.cue+(UP.struck-UP.cue)*S(t,.6,.8),nod:t=>.7+.3*S(t,.6,.8),aim:{[n]:flat(1)},light:{[n]:grow}});
  C['again_'+n]=one(BEAT,[[0,'struck'],[.46,'over'],[BEAT,'point']],{lean:flat(s*.6),tall:t=>UP.struck+.8*S(t,.05,.45)+(UP.cue-UP.struck-.8)*S(t,.45,BEAT),nod:t=>1-.7*S(t,.05,.45)+.4*S(t,.45,BEAT),
   aim:{[n]:t=>1-.8*bell(t,.05,.4,.4,BEAT)},light:{[n]:t=>Math.max(out(t),glint(t-BEAT))}});
  C['down_'+n]=one(DOWN,[[0,'struck'],[.95,'fall'],[DOWN,'home']],{lean:lean(s*.6,0,DOWN,.1,.85),tall:t=>t<.7?UP.struck-.5*S(t,.05,.7):UP.struck-.5+(.5-UP.struck)*S(t,.7,1.9),nod:t=>1-S(t,.1,1.4),
   aim:{[n]:t=>1-S(t,.05,1.1)},light:{[n]:out}});
  // ---- both hands. n gives the beat, o shapes
  const two=(len,mine,other,f)=>make(len,{[n]:arm(n,mine),[o]:arm(o,other)},f);
  C['upbeat_'+n]=two(RAISE,[[0,'home'],[.66,'elbow'],[1.16,'over'],[RAISE,'point']],[[0,'home'],[.62,'fall'],[RAISE,'low']],
   {lean:lean(0,s*.8,RAISE),tall:draw(0,RAISE,1.3),nod:nods(0,RAISE),aim:{[n]:t=>S(t,RAISE-.5,RAISE)},light:{[n]:t=>glint(t-RAISE)}});
  const strike=[[0,'point'],[.5,'point',0],[BEAT,'struck']];
  /** From a cue to the next: hit strikes, cue points next. fresh: it comes out of waiting and not out of a strike. */
  const beat=(hit,cue,mine,other,to,{peak=1,fresh}={})=>two(BEAT,mine,other,{lean:lean(-to*.8,to*.8,BEAT,.2),tall:draw(UP.cue,BEAT,peak),nod:nods(.7,BEAT),
   aim:{[hit]:flat(1),[cue]:t=>Math.max(fresh?0:1-S(t,0,.16),S(t,BEAT-.42,BEAT))},light:{[hit]:grow,[cue]:t=>Math.max(fresh?0:out(t),glint(t-BEAT))}});
  C['open_'+n]=beat(n,o,strike,[[0,'low'],[.42,'draw'],[BEAT,'point']],-s,{fresh:1});
  C['cross_'+n]=beat(o,n,[[0,'struck'],[.34,'cross'],[.58,'over'],[BEAT,'point']],strike,s,{peak:1.35});
  C['sweep_'+n]=beat(n,o,strike,[[0,'struck'],[.42,'wide'],[BEAT,'point']],-s);
  for(const[who,hit,rest,side]of[['beat',n,o,s],['other',o,n,-s]]){
   const last=[[0,'struck'],[BEAT,'high']],hands=(a,b)=>who=='beat'?[a,b]:[b,a],
    cuts=[[0,'struck'],[.34,'gather'],[.66,'sever',0],[1.05,'sever',0],[1.85,'fall'],[CUT,'home']],shuts=[[0,'high'],[.34,'high',0],[.66,'shut',0],[1.15,'shut',0],[1.95,'fall'],[CUT,'home']];
   C[`last_${n}_${who}`]=two(BEAT,...hands(strike,last),{lean:lean(side*.8,0,BEAT),tall:t=>UP.cue+.75*S(t,.1,BEAT),nod:t=>.7-1.2*S(t,.1,BEAT),
    aim:{[hit]:flat(1),[rest]:t=>1-S(t,0,.4)},light:{[hit]:grow,[rest]:t=>t<.22?out(t):0}});
   C[`cut_${n}_${who}`]=two(CUT,...hands(cuts,shuts),{lean:zero,tall:t=>t<.62?1.3-1.6*S(t,.3,.62):-.3+.3*S(t,1,2.4),nod:t=>t<.62?-.5+1.7*S(t,.34,.62):1.2*(1-S(t,1,2.3)),
    aim:{[hit]:t=>1-S(t,0,.16)},light:{[hit]:out}})}}
 const clips=Object.fromEntries(Object.entries(C).map(([k,v])=>['lightning_'+k,v]));
 // the other clips leave her head alone, so that this one can go on top
 clips.lightning_hurt=clip(m,.4,'once',t=>{const k=t<.08?t/.08:1-ease((t-.08)/.32);return{head:{r:[-4*k,7*k,-5*k]}}},40);
 return clips}
/** Where the finger points in the clips, from the elbow, for the hand on side s. */
export const pointing=s=>unit([s*POINT_AT[0],POINT_AT[1],POINT_AT[2]]);
