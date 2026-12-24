// Animations of the two skeleton bosses (#35): standing, going, and the three shots. Every move strikes at the second
// the server says. A frame is a function of time that poses bones; the Netherite master's legs are then solved
// under his body, so that no foot slides. Names are the script's own: finishLook swaps left and right.
import{ease,track,tremble,rig,bake}from'./boss_kit.mjs';
/** Blocks per second the walks were made for, Netherite and Nether Star. */
export const SPEEDS=[2,1.8];
const{sin,cos,PI,max,min,hypot}=Math;
const wav=(t,len,n=1,ph=0)=>sin(2*PI*(n*t/len+ph));
function add(o,bone,ch,v){const b=o[bone]??={};if(ch=='s'){b.s=(b.s??1)*v;return}b[ch]=(b[ch]||[0,0,0]).map((x,i)=>x+v[i])}
const R=(o,b,x=0,y=0,z=0)=>add(o,b,'r',[x,y,z]),P=(o,b,x=0,y=0,z=0)=>add(o,b,'p',[x,y,z]),S=(o,b,s)=>add(o,b,'s',s);

/** Leaves out the samples that playing straight from the one before to a later one gives anyway. */
function thin(ks,tol){const near=(a,b)=>ks.slice(a+1,b).every(([t,v])=>{const k=(t-ks[a][0])/(ks[b][0]-ks[a][0]),from=[ks[a][1]].flat(),to=[ks[b][1]].flat();
  return[v].flat().every((x,j)=>Math.abs(from[j]+(to[j]-from[j])*k-x)<=tol)});
 const out=[ks[0]];let a=0;for(let b=2;b<ks.length;b++)if(!near(a,b)){a=b-1;out.push(ks[a])}out.push(ks.at(-1));return out}
/** fn(o, t) poses a frame. legs: from rig, for a body whose feet o.feet places; their body is baked by boss_kit. */
function anim(m,len,loop,fn,legs){
 const N=Math.ceil(len*20-1e-6),times=[...Array(N+1)].map((_,i)=>+(len*i/N).toFixed(3));
 const frame=t=>{const o={};fn(o,loop=='loop'&&t>=len?0:t);return o},frames=times.map(t=>[t,frame(t)]);
 const solved=legs?bake(m,legs,len,loop,t=>{const o=frame(t);return{body:o.body,torso:o.torso,neck:o.neck,head:o.head,feet:o.feet}}):{keys:{}};
 const done=new Set(Object.keys(solved.keys)),keys={},has=new Set(m.bones.map(b=>b.name));
 for(const[,o]of frames)for(const[b,ch]of Object.entries(o))if(has.has(b)&&!done.has(b)&&b!='feet')for(const c of Object.keys(ch))(keys[b]??={})[c]??=[];
 for(const[t,o]of frames)for(const[b,ch]of Object.entries(keys))for(const c of Object.keys(ch))ch[c].push([t,c=='s'?+(o[b]?.s??1).toFixed(3):(o[b]?.[c]||[0,0,0]).map(v=>+v.toFixed(2))]);
 for(const ch of Object.values(keys))for(const c of Object.keys(ch))ch[c]=thin(ch[c],c=='s'?.002:.1);
 return{length:len,loop,keys:{...solved.keys,...keys}}}

/** The turn about x, y and z that brings a bone's point at rest onto `to`, and how much it must stretch. */
function aim(m,name,point,to){const b=m.bones.find(b=>b.name==name),p=b.pivot,v=point.map((x,i)=>x-p[i]),w=to.map((x,i)=>x-p[i]),s=hypot(...w)/hypot(...v);
 const at=r=>{m.pose={[name]:{r,s}};const M=m.matrix(b);m.pose=null;return[0,1,2].map(i=>M[i*4]*point[0]+M[i*4+1]*point[1]+M[i*4+2]*point[2]+M[i*4+3])};
 // the matrix of its parents is left out: only this bone's own turn is sought
 const parent=b.parent;b.parent=null;let r=[0,0,0],best=1e9;
 for(let step=30;step>.2;step*=.6){let moved=true,n=0;while(moved&&n++<40){moved=false;for(let i=0;i<3;i++)for(const d of[step,-step]){const q=[...r];q[i]+=d;
  const e=hypot(...at(q).map((x,k)=>x-to[k]))+hypot(...q)*1e-3;if(e<best-1e-6){best=e;r=q;moved=true}}}}
 b.parent=parent;return{r,s}}

/** The string drawn back by `pull` (a vector), with the arrow on it. u from 0 to 1. */
function drawer(m,pull){const B=n=>m.bones.find(b=>b.name==n),nock=B('arrow').pivot,to=nock.map((v,i)=>v+pull[i]);
 const ends=['string_top','string_bottom'].map(n=>[n,aim(m,n,nock,to)]);
 return(o,u)=>{for(const[n,a]of ends){R(o,n,...a.r.map(v=>v*u));S(o,n,1+(a.s-1)*u)}P(o,'arrow',...pull.map(v=>v*u))}}

// ---- falling apart and knitting again
/** The bones that only the chain down to the head hangs from: what goes when nothing but the skull is left. */
function rest(m){const up=new Set();for(let b=m.bones.find(b=>b.name=='head');b;b=m.bones.find(q=>q.name==b.parent))up.add(b.name);
 return m.bones.filter(b=>b.parent&&up.has(b.parent)&&!up.has(b.name)&&b.parent!='head').map(b=>b.name)}
/** The lowest point of these bones' cubes, as posed by o. */
function lowest(m,o,only){m.pose={};for(const[b,ch]of Object.entries(o))m.pose[b]=ch;const P=m.quads().filter(q=>only(q.b)).flatMap(q=>q.p);m.pose=null;
 return[0,1,2].map(i=>[Math.min(...P.map(p=>p[i])),Math.max(...P.map(p=>p[i]))])}
/** heap(o, u) poses the body u of the way down. Returns it with whatever would sink into the ground lifted. */
function fallen(m,heap){const o={};heap(o,1);const[,[low]]=lowest(m,o,b=>!/^(warn_|arrow|orbit|leg_|arm_|forearm_|item_|charm)/.test(b));
 return(o,u)=>{heap(o,u);P(o,'body',0,-low*u,0)}}
function fall(m,A,heap){const down=fallen(m,heap);
 const knit=(len,steps)=>anim(m,len,'once',(o,t)=>{const u=track(...steps)(t);down(o,u);R(o,'head',0,0,u*tremble(t,0,len,9)*14)});
 A.collapse=anim(m,1,'hold',(o,t)=>down(o,track([0,0],[.15,.04],[.45,.4],[.85,1],[1,1])(t)));
 A.death=anim(m,.9,'hold',(o,t)=>{down(o,track([0,0],[.1,.03],[.35,.45],[.7,1.04],[.9,1])(t));R(o,'jaw',track([0,0],[.2,-26],[.9,-6])(t))});
 A.rebuild=knit(1.5,[[0,1],[.45,1],[1.3,0],[1.5,0]]);
 A.rebuild_cracked=knit(4,[[0,1],[.6,1],[1.3,.4],[1.55,.92],[2.3,.3],[2.6,.85],[3.6,0],[4,0]])}
/** Only the skull is left, and the game has shrunk him: it hops and chatters as it flees, and pants where it
 * stops. size: how large the skull is drawn, so that it fills the box it is hit in. */
function skull(m,A,size,small={},lift=0){const others=rest(m),headOnly=b=>b=='head'||b=='jaw';
 const loop=(len,frames)=>{const base={head:{s:size},...Object.fromEntries(Object.entries(small).map(([n,k])=>[n,{s:k}]))};for(const n of others)base[n]={s:.001};
  const[x,[low],z]=lowest(m,base,headOnly),to=[-(x[0]+x[1])/2,-low,-(z[0]+z[1])/2];
  const at=i=>track(...frames.map(f=>[f[0],f[i]]));const[h,tilt,nod,jaw]=[1,2,3,4].map(at);
  return anim(m,len,'loop',(o,t)=>{S(o,'head',size);for(const n of others)S(o,n,.001);for(const[n,k]of Object.entries(small))S(o,n,k);P(o,'body',to[0],to[1]-lift+h(t)*3,to[2]);R(o,'head',nod(t),0,tilt(t));R(o,'jaw',-jaw(t))})};
 A.unstrung=loop(.4,[[0,0,-9,-6,0],[.1,9,0,-12,28],[.2,13,9,-4,6],[.3,8,0,4,30],[.4,0,-9,-6,0]]);
 A.unstrung_rest=loop(.8,[[0,0,0,0,2],[.1,0,3,2,26],[.2,0,0,0,2],[.3,0,-3,2,24],[.4,1,0,-4,2],[.5,0,7,-8,26],[.6,0,9,-8,4],[.7,0,4,-4,22],[.8,0,0,0,2]])}

// ---- the master
const LEGS=['leg_left','leg_right'];
/** The plane of his bow runs this way, forward. */
const AIM=[-.83,0,.56],AIM_YAW=Math.atan2(.83,.56)*180/PI;
/** Cloth, braid and pages, each on its own beat. */
function hangs(o,t,len,amp=1,back=0){R(o,'tabard',back+wav(t,len,1)*2.5*amp);R(o,'drape_right',back+wav(t,len,1,.2)*4*amp,0,wav(t,len,1,.45)*2*amp);
 R(o,'braid',back*.6+wav(t,len,1,.55)*3*amp,0,wav(t,len,1,.1)*3*amp);R(o,'cape_mid',-back+wav(t,len,1,.3)*3*amp);R(o,'cape_mid_low',-back*.7+wav(t,len,1,.6)*4*amp)}
function circle(o,t,len,turns,out=0){R(o,'orbit',0,360*turns*t/len,0);for(let i=0;i<5;i++){P(o,'orbit_'+i,0,wav(t,len,i%2?2:3,i*.21)*2+out,0);R(o,'orbit_'+i,wav(t,len,2,i*.37)*10,0,wav(t,len,1,i*.29)*8)}}
function mageAnims(m,{FLAMES,LANCE}){const legs=rig(m,LEGS),PULL=AIM.map(v=>v*16),draw=drawer(m,PULL),A={};
 // the drawing hand stays on the string, or reaches into his ribs for the lance
 const wrist=m.bones.find(b=>b.name=='item_right').pivot,soul=m.bones.find(b=>b.name=='soul').pivot;
 const toString=aim(m,'forearm_right',wrist,wrist.map((v,i)=>v+PULL[i])),toRibs=aim(m,'forearm_right',wrist,soul);
 const hand=(o,a,u)=>{R(o,'forearm_right',...a.r.map(v=>v*u));S(o,'forearm_right',1+(a.s-1)*u)};
 /** The fire on him grows from a flicker to a blaze while the shot comes. */
 const blaze=(o,t,strike)=>{const k=track([0,.45],[strike*.5,.8],[strike,1.25],[strike+.4,.6])(t);for(const[i,n]of FLAMES.entries())S(o,n,k*(1+.14*sin(t*23+i*2.3)))};
 // He stands perfectly still. Then his head tips over, far too fast, stays there, and comes back slowly.
 A.idle=anim(m,8,'loop',(o,t)=>{const tip=track([0,0],[5,0],[5.18,1],[6.6,1.06],[8,0])(t);
  R(o,'head',tip*-6,tip*5,tip*-24);R(o,'neck',tip*-4,0,tip*-6);R(o,'jaw',tip*5);R(o,'torso',wav(t,8,1)*.5);hangs(o,t,8,.35);circle(o,t,8,1);S(o,'soul',1+wav(t,8,4)*.06)},legs);
 // A heavy, halting step: the weight drops as each foot lands and the body is hauled over it.
 {const len=1.4,duty=.62,v=SPEEDS[0]*16,stride=v*duty*len;
  A.walk=anim(m,len,'loop',(o,t)=>{const u=t/len,feet={};let dip=0,sway=0;
   for(const[l,off]of[['leg_left',0],['leg_right',.5]]){const w=((u-off)%1+1)%1,swing=1-duty;
    if(w<swing){const s=w/swing;feet[l]=[sin(PI*s)*9,stride/2-stride*ease(s)];sway+=(l=='leg_left'?-1:1)*sin(PI*s)}
    else feet[l]=[0,-stride/2+v*(w-swing)*len];
    const since=((w-swing)%1+1)%1*len;if(since<.26)dip=max(dip,since<.06?since/.06:1-(since-.06)/.2)}
   o.feet=feet;P(o,'body',sway*2.2,-3-dip*3,0);R(o,'body',0,0,sway*3);R(o,'torso',-3-dip*4,sway*4,sway*1.5);R(o,'neck',dip*3,-sway*3,-sway*3);R(o,'head',dip*2,0,-sway*2);
   R(o,'arm_left',dip*3,0,sway*2);R(o,'forearm_right',wav(t,len,2,.2)*4);R(o,'jaw',dip*7);hangs(o,t,len,1.2,8);circle(o,t,len,.25)},legs);
  A.walk.steps=[0,.5].map(off=>+(((off+1-duty)%1)*len).toFixed(2)).sort()}
 // The shots. up: how high the bow is brought; low: how far he sinks on it
 const shot=(length,strike,{up,low})=>anim(m,length,'once',(o,t)=>{
  const raise=track([0,0],[strike*.45,1],[strike+.35,1],[length,0])(t),pull=track([0,0],[strike*.2,0],[strike*.85,1],[strike-.02,1.08],[strike+.06,0],[length,0])(t),
   kick=track([strike-.02,0],[strike+.08,1],[strike+.4,.25],[length,0])(t),q=tremble(t,strike*.55,strike);
  P(o,'body',0,-low*raise-kick*2,kick*3);R(o,'torso',up*raise*.4+kick*7,q*2,q*1.5);R(o,'neck',up*raise*.2-kick*5);R(o,'head',-up*raise*.6+kick*6,0,q*2);R(o,'jaw',raise*8+kick*26);
  R(o,'arm_left',up*raise*.5,0,raise*4);hand(o,toString,pull);
  draw(o,pull);S(o,'arrow',t>strike+.05&&t<strike+.45?.01:1);S(o,'soul',1+pull*.35+kick*.3);
  blaze(o,t,strike);hangs(o,t,length,1+kick*3,-kick*16);circle(o,t,length,.5+pull*.5,pull*3)},legs);
 A.aimed_arrow=shot(1.8,1,{up:4,low:2});
 A.arrow_rain=shot(2.3,1.5,{up:24,low:1});
 // The soul lance: he bows over his own chest, draws a spear of rib out of it, lays it on the string and drives
 // it home with his whole weight
 A.soul_lance=anim(m,2.4,'once',(o,t)=>{const K=1.5,raise=track([0,0],[.35,1],[K+.4,1],[2.4,0])(t),
   bowed=track([0,0],[.35,1],[.75,.9],[1.15,0],[2.4,0])(t),reach=track([0,0],[.4,1],[.6,1],[1.1,0])(t),
   pull=track([0,0],[.65,0],[1.3,1],[K-.02,1.1],[K+.06,0],[2.4,0])(t),kick=track([K-.02,0],[K+.08,1],[K+.45,.4],[2.4,0])(t),q=tremble(t,.9,K);
  P(o,'body',0,-bowed*5-pull*4-kick*2,pull*3-kick*6);R(o,'torso',-bowed*22+pull*7-kick*14,q*2,q*2);R(o,'neck',-bowed*10);R(o,'head',bowed*-16+kick*8,0,q*3);R(o,'jaw',raise*10+bowed*16+kick*30);
  R(o,'arm_left',-bowed*34,0,raise*4);hand(o,toRibs,reach);hand(o,toString,pull);draw(o,pull);
  // out of the ribs it slides, grows to its length, goes back with the string and leaves
  const out=track([0,0],[.2,.15],[.55,.3],[1,1],[2.4,1])(t),there=t>.15&&t<K+.02;
  S(o,'warn_lance',there?max(.05,out):.01);P(o,'warn_lance',...PULL.map((v,i)=>v*pull+(i==1?(1-out)*4:0)));
  S(o,'arrow',.01);S(o,'soul',1+bowed*.8+kick*.3);
  blaze(o,t,K);hangs(o,t,2.4,1+kick*3,-kick*18);circle(o,t,2.4,.5+pull*.5,pull*3)},legs);
 // Enraged: he folds over his hollow chest, then throws everything open and screams
 A.enrage=anim(m,1.8,'once',(o,t)=>{const fold=track([0,0],[.4,.7],[.85,1],[1,0],[1.8,0])(t),open=track([0,0],[.88,0],[1,1],[1.5,1],[1.8,0])(t),q=tremble(t,1,1.55,14);
  P(o,'body',0,-fold*7,0);R(o,'torso',-fold*30+open*20,q*4,q*3);R(o,'neck',-fold*14+open*12);R(o,'head',-fold*18+open*24+q*5,0,q*9);R(o,'jaw',open*(44+q*8));
  R(o,'arm_left',-fold*20+open*30,0,open*26);R(o,'forearm_right',0,open*40,-open*18);R(o,'arm_right',open*24,0,-open*22);
  S(o,'arrow',.01);S(o,'soul',1-fold*.5+open*1.3);blaze(o,t,1);hangs(o,t,1.8,1+open*5,-open*26);circle(o,t,1.8,1+open,open*9)},legs);
 // The royal guard: both arms climb high and come down on the earth his guard rises from
 A.royal_guard=anim(m,2.8,'once',(o,t)=>{const up=track([0,0],[.9,1],[1.75,1.1],[2,0],[2.8,0])(t),down=track([1.75,0],[2,1],[2.4,.9],[2.8,0])(t),q=tremble(t,1,2,7);
  P(o,'body',0,up*2-down*9,0);R(o,'torso',up*16-down*38,q*3,q*2);R(o,'neck',up*8-down*14);R(o,'head',up*14-down*10,0,q*6);R(o,'jaw',up*18+down*30);
  R(o,'arm_left',up*52-down*44,0,up*22);R(o,'arm_right',up*44-down*36,0,-up*30);R(o,'forearm_left',up*20);R(o,'forearm_right',up*20,up*24,0);
  S(o,'arrow',.01);S(o,'soul',1+up*.5+down*.6);blaze(o,t,2);hangs(o,t,2.8,1+down*3,-down*20);circle(o,t,2.8,1+up,up*8)},legs);
 // The bone prison: he rears back with the bow arm raised, then drives it into the ground with his whole weight
 A.bone_prison=anim(m,2.3,'once',(o,t)=>{const up=track([0,0],[.7,1],[1.3,1.12],[1.5,0],[2.3,0])(t),slam=track([1.35,0],[1.5,1],[1.9,.95],[2.3,0])(t),q=tremble(t,.8,1.5,9);
  P(o,'body',0,up*3-slam*12,-slam*4);R(o,'torso',up*22-slam*48,q*3);R(o,'neck',up*6-slam*8);R(o,'head',up*10+slam*12,0,q*5);R(o,'jaw',up*10+slam*36);
  R(o,'arm_left',up*70-slam*55,0,up*12);R(o,'forearm_left',up*30-slam*20);R(o,'arm_right',-up*10-slam*30,0,-up*26);
  S(o,'arrow',.01);S(o,'soul',1+up*.4+slam*.7);blaze(o,t,1.5);hangs(o,t,2.3,1+slam*4,-slam*18);circle(o,t,2.3,.6+slam,slam*10)},legs);
A.hurt=anim(m,.45,'once',(o,t)=>{const k=track([0,0],[.08,1],[.45,0])(t);R(o,'torso',k*6,k*5,k*4);R(o,'neck',k*6);R(o,'head',k*9,-k*12,k*12);R(o,'jaw',k*14);R(o,'arm_right',-k*8,0,-k*8);S(o,'soul',1-k*.3);hangs(o,t,.45,k*3,-k*8)},legs);
 // His chest is turned on his hips until the arrow on the string points ahead, at what he shoots, whatever he
 // does; his skull stays facing that way too. His legs walk straight on.
 for(const A_ of Object.values(A))for(const[b,yaw]of[['torso',AIM_YAW],['neck',-AIM_YAW],['head',18]]){const K=A_.keys[b]??={};K.r??=[[0,[0,0,0]]];K.r=K.r.map(([t,v])=>[t,[v[0],v[1]+yaw,v[2]]])}
 fall(m,A,(o,u)=>{S(o,'arrow',1-u*.99);P(o,'body',0,-u*30,0);R(o,'torso',-u*96,AIM_YAW*(1-u),u*16);R(o,'neck',-u*30,-AIM_YAW*(1-u));R(o,'head',u*26,18*(1-u),u*28);R(o,'jaw',u*20);
  R(o,'arm_left',u*40,0,u*30);R(o,'forearm_left',u*35);R(o,'arm_right',-u*30,0,-u*45);R(o,'forearm_right',u*40,u*30,0);
  for(const[n,s]of[['left',1],['right',-1]]){R(o,'leg_'+n,u*55,0,s*u*38);R(o,'leg_'+n+'_lower',-u*95);R(o,'leg_'+n+'_foot',u*50);R(o,'string_'+(n=='left'?'top':'bottom'),s*u*25,0,s*u*20)}
  S(o,'orbit',1-u*.999);S(o,'bow',1-u*.3);S(o,'soul',1-u*.85);R(o,'tabard',u*50);R(o,'cape_mid',-u*40);R(o,'drape_right',u*40)});
 skull(m,A,3.3);
 return A}

// ---- the leviathan
function deepAnims(m){const draw=drawer(m,[0,-3,22]),A={};
 /** The humps behind: each rises and sinks after the one before it. */
 const humps=(o,t,len,n,a)=>{for(let g=0;g<4;g++){P(o,'spine_'+g,sin(2*PI*n*t/len-g*1.3)*a*.3,sin(2*PI*n*t/len-g*1.5)*a*(1-g*.12),0);R(o,'spine_'+g,cos(2*PI*n*t/len-g*1.5)*a*.35)}};
 const charms=(o,t,len,a,back=0)=>{R(o,'charm_0',back+wav(t,len,2)*a);R(o,'charm_1',back+wav(t,len,2,.3)*a)};
 // It lies like a dead thing while the ground breathes around it. Then the skull turns on its side, all at once.
 A.idle=anim(m,8,'loop',(o,t)=>{const tip=track([0,0],[4.6,0],[4.85,1],[6.4,1.08],[8,0])(t),lift=track([0,0],[4.3,0],[4.9,1],[6.4,1],[8,0])(t);
  humps(o,t,8,1,2.4);P(o,'neck',0,lift*3,0);R(o,'head',tip*4,tip*8,tip*24);R(o,'jaw',-tip*9);charms(o,t,8,3);
  for(const[n,at]of[['left',2],['right',6.9]]){const k=track([at-.5,0],[at,1],[at+.15,0])(t);P(o,'arm_'+n,0,k*4,-k*2)}});
 // It hauls itself along: one hand reaches and bites while the other drags the weight, and the skull surges with it.
 A.walk=anim(m,3.2,'loop',(o,t)=>{const u=t/3.2;humps(o,t,3.2,1,6);let surge=0,roll=0;
  for(const[n,off,s]of[['left',0,1],['right',.5,-1]]){const w=((u-off)%1+1)%1,swing=.42;let z,y,pitch;
   if(w<swing){const k=w/swing;z=14-28*ease(k);y=sin(PI*k)*15;pitch=-sin(PI*k)*14}else{const k=(w-swing)/(1-swing);z=-14+28*k;y=0;pitch=sin(PI*k)*5}
   P(o,'arm_'+n,0,y,z);R(o,'arm_'+n,pitch);if(w>=swing){const k=(w-swing)/(1-swing);surge=max(surge,sin(PI*min(1,k*1.3)));roll+=s*sin(PI*k)}}
  P(o,'body',0,surge*4-1,-surge*5);R(o,'body',0,roll*3,roll*4);R(o,'neck',surge*6-3,roll*3);R(o,'head',-surge*7+3,-roll*5,-roll*6);R(o,'jaw',surge*7-2);charms(o,t,3.2,7,10)});
 // each hand bites as it comes down
 A.walk.steps=[1.34,2.94];
 // It arrives from below: the antlers break the ground first, then the skull heaves up and the jaws gape
 A.spawn=anim(m,2.5,'once',(o,t)=>{const up=track([0,0],[.3,.06],[.9,.38],[1.15,.4],[1.9,1.04],[2.1,1],[2.5,1])(t),roar=track([0,0],[1.7,0],[2,1],[2.3,1],[2.5,0])(t),q=tremble(t,.1,1.9,11),qq=tremble(t,1.9,2.4,13);
  humps(o,t,2.5,2,2+(1-up)*4);P(o,'body',q*2,-(1-up)*108,(1-up)*10);R(o,'neck',(1-up)*26+roar*14);R(o,'head',(1-up)*34+roar*18+qq*5,q*7,q*6+qq*6);R(o,'jaw',-roar*(56+qq*8));
  for(const[n,s]of[['left',1],['right',-1]]){const out=track([.8,0],[1.5,1])(t);P(o,'arm_'+n,s*roar*8,(1-out)*-20+roar*5,0);R(o,'arm_'+n,(1-out)*-30+roar*18,0,-s*roar*16);R(o,'antler_'+n,roar*12,s*roar*18,qq*4*s)}charms(o,t,2.5,6+roar*20,-roar*22)});
 // The shots: the skull is the archer. It draws the sinew between its antlers back over its neck, and looses
 const shot=(length,strike,{rear,drop,thrust,gape})=>anim(m,length,'once',(o,t)=>{
  const set=track([0,0],[strike*.45,1],[strike+.3,.6],[length,0])(t),pull=track([0,0],[strike*.25,0],[strike*.85,1],[strike-.02,1.06],[strike+.07,0],[length,0])(t),
   snap=track([strike-.14,0],[strike,1],[strike+.3,.8],[length,0])(t),q=tremble(t,strike*.5,strike);
  humps(o,t,length,1,3+set*3);P(o,'body',0,set*drop+snap*3,set*5-snap*thrust);R(o,'torso',set*rear*.2);
  R(o,'neck',set*rear*.5-snap*rear*.5);R(o,'head',set*rear-snap*(rear+6)+q*2,q*3,set*10*(1-snap)+q*2);R(o,'jaw',-set*gape*.4-snap*gape);
  for(const[n,s]of[['left',1],['right',-1]]){P(o,'arm_'+n,s*set*4,set*3*(1-snap)-snap*1,-snap*9);R(o,'arm_'+n,set*8-snap*10,0,-s*set*6)}
  for(const[n,s]of[['left',1],['right',-1]])R(o,'antler_'+n,set*10-snap*16,s*(set*6-snap*4),q*3*s);
  draw(o,pull);charms(o,t,length,4+snap*16,-snap*20)});
 A.aimed_arrow=shot(1.8,1,{rear:12,drop:2,thrust:10,gape:8});
 A.arrow_rain=shot(2.3,1.5,{rear:30,drop:8,thrust:4,gape:14});
 // The soul lance: it rears, the jaws gape as wide as they go, and light climbs the spine into the antlers
 A.soul_lance=anim(m,2.4,'once',(o,t)=>{const K=1.5,set=track([0,0],[.5,1],[K-.1,1.1],[K+.06,0],[2.4,0])(t),kick=track([K-.1,0],[K+.04,1],[K+.45,.6],[2.4,0])(t),q=tremble(t,.7,K),
   pull=track([0,0],[.4,0],[1.3,1],[K-.02,1.06],[K+.07,0],[2.4,0])(t);
  humps(o,t,2.4,2,2+set*5);P(o,'body',0,set*4+kick*2,set*6-kick*16);R(o,'torso',set*5-kick*4);R(o,'neck',set*14-kick*12);R(o,'head',set*14-kick*20+q*2,q*3,q*3);
  R(o,'jaw',-set*52-kick*30);for(const[n,s]of[['left',1],['right',-1]]){P(o,'arm_'+n,s*set*7,set*5*(1-kick),-kick*9);R(o,'arm_'+n,set*14-kick*14,0,-s*set*10);R(o,'antler_'+n,set*6-kick*18,s*(set*14-kick*6),q*4*s)}
  draw(o,pull);charms(o,t,2.4,4+kick*16,-kick*20)});
 const limbs=(o,f)=>{for(const[n,s]of[['left',1],['right',-1]])f(n,s,'arm_'+n,'antler_'+n)};
 // Enraged: it gathers itself low, then rears with antlers and jaws flung wide
 A.enrage=anim(m,1.8,'once',(o,t)=>{const low=track([0,0],[.85,1],[1,0],[1.8,0])(t),open=track([0,0],[.88,0],[1,1],[1.5,1],[1.8,0])(t),q=tremble(t,1,1.55,14);
  humps(o,t,1.8,2,3+open*9);P(o,'body',0,-low*8+open*6,low*6-open*4);R(o,'neck',-low*10+open*20);R(o,'head',-low*12+open*26+q*4,q*5,q*7);R(o,'jaw',-open*(64+q*9));
  limbs(o,(n,s,arm,antler)=>{P(o,arm,s*open*10,open*16,0);R(o,arm,open*24,0,-s*open*20);R(o,antler,-low*8+open*14,s*open*22,q*5*s)});charms(o,t,1.8,6+open*24,-open*30)});
 // The royal guard: it dives, and its hands claw the earth from below (the body sinks it)
 A.royal_guard=anim(m,2.8,'once',(o,t)=>{const dip=track([0,0],[.9,1],[1.85,1],[2.05,0],[2.8,0])(t),burst=track([1.85,0],[2.05,1],[2.4,.7],[2.8,0])(t),q=tremble(t,.9,2,7);
  humps(o,t,2.8,3,3+dip*7);P(o,'body',0,-dip*6+burst*5,0);R(o,'neck',-dip*16+burst*18);R(o,'head',-dip*22+burst*24+q*3,q*4,q*5);R(o,'jaw',-dip*12-burst*48);
  limbs(o,(n,s,arm,antler)=>{P(o,arm,s*burst*6,max(0,wav(t,2.8,6,s>0?0:.5))*dip*14+burst*14,-burst*6);R(o,arm,burst*22,0,-s*burst*14);R(o,antler,-dip*10+burst*12,s*burst*10)});charms(o,t,2.8,8,-burst*24)});
 // The bone prison: both hands rise high above the skull and come down as one
 A.bone_prison=anim(m,2.3,'once',(o,t)=>{const up=track([0,0],[.7,1],[1.3,1.1],[1.5,0],[2.3,0])(t),slam=track([1.35,0],[1.5,1],[1.9,.9],[2.3,0])(t),q=tremble(t,.8,1.5,9);
  humps(o,t,2.3,1,3+slam*9);P(o,'body',0,up*5-slam*6,up*6-slam*12);R(o,'neck',up*14-slam*16);R(o,'head',up*16-slam*18+q*3,q*4,q*5);R(o,'jaw',-up*20-slam*36);
  limbs(o,(n,s,arm,antler)=>{P(o,arm,s*up*4,up*34-slam*3,up*6-slam*14);R(o,arm,up*34-slam*14,0,-s*up*10);R(o,antler,up*8-slam*14,s*up*8)});charms(o,t,2.3,6+slam*20,-slam*20)});
 fall(m,A,(o,u)=>{humps(o,0,1,0,0);P(o,'body',0,-u*30,0);R(o,'torso',u*8,0,u*14);R(o,'neck',-u*55,0,u*12);R(o,'head',-u*4,u*22,u*62);R(o,'jaw',-u*24);
  for(let g=0;g<4;g++){P(o,'spine_'+g,(g%2?1:-1)*u*8,-u*(14-g*2),0);R(o,'spine_'+g,u*12*(g%2?1:-1),0,u*30*(g%2?-1:1))}
  limbs(o,(n,s,arm,antler)=>{P(o,arm,s*u*14,0,u*4);R(o,arm,0,s*u*20,s*u*58);R(o,antler,u*18,s*u*16,s*u*14)});R(o,'charm_0',u*60);R(o,'charm_1',-u*60)});
 skull(m,A,1.9,{antler_left:.5,antler_right:.5},24);
 A.hurt=anim(m,.45,'once',(o,t)=>{const k=track([0,0],[.08,1],[.45,0])(t);P(o,'neck',0,-k*2,k*4);R(o,'head',k*8,-k*9,k*11);R(o,'jaw',-k*14);humps(o,t,.45,1,k*4);charms(o,t,.45,k*16)});
 return A}
export function animate(m,star,parts){m.anims=star?deepAnims(m):mageAnims(m,parts)}
