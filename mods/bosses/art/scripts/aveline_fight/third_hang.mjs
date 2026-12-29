// She drops the scythe on somebody from above, as in the fall, but it goes in too deep. The strands
// from her claw don't get it out: she hangs on them and throws herself back, again and again, low
// enough to be hit. Then it tears free, through whoever stands between. Ticks from the release.
import {between} from '../aveline_anims.mjs';
import {curve,ramp,window,add,mul,mix,slerp,unit} from './math.mjs';
import {sub,turn} from './actor.mjs';
import {steered,bottom} from './third_steered.mjs';
import {figure} from './third_body.mjs';

const {fall}=steered,SPOT=[0,0,-160];
export const freed=37.9,caught=43.6;
// Her poses were made for a place farther off and to her left. Here it is straight before her.
const [WAS,ASIDE,NEARER]=[[-36,0,-184],-14.5,.87];
const root=curve([[12,-12,30,-23,724],[14.7,-13,16,-36,725],[18.1,-15,13,-68,722],[21.1,-18,14,-98,729],[27.4,-16,16,-90,722],[33.6,-17,12,-97,730],[37.5,-14,11,-98,738],
 [38.7,-13,19,-90,712],[40.7,-14,25,-82,700],[43.6,-8,24,-80,712],[47.1,0,34,-66,706],[53.1,10,34,-44,712]]);
const place=u=>{const [x,y,z,yaw]=root(u),p=add(SPOT,mul(turn(sub([x,0,z],WAS),ASIDE),NEARER));return [p[0],y,p[2],yaw+ASIDE-720]};
const spine=curve([[12.7,6,5,0, 8,4,1, 10,5,1, 12,-8,0],[14.7,-18,4,0, -15,6,2, -21,8,3, 22,-12,-3],[19.1,-24,10,3, -14,8,3, -14,14,5, 34,-22,-4],[26,-18,-6,-2, -12,-6,-2, -14,-8,-3, 30,12,3],
 [33.6,-24,12,4, -18,12,4, -20,18,6, 42,-34,-6],[37.5,-24,20,5, -20,16,5, -26,26,8, 48,-46,-8],[38.9,2,-6,-4, 6,-10,-4, 10,-16,-6, 0,24,6],[40.5,10,-22,-7, 12,-18,-6, 16,-26,-8, -14,50,8],[43.6,3,-8,-2, 3,-8,-2, 4,-10,-3, 4,16,3],[48,4,-6,-2, 2,-6,-2, 2,-8,-2, 0,12,2]]);
const haft=curve([[12.7,15,34,-5,60,8],[14.7,11,27,-7,50,8],[20.1,14,27,-10,50,4],[33.6,9,28,-14,60,2],[37.5,8,28,-15,50,2],[39.5,13,34,-6,20,8],[41.9,11,35,-14,8,8],[43.6,10,37,-15,-14,8],[46,11,40,-9,-34,12],[50,11,42,-6,-36,14]]);
const claw=curve([[12.5,-14,46,-12,1],[14.5,-14,24,-20,0],[18.1,-10,32,-23,.1],[23.6,-13,33,-17,.05],[33.6,-9,31,-23,0],[37.5,-7,30,-25,0],[38.9,-17,36,-8,0],[40.3,-22,38,6,0],[43.1,-16,34,-9,.7],[47,-14,42,-8,.8],[51,-12,42,-9,.3]]);
const wing=curve([[12.3,36,8,0],[14.7,-20,0,0],[18.1,30,4,0],[23.6,8,2,2],[34.6,34,8,0],[37.5,38,8,0],[39.1,-26,-6,2],[41.1,20,2,2],[44.1,40,6,6],[49,4,-4,2]]);
/** How hard she throws herself back at a moment. The scythe trembles with it. */
const tug=u=>window(u,18,21,36.1,37.1)*Math.sin(u*Math.PI*.4);
const hanging=figure({root:u=>{const [x,y,z,yaw]=place(u),j=tug(u);return [x+2*j,y+2*j,z+6*j,yaw+7*j]},
 spine:u=>{const s=spine(u),j=tug(u);return s.map((v,i)=>v+j*[-9,5,2,-7,5,2,-9,8,3,14,-10,-3][i])},haft,claw,wing,settled:[-40,-30,900,901],old:u=>5.7+.22*Math.sin(u*.13),
 shiver:(u,k)=>(window(u,14.7,15.2,17,20)+.7*window(u,21,27,37.5,38))*(Math.sin(u*9.7+k)+.6*Math.sin(u*15.1+k*2)),
 spread:u=>window(u,-.1,.8,caught-1.5,caught),flung:u=>.8*window(u,freed,freed+1.2,freed+3.2,freed+8),wind:u=>.8*window(u,17,20,36,38),
 aim:{way:()=>[0,40,-160],weight:u=>.9*(1-ramp(u,36.5,37.5))*(1-.45*window(u,17.6,21,36,37))},turns:1});
/** From the fall into this, as the scythe strikes. */
const joined=u=>ramp(u,14,18);
const body=u=>{
 const k=joined(u);if(k>=1)return hanging(u);
 const [d,p]=fall.figure(u);if(k<=0)return [d,p];
 const [e,q]=hanging(u);return [between(d,e,k),mix(p,q,k)]};

// Where it tears along: low over the floor to her, and up into her hand.
const HOME=(()=>{const p=place(freed);return unit(sub([p[0],0,p[2]],SPOT))})();
const far=curve([[0,0],[.8,12],[1.8,38],[2.8,56],[4.2,64],[6,66]]);
function fly(hand,corners){
 const falls=fall.fly(hand,corners),stuck=falls(23);
 return u=>{
  if(u<=23)return falls(u);
  const v=u-freed,j=.5*window(u,24,30,freed,freed+.5),at=add(stuck.slice(0,3),mul(HOME,far(Math.max(0,v))));
  at[0]+=j*Math.sin(u*9);at[2]+=j*Math.cos(u*8);
  const w=ramp(u,freed+1.8,caught);if(w<=0)return [...at,...stuck.slice(3)];
  const h=hand(u),q=slerp(stuck.slice(3),h.slice(3),w),p=mix(at,h.slice(0,3),w);
  return [p[0],Math.max(p[1],bottom([p[0],p[1],p[2],...q],corners,-3*(1-w)+w)),p[2],...q]}}

const tail=curve([[freed,0],[freed+.8,.06],[freed+1.8,.2],[freed+2.8,.34],[freed+4.2,.42],[freed+6.7,.3],[freed+9.7,.1],[freed+12,0]]);
const heat=curve([[19,1],[22,.6],[29,.7],[freed-.8,1],[freed+5,1],[freed+8,.75],[freed+15,.5]]);
export const hang={lead:fall.lead,caught,girth:u=>u<freed?24:32,starts:[freed],figure:body,fly,mark:fall.mark,life:u=>u<24?fall.life(u):0,
 way:[HOME[0],HOME[2]],drag:u=>u>freed&&u<freed+5,freed,
 light:u=>{const l=fall.light(Math.min(u,22));return u<19?{...l,pull:window(u,16.5,18.5,60,61)}:{
  tail:u<freed?0:tail(u)[0],heat:heat(u)[0],open:u<freed?l.open:0,fray:l.fray,bite:window(u,freed+.2,freed+.6,freed+2.2,freed+3.2),pull:window(u,16.5,18.5,freed+1.8,freed+4.2),unwind:0}}};
