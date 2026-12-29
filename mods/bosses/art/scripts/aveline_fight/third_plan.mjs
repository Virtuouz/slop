// The strokes of her last stage as the game plays them, as first_plan.mjs has those of the first.
// She draws one breath of three ticks at the end of each, so that whoever has just rolled can again.
import {strokes} from './third_moves.mjs';
import {strokes as wide,TURNS} from './third_wide.mjs';
import {rad} from './math.mjs';
import {turn} from './actor.mjs';

/**
 * So turned that whoever it was made for, at x and z, is straight before her as it begins. That is
 * how the game aims it: `away` is how many of the model's units he is from her then.
 */
function aimed({at:[x,z],...told}){
 const {move,begins}=told,[a,,b]=move.scene(begins)[1],turned=Math.atan2(x-a,b-z)/rad,by=([p,q])=>{const v=turn([p,0,q],turned);return [v[0],v[2]]};
 return {...told,away:Math.hypot(x-a,z-b),move:{...move,turned,foot:t=>{const f=move.foot(t);return f&&by(f)},
  ...move.drag&&{drag:t=>{const w=move.drag(t);return w&&by(w)}},...move.breaks&&{breaks:{...move.breaks,foot:by(move.breaks.foot)}},
  ...move.stones&&{stones:move.stones.map(([p,q,...rest])=>[...by([p,q]),...rest])}}}}
const TEN=[0,-160],NEAR=[0,-112];

export const third=Object.fromEntries(Object.entries({
 row:{move:strokes.row,begins:3,at:NEAR,out:35,damage:{row:1,again:1.1}},
 throw:{move:strokes.throw,begins:3,at:TEN,out:42,damage:{out:1.2,back:.9}},
 ring:{move:strokes.ring,begins:3,at:[0,-80],out:50,damage:{first:1,second:1.1}},
 shears:{move:strokes.shears,begins:3,at:TEN,out:49,damage:{shears:1.1,across:1.1}},
 fall:{move:strokes.fall,begins:3,at:TEN,out:49,edge:{fall:'whole'},damage:{fall:1.7},sounds:[[28.95,'land'],[37.5,'free']]},
 hang:{move:strokes.hang,begins:3,at:TEN,out:60.6,edge:{fall:'whole'},damage:{fall:1.7,torn:1.1},sounds:[[28.95,'land'],[51.9,'free']]},
 hook:{move:strokes.hook,begins:2,at:TEN,out:42,damage:{lands:1,hook:1.3},sounds:[[21,'land'],[30.8,'free']]},
 plunge:{move:strokes.plunge,begins:3,at:NEAR,out:43,damage:{plunge:1.8},sounds:[[17.75,'land'],[34,'free']]},
 pass:{move:wide.pass,begins:1,at:wide.pass.at,out:TURNS.pass,damage:{pass:1.1,body:1.1}},
 cross:{move:wide.cross,begins:TURNS.pass,at:wide.cross.at,out:wide.cross.out+3,damage:{cross:1.3,body:1.3}},
 pendulum:{move:wide.pendulum,begins:1,at:wide.pendulum.at,out:54,edge:{far_bow:'whole',near_bow:'whole'},damage:{far_bow:1.2,near_bow:1}},
 bows:{move:wide.bows,begins:1,at:wide.bows.at,out:54,edge:{far_bow:'whole',near_bow:'whole'},damage:{far_bow:1.2,near_bow:1}},
 halo:{move:wide.halo,begins:1,at:wide.halo.at,out:TURNS.halo,damage:{ring:.9,claw:.8}},
 halo_again:{move:wide.halo_again,begins:TURNS.halo,at:wide.halo_again.at,out:50,damage:{ring:.9,claw_again:.8}}}).map(([n,s])=>[n,aimed(s)]));
