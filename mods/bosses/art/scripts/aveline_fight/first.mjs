// The strokes of the trained fencer, as paths of hips, spine, hands, scythe and feet. She thinks in
// guards, as the old fencing books do for scythe and poleaxe: every stroke begins in one and ends in
// another, so the end of a stroke is the wind-up of the next.
//
//   high   head over her right shoulder, left foot in front ("vom Tag")
//   change head low on her left, right foot in front ("Wechsel")
//   tail   head low behind her right, left foot in front ("Nebenhut")
//
// Ticks from the start, model units, she faces -Z.
import {curve} from './math.mjs';
import {window,ramp,add} from './math.mjs';
import {steps,turn} from './actor.mjs';
import {track,stroke,plane,low,spine,dir} from './fencer.mjs';

export const step=(at,x,z,up=3,takes=4)=>({at,for:takes,to:[x,0,z],up});
export const from=(x,z)=>({at:0,to:[x,0,z]});
/** Her hands on the shaft: the right one nearer to the head. */
const HANDS=[0,7,-11];
/** A stroke's tell(t), from its paths. What she does with the scythe is said from her own front. */
export function moving({root,body,scythe,hands=[HANDS],right,left,stuck,floor=()=>.5}){
 const at=curve(root),bend=spine(body),way=track(scythe),grip=curve(hands),feet={right:steps(right),left:steps(left)};
 return t=>{
  const [x,y,z,yaw]=at(t),s=way(t),[a,b]=hands.length>1?grip(t):hands[0].slice(1),out=v=>turn(v,yaw);
  return {root:[x,y,z,yaw],...bend(t),scythe:{at:out(s.at),up:out(s.up),blade:out(s.blade),near:true,floor:floor(t)},
   hands:{right:{grip:a,hold:1,pole:[1,-.7,.45]},left:{grip:b,hold:1,pole:[-1,-.7,.35]}},
   feet:{right:{at:feet.right(t),pole:[.28,0,-1]},left:{at:feet.left(t),pole:[-.28,0,-1]}},
   ...stuck&&{stuck:stuck(t)}}}}

// Holds: place from between her shoulders, way to the head, way of the blade.
export const HIGH=[[7,-3,-7],dir(138,50),[-.5,.45,-.75]],CHANGE=[[-6,-13,-7],dir(-118,-26),[-.35,-.35,-.85]],TAIL=[[7,-14,-3],dir(128,-27),[-.5,-.2,-.85]];
export const row=(t,[at,up,blade],by=[0,0,0])=>[t,add(at,by),up,blade];

// ------------------------------------------------------------------ first cut
// From the high guard: the weight sinks on the back leg, then the hips, then a long passing step
// and the cut from her right shoulder to her left hip.
const slant=plane(dir(142,44),dir(8,2));
export const first={ticks:30,tell:moving({
 root:[[0,0,-1.5,0,-4],[4,1.8,-4.2,3.6,-20],[9.5,2.6,-6.2,6.4,-31],[11.6,.8,-3.4,.4,-9],[14,-.6,-5,-15,12],[16.4,-1,-5.4,-20,18],[20,-.8,-3.6,-21,14],[30,0,-2,-21,8]],
 body:[[0,2,-14,0],[4,-3,-40,6],[9.5,-9,-54,10],[11.4,5,-24,3],[13.4,24,22,-5],[15.6,28,46,-7],[19,17,44,-4],[30,10,34,0]],
 scythe:[row(0,HIGH),row(5,HIGH,[0,3,1]),...stroke(slant,[[8,-14],[10,-12],[11.4,8],[12.6,52],[13.6,100],[14.6,140],[15.8,163],[17,170]],[[8,7,1,-4],[10.6,7,3,-5],[12.6,5,-1,-13],[13.6,1,-6,-14],[14.8,-5,-11,-11],[17,-7,-13,-6]]),row(20.5,CHANGE),row(30,CHANGE)],
 right:[from(4.4,8),step(14,4,-32,5,4)],left:[from(-3.6,-8),step(18.6,-5.4,-15,2.5,3.4)]})};

// ------------------------------------------------------------------ answering cut
// The edge turns over low on her left, and the blade comes back up along its own way. The left foot
// steps out of the line, as after every parry in the books.
const rising=plane(dir(-122,-30),dir(2,2));
export const answer={ticks:30,tell:moving({
 root:[[0,0,-2,0,8],[3,-1.6,-4.4,1.5,16],[8,-2,-5.8,2.5,20],[10,-1.6,-4.6,0,8],[12.4,-3.4,-2,-9,-12],[15,-4.6,-.8,-13,-20],[19,-4.4,-1.6,-13.5,-16],[30,-4,-1.5,-13.5,-6]],
 body:[[0,10,34,0],[3,20,48,-4],[8,25,56,-6],[10,20,36,-4],[12.2,8,-6,3],[14,-5,-34,6],[17,-7,-40,6],[30,2,-16,0]],
 scythe:[row(0,CHANGE),...stroke(rising,[[3.6,-12],[7.6,-16],[9.6,-4],[11,42],[12,92],[13,136],[14.2,166],[16,176]],[[3.6,-7,-12,-5],[8,-7,-13,-4],[11,-3,-9,-12],[12,2,-4,-14],[13.2,6,1,-11],[16,8,2,-6]]),row(21,HIGH),row(30,HIGH)],
 right:[from(4,-9),step(16.4,2.4,-3,3,3)],left:[from(-4.6,8),step(12.6,-9,-21,4.5,3.6)]})};

// ------------------------------------------------------------------ shaft
// Out of the high guard the butt already looks at him. She draws it back over her hip, closes the
// feet and lunges: the shaft runs through her front hand. The head then sinks into the tail guard.
export const shaft={ticks:26,tell:moving({
 root:[[0,0,-1.5,0,-6],[4,1,-2.6,4,-24],[8,1.2,-3.4,5.4,-30],[10,0,-5,-10,-14],[11.4,-.4,-6.4,-17,-6],[13.6,-.2,-5.4,-17,-8],[16.4,0,-3.4,-15,-14],[26,0,-1.6,-12.5,-6]],
 body:[[0,2,-14,0],[4,5,-36,3],[8,7,-44,4],[9.6,14,-20,0],[11,24,14,-3],[13.4,18,4,-2],[17,12,-28,2],[26,10,-24,0]],
 scythe:[row(0,HIGH),[4,[7,-5,1],dir(168,26),[-.2,.9,.3]],[8,[7,-7,4],dir(171,17),[-.15,.95,.25]],[9.6,[5,-7,-3],dir(173,15),[-.1,.95,.25]],[11.2,[2,-8,-15],dir(176,13),[-.1,.97,.2]],[12.4,[2,-8,-14],dir(175,13),[-.1,.97,.2]],[14.6,[6,-8,-5],dir(158,8),[-.45,.75,-.4]],row(16.8,TAIL),row(26,TAIL)],
 hands:[[0,7,-11],[4,8,-11],[8,9,-12],[11.2,13,-2],[12.4,13,-2],[15.4,9,-9],[20,7,-11]],
 right:[from(4.4,8),step(9.2,4.2,1,2,2.6),step(17,4.4,-2,2,3)],left:[from(-3.6,-8),step(11,-3,-32,4,2.8),step(16.6,-3.6,-20,2.5,3)]})};

// ------------------------------------------------------------------ reaping step
// From the tail guard she goes past him, two long steps, the head trailing on his other side. Then
// the half turn: her hips go round and the blade comes home low, through where he stood.
const reaping=low(1);
export const reap={ticks:38,tell:moving({
 root:[[0,0,-2,0,-6],[4,1,-4.4,3,-20],[9,.5,-6,4,-24],[11,-10,-6.6,-13,-12],[13.4,-22,-6.4,-41,-4],[15.6,-27.6,-8,-64,-32],[17.4,-28.4,-8.6,-73,-97],[19.4,-28,-7,-76,-152],[22,-27.4,-4.8,-76.4,-175],[28,-27,-2.6,-76,-178],[38,-27,-2,-76,-176]],
 body:[[0,10,-24,0],[4,20,-48,2],[9,26,-58,3],[11,30,-46,2],[13.4,26,-42,-3],[15.4,28,-52,-4],[17,30,-30,-4],[19,26,14,4],[21.6,18,30,3],[28,12,-4,0],[38,8,-20,0]],
 scythe:[row(0,TAIL),...stroke(reaping,[[4,118,-28],[9,127,-29],[12,118,-30],[14,122,-31],[15.6,108,-32],[17,92,-33],[18.4,78,-33],[19.6,58,-32],[20.8,64,-31],[23,84,-30]],[[4,8,-13,-2],[9,8,-14,2],[12,9,-13,-3],[15.6,12,-13,-3],[17.4,11,-13,-6],[19,7,-14,-8],[21,6,-14,-3],[23,6,-14,-2]]),row(29,TAIL),row(38,TAIL)],
 right:[from(4.4,8),step(12.9,-16,-48,4,3.4),step(18.2,-34,-70,4,2.8),step(27,-31.4,-68,2,3)],left:[from(-3.6,-8),step(10.4,-13,-23,3,2.4),step(15.2,-26,-73,4,3),step(21.6,-23,-84.4,3,2.2)]})};

// ------------------------------------------------------------------ half moon
// One full turn on the ball of the front foot while the other steps back: the blade goes once
// round her, a hand over the floor, and buys her distance.
const mowing=low(-1);
export const moon={ticks:36,tell:moving({
 root:[[0,0,-2,0,-6],[4,1,-5,1,-24],[10,1.4,-7.6,1,-38],[12,.6,-7.8,1.6,4],[14,0,-7,5,96],[16,.4,-6.6,11,208],[18,.4,-6,16.5,306],[20,0,-5,19.5,352],[23,-.4,-3.6,20.6,372],[36,0,-2,20.6,368]],
 body:[[0,10,-24,0],[4,20,-46,3],[10,28,-58,5],[12,26,-26,0],[14,24,-2,-5],[17,24,8,-6],[19.6,24,34,-5],[23,16,42,-3],[36,10,34,0]],
 scythe:[row(0,TAIL),...stroke(mowing,[[4,122,-28],[10,130,-30],[12,112,-32],[14,72,-33],[16,48,-33],[18,28,-33],[19.6,-22,-32],[21,-72,-30],[22.4,-100,-28]],[[4,8,-13,-2],[10,9,-13,2],[13,9,-13,-6],[16,8,-13,-10],[19,2,-13,-12],[21,-5,-13,-9],[22.4,-6,-13,-7]]),row(27,CHANGE),row(36,CHANGE)],
 right:[from(4.4,8),step(14.2,8,2,3,2),step(17,-2,8,3,2),step(19.6,4.6,13,3,1.8)],left:[from(-3.6,-8),step(15.6,2,20,3,2.2),step(18.4,-6,24,3,2),step(23,-4.6,28,2,2.4)]})};

// ------------------------------------------------------------------ verdict
// She gathers under the raised scythe, leaps, and brings all of it down on one line. The blade is
// fast in the floor: two tries to free it, a foot against it at last, and she has it again.
const falling=plane([0,0,1],[0,1,0]),STRUCK=18.4;
export const verdict={ticks:62,struck:STRUCK,tell:moving({
 root:[[0,0,-1.5,0,-4],[4,.6,-3.6,2,-10],[10.4,.4,-8.6,4,-6],[12.6,.2,-1,-3,0],[15,0,9,-25,2],[16.6,0,5,-38,2],[18.4,0,-7,-41,0],[20.4,0,-9.4,-41,0],[24,-.6,-6.4,-39,-3],[27,.4,-8.6,-37,5],[29.6,-.6,-6,-38.4,-2],[34,-.4,-6,-38.6,-4],[37,.6,-8.8,-36,7],[39.6,-.4,-6,-38,0],[43,0,-8.4,-40,-4],[45.6,0,-5.4,-38,-6],[48.8,0,-3,-34,-10],[62,0,-1.5,-33,-6]],
 body:[[0,2,-14,0],[4,10,-22,2],[10.4,30,-10,1],[12.6,2,-4,0],[15,-20,0,0],[16.6,-8,0,0],[18.2,62,0,0],[20.4,68,0,0],[24,46,-8,3],[27,36,12,-4],[29.6,48,-4,2],[34,46,-6,2],[37,32,16,-5],[39.6,46,0,1],[43,54,-6,0],[45.4,20,-16,0],[48.6,4,-20,1],[62,2,-16,0]],
 scythe:[row(0,HIGH),[4,[4,0,-6],dir(165,48),[-.2,.65,-.7]],...stroke(falling,[[8,38],[12.4,30],[15,24],[16.4,56],[17.3,104],[18.4,186],[21,186]],[[8,2,6,-6],[12.4,1.6,9,-4],[15,1.6,11,-3],[16.4,1.6,9,-9],[17.3,1.6,0,-14],[18.4,1.4,-11,-11],[21,1.4,-11,-11]]),[43,[1.4,-8,-12],[0,-.12,-1],[0,-1,.12]],[45.6,[3,-6,-10],dir(20,10),[.3,-.9,.1]],[48,[6,-4,-9],dir(80,45),[-.2,.2,-.9]],row(51.6,HIGH),row(62,HIGH)],
 floor:t=>.5-3.8*ramp(t,17.2,18.4)*(1-ramp(t,43,45)),
 stuck:t=>({at:STRUCK,k:(t>STRUCK+.02?1:0)*(1-ramp(t,43.4,45.6)),tilt:-.045*window(t,25,26.8,27.6,29)-.055*window(t,35,36.8,37.8,39.4)-.12*ramp(t,41,43.6)+.03*Math.exp(-(t-STRUCK)*.6)*Math.sin((t-STRUCK)*4.4)*(t>STRUCK?1:0),side:.05*window(t,25,26.8,27.6,29)-.06*window(t,35,36.8,37.8,39.4)}),
 right:[from(4.4,8),step(18,5,-30,16,5.4),step(42,5.4,-48,4,3.4),step(46.4,4.4,-25,3,3)],left:[from(-3.6,-8),step(17.8,-4.4,-52,12,4.4),step(49.4,-3.6,-42,2,2.8)]})};
export const paths={first,answer,shaft,reap,moon,verdict};
