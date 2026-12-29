// The claw rips the scythe over her head and brings it down along one line. It sticks. If nobody
// used that, she drives it out through the floor, forwards. Ticks, model units, she faces -Z.
import {curve} from './math.mjs';
import {between} from '../aveline_anims.mjs';
import {ramp,window,add,mul,unit,dot,cross} from './math.mjs';
import {steps} from './actor.mjs';

export const ticks=112;
// The blow, the floor's bite on the blade, and where it comes out again.
export const struck=28.4,torn=[64.5,72.2];
const root=curve([[0,-1.6,-3,0,-4],[4,-2.2,-4,.5,-9],[6.3,-4.5,-6.5,-5,26],[9.6,6,-6.5,5,-30],[12.6,-5,-7.5,-5,24],[16,-1,-3.8,3,-3],[20,0,.4,1.5,2],[24.5,0,1,2.5,3],[26.3,0,-2.5,-3,2],[28.4,-1,-10,-14,0],[30.5,-1,-11,-16,-1],
 [34,-1.4,-7.5,-14,-2],[37,-.6,-9.5,-10,-7],[40,-1,-8,-13.5,-2],[44,-1.8,-6.5,-13.5,2],[47,-.8,-9.8,-9.5,-9],[50.5,-1.6,-8,-13.5,0],[56,-1.5,-6.2,-14,0],[60,-1,-8.5,-13,-4],[63.8,-1,-11,-12,-6],[67,-.5,-9.5,-28,-2],[70,0,-7,-46,2],[72.6,0,-3,-59,4],
 [75,0,-1,-63,0],[78,1,-3,-64,-8],[82,.5,-3,-64,-4],[87,0,-.6,-63,0],[95,0,-.5,-63,0],[100,-.6,-1.4,-63,-3],[106,-1.8,-3.3,-63,-5],[112,-1.6,-3,-63,-4]]);
const spine=curve([[0,-6,-4,7, -17,2,10, -19,6,11, 34,-6,-18],[4,-8,-8,8, -18,-4,10, -20,-4,12, 38,14,-20],[6.3,-20,14,10, -20,16,12, -16,14,12, 22,-44,-26],[9.6,6,-14,-12, 4,-14,-12, 6,-14,-12, -8,40,20],[12.6,-24,12,12, -22,16,12, -18,16,12, 26,-46,-28],
 [16,0,-2,0, 2,2,0, 6,2,0, -4,2,-4],[20,10,2,0, 14,2,0, 16,3,0, -20,-2,0],[24.5,13,3,1, 17,3,0, 19,4,0, -28,-4,4],[26.3,-10,2,0, 8,2,0, 16,2,0, -8,-2,0],[28.4,-30,0,2, -32,0,1, -26,0,1, 40,0,-3],[30.5,-28,-2,3, -34,-2,2, -32,-2,2, 30,2,-6],
 [34,-20,-4,5, -26,0,7, -26,2,8, 44,4,-20],[37,-10,-12,3, -16,-10,4, -14,-14,5, 26,20,-12],[40,-20,2,6, -26,4,8, -28,6,9, 48,-6,-22],[44,-16,6,4, -22,8,6, -24,10,7, 40,-16,-16],[47,-8,-14,2, -14,-12,3, -10,-16,4, 22,22,-8],[50.5,-20,0,6, -26,2,9, -28,2,10, 46,-2,-22],
 [56,-16,0,6, -22,2,8, -22,2,9, 40,-2,-16],[60,-20,-6,4, -24,-4,6, -22,-6,6, 46,8,-8],[63.8,-26,-8,3, -26,-6,4, -22,-8,4, 54,12,-4],[67,-24,8,-2, -26,6,0, -22,6,0, 52,-10,2],[70,-16,-4,2, -20,-6,2, -14,-6,2, 38,8,-2],[72.6,4,2,-2, 6,2,-2, 12,2,-2, -4,0,2],
 [75,10,4,-1, 12,4,-1, 14,4,-2, -16,-4,4],[78,-2,-12,3, -4,-10,4, -2,-10,4, 10,16,-6],[82,-3,-4,1, -4,-4,1, -2,-4,1, 8,6,-2],[87,0,-5,0, 1,-3,0, 3,-3,0, -2,6,0],[95,0,-5,0, 1,-3,0, 4,-3,0, -4,6,0],[100,-2,-5,3, -5,-1,4, -6,0,5, 8,6,-10],[106,-7,-4,7, -18,2,10, -20,6,12, 36,-6,-20],[112,-6,-4,7, -17,2,10, -19,6,11, 34,-6,-18]]);

const held=v=>({at:v.slice(0,3),up:unit(v.slice(3,6)),blade:unit(v.slice(6,9))});
// She pulls it to her right, the claw to its left; the head scrapes behind her. Then it goes up.
const wild=curve([[0,8,19,-2.5, .3,-.34,.89, .95,-.05,-.3],[4,8.5,17.5,-1, .3,-.32,.9, .9,-.05,-.3],[6.3,-3,22,-15, .3,-.42,.86, .9,-.1,-.3],[9.6,14,22,-1, .5,-.42,.76, .8,-.1,-.5],[12.6,-3,24,-15, .22,-.46,.86, .85,.2,-.1],[16,3,34,-9, 0,.12,.99, .35,.9,-.1],
 [20,2.4,45,-1.5, 0,.62,.78, 0,.78,-.62],[24.5,2.2,45.4,2, 0,.45,.89, 0,.89,-.45]]);
// Turned in one plane, straight ahead: angle from behind her over her head, and where her hand is.
const down=curve([[24.5,2.2,45.4,2,26.8],[25.6,2.2,47,-3,46],[26.6,2,47,-11,92],[27.5,1.6,37,-20,142],[28.4,1.4,21.5,-28.5,184]]);
const swing=t=>{const [x,y,z,a]=down(t),r=a*Math.PI/180;
 return {at:[x,y,z],up:[0,Math.sin(r),Math.cos(r)],blade:[0,Math.cos(r),-Math.sin(r)]}};
export const bitten=swing(struck);
// Where its point is in the floor. It rings after the blow and gives a hair under every tug.
export const point=add(add(bitten.at,mul(bitten.up,24)),mul(bitten.blade,23.5));
const about=(s,tilt,side)=>{
 // Turned about the buried point, so that the point stays.
 const a=tilt,b=side,rock=([x,y,z])=>{
  const Y=y*Math.cos(a)-z*Math.sin(a),Z=y*Math.sin(a)+z*Math.cos(a);
  return [x*Math.cos(b)-Y*Math.sin(b),x*Math.sin(b)+Y*Math.cos(b),Z]};
 return {at:add(point,rock(add(s.at,mul(point,-1)))),up:rock(s.up),blade:rock(s.blade)}};
const stuck=t=>{
 const ring=.05*Math.exp(-(t-struck)*.5)*Math.sin((t-struck)*4.6);
 const tug=window(t,34.5,36.6,37.4,39)+window(t,44.5,46.6,47.6,49.2),j=window(t,35,36.4,37.6,39)+window(t,45,46.4,47.8,49.4)+.5*window(t,60,62,63.4,64);
 const push=ramp(t,57,62);
 return about(bitten,ring+.05*tug-.07*push+.006*j*Math.sin(t*8.3),-.06*window(t,34.5,36.6,37.4,39)+.07*window(t,44.5,46.6,47.6,49.2)+.008*j*Math.sin(t*9.7))};
// Out through the floor: how far, how much higher, and how far the head has come up.
const plough=curve([[63.8,0,0,0],[65.5,-5,-.6,-.02],[67.5,-20,-.8,.02],[69.5,-38,.6,.06],[71,-45,3,.2],[72.2,-47,8,.55],[73.4,-47,19,1.15],[75,-45,33,1.75],[77,-41,39,2.05]]);
const drive=t=>{
 const s=stuck(63.8),[far,up,a]=plough(t),c=Math.cos(a),q=Math.sin(a);
 // The head goes up about her hands.
 const lift=([x,y,z])=>[x,y*c-z*q,y*q+z*c];
 return {at:add(s.at,[0,up*.55,far]),up:lift(s.up),blade:lift(s.blade)}};
// She has it again. Butt on the floor beside her, like a knight; then it sinks back.
const rest=curve([[77,3,40,-66, 0,.9,.44, .05,.44,-.9],[80,8,34,-68, .1,.98,.15, .5,.1,-.85],[84,9.5,24,-66, .04,1,.02, .85,0,-.5],[87,9.5,21.6,-65.5, .03,1,0, .95,0,-.3],[96,9.5,21.6,-65.5, .03,1,0, .95,0,-.3],
 [101,10,23,-65, .2,.75,.6, .95,-.1,-.3],[106,8.4,19.5,-65, .3,-.28,.9, .95,-.05,-.3],[112,8,19,-65.5, .3,-.34,.89, .95,-.05,-.3]]);
export const scythe=t=>t<=24.5?held(wild(t)):t<=struck?swing(t):t<=63.8?stuck(t):t<=75?drive(t):between(drive(Math.min(t,77)),held(rest(Math.max(77,t))),ramp(t,75,78.5));

const stand={right:steps([{at:0,to:[4.4,0,3]},{at:8.6,for:2,to:[6,0,4],up:2},{at:18,for:2.6,to:[4.4,0,7],up:3},{at:35.8,for:2.4,to:[5.5,0,-2],up:3},{at:46,for:2.2,to:[6.5,0,-1],up:2},{at:60,for:2.6,to:[5,0,2],up:3},{at:67.6,for:3,to:[5,0,-40],up:5},{at:74.4,for:3,to:[4.5,0,-67],up:5},{at:86,for:3.4,to:[2.4,0,-62],up:3},{at:103,for:3,to:[4.4,0,-60],up:3}]),
 left:steps([{at:0,to:[-3.8,0,-3.5]},{at:6.8,for:2,to:[-2.5,0,-6],up:2},{at:13,for:2,to:[-4,0,-4],up:2},{at:28,for:3,to:[-4,0,-23],up:7},{at:62.6,for:2.4,to:[-4.5,0,-20],up:2.5},{at:70.8,for:3,to:[-4,0,-58],up:4},{at:83,for:3.4,to:[-2,0,-64.6],up:2.5},{at:106,for:3,to:[-3.8,0,-66.5],up:2}])};
// Between two tugs the claw grabs farther up, past her hand. So her face stays free under it.
const over=curve([[0,-8],[11,-8],[14.5,6],[26,6],[28.4,5],[30.6,5],[74,5],[79,7]]);

export const tell=t=>{
 const s=[...spine(t)],b=Math.sin(t*.21+1)*(1-window(t,12,18,30,33))*(1-window(t,57,62,76,80));
 // The claw pulls, she shakes.
 const j=window(t,5,6.5,12,14)+.8*window(t,20,22,24.3,24.8)+window(t,35,36.5,37.6,38.6)+window(t,45,46.5,47.8,49);
 s[0]+=1.3*b;s[6]+=2*b+.8*j*Math.sin(t*8.7);s[9]-=1.4*b;s[11]+=1.2*j*Math.sin(t*7.9);
 const grip=curve([[0,0],[16,0],[20,-3],[27,-2],[30,-2],[33,-4],[76,-4],[82,0],[112,0]])(t)[0];
 const on=window(t,3.6,5.4,76,79.5)*(1-.6*window(t,10.6,12.2,12.8,14.4));
 const free=curve([[0,-8.6,15.5,-4.5],[2.4,-11,19,-7],[4.5,-3,22,-14],[30,-4,20,-14],[32,-6,17,-19],[74,-4,30,-12],[78,-11,24,-9],[82,-9.5,16,-3],[88,-8.4,14.2,-1.5],[95,-8.4,14.2,-1.5],[98,-9.5,17,-5],[101,-10,14.5,-6],[106,-8.6,15.3,-4.5],[112,-8.6,15.5,-4.5]])(t);
 const twitch=window(t,95.5,97,98.5,100.5)*Math.sin(t*7);
 return {root:root(t),hipsR:s.slice(0,3),waist:s.slice(3,6),chest:s.slice(6,9),head:s.slice(9),scythe:scythe(t),
  hands:{right:{grip,pole:[1,-.35,.5]},left:{at:add(free,[twitch*.5,twitch,0]),grip:over(t)[0],hold:on,pole:add([-1,-.2,.4],mul([-.4,.5,1.4],window(t,12.5,16,26,28))),open:.3+.35*window(t,1,2.5,3.6,5)+.3*Math.max(0,twitch)}},
  feet:{right:{at:stand.right(t),pole:[.4,0,-1]},left:{at:stand.left(t),pole:[-.3,0,-1]}}}};
