// Evoker animations, Leather to Diamond: ritual, measured and slow, broken by a jerk. The halo follows a
// moment late, candles flicker, chains swing. Strike times are those of the game's abilities (#20).
import{sides,strut,red,point,find,flame}from'./evoker_lib.mjs';
export const STRIKES={fang_cross:1.2,rusted_halo:1,single_verdict:1.5};
const DEATH_SECONDS=1;
const HAVE=[6,6,38,15],HIP=[13,15,18];
const local=(M,p)=>{const d=p.map((v,i)=>v-M[i*4+3]),k=M[0]*M[0]+M[4]*M[4]+M[8]*M[8];return[0,1,2].map(i=>(M[i]*d[0]+M[4+i]*d[1]+M[8+i]*d[2])/k)};
const f4=v=>+v.toFixed(4),clamp=(v,a)=>Math.max(-a,Math.min(a,v)),has=(m,n)=>m.bones.some(b=>b.name==n);
const aimR=v=>{const l=Math.hypot(...v)||1;return[Math.asin(clamp(v[2]/l,1))*180/Math.PI,0,Math.atan2(-v[0],v[1])*180/Math.PI]};

// ---- extra bones: parts that move or come and go
/** Every candle flame gets a bone of its own at its foot, so that it can flicker. The shape stays. */
function flames(m){let n=0;for(const b of[...m.bones])for(const c of b.cubes.filter(c=>c.name=='flame')){const name='flame_'+n++;
 b.cubes.splice(b.cubes.indexOf(c),1);const p=[c.pivot[0],c.from[1],c.from[2]+c.size[2]/2];m.bone(name,b.name,p);m.bones.at(-1).cubes.push(c)}}
/** Warnings, lit in stages over a wind-up: marks on the halo first, the eyes last. */
export function warnings(m,mat,{halo,eyes}){m.bone('warn_halo','halo',find(m,'halo').pivot);for(const p of halo)m.cube('warn_halo',p,[2,2,1],mat,{name:'warn'});
 m.bone('warn_eyes','head',find(m,'head').pivot);for(const p of eyes)m.cube('warn_eyes',p,[1,1,1],mat,{name:'warn',inflate:-.15})}
/** Iron's chains, rebuilt as single links so that they stay in the hands. */
function binds(m,{hcw,hip,sy,sw,ua,fa,iron}){const ly=sy+1;m.binds=[];
 for(const[n,s]of sides){if(!has(m,'bind_'+n))continue;find(m,'bind_'+n).cubes.length=0;
  const A=[s*4,ly+9,4],C=[s*(hcw-.5),hip+2,-3],hand=[s*sw,sy-1-ua-fa+1,0],H=local(m.matrix(find(m,'torso')),point(m.matrix(find(m,'hand_'+n)),hand));
  const B={n,s,A,C,hand,links:[]};for(const[from,to,k,sag]of[['A','H',9,.8],['H','C',11,2.2]]){const P={A,H,C},rest=path(P[from],P[to],k,sag);
   rest.forEach(({p,r},i)=>{const name=`bind_${n}_${from}${i}`;m.bone(name,'bind_'+n,p,r).cube(name,[p[0]-(i%2?.5:1),p[1]-1,p[2]-(i%2?1:.5)],i%2?[1,2,2]:[2,2,1],iron,{name:'link',inflate:-.1});B.links.push({name,from,to,k,sag,i,p,r})})}
  m.binds.push(B)}}
const path=(a,b,n,sag)=>{const at=f=>a.map((v,i)=>v+(b[i]-v)*f-(i==1?4*sag*f*(1-f):0));return[...Array(n)].map((_,i)=>{const f=(i+.5)/n,q=at(f+.04),r=at(f-.04);return{p:at(f),r:aimR(q.map((v,k)=>v-r[k]))}})};
export function rigLow(m,t,D){
 if(t==0){const b=find(m,'body'),own=b.cubes.filter(c=>/^(girdle_cord|knot|belt_candle|flame)$/.test(c.name));b.cubes=b.cubes.filter(c=>!own.includes(c));m.bone('girdle','body',[0,D.hip+1,-3]);m.bones.at(-1).cubes.push(...own)}
 flames(m);if(t==2){const hc=find(m,'halo').pivot,hd=find(m,'head').pivot;
  warnings(m,red,{halo:[35,90,145,215,325].map(a=>[hc[0]+6.5*Math.cos(a*Math.PI/180)-1,hc[1]+6.5*Math.sin(a*Math.PI/180)-1,hc[2]-1.8]),eyes:[-2.2,1.2].map(x=>[x,hd[1]+3.6,hd[2]-5.2])});
  binds(m,{hcw:D.cw/2,...D});
  m.waist=+(1.95*1.25*16*.55).toFixed(2);burst(m,(bone,from,size,pivot,rot,i)=>m.cube(bone,from,size,i%3?D.iron:red,{name:'shard',pivot,rot}),7,1)}}

/** The pieces that the rusted halo bursts into: short, uneven, each lying along the circle. Shown only during it. */
const SHARDS=[[8,3,0],[37,2,1],[71,4,-1],[98,2,0],[124,3,2],[163,2,-1],[189,4,0],[226,3,1],[258,2,-2],[291,3,0],[330,2,1]];
export function burst(m,put,R,thick){const y=m.waist;m.bone('burst','body',[0,y,0]);
 SHARDS.forEach(([a,len,dy],i)=>{const c=Math.cos(a*Math.PI/180),s=Math.sin(a*Math.PI/180),p=[R*c,y+dy*.5,R*s];m.bone('shard_'+i,'burst',p);
  put('shard_'+i,[p[0]-len/2,p[1]-thick/2,p[2]-.5],[len,thick,1],p,[0,-90-a,0],i)})}
/** Small detail boxes move to unkeyed child bones ending in _fine, which the game may leave out at a distance. */
export const FINE=/^(link|flame|wick|wax_run|wax_bead|rune|fringe|mantle_tassel|waist_rib|corner|clasp|nail_head|knot|binding|cord|girdle_cord)$/;
export function fine(m){for(const b of[...m.bones]){const small=b.cubes.filter(c=>FINE.test(c.name));if(!small.length)continue;
 b.cubes=b.cubes.filter(c=>!FINE.test(c.name));m.bone(b.name+'_fine',b.name,b.pivot.slice());m.bones.at(-1).cubes.push(...small)}}

// ---- keys
const HOLD=[-8,-2,0],BEAM=1.1*16;
/** The verdict's hand: at the beam's height, before the middle of the body. Found, not guessed. */
export const handAt=m=>{const h=find(m,'hand_right').cubes.find(c=>c.name=='hand');return point(m.matrix(find(m,'hand_right')),h.from.map((v,i)=>v+h.size[i]/2))};
function point_(m){const was=m.anims;let q=[60,0,0,-10,0];
 const cost=q=>{m.anims={aim:{length:1,keys:{torso:{r:[[0,HOLD]]},arm_right:{r:[[0,q.slice(0,3)]]},forearm_right:{r:[[0,[q[3],0,0]]]},hand_right:{r:[[0,[q[4],0,0]]]}}}};m.pose=m.sample('aim',0);const p=handAt(m);m.pose=null;
  return p[0]**2+(p[1]-BEAM)**2*4+(p[2]+10)**2*.2+(q[1]**2+q[3]**2+q[4]**2)*.0006};
 let best=cost(q);for(let step=24;step>.2;step/=2)for(let go=true,n=0;go&&n<60;n++){go=false;for(let i=0;i<5;i++)for(const d of[step,-step]){const c=q.slice();c[i]+=d;const v=cost(c);if(v<best){best=v;q=c;go=true}}}
 m.anims=was;return{arm:q.slice(0,3).map(f4),fore:f4(q[3]),hand:f4(q[4])}}
const K=(...ks)=>ks.map(([t,...v])=>[t,v]),Sk=(...ks)=>ks;
const R=(...ks)=>({r:K(...ks)});
function at(ks,t,len){if(!ks)return null;let i=ks.findIndex(k=>k[0]>t);const[a,z]=i<0?[ks.at(-1),ks.at(-1)]:[ks[Math.max(0,i-1)],ks[i]],f=a===z?0:Math.max(0,(t-a[0])/(z[0]-a[0]));
 return Array.isArray(a[1])?a[1].map((v,k)=>v+(z[1][k]-v)*f):a[1]+(z[1]-a[1])*f}
const times=(len,step=.1)=>{const n=Math.max(8,Math.round(len/step));return[...Array(n+1)].map((_,i)=>f4(len*i/n))};
const bake=(ts,f)=>ts.map(t=>[t,f(t)]);

export function animate(m,t){
 const D=t==3,have=D?6:HAVE[t],rx=D?0:-[-4,-20,9][t],piv=n=>find(m,n).pivot;
 /** An arm held at an absolute angle: forward X and outward O, whatever its rest is. */
 const arm=(n,s,X,O)=>[X-rx,0,s*(O-have)];
 const arms=(list,sideFilter)=>Object.fromEntries(sides.filter(([n])=>!sideFilter||n==sideFilter).map(([n,s])=>['arm_'+n,{r:list.map(([tm,X,O])=>[tm,X==null?[0,0,0]:arm(n,s,X,O)])}]));
 const fore=list=>Object.fromEntries(sides.map(([n,s])=>['forearm_'+n,{r:list.map(([tm,x,straight])=>[tm,[x,0,t==2?-s*128*straight:0]])}]));
 const covers=list=>Object.fromEntries(sides.map(([n,s])=>['cover_'+n,{r:list.map(([tm,a])=>[tm,[0,-s*a,0]])}]));
 const A={},add=(name,length,loop,keys,o={})=>A[name]={length,loop,keys,...o};

 // ---- walk: a glide of two unlike steps, the second shorter and late
 if(!D){const T=[.8,.95,1.1][t],sw=[28,26,24][t],hip=HIP[t],c=[.58,.55,.6][t]*T,rad=Math.PI/180,drop=a=>-hip*(1-Math.cos(a*rad));
  const ts=times(T,T/16),leg=s=>x=>{const first=x<c,f=first?x/c:(x-c)/(T-c);return s*(first?sw-2*sw*f:-sw+2*sw*f)};
  const swinging=s=>x=>(x<c)==(s<0);
  const w=x=>x<c?Math.PI*x/c:Math.PI*(1+(x-c)/(T-c));
  const walk={leg_left:{r:bake(ts,x=>[leg(1)(x),0,0])},leg_right:{r:bake(ts,x=>[leg(-1)(x),0,0])},
   body:{p:bake(ts,x=>[0,-Math.abs(Math.cos(w(x)))*[.6,.3,.2][t],0]),r:bake(ts,x=>[0,Math.sin(w(x))*[4,2,2][t],Math.cos(w(x))*[2.5,.8,1.2][t]])},
   torso:{r:bake(ts,x=>[-[3,2,4][t]-Math.abs(Math.sin(w(x)))*[2,1,2][t],0,0])},head:{r:bake(ts,x=>[[3,2,4][t],-Math.sin(w(x))*[4,2,2][t],-Math.cos(w(x))*[2,.6,1][t]])},
   skirt_front:{r:bake(ts,x=>[Math.abs(leg(1)(x))*.85,0,0])},skirt_back:{r:bake(ts,x=>[-Math.abs(leg(1)(x))*.7,0,0])},
   stole_left:{r:bake(ts,x=>[6+Math.abs(Math.sin(w(x)-.7))*8,0,Math.sin(w(x)-.7)*3])},stole_right:{r:bake(ts,x=>[6+Math.abs(Math.cos(w(x)-.7))*8,0,Math.sin(w(x)-1.2)*3])},
   arm_left:{r:bake(ts,x=>[[-9,-3,-4][t]*Math.sin(w(x)-.9),0,0])},arm_right:{r:bake(ts,x=>[[9,4,3][t]*Math.sin(w(x)-1.4),0,0])}};
  if(t==2)Object.assign(walk,{tail_left:{r:bake(ts,x=>[9,0,Math.sin(w(x)-1)*6])},tail_right:{r:bake(ts,x=>[9,0,Math.sin(w(x)-1.6)*5])}});
  // the jerk: a novice catches his foot, the others tip their heads and hold them there
  const j=(x,a,b)=>x>=a*T&&x<=b*T?1:0;walk.head.r=walk.head.r.map(([x,v])=>[x,[v[0],v[1],v[2]+j(x,.55,.8)*[9,16,-12][t]]]);
  add('walk',T,'loop',walk);m.anims={...m.anims,walk:A.walk};
  for(const[n,sg]of[['left',-1],['right',1]])floor(m,'walk','leg_'+n,ts,x=>swinging(sg==-1?1:-1)(x)?Math.sin((x<c?x/c:(x-c)/(T-c))*Math.PI)*[1.6,1.2,.9][t]:0)}

 // ---- attack: the hand rises, waits, and drops at once
 add('attack',.9,'once',{...arms([[0],[.25,95,18],[.4,105,20],[.48,38,10],[.66,40,10],[.9]],'right'),
  forearm_right:R([0,0,0,0],[.3,34,0,t==2?-90:0],[.4,38,0,t==2?-90:0],[.48,-4,0,t==2?-100:0],[.66,-4,0,t==2?-100:0],[.9,0,0,0]),hand_right:R([0,0,0,0],[.4,-30,0,0],[.48,42,0,0],[.66,40,0,0],[.9,0,0,0]),
  torso:R([0,0,0,0],[.4,5,-8,0],[.48,-11,9,0],[.66,-10,8,0],[.9,0,0,0]),head:R([0,0,0,0],[.4,-4,6,0],[.48,9,-7,14],[.66,9,-7,14],[.9,0,0,0]),
  skirt_front:R([0,0,0,0],[.48,5,0,0],[.9,0,0,0])});

 // ---- cast (vanilla fangs, vexes, wololo): arms up, the book open, a slow sway and one twitch
 {const up=[152,146,158,148][t],L=2.6,s=(a,b)=>[[0,a,0],[.65,a-4,3],[1.3,a,0],[1.75,a-3,-2],[1.83,a+9,0],[2.05,a+9,0],[L,a,0]].map(([tm,X,d])=>[tm,X,up+d]);
  add('cast',L,'loop',{...arms(s(-8)),...fore([[0,-8,1],[1.75,-12,1],[1.83,-2,1],[2.05,-2,1],[L,-8,1]]),
   hand_left:R([0,0,0,0],[.9,-24,30,0],[1.75,-14,8,0],[1.83,32,0,0],[L,0,0,0]),hand_right:R([0,-20,-25,0],[.9,0,0,0],[1.75,-10,-8,0],[1.83,30,0,0],[L,-20,-25,0]),
   torso:R([0,t==1?14:3,0,0],[1.3,t==1?17:6,0,0],[L,t==1?14:3,0,0]),head:R([0,8,0,0],[1.3,12,0,0],[1.75,10,0,0],[1.83,6,0,[14,-18,16,-18][t]],[2.3,6,0,[14,-18,16,-18][t]],[L,8,0,0]),
   ...covers([[0,52],[1.75,56],[1.83,28],[2.1,54],[L,52]]),skirt_back:R([0,3,0,0],[1.3,6,0,0],[L,3,0,0]),stole_left:R([0,3,0,0],[1.3,6,0,-2],[L,3,0,0]),stole_right:R([0,4,0,0],[1.3,2,0,2],[L,4,0,0])})}

 // ---- hurt: it barely notices. The head tips; halo and chains answer late
 add('hurt',.4,'once',{head:R([0,0,0,0],[.07,7,0,11],[.22,6,0,10],[.4,0,0,0]),torso:R([0,0,0,0],[.1,3,0,0],[.4,0,0,0]),
  stole_left:R([0,0,0,0],[.15,9,0,-4],[.4,0,0,0]),stole_right:R([0,0,0,0],[.2,7,0,4],[.4,0,0,0])});

 // ---- fang_cross: arms out to the four lines, held, then everything drops at the strike
 if(t>=2){add('fang_cross',1.9,'once',{...arms([[0],[.45,0,62],[.85,0,88],[1.08,-12,102],[1.2,34,58],[1.55,32,60],[1.9]]),
  ...fore([[0,0,0],[.85,0,1],[1.08,-18,1],[1.2,22,1],[1.55,20,1],[1.9,0,0]]),
  torso:R([0,0,0,0],[.85,6,0,0],[1.08,9,0,0],[1.2,-15,0,0],[1.55,-14,0,0],[1.9,0,0,0]),head:R([0,0,0,0],[.85,10,0,0],[1.08,14,0,0],[1.2,-6,0,15],[1.55,-6,0,15],[1.9,0,0,0]),
  ...covers([[0,0],[.85,40],[1.08,62],[1.2,0],[1.9,0]]),stole_left:R([0,0,0,0],[1.08,2,0,0],[1.28,18,0,-5],[1.9,0,0,0]),stole_right:R([0,0,0,0],[1.08,2,0,0],[1.32,15,0,5],[1.9,0,0,0]),
  skirt_back:R([0,0,0,0],[1.2,0,0,0],[1.35,-9,0,0],[1.9,0,0,0])})}

 // ---- rusted_halo: the halo tips flat over the head, sinks to the waist whirling faster, bursts outward
 if(t>=2){const shards=()=>Object.fromEntries(SHARDS.map(([a,len,dy],i)=>{const c=Math.cos(a*Math.PI/180),s=Math.sin(a*Math.PI/180),far=9+(i*7%11),k=[1,1.07,1.15,1.25,1.34,1.42],f=[0,.34,.62,.84,.96,1];
  return['shard_'+i,{s:Sk([0,0],[.99,0],[1,1],[1.15,.95],[1.3,.7],[1.42,0],[1.7,0]),p:K([0,0,0,0],...k.map((x,j)=>[x,c*far*f[j],((i*5%9)-4)*f[j],s*far*f[j]]),[1.7,c*far,(i*5%9)-4,s*far]),
   r:K([0,0,0,0],[1,0,0,0],[1.42,(i%2?1:-1)*(14+i*3),(i%3-1)*30,(i%2?-1:1)*18],[1.7,0,0,0])}]}));
  const L=1.7,ts=[...new Set([...times(L,.05),1,1.2])].sort((a,b)=>a-b),h=piv('halo'),hip=piv('body')[1],top=piv('head')[1]+11;
  const sm=(a,b,x)=>{const k=Math.max(0,Math.min(1,(x-a)/(b-a)));return k*k*(3-2*k)},flat=x=>sm(0,.3,x)*(1-sm(1.35,L,x));
  const y=x=>top-(top-m.waist)*sm(.3,1,x),on=x=>sm(0,.3,x)*(1-sm(1.35,L,x));
  add('rusted_halo',L,'once',{halo:{p:bake(ts,x=>[-h[0]*on(x),(y(x)-h[1])*on(x),-h[2]*on(x)]),r:bake(ts,x=>[90*flat(x),x<1?720*Math.pow(x,2.4):720+sm(1,1.35,x)*40-sm(1.35,L,x)*40,0]),
     s:bake(ts,x=>x<=1||x>=1.6?1:x<1.04?1-(x-1)/.04:sm(1.45,1.6,x))},
    ...shards(),
    // the sinking ring would cut the pole
    ...(t==2?{banner:{p:K([0,0,0,0],[.25,0,0,4],[1.35,0,0,4],[L,0,0,0])}}:{}),
    ...arms([[0],[.3,10,118],[.85,6,138],[1,4,146],[1.08,-6,112],[1.35,-6,112],[1.7]]),...fore([[0,0,0],[.3,-10,1],[1.35,-10,1],[1.7,0,0]]),
    torso:R([0,0,0,0],[.85,-7,0,0],[1,-9,0,0],[1.08,9,0,0],[1.35,8,0,0],[1.7,0,0,0]),head:R([0,0,0,0],[.85,-14,0,0],[1,-16,0,0],[1.08,15,0,-12],[1.35,15,0,-12],[1.7,0,0,0]),
    stole_left:R([0,0,0,0],[1,0,0,0],[1.14,22,0,-8],[1.7,0,0,0]),stole_right:R([0,0,0,0],[1,0,0,0],[1.18,20,0,8],[1.7,0,0,0]),
    skirt_front:R([0,0,0,0],[1,0,0,0],[1.14,16,0,0],[1.7,0,0,0]),skirt_back:R([0,0,0,0],[1,0,0,0],[1.14,-18,0,0],[1.7,0,0,0])},{nolag:true})}

 // ---- single_verdict: one arm comes forward like the hand of a clock and does not leave; the halo ticks
 if(D){const L=5.1,tick=[[0,0,0,0]];for(let i=0;i<6;i++){const a=1.5+i*.5;tick.push([a,0,0,-30*i],[f4(a+.07),0,0,-30*(i+1)])}tick.push([4.5,0,0,-180],[L,0,0,-360]);
  const aim=point_(m),tremble=[...Array(13)].map((_,i)=>[f4(1.7+i*.23),...aim.arm.map((v,k)=>v+(k?0:(i%2?.5:-.5)*(i%3?1:.4)))]),arm_=aim.arm;
  add('single_verdict',L,'once',{arm_right:R([0,0,0,0],[.7,48,0,0],[1.25,84,arm_[1]*.5,arm_[2]*.5],[1.42,arm_[0]+32,arm_[1],arm_[2]],[1.5,...arm_],...tremble,[4.5,...arm_],[4.75,arm_[0]-6,arm_[1]*.6,arm_[2]*.6],[L,0,0,0]),
    ...arms([[0],[.9,6,52],[1.42,-4,74],[1.5,-14,62],[4.5,-14,62],[L]],'left'),
    forearm_right:R([0,0,0,0],[1.25,aim.fore-6,0,0],[1.5,aim.fore,0,0],[4.5,aim.fore,0,0],[L,0,0,0]),hand_right:R([0,0,0,0],[1.42,aim.hand-30,0,0],[1.5,aim.hand,0,0],[4.5,aim.hand,0,0],[L,0,0,0]),
    halo:{r:K(...tick)},torso:R([0,0,0,0],[1.25,6,7,0],[1.5,...HOLD],[4.5,...HOLD],[L,0,0,0]),head:R([0,0,0,0],[1.25,-6,0,0],[1.5,5,0,17],[4.5,5,0,17],[4.7,4,0,0],[L,0,0,0]),
    ...covers([[0,0],[.9,44],[1.42,60],[1.5,66],[4.5,66],[L,0]]),skirt_back:R([0,0,0,0],[1.5,-10,0,0],[4.5,-9,0,0],[L,0,0,0]),
    stole_left:R([0,0,0,0],[1.5,12,0,-3],[2.5,6,0,0],[3.5,10,0,-2],[4.5,7,0,0],[L,0,0,0]),stole_right:R([0,0,0,0],[1.5,10,0,3],[2.8,5,0,0],[3.8,9,0,2],[L,0,0,0])},{nolag:true})}

 // ---- blood_ward, while the server's mark is set: the threads beat like something feeding
 if(D&&has(m,'ward_threads'))add('blood_ward',2.4,'loop',{ward_threads:{s:[[0,.85],[.5,1],[1.2,.9],[1.3,1.3],[1.5,1.05],[2.4,.85]],r:K([0,0,0,0],[1.2,0,0,6],[1.3,0,0,-9],[2.4,0,0,0])}});

 if(!D){add('idle',m.anims.idle.length,'loop',Object.fromEntries(Object.entries(m.anims.idle.keys).filter(([k])=>!k.startsWith('chain_'))));
  add('death',2.6,'hold',death(m,t))}
 if(D)delete A.hurt; // the boss's own
 const all={...m.anims,...A};
 for(const[name,an]of Object.entries(A))finish(m,name,an);
 if(A.death){m.anims=all;const ts=times(2.6,.1);for(const b of['halo','book','stole_left','stole_right','leg_left','leg_right','skirt_right','skirt_left','ward_threads','arm_left','arm_right','girdle','body'])if(has(m,b))floor(m,'death',b,ts)}
 // The game takes a dead mob away after a second, so the whole fall has to fit into that.
 if(A.death){const k=DEATH_SECONDS/A.death.length;for(const ch of Object.values(A.death.keys))for(const c in ch)ch[c]=ch[c].map(([t,v])=>[f4(t*k),v]);A.death.length=DEATH_SECONDS}
 m.anims=D?all:A;return Object.keys(A)}

/** Raises a part, over each moment it would pass through the floor. With `plant`, the lowest point is put exactly at its height. */
function floor(m,name,bone,ts,plant){const keys=m.anims[name].keys,under=new Set([bone]);for(const b of m.bones)if(under.has(b.parent))under.add(b.name);
 const b=find(m,bone),par=find(m,b.parent),old=keys[bone]?.p,out=bake(ts,x=>{m.pose=m.sample(name,x);const low=Math.min(...m.quads().filter(q=>under.has(q.b)&&!q.b.startsWith('warn')).flatMap(q=>q.p.map(p=>p[1])));
  const o=at(old,x,m.anims[name].length)||[0,0,0],lift=plant?plant(x)-low:Math.max(0,-.2-low);let v=o;if(lift){const M=m.matrix(par),w=point(M,b.pivot.map((v,i)=>v+o[i]));w[1]+=lift;v=local(M,w).map((v,i)=>v-b.pivot[i])}m.pose=null;return v});
 keys[bone]={...keys[bone],p:out}}

/** It sinks to its knees, the cloth pooling; the head goes, then the halo and the book, a moment late. */
function death(m,t){const L=2.6,ts=times(L,.1),piv=n=>find(m,n).pivot,hip=piv('body')[1],drop=hip-5;
 const k=list=>x=>at(list,x);const down=k([[0,0],[.55,drop*.08],[.95,drop*.14],[1.08,drop*.55],[1.5,drop*.6],[1.85,drop*.95],[2,drop],[L,drop]]);
 const keys={body:{p:bake(ts,x=>[0,-down(x),0])},torso:R([0,0,0,0],[.95,7,0,-3],[1.08,-8,0,-4],[1.5,-10,0,-5],[2,-34,0,8],[2.2,-31,0,7],[L,-33,0,8]),
  head:R([0,0,0,0],[.6,16,0,0],[.95,18,0,0],[1.02,-22,0,22],[1.8,-24,0,24],[2.05,-40,0,30],[L,-36,0,28])};
 for(const[n,s]of sides)keys['leg_'+n]={p:bake(ts,x=>[0,-down(x),0]),r:bake(ts,x=>[86*Math.min(1,down(x)/drop),s*-8*Math.min(1,down(x)/drop),0]),s:bake(ts,x=>1-.45*Math.min(1,down(x)/drop))};
 m.anims.death={length:L,loop:'hold',keys};
 // whatever hangs is turned outward just far enough not to pass through the floor
 const hang=[['skirt_front',0,1],['skirt_back',0,-1],['skirt_left',2,-1],['skirt_right',2,1],['stole_left',0,1],['stole_right',0,1],['arm_left',0,1],['arm_right',0,1],['tail_left',0,1],['tail_right',0,1],['girdle',0,1]].filter(h=>has(m,h[0]));
 for(const[n,axis,sign]of hang){const under=new Set([n]);for(const b of m.bones)if(under.has(b.parent))under.add(b.name);
  let prev=0;keys[n]={r:bake(ts,x=>{const low=a=>{const v=[0,0,0];v[axis]=sign*a;keys[n]={r:[[0,v]]};m.pose=m.sample('death',x);return Math.min(...m.quads().filter(q=>under.has(q.b)).flatMap(q=>q.p.map(p=>p[1])))};
    let a=0,best=0,bl=-1e9;for(;a<=115;a+=3){const l=low(a);if(l>bl){bl=l;best=a}if(l>-.3)break}if(a>115)a=best;prev=Math.max(a,prev*.9);const v=[0,0,0];v[axis]=sign*prev;return v})};m.pose=null}
 const fall=(n,from,to,end,rot)=>{if(!has(m,n))return;const b=find(m,n),par=find(m,b.parent);
  keys[n]={p:bake(ts,x=>{const f=Math.max(0,Math.min(1,(x-from)/(to-from)));m.pose=m.sample('death',x);const M=m.matrix(par),w=point(M,b.pivot),g=end;const q=w.map((v,i)=>i==1?v+(g[i]-v)*f*f:v+(g[i]-v)*f);const l=local(M,q);m.pose=null;return f?l.map((v,i)=>v-b.pivot[i]):[0,0,0]}),
   r:bake(ts,x=>{const f=Math.max(0,Math.min(1,(x-from)/(to-from)));return rot.map(v=>v*f*f)})}};
 fall('halo',1.85,2.35,[-7,1,9],[-90,0,25]);fall('book',1.15,1.55,[9,3,-8],[80,0,0]);
 Object.assign(keys,Object.fromEntries(sides.map(([n,s])=>['cover_'+n,R([0,0,0,0],[1.45,0,0,0],[1.65,0,-s*75,0],[L,0,-s*70,0])])));
 delete m.anims.death;return keys}

/** Halo lag, flickering flames, and chains that reach wherever the book and the hands are. */
function finish(m,name,an){const{keys,length:L,loop}=an,dead=name=='death';if(name=='blood_ward')return;
 const ts=[...new Set([...times(L,L>3?.12:.08),...(keys.halo?.r||keys.halo?.p||[]).map(k=>k[0])])].sort((a,b)=>a-b),wrap=x=>loop=='loop'?((x%L)+L)%L:Math.max(0,x);
 m.anims={...m.anims,[name]:an};
 if(has(m,'halo')&&!an.nolag&&!dead){const sum=x=>{const a=at(keys.torso?.r,x)||[0,0,0],h=at(keys.head?.r,x)||[0,0,0],b=at(keys.body?.r,x)||[0,0,0];return a.map((v,i)=>v+b[i]+h[i]*.5)};
  const lag=Math.min(.16,L*.3),old=keys.halo||{};
  keys.halo={r:bake(ts,x=>{const was=sum(wrap(x-lag)),now=sum(x),o=at(old.r,x)||[0,0,0];return o.map((v,i)=>v+clamp((was[i]-now[i])*1.3,20))}),...(old.p?{p:old.p}:{}),...(old.s?{s:old.s}:{})}}
 // candles: never quite even, each on its own; they go out as it dies
 for(const b of m.bones)if(/^flame_/.test(b.name)){const i=+b.name.slice(6),step=.13,n=Math.max(3,Math.round(L/step));
  keys[b.name]={s:[...Array(n+1)].map((_,j)=>{const x=f4(L*j/n),h=Math.sin((j%n)*12.9898+i*78.233)*43758.5453,v=.72+.56*(h-Math.floor(h));return[x,dead?Math.max(0,v*Math.min(1,(1.9+i*.09-x)*4)):f4(v)]})}}
 const ct=times(L,L>3?.12:.08),piv=n=>find(m,n).pivot;
 if(has(m,'chain_0')&&has(m,'book')){const links=[...Array(9)].map(()=>[]),n=name;
  const foot=(()=>{const a=piv('chain_8'),b=piv('book');return[a[0],a[1],a[2]]})();
  for(const x of ct){for(let i=0;i<9;i++)delete keys['chain_'+i];m.pose=m.sample(n,x);
   const Mb=m.matrix(find(m,'body')),q=local(Mb,point(m.matrix(find(m,'book')),foot)),d=q.map((v,i)=>v-foot[i]);if(dead){const w=point(Mb,foot);if(w[1]<1)d[1]+=1-w[1]}
   links.forEach((c,i)=>{const f=(i+.5)/9,p=piv('chain_'+i),v=d.map(v=>v*f);const sway=dead?0:Math.sin(x/L*Math.PI*2*(L>3?3:1)-i*.5)*Math.sin(f*Math.PI)*.6;v[0]+=sway;
     const low=point(Mb,p.map((w,k)=>w+v[k]))[1];if(low<1)v[1]+=1-low;c.push([x,v])});m.pose=null}
  links.forEach((p,i)=>keys['chain_'+i]={p})}
 for(const B of m.binds||[]){const out=B.links.map(()=>({p:[],r:[]})),prev=B.links.map(l=>l.r);
  for(const x of ct){for(const l of B.links)delete keys[l.name];m.pose=m.sample(name,x);const T=m.matrix(find(m,'torso')),H=local(T,point(m.matrix(find(m,'hand_'+B.n)),B.hand));
   const P={A:B.A.slice(),H,C:B.C.slice()};if(dead){for(const k of['A','C']){const w=point(T,P[k]);if(w[1]<1){w[1]=1;P[k]=local(T,w)}}}
   const cache={};B.links.forEach((l,j)=>{const key=l.from+l.to,path_=cache[key]||(cache[key]=path(P[l.from],P[l.to],l.k,l.sag));const q=path_[l.i];
    const r=q.r.map((v,k)=>v-360*Math.round((v-prev[j][k])/360));prev[j]=r;let p=q.p;if(dead){const w=point(T,p);if(w[1]<1){w[1]=1;p=local(T,w)}}
    out[j].p.push([x,p.map((v,k)=>v-l.p[k])]);out[j].r.push([x,r.map((v,k)=>v-l.r[k])])});m.pose=null}
  B.links.forEach((l,j)=>keys[l.name]=out[j])}}
