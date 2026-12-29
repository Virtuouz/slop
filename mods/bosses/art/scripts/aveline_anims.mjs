// Aveline's posing and animations. A pose is described by where the hips, spine and head turn, where the two points of
// her legs stand, where the scythe is and what the hands do; arms and legs are then solved to reach those places, and
// hair, coat and banner are laid out as chains. Everything is made for each of her four stages: 0 is the knight, upright;
// 1 the duelist; in 2 the arm that burned drags her down; in 3 she hangs in the rising heat and touches nothing.
import{thin}from'../../../mob-affixes/art/scripts/boss_kit.mjs';import{shown}from'./aveline_lib.mjs';

const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k),dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0),
 len=a=>Math.hypot(...a),unit=a=>mul(a,1/(len(a)||1)),cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],perp=(v,axis)=>unit(sub(v,mul(axis,dot(v,axis))));
/** Rotation from two of its columns: where the bone's own up and back should point. */
const basis=(y,back)=>{const Y=unit(y),Z=perp(back,Y),X=cross(Y,Z);return[X,Y,Z]};          // columns
function poser(m){
 const bone=n=>m.bones.find(b=>b.name==n),P={};m.pose=P;
 const rotOf=n=>{const M=m.matrix(bone(n));return[0,1,2].map(j=>[M[j],M[4+j],M[8+j]])};
 const at=(n,p)=>{const M=m.matrix(bone(n));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 const set=(n,k,v)=>{(P[n]??={})[k]=v};
 /** Turns a bone so that its world rotation becomes the given columns. */
 const orient=(n,cols)=>{const R=rotOf(bone(n).parent),L=cols.map(c=>R.map(a=>dot(a,c)));   // L[j][i]
  const y=Math.asin(Math.max(-1,Math.min(1,-L[0][2]))),x=Math.atan2(L[1][2],L[2][2]),z=Math.atan2(L[0][1],L[0][0]),D=180/Math.PI;set(n,'r',[x*D,y*D,z*D])};
 const aim=(n,dir,back=[0,0,1])=>orient(n,basis(mul(dir,-1),back));                 // the bone hangs along dir
 /** Two bones reaching for a point; knee or elbow goes toward pole. */
 const reach=(up,low,end,target,pole,flip)=>{const s=at(bone(up).parent,bone(up).pivot),a=len(sub(bone(low).pivot,bone(up).pivot)),b=len(sub(bone(end).pivot,bone(low).pivot));
  let d=sub(target,s),l=Math.min(a+b-.05,Math.max(Math.abs(a-b)+.05,len(d)));d=unit(d);const k=(a*a-b*b+l*l)/(2*l),h=Math.sqrt(Math.max(0,a*a-k*k)),q=perp(pole,d),
   e=add(s,add(mul(d,k),mul(q,h))),t=add(s,mul(d,l)),back=mul(q,flip);aim(up,unit(sub(e,s)),back);aim(low,unit(sub(t,e)),back);return unit(sub(t,e))};
 /** A chain: every segment gets a wished direction; it slides along the ground instead of going through it. A segment
 * takes its roll from the one before it, and one that meets the ground slides on the way that one went: a chain never
 * flips over between two frames. */
 const drape=(names,dirs,back=[0,0,1],floor=.6)=>{let way=null;names.forEach((n,i)=>{const b=bone(n),kid=bone(names[i+1]),l=kid?len(sub(kid.pivot,b.pivot)):Math.max(...b.cubes.map(c=>b.pivot[1]-c.from[1]));
  let d=unit(typeof dirs=='function'?dirs(i):dirs[i]??dirs.at(-1));const p=at(b.parent,b.pivot);
  if(p[1]+d[1]*l<floor){const dy=Math.max(-1,Math.min(.9,(floor-p[1])/l)),flat=unit(add([d[0],0,d[2]||.01],mul(way??[0,0,1],.6)));d=add(mul(flat,Math.sqrt(1-dy*dy)),[0,dy,0])}
  aim(n,d,i?rotOf(b.parent)[2]:back);way=unit([d[0],0,d[2]||.01])})};
 /** Puts a bone's pivot at a place in the world, turned as these columns say. */
 const place=(n,p,cols)=>{const b=bone(n),R=rotOf(b.parent),d=sub(p,at(b.parent,b.pivot));set(n,'p',R.map(a=>dot(a,d)));orient(n,cols)};
 return{P,set,aim,orient,reach,drape,at,bone,rotOf,place}}
/** The shaft slides up through her fist rather than into the ground, unless all of her is aloft. */
function slide(d){if(d.aloft)return d;const u=unit(d.scythe.up),low=d.scythe.at[1]-25.4*u[1]-.6*Math.hypot(u[0],u[2])-.05;if(low>=0||u[1]<.25)return d;
 const k=-low/u[1],hands={};for(const[s,h]of Object.entries(d.hands))hands[s]=h.grip===undefined?h:{...h,grip:h.grip-k};
 return{...d,scythe:{...d.scythe,at:add(d.scythe.at,mul(u,k))},hands}}

const ease=k=>k*k*(3-2*k);
const seq=(p,n)=>[...Array(n)].map((_,i)=>p+'_'+(i+1));
const tail=s=>[...seq('tail_'+s,6),'tail_'+s+'_tip'];
const CHAINS={sr:['shroud_right',4],sl:['shroud_left',4],rr:['rag_right',3],rl:['rag_left',3],fr:['front_right',3],fl:['front_left',3]};
/** The banner by stage: a cape with two forks until the last one, where the same cloth stands over her in the heat. */
const CAPE={b:['banner',4],br:['banner_right',4],bl:['banner_left',4]},SAIL={s:['s3_sail',7],s1:['s3_shred_1',6],s2:['s3_shred_2',6],s3:['s3_shred_3',4]};
/** Poses the whole body from a description. Angles of spine and head are plain bone rotations; a foot is the place of
 * the tip of a leg. */
function pose(m,d){const R=poser(m),{set,reach,drape,at,bone,aim,orient,place,rotOf}=R;
 d=slide(d);
 set('hips','p',d.hips);set('hips','r',d.hipsR);set('waist','r',d.waist);set('chest','r',d.chest);set('head','r',d.head);
 // A point that can't reach would skate as the straight leg swung. Give at the hips instead.
 for(const side of ['right','left']){
  const leg=bone('leg_'+side),start=at('hips',leg.pivot),end=add(d.feet[side].at,[0,.5,0]);
  const [x,y,z]=sub(start,end),span=len(sub(leg.pivot,bone('tip_'+side).pivot))-.07;
  const drop=y-Math.sqrt(Math.max(0,span*span-x*x-z*z));
  if(drop>0)set('hips','p',add(m.pose.hips.p,[0,-drop,0]))}
 const legs=up=>{for(const s of['right','left']){const f=d.feet[s];reach('leg_'+s,'shin_'+s,'tip_'+s,add(f.at,[0,.5+up,0]),f.pole,-1)}};legs(0);
 // on her knees all of the shin lies on the ground, and none of it in it
 if(d.kneels)for(let i=0,up=0;i<4;i++){const deep=.06-lowestOf(m,/^(s\d+_)?(leg|shin)_(right|left)$/);if(deep<=0)break;up+=deep;set('hips','p',add(m.pose.hips.p,[0,deep,0]));legs(up)}
 const u=unit(d.scythe.up),Z=mul(perp(d.scythe.blade,u),-1);
 let g=d.scythe.at;
 orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){
  const h=d.hands[s],sx=s=='right'?1:-1,pole=h.pole,hold=h.hold??(h.grip===undefined?0:1);
  const arm='arm_'+s,forearm='forearm_'+s,hand='hand_'+s;
  let wrist=h.at,grasp;
  // Follow her cheek as she folds over. Leave room for the fingers in front of the mask.
  if(h.eye)wrist=between(wrist,at('head',[-3,40.8,-4.6]),h.eye);
  if(hold){
   // The shaft passes through the fist, across the palm. Ease the free hand onto it.
   const G=add(g,mul(u,h.grip)),shoulder=at('chest',bone(arm).pivot);
   grasp=basis(perp(add(sub(shoulder,G),mul(pole,5)),u),u);
   let joint=add(G,mul(grasp[1],2.2));
   // The claw is too big for that: the shaft lies across its palm, and the fingers close round it.
   if(h.palm){const X=mul(u,h.palm),Y=grasp[1],Z=cross(X,Y);grasp=[X,Y,Z];joint=add(G,add(mul(Y,6.6),mul(Z,2.6)))}
   wrist=hold===1?joint:between(h.at,joint,hold)}
  let fore=reach(arm,forearm,hand,wrist,pole,1);
  // the claw is long: her wrist gives way before its tips go into the ground
  if(s=='left'&&!d.bare&&made.some(x=>x>1)){(h.claw??REST_CLAW).forEach(([a,b],i)=>{set(`s23_claw_${i+1}a`,'r',a);set(`s23_claw_${i+1}b`,'r',b)});
   // unless it is driven into it
   if(!h.sinks)for(let i=0;i<4;i++){if(!hold)aim(hand,...free_(h,fore,pole));const deep=.6-lowestOf(m,/^s23_(claw_|hand_left)/);if(deep<=0)break;wrist=add(wrist,[0,deep,0]);fore=reach(arm,forearm,hand,wrist,pole,1)}}
  if(h.eye){
   const fingers=unit(sub(at('head',[-1.1,43.7,-4.6]),wrist));
   orient(hand,flip(between_turns(flip(basis(mul(fore,-1),pole)),flip(basis(mul(fingers,-1),pole)),h.eye)))}
  else if(!hold)aim(hand,...free_(h,fore,pole));
  else{
   if(hold<1)grasp=flip(between_turns(flip(basis(mul(fore,-1),pole)),flip(grasp),hold));
   orient(hand,grasp);
   // When her shoulder drops too far to reach, carry the scythe with the right hand.
   if(s=='right')g=add(g,sub(at(hand,bone(hand).pivot),wrist))}
  const k=h.spread??(h.open??.8)*(1-hold);
  set('f1_'+s,'r',[0,0,sx*72*k]);set('f2_'+s,'r',[0,0,sx*52*k]);set('thumb_'+s,'r',[0,0,sx*55*k])}
 set('scythe','p',sub(g,bone('scythe').pivot));
 for(const s of['right','left'])drape(tail(s),d.tails[s],d.tails.face,7.5-6.3*(d.low??0));
 const c={...hang(STILL).cloth,...d.cloth};for(const[k,[n,l]]of Object.entries(CHAINS))drape(seq(n,l),c[k]);
 if(made.some(s=>s<3))for(const[k,[n,l]]of Object.entries(CAPE))drape(seq(n,l),c[k],c.back,k=='b'?1:1.6);
 // between lying and standing it swings out behind her: straight through her middle it would flip over
 if(made.includes(3)){const up=d.sail??1,lie=k=>c[{s:'b',s1:'br',s2:'bl',s3:'br'}[k]];
  for(const[k,[n,l]]of Object.entries(SAIL))drape(seq(n,l),up==1?c[k]:c[k].map((v,i)=>add(between(lie(k)[Math.min(i,3)],unit(v),up),[0,0,.55*S(Math.PI*up)])),up==1?c.sailBack:between(c.back,c.sailBack,up),1.5);
  // whatever is loose lies on the ground, not in it
  const lift=b=>{const deep=.1-lowestOf(m,RegExp(`^${b}$`));if(deep>0)set(b,'p',add(R.P[b].p,[0,deep,0]))};
  // d.falls: a piece lets go, strikes the ground on its edge, tips over, slides a little and lies still
  const fall=(b,o,{t,sunk,at:[x,z],turn})=>{const own=bone(b).pivot,air=add(own,o.p),from=[air[0],air[1]*(1-sunk),air[2]],A=mat(o.r),flat=mat(turn);
   const put=(way,k,y,low)=>{const to=[from[0]+(x-from[0])*way,y,from[2]+(z-from[2])*way];set(b,'r',euler(between_turns(A,flat,k)));set(b,'p',sub(to,own));
    const deep=lowestOf(m,RegExp(`^${b}$`));if(low!=null)set(b,'p',add(sub(to,own),[0,low-deep,0]));return deep};
   if(t<=0){put(0,0,from[1]);return}
   const g=300,lands=Math.sqrt(2*(put(0,TIPS,from[1])-.1)/g);
   if(t<lands){put(.85*t/lands,TIPS*t/lands,from[1]-g/2*t*t);return}
   const u=t-lands,tip=Math.min(1,u/.3),rocks=u>.3&&u<.52?.05*S(Math.PI*(u-.3)/.22):0,hop=u<.16?1.6*4*(u/.16)*(1-u/.16):0;
   put(.85+.15*(1-(1-tip)**2),TIPS+(1-TIPS)*tip**2-rocks,0,.1+hop)};
  // d.worn says how far each piece still is where it was before it took to the air: on her limb, or on the ground
  for(const[n,o]of Object.entries(d.shell??shell(0))){const b='s3_ash_'+n,k=d.worn?.[n]??0,limb=LIMB[n];set(b,'s',WORN);
   if(d.falls?.[n]){fall(b,o,d.falls[n]);continue}
   if(!k||!limb){set(b,'p',o.p);set(b,'r',o.r);lift(b);continue}
   const own=bone(b).pivot,lies=FALLEN[n],from=lies?FALLEN[n]:at(limb,own);
   const A=lies?mat([84,own[0]*14,10]):flip(rotOf(limb));
   set(b,'p',sub(between(add(own,o.p),from,k),own));set(b,'r',euler(between_turns(mat(o.r),A,k)));lift(b)}
  // the empty glove goes on holding the shaft
  const G=add(g,mul(u,d.glove??7)),Y=perp([.9,.35,.3],u);set('s3_glove','p',G);orient('s3_glove',[cross(Y,u),Y,u]);set('s3_glove','s',WORN)}
 // what breaks off her flies from where it was at that moment, falls, and lies there
 for(const[n,{t,seen}]of Object.entries(d.shed??{})){const b=bone(n);if(t<0){delete seen.p;continue}
  if(!seen.p){seen.p=at(b.parent,b.pivot);seen.r=flip(rotOf(b.parent))}
  const out=unit([seen.p[0]*1.5-2,0,seen.p[2]-1.5]),land=1.1,y=seen.p[1]+14*t-150*t*t,down=(14+Math.sqrt(196+600*Math.max(0,seen.p[1]-land)))/300,u=Math.min(t,down),k=Math.min(1,t/down);
  const spot=[seen.p[0]+out[0]*15*u,Math.max(land,y),seen.p[2]+out[2]*15*u],lies=flip(between_turns(seen.r,mat([-86,out[0]*40,24]),k));
  place(n,spot,lies);const deep=.1-lowestOf(m,RegExp(`^${n}$`));if(deep>0)place(n,add(spot,[0,deep,0]),lies)}
 drape(['scythe_rag_fine'],d.cloth.flag,[0,0,1]);
 const out=m.pose;m.pose=null;return out}

/** Where a free hand points, and its back: as its arm goes, or as far as asked where the pose says so. */
const free_=(h,fore,pole)=>{const k=h.aimed??1;return[h.dir?unit(between(fore,unit(h.dir),k)):fore,h.back?unit(between(unit(pole),unit(h.back),k)):pole]};
/** The claw's fingers: open from 0 at rest to 1, spread wide, and closed round a shaft as far as `grip`. */
export const fingers=(open,grip=0)=>REST_CLAW.map((rest,i)=>between(between(rest,WIDE[i],open),FIST[i],grip));
const WIDE=[[[-6,0,24],[22,0,2]],[[-14,0,8],[26,0,0]],[[-10,0,-10],[24,0,2]],[[-2,0,-30],[22,0,4]],[[8,0,44],[24,0,-16]]];
const FIST=[[[52,0,2],[112,0,0]],[[44,0,0],[116,0,0]],[[48,0,0],[114,0,0]],[[42,0,-3],[110,0,0]],[[-20,0,40],[50,0,60]]];
/** The five fingers of the claw at rest: each one's turn at its root and at its joint. */
export const REST_CLAW=[[[24,0,14],[-34,0,-6]],[[12,0,3],[-26,0,0]],[[18,0,-7],[-34,0,4]],[[8,0,-18],[-26,0,10]],[[20,0,20],[-20,0,-20]]];
/** How far over a falling piece of armor is when it strikes the ground. */
const TIPS=.22;
/** Her armor hangs around her a little larger than she wore it. */
export const WORN=1.15;
/** The limb each piece of her floating armor was worn on, and where those lie that broke off as her arm grew. */
const LIMB={shoulder_left:'arm_left',shoulder_right:'arm_right',forearm_left:'forearm_left',hip_front_r:'hips',hip_side_r:'hips',hip_front_l:'hips',hip_side_l:'hips',shin_right:'shin_right',shin_left:'shin_left'},
 FALLEN={shoulder_left:[-15,1.6,-3],forearm_left:[-17,1.2,5],shin_left:[-9,1.2,-9]};
const cornersOf=new WeakMap();
/** The lowest corner of some bones in the pose being made. */
function lowestOf(m,re){const all=cornersOf.get(m)??cornersOf.set(m,new Map()).get(m),key=String(re);
 if(!all.has(key)){const P=m.pose,st=m.stage;m.pose=null;const o=new Map();for(const stage of [0,2,3]){m.stage=stage;for(const q of m.quads())if(re.test(q.b)){if(!o.has(q.b))o.set(q.b,new Map());for(const p of q.p)o.get(q.b).set(p.join(),p)}}m.pose=P;m.stage=st;all.set(key,[...o].map(([b,v])=>[m.bones.find(x=>x.name==b),[...v.values()]]))}
 let low=99;for(const[b,ps]of all.get(key)){const M=m.matrix(b);for(const p of ps)low=Math.min(low,M[4]*p[0]+M[5]*p[1]+M[6]*p[2]+M[7])}return low}
/** The stages whose bones the moves being made can show: two while she changes. */
let made=[0];
export const making=(...stages)=>{made=stages};
const S=Math.sin,C_=Math.cos,TAU=Math.PI*2;
const list=(n,f)=>[...Array(n)].map((_,i)=>f(i));
// ---------------------------------------------------------------- coat and hair
/** The banner down her back, its two burned ends trailing on the floor. */
const cape=(w,a=1)=>({back:[0,0,1],b:list(4,i=>[-.03+w(i,.03),-1,.2+i*.07+w(i,.05)*a]),
 br:list(4,i=>[[.06,.14,.24,.34][i]+w(i+3,.05),[-1,-1,-.8,-.4][i],[.4,.55,.8,1][i]+w(i+3,.06)]),
 bl:list(4,i=>[[-.14,-.3,-.5,-.65][i]+w(i+3,.05,.6),[-1,-1,-.62,-.2][i],[.42,.55,.75,.8][i]+w(i+3,.06,.6)])});
/** The same cloth standing over her in the last stage, as a sail in the heat that rises from her. */
const rising=w=>({sailBack:[.2,.1,1],
 s:list(7,i=>[[.4,.5,.38,.2,-.2,-.5,-.85][i]+w(i,.05+i*.022),[.6,1,1,1,1,.95,.7][i],[1,.6,.1,-.15,-.3,-.45,-.6][i]+w(i,.06+i*.02,1.1)]),
 s1:list(6,i=>[[1,1,.9,.6,.75,1][i]+w(i,.1,.7),[.3,.5,.9,1,.8,.5][i]+w(i,.08),[.7,.6,.3,0,-.2,-.3][i]+w(i,.1,2)]),
 s2:list(6,i=>[[-.6,-.7,-.3,0,-.2,-.6][i]+w(i,.1,2.6),[.7,1,1,1,1,.9][i],[1,.7,.4,.1,-.2,-.3][i]+w(i,.1,.4)]),
 s3:list(4,i=>[[-1,-1,-.7,-.8][i]+w(i,.08,1.5),[-.1,-.5,-1,-.8][i]+w(i,.1),[.8,.5,.3,.2][i]])});
/** Coat and hair hanging at rest; w(i) is a slow wave that runs down a chain. */
const hang=(w,a=1)=>({
 tails:{face:[0,.15,1],
  right:list(7,i=>[[.75,-.2,.6],[.5,-.9,.4],[.3+w(i,.05),-1,.35+w(i,.07,1.6)],[.22+w(i,.08),-1,.25+w(i,.1,1.6)],[.2+w(i,.11),-1,.25+w(i,.12,1.6)],[.28+w(i,.15),-.9,.3+w(i,.14,1.6)],[.45+w(i,.2),-.7,.35+w(i,.18,1.6)]][i]),
  left:list(7,i=>[[-.6,-.2,.75],[-.42,-.9,.5],[-.34+w(i,.06,2),-1,.45+w(i,.07,4)],[-.45+w(i,.1,2),-1,.45+w(i,.1,4)],[-.65+w(i,.15,2),-.8,.5+w(i,.12,4)],[-.88+w(i,.22,2),-.55,.55+w(i,.14,4)],[-1+w(i,.3,2),-.15+w(i,.15),.6]][i])},
 cloth:{sr:list(4,i=>[.1+i*.03+w(i,.05),-1,.14+i*.07+w(i,.07)*a]),sl:list(4,i=>[-.14-i*.05+w(i,.06,1),-1,.16+i*.08+w(i,.08,1)]),
  rr:list(3,i=>[.2+i*.04+w(i,.06),-1,w(i,.07)]),rl:list(3,i=>[-.26-i*.07+w(i,.07,2),-1,.05+w(i,.08,2)]),
  fr:list(3,i=>[.14+i*.04+w(i,.04),-1,-.14+i*.05+w(i,.05)]),fl:list(3,i=>[-.18-i*.05+w(i,.04,1),-1,-.12+i*.05+w(i,.05,1)]),...cape(w,a),...rising(w),flag:[[w(0,.12),-1,.25]]}});
const STILL=()=>0;
/** A wave down the chains that repeats with the loop: k times in one turn of p. */
const wave=(p,k,amp=1)=>(i,size=1,o=0)=>Math.sin(p*TAU*k-i*.85+o)*size*amp;
/** Coat and hair streaming behind her; lift raises the hair, s is the phase of the flutter. */
const stream=(p,lift=0,k=1)=>{const a=p*TAU*2,f=i=>[.12*S(a-i),.16*S(a-i*.9)];
 const tail=sx=>list(7,i=>[sx*[.55,.4,.3,.25,.2,.2,.2][i]+f(i)[0],[-.2,-.4,-.3,-.25,-.3,-.35,-.4][i]+Math.min(0,lift)*.7+f(i)[1],1]);
 const cloth=(sx,n,z=0)=>list(n,i=>[sx*.2,-.85+i*.18*k,.55+z+i*.12+.1*S(a-i)]);
 return{tails:{face:[0,1,.2],right:tail(1),left:tail(-1)},
  cloth:{sr:cloth(.6,4),sl:cloth(-.6,4),rr:cloth(1.2,3),rl:cloth(-1.2,3),fr:list(3,i=>[.15,-1,.3+i*.2]),fl:list(3,i=>[-.15,-1,.3+i*.2]),
   b:list(4,i=>[.05*S(a-i),-1,.55+i*.2*k+.07*S(a-i*.8)]),br:list(4,i=>[.12+.06*S(a-i-3),-.75,1.1+i*.12+.12*S(a-i*.8-3)]),bl:list(4,i=>[-.16+.06*S(a-i-3.4),-.7,1.15+i*.12+.12*S(a-i*.8-3.4)]),back:[0,.2,1],
   ...rising((i,s=1,o=0)=>s*S(a-i*.85+o)),flag:[[0,-.4,1]]}}};
// Her tails speak first. LIFTED OFF HER BACK AND REACHING FORWARD: she is about to come at you. SWEPT TO ONE SIDE:
// she is about to turn that way. They are heavy: at shoulder height at most, never up over her head.
const AIM={face:[0,.6,.8],
 right:[[.75,-.45,.4],[.8,-.6,.05],[.65,-.45,-.55],[.4,-.35,-.9],[.22,-.32,-1],[.14,-.42,-1],[.1,-.6,-.8]],
 left:[[-.75,-.45,.4],[-.8,-.6,.05],[-.65,-.45,-.55],[-.4,-.35,-.9],[-.22,-.32,-1],[-.14,-.42,-1],[-.1,-.6,-.8]]};
const SWEEP={face:[0,1,.3],
 right:[[.3,-.7,.7],[-.45,-.7,.7],[-.95,-.65,.35],[-1,-.55,.1],[-1,-.55,0],[-1,-.65,-.05],[-.75,-.9,-.1]],
 left:[[-.7,-.55,.35],[-1,-.65,.2],[-1,-.6,.25],[-1,-.55,.3],[-1,-.6,.3],[-.9,-.7,.3],[-.65,-.9,.3]]};
/** Flung out by the spin, trailing behind the turn. */
const FLUNG={tails:{face:[0,1,.2],right:list(7,i=>[[.75,-.65,.3],[.9,-.75,.35],[1,-.65,.5],[.9,-.6,.75],[.75,-.6,.9],[.6,-.65,1],[.45,-.75,1.1]][i]),
  left:list(7,i=>[[-.75,-.65,-.2],[-.9,-.75,-.35],[-1,-.65,-.5],[-.9,-.6,-.75],[-.75,-.6,-.9],[-.6,-.65,-1],[-.45,-.75,-1.1]][i])},
 cloth:{sr:list(4,i=>[1,-.55+i*.12,.5]),sl:list(4,i=>[-1,-.55+i*.12,-.5]),rr:list(3,i=>[1,-.5+i*.12,0]),rl:list(3,i=>[-1,-.5+i*.12,0]),
  fr:list(3,i=>[.8,-.6+i*.12,-.6]),fl:list(3,i=>[-.8,-.6+i*.12,-.6]),flag:[[1,-.4,.4]]}};

// ---------------------------------------------------------------- the four ways she stands
const step=(p,at,w)=>ease(Math.max(0,1-Math.abs(((p-at+1.5)%1)-.5)/w));      // a sharp bump around one moment of the loop
/** idle[stage](p), p from 0 to 1 over one loop. */
/** Her empty armor in the air, where the knight's body was: [place, turn]. Each piece drifts at its own pace; k more
 * when she moves, and lag draws them out behind her. */
const PIECES={shoulder_left:[[-5,17,-1.5],[0,6,8]],shoulder_right:[[5,16,-1.5],[4,0,-10]],forearm_left:[[-7.5,14,-2],[-6,14,10]],hip_front_r:[[4.4,14,-4.5],[-6,-8,-6]],hip_side_r:[[6.6,14,0],[0,0,-8]],
 hip_front_l:[[-4.6,12.5,-4.5],[-8,10,8]],hip_side_l:[[-6.6,12.5,0],[0,0,10]],shin_right:[[5.6,8.5,-1],[6,-12,-5]],shin_left:[[-5.2,6.5,-2],[-5,14,7]]};
const shell=(p,k=1,lag=0,sunk=0)=>{const o={},a=p*TAU;Object.entries(PIECES).forEach(([n,[at,r]],i)=>{const q=i*2.1,low=(17-at[1])/10;o[n]={p:[at[0]+.35*k*S(a+q+1),at[1]+.8*k*S(a+q),at[2]+lag*(1+low)],r:[r[0]+4*k*S(a+q+.7)+lag*1.6,r[1]+5*k*S(a+q),r[2]+3*k*S(a+q+2)]}});
 for(let i=0;i<6;i++){const q=i*1.05;o['flake_'+(i+1)]={p:[1.4*S(a+q),3+i*.6+2.2*S(a+q*2),1.2*C_(a+q)+lag*2],r:[25*S(a+q),30*S(a+q+1),0]}}if(sunk)for(const[n,q]of Object.entries(o))q.p[1]-=sunk*(n.startsWith('shoulder')?1:n.startsWith('shin')?.45:.75);return o};
const IDLE=[
 // The knight: straight, heels close, chin level. The scythe is planted beside her like a standard, her left hand
 // rests in the back of her belt. She settles on the back point, lifting her chin last.
 p=>{const a=p*TAU,b=S(a-.24),c=S(a*2-.6);
  return{hips:[.52*S(a),-.42+.24*S(a*2),.27*S(a)],hipsR:[0,-6+2*b,-1.6*b],waist:[c,2-b,b],chest:[1.8*c,4-b,b],head:[-1+1.5*S(2*a-.98),-2+S(a+1)*3,-b],
   feet:{right:{at:[1.9,0,.8],pole:[.15,0,-1]},left:{at:[-1.9,0,-1.8],pole:[-.3,0,-1]}},
   scythe:{at:[9,26,-2.5],up:[.03,1,0],blade:[.95,0,.35]},
   hands:{right:{grip:4.3+.5*S(2*a-.8),pole:[1,-.3,.5]},left:{at:[-9.5,25.5+b*.15,-1.5],pole:[-1,0,.5],open:.85}},...hang(wave(p,1,.45))}},
 // The duelist, as approved: weight on one point, the scythe low and ready, the left hand open.
 p=>{const a=p*TAU,b=S(a);
  return{hips:[b*1.1,-.9+b*b*.35,0],hipsR:[0,-10,-b*6],waist:[-3,4,b*4.5],chest:[-5-S(a*2)*1.2,10,b*3],head:[6+S(a*2),-14+S(a+1)*4,-9-b*4],
   feet:{right:{at:[2.6,Math.max(0,-b)**2*1.3,1.2],pole:[.1,0,-1]},left:{at:[-2.5,Math.max(0,b)**2*1.3,-3.2],pole:[-.35,0,-1]}},
   scythe:{at:[7.9+.45*S(a-.3),23+S(a*2-.5)*.55,-1-.8*S(a-.4)],up:[.42,-.36,.83],blade:[.8,.25,-.4]},
   hands:{right:{grip:0,pole:[.7,0,1]},left:{at:[-8.2,22.5+S(a*2)*.35,-1.8+S(a+.6)*.5],pole:[-.6,0,1],open:.75+S(a+1)*.2}},...hang(wave(p,2))}},
 // Dragged to one side: the arm of root is too heavy, her left shoulder hangs, she breathes hard and the scythe's head
 // lies on the ground behind her.
 p=>{const a=p*TAU,b=S(a),j=step(p,.62,.07);
  const w=wave(p,1,.9),h=hang(w);
  // the banner has slid from the shoulder that burned and shows its sign beside her; one tail falls on either side of it
  h.tails.right=list(7,i=>[[.95,-.25,-.15],[1,-.5,-.3],[.5,-1,-.25],[.16+w(i,.06),-1,-.1],[.04+w(i,.09),-1,0],[-.02+w(i,.12),-1,.1],[.1+w(i,.18),-1,.2]][i]);
  h.tails.left=list(7,i=>[[-.9,-.4,.2],[-.95,-.8,.3],[-.5,-1,.35],[-.4+w(i,.05,2),-1,.3],[-.45+w(i,.09,2),-1,.2],[-.6+w(i,.14,2),-1,.2],[-.9+w(i,.2,2),-.8,.2]][i]);
  Object.assign(h.cloth,{back:[0,.15,1],b:list(4,i=>[1,[.1,-.24,-.5,-.7][i]+w(i,.05),[.25,.2,.16,.14][i]+w(i,.05,1)]),br:list(4,i=>[1,[-.7,-.55,-.3,-.05][i]+w(i+3,.08),.15+w(i+3,.08,1)]),bl:list(4,i=>[1,[-1,-1,-.7,-.3][i]+w(i+3,.08,.7),.2+w(i+3,.08,2)])});
  return{hips:[-1.6+b*.3,-2.8+b*.4,.5],hipsR:[-6+b*2,-4,7-b*2],waist:[-15,2,9+b],chest:[-15+S(a-.35)*3,4-j*4,10+b],head:[27-b*3+j*6,-2-j*12,-16+j*8],
   feet:{right:{at:[5,0,3],pole:[.4,0,-1]},left:{at:[-4.2,0,-3.5],pole:[-.1,0,-1]}},
   scythe:{at:[9.2,18.6+.45*S(a-.45),-4.5],up:[.93,.02,.16],blade:[.1,-.72,-.75]},
   hands:{right:{grip:2,pole:[1,0,.7]},left:{at:[-11.5,20.6+b*.7,-6],pole:[-.8,.5,.5],open:.25,claw:REST_CLAW.map(([u,v],i)=>[[u[0]+3*S(a-i*.5)-j*14,0,u[2]],[v[0]-4*S(a-i*.5-.4)-j*16,0,v[2]]])}},...h}},
 // Hung in the rising heat. Nothing of her touches the ground; the body sways under the chest as under a hook, the claw
 // is raised and works its fingers. Beside her the scythe stands in the air, held by her empty glove.
 p=>{const a=p*TAU,b=S(a),c=S(a-.6),j=step(p,.66,.09);const w=wave(p,1,1.2),h=hang(w);
  h.tails={face:[0,.15,1],right:list(7,i=>[[.8,1,.9,.6,.4,.6,1][i]+w(i,.07),[-.3,-.3,-.6,-1,-1,-.9,-.5][i]+w(i,.05,1),[.5,.4,.3,.3,.3,.4,.4][i]+w(i,.08,2)]),left:list(7,i=>[[-.8,-.9,-.6,-.35,-.35,-.7,-1][i]+w(i,.07,1.4),[-.3,-.7,-1,-1,-1,-.9,-.4][i],[.5,.5,.5,.4,.3,.3,.3][i]+w(i,.08,.5)])};
  Object.assign(h.cloth,{sr:list(4,i=>[.1-i*.06+w(i,.05),-1,.5+i*.05+w(i,.07)]),sl:list(4,i=>[-.1+w(i,.05,1),-1,.5+i*.05+w(i,.07,1)]),rl:list(3,i=>[-.25+i*.05,-1,.35+w(i,.08)])});
  return{shell:shell(p),glove:7,hips:[.5*c,15.2+1.3*b,0],hipsR:[8-2*c,-10+2*c,-5+1.5*c],waist:[4+2*c,-3,-6+c],chest:[6-1.5*b,-2+3*c,-6-c],head:[-10+3*c+j*5,2-j*10,9-j*13],
   feet:{right:{at:[3.4-.5*c,15.2+1.6*S(a-.7),5+.7*S(a-1.1)],pole:[.3,0,-1]},left:{at:[-1.8-.4*c,19+1.8*S(a-1),4+.8*S(a-1.4)],pole:[-.35,.4,-1]}},
   scythe:{at:[20.5,26.6+1.1*S(a-1.3),-4],up:[.1+.03*S(a-1),1,.05+.04*S(a-1.8)],blade:[-.75,.05,-.8]},
   hands:{right:{at:[13.5+.4*c,42+1.2*S(a-.4),-6],pole:[.5,-1,.6],dir:[.75,.45,-.6],open:.25},left:{at:[-15.5,55.5+1.5*S(a-.3),-4.5],pole:[-1,-.7,.5],dir:[-.45,1,-.35],back:[-.3,.2,1],open:.2,
    claw:[[[-18,0,14],[52,0,-14]],[[-8,0,5],[58,0,0]],[[-12,0,-6],[50,0,8]],[[-4,0,-22],[54,0,12]],[[10,0,34],[40,0,-20]]].map(([u,v],i)=>[[u[0]+4*S(a-i*.6),0,u[2]],[v[0]-7*S(a-i*.6-.5)-j*16,0,v[2]]])}},...h}},
];
/** The scythe placed by where the hand takes it: that spot, the way to its head, the way its blade points. */
function short(hand,up,blade,grip){const u=unit(up);return{at:sub(hand,mul(u,grip)),up,blade}}

// ---------------------------------------------------------------- walking and running
/** A foot over one cycle: half on the ground, sliding back under her, half swinging forward. */
const foot=(p,o,x,reach,lift,pole,z0=0)=>{const q=(p+o)%1,st=q<.5,u=st?q*2:(q-.5)*2;return{at:[x,st?0:S(u*Math.PI)*lift,z0+(st?-reach+2*reach*u:reach-2*reach*ease(u))],pole}};
/** Gaits: [length in seconds, half a stride in model units, pose(p, reach)]. Right foot comes down at 0, left at half. */
/** Hanging in the heat she lets it carry her forward; k is how far she lies down in it. Her points never touch. */
const glide=(p,k)=>{const a=p*TAU,b=S(a),c=S(a-.6),w=wave(p,1,1+k*.6),h=hang(w),trail=(sx,sy,i)=>[sx+w(i,.07,sx),sy-.12*i*(1-k*.6)+w(i,.06,2),1];
 h.tails={face:[0,1,.2],right:list(7,i=>trail([.7,.6,.4,.25,.2,.25,.3][i],-.1,i)),left:list(7,i=>trail([-.7,-.6,-.4,-.3,-.25,-.3,-.4][i],-.2,i))};
 Object.assign(h.cloth,{sr:list(4,i=>[.1+w(i,.05),-1,.9+i*.2+w(i,.07)]),sl:list(4,i=>[-.1+w(i,.05,1),-1,.9+i*.2+w(i,.07,1)]),rr:list(3,i=>[.2,-1,1+w(i,.08)]),rl:list(3,i=>[-.25,-1,1+w(i,.08,1)]),
  s:h.cloth.s.map(([x,y,z],i)=>[x*.8,y*(1-.35*k),Math.max(z,-.1)+.5+k*(.5+i*.06)]),s1:h.cloth.s1.map(([x,y,z])=>[x*.7,y*(1-.6*k),z+.5+k*.7]),s2:h.cloth.s2.map(([x,y,z])=>[x*.7,y*(1-.6*k),z+.5+k*.7]),flag:[[0,-.5,1]]});
 return{shell:shell(p,1.2,2+k*3),glove:7,hips:[.6*c,14.5+1.1*b,0],hipsR:[-16-20*k+2*b,-6+3*c,-3+2*c],waist:[-3-4*k+1.5*c,-2,-3+c],chest:[-3-3*k-1.5*b,2+3*c,-3-c],head:[13+22*k+2*c,3-2*c,3],
  feet:{right:{at:[3.2-.5*c,15.4-2*(1-k)+1.4*S(a-.7),9+9*k+.8*S(a-1.1)],pole:[.25,-.2,-1]},left:{at:[-2-.4*c,18+1.5*S(a-1),8+8*k+.9*S(a-1.4)],pole:[-.3,.2,-1]}},
  scythe:{at:[18.5,26+1.1*S(a-1.3),0],up:[.14+.03*S(a-1),1,.3+.35*k+.04*S(a-1.8)],blade:[-.6,.25,-.85]},
  hands:{right:{at:[12.5+.4*c,33-3*k+1.2*S(a-.4),-5+4*k],pole:[.6,-.6,.8],dir:[.7,-.35,.5],open:.25},left:{at:[-14.5,36-2*k+1.6*S(a-.3),-7-5*k],pole:[-1,.2,.5],dir:[-.45,-.25,-1],back:[-.2,1,-.2],open:.2,
   claw:[[[-14,0,12],[44,0,-10]],[[-6,0,4],[50,0,0]],[[-10,0,-6],[44,0,6]],[[-2,0,-18],[46,0,10]],[[8,0,28],[36,0,-18]]].map(([u,v],i)=>[[u[0]+4*S(a-i*.6),0,u[2]],[v[0]-7*S(a-i*.6-.5),0,v[2]]])}},...h}};
const WALK=[
 // a measured march on the points, the scythe on her right shoulder
 [.9,7,(p,r)=>{const a=p*TAU,c=C_(a*2);return{hips:[0,-1.8-c*.5,0],hipsR:[-2,S(a)*6,0],waist:[-1,-S(a)*4,0],chest:[-1,-S(a)*5,0],head:[3,S(a)*3,0],
  feet:{right:foot(p,0,1.8,r,6.5,[.1,0,-1]),left:foot(p,.5,-1.8,r,6.5,[-.1,0,-1])},
  scythe:{at:[7.4,27.5-c*.3,-5],up:[.06,.85,.55],blade:[.15,-.71,.69]},
  hands:{right:{grip:0,pole:[1,-.8,.2]},left:{at:[-8.2,21.5,S(a)*3.5+.5],pole:[-.8,0,1],open:.9}},...stream(p,-1.1,.6)}}],
 // the quick light step of the duelist, scythe low
 [.72,7,(p,r)=>{const a=p*TAU,c=C_(a*2);return{hips:[S(a)*.6,-2.2-c*.6,0],hipsR:[-5,S(a)*9,-S(a)*3],waist:[-7,-S(a)*6,0],chest:[-7,-S(a)*7,0],head:[14,S(a)*5,-5],
  feet:{right:foot(p,0,1.8,r,7,[.1,0,-1]),left:foot(p,.5,-1.8,r,7,[-.1,0,-1])},
  scythe:{at:[7.4,22-c*.4,0],up:[.3,-.3,.9],blade:[.85,.2,-.3]},
  hands:{right:{grip:0,pole:[.8,0,.8]},left:{at:[-9,23,-1+S(a)*3],pole:[-.8,0,.8],open:.65}},...stream(p,-.75,.8)}}],
 // uneven: the grown leg barely leaves the ground, she throws her weight over it, claw and blade drag
 [1,6,(p,r)=>{const a=p*TAU,c=C_(a*2),sw=S(a);return{hips:[-1-sw*1.2,-3-c*.6-Math.max(0,-sw),0],hipsR:[-9,sw*6,6+sw*4],waist:[-13,-sw*4,8],chest:[-15,-sw*6,9+sw*3],head:[22,sw*5,-16-sw*4],
  feet:{right:foot(p,0,2.8,r,6.5,[.3,0,-1]),left:foot(p,.5,-2.8,r,2.4,[-.3,0,-1],1)},
  scythe:{at:[8,18.6-c*.3,-2],up:[.28,-.35,.89],blade:[.95,-.05,-.3]},
  hands:{right:{grip:0,pole:[1,0,.7]},left:{at:[-9.6,21.3-c,-3-sw*4],pole:[-1,.3,.6],open:.3}},...stream(p,-.9,.7)}}],
 // she has let go of the ground: chest first, legs and shell drawn behind her
 [2.4,23.6,p=>glide(p,.55)],
];
const RUN=[
 // the charge of a knight: leaning in, the scythe held across her body in both hands
 [.64,9.5,(p,r)=>{const a=p*TAU,c=C_(a*2);return{hips:[0,-4-c*.8,0],hipsR:[-8,S(a)*5,0],waist:[-9,-S(a)*3,0],chest:[-9,-S(a)*4,0],head:[23,S(a)*2,0],
  feet:{right:foot(p,0,1.6,r,7,[.1,.2,-1]),left:foot(p,.5,-1.6,r,7,[-.1,.2,-1])},
  scythe:{at:[5,23.85-c*.5,-8],up:[-.6,.72,-.34],blade:[-.55,-.6,-.6]},
  hands:{right:{grip:0,pole:[1,-.4,.6]},left:{grip:14.8,pole:[-1,-.8,.3]}},...stream(p,-.15)}}],
 // as approved: low and long, the scythe trailing
 [.56,10,(p,r)=>{const a=p*TAU,c=C_(a*2);return{hips:[0,-4.6-c*.9,0],hipsR:[-8,S(a)*9,0],waist:[-16,-S(a)*7,0],chest:[-14,-S(a)*9,0],head:[30,S(a)*4,-4],
  feet:{right:foot(p,0,1.6,r,7,[.16,.2,-1]),left:foot(p,.5,-1.6,r,7,[-.16,.2,-1])},
  scythe:{at:[7.5,18+S(a*2)*.6,3],up:[.22,-.2,.95],blade:[.85,0,-.2]},
  hands:{right:{grip:0,pole:[.8,.2,.8]},left:{at:[-6.5-S(a),24+C_(a)*2,-6+S(a)*4],pole:[-1,-.2,.6],open:.4}},...stream(p)}}],
 // lurching: lower on the left, the claw flung ahead at every other step
 [.62,9,(p,r)=>{const a=p*TAU,c=C_(a*2),sw=S(a);return{hips:[-1,-5.4-c*.9-Math.max(0,-sw),0],hipsR:[-12,sw*8,6+sw*3],waist:[-20,-sw*5,7],chest:[-18,-sw*7,8],head:[42,sw*5,-14],
  feet:{right:foot(p,0,2.4,r,7,[.25,.2,-1]),left:foot(p,.5,-2.4,r,3.5,[-.25,.2,-1])},
  scythe:{at:[7.5,18-c*.4,-.5],up:[.24,-.24,.94],blade:[.95,-.05,-.25]},
  hands:{right:{grip:0,pole:[1,.2,.7]},left:{at:[-10.5,21.5+c*2,-8-sw*6],pole:[-1,.3,.5],open:.2}},...stream(p,-.25)}}],
 // the same, lying flat on the air
 [1.6,28.8,p=>glide(p,1)],
];

// ---------------------------------------------------------------- the dash and the turn
const over=(d,o)=>({...d,...o});
/** DASH[stage]: drawn back, gliding, stopped. */
const DASH=[
 // a knight's thrust: she levels the scythe like a lance and lunges behind it
 [{hips:[0,-4,1],hipsR:[-3,-26,0],waist:[-3,-12,0],chest:[-3,-16,0],head:[8,48,0],
   feet:{right:{at:[3,0,9],pole:[.4,0,-1]},left:{at:[-2,0,-7],pole:[-.3,0,-1]}},
   scythe:{at:[6,27,-2],up:[-.24,.05,-1],blade:[1,0,0]},hands:{right:{grip:0,pole:[1,-.3,.6]},left:{grip:7,pole:[-1,-.8,.2]}}},
  {hips:[0,-7,-4],hipsR:[-14,-10,0],waist:[-10,-4,0],chest:[-8,-6,0],head:[30,14,0],
   feet:{right:{at:[2.5,1.5,13],pole:[.2,-.2,-1]},left:{at:[-2,0,-12],pole:[-.2,0,-1]}},
   scythe:{at:[5,22,-10],up:[-.28,0,-1],blade:[1,0,0]},hands:{right:{grip:0,pole:[1,-.3,.6]},left:{grip:7,pole:[-1,-.6,.4]}}},
  {hips:[0,-4,-3],hipsR:[-6,-8,0],waist:[-5,-3,0],chest:[-4,-4,0],head:[12,12,0],
   feet:{right:{at:[2.5,0,7],pole:[.2,0,-1]},left:{at:[-2,0,-9],pole:[-.2,0,-1]}},
   scythe:{at:[5,27,-11],up:[-.2,.15,-.97],blade:[1,0,-.2]},hands:{right:{grip:0,pole:[1,-.4,.6]},left:{grip:7,pole:[-1,-.6,.4]}}}],
 // as approved: she draws back, stabs forward in one glide and stops on a single point
 [{hips:[0,-7,3],hipsR:[-4,-24,0],waist:[-10,-10,0],chest:[-12,-16,0],head:[26,44,-8],
   feet:{right:{at:[4,0,11],pole:[.4,.2,-1]},left:{at:[-2,0,-5],pole:[-.4,.1,-1]}},
   scythe:{at:[10,23,-1],up:[.3,.22,-.92],blade:[.9,.12,.42]},hands:{right:{grip:0,pole:[1,-.2,.5]},left:{at:[-9,21,-7],pole:[-.4,0,1],open:.3}}},
  {hips:[0,-6.5,-4],hipsR:[-26,10,0],waist:[-22,4,0],chest:[-16,6,0],head:[54,-14,0],
   feet:{right:{at:[1.5,3,16],pole:[.1,-.2,-1]},left:{at:[-1.5,7,14],pole:[-.1,-.2,-1]}},
   scythe:{at:[9,19,-14],up:[0,.02,-1],blade:[1,-.1,0]},hands:{right:{grip:0,pole:[1,-.3,.6]},left:{at:[-12,19,-2],pole:[-.4,0,1],open:.3}}},
  {hips:[-1,-3.5,-3],hipsR:[-10,22,-4],waist:[-8,8,3],chest:[-6,12,4],head:[14,-30,-8],
   feet:{right:{at:[7,8,12],pole:[.4,.6,-1]},left:{at:[-.5,0,-5],pole:[-.2,0,-1]}},
   scythe:{at:[8,23,-12],up:[-.35,.06,-.94],blade:[.94,-.1,-.34]},hands:{right:{grip:0,pole:[1,-.6,.4]},left:{at:[-12,23,-2],pole:[-.4,0,1],open:.3}}}],
 // she leads with the claw and hauls the scythe after her
 [{hips:[-1,-7,3],hipsR:[-8,20,7],waist:[-14,10,8],chest:[-16,14,8],head:[30,-40,-14],
   feet:{right:{at:[3,0,-3],pole:[.3,0,-1]},left:{at:[-4,0,9],pole:[-.4,.1,-1]}},
   scythe:{at:[10,19,0],up:[.3,-.3,.9],blade:[.95,-.05,-.3]},hands:{right:{grip:0,pole:[1,0,.6]},left:{at:[-12.5,22,2],pole:[-1,0,0],open:.2}}},
  {hips:[0,-6,-5],hipsR:[-24,-12,5],waist:[-24,-8,6],chest:[-18,-10,6],head:[54,20,-12],
   feet:{right:{at:[2.5,4,14],pole:[.2,-.2,-1]},left:{at:[-2.5,6,15],pole:[-.2,-.2,-1]}},
   scythe:{at:[10,21,1],up:[.2,-.08,.98],blade:[1,-.05,-.2]},hands:{right:{grip:0,pole:[1,.3,.4]},left:{at:[-7,27,-21],pole:[-1,-.2,0],open:0}}},
  {hips:[-1,-7,-4],hipsR:[-14,-18,8],waist:[-18,-8,9],chest:[-18,-10,9],head:[36,26,-16],
   feet:{right:{at:[5,0,8],pole:[.4,0,-1]},left:{at:[-4,0,-8],pole:[-.3,0,-1]}},
   scythe:{at:[9,19,-2],up:[.55,-.3,.78],blade:[.8,0,-.6]},hands:{right:{grip:0,pole:[1,0,.6]},left:{at:[-11,14.5,-15],pole:[-1,.3,.4],open:.1}}}],
 // out of the air: she hangs back on nothing, then falls forward along the ground, claw first
 (()=>{const I=IDLE[3](0),G=glide(0,1),keep=d=>({hips:d.hips,hipsR:d.hipsR,waist:d.waist,chest:d.chest,head:d.head,feet:d.feet,scythe:d.scythe,hands:d.hands,shell:d.shell});
  return[{...keep(I),hips:[0,17.5,5],hipsR:[14,-14,-4],chest:[12,-12,-6],head:[-4,18,0],hands:{...I.hands,left:{...I.hands.left,at:[-15,48,8],dir:[-.5,.9,.4]}}},
   {...keep(G),hips:[0,10,-5],hands:{...G.hands,left:{...G.hands.left,at:[-9,27,-19],dir:[-.1,-.2,-1]}}},
   {...keep(I),hips:[0,14,-3],hipsR:[16,-6,-4],chest:[10,4,-6],head:[-12,4,4]}]})(),
];
const clamp=x=>Math.max(0,Math.min(1,x));
const ramp=(t,a,b)=>ease(clamp((t-a)/(b-a)));
const between=(a,b,k)=>typeof a=='number'?a+(b-a)*k:Array.isArray(a)?a.map((v,i)=>between(v,b[i],k)):
 Object.fromEntries(Object.keys({...a,...b}).map(n=>[n,n in a&&n in b?between(a[n],b[n],k):a[n]??b[n]]));
function at(marks,t){
 const i=marks.findIndex(([time])=>time>t);
 if(i<1){const value=marks[i===0?0:marks.length-1][1];return[value,value,0]}
 const [a,x]=marks[i-1],[b,y]=marks[i];return[x,y,ramp(t,a,b)]}

/** A point stays where it was put until the weight is off it. */
export function stride(t,from,to,start,end,height){
 const u=clamp((t-start)/(end-start)),f=between(from,to,ease(u));
 f.at[1]+=height*S(Math.PI*u)**2;
 return f}

/** The pelvis leads. Offset whole tracks so the hands can still be going into a pose
 * as the waist starts out of it. Bring them together again at the ends. */
export function phrase(marks,t,delay=1){
 const end=marks.at(-1)[0],lag=delay*Math.min(1,(end-t)/.35);
 const part=(key,late)=>{
  const [a,b,k]=at(marks,t-lag*late);
  return between(a[key],b[key],k)};
 const [a,b,k]=at(marks,t-lag*.12),hands={};
 for(const side of ['right','left']){
  const x=a.hands[side],y=b.hands[side];
  hands[side]=between(x,y,k);
  hands[side].eye=between(x.eye??0,y.eye??0,k);
  if(x.dir||y.dir)hands[side].aimed=between(x.dir?1:0,y.dir?1:0,k);
  hands[side].hold=between(x.grip===undefined?0:1,y.grip===undefined?0:1,k)}
 return {hips:part('hips',0),hipsR:part('hipsR',.025),waist:part('waist',.055),chest:part('chest',.085),
  head:part('head',.145),scythe:part('scythe',.12),hands,
  feet:part('feet',0),tails:part('tails',.14),cloth:part('cloth',.16),...(marks.every(([,d])=>d.shell)&&{shell:part('shell',.16)})}}

// ---------------------------------------------------------------- baking
/** The same turn written the way that lies nearest to the last key, so that playing between two keys never swings the
 * long way round. Every turn has two sets of angles, each of them 360 apart. */
const nearest=(v,last)=>{const wrap=u=>u.map((a,i)=>a-360*Math.round((a-last[i])/360)),far=u=>u.reduce((n,a,i)=>n+Math.abs(a-last[i]),0);
 const one=wrap(v),two=wrap([v[0]+180,180-v[1],v[2]+180]);return far(two)<far(one)?two:one};
/** Between two keys the game moves each angle by itself. Where that is far from the straight turn between them, as
 * near a quarter turn of the middle angle, keys along the straight turn are put in. */
const RAD=Math.PI/180,prod=(a,b)=>a.map(r=>[0,1,2].map(j=>r[0]*b[0][j]+r[1]*b[1][j]+r[2]*b[2][j])),flip=a=>[0,1,2].map(i=>a.map(r=>r[i]));
const mat=([x,y,z])=>{const[a,b,c,d,e,f]=[x,x,y,y,z,z].map((v,i)=>(i%2?Math.sin:Math.cos)(v*RAD));return prod(prod([[e,-f,0],[f,e,0],[0,0,1]],[[c,0,d],[0,1,0],[-d,0,c]]),[[1,0,0],[0,a,-b],[0,b,a]])};
const euler=R=>[Math.atan2(R[2][1],R[2][2])/RAD,Math.asin(Math.max(-1,Math.min(1,-R[2][0])))/RAD,Math.atan2(R[1][0],R[0][0])/RAD];
const turned=(A,B)=>Math.acos(Math.max(-1,Math.min(1,(prod(flip(A),B).reduce((n,r,i)=>n+r[i],0)-1)/2)));
const quat=R=>{const t=R[0][0]+R[1][1]+R[2][2];if(t>0){const s=2*Math.sqrt(1+t);return[s/4,(R[2][1]-R[1][2])/s,(R[0][2]-R[2][0])/s,(R[1][0]-R[0][1])/s]}
 const i=R[0][0]>R[1][1]&&R[0][0]>R[2][2]?0:R[1][1]>R[2][2]?1:2,j=(i+1)%3,k=(i+2)%3,s=2*Math.sqrt(1+R[i][i]-R[j][j]-R[k][k]),q=[(R[k][j]-R[j][k])/s,0,0,0];
 q[1+i]=s/4;q[1+j]=(R[j][i]+R[i][j])/s;q[1+k]=(R[k][i]+R[i][k])/s;return q};
/** The turn a share k of the straight way from A to B. */
function between_turns(A,B,k){const a=quat(A);let b=quat(B),c=a.reduce((n,v,i)=>n+v*b[i],0);if(c<0){b=b.map(v=>-v);c=-c}
 const t=Math.acos(Math.min(1,c));if(t<1e-4)return B;const[w,x,y,z]=a.map((v,i)=>(v*Math.sin(t*(1-k))+b[i]*Math.sin(t*k))/Math.sin(t));
 return[[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]]}
/** The keys to write from the last one, `from` at t0, to `to` at t1: more than `to` alone only where needed. */
function path(from,to,t0,t1){const A=mat(from),B=mat(to),off=turned(mat(from.map((v,i)=>(v+to[i])/2)),between_turns(A,B,.5));
 if(off<4*RAD)return[[t1,to]];let last=from;return list(8,i=>{const k=(i+1)/8;last=i==7?nearest(euler(B),last):nearest(euler(between_turns(A,B,k)),last);return[t0+(t1-t0)*k,last]})}
/** Bones, the turn between two frames from which they are held back, and how far they then go in one, in degrees. */
const MOST=[[/^(arm|forearm|hand)_/,70,55],[/^tail_/,100,60]];
/** frames: [time, description, yaw of the whole figure in degrees]. */
function keys(m,frames,length,loop){const k={};let prev={};
 // where her arms or a tail are asked to flip over at once, they take the frames they need
 const eased=(b,last,v)=>{const[,limit,step]=MOST.find(([re])=>re.test(b))??[];if(!limit)return v;const A=mat(last),B=mat(v),t=turned(A,B);
  return t<limit*RAD?v:nearest(euler(between_turns(A,B,step*RAD/t)),last)};
 for(const[t,d,yaw,sizes]of frames){const P=pose(m,d);if(yaw!==undefined)P.root={r:[0,yaw,0]};for(const[b,s]of Object.entries(sizes??{}))(P[b]??={}).s=s;for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){const last=prev[b+c];
   const to=(k[b]??={})[c]??=[],steps=c=='r'&&last&&b!='root'?path(last,eased(b,last,nearest(v,last)),to.at(-1)[0],t):[[t,v]];
   for(const[at_,w]of steps){prev[b+c]=w;to.push([+at_.toFixed(4),c=='s'?+w.toFixed(3):w.map(x=>+x.toFixed(2))])}}}
 // Keep neutral rotations for blends. Thin the stance more closely than the coat.
 for(const[b,ch]of Object.entries(k)){for(const c of Object.keys(ch))if(c=='s'&&ch[c].every(([,v])=>v==1))delete ch[c];else ch[c]=thin(ch[c],c=='s'?.01:/^(leg|shin|hips)/.test(b)?.045:.15);if(!Object.keys(ch).length)delete k[b]}
 return{length,loop,keys:k}}
/** Her tails have weight: each segment only chases where it is sent, the tips latest. A loop is run through first so
 * that it closes on itself; a single move ends exactly where it was asked to. */
const heavy=(want,loop,hz)=>{
 const lag=i=>1-(.5+i*.055)**(20/hz);
 const chase=(a,b)=>({face:b.face,right:b.right.map((v,i)=>between(a.right[i],v,lag(i))),left:b.left.map((v,i)=>between(a.left[i],v,lag(i)))});
 let now=want[0];if(loop)for(let r=0;r<3;r++)for(const t of want.slice(0,-1))now=chase(now,t);
 const n=want.length-1;return want.map((t,i)=>{if(i||loop)now=chase(now,t);const home=loop?0:ramp(i,n-.35*hz,n);return home?between(now,t,home):now})};
const sampled=(m,len,loop,fn,still=false,hz=20)=>{const n=4*Math.round(len*hz/4),all=list(n+1,i=>[len*i/n,...[fn(len*i/n)].flat()]),tails=still?all.map(f=>f[1].tails):heavy(all.map(f=>f[1].tails),loop=='loop',hz);
 return keys(m,all.map(([t,d,...rest],i)=>[t,{...d,tails:tails[i]},...rest]),len,loop)};
function gait(m,[len,reach,fn],stage){
 const clip=sampled(m,len,'loop',t=>{
  // Enter mid-step so the four-tick blend never straightens two grounded legs.
  const p=(t/len+.25)%1,ago=dt=>fn((p+1-dt/len)%1,reach),d=fn(p,reach);
  const chest=ago(.055),guard=ago(.095),trail=ago(.14);
  const shift=S(p*TAU),weight=[.5,.35,.45,.3][stage]*shift;
  d.hips[0]+=weight;
  d.waist=ago(.03).waist;d.chest=chest.chest;d.head=guard.head;
  if(stage===2)guard.hands.left=d.hands.left;
  d.scythe=guard.scythe;d.hands=guard.hands;d.cloth=trail.cloth;
  if(stage===0&&d.hands.left.grip!==undefined)d.scythe.at[2]+=1.1*S(TAU*p-.8);
  return d},false,60);
 return{...clip,speed:+(4*reach/len/16).toFixed(2),steps:[len/4,3*len/4]}}

/** Keep the tails reaching through the tell. Launch at .55, full reach at .65,
 * brake at .85. After the catch she still has to fence her way back to guard. */
function dash(m,s){
 const stand=IDLE[s](0),[ready,glide,stop]=DASH[s].map(d=>({...stand,...d}));
 const body=[[0,stand],[.32,ready],[.55,ready],[.65,glide],[.85,glide],[.98,stop],[1.08,stop],[1.4,stand]];
 const flying=stream(0,.05),settle=hang(STILL);
 const hair=[[0,stand.tails],[.28,AIM],[.62,AIM],[.8,flying.tails],[.95,flying.tails],[1.15,settle.tails],[1.4,stand.tails]];
 const coat=[[0,stand.cloth],[.55,stand.cloth],[.7,flying.cloth],[.85,flying.cloth],[1.08,settle.cloth],[1.4,stand.cloth]];
 return sampled(m,1.4,'hold',t=>{
  const d=phrase(body,t,.65*(1-ramp(t,.36,.55)+ramp(t,.85,1)));
  if(s>=1){
   // The free arm has its own arc past the body while the blade is going out.
   d.hands.left=between(...at([[0,stand.hands.left],[.34,ready.hands.left],[.51,ready.hands.left],[.68,glide.hands.left],
    [.85,glide.hands.left],[1,stop.hands.left],[1.08,stop.hands.left],[1.4,stand.hands.left]],t))}
  if(s===0){
   const off={at:[-10,25,-7],pole:[-1,-.4,.7],open:.45,grip:7};
   const free=stand.hands.left;
   const h=between(...at([[0,free],[.19,off],[1.21,off],[1.4,free]],t));
   h.hold=ramp(t,.19,.39)*(1-ramp(t,1.01,1.21));d.hands.left=h}
  if(s===1){
   // The duelist wheels the shaft outside her right arm.
   const side={at:[11,26,-1],up:[.6,1,0],blade:[1,-.3,0]};
   d.scythe=between(...at([[0,stand.scythe],[.17,side],[.36,ready.scythe],[.55,ready.scythe],
    [.65,glide.scythe],[.85,glide.scythe],[1,stop.scythe],[1.06,stop.scythe],[1.24,side],[1.4,stand.scythe]],t))}
  for(const side of ['right','left']){
   const back=side===(s>=2?'left':'right'),foot=p=>p.feet[side];
   d.feet[side]=t<.55?stride(t,foot(stand),foot(ready),back?.04:.2,back?.2:.36,back?3:2):
    t<.85?stride(t,foot(ready),foot(glide),.55,.69,2):
    t<1?stride(t,foot(glide),foot(stop),.85,.98,2):
    stride(t,foot(stop),foot(stand),back?1.19:1.01,back?1.39:1.19,3)}
  return {...d,tails:between(...at(hair,t)),cloth:between(...at(coat,t))}
 },false,60)}

/** Between two turns told in angles: how far the middle of their numbers is from the short way, and that way. */
export const turning=(a,b)=>{const A=mat(a),B=mat(b);return{off:turned(mat(a.map((v,i)=>(v+b[i])/2)),between_turns(A,B,.5))/RAD,way:k=>euler(between_turns(A,B,k))}};
/** Bring the left point to the axis before turning. The other foot stays put in
 * world space through the wind-up, then lifts clear of the cut. */
function turn(m,s){
 const stand=IDLE[s](0),y=stand.hips[1];
 const wound=over(stand,{hipsR:add(stand.hipsR,[0,-22,0]),chest:add(stand.chest,[-5,-10,3]),
  head:add(stand.head,[3,36,0]),hips:[stand.hips[0],y-1.6,stand.hips[2]]});
 const round=over(stand,{scythe:{...stand.scythe,at:add(stand.scythe.at,s==3?[0,1,0]:[1,4.5,0])},
  hands:s===0?stand.hands:{...stand.hands,left:{...stand.hands.left,at:add(stand.hands.left.at,[-.5,6,-3])}},
  hips:[0,y-.8,0],hipsR:[stand.hipsR[0],14,0],chest:add(stand.chest,[3,12,-5])});
 if(s===0){
  wound.scythe=short([10,27,-1],[.42,.88,.23],[1,-.3,0],6);wound.hands={...stand.hands,right:{...stand.hands.right,grip:6}};
  round.scythe=short([11,26,-6],[.82,.36,-.45],[.5,-.3,.8],4);round.hands={...stand.hands,right:{...stand.hands.right,grip:4}}}
 const body=[[0,stand],[.28,wound],[.45,wound],[.62,round],[.76,round],[1.2,stand]];
 const hair=[[0,stand.tails],[.28,SWEEP],[.5,SWEEP],[.72,FLUNG.tails],[.92,FLUNG.tails],[1.2,stand.tails]];
 const coat=[[0,stand.cloth],[.45,stand.cloth],[.62,FLUNG.cloth],[.82,FLUNG.cloth],[1.2,stand.cloth]];
 return sampled(m,1.2,'hold',t=>{
  const d=phrase(body,t,.65),yaw=-24*ramp(t,0,.32)+384*ramp(t,.45,.95);
  if(s===0&&t>.82){
   const high=phrase([[.82,round],[1.02,wound],[1.2,stand]],t,0);
   d.scythe=high.scythe;d.hands=high.hands}
  // Nothing of her stands on the ground in the last stage: the air turns her.
  if(s===3)return[{...d,feet:stand.feet,tails:between(...at(hair,t)),cloth:between(...at(coat,t))},yaw];
  const {right,left}=stand.feet,axis={at:[0,0,0],pole:[-.4,0,-1]};
  const raised={at:[8.5,6,4],pole:[.6,.6,-.7]};
  // Convert the two plants back into the turning frame.
  const local=f=>({...f,at:rot_([0,-yaw,0],f.at)});
  d.feet.left=local(t<.5?stride(t,left,axis,.02,.25,3):stride(t,axis,left,.97,1.2,3));
  d.feet.right=t<.5?stride(t,local(right),raised,.26,.49,1):stride(t,raised,local(right),.8,.97,1);
  return [{...d,tails:between(...at(hair,t)),cloth:between(...at(coat,t))},yaw]
 },false,60)}

// The same orientation can differ by a full turn in a linear blend. Use the
// neighbour's branch of the Euler angles across the entire track.
export function align(clip,index,other,ref){
 for(const [bone,{r}] of Object.entries(clip.keys)){
  const target=other.keys[bone]?.r?.at(ref)[1];
  if(!r||!target)continue;
  const from=r.at(index)[1],to=nearest(from,target);
  const sign=Math.round(Math.abs(to[0]-from[0])/180)%2?-1:1;
  for(const key of r)key[1]=key[1].map((v,i)=>+(to[i]+(v-from[i])*(i===1?sign:1)).toFixed(2))}}

export const STAGES=[0,1,2,3];
export function anims(m){m.anims={};const IDLE_LENGTH=[5,6,4,2.8];
 for(const s of STAGES){making(s);m.anims['idle_'+s]=sampled(m,IDLE_LENGTH[s],'loop',t=>IDLE[s]((t/IDLE_LENGTH[s])%1),true);
  m.anims['walk_'+s]=gait(m,WALK[s],s);m.anims['run_'+s]=gait(m,RUN[s],s);m.anims['dash_'+s]=dash(m,s);m.anims['turn_'+s]=turn(m,s)}}
/** Where each key pose fails to be what was asked: hands off the shaft, and how deep anything goes into the ground. */
export function check(m,name,n=12){const A=m.anims[name],stage=+name.at(-1),b=x=>m.bones.find(q=>q.name==x),spot=x=>{const M=m.matrix(b(x)),p=b(x).pivot;return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 let low=0,who='';for(let i=0;i<=n;i++){m.stage=stage;m.pose=m.sample(name,A.length*i/n);for(const q of m.quads())for(const p of q.p)if(p[1]<low){low=p[1];who=q.b}m.pose=null}
 return{low:+low.toFixed(1),who}}
/** Debug: how far a gripping hand is from its place on the shaft. */
export function gripError(m,d){const P=pose(m,d),b=x=>m.bones.find(q=>q.name==x),out={};m.pose=P;const spot=(x,p)=>{const M=m.matrix(b(x));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 for(const s of['right','left']){const h=d.hands[s];const g=spot('grip_'+s,b('grip_'+s).pivot);
  if(h.grip!==undefined){const want=add(d.scythe.at,mul(unit(d.scythe.up),h.grip));out[s]=+len(sub(g,want)).toFixed(1)}else out[s+'_free']=+len(sub(spot('hand_'+s,b('hand_'+s).pivot),h.at)).toFixed(1)}
 m.pose=null;return out}
export{pose,shell,glide,IDLE,WALK,RUN,DASH,AIM,SWEEP,FLUNG,euler,STILL,hang,stream,wave,at,between,sampled,add,sub,mul,unit,ease,short};

// ---------------------------------------------------------------- keeping her out of herself and the floor
const bones_=(m,names)=>m.bones.filter(b=>names.test(b.name));
/** Corners of every face of some bones in the current pose. */
function corners(m,list){const sub=Object.create(m);sub.bones=list;sub.matrix=b=>m.matrix(b);return sub.quads().flatMap(q=>q.p)}
/** The lowest point of her legs and what has grown on them. */
export function lowest(m,stage=3){m.stage=stage;return Math.min(0,...corners(m,m.bones.filter(b=>/^(s\d+_)?(leg|shin)_/.test(b.name))).map(p=>p[1]))}
const rot_=([x,y,z],v)=>{const R=Math.PI/180;let[a,b,c]=v;[b,c]=[b*Math.cos(x*R)-c*Math.sin(x*R),b*Math.sin(x*R)+c*Math.cos(x*R)];[a,c]=[a*Math.cos(y*R)+c*Math.sin(y*R),-a*Math.sin(y*R)+c*Math.cos(y*R)];return[a*Math.cos(z*R)-b*Math.sin(z*R),a*Math.sin(z*R)+b*Math.cos(z*R),c]};
/** The share, 0 to 100, of one hand's and wrist's corners that sit inside her trunk, legs or skirt. */
export function clipping(m,side,stage=3){m.stage=stage;
 const hand=corners(m,m.bones.filter(b=>new RegExp(`^(s\\d+_)?(hand|f1|f2|thumb)_${side}$`).test(b.name)&&shown(b.name,stage)));
 const boxes=[];for(const b of bones_(m,/^(s\d+_)?(hips|waist|chest|leg_(right|left)|shin_(right|left)|(shroud|rag|front)_(right|left)_\d)$/).filter(b=>shown(b.name,stage))){const M=m.matrix(b);
  // the columns of the bone's turn, to bring a point back into the bone's own space
  const o=[M[3],M[7],M[11]],col=j=>[M[j],M[4+j],M[8+j]];for(const c of b.cubes)boxes.push({o,col:[col(0),col(1),col(2)],c,skirt:/^(shroud|rag|front)/.test(b.name)})}
 let n=0;for(const p of hand){const d=sub(p,[0,0,0]);if(boxes.some(({o,col,c,skirt})=>{let q=sub(d,o);q=col.map(k=>dot(k,q));
   if(c.rotation.some(Boolean)){const inv=rot_([-c.rotation[0],0,0],rot_([0,-c.rotation[1],0],rot_([0,0,-c.rotation[2]],sub(q,c.pivot))));q=add(inv,c.pivot)}
   const grow=skirt?.5:-.1;return q.every((v,i)=>v>c.from[i]-grow&&v<c.from[i]+c.size[i]+grow)}))n++}
 return 100*n/(hand.length||1)}
