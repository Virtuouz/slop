// The strokes of her second stage as the game plays them, as first_plan.mjs has those of the first.
// `sorts` of them come together in boss_fight/aveline.json, and so do whom each is for and what follows.
import {strokes} from './second_moves.mjs';
import {strokes as wide} from './second_wide.mjs';
import {strokes as party,TURNS} from './second_party.mjs';
import {strokes as trained} from './first_moves.mjs';
import {strokes as far} from './first_wide.mjs';

const stuck=(at,free)=>[[at,'land'],[free,'free']];
export const second={
 leash:{move:strokes.leash,begins:3,out:63.6,damage:{drag:.9,bend:1.4},edge:{bend:'whole'},sounds:[[15.4,'land'],[26.4,'land'],[34.4,'land'],[62.4,'free']]},
 split:{move:strokes.split,begins:1.5,out:76.5,damage:{split:1.8,tear:1.3},sounds:stuck(28.4,64.2)},
 anchor:{move:strokes.anchor,begins:3,out:53.6,damage:{right_leg:1.4,left_leg:1.4},sounds:stuck(22.6,53)},
 phrase:{move:strokes.phrase,begins:2,out:77.5,damage:{hook:.5,claw:.9,cut:1,wrong_hand:1.1},sounds:[[31.4,'land'],[73.4,'land']]},
 wrong:{move:strokes.wrong,begins:36.6,out:77.5,damage:{cut:1,wrong_hand:1.1},sounds:[[73.4,'land']]},
 dragged:{move:wide.dragged,begins:1,out:43,damage:{low:.9,wide:1.3}},
 quarrel:{move:wide.quarrel,begins:1,out:41,damage:{blade_before:1,claw_behind:1,blade_behind:1.1,claw_before:1.1}},
 raked:{move:wide.raked,begins:1,out:33,damage:{claw:1.1,rake:1.1,...Object.fromEntries([1,2,3,4,5].map(i=>['furrow_'+i,1]))},sounds:[[16.4,'land']]},
 minds_cut:{move:party.minds_cut,begins:1,out:TURNS,damage:{cut:1}},
 minds_claw:{move:party.minds_claw,begins:TURNS,out:57,damage:{claw:1.1},sounds:stuck(29.6,54)},
 harvest:{move:party.harvest,begins:1,out:80,damage:{hook:.5,blow:1.8},sounds:stuck(42.9,72)},
 // Her arm is her own again for a moment, and she fences as she was taught.
 own_first:{move:trained.first,own:true,begins:1.5,out:20.5,damage:{cut:1}},
 own_answer:{move:trained.answer,own:true,begins:1,out:20.5,damage:{cut:.9}},
 own_measure:{move:far.measure,own:true,begins:1.5,out:49.2,damage:{left:1,right:1,held:1.4}}};
