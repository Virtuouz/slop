// Animations of the two spider bosses (#36). Every move strikes at the second the server says. The body only
// slides, so that each leg can be solved under it and no foot leaves the ground by accident.
import{ease,track,tremble}from'./boss_kit.mjs';
import{reach}from'./spider_star.mjs';
import{QUARTERS}from'./spider_matriarch.mjs';

/** The config's wind-ups, and the seconds of what the weak state and the arrival play. */
export const STRIKES={slash:.5,web_pounce:1.5,silk_spit:1,silk_lash:1.5,ambush:1,ambush_drop:1.5,enrage:1,
 cocoon_spin:1.5,cocoon_heal:.2,cocoon_torn:.4,cocoon_rise:.4,cocoon_burst:.1};
/** How long the Maw takes to arrive; SilkTyrantMoves says the same. */
export const ARRIVE=2.5;
/** Blocks per second the walks were made for. */
export const SPEEDS=[1.45,1.4];
const TAU=Math.PI*2,D=180/Math.PI,ZERO=[0,0,0],add=(a,b)=>a.map((v,i)=>v+b[i]);
const sm=(...ks)=>track(...ks);
/** A leg that can't quite get there goes as far as it can. */
const solve=(l,move)=>{for(let k=1;k>.2;k-=.05)try{return reach(l,move.map(v=>v*k))}catch{}return reach(l,ZERO)};
/** pose(t) gives {body: [x,y,z], feet: {leg: [x,y,z] from where it stands}, bones: {name: {r, p, s}}}. */
function bake(m,len,loop,pose){
 const N=Math.ceil(len*20-1e-6),keys={},push=(b,c,t,v)=>((keys[b]??={})[c]??=[]).push([t,v]);
 for(let i=0;i<=N;i++){const t=+(len*i/N).toFixed(4),P=pose(t),body=P.body??ZERO;
  push('body','p',t,body);
  for(const[name,l]of Object.entries(m.rest)){const rot=solve(l,(P.feet?.[name]??ZERO).map((v,k)=>v-body[k]));['','_lower','_foot'].forEach((s,j)=>push(name+s,'r',t,rot[j]));}
  for(const[b,ch]of Object.entries(P.bones??{}))for(const[c,v]of Object.entries(ch))push(b,c,t,v);}
 return{length:len,loop,keys};}
const legs=(m,fn)=>Object.fromEntries(Object.entries(m.rest).map(([n,l],i)=>[n,fn(l,i,n)]));
const out=(l,k,y=0)=>[l.dir[0]*k,y,l.dir[2]*k];
const front=(r,l)=>({blade_right:r,blade_left:l});

// ---- the Crimson Matriarch
/** The four quarters of the face: 0 shut, 1 wide open. */
const petals=k=>Object.fromEntries(QUARTERS.map(([n,sx,sy])=>[n,{p:[sx*4.5*k,sy*4.5*k,-3*k],r:[sy*34*k,-sx*34*k,sx*sy*-8*k]}]));
/** The brood under her skin, each in its own time. */
const brood=(t,len,deep,f0=1)=>Object.fromEntries([...Array(7)].map((_,i)=>{const f=(i%3+1)*f0,ph=i*1.9,v=Math.max(0,Math.sin(TAU*f*t/len+ph))**2;
 return['brood_'+(i+1),{s:1+v*.24*deep,p:[Math.sin(TAU*t/len+ph)*1.2*deep,v*2*deep,Math.cos(TAU*t/len+ph)*1.2*deep]}]}));
const jaws=a=>({jaw_right:{r:[0,-8*a,10*a]},jaw_left:{r:[0,8*a,-10*a]}});
/** The two halves of the cocoon: how far apart, and how big. */
const shell=(apart,size=1,shake=0)=>({shell:{s:size},shell_right:{r:[0,shake*4,-apart*75],p:[apart*10+shake,0,0]},shell_left:{r:[0,-shake*4,apart*75],p:[-apart*10-shake,0,0]}});
/** Her cocoon. grow: its size; face: how hard she presses out; lean: it rocks on its foot. */
const egg=({grow=0,tall=0,face=0,turn=0,lean=[0,0]})=>({pod:{r:[lean[0],turn,lean[1]],s:1+grow},pod_face:{p:[0,0,-face*2.5],r:[0,0,face*7]},pod_skin:{s:1+tall}});
/** The torn pieces: flown out so far, fallen so far, and what is left of them. */
const shreds=(out,fall,left)=>Object.fromEntries([...Array(8)].map((_,k)=>{const a=(k*45+10)*Math.PI/180,y=k%2?33:17;
 return['shred_'+(k+1),{p:[Math.sin(a)*out*(14+k%3*5),out*(1-out)*22-fall*(y-3),-Math.cos(a)*out*(14+k%3*5)],r:[out*(k%2?70:-55),0,out*(k%2?-40:65)],s:left}]}));
const GROUP=[['blade_right','leg_2_right','leg_1_left','leg_3_left'],['blade_left','leg_2_left','leg_1_right','leg_3_right']];
export function matriarchAnims(m){
 const A={},climbOld=m.anims.climb;
 A.idle=bake(m,8,'loop',t=>{const feel=sm([4.6,0],[4.75,1],[6.4,1],[7,0])(t),tap=tremble(t,5,6,4)*3;
  return{body:[0,-1+Math.cos(TAU*t/4),0],feet:{blade_right:[-4*feel,13*feel+tap*feel,-9*feel]},
   bones:{...brood(t,8,1,2),abdomen:{s:1+.04*(1-Math.cos(TAU*t/4))/2},...jaws(sm([3,0],[3.15,1],[3.5,0])(t)),
    hand:{r:[18*sm([5.8,0],[6.1,1],[6.4,0],[6.7,.8],[7.2,0])(t),0,0]}}}});
 // two sets of four legs; the body drops onto each set as it lands
 const len=1.5,S=24,duty=.6;
 A.walk=bake(m,len,'loop',t=>{const feet={};let dip=0,sway=0;
  GROUP.forEach((g,gi)=>{const u=(t/len+gi*.5)%1,sw=1-duty;
   for(const n of g){if(u<sw){const x=u/sw;feet[n]=[0,Math.sin(x*Math.PI)*9,S/2-S*ease(x)]}else feet[n]=[0,0,-S/2+S*(u-sw)/duty]}
   const since=(u-sw+1)%1;if(since<.2)dip=Math.max(dip,since<.07?since/.07:1-(since-.07)/.13);
   if(u<sw)sway+=(gi?-1:1)*Math.sin(u/sw*Math.PI)});
  return{body:[sway*2.2,-1-dip*3,0],feet,bones:{...brood(t,len,.9),abdomen:{p:[-sway*1.5,-dip*1.5,0],r:[dip*3,sway*4,0]}}}});
 A.walk.steps=[.6,1.35];
 // both blades go up high and wide, the face splits, and they come down across each other
 A.slash=bake(m,1.15,'once',t=>{const up=sm([0,0],[.36,1],[.42,1],[.5,0])(t),cut=sm([.42,0],[.5,1],[.75,1],[1.1,0])(t),open=sm([0,0],[.15,.35],[.4,1],[.7,1],[1.05,0])(t);
  const side=s=>[s*(9*up-14*cut),27*up+cut,6*up-16*cut];
  return{body:[tremble(t,.15,.42)*.8,3*up-3.5*cut,5*up-7*cut],feet:front(side(1),side(-1)),bones:{...petals(open),...jaws(open),abdomen:{r:[-6*up+5*cut,0,0]},...brood(t,1.15,1)}}});
 // she flattens herself, trembling, the face opening in three jerks; then she leaps and lands on all eight
 A.web_pounce=bake(m,2.6,'once',t=>{const down=sm([0,0],[.5,.55],[1.35,1],[1.5,0])(t),air=sm([1.42,0],[1.58,1],[1.95,.7],[2.1,0])(t),land=sm([2.02,0],[2.12,1],[2.3,.7],[2.6,0])(t),
   open=sm([0,0],[.15,.22],[.55,.22],[.65,.55],[1.05,.55],[1.15,1],[2.1,1],[2.5,0])(t),q=tremble(t,.6,1.45);
  const feet=legs(m,l=>add(out(l,3*land-7*air),[0,10*air,0]));
  feet.blade_right=add(feet.blade_right,[3*air,12*air,-4*air]);feet.blade_left=add(feet.blade_left,[-3*air,12*air,-4*air]);
  return{body:[q*1.4,-7*down+4*air-6.5*land,4*down-5*air],feet,bones:{...petals(open),...jaws(open),abdomen:{r:[9*down-8*air,q*3,0],s:1+down*.07},...brood(t,2.6,1+down,3)}}});
 // draws back and swells, the mouth opens behind the face, and she heaves it all forward
 A.silk_spit=bake(m,1.7,'once',t=>{const back=sm([0,0],[.7,1],[.9,1],[1,0])(t),fwd=sm([.9,0],[1,1],[1.2,1],[1.65,0])(t),open=sm([0,0],[.3,.3],[.75,.75],[.95,1],[1.25,1],[1.65,0])(t),q=tremble(t,.4,.97);
  return{body:[q,3*back-3*fwd,8*back-9*fwd],feet:front([3*back,9*back,4*back-4*fwd],[-3*back,9*back,4*back-4*fwd]),
   bones:{...petals(open),...jaws(open*1.2),abdomen:{r:[12*back-7*fwd,0,0],s:1+.09*back},head:{r:[14*back-8*fwd,0,0]},...brood(t,1.7,1.4,2)}}});
 // turns her face far to her right, one blade held out with the strand, and drags both across to her left
 A.silk_lash=bake(m,3.6,'once',t=>{const set=sm([0,0],[1.2,1],[3,1],[3.5,0])(t),turn=sm([0,0],[1.3,-1],[1.5,-1],[3,1],[3.5,0])(t),q=tremble(t,.7,1.45);
  return{body:[9*turn,-3*set+q,0],feet:{blade_right:[(8+20*Math.max(0,turn)*-1)*set,(20-12*Math.max(0,turn))*set,(-6-6*(1-Math.abs(turn)))*set],blade_left:[-6*set,6*set+6*Math.max(0,turn),-8*set]},
   bones:{head:{r:[0,34*turn,-8*turn]},abdomen:{r:[0,-18*turn,0]},...petals(.7*set),...jaws(set),...brood(t,3.6,1.3,3)}}});
 // gathers, then springs straight up out of sight, legs trailing
 A.ambush=bake(m,1.4,'once',t=>{const down=sm([0,0],[.75,1],[.95,1],[1.05,0])(t),up=sm([.95,0],[1.3,1])(t);
  return{body:[tremble(t,.4,.9),-8*down+60*up,0],feet:legs(m,l=>add(out(l,-12*up),[0,46*up,0])),bones:{...petals(.5*down),abdomen:{r:[-10*down+25*up,0,0]},...brood(t,1.4,1,2)}}});
 // comes down from above, legs drawn up, then spreads them all as she hits
 A.ambush_drop=bake(m,2.3,'once',t=>{const high=sm([0,1],[1.05,1],[1.5,0])(t),spread=sm([1.3,0],[1.5,1],[1.8,.8],[2.2,0])(t),hit=sm([1.4,0],[1.55,1],[1.8,.6],[2.2,0])(t);
  return{body:[0,110*high*high-8*hit,0],feet:legs(m,l=>add(out(l,-14*high+8*spread),[0,128*high*high,0])),bones:{...petals(sm([0,1],[1.6,1],[2.2,0])(t)),abdomen:{r:[-25*high+12*hit,0,0],s:1+.08*hit},...brood(t,2.3,1+hit,3)}}});
 // the face flies wide open, she rears and screams, and the brood thrashes
 A.enrage=bake(m,1.8,'once',t=>{const up=sm([0,0],[.8,1],[1.4,1],[1.75,0])(t),open=sm([0,0],[.4,.4],[.95,.6],[1,1.25],[1.4,1.1],[1.75,0])(t),q=tremble(t,.3,1.6);
  return{body:[q*1.6,5*up,6*up],feet:front([8*up,24*up,-2*up],[-8*up,24*up,-2*up]),bones:{...petals(open),...jaws(open*1.3),abdomen:{r:[-14*up,q*5,0],s:1+.1*up},head:{r:[18*up,q*6,0]},...brood(t,1.8,2,5)}}});
 // ---- the cocoon: she draws her legs in and is wound over
 const tuck=k=>legs(m,l=>add(out(l,-15*k),[0,0,0]));
 A.cocoon_spin=bake(m,1.5,'hold',t=>{const k=sm([0,0],[1.4,1])(t);return{body:[tremble(t,.2,1.4),-4*k,0],feet:tuck(k),bones:{root:{s:sm([0,1],[.9,1],[1.45,.6])(t)},wisps_a:{s:sm([0,0],[.25,1.14],[1.45,1])(t),r:[0,200*k,0]},wisps_b:{s:sm([0,0],[.15,0],[.5,1.12],[1.45,1])(t),r:[0,-230*k,0]},
  ...Object.fromEntries([...Array(9)].map((_,i)=>['wisps_row_'+i,{s:sm([0,0],[.6+i*.075,0],[.85+i*.075,1])(t)}])),...brood(t,1.5,.6,2)}}});
 const wound=(t,len,big,face,lean=[0,0])=>({body:[0,-4,0],feet:tuck(1),bones:{...egg({grow:big,face,lean}),...brood(t,len,.6)}});
 // it breathes slowly, and now and then she pushes or jerks inside
 A.cocoon=bake(m,3,'loop',t=>wound(t,3,.03*Math.sin(TAU*t/3),sm([0,0],[1.2,0],[1.5,1],[2,.2],[2.3,0])(t),[0,sm([0,0],[2.4,0],[2.5,3],[2.6,-2],[2.75,0])(t)]));
 A.cocoon_heal=bake(m,.7,'once',t=>wound(t,.7,sm([0,0],[.2,.09],[.7,0])(t),sm([0,0],[.2,.6],[.7,0])(t)));
 A.cocoon_frayed=bake(m,.8,'loop',t=>wound(t,.8,.035*Math.sin(TAU*t/.4),.5+.5*Math.sin(TAU*t/.8),[3*Math.sin(TAU*t/.4),4*Math.sin(TAU*t/.2)]));
 A.cocoon_heal=bake(m,.7,'once',t=>wound(t,.7,sm([0,0],[.2,.14],[.7,0])(t),0));
 A.cocoon_frayed=bake(m,.8,'loop',t=>wound(t,.8,.03*Math.sin(TAU*t/.4),Math.sin(TAU*t/.2)));
 // torn out onto her back, legs working at the air
 // the winding splits and comes away; what stays on her hangs in rags
 const back=(t,len,k,apart)=>({body:[0,0,0],feet:legs(m,(l,i)=>add(out(l,-6*k),[0,k*(5+6*Math.sin(TAU*t*3/len+i*2.2)),k*4*Math.cos(TAU*t*2/len+i)])),
  bones:{root:{r:[0,0,178*k],p:[0,27*k,0]},...petals(.6*k),...brood(t,len,1.6,2)}});
 A.cocoon_torn=bake(m,1,'once',t=>{const P=back(t,1.2,sm([0,0],[.4,1])(t));Object.assign(P.bones,shreds(sm([0,.15],[.35,.85],[1,1])(t),sm([0,0],[.2,.05],[.75,1])(t),sm([0,1],[.65,1],[1,0])(t)));return P});
 A.cocoon_back=bake(m,1.2,'loop',t=>back(t,1.2,1));
 A.cocoon_rise=bake(m,.7,'once',t=>back(t,.7,sm([0,1],[.4,0])(t)));
 A.cocoon_burst=bake(m,.5,'once',t=>{const k=sm([0,0],[.1,.6],[.4,1])(t);return{body:[0,-4+9*k,0],feet:legs(m,l=>out(l,-15*(1-k))),bones:{...shreds(sm([0,.15],[.2,.8],[.5,1])(t),sm([0,0],[.15,.1],[.45,1])(t),sm([0,1],[.3,1],[.5,0])(t)),...petals(.6),...brood(t,.5,1.6,2)}}});
 A.hurt=bake(m,.4,'once',t=>{const k=sm([0,0],[.1,1],[.4,0])(t);return{body:[0,-2.5*k,3*k],bones:{abdomen:{r:[6*k,0,4*k]},...egg({grow:-.05*k,face:k,lean:[7*k,3*k]}),...brood(t,.4,2*k)}}});
 // the game takes a dead mob away after a second
 A.death=bake(m,.9,'hold',t=>{const rear=sm([0,0],[.15,1],[.35,0])(t),fall=sm([.2,0],[.55,1])(t),curl=sm([.35,0],[.8,1])(t);
  return{body:[tremble(t,0,.3)*2,4*rear-11*fall,0],feet:legs(m,l=>add(out(l,-10*curl),[0,10*curl+tremble(t,.55,.85,7)*2,0])),bones:{...petals(sm([0,0],[.15,1],[.9,.75])(t)),abdomen:{s:1-.1*curl}}}});
 // up a wall: her feet against it, walking, and the face still upright, looking out from her back
 const walk=A.walk.keys,mask=climbOld.keys.mask;
 A.climb={length:len,loop:'loop',keys:{...walk,gape:{s:[[0,0]]},root:{r:[[0,[90,0,0]]],p:[[0,[0,46,-27]]]},mask}};
 m.anims=A;}

// ---- the Thousandfold Maw. The game lowers `lift` by DROP while she attacks or lies weak, half a second to get
// there. The strand is stretched to match; a little too long does not show, as it ends inside the knot.
const DROP=64,STRAND=10;
/** The knot and the strand it hangs on. drop: how far the game has it down. x, y, z: its own swing from there. */
const knot=(drop,x=0,y=0,z=0,pitch=0,roll=0)=>{const L=STRAND+drop-y;
 return{abdomen:{p:[x,y,z],r:[pitch,0,roll]},head:{p:[x,y,z]},
  strand:{s:Math.max(.6,Math.hypot(L,x,z)/STRAND+(drop>1?.25:0)),r:[-Math.atan2(z,L)*D,0,Math.atan2(x,L)*D]}}};
const low=t=>DROP*Math.min(1,t/.4);
/** The faces part: 0 as they hang, 1 spread from the middle of the front. */
const faces=k=>Object.fromEntries([[-10,-7,-3],[11,2,-4],[4,-4,0],[0,0,0],[-11,2,-4],[9,9,-4],[0,3,0],[-9,9,-4]].map(([x,y,z],i)=>['face_'+(i+1),{p:[x*k,y*k,z*k],r:[(y>0?14:-14)*k*(y?1:0),-x*2*k,0]}]));
const gape=a=>({jaw_right:{r:[0,0,32*a]},jaw_left:{r:[0,0,-32*a]}});
const cocoonShell=(apart,size=1,shake=0,at=ZERO)=>{const S=shell(apart,size,shake);S.shell.p=at;return S};
const PAIRS=[['blade_right','leg_3_left'],['leg_2_left','leg_1_right'],['blade_left','leg_3_right'],['leg_2_right','leg_1_left']];
export function mawAnims(m){
 const A={};
 A.idle=bake(m,8,'loop',t=>{const u=sm([4.5,0],[5.3,1],[6.6,1],[6.8,0])(t),x=Math.sin(TAU*t/8)*1.5,y=-1+Math.cos(TAU*t/4);
  return{feet:{blade_right:[0,20*u+tremble(t,5.6,6.4,3)*4,-10*u]},bones:{...knot(0,x,y),...gape(sm([2,0],[2.3,.4],[2.9,0])(t))}}});
 const len=2.4,S=40,sw=.22;
 A.walk=bake(m,len,'loop',t=>{const feet={};let dip=0,side=0;
  PAIRS.forEach((g,gi)=>{
   let u;for(const[j,n]of g.entries()){u=(t/len+1-gi/4-j*.05)%1;if(u<sw){const x=u/sw;feet[n]=[0,Math.sin(x*Math.PI)*18,S/2-S*ease(x)]}else feet[n]=[0,0,-S/2+S*(u-sw)/(1-sw)]}
   const since=(u-sw+1)%1;if(since<.16)dip=Math.max(dip,since<.04?since/.04:1-(since-.04)/.12);
   if(u<sw)side+=(gi%2?-1:1)*Math.sin(u/sw*Math.PI)});
  return{feet,bones:knot(0,side*3,-dip*4,0)}});
 // the game raises her as a move ends; this is played then, while the strand is wound back up
 A.reel=bake(m,2,'loop',t=>({bones:knot(DROP*Math.max(0,1-t/.5))}));
 // both front legs go up high and wide, their blades lit, and cross underneath
 A.slash=bake(m,1.3,'once',t=>{const up=sm([0,0],[.34,1],[.43,1],[.5,0])(t),cut=sm([.43,0],[.5,1],[.8,1],[1.25,0])(t);
  const side=s=>[s*(26*up-34*cut),72*up+6*cut,-22*up+4*cut];
  return{body:[0,6*up-6*cut,8*up-8*cut],feet:front(side(1),side(-1)),bones:{...knot(low(t),tremble(t,.15,.45),0,7*up-9*cut),...gape(Math.max(up,cut))}}});
 // the hub sinks onto her folded legs, the knot just clear of the ground; she springs, it trails, she lands wide
 A.web_pounce=bake(m,2.8,'once',t=>{const down=sm([0,0],[.9,.8],[1.36,1],[1.52,0])(t),air=sm([1.44,0],[1.62,1],[1.9,.9],[2.1,0])(t),land=sm([2,0],[2.12,1],[2.4,.7],[2.75,0])(t),
   swing=sm([1.44,0],[1.7,1],[2,.6],[2.2,-.55],[2.45,.25],[2.75,0])(t),q=tremble(t,.6,1.45);
  const body=-46*down+22*air-30*land;
  return{body:[q*2,body,0],feet:legs(m,l=>add(out(l,14*down-30*air+20*land),[0,40*air,0])),
   bones:{...knot(low(t),q*2,Math.max(0,-body)-24*air,34*swing,-24*swing),...faces(.3*land),...gape(sm([.3,0],[1.3,1],[2.3,1],[2.8,0])(t))}}});
 // the faces part and a pale light gathers between them; then the knot snaps forward and throws it
 A.silk_spit=bake(m,1.7,'once',t=>{const open=sm([0,0],[.3,.45],[.8,1],[1.15,1],[1.6,0])(t),back=sm([0,0],[.7,1],[.9,1],[1,0])(t),fwd=sm([.9,0],[1,1],[1.2,1],[1.65,0])(t),q=tremble(t,.45,.97);
  return{bones:{...knot(low(t),q*1.5,5*back,12*back-16*fwd,14*back-12*fwd),...faces(open),...gape(Math.max(back,fwd))}}});
 // the knot swings far to her right with a front leg, then all of it sweeps to her left
 A.silk_lash=bake(m,3.6,'once',t=>{const set=sm([0,0],[1.2,1],[3,1],[3.5,0])(t),turn=sm([0,0],[1.3,-1],[1.5,-1],[3,1],[3.5,0])(t);
  const P={feet:{blade_right:[-24*Math.min(0,turn)*set+4*set,44*set*Math.max(0,-turn),-14*set],blade_left:[-24*Math.max(0,turn)*set-4*set,44*set*Math.max(0,turn),-14*set]},
   bones:{...knot(low(t),-28*turn+tremble(t,.8,1.45),0,-8*set,0,-10*turn),...faces(.4*set),...gape(set)}};
  P.bones.abdomen.r=[0,42*turn,-10*turn];return P});
 // the legs close under her and the knot is snatched up into the hub
 A.ambush=bake(m,1.4,'once',t=>{const down=sm([0,0],[.75,1],[.95,1],[1.05,0])(t),up=sm([.95,0],[1.3,1])(t);
  return{body:[tremble(t,.4,.9)*2,-24*down+60*up,0],feet:legs(m,l=>add(out(l,-45*up),[0,70*up,0])),bones:{...knot(low(t),0,24*down+low(t)*up),...gape(down)}}});
 A.ambush_drop=bake(m,2.3,'once',t=>{const high=sm([0,1],[1.05,1],[1.5,0])(t),spread=sm([1.3,0],[1.5,1],[1.8,.8],[2.2,0])(t),hit=sm([1.4,0],[1.55,1],[1.8,.6],[2.2,0])(t),swing=sm([1.5,0],[1.65,1],[1.9,-.6],[2.1,.2],[2.3,0])(t);
  return{body:[0,130*high*high-30*hit,0],feet:legs(m,l=>add(out(l,-45*high+18*spread),[0,160*high*high,0])),bones:{...knot(DROP,0,28*hit,14*swing,-18*swing),...faces(.5*hit),...gape(1)}}});
 // she stands tall on her hind legs' reach, every face opens, and the front legs beat the ground
 A.enrage=bake(m,1.8,'once',t=>{const up=sm([0,0],[.8,1],[1.4,1],[1.75,0])(t),stamp=sm([.85,0],[1,1],[1.15,0],[1.3,1],[1.45,0])(t),q=tremble(t,.3,1.6);
  return{body:[0,12*up,0],feet:front([10*up,66*up*(1-stamp),-10*up],[-10*up,66*up*(1-stamp),-10*up]),bones:{...knot(low(t),q*5,8*up,0,-18*up),...faces(1.2*up),...gape(1.4*up)}}});
 // ---- the cocoon. The knot is down; she folds in round it
 const tuck=k=>legs(m,l=>out(l,-22*k)),body=-18;
 A.cocoon_spin=bake(m,1.5,'hold',t=>{const k=sm([0,0],[1.4,1])(t);return{body:[tremble(t,.2,1.4)*2,body*k,0],feet:tuck(k),bones:{...knot(low(t),0,18*k),...cocoonShell(0,sm([0,.25],[1.5,1])(t),0,[0,18*k,0])}}});
 const wound=(big,shake,x=0)=>({body:[0,body,0],feet:tuck(1),bones:{...knot(DROP,x,18),...cocoonShell(shake?.1:0,1+big,shake,[x,18,0])}});
 A.cocoon=bake(m,2,'loop',t=>wound(.035*Math.max(0,Math.sin(TAU*t/2))**6,0,Math.sin(TAU*t/2)*1.5));
 A.cocoon_heal=bake(m,.7,'once',t=>wound(sm([0,0],[.2,.14],[.7,0])(t),0));
 A.cocoon_frayed=bake(m,.8,'loop',t=>wound(.03*Math.sin(TAU*t/.4),Math.sin(TAU*t/.2),Math.sin(TAU*t/.4)*2));
 // torn out: the legs give way flat, and the knot lies on its side
 const down=(t,len,k,apart,drop)=>({body:[0,body-52*k*(1),0],feet:legs(m,(l,i)=>add(out(l,-22*(1-k)+10*k),[0,k*Math.max(0,Math.sin(TAU*t*2/len+i*2.2))*14,0])),
  bones:{...knot(drop,0,18*(1-k)+54*k,0,30*k,55*k),...cocoonShell(apart,1,0,[0,18*(1-k)+54*k,0]),...faces(.7*k),...gape(k)}});
 A.cocoon_torn=bake(m,1,'once',t=>down(t,1.2,sm([0,0],[.4,1])(t),sm([.1,0],[.4,1])(t),DROP));
 A.cocoon_back=bake(m,1.2,'loop',t=>down(t,1.2,1,1,DROP));
 A.cocoon_rise=bake(m,.7,'once',t=>{const k=sm([0,1],[.4,0])(t),P=down(t,.7,k,1,DROP*Math.max(0,1-t/.5));P.body=[0,-70*k,0];P.feet=legs(m,l=>out(l,10*k));Object.assign(P.bones,knot(DROP*Math.max(0,1-t/.5),0,54*k,0,30*k,55*k));P.bones.shell.s=sm([0,1],[.6,0])(t);return P});
 A.cocoon_burst=bake(m,.5,'once',t=>{const k=sm([0,0],[.1,.6],[.4,1])(t),d=DROP*Math.max(0,1-t/.5);return{body:[0,body*(1-k),0],feet:tuck(1-k),bones:{...knot(d,0,18*(1-k)),...cocoonShell(k*1.8,1-sm([.2,0],[.5,1])(t),0,[0,18*(1-k),0]),...faces(sm([0,0],[.1,1],[.5,0])(t))}}});
 A.hurt=bake(m,.4,'once',t=>{const k=sm([0,0],[.1,1],[.4,0])(t);return{body:[0,-4*k,4*k],bones:knot(0,3*k,0,3*k)}});
 // ---- arriving: a heap on the ground; the legs open out one by one, and the thread hauls the knot up
 A.spawn=bake(m,ARRIVE,'once',t=>{const haul=sm([1.3,0],[2.2,1])(t),stand=sm([.7,0],[2,1])(t),q=tremble(t,.2,1.4);
  return{body:[0,-62*(1-stand),0],feet:legs(m,(l,i)=>{const k=sm([.1+i*.14,0],[.7+i*.14,1])(t);return add(out(l,-52*(1-k)),[0,k>0&&k<1?Math.sin(k*Math.PI)*30:0,0])}),
   bones:{...knot(DROP*(1-haul),q*3,(1-haul)*Math.min(54,62*(1-stand))*.9,0,0,q*4),...faces(sm([2,0],[2.2,1],[2.5,0])(t)),...gape(sm([2,0],[2.2,1.2],[2.5,0])(t))}}});
 A.death=bake(m,.9,'hold',t=>{const f=sm([.1,0],[.85,1])(t);
  return{body:[tremble(t,0,.7,6)*3,-52*f,0],feet:legs(m,(l,i)=>out(l,8*sm([i*.06,0],[i*.06+.4,1])(t))),bones:{...knot(0,0,-8*f,0,14*f,10*f),...gape(1-f*.3)}}});
 m.anims=A;}
