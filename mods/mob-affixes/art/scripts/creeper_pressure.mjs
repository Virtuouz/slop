// Bloodfire banks the grate on one fist and lashes out low. World-Ender folds along the spine,
// lifts the split back in a great arch and takes the weight of the jaw last.
import {ease,track} from './boss_kit.mjs';
import {support} from './creeper_support.mjs';

const ramp=(t,a,b)=>ease(Math.max(0,Math.min(1,(t-a)/(b-a))));
const arc=(t,a,b,c)=>ramp(t,a,b)-ramp(t,b,c);
const wave=(t,hz)=>Math.sin(2*Math.PI*t*hz);

// The little breath under the great one. The head turns against the rising shoulder.
function pose(t,L,star,{x=0,y,z=0,pitch,bank=0,twist=0,neck,nod,turn=0,reach=0,core,lift=0,airflow=1}){
 const breath=airflow*Math.sin(Math.PI*t/L)**2, k=star?1.5:1;
 const air=late=>breath*wave(t-late,star?.76:1.1);
 return {
  body:{p:[k*(x+.32*air(0)),k*(y+.46*air(.07)),k*z],r:[0,0,0]},
  torso:{r:[pitch+.8*air(.13),twist,bank+.65*air(.2)],p:[0,0,0]},
  neck:{p:[0,0,k*reach],r:[neck+air(.23),turn,-bank*.42]},
  head:{p:[0,0,0],r:[nod+1.6*air(.32),-.22*turn,-.4*bank+air(.4)]},
  core:{s:core+.025*air(.06)},lift:{leg_front_right:k*lift}
 };
}

// Weight first, then the shoulders. At contact the skull is still travelling through the turn.
function butt(t,s){
 const hit=s?1.1:.9,L=s?2.3:1.9;
 const load=d=>arc(t,d,hit-.24+d,hit-.08+d);
 const throwAt=d=>arc(t,hit-.22+d,hit-.08+d,L-.18+d);
 const catchAt=d=>arc(t,hit-.06+d,hit+.16+d,L-.08+d);
 const snap=arc(t,hit-(s?.12:.09),hit-(s?.035:0),hit+.16);
 const tug=arc(t,.13,hit-.16,hit+.1)*wave(t,5);
 if(s)return pose(t,L,s,{
  y:-3.2*load(0)-5*catchAt(0),z:5*load(0)-8*throwAt(.03),
  pitch:15*load(.05)-4*catchAt(.08),bank:4*load(.02)-5*catchAt(.06),
  neck:14*load(.08)-6*throwAt(.08)+9*catchAt(.08),
  nod:-16*load(.12)-5*throwAt(.1)+10*arc(t,hit,hit+.42,L)-5*arc(t,1.5,1.93,L),
  reach:3*load(.05)-2*throwAt(.08)-8*snap,core:1+.24*load(.04)+.02*tug-.17*catchAt(.03)+.08*arc(t,1.38,1.76,L)
 });
 return pose(t,L,s,{
  x:-3*load(0)+3.2*catchAt(0),y:-3*load(0)-4*catchAt(0),z:5.5*load(0)-9*throwAt(.03),
  pitch:8*load(.04)-5*catchAt(.06),bank:6*load(.03)-6*catchAt(.07),twist:-8*load(.04)+5*catchAt(.04),
  neck:29*load(.09)-5*throwAt(.08),turn:16*load(.09)-12*arc(t,hit-.02,hit+.23,L)+7*arc(t,1.25,1.59,L),
  nod:-10*load(.13)+9*arc(t,hit,hit+.27,L),reach:-2*throwAt(.08)-4.5*snap,
  core:1+.28*load(.04)+.04*tug-.2*catchAt(.03)+.09*arc(t,1.25,1.49,L)
 });
}

// One breath pays for all three. Only the throat and the coal pulse with each launch.
function spit(t,s){
 const L=s?2.6:2.4, gather=d=>arc(t,d,.72+d,1+d), out=d=>arc(t,.78+d,1.04+d,L-.2+d);
 const shot=d=>[1,1.2,1.4].reduce((v,h,i)=>v+arc(t,h-.13+d,h+d,h+.14+d)*(1-i*.12),0);
 const sweep=arc(t,.95,1.2,1.43)-arc(t,1.2,1.4,1.97);
 if(s)return pose(t,L,s,{
  y:-4*gather(0)-3*out(0),z:4*gather(0)-3.4*out(.03),
  bank:-6*gather(.04)+4*out(.07),pitch:11*gather(.07)+4*arc(t,.86,1.19,1.8)-3*shot(-.07),
  neck:16*gather(.13)-9*shot(-.03)+6*out(.1),turn:12*sweep+9*arc(t,1.52,2.06,L),
  nod:-7*gather(.19)-9*shot(0)+6*arc(t,1.4,1.76,L),reach:-4*shot(0),
  core:1+.23*gather(.03)+.13*out(.03)-.24*shot(-.06)-.22*arc(t,1.1,1.54,L)
 });
 return pose(t,L,s,{
  x:-2.5*gather(0)+2*arc(t,.73,1.33,L),y:-2*gather(.05)-2.5*out(.08),z:3*gather(0)-3*out(0),
  pitch:7*gather(.09)-3*shot(-.05),bank:6*gather(.02)-5*out(.06),twist:-4*gather(.07)+5*sweep,
  neck:21*gather(.12)+13*out(.1)-14*shot(-.03),turn:19*sweep+11*arc(t,1.52,1.93,L),nod:4*gather(.15)-7*shot(0)+7*arc(t,1.36,1.73,L),
  reach:-3.8*shot(0),core:1+.24*gather(.06)+.13*out(.04)-.26*shot(-.06)-.1*arc(t,1.28,1.57,L)
 });
}

// One fist lifted against the pressure, then the weight lands on it. The larger boss
// keeps both planted and rises between them, the roar rolling back down the spine.
function rage(t,s){
 const L=s?2.4:2.1, crush=d=>arc(t,d,.76+d,.97+d), rise=d=>arc(t,.71+d,.98+d,L-.22+d);
 const split=arc(t,.82,1.22,L), stamp=arc(t,1.27,1.51,L);
 if(s)return pose(t,L,s,{
  y:-6*crush(0)-1.5*rise(0)-2*stamp,z:-3*crush(.07)+5*rise(.05),
  pitch:-4*crush(.07)+14*rise(.04)-5*stamp,bank:3*crush(.02)-6*split,
  neck:22*rise(.14),nod:15*split-9*arc(t,1.34,1.8,L),turn:12*rise(.2)-20*stamp,
  core:1-.18*crush(0)+.35*rise(.02)+.07*split*wave(t,3.1)-.11*stamp
 });
 return pose(t,L,s,{
  x:-3*rise(0)+2*stamp,y:-6*crush(0)-5*stamp,z:3*rise(0),
  pitch:-6*crush(.03)+9*rise(.05)-6*stamp,bank:-5*crush(0)+9*rise(.02)-9*stamp,
  twist:6*rise(.08),neck:26*rise(.1),turn:-18*split+12*stamp,nod:12*rise(.18)-9*arc(t,1.39,1.68,L),
  lift:14*arc(t,.57,1.08,1.46),core:1-.15*crush(0)+.34*rise(.02)-.17*stamp
 });
}

// Warm behind the bars before any chimney catches. Keep the chin hanging until the flare.
function relight(t,s){
 const L=s?2.75:2.5;
 const cold=d=>1-ramp(t,.83+d,1.22+d), catchAt=d=>arc(t,.94+d,1.26+d,L-.23+d);
 const spark=arc(t,.05,.39,.66), air=arc(t,.32,.97,1.4);
 const glow=track([0,.6],[.32,.98],[.49,.75],[.9,1.08],[1.07,1.16],[1.25,1.34],[1.78,1.08],[L,1])(t);
 if(s)return pose(t,L,s,{
  y:-7*cold(0)+1.7*spark+3*air-2*catchAt(.06),z:3*air-2*catchAt(.08),
  pitch:-3*cold(.09)+2.4*spark+3*air+10*catchAt(.06),bank:2*air-3*catchAt(.14),
  neck:11*cold(.14)+21*catchAt(.12),nod:6*cold(.2)+14*catchAt(.22)-13*air,
  turn:-5*spark+8*arc(t,.55,1.46,L),core:glow
 });
 return pose(t,L,s,{
  x:-2*spark+2.5*air-2*catchAt(.07),y:-8*cold(.05)+2.2*spark+3*air,
  z:3*air-3*catchAt(.06),pitch:-6*cold(.04)+3*spark+8*catchAt(0),
  bank:-6*spark+8*air-5*catchAt(.09),neck:15*cold(.08)+19*catchAt(.13),
  nod:6*cold(.16)+8*catchAt(.2),turn:-9*arc(t,.14,.52,.83)+14*air-16*catchAt(.1),core:glow
 });
}

// The main blast and both pulses land in the same crouch. They only start cooling
// after contact, so the first pulse can come straight out of the blast.
function crouch(s,spent){
 return {y:s?-7:-8,pitch:s?-3:-7+spent,neck:(s?15:25)-(s?4:10)*spent,nod:-1+7*spent,core:1.22-.62*spent};
}
function blast(t,s){
 const down=arc(t,0,.52,1.86),up=d=>arc(t,.48+d,1.73+d,1.93+d);
 const q=arc(t,.41,1.68,1.89)*wave(t,s?4.2:5);
 const drop=ramp(t,1.78,2),spent=ramp(t,2,2.19);
 const end=crouch(s,spent);
 return pose(t,3,s,{
  airflow:1-ramp(t,1.64,2)+ramp(t,2.19,2.5),x:.56*q+(s?-1.25:1.7)*down,y:-5*down-2*up(0)+end.y*drop,
  pitch:-5*down+(s?10:12)*up(.04)+q+end.pitch*drop,
  bank:2*q+(s?-5:6)*up(.02),neck:(s?21:17)*up(.07)+end.neck*drop,
  nod:7*up(.07)+end.nod*drop,turn:3*q+(s?9:-10)*arc(t,.59,1.61,1.98),
  core:track([0,1],[.56,.84],[1.28,1.15],[1.62,1.05],[1.9,1.28],[2,1.22],[2.19,.6],[3,.58])(t)
 });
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
 if(s)return pose(t,L,s,{
  airflow:1-ramp(t,hit-.25,hit),y:end.y+6*rise(0)+4*echo(0),z:4*rise(.02)-2*echo(.1),
  pitch:end.pitch+14*rise(.07)+3*echo(.07),neck:end.neck-15*rise(.03)+12*rise(.12)+4*echo(.16),
  nod:end.nod+10*rise(.12)-13*rise(.04)-10*echo(.21),
  turn:11*rise(.09)-12*echo(.1),bank:5*rise(.08)-5*echo(.05)+rattle,core:coal
 });
 return pose(t,L,s,{
  x:2.4*echo(0)-2.4*rise(.05),airflow:1-ramp(t,hit-.25,hit),y:end.y+4*rise(0)+2*echo(0),z:2*rise(.01),
  pitch:end.pitch+15*rise(.05)+3*echo(.08),bank:-6*echo(.06)+5*rise(.05)+rattle,
  neck:end.neck-10*rise(.09)+4*echo(.16),turn:10*echo(.1)-7*rise(.11),nod:end.nod-6*rise(.12),
  core:coal
 });
}

function hurt(t,s){
 const L=s?1.55:1.25;
 const hit=d=>arc(t,d,.25+d,L-.26+d),after=d=>arc(t,.24+d,.57+d,L-.13+d);
 if(s)return pose(t,L,s,{
  y:-6*hit(.04)-2*after(.11),z:4*hit(0)-3*after(.13),pitch:-3*hit(.09)+7*after(.03),bank:-5*hit(.03)+6*after(.13),
  neck:8*hit(.15)-5*after(.12),turn:-10*hit(.13)+9*after(.21),nod:10*hit(.24)-6*after(.24),core:1-.2*hit(.09)+.08*after(.06)
 });
 return pose(t,L,s,{
  x:2.4*hit(0)-1.6*after(0),y:-2*hit(.04),z:2*hit(.02),
  pitch:6*hit(.06)-6*after(.05),bank:9*hit(.08)-10*after(.1),twist:-5*hit(.08),
  neck:6*hit(.12),turn:16*hit(.15)-16*after(.17),nod:8*hit(.23)-6*after(.23),core:1-.22*hit(.02)+.1*after(.09)
 });
}

// A spent furnace tries to draw one more breath. The larger body stalls at full stretch,
// the hips go first, then the rib cage drops between the arms, then the jaw.
function death(t,s){
 const L=s?4:3.4;
 if(s){
  const arch=d=>arc(t,d,1.47+d,2.55+d),fail=d=>ramp(t,1.68+d,2.37+d);
  const bounce=d=>arc(t,2.44+d,2.71+d,L);
  return pose(t,L,s,{
   y:-3*arch(0)-10.25*fail(.2)+4.5*bounce(0),z:4*arch(.08)-4*fail(.31),
   pitch:12*arch(.15)-13*fail(.04)+5*bounce(.07),bank:-4*arch(.21)+4*fail(.37),
   neck:20*arch(.26)+20*fail(.47),turn:6*arch(.37)-19*fail(.42)+12*bounce(.33),
   nod:9*arch(.42)+14*bounce(.26)-11*fail(.77),core:track([0,1],[.49,.76],[1.7,1.36],[2.4,.85],[3,.51],[3.24,.67],[4,.06])(t)
  });
 }
 const fold=d=>ramp(t,.61+d,1.4+d),gasp=d=>arc(t,1.37+d,2.02+d,2.49+d);
 const fall=d=>ramp(t,2.17+d,2.63+d);
 return pose(t,L,s,{
  x:2*arc(t,0,.46,1.26)-3*fold(.04)+2*gasp(.02)+2*arc(t,2.45,2.81,L),
  y:-6*fold(0)+3*gasp(0)-6*fall(0)+1.5*arc(t,2.66,2.96,L),z:3*arc(t,0,.55,1.94)-3*fall(.06),
  pitch:7*arc(t,.04,.59,1.53)-5*fold(.06)+8*gasp(.11)-10*fall(.04),
  bank:6*arc(t,.1,.65,1.42)-6*fold(.13)+4*gasp(.08)-2*fall(.11),
  neck:16*arc(t,.16,.72,1.6)+15*fold(.12)+7*gasp(.14)+11*fall(.19),
  turn:10*arc(t,0,.68,1.7)-16*fold(.23)+9*gasp(.21)+7*arc(t,2.81,3.12,L),nod:8*arc(t,.14,.82,1.8)+5*arc(t,2.37,2.78,L)-7*fall(.32),
  lift:5*arc(t,1.61,2.15,2.56),core:track([0,1],[.61,1.29],[1.5,.53],[2.04,1.07],[2.53,.38],[L,.06])(t)
 });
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
    name=='death'?1-ramp(u,L-1.24,L-.33):1;
   const heat=1+(coal(u)-1)*(rest?1.55:1.05);
   const phase=i*2.4, fast=wave(t,Math.round(L*(2.1+i*.83%1.9))/L);
   const beat=Math.sin(phase+t*2*Math.PI*Math.round(L*(2.1+i*.83%1.9))/L);
   const slow=t*2*Math.PI*Math.round(L*(1.3+i*.47%1.1))/L;
   key.s.push([t,fix(Math.max(.001,life*heat*(1+.16*beat+.07*Math.sin(slow))))]);
   key.r.push([t,[fix(5*Math.sin(slow+phase)),0,fix(7*Math.sin(slow+phase*2)+3*fast)]]);
  }
 }
}
