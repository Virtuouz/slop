import{HANDS}from'./morwenna.mjs';
// Morwenna's animations. Angles in degrees in Blockbench's own axes: she faces -z, so a negative turn about x leans what
// stands above a pivot forward and lets what hangs below it trail behind her.
export const N=(len,n,f)=>[...Array(n+1)].map((_,i)=>{const t=+(len*i/n).toFixed(4);return[t,f(i==n?0:t)]});
/** A wave that runs f times in the loop, starting at phase ph. */
export const W=(t,L,ph=0,f=1)=>Math.sin(t/L*2*Math.PI*f+ph);
const fix=v=>Array.isArray(v)?v.map(x=>+x.toFixed(3)):+v.toFixed(3);
/** keys from {bone: {r|p|s: t=>value}} */
export function loop(L,bones,n=24){return{length:L,loop:'loop',keys:Object.fromEntries(Object.entries(bones).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,f])=>[c,Array.isArray(f)?f:N(L,n,t=>fix(f(t)))]))]))}}
/** A ring that spreads from under her and is gone at the edge: its size runs from a to 1, and the step back is instant. */
function spread(L,offset,times=1,a=.3){const P=L/times,ks=[],start=offset*P,size=t=>a+(1-a)*((((t-start)%P)+P)%P)/P;
 ks.push([0,+size(0).toFixed(3)]);for(let k=0;k<=times;k++){const t=+(start+k*P).toFixed(3);if(t>.002&&t<L-.002)ks.push([+(t-.001).toFixed(3),1],[t,a])}
 ks.push([L,+size(0).toFixed(3)]);return{s:ks}}
const sides=[['left',-1],['right',1]];

/** She stands: a slow breath. The arms rise as at a blessing, her head turns, the drowned grasp. */
function idle(){const L=8,b={},v=(x,y,z,ph=0,f=1)=>t=>{const k=W(t,L,ph,f);return[x*k,y*k,z*k]};
 b.chest={p:v(0,.4,0),r:v(1,1.5,.6,.6)};b.head={r:v(2,4,2,1.4)};b.neck={r:v(-1.5,0,0,1)};
 b.train_2={r:v(0,3,0,-1)};b.train_3={r:v(0,6,0,-2)};
 b.eclipse={s:t=>1+.04*W(t,L),p:v(0,.8,0,-1.2)};b.sun_corona={s:t=>1+.025*W(t,L,.4,3)};
 for(const[n,s]of sides){b['arm_'+n]={r:v(0,0,s*3)};b['forearm_'+n]={r:v(0,0,s*3,-.8)};b['hand_'+n]={r:v(5,0,s*4,-1.6)};b['sleeve_'+n]={r:v(3,0,-s*3,-1.4)};
  b['hair_'+n]={r:v(1,0,s,.4)};b['hair_'+n+'_2']={r:v(2,0,s*2,-.6)}}
 b.hair_back_2={r:v(2,0,1.5,-.8)};b.skirt_mid={r:v(.4,0,.5,-.5)};b.skirt_low={r:v(.3,1,0,-1.2)};
 for(let i=0;i<6;i++){b['lantern_'+i]={r:v(4,0,6,i*1.3)};b['flame_'+i]={s:t=>1+.07*W(t,L,i*2.1,7)+.04*W(t,L,i,13)}}
 for(let i=0;i<7;i++){const f=1+(i%3==0);b['drowned_'+i]={p:t=>[0,3.2*W(t,L,i*1.9),0],r:v(9,0,7,i*2.3,f)}}
 for(let i=0;i<3;i++){b['faithful_'+i+'_top']={r:v(5,0,0,-i*.5)};b['faithful_'+i+'_head']={r:v(4,0,0,-i*.5-1)};b['ripple_'+i]=spread(L,i/3)}
 return loop(L,b,32)}

/** She glides, and her pool with her: no step, no bob. She leans a little into the way; everything soft hangs back and
 * follows late. The drowned are dragged, go under and come up again ahead. */
function glide(){const L=6,b={},w=(ph=0,f=1)=>t=>W(t,L,ph,f),r=(x,y,z,ax=0,ay=0,az=0,ph=0,f=1)=>({r:t=>{const k=W(t,L,ph,f);return[x+ax*k,y+ay*k,z+az*k]}});
 b.body=r(-4,0,0,.5,0,1.4);b.chest={...r(-1,0,0,.4,1,-.7,-.8),p:t=>[0,.25*W(t,L,0,2),0]};b.neck=r(1.5,0,0);b.head=r(3,0,0,0,1.5,.8,-1.4);
 b.skirt_top=r(-1,0,0,.4,0,1,-.5);b.skirt_mid=r(-2.4,0,0,.7,0,2.2,-1.1);b.skirt_low=r(-3.4,0,0,.8,2.4,2.4,-1.8);b.rose=r(-1.6,0,0,.8,0,2,-1.4);
 b.train=r(1,0,0,.6,3.5,0,0);b.train_2=r(0,0,0,.8,7,0,-1.1);b.train_3=r(0,0,0,.8,12,0,-2.2);
 b.eclipse={p:t=>[1.6*W(t,L,-1.6),.6*W(t,L,-.6,2),2.5],s:t=>1+.015*W(t,L)};b.sun_corona={s:t=>1+.025*W(t,L,.4,3)};
 // outward from her is a turn of s about z for whatever hangs below its pivot
 for(const[n,s]of sides){b['arm_'+n]=r(-8,0,-s*3,1.2,0,s*1.5,-.6);b['forearm_'+n]=r(-4,0,-s*1,1.5,0,s*2,-1.4);b['hand_'+n]=r(-6,0,0,3,0,s*4,-2.2);
  b['sleeve_'+n]=r(-24,0,s*11,4,0,6,-1.8);b['hair_'+n]=r(-3,0,s*6,1,0,4,-1.2);b['hair_'+n+'_2']=r(-11,0,s*5,3,0,4,-2.3)}
 b.hair_back=r(-8,0,0,1.5,0,5,-1.2);b.hair_back_2=r(-16,0,0,4,0,9,-2.4);b.veil=r(-6,0,0,2,0,4,-1.8);
 for(let i=0;i<6;i++){b['lantern_'+i]=r(-24,0,0,5,0,11,-1.4-i*.35);b['flame_'+i]={s:t=>1+.07*W(t,L,i*2.1,5)+.04*W(t,L,i,9)}}
 // each hand: most of the time it is pulled along, then it goes under and rises again where it was
 const sm=u=>u*u*(3-2*u),ramp=(x,a,c)=>sm(Math.max(0,Math.min(1,(x-a)/(c-a))));
 [13,8,15,11,10,7,10].forEach((h,i)=>{const u=t=>(t/L+i*3/7)%1,down=t=>ramp(u(t),.62,.76)-ramp(u(t),.84,1),back=t=>ramp(u(t),0,.62)*(1-ramp(u(t),.74,.82));
  b['drowned_'+i]={p:t=>[0,-(h+10)*down(t),5*back(t)],r:t=>[16*back(t)-8*down(t),0,4*W(t,L,i*2.3,2)]}});
 for(let i=0;i<3;i++){b['faithful_'+i+'_top']=r(3,0,0,3,0,1.5,-i*2.1);b['faithful_'+i+'_head']=r(2,0,0,3,0,0,-i*2.1-1);b['ripple_'+i]=spread(L,i/3,2)}
 return loop(L,b,48)}

// ---- what happens once, and her weak state. Each channel is a few poses, [time, value], eased from one to the next.
const ease=u=>u*u*(3-2*u);
const at=(ks,t)=>{const i=ks.findIndex(k=>k[0]>t);if(i<0)return ks.at(-1)[1];if(!i)return ks[0][1];const[a,x]=ks[i-1],[b,y]=ks[i],u=ease((t-a)/(b-a));
 return Array.isArray(x)?x.map((v,j)=>v+(y[j]-v)*u):x+(y-x)*u};
/** An animation from {bone: {r|p|s: poses}}, sampled twenty times a second. Samples that don't move are left out. */
export function moves(L,how,bones){const n=Math.round(L*20),keys={};
 for(const[b,ch]of Object.entries(bones)){keys[b]={};for(const[c,ks]of Object.entries(ch)){const all=N(L,n,()=>0).map(([t],i)=>[t,fix(at(ks,i==n?L:t))]),same=(a,z)=>String(a[1])==String(z[1]);
   keys[b][c]=all.filter((k,i)=>!i||i==n||!same(k,all[i-1])||!same(k,all[i+1]))}}
 return{length:L,loop:how,keys}}
export const O=[0,0,0];
const each=(n,f)=>Object.fromEntries([...Array(n)].flatMap((_,i)=>f(i)));
/** A ring that bursts out once, between a and b. */
const burst=(a,b,L)=>({s:[[0,0],[a,.25],[b,1.15],[Math.min(L,b+.05),0],[L,0]]});

/** She arrives, 2.5 s: the pool spreads, the drowned reach up, she rises out of the water with her head bowed, the sun
 * kindles above her, the lanterns light one by one and she opens her arms. */
function spawn(){const L=2.5,deep=-132;
 return moves(L,'once',{
  pool:{s:[[0,.12],[.8,1],[L,1]]},ripple_0:burst(.1,.9,L),ripple_1:burst(.7,1.6,L),ripple_2:burst(1.3,2.3,L),
  hands:{p:[[0,[0,-40,0]],[.35,[0,-40,0]],[1,[0,4,0]],[1.4,O]]},
  ...each(3,i=>[['faithful_'+i,{p:[[0,[0,-32,0]],[.5+i*.15,[0,-32,0]],[1.4+i*.15,O]]}],['faithful_'+i+'_top',{r:[[0,[-20,0,0]],[1.7,[-20,0,0]],[2.3,O]]}]]),
  body:{p:[[0,[0,deep,0]],[.55,[0,deep,0]],[1.85,[0,1.5,0]],[2.2,O]]},
  train:{p:[[0,[0,-30,0]],[1.2,[0,-30,0]],[2,O]]},roots:{s:[[0,0],[1,0],[1.8,1]]},
  neck:{r:[[0,[-14,0,0]],[1.7,[-14,0,0]],[2.3,O]]},head:{r:[[0,[-20,0,0]],[1.8,[-20,0,0]],[2.4,[2,0,0]],[L,O]]},
  ...each(2,i=>{const[n,s]=sides[i];return[['arm_'+n,{r:[[0,[0,0,-s*46]],[1.6,[0,0,-s*46]],[2.3,[0,0,s*8]],[L,O]]}],
   ['forearm_'+n,{r:[[0,[20,0,-s*20]],[1.6,[20,0,-s*20]],[2.3,[0,0,s*3]],[L,O]]}],['sleeve_'+n,{r:[[0,[0,0,s*55]],[1.6,[0,0,s*55]],[2.35,O]]}]]}),
  eclipse:{s:[[0,0],[1,0],[1.7,.55],[2.05,1.14],[L,1]],p:[[0,[0,-34,6]],[1,[0,-34,6]],[1.9,O]]},
  sun_corona:{s:[[0,0],[1.85,0],[2.05,1.25],[2.35,1]]},
  ...each(6,i=>[['flame_'+i,{s:[[0,0],[1.7+i*.11,0],[1.8+i*.11,1.5],[Math.min(L,1.95+i*.11),1]]}],['lantern_'+i,{r:[[0,O],[1.8,[0,0,(i%2?1:-1)*14]],[2.15,[0,0,(i%2?-1:1)*7]],[L,O]]}]])})}

/** Struck, 0.5 s: she is thrown back from the blow and turns her face away, her arms fly up and the lanterns swing
 * wide. No light changes: with a fast weapon this plays several times a second, and it must not flicker. */
function hurt(){const L=.5,k=v=>({r:jolt(O,v,L)});
 return moves(L,'once',{body:{...k([9,0,3]),p:jolt(O,[2.5,-3,8],L)},chest:k([11,-12,3]),neck:k([8,12,4]),head:k([-12,30,16]),
  ...each(2,i=>{const[n,s]=sides[i];return[['arm_'+n,k([-22,0,s*24])],['forearm_'+n,k([-34,0,s*18])],['hand_'+n,k([-30,0,s*16])],['sleeve_'+n,k([22,0,-s*30])],
   ['hair_'+n,k([14,0,s*18])],['hair_'+n+'_2',k([16,0,s*16])]]}),
  hair_back:k([10,0,6]),hair_back_2:k([22,0,10]),skirt_mid:k([3,0,-3]),skirt_low:k([5,0,-4]),crown:k([0,0,5]),
  eclipse:{p:[[0,O],[.08,[-3,-1,0]],[.16,[2,1,0]],[.26,[-1.5,0,0]],[.36,[.8,0,0]],[L,O]]},
  ...each(6,i=>[['lantern_'+i,k([(i%3-1)*30,0,(i<3?1:-1)*(38+i%3*8)])]]),
  hands:{p:jolt(O,[0,-9,0],L)},ripple_0:burst(.02,.34,L),ripple_1:burst(.08,.46,L)})}
/** Poses of a blow: from rest r by d, held a moment, back past it and to rest. */
function jolt(r,d,L){const at_=k=>r.map((v,i)=>v+d[i]*k);return[[0,r],[.1,at_(1)],[.2,at_(.7)],[.34,at_(-.22)],[L,r]]}

/** The same blow while she kneels: it starts and ends in the first pose of the weak loop, so that she stays down. */
function weakHurt(){const L=.5,pose=weak().keys,bones={},by={chest:[9,-8,3],neck:[5,8,3],head:[-9,18,10],hair_back:[7,0,5],hair_back_2:[14,0,8],
  ...Object.fromEntries(sides.flatMap(([n,s])=>[['arm_'+n,[-12,0,s*12]],['forearm_'+n,[-20,0,s*10]],['hand_'+n,[-18,0,s*8]],['hair_'+n,[10,0,s*14]],['hair_'+n+'_2',[12,0,s*12]]])),
  ...Object.fromEntries([...Array(6)].map((_,i)=>['lantern_'+i,[(i%3-1)*24,0,(i<3?1:-1)*(30+i%3*6)]]))};
 for(const[b,ch]of Object.entries(pose)){if(/^(flame_|ripple_)/.test(b))continue;bones[b]={};
  for(const[c,ks]of Object.entries(ch)){const v=ks[0][1];bones[b][c]=c=='r'&&by[b]?jolt(v,by[b],L):[[0,v],[L,v]]}}
 bones.eclipse.p=jolt(bones.eclipse.p[0][1],[-3,-1,0],L);
 return moves(L,'once',bones)}

/** The weak state: she has sunk to her knees in her pool, the gown spread round her, her head bowed, within a player's
 * reach. Her sun is out and hangs low behind her; only the lanterns still burn, swelling one after the other. */
function weak(){const L=4,w=(t,ph=0,f=1)=>W(t,L,ph,f),r=(x,y,z,ax=0,ay=0,az=0,ph=0)=>({r:t=>[x+ax*w(t,ph),y+ay*w(t,ph),z+az*w(t,ph)]});
 const b={sun_corona:{s:t=>0},eclipse:{p:t=>[0,-58+1.5*w(t),2],s:t=>.85},
  // her hips come down; the lower rings of the gown stay on the water and widen into the spread of it
  body:{p:t=>[0,-36+.4*w(t),0],r:t=>[-3+.6*w(t),0,2]},rose:{p:t=>[0,22,0],s:t=>.8},
  skirt_top:{p:t=>[0,5,0],s:t=>1.08,r:t=>[0,0,0]},skirt_mid:{p:t=>[0,21,0],s:t=>1.08,r:t=>[0,0,0]},skirt_low:{p:t=>[0,35,0],s:t=>1.3+.008*w(t),r:t=>[0,0,0]},
  chest:r(-9,0,1,1,0,0,-.6),neck:r(-4,0,0),head:r(-7,5,7,1.5,2,0,-1.2),
  hair_back:r(8,0,0,1,0,1),hair_back_2:r(14,0,0,1.5,0,2,-1),
  hands:{p:t=>[0,-4+1.5*w(t,1),0]},train_2:r(0,0,0,0,2,0),train_3:r(0,0,0,0,4,0,-1)};
 for(const[n,s]of sides){b['arm_'+n]=r(30,0,-s*13,1.2,0,s*.8,-.8);b['forearm_'+n]=r(38,0,-s*12,1.5,0,s*1,-1.4);b['hand_'+n]=r(18,0,-s*8,3,0,s*2,-2);
  b['sleeve_'+n]=r(-58,0,s*22,1.5,0,1.5,-1.6);b['hair_'+n]=r(9,0,s*3,1,0,1.5);b['hair_'+n+'_2']=r(8,0,s*4,2,0,2,-1)}
 for(let i=0;i<6;i++){b['lantern_'+i]=r(12,0,0,3,0,5,i);b['flame_'+i]={s:t=>1.15+.4*Math.max(0,w(t,-i*Math.PI/3))**3}}
 for(let i=0;i<3;i++){b['faithful_'+i+'_head']=r(20,0,0,3,0,0,i);b['faithful_'+i+'_top']=r(9,0,0,1.5,0,0,i);b['ripple_'+i]=spread(L,i/3)}
 // those right before her draw off to the sides: the way to her face is open, and her own hands show
 for(let i=0;i<7;i++){const aside=[-23,39,21,0,0,-33,0][i];b['drowned_'+i]={p:t=>[aside,0,0],r:t=>[14+4*w(t,i),0,6*w(t,i*2)]}}
 // the gown slumps unevenly: each stretch of cloth lies down a different amount, so that it falls in steps
 const slump=(name,by)=>by.forEach((a,i)=>{if(a)b[name+'_'+i]={r:t=>[a,0,0]}});
 slump('skirt_low',[0,0,9,22,24,22,8,20,4,12,24,23,8,0,0]);slump('skirt_mid',[0,5,14,16,6,18,3,6,16,14,4,0]);
 for(const n of Object.keys(b))if(/^skirt_(low|mid)_/.test(n)&&!has(n))delete b[n];
 return loop(L,b,40)}

/** Set by animate(): whether the model has a bone of this name. */
let has=()=>true;
/** Going down into the weak state, or getting up out of it: from standing to the first moment of the loop and back.
 * The sun goes out first and falls, she follows, her head last. Getting up, the sun kindles only once she stands. */
function kneel(down){const L=down?1:1.2,pose=weak().keys,bones={};
 const when=(b,c)=>b=='sun_corona'?down?[0,.3]:[.8,L]:b=='eclipse'?down?[.05,.75]:[.2,1]:/^(head|neck|arm_|forearm_|hand_[lr]|sleeve_)/.test(b)?down?[.3,L]:[0,.85]:/^(flame_|ripple_)/.test(b)?[0,L]:down?[.1,.85]:[.15,1.05];
 for(const[b,ch]of Object.entries(pose)){if(b.startsWith('ripple_'))continue;bones[b]={};
  for(const[c,ks]of Object.entries(ch)){const rest=c=='s'?1:O,v=ks[0][1],[a,z]=when(b,c);bones[b][c]=down?[[0,rest],[a,rest],[z,v],[L,v]]:[[0,v],[a,v],[z,rest],[L,rest]]}}
 bones.ripple_0=burst(down?.5:.1,down?.95:.7,L);bones.ripple_1=burst(down?.65:.3,down?L:.95,L);
 // getting up, the corona flares as it catches
 if(!down)bones.sun_corona.s=[[0,0],[.8,0],[1,1.25],[L,1]];
 return moves(L,down?'hold':'once',bones)}

/** The change of phase, 2.4 s: she folds in on herself and the sun goes dark, the drowned go under; then the sun swells
 * and burns, she rises with her arms wide and everything about her flies outward. */
function phase(){const L=2.4,k=(a,b)=>({r:[[0,O],[.6,a],[.95,a],[1.3,b],[1.8,b],[L,O]]});
 return moves(L,'once',{body:{r:[[0,O],[.6,[-9,0,0]],[.95,[-10,0,0]],[1.3,[4,0,0]],[1.8,[3,0,0]],[L,O]],p:[[0,O],[.9,[0,-4,0]],[1.35,[0,9,0]],[1.8,[0,8,0]],[L,O]]},
  chest:k([-9,0,0],[7,0,0]),neck:k([-9,0,0],[5,0,0]),head:k([-18,0,0],[11,0,0]),
  ...each(2,i=>{const[n,s]=sides[i];return[['arm_'+n,k([-30,0,-s*22],[0,0,s*48])],['forearm_'+n,k([-45,0,-s*55],[0,0,s*30])],['hand_'+n,k([0,0,-s*20],[-20,0,s*16])],
   ['sleeve_'+n,k([30,0,s*30],[0,0,-s*66])],['hair_'+n,k([4,0,-s*3],[-6,0,s*16])],['hair_'+n+'_2',k([4,0,0],[-12,0,s*14])]]}),
  hair_back:k([4,0,0],[-14,0,0]),hair_back_2:k([6,0,0],[-22,0,0]),skirt_top:k([0,0,0],[-2,0,0]),skirt_mid:k([2,0,0],[-4,0,0]),skirt_low:{s:[[0,1],[.9,.95],[1.35,1.08],[1.9,1.06],[L,1]]},
  eclipse:{s:[[0,1],[.8,.7],[1,.68],[1.35,1.55],[1.8,1.45],[L,1]],p:[[0,O],[.8,[0,-12,0]],[1.35,[0,6,3]],[1.8,[0,5,3]],[L,O]]},
  sun_corona:{s:[[0,1],[.45,0],[1.05,0],[1.25,1.3],[1.5,1.05],[1.7,1.18],[L,1]]},
  crown:{s:[[0,1],[.7,.94],[1.35,1.12],[1.85,1.08],[L,1]]},
  ...each(6,i=>[['lantern_'+i,{r:[[0,O],[.7,[10,0,0]],[1.35,[0,0,(i<3?-1:1)*55]],[1.8,[0,0,(i<3?-1:1)*38]],[L,O]]}],['flame_'+i,{s:[[0,1],[.6,.35],[1.05,.35],[1.3,1.4],[1.9,1.2],[L,1]]}]]),
  hands:{p:[[0,O],[.8,[0,-30,0]],[1.15,[0,-30,0]],[1.45,[0,7,0]],[2,[0,2,0]],[L,O]]},
  ...each(3,i=>[['faithful_'+i+'_top',{r:[[0,O],[.6,[-28,0,0]],[1.2,[-28,0,0]],[1.55,[16,0,0]],[L,O]]}],['faithful_'+i+'_head',{r:[[0,O],[1.2,[-10,0,0]],[1.55,[24,0,0]],[L,O]]}]]),
  ripple_0:burst(1.05,1.6,L),ripple_1:burst(1.2,1.9,L),ripple_2:burst(1.35,2.2,L)})}

/** She dies, 3 s, and stays so. Her sun gutters out and her lanterns after it, one by one; she opens her arms, lifts
 * her face and goes down upright into her pool while the drowned take her. Her face stays at the water a moment, the
 * last of her, and then the pool closes. Unlike sink: slow, and everything that burns goes out. */
function death(){const L=3,down=(t0,t1,depth)=>({p:[[0,O],[t0,O],[t1,[0,depth,0]]]});
 return moves(L,'hold',{sun_corona:{s:[[0,1],[.25,1.12],[.8,0]]},eclipse:{p:[[0,O],[.6,[0,3,0]],[1.4,[0,-24,0]],[2.3,[0,-134,0]]],s:[[0,1],[.8,1],[2.3,.6]]},
  body:{p:[[0,O],[.35,[0,2,0]],[1,[0,-18,0]],[1.7,[0,-56,0]],[2.15,[0,-77,0]],[2.5,[0,-81,0]],[2.85,[0,-136,0]]],r:[[0,O],[.35,[6,0,0]],[1.2,[0,0,3]],[2.2,[0,0,0]]]},
  neck:{r:[[0,O],[.4,[6,0,0]],[1,[-8,0,0]],[2,[8,0,0]]]},head:{r:[[0,O],[.4,[12,0,0]],[1,[-10,6,6]],[2.1,[20,0,0]]]},
  crown:{s:[[0,1],[1.5,1],[2.3,.25]]},
  ...each(2,i=>{const[n,s]=sides[i];return[['arm_'+n,{r:[[0,O],[.6,[0,0,s*24]],[1.6,[0,0,s*62]],[2.3,[0,0,s*40]]]}],['forearm_'+n,{r:[[0,O],[.7,[0,0,s*12]],[1.8,[0,0,s*28]]]}],
   ['hair_'+n,{r:[[0,O],[1.9,[0,0,s*30]]]}],['sleeve_'+n,{r:[[0,O],[.6,[0,0,-s*26]],[1.8,[0,0,-s*80]]]}]]}),
  hair_back_2:{r:[[0,O],[1.9,[-34,0,0]]]},
  ...each(6,i=>[['flame_'+i,{s:[[0,1],[.45+i*.2,1],[.75+i*.2,0]]}],['lantern_'+i,{r:[[0,O],[.45+i*.2,O],[1+i*.2,[0,0,(i%2?1:-1)*9]],[1.5+i*.2,O]]}]]),
  hands:{p:[[0,O],[.9,[0,10,0]],[1.8,[0,7,0]],[2.4,[0,2,0]],[2.9,[0,-46,0]]]},
  ...each(7,i=>{const[x,z]=HANDS[i];return[['drowned_'+i,{p:[[0,O],[1,[-x*.22,0,(2-z)*.22]],[2.4,[-x*.55,0,(2-z)*.55]]],r:[[0,O],[1,[(z<0?1:-1)*14,0,(x<0?-1:1)*16]],[2.3,[(z<0?1:-1)*24,0,(x<0?-1:1)*26]]]}]]}),
  ...each(3,i=>[['faithful_'+i+'_top',{r:[[0,O],[.6,O],[1.6,[-34,0,0]]]}],['faithful_'+i,down(1.3,2.4,-36)]]),
  train:down(.8,2.1,-34),roots:{s:[[0,1],[1,1],[2.2,0]]},pool:{s:[[0,1],[1.6,1.06],[2.6,.8],[3,0]]},
  ripple_0:burst(.7,1.7,L),ripple_1:burst(1.6,2.5,L),ripple_2:burst(2.3,2.9,L)})}

// ---- her way of leaving a player: down into the pool here, up out of it there. Between the two nothing of her is left,
// whatever the ground is like: the whole model has no size at the end of sink and at the start of rise.
/** The pose idle starts from, so that both join it without a jump. */
function idling(){const I=idle().keys;return(b,c)=>I[b]?.[c]?.[0][1]??(c=='s'?1:O)}
/** bones: {bone: {r|p|s: poses}}. from, to: the time at which the idle pose is added before or after them. */
function through(L,bones,end){const I=idle().keys,at0=idling(),all={...bones};
 for(const[b,ch]of Object.entries(I)){all[b]??={};for(const c of Object.keys(ch))all[b][c]??=[[0,at0(b,c)],[L,at0(b,c)]]}
 for(const[b,ch]of Object.entries(all))for(const[c,ks]of Object.entries(ch))if(b!='root'){const v=at0(b,c);
  if(end){if(ks.at(-1)[0]<L-1e-6)ks.push([L,v]);else ks[ks.length-1]=[L,v]}else ks[0]=[0,v]}
 return all}

/** She goes, 0.8 s: her branches fold, she lifts her face and sinks upright into the pool with her sun, still lit, going
 * down behind her. The drowned close their hands over her, and the pool closes last. Unlike her death: nothing goes out. */
function sink(){const L=.8,d=(a,b,y)=>({p:[[0,O],[a,O],[b,[0,y,0]]]});
 return moves(L,'hold',through(L,{root:{s:[[0,1],[.75,1],[.8,0]]},
  body:d(.1,.66,-134),eclipse:d(.06,.52,-138),train:d(.05,.4,-34),roots:{s:[[0,1],[.15,1],[.45,0]]},
  ...each(3,i=>[['faithful_'+i,d(.1,.55,-36)],['faithful_'+i+'_top',{r:[[0,O],[.3,[-30,0,0]]]}]]),
  crown:{s:[[0,1],[.05,1],[.34,.2]]},neck:{r:[[0,O],[.3,[8,0,0]]]},head:{r:[[0,O],[.34,[20,0,0]]]},
  ...each(2,i=>{const[n,s]=sides[i];return[['arm_'+n,{r:[[0,O],[.35,[0,0,-s*42]]]}],['forearm_'+n,{r:[[0,O],[.35,[14,0,-s*14]]]}],['sleeve_'+n,{r:[[0,O],[.35,[0,0,s*52]]]}]]}),
  hands:{p:[[0,O],[.2,O],[.5,[0,12,0]],[.62,[0,8,0]],[.77,[0,-62,0]]]},
  ...each(7,i=>{const[x,z]=HANDS[i],back=z>0;return[['drowned_'+i,{p:[[0,O],[.2,O],[.56,[-x*(back?.3:.72),0,(2-z)*(back?.2:.72)]]],
   r:[[0,O],[.25,O],[.56,[(z<0?1:-1)*30,0,(x<0?-1:1)*34]]]}]]}),
  pool:{s:[[0,1],[.62,1],[.8,0]]},ripple_0:burst(.25,.6,L),ripple_1:burst(.45,.76,L),ripple_2:{s:[[0,0],[L,0]]}},false))}

/** She comes up again, 1 s: the pool opens, the hands first, which is the players' warning, then the sun and the
 * branches, then she. She ends in the pose idle starts from. Shorter and plainer than her arrival. */
function rise(){const L=1,d=(a,b,y)=>({p:[[0,[0,y,0]],[a,[0,y,0]],[b,O]]});
 const bones={root:{s:[[0,0],[.05,1],[L,1]]},pool:{s:[[0,0],[.05,.1],[.3,1]]},
  hands:{p:[[0,[0,-60,0]],[.1,[0,-60,0]],[.38,[0,6,0]],[.55,O]]},
  eclipse:d(.3,.66,-138),body:{p:[[0,[0,-134,0]],[.42,[0,-134,0]],[.86,[0,1.5,0]],[L,O]]},
  train:d(.55,.85,-34),roots:{s:[[0,0],[.5,0],[.8,1]]},...each(3,i=>[['faithful_'+i,d(.25+i*.05,.65+i*.05,-36)]]),
  ...each(2,i=>{const[n,s]=sides[i];return[['arm_'+n,{r:[[0,[0,0,-s*42]],[.6,[0,0,-s*42]],[L,O]]}],['sleeve_'+n,{r:[[0,[0,0,s*46]],[.6,[0,0,s*46]],[L,O]]}]]})};
 const all=through(L,bones,true);
 // the spreading rings join idle's after the pool is open
 for(let i=0;i<3;i++){const v=idling()('ripple_'+i,'s');all['ripple_'+i]={s:[[0,0],[.05+i*.1,.25],[.55+i*.1,1.1],[.6+i*.1,0],[L,v]]}}
 return moves(L,'once',all)}

// ---- the dance of the flame pillars: like a dance of mourning at a wedding. One wave of each hand in DANCE seconds; the
// left hand is highest at 0.4 s, the right at 1.2 s, and the game raises a pillar of flame there.
const DANCE=1.6,LIT=1.35;
/** {bone: {r|p|s: t=>value}}, periodic. Whatever carries a hand runs on the plain wave, so that the highest points fall
 * exactly there; all that only follows runs late. */
function steps(){const b={},q=(t,late=0)=>(t-.4-late)/DANCE*2*Math.PI,C=(t,late)=>Math.cos(q(t,late)),S=(t,late)=>Math.sin(q(t,late));
 const r=(f)=>({r:f});
 b.body={p:t=>[3.2*C(t),.7*Math.cos(2*q(t)),0],r:t=>[-2+1.2*Math.cos(2*q(t)),-9*C(t,.18),-2*C(t)]};
 b.chest=r(t=>[-3+2*Math.cos(2*q(t)),-6*C(t,.1),-4.5*C(t)]);
 b.neck=r(t=>[1,-3*C(t,.25),-3*C(t,.2)]);b.head=r(t=>[3-3*Math.cos(2*q(t,.2)),-9*C(t,.3),-8*C(t,.25)]);
 b.crown=r(t=>[0,-4*C(t,.45),-5*C(t,.42)]);
 // the hem goes with the hips, against the raised arm, and each ring later than the one above
 b.skirt_top=r(t=>[0,3*C(t,.1),1.5*C(t,.1)]);b.skirt_mid=r(t=>[0,6*C(t,.2),3.5*C(t,.2)]);b.skirt_low=r(t=>[0,9*C(t,.32),4*C(t,.32)]);
 b.rose=r(t=>[0,6*C(t,.25),3*C(t,.25)]);
 b.train_2=r(t=>[0,6*C(t,.4),0]);b.train_3=r(t=>[0,11*C(t,.55),0]);
 b.hair_back=r(t=>[-3,0,6*C(t,.32)]);b.hair_back_2=r(t=>[-6,0,11*C(t,.48)]);b.veil=r(t=>[-3,0,6*C(t,.4)]);
 for(const[n,s]of sides){const u=(t,late=0)=>-s*C(t,late); // 1 when this hand is highest
  b['arm_'+n]=r(t=>[22+10*u(t),0,s*(16+36*u(t))]);b['forearm_'+n]=r(t=>[20+6*u(t),0,s*(8+30*u(t))]);
  b['hand_'+n]=r(t=>[38+6*u(t),0,-s*(16+36*u(t))]);b['hand_'+n+'_fine']=r(t=>[-10+16*-s*S(t,.1),0,0]);
  // the sleeve keeps hanging while the arm rises, and swings after it
  b['sleeve_'+n]=r(t=>[-34-12*u(t,.25),0,-s*(18+60*u(t,.2))]);
  b['hair_'+n]=r(t=>[-2,0,s*4+5*C(t,.3)]);b['hair_'+n+'_2']=r(t=>[-6,0,s*5+10*C(t,.45)])}
 for(let i=0;i<6;i++){b['lantern_'+i]=r(t=>[5*S(t,.3+i*.04),0,17*C(t,.34+i*.04)]);b['flame_'+i]={s:t=>LIT}}
 b.sun_corona={s:t=>1.07};b.eclipse={p:t=>[1.6*C(t,.5),.8*Math.cos(2*q(t,.3)),0],s:t=>1.03};
 for(let i=0;i<7;i++)b['drowned_'+i]={p:t=>[2.5*C(t,.3+i*.05),2.5*S(t,i*.22),0],r:t=>[6*S(t,i*.12),0,18*C(t,.2+i*.07)]};
 for(let i=0;i<3;i++){b['faithful_'+i+'_top']=r(t=>[-3,0,5*C(t,.35+i*.1)]);b['faithful_'+i+'_head']=r(t=>[-6,0,7*C(t,.5+i*.1)])}
 // the rings only breathe: nothing of the light jumps while she dances
 for(let i=0;i<3;i++)b['ripple_'+i]={s:t=>.45+.25*i+.07*S(t,i*.3)};
 return b}
const dance=()=>loop(DANCE,steps(),32);

/** Into and out of the dance. at(bone, channel, t, pose) gives the value; pose.idle and pose.dance are those two. */
function joined(L,how,at){const F=steps(),I=idle().keys,keys={};
 for(const b of new Set([...Object.keys(F),...Object.keys(I)]))for(const c of new Set([...Object.keys(F[b]??{}),...Object.keys(I[b]??{})])){
  const rest=c=='s'?1:O,still=I[b]?.[c]?.[0][1]??rest,f=F[b]?.[c]??(()=>rest);
  (keys[b]??={})[c]=N(L,Math.round(L*20),()=>0).map(([t],i,a)=>[t,fix(at(b,c,i==a.length-1?L:t,{idle:still,dance:f}))])}
 return{length:L,loop:how,keys}}
const mix=(x,y,u)=>Array.isArray(x)?x.map((v,i)=>v+(y[i]-v)*u):x+(y-x)*u,sm=(t,a,z)=>ease(Math.max(0,Math.min(1,(t-a)/(z-a))));

/** Both arms raised: the pose she passes through going in and coming out. */
function lifted(b,c,base){const m=/^(arm|forearm|hand|sleeve)_(left|right)$/.exec(b);
 if(m&&c=='r'){const s=m[2]=='left'?-1:1;return{arm:[24,0,s*50],forearm:[22,0,s*36],hand:[42,0,-s*46],sleeve:[-42,0,-s*70]}[m[1]]}
 if(b=='head'&&c=='r')return[9,0,0];if(b=='neck'&&c=='r')return[4,0,0];if(b=='chest'&&c=='r')return[3,0,0];
 return base}

/** 1 s: she lifts both arms, the lanterns grow bright and stay so, the drowned begin to sway, and out of the lift the
 * left hand is already on its way. It runs into dance at the same speed. */
function danceStart(){return joined(1,'once',(b,c,t,P)=>{const d=P.dance(t-1),light=/^(flame_|sun_|ripple_)/.test(b);
 if(light)return mix(P.idle,d,sm(t,0,.7));
 const up=mix(P.idle,lifted(b,c,P.idle),sm(t,0,.6));return mix(up,d,sm(t,/^drowned_/.test(b)?.1:.45,1))})}

/** 1.2 s: out of the dance both hands sweep up together, then she sinks a little and stands spent, and rises to idle. */
function danceEnd(){const down={body:{p:[0,-7,0],r:[-4,0,0]},chest:{r:[-9,0,0]},neck:{r:[-5,0,0]},head:{r:[-11,0,0]},crown:{r:[-3,0,0]},
  hair_back_2:{r:[-8,0,0]},...Object.fromEntries(sides.flatMap(([n,s])=>[['arm_'+n,{r:[4,0,-s*20]}],['forearm_'+n,{r:[10,0,-s*12]}],
   ['hand_'+n,{r:[-6,0,-s*6]}],['sleeve_'+n,{r:[-12,0,s*24]}],['hair_'+n,{r:[4,0,0]}]]))};
 return joined(1.2,'once',(b,c,t,P)=>{if(/^(flame_|sun_|ripple_)/.test(b))return mix(P.dance(t),P.idle,sm(t,.3,1.1));
  const d=P.dance(t),up=mix(d,lifted(b,c,P.idle),sm(t,0,.42)),low=mix(up,down[b]?.[c]??P.idle,sm(t,.42,.78));return mix(low,P.idle,sm(t,.92,1.2))})}

// ---- raising a fallen nun. Still, bowed and facing her, both hands together: nothing of the dance's sway.
const AT={ // bone: [r, p] of the three poses she passes through: stooped to the ground, drawing, raised
 body:[[-15,0,0],[0,-30,0],[-9,0,0],[0,-15,0],[2,0,0],[0,2,0]],chest:[[-14,0,0],O,[-9,0,0],O,[4,0,0],O],
 neck:[[-6,0,0],O,[-4,0,0],O,[3,0,0],O],head:[[-10,0,0],O,[-7,0,0],O,[6,0,0],O],crown:[[3,0,0],O,[2,0,0],O,[-2,0,0],O],
 hair_back:[[12,0,0],O,[8,0,0],O,[-3,0,0],O],hair_back_2:[[16,0,0],O,[10,0,0],O,[-6,0,0],O],
 eclipse:[O,[0,-16,0],O,[0,-9,0],O,[0,4,0]]};
const ARM={arm:[[44,0,-14],[62,0,-12],[92,0,-6]],forearm:[[18,0,-20],[42,0,-22],[56,0,-14]],hand:[[10,0,-6],[50,0,-12],[66,0,-10]],sleeve:[[-40,0,14],[-74,0,18],[-112,0,10]]};
/** The pose k (0 stooped, 1 drawing, 2 raised) as {bone: {r, p}}. */
function raising(k){const p={};for(const[b,v]of Object.entries(AT))p[b]={r:v[k*2],p:v[k*2+1]};
 for(const[n,s]of sides){for(const[a,v]of Object.entries(ARM))p[a+'_'+n]={r:[v[k][0],0,s*v[k][2]]};p['hair_'+n]={r:[[9,6,-2][k],0,0]};p['hair_'+n+'_2']={r:[[14,9,-4][k],0,0]}}
 for(let i=0;i<6;i++)p['lantern_'+i]={r:[[14,10,-4][k],0,0]};return p}
const mixPose=(a,b,u)=>{const o={};for(const n of new Set([...Object.keys(a),...Object.keys(b)])){o[n]={};for(const c of new Set([...Object.keys(a[n]??{}),...Object.keys(b[n]??{})])){const z=c=='s'?1:O;o[n][c]=mix(a[n]?.[c]??z,b[n]?.[c]??z,u)}}return o};
/** Keys sampled from pose(t), over idle's first pose for all that pose leaves alone. */
function posed(L,how,pose){const I=idle().keys,n=Math.round(L*20),all=[...Array(n+1)].map((_,i)=>pose(i==n?L:L*i/n)),keys={};
 for(const b of new Set([...Object.keys(I),...all.flatMap(Object.keys)]))for(const c of new Set([...Object.keys(I[b]??{}),...all.flatMap(p=>Object.keys(p[b]??{}))])){
  const still=I[b]?.[c]?.[0][1]??(c=='s'?1:O);(keys[b]??={})[c]=all.map((p,i)=>[+(L*i/n).toFixed(4),fix(p[b]?.[c]??still)])}
 return{length:L,loop:how,keys}}
/** The loop, 1.6 s: she draws the cloak up, slowly and against its weight, and takes a new hold. It begins and ends a
 * third of the way up from the ground. The light does not change. */
function drawing(t){const L=1.6,u=(t%L)/L,up=u<.75?ease(u/.75):1-ease((u-.75)/.25),p=mixPose(raising(0),raising(1),.35+.65*up);
 for(const[n,s]of sides)p['hand_'+n+'_fine']={r:[-24*up,0,0]};
 for(let i=0;i<7;i++)p['drowned_'+i]={p:[0,6*up,0],r:[8*up,0,0]};
 for(let i=0;i<6;i++)p['flame_'+i]={s:1.2};p.sun_corona={s:1.05};
 for(let i=0;i<3;i++)p['ripple_'+i]={s:.45+.25*i+.06*Math.sin(u*2*Math.PI+i)};
 return p}
const idlePose=()=>Object.fromEntries(Object.entries(idle().keys).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,ks])=>[c,ks[0][1]]))]));
const reviveStart=()=>{const a=idlePose(),b=drawing(0);return posed(.6,'once',t=>mixPose(a,b,ease(t/.6)))};
const reviveLoop=()=>({...posed(1.6,'loop',drawing)});
/** 0.6 s: a last heave, the hands up before her face at 0.3 s, where the nun stands again, and back to idle. */
const reviveEnd=()=>{const a=drawing(0),b={...drawing(0),...raising(2)},z=idlePose();return posed(.6,'once',t=>t<.3?mixPose(a,b,ease(t/.3)):mixPose(b,z,ease((t-.3)/.3)))};

export function animate(m){
 has=n=>m.bones.some(b=>b.name==n);
 // shut: the protected state of the concept. The veil comes forward before her face and she bows.
 const shut={length:1,loop:'loop',keys:{neck:{r:[[0,[-6,0,0]]]},veil:{p:[[0,[0,0,-11.8]]]}}};
 m.anims={idle:idle(),walk:glide(),spawn:spawn(),sink:sink(),rise:rise(),hurt:hurt(),weak_start:kneel(true),weak:weak(),weak_hurt:weakHurt(),weak_end:kneel(false),dance_start:danceStart(),dance:dance(),dance_end:danceEnd(),revive_start:reviveStart(),revive:reviveLoop(),revive_end:reviveEnd(),phase:phase(),death:death(),shut};
 // nothing moves what the model does not have
 for(const A of Object.values(m.anims))for(const b of Object.keys(A.keys))if(!has(b))delete A.keys[b];
 // the hand and the pool on their own
 const ring=(L,n)=>Object.fromEntries([...Array(n)].map((_,i)=>[n>1?'ripple_'+i:'ripple',spread(L,i/n)]));
 const grasp=t=>[9*Math.sin(t/4*2*Math.PI),0,7*Math.sin(t/4*4*Math.PI)];
 m.partAnims={
  morwenna_hand:{idle:{length:4,loop:'loop',keys:{hand:{p:N(4,16,t=>fix([0,2*W(t,4),0])),r:N(4,16,t=>fix(grasp(t)))},...ring(4,1)}},
   rise:{length:1.4,loop:'hold',keys:{hand:{p:[[0,[0,-28,0]],[.5,[0,-20,0]],[1,[0,1.5,0]],[1.4,[0,0,0]]],r:[[0,[0,-60,0]],[1,[-10,0,0]],[1.4,[0,0,0]]]},ripple:{s:[[0,.1],[1.4,1]]}}},
   sink:{length:1,loop:'hold',keys:{hand:{p:[[0,[0,0,0]],[.2,[0,1.5,0]],[1,[0,-28,0]]],r:[[0,[0,0,0]],[1,[18,30,0]]]},ripple:{s:[[0,.5],[1,1]]}}}},
  morwenna_pool:{idle:{length:8,loop:'loop',keys:ring(8,3)}}};
}
