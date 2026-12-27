// Bloodfire banks the grate on one fist and lashes out low. World-Ender folds along the spine,
// lifts the split back in a great arch and takes the weight of the jaw last.
import {ease,track} from './boss_kit.mjs';
import {support} from './creeper_support.mjs';

const ramp=(t,a,b)=>ease(Math.max(0,Math.min(1,(t-a)/(b-a))));
const arc=(t,a,b,c)=>ramp(t,a,b)-ramp(t,b,c);
const wave=(t,hz)=>Math.sin(2*Math.PI*t*hz);

// The little breath under the great one. The head turns against the rising shoulder.
function pose(t,L,star,{x=0,y,z=0,pitch,bank=0,twist=0,neck,nod,turn=0,reach=0,core,tuck=0,airflow=1}){
 const breath=airflow*Math.sin(Math.PI*t/L)**2, k=star?1.5:1;
 const air=late=>breath*wave(t-late,star?.76:1.1);
 return {
  body:{p:[k*(x+.32*air(0)),k*(y+.46*air(.07)),k*z],r:[0,0,0]},
  torso:{r:[pitch+.8*air(.13),twist,bank+.65*air(.2)],p:[0,0,0]},
  neck:{p:[0,k*tuck,k*reach],r:[neck+air(.23),turn,-bank*.42]},
  head:{p:[0,0,0],r:[nod+1.6*air(.32),-.22*turn,-.4*bank+air(.4)]},
  core:{s:core+.025*air(.06)},lift:{}
 };
}

// Feet leave vertically, travel in the air, and stop travelling before they land.
function step(P,leg,t,a,b,height,z,x=0){
 const l='leg_'+leg,side=l.endsWith('right')?1:-1,u=Math.max(0,Math.min(1,(t-a)/(b-a)));
 const travel=ramp(u,.12,.88);
 P.lift[l]=(P.lift[l]??0)+height*Math.sin(u*Math.PI)**2;
 (P.step??={})[l]=(P.step[l]??0)+travel*z;
 (P.spread??={})[l]=(P.spread[l]??0)+side*travel*x;
}
function strideOut(P,leg,t,a,b,c,d,h,z,x=0){
 step(P,leg,t,a,b,h,z,x);
 step(P,leg,t,c,d,h*.55,-z,-x);
}

// A fist strides past the tucked jaw. The hips drive first and the ribs recoil
// before the hind legs yield. World-Ender's weight hangs over its heels instead.
function butt(t,s){
 if(s){
  const rear=d=>arc(t,.04+d,.75+d,1.07+d);
  const drop=d=>arc(t,.8+d,1.1+d,2.07+d);
  const P=pose(t,2.3,true,{
   y:-3*arc(t,0,.21,.46)+8*rear(0)-6*drop(.005)+1.5*arc(t,1.31,1.72,2.14),
   z:5*rear(0)-12*drop(-.03)+2*arc(t,1.13,1.47,2.12),
   pitch:37*rear(.03)-7*drop(.03),bank:3*rear(.03)-4*arc(t,1.1,1.54,2.1),
   neck:rear(.06)+18*drop(.08),nod:-30*rear(.09)-6*drop(.13)+13*arc(t,1.34,1.87,2.3),
   reach:-1.1*arc(t,.94,1.07,1.22),core:1+.35*rear(.03)-.19*drop(.08)+.13*arc(t,1.4,1.83,2.3)
  });
  P.open=rear(.05);
  for(const [leg,d] of [['front_left',0],['front_right',.06]]){
   P.lift['leg_'+leg]=54*arc(t,.2+d,.8+d,1.1);
   strideOut(P,leg,t,.68,1.1,1.43+3*d,1.91+3*d,0,-24,11);
   step(P,leg,t,1.43+3*d,1.91+3*d,14,0);
  }
  return P;
 }
 // Hold the compression as the shoulders continue to wind.
 const load=d=>ramp(t,d,.49+d)-ramp(t,.64+d,.86+d);
 const drive=d=>arc(t,.64+d,.9+d,1.74+d);
 const rebound=d=>arc(t,.92+d,1.17+d,1.66+d);
 const P=pose(t,1.9,false,{
  x:-3*load(.02)+3*drive(.02),y:-13*load(0)-2*drive(0)-7*rebound(.08),
  z:15*load(0)-20*drive(0)+4*rebound(.13),
  pitch:-12*load(.02)+6*drive(-.025)-11*rebound(0),
  bank:6*load(.04)-6*drive(.02)+5*rebound(.07),twist:-6*load(.05)+5*drive(.02),
  neck:64*load(.05)-7*drive(.02)+26*rebound(.07),tuck:6*load(.04),
  turn:18*load(.06)-10*rebound(.1)+12*arc(t,1.21,1.55,1.9),
  nod:-29*load(.06)+14*rebound(.12),reach:4*load(.04)-4.05*arc(t,.75,.91,1.14),
  core:1+.34*load(.04)+.09*arc(t,.47,.68,.82)-.23*drive(.07)+.17*arc(t,1.16,1.43,1.9)
 });
 strideOut(P,'front_right',t,.62,.9,1.35,1.77,19,-19,5);
 return P;
}

// One breath pays for all three. Only the throat and the coal pulse with each launch.
function spit(t,s){
 const L=s?2.6:2.4, gather=d=>arc(t,d,.72+d,1+d), out=d=>arc(t,.78+d,1.04+d,L-.2+d);
 const shot=d=>[1,1.2,1.4].reduce((v,h,i)=>v+arc(t,h-.13+d,h+d,h+.14+d)*(1-i*.12),0);
 const sweep=arc(t,.95,1.2,1.43)-arc(t,1.2,1.4,1.97);
 const P=s?pose(t,L,s,{
  y:-8*gather(0)-5*out(0),z:6*gather(0)-7*out(.03),
  bank:-6*gather(.04)+4*out(.07),pitch:11*gather(.07)+6*arc(t,.86,1.19,1.8)-3*shot(-.07),
  neck:16*gather(.13)-10*shot(-.03)+16*out(.1),turn:21*sweep+16*arc(t,1.46,2.06,L),
  nod:-7*gather(.19)-10*shot(0)+9*arc(t,1.4,1.81,L),reach:-4*shot(0),
  core:1+.23*gather(.03)+.13*out(.03)-.24*shot(-.06)-.22*arc(t,1.1,1.54,L)
 }):pose(t,L,s,{
  x:-gather(0)+2*arc(t,.73,1.33,L),y:-7*gather(.05)-5*out(.08),z:7*gather(0)-8*out(0),
  pitch:8*gather(.09)+6*out(.07)-3*shot(-.05),bank:3*gather(.02)-5*out(.06),twist:-gather(.07)+5*sweep,
  neck:21*gather(.12)+19*out(.1)-14*shot(-.03),turn:25*sweep+18*arc(t,1.44,1.86,L),nod:4*gather(.15)-7*shot(0)+12*arc(t,1.36,1.78,L),
  reach:-4.2*shot(0),core:1+.24*gather(.06)+.13*out(.04)-.26*shot(-.06)-.1*arc(t,1.28,1.57,L)
 });

 P.open=gather(0)+.7*out(0);
 strideOut(P,s?'front_left':'front_right',t,.39,.98,1.57,2.17,s?24:14,s?-13:-6,s?10:7);
 return P;
}

// The roar opens one flank like a fan. The larger one lifts both arms together.
function rage(t,s){
 const L=s?2.4:2.1, crush=d=>arc(t,d,.7+d,.99+d), rise=d=>arc(t,.68+d,1.03+d,1.55+d);
 const split=arc(t,.82,1.22,L), stamp=arc(t,1.27,1.56,L);
 const P=pose(t,L,s,{
  x:(s?0:-6)*rise(0)+2*stamp,y:-12*crush(0)+(s?5:2)*rise(0)-8*stamp,z:6*rise(0)-4*stamp,
  pitch:-9*crush(.03)+(s?21:12)*rise(.02)-7*stamp,bank:-crush(0)+(s?-5:13)*rise(.02)-8*stamp,
  twist:(s?-6:12)*rise(.08),neck:22*rise(.1)+15*stamp,turn:(s?23:-25)*split+(s?-25:12)*stamp,
  nod:8*rise(.16)-10*arc(t,1.39,1.76,L)+6*arc(t,1.65,L-.21,L),core:1-.24*crush(0)+.44*rise(.02)+.06*split*wave(t,3.1)-.19*stamp
 });
 P.open=crush(0)+rise(.04)+stamp;
 if(s){
  for(const leg of ['front_left','front_right']){
   const d=leg=='front_left'?.14:0;
   P.lift['leg_'+leg]=(leg=='front_left'?42:34)*arc(t,.55,1.11,1.52);
   strideOut(P,leg,t,.73,1.48,1.66+d,2.16+d,0,leg=='front_left'?13:-7,21);
   step(P,leg,t,1.66+d,2.16+d,12,0);
  }
 }else{
  P.lift.leg_front_right=41*arc(t,.51,1.19,1.54);
  strideOut(P,'front_right',t,.55,1.36,1.62,1.99,0,-3,13);
  step(P,'front_right',t,1.62,1.99,9,0);
 }
 return P;
}

// Warm behind the bars before any chimney catches. Keep the chin hanging until the flare.
function relight(t,s){
 const L=s?2.75:2.5;
 const cold=d=>1-ramp(t,.83+d,1.22+d), catchAt=d=>arc(t,.94+d,1.26+d,L-.23+d);
 const spark=arc(t,.05,.39,.66), air=arc(t,.32,.97,1.4);
 const glow=track([0,.6],[.32,.98],[.49,.75],[.9,1.08],[1.07,1.16],[1.25,1.34],[1.78,1.08],[L,1])(t);
 const P=s?pose(t,L,s,{
  y:-7*cold(0)+1.7*spark+3*air-2*catchAt(.06),z:3*air-2*catchAt(.08),
  pitch:-3*cold(.09)+2.4*spark+3*air+16*catchAt(.06),bank:2*air-3*catchAt(.14),
  neck:11*cold(.14)+21*catchAt(.12),nod:6*cold(.2)+10*catchAt(.22)-16*air-7*arc(t,1.77,2.31,L),
  turn:-9*spark+15*arc(t,.55,1.46,L)-18*arc(t,1.4,2.17,L),core:glow
 }):pose(t,L,s,{
  x:-2*spark+2.5*air-2*catchAt(.07),y:-8*cold(.05)+2.2*spark+3*air,
  z:3*air-3*catchAt(.06),pitch:-6*cold(.04)+4*arc(t,.33,.53,.76)+15*catchAt(.03),
  bank:-6*spark+8*air-5*catchAt(.09),neck:15*cold(.08)+19*catchAt(.13),
  nod:6*cold(.16)+8*catchAt(.2)-8*arc(t,1.62,2.1,L),turn:-9*arc(t,.14,.52,.83)+14*air-16*catchAt(.1)+9*arc(t,1.73,2.22,L),core:glow
 });

 P.open=catchAt(.02);
 strideOut(P,'front_right',t,.77,1.44,1.79,2.33,s?28:22,s?6:10,s?16:7);
 return P;
}

// The main blast and both pulses land in the same crouch. They only start cooling
// after contact, so the first pulse can come straight out of the blast.
function crouch(s,spent){
 return {y:s?-7:-8,pitch:s?-3:-7+spent,neck:(s?15:25)-(s?4:10)*spent,nod:-1+7*spent,core:1.22-.62*spent};
}
function blast(t,s){
 const down=arc(t,0,.74,1.51),up=d=>arc(t,.86+d,1.69+d,1.92+d);
 const q=arc(t,.41,1.68,1.89)*wave(t,s?4.2:5);
 const drop=ramp(t,1.78,2),spent=ramp(t,2,2.19);
 const end=crouch(s,spent);
 const P=pose(t,3,s,{
  airflow:1-ramp(t,1.64,2)+ramp(t,2.19,2.5),x:.56*q+(s?-2:0)*down,
  y:-14*down+19*up(0)+end.y*drop,z:4*down+3*up(0),
  pitch:-12*down+(s?20:23)*up(.04)+q+end.pitch*drop,
  bank:q+(s?-5:9)*up(.02),neck:24*down+11*up(.07)+end.neck*drop,
  nod:7*up(.07)+end.nod*drop,turn:3*q+(s?9:-17)*arc(t,.59,1.61,1.98),
  core:track([0,1],[.56,.72],[1.28,1.25],[1.62,1.16],[1.9,1.45],[2,1.22],[2.19,.6],[3,.58])(t)
 });
 P.open=down+up(.05);
 // The arms open while the hind feet are still driving against the ground.
 const k=s?1.5:1;
 for(const side of ['left','right']){
  const high=side=='right',height=s?(high?65:52):(high?50:37);
  P.lift['leg_front_'+side]=k*height*arc(t,.85,s?(high?1.74:1.64):1.69,2);
  P.lift['leg_back_'+side]=k*17*arc(t,1.36,1.71,1.96);
  strideOut(P,'front_'+side,t,1.09,1.64,1.66,1.93,0,k*(s?-3:side=='right'?12:2),k*(s?23:19));
  strideOut(P,'back_'+side,t,1.4,1.64,1.66,1.93,0,k*9,k*9);
 }
 return P;
}

export const crawlSpeed=.8;
// Start mid-stride, both diagonals directly under the joints. When stepping
// out of burnout the only change at the feet is a small lift, never a slide.
const phase={leg_back_left:0,leg_front_left:.5,leg_back_right:.5,leg_front_right:0};
function stride(P,L,u,l,s){
 const swing=s?.36:.4;
 const w=(u+swing/2+phase[l])%1;
 const v=Math.min(1,w/swing);
 const up=Math.sin(v*Math.PI)**2;
 const drag=l.endsWith('front_left');
 P.lift[l]=up*(s?4.4:3.5)*(drag?.5:1)*(1+(v-.5)*(l.includes('front')?1:-1));
 P.step[l]=crawlSpeed*16*L*((1-swing)/2+w-v**3*(10-15*v+6*v*v));
}
function cold(t,s,L,walking){
 const u=t/L, gasp=wave(u,2), sway=wave(u,1), rest=crouch(s,1);
 const P=pose(t,L,s,{...rest,
  x:sway*(s?2:1.6),y:rest.y+gasp*1.25,bank:sway*(s?3:4),pitch:rest.pitch+gasp*1.4,
  neck:rest.neck-2*gasp+3*sway*sway+(s?3:4)*wave(u,2)*sway,turn:sway*(s?9:13)-3*gasp,nod:6-6*sway+(walking?2:4)*sway*sway,core:.6+gasp*.055
 });
 if(walking){
  P.step={};
  for(const l of Object.keys(phase))stride(P,L,u,l,s);
 }
 return P;
}

// Pulse two interrupts pulse one right at the burst. The recoil at the start of the next
// warning is also the first pulse's follow-through. Only the last runs on into burnout.
function pulse(t,s){
 const hit=s?1.7:1.65,L=hit+.3;
 const rise=d=>arc(t,d,hit-.34+d,hit-.12+d);
 const echo=d=>arc(t,d,.32+d,.77+d), rattle=wave(t,s?3.4:5)*arc(t,.64,hit-.2,hit);
 const spent=ramp(t,hit,L);
 const end=crouch(s,spent);
 const coal=track([0,1.22],[.28,.87],[.65,.96],[hit-.18,1.17],[hit,1.22],[L,.6])(t);
 const P=pose(t,L,s,{
  x:(s?-2:4)*echo(0)+(s?2:-4)*rise(.05),airflow:1-ramp(t,hit-.25,hit),
  y:end.y+12*rise(0)+4*echo(0)-8*arc(t,.33,.72,1.25),z:5*rise(.02)-3*echo(.1),
  pitch:end.pitch+(s?16:18)*rise(.06)+5*echo(.07)-8*arc(t,.35,.72,1.24),
  bank:(s?6:-8)*echo(.06)+(s?-6:12)*rise(.05)+rattle,
  neck:end.neck-(s?6:14)*rise(.03)+11*rise(.11)+7*echo(.16),
  nod:end.nod-6*rise(.1)-13*echo(.21),turn:(s?-18:-15)*rise(.09)-(s?12:-13)*echo(.1),core:coal
 });
 P.open=.9*rise(.09);
 for(const side of ['left','right']){
  const leg='front_'+side,k=s?1.5:1;
  P.lift['leg_'+leg]=k*(side=='left'?(s?23:14):(s?38:27))*arc(t,.68,hit-.29,hit);
  strideOut(P,leg,t,.78,hit-.32,hit-.29,hit-.03,0,k*(side=='left'?5:13),k*(s?15:side=='left'?7:14));
 }
 return P;
}

function hurt(t,s){
 const L=s?1.55:1.25;
 const hit=d=>arc(t,d,.25+d,L-.26+d),after=d=>arc(t,.24+d,.57+d,Math.min(L,L-.13+d));
 const P=s?pose(t,L,s,{
  y:-9*hit(.04)-4*after(.11),z:8*hit(0)-3*after(.13),pitch:-3*hit(.09)+7*after(.03),bank:-7*hit(.03)+8*after(.13),
  neck:8*hit(.15)-5*after(.12),turn:-15*hit(.13)+17*after(.21)-7*arc(t,.84,1.27,L),nod:10*hit(.24)-9*after(.24),core:1-.2*hit(.09)+.08*after(.06)
 }):pose(t,L,s,{
  x:2.4*hit(0)-1.6*after(0),y:-6*hit(.04)-4*after(.04),z:8*hit(.02),
  pitch:6*hit(.06)-6*after(.05),bank:9*hit(.08)-11*after(.12),twist:-3*hit(.08),
  neck:6*hit(.12),turn:20*hit(.15)-18*after(.17)+8*arc(t,.76,1.03,L),nod:8*hit(.23)-6*after(.23),core:1-.22*hit(.02)+.1*after(.09)
 });

 P.open=hit(.03);
 strideOut(P,'front_right',t,.03,.49,.69,L-.05,s?20:14,s?15:10,s?8:11);
 return P;
}

// Each grip fails separately. The last air raises the ribs once more.
function death(t,s){
 const L=s?4:3.4;
 const fold=d=>ramp(t,.29+d,1.23+d),gasp=d=>arc(t,1.16+d,(s?2:1.73)+d,(s?2.63:2.17)+d);
 const fall=d=>ramp(t,(s?2.17:1.74)+d,(s?2.73:2.21)+d);
 const P=pose(t,L,s,{
  airflow:1-fall(.17),x:3*arc(t,0,.5,1.22)+(s?-3:-10)*fold(0)+(s?3:-11)*fall(.02),
  y:-9*fold(0)+(s?8:4)*gasp(0)-15*fall(s?0:.24),z:4*arc(t,0,.53,1.7)-(s?10:2)*fall(.02),
  pitch:9*arc(t,0,.55,1.43)-4*fold(.04)+(s?16:11)*gasp(.06)-(s?25:5)*fall(.04),
  bank:-5*arc(t,.08,.64,1.42)+(s?6:12)*fold(.12)-7*gasp(.08)+(s?-6:50)*fall(.08),
  neck:14*arc(t,.14,.67,1.52)+12*fold(.11)+14*gasp(.09)+9*fall(.13),
  turn:10*arc(t,0,.68,1.7)-14*fold(.21)+9*gasp(.17)+(s?14:-10)*fall(.11),
  nod:9*arc(t,.12,.86,1.7)-9*fall(.14),
  core:track([0,1],[.58,1.24],[1.32,.56],[s?2.16:1.89,1.26],[L-1,.53],[L-.7,.68],[L-.18,.10],[L,.001])(t)
 });
 P.open=.9*fold(0)+(s?-.4:.01)*fall(.06);
 if(!s){
  // Roll towards the planted right hand. Let the head follow after the ribs.
  P.body.p[0]*=-1;
  P.torso.r[2]*=-1;
  P.neck.r[1]*=-1;
  P.neck.r[2]*=-1;
  P.head.r[2]=-P.head.r[2]-37*fall(.14);
  P.head.r[0]-=8*fall(.15);
  step(P,'back_right',t,.19,.9,7,18,27);
  step(P,'front_right',t,.63,1.35,10,-10,21);
  step(P,'back_left',t,1.85,2.34,10,15,-10);
  step(P,'front_left',t,1.48,2.27,12,-17,-31);
  P.roll=-fall(.02);
  P.lift.leg_back_left+=21*fall(.01);
  P.lift.leg_front_left+=23*fall(.01);
  return P;
 }
 // Turn the forearm onto its flat side before the chin takes the weight.
 P.wrist=67*fall(.04);
 P.head.r[2]-=8*arc(t,2.19,2.61,2.98)+4*fall(.18);
 step(P,'back_left',t,.28,.81,6,12,10.5);
 step(P,'back_right',t,.81,1.36,7,6,13.5);
 step(P,'front_left',t,1.07,1.62,10,-4.5,15);
 step(P,'front_right',t,2,2.71,14,-38,30);
 step(P,'front_left',t,2.23,2.82,8,-36,16);
 return P;
}

export const strikes=star=>({headbutt:star?1.1:.9,pulse:star?1.7:1.65});
export function pressure(m,legs,s){
 const {clip,check,join}=support(m,legs);
 const cycle=s?3.2:2.4;
 const moves={cataclysm:[3,blast],burnout:[cycle,t=>cold(t,s,cycle,false)],crawl:[cycle,t=>cold(t,s,cycle,true)],
  headbutt:[s?2.3:1.9,butt],pulse:[strikes(s).pulse+.3,pulse],
  ember_spit:[s?2.6:2.4,spit],enrage:[s?2.4:2.1,rage],relight:[s?2.75:2.5,relight],
  hurt:[s?1.55:1.25,hurt],death:[s?4:3.4,death]};
 for(const [name,[L,f]] of Object.entries(moves)){
  m.anims[name]=clip(L,t=>f(t,s),name=='death');
  fire(m,m.anims[name],name,s);
  if(name=='headbutt')m.anims[name].steps=[strikes(s).headbutt];
  if(name=='burnout'||name=='crawl')m.anims[name].loop='loop';
  check(name,name=='crawl'?crawlSpeed:0,name=='headbutt'?strikes(s).headbutt:0);
 }
 for(const n of ['headbutt','hurt','death','ember_spit','enrage','cataclysm'])join('idle',0,n);
 for(const n of ['headbutt','hurt','ember_spit','enrage','relight'])join(n,m.anims[n].length,'idle');
 join('cataclysm',2,'pulse');
 join('pulse',strikes(s).pulse,'pulse');
 join('cataclysm',2.19,'burnout');
 join('pulse',m.anims.pulse.length,'burnout');
 join('burnout',cycle,'burnout');
 join('crawl',cycle,'crawl');
 join('burnout',0,'relight');
}

// Stacks answer the heat in the core one after another. Each tongue also moves on its own.
function fire(m,a,name,s){
 const L=a.length;
 const fix=x=>+x.toFixed(3);
 const coal=track(...a.keys.core.s);
 for(const [i,b] of m.flames.entries()){
  const rest=b.startsWith('fire_rest'),stage=rest?+b.at(-1):+b[5];
  const lag=.045*stage+(s?.07:.04)*(i%3);
  const key=a.keys[b]={r:[],s:[]};
  if(rest){
   const fromCold=['relight','burnout','crawl','pulse'].includes(name);
   const toIdle=['headbutt','ember_spit','enrage','relight','hurt'].includes(name);
   const vent=m.vents[b].map(fix);
   key.p=[[fromCold?0:.2,vent],[toIdle?L-.2:L,vent]];
   if(!fromCold)key.p.unshift([0,[0,0,0]]);
   if(toIdle)key.p.push([L,[0,0,0]]);
  }
  for(let j=0;j<=Math.round(L*20);j++){
   const t=j/20, u=t-lag;
   const life=name=='relight'?ramp(u,.13+.12*stage,.78+.14*stage):
    name=='death'?1-ramp(t,L-1.77-.14*stage,L-.57-.15*stage-.04*(i%3)):1;
   const trail=name=='cataclysm'?arc(t,1.28,1.69,1.95):0;
   const heat=(1+(coal(u)-1)*(rest?1.55:1.05))*(1-.14*trail);
   const phase=i*2.4, fast=wave(t,Math.round(L*(2.1+i*.83%1.9))/L);
   const beat=Math.sin(phase+t*2*Math.PI*Math.round(L*(2.1+i*.83%1.9))/L);
   const slow=t*2*Math.PI*Math.round(L*(1.3+i*.47%1.1))/L;
   key.s.push([t,fix(Math.max(.001,life*heat*(1+.16*beat+.07*Math.sin(slow))))]);
   key.r.push([t,[fix(5*Math.sin(slow+phase)+7*trail),0,fix(7*Math.sin(slow+phase*2)+3*fast)]]);
  }
 }
}
