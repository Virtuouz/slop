// What the trained fencer does against several: a stroke for each in turn, one wide circle for all
// who crowd her, and the verdict as a long leap at whoever keeps away. Ticks, model units, she
// faces -Z.
import {window,ramp} from './math.mjs';
import {moving,step,from,row,HIGH,TAIL,paths} from './first.mjs';
import {stroke,low} from './fencer.mjs';
import {steps} from './actor.mjs';
import {made,light} from './first_moves.mjs';
import {slit,chips} from './floor.mjs';

// ------------------------------------------------------------------ full moon
// Crowded, she looks over one shoulder, then the other, and goes down over the front knee while
// the shaft runs out through her hands to its very end. Then once round, all of her weight hanging
// against it, and the swing carries the head up again over her right shoulder.
const mowing=low(-1);
export const fullmoon={ticks:44,tell:(()=>{
 const tell=moving({
  root:[[0,0,-2,0,-6],[4,.6,-5,1,-22],[9,1,-9.4,1.6,-44],[13,1,-10,1.6,-54],[15,.6,-9.6,1,-20],[17,-1.6,-8.6,-1,66],[19,-2,-8,-2,170],[21,1.4,-7.6,-2,270],[23,1.6,-6.6,0,338],[25.4,.4,-4,1,366],[29,0,-1.8,1,362],[44,0,-1.5,1,356]],
  body:[[0,10,-24,0],[4,18,-44,4],[9,26,-62,8],[13,28,-68,9],[15,24,-34,2],[17,16,-8,-10],[20,14,4,-14],[23,14,20,-10],[25.4,6,14,-2],[29,0,-14,0],[44,2,-14,0]],
  scythe:[row(0,TAIL),...stroke(mowing,[[4,122,-28],[9,128,-26],[13,130,-25],[15,112,-25],[17,82,-26],[19,62,-26],[21,44,-26],[23,8,-24],[24.6,-34,-14]],
   [[4,8,-13,-2],[9,11,-15,8],[13,12,-15,9],[15,16,-15,2],[17,17,-15,-10],[19,14,-15,-16],[21,10,-15,-18],[23,2,-13,-20],[24.6,-5,-11,-15]]),[26.4,[-4,-6,-11],[-.75,.5,-.45],[-.35,.25,.9]],[28.6,[2,-3,-10],[-.12,.99,.12],[-.72,.1,.68]],row(32,HIGH),row(44,HIGH)],
  hands:[[0,7,-11],[4,5,-12],[9,-6,-19],[12,-8,-21],[22,-8,-21],[26,0,-15],[30,7,-11]],
  right:[from(4.4,8),step(8,7.4,10,2,2.6),step(16.4,6,-6,3,2.4),step(20.4,-4,7,3,2.6),step(24.6,4.4,8,3,2.4)],left:[from(-3.6,-8),step(18.4,-3,9,3,2.4),step(22.4,-5,-6,3,2.4),step(28.6,-3.6,-8,2,2.2)]});
 // Over one shoulder, over the other: she counts them.
 return t=>{const T=tell(t),l=window(t,2,4,5.6,7.4),r=window(t,6.6,8.4,10.4,12.4);return {...T,head:[T.head[0]-4*(l+r),T.head[1]*(1-l-r)+72*l-46*r,T.head[2]]}}})()};
export const moonlit=made('fullmoon',[14],{light:light([[14,0],[16,.2],[19,.42],[22,.44],[24,.26],[26,.08],[28,0],[44,0]],[[2,0],[7,.35],[13,.6],[23,.65],[26,.3],[31,.08],[44,.05]],t=>.25*window(t,5,7,14,15)+.3*window(t,15,16,22,23.4)),sprays:[[15.6,22.8]]},
 [{name:'circle',warned:4,at:18,blow:[14.4,24.6],edge:true}],[9,13,0],fullmoon);

// ------------------------------------------------------------------ the long verdict
/** The verdict for somebody `far` off, in her units: the same gathering, a longer and higher leap. */
export function longVerdict(far){
 const more=Math.max(0,far-72),high=6+.16*more,{tell,...rest}=paths.verdict,by=Math.max(0,more/18),UP=12.4,DOWN=18.2;
 const gone=t=>Math.max(0,Math.min(1,(t-UP)/(DOWN-UP)));
 const left=[[0,-8],[17.8,-52-more],[49.4,-42-more]],right=[[0,8],[18,-30-more],[42,-48-more],[46.4,-25-more]];
 const feet={right:steps([{at:0,to:[4.4,0,8]},{at:18,for:5.4,to:[5,0,right[1][1]],up:16},{at:42,for:3.4,to:[5.4,0,right[2][1]],up:4},{at:46.4,for:3,to:[4.4,0,right[3][1]],up:3}]),
  left:steps([{at:0,to:[-3.6,0,-8]},{at:17.8,for:4.4,to:[-4.4,0,left[1][1]],up:12},{at:49.4,for:2.8,to:[-3.6,0,left[2][1]],up:2}])};
 const path={...rest,tell:t=>{
  const T=tell(t),k=gone(t),root=[...T.root],free=more>1?window(t,12.6,13.8,16.6,17.7):0;
  root[2]-=more*k;root[1]+=high*4*k*(1-k);
  return {...T,root,stuck:{...T.stuck,at:rest.struck+by},feet:{right:{at:feet.right(t),own:[4.6,9,-7],free,pole:[.28,0,-1]},left:{at:feet.left(t),own:[-4,6,9],free,pole:[-.28,0,-1]}}}}};
 const struck=paths.verdict.struck,bite=[1.4,-76-more];
 const late=t=>t>=16.6?t+by:t<=13?t:13+(t-13)*(3.6+by)/3.6;
 return made('verdict',[14.6],{light:light([[14.6,0],[16,.14],[17.4,.32],[18.6,.24],[21,.06],[23,0],[62,0]],[[2,0],[7,.35],[13,.6],[18.6,.75],[22,.4],[28,.15],[44,.12],[50,.05],[62,.04]],
   t=>Math.max(window(t,18.1,18.4,19.2,20.6),.25*window(t,26,26.8,27.6,28.4),.25*window(t,36,36.8,37.8,38.6),.4*window(t,43,43.6,44.4,45.2))),
   breaks:{at:late(struck),until:late(27),force:.5,foot:bite},foot:t=>t>late(17)&&t<late(46)?bite:null,
   furrows:[slit([bite[0],bite[1]+8],[bite[0],bite[1]-15],late(struck),.5,2.2,8)],
   stones:[...chips(12,bite,late(struck),2.3,2.2,31),...chips(5,bite,late(43.8),1.4,1.6,57)]},
  [{name:'verdict',warned:4,at:18,blow:[15.4,18.8],edge:true}],[13,16.6,by],path)}
