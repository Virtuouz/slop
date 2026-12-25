// Aveline's posing and animations. A pose is described by where the hips, spine and head turn, where the two points of
// her legs stand, where the scythe is and what the hands do; arms and legs are then solved to reach those places, and
// hair and coat are laid out as chains. Everything is made for each of her four stages: 0 is the knight, upright;
// 3 is bent and wild. 0 has no growth, N shows the bones growth_1* to growth_N*.
import{thin}from'../../../mob-affixes/art/scripts/boss_kit.mjs';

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
 return{P,set,aim,orient,reach,drape,at,bone,rotOf}}

const ease=k=>k*k*(3-2*k);
const seq=(p,n)=>[...Array(n)].map((_,i)=>p+'_'+(i+1));
const tail=s=>[...seq('tail_'+s,6),'tail_'+s+'_tip'];
const CHAINS={sr:['shroud_right',4],sl:['shroud_left',4],rr:['rag_right',3],rl:['rag_left',3],fr:['front_right',3],fl:['front_left',3]};
/** The wing is swept back, so that it frames her and does not hide her. */
const WING_BACK=[0,30,20];
/** Poses the whole body from a description. Angles of spine and head are plain bone rotations; a foot is the place of
 * the tip of a leg. */
function pose(m,d){const R=poser(m),{set,reach,drape,at,bone,aim,orient}=R;
 set('hips','p',d.hips);set('hips','r',d.hipsR);set('waist','r',d.waist);set('chest','r',d.chest);set('head','r',d.head);set('growth_3_wing','r',add(d.wing||[0,0,0],WING_BACK));
 for(const s of['right','left']){const f=d.feet[s];reach('leg_'+s,'shin_'+s,'tip_'+s,[f.at[0],f.at[1]+.5,f.at[2]],f.pole,-1)}
 const u=unit(d.scythe.up),Z=mul(perp(d.scythe.blade,u),-1),g=d.scythe.at;
 set('scythe','p',sub(g,bone('scythe').pivot));orient('scythe',[cross(u,Z),u,Z]);
 for(const s of['right','left']){const h=d.hands[s],sx=s=='right'?1:-1,pole=h.pole;
  if(h.grip!==undefined){const G=add(g,mul(u,h.grip));let fore=unit(sub(G,at('chest',bone('arm_'+s).pivot))),cols;
   for(let i=0;i<3;i++){cols=basis(perp(mul(fore,-1),u),u);const wrist=add(G,mul(cols[1],2.2));fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,wrist,pole,1)}
   orient('hand_'+s,cols);for(const n of['f1_','f2_','thumb_'])set(n+s,'r',[0,0,0])}
  else{const fore=reach('arm_'+s,'forearm_'+s,'hand_'+s,h.at,pole,1);aim('hand_'+s,h.dir||fore,pole);const k=h.open??.8;set('f1_'+s,'r',[0,0,sx*72*k]);set('f2_'+s,'r',[0,0,sx*52*k]);set('thumb_'+s,'r',[0,0,sx*55*k])}}
 for(const s of['right','left'])drape(tail(s),d.tails[s],d.tails.face,7.5);
 for(const[k,[n,c]]of Object.entries(CHAINS))drape(seq(n,c),d.cloth[k]);
 drape(['scythe_rag_fine'],d.cloth.flag,[0,0,1]);
 const out=m.pose;m.pose=null;return out}

const S=Math.sin,C_=Math.cos,TAU=Math.PI*2;
const list=(n,f)=>[...Array(n)].map((_,i)=>f(i));
// ---------------------------------------------------------------- coat and hair
/** Coat and hair hanging at rest; w(i) is a slow wave that runs down a chain. */
const hang=(w,a=1)=>({
 tails:{face:[0,.15,1],
  right:list(7,i=>[[.55,-.25,.75],[.22,-.95,.6],[.02+w(i,.05),-1,.4+w(i,.07,1.6)],[-.14+w(i,.09),-1,.25+w(i,.1,1.6)],[-.28+w(i,.14),-.95,.25+w(i,.12,1.6)],[-.45+w(i,.22),-.8,.3+w(i,.14,1.6)],[-.68+w(i,.3),-.5,.35+w(i,.18,1.6)]][i]),
  left:list(7,i=>[[-.6,-.2,.75],[-.42,-.9,.5],[-.34+w(i,.06,2),-1,.45+w(i,.07,4)],[-.45+w(i,.1,2),-1,.45+w(i,.1,4)],[-.65+w(i,.15,2),-.8,.5+w(i,.12,4)],[-.88+w(i,.22,2),-.55,.55+w(i,.14,4)],[-1+w(i,.3,2),-.15+w(i,.15),.6]][i])},
 cloth:{sr:list(4,i=>[.1+i*.03+w(i,.05),-1,.14+i*.07+w(i,.07)*a]),sl:list(4,i=>[-.14-i*.05+w(i,.06,1),-1,.16+i*.08+w(i,.08,1)]),
  rr:list(3,i=>[.2+i*.04+w(i,.06),-1,w(i,.07)]),rl:list(3,i=>[-.26-i*.07+w(i,.07,2),-1,.05+w(i,.08,2)]),
  fr:list(3,i=>[.14+i*.04+w(i,.04),-1,-.14+i*.05+w(i,.05)]),fl:list(3,i=>[-.18-i*.05+w(i,.04,1),-1,-.12+i*.05+w(i,.05,1)]),flag:[[w(0,.12),-1,.25]]}});
const STILL=()=>0;
/** A wave down the chains that repeats with the loop: k times in one turn of p. */
const wave=(p,k,amp=1)=>(i,size=1,o=0)=>Math.sin(p*TAU*k-i*.85+o)*size*amp;
/** Coat and hair streaming behind her; lift raises the hair, s is the phase of the flutter. */
const stream=(p,lift=0,k=1)=>{const a=p*TAU*2,f=i=>[.12*S(a-i),.16*S(a-i*.9)];
 const tail=sx=>list(7,i=>[sx*[.55,.4,.3,.25,.2,.2,.2][i]+f(i)[0],[-.2,-.4,-.3,-.25,-.3,-.35,-.4][i]+Math.min(0,lift)*.7+f(i)[1],1]);
 const cloth=(sx,n,z=0)=>list(n,i=>[sx*.2,-.85+i*.18*k,.55+z+i*.12+.1*S(a-i)]);
 return{tails:{face:[0,1,.2],right:tail(1),left:tail(-1)},
  cloth:{sr:cloth(.6,4),sl:cloth(-.6,4),rr:cloth(1.2,3),rl:cloth(-1.2,3),fr:list(3,i=>[.15,-1,.3+i*.2]),fl:list(3,i=>[-.15,-1,.3+i*.2]),flag:[[0,-.4,1]]}}};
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
const step=(p,at,w)=>Math.max(0,1-Math.abs(((p-at+1.5)%1)-.5)/w);      // a sharp bump around one moment of the loop
/** idle[stage](p), p from 0 to 1 over one loop. */
const IDLE=[
 // The knight: straight, heels close, chin level. The scythe is planted beside her like a standard, her left hand
 // rests in the small of her back. Only her breath and her hair move.
 p=>{const b=S(p*TAU),c=S(p*TAU*2);
  return{wing:[0,0,0],hips:[0,-.15,0],hipsR:[0,-6,0],waist:[0,2,0],chest:[b*1.2,4,0],head:[-1+b*.8,-2+S(p*TAU+1)*3,0],
   feet:{right:{at:[1.9,0,.8],pole:[.15,0,-1]},left:{at:[-1.9,0,-1.8],pole:[-.3,0,-1]}},
   scythe:{at:[9,21.3,-2.5],up:[.03,1,0],blade:[.95,0,.35]},
   hands:{right:{grip:9,pole:[1,-.3,.5]},left:{at:[-3.2,27+b*.15,5],pole:[-1,0,.5],open:.85}},...hang(wave(p,1,.45))}},
 // The duelist, as approved: weight on one point, the scythe low and ready, the left hand open.
 p=>{const a=p*TAU,b=S(a);
  return{wing:[0,0,0],hips:[b*1.1,-.9+Math.abs(b)*.35,0],hipsR:[0,-10,-b*6],waist:[-3,4,b*4.5],chest:[-5-S(a*2)*1.2,10,b*3],head:[6+S(a*2),-14+S(a+1)*4,-9-b*4],
   feet:{right:{at:[2.6,Math.max(0,-b)*1.3,1.2],pole:[.1,0,-1]},left:{at:[-2.5,Math.max(0,b)*1.3,-3.2],pole:[-.35,0,-1]}},
   scythe:{at:[7.9,23+S(a*2)*.3,-1],up:[.42,-.36,.83],blade:[.8,.25,-.4]},
   hands:{right:{grip:0,pole:[.7,0,1]},left:{at:[-8.2,22.5+S(a*2)*.35,-1.8+S(a+.6)*.5],pole:[-.6,0,1],open:.75+S(a+1)*.2}},...hang(wave(p,2))}},
 // Dragged to one side: the arm of root is too heavy, her left shoulder hangs, she breathes hard and the scythe's head
 // lies on the ground behind her.
 p=>{const a=p*TAU,b=S(a),j=step(p,.62,.07);
  return{wing:[0,0,0],hips:[-1.6+b*.3,-2.8+b*.4,.5],hipsR:[-6,-4,7],waist:[-17,2,10+b],chest:[-19+b*3,6,11+b],head:[34-b*3+j*6,-6-j*12,-18+j*8],
   feet:{right:{at:[4.4,0,3],pole:[.4,0,-1]},left:{at:[-3.8,0,-3.5],pole:[-.1,0,-1]}},
   scythe:{at:[8,18.6,-2.5],up:[.3,-.34,.89],blade:[.95,-.05,-.3]},
   hands:{right:{grip:0,pole:[1,0,.7]},left:{at:[-8.6,15.5+b*.9,-4.5],pole:[-1,.3,.6],open:.25+j*.4}},...hang(wave(p,1,.9))}},
 // Wild: folded at the hips, legs spread, the claw braced on the ground like a forefoot and the scythe held short,
 // just behind its head, like a claw of her own. Quick breath; her head jerks.
 p=>{const a=p*TAU,b=S(a*2),j=step(p,.28,.06),k=step(p,.71,.045);
  return{wing:[34+b*4,S(a)*5,b*4],hips:[S(a)*.9,-7.6+b*.55,2.5],hipsR:[-13,-8+j*6,5],waist:[-17+b*1.5,4,5],chest:[-13-b*3,8,5],head:[42-j*14+b*2,-4+j*14-k*10,-12-j*18+k*20],
   feet:{right:{at:[6.5,0,6],pole:[.7,0,-1]},left:{at:[-6,0,-6.5],pole:[-.6,0,-1]}},
   scythe:short([12,15+b*.3,-5],[.56,-.04,-.83],[.8,-.22,.54],17),
   hands:{right:{grip:17,pole:[1,.6,.6]},left:{at:[-10,13.2,-11],pole:[-1,.5,.4],open:.2+k*.5}},...hang(wave(p,2,1.6))}},
];
/** The scythe placed by where the hand takes it: that spot, the way to its head, the way its blade points. */
function short(hand,up,blade,grip){const u=unit(up);return{at:sub(hand,mul(u,grip)),up,blade}}

// ---------------------------------------------------------------- walking and running
/** A foot over one cycle: half on the ground, sliding back under her, half swinging forward. */
const foot=(p,o,x,reach,lift,pole,z0=0)=>{const q=(p+o)%1,st=q<.5,u=st?q*2:(q-.5)*2;return{at:[x,st?0:S(u*Math.PI)*lift,z0+(st?-reach+2*reach*u:reach-2*reach*ease(u))],pole}};
/** Gaits: [length in seconds, half a stride in model units, pose(p, reach)]. Right foot comes down at 0, left at half. */
const WALK=[
 // a measured march on the points, the scythe on her right shoulder
 [.9,7,(p,r)=>{const a=p*TAU,c=C_(a*2);return{wing:[0,0,0],hips:[0,-1.8-c*.5,0],hipsR:[-2,S(a)*6,0],waist:[-1,-S(a)*4,0],chest:[-1,-S(a)*5,0],head:[3,S(a)*3,0],
  feet:{right:foot(p,0,1.8,r,6.5,[.1,0,-1]),left:foot(p,.5,-1.8,r,6.5,[-.1,0,-1])},
  scythe:{at:[5.4,27.5-c*.3,-6],up:[.06,.7,.71],blade:[.15,-.71,.69]},
  hands:{right:{grip:0,pole:[1,-.8,.2]},left:{at:[-7,21.5,S(a)*3.5+.5],pole:[-.8,0,1],open:.9}},...stream(p,-1.1,.6)}}],
 // the quick light step of the duelist, scythe low
 [.72,7,(p,r)=>{const a=p*TAU,c=C_(a*2);return{wing:[0,0,0],hips:[S(a)*.6,-2.2-c*.6,0],hipsR:[-5,S(a)*9,-S(a)*3],waist:[-7,-S(a)*6,0],chest:[-7,-S(a)*7,0],head:[14,S(a)*5,-5],
  feet:{right:foot(p,0,1.8,r,7,[.1,0,-1]),left:foot(p,.5,-1.8,r,7,[-.1,0,-1])},
  scythe:{at:[7.4,22-c*.4,0],up:[.3,-.3,.9],blade:[.85,.2,-.3]},
  hands:{right:{grip:0,pole:[.8,0,.8]},left:{at:[-7.6,23,-1+S(a)*3],pole:[-.8,0,.8],open:.65}},...stream(p,-.75,.8)}}],
 // uneven: the grown leg barely leaves the ground, she throws her weight over it, claw and blade drag
 [1,6,(p,r)=>{const a=p*TAU,c=C_(a*2),sw=S(a);return{wing:[0,0,0],hips:[-1-sw*1.2,-3-c*.6-Math.max(0,-sw),0],hipsR:[-9,sw*6,6+sw*4],waist:[-13,-sw*4,8],chest:[-15,-sw*6,9+sw*3],head:[22,sw*5,-16-sw*4],
  feet:{right:foot(p,0,2.8,r,6.5,[.3,0,-1]),left:foot(p,.5,-2.8,r,2.4,[-.3,0,-1],1)},
  scythe:{at:[8,18.6-c*.3,-2],up:[.28,-.35,.89],blade:[.95,-.05,-.3]},
  hands:{right:{grip:0,pole:[1,0,.7]},left:{at:[-8.4,15.5-c,-3-sw*4],pole:[-1,.3,.6],open:.3}},...stream(p,-.9,.7)}}],
 // a low scuttle, wide, the claw reaching out as a third leg
 [.66,6.5,(p,r)=>{const a=p*TAU,c=C_(a*2),sw=S(a),q=(p+.25)%1,st=q<.5,u=st?q*2:(q-.5)*2;return{wing:[34+c*7,sw*6,c*5],hips:[sw*1.4,-7.6-c,2],hipsR:[-14,sw*10,4],waist:[-16,-sw*7,4],chest:[-12,-sw*9,4],head:[30+c*5,sw*8,-12+c*5],
  feet:{right:foot(p,0,5,r,7,[.7,0,-1],2),left:foot(p,.5,-5,r,7,[-.7,0,-1],-1)},
  scythe:short([12,15+c*.8,-4-sw*3],[.56,-.04,-.83],[.8,-.22,.54],17),
  hands:{right:{grip:17,pole:[1,.6,.6]},left:{at:[-9.5,13.2+(st?0:S(u*Math.PI)*7),st?-14+9*u:-5-9*ease(u)],pole:[-1,.5,.4],open:.2}},...stream(p,-.45,1)}}],
];
const RUN=[
 // the charge of a knight: leaning in, the scythe held across her body in both hands
 [.64,9.5,(p,r)=>{const a=p*TAU,c=C_(a*2);return{wing:[0,0,0],hips:[0,-4-c*.8,0],hipsR:[-8,S(a)*5,0],waist:[-9,-S(a)*3,0],chest:[-9,-S(a)*4,0],head:[23,S(a)*2,0],
  feet:{right:foot(p,0,1.6,r,7,[.1,.2,-1]),left:foot(p,.5,-1.6,r,7,[-.1,.2,-1])},
  scythe:{at:[5,23-c*.5,-8],up:[-.6,.72,-.34],blade:[-.55,-.6,-.6]},
  hands:{right:{grip:0,pole:[1,-.4,.6]},left:{grip:12,pole:[-1,-.8,.3]}},...stream(p,-.15)}}],
 // as approved: low and long, the scythe trailing
 [.56,10,(p,r)=>{const a=p*TAU,c=C_(a*2);return{wing:[0,0,0],hips:[0,-4.6-c*.9,0],hipsR:[-8,S(a)*9,0],waist:[-16,-S(a)*7,0],chest:[-14,-S(a)*9,0],head:[30,S(a)*4,-4],
  feet:{right:foot(p,0,1.6,r,7,[.16,.2,-1]),left:foot(p,.5,-1.6,r,7,[-.16,.2,-1])},
  scythe:{at:[7.5,18+S(a*2)*.6,3],up:[.22,-.2,.95],blade:[.85,0,-.2]},
  hands:{right:{grip:0,pole:[.8,.2,.8]},left:{at:[-6.5-S(a),24+C_(a)*2,-6+S(a)*4],pole:[-1,-.2,.6],open:.4}},...stream(p)}}],
 // lurching: lower on the left, the claw flung ahead at every other step
 [.62,9,(p,r)=>{const a=p*TAU,c=C_(a*2),sw=S(a);return{wing:[0,0,0],hips:[-1,-5.4-c*.9-Math.max(0,-sw),0],hipsR:[-12,sw*8,6+sw*3],waist:[-20,-sw*5,7],chest:[-18,-sw*7,8],head:[42,sw*5,-14],
  feet:{right:foot(p,0,2.4,r,7,[.25,.2,-1]),left:foot(p,.5,-2.4,r,3.5,[-.25,.2,-1])},
  scythe:{at:[7.5,18-c*.4,-.5],up:[.24,-.24,.94],blade:[.95,-.05,-.25]},
  hands:{right:{grip:0,pole:[1,.2,.7]},left:{at:[-8,19+c*2,-8-sw*6],pole:[-1,.3,.5],open:.2}},...stream(p,-.25)}}],
 // on three limbs: the back nearly level, the claw striking the ground ahead of her
 [.5,9,(p,r)=>{const a=p*TAU,c=C_(a*2),q=(p+.25)%1,st=q<.5,u=st?q*2:(q-.5)*2;return{wing:[42+c*9,S(a)*5,c*5],hips:[0,-8.2-c*1.3,1],hipsR:[-18,S(a)*8,3],waist:[-20,-S(a)*5,3],chest:[-15,-S(a)*6,3],head:[42+c*6,S(a)*5,-8],
  feet:{right:foot(p,0,4,r,7.5,[.6,.2,-1],1),left:foot(p,.5,-4,r,7.5,[-.6,.2,-1],1)},
  scythe:short([12,16+c,-2+S(a)*3],[.56,-.04,-.83],[.8,-.22,.54],17),
  hands:{right:{grip:17,pole:[1,.6,.6]},left:{at:[-10.8,13.2+(st?0:S(u*Math.PI)*9),st?-18+14*u:-4-14*ease(u)],pole:[-1,0,.15],open:.15}},...stream(p,.1)}}],
];

// ---------------------------------------------------------------- the dash and the turn
const over=(d,o)=>({...d,...o});
/** DASH[stage]: drawn back, gliding, stopped. */
const DASH=[
 // a knight's thrust: she levels the scythe like a lance and lunges behind it
 [{wing:[0,0,0],hips:[0,-4,1],hipsR:[-3,-26,0],waist:[-3,-12,0],chest:[-3,-16,0],head:[8,48,0],
   feet:{right:{at:[3,0,9],pole:[.4,0,-1]},left:{at:[-2,0,-7],pole:[-.3,0,-1]}},
   scythe:{at:[6,27,2],up:[0,.05,-1],blade:[1,0,0]},hands:{right:{grip:-4,pole:[1,-.3,.6]},left:{grip:12,pole:[-1,-.8,.2]}}},
  {wing:[0,0,0],hips:[0,-7,-4],hipsR:[-14,-10,0],waist:[-10,-4,0],chest:[-8,-6,0],head:[30,14,0],
   feet:{right:{at:[2.5,1.5,13],pole:[.2,-.2,-1]},left:{at:[-2,0,-12],pole:[-.2,0,-1]}},
   scythe:{at:[5,22,-10],up:[0,0,-1],blade:[1,0,0]},hands:{right:{grip:0,pole:[1,-.3,.6]},left:{grip:13,pole:[-1,-.6,.4]}}},
  {wing:[0,0,0],hips:[0,-4,-3],hipsR:[-6,-8,0],waist:[-5,-3,0],chest:[-4,-4,0],head:[12,12,0],
   feet:{right:{at:[2.5,0,7],pole:[.2,0,-1]},left:{at:[-2,0,-9],pole:[-.2,0,-1]}},
   scythe:{at:[5,27,-11],up:[-.2,.15,-.97],blade:[1,0,-.2]},hands:{right:{grip:0,pole:[1,-.4,.6]},left:{grip:12,pole:[-1,-.6,.4]}}}],
 // as approved: she draws back, stabs forward in one glide and stops on a single point
 [{wing:[0,0,0],hips:[0,-7,3],hipsR:[-4,-24,0],waist:[-10,-10,0],chest:[-12,-16,0],head:[26,44,-8],
   feet:{right:{at:[4,0,11],pole:[.4,.2,-1]},left:{at:[-2,0,-5],pole:[-.4,.1,-1]}},
   scythe:{at:[6.5,21,7],up:[.3,.1,.95],blade:[1,.1,-.3]},hands:{right:{grip:0,pole:[1,-.2,.5]},left:{at:[-4,27,-8],pole:[-1,-.6,.2],open:.3}}},
  {wing:[0,0,0],hips:[0,-6.5,-4],hipsR:[-26,10,0],waist:[-22,4,0],chest:[-16,6,0],head:[54,-14,0],
   feet:{right:{at:[1.5,3,16],pole:[.1,-.2,-1]},left:{at:[-1.5,7,14],pole:[-.1,-.2,-1]}},
   scythe:{at:[3.5,24,-14],up:[0,.02,-1],blade:[1,-.1,0]},hands:{right:{grip:0,pole:[1,-.3,.6]},left:{at:[-9,24,8],pole:[-1,.2,.6],open:.3}}},
  {wing:[0,0,0],hips:[-1,-3.5,-3],hipsR:[-10,22,-4],waist:[-8,8,3],chest:[-6,12,4],head:[14,-30,-8],
   feet:{right:{at:[7,8,12],pole:[.4,.6,-1]},left:{at:[-.5,0,-5],pole:[-.2,0,-1]}},
   scythe:{at:[1,26,-13],up:[-.35,.06,-.94],blade:[.94,-.1,-.34]},hands:{right:{grip:0,pole:[1,-.6,.4]},left:{at:[-10,26,3],pole:[-1,-.4,.5],open:.3}}}],
 // she leads with the claw and hauls the scythe after her
 [{wing:[0,0,0],hips:[-1,-7,3],hipsR:[-8,20,7],waist:[-14,10,8],chest:[-16,14,8],head:[30,-40,-14],
   feet:{right:{at:[3,0,-3],pole:[.3,0,-1]},left:{at:[-4,0,9],pole:[-.4,.1,-1]}},
   scythe:{at:[8,19,0],up:[.3,-.3,.9],blade:[.95,-.05,-.3]},hands:{right:{grip:0,pole:[1,0,.6]},left:{at:[-12.5,22,2],pole:[-1,0,0],open:.2}}},
  {wing:[0,0,0],hips:[0,-6,-5],hipsR:[-24,-12,5],waist:[-24,-8,6],chest:[-18,-10,6],head:[54,20,-12],
   feet:{right:{at:[2.5,4,14],pole:[.2,-.2,-1]},left:{at:[-2.5,6,15],pole:[-.2,-.2,-1]}},
   scythe:{at:[8,21,2.5],up:[.2,-.08,.98],blade:[1,-.05,-.2]},hands:{right:{grip:0,pole:[1,.3,.4]},left:{at:[-7,27,-21],pole:[-1,-.2,0],open:0}}},
  {wing:[0,0,0],hips:[-1,-7,-4],hipsR:[-14,-18,8],waist:[-18,-8,9],chest:[-18,-10,9],head:[36,26,-16],
   feet:{right:{at:[5,0,8],pole:[.4,0,-1]},left:{at:[-4,0,-8],pole:[-.3,0,-1]}},
   scythe:{at:[9,19,-2],up:[.55,-.3,.78],blade:[.8,0,-.6]},hands:{right:{grip:0,pole:[1,0,.6]},left:{at:[-11,14.5,-15],pole:[-1,.3,.4],open:.1}}}],
 // a pounce: coiled to the ground, then through the air with both claws first
 [{wing:[20,0,0],hips:[0,-11,5],hipsR:[-16,0,3],waist:[-18,0,3],chest:[-12,0,3],head:[44,0,-6],
   feet:{right:{at:[6,0,8],pole:[.8,0,-1]},left:{at:[-6,0,3],pole:[-.8,0,-1]}},
   scythe:short([12,15,3],[.56,-.04,-.83],[.8,-.22,.54],17),hands:{right:{grip:17,pole:[1,.6,.4]},left:{at:[-9,13.2,-9],pole:[-1,.6,.4],open:.2}}},
  {wing:[56,0,0],hips:[0,3,-6],hipsR:[-22,6,2],waist:[-16,4,2],chest:[-8,6,2],head:[36,-6,-8],
   feet:{right:{at:[5,10,17],pole:[.3,-.4,-1]},left:{at:[-4,14,15],pole:[-.3,-.4,-1]}},
   scythe:short([11,37,-13],[.25,.2,-.95],[-.85,-.5,-.1],17),hands:{right:{grip:17,pole:[1,.2,.4]},left:{at:[-7,31,-21],pole:[-1,-.2,.4],open:0}}},
  {wing:[30,0,0],hips:[0,-10,-4],hipsR:[-14,-12,5],waist:[-17,-6,5],chest:[-14,-8,5],head:[38,18,-16],
   feet:{right:{at:[7,0,8],pole:[.8,0,-1]},left:{at:[-6.5,0,-7],pole:[-.8,0,-1]}},
   scythe:short([11.5,17,-9],[.56,-.04,-.83],[.8,-.22,.54],17),hands:{right:{grip:17,pole:[1,.6,.4]},left:{at:[-11,13.2,-13],pole:[-1,.6,.4],open:0}}}],
];
/** Coat and hair of the three held poses of a dash. */
/** Between two descriptions. */
const between=(a,b,k)=>typeof a=='number'?a+(b-a)*k:Array.isArray(a)?a.map((v,i)=>between(v,b[i],k)):
 Object.fromEntries(Object.keys({...a,...b}).map(n=>[n,n in a&&n in b?between(a[n],b[n],k):(k<.5?a:b)[n]??a[n]??b[n]]));
/** A hand that changes between holding and reaching does so half way. */
const tween=(a,b,k)=>{const d=between(a,b,k);for(const s of['right','left']){const h=(k<.5?a:b).hands[s];if((a.hands[s].grip===undefined)!=(b.hands[s].grip===undefined))d.hands[s]=h}return d};
/** [time, value] marks; eases from each to the next. */
const at=(marks,t)=>{const j=Math.max(1,marks.findIndex(q=>q[0]>=t-1e-6));const[t0,a]=marks[j-1],[t1,b]=marks[j];return[a,b,ease(Math.max(0,Math.min(1,(t-t0)/(t1-t0||1))))]};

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
function keys(m,frames,length,loop,snap){const k={};let prev={};
 // where her arms or a tail are asked to flip over at once, they take the frames they need; a flinch may snap
 const eased=(b,last,v)=>{const[,limit,step]=MOST.find(([re])=>re.test(b))??[];if(snap||!limit)return v;const A=mat(last),B=mat(v),t=turned(A,B);
  return t<limit*RAD?v:nearest(euler(between_turns(A,B,step*RAD/t)),last)};
 for(const[t,d,yaw,sizes]of frames){const P=pose(m,d);if(yaw!==undefined)P.root={r:[0,yaw,0]};for(const[b,s]of Object.entries(sizes??{}))(P[b]??={}).s=s;for(const[b,ch]of Object.entries(P))for(const[c,v]of Object.entries(ch)){const last=prev[b+c];
   const to=(k[b]??={})[c]??=[],steps=c=='r'&&last&&b!='root'?path(last,eased(b,last,nearest(v,last)),to.at(-1)[0],t):[[t,v]];
   for(const[at_,w]of steps){prev[b+c]=w;to.push([+at_.toFixed(4),c=='s'?+w.toFixed(3):w.map(x=>+x.toFixed(2))])}}}
 // a channel that never leaves rest is left out; the rest is thinned to the samples that matter
 for(const[b,ch]of Object.entries(k)){for(const c of Object.keys(ch))if(ch[c].every(([,v])=>c=='s'?v==1:v.every(x=>Math.abs(x)<.01)))delete ch[c];else ch[c]=thin(ch[c],c=='s'?.01:.15);if(!Object.keys(ch).length)delete k[b]}
 return{length,loop,keys:k}}
/** Her tails have weight: each segment only chases where it is sent, the tips latest. A loop is run through first so
 * that it closes on itself; a single move ends exactly where it was asked to. */
const heavy=(want,loop)=>{const chase=(a,b)=>({face:b.face,right:b.right.map((v,i)=>between(a.right[i],v,.5-i*.055)),left:b.left.map((v,i)=>between(a.left[i],v,.5-i*.055))});
 let now=want[0];if(loop)for(let r=0;r<3;r++)for(const t of want.slice(0,-1))now=chase(now,t);
 const n=want.length-1;return want.map((t,i)=>{if(i||loop)now=chase(now,t);const home=loop?0:ease(Math.max(0,(i-n+7)/7));return home?between(now,t,home):now})};
const sampled=(m,len,loop,fn,still,snap)=>{const n=Math.round(len*20),all=list(n+1,i=>[len*i/n,...[fn(len*i/n)].flat()]),tails=still?all.map(f=>f[1].tails):heavy(all.map(f=>f[1].tails),loop=='loop');
 return keys(m,all.map(([t,d,...rest],i)=>[t,{...d,tails:tails[i]},...rest]),len,loop,snap)};
const gait=(m,[len,reach,fn])=>({...sampled(m,len,'loop',t=>fn((t/len)%1,reach)),speed:+(4*reach/len/16).toFixed(2),steps:[0,len/2]});

/** The dash, 1.4 s: her tails rise and reach for the target at once, her body follows and holds until .55, the glide
 * lasts .35 s (the game moves her meanwhile), then she stops. */
function dash(m,s){const stand=IDLE[s](0),[ready,glide,stop]=DASH[s].map(d=>({...stand,...d}));
 const body=[[0,stand],[.3,ready],[.55,ready],[.65,glide],[.85,glide],[.95,stop],[1.4,stop]];
 const flying=stream(0,.05),settle=hang(STILL);
 const hair=[[0,stand.tails],[.28,AIM],[.62,AIM],[.8,flying.tails],[.95,flying.tails],[1.15,settle.tails],[1.4,hang(STILL).tails]];
 const coat=[[0,stand.cloth],[.55,stand.cloth],[.65,flying.cloth],[.85,flying.cloth],[1,settle.cloth],[1.4,stand.cloth]];
 return sampled(m,1.4,'hold',t=>{const d=tween(...at(body,t));return{...d,tails:between(...at(hair,t)),cloth:between(...at(coat,t))}})}
/** A full turn on the left point, 1.2 s: the tails swing out to the side first, then she goes after them. */
function turn(m,s){const stand=IDLE[s](0),y=stand.hips[1];
 const wound=over(stand,{hipsR:[stand.hipsR[0],stand.hipsR[1]-22,stand.hipsR[2]],head:[stand.head[0],stand.head[1]+36,stand.head[2]],hips:[stand.hips[0],y-1.6,stand.hips[2]],
  feet:{right:{at:[5,0,5],pole:[.5,0,-1]},left:{at:[-.4,0,-.5],pole:[-.3,0,-1]}}});
 const round=over(stand,{scythe:{...stand.scythe,at:add(stand.scythe.at,s==3?[2.5,1.5,-1]:[1,4.5,0])},hands:s==1||s==2?{...stand.hands,left:{...stand.hands.left,at:add(stand.hands.left.at,[-.5,6,-3])}}:stand.hands,hips:[0,y-.8,0],hipsR:[stand.hipsR[0],14,0],wing:[stand.wing[0]+10,stand.wing[1],stand.wing[2]],
  feet:{right:{at:[s==3?10:8.5,s==3?4:6,4],pole:[.6,.6,-.7]},left:{at:[-.2,0,0],pole:[-.4,0,-1]}}});
 const body=[[0,stand],[.32,wound],[.45,wound],[.62,round],[.8,round],[1.2,stand]];
 const yaw=t=>t<.45?-24*ease(Math.min(1,t/.32)):t>.95?360:-24+384*ease((t-.45)/.5);
 const hair=[[0,stand.tails],[.28,SWEEP],[.5,SWEEP],[.72,FLUNG.tails],[.92,FLUNG.tails],[1.2,stand.tails]];
 const coat=[[0,stand.cloth],[.45,stand.cloth],[.62,FLUNG.cloth],[.82,FLUNG.cloth],[1.2,stand.cloth]];
 return sampled(m,1.2,'hold',t=>{const d=tween(...at(body,t));return[{...d,tails:between(...at(hair,t)),cloth:between(...at(coat,t))},yaw(t)]})}

export const STAGES=[0,1,2,3];
export function anims(m){m.anims={};const IDLE_LENGTH=[5,6,4,2.8];
 for(const s of STAGES){m.anims['idle_'+s]=sampled(m,IDLE_LENGTH[s],'loop',t=>IDLE[s]((t/IDLE_LENGTH[s])%1),true);
  m.anims['walk_'+s]=gait(m,WALK[s]);m.anims['run_'+s]=gait(m,RUN[s]);m.anims['dash_'+s]=dash(m,s);m.anims['turn_'+s]=turn(m,s)}}
/** Where each key pose fails to be what was asked: hands off the shaft, and how deep anything goes into the ground. */
export function check(m,name,n=12){const A=m.anims[name],stage=+name.at(-1),b=x=>m.bones.find(q=>q.name==x),spot=x=>{const M=m.matrix(b(x)),p=b(x).pivot;return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 let low=0,who='';for(let i=0;i<=n;i++){m.stage=stage;m.pose=m.sample(name,A.length*i/n);for(const q of m.quads())for(const p of q.p)if(p[1]<low){low=p[1];who=q.b}m.pose=null}
 return{low:+low.toFixed(1),who}}
/** Debug: how far a gripping hand is from its place on the shaft. */
export function gripError(m,d){const P=pose(m,d),b=x=>m.bones.find(q=>q.name==x),out={};m.pose=P;const spot=(x,p)=>{const M=m.matrix(b(x));return[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3])};
 for(const s of['right','left']){const h=d.hands[s];const g=spot('grip_'+s,b('grip_'+s).pivot);
  if(h.grip!==undefined){const want=add(d.scythe.at,mul(unit(d.scythe.up),h.grip));out[s]=+len(sub(g,want)).toFixed(1)}else out[s+'_free']=+len(sub(spot('hand_'+s,b('hand_'+s).pivot),h.at)).toFixed(1)}
 m.pose=null;return out}
export{IDLE,WALK,RUN,DASH,AIM,STILL,hang,stream,wave,at,between,sampled,add,sub,mul,unit,ease,short};

// ---------------------------------------------------------------- keeping her out of herself and the floor
const bones_=(m,names)=>m.bones.filter(b=>names.test(b.name));
/** Corners of every face of some bones in the current pose. */
function corners(m,list){const sub=Object.create(m);sub.bones=list;sub.matrix=b=>m.matrix(b);return sub.quads().flatMap(q=>q.p)}
/** The lowest point of her legs and what has grown on them. */
export function lowest(m,stage=3){m.stage=stage;return Math.min(0,...corners(m,m.bones.filter(b=>/^(leg|shin)_|^growth_\d_(leg|shin)_/.test(b.name))).map(p=>p[1]))}
const rot_=([x,y,z],v)=>{const R=Math.PI/180;let[a,b,c]=v;[b,c]=[b*Math.cos(x*R)-c*Math.sin(x*R),b*Math.sin(x*R)+c*Math.cos(x*R)];[a,c]=[a*Math.cos(y*R)+c*Math.sin(y*R),-a*Math.sin(y*R)+c*Math.cos(y*R)];return[a*Math.cos(z*R)-b*Math.sin(z*R),a*Math.sin(z*R)+b*Math.cos(z*R),c]};
/** The share, 0 to 100, of one hand's and wrist's corners that sit inside her trunk, legs or skirt. */
export function clipping(m,side,stage=3){m.stage=stage;
 const hand=corners(m,m.bones.filter(b=>new RegExp(`^(hand|f1|f2|thumb)_${side}$|^growth_[23]_hand_${side}$`).test(b.name)&&+(b.name.match(/^growth_(\d)/)?.[1]??0)<=stage));
 const boxes=[];for(const b of bones_(m,/^(hips|waist|chest|leg_(right|left)|shin_(right|left)|(shroud|rag|front)_(right|left)_\d)$/)){const M=m.matrix(b);
  // the columns of the bone's turn, to bring a point back into the bone's own space
  const o=[M[3],M[7],M[11]],col=j=>[M[j],M[4+j],M[8+j]];for(const c of b.cubes)boxes.push({o,col:[col(0),col(1),col(2)],c,skirt:/^(shroud|rag|front)/.test(b.name)})}
 let n=0;for(const p of hand){const d=sub(p,[0,0,0]);if(boxes.some(({o,col,c,skirt})=>{let q=sub(d,o);q=col.map(k=>dot(k,q));
   if(c.rotation.some(Boolean)){const inv=rot_([-c.rotation[0],0,0],rot_([0,-c.rotation[1],0],rot_([0,0,-c.rotation[2]],sub(q,c.pivot))));q=add(inv,c.pivot)}
   const grow=skirt?.5:-.1;return q.every((v,i)=>v>c.from[i]-grow&&v<c.from[i]+c.size[i]+grow)}))n++}
 return 100*n/(hand.length||1)}
