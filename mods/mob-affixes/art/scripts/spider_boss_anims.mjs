// What the movements of the two spider bosses must keep to (#287). They are made in spider_matriarch_moves.mjs and
// spider_maw_moves.mjs; spider_bosses.mjs runs this on what it is about to write, and stops where one breaks a rule.
import{lowered,RAKES as MAW}from'./spider_maw_moves.mjs';
import{RAKES as QUEEN}from'./spider_matriarch_moves.mjs';
/** In model units, a sixteenth of a block before the look's size. */
const SLIDE=.4,SINK=.12,JUMP=2.5;
/** Legs run over the ground faster than it goes by, or are drawn in while she shrinks: no foot stands still here. */
const RUNS=/^cocoon_spin$/;
/** How near two legs' middles may come and how deep a leg may go into the body, where that isn't the usual. The cocoon
 * bursts and tears within a third of a second, among flying pieces. */
const NEAR={netherite:2.4,star:1.7},DEEP=2.8,CROWDED={cocoon_burst:4.6,cocoon_rise:4.2};
/** What follows on what in the game, without a pause that could hide a jump. */
const CHAINS={netherite:[['cocoon_spin','cocoon'],['cocoon','cocoon_hatch'],['cocoon_heal','cocoon'],['cocoon_torn','cocoon_back'],['cocoon_back','cocoon_rise']],
 star:[['cocoon_spin','cocoon',64],['cocoon','cocoon_hatch',64],['cocoon_heal','cocoon',64],['cocoon_hatch','cocoon_burst',64],['cocoon_torn','cocoon_back',64],['cocoon_back','cocoon_rise',64]]};
const REST=['slash','web_pounce','silk_spit','silk_lash','ambush_drop','enrage','cocoon_burst','cocoon_rise','hurt'];

export function check(m,g){const kind=g.star?'star':'netherite',bad=[];
 for(const[name,A]of Object.entries(m.anims)){if(/^climb/.test(name))continue;
  const r=g.check(name,{speed:name=='walk'?m.speeds.walk*16:0,drop:g.star?t=>lowered(name,t):undefined,rakes:(g.star?MAW:QUEEN)[name]}),say=(what,v,at)=>bad.push(`${m.id} ${name}: ${what} ${v.toFixed(2)} (${at})`);
  if(r.slide>SLIDE&&!RUNS.test(name))say('foot slides',r.slide,r.slideAt);
  if(r.foot<-SINK)say('foot sinks in',r.foot,r.footAt);if(r.floor<-SINK)say('body sinks in',r.floor,r.floorAt);
  if(r.cross<NEAR[kind])say('legs cross',r.cross,r.crossAt);if(r.body>(CROWDED[name]??DEEP))say('leg in body',r.body,r.bodyAt);
  if(A.loop=='loop'){const[d,who]=g.join(name,A.length,name);if(name!='reel'&&d>.1)say('loop jumps',d,who)}}
 for(const[a,b,down=0]of CHAINS[kind]){const[d,who]=g.join(a,m.anims[a].length,b,0,down);if(d>JUMP)bad.push(`${m.id} ${a} to ${b} jumps ${d.toFixed(2)} (${who})`)}
 // a move begins where she stands and ends there; the Maw's is still lowered then, and wound up by the next clip
 for(const n of REST){const A=m.anims[n],low=g.star?lowered(n,A.length):0,[d,who]=g.join(n,A.length,low>1?'reel':'idle',0,low);if(d>7)bad.push(`${m.id} ${n} ends ${d.toFixed(2)} from rest (${who})`)}
 for(const n of['slash','web_pounce','silk_spit','silk_lash','ambush','enrage','hurt','death']){const[d,who]=g.join('idle',0,n);if(d>7)bad.push(`${m.id} ${n} begins ${d.toFixed(2)} from rest (${who})`)}
 if(bad.length)throw Error('\n'+bad.join('\n'))}
