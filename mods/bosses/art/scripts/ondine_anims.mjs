// How Ondine moves (issue 165). She is modelled as she hovers, so `hover` starts from the model at rest.
// idle and walk stand her on the points of her feet; hover and fly are the air; takeoff and land join the two.
// Her flight is slow and dreamy. The tail behind her never is: it looks elsewhere, tastes the air, snaps and swallows.
// spawn, hurt, weak, phase and death are the names the mod asks for. Attacks are not here: they come with the fight.
import{LEAN,SLUMP}from'./ondine.mjs';
import{ease,track,tremble}from'../../../mob-affixes/art/scripts/boss_kit.mjs';

const TAU=2*Math.PI,DEG=180/Math.PI,sin=(x,lag=0)=>Math.sin(TAU*(x-lag)),fix=v=>+v.toFixed(3);
const SIDES=[[1,'right'],[-1,'left']];
/** A pose: bone -> {r, p, s}. */
const add=(P,bone,c,v)=>{const b=P[bone]??={};if(c=='s')b.s=(b.s??1)*v;else b[c]=(b[c]??[0,0,0]).map((x,i)=>x+v[i])};
const r=(P,b,x,y=0,z=0)=>add(P,b,'r',[x,y,z]),p=(P,b,x,y,z)=>add(P,b,'p',[x,y,z]);
const mix=(A,B,u)=>{const o={};for(const b of new Set([...Object.keys(A),...Object.keys(B)])){o[b]={};for(const c of['r','p','s']){const x=A[b]?.[c],y=B[b]?.[c];if(x===undefined&&y===undefined)continue;
 const n=c=='s'?1:[0,0,0],v=x??n,w=y??n;o[b][c]=c=='s'?v+(w-v)*u:v.map((q,i)=>q+(w[i]-q)*u)}}return o};

/** The three pairs of wings, each beating a little after the one in front of it, the tips after the roots.
 * x: place in the beat. open: how far the tips sweep back and forth, lift: up and down, both in degrees.
 * fold: swept back for standing, raise: tips up or down. */
function wings(P,x,{open=14,lift=5,fold=0,raise=0}={}){
 for(const[s,side]of SIDES)for(const[kind,lag,k,f]of[['fore',0,1,1],['hind',.2,.8,.7],['veil',.36,.6,.5]]){
  r(P,`wing_${kind}_${side}`,0,-s*(open*k*sin(x,lag)+fold*f),s*(lift*k*sin(x,lag+.12)+raise*f));
  r(P,`wing_${kind}_tip_${side}`,0,-s*(open*.85*k*sin(x,lag+.17)+fold*.4*f),s*lift*.6*k*sin(x,lag+.3))}}
/** Hair, antennae and the strips of the gown, moved by the air. trail: how far they stream behind her. */
function drift(P,x,{trail=0,amp=1}={}){
 r(P,'mane',-trail*.5+2*amp*sin(x,.3),0,1.5*amp*sin(x,.55));
 for(const[s,side]of SIDES){r(P,'antenna_'+side,-trail*.3+5*sin(x*2,.1*s),0,s*4*sin(x*2,.35));r(P,'shroud_'+side,-trail+2*amp*sin(x*2,.2),0,s*(3*amp*sin(x,.1*s)+2))}
 r(P,'shroud_front',-trail*.25+4*amp*sin(x,.15));r(P,'shroud_front2',-trail*.3+7*amp*sin(x,.38));r(P,'shroud_back',-trail-5*amp*sin(x,.25))}
/** The tail: a slow wave along it, and a head that does as it likes. t: seconds into a loop of len. */
function tail(P,m,t,len,{sway=1,gaze=1}={}){const x=t/len;
 for(let i=1;i<=7;i++)r(P,'tail'+i,2.6*sway*sin(x,i*.11),0,3.4*sway*sin(x,i*.13+.25));
 // to one side, long; then quickly across; then back to where she faces
 const g=track([0,0],[.16*len,1],[.46*len,1.08],[.54*len,-.85],[.8*len,-.75],[len,0])(t)*gaze,L=m.gaze;
 r(P,'tail_head',...L.map(v=>v*g));
 // it mouths at nothing, then snaps shut
 const j=track([0,0],[.1*len,0],[.22*len,13],[.27*len,-4],[.34*len,0],[.55*len,0],[.68*len,20],[.71*len,-12],[.8*len,0],[len,0])(t)*gaze;
 r(P,'jaw_up',j);r(P,'jaw_down',-j);r(P,'jaw_right',0,0,-j);r(P,'jaw_left',0,0,j);
 // and swallows: a lump from the head down to her back
 for(let i=1;i<=7;i++){const at=(.72*len)+(7-i)*.07,k=(t-at+len)%len;add(P,`tail${i}_swell`,'s',1+(k<.3?.2*Math.sin(k/.3*Math.PI):0)*gaze)}}

/** Hip, knee and point of each leg at rest, seen from her side. */
function legs(m){m.pose=null;const Q=m.quads(),at=n=>{const b=m.bones.find(b=>b.name==n),M=m.matrix(b),v=b.pivot;return[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3])};
 return Object.fromEntries(SIDES.map(([,side])=>{const V=Q.filter(q=>q.b==`leg_${side}_foot`).flatMap(q=>q.p),low=Math.min(...V.map(v=>v[1])),tip=V.filter(v=>v[1]<low+.6),P=[0,1,2].map(i=>tip.reduce((n,v)=>n+v[i],0)/tip.length);P[1]=low;
  return[side,{H:m.bones.find(b=>b.name=='leg_'+side).pivot,K:at(`leg_${side}_lower`),Hr:at('leg_'+side),P}]}))}
/** Turns hip and knee so that the point of the foot comes to (y, z), with the body where the pose has it. */
function plant(m,P,L,side,y,z){const g=L[side],body=m.bones.find(b=>b.name=='body'),lean=P.body?.r?.[0]??0;
 m.pose={body:P.body??{}};const M=m.matrix(body),H=[0,1,2].map(i=>M[i*4]*g.H[0]+M[i*4+1]*g.H[1]+M[i*4+2]*g.H[2]+M[i*4+3]);m.pose=null;
 const thigh=[g.K[1]-g.Hr[1],g.K[2]-g.Hr[2]],shank=[g.P[1]-g.K[1],g.P[2]-g.K[2]],a=Math.hypot(...thigh),b=Math.hypot(...shank),d=[y-H[1],z-H[2]],
  D=Math.max(Math.abs(a-b)+1,Math.min(a+b-.05,Math.hypot(...d))),phi=v=>Math.atan2(v[1],v[0]),wrap=v=>Math.atan2(Math.sin(v),Math.cos(v));
 // the knee leads, towards -Z: the thigh turns ahead of the line from hip to point
 const th=phi(d)+Math.acos(Math.max(-1,Math.min(1,(a*a+D*D-b*b)/(2*a*D)))),K=[H[1]+a*Math.cos(th),H[2]+a*Math.sin(th)],sh=Math.atan2(z-K[1],y-K[0]),
  hip=wrap(th-phi(thigh))*DEG,knee=wrap(sh-phi(shank))*DEG-hip;
 P['leg_'+side]={r:[hip-lean,0,0]};P[`leg_${side}_lower`]={r:[knee,0,0]};P[`leg_${side}_foot`]={r:[0,0,0]}}

/** How far the body comes down from the hover so that she stands. */
const DOWN=-10;

function idle(m,L,t){const len=4.8,x=t/len,P={};
 p(P,'body',0,DOWN+.7*sin(x*2),0);r(P,'body',0,0,1.2*sin(x));r(P,'chest',1.2*sin(x*2,.2),2*sin(x,.1));
 r(P,'neck',1.5*sin(x*2,.35));r(P,'head',...[0,1,2].map(i=>[3,9,5][i]*track([0,0],[1.2,1],[2.9,.8],[3.7,-.5],[len,0])(t)));
 for(const[s,side]of SIDES){r(P,'arm_'+side,1.5*sin(x*2,s*.1),0,s*1.5*sin(x*2,.3));r(P,'forearm_'+side,2.5*sin(x*2,.2+s*.1));r(P,'hand_'+side,4*sin(x*2,.4),s*5*sin(x,.3))}
 wings(P,x*2,{open:6,lift:2,fold:30,raise:-5});drift(P,x,{amp:.6});tail(P,m,t,len);
 plant(m,P,L,'right',0,1);plant(m,P,L,'left',0,-5);return P}

const WALK=1.6,STRIDE=13,STANCE=.62;
function walk(m,L,t){const x=t/WALK,P={};
 // high on the planted point, soft as the weight changes over
 p(P,'body',0,DOWN+.4+1.1*sin(x*2,.06),0);r(P,'body',-3,3*sin(x,.25),2*sin(x,.06));r(P,'chest',0,-4*sin(x,.25),-1.5*sin(x,.06));
 r(P,'head',3+1.5*sin(x*2,.3),0,2*sin(x,.3));
 for(const[s,side]of SIDES){const u=(x+(s>0?0:.5))%1,z=u<STANCE?-STRIDE+2*STRIDE*u/STANCE:STRIDE*Math.cos((u-STANCE)/(1-STANCE)*Math.PI),
   y=u<STANCE?0:9*Math.sin((u-STANCE)/(1-STANCE)*Math.PI);plant(m,P,L,side,y,z);
  r(P,'arm_'+side,3*s*sin(x,.05),0,s*(2+1.5*sin(x*2)));r(P,'forearm_'+side,3*sin(x,.2+s*.25));r(P,'hand_'+side,5*sin(x,.3))}
 wings(P,x,{open:7,lift:3,fold:34,raise:-4});drift(P,x,{trail:7,amp:.7});r(P,'shroud_front',9+5*Math.abs(sin(x,.1)));
 tail(P,m,t,WALK,{sway:1.2,gaze:0});
 // the maw casts from side to side as it follows her
 r(P,'tail_head',...m.gaze.map(v=>v*.45*sin(x,.2)));const j=7+7*sin(x*2,.1);r(P,'jaw_up',j);r(P,'jaw_down',-j);r(P,'jaw_right',0,0,-j);r(P,'jaw_left',0,0,j);return P}

const HOVER=3.2;
function hover(m,L,t){const x=t/HOVER,P={};
 // two beats to the loop; the body rises just after each
 wings(P,x*2,{open:19,lift:7});p(P,'body',0,2.2*sin(x*2,.3),0);r(P,'body',1.5*sin(x,.1),0,1.5*sin(x,.3));r(P,'chest',2*sin(x*2,.4));
 r(P,'neck',-1.5*sin(x*2,.5));r(P,'head',...[2,8,5].map(v=>v*sin(x,.1)));
 for(const[s,side]of SIDES){r(P,'arm_'+side,2*sin(x*2,.35),0,s*(2+3*sin(x*2,.45)));r(P,'forearm_'+side,4*sin(x*2,.55));r(P,'hand_'+side,6*sin(x*2,.65),s*6*sin(x,.5));
  r(P,'leg_'+side,3*sin(x*2,.45+s*.07));r(P,`leg_${side}_lower`,-4*sin(x*2,.55+s*.07));r(P,`leg_${side}_foot`,4*sin(x*2,.65))}
 drift(P,x);tail(P,m,t,HOVER);return P}

const FLY=2.4;
function fly(m,L,t){const x=t/FLY,P={};
 // she lies forward into the air, and lets everything else follow
 wings(P,x*2,{open:30,lift:13,fold:8,raise:4});r(P,'body',-LEAN+3*sin(x*2,.3));p(P,'body',0,3.2*sin(x*2,.32),0);r(P,'chest',-3+2*sin(x*2,.45));
 r(P,'neck',11);r(P,'head',15-2*sin(x*2,.5),0,3*sin(x,.2));
 for(const[s,side]of SIDES){r(P,'leg_'+side,(s>0?-8:-24)+4*sin(x*2,.5+s*.08));r(P,`leg_${side}_lower`,(s>0?-14:10)+6*sin(x*2,.65+s*.08));r(P,`leg_${side}_foot`,-14+5*sin(x*2,.8));
  r(P,'arm_'+side,(s>0?-22:-34)+4*sin(x*2,.5),0,s*(9+3*sin(x*2,.6)));r(P,'hand_'+side,-8+6*sin(x*2,.75))}
 r(P,'forearm_right',-12+4*sin(x*2,.6));r(P,'forearm_left',-92+5*sin(x*2,.6));
 drift(P,x,{trail:24,amp:1.4});r(P,'shroud_front',-8);
 // the tail streams out behind to balance her, and its head rides above, watching the way
 m.trail.forEach((v,i)=>r(P,i<7?'tail'+(i+1):'tail_head',...v));
 tail(P,m,t,FLY,{sway:1.2,gaze:.7});
 // the wave runs down it from her back to the maw, which casts about over her shoulder and under
 for(let i=1;i<=7;i++)r(P,'tail'+i,7*sin(x,i*.14),0,6*sin(x,i*.14+.25));r(P,'tail_head',10*sin(x,.2),24*sin(x,.55));return P}

const UP=1.2;
/** Off the ground: she sinks with her wings raised, beats once, hangs, and the points leave the floor. */
function takeoff(m,L,t){
 const crouch=t=>{const P=idle(m,L,0),u=ease(Math.min(1,t/.4));p(P,'body',0,-6*u,0);r(P,'body',-6*u);r(P,'head',8*u);
  // wings out of their fold and high
  for(const[s,side]of SIDES){for(const[kind,f]of[['fore',1],['hind',.7],['veil',.5]])r(P,`wing_${kind}_${side}`,0,-s*(-22*u)*f,s*30*u*f);r(P,'arm_'+side,-10*u,0,s*14*u)}
  plant(m,P,L,'right',0,1);plant(m,P,L,'left',0,-5);return P};
 if(t<=.4)return crouch(t);
 const u=ease((t-.4)/(UP-.4)),P=mix(crouch(.4),hover(m,L,0),u),beat=Math.sin(Math.PI*Math.min(1,(t-.4)/.45));
 for(const[s,side]of SIDES){for(const[kind,f]of[['fore',1],['hind',.8],['veil',.6]])r(P,`wing_${kind}_${side}`,0,s*34*beat*f,-s*30*beat*f);
  r(P,'leg_'+side,-6*beat);r(P,`leg_${side}_lower`,-10*beat)}
 p(P,'body',0,3*Math.sin(Math.PI*u),0);r(P,'tail1',-7*beat);r(P,'mane',5*beat);r(P,'shroud_back',8*beat);return P}
/** Down again: braking with wide wings, the points touch first, the knees take the rest. */
function land(m,L,t){
 const touch=(t,sink)=>{const P=idle(m,L,0);p(P,'body',0,-5*sink,0);r(P,'body',-5*sink);r(P,'head',8*sink);plant(m,P,L,'right',0,1);plant(m,P,L,'left',0,-5);return P};
 const brake=(P,k)=>{for(const[s,side]of SIDES){for(const[kind,f]of[['fore',1],['hind',.8],['veil',.6]])r(P,`wing_${kind}_${side}`,0,s*20*f*k,s*24*f*k);r(P,'arm_'+side,-8*k,0,s*20*k);
   r(P,'shroud_'+side,0,0,s*16*k)}r(P,'shroud_back',-10*k);r(P,'mane',-8*k);r(P,'tail1',8*k);return P};
 if(t<=.65){const u=ease(t/.65),P=mix(hover(m,L,0),touch(t,0),u);return brake(P,Math.sin(Math.PI*u*.8))}
 const k=t<.85?ease((t-.65)/.2):1-ease((t-.85)/(UP-.85));return brake(touch(t,k),Math.sin(Math.PI*.8)*Math.max(0,1-(t-.65)/.4))}

// ---- what happens to her

/** From one pose to the next through [seconds, pose] points, easing in and out of each. */
const through=(t,...ks)=>{const i=ks.findIndex(k=>k[0]>t);if(i<0)return ks.at(-1)[1];if(!i)return ks[0][1];const[a,A]=ks[i-1],[b,B]=ks[i];return mix(A,B,ease((t-a)/(b-a)))};
const copy=P=>mix(P,{},0),jaws=(P,a)=>{r(P,'jaw_up',a);r(P,'jaw_down',-a);r(P,'jaw_right',0,0,-a);r(P,'jaw_left',0,0,a)};

/** Everything flung open: wings spread high and wide, arms out, head back, the maw gaping. */
function flare(m,L){const P=hover(m,L,0);
 for(const[s,side]of SIDES){for(const[kind,f]of[['fore',1],['hind',.8],['veil',.7]]){r(P,`wing_${kind}_${side}`,0,s*14*f,s*24*f);r(P,`wing_${kind}_tip_${side}`,0,s*10,s*6);add(P,`wing_${kind}_${side}`,'s',1+.12*f)}
  r(P,'arm_'+side,-8,0,s*34);r(P,'hand_'+side,-20,0,s*12);r(P,'antenna_'+side,-18,0,s*10);r(P,'shroud_'+side,-14,0,s*24);r(P,'leg_'+side,-8);r(P,`leg_${side}_lower`,-14)}
 r(P,'forearm_left',-80);p(P,'body',0,5,0);r(P,'body',8);r(P,'chest',6);r(P,'neck',6);r(P,'head',12,-8,-5);r(P,'mane',-16);r(P,'shroud_back',-26);r(P,'shroud_front',16);
 r(P,'tail1',-6,0,10);r(P,'tail2',-8,0,6);r(P,'tail4',5);r(P,'tail_head',-14);jaws(P,30);return P}

/** Her cocoon pose, but with the tail small at her back instead of wound round: opening from there never takes it
 * through her. */
function shut(m,size){const P=copy(m.sample('pose_shroud',1));for(const b of Object.keys(P))if(b.startsWith('tail'))delete P[b];P.tail1={s:size};return P}
/** She is there as a closed cocoon that sinks and stirs, bursts it, and comes down onto her points. */
const SPAWN=2.5;
function spawn(m,L,t){
 const closed=mix(hover(m,L,0),shut(m,.3),1),open=flare(m,L),stand=idle(m,L,0);
 const P=copy(through(t,[0,closed],[1.15,closed],[1.45,open],[1.75,open],[SPAWN,stand]));
 p(P,'body',0,track([0,16],[1.15,4],[1.45,4],[1.75,3],[SPAWN,0])(t),0);
 // something moves inside before it opens
 const k=tremble(t,.45,1.15,9);for(const[s,side]of SIDES){r(P,'wing_fore_'+side,0,s*4*k,0);r(P,'wing_hind_'+side,0,-s*3*k,0)}r(P,'body',0,0,2*k);
 // the maw finds its bearings and tastes the air once the rest is still
 const j=track([1.7,0],[1.95,22],[2.05,-8],[2.25,0])(t);jaws(P,j);return P}

/** A flinch, played over whatever she is doing: only what the other animations can spare for a moment. */
function hurt(m,L,t){const k=track([0,0],[.1,1],[.2,.7],[.45,0])(t),P={};
 r(P,'chest',15*k,9*k,0);r(P,'neck',12*k);r(P,'head',11*k,4,-12*k);r(P,'mane',-10*k);for(const[s,side]of SIDES)r(P,'antenna_'+side,-18*k,0,s*9*k);
 r(P,'tongue_fine',-6*k);jaws(P,26*k);for(let i=1;i<=7;i++)add(P,`tail${i}_swell`,'s',1+.18*k);return P}

/** How far the body sinks to bring her to her knees. */
const KNEEL=-37;
/** Down: on her knees, bowed, wings spread on the floor behind her and the tail lying beside her. */
function slumped(m,L){const P={};
 p(P,'body',0,KNEEL,0);r(P,'body',-SLUMP,0,3);r(P,'chest',-12,4,0);r(P,'neck',-4);r(P,'head',0,5,11);
 for(const[s,side]of SIDES){plant(m,P,L,side,side=='left'?.3:.6,side=='left'?23:27);
  for(const[kind,droop,back,tip]of[['fore',33,44,8],['hind',0,52,0],['veil',5,48,0]]){r(P,`wing_${kind}_${side}`,0,-s*back,-s*droop);r(P,`wing_${kind}_tip_${side}`,0,s*8,-s*tip)}
  r(P,'antenna_'+side,-38,0,-s*24);
  // the long tails of the lower wings lie folded short, or they would stand in the floor
  add(P,'wing_hind_'+side,'s',.82);r(P,'shroud_'+side,-10,0,s*30);add(P,'shroud_'+side,'s',.5)}
 r(P,'arm_left',8,0,-14);r(P,'forearm_left',-108,0,20);r(P,'arm_right',14,0,8);r(P,'forearm_right',-12);r(P,'hand_left',-10);r(P,'hand_right',-25);
 r(P,'mane',14);r(P,'shroud_back',-66);add(P,'shroud_back','s',.55);r(P,'shroud_front',52);add(P,'shroud_front','s',.45);add(P,'shroud_front2','s',.6);
 m.slump.forEach((v,i)=>r(P,i<7?'tail'+(i+1):'tail_head',...v));jaws(P,-10);return P}

const WEAK=3.6;
function weak(m,L,t){const x=t/WEAK,P=slumped(m,L);
 // slow heavy breaths, a shudder in between, and a mouth that will not close
 const b=sin(x*2),k=tremble(t,2.3,2.9,8)*(t<2.9?1:0);
 r(P,'chest',2.5*b+2*k);r(P,'neck',1.5*sin(x*2,.15));r(P,'head',2*sin(x,.2),0,2*k);
 for(const[s,side]of SIDES){r(P,'wing_fore_'+side,0,0,s*(1.5*b+4*k));r(P,'wing_hind_'+side,0,s*2*b,0);r(P,'hand_'+side,3*k)}
 jaws(P,12+10*sin(x,.1));r(P,'tail_head',0,4*sin(x),0);for(let i=1;i<=7;i++)add(P,`tail${i}_swell`,'s',1+.1*Math.max(0,sin(x*2,i*.08)));return P}

/** A change of phase: she draws into herself, then throws everything open. */
const PHASE=1.5;
function phase(m,L,t){const rest=hover(m,L,0),inward=mix(rest,shut(m,.3),.42),open=flare(m,L);
 // the head stays where a head belongs
 delete inward.neck?.p;
 const P=copy(through(t,[0,rest],[.45,inward],[.55,inward],[.8,open],[1.1,open],[PHASE,rest]));
 const k=tremble(t,.8,1.15,10)*(t<1.15?1:0);r(P,'chest',2.5*k);r(P,'head',0,3*k,0);for(const[s,side]of SIDES)r(P,'wing_fore_'+side,0,s*3*k,0);
 for(let i=1;i<=7;i++){const q=t-.3-(7-i)*.08;add(P,`tail${i}_swell`,'s',1+(q>0&&q<.3?.45*Math.sin(q/.3*Math.PI):0))}return P}

/** At most 0.9 seconds: a jolt, then everything gives way at once. */
const DEATH=.9;
function death(m,L,t){const jolt=mix(idle(m,L,0),flare(m,L),.45),down=slumped(m,L);
 r(down,'body',-4,0,7);r(down,'chest',-8);r(down,'head',-10,0,8);jaws(down,30);
 const P=copy(through(t,[0,idle(m,L,0)],[.18,jolt],[DEATH,down]));
 // the tail thrashes once on its way to the floor
 const k=track([.2,0],[.4,1],[.6,-.4],[.75,0])(t);r(P,'tail3',-16*k,0,10*k);r(P,'tail5',-20*k);r(P,'tail_head',-24*k);return P}

function bake(m,L,len,loop,pose,hz=10){const N=Math.round(len*hz),keys={};
 const frames=[...Array(N+1)].map((_,i)=>{const t=fix(len*i/N);return[t,pose(m,L,loop=='loop'&&i==N?0:t)]});
 const bones=new Set(frames.flatMap(([,P])=>Object.keys(P)));
 for(const b of bones){if(!m.bones.some(q=>q.name==b))throw Error('no bone '+b);
  for(const c of['r','p','s']){const ks=frames.map(([t,P])=>[t,c=='s'?fix(P[b]?.s??1):(P[b]?.[c]??[0,0,0]).map(fix)]),rest=c=='s'?1:0;
   if(ks.some(([,v])=>[v].flat().some(q=>Math.abs(q-rest)>.004)))(keys[b]??={})[c]=ks}}
 return{length:len,loop,keys}}

export function animate(m){const L=legs(m);
 const a={idle:bake(m,L,4.8,'loop',idle),walk:bake(m,L,WALK,'loop',walk,20),hover:bake(m,L,HOVER,'loop',hover),fly:bake(m,L,FLY,'loop',fly),
  takeoff:bake(m,L,UP,'hold',takeoff,20),land:bake(m,L,UP,'hold',land,20)};
 a.walk.steps=[0,WALK/2];m.anims={...a,...m.anims};
 Object.assign(m.anims,{spawn:bake(m,L,SPAWN,'hold',spawn,20),hurt:bake(m,L,.45,'once',hurt,20),weak:bake(m,L,WEAK,'loop',weak),phase:bake(m,L,PHASE,'once',phase,20),death:bake(m,L,DEATH,'hold',death,20)});return m}
/** Blocks a second the moving animations are made for. */
export const SPEEDS={walk:+(2*STRIDE/(STANCE*WALK)/16).toFixed(2),fly:4.5};
