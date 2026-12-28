// The moves of her last stage, for bake.mjs: two rows with the scythe in her hand, the throw, and
// five ways to steer the scythe without a hand on it. Ticks from the start, model units, she faces
// -Z. All of them were made for somebody who stands straight before her: how far, says the plan.
import {between} from '../aveline_anims.mjs';
import {curve,ramp,window} from './math.mjs';
import {chips} from './floor.mjs';
import {crack} from './second_moves.mjs';
import {drawing,travel} from './third_air.mjs';
import {wheeling,wheel} from './third_flight.mjs';
import {steered} from './third_steered.mjs';
import {hang as hanging} from './third_hang.mjs';
import * as thrown from './third_throw.mjs';

const quiet={foot:()=>null,tell:()=>({hands:{right:{grip:0},left:{}}})};
/** What a move tells on the clock of its throw, on its own one. */
function told(m,hits,more={}){
 const L=m.lead,at=f=>f&&(t=>f(t-L));
 return {...quiet,ticks:L+m.caught+15,girth:typeof m.girth==='function'?at(m.girth):m.girth,starts:(m.starts??[]).map(s=>s+L),scene:t=>m.figure(t-L),gone:[L,L+m.caught],
  light:at(u=>m.light(u)),mark:at(m.mark),life:at(m.life),drag:at(u=>m.drag?.(u)?m.way??[0,1]:null),
  fly:(hand,corners)=>{const way=m.fly(u=>hand(u+L),corners);return t=>t<=L||t>=L+m.caught?null:way(t-L)},
  hits:hits.map(([name,...blow])=>({name,blow:blow.map(u=>u+L)})),...more}}

// Two cuts from the same shoulder with a whole turn of her body between them.
const rise=curve([[0,0],[9,.56],[19,1.23],[26,1.95],[33,3.03],[44,3.9],[46,4.08],[49,4.45],[53,4.8],[56,5.05]]);
const endRow=curve([[56,4.08],[59,4.45],[64,4.91],[70,5.45]]);
function row(u){
 const t=u+30,old=t<56?rise(t)[0]:endRow(t)[0],lead=ramp(t,50,55);
 let [d]=drawing(old),p=travel(old);
 if(t>50&&t<56){
  const ready=3.73+(t-50)*.35/6;
  d=between(d,drawing(ready)[0],lead);
  p=between(p,[...travel(ready).slice(0,3),360+travel(ready)[3]],lead)}
 if(t>=56)p[3]+=360;
 p[1]+=6*window(t,50,55,59,64);
 return [d,p]}
// From high over her head into the floor. It sticks deep, and she has to work it out again.
const STRUCK=17.75,time=curve([[0,12.13],[10,12.87],[14,13.32],[15,13.4],[18,13.6],[21,13.87],[30,14.46],[39,15.6]]);
const slow=t=>t<18.2?t:t<34?18.2+(t-18.2)*7.8/15.8:t-8;
const plunge=t=>{const old=time(slow(t))[0];return [drawing(old)[0],travel(old)]};
const PIT=[-1.5,-125];

export const strokes={
 row:{...quiet,ticks:40,girth:78,starts:[14.4,24.6],scene:row,tell:t=>row(t)[0],
  light:t=>({tail:curve([[14.2,0],[15.5,.3],[17.5,.5],[19,.5],[21.5,.32],[23.6,0],[24.6,0],[25.8,.3],[27.6,.5],[29.2,.5],[31.5,.3],[33.5,0]])(t)[0],
   heat:curve([[3,0],[8,.7],[13,.75],[15,1],[19.5,1],[22.5,.7],[24.6,.9],[26,1],[29.5,1],[32,.6],[36,0]])(t)[0],bite:0}),
  hits:[{name:'row',blow:[14.8,21.4]},{name:'again',blow:[25,31.4]}]},
 plunge:{...quiet,ticks:46,girth:60,starts:[16],scene:plunge,tell:t=>plunge(t)[0],
  light:t=>({tail:curve([[15.8,0],[16.4,.3],[17.2,.42],[17.9,.27],[18.8,.13],[20,.03],[20.6,0],[34,0],[36,.09],[39,.07],[42,0]])(t)[0],
   heat:curve([[2,0],[8,.6],[12.5,.8],[14,1],[19,1],[22,.55],[33,.35],[37,.35],[42,0]])(t)[0],
   bite:window(t,17.6,17.8,18.6,20),split:.02+.98*ramp(t,16.9,18.1)}),
  life:t=>t>17&&t<30?7-4.6*ramp(t,17,18.2):0,
  breaks:crack(STRUCK,40,.75,PIT),foot:t=>t>STRUCK&&t<34?PIT:null,stones:chips(13,PIT,STRUCK,2.2,2.4,211),
  hits:[{name:'plunge',blow:[15.8,18.6]}]},
 throw:told({...thrown,girth:60,starts:[],fly:hand=>{
   const way=thrown.flight(wheel(hand(0)),wheel(hand(thrown.caught)));return u=>wheeling(way(u))}},[['out',.6,13.4],['back',13.8,20.4]]),
 fall:told(steered.fall,[['fall',12.9,15.6]],{breaks:crack(28.95,40,1,[0,-160]),foot:t=>t>17&&t<38?[0,-160]:null,stones:chips(15,[0,-160],28.95,2.4,2.4,307)}),
 hang:told(hanging,[['fall',12.9,15.6],['torn',hanging.freed+.2,hanging.freed+3.8]],{breaks:crack(28.95,40,1,[0,-160]),foot:t=>t>17&&t<52?[0,-160]:null,stones:chips(15,[0,-160],28.95,2.4,2.4,307)}),
 hook:told(steered.hook,[['lands',5.6,8],['hook',16.8,21.6]]),
 ring:told(steered.ring,[['first',6.7,16.1],['second',16.2,25.6]]),
 shears:told(steered.shears,[['shears',10.1,14.6],['across',20.1,24.6]])};
