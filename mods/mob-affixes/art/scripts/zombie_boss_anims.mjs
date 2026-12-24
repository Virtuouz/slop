// The animations of the zombie's two bosses (#34). The trunk is posed first; arms and feet are then solved so that
// hands and feet land where they are meant to, on the ground or on a spot, whatever the trunk does.
import{ease,track,tremble}from'./boss_kit.mjs';

/** The blocks per second each walk was made for. */
export const SPEEDS={titan:1.25,centipede:1.3};
const D=Math.PI/180,fix=v=>+v.toFixed(2)+0,sin=Math.sin,TAU=2*Math.PI;

const bone=(m,n)=>m.bones.find(b=>b.name==n);
const apply=(M,p)=>[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]);
const turn=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]);
/** The point of the model that, at rest, is at w. */
function local(m,name,w){m.pose=null;const M=m.matrix(bone(m,name)),d=w.map((v,i)=>v-M[i*4+3]);return[0,1,2].map(i=>M[i]*d[0]+M[4+i]*d[1]+M[8+i]*d[2])}
/** Lowers cost by trying each number a step up and down, with finer and finer steps. */
function descend(x,cost,steps=[24,12,6,3,1.5,.7]){let best=cost(x);for(const s of steps)for(let n=0,moved=true;moved&&n<8;n++){moved=false;
 for(let i=0;i<x.length;i++)for(const d of[s,-s]){x[i]+=d;const c=cost(x);if(c<best-1e-6){best=c;moved=true;break}x[i]-=d}}return x}

/** A limb of two bones: turns them so that the point tip of the lower one comes to target. prev keeps it from jumping. */
function reach(m,pose,up,low,tip,target,prev){
 const set=x=>{pose[up]={...pose[up],r:[x[0],x[1],x[2]]};pose[low]={...pose[low],r:[x[3],0,x[4]]}};
 const x=descend(prev?[...prev]:[0,0,0,0,0],x=>{set(x);m.pose=pose;const q=apply(m.matrix(bone(m,low)),tip);
  return q.reduce((n,v,i)=>n+(v-target[i])**2,0)+x.reduce((n,v,i)=>n+v*v*[.0015,.004,.0015,.001,.003][i]+(prev?(v-prev[i])**2*.004:0),0)});
 set(x);return x}
/** Turns a bone so that the directions from[i] of it point to to[i], whatever its parents do. */
function aim(m,pose,name,from,to){const set=x=>pose[name]={...pose[name],r:x};
 const x=descend([0,0,0],x=>{set([...x]);m.pose=pose;const M=m.matrix(bone(m,name));
  return from.reduce((n,f,i)=>{const d=turn(M,f),l=Math.hypot(...d)||1,L=Math.hypot(...to[i])||1;return n+d.reduce((k,v,j)=>k+(v/l-to[i][j]/L)**2,0)},0)+x.reduce((n,v)=>n+v*v,0)*1e-7},[60,30,15,7,3,1.5,.7]);
 set([...x])}

/** pose(t, k, state) gives the pose of that moment as {bone: {r, p}}. */
function bake(m,len,loop,fps,pose){const N=Math.ceil(len*fps-1e-6),keys={},state={};
 // a loop is run once before, so that its first frame follows on from its last
 if(loop===true)for(let k=0;k<N;k++){pose(len*k/N,state);m.pose=null}
 for(let k=0;k<=N;k++){const t=+(len*k/N).toFixed(4),P=pose(t,state);m.pose=null;
  for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch))((keys[b]??={})[c]??=[]).push([t,c=='s'?fix(v):v.map(fix)])}
 for(const ch of Object.values(keys))for(const c of Object.keys(ch)){const ks=ch[c];
  // whole turns don't matter, and a channel that never changes is one key
  for(let i=1;c=='r'&&i<ks.length;i++)ks[i][1]=ks[i][1].map((v,j)=>v-360*Math.round((v-ks[i-1][1][j])/360));
  if(ks.every(([,v])=>JSON.stringify(v)==JSON.stringify(ks[0][1])))ch[c]=[ks[0],[len,ks[0][1]]]}
 return{length:len,loop:loop=='hold'?'hold':loop?'loop':'once',keys}}

/** A direction for a chain from this bone, so raised that what hangs rest away from its pivot stays on the floor. */
function onFloor(m,pose,name,dir,rest,low){m.pose=pose;const p=apply(m.matrix(bone(m,name)),bone(m,name).pivot),len=Math.hypot(...rest),d=Math.hypot(...dir),u=dir.map(v=>v/d),
  min=Math.max(-1,Math.min(.6,(low-p[1])/len));if(u[1]>=min)return dir;const flat=Math.hypot(u[0],u[2])||1,k=Math.sqrt(1-min*min)/flat;return[u[0]*k,min,u[2]*k]}
/** The lowest point of the bones that pick names, as posed. */
function lowest(m,P,pick){m.pose=P;return Math.min(...m.quads().filter(q=>pick(q.b)).flatMap(q=>q.p.map(v=>v[1])))}
/** Up, as nearly as it goes at a right angle to d. */
function upright(d){const l=Math.hypot(...d),n=d.map(v=>v/l);return[-n[0]*n[1],1-n[1]*n[1],-n[2]*n[1]]}
/** Aims the links of a chain, raising them all until none of them is under the floor. */
function dangle(m,P,names,rests,dirs){let last=-1e9;for(let up=0;up<=1.9;up+=.15){
  // with a second direction, or each frame would roll the links its own way and tumble them in between
  names.forEach((n,i)=>{const d=dirs[i],l=Math.hypot(...d),to=[d[0]/l,d[1]/l+up,d[2]/l];aim(m,P,n,[rests[i],upright(rests[i])],[to,upright(to)])});
  // or until raising no longer helps, as where the hand itself is at the earth
  const low=lowest(m,P,b=>names.includes(b));if(low>=-1||low<last+.25)break;last=low}}
const mix=(a,b,u)=>a.map((v,i)=>v+(b[i]-v)*u);
/** A point that moves through [time, point] stops, easing into each. */
const way=(...ks)=>t=>{let i=ks.findIndex(k=>k[0]>t);if(i<0)return ks.at(-1)[1];if(!i)return ks[0][1];const[a,x]=ks[i-1],[b,y]=ks[i];return mix(x,y,ease((t-a)/(b-a)))};
/** Where a planted limb is in its stride: ahead at u 0, drawn back while it stands, then lifted and thrown forward. */
function stride(u,len,high,stand=.65){u=((u%1)+1)%1;if(u<stand)return[0,-len/2+len*u/stand];const v=(u-stand)/(1-stand);return[sin(Math.PI*Math.min(1,v*1.1))*high,len/2-len*ease(v)]}
/** A short, hard knock that dies away, from time a. */
const knock=(t,a,len=.45)=>t<a||t>a+len?0:sin((t-a)/len*Math.PI*2.5)*(1-(t-a)/len);

// ---------------------------------------------------------------- the Charnel Titan: he walks on his hands
const HANDS={right:[20,3,-25],left:[-20,3,-25]};
export function animateTitan(m){
 const tips=Object.fromEntries(['right','left'].map(n=>[n,bone(m,'item_'+n).pivot]));
 const chainDir={right:[3,-4,8],left:[-3,-4,8]};
 /** o: torso {r,p}, head r, hands {side: point}, chain {side: direction}, extra {bone: {r,p}}. */
 const solve=(o,state)=>{const P={torso:{r:o.torso?.r??[0,0,0],p:o.torso?.p??[0,0,0]},head:{r:o.head??[0,0,0]},...o.extra};
  for(const n of['right','left']){
   state[n]=reach(m,P,'arm_'+n,'forearm_'+n,tips[n],o.hands?.[n]??HANDS[n],state[n]);
   aim(m,P,'palm_'+n,[[0,-1,0],[0,0,-1]],[o.palm?.[n]?.[0]??[0,-1,0],o.palm?.[n]?.[1]??[0,0,-1]]);
   const rest=[2*(n=='right'?1:-1),-1,11];dangle(m,P,['chain_'+n,'chain_'+n+'_2'],[chainDir[n],rest],[o.chain?.[n]??chainDir[n],o.chain?.[n]??rest])}
  return P};
 /** The dead on him stir, each on its own. */
 const stir=(t,len,amp,extra={})=>{for(let i=1;i<=4;i++){const a=t/len*TAU,ph=i*1.7;extra['dead_'+i+'_head']={r:[sin(a+ph)*4*amp,sin(a*2+ph*2)*12*amp,0]};extra['dead_'+i]={r:[0,sin(a+ph*3)*3*amp,sin(a*2+ph)*2*amp]}}return extra};
 const chains=(extra,t,len,amp)=>{for(const n of[1,2,3])extra['drag_'+n]={r:[0,sin(t/len*TAU*(n==2?2:1)+n)*amp,0]};return extra};
 const A=m.anims={};
 // still, the face on you; then all at once something moves
 A.idle=bake(m,6,true,10,(t,s)=>{const b=sin(t/6*TAU*2),jerk=track([0,0],[4,0],[4.12,1],[5.1,1],[5.9,0])(t),tap=track([0,0],[4.05,0],[4.3,1],[4.42,0],[4.5,.6],[4.62,0])(t);
  const extra=chains(stir(t,6,.7),t,6,3);extra.dead_2_head={r:[0,track([0,0],[1.9,0],[2.02,38],[3.4,38],[4.4,0])(t),0]};extra.gullet={s:1};delete extra.gullet;
  return solve({torso:{r:[b*1.3-jerk*2,0,jerk*2],p:[0,b*.5,0]},head:[-b*1.3+jerk*7,jerk*-9,jerk*17],extra,hands:{right:mix(HANDS.right,[21,13,-29],tap),left:HANDS.left}},s)});
 // one hand is thrown forward and lands, and the whole weight is hauled after it
 A.walk=bake(m,2,true,14,(t,s)=>{const u=t/2,hand=(n,sg)=>{const[y,z]=stride(u+(sg>0?0:.5),26,17);return[HANDS[n][0]+sg*y*.35,3+y,HANDS[n][2]+z]};
  const land=sg=>{const v=((u+(sg>0?0:.5))%1+1)%1;return v<.3?sin(v/.3*Math.PI)*(1-v):0},drop=land(1)+land(-1),roll=track([0,4],[.15,5],[.5,-4],[.65,-5],[1,4])(u),
   heave=track([0,0],[.1,-1],[.35,1],[.5,0],[.6,-1],[.85,1],[1,0])(u),extra=chains(stir(t,2,1),t,2,7);
  extra.body={p:[sin(u*TAU)*1.6,-drop*3.4+1,heave*2.4]};
  extra.grave={r:[drop*5-2,0,-roll*.7]};
  for(const[n,sg]of[['right',1],['left',-1]]){extra['leg_'+n]={r:[0,sin(u*TAU+sg)*7,0],p:[0,0,heave*1.2]};extra['shin_'+n]={r:[0,sin(u*TAU+sg-1.2)*9,0]}}
  for(const i of[3,4])extra['dead_'+i]={r:[heave*5,heave*(i==3?7:-9),0],p:[0,drop*1.2,heave*3]};
  return solve({torso:{r:[-drop*7+2,sin(u*TAU)*6,roll]},head:[drop*6,-sin(u*TAU)*5,-roll*.8],extra,hands:{right:hand('right',1),left:hand('left',-1)}},s)});
 // the right fist goes up over his head and comes down like a falling stone. Strike 0.6
 A.cleave=bake(m,1.6,false,30,(t,s)=>{const hit=t>=.6,hand=way([0,HANDS.right],[.14,[26,26,-22]],[.4,[22,74,-4]],[.48,[20,76,2]],[.6,[8,4,-40]],[1.05,[8,4,-40]],[1.3,[24,18,-32]],[1.6,HANDS.right])(t);
  const pitch=track([0,0],[.42,13],[.48,14],[.6,-13],[.72,-15],[1.05,-11],[1.6,0])(t),twist=track([0,0],[.45,-16],[.6,9],[1.05,7],[1.6,0])(t),shake=knock(t,.6);
  const extra={body:{p:[0,shake*2.5-Math.max(0,track([0,0],[.55,0],[.62,3],[1.1,2],[1.6,0])(t)),track([0,0],[.45,3],[.6,-5],[1.1,-4],[1.6,0])(t)]},grave:{r:[shake*9,0,0]}};
  return solve({torso:{r:[pitch,twist,pitch*.25]},head:[track([0,0],[.45,-9],[.6,12],[1.1,9],[1.6,0])(t),-twist*.7,0],extra,hands:{right:hand,left:way([0,HANDS.left],[.4,[-23,3,-27]],[.6,[-24,3,-22]],[1.6,HANDS.left])(t)},
   chain:{right:t>.2&&t<.6?[1,1,2]:undefined}},s)});
 // he rears, both arms spread to the sky, shaking; then drives his hands into the earth where the dead lie. Strike 2
 A.raise_dead=bake(m,2.75,false,20,(t,s)=>{const up=way([0,HANDS.right],[.45,[34,30,-22]],[1,[33,66,-14]],[1.7,[30,72,-8]],[1.82,[30,74,-4]],[2,[14,2,-37]],[2.35,[14,2,-37]],[2.75,HANDS.right])(t),sh=tremble(t,.9,1.75,7);
  const pitch=track([0,0],[1,15],[1.82,19],[2,-14],[2.35,-12],[2.75,0])(t),shake=knock(t,2,.55),extra=stir(t,2.75,1+track([0,0],[.8,2],[2,3],[2.4,0])(t)*1);
  extra.body={p:[sh*.8,track([0,0],[1,3],[1.82,4],[2,-3],[2.35,-2],[2.75,0])(t)+shake*2,track([0,0],[1,4],[1.82,5],[2,-5],[2.75,0])(t)]};
  extra.grave={r:[sh*4+shake*10,0,sh*3]};
  const x=[up[0]+sh*1.5,up[1],up[2]];
  return solve({torso:{r:[pitch,sh*3,0]},head:[track([0,0],[1,14],[1.82,20],[2,-4],[2.75,0])(t)-pitch,0,sh*9],extra,hands:{right:x,left:[-x[0],x[1],x[2]]},
   palm:{right:t>.6&&t<1.95?[[0,0,-1],[0,1,0]]:undefined,left:t>.6&&t<1.95?[[0,0,-1],[0,1,0]]:undefined}},s)});
 // the chain whirls over his head and is flung out flat along the line. Strike 1.5
 A.chain_drag=bake(m,2.4,false,24,(t,s)=>{const hand=way([0,HANDS.left],[.5,[-22,70,-6]],[1.2,[-22,72,-4]],[1.34,[-24,66,12]],[1.5,[-9,34,-52]],[1.85,[-10,30,-50]],[2.15,[-20,10,-32]],[2.4,HANDS.left])(t);
  const spin=1.5*TAU*(Math.max(0,Math.min(t,1.34)-.35)/1)**1.7,r=t>.45&&t<1.3?6:0,at=[hand[0]+Math.cos(spin)*r,hand[1],hand[2]+sin(spin)*r];
  const dir=t<.3?undefined:t<1.34?[Math.cos(spin-.9),.15,sin(spin-.9)]:t<1.5?mix([0,.4,1],[.2,0,-1],ease((t-1.34)/.16)):t<1.95?[.18,-.18,-1]:undefined;
  const pitch=track([0,0],[.6,7],[1.3,10],[1.5,-11],[1.85,-9],[2.4,0])(t),twist=track([0,0],[.6,12],[1.3,24],[1.5,-20],[1.85,-16],[2.4,0])(t),shake=knock(t,1.5);
  const extra={body:{p:[0,shake*1.5,track([0,0],[1.3,4],[1.5,-6],[1.9,-4],[2.4,0])(t)]},grave:{r:[shake*6,0,sin(spin)*2]}};
  return solve({torso:{r:[pitch,twist,-twist*.3]},head:[-pitch*.5,-twist*.8,0],extra,hands:{left:at,right:way([0,HANDS.right],[.6,[26,3,-20]],[1.5,[24,3,-30]],[2.4,HANDS.right])(t)},chain:{left:dir}},s)});
 // ---- the other moves. Without the stone, while it lies on the ground, the grave bone is gone
 const rest={grave:{s:0}},both=(x,y,z)=>({right:[x,y,z],left:[-x,y,z]});
 A.hurt=bake(m,.4,false,30,(t,s)=>{const k=track([0,0],[.08,1],[.4,0])(t);
  return solve({torso:{r:[k*5,k*3,-k*3],p:[0,-k*.5,k*1.5]},head:[-k*9,k*5,k*8],extra:{grave:{r:[k*5,0,-k*6]}}},s)});
 // he pitches forward onto his fists, and the stone comes down on top of him. Over in 0.9 s
 A.death=bake(m,.9,'hold',30,(t,s)=>{const k=Math.min(1,t/.5)**2,land=knock(t,.5,.3),g=Math.min(1,Math.max(0,t-.36)/.34)**2,crush=knock(t,.7,.2),extra=chains(stir(t,.9,1-k),t,.9,6);
  const solveAt=(nod,lift)=>{extra.body={p:[0,-19*k+land*2.5-crush*2+lift,-10*k]};for(const[n,sg]of[['right',1],['left',-1]]){extra['leg_'+n]={r:[0,sg*30*k,0],p:[0,0,6*k]};extra['shin_'+n]={r:[0,sg*20*k,0]}}
   // the stone slams onto his back from above
   extra.grave={r:[-62*g+crush*8,0,8*g],p:[0,0,-12*g]};
   // what drags from the stone keeps trailing, though the stone tips over
   for(const i of[1,2,3])extra['drag_'+i]={r:[62*g,0,-8*g]};
   return solve({torso:{r:[-30*k-crush*6,5*k,8*k]},head:[nod,-6*k,20*k],extra,hands:{right:mix(HANDS.right,[41,3,-37],k),left:mix(HANDS.left,[-39,3,-40],k)}},s)};
  // the face stops at the earth, and so does the rest of him
  let nod=27*k+land*8,P=solveAt(nod,0);const low=b=>lowest(m,P,b),face=b=>/^(head|warn_face)$/.test(b);
  for(let n=0;n<10&&low(face)<-1;n++)P=solveAt(nod-=6,0);
  const under=low(b=>/^(head|body|torso|warn_chest|warn_face)$/.test(b));if(under<-1)P=solveAt(nod,-under);
  if(g>0){const top=lowest(m,P,b=>b=='torso')+30;P.grave.p[1]=(top-lowest(m,P,b=>b=='grave'))*g+(1-g)*22*Math.min(1,g*6)}
  return P});
 // both hands go into the earth, take hold of the dead and drag them up. Strike 1.5
 A.grasping_dead=bake(m,2.3,false,20,(t,s)=>{const x=way([0,HANDS.right],[.45,[24,44,-22]],[.8,[11,2,-38]],[1.3,[11,2,-36]],[1.5,[17,36,-34]],[1.75,[18,34,-32]],[2.3,HANDS.right])(t),sh=tremble(t,.8,1.35,7);
  const pitch=track([0,0],[.45,8],[.8,-12],[1.3,-14],[1.5,12],[1.8,9],[2.3,0])(t),extra=stir(t,2.3,1.6);extra.body={p:[sh,track([0,0],[.8,-3],[1.3,-4],[1.5,1],[2.3,0])(t),0]};
  return solve({torso:{r:[pitch,sh*3,0]},head:[track([0,0],[.8,14],[1.3,18],[1.5,-12],[2.3,0])(t),0,sh*8],extra,hands:{right:[x[0]+sh*1.5,x[1],x[2]],left:[-x[0]+sh*1.5,x[1],x[2]]}},s)});
 // he beats the stone on his own back, twice, and then rears and roars. Strike 1
 A.enrage=bake(m,1.8,false,24,(t,s)=>{const x=way([0,HANDS.right],[.35,[30,52,-8]],[.55,[9,52,4]],[.68,[24,58,-4]],[.8,[9,52,4]],[1,[42,60,-12]],[1.45,[42,58,-12]],[1.8,HANDS.right])(t),sh=tremble(t,1,1.45,11),
   hit=knock(t,.55,.2)+knock(t,.8,.2),extra=stir(t,1.8,2);extra.body={p:[sh,track([0,0],[.8,0],[1,4],[1.45,3],[1.8,0])(t),0]};extra.grave={r:[hit*10,0,hit*6]};
  return solve({torso:{r:[track([0,0],[.55,9],[.8,9],[1,20],[1.45,17],[1.8,0])(t)+hit*3,sh*4,0]},head:[track([0,0],[.55,14],[.85,16],[1,-20],[1.45,-16],[1.8,0])(t),sh*6,sh*10],extra,
   hands:{right:x,left:[-x[0],x[1],x[2]]}},s)});
 // the chains give way: the stone slides, hangs, and is gone at 1
 A.stone_falls=bake(m,1.2,false,30,(t,s)=>{const slip=track([0,0],[.35,.25],[.7,.5],[1,1],[1.2,1])(t),sh=tremble(t,.1,1,9),extra=chains(stir(t,1.2,2),t,1.2,9);
  extra.grave={r:[-30*slip+sh*5,0,16*slip+sh*4],p:[0,-6*slip,7*slip],s:t<1?1:0};extra.body={p:[sh,track([0,0],[.7,-3],[1,-1],[1.2,2])(t),track([0,0],[1,3],[1.2,-2])(t)]};
  return solve({torso:{r:[track([0,0],[.7,11],[1,8],[1.2,-7])(t),sh*4,6*slip*(t<1?1:0)]},head:[track([0,0],[.7,-14],[1.2,9])(t),sh*7,sh*9],extra},s)});
 A.unburdened=bake(m,1.4,true,14,(t,s)=>{const b=sin(t/1.4*TAU),extra=chains(stir(t,1.4,1),t,1.4,4);extra.grave=rest.grave;
  return solve({torso:{r:[-6+b*3,0,b],p:[0,b*.8,0]},head:[8-b*5,b*4,6],extra},s)});
 A.unburdened_walk=bake(m,1.6,true,14,(t,s)=>{const u=t/1.6,hand=(n,sg)=>{const[y,z]=stride(u+(sg>0?0:.5),26,13);return[HANDS[n][0],3+y,HANDS[n][2]+z]};
  const roll=sin(u*TAU)*5,extra=chains(stir(t,1.6,1),t,1.6,8);extra.grave=rest.grave;extra.body={p:[sin(u*TAU)*1.6,sin(u*TAU*2),0]};
  for(const[n,sg]of[['right',1],['left',-1]]){extra['leg_'+n]={r:[0,sin(u*TAU+sg)*8,0]};extra['shin_'+n]={r:[0,sin(u*TAU+sg-1.2)*10,0]}}
  return solve({torso:{r:[-4,sin(u*TAU)*7,roll]},head:[5,-sin(u*TAU)*5,-roll*.8],extra,hands:{right:hand('right',1),left:hand('left',-1)}},s)});
 // no stone to hide behind: both fists. Strike 0.6
 A.unburdened_cleave=bake(m,1.45,false,30,(t,s)=>{const x=way([0,HANDS.right],[.4,[21,72,-6]],[.48,[20,76,-2]],[.6,[8,4,-40]],[1,[8,4,-40]],[1.45,HANDS.right])(t),shake=knock(t,.6),extra=stir(t,1.45,1);
  extra.grave=rest.grave;extra.body={p:[0,shake*2.5-track([0,0],[.55,0],[.62,3],[1,2],[1.45,0])(t),track([0,0],[.45,3],[.6,-5],[1,-4],[1.45,0])(t)]};
  return solve({torso:{r:[track([0,0],[.42,17],[.48,18],[.6,-15],[1,-12],[1.45,0])(t),0,0]},head:[track([0,0],[.45,-12],[.6,14],[1,10],[1.45,0])(t),0,0],extra,hands:{right:x,left:[-x[0],x[1],x[2]]}},s)});
 // bent double, both hands on the stone behind, and it is heaved up over him: done at 1.5
 A.stone_lift=bake(m,1.5,false,20,(t,s)=>{const x=way([0,HANDS.right],[.4,[17,8,8]],[.9,[20,48,8]],[1.3,[13,56,8]],[1.5,HANDS.right])(t),sh=tremble(t,.4,1.3,8),extra=chains(stir(t,1.5,1.5),t,1.5,7);
  extra.grave=rest.grave;extra.body={p:[sh,track([0,0],[.4,-6],[1,-5],[1.35,0],[1.5,-1])(t),0]};
  return solve({torso:{r:[track([0,0],[.4,-13],[.9,6],[1.3,14],[1.5,0])(t),sh*4,0]},head:[track([0,0],[.4,18],[1.3,-10],[1.5,0])(t),0,sh*8],extra,hands:{right:x,left:[-x[0],x[1],x[2]]}},s)});
 A.walk.steps=[.04,1.04];A.unburdened_walk.steps=[.04,.84];
 return m}

// ---------------------------------------------------------------- the Grave of Nations
/** The front three segments rear about the joint that the long body follows from: by p[0] the third, p[1] the second,
 * p[2] the first, in degrees, upwards. seg_4 on belong to the game. */
function rear(m,p){const out={},joints=[1,2,3,4].map(i=>i<4?bone(m,'seg_'+i).pivot:bone(m,'seg_4').pivot);let at=joints[3];
 for(let i=2;i>=0;i--){const a=p[2-i]*D,v=joints[i].map((x,k)=>x-joints[i+1][k]),end=at,w=[v[0],Math.cos(a)*v[1]-sin(a)*v[2],sin(a)*v[1]+Math.cos(a)*v[2]];
  at=end.map((x,k)=>x+w[k]);out['seg_'+(i+1)]={r:[p[2-i],0,0],p:at.map((x,k)=>x-joints[i][k])}}return out}

export function animateCentipede(m){
 m.pose=null;const quads=m.quads();
 const tipOf=(low,pick)=>{const V=quads.filter(q=>q.b==low).flatMap(q=>q.p),y=Math.min(...V.map(v=>v[1])),U=V.filter(v=>v[1]<y+1.5);return[0,1,2].map(i=>U.reduce((n,v)=>n+v[i],0)/U.length)};
 // every limb the long body stands on: its two bones, where its hand or foot rests, and its place in the wave
 const limbs=[];for(const b of m.bones){const q=b.name.match(/^seg_(\d+)_(arm|leg)_(left|right)$/)||b.name.match(/^()(leg)_(left|right)$/);if(!q)continue;
  const low=m.bones.find(c=>c.parent==b.name).name,rest=tipOf(low);limbs.push({up:b.name,low,rest,tip:local(m,low,rest),i:+q[1]||3,side:q[3]=='right'?1:-1,high:rest[1]>8})}
 const hands=Object.fromEntries(['right','left'].map(n=>[n,bone(m,'item_'+n).pivot]));
 const chain={left:[-3,-9,9],end:[-2,-1,15]};
 /** o: rear [3], torso r, head r, hands {side: point}, gait(limb) -> [dy, dz], chain direction, extra. */
 const solve=(o,s)=>{const P={...rear(m,o.rear??[0,0,0]),torso:{r:o.torso??[0,0,0]},head:{r:o.head??[0,0,0]},...o.extra};
  for(const g of limbs){const[dy,dz]=o.gait?.(g)??[0,0];
   s[g.up]=reach(m,P,g.up,g.low,g.tip,[g.rest[0],g.rest[1]+dy,g.rest[2]+dz],s[g.up])}
  for(const n of['right','left'])s[n]=reach(m,P,'arm_'+n,'forearm_'+n,hands[n],o.hands?.[n]??hands[n],s[n]);
  const a=bone(m,'chain_left').pivot,b=bone(m,'chain_left_2').pivot,v=b.map((x,i)=>x-a[i]),w=[4,-1,29];
  dangle(m,P,['chain_left','chain_left_2'],[v,w],[onFloor(m,P,'chain_left',o.chain??v,v,6),o.chainEnd??o.chain??w]);
  return P};
 const reachers=(extra,a,amp)=>{for(const[b,ph]of[['seg_6_reach_right',0],['seg_9_reach_left',2.4]])extra[b]={r:[sin(a+ph)*14*amp,Math.cos(a+ph)*11*amp,sin(a*2+ph)*7*amp]};return extra};
 const A=m.anims={};
 // the reared part barely breathes; then a shudder of hands runs up the whole length of it, and the head snaps over
 A.idle=bake(m,6,true,10,(t,s)=>{const b=sin(t/6*TAU*2),jerk=track([0,0],[4.3,0],[4.42,1],[5.2,1],[5.95,0])(t),extra=reachers({},t/6*TAU,.7);
  return solve({rear:[b*.6,b*.6,b*.5],torso:[b*1.2,sin(t/6*TAU)*3,0],head:[-b+jerk*5,jerk*-11,jerk*19],extra,
   gait:g=>{const v=t-3.4-(11-g.i)*.1;return v>0&&v<.3?[sin(v/.3*Math.PI)*(g.side>0?8:6),-v*6]:[0,0]},
   hands:{right:mix(hands.right,[19,52,-31],jerk),left:hands.left}},s)});
 // the legs go in one wave from the tail forward; the front rides above them and looks at you
 A.walk=bake(m,1.2,true,20,(t,s)=>{const u=t/1.2,a=u*TAU,extra=reachers({},a,1);
  return solve({rear:[sin(a*2)*2.2,sin(a*2-.8)*2.4,sin(a*2-1.6)*2.2],torso:[sin(a*2-2)*2.5,sin(a)*7,sin(a)*3],head:[-sin(a*2-2)*2,-sin(a)*6,-sin(a)*2],extra,
   gait:g=>stride(u+g.i*.17+(g.side>0?0:.5),g.high?8:16,g.high?5:7),
   hands:{right:[hands.right[0],hands.right[1]+sin(a)*4,hands.right[2]+Math.cos(a)*7],left:[hands.left[0],hands.left[1]-sin(a)*4,hands.left[2]-Math.cos(a)*7]},chain:[-3+sin(a)*3,-9,9]},s)});
 // it draws up to twice your height and comes down on you with both hands. Strike 0.6
 A.cleave=bake(m,1.6,false,30,(t,s)=>{const up=track([0,0],[.44,1],[.5,1.06],[.6,-1],[1.05,-.86],[1.6,0])(t),R=up>0?[up*9,up*9,up*8]:[up*34,up*34,up*26],shake=knock(t,.6);
  const hand=sg=>way([0,sg>0?hands.right:hands.left],[.42,[sg*27,104,-6]],[.49,[sg*28,108,-1]],[.6,[sg*9,14,-24]],[1.05,[sg*9,14,-24]],[1.6,sg>0?hands.right:hands.left])(t);
  return solve({rear:R.map(v=>v+shake*2),torso:[up*(up>0?10:28),0,0],head:[track([0,0],[.45,-14],[.6,24],[1.05,18],[1.6,0])(t),0,0],hands:{right:hand(1),left:hand(-1)},
   extra:reachers({},t*9,1),chain:t<.3?undefined:t<.5?[0,.4,1]:t<.6?mix([0,1,0],[.3,-.8,-.55],ease((t-.5)/.1)):t<1.15?[.3,-.8,-.55]:undefined,chainEnd:t>=.56&&t<1.15?[.45,-.1,-.9]:undefined},s)});
 // it stands as high as it can, arms wide, the whole length trembling; then plunges hands and face to the earth. Strike 2
 A.raise_dead=bake(m,2.75,false,20,(t,s)=>{const up=track([0,0],[1,1],[1.82,1.15],[2,-1],[2.35,-.9],[2.75,0])(t),sh=tremble(t,.8,1.82,7),R=up>0?[up*10,up*9,up*7]:[up*34,up*34,up*26],shake=knock(t,2,.55);
  const hand=sg=>way([0,sg>0?hands.right:hands.left],[.5,[sg*34,62,-18]],[1.05,[sg*40,100,-10]],[1.82,[sg*38,108,-4]],[2,[sg*17,10,-28]],[2.35,[sg*17,10,-28]],[2.75,sg>0?hands.right:hands.left])(t);
  return solve({rear:R.map((v,i)=>v+sh*(2-i*.3)+shake*2),torso:[up*(up>0?9:28),sh*5,0],head:[track([0,0],[1,-12],[1.82,-18],[2,28],[2.35,22],[2.75,0])(t),0,sh*11],hands:{right:hand(1),left:hand(-1)},
   gait:g=>{const v=Math.max(0,tremble(t-g.i*.05,.7,1.9,4));return[v*5,0]},extra:reachers({},t*7,1.6)},s)});
 // the chain arm swings the weight round over the head and throws it out flat. Strike 1.5
 A.chain_drag=bake(m,2.4,false,24,(t,s)=>{const hand=way([0,hands.left],[.5,[-22,104,-8]],[1.2,[-22,106,-6]],[1.34,[-24,96,12]],[1.5,[-10,52,-48]],[1.85,[-11,46,-46]],[2.4,hands.left])(t);
  const spin=1.5*TAU*Math.max(0,Math.min(t,1.34)-.35)**1.7,r=t>.45&&t<1.3?6:0;
  const dir=t<.3?undefined:t<1.34?[Math.cos(spin-.9),.2,sin(spin-.9)]:t<1.5?mix([0,.4,1],[.15,-.1,-1],ease((t-1.34)/.16)):t<1.95?[.15,-.4,-1]:undefined;
  const lean=track([0,0],[.6,6],[1.3,8],[1.5,-9],[1.85,-7],[2.4,0])(t),twist=track([0,0],[.6,14],[1.3,26],[1.5,-22],[1.85,-18],[2.4,0])(t);
  return solve({rear:[lean*.6,lean*.7,lean*.6],torso:[lean,twist,0],head:[-lean*.6,-twist*.85,0],chain:dir,extra:reachers({},t*5,.8),
   hands:{left:[hand[0]+Math.cos(spin)*r,hand[1],hand[2]+sin(spin)*r],right:way([0,hands.right],[.6,[24,56,-28]],[1.5,[26,42,-30]],[2.4,hands.right])(t)}},s)});
 // ---- the other moves
 const gone={grave:{s:0}},pair=(x,y,z)=>({right:[x,y,z],left:[-x,y,z]}),mirror=x=>({right:x,left:[-x[0],x[1],x[2]]}),rs=()=>[hands.right[0],hands.right[1],hands.right[2]];
 A.hurt=bake(m,.4,false,30,(t,s)=>{const k=track([0,0],[.08,1],[.4,0])(t);
  return solve({rear:[k*4,k*4,k*3],torso:[k*7,k*5,-k*4],head:[-k*10,k*6,k*10],extra:{grave:{r:[k*4,0,-k*5]}}},s)});
 // it comes apart from the tail forward, each segment dropping where it is and rolling off the line, and the reared
 // part falls on its face last. Over in 0.9 s
 const husks=[4,5,6,7,8,9,10,11].map(i=>{const name='husk_'+i,legs=limbs.filter(g=>g.i==i);
  const at=(k,hop)=>{const side=i%2?1:-1,P={[name]:{r:[(i%3-1)*9*k,(i%2?7:-9)*k,side*(24+(i%3)*9)*k],p:[side*(2+i%3*2)*k,0,(i-3)*.7*k]}};
   for(const g of legs)P[g.up]={r:[0,0,-g.side*(g.high?20:62)*k]};
   const under=lowest(m,P,b=>{for(let c=bone(m,b);c;c=c.parent&&bone(m,c.parent))if(c.name==name)return!b.startsWith('warn');return false});
   P[name].p[1]=-under*k+hop;return P};
  return{start:(11-i)*.055,at}});
 A.death=bake(m,.9,'hold',30,(t,s)=>{const k=Math.min(1,Math.max(0,t-.3)/.38)**2,land=knock(t,.68,.2),extra=reachers({},t*8,1-k);
  const P=solve({rear:[-31*k+land*4,-33*k+land*4,-25*k],torso:[-32*k,10*k,14*k],head:[32*k+land*8,-12*k,44*k],extra,
   hands:{right:mix(hands.right,[30,13,-34],k),left:mix(hands.left,[-32,13,-22],k)}},s);
  for(const h of husks){const f=Math.min(1,Math.max(0,t-h.start)/.24)**2;Object.assign(P,h.at(f,knock(t,h.start+.24,.14)*2))}
  return P});
 // it lies down on its hands, takes hold of what is under the earth and rears with it. Strike 1.5
 A.grasping_dead=bake(m,2.3,false,20,(t,s)=>{const x=way([0,rs()],[.45,[26,80,-20]],[.8,[13,9,-44]],[1.3,[13,9,-40]],[1.5,[22,66,-30]],[1.75,[23,62,-28]],[2.3,rs()])(t),sh=tremble(t,.8,1.35,7),
   up=track([0,0],[.45,.4],[.8,-1],[1.3,-1],[1.5,.9],[1.8,.7],[2.3,0])(t),R=up>0?[up*9,up*9,up*8]:[up*30,up*30,up*22];
  return solve({rear:R.map(v=>v+sh*2),torso:[up*(up>0?10:26),sh*5,0],head:[track([0,0],[.8,18],[1.3,22],[1.5,-16],[2.3,0])(t),0,sh*10],hands:mirror(x),extra:reachers({},t*7,1.4)},s)});
 // it beats the stone on its back with both hands, twice, and screams upright. Strike 1
 A.enrage=bake(m,1.8,false,24,(t,s)=>{const x=way([0,rs()],[.35,[32,94,-8]],[.55,[10,84,6]],[.68,[26,96,-6]],[.8,[10,84,6]],[1,[42,100,-14]],[1.45,[42,96,-14]],[1.8,rs()])(t),sh=tremble(t,1,1.45,11),hit=knock(t,.55,.2)+knock(t,.8,.2),
   up=track([0,0],[.55,.4],[.85,.4],[1,1.2],[1.45,1],[1.8,0])(t);
  return solve({rear:[up*9+sh*2,up*9,up*7],torso:[up*9+hit*4,sh*6,0],head:[track([0,0],[.55,14],[.85,16],[1,-24],[1.45,-20],[1.8,0])(t),sh*8,sh*12],hands:mirror(x),
   gait:g=>[Math.max(0,tremble(t-g.i*.05,.9,1.5,4))*5,0],extra:{...reachers({},t*9,2),grave:{r:[hit*8,0,hit*5]}}},s)});
 A.stone_falls=bake(m,1.2,false,30,(t,s)=>{const slip=track([0,0],[.35,.25],[.7,.5],[1,1],[1.2,1])(t),sh=tremble(t,.1,1,9);
  return solve({rear:[track([0,0],[.7,5],[1.2,-7])(t),track([0,0],[.7,5],[1.2,-7])(t),0],torso:[track([0,0],[.7,10],[1.2,-8])(t),sh*5,7*slip*(t<1?1:0)],head:[track([0,0],[.7,-14],[1.2,9])(t),sh*8,sh*10],
   extra:{...reachers({},t*9,1.6),grave:{r:[-24*slip+sh*5,0,18*slip+sh*4],p:[0,-4*slip,8*slip],s:t<1?1:0}}},s)});
 A.unburdened=bake(m,1.4,true,14,(t,s)=>{const b=sin(t/1.4*TAU);
  return solve({rear:[b*1.6-5,b*1.6-5,b],torso:[-4+b*4,b*2,0],head:[7-b*6,b*5,7],extra:{...reachers({},t/1.4*TAU,1),...gone}},s)});
 A.unburdened_walk=bake(m,1,true,20,(t,s)=>{const u=t,a=u*TAU;
  return solve({rear:[sin(a*2)*2.6-4,sin(a*2-.8)*2.8-4,sin(a*2-1.6)*2.4],torso:[sin(a*2-2)*3,sin(a)*8,sin(a)*4],head:[-sin(a*2-2)*2,-sin(a)*6,0],extra:{...reachers({},a,1.4),...gone},
   gait:g=>stride(u+g.i*.17+(g.side>0?0:.5),g.high?8:16,g.high?5:7),hands:{right:[hands.right[0],hands.right[1]+sin(a)*5,hands.right[2]+Math.cos(a)*9],left:[hands.left[0],hands.left[1]-sin(a)*5,hands.left[2]-Math.cos(a)*9]}},s)});
 // Strike 0.6, both hands where the blow lands
 A.unburdened_cleave=bake(m,1.45,false,30,(t,s)=>{const up=track([0,0],[.44,1],[.5,1.06],[.6,-1],[1,-.86],[1.45,0])(t),R=up>0?[up*9,up*9,up*8]:[up*34,up*34,up*26],shake=knock(t,.6),
   x=way([0,rs()],[.42,[26,104,-6]],[.49,[27,108,-1]],[.6,[9,12,-44]],[1,[9,12,-44]],[1.45,rs()])(t);
  return solve({rear:R.map(v=>v+shake*2),torso:[up*(up>0?10:28),0,0],head:[track([0,0],[.45,-14],[.6,24],[1,18],[1.45,0])(t),0,0],hands:mirror(x),
   chain:t<.3?undefined:t<.5?[0,.4,1]:t<1.1?[.3,-.8,-.55]:undefined,extra:{...reachers({},t*9,1),...gone}},s)});
 A.stone_lift=bake(m,1.5,false,20,(t,s)=>{const x=way([0,rs()],[.4,[22,30,8]],[.9,[24,86,10]],[1.3,[14,94,10]],[1.5,rs()])(t),sh=tremble(t,.4,1.3,8),up=track([0,0],[.4,-.8],[.9,.3],[1.3,.8],[1.5,0])(t),R=up>0?[up*9,up*9,up*7]:[up*26,up*26,up*18];
  return solve({rear:R,torso:[up*16,sh*5,0],head:[track([0,0],[.4,20],[1.3,-12],[1.5,0])(t),0,sh*10],hands:mirror(x),extra:{...reachers({},t*7,1.4),...gone}},s)});
 // it arrives: a heap of the dead that draws itself up, and only then finds you. 2.5 s
 A.spawn=bake(m,2.5,false,24,(t,s)=>{const low=track([0,1],[.45,1],[1.5,-.2],[1.75,-.25],[2.5,0])(t),k=Math.max(0,low),up=Math.max(0,-low),sh=tremble(t,.2,1.5,6),snap=track([0,0],[1.55,0],[1.68,1],[2.1,1],[2.5,0])(t);
  const x=way([0,[22,15,-30]],[.7,[24,15,-36]],[1.1,[26,30,-34]],[1.6,[36,84,-16]],[2,[35,82,-16]],[2.5,rs()])(t);
  return solve({rear:[-30*k+up*30,-32*k+up*28,-24*k+up*20],torso:[-30*k+up*34+sh*3,sh*6,12*k],head:[34*k-up*24-snap*6,snap*-10,40*k+snap*18+sh*8],hands:mirror(x),
   gait:g=>{const v=tremble(t-g.i*.07,.1,1.6,5);return[Math.max(0,v)*6,-5*k]},extra:reachers({},t*9,.4+1.6*(1-k))},s)});
 A.walk.steps=[.03,.63];A.unburdened_walk.steps=[.03,.53];
 return m}
