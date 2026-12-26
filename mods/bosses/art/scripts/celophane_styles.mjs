// How Celophane moves in her further forms (#404). Her clips are made of the same curves in every form, so all moments and
// joins are the same; what goes along those curves is each form's own: the poses of the arms, what the free hand does, and
// a body that answers in its own way.
//  VEIL    a dancer: light, on the tip of one foot, the other leg unfolding with the hand; she winds up and turns with it,
//          and the free arm always answers the leading one
//  COSMOS  larger, slower and strange, as if her body had no weight: her head stays where it is and the rest swings from
//          it, the hands trail far behind, and she lies back in the air as others lean
// Every form: poses for lightning, moves (moves), the raise (lift), round(v, u) and eight(v), which bend the arm's way in a row
// of strikes, hold(k, s), how the raised arms sway while she casts, free (what the other hand does in a single strike, seconds from the strike), body, cast, raise, still.
// body(now, at, tools): at(delay) is [lean to a side, breath and rise, how low she looks, arch] a moment ago.
// How far u is from a strike, 0 to 1: at the strike itself the hand is where every form has it, for the game points with it.

import{ease}from'./celophane_lib.mjs';
const legs=(R,now,side,thigh,shin,foot=0,out=0)=>{const s=side=='left'?-1:1;R(now,'thigh_'+side,[thigh,0,s*out]);R(now,'shin_'+side,[shin,0,0]);R(now,'foot_'+side,[foot,0,0])};
const RAYS=[...Array(14)].map((_,i)=>'ray'+(i+1));

const CROWN={arm:[.66,.68,-.32],fore:[-.12,.96,-.26],hand:[-.52,.82,-.22],palm:[-.3,-.35,-.88],curl:.24,first:.12,spread:.4,lift:1.3},
 SECOND={arm:[.95,.04,-.3],fore:[.8,.24,-.55],hand:[.88,.02,-.48],palm:[-.1,.6,-.78],curl:.22,first:.1,spread:.6,lift:.9};
// in her farewell she never comes to rest: what the slow ease lets go of goes on until her last star, at DIES + .9
const sinking=t=>.5*(Math.max(0,t-3)/2.9)**2;
export const VEIL={
 poses:{
  sink:{arm:[.62,-.74,-.26],fore:[.1,-.92,-.38],hand:[-.3,-.94,-.14],palm:[-.8,.24,-.5],curl:.36,first:.3,spread:.3,lift:.6},
  // gathered as low as her raised knee, across her
  low:{arm:[.34,-.88,-.34],fore:[-.62,-.6,-.5],hand:[-.84,-.42,-.34],palm:[-.3,.82,-.5],curl:.42,first:.46,spread:.2,lift:.1},
  across:{arm:[.16,-.86,-.48],fore:[-.88,-.16,-.45],hand:[-.95,.08,-.3],palm:[-.1,.9,-.42],curl:.4,first:.44,spread:.25,lift:.2},
  swing:{arm:[.8,-.5,-.34],fore:[.24,-.66,-.71],hand:[-.1,-.8,-.6],palm:[-.14,.64,-.75],curl:.5,first:.6,spread:.3,lift:.7},
  // the hand floats on over her head, and opens to the side from there
  float:{arm:[.84,.24,-.42],fore:[.5,.66,-.56],hand:[.42,.84,-.34],palm:[-.5,.42,-.76],curl:.18,first:.06,spread:.8,lift:1.25},
  over:{arm:[.88,.34,-.3],fore:[.62,.72,-.32],hand:[.84,.46,-.28],palm:[-.5,-.2,-.84],curl:.24,first:.12,spread:.7,lift:1.1},
  fall:{arm:[.84,-.46,-.28],fore:[.72,-.48,-.5],hand:[.74,-.1,-.66],palm:[-.2,-.96,-.1],curl:.24,first:.16,spread:.5,lift:.5},
  deep:{arm:[.56,-.76,-.34],fore:[-.24,-.72,-.65],hand:[-.5,-.68,-.54],palm:[-.24,.76,-.6],curl:.48,first:.55,spread:.25,lift:.3},
  widest:{...CROWN,arm:[.78,.52,-.34],fore:[.3,.92,-.26],hand:[.1,.98,-.16],palm:[-.6,0,-.8],curl:.14,first:.04,spread:1,lift:1.5},
  turned:{...SECOND,lift:1},
  give:{arm:[.78,-.46,-.42],fore:[.44,-.08,-.9],hand:[.5,.12,-.86],palm:[-.3,.9,-.3],curl:.3,first:.2,spread:.5,lift:.6},
  given:{arm:[.86,.06,-.5],fore:[.5,.6,-.62],hand:[.4,.8,-.44],palm:[-.5,.3,-.8],curl:.22,first:.12,spread:.7,lift:1.1},
  givenOver:SECOND},
 round:(v,u)=>{v[6]+=.12*u;v[7]+=.2*u;v[12]+=.1*u;v[13]+=.26*u;return v},
 // the beat is danced out to the side and higher
 eight:v=>{v[0]+=.22;v[1]+=.24;v[6]+=.3;v[7]+=.3;v[12]+=.34;v[13]+=.34;v[16]=.3;return v},
 free:[[-1.3,'sink'],[-.8,'swing'],[-.3,'give'],[.1,'given'],[.55,CROWN],[1,SECOND],[1.5,'fall']],
 moves:{
  part:{arm:[.62,-.5,-.6],fore:[-.24,.3,-.92],hand:[-.5,.46,-.73],palm:[-.3,.6,.74],curl:.34,first:.26,spread:.4,lift:.8},
  partHigh:{arm:[.6,-.2,-.77],fore:[-.26,.66,-.7],hand:[-.5,.74,-.44],palm:[-.3,.3,.9],curl:.34,first:.26,spread:.4,lift:1},
  wide:CROWN,high:{...CROWN,arm:[.58,.76,-.28]},wider:{...SECOND,arm:[.92,.3,-.26],fore:[.74,.56,-.38],hand:[.8,.5,-.32]},higher:{...SECOND,arm:[.9,.36,-.24],fore:[.72,.6,-.34],hand:[.76,.56,-.32]},
  // one arm in a round over her head, the other long at her side, for as long as the light swells
  skyHigh:CROWN,sky:{...SECOND,arm:[.96,-.18,.02],fore:[.94,-.02,-.3],hand:[.97,.14,-.2],palm:[-.1,.3,-.95],spread:.8},
  balance:{...SECOND,arm:[.86,-.4,-.3],fore:[.72,-.16,-.66],hand:[.82,.08,-.56]}},
 lift:{
  heft:{arm:[.6,-.62,-.5],fore:[-.2,-.02,-.98],hand:[-.4,.24,-.88],palm:[-.1,.95,.3],curl:.34,first:.28,spread:.4,lift:.6},
  sweep:{arm:[.9,-.36,-.24],fore:[.9,-.28,-.34],hand:[.92,-.32,-.2],palm:[-.24,.72,-.65],curl:.3,first:.24,spread:.4,lift:.7},
  scoop:{arm:[.94,.12,-.3],fore:[.78,.5,-.38],hand:[.72,.62,-.3],palm:[-.5,.6,-.62],curl:.28,first:.2,spread:.6,lift:1}},
 body(now,at,{R,mv_}){const[w,up,look,arch=0]=at(.03),[w1,u1,,a1=0]=at(.09),[w2]=at(.15);
  mv_(now,'float',[6*w,2.6*up-3*look,0]);
  // she winds up away from the strike and turns with it, her face stays with whom she fights
  R(now,'hips',[-1.6*up,-17*w,4.4*w]);R(now,'torso',[-3.2*u1+2.4*look,-5*w1,-10*w1]);R(now,'neck',[-2*a1,9*w1,4*w1]);R(now,'head',[0,11*w2,3*w2]);
  // drawn up as she gathers, the leg unfolds with the hand
  legs(R,now,'right',13*look+12*up+8*arch,-24*look+38*up+16*arch,-6*look+12*up,10*up);legs(R,now,'left',-4*look+3*up,-6*look+2*up,3*up)},
 cast(now,{w,lean,k},{R}){const b=Math.sin(k),c=Math.sin(k-.7);
  // both feet together, on the very tip of one: all of her is one line up to what she holds
  legs(R,now,'right',(-31+2.4*b)*w,(35+3*c)*w,8*w,-3*w+7*Math.max(0,-lean));legs(R,now,'left',(-2+1.4*c)*w,2*c*w,5*w,7*Math.max(0,lean));
  R(now,'hips',[-2*w,5*c*w+7*lean,1.4*b*w]);R(now,'torso',[-1.5*w,-5*c*w,-1.4*b*w])},
 // one hand sinks a little as the other rises, as if they passed the weight between them
 hold:(k,s)=>[.05*Math.cos(k),s*.09*Math.sin(k),.05*Math.sin(k)],
 raise(now,w,late,{R}){R(now,'hips',[0,-13*w,3*w]);R(now,'torso',[0,-2*w,-8*late]);R(now,'neck',[0,8*late,3*late]);R(now,'head',[0,9*late,2*late]);legs(R,now,'right',0,13*w,6*w,5*late)},
 still(now,k,t,{R}){const u=ease(t/5)+sinking(t);R(now,'float',[0,-24*u,0]);// she turns away slowly and sinks down as if to kneel, and there is no ground
  legs(R,now,'right',16*k,-34*k,-10*k);legs(R,now,'left',26*k,-62*k,-16*k);R(now,'hips',[-3*k,-13*k,4*k]);R(now,'torso',[0,5*k,-7*k]);R(now,'head',[0,6*k,3*k])},
 idle:wave=>({hips:{r:wave([0,3,1.6],1)},torso:{r:wave([1.1,-3,-2.4],1)},thigh_right:{r:wave([5,0,2.4],2)},shin_right:{r:wave([-9,0,0],2)},foot_right:{r:wave([7,0,0],2)},thigh_left:{r:wave([1.8,0,-1],1)},shin_left:{r:wave([-2.4,0,0],1)},foot_left:{r:wave([3,0,0],1)}}),
 rise:{poses:{gather:{arm:[.34,-.82,-.46],fore:[-.66,.2,-.72],hand:[-.8,.36,-.48],palm:[-.1,.2,.97],curl:.28,first:.2,spread:.3,lift:.5},crown:CROWN},
  arms:n=>[[0,'home'],[n=='left'?.25:.1,'home',0],[.55,'sink'],[1.05,'gather'],[1.55,'gather'],[2.4,'crown',0],[4,'crown']],
  // turning as she goes, faster and faster, both legs drawn into one line
  more(now,t,{R,S}){const k=S(t,1,2.2),g=S(t,.1,1)*(1-k);legs(R,now,'right',8*g-33*k,-22*g+37*k,8*k);legs(R,now,'left',6*g,-14*g,6*k);R(now,'torso',[4*k,0,0]);R(now,'head',[-6*k,0,0]);
   R(now,'float',[0,720*Math.max(0,(t-1)/3)**1.7,0])}},
 descend:{poses:{high:CROWN,side:SECOND},arms:n=>n=='left'?[[0,'side'],[1.5,'side'],[2.4,'high'],[3.1,'side'],[3.6,'fall'],[3.9,'home',0],[4,'home']]:[[0,'high'],[1.7,'high'],[2.6,'side'],[3.3,'fall'],[3.9,'home',0],[4,'home']],
  more(now,t,{R,S}){const k=1-S(t,1.9,3.6);legs(R,now,'right',10*k,30*k*(1-S(t,.4,2)),8*k,6*k);legs(R,now,'left',-5*k,2*k,6*k);R(now,'hips',[0,0,4*k]);R(now,'torso',[0,0,-8*k]);
   R(now,'float',[0,-600*Math.max(0,1-t/3.2)**2.2,0])}}};

const DRIFT={arm:[.95,-.16,.26],fore:[.93,.02,.1],hand:[.9,.34,.16],palm:[-.24,.86,-.44],curl:.2,first:.1,spread:.9,lift:1};
export const COSMOS={
 poses:{
  sink:{arm:[.7,-.7,.1],fore:[.46,-.88,-.06],hand:[.2,-.97,.14],palm:[-.8,-.1,-.58],curl:.3,first:.26,spread:.5,lift:.3},
  // the arm falls through the lowest point nearly straight, as through water
  low:{arm:[.38,-.92,-.06],fore:[-.06,-.94,-.34],hand:[-.36,-.92,-.12],palm:[-.4,.3,-.86],curl:.36,first:.4,spread:.4,lift:-.1},
  across:{arm:[.12,-.95,-.28],fore:[-.5,-.74,-.45],hand:[-.72,-.66,-.2],palm:[-.3,.6,-.74],curl:.36,first:.4,spread:.4,lift:-.1},
  swing:{arm:[.8,-.58,-.12],fore:[.42,-.72,-.55],hand:[.06,-.92,-.38],palm:[-.2,.5,-.84],curl:.46,first:.56,spread:.5,lift:.5},
  // after the strike the hand is left behind where it was, and the arm drifts out from under it
  float:{arm:[.96,-.08,-.24],fore:[.92,.12,-.36],hand:[.8,.5,-.32],palm:[-.42,.84,-.3],curl:.26,first:.1,spread:1,lift:1.2},
  over:{...DRIFT,arm:[.97,-.12,.1],fore:[.96,.02,-.12],hand:[.94,.3,.02]},
  fall:{arm:[.78,-.58,.2],fore:[.72,-.68,.06],hand:[.8,-.5,.3],palm:[-.4,-.76,-.5],curl:.24,first:.16,spread:.7,lift:.4},
  deep:{arm:[.56,-.82,-.1],fore:[.16,-.9,-.4],hand:[-.16,-.95,-.26],palm:[-.3,.4,-.86],curl:.44,first:.5,spread:.4,lift:.1},
  widest:{...DRIFT,arm:[.96,.18,.04],fore:[.9,.42,-.02],hand:[.8,.58,.14],lift:1.5},
  turned:DRIFT,
  give:{arm:[.72,-.66,.18],fore:[.62,-.76,-.14],hand:[.72,-.66,-.1],palm:[-.3,-.2,-.93],curl:.26,first:.18,spread:.8,lift:.2},
  given:{arm:[.86,-.46,.2],fore:[.86,-.48,-.06],hand:[.94,-.26,.1],palm:[-.2,-.36,-.9],curl:.22,first:.12,spread:.9,lift:.6},
  givenOver:DRIFT},
 round:(v,u)=>{v[0]+=.16*u;v[2]+=.24*u;v[6]+=.34*u;v[7]-=.1*u;v[8]+=.22*u;v[12]+=.38*u;v[13]-=.12*u;return v},
 // the other hand only hangs in the air, far out, and is stirred by the beat
 eight:v=>{v[0]+=.3;v[2]+=.4;v[6]+=.62;v[7]-=.1;v[8]+=.55;v[12]+=.7;v[14]+=.6;v[15]-=.2;v[17]-=.7;return v},
 free:[[-1.1,'sink'],[-.3,'give'],[.4,'given'],[1.1,DRIFT],[1.6,'fall']],
 moves:{
  bear:{arm:[.62,-.76,-.2],fore:[-.24,-.5,-.83],hand:[-.5,-.3,-.81],palm:[-.3,.9,-.3],curl:.3,first:.24,spread:.6,lift:.2},bearing:{arm:[.7,-.68,-.2],fore:[-.2,-.36,-.91],hand:[-.46,-.1,-.88],palm:[-.3,.92,-.2],curl:.26,first:.2,spread:.7,lift:.4},
  cover:{arm:[.72,-.2,-.66],fore:[-.4,.5,-.77],hand:[-.7,.3,-.65],palm:[-.3,-.9,-.3],curl:.3,first:.2,spread:.6,lift:.7},covering:{arm:[.76,-.04,-.65],fore:[-.36,.56,-.75],hand:[-.68,.3,-.67],palm:[-.3,-.92,-.25],curl:.26,first:.18,spread:.7,lift:.8},
  wide:DRIFT,wider:{...DRIFT,arm:[.94,.02,.34],hand:[.86,.44,.26]},high:{...DRIFT,arm:[.95,.12,.26],fore:[.92,.3,.12]},higher:{...DRIFT,arm:[.92,.16,.36],fore:[.92,.32,.22]},turned:DRIFT,
  // her hands stand on both sides of her face, as if they held it open for the light
  sky:{arm:[.8,-.4,-.44],fore:[-.12,.82,-.56],hand:[.02,.97,-.24],palm:[-.94,0,.34],curl:.24,first:.14,spread:.9,lift:.9},
  skyHigh:{arm:[.84,-.26,-.46],fore:[-.12,.86,-.5],hand:[.04,.98,-.18],palm:[-.94,0,.34],curl:.2,first:.1,spread:1,lift:1.1},
  balance:DRIFT},
 lift:{
  heft:{arm:[.86,-.5,.06],fore:[.6,-.5,-.62],hand:[.36,-.6,-.71],palm:[-.3,.76,-.57],curl:.34,first:.28,spread:.6,lift:.4},
  bearUp:{arm:[.96,.06,-.26],fore:[.7,.56,-.44],hand:[.5,.7,-.5],palm:[-.4,.64,-.2],curl:.24,first:.18,spread:.8,lift:1},
  sweep:{arm:[.84,-.52,.16],fore:[.7,-.7,-.12],hand:[.6,-.8,.04],palm:[-.4,.1,-.9],curl:.34,first:.28,spread:.5,lift:.3},
  scoop:{arm:[.97,-.2,.1],fore:[.92,-.06,-.38],hand:[.84,-.1,-.53],palm:[-.3,.9,-.3],curl:.3,first:.24,spread:.7,lift:.8}},
 body(now,at,{R,mv_,sc}){const[w,up,look]=at(.02),[w1,u1,,a1=0]=at(.1),[w2,u2,,a2=0]=at(.18);
  // she is carried off a little from where her hand goes
  mv_(now,'float',[-9*w1,5*u1,6*look]);
  R(now,'hips',[4*look-3*u1,4*w,10*w1]);R(now,'torso',[2*u1,3*w,-13*w]);R(now,'neck',[-2*look,2*w,4*w]);R(now,'head',[-2*look+u1,2*w,5*w]);
  // and what she has instead of legs is left behind
  R(now,'tail1',[5*u1-4*look+9*a1,0,-12*w1]);R(now,'tail2',[8*u2-5*look+14*a2,0,-16*w2]);R(now,'tail3',[13*u2-7*look+20*a2,0,-22*w2]);
  R(now,'disc_tilt',[5*u2+8*a2,0,-9*w2]);RAYS.forEach((r,i)=>sc(now,r,1+(.1+.05*(i%3))*Math.max(-.6,u1)))},
 cast(now,{w,lean,k},{R,sc}){const f=(d,a)=>a*Math.sin(k-d);
  // bent like a bow under what she draws up, the end of her curled up before her
  R(now,'hips',[(-3+f(.3,1.2))*w,0,3*lean]);R(now,'torso',[2*w,0,-2*lean]);
  R(now,'tail1',[(13+f(.6,3))*w,0,6*lean+f(0,2)*w]);R(now,'tail2',[(22+f(1.2,5))*w,0,12*lean+f(.8,4)*w]);R(now,'tail3',[(32+f(1.9,8))*w,0,20*lean+f(1.6,7)*w]);
  R(now,'disc_tilt',[(-9+f(.9,3))*w,0,-8*lean]);RAYS.forEach((r,i)=>sc(now,r,1+w*(.16+.08*Math.sin(k*2+i*1.7))))},
 // both drift the same way, like weed in a current
 hold:(k,s)=>[s*.12*Math.sin(k-.5),.04*Math.sin(2*k),.1*Math.cos(k)],
 raise(now,w,late,{R}){R(now,'hips',[0,3*w,8*w]);R(now,'torso',[0,0,-10*late]);R(now,'neck',[0,0,3*late]);R(now,'head',[0,3*late,4*late]);R(now,'tail1',[0,0,-10*w]);R(now,'tail2',[0,0,-15*late]);R(now,'tail3',[0,0,-22*late])},
 // she doesn't fold her hands: she opens them, lies back in the air, and her end winds itself up
 stillArms:{arm:[.84,-.5,.02],fore:[.72,-.42,-.55],hand:[.8,-.1,-.6],palm:[-.1,.98,-.1]},
 still(now,k,t,{R}){R(now,'torso',[13*k,0,-3*k]);R(now,'neck',[13*k,0,0]);R(now,'head',[17*k,0,-5*k]);R(now,'tail1',[20*k,0,4*k]);R(now,'tail2',[34*k,0,8*k]);R(now,'tail3',[52*k,0,14*k]);R(now,'disc_tilt',[-14*k,0,8*k]);const u=ease(t/5)+sinking(t);R(now,'float',[12*k,0,-26*u]);R(now,'head',[0,0,10*u])},
 idle:wave=>({hips:{r:wave([1.6,0,2.4],1)},torso:{r:wave([-1.2,0,-3.4],1)},neck:{r:wave([0,0,1],1)},float:{p:wave([3,5,0],1)},tail1:{r:wave([2.4,0,-3],1)},tail2:{r:wave([4,0,-6],1)},tail3:{r:wave([7,0,-9],1)}}),
 rise:{poses:{drift:DRIFT,trail:{arm:[.86,-.3,.4],fore:[.8,-.5,.34],hand:[.74,-.58,.34],palm:[-.5,.4,-.76],curl:.2,first:.1,spread:.9,lift:.4}},
  arms:n=>[[0,'home'],[n=='left'?.05:.3,'home',0],[1.3,'drift'],[2.4,'trail',0],[4,'trail']],
  // she lies down on her side in the air, her face with the players, and falls into the sky
  more(now,t,{R,S}){const k=S(t,.5,2.6),j=S(t,.9,3);R(now,'float',[8*k,0,-82*k]);R(now,'torso',[0,0,9*k]);R(now,'neck',[0,0,7*k]);R(now,'head',[0,0,12*k]);
   R(now,'tail1',[4*j,0,13*j]);R(now,'tail2',[6*j,0,20*j]);R(now,'tail3',[8*j,0,30*j]);R(now,'disc_tilt',[-14*k,0,10*k])}},
 descend:{poses:{drift:DRIFT,dive:{arm:[.72,.6,.1],fore:[.5,.84,-.06],hand:[.4,.9,.1],palm:[-.5,.2,-.84],curl:.2,first:.1,spread:.9,lift:1.2}},
  arms:n=>[[0,'dive'],[n=='left'?1.2:1,'dive'],[2.2,'drift'],[3.2,'fall'],[3.9,'home',0],[4,'home']],
  // head first, and she rights herself without haste, as something turns over in water
  more(now,t,{R,S}){const k=1-S(t,.3,3.2),j=1-S(t,.8,3.7);R(now,'float',[0,0,178*k]);R(now,'head',[8*k,0,-12*k*(1-k)*4]);for(const[b,a]of[['tail1',14],['tail2',22],['tail3',32]])R(now,b,[a*.3*j,0,-a*j*(1-j)*4])}}};
/** In the change of phase, once what was gathered is let go: she turns once on her toe, or lies over on her side as if on water. */
VEIL.phase=(now,t,{R,S})=>{R(now,'float',[0,360*S(t,1.85,3.35),0]);const k=S(t,1.6,2.1)*(1-S(t,3,3.8));legs(R,now,'right',4*k,-16*k,-6*k,8*k)};
COSMOS.phase=(now,t,{R,S})=>{const k=S(t,1.7,2.9)*(1-S(t,3,4.4));R(now,'float',[6*k,0,-50*k]);R(now,'neck',[0,0,8*k]);R(now,'head',[0,0,18*k]);R(now,'tail1',[0,0,12*k]);R(now,'tail2',[0,0,18*k]);R(now,'tail3',[0,0,26*k])};
