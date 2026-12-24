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

// ---- the master
const LEGS=['leg_left','leg_right'];
/** The plane of his bow runs this way, forward. */
const AIM=[-.83,0,-.56],AIM_YAW=Math.atan2(.83,.56)*180/PI;
/** Cloth, braid and pages, each on its own beat. */
function hangs(o,t,len,amp=1,back=0){R(o,'tabard',back+wav(t,len,1)*2.5*amp);R(o,'drape_right',back+wav(t,len,1,.2)*4*amp,0,wav(t,len,1,.45)*2*amp);
 R(o,'braid',back*.6+wav(t,len,1,.55)*3*amp,0,wav(t,len,1,.1)*3*amp);R(o,'cape_mid',-back+wav(t,len,1,.3)*3*amp);R(o,'cape_mid_low',-back*.7+wav(t,len,1,.6)*4*amp)}
function circle(o,t,len,turns,out=0){R(o,'orbit',0,360*turns*t/len,0);for(let i=0;i<5;i++){P(o,'orbit_'+i,0,wav(t,len,i%2?2:3,i*.21)*2+out,0);R(o,'orbit_'+i,wav(t,len,2,i*.37)*10,0,wav(t,len,1,i*.29)*8)}}
function mageAnims(m){const legs=rig(m,LEGS),draw=drawer(m,AIM.map(v=>-v*16));const A={};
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
   R(o,'arm_left',dip*3,0,sway*2);R(o,'forearm_right',wav(t,len,2,.2)*4);R(o,'jaw',dip*7);hangs(o,t,len,1.2,8);circle(o,t,len,.25)},legs)}
 // The shots. up: how high the bow is brought; low: how far he sinks on it
 const shot=(length,strike,{up,low,out=1})=>anim(m,length,'once',(o,t)=>{
  const raise=track([0,0],[strike*.45,1],[strike+.35,1],[length,0])(t),pull=track([0,0],[strike*.2,0],[strike*.85,1],[strike-.02,1.08],[strike+.06,0],[length,0])(t),
   kick=track([strike-.02,0],[strike+.08,1],[strike+.4,.25],[length,0])(t),q=tremble(t,strike*.55,strike);
  // he turns on his feet until the bow's plane, and so the arrow, points at what he shoots
  R(o,'root',0,-AIM_YAW*raise);R(o,'neck',0,AIM_YAW*raise);
  P(o,'body',0,-low*raise-kick*2,kick*3*out);R(o,'torso',up*raise*.6+kick*9,q*2,q*1.5);R(o,'neck',up*raise*.3-kick*6);R(o,'head',-up*raise*.2+kick*10,0,-raise*14+q*2);R(o,'jaw',raise*8+kick*26);
  R(o,'arm_left',up*raise,0,raise*4);R(o,'arm_right',up*raise*.7-pull*6,-pull*10-raise*4,-pull*8-kick*16);R(o,'forearm_right',0,-pull*16+kick*22,0);
  draw(o,pull);R(o,'arrow',up*raise*.6);S(o,'arrow',t>strike+.05&&t<strike+.45?.01:1);S(o,'soul',1+pull*.35+kick*.3);
  hangs(o,t,length,1+kick*3,-kick*16);circle(o,t,length,.5+pull*.5,pull*3)},legs);
 A.aimed_arrow=shot(1.8,1,{up:4,low:2});
 A.arrow_rain=shot(2.3,1.5,{up:26,low:1});
 A.soul_lance=shot(2.4,1.5,{up:-6,low:7,out:2});
 A.hurt=anim(m,.45,'once',(o,t)=>{const k=track([0,0],[.08,1],[.45,0])(t);R(o,'torso',k*6,k*5,k*4);R(o,'neck',k*6);R(o,'head',k*9,-k*12,k*12);R(o,'jaw',k*14);R(o,'arm_right',-k*8,0,-k*8);S(o,'soul',1-k*.3);hangs(o,t,.45,k*3,-k*8)},legs);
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
 A.soul_lance=shot(2.4,1.5,{rear:-10,drop:-5,thrust:18,gape:22});
 A.hurt=anim(m,.45,'once',(o,t)=>{const k=track([0,0],[.08,1],[.45,0])(t);P(o,'neck',0,-k*2,k*4);R(o,'head',k*8,-k*9,k*11);R(o,'jaw',-k*14);humps(o,t,.45,1,k*4);charms(o,t,.45,k*16)});
 return A}
export function animate(m,star){m.anims=star?deepAnims(m):mageAnims(m)}
