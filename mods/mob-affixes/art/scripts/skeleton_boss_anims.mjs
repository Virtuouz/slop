// The King's spine is his bow. The Leviathan draws with its whole back.
// In this file left and right are the sculptor's. finishLook swaps them.
import {ease,thin} from './boss_kit.mjs';
import {skeletonRig,at,mul,sub,mix,sum} from './skeleton_rig.mjs';
import {checkSkeleton} from './skeleton_checks.mjs';
/** Blocks per second the walks were made for, Netherite and Nether Star. */
export const SPEEDS=[2,1.8];
const{sin,cos,PI,max,min,hypot}=Math;
const wav=(t,len,n=1,ph=0)=>sin(2*PI*(n*t/len+ph));
function add(o,bone,ch,v){const b=o[bone]??={};if(ch=='s'){b.s=(b.s??1)*v;return}b[ch]=(b[ch]||[0,0,0]).map((x,i)=>x+v[i])}
const R=(o,b,x=0,y=0,z=0)=>add(o,b,'r',[x,y,z]),P=(o,b,x=0,y=0,z=0)=>add(o,b,'p',[x,y,z]),S=(o,b,s)=>add(o,b,'s',s);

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

const sides=[['left',1],['right',-1]];
const ramp=(t,a,b)=>ease(max(0,min(1,(t-a)/(b-a))));
const pulse=(t,a,b,c,d)=>ramp(t,a,b)*(1-ramp(t,c,d));
const take={
 aimed_arrow:[1,1.8],arrow_rain:[1.5,2.3],soul_lance:[1.5,2.4],
 bone_prison:[1.5,2.3],royal_guard:[2,2.8],enrage:[1,1.8],hurt:[.37,1.05]
};
const AIM=[-.83,0,.56],YAW=Math.atan2(.83,.56)*180/PI;
const pullAt=(t,k)=>pulse(t,k*.2,k-.16,k-.035,k+.065);

// Every order starts with a change of footing. He still looks at the mark as
// the hips turn away. The robe, braid and pages finish the gesture after him.
function king(m,g){
 const pull=mul(AIM,15),draw=drawer(m,pull),wrist=g.pivot('item_right');
 const string=aim(m,'forearm_right',wrist,sum(wrist,pull)),heart=aim(m,'forearm_right',wrist,sum(g.pivot('soul'),[7.5,0,-1]));
 return (o,name,t,len)=>{
  const [k]=take[name]??[0],walk=name=='walk',idle=name=='idle';
  const arrow=name=='aimed_arrow',rain=name=='arrow_rain',lance=name=='soul_lance';
  const guard=name=='royal_guard',bars=name=='bone_prison',rage=name=='enrage',hurt=name=='hurt';
  const shot=arrow||rain||lance,cast=!!k;
  const breath=(late,n=2)=>wav(t,len,n,-late/len)-wav(0,len,n,-late/len)*cos(2*PI*t/len);
  const live=idle?1:walk?.72:.35*sin(PI*t/len);
  const rhythm=walk?sin(2*PI*t/len):0,step=walk?sin(2*PI*t/len)**2:0;
  const gather=late=>cast&&!hurt?pulse(t,.01+late,k*.36+late,k*.39+late,k*.81+late):0;
  const issue=late=>cast?pulse(t,k*(hurt?0:.39)+late,k-(hurt?.12:.22)+late,k+.025+late,len-.24+late):0;
  const echo=late=>cast&&!hurt?pulse(t,k-.15+late,k+.035+late,k+.095+late,len-.24+late):0;
  const low=gather(0),set=issue(0),hit=echo(0),drawn=shot?pullAt(t,k):0;
  const side=guard||arrow||hurt?1:-1;
  const sink=low*(rage?12:9)+(bars?10*hit:0)+(hurt?6*set:0);
  const lean=(arrow?-3:lance?-5:rain?19:bars?6:guard?8:rage?12:9)*set-9*low-(bars?22:lance?8:0)*hit;
  const turn=side*(low*10-set*(shot?0:17));
  P(o,'body',-side*low*2.7+side*set*3+rhythm*4+live*breath(0,1)*2,
    -sink+set*(bars||hurt?0:3)+live*breath(0)*2.1-step*3.7,
    4*low-(arrow?9:lance?8:2)*set+(shot?4:0)*hit);
  R(o,'body',lean,turn,side*(low*5-set*(hurt?17:4))+live*breath(.2,1)*2);
  // The satchel hangs down to the ankles. Fold its loose pages up as he kneels.
  const fold=max(0,1-g.lowest('body_mass'));
  S(o,'body_mass',1-fold/(36+o.body.p[1]-g.lowest('body_mass')));
  for(const [n,s]of sides){
   const w=(t/len+(s>0?0:.5))%1,air=.4,v=len*SPEEDS[0]*16;
   const z=w<air?v*((1-air)/2+w-ease(w/air)):v*(w-(1+air)/2);
   g.leg(n,walk&&w<air?5.5*sin(PI*w/air)**2:0,walk?z:0)
  }
  const coil=gather(.055),order=issue(.065),snap=echo(.06);
  R(o,'torso',-6*coil+live*breath(.1)*2,YAW+rhythm*8+side*coil*6,side*(coil*7-order*(rage?17:hurt?14:3)));
  R(o,'neck',-lean*.58-6*coil,-YAW-turn*.5,-side*(coil*6-order*3));
  R(o,'head',-lean*.42+live*breath(.28)*4+(rage?22:rain?15:hurt?8:0)*issue(.14),
    18-turn*.5+live*breath(.4,1)*10,side*(order*(hurt?14:5)-coil*4)+live*breath(.45,1)*8);
  // Keep the hanging chin clear of the long draw arm.
  P(o,'head',0,6.5,0);
  R(o,'jaw',live*breath(.32,3)*4+issue(.15)*(rage?39:hurt?12:6)+echo(.15)*9);
  const arm=issue(.115),hand=issue(.18),close=gather(.11);
  // A level sight, a vertical draw, a spear pulled out of his own ribs.
  const lift=arrow?12:rain?67:lance?37:guard?19:bars?61:rage?21:24;
  const spread=arrow?36:rain?8:lance?61:guard?46:bars?50:rage?62:17;
  R(o,'arm_left',lift*arm-14*close-(bars?85:guard?12:0)*snap,
    spread*arm-bars*38*snap,close*14+rhythm*14);
  R(o,'forearm_left',-hand*(guard?6:bars?45:rain?38:rage?48:26),hand*12,hand*(guard?26:6));
  const decree=guard?20:bars?70:rage?72:hurt?14:0;
  R(o,'arm_right',-close*9+rhythm*6+arm*(guard?60:bars?30:rage?23:0),-arm*decree+snap*(bars?34:0),
    arm*(guard?10:rage?-13:hurt?9:0)-snap*(bars?38:guard?4:0)+live*breath(.13)*4);
  const reach=lance?gather(.04):0,tension=drawn*(1-reach);
  R(o,'forearm_right',...sum(sum(mul(string.r,tension),mul(heart.r,reach)),[0,-hand*(guard||bars?15:decree*.3),hand*(guard?100:bars?95:rage?37:-decree*.77)-snap*(bars?87:0)]));
  S(o,'forearm_right',1+(string.s-1)*tension+(heart.s-1)*reach);
  // Pivot the high arrow on its nock. Both ends of the string stay on the spine.
  if(rain)R(o,'arrow',18*arm,0,24*arm);
  draw(o,drawn);
  S(o,'arrow',1-.999*(shot?pulse(t,lance?0:k-.01,lance?.17:k+.055,k+.37,len):cast&&!hurt?pulse(t,.03,.36,k+.2,len):0));
  if(lance){
   S(o,'warn_lance',.12+.88*pulse(t,.1,1.13,k,k+.06));
   P(o,'warn_lance',...mul(AIM,8*drawn-34*echo(.005)))
  }
  S(o,'soul',1+live*breath(.22,4)*.1+order*(rage?1:lance?.8:.32)-coil*.27);
  for(const [i,n]of ['tabard','drape_right','braid','cape_mid','cape_mid_low'].entries()){
   const lag=.09+i*.03;
   R(o,n,(i<3?1:-1)*(gather(lag)*13-issue(lag)*24+echo(lag)*13+live*breath(lag)*6),0,
    side*issue(lag)*11+live*breath(lag,1)*5)
  }
  R(o,'orbit',0,live*breath(.32,1)*53+side*(gather(.13)*28-issue(.19)*52),0);
  for(let i=0;i<5;i++){
   const lag=.09+.035*i,h=issue(lag);
   P(o,'orbit_'+i,(i%2?1:-1)*h*(rage?31:guard?24:9),
     live*breath(.42*i,2+i%2)*6+h*(guard?10:8)-gather(lag)*7-echo(lag)*(bars?14:4),0);
   R(o,'orbit_'+i,live*breath(i*.3)*16,h*63,live*breath(i*.21,3)*13+side*h*39)
  }
 }
}

// A wave runs from the tail to the muzzle. As the shot leaves, the shock runs
// back the other way. In the two dives the server lowers the entire animal.
function beast(m,g){

 return (o,name,t,len)=>{
  const [k]=take[name]??[0],walk=name=='walk',idle=name=='idle',spawn=name=='spawn';
  const arrow=name=='aimed_arrow',rain=name=='arrow_rain',lance=name=='soul_lance';
  const guard=name=='royal_guard',bars=name=='bone_prison',rage=name=='enrage',hurt=name=='hurt';
  const shot=arrow||rain||lance;
  const breath=(lag,n=1)=>(wav(t,len,n,-lag/len)-wav(0,len,n,-lag/len)*cos(2*PI*t/len))*(idle||walk?1:sin(PI*t/len));
  const wave=(lag)=>k&&!hurt?pulse(t,.03+lag,k*.31+lag,k*.37+lag,k*.69+lag):0;
  const rear=(lag)=>k?pulse(t,(hurt?0:k*.35)+lag,k-(hurt?.18:.35)+lag,k-.16+lag,len-.38+lag):0;
  const rush=lag=>k&&!hurt?pulse(t,k-.24+lag,k+lag,k+.07+lag,len-.37+lag):0;
  const rise=late=>spawn?1-ramp(t,.08+late,1.28+late):0;
  const roar=spawn?pulse(t,1.05,1.74,1.89,2.5):0;
  const roll=walk?breath(0):0;
  // During a dive the far humps still break the surface in succession.
  const dive=lag=>guard||rain?pulse(t,.17+lag,.66+lag,k-.28,k+.05):0;
  // Detached ribs swim in the wake, rather than turning as a rigid tail.
  for(let i=0;i<4;i++){
   const lag=(3-i)*.075,inward=wave(lag),arch=rear(lag),wake=rush(i*.12);
   const bend=breath(i*.83,idle?2:1),crest=arch*(guard?39:rage?38:bars?13:shot?29:20)-wake*(lance?24:12);
   const swept=(lance?-1:1)*((12+i*3)*inward-arch*(7+i*4)+wake*(5+i*3));
   const n='spine_'+i;
   P(o,n,swept+bend*(walk?18:10),crest+28*dive((3-i)*.08)+breath(i*.67+.36,2)*(walk?11:6)-inward*5-72*rise(.21*i),
     -inward*(i+1)*4+arch*i*3-wake*7);
   R(o,n,-arch*16+wake*20+bend*5,swept*.62,-swept*.8+breath(i*.87)*9);
   if(i<2)R(o,'shred_'+i,breath(.36+i)*14+24*rear(.3)-32*wake,0,swept)
  }
  const curl=wave(.21),up=rear(hurt?.07:.24),drive=rush(0);
  const height=rain?43:guard?41:lance?31:arrow?20:bars?21:rage?34:7;
  const angle=rain?67:guard?29:lance?25:arrow?10:bars?17:rage?45:10;
  const lunge=arrow?24:lance?30:bars?17:guard?9:6;
  const gape=lance?56:rage?61:guard?32:arrow?6:bars?14:rain?22:12;
  P(o,'neck',roll*8+(hurt?19:8)*curl+hurt*up*11,
    17+height*up-9*curl+breath(.28,2)*(walk?7:4)+roar*30-123*rise(.05),
    12*curl+up*(hurt?17:4)-drive*lunge+breath(0,2)*4);
  R(o,'neck',angle*up*.55-9*curl-drive*(bars?22:6)+roar*18,7*curl+roll*6,roll*10-curl*11);
  R(o,'head',angle*rear(.32)*.45-8*wave(.3)+roar*16-drive*(bars?14:arrow?5:lance?14:1)+breath(.4,2)*3,
    -curl*8-roll*5+(hurt?14:0)*up,up*(hurt?29:bars?-21:arrow?12:4)+breath(.7)*8);
  R(o,'jaw',-gape*rear(.31)-drive*(lance?8:12)-roar*46-4*breath(.54,3));
  for(const [n,s]of sides){
   const antler='antler_'+n,arm='arm_'+n,fore='forearm_'+n;
   const reach=rear(hurt?.12:.21-s*.055),claw=wave(.15-s*.075);
   const spread=guard?34:bars?34:rage?49:lance?22:arrow?16:hurt?8:13;
   R(o,antler,-10*curl+16*up-18*drive,s*(up*spread-10*curl+roar*15),-s*(up*spread*.6-13*curl+breath(.8)*3));
   R(o,'charm_'+(s>0?0:1),breath(.81,2)*12+rear(.35)*19-rush(.2)*32-roar*30,0,breath(.6)*9);
   const w=(t/len+(s>0?0:.5))%1,air=.4,v=len*16*SPEEDS[1];
   const z=w<air?v*((1-air)/2+w-ease(w/air)):v*(w-(1+air)/2);
   const lift=walk&&w<air?sin(PI*w/air)**2:0;
   // The hooked hand catches a stagger. The flat one braces the straight shot.
   const brace=arrow?s==1:hurt?s==-1:false;
   const seize=brace?0:bars?reach*(1-rush(0)):guard?rear(.255-s*.115):reach;
   const high=bars?54:guard?53:rage?14:arrow?14:rain?22:lance?9:24;
   const hand=seize*high+3*sin(PI*seize)+lift*16+claw*10+19*dive(.08)+roar*17;
   P(o,arm,s*((s>0?15:7)+seize*spread*(rage?.72:.49)+claw*12+roar*15+lift*4),0,
     walk?z:claw*10-seize*(arrow?7:guard?19:rage?-13:12)-roar*10);
   R(o,arm,lift*12+seize*(bars?29:hurt?-12:10)-claw*12,0,-s*seize*14);
   R(o,fore,claw*23+seize*(bars?17:hurt?20:12)+lift*16,s*(claw*2-seize*(hurt?-15:16)),s*seize*9);
   g.shift(arm,[0,24.35+hand-min(g.lowest(arm),g.lowest(fore))-100*rise(.24+s*.165),0])
  }
  if(!spawn)g.shift('neck',[0,max(0,24.5-min(g.lowest('jaw'),g.lowest('head'))),0]);
  const pull=mul([0,-3,26],shot?pullAt(t,k):0);
  P(o,'arrow',...pull);
  g.string('string_top','antler_left',pull);
  g.string('string_bottom','antler_right',pull)
 }
}

// Each piece has its own landing spot, turn, release and time in the air.
// Coordinates are centres on the floor (x,z), followed by local rotation,
// release and impact in the one-second collapse and its place in the rebuild.
const kingBones={
 leg_left:[-12,-8,52,0,32,.01,.28,.04],leg_right:[15,7,-47,0,-26,.04,.32,.06],
 leg_left_lower:[-18,-4,-110,0,-22,.055,.35,.08],leg_right_lower:[21,10,90,0,20,.08,.39,.115],
 leg_left_foot:[-23,-10,60,0,10,.1,.32,.01],leg_right_foot:[26,3,-49,0,-8,.03,.34,.02],
 body_mass:[-3,13,-84,0,7,.075,.44,.14],
 torso_mass:[-10,1,-84,0,12,.12,.59,.23],
 tabard:[-23,15,85,0,5,.23,.67,.34],cape_mid:[-27,4,78,0,0,.15,.72,.27],
 cape_mid_low:[-37,8,8,0,0,.21,.81,.43],drape_right:[-12,19,-85,0,14,.22,.77,.36],
 arm_left:[-23,-16,-13,45,15,.14,.49,.35],arm_right:[20,17,7,12,8,.18,.52,.39],
 forearm_left:[-35,-9,43,0,18,.18,.57,.41],forearm_right:[28,-9,43,35,-26,.23,.64,.46],
 neck_mass:[-7,-11,-40,8,40,.26,.69,.51],
 head:[4,-19,5,25,65,.31,.8,.19],jaw:[12,-23,-6,0,22,.36,.84,.52],
 braid:[-9,-31,70,5,5,.42,.91,.57]
};
const seaBones={
 spine_3:[-27,124,18,0,-88,.005,.29,.01],spine_2:[17,101,-12,0,82,.07,.37,.085],
 spine_1:[-17,78,28,0,-86,.125,.46,.16],spine_0:[24,52,-18,0,79,.19,.58,.23],
 shred_0:[37,73,7,0,5,.27,.81,.49],shred_1:[-33,92,12,0,5,.25,.75,.4],
 arm_left:[43,39,-60,45,10,.08,.42,.07],arm_right:[-41,51,-80,45,-10,.12,.48,.12],
 forearm_left:[45,-9,-80,15,20,.16,.55,.25],forearm_right:[-49,12,-60,0,-30,.21,.63,.29],
 neck_mass:[-4,24,-82,0,20,.22,.61,.31],
 head:[0,-15,-20,0,60,.245,.73,.35],jaw:[-12,-29,30,45,-60,.32,.77,.47],
 antler_left:[29,17,40,-45,-10,.37,.82,.445],antler_right:[-28,31,-30,60,-30,.42,.86,.52],
 charm_0:[55,10,0,30,45,.47,.9,.59],charm_1:[-62,14,0,12,18,.51,.93,.61]
};

const crown=['head','jaw','braid','antler_left','antler_right','charm_0','charm_1'];
const skullSize=star=>star?1.2:3.3;
function scatter(m,g,star,stand){
 const pieces=Object.entries(star?seaBones:kingBones);
 if(!star)for(let i=0;i<5;i++)pieces.push(['orbit_'+i,[(i-2)*18,24-i%2*53,86,0,5,.24+i*.073,.78+.043*i,.41+i*.055]]);
 m.pose=stand;
 const starts=Object.fromEntries(pieces.map(([n])=>[n,g.centre(n)]));
 const floors=Object.fromEntries(pieces.map(([n])=>[n,g.lowest(n)]));
 return (o,name,t,len)=>{
  Object.assign(o,structuredClone(stand));
  const death=name=='death',down=death||name=='collapse',broken=name=='rebuild_cracked';
  const time=death?t/2.42:t/len;
  const vanish=down?ramp(time,.06,.44):1-ramp(time,.45,.93);
  S(o,'bow',1-.999*vanish);
  if(!star)S(o,'soul',1-.999*vanish);
  for(const [i,[n,[x,z,rx,ry,rz,release,land,wake]]]of pieces.entries()){
   if(!death&&n!='head'&&crown.includes(n))continue;
   const s=i%2?-1:1,late=.05*(i%4);
   let u,bounce=0;
   if(down){
    const drop=(time-release)/(land-release);
    u=max(0,min(1,drop))**2;
    if(drop>1)bounce=sin(PI*min(1,(drop-1)*4))*(1.8+i%4)*(1-ramp(time,.9,1));
   }else{
    const start=broken?.34+wake*.72:wake*.98,end=broken?.82+wake*.27:.73+wake*.42;
    // The pelvis holds on the first attempt. The upper bones miss twice.
    const catch1=pulse(time,wake*.19,.18+late*.5,.22+late*.48,.38+late*.3);
    const catch2=pulse(time,.36+wake*.12,.5+late*.25,.54+late*.2,.67+late*.2);
    const lift=ramp(time,start,end);
    u=(1-lift)*(1-(broken?catch1*(.78-wake*.98)+catch2*(.92-wake*.76):0));
    bounce=sin(PI*u)*(4+i%7)
   }
   const v=ease(u);
   const base=stand[n]??{};
   // Leave the crowned skull whole until the last death. On the size change
   // its drawing grows by exactly the factor the server shrinks the mob.
   if(n=='head'&&!death){
    const tip=sin(PI*u);
    o.head={p:mul(base.p??[0,0,0],1-v),s:1+(.29*skullSize(star)-1)*v,
     r:sum(mul(base.r??[0,0,0],1-v),[tip*13,-tip*17,tip*19])};
    o.jaw={r:[-tip*28,0,0]};
    if(star)for(const [side,sign]of sides){
     o['antler_'+side]={s:1-.46*v,r:[12*tip,0,-sign*15*tip]};
     o['charm_'+(sign>0?0:1)]={r:[tip*24,0,0]}
    }else o.braid={s:1-.35*v,r:[-72*v,0,tip*23]};
    const floor=star?24:0,low=min(...crown.filter(b=>g.points[b]).map(g.lowest));
    const [a,,b]=g.centre(n);
    g.shift(n,[-v*a,max(floor+.203-low,(floor+.203-low)*v)+bounce+tip*4,-v*b]);
    continue
   }
   const r=mix(base.r??[0,0,0],[rx,ry,rz],v);
   r[1]+=s*(death?44:17)*sin(PI*u);
   o[n]={r,p:base.p??[0,0,0],s:(base.s??1)*(1-u*(star?.17:.09))};
   const from=starts[n],target=mix(from,[x*(death?1.22:1),0,z],v);
   const drift=sin(PI*u);
   const here=g.centre(n),floor=(star?24:0)+.35;
   // Rotate on the table after impact, never about a parent still in the air.
   const y=(1-u)*floors[n]+u*floor+bounce+drift*(3+i%6);
   g.shift(n,[target[0]+s*drift*(broken?11:6)-here[0],y-g.lowest(n),target[2]-here[2]])
  }
 }
}

// The server scales the entity to 29 percent and replaces the heap with block displays.
function skull(m,g,star){
 const keep=new Set(crown);
 const hide=Object.keys(g.points).filter(n=>!keep.has(n)&&!n.startsWith('warn')&&!n.startsWith('string'));
 return (o,name,t,len)=>{
  for(const n of hide)S(o,n,.001);
  S(o,'bow',.001);
  const hop=name=='unstrung',u=t/len,h=sin(PI*u)**2,s=sin(2*PI*u);
  S(o,'head',skullSize(star));
  R(o,'head',(hop?-15:9)*s,star?16*s:-10*s,h*(star?15:-13));
  R(o,'jaw',-h*(hop?23:33)+s*4);
  if(star)for(const [n,sign]of sides){
   S(o,'antler_'+n,.54);
   R(o,'antler_'+n,h*13,sign*s*11,-sign*h*13);
   R(o,'charm_'+(sign>0?0:1),s*31)
  }else{
   R(o,'braid',-72+s*24,0,h*23);S(o,'braid',.65)
  }
  const [x,,z]=g.centre('head');
  const low=min(...[...keep].filter(n=>g.points[n]).map(g.lowest));
  P(o,'body',-x+s*6,.7-low+h*(hop?star?32:40:5),-z)
 }
}

// Key the union of the channels, so interrupted moves can blend every bone.
export function animate(m,star){
 const g=skeletonRig(m),standing=star?beast(m,g):king(m,g);
 const still=m.pose={};standing(still,'rest',0,1);
 const fall=scatter(m,g,star,still),loose=skull(m,g,star);
 const clips={},channels={};
 function clip(name,len,fn,loop='once',hz=20){
  const frames=[],N=Math.round(len*hz);
  for(let i=0;i<=N;i++){
   const t=+(i*len/N).toFixed(4),o=m.pose={};
   fn(o,name,t,len);
   if(!star&&name!='soul_lance')S(o,'warn_lance',.12);
   for(const [j,n] of Object.keys(g.bones).filter(n=>n.startsWith('warn_')&&n!='warn_lance').entries()){
    if(n.startsWith('warn_spine_')&&fn==fall){
     const mass=g.bones[n].parent+'_mass';
     g.shift(n,sub(at(g.matrix(mass),g.pivot(n)),at(g.matrix(n),g.pivot(n))))
    }
    const fire=sin(PI*t/len)*sin(t*(15+j%5)+j*1.6);
    S(o,n,1+.19*fire);
    R(o,n,4*fire,0,6*fire)
   }
   for(const [b,ch] of Object.entries(o))for(const c of Object.keys(ch))(channels[b]??=new Set()).add(c);
   frames.push([t,o])
  }
  clips[name]={frames,length:len,loop}
 }
 clip('idle',8,standing,'loop');
 clip('walk',star?3.2:1.4,standing,'loop',60);
 if(star)clip('spawn',2.5,standing);
 for(const [n,[,len]]of Object.entries(take))clip(n,len,standing,'once',star?40:120);
 clip('collapse',1,fall,'hold',60);
 clip('death',3.6,fall,'hold',40);
 clip('rebuild',1.5,fall,'once',40);
 clip('rebuild_cracked',4,fall,'once',40);
 clip('unstrung',star?.8:.4,loose,'loop',60);
 clip('unstrung_rest',.8,loose,'loop',60);
 m.pose=null;
 m.anims={};
 for(const [name,{frames,length,loop}] of Object.entries(clips)){
  const keys={};
  for(const [b,ch]of Object.entries(channels))for(const c of ch){
   const ks=frames.map(([t,o])=>{
    const v=o[b]?.[c]??(c=='s'?1:[0,0,0]);
    return [t,c=='s'?+v.toFixed(4):v.map(x=>+x.toFixed(3))]
   });
   (keys[b]??={})[c]=thin(ks,c=='s'?.001:b.startsWith('leg_')?.006:b.startsWith('warn_')?.15:.04)
  }
  m.anims[name]={length,loop,keys}
 }
 m.anims.walk.steps=[.4,.9].map(f=>+(m.anims.walk.length*f).toFixed(2));
 checkSkeleton(m,star,g,SPEEDS[+star])
}
