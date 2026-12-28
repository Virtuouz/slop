// The throw. Ticks count from the release, positions are model units (16 to a block).
// Aveline faces -Z. The player stands ten blocks away at (0,0,-160).
import {curve,rad,ramp,window,add,mul,dot,unit,cross,mix} from './math.mjs';
import * as body from './third_body.mjs';

export const lead=18,caught=21,ticks=lead+caught+15;

// Pitch, turn and bank from the ground up. Hips open first, the shoulder last.
const spine=curve([
 [-18,-3,8,-8, -4,3,-3, -6,6,-2, 8,8,4],
 [-13,3,-14,-3, 3,-13,-3, 4,-16,-5, -6,34,5],
 [-6,6,-22,-2, 7,-22,-4, 9,-27,-8, -14,56,7],
 [-3,2,-8,2, 6,-20,-4, 9,-30,-9, -10,46,6],
 [-1.2,-10,16,4, -6,2,0, 0,-14,-4, 8,6,3],
 [0,-17,24,5, -16,14,4, -16,12,4, 26,-34,-4],
 [1.6,-20,22,5, -20,18,6, -24,24,8, 42,-50,-8],
 [4,-14,12,2, -13,9,4, -18,15,6, 34,-26,-8],
 [9,-9,9,0, -8,5,2, -13,11,3, 24,-18,-4],
 [13.4,-8,8,-1, -8,3,1, -12,8,1, 22,-14,-3],
 [15,-2,-10,-5, 0,-14,-4, 2,-18,-6, 0,28,8],
 [19,-6,4,0, -6,2,0, -9,6,0, 14,-8,0],
 [21,-4,8,2, -4,8,2, -4,12,3, 8,-16,-3],
 [22.4,6,-14,-6, 6,-13,-5, 8,-13,-6, -8,18,8],
 [25,3,-26,-6, 2,-16,-4, 0,-17,-5, 4,42,8],
 [30,-6,-10,0, -5,-4,0, -8,-3,0, 14,16,-2],
 [36,-8,8,6, -10,7,4, -14,8,5, 24,-11,-10]]);
// Whole body: right, up, back and turn. The release drags her, the catch shoves her.
const root=curve([[-18,-22,22,-21,-14],[-12,-22,26,-15,-18],[-6,-23,28,-8,-24],
 [-3,-22,27,-10,-20],[0,-16,20,-27,4],[2,-12,14,-38,16],[5,-11,16,-36,10],[13,-11,18,-33,6],
 [15,-13,22,-25,-6],[19,-12,21,-27,2],[21,-12,22,-24,0],[23,-16,23,-7,-26],[26,-19,20,-2,-34],
 [31,-17,18,-3,-22],[36,-16,19,-2,-19]]);
// Place of the right hand and the angle of the shaft over her head and forwards.
// Zero is upright with the blade to the front, 90 points at the player.
const haft=curve([[-18,13,29,-4,-14,24],[-13,14,37,4,-34,16],[-6,14,39,10,-74,8],[-3.4,14,40,9,-82,6],
 [-1.6,13,43,1,-52,4],[0,8,40,-15,28,2],[1.5,2,27,-20,100,-8],[4,5,25,-17,95,-4],
 [13,8,27,-15,60,2],[17,11,33,-14,8,8],[21,10,35,-17,-16,8],[22.2,13,33,-10,74,14],[24,16,30,0,172,18],
 [27,15,25,2,236,20],[31,13,24,1,252,20],[36,12,23,-1,250,20]]);
const claw=curve([[-18,-13,46,-3,.4],[-12,-10,39,-17,.8],[-4,-7,38,-22,1],[-1,-14,32,-4,.6],[1,-19,29,8,.9],
 [4,-13,34,-18,.95],[8,-11,35,-21,1],[13.2,-11,34,-21,.95],[14,-10,36,-22,.1],[15.4,-20,38,4,0],[19,-14,33,-10,.6],
 [21,-13,32,-14,.8],[24,-18,37,2,.9],[30,-14,28,-6,.4],[36,-13,22,-2,.1]]);
const wing=curve([[-18,-5,2,0],[-6,-22,-10,4],[-2,6,0,0],[1,44,10,-4],[4,30,6,-2],[13,20,4,0],[15,2,-6,2],
 [21,12,0,0],[23,46,8,8],[28,20,4,6],[36,19,1,10]]);

const shiver=(u,k)=>window(u,4,4.5,13.2,14)*(Math.sin(u*9.7+k)+.6*Math.sin(u*15.1+k*2));
export const figure=body.figure({spine,root,haft,claw,wing,shiver,settled:[-18,-14,31,36],
 old:u=>u<9?5.45+.5*(u+18)/27:8.33+.5*Math.max(0,Math.min(1,(u-20)/16)),
 spread:u=>window(u,-.1,.8,19.5,21),
 flung:u=>window(u,-1.5,1,3,8)+window(u,21,22.6,24,29),
 wind:u=>window(u,-14,-6,-3,0)});

// The middle of the turning scythe, and how far its plane swings open and leans.
const middle=curve([[1,8,50,-66],[2,4,42,-106],[3,1,38,-142],[3.8,0,34.6,-161],[5,0,36,-163],
 [9,-1,35,-164],[13.4,-1,35.4,-164],[14.6,2,37,-160],[16,9,44,-139],[18,18,55,-95],[20,14,60,-52]]);
const plane=curve([[0,0,0],[3.5,2,3],[8,24,7],[13.4,38,9],[17,20,22],[21,0,0]]);
const rate=curve([[0,.17],[1.2,.27],[4,.285],[13.4,.285],[15,.24],[17.5,.16],[21,.13]]);
// Turns the light stays behind the blade, and how hot the edge is.
const tail=curve([[-3,0],[-1.5,.1],[0,.2],[1.5,.27],[3.6,.36],[6,.68],[9,.76],[13.4,.74],[15,.64],[16.5,.62],[19,.85],[21.5,.95],[24,.6],[29,.1]]);
const heat=curve([[-9,0],[-5,.75],[-3,.6],[0,1],[21.5,1],[24,.8],[30,0]]);

/** Up in this plane, and the way the head of an upright scythe turns next. */
function axes(n){
 const up=unit(add([0,1,0],mul(n,-n[1])));
 return [up,cross(up,n)]}
const angleOf=({axis,up})=>{const [a,b]=axes(axis);return Math.atan2(dot(up,b),dot(up,a))};

/** Carry the held weapon at the release over to the one she catches, without a seam. */
export function flight(from,to){
 const steps=caught*24,spin=[0];
 for(let i=0;i<steps;i++)spin.push(spin[i]+rate((i+.5)/24)[0]/24);
 const a=angleOf(from),b=angleOf(to),free=spin[steps]*2*Math.PI;
 const whole=b-a+2*Math.PI*Math.round((free-b+a)/(2*Math.PI));
 return u=>{
  const f=u*24,i=Math.min(steps-1,Math.floor(f));
  const phi=a+(spin[i]+(spin[i+1]-spin[i])*(f-i))/spin[steps]*whole;
  const [yaw,bank]=plane(u),grind=window(u,3.6,4.2,13.2,14);
  const wobble=3+2*Math.sin(u*.7);
  const y=(yaw+wobble*Math.sin(u*1.9))*rad,l=(bank+wobble*Math.cos(u*1.9))*rad;
  let n=[Math.cos(y)*Math.cos(l),Math.sin(l),Math.sin(y)*Math.cos(l)];
  n=unit(mix(from.axis,n,ramp(u,0,2.6)));
  n=unit(mix(n,to.axis,ramp(u,18,21)));
  const [e,g]=axes(n);
  const up=add(mul(e,Math.cos(phi)),mul(g,Math.sin(phi)));
  // Leave and arrive with the speed of the hand.
  let at=middle(Math.max(1,Math.min(20,u)));
  if(u<1){const v=mul(add(at,mul(from.at,-1)),1);at=add(from.at,mul(v,.75*u+.25*u*u))}
  if(u>20){const v=add(to.at,mul(at,-1));at=add(at,mul(v,1.25*(u-20)-.25*(u-20)**2))}
  at=add(at,mul([Math.sin(u*4.1),1.1*Math.sin(u*5.3),1.5*Math.sin(u*3.7+1)],.6*grind));
  return {at,up,axis:n}}}
export const light=u=>({tail:tail(u)[0],heat:heat(u)[0],
 bite:window(u,3.5,3.9,13.4,14.2),pull:window(u,13.2,13.8,15.5,18),unwind:.72*ramp(u,13.8,17)});
