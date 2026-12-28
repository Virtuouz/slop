// One clock for the body and its followers. Delays move the crest, never
// the ends of the phrase or the instant the attacking hand lands.
import {point,sides} from './zombie_rig.mjs';

export const tau=2*Math.PI, sin=Math.sin, cos=Math.cos;
export const clamp=x=>Math.max(0,Math.min(1,x));
export function rise(t,a,b){const x=clamp((t-a)/(b-a));return x*x*(3-2*x)}
export const pulse=(t,a,b,c)=>rise(t,a,b)-rise(t,b,c);
export const ring=(t,at,duration)=>{
 const x=clamp((t-at)/duration);
 return sin(tau*x)*(1-x)**2*2;
};
export const speeds={titan:1.9,grave:1.3};
export const strikes={cleave:1.1,raise_dead:2,chain_drag:1.5,grasping_dead:1.5,enrage:1,
 stone_falls:1.25,stone_lift:1.5,unburdened_cleave:1.1};
const lengths={idle:6,walk:2,hurt:1.2,cleave:2.2,raise_dead:2.75,grasping_dead:2.3,
 chain_drag:2.4,enrage:1.8,stone_falls:1.9,unburdened:2.4,unburdened_walk:1.6,
 unburdened_cleave:2.2,stone_lift:1.5,death:3.4};

// The Titan's walk starts with one hand under its shoulder and the other passing it, so that
// his long stride can begin and end without a hand cutting through the ground.
export const entry=.3;

export function clock(name,t,L,grave){
 const walk=name.endsWith('walk'),u=t/L+(walk&&!grave?entry:0),a=u*tau,fall=name=='stone_falls',lift=name=='stone_lift';
 // half is nothing at both ends of a loop, wherever in the stride it starts
 const free=fall?rise(t,1,1.45):lift?1-rise(t,.34,1.42):+name.startsWith('unburdened');
 const dead=name=='death',born=name=='spawn',hit=strikes[name];
 const fade=dead?1-rise(t,2.5,L):born?rise(t,0,1):1;
 const echo=(late=0)=>hit&&L-hit-late>.1?ring(t,hit+late,Math.min(.66,L-hit-late))||0:0;
 const breathe=(lag=0)=>sin(a*(name=='idle'?2:1)-lag)*fade;
 return {name,t,L,u,a,half:sin(t/L*tau/2),walk,fall,lift,free,dead,born,hit,fade,echo,breathe,grave};
}

// Hands and feet travel back at constant ground speed. Match velocity
// at both ends of the airborne arc, including across the loop boundary.
export const stance=.6;
export const footPhase=(i,s,up)=>i*.1+(s>0?0:.5)+(up?.includes('_leg_')?.035:0);
export function stride(c,i,s,up){
 const phase=(c.u+footPhase(i,s,up))%1;
 const travel=(c.grave?speeds.grave:speeds.titan)*16*c.L*(c.free?1.25:1);
 const x=clamp((phase-stance)/(1-stance));
 return [(c.grave?11:15)*sin(Math.PI*x)**2,travel*(phase-stance/2-rise(x,0,1))];
}

export function burden(r,c){
 const {t,free,lift,fall,dead,echo,a,fade}=c;
 const slip=fall?rise(t,.26,1.01):0,drop=fall?rise(t,1,1.25):0;
 const weight=dead?rise(t,2.3,3.22):0;
 const scale=fall?1-rise(t,1.22,1.25):lift?rise(t,1.22,1.5):1-free;
 const slab=r.m.pose.grave={
  r:[-19*slip-39*drop+echo(.07)*6-weight*29+sin(a)*1.4*fade,0,13*slip+weight*8],
  p:[0,3*slip-19*drop+weight*1,6*slip+23*drop+weight*3],s:scale};
 // The hurt controller sits over either stance. Leave visibility to it.
 if(c.name=='hurt')delete slab.s;
 if(fall&&drop>0){
  const gap=r.bottom('grave');
  r.shift('grave',[0,Math.max(-gap,-gap*drop),0]);
 }
}

// Let the chain leave the wrist behind the swing. The long links only
// appear on the cast, with a fast release and a slower pull back.
export function chains(r,c){
 for(const [n,s] of sides){
  if(c.grave&&s>0)continue;
  const name='chain_'+n,end=name+'_2',cast=s<0&&c.name=='chain_drag';
  const {t,a,fade}=c;
  const launch=cast?pulse(t,1.16,1.48,2.26):0;
  const whip=cast?pulse(t,1.23,1.5,2.31):0;
  const sway=sin(a*2)*fade;
  const height=point(r.matrix('forearm_'+n),r.pivot(name))[1];
  // Keep room for the iron weight at the bottom of the long first link.
  const angle=c.grave?11+Math.acos(clamp((height-8)/35))*180/Math.PI:-9;
  r.world(name,angle+(c.grave?101-angle:151)*launch+sway*2,s*5*sway);
  r.world(end,-6+sway*2-175*whip,s*8*sway);
 }
}

// Keep a key only where straight interpolation would miss the sampled curve.
function simplify(keys,tolerance) {
 if(keys.length<3)return keys;
 const [start,a]=keys[0],[end,b]=keys.at(-1);
 let error=tolerance,split=0;
 for(let i=1;i<keys.length-1;i++){
  const [time,value]=keys[i],u=(time-start)/(end-start);
  const d=Math.max(...value.map((x,j)=>Math.abs(x-a[j]-(b[j]-a[j])*u)));
  if(d>error){error=d;split=i}
 }
 return split?[...simplify(keys.slice(0,split+1),tolerance).slice(0,-1),
  ...simplify(keys.slice(split),tolerance)]:[keys[0],keys.at(-1)];
}

const round=x=>+x.toFixed(3)||0;
function bake(name,L,grave,pose){
 const loop=['walk','idle','unburdened','unburdened_walk'].includes(name);
 const keys={},frames=Math.round(L*(name=='idle'?12:(name.endsWith('walk')||!grave)?80:60));
 for(let i=0;i<=frames;i++){
  const t=i*L/frames,P=pose(clock(name,t,L,grave));
  for(const [b,ch] of Object.entries(P))for(const [k,v] of Object.entries(ch)){
   const track=(keys[b]??={})[k]??=[];
   if(![v].flat().every(Number.isFinite))throw Error(name+' '+b+' '+t);
   track.push([+t.toFixed(4),k=='s'?round(v):v.map(round)]);
  }
 }
 for(const ch of Object.values(keys))for(const [k,ks] of Object.entries(ch)){
  for(let i=1;k=='r'&&i<ks.length;i++){
   ks[i][1]=ks[i][1].map((v,j)=>round(v-360*Math.round((v-ks[i-1][1][j])/360)));
  }
  if(ks.every(([,v])=>String(v)==String(ks[0][1])))ch[k]=[ks[0],ks.at(-1)];
  else if(k!='s')ch[k]=simplify(ks,k=='r'?.018:.006);
 }
 return {length:L,loop:loop?'loop':name=='death'?'hold':'once',keys};
}

export function clips(m,grave,pose){
 const times=grave?{...lengths,walk:1.2,unburdened_walk:1,spawn:2.5}:lengths;
 m.anims={};
 for(const [name,L] of Object.entries(times))m.anims[name]=bake(name,L,grave,pose);
 for(const walk of ['walk','unburdened_walk']){
  const a=m.anims[walk];
  a.steps=(grave?[0,.5]:[.5-entry,1-entry]).map(u=>+(u*a.length+.025).toFixed(4));
 }
 return m;
}
