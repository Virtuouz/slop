// Animations of the spider's looks from Leather to Diamond. Feet are solved onto the ground: a foot that bears weight
// moves back exactly as fast as the spider goes forward, and each leg keeps its own time and tries the ground first.
// The stolen face hardly ever moves. When it does, it is late, or from underneath.
const TAU=Math.PI*2,sides=[[1,'right'],[-1,'left']];
export const SPEED=64; // pixels a second: a spider after someone, about 4 blocks a second
const GATHER=moves=>Object.fromEntries(moves.map(n=>[n,[['silk_a'],['silk_b']]]));
/** What the game reads besides the model. Bones under "show" are hidden otherwise. */
export const SETTINGS=[0,1,2,3].map(t=>({size:[1,1.1,1.3,1.6][t],
 ...(t==2?{strikes:{silk_strand:1,snare_leap:1.5},warnings:GATHER(['silk_strand','snare_leap'])}:t==3?{strikes:{ceiling_drop:1.5},warnings:GATHER(['silk_strand','snare_leap','ceiling_drop']),
  parts:{brood_wrap:{show:['wrap']},wrap_torn:{show:['rags']},playing_ceiling_drop:{show:['dragline']}}}:{}),
 // blocks a second that the walk and the climb were made for, at each look's own size
 speeds:{walk:SPEED/16,climb:SPEED/16},
 tracking:{bone:'mask',range:8,yaw:30,pitch:15}}));

const clamp=(v,a,b)=>Math.max(a,Math.min(b,v)),ease=u=>{u=clamp(u,0,1);return u*u*(3-2*u)};
/** Keys [time, value] with soft starts and stops. */
const path=(keys)=>t=>{let i=keys.findIndex(k=>k[0]>t);if(i<0)return keys.at(-1)[1];if(!i)return keys[0][1];const[a,va]=keys[i-1],[b,vb]=keys[i],u=ease((t-a)/(b-a));
 return Array.isArray(va)?va.map((v,j)=>v+(vb[j]-v)*u):va+(vb-va)*u};
const bump=(t,a,b)=>t>a&&t<b?Math.sin((t-a)/(b-a)*Math.PI):0;

export function animate(m,t){
 const has=b=>m.bones.some(x=>x.name==b),bone=b=>m.bones.find(x=>x.name==b);
 const app=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
 m.pose=null;const quads=m.quads();
 // ---- the six walking legs: where each claw ends
 const LEGS=[];for(const[s,n]of sides)for(const i of[1,2,3]){const name=`leg_${i}_${n}`,P=quads.filter(q=>q.b==name+'_foot').flatMap(q=>q.p);
  const low=Math.min(...P.map(p=>p[1])),at=P.filter(p=>p[1]<low+.6),tip=[0,1,2].map(j=>at.reduce((a,p)=>a+p[j],0)/at.length);
  LEGS.push({name,s,i,tip,stump:!m.bones.find(b=>b.name==name+'_foot').cubes.some(c=>c.name=='claw')});}
 const worst={err:0};
 /** Turns hip and knee until the claw is where it should be. */
 const solve=(leg,body,want,foot,x)=>{const f=a=>{m.pose={body,[leg.name]:{r:[0,a[0],a[1]]},[leg.name+'_lower']:{r:[0,0,a[2]]},[leg.name+'_foot']:{r:[0,0,foot]}};return app(m.matrix(bone(leg.name+'_foot')),leg.tip)};
  let a=[...x],mu=.3;const dist=p=>Math.hypot(...p.map((v,i)=>v-want[i])),W=.03,cost=(p,a)=>Math.hypot(dist(p),...a.map(v=>v*W));let p=f(a),d=cost(p,a);
  for(let it=0;it<30&&dist(p)>.05;it++){const J=[0,1,2].map(k=>{const b=[...a];b[k]+=.5;return f(b).map((v,i)=>(v-p[i])/.5)}); // columns
   const A=[0,1,2].map(r=>[0,1,2].map(c=>J[r].reduce((n,v,i)=>n+v*J[c][i],0)+(r==c?mu*.1+W*W:0))),g=[0,1,2].map(r=>J[r].reduce((n,v,i)=>n+v*(want[i]-p[i]),0)-W*W*a[r]);
   const det=M=>M[0][0]*(M[1][1]*M[2][2]-M[1][2]*M[2][1])-M[0][1]*(M[1][0]*M[2][2]-M[1][2]*M[2][0])+M[0][2]*(M[1][0]*M[2][1]-M[1][1]*M[2][0]),D=det(A);if(!D)break;
   const step=[0,1,2].map(c=>det(A.map((row,r)=>row.map((v,k)=>k==c?g[r]:v)))/D),b=a.map((v,i)=>clamp(v+clamp(step[i],-12,12),-110,110)),q=f(b),e=cost(q,b);
   if(e<d){a=b;p=q;d=e;mu*=.5}else mu=mu*4+.1;if(mu>1e5)break}
  m.pose=null;if(process.env.DBG&&d>1.5)console.log('   far',leg.name,d.toFixed(1),JSON.stringify(want.map(v=>Math.round(v))),JSON.stringify(a.map(v=>Math.round(v))));
  d=dist(p);worst.err=Math.max(worst.err,d);return a};
 /** frame(time) -> {body:{p,r}, feet:{leg:{d:[out,up,back], at:[x,y,z], foot}}, bones:{name:{r,p,s}}}. Legs are solved if feet is given. */
 const low=body=>{m.pose={body};const y=Math.min(...m.quads().filter(q=>/^(leg_|jaw_)/.test(q.b)).flatMap(q=>q.p.map(p=>p[1])));m.pose=null;return y};
 const build=(len,n,frame,{loop='loop',grounded=false}={})=>{const K={},warm={};const push=(b,c,time,v)=>{if(has(b))((K[b]??={})[c]??=[]).push([time,v])};
  for(let k=0;k<=n;k++){const time=+(len*k/n).toFixed(4),F=frame(time),body={p:[...F.body?.p??[0,0,0]],r:F.body?.r??[0,0,0]};
    if(grounded){const y=low(body);if(y<0)body.p[1]=+(body.p[1]-y).toFixed(3);}
   if(F.body){push('body','p',time,body.p);push('body','r',time,body.r);}
   for(const[b,ch]of Object.entries(F.bones??{}))for(const[c,v]of Object.entries(ch))push(b,c,time,v);
   if(F.feet)for(const leg of LEGS){const e=F.feet[leg.name]??{},d=e.d??[0,0,0];
    if(leg.stump){ // carried: it only twitches
     push(leg.name,'r',time,e.r??[0,0,leg.s*Math.sin(time/len*TAU*3)*5]);push(leg.name+'_lower','r',time,[0,0,leg.s*bump(time/len,.4,.5)*14]);continue;}
    const want=e.at??[leg.tip[0]+leg.s*d[0],leg.tip[1]+d[1],leg.tip[2]+d[2]];
    let a=solve(leg,body,want,(e.foot??0)*leg.s,warm[leg.name]??[0,0,0]);warm[leg.name]=a;
    push(leg.name,'r',time,[0,+a[0].toFixed(2),+a[1].toFixed(2)]);push(leg.name+'_lower','r',time,[0,0,+a[2].toFixed(2)]);push(leg.name+'_foot','r',time,[0,0,(e.foot??0)*leg.s]);}}
  return{length:len,loop,keys:K,err:(()=>{const e=worst.err;worst.all=Math.max(worst.all??0,e);worst.err=0;return +e.toFixed(1)})()}};
 // ---- the face stays where it is, whatever carries it
 const hold=(A,off=()=>[0,0,0],turnBy=()=>[0,0,0],n=48,follow=0)=>{const b=bone('mask_hold');m.pose=null;const home=app(m.matrix(b),b.pivot),K={p:[],r:[]};
  m.anims.tmp=A;for(let k=0;k<=n;k++){const x=+(A.length*k/n).toFixed(4),P=m.sample('tmp',x);delete P.mask_hold;m.pose=P;
   const M=m.matrix(bone(b.parent)),now=app(m.matrix(b),b.pivot),o=off(x),d=home.map((v,i)=>(v+o[i]-now[i])*(1-follow)),tr=turnBy(x);
   K.r.push([x,[0,1,2].map(i=>+(tr[i]-(P.body?.r?.[i]||0)).toFixed(2))]);
   K.p.push([x,[0,1,2].map(i=>+(M[i]*d[0]+M[4+i]*d[1]+M[8+i]*d[2]).toFixed(3))]);m.pose=null}
  delete m.anims.tmp;A.keys.mask_hold=K;return A};

 const hy=[8,9,11,14][t],[W,H]=[[12,14],[12,13],[13,16],[16,20]][t];
 const tips=Object.fromEntries(LEGS.map(l=>[l.name,l.tip]));
 /** A lid that is slow: the eye under it shows from a to b. */
 const eye=(x,a,b)=>({p:[0,0,x>=a&&x<b?-.8:x>=a-.12&&x<a?-.8*(x-a+.12)/.12:0]});
 const eyes=(x,l,r)=>({lid_left:eye(x,...l),lid_right:eye(x,...r)});
 /** Gold: something under the skin pushes, one place after another. amount(i) in pixels. */
 const bulges=amount=>Object.fromEntries([0,1,2,3,4,5,6].map(i=>['bulge_'+i,{p:[0,0,-amount(i)*.8],s:1+amount(i)*.3}]));
 const jaws=open=>Object.fromEntries(sides.map(([s,n])=>['jaw_'+n,{r:[-open*.4,0,s*open]}]));
 const long=t>=2;
 /** The warning: fangs out past the face and apart, until the strike. a..b: opening, c: the strike. */
 const fangs=(x,a,b,c)=>{const k=path([[0,0],[a,0],[b,1],[c-.04,1.08],[c+.08,0],[99,0]])(x);return Object.fromEntries(sides.map(([s,n])=>['jaw_'+n,{r:[-k*14,0,s*k*58],p:[s*k*2.2,-k*.5,-k*3]}]))};
 /** and the stolen face pulled tight over what is under it. */
 const taut=(A,a,c)=>{const s=path([[0,1],[a,1],[c-.06,1.11],[c+.05,.97],[c+.25,1],[99,1]]);A.keys.mask_hold.s=[...Array(61)].map((_,i)=>{const x=+(A.length*i/60).toFixed(4);return[x,+s(x).toFixed(3)]});};
 /** The front pair. lift: up, fwd: reaching, wide: apart, curl: the last joints. Per side. */
 const feelers=f=>Object.fromEntries(sides.flatMap(([s,n])=>{const{lift=0,fwd=0,wide=0,curl=0,tip=0}=f(s);
  return[['blade_'+n,{r:[lift,s*wide-s*fwd*.3,0]}],['blade_'+n+'_lower',{r:[curl+fwd*.5,0,0]}],...(long?[['blade_'+n+'_tip',{r:[tip,0,0]}]]:[])]}));
 const abdomen=(rx,ry=0,s=1)=>({abdomen:{r:[rx,ry,0],s}});
 const stumpSide=LEGS.find(l=>l.stump)?.s??0;
 m.anims={};

 // ---- idle: it waits. One leg, then another, tries the ground and is put back
 {const len=[6,6.4,7,8][t];
  const tries={leg_1_left:[.08,.2],leg_2_right:[.34,.42],leg_1_right:[.55,.7],leg_3_left:[.78,.84]};
  const dab=u=>path([[0,[0,0,0]],[.3,[.8,3.5,-3.5]],[.45,[.8,.3,-4]],[.55,[.8,1.8,-4]],[.68,[.8,.1,-3.8]],[.8,[.8,.1,-3.8]],[.9,[.4,2,-1.5]],[1,[0,0,0]]])(u);
  m.anims.idle=hold(build(len,70,x=>{const u=x/len,feet=Object.fromEntries(Object.entries(tries).map(([n,[a,b]])=>[n,{d:u>a&&u<b?dab((u-a)/(b-a)):[0,0,0]}]));
   const br=(1-Math.cos(u*TAU*2))/2,w=Math.sin(u*TAU);
   return{body:{p:[w*.3,-br*[.5,.6,.7,1][t],0],r:[0,0,w*.6]},feet,bones:{...abdomen(-br*2,w*1.5,1+br*[.02,.02,.03,.05][t]),
    ...feelers(s=>{const k=s>0?bump(u,.18,.42)+bump(u,.66,.72):bump(u,.5,.62)+bump(u,.88,.96);return{lift:k*(long?6:10),fwd:k*8,curl:-k*10,tip:s>0?bump(u,.3,.34)*22+bump(u,.36,.4)*16:bump(u,.58,.63)*20}}),
    ...jaws(bump(u,.46,.5)*14+bump(u,.52,.56)*14),
    ...(t==1?bulges(i=>bump(u,.12+i*.11,.24+i*.11)*(i%3==1?1.4:.9)):eyes(x,[len*.62,len*.8],[len*.69,len*.8])),
    ...(t==3?{lips:{p:[0,-bump(u,.7,.92)*2,0]}}:{}),
    cocoon_a:{r:[w*3,0,w*2]},cocoon_b:{r:[-w*3,0,br*4]},hand:{r:[bump(u,.4,.45)*24+bump(u,.47,.52)*18,0,0]},shroud:{r:[w,0,0]}}}}),
   undefined,undefined,70);}

 // ---- walk. Stance: back at the speed of the ground. Swing: forward, then try the spot before trusting it
 {const T=[.36,.44,.5,.6][t],len=+(2*T).toFixed(4),rise=[3,3.5,4,5.5][t];
  const gait={leg_1_right:[0,.55],leg_2_right:[.52,.62],leg_3_right:[.07,.58],leg_1_left:[.46,.6],leg_2_left:[.03,.66],leg_3_left:[.57,.55]};
  if(t==3)Object.assign(gait,{leg_1_right:[0,.68],leg_2_right:[.3,.72],leg_3_right:[.66,.66],leg_1_left:[.5,.7],leg_2_left:[.83,.66],leg_3_left:[.17,.72]});
  const foot=(x,n)=>{let[ph,duty]=gait[n];const u=(x/T+ph)%1,travel=SPEED*T*duty;const v=SPEED;
   // Gold hesitates with one leg, Iron is careful with its front ones
   const careful=(t==1&&n=='leg_2_right')||(t==2&&n.startsWith('leg_1'));
   if(u<duty)return{d:[0,0,-travel/2+v*u*T]};
   const q=(u-duty)/(1-duty),test=careful?.45:.28,end=-travel/2-v*test*(1-duty)*T;
   if(q<1-test){const a=q/(1-test);return{d:[Math.sin(a*Math.PI)*1.2,Math.sin(a*Math.PI*.82)*rise*(1+.25*((ph*7)%1)),travel/2+(end-travel/2)*ease(a)],foot:-bump(a,.2,1)*10}}
   const a=(q-(1-test))/test;return{d:[0,path([[0,rise*.54],[.3,.15],[.62,careful?2.4:1.5],[1,0]])(a),end+(-travel/2-end)*a],foot:bump(a,0,.6)*8}};
  const body=x=>{const a=x/len*TAU;return{p:[Math.sin(a)*.4,-.4*(t==3?1:.5)+Math.abs(Math.sin(a*2+.7))*[.7,.8,.6,.4][t],0],r:[0,Math.sin(a+1)*[3,3,2,1.5][t],stumpSide*1.5+Math.sin(a*2)*[2,1.5,1,2][t]]}};
  m.anims.walk=hold(build(len,[32,36,40,48][t],x=>{const a=x/len*TAU;return{body:body(x),feet:Object.fromEntries(LEGS.map(l=>[l.name,foot(x,l.name)])),
   bones:{...abdomen(Math.sin(a*2-1.2)*2.5,-Math.sin(a-1)*4),...feelers(s=>{const w=Math.sin(a+(s>0?0:2.3));return{lift:Math.max(0,w)*(long?8:14),fwd:w*7,curl:-Math.max(0,w)*10,tip:Math.max(0,Math.sin(a*2+(s>0?1:3)))*14}}),
    cocoon_a:{r:[Math.cos(a*2)*5,0,Math.sin(a*2)*6]},cocoon_b:{r:[-Math.sin(a*2)*7,0,Math.cos(a*2)*7]},hand:{r:[Math.cos(a)*12,0,Math.sin(a)*8]},shroud:{r:[Math.cos(a)*1.5,0,Math.sin(a)*2]}}}}));}

 // ---- attack: the front goes up, it drops onto you, the fangs close. Legs are left to whatever they are doing
 {const B=path([[0,[0,0,0]],[.18,[0,1.5,2]],[.27,[0,-1,-4]],[.34,[0,-1,-4]],[.55,[0,0,0]]]),R=path([[0,0],[.18,11],[.27,-7],[.36,-6],[.55,0]]);
  const up=path([[0,0],[.18,1],[.27,-.25],[.4,-.2],[.55,0]]),J=path([[0,0],[.16,24],[.26,30],[.3,-6],[.42,-4],[.55,0]]);
  m.anims.attack=hold(build(.55,22,x=>({body:{p:B(x),r:[R(x),0,0]},bones:{...abdomen(-R(x)*.6),...jaws(J(x)),...feelers(s=>({lift:up(x)*(long?34:30),wide:up(x)*16,curl:-up(x)*20,tip:up(x)*24})),
    ...(t==1?bulges(i=>bump(x,.2+i*.015,.45+i*.015)*1.3):eyes(x,[.42,.56],[9,9]))}}),{grounded:true}),undefined,undefined,22,1);}

 // ---- hurt: flinch. An eye opens after it is over
 {const K=path([[0,0],[.07,1],[.2,.35],[.5,0]]);
  m.anims.hurt=hold(build(.5,20,x=>({body:{p:[K(x)*.6,K(x)*-.3,K(x)*2],r:[K(x)*5,0,K(x)*-2]},bones:{...abdomen(-K(x)*8,K(x)*6),...jaws(K(x)*22),
    ...feelers(s=>({lift:K(x)*18,wide:K(x)*(s>0?14:6),curl:K(x)*-22,tip:K(x)*30})),...(t==1?bulges(i=>i%2?bump(x,.28,.5)*1.4:-bump(x,.1,.3)*.5):eyes(x,[.3,.5],[9,9]))}}),{grounded:true}),undefined,undefined,20,1);}

 // ---- death, within the second the game gives it: the body drops and the legs fold in, the face holds its place, then slides off
 {const belly=Math.min(...quads.filter(q=>!/^(leg|blade|root|shell|wrap|rags)/.test(q.b)).flatMap(q=>q.p.map(p=>p[1]))),drop=Math.max(2,belly),D=path([[0,0],[.12,-.15],[.4,1],[1,1]]),C=path([[0,0],[.18,0],[.75,1],[1,1]]),F=path([[0,0],[.62,0],[.92,1],[1,1]]);
  m.anims.death=build(.9,27,x=>({body:{p:[0,-drop*D(x),0],r:[-D(x)*3,0,D(x)*(stumpSide||1)*7]},
   feet:Object.fromEntries(LEGS.map((l,k)=>{const c=C(clamp(x*1.0-(k%3)*.04,0,1)),at=[l.tip[0]*(1-c*.5),l.tip[1]+c*(1+(k%2)*2)+bump(x,.2+k*.05,.7+k*.05)*4,l.tip[2]*(1-c*.25)];
    return[l.name,{at,r:[0,0,l.s*c*30]}]})),
   bones:{...abdomen(D(x)*10,0,1-C(x)*.08),...jaws(C(x)*26),...feelers(s=>({lift:C(x)*(long?26:30),wide:-C(x)*18,curl:-C(x)*75+bump(x,.7,.85)*(s>0?18:0),tip:-C(x)*40})),
    ...(t==1?bulges(i=>bump(x,.55+i*.04,.75+i*.04)*1.6):eyes(x,[.82,9],[.94,9]))}}),{loop:'once'});
  // the face: still, until it has nothing to hang from
  const fall=(H*.1+[3,4,5,7][t]);hold(m.anims.death,x=>[0,-fall*F(x)**2,-2*F(x)],x=>[-28*F(x)**2,0,9*F(x)],27);}

 // ---- climb: the same walk, head up on the wall. The face turns over onto its back and stays upright
 {const w=m.anims.walk,keys=Object.fromEntries(Object.entries(w.keys).filter(([b])=>b!='mask_hold')),half=11.2*[1,1.1,1.3,1.6][t];
  const mk=bone('mask_hold'),target=[0,hy+[5,5,7,9][t]+mk.pivot[1]*.35,-2],d=target.map((v,i)=>v-mk.pivot[i]);
  keys.root={r:[[0,[90,0,0]]],p:[[0,[0,Math.round(11+t*4),-Math.round(half)]]]};keys.mask_hold={r:[[0,[90,180,0]]],p:[[0,d]]};
  m.anims.climb={length:w.length,loop:'loop',keys};}

 if(t<2)return done();
 // ---- silk_strand (strikes at 1): it rears, draws a thread out between its front pair, holds its breath, spits
 {const R=path([[0,0],[.6,16],[.7,17],[.96,19],[1.04,-9],[1.25,-4],[1.7,0]]),Z=path([[0,[0,0,0]],[.6,[0,1.5,2.5]],[.96,[0,2,3]],[1.04,[0,-.5,-3]],[1.2,[0,0,1]],[1.7,[0,0,0]]]);
  const pull=path([[0,0],[.25,0],[.7,1],[.96,1],[1.06,-.3],[1.4,0],[1.7,0]]);
  m.anims.silk_strand=hold(build(1.7,51,x=>({body:{p:Z(x),r:[R(x),0,x>.75&&x<1?Math.sin(x*90)*.6:0]},feet:{leg_1_left:{d:[1.5*ease(x/.6)*(1-ease((x-1.3)/.4)),0,0]},leg_1_right:{d:[1.5*ease(x/.6)*(1-ease((x-1.3)/.4)),0,0]}},
    bones:{...abdomen(-R(x)*.9,0,1+path([[0,0],[.9,.07],[1.05,-.03],[1.7,0]])(x)),...fangs(x,.15,.45,1),
     ...feelers(s=>({lift:pull(x)*26,wide:pull(x)*26,curl:-pull(x)*34,tip:pull(x)*30+bump(x,.3+(s>0?0:.15),.55+(s>0?0:.15))*26})),
     ...eyes(x,[1.22,1.55],[1.3,1.55])}})),undefined,undefined,51,1);}
 // ---- snare_leap (strikes at 1.5, lands at 2.1): it sinks, points the way with one claw after another, goes
 {const Y=path([[0,[0,0,0]],[.7,[0,-hy*.2,2.5]],[1.38,[0,-hy*.26,4]],[1.5,[0,-hy*.2,2]],[1.62,[0,3.5,-3]],[1.95,[0,2,-1]],[2.1,[0,-hy*.24,0]],[2.5,[0,0,0]]]);
  const R=path([[0,0],[.7,-5],[1.38,-9],[1.62,14],[1.95,-6],[2.1,-3],[2.5,0]]),air=path([[0,0],[1.5,0],[1.66,1],[1.9,1],[2.1,0],[2.5,0]]),swing=path([[0,0],[1.5,0],[1.68,1],[1.86,.2],[2,-1],[2.1,0],[2.5,0]]);
  m.anims.snare_leap=hold(build(2.5,75,x=>{const feet={};
    for(const l of LEGS){const i=l.i,point=i==1?bump(x,.4+(l.s>0?0:.35),1.0+(l.s>0?0:.35)):0;
     feet[l.name]={d:[air(x)*-1.5+(i==1?0:.8*ease(x/.7)*(1-ease((x-2.2)/.3))),air(x)*(3+i)+point*6,swing(x)*(i==1?7:9)-point*5],foot:-air(x)*18}}
    return{body:{p:Y(x),r:[R(x),0,x>1.05&&x<1.45?Math.sin(x*80)*.8:0]},feet,bones:{...abdomen(path([[0,0],[1.3,-16],[1.6,12],[2.1,-10],[2.5,0]])(x)),...fangs(x,.55,.95,1.5),
     ...feelers(s=>({lift:path([[0,0],[1,6],[1.4,-4],[1.65,34],[2.1,-6],[2.5,0]])(x),wide:air(x)*20,curl:-air(x)*24,tip:air(x)*30})),...eyes(x,[2.3,2.45],[9,9])}}}),undefined,undefined,75,1);}
 taut(m.anims.silk_strand,.3,1);taut(m.anims.snare_leap,.6,1.5);
 if(t<3)return done();
 // ---- ceiling_drop (strikes at 1.5: gone; falls in sight from 3.6, lands at 4, as the server does it)
 {const R=path([[0,0],[.3,-4],[.6,30],[1.5,36],[3.55,36],[3.6,-12],[4,-10],[4.12,4],[4.6,0]]);
  const Y=path([[0,[0,0,0]],[.3,[0,-4,0]],[.6,[0,2,0]],[3.55,[0,2,0]],[3.6,[0,3,0]],[3.98,[0,1,0]],[4.08,[0,-7,0]],[4.25,[0,-6,0]],[4.6,[0,0,0]]]);
  const air=path([[0,0],[.45,0],[.85,1],[3.55,1],[3.6,1],[3.96,1],[4,0],[4.6,0]]),falling=x=>x>=3.55&&x<4,splay=path([[0,0],[4,0],[4.06,1],[4.3,1],[4.6,0]]);
  m.anims.ceiling_drop=hold(build(4.6,138,x=>{const feet={};
    for(const l of LEGS){const i=l.i,ph=x*7+i*2.1,a=air(x);let d; // both of a pair together
     if(falling(x))d=[2,6+i*1.5+Math.sin(x*30+i)*.6,(i-2)*5];                                   // open like a hand
     else d=[-l.tip[0]*l.s*[.5,.3,.5][i-1]*a,a*([17,9,3][i-1]+Math.max(0,Math.sin(ph))*3),a*[-2,0,4][i-1]]; // folded, pair over pair
     if(splay(x))d=[splay(x)*2.5,0,splay(x)*(i-2)*2.5];
     feet[l.name]={d,foot:a*(falling(x)?-20:25)}}
    return{body:{p:Y(x),r:[R(x),0,x<1.5&&x>.7?Math.sin(x*7)*4:0]},feet,bones:{...abdomen(path([[0,0],[.5,-24],[1.5,-20],[3.6,14],[4.1,-8],[4.6,0]])(x)),
     ...fangs(x,.1,.35,1.5),...(x>3.5?jaws(path([[3.5,0],[3.75,36],[4.02,36],[4.1,-6],[4.6,0]])(x)):{}),
     dragline:{r:[-R(x)-path([[0,0],[.5,-24],[1.5,-20],[3.6,14],[4.1,-8],[4.6,0]])(x),0,0]},
     ...feelers(s=>{const climb=x>.5&&x<3.5?Math.sin(x*7):0,open=path([[0,0],[3.55,0],[3.6,1],[4,1],[4.1,-.3],[4.6,0]])(x);
      return{lift:air(x)*30+climb*8+open*16,wide:air(x)*12+open*24,curl:-air(x)*30-climb*8,tip:air(x)*20+open*20}}),
     ...eyes(x,[4.25,4.55],[4.35,4.55]),lips:{p:[0,-bump(x,4.2,4.55)*2.5,0]},}}}),undefined,undefined,108,1);
  hang(m.anims.ceiling_drop,path([[0,0],[.3,0],[.8,1],[3.6,1],[3.98,0],[4.6,0]]));taut(m.anims.ceiling_drop,.4,1.5);}
 // ---- brood_wrap: shut in while it heals. Legs drawn up round it, the wrap turning, the body swelling inside
 {m.anims.brood_wrap=hold(build(2,40,x=>{const u=x/2,br=(1-Math.cos(u*TAU*2))/2,feet={};
    for(const l of LEGS)feet[l.name]={d:[-l.tip[0]*l.s*.32+Math.sin(u*TAU+l.i*2)*.4,0,-l.tip[2]*.2],foot:12};
    return{body:{p:[0,-5-br,0],r:[0,0,Math.sin(u*TAU)*1.5]},feet,bones:{...abdomen(-6-br*4,0,1+br*.07),...jaws(4),...feelers(()=>({lift:22,wide:-26,curl:-70-br*6,tip:-35})),
     wrap:{r:[0,Math.sin(u*TAU)*7,0],s:1+br*.035},hand:{r:[br*26,0,0]},lips:{p:[0,-br*.8,0]}}}}),undefined,undefined,40,1);}
 return done();
 function done(){unbury();return worst}
 /** The bundles hang: each line falls straight from where it is tied, and each body hangs upright from its line. */
 function hang(A,weight){const dir=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]),unit=v=>v.map(t=>t/Math.hypot(...v));
  m.anims.tmp=A;for(const[s,n]of[[-1,'a'],[1,'b']]){const top=bone('cocoon_'+n),end=bone('cocoon_'+n+'_body');if(!end)continue;
   const line=unit(end.pivot.map((v,i)=>v-top.pivot[i])),keys={[top.name]:[],[end.name]:[]},last={[top.name]:[0,0],[end.name]:[0,0]};
   for(let k=0;k<=72;k++){const x=+(A.length*k/72).toFixed(4),w=weight(x),P=m.sample('tmp',x);P[top.name]={r:[0,0,0]};P[end.name]={r:[0,0,0]};
    for(const[b,v,to]of[[top,line,unit([s*.55,-1,.25].map((t,i)=>t*w+line[i]*(1-w)))],[end,[0,-1,0],[0,-1,0]]]){let a=[...last[b.name]];
     const miss=a=>{P[b.name].r=[a[0],0,a[1]];m.pose=P;const d=dir(m.matrix(b),v);m.pose=null;return Math.hypot(...unit(d).map((t,i)=>t-to[i]))+Math.hypot(...a)*2e-5};
     let e=miss(a);for(let step=32;step>.5;step/=2)for(let moved=true;moved;){moved=false;for(const[i,d]of[[0,1],[0,-1],[1,1],[1,-1]]){const c=[...a];c[i]+=d*step;const f=miss(c);if(f<e-1e-6){a=c;e=f;moved=true}}}
     last[b.name]=a;const out=w>0?[+a[0].toFixed(2),0,+a[1].toFixed(2)]:[0,0,0];P[b.name].r=out;keys[b.name].push([x,out]);}}
   for(const[b,ks]of Object.entries(keys))A.keys[b]={r:ks};}
  delete m.anims.tmp;}
 /** Wherever a pose would put a finger or a feeler into the floor, it is lifted until it only touches. */
 function unbury(){const chain=b=>b.name.startsWith('blade_')||(b.parent&&b.parent.startsWith('blade_'));
  for(const[name,A]of Object.entries(m.anims)){if(name=='climb')continue;for(const[,n]of sides){const top='blade_'+n,ks=A.keys[top]?.r;if(!ks)continue;
    const parts=m.bones.filter(b=>chain(b)&&b.name.includes(n)),sub=Object.assign(Object.create(Object.getPrototypeOf(m)),{anims:m.anims,bones:m.bones.map(b=>parts.includes(b)?b:{...b,cubes:[]})});
    const low=()=>Math.min(...sub.quads().flatMap(q=>q.p.map(p=>p[1])));
    for(const k of ks){const P=m.sample(name,k[0]),base=[...k[1]];let best=null;
     for(const lift of[0,3,6,9,12,16,20,26,32,40,50,60])for(const dir of lift?[1,-1]:[1]){if(best)break;P[top].r=[base[0]+dir*lift,base[1],base[2]];sub.pose=P;if(low()>-.6)best=P[top].r;sub.pose=null;}
     if(best)k[1]=best.map(v=>+v.toFixed(2));}}}}
}
