// Her body while she throws, steers and catches the scythe, from a few tracks per move.
// Ticks count from the release, positions are model units (16 to a block), she faces -Z.
import {between,FLUNG,stream} from '../aveline_anims.mjs';
import {drawing,travel} from './third_air.mjs';
import {rad,ramp} from './math.mjs';

/**
 * spine: pitch, turn and bank of hips, waist, chest and head. root: right, up, back and turn of
 * the whole body. haft: place of the right hand, angle of the shaft over her head and forwards
 * (0 upright with the blade to the front, 90 points at the player), lean. claw: place of the left
 * one and how far it is open. wing: pitch, turn, bank.
 *
 * With `aim`, her claw, then her gaze, then her chest go ahead of the scythe: where it will be
 * in so many ticks. `weight` says when, `stir` where in its circle her claw is.
 */
export function figure({spine,root,haft,claw,wing,old,shiver,settled,spread,flung,wind,aim,turns=0}){
 return u=>{
  const k=1-ramp(u,settled[0],settled[1])*(1-ramp(u,settled[2],settled[3]));
  const [d]=drawing(old(u)),q=travel(old(u));
  const s=[...spine(u)],p=root(u),[x,y,z,angle,lean]=haft(u),h=[...claw(u)];
  if(aim)lead(u,s,p,h,aim);
  const to=(a,b)=>between(b,a,k);
  const j=shiver(u,0);
  d.hipsR=to(d.hipsR,[s[0],s[1],s[2]+j*.5]);
  d.waist=to(d.waist,s.slice(3,6));
  d.chest=to(d.chest,[s[6]+j*.7,s[7],s[8]+shiver(u,2)*.6]);
  d.head=to(d.head,[s[9]-j*.5,s[10],s[11]]);
  d.wing=to(d.wing,wing(u).map((v,i)=>v+shiver(u-.3,i)*2));
  d.hands.left={...d.hands.left,at:to(d.hands.left.at,[h[0]+shiver(u,1)*.45,h[1]+shiver(u,3)*.45,h[2]]),
   open:to(d.hands.left.open,h[3])};
  const a=angle*rad,b=lean*rad;
  const tilt=([X,Y,Z])=>[X*Math.cos(b)+Y*Math.sin(b),Y*Math.cos(b)-X*Math.sin(b),Z];
  const held={at:[x,y,z],up:tilt([0,Math.cos(a),-Math.sin(a)]),blade:tilt([0,-Math.sin(a),-Math.cos(a)])};
  d.scythe=k?between(held,{at:d.scythe.at,up:d.scythe.up,blade:d.scythe.blade},k):held;
  d.hands.right={grip:0,pole:[1,-.15,.5],spread:spread(u)};
  const air=stream((u+18)/22,0,.8);
  for(const part of ['tails','cloth']){
   d[part]=between(d[part],air[part],.55*wind(u));
   d[part]=between(d[part],part==='tails'?FLUNG.tails:FLUNG.cloth,.8*flung(u))}
  // Whole turns on the way stay behind her.
  const whole=u>0?360*turns-360:-360;
  return [d,to([...q.slice(0,3),q[3]+whole],p)]}}

const clamp=(v,a)=>Math.max(-a,Math.min(a,v));
const wrap=a=>a-360*Math.round(a/360);
/** Turn to the left and up, in degrees, from her shoulders to where the scythe will be. */
function towards(way,u,p,yaw){
 const [x,y,z]=way(u),dx=x-p[0],dy=y-p[1]-36,dz=z-p[2];
 return [wrap(Math.atan2(-dx,-dz)/rad-yaw),Math.atan2(dy,Math.hypot(dx,dz))/rad]}
function lead(u,s,p,h,{way,weight,stir}){
 const w=weight(u);
 if(w<.001)return;
 // Her hips give in last, her claw is there first.
 const hips=towards(way,u+.2,p,p[3]),chest=towards(way,u+.8,p,p[3]);
 const eyes=towards(way,u+1.4,p,p[3]),hand=towards(way,u+2,p,p[3]);
 const part=(i,v)=>s[i]+=(v-s[i])*w;
 part(1,clamp(hips[0],70)*.2);
 part(4,clamp(chest[0],80)*.25);
 part(7,clamp(chest[0],90)*.35);
 part(6,s[6]*.5+clamp(chest[1],45)*.3);
 part(3,s[3]*.6+clamp(chest[1],45)*.2);
 // What is left for the neck.
 part(10,clamp(eyes[0]-s[1]-s[4]-s[7],65));
 part(9,clamp(eyes[1]-s[0]-s[3]-s[6],48));
 const a=clamp(hand[0],125)*rad,b=clamp(hand[1],62)*rad;
 const to=[-9-Math.sin(a)*Math.cos(b)*18,38+Math.sin(b)*17,-3-Math.cos(a)*Math.cos(b)*18];
 for(let i=0;i<3;i++)h[i]+=(to[i]-h[i])*w;
 if(!stir)return;
 // Her claw stirs it round. Her chest goes with the claw, her hips against it.
 const [x,z]=stir(u+1.5),[a2,b2]=stir(u+.7),[a3,b3]=stir(u);
 h[0]+=8*x;h[2]+=8*z;
 s[8]-=9*a2;s[6]-=8*b2;s[5]-=6*a2;
 s[2]+=7*a3;s[0]+=5*b3;
 s[11]+=6*a2;
 p[0]-=2.5*a3;p[2]-=2.5*b3}
