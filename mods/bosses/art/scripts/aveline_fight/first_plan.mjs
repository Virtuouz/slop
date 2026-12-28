// The strokes of her first stage as the game plays them. `begins` is where a stroke starts when she comes
// out of another one, `out` where the next one may begin. Ticks of the stroke's own path. What she chooses
// when is in the game's data: boss_fight/aveline.json.
import {strokes} from './first_moves.mjs';
import {strokes as wide} from './first_wide.mjs';
import {longVerdict,moonlit} from './first_party.mjs';

const landing=(at,free)=>[[at,'land'],[free,'free']];
export const first={
 first:{move:strokes.first,begins:1.5,out:20.5,damage:{cut:1}},
 answer:{move:strokes.answer,begins:1,out:20.5,damage:{cut:.9}},
 shaft:{move:strokes.shaft,begins:1,out:18,damage:{butt:.6},edge:{butt:'butt'}},
 reap:{move:strokes.reap,begins:1.5,out:25.6,damage:{pull:1.1}},
 moon:{move:strokes.moon,begins:1.5,out:26,damage:{circle:1}},
 verdict:{move:strokes.verdict,begins:1.5,out:47.5,damage:{verdict:2.2},sounds:landing(18.4,43.4)},
 measure:{move:wide.measure,begins:1.5,out:49.2,damage:{left:1,right:1,held:1.4}},
 waltz:{move:wide.waltz,begins:1,out:41.4,damage:{low:.9,wide:1.2}},
 parting:{move:wide.parting,begins:1.5,out:33.9,damage:{pass:1.3},edge:{pass:'whole'}},
 fullmoon:{move:moonlit,begins:1.5,out:30,damage:{circle:1.1}},
 // The verdict for somebody who keeps away, eight blocks off and eleven.
 leap:{move:longVerdict(104),begins:1.5,damage:{verdict:2.2},...far(104)},
 long_leap:{move:longVerdict(138),begins:1.5,damage:{verdict:2.2},...far(138)}};
function far(units){const by=(units-72)/18;return {out:47.5+by,sounds:landing(18.4+by,43.4+by)}}
