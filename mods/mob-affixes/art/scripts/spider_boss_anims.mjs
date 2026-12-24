// Animations of the two spider bosses (#36). Every move strikes at the second the server says. The body only
// ever slides, never turns, so that each leg can be solved under it and no foot leaves the ground by accident.
import{ease,track,tremble}from'./boss_kit.mjs';
import{reach}from'./spider_star.mjs';
import{QUARTERS}from'./spider_matriarch.mjs';

/** Rows of the config's wind-ups. */
export const STRIKES={slash:.5,web_pounce:1.5,silk_spit:1};
/** Blocks per second the walks were made for. */
export const SPEEDS=[1.45,1.4];
const TAU=Math.PI*2,ZERO=[0,0,0],add=(a,b)=>a.map((v,i)=>v+b[i]);
const smooth=(...ks)=>track(...ks);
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

// ---- the Crimson Matriarch
/** The four quarters of the face: 0 shut, 1 wide open. */
const petals=k=>Object.fromEntries(QUARTERS.map(([n,sx,sy])=>[n,{p:[sx*4.5*k,sy*4.5*k,-3*k],r:[sy*34*k,-sx*34*k,sx*sy*-8*k]}]));
const front=(r,l)=>({blade_right:r,blade_left:l});
/** The brood under her skin, each in its own time. */
const brood=(t,len,deep,f0=1)=>Object.fromEntries([...Array(7)].map((_,i)=>{const f=(i%3+1)*f0,ph=i*1.9,v=Math.max(0,Math.sin(TAU*f*t/len+ph))**2;
 return['brood_'+(i+1),{s:1+v*.24*deep,p:[Math.sin(TAU*t/len+ph)*1.2*deep,v*2*deep,Math.cos(TAU*t/len+ph)*1.2*deep]}]}));
const jaws=a=>({jaw_right:{r:[0,-8*a,10*a]},jaw_left:{r:[0,8*a,-10*a]}});
const GROUP=[['blade_right','leg_2_right','leg_1_left','leg_3_left'],['blade_left','leg_2_left','leg_1_right','leg_3_right']];
export function matriarchAnims(m){
 const A={};
 // long stillness, the face never moving; then one blade reaches ahead, all at once, and stays there
 A.idle=bake(m,8,'loop',t=>{const feel=smooth([4.6,0],[4.75,1],[6.4,1],[7,0])(t),tap=tremble(t,5,6,4)*3;
  return{body:[0,-1+Math.cos(TAU*t/4),0],feet:{blade_right:[-4*feel,13*feel+tap*feel,-9*feel]},
   bones:{...brood(t,8,1,2),abdomen:{s:1+.04*(1-Math.cos(TAU*t/4))/2},...jaws(smooth([3,0],[3.15,1],[3.5,0])(t)),
    hand:{r:smooth([5.8,0],[6.1,1],[6.4,-.2],[6.7,.8],[7.2,0])(t)>0?[18*smooth([5.8,0],[6.1,1],[6.4,0],[6.7,.8],[7.2,0])(t),0,0]:ZERO}}}});
 // two sets of four legs; the body drops onto each set as it lands
 const len=1.5,S=24,duty=.6;
 A.walk=bake(m,len,'loop',t=>{const feet={};let dip=0,sway=0;
  GROUP.forEach((g,gi)=>{const u=(t/len+gi*.5)%1,sw=1-duty;
   for(const n of g){if(u<sw){const x=u/sw;feet[n]=[0,Math.sin(x*Math.PI)*9,S/2-S*ease(x)]}else feet[n]=[0,0,-S/2+S*(u-sw)/duty]}
   const since=(u-sw+1)%1;if(since<.2)dip=Math.max(dip,since<.07?since/.07:1-(since-.07)/.13);
   if(u<sw)sway+=(gi?-1:1)*Math.sin(u/sw*Math.PI)});
  return{body:[sway*2.2,-1-dip*3,0],feet,bones:{...brood(t,len,.9),abdomen:{p:[-sway*1.5,-dip*1.5,0],r:[dip*3,sway*4,0]}}}});
 // both blades go up high and wide, the face splits, and they come down across each other
 A.slash=bake(m,1.15,'once',t=>{const up=smooth([0,0],[.36,1],[.42,1],[.5,0])(t),cut=smooth([.42,0],[.5,1],[.75,1],[1.1,0])(t),open=smooth([0,0],[.15,.35],[.4,1],[.7,1],[1.05,0])(t);
  const side=s=>[s*(9*up-14*cut),27*up+1*cut,6*up-16*cut];
  return{body:[tremble(t,.15,.42)*.8,3*up-3.5*cut,5*up-7*cut],feet:front(side(1),side(-1)),bones:{...petals(open),...jaws(open),abdomen:{r:[-6*up+5*cut,0,0]},...brood(t,1.15,1)}}});
 // she flattens herself, trembling, the face opening in three jerks; then she leaps and lands on all eight
 A.web_pounce=bake(m,2.6,'once',t=>{const down=smooth([0,0],[.5,.55],[1.35,1],[1.5,0])(t),air=smooth([1.42,0],[1.58,1],[1.95,.7],[2.1,0])(t),land=smooth([2.02,0],[2.12,1],[2.3,.7],[2.6,0])(t),
   open=smooth([0,0],[.15,.22],[.55,.22],[.65,.55],[1.05,.55],[1.15,1],[2.1,1],[2.5,0])(t),q=tremble(t,.6,1.45);
  const feet={};for(const[n,l]of Object.entries(m.rest)){const out=[l.dir[0],0,l.dir[2]];feet[n]=[out[0]*(3*land-7*air),10*air,out[2]*(3*land-7*air)]}
  feet.blade_right=add(feet.blade_right,[3*air,12*air,-4*air]);feet.blade_left=add(feet.blade_left,[-3*air,12*air,-4*air]);
  return{body:[q*1.4,-7*down+4*air-6.5*land,4*down-5*air],feet,bones:{...petals(open),...jaws(open),abdomen:{r:[9*down-8*air,q*3,0],s:1+down*.07},...brood(t,2.6,1+down,3)}}});
 // draws back and swells, the mouth opens behind the face, and she heaves it all forward
 A.silk_spit=bake(m,1.7,'once',t=>{const back=smooth([0,0],[.7,1],[.9,1],[1,0])(t),out=smooth([.9,0],[1,1],[1.2,1],[1.65,0])(t),open=smooth([0,0],[.3,.3],[.75,.75],[.95,1],[1.25,1],[1.65,0])(t),q=tremble(t,.4,.97);
  return{body:[q,3*back-3*out,8*back-9*out],feet:front([3*back,9*back,4*back-4*out],[-3*back,9*back,4*back-4*out]),
   bones:{...petals(open),...jaws(open*1.2),abdomen:{r:[12*back-7*out,0,0],s:1+.09*back},head:{r:[14*back-8*out,0,0]},...brood(t,1.7,1.4,2)}}});
 A.hurt=bake(m,.4,'once',t=>{const k=smooth([0,0],[.1,1],[.4,0])(t);return{body:[0,-2.5*k,3*k],bones:{abdomen:{r:[6*k,0,4*k]},...brood(t,.4,2*k)}}});
 // the legs give way and draw up round her; the face falls open and stays so
 A.death=bake(m,1.8,'hold',t=>{const rear=smooth([0,0],[.3,1],[.7,0])(t),fall=smooth([.4,0],[1.1,1])(t),curl=smooth([.7,0],[1.6,1])(t),feet={};
  for(const[n,l]of Object.entries(m.rest))feet[n]=[-l.dir[0]*10*curl,10*curl+tremble(t,1.1,1.7,7)*2,-l.dir[2]*10*curl];
  return{body:[tremble(t,0,.6)*2,4*rear-11*fall,0],feet,bones:{...petals(smooth([0,0],[.3,1],[1.8,.75])(t)),abdomen:{s:1-.1*curl}}}});
 A.climb=m.anims.climb;m.anims=A;}

// ---- the Thousandfold Maw. The game lowers `lift` by up to DROP while she attacks, half a second to get there,
// and the rope's lengths pay out in step with it.
const DROP=64;
const rope=k=>Object.fromEntries([...Array(8)].map((_,i)=>['rope_'+i,{p:[0,-DROP*k*i/7,0]}]));
const sway=(x,y,z)=>({abdomen:{p:[x,y,z]},head:{p:[x,y,z]}});
const gape=a=>({jaw_right:{r:[0,0,32*a]},jaw_left:{r:[0,0,-32*a]}});
const PAIRS=[['blade_right','leg_3_left'],['leg_2_left','leg_1_right'],['blade_left','leg_3_right'],['leg_2_right','leg_1_left']];
export function mawAnims(m){
 const A={},low=t=>Math.min(1,t/.5);
 // perfectly still but for a slow swing; then one leg comes up and feels ahead on its own
 A.idle=bake(m,8,'loop',t=>{const u=smooth([4.5,0],[5.3,1],[6.6,1],[6.8,0])(t),x=Math.sin(TAU*t/8)*1.5,y=-1+Math.cos(TAU*t/4);
  return{feet:{blade_right:[0,20*u+tremble(t,5.6,6.4,3)*4,-10*u]},bones:{...rope(0),...sway(x,y,0),...gape(smooth([2,0],[2.3,.4],[2.9,0])(t))}}});
 // two feet at a time, opposite ones, and the knot drops as they land
 const len=2.4,S=40,sw=.22;
 A.walk=bake(m,len,'loop',t=>{const feet={};let dip=0,side=0;
  PAIRS.forEach((g,gi)=>{const u=(t/len+1-gi/4)%1;
   for(const n of g){if(u<sw){const x=u/sw;feet[n]=[0,Math.sin(x*Math.PI)*18,S/2-S*ease(x)]}else feet[n]=[0,0,-S/2+S*(u-sw)/(1-sw)]}
   const since=(u-sw+1)%1;if(since<.16)dip=Math.max(dip,since<.04?since/.04:1-(since-.04)/.12);
   if(u<sw)side+=(gi%2?-1:1)*Math.sin(u/sw*Math.PI)});
  return{feet,bones:{...rope(0),...sway(side*3,-dip*4,0)}}});
 // comes down, draws both front legs up and back, and stabs them in underneath
 A.slash=bake(m,1.3,'once',t=>{const up=smooth([0,0],[.36,1],[.42,1],[.5,0])(t),cut=smooth([.42,0],[.5,1],[.8,1],[1.25,0])(t);
  const side=s=>[s*(10*up-30*cut),44*up+8*cut,-4*up+8*cut];
  return{feet:front(side(1),side(-1)),bones:{...rope(low(t)),...sway(tremble(t,.15,.45),0,7*up-9*cut),...gape(Math.max(up,cut))}}});
 // gathers herself over bent legs, then leaps with them all drawn in
 A.web_pounce=bake(m,2.6,'once',t=>{const down=smooth([0,0],[1.3,1],[1.5,0])(t),air=smooth([1.42,0],[1.6,1],[1.95,.8],[2.1,0])(t),land=smooth([2.02,0],[2.12,1],[2.6,0])(t),q=tremble(t,.6,1.45),feet={};
  for(const[n,l]of Object.entries(m.rest))feet[n]=[-l.dir[0]*(22*air-5*land),26*air,-l.dir[2]*(22*air-5*land)];
  return{body:[q*2,-22*down+8*air-12*land,0],feet,bones:{...rope(low(t)),...sway(q*2,0,0),...gape(smooth([.3,0],[1.3,1],[2.2,1],[2.6,0])(t))}}});
 // the knot draws back and up to aim, then snaps forward and the mouth throws
 A.silk_spit=bake(m,1.7,'once',t=>{const back=smooth([0,0],[.7,1],[.9,1],[1,0])(t),out=smooth([.9,0],[1,1],[1.2,1],[1.65,0])(t),q=tremble(t,.45,.97);
  return{body:[0,0,0],feet:front([4*back,26*back,8*back],[-4*back,26*back,8*back]),bones:{...rope(low(t)),...sway(q*1.5,6*back,14*back-16*out),abdomen:{p:[q*1.5,6*back,14*back-16*out],r:[22*back-14*out,0,0]},...gape(Math.max(back,out))}}});
 A.hurt=bake(m,.4,'once',t=>{const k=smooth([0,0],[.1,1],[.4,0])(t);return{body:[0,-4*k,4*k],bones:{...rope(0),...sway(3*k,0,3*k)}}});
 // one leg after another gives way and the knot comes down on its own faces
 A.death=bake(m,2.4,'hold',t=>{const f=smooth([.2,0],[1.8,1])(t),feet={};let i=0;
  for(const[n,l]of Object.entries(m.rest)){const k=smooth([i*.14,0],[i*.14+.7,1])(t);i++;feet[n]=[l.dir[0]*8*k,0,l.dir[2]*8*k]}
  return{body:[tremble(t,0,1.4,6)*3,-52*f,0],feet,bones:{...rope(0),...gape(1-f*.3),abdomen:{r:[14*f,0,10*f],p:[0,-8*f,0]}}}});
 m.anims=A;}
