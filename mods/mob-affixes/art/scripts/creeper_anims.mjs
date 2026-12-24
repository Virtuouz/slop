// Animations of the creeper's looks (#23). The strikes are the wind-ups of #14. The jaws are never
// keyed: they hang open and still while everything behind them moves.
import{wave,R,P,Sc,shake}from'./kit.mjs';
import{special}from'./creeper_lib.mjs';
const LEGS=['leg_front_right','leg_back_left','leg_front_left','leg_back_right'];
/** side: 1 for the mob's right. front: 1 for a front leg. */
const legs=(upper,lower)=>Object.fromEntries(LEGS.flatMap(l=>{const side=l.endsWith('right')?1:-1,front=l.includes('front')?1:-1;
 return[[l,R(upper.map(([t,x,z,both=0])=>[t,x*front+both,0,z*side]))],[l+'_lower',R(lower.map(([t,x,z,both=0])=>[t,x*front+both,0,z*side]))]]}));
const flicker=(len,a)=>({s:[...Array(13)].map((_,i)=>[+(len*i/12).toFixed(3),1+a*[0,.6,.1,1,.3,.7,0,.9,.2,.5,1,.3,0][i]])});
const sc=(len,k,a)=>({s:wave(len,s=>1+Math.max(0,s)*a,8*k)});
const ribs=(len,a)=>({ribs_right:{r:wave(len,s=>[0,s*a,-Math.max(0,s)*a])},ribs_left:{r:wave(len,s=>[0,-s*a,Math.max(0,s)*a])}});
/** The ribs thrown open: [time, degrees]. */
const flare=ks=>({ribs_right:R(ks.map(([t,a])=>[t,0,a,-a])),ribs_left:R(ks.map(([t,a])=>[t,0,-a,a]))});

/** Speed each walk was made for, in blocks per second. */
export const WALK_SPEEDS=[1.9,1.75,1.6,1.45];
/** A walk in which a planted foot moves back at exactly that speed, so that nothing slides. */
function gait(m,t){
 const len=[.66,.9,.8,.85][t],v=WALK_SPEEDS[t]*16,duty=[.6,.6,.65,.75][t],split=[.56,.6,.56,.54][t];
 // when each leg's long step begins, as a part of the loop. Diamond hauls one leg at a time
 const offs=[{leg_front_right:0,leg_back_left:.05,leg_front_left:.29,leg_back_right:.23},{leg_front_right:0,leg_back_left:.09,leg_front_left:.34,leg_back_right:.27},
  {leg_front_left:0,leg_back_right:.08,leg_front_right:.3,leg_back_left:.24},{leg_front_right:0,leg_back_left:.13,leg_front_left:.26,leg_back_right:.38}][t];
 // the swing: how far along it is at u. Gold's foot hangs in the air, Iron's and Diamond's drag and then heave
 const along=[u=>u,u=>u<.3?u/.3*.55:u<.75?.55:.55+(u-.75)/.25*.45,u=>u<.45?u*.35/.45:.35+(u-.45)/.55*.65,u=>u*u*(3-2*u)][t],high=[2,3,1.8,2.4][t],crouch=[1,1.3,1.1,1][t];
 const keys={},ease=u=>u*u*(3-2*u);
 // the body drops a beat after each foot lands: the knees give, deeper the heavier it is
 const lands=LEGS.flatMap(l=>[0,split*len].map(s=>(offs[l]*len+s)%len)),sag=[.3,.4,.8,.8][t];
 const low=time=>crouch+sag*Math.max(...lands.map(at=>{const u=((time-at-.04)%len+len)%len;return u<.06?u/.06:u<.2?(1-(u-.06)/.14)**2:0}));
 for(const leg of LEGS){const lower=leg+'_lower';
  // where the middle of the sole is, up and along, for a turn of hip and knee. The foot turns back by as much
  const F=m.bones.find(b=>b.name==leg+'_foot');
  m.pose=null;const V=m.quads().filter(q=>q.b==F.name).flatMap(q=>q.p),sole=Math.min(...V.map(v=>v[1])),under=V.filter(v=>v[1]<sole+.2);
  const p=[0,1,2].map(i=>under.reduce((n,v)=>n+v[i],0)/under.length);
  const foot=(th,kn,slid=0)=>{m.pose={[leg]:{r:[th,0,0],p:[0,0,slid]},[lower]:{r:[kn,0,0]},[F.name]:{r:[-th-kn,0,0]}};const M=m.matrix(F);return[1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
  // stepping about where the foot stands at rest, so that the leg tilts as little as it can
  m.pose=null;const rest=foot(0,0)[1],near=[1,1,1,1][t],share=[0,0,.35,.5][t],z0=rest*near+m.bones.find(b=>b.name==leg).pivot[2]*(1-near);
  // the knee only folds further the way it already bends
  const fold=Math.sign(m.bones.find(b=>b.name==lower).rotation[0]),knee=b=>fold*Math.max(-8,Math.min(110,fold*b));
  const reach=(y,z,from)=>{const miss=(a,b)=>{const f=foot(a,b,share*(z-rest));return(y-f[0])**2+(z-f[1])**2+2e-5*(a*a+b*b)};
   let[a,b]=from,e=miss(a,b);for(let d=12;d>.2;d/=2)for(let moved=true,n=0;moved&&n<12;n++){moved=false;
    for(const[x,w]of[[1,0],[-1,0],[0,1],[0,-1],[1,1],[-1,-1],[1,-1],[-1,1]]){const A=Math.max(-65,Math.min(65,a+x*d)),B=knee(b+w*d),E=miss(A,B);if(E<e-1e-4){a=A;b=B;e=E;moved=true}}}
   return[a,b]};
  const L=[split*len,(1-split)*len],half=i=>v*duty*L[i]/2,o=offs[leg]*len;
  const state=time=>{let u=((time-o)%len+len)%len,i=0;if(u>=L[0]){u-=L[0];i=1}const st=duty*L[i];
   if(u<=st)return{z:z0-half(i)+v*u,y:low(time),planted:true};const w=(u-st)/(L[i]-st),p=along(w),from=z0+half(i),to=z0-half(1-i);return{z:from+(to-from)*ease(p),y:low(time)+high*Math.sin(Math.PI*Math.min(1,p))**.8,planted:false}};
  const marks=[0,len,...[0,1].flatMap(i=>{const s=o+(i?L[0]:0);return[s,s+duty*L[i]]}).map(x=>x%len)],N=Math.round(len*30);
  const times=[...new Set([...marks,...[...Array(N)].map((_,i)=>len*i/N)].map(x=>+x.toFixed(4)))].sort((a,b)=>a-b).filter((x,i,a)=>!i||x-a[i-1]>.004||x==len);
  let last=[0,fold*25];for(const time of[...times].reverse().slice(0,8).reverse()){const s=state(time);last=reach(s.y,s.z,last)}
  const rows=times.map(time=>{const s=state(time);last=reach(s.y,s.z,last);return[time,...last]});
  keys[leg]={r:rows.map(([time,th])=>[time,[+th.toFixed(2),0,0]])};
  // the heavier two also slide the hip along inside the body, so that the leg tilts less
  if(share)keys[leg].p=rows.map(([time])=>[time,[0,0,+(share*(state(time).z-rest)).toFixed(2)]]);keys[lower]={r:rows.map(([time,,kn])=>[time,[+kn.toFixed(2),0,0]])};
  keys[leg+'_foot']={r:rows.map(([time,th,kn])=>[time,[+(-th-kn).toFixed(2),0,0]])};}
 m.pose=null;
 // above the legs: held in, rigid, then a jerk as if it were about to go
 const K=list=>({r:list.map(([u,...r])=>[+(u*len).toFixed(4),r])}),S=list=>({s:list.map(([u,n])=>[+(u*len).toFixed(4),n])});
 const more=[
  {body:K([[0,0,0,3],[.23,1,0,-4],[.5,0,0,2],[.56,0,0,7],[.73,0,0,-3],[1,0,0,3]]),torso:K([[0,-4,0,0],[.5,-5,0,1],[.6,3,7,-4],[.66,-7,-3,2],[.75,-4,0,0],[1,-4,0,0]]),
   neck:K([[0,0,0,0],[.6,0,0,0],[.66,9,0,-6],[.78,0,0,0],[1,0,0,0]]),core:S([[0,1],[.55,.85],[.66,1.4],[.85,1],[1,1]])},
  // Gold: stiff and upright, a long nothing, then the whole head snaps over
  {torso:K([[0,0,0,0],[.34,1,0,1],[.6,3,0,0],[.7,3,0,0],[.74,-9,6,-3],[.8,2,-2,1],[.9,0,0,0],[1,0,0,0]]),neck:K([[0,0,0,0],[.7,0,0,0],[.74,2,0,-16],[.92,1,0,-13],[.96,0,0,2],[1,0,0,0]]),
   core:S([[0,1],[.7,.8],[.75,1.5],[.9,1],[1,1]])},
  // Iron: the crust side sags and is dragged up again
  {body:K([[0,0,0,-1],[.2,1,0,-6],[.38,2,0,-7],[.52,0,0,1],[.56,0,0,3],[.75,0,0,0],[1,0,0,-1]]),torso:K([[0,1,0,-1],[.38,4,4,-5],[.52,-3,-2,3],[.57,1,0,0],[1,1,0,-1]]),
   slag:K([[0,0,0,0],[.28,2,0,5],[.46,3,0,7],[.56,-4,0,-8],[.64,1,0,3],[.76,0,0,0],[1,0,0,0]]),...{ribs_right:K([[0,0,0,0],[.54,0,0,0],[.58,0,9,-9],[.68,0,0,0],[1,0,0,0]])},
   core:S([[0,1],[.52,.85],[.58,1.4],[.72,1],[1,1]])},
  // Diamond: the whole kiln rolls over each leg in turn, the chimneys and the fire arrive late
  {body:K([[0,0,0,-3],[.18,1.5,0,-1],[.32,0,0,3],[.45,1,0,2],[.57,0,0,2],[.68,1.5,0,-1],[.82,0,0,-4],[1,0,0,-3]]),slag:K([[0,0,0,2],[.3,-1,0,-3],[.44,1,0,-4],[.6,0,0,-1],[.8,-1,0,3],[.94,1,0,4],[1,0,0,2]]),
   torso:K([[0,1,0,0],[.36,3,2,0],[.5,3,2,0],[.53,-2,-1,0],[.58,1,0,0],[1,1,0,0]]),core:S([[0,1],[.5,1],[.55,1.6],[.7,.95],[1,1]])}][t];
 return{len,keys:{...keys,...more}};
}
export function animate(m,t){
 const has=b=>m.bones.some(x=>x.name==b),only=k=>Object.fromEntries(Object.entries(k).filter(([b])=>has(b)));
 // heavier tiers move less and settle later
 const k=[1,1.1,.85,.65][t];
 // idle: held in, then a twitch. The face does not move at all. Behind it, the fire does
 const still=[0,0,0];
 /** Rotation that stays at rest but for short jerks: [time, x, y, z] of each jerk. */
 const jerk=(len,...at)=>({r:[[0,still],...at.flatMap(([u,x,y,z])=>[[u,still],[+(u+.06).toFixed(3),[x,y,z]],[+(u+.11).toFixed(3),[-x*.4,-y*.4,-z*.4]],[+(u+.22).toFixed(3),still]]),[len,still]]});
 const pulse=(len,base,...at)=>({s:[[0,1],...at.flatMap(([u,v])=>[[+(u-.6).toFixed(3),1-base],[u,1],[+(u+.07).toFixed(3),v],[+(u+.3).toFixed(3),1]]),[len,1]]});
 const idle=[
  {torso:jerk(3.4,[2.1,-5,0,7]),neck:jerk(3.4,[2.14,6,0,0]),core:pulse(3.4,.12,[2.1,1.35])},
  {torso:jerk(4.6,[3.2,3,8,0]),neck:jerk(4.6,[1.3,0,0,-9],[3.24,-7,0,4]),core:pulse(4.6,.2,[3.2,1.5])},
  {torso:jerk(4,[1.5,0,0,-4],[1.78,-3,0,-7]),slag:jerk(4,[1.56,0,0,9]),...ribs(4,4),core:pulse(4,.1,[1.5,1.35],[3.1,1.2])},
  {torso:{r:[[0,still],[2.4,[-2.5,0,0]],[3.6,[-3,0,0]],[3.7,[3,0,2]],[3.8,[-1,0,-1]],[4.2,still],[5,still]]},slag:jerk(5,[3.66,-5,0,3]),core:pulse(5,.06,[3.6,1.7])}][t];
 const walk=gait(m,t);
 const x=(t,v)=>[t,v*k,0,0],A={};
 A.idle={length:[3.4,4.6,4,5][t],loop:'loop',keys:idle};
 A.walk={length:walk.len,loop:'loop',keys:walk.keys};
 // a butt with the whole body; the head stays level and calm
 A.attack={length:.45,loop:'once',keys:{body:P([[0,0,0,0],[.12,0,0,1.5*k],[.22,0,0,-3*k],[.45,0,0,0]]),
  torso:R([x(0,0),x(.12,14),x(.22,-24),x(.3,-20),x(.45,0)]),neck:R([x(0,0),x(.12,-6),x(.22,16),x(.45,0)]),core:Sc([[0,1],[.22,1.5],[.45,1]]),slag:R([x(0,0),x(.22,8),x(.3,-10),x(.45,0)]),
  ...legs([[0,0,0],[.22,-8,0],[.45,0,0]],[[0,0,0],[.22,6,0],[.45,0,0]])}};
 A.hurt={length:.4,loop:'once',keys:{torso:R([[0,0,0,0],[.1,11*k,0,9*k],[.4,0,0,0]]),head:R([[0,0,0,0],[.1,5,-10*k,7],[.4,0,0,0]]),core:Sc([[0,1],[.1,.6],[.25,1.3],[.4,1]]),
  slag:R([[0,0,0,0],[.14,0,0,-9],[.4,0,0,0]]),...flare([[0,0],[.1,9],[.4,0]])}};
 // the fire flares once and goes out, and what it held together comes down
 const spread=[64,72,54,66][t],fold=[46,62,34,30][t];
 A.death={length:1,loop:'hold',keys:{
  body:P([[0,0,0,0],[.2,0,1,0],[.6,0,-2,0],[1,0,-[2,4,2,11][t],0]]),
  torso:R([[0,0,0,0],[.2,16,0,0],[.65,-[48,66,30,30][t],0,[8,-6,-24,8][t]],[.85,-[42,58,26,24][t],0,[10,-8,-28,10][t]],[1,-[46,64,28,27][t],0,[10,-8,-28,10][t]]]),
  neck:R([[0,0,0,0],[.25,10,0,0],[.7,-[10,4,14,10][t],0,0],[1,-[14,8,18,12][t],0,0]]),head:R([[0,0,0,0],[.25,14,0,0],[.75,30*k,0,-16],[1,24*k,0,-20]]),
  core:Sc([[0,1],[.2,1.8],[.45,.7],[.7,.35],[1,.05]]),slag:R([[0,0,0,0],[.6,0,0,6],[.85,-10,0,-18],[1,-8,0,-[16,0,16,34][t]]]),...flare([[0,0],[.2,6],[.7,28],[1,30]]),
  ...legs([[0,0,0],[.2,0,-4],[.7,8,spread],[1,10,spread+4]],[[0,0,0],[.2,0,0],[.7,-6,-fold],[1,-6,-fold]])}};
 // the game removes a dead mob after a second, and the change to the animation takes a moment of it
 for(const ch of Object.values(A.death.keys))for(const ks of Object.values(ch))for(const key of ks)key[0]=+(key[0]*.9).toFixed(4);
 A.death.length=.9;
 // draws back, holds and shakes, then throws head and chest forward: the glob leaves at 1.0
 A.cinder_spit={length:1.8,loop:'once',keys:{body:P([[0,0,0,0],[.4,0,0,2*k],[.9,0,0,3*k],[1,0,0,-3*k],[1.2,0,0,-2.5*k],[1.8,0,0,0]]),
  torso:R([x(0,0),x(.4,20),...shake(.5,.85,6,(u,s)=>[(24+u*5)*k,0,s*2.5]),x(.92,34),x(1,-28),x(1.15,-22),x(1.4,-18),x(1.8,0)]),
  neck:R([x(0,0),x(.4,14),x(.92,24),x(1,-6),x(1.2,-2),x(1.8,0)]),head:R([x(0,0),x(.4,6),x(.92,10),x(1,18),x(1.2,12),x(1.8,0)]),
  core:Sc([[0,1],[.4,1.3],[.6,1.15],[.92,2],[1,2.1],[1.15,.6],[1.5,.8],[1.8,1]]),slag:R([x(0,0),x(.92,-10),x(1,14),x(1.2,-4),x(1.8,0)]),...flare([[0,0],[.92,10],[1,-6],[1.8,0]]),
  ...legs([[0,0,0],[.9,6,7],[1,-8,10],[1.3,-6,9],[1.8,0,0]],[[0,0,0],[.9,-6,-7],[1,6,-9],[1.3,4,-8],[1.8,0,0]])}};
 // as the boss's lunge: sinks low and trembles, then springs at 1.5 and lands in a crouch
 A.cinder_dash={length:2.5,loop:'once',keys:{body:P([[0,0,0,0],[.5,0,-2.5*k,2],[1.4,0,-3*k,3*k],[1.5,0,1,-4*k],[2,0,.5,-3*k],[2.15,0,-2.5*k,0],[2.5,0,0,0]]),
  torso:R([x(0,0),x(.5,-10),...shake(.6,1.35,8,(u,s)=>[(-12+u*5)*k,0,s*2]),x(1.42,-4),x(1.5,-32),x(1.9,-24),x(2.15,-6),x(2.5,0)]),
  neck:R([x(0,0),x(.5,12),x(1.4,18),x(1.5,24),x(2,18),x(2.15,-10),x(2.5,0)]),core:Sc([[0,1],[1.4,1.8],[1.5,2.1],[2,1.4],[2.5,1]]),slag:R([x(0,0),x(1.4,6),x(1.5,-14),x(2.15,12),x(2.5,0)]),...flare([[0,0],[1.4,8],[2.15,14],[2.5,0]]),
  // front legs reach, back legs kick out behind
  ...legs([[0,0,0],[.5,12,18],[1.4,14,21],[1.5,42,4],[2,34,6],[2.15,14,18],[2.5,0,0]],[[0,0,0],[.5,-18,-22],[1.4,-22,-26],[1.5,-6,0],[2,-4,0],[2.15,-16,-20],[2.5,0,0]])}};
 // as the boss's fissure: rears up on its back legs and stamps down at 1.5
 const up=Math.max(k,.9),rear=Object.fromEntries(['right','left'].flatMap(n=>{const s=n=='right'?1:-1;return[
  ['leg_front_'+n,R([[0,0,0,0],[.6,42*up,0,s*10],[1.3,64*up,0,s*14],[1.4,66*up,0,s*14],[1.5,14,0,s*16],[2,14,0,s*16],[2.5,0,0,0]])],
  ['leg_front_'+n+'_lower',R([[0,0,0,0],[.6,-34*up,0,-s*8],[1.3,-54*up,0,-s*10],[1.4,-56*up,0,-s*10],[1.5,-16,0,-s*16],[2,-16,0,-s*16],[2.5,0,0,0]])],
  ['leg_back_'+n,R([[0,0,0,0],[1.3,-12,0,s*6],[1.5,-14,0,s*14],[2,-12,0,s*12],[2.5,0,0,0]])],
  ['leg_back_'+n+'_lower',R([[0,0,0,0],[1.3,12,0,-s*6],[1.5,14,0,-s*16],[2,12,0,-s*14],[2.5,0,0,0]])]]}));
 A.lesser_fissure={length:2.5,loop:'once',keys:{body:P([[0,0,0,0],[.6,0,.5,1.5],[1.4,0,1,2],[1.5,0,-2.5*k,-3*k],[1.7,0,-2*k,-3*k],[2,0,-2*k,-2],[2.5,0,0,0]]),
  torso:R([x(0,0),x(.6,20),...shake(.7,1.3,6,(u,s)=>[(24+u*8)*k,0,s*2.5]),x(1.4,36),x(1.5,-32),x(1.7,-26),x(2,-22),x(2.5,0)]),
  neck:R([x(0,0),x(.6,10),x(1.4,16),x(1.5,-10),x(1.7,4),x(2,0),x(2.5,0)]),core:Sc([[0,1],[.7,1.3],[1.4,2],[1.5,2.2],[1.8,1.1],[2.5,1]]),slag:R([x(0,0),x(1.4,-12),x(1.5,16),x(1.7,-6),x(2.5,0)]),
  ...flare([[0,0],[1.4,12],[1.5,-6],[2.5,0]]),...rear}};
 // plays on top, stretched to the real fuse: it fills with fire and shakes harder and harder
 A.swell={length:1.5,loop:'hold',keys:{torso:{...Sc([[0,1],[.45,1.04],[.6,1.02],[1,1.09],[1.1,1.07],[1.5,[1.18,1.16,1.14,1.1][t]]]),...R([[0,0,0,0],...shake(.1,1.4,20,(u,s)=>[u*16*k,0,s*u*4]),[1.5,18*k,0,0]])},
  neck:R([x(0,0),x(1.5,8)]),core:Sc([[0,1],[.5,1.3],[.6,1.15],[1,1.9],[1.1,1.7],[1.5,2.6]]),slag:R([x(0,0),x(.75,-5),x(1.5,-14)]),slag_p:null,...flare([[0,0],[.75,6],[1.5,18]])}};
 delete A.swell.keys.slag_p;
 // the marks of second_fuse: burnt_out for the four seconds it stands empty
 A.burnt_out={length:1.6,loop:'loop',keys:{torso:{r:wave(1.6,a=>[-26*k+a*3,0,6])},neck:R([[0,-14*k,0,0],[1.6,-14*k,0,0]]),head:R([[0,-10,0,-9],[1.6,-10,0,-9]]),core:Sc(wave(1.6,a=>.3+Math.max(0,a)*.08)),
  ...flare([[0,4],[1.6,4]]),...legs([[0,0,13],[1.6,0,13]],[[0,0,-13],[1.6,0,-13]])}};
 // a coal may grow by half; the kiln's wall of fire only strains against its walls
 for(const a of Object.values(A))if(a.keys.core){const grow=t==3?.12:.45;a.keys.core={s:a.keys.core.s.map(([at,v])=>[at,v>1?+(1+(v-1)*grow).toFixed(3):v])}}
 // The hips are not part of 'body', so it may not slide far from them. In the leap the legs go with it
 for(const[name,a]of Object.entries(A)){const p=a.keys.body?.p;if(!p||name=='walk'||name=='death')continue;
  const held=z=>Math.max(-1,Math.min(1,z));
  if(name=='cinder_dash')for(const l of LEGS)a.keys[l]={...a.keys[l],p:p.map(([s,v])=>[s,[0,0,s<1.5||s>2.15?held(v[2]):v[2]]])};
  a.keys.body.p=p.map(([s,v])=>[s,[v[0],v[1],name=='cinder_dash'&&s>=1.5&&s<=2.15?v[2]:held(v[2])]]);}
 for(const a of Object.values(A))a.keys=only(a.keys);
 m.anims=A;
 // Keep the lowest foot on the ground all the way through (in the walk its sole, which a tilted shin
 // may pass by a little). In death the whole body settles onto it.
 const feet=new Set(m.bones.filter(b=>b.name.startsWith('leg_')).map(b=>b.name));
 for(const name of['walk','attack','death','cinder_spit','cinder_dash','lesser_fissure','burnt_out']){
  const a=A[name],N=Math.ceil(a.length*30),times=[...new Set([...Array(N+1)].map((_,i)=>+(a.length*i/N).toFixed(4)))];
  const lift=times.map(s=>{m.pose=m.sample(name,s);const y=Math.min(...m.quads().filter(q=>name=='death'?!special(q.b):name=='walk'?q.b.endsWith('_foot'):feet.has(q.b)).flatMap(q=>q.p.map(p=>p[1])));
   // the leap leaves the ground after the strike
   const hop=name=='cinder_dash'&&s>1.5&&s<2.15?Math.sin((s-1.5)/.65*Math.PI)*4*k:0;return[s,[0,hop-y,0]]});
  m.pose=null;a.keys.root={p:lift};}
}
